package com.boro.notes.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.Spot
import com.boro.notes.notes.TextBlock
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where a dragged block would land, and where on the page (px) to draw the line that shows it:
 * across at [y], or for a place beside a small photo, down at [x] from [y] to [bottom].
 */
internal data class Drop(val spot: Spot, val y: Float, val x: Float? = null, val bottom: Float = y)

/** A photo or drawing being dragged by a held finger. [doc] is the note as it was picked up. */
internal class BlockDrag(val id: String, val doc: NoteDoc, val ghost: ImageBitmap?) {
    /** The finger in the window: it stays put while the page scrolls under it. */
    var finger by mutableStateOf(Offset.Zero)
    /** The finger on the page. */
    var at by mutableStateOf(Offset.Zero)
    var drop by mutableStateOf<Drop?>(null)
}

/** Where everything on the page is on screen, so a drag can find the gap nearest the finger. */
internal class PageMap {
    /** The page itself (all of it, scrolled) and the part of the screen it shows in. */
    var page: LayoutCoordinates? = null
    var window: LayoutCoordinates? = null
    val blocks = HashMap<String, LayoutCoordinates>()
    val texts = HashMap<String, LayoutCoordinates>()
    val layouts = HashMap<String, TextLayoutResult>()

    /** Every gap a block can be dropped in, top to bottom. */
    fun drops(editor: DocEditor, drag: BlockDrag): List<Drop> {
        val page = page?.takeIf { it.isAttached } ?: return emptyList()
        val small = (drag.doc.blocks.firstOrNull { it.id == drag.id } as? ImageBlock)?.small == true
        val pairs = drag.doc.rows().filter { it.size > 1 }
        return drag.doc.blocks.filter { it.id != drag.id }.flatMap { b ->
            val box = blocks[b.id]?.takeIf { it.isAttached } ?: return@flatMap emptyList()
            val top = page.localPositionOf(box, Offset.Zero).y
            val bottom = top + box.size.height
            if (b !is TextBlock) {
                val pair = pairs.firstOrNull { b in it }
                // Not between the two photos of a pair: a line across can't show that.
                val gaps = listOfNotNull(
                    Drop(Spot(b.id, 0), top).takeIf { pair?.last() != b },
                    Drop(Spot(b.id, 1), bottom).takeIf { pair?.first() != b },
                )
                if (!small || b !is ImageBlock || !b.small) return@flatMap gaps
                val left = page.localPositionOf(box, Offset.Zero).x
                val inset = if (pair != null) 0f else box.size.width * (1 - b.width) / 2
                return@flatMap gaps +
                    Drop(Spot(b.id, 0), top, left + inset, bottom) +
                    Drop(Spot(b.id, 1), top, left + box.size.width - inset, bottom)
            }
            val cuts = drag.doc.cuts(b)
            val text = texts[b.id]?.takeIf { it.isAttached }
            val layout = layouts[b.id]
            val starts = editor.lineStarts(b.id)
            cuts.mapNotNull { c ->
                when {
                    c == 0 -> Drop(Spot(b.id, 0), top)
                    c == cuts.last() -> Drop(Spot(b.id, c), bottom)
                    text == null || layout == null || c >= starts.size -> null
                    else -> {
                        val offset = starts[c].coerceIn(0, layout.layoutInput.text.length)
                        Drop(Spot(b.id, c), page.localPositionOf(text, Offset(0f, layout.getLineTop(layout.getLineForOffset(offset)))).y)
                    }
                }
            }
        }
    }

    /** -1 when the finger is by the top edge of the page's window, 1 by the bottom, else 0. */
    fun pull(finger: Offset, edge: Float): Int {
        val w = window?.takeIf { it.isAttached } ?: return 0
        val y = w.windowToLocal(finger).y
        return if (y < edge) -1 else if (y > w.size.height - edge) 1 else 0
    }
}

/** Hold and drag moves block [id] anywhere on the page; [ghost] is the picture that follows the finger. */
@Composable
internal fun Modifier.dragToMove(editor: DocEditor, id: String, ghost: () -> ImageBitmap? = { null }): Modifier {
    val haptics = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    val picture by rememberUpdatedState(ghost)
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(editor, id) { onDispose { if (editor.drag?.id == id) editor.drag = null } }
    if (editor.readOnly) return this
    return this
        .onGloballyPositioned { here[0] = it }
        .pointerInput(editor, id) {
            fun follow(p: Offset) { here[0]?.takeIf { it.isAttached }?.let { editor.dragTo(it.localToWindow(p)) } }
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    editor.startDrag(id, picture())
                    follow(it)
                },
                onDrag = { change, _ -> change.consume(); follow(change.position) },
                onDragEnd = {
                    // The words let go of the cursor, so the next tap on them brings their tools back.
                    focus.clearFocus()
                    editor.endDrag()
                },
                onDragCancel = { editor.drag = null },
            )
        }
}

/** On the page: a line where the dragged block will land, and a small copy of it under the finger. */
internal fun Modifier.showDrag(editor: DocEditor, color: Color): Modifier = drawWithContent {
    drawContent()
    val drag = editor.drag ?: return@drawWithContent
    drag.drop?.let { d ->
        val x = 10.dp.toPx()
        val from = Offset(d.x ?: x, d.y)
        val to = if (d.x != null) Offset(d.x, d.bottom) else Offset(size.width - x, d.y)
        drawLine(color, from, to, 4.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(color, 6.dp.toPx(), from)
    }
    val w = 110.dp.toPx()
    val h = drag.ghost?.let { w * it.height / it.width } ?: (w * 0.7f)
    val corner = Offset(drag.at.x - w / 2, drag.at.y - h / 2)
    val picture = drag.ghost
    if (picture != null) {
        drawImage(
            picture,
            dstOffset = IntOffset(corner.x.roundToInt(), corner.y.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            alpha = 0.8f,
        )
    } else {
        drawRoundRect(color.copy(alpha = 0.35f), corner, androidx.compose.ui.geometry.Size(w, h), CornerRadius(10.dp.toPx()))
    }
}

/** Scrolls the page while a dragged block is held near its top or bottom edge. */
@Composable
internal fun DragScroller(editor: DocEditor, scroll: ScrollState) {
    val density = LocalDensity.current
    val drag = editor.drag ?: return
    LaunchedEffect(drag) {
        val edge = with(density) { 56.dp.toPx() }
        val step = with(density) { 9.dp.toPx() }
        snapshotFlow { editor.map.pull(drag.finger, edge) }.collectLatest { pull ->
            while (pull != 0) {
                withFrameNanos { }
                editor.dragTo(drag.finger)
                if (abs(scroll.dispatchRawDelta(pull * step)) < 0.5f) break
            }
        }
    }
}

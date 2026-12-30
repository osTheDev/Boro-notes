package com.boro.notes.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.East
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.data.Design
import com.boro.notes.data.Idea
import com.boro.notes.data.IdeaKind
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Board
import com.boro.notes.studio.BoardMark
import com.boro.notes.studio.Collage
import com.boro.notes.studio.CollageItem
import com.boro.notes.studio.CollageKind
import com.boro.notes.studio.Mosaic
import com.boro.notes.studio.StudioJson
import com.boro.notes.ui.theme.DeskGrid
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

const val TAG_COLLAGE = "collageEditor"
const val TAG_COLLAGE_BOARD = "collageBoard"

/**
 * Sticky note colours, saved as the colour itself. The first six are the originals; then muted
 * tones (warm orange, terracotta, sage, dusty blue, lilac, sand) and dark ones for dark boards.
 */
private val NOTE_COLOURS = listOf(
    0xFFF3E3A6, 0xFFF2C7B8, 0xFFCFE0C3, 0xFFC9D6EA, 0xFFFFFFFF, 0xFF1E2A47,
    0xFFE9A66B, 0xFFD58B70, 0xFFB5C4A1, 0xFFA9BFD3, 0xFFC9B8D6, 0xFFE4D3B4,
    0xFF2F2F33, 0xFF1F4A4A, 0xFF5B2A2A, 0xFF3D4A2C,
)
private val NOTE_SIZES = listOf("Small" to 0.2f, "Medium" to 0.3f, "Large" to 0.45f, "Huge" to 0.7f)
private val TEXT_SIZES = listOf("S" to 0.8f, "M" to 1f, "L" to 1.3f, "XL" to 1.7f)

/** Ink that reads on a note of [color]. */
internal fun noteInk(color: Long): Color = if (Color(color).luminance() < 0.3f) Color(0xFFF2EEE6) else Color(0xFF2B2B2B)

private val BOARD_PAPERS = listOf(
    "Cream" to 0xFFF6EFDF, "Kraft" to 0xFFD9C3A0, "Cork" to 0xFFC49A6C, "Indigo" to 0xFF1F2A44, "Charcoal" to 0xFF2A2A2A, "White" to 0xFFFFFFFF,
    "Newsprint" to 0xFFE7E5E0, "Ink" to 0xFF19191C, "Walnut" to 0xFF3A2E25,
)

/** Pen inks: red pencil first, like marking up a moodboard. */
private val BOARD_PEN_COLOURS = listOf(0xFFC62828, 0xFF2B2B2B, 0xFFFFFFFF, 0xFF2E4A7D, 0xFFE0A21B, 0xFF2E7D32)
private val BOARD_PEN_SIZES = listOf("Fine" to 1.6f, "Medium" to 2.6f, "Bold" to 4.5f)

/** Grid squares across one board width. */
private const val BOARD_CELLS = 18f

/** The red of the yarn tied between board items. */
internal val YARN = Color(0xFFA8261E)

/** What one finger does on the board. NONE: it pans (double-tap something to edit it). */
enum class BoardTool { NONE, PEN, ARROW, YARN, ERASER }

/** What's picked for editing (by double-tap): an item, a pen mark or a piece of yarn. */
sealed interface BoardPick {
    data class Item(val id: String) : BoardPick
    data class Mark(val index: Int) : BoardPick
    data class Yarn(val index: Int) : BoardPick
}

/** Everything a live board needs: the view, the tool, and what to do with gestures. */
class BoardInput(
    val zoom: Float,
    val pan: Offset,
    val pick: BoardPick?,
    val tool: BoardTool,
    val ink: Long,
    val width: Float,
    val straighten: Boolean,
    /** View mode: nothing moves and a tap opens a thing large. */
    val viewOnly: Boolean,
    /** Measured item heights in board units, filled in as items lay out. */
    val heights: MutableMap<String, Float>,
    val onView: (Float, Offset) -> Unit,
    val onPick: (BoardPick?) -> Unit,
    val onOpen: (CollageItem) -> Unit,
    val onGestureStart: () -> Unit,
    val onMoveItem: (CollageItem) -> Unit,
    val onMoveMosaic: (Float, Float, Float) -> Unit,
    val onMoveMark: (Int, Float, Float) -> Unit,
    val onMark: (BoardMark) -> Unit,
    val onRub: (Float, Float, Float) -> Unit,
    val onTie: (String, String) -> Unit,
    /** The photo being cropped in place, its width / height, and where crop changes go. */
    val cropId: String? = null,
    val cropAspect: Float = 1f,
    val onCrop: (CollageItem) -> Unit = {},
    /** The height each sticky note's text needs (board units), so handles can't squash it. */
    val noteFit: MutableMap<String, Float> = mutableMapOf(),
)

/**
 * A collage board. Live ([input] given): one finger pans, two fingers zoom, double-tap picks a
 * thing to edit (then it drags, pinches and turns), and drawing tools draw with one finger. As a
 * thumbnail it fits everything in.
 */
@Composable
fun CollageView(
    collage: Collage,
    ideas: List<Idea>,
    designs: List<Design>,
    modifier: Modifier,
    depth: Int = 0,
    input: BoardInput? = null,
) {
    val desk = rememberDesk()
    val paper = collage.paper?.let { Color(it) } ?: desk.paper
    val gridKind = collage.grid?.let { DeskGrid.entries.getOrNull(it) } ?: desk.gridKind
    val gridInk = if (collage.paper == null) desk.grid else gridInkOn(paper)
    val current by rememberUpdatedState(input)
    val latestCollage by rememberUpdatedState(collage)
    /** A line being drawn (screen px), or yarn being pulled. */
    val live = remember { mutableStateListOf<Offset>() }
    val boardPxRef = remember { floatArrayOf(1f) }
    val primary = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier
            .clipToBounds()
            .drawBehind {
                drawRect(paper)
                if (desk.grain) drawGrain()
            }
            .then(
                if (input != null) Modifier.testTag(TAG_COLLAGE_BOARD).pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val inp = current ?: return@awaitEachGesture
                        if (!inp.viewOnly && inp.tool != BoardTool.NONE) {
                            toolGesture(down.position, inp.tool, live, boardPxRef, { current }, { latestCollage })
                        } else {
                            boardGesture(down.position, boardPxRef, { current }, { latestCollage })
                        }
                    }
                } else Modifier,
            ),
    ) {
        val boardPx = with(LocalDensity.current) { maxWidth.toPx() }
        boardPxRef[0] = boardPx
        val board = maxWidth
        val slots = remember(collage) { Board.mosaicSlots(collage) }
        val (viewZoom, viewPan) = if (input != null) input.zoom to input.pan else {
            val b = remember(collage) { Board.bounds(collage) }
            val aspect = with(LocalDensity.current) { maxHeight.toPx() } / boardPx
            val z = minOf(1f / b.w, aspect / b.h)
            z to Offset(-b.x * z * boardPx, -b.y * z * boardPx)
        }
        // The grid is printed on the board, so it moves and scales with it.
        Canvas(Modifier.matchParentSize()) {
            drawDeskGrid(gridKind, gridInk, boardPx * viewZoom / BOARD_CELLS, viewPan)
        }
        val pick = input?.pick
        Box(
            Modifier.matchParentSize().graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = viewZoom
                scaleY = viewZoom
                translationX = viewPan.x
                translationY = viewPan.y
            },
        ) {
            collage.items.forEach { item -> key(item.id) {
                val slot = slots[item.id]
                val x = slot?.x ?: item.x
                val y = slot?.y ?: item.y
                val w = slot?.w ?: item.w
                val isPicked = pick is BoardPick.Item && pick.id == item.id
                Box(
                    Modifier
                        .offset { IntOffset((x * boardPx).roundToInt(), (y * boardPx).roundToInt()) }
                        .width(board * w)
                        .then(if (input != null) Modifier.onSizeChanged { input.heights[item.id] = it.height / boardPx } else Modifier)
                        .rotate(if (slot != null) 0f else item.rot)
                        // Paper things cast a soft shadow on the board (not inside thumbnails of thumbnails).
                        .then(if (depth == 0) Modifier.shadow(if (item.kind == CollageKind.TEXT) 3.dp else 2.dp, RectangleShape, clip = false) else Modifier)
                        .then(if (isPicked) Modifier.border(2.dp / viewZoom.coerceAtLeast(0.2f), primary, RoundedCornerShape(4.dp)) else Modifier)
                        .testTag("collage-item-${item.id}"),
                ) {
                    CollageItemContent(
                        item, ideas, designs, board, depth, tile = slot?.let { it.h / it.w }, oldPrint = collage.oldPrint, grain = desk.grain,
                        cropEdit = if (input?.cropId == item.id && slot == null) 1f / viewZoom.coerceAtLeast(0.1f) else null,
                        onNoteFit = if (input != null) { px -> input.noteFit[item.id] = px / boardPx } else null,
                    )
                    // A picked note shows eight handles: drag one to stretch it, the text rewraps.
                    if (isPicked && item.kind == CollageKind.TEXT && input?.viewOnly == false) {
                        NoteHandles(1f / viewZoom.coerceAtLeast(0.1f), primary, Modifier.matchParentSize())
                    }
                }
            } }
            if (collage.marks.isNotEmpty() || collage.links.isNotEmpty()) {
                Canvas(Modifier.matchParentSize()) {
                    collage.marks.forEachIndexed { i, m ->
                        if (pick is BoardPick.Mark && pick.index == i) drawBoardMark(m, boardPx, glow = primary)
                        drawBoardMark(m, boardPx)
                    }
                    // Yarn over everything, tied to clear push pins.
                    collage.links.forEachIndexed { i, link ->
                        val pts = Board.yarn(collage, link, slots, steps = 40) ?: return@forEachIndexed
                        val px = pts.map { Offset(it.x * boardPx, it.y * boardPx) }
                        if (pick is BoardPick.Yarn && pick.index == i) {
                            drawPath(polyline(px), primary.copy(alpha = 0.35f), style = Stroke(boardPx * 0.022f, cap = StrokeCap.Round))
                        }
                        drawYarn(px, boardPx * 0.0075f)
                    }
                    collage.links.flatMap { listOf(it.from, it.to) }.distinct().forEach { id ->
                        val p = Board.pinPoint(collage, id, slots) ?: return@forEach
                        drawPushPin(Offset(p.x * boardPx, p.y * boardPx), boardPx * 0.016f)
                    }
                }
            }
        }
        // The line being drawn, in screen space.
        if (input != null && live.size > 1) {
            val tool = input.tool
            Canvas(Modifier.matchParentSize()) {
                if (tool == BoardTool.YARN) {
                    val a = Pt(live.first().x, live.first().y)
                    val b = Pt(live.last().x, live.last().y)
                    val px = Board.yarnBetween(a, b, 40).map { Offset(it.x, it.y) }
                    drawYarn(px, boardPx * 0.0075f * viewZoom)
                    drawPushPin(live.first(), boardPx * 0.016f * viewZoom)
                } else if (tool == BoardTool.ERASER) {
                    drawCircle(Color.Gray.copy(alpha = 0.35f), 16.dp.toPx(), live.last())
                    drawCircle(Color.White.copy(alpha = 0.8f), 16.dp.toPx(), live.last(), style = Stroke(1.dp.toPx()))
                } else {
                    drawPath(smoothPath(live), Color(input.ink), style = Stroke((input.width * boardPx / 360f * viewZoom).coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

// ---- Gestures ----

private fun AwaitPointerEventScope.toBoard(p: Offset, inp: BoardInput, boardPx: Float): Pt {
    val bp = boardPx.coerceAtLeast(1f)
    return Pt((p.x - inp.pan.x) / inp.zoom / bp, (p.y - inp.pan.y) / inp.zoom / bp)
}

/** A finger's reach on the board, in board units. */
private fun AwaitPointerEventScope.reach(inp: BoardInput, boardPx: Float, dp: Float = 14f): Float =
    dp * density / inp.zoom / boardPx.coerceAtLeast(1f)

/** What's under the finger: an item first, then a pen mark, then yarn. */
private fun AwaitPointerEventScope.hit(c: Collage, inp: BoardInput, boardPx: Float, p: Pt): BoardPick? {
    Board.markAt(c, p.x, p.y, reach(inp, boardPx, 10f))?.let { return BoardPick.Mark(it) }
    Board.linkAt(c, p.x, p.y, reach(inp, boardPx, 10f))?.let { return BoardPick.Yarn(it) }
    Board.itemAt(c, inp.heights, p.x, p.y)?.let { return BoardPick.Item(it) }
    return null
}

/**
 * No drawing tool: one finger pans, two fingers zoom. A picked item or mark under the finger moves
 * instead (two fingers resize and turn a picked item). Double-tap picks; a tap elsewhere lets go.
 * In view mode a tap opens the thing large.
 */
private suspend fun AwaitPointerEventScope.boardGesture(
    start: Offset,
    boardPxRef: FloatArray,
    input: () -> BoardInput?,
    collage: () -> Collage,
) {
    val first = input() ?: return
    val bp = boardPxRef[0]
    val c0 = collage()
    val at = toBoard(start, first, bp)
    // Cropping in place: a corner moves the frame's edge, inside slides the photo under it.
    val cropItem = first.cropId?.let { id -> c0.items.firstOrNull { it.id == id } }
    if (cropItem != null && !first.viewOnly) {
        val h = first.heights[cropItem.id] ?: cropItem.w
        val handle = Board.cropHandleAt(cropItem, h, at.x, at.y, reach(first, bp, 24f))
        if (handle != null) {
            var started = false
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty() || pressed.size > 1) break
                val ch = pressed.first()
                val d = ch.position - ch.previousPosition
                if (d != Offset.Zero) {
                    val inp = input() ?: break
                    if (!started) { started = true; inp.onGestureStart() }
                    val cur = collage().items.firstOrNull { it.id == cropItem.id } ?: break
                    val (lx, ly) = Board.localMove(cur, d.x / inp.zoom / bp, d.y / inp.zoom / bp)
                    inp.onCrop(Board.dragCrop(cur, inp.cropAspect, handle, lx, ly))
                }
                event.changes.forEach { it.consume() }
            }
            return
        }
    }
    // A picked note's handles stretch it; the opposite edge stays and the text rewraps.
    val notePick = (first.pick as? BoardPick.Item)?.let { p -> c0.items.firstOrNull { it.id == p.id && it.kind == CollageKind.TEXT } }
    if (notePick != null && !first.viewOnly) {
        val h0 = first.heights[notePick.id] ?: notePick.noteH
        val handle = Board.noteHandleAt(notePick, h0, at.x, at.y, reach(first, bp, 22f))
        if (handle != null) {
            var started = false
            var tx = 0f
            var ty = 0f
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty() || pressed.size > 1) break
                val ch = pressed.first()
                val d = ch.position - ch.previousPosition
                if (d != Offset.Zero) {
                    val inp = input() ?: break
                    if (!started) { started = true; inp.onGestureStart() }
                    val (lx, ly) = Board.localMove(notePick, d.x / inp.zoom / bp, d.y / inp.zoom / bp)
                    tx += lx; ty += ly
                    // Only the edges a handle owns move, and never past the text.
                    val minH = (inp.noteFit[notePick.id] ?: 0f).coerceAtLeast(0.04f)
                    val next = Board.resizeNote(notePick, h0, handle, tx, ty, minH = minH)
                    val cur = collage().items.firstOrNull { it.id == notePick.id } ?: break
                    inp.onMoveItem(cur.copy(x = next.x, y = next.y, w = next.w, h = next.h, fontW = next.fontW))
                }
                event.changes.forEach { it.consume() }
            }
            return
        }
    }
    val under = hit(c0, first, bp, at)
    val pick = first.pick
    // Grab the picked thing only if the finger lands on it.
    val grab: BoardPick? = if (first.viewOnly) null else when (pick) {
        is BoardPick.Item -> pick.takeIf { Board.itemAt(c0, first.heights, at.x, at.y) == pick.id }
        is BoardPick.Mark -> pick.takeIf { Board.markAt(c0, at.x, at.y, reach(first, bp, 16f)) == pick.index }
        else -> null
    }
    var moved = false
    var multi = false
    var started = false
    var rawRot = (grab as? BoardPick.Item)?.let { g -> c0.items.firstOrNull { it.id == g.id }?.rot } ?: 0f
    val slop = viewConfiguration.touchSlop
    while (true) {
        val event = awaitPointerEvent()
        val pressed = event.changes.filter { it.pressed }
        if (pressed.isEmpty()) break
        if (pressed.size > 1) multi = true
        val drag = event.calculatePan()
        val scale = event.calculateZoom()
        val turn = event.calculateRotation()
        if (!moved) {
            if (!multi && (pressed.first().position - start).getDistance() < slop) continue
            moved = true
        }
        val inp = input() ?: break
        if (grab != null) {
            if (!started) { started = true; inp.onGestureStart() }
            when (grab) {
                is BoardPick.Item -> {
                    val c = collage()
                    val cur = c.items.firstOrNull { it.id == grab.id } ?: break
                    val inGrid = cur.inMosaic && cur.kind == CollageKind.PHOTO && c.mosaic.on
                    val k = 1f / inp.zoom / bp
                    if (inGrid) {
                        inp.onMoveMosaic(drag.x * k, drag.y * k, scale)
                    } else {
                        rawRot += turn
                        val nw = (cur.w * scale).coerceIn(0.05f, 3f)
                        val f = nw / cur.w
                        inp.onMoveItem(
                            cur.copy(
                                x = cur.x + drag.x * k, y = cur.y + drag.y * k,
                                w = nw,
                                // Pinching a note scales it whole, text and all.
                                h = cur.h * f, fontW = cur.fontW * f,
                                rot = Board.snapTurn(rawRot),
                            )
                        )
                    }
                }
                is BoardPick.Mark -> inp.onMoveMark(grab.index, drag.x / inp.zoom / bp, drag.y / inp.zoom / bp)
                is BoardPick.Yarn -> Unit
            }
        } else {
            val z = inp.zoom
            val newZoom = (z * scale).coerceIn(0.15f, 4f)
            val centroid = event.calculateCentroid()
            val k = newZoom / z
            inp.onView(newZoom, centroid - (centroid - inp.pan) * k + drag)
        }
        event.changes.forEach { it.consume() }
    }
    if (moved || multi) return
    val inp = input() ?: return
    if (inp.viewOnly) {
        (under as? BoardPick.Item)?.let { u -> c0.items.firstOrNull { it.id == u.id } }?.let(inp.onOpen)
        return
    }
    // A tap: is a second one coming?
    val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown(requireUnconsumed = false) }
    if (second != null) {
        while (true) {
            val e = awaitPointerEvent()
            if (e.changes.none { it.pressed }) break
        }
        if ((second.position - start).getDistance() < 48 * density) {
            inp.onPick(under)
            return
        }
    }
    // A single tap away from what's picked lets it go.
    if (under != pick) inp.onPick(null)
}

/** A drawing tool: one finger draws (or rubs out, or pulls yarn); two fingers move the board. */
private suspend fun AwaitPointerEventScope.toolGesture(
    start: Offset,
    tool: BoardTool,
    live: MutableList<Offset>,
    boardPxRef: FloatArray,
    input: () -> BoardInput?,
    collage: () -> Collage,
) {
    val first = input() ?: return
    val bp = boardPxRef[0]
    var drawing = true
    live.clear()
    // Yarn starts at the pin of the thing under the finger.
    var yarnFrom: String? = null
    if (tool == BoardTool.YARN) {
        val at = toBoard(start, first, bp)
        yarnFrom = Board.itemAt(collage(), first.heights, at.x, at.y)
        val pin = yarnFrom?.let { Board.pinPoint(collage(), it) }
        if (pin == null) drawing = false
        else live.add(Offset(pin.x * bp * first.zoom + first.pan.x, pin.y * bp * first.zoom + first.pan.y))
    }
    fun rub(p: Offset) {
        val inp = input() ?: return
        val b = toBoard(p, inp, bp)
        inp.onRub(b.x, b.y, reach(inp, bp, 16f))
    }
    when (tool) {
        BoardTool.ERASER -> { first.onGestureStart(); rub(start); live.add(start) }
        BoardTool.PEN, BoardTool.ARROW -> live.add(start)
        else -> Unit
    }
    while (true) {
        val event = awaitPointerEvent()
        val pressed = event.changes.filter { it.pressed }
        if (pressed.isEmpty()) break
        val inp = input() ?: break
        if (pressed.size > 1) {
            if (drawing) { drawing = false; live.clear() }
            val z = inp.zoom
            val newZoom = (z * event.calculateZoom()).coerceIn(0.15f, 4f)
            val centroid = event.calculateCentroid()
            val k = newZoom / z
            inp.onView(newZoom, centroid - (centroid - inp.pan) * k + event.calculatePan())
        } else if (drawing) {
            val p = pressed.first().position
            when (tool) {
                BoardTool.ERASER -> { rub(p); if (live.size > 1) live.removeAt(live.lastIndex); live.add(p) }
                BoardTool.YARN -> { if (live.size > 1) live.removeAt(live.lastIndex); live.add(p) }
                else -> live.add(p)
            }
        }
        event.changes.forEach { it.consume() }
    }
    val inp = input()
    if (drawing && inp != null) {
        when (tool) {
            BoardTool.PEN, BoardTool.ARROW -> {
                val pts = live.map { toBoard(it, inp, bp) }
                Board.penMark(
                    pts, inp.ink, inp.width, arrow = tool == BoardTool.ARROW,
                    straighten = inp.straighten, scale = 24f * inp.zoom,
                )?.let(inp.onMark)
            }
            BoardTool.YARN -> {
                val end = live.lastOrNull()?.let { toBoard(it, inp, bp) }
                val to = end?.let { Board.itemAt(collage(), inp.heights, it.x, it.y) }
                val from = yarnFrom
                if (from != null && to != null && to != from) inp.onTie(from, to)
            }
            else -> Unit
        }
    }
    live.clear()
}

// ---- Drawing ----

private fun polyline(pts: List<Offset>) = Path().apply {
    if (pts.isEmpty()) return@apply
    moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
}

/** A smooth line through [pts] (mid-point quadratics), for finger-drawn pen marks. */
private fun smoothPath(pts: List<Offset>): Path = Path().apply {
    if (pts.isEmpty()) return@apply
    moveTo(pts[0].x, pts[0].y)
    if (pts.size > 2) {
        for (i in 1 until pts.size - 1) {
            val mid = (pts[i] + pts[i + 1]) / 2f
            quadraticTo(pts[i].x, pts[i].y, mid.x, mid.y)
        }
    }
    lineTo(pts.last().x, pts.last().y)
}

/** Draws a pen mark on a board [boardPx] wide, with its arrow head if it has one. [glow] marks it picked. */
private fun DrawScope.drawBoardMark(m: BoardMark, boardPx: Float, glow: Color? = null) {
    val pts = m.pts().map { Offset(it.x * boardPx, it.y * boardPx) }
    if (pts.size < 2) return
    val w = (m.width * boardPx / 360f).coerceAtLeast(0.5f) * if (glow != null) 4f else 1f
    val colour = glow?.copy(alpha = 0.35f) ?: Color(m.color)
    val style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = if (m.smooth) smoothPath(pts) else polyline(pts)
    if (m.closed) path.close()
    drawPath(path, colour, style = style)
    if (m.arrow) {
        val head = Board.arrowHead(m.points, m.width / 360f * 5f + 0.014f) ?: return
        val p = Path().apply {
            moveTo(head[0] * boardPx, head[1] * boardPx)
            lineTo(head[2] * boardPx, head[3] * boardPx)
            lineTo(head[4] * boardPx, head[5] * boardPx)
        }
        drawPath(p, colour, style = style)
    }
}

/**
 * Wool yarn along [pts]: a soft shadow on the paper, the red body, then the twist of its plies
 * (dark and light diagonal ridges) so it reads as yarn rather than a drawn line.
 */
private fun DrawScope.drawYarn(pts: List<Offset>, w: Float) {
    if (pts.size < 2 || w <= 0f) return
    val body = polyline(pts)
    // A soft shadow a little below and right of the yarn.
    val shadow = polyline(pts.map { it + Offset(w * 0.5f, w * 0.9f) })
    drawPath(shadow, Color.Black.copy(alpha = 0.18f), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(body, YARN, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Plies: short diagonal ridges every so often along the yarn.
    val dark = Path()
    val light = Path()
    val pitch = w * 1.25f
    var carry = 0f
    for (i in 0 until pts.size - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        val seg = (b - a).getDistance()
        if (seg <= 0f) continue
        val t = (b - a) / seg
        val n = Offset(-t.y, t.x)
        var d = carry
        while (d < seg) {
            val p = a + t * d
            val from = p - n * (w * 0.5f) - t * (w * 0.35f)
            val to = p + n * (w * 0.5f) + t * (w * 0.35f)
            dark.moveTo(from.x, from.y); dark.lineTo(to.x, to.y)
            val lf = from + t * (w * 0.4f)
            val lt = to + t * (w * 0.4f)
            light.moveTo(lf.x, lf.y); light.lineTo(lt.x, lt.y)
            d += pitch
        }
        carry = d - seg
    }
    drawPath(dark, Color(0xFF5E0F0B).copy(alpha = 0.6f), style = Stroke(w * 0.3f, cap = StrokeCap.Round))
    drawPath(light, Color(0xFFE87A6E).copy(alpha = 0.45f), style = Stroke(w * 0.22f, cap = StrokeCap.Round))
}

/** A clear push pin seen from above: shadow, glassy head, rim and a bright highlight. */
private fun DrawScope.drawPushPin(c: Offset, r: Float) {
    drawCircle(Color.Black.copy(alpha = 0.22f), r * 1.05f, c + Offset(r * 0.45f, r * 0.65f))
    drawCircle(Color.White.copy(alpha = 0.26f), r, c)
    drawCircle(Color.White.copy(alpha = 0.16f), r * 0.6f, c)
    drawCircle(Color.White.copy(alpha = 0.7f), r, c, style = Stroke(r * 0.16f))
    drawCircle(Color(0xFF8A8A8A).copy(alpha = 0.6f), r * 0.14f, c)
    drawCircle(Color.White.copy(alpha = 0.9f), r * 0.22f, c - Offset(r * 0.38f, r * 0.38f))
}

// ---- Items ----

@Composable
private fun CollageItemContent(
    item: CollageItem, ideas: List<Idea>, designs: List<Design>, board: Dp, depth: Int,
    tile: Float? = null, oldPrint: Boolean = false, grain: Boolean = true,
    /** Cropping in place: the whole photo shows faded around the frame, with corner handles (sized by this, 1 / zoom). */
    cropEdit: Float? = null,
    /** A sticky note reports the height its text needs (px). */
    onNoteFit: ((Float) -> Unit)? = null,
) {
    val tone = if (oldPrint) OLD_PRINT else null
    when (item.kind) {
        CollageKind.PHOTO -> {
            val bitmap = rememberStoredImage(item.ref)
            when {
                bitmap == null -> Box(Modifier.fillMaxWidth().aspectRatio(tile?.let { 1f / it } ?: 1f).background(Color.Black.copy(alpha = 0.08f)))
                else -> Box {
                    if (cropEdit != null) {
                        // The rest of the photo, faded, where it sits on the board.
                        Canvas(Modifier.matchParentSize()) {
                            val fw = size.width / (item.cropR - item.cropL).coerceAtLeast(0.01f)
                            val fh = size.height / (item.cropB - item.cropT).coerceAtLeast(0.01f)
                            drawImage(
                                bitmap, dstOffset = IntOffset((-item.cropL * fw).roundToInt(), (-item.cropT * fh).roundToInt()),
                                dstSize = IntSize(fw.roundToInt(), fh.roundToInt()), alpha = 0.35f, colorFilter = tone,
                            )
                        }
                    }
                    CroppedPhoto(bitmap, item, tone, aspect = tile?.let { 1f / it })
                    if (cropEdit != null) {
                        Canvas(Modifier.matchParentSize()) {
                            val k = cropEdit
                            drawRect(Color.White, style = Stroke(2.dp.toPx() * k))
                            for (i in 1..2) {
                                drawLine(Color.White.copy(alpha = 0.5f), Offset(size.width * i / 3f, 0f), Offset(size.width * i / 3f, size.height), 1.dp.toPx() * k)
                                drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, size.height * i / 3f), Offset(size.width, size.height * i / 3f), 1.dp.toPx() * k)
                            }
                            listOf(Offset.Zero, Offset(size.width, 0f), Offset(size.width, size.height), Offset(0f, size.height)).forEach { c ->
                                drawCircle(Color.Black.copy(alpha = 0.3f), 11.dp.toPx() * k, c + Offset(1.dp.toPx() * k, 1.5.dp.toPx() * k))
                                drawCircle(Color.White, 10.dp.toPx() * k, c)
                            }
                        }
                    }
                    if (item.pins.isNotEmpty() && tile == null) {
                        // Pinned spots show as small red dots on the board.
                        Canvas(Modifier.matchParentSize()) {
                            val cw = (item.cropR - item.cropL).coerceAtLeast(0.01f)
                            val ch = (item.cropB - item.cropT).coerceAtLeast(0.01f)
                            item.pins.forEach { p ->
                                val fx = (p.x - item.cropL) / cw
                                val fy = (p.y - item.cropT) / ch
                                if (fx !in 0f..1f || fy !in 0f..1f) return@forEach
                                val c = Offset(fx * size.width, fy * size.height)
                                drawCircle(YARN, size.width * 0.025f, c)
                                drawCircle(Color.White, size.width * 0.025f, c, style = Stroke(size.width * 0.006f))
                            }
                        }
                    }
                }
            }
        }
        CollageKind.IDEA -> {
            val idea = ideas.firstOrNull { it.id.toString() == item.ref }
            when {
                idea == null -> Box(Modifier.fillMaxWidth().aspectRatio(0.75f).background(Color.Black.copy(alpha = 0.08f)))
                // A collage on a collage is a square tile: its icon and name.
                idea.kind == IdeaKind.COLLAGE -> SubCollageTile(idea, board, item.w)
                else -> IdeaThumbnail(
                    idea, ideas, designs,
                    Modifier.fillMaxWidth().aspectRatio(
                        remember(idea.content) { StudioJson.pad(idea.content).let { it.padW / it.padH } },
                    ).border(0.5.dp, Color.Black.copy(alpha = 0.15f)),
                    depth = depth + 1,
                )
            }
        }
        CollageKind.DESIGN -> {
            val design = designs.firstOrNull { it.id.toString() == item.ref }
            Box(Modifier.fillMaxWidth().aspectRatio(0.75f).background(Color(0xFFFBF8F1)).border(0.5.dp, Color.Black.copy(alpha = 0.15f))) {
                if (design != null) DesignThumbnail(design, Modifier.fillMaxSize(), ink = Color(0xFF2B2B2B), background = Color(0xFFFBF8F1))
            }
        }
        CollageKind.TEXT -> StickyNote(item, board, grain, onNoteFit)
    }
}

/**
 * A sticky note on the board. Its text is sized for [CollageItem.textW] and its own text size, and
 * wraps to the note's width; the note is [CollageItem.noteH] tall or taller if the text needs it.
 */
@Composable
private fun StickyNote(item: CollageItem, board: Dp, grain: Boolean, onFit: ((Float) -> Unit)? = null) {
    val bg = Color(item.color)
    val ink = noteInk(item.color)
    val base = (item.textW / 0.3f).coerceIn(0.6f, 4f)
    val k = base * item.textSize
    val pad = board * 0.02f * base
    val padPx = with(LocalDensity.current) { pad.toPx() }
    Box(
        Modifier.fillMaxWidth().heightIn(min = board * item.noteH).background(bg)
            .then(if (grain) Modifier.drawBehind { drawGrain(0.9f) } else Modifier)
            .padding(pad),
    ) {
        Text(
            item.text.ifBlank { "Note" }, color = ink,
            fontSize = (board.value * 0.04f * k).coerceAtLeast(4f).sp, lineHeight = (board.value * 0.05f * k).coerceAtLeast(5f).sp,
            modifier = if (onFit != null) Modifier.onSizeChanged { onFit(it.height + 2 * padPx) } else Modifier,
        )
    }
}

/** A picked note's eight drag handles (corners and edge middles), sized by [k] (1 / zoom). */
@Composable
private fun NoteHandles(k: Float, color: Color, modifier: Modifier) {
    Canvas(modifier.testTag("note-handles")) {
        val w = size.width
        val h = size.height
        listOf(Offset(0f, 0f), Offset(w / 2, 0f), Offset(w, 0f), Offset(w, h / 2), Offset(w, h), Offset(w / 2, h), Offset(0f, h), Offset(0f, h / 2)).forEach { c ->
            drawCircle(Color.Black.copy(alpha = 0.3f), 8.dp.toPx() * k, c + Offset(1.dp.toPx() * k, 1.5.dp.toPx() * k))
            drawCircle(Color.White, 7.5.dp.toPx() * k, c)
            drawCircle(color, 5.dp.toPx() * k, c)
        }
    }
}

/** Another collage pinned up: a square card with a collage icon and its name. */
@Composable
private fun SubCollageTile(idea: Idea, board: Dp, w: Float) {
    val k = (w / 0.3f).coerceIn(0.5f, 4f)
    Column(
        Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFFFBF8F1)).border(0.5.dp, Color.Black.copy(alpha = 0.15f)).padding(board * 0.02f * k),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.Dashboard, null, tint = Color(0xFF3A3A3A), modifier = Modifier.size(board * 0.12f * k))
        Spacer(Modifier.height(board * 0.015f * k))
        Text(
            idea.title.ifBlank { "Collage" }, color = Color(0xFF2B2B2B), fontWeight = FontWeight.SemiBold,
            fontSize = (board.value * 0.035f * k).coerceAtLeast(4f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A photo showing only its crop; in a mosaic tile ([aspect] given) the crop is filled centre-out. */
@Composable
private fun CroppedPhoto(bitmap: ImageBitmap, item: CollageItem, tone: ColorFilter?, aspect: Float? = null, modifier: Modifier = Modifier) {
    val bw = bitmap.width.coerceAtLeast(1)
    val bh = bitmap.height.coerceAtLeast(1)
    var sx = (item.cropL * bw).roundToInt().coerceIn(0, bw - 1)
    var sy = (item.cropT * bh).roundToInt().coerceIn(0, bh - 1)
    var sw = ((item.cropR - item.cropL) * bw).roundToInt().coerceIn(1, bw - sx)
    var sh = ((item.cropB - item.cropT) * bh).roundToInt().coerceIn(1, bh - sy)
    val shown = aspect ?: (sw.toFloat() / sh)
    if (aspect != null) {
        // Trim the crop to the tile's shape, keeping its middle.
        val want = aspect
        if (sw.toFloat() / sh > want) {
            val nw = (sh * want).roundToInt().coerceAtLeast(1)
            sx += (sw - nw) / 2; sw = nw
        } else {
            val nh = (sw / want).roundToInt().coerceAtLeast(1)
            sy += (sh - nh) / 2; sh = nh
        }
    }
    Canvas(modifier.fillMaxWidth().aspectRatio(shown)) {
        drawImage(
            bitmap, srcOffset = IntOffset(sx, sy), srcSize = IntSize(sw, sh),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), colorFilter = tone,
        )
    }
}

// ---- The editor ----

private const val PREFS = "studio"
private const val PREF_VIEW = "collageViewMode"

/**
 * A collage editor: an endless board where photos, sketches, collages, designs and sticky notes
 * are pinned up, marked up with pen and arrows, tied with red yarn, and photos can line up in a
 * mosaic. One finger pans, two zoom; double-tap something to edit it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CollageEditor(draft: IdeaDraft, vm: IdeasViewModel, collections: List<String>, designs: List<Design>) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf<BoardPick?>(null) }
    var tool by rememberSaveable { mutableStateOf(BoardTool.NONE) }
    var ink by rememberSaveable { mutableStateOf(BOARD_PEN_COLOURS[0]) }
    var penWidth by rememberSaveable { mutableStateOf(BOARD_PEN_SIZES[1].second) }
    var straighten by rememberSaveable { mutableStateOf(true) }
    /** View mode: nothing moves, and a tap opens a photo, note, sketch or design large. Remembered. */
    var viewMode by remember { mutableStateOf(prefs.getBoolean(PREF_VIEW, false)) }
    fun setView(on: Boolean) {
        viewMode = on
        prefs.edit().putBoolean(PREF_VIEW, on).apply()
        if (on) { pick = null; tool = BoardTool.NONE }
    }
    var addOpen by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<IdeaKind?>(null) }
    var pickingDesign by remember { mutableStateOf(false) }
    var noteEditing by remember { mutableStateOf<CollageItem?>(null) }
    /** The photo being cropped in place on the board. */
    var cropId by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf<CollageItem?>(null) }
    var pendingPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var zoom by remember(draft.idea.id) { mutableStateOf(1f) }
    var pan by remember(draft.idea.id) { mutableStateOf(Offset.Zero) }
    var fitted by remember(draft.idea.id) { mutableStateOf(false) }
    val heights = remember(draft.idea.id) { mutableMapOf<String, Float>() }
    val collage = draft.collage
    // Drop a pick that no longer exists (undo, delete).
    val livePick = when (val p = pick) {
        is BoardPick.Item -> p.takeIf { collage.items.any { it.id == p.id } }
        is BoardPick.Mark -> p.takeIf { p.index in collage.marks.indices }
        is BoardPick.Yarn -> p.takeIf { p.index in collage.links.indices }
        null -> null
    }
    val pickedItem = (livePick as? BoardPick.Item)?.let { p -> collage.items.firstOrNull { it.id == p.id } }
    val cropItem = pickedItem?.takeIf { it.id == cropId && it.kind == CollageKind.PHOTO && !(it.inMosaic && collage.mosaic.on) }
    val cropBitmap = rememberStoredImage(cropItem?.ref)
    val cropAspect = cropBitmap?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 1f
    /** The board's size on screen in px (width, height), so new things land in view. */
    val viewPx = remember { floatArrayOf(1f, 1f) }

    fun centre(): Pt {
        val vw = viewPx[0].coerceAtLeast(1f)
        return Pt((vw * 0.5f - pan.x) / zoom / vw, (viewPx[1] * 0.45f - pan.y) / zoom / vw)
    }
    fun fit() {
        val (z, p) = Board.fit(collage, heights, viewPx[0], viewPx[1])
        zoom = z; pan = Offset(p.x, p.y)
    }
    fun add(kind: CollageKind, ref: String = "", text: String = "", w: Float = 0.42f, color: Long = 0xFFF3E3A6, textSize: Float = 1f) {
        val n = collage.items.size
        val c = centre()
        val item = CollageItem(
            id = UUID.randomUUID().toString(), kind = kind, ref = ref, text = text,
            x = c.x - w / 2 + (n % 5 - 2) * 0.04f, y = c.y - w / 2 + (n % 4 - 1.5f) * 0.04f, w = w,
            rot = listOf(-4f, 3f, -2f, 5f, 0f)[n % 5], color = color, textSize = textSize,
            inMosaic = kind == CollageKind.PHOTO && collage.mosaic.on,
        )
        vm.changeCollage { it.copy(items = it.items + item) }
        pick = BoardPick.Item(item.id)
    }

    val camera = rememberPhotoSource { file -> add(CollageKind.PHOTO, ref = file) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val files = uris.mapNotNull { importImage(context, it) }
            if (files.size == 1) add(CollageKind.PHOTO, ref = files.single())
            else if (files.isNotEmpty()) pendingPhotos = files
        }
    }

    Surface(Modifier.fillMaxSize().testTag(TAG_COLLAGE), color = cs.surface) {
        Column(Modifier.fillMaxSize()) {
            IdeaHeader(draft, vm, collections, what = "collage")
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val dens = LocalDensity.current
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    viewPx[0] = with(dens) { maxWidth.toPx() }
                    viewPx[1] = with(dens) { maxHeight.toPx() }
                    // Open centred, with everything fitted in the frame.
                    LaunchedEffect(draft.idea.id) {
                        if (!fitted) { fit(); fitted = true }
                    }
                    CollageView(
                        collage, ideas, designs, Modifier.fillMaxSize(),
                        input = BoardInput(
                            zoom = zoom, pan = pan, pick = livePick, tool = tool, ink = ink, width = penWidth, straighten = straighten,
                            viewOnly = viewMode, heights = heights,
                            onView = { z, p -> zoom = z; pan = p },
                            onPick = { pick = it; cropId = null; if (it != null) addOpen = false },
                            onOpen = { opened = it },
                            onGestureStart = vm::checkpoint,
                            onMoveItem = { vm.updateItem(it) },
                            onMoveMosaic = { dx, dy, scale ->
                                vm.changeCollage(record = false) { c ->
                                    c.copy(mosaic = c.mosaic.copy(x = c.mosaic.x + dx, y = c.mosaic.y + dy, w = (c.mosaic.w * scale).coerceIn(0.2f, 6f)))
                                }
                            },
                            onMoveMark = { i, dx, dy -> vm.changeCollage(record = false) { Board.moveMark(it, i, dx, dy) } },
                            onMark = { m -> vm.changeCollage { it.copy(marks = it.marks + m) } },
                            onRub = { x, y, r -> vm.changeCollage(record = false) { Board.rub(it, x, y, r) } },
                            onTie = { a, b -> vm.changeCollage { Board.toggleLink(it, a, b) } },
                            cropId = cropItem?.id,
                            cropAspect = cropAspect,
                            onCrop = { vm.updateItem(it) },
                        ),
                    )
                }
                Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val hint = when {
                        viewMode -> null
                        tool == BoardTool.PEN -> "Pen · two fingers move · Done"
                        tool == BoardTool.ARROW -> "Arrow · two fingers move · Done"
                        tool == BoardTool.YARN -> "Drag from one thing to another · Done"
                        tool == BoardTool.ERASER -> "Rub out pen, arrows, yarn · Done"
                        cropItem != null -> "Crop · drag corners, slide the photo · Done"
                        livePick is BoardPick.Mark -> "Drag to move it"
                        else -> null
                    }
                    if (hint != null) {
                        BoardChip(hint, if (tool == BoardTool.NONE) cs.inverseSurface else YARN, if (tool == BoardTool.NONE) cs.inverseOnSurface else Color.White, "collage-tool-done") {
                            tool = BoardTool.NONE
                            cropId = null
                        }
                    }
                    BoardChip("${(zoom * 100).roundToInt()}% · Fit", cs.inverseSurface.copy(alpha = 0.85f), cs.inverseOnSurface, "collage-view-reset") { fit() }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!viewMode) {
                    // Add: + opens small squares to its left.
                    ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                        if (addOpen) {
                            AddSquare(Icons.Filled.PhotoLibrary, "Photos", "add-photos") { addOpen = false; runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
                            AddSquare(Icons.Filled.PhotoCamera, "Camera", "add-camera") { addOpen = false; camera.camera() }
                            AddSquare(Icons.Filled.Brush, "Sketch", "add-sketch") { addOpen = false; picking = IdeaKind.SKETCH }
                            AddSquare(Icons.Filled.Dashboard, "Collage", "add-collage") { addOpen = false; picking = IdeaKind.COLLAGE }
                            AddSquare(Icons.Filled.Checkroom, "Design", "add-design") { addOpen = false; pickingDesign = true }
                            AddSquare(Icons.Filled.TextFields, "Note", "add-note") { addOpen = false; noteEditing = CollageItem(id = "", kind = CollageKind.TEXT, w = 0.3f) }
                        }
                        ToolButton(if (addOpen) Icons.Filled.Close else Icons.Filled.Add, "Add to the board", "collage-add", selected = addOpen) { addOpen = !addOpen }
                    }
                    // Marking: pen, arrow or yarn, picked from squares beside it.
                    val marking = tool == BoardTool.PEN || tool == BoardTool.ARROW || tool == BoardTool.YARN
                    ToolGroup(cs.errorContainer, cs.onErrorContainer) {
                        ToolButton(Icons.Filled.Draw, "Mark up", "collage-mark", selected = marking, accent = Color(ink)) {
                            tool = if (marking) BoardTool.NONE else BoardTool.PEN
                            pick = null; addOpen = false
                        }
                        if (marking) {
                            AddSquare(Icons.Filled.Draw, "Pen", "mark-pen", on = tool == BoardTool.PEN) { tool = BoardTool.PEN }
                            AddSquare(Icons.Filled.East, "Arrow", "mark-arrow", on = tool == BoardTool.ARROW) { tool = BoardTool.ARROW }
                            AddSquare(Icons.Filled.Timeline, "Yarn", "mark-yarn", on = tool == BoardTool.YARN) { tool = BoardTool.YARN }
                            ToolButton(Icons.Filled.Straighten, if (straighten) "Auto-straighten on" else "Auto-straighten off", "mark-straighten", selected = straighten) { straighten = !straighten }
                            ToolPopup(Icons.Filled.Palette, "Ink", "mark-ink", accent = Color(ink)) { _ ->
                                PopupSection("Colour") { ColourDots(BOARD_PEN_COLOURS, ink, "pen-colour") { ink = it } }
                                PopupSection("Size") { SizeDots(BOARD_PEN_SIZES, penWidth, Color(ink), "pen-size") { penWidth = it } }
                                ToggleRow("Auto-straighten", "Straight runs become lines, loops close", straighten, "pen-straighten") { straighten = it }
                            }
                        }
                        ToolButton(Icons.Filled.AutoFixNormal, "Eraser: pen smudges away, arrows and yarn go whole", "collage-eraser", selected = tool == BoardTool.ERASER) {
                            tool = if (tool == BoardTool.ERASER) BoardTool.NONE else BoardTool.ERASER
                            pick = null; addOpen = false
                        }
                    }
                    // What's picked: its own small tools.
                    if (livePick != null) {
                        ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                            if (cropItem != null) {
                                // Crop shapes, then Done.
                                listOf("Free" to null, "Square" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f).forEach { (label, ratio) ->
                                    AddSquare(Icons.Filled.Crop, label, "crop-${label.replace(":", "x").lowercase()}") {
                                        vm.updateItem(Board.cropShape(cropItem, cropAspect, ratio), record = true)
                                    }
                                }
                                ToolButton(Icons.Filled.Check, "Done cropping", "crop-done") { cropId = null }
                            } else {
                                PickTools(
                                    livePick, pickedItem, collage, vm,
                                    onCrop = { cropId = it.id; tool = BoardTool.NONE }, onNote = { noteEditing = it }, onOpen = { opened = it },
                                    onDone = { pick = null },
                                )
                            }
                        }
                    }
                }
                // The board: paper, mosaic, view mode, undo and redo.
                ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                    if (!viewMode) {
                        val desk = rememberDesk()
                        ToolPopup(Icons.Filled.Palette, "Board", "collage-paper", accent = collage.paper?.let { Color(it) } ?: desk.paper) { _ ->
                            ToggleRow("Desk paper", "Match the Designs desk (set from the tab bar)", collage.paper == null, "board-desk") { on ->
                                vm.changeCollage { it.copy(paper = if (on) null else 0xFFF6EFDF) }
                            }
                            PopupSection("Own paper") {
                                ColourDots(BOARD_PAPERS.map { it.second }, collage.paper, "board") { c -> vm.changeCollage { it.copy(paper = c) } }
                            }
                            PopupSection("Grid") {
                                val grids = listOf("Desk") + DeskGrid.entries.map { it.label }
                                ChoiceChips(grids, (collage.grid ?: -1) + 1, "board-grid") { i -> vm.changeCollage { it.copy(grid = if (i == 0) null else i - 1) } }
                            }
                            ToggleRow("Old print photos", "A warm, faded paper tone on photos", collage.oldPrint, "board-old-print") { on -> vm.changeCollage { it.copy(oldPrint = on) } }
                        }
                        ToolPopup(Icons.Filled.GridView, "Photo grid", "collage-mosaic", selected = collage.mosaic.on) { _ ->
                            MosaicSettings(collage, vm)
                        }
                    }
                    ToolButton(Icons.Filled.Visibility, if (viewMode) "Back to editing" else "View mode: tap to see things large", if (viewMode) "collage-edit-mode" else "collage-view-mode", selected = viewMode) {
                        setView(!viewMode)
                    }
                    if (!viewMode) {
                        ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", "collage-undo", enabled = draft.canUndo) { vm.undo() }
                        ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", "collage-redo", enabled = draft.canRedo) { vm.redo() }
                    }
                }
            }
            if (collage.isEmpty) {
                Text(
                    "Tap + to add photos, sketches, collages, designs and notes. One finger moves around, two fingers zoom; double-tap something to edit it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).navigationBarsPadding(),
                )
            }
        }
    }

    opened?.let { item ->
        // Follow the saved item so pins added in the viewer show straight away.
        val live = collage.items.firstOrNull { it.id == item.id } ?: item
        CollageItemViewer(live, ideas, designs, onChange = { vm.updateItem(it, record = true) }) { opened = null }
    }
    picking?.let { kind ->
        PickerDialog(
            title = if (kind == IdeaKind.SKETCH) "Add a sketch" else "Add a collage",
            entries = ideas.filter { it.id != draft.idea.id && it.kind == kind }.map { it.id to it.title.ifBlank { if (it.kind == IdeaKind.SKETCH) "Sketch" else "Collage" } },
            empty = if (kind == IdeaKind.SKETCH) "No sketches yet. Make one from the Sketch board's + button." else "No other collages yet.",
            onPick = { id -> add(CollageKind.IDEA, ref = id.toString(), w = if (kind == IdeaKind.COLLAGE) 0.26f else 0.34f) },
            onDismiss = { picking = null },
        )
    }
    if (pickingDesign) {
        PickerDialog(
            title = "Add a design",
            entries = designs.map { it.id to it.name.ifBlank { "Untitled design" } },
            empty = "No designs yet.",
            onPick = { id -> add(CollageKind.DESIGN, ref = id.toString(), w = 0.34f) },
            onDismiss = { pickingDesign = false },
        )
    }
    noteEditing?.let { item ->
        NotepadDialog(
            item,
            onDone = { edited ->
                if (item.id.isEmpty()) add(CollageKind.TEXT, text = edited.text, w = edited.w, color = edited.color, textSize = edited.textSize)
                else vm.updateItem(edited, record = true)
            },
            onDismiss = { noteEditing = null },
        )
    }
    if (pendingPhotos.isNotEmpty()) {
        PhotoLayoutDialog(
            pendingPhotos.size,
            onDone = { grid ->
                val c = centre()
                vm.changeCollage { Board.addPhotos(it, pendingPhotos, c.x, c.y, grid) { UUID.randomUUID().toString() } }
                pendingPhotos = emptyList()
            },
            onDismiss = { pendingPhotos = emptyList() },
        )
    }
}

/** A small square button with a label, for the + and mark-up rows. */
@Composable
private fun AddSquare(icon: ImageVector, label: String, tag: String, on: Boolean = false, onClick: () -> Unit) {
    val tint = LocalContentColor.current
    Column(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) tint.copy(alpha = 0.22f) else tint.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Text(label, fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1, color = tint)
    }
}

/** The picked thing's own tools, in the task bar beside the others. */
@Composable
private fun PickTools(
    pick: BoardPick,
    item: CollageItem?,
    collage: Collage,
    vm: IdeasViewModel,
    onCrop: (CollageItem) -> Unit,
    onNote: (CollageItem) -> Unit,
    onOpen: (CollageItem) -> Unit,
    onDone: () -> Unit,
) {
    when (pick) {
        is BoardPick.Item -> {
            if (item == null) return
            when (item.kind) {
                CollageKind.PHOTO -> {
                    if (!(item.inMosaic && collage.mosaic.on)) ToolButton(Icons.Filled.Crop, "Crop in place", "picked-crop") { onCrop(item) }
                    ToolButton(Icons.Filled.PushPin, "Open large and pin notes", "picked-open") { onOpen(item) }
                }
                CollageKind.TEXT -> {
                    ToolButton(Icons.Filled.Edit, "Edit note", "picked-edit") { onNote(item) }
                }
                CollageKind.IDEA -> {
                    val idea = item.ref.toLongOrNull()
                    ToolButton(Icons.Filled.ZoomOutMap, "Open", "picked-open") {
                        val target = vm.ideas.value.firstOrNull { it.id == idea }
                        if (target?.kind == IdeaKind.COLLAGE) vm.openIdea(target.id) else onOpen(item)
                    }
                }
                CollageKind.DESIGN -> ToolButton(Icons.Filled.ZoomOutMap, "Open large", "picked-open") { onOpen(item) }
            }
            ToolPopup(Icons.Filled.Layers, "Layer and turn", "collage-selected") { _ ->
                val inGrid = item.inMosaic && collage.mosaic.on && item.kind == CollageKind.PHOTO
                ActionRow(Icons.Filled.FlipToFront, if (inGrid) "Move to the end" else "Bring to front", "collage-front") {
                    vm.changeCollage { c -> c.copy(items = c.items.filter { it.id != item.id } + item) }
                }
                ActionRow(Icons.Filled.ArrowUpward, "Forward one", "collage-forward") { vm.changeCollage { Board.restack(it, item.id, 1) } }
                ActionRow(Icons.Filled.ArrowDownward, "Back one", "collage-backward") { vm.changeCollage { Board.restack(it, item.id, -1) } }
                ActionRow(Icons.Filled.FlipToBack, if (inGrid) "Move to the start" else "Send to back", "collage-back") {
                    vm.changeCollage { c -> c.copy(items = listOf(item) + c.items.filter { it.id != item.id }) }
                }
                if (!inGrid) {
                    ActionRow(Icons.Filled.RestartAlt, "Straighten (turn to 0°)", "collage-straight", enabled = item.rot != 0f) {
                        vm.updateItem(item.copy(rot = 0f), record = true)
                    }
                }
                if (item.kind == CollageKind.PHOTO && collage.mosaic.on) {
                    ToggleRow("In the photo grid", "Off lets it sit anywhere", item.inMosaic, "collage-in-mosaic") { on ->
                        vm.updateItem(item.copy(inMosaic = on, rot = 0f), record = true)
                    }
                }
            }
            if (item.inMosaic && collage.mosaic.on && item.kind == CollageKind.PHOTO) {
                ToolPopup(Icons.Filled.GridView, "Photo grid", "picked-grid") { _ -> MosaicSettings(collage, vm) }
            }
            ToolButton(Icons.Filled.Delete, "Remove from board", "collage-remove") {
                vm.changeCollage { Board.remove(it, item.id) }
                onDone()
            }
        }
        is BoardPick.Mark -> ToolButton(Icons.Filled.Delete, "Delete mark", "picked-mark-delete") {
            vm.changeCollage { c -> c.copy(marks = c.marks.filterIndexed { i, _ -> i != pick.index }) }
            onDone()
        }
        is BoardPick.Yarn -> ToolButton(Icons.Filled.ContentCut, "Cut yarn", "picked-yarn-cut") {
            vm.changeCollage { c -> c.copy(links = c.links.filterIndexed { i, _ -> i != pick.index }) }
            onDone()
        }
    }
    ToolButton(Icons.Filled.Check, "Done", "picked-done") { onDone() }
}

/** Photo grid settings: on/off, columns, gap and tile shape. */
@Composable
private fun MosaicSettings(collage: Collage, vm: IdeasViewModel) {
    val m = collage.mosaic
    ToggleRow("Photo grid", "Photos line up in a grid; drag a picked one to move the whole grid", m.on, "collage-mosaic-on") { on ->
        vm.changeCollage { Board.setMosaic(it, on) }
    }
    PopupSection("Columns") {
        val cols = listOf(2, 3, 4, 5, 6)
        ChoiceChips(cols.map { "$it" }, cols.indexOf(m.columns), "collage-mosaic-cols") { i ->
            vm.changeCollage { c -> Board.setMosaic(c, true).let { it.copy(mosaic = it.mosaic.copy(columns = cols[i])) } }
        }
    }
    PopupSection("Gap") {
        val gaps = listOf("None" to 0f, "Thin" to 0.01f, "Wide" to 0.03f)
        ChoiceChips(gaps.map { it.first }, gaps.indexOfFirst { it.second == m.gap }, "collage-mosaic-gap") { i ->
            vm.changeCollage { c -> Board.setMosaic(c, true).let { it.copy(mosaic = it.mosaic.copy(gap = gaps[i].second)) } }
        }
    }
    PopupSection("Tiles") {
        val shapes = listOf("Square" to 1f, "Tall" to 4f / 3f, "Wide" to 3f / 4f)
        ChoiceChips(shapes.map { it.first }, shapes.indexOfFirst { it.second == m.shape }, "collage-mosaic-shape") { i ->
            vm.changeCollage { c -> Board.setMosaic(c, true).let { it.copy(mosaic = it.mosaic.copy(shape = shapes[i].second)) } }
        }
    }
}

/** A small pill button over the board. */
@Composable
private fun BoardChip(text: String, bg: Color, fg: Color, tag: String, onClick: () -> Unit) {
    Text(
        text, color = fg, style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp).testTag(tag),
    )
}

// ---- Dialogs ----

/** After picking several photos: lay them out in a grid (columns, gap, tiles, size) or loose. */
@Composable
private fun PhotoLayoutDialog(count: Int, onDone: (Mosaic?) -> Unit, onDismiss: () -> Unit) {
    var grid by remember { mutableStateOf(true) }
    var cols by remember { mutableStateOf(if (count <= 4) 2 else 3) }
    var gap by remember { mutableStateOf(0.01f) }
    var shape by remember { mutableStateOf(1f) }
    var width by remember { mutableStateOf(0.9f) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $count photos") },
        text = {
            Column(Modifier.testTag("photo-layout")) {
                ChoiceChips(listOf("Grid", "Loose"), if (grid) 0 else 1, "layout-kind") { grid = it == 0 }
                if (grid) {
                    Spacer(Modifier.height(8.dp))
                    Text("Columns", style = MaterialTheme.typography.labelMedium)
                    val colOptions = listOf(2, 3, 4, 5, 6)
                    ChoiceChips(colOptions.map { "$it" }, colOptions.indexOf(cols), "layout-cols") { cols = colOptions[it] }
                    Text("Gap", style = MaterialTheme.typography.labelMedium)
                    val gaps = listOf("None" to 0f, "Thin" to 0.01f, "Wide" to 0.03f)
                    ChoiceChips(gaps.map { it.first }, gaps.indexOfFirst { it.second == gap }, "layout-gap") { gap = gaps[it].second }
                    Text("Tiles", style = MaterialTheme.typography.labelMedium)
                    val shapes = listOf("Square" to 1f, "Tall" to 4f / 3f, "Wide" to 3f / 4f)
                    ChoiceChips(shapes.map { it.first }, shapes.indexOfFirst { it.second == shape }, "layout-shape") { shape = shapes[it].second }
                    Text("Size", style = MaterialTheme.typography.labelMedium)
                    val sizes = listOf("Small" to 0.6f, "Medium" to 0.9f, "Large" to 1.4f)
                    ChoiceChips(sizes.map { it.first }, sizes.indexOfFirst { it.second == width }, "layout-size") { width = sizes[it].second }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDone(if (grid) Mosaic(on = true, columns = cols, gap = gap, shape = shape, w = width) else null)
            }, modifier = Modifier.testTag("layout-add")) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Bullet styles for the notepad: each line starting with one of these is a list line. */
private val LIST_MARKS = listOf("• ", "☐ ", "☑ ")

/** Adds or removes [mark] at the start of every line the selection touches. */
private fun toggleList(v: TextFieldValue, mark: String): TextFieldValue {
    val text = v.text
    val start = text.lastIndexOf('\n', (v.selection.min - 1).coerceAtLeast(-1)).let { if (it < 0) 0 else it + 1 }
    val endNl = text.indexOf('\n', v.selection.max).let { if (it < 0) text.length else it }
    val lines = text.substring(start, endNl).split('\n')
    val allHave = lines.all { it.startsWith(mark) }
    val changed = lines.joinToString("\n") { line ->
        val bare = LIST_MARKS.fold(line) { l, m -> l.removePrefix(m) }.let { l -> l.replace(Regex("^\\d+\\. "), "") }
        if (allHave) bare else mark + bare
    }
    val out = text.substring(0, start) + changed + text.substring(endNl)
    val cursor = (start + changed.length).coerceAtMost(out.length)
    return TextFieldValue(out, TextRange(cursor))
}

/** Numbers every line the selection touches (1. 2. 3.), or takes the numbers off. */
private fun toggleNumbers(v: TextFieldValue): TextFieldValue {
    val text = v.text
    val start = text.lastIndexOf('\n', (v.selection.min - 1).coerceAtLeast(-1)).let { if (it < 0) 0 else it + 1 }
    val endNl = text.indexOf('\n', v.selection.max).let { if (it < 0) text.length else it }
    val lines = text.substring(start, endNl).split('\n')
    val numbered = Regex("^\\d+\\. ")
    val allHave = lines.all { numbered.containsMatchIn(it) }
    val changed = lines.mapIndexed { i, line ->
        val bare = LIST_MARKS.fold(line.replace(numbered, "")) { l, m -> l.removePrefix(m) }
        if (allHave) bare else "${i + 1}. $bare"
    }.joinToString("\n")
    val out = text.substring(0, start) + changed + text.substring(endNl)
    return TextFieldValue(out, TextRange((start + changed.length).coerceAtMost(out.length)))
}

/** When Enter is typed on a list line, the new line carries on the list (an empty list line ends it). */
private fun continueList(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    if (new.text.length != old.text.length + 1) return new
    val at = new.selection.min - 1
    if (at < 0 || new.text.getOrNull(at) != '\n') return new
    val lineStart = new.text.lastIndexOf('\n', at - 1).let { if (it < 0) 0 else it + 1 }
    val line = new.text.substring(lineStart, at)
    val number = Regex("^(\\d+)\\. ").find(line)
    val mark = LIST_MARKS.firstOrNull { line.startsWith(it) }?.let { if (it == "☑ ") "☐ " else it }
        ?: number?.let { "${it.groupValues[1].toInt() + 1}. " }
        ?: return new
    val prefixLen = if (number != null) number.value.length else 2
    if (line.length <= prefixLen) {
        // An empty list line: Enter ends the list.
        val out = new.text.removeRange(lineStart, at + 1)
        return TextFieldValue(out, TextRange(lineStart))
    }
    val out = new.text.substring(0, at + 1) + mark + new.text.substring(at + 1)
    return TextFieldValue(out, TextRange(at + 1 + mark.length))
}

/**
 * A sticky note opened like a notepad: write with bullets, checkboxes or numbers, and set the
 * note's colour, size and text size.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotepadDialog(item: CollageItem, onDone: (CollageItem) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(item.text, TextRange(item.text.length))) }
    var color by remember { mutableStateOf(item.color) }
    var w by remember { mutableStateOf(item.w) }
    var sized by remember { mutableStateOf(false) }
    var textSize by remember { mutableStateOf(item.textSize) }
    val ink = noteInk(color)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).testTag("notepad"), shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (item.id.isEmpty()) "New note" else "Note", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onDone(
                        // A preset size starts the note fresh; otherwise the shape from its handles stays.
                        if (sized) item.copy(text = value.text, color = color, w = w, h = 0f, fontW = 0f, textSize = textSize)
                        else item.copy(text = value.text, color = color, textSize = textSize),
                    ); onDismiss() }, modifier = Modifier.testTag("notepad-done")) { Text("Done") }
                }
                // List tools.
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = false, onClick = { value = toggleList(value, "• ") }, label = { Text("• List") }, modifier = Modifier.testTag("notepad-bullets"))
                    FilterChip(selected = false, onClick = { value = toggleList(value, "☐ ") }, label = { Text("☐ Checks") }, modifier = Modifier.testTag("notepad-checks"))
                    FilterChip(selected = false, onClick = { value = toggleNumbers(value) }, label = { Text("1. Numbers") }, modifier = Modifier.testTag("notepad-numbers"))
                }
                Box(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 180.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color(color)).drawBehind { drawGrain(0.9f) }.padding(14.dp),
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = value,
                        onValueChange = { value = continueList(value, it) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontSize = (16f * textSize).sp, lineHeight = (22f * textSize).sp),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(ink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).testTag("notepad-text"),
                        decorationBox = { inner ->
                            if (value.text.isEmpty()) Text("Fabric, a detail, a measurement…", color = ink.copy(alpha = 0.45f), fontSize = (16f * textSize).sp)
                            inner()
                        },
                    )
                }
                PopupSection("Colour") { ColourDots(NOTE_COLOURS, color, "note-colour") { color = it } }
                PopupSection("Note size") {
                    ChoiceChips(NOTE_SIZES.map { it.first }, if (item.h > 0f && !sized) -1 else NOTE_SIZES.indexOfFirst { it.second == w }, "note-size") { w = NOTE_SIZES[it].second; sized = true }
                    if (item.id.isNotEmpty()) {
                        Text("Or drag the dots round a picked note to any shape.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                PopupSection("Text size") {
                    ChoiceChips(TEXT_SIZES.map { it.first }, TEXT_SIZES.indexOfFirst { it.second == textSize }, "note-text-size") { textSize = TEXT_SIZES[it].second }
                }
            }
        }
    }
}

/** One collage item full screen: a photo you can pinch to zoom and pin notes on, a big sticky note, a sketch or a design. */
@Composable
private fun CollageItemViewer(item: CollageItem, ideas: List<Idea>, designs: List<Design>, onChange: (CollageItem) -> Unit, onClose: () -> Unit) {
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var pinning by remember { mutableStateOf(false) }
    var openPin by remember { mutableStateOf<Int?>(null) }
    var newPinAt by remember { mutableStateOf<Offset?>(null) }
    var editPin by remember { mutableStateOf<Int?>(null) }
    val current by rememberUpdatedState(item)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize().testTag("collage-viewer"), color = Color(0xFF151515), contentColor = Color.White) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                BoxWithConstraints(
                    Modifier.fillMaxSize().padding(16.dp)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, move, scale, _ ->
                                zoom = (zoom * scale).coerceIn(1f, 6f)
                                pan = if (zoom == 1f) Offset.Zero else pan + move
                            }
                        }
                        .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = 1f; pan = Offset.Zero }) },
                    contentAlignment = Alignment.Center,
                ) {
                    val big = minOf(maxWidth, maxHeight)
                    val maxW = maxWidth
                    val maxH = maxHeight
                    Box(Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }, contentAlignment = Alignment.Center) {
                        when (item.kind) {
                            CollageKind.PHOTO -> {
                                val bitmap = rememberStoredImage(item.ref)
                                val aspect = bitmap?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 1f
                                val w = if (maxW / maxH > aspect) maxH * aspect else maxW
                                val h = w / aspect
                                Box(
                                    Modifier.size(w, h).pointerInput(pinning) {
                                        detectTapGestures { at ->
                                            if (pinning) newPinAt = Offset(at.x / size.width, at.y / size.height) else openPin = null
                                        }
                                    },
                                ) {
                                    if (bitmap != null) Image(bitmap, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                    item.pins.forEachIndexed { i, pin ->
                                        Box(
                                            Modifier
                                                .offset(w * pin.x - 14.dp, h * pin.y - 14.dp)
                                                .size(28.dp)
                                                .background(if (openPin == i) MaterialTheme.colorScheme.primary else YARN, CircleShape)
                                                .border(2.dp, Color.White, CircleShape)
                                                .clickable { openPin = if (openPin == i) null else i }
                                                .testTag("collage-pin-$i"),
                                            contentAlignment = Alignment.Center,
                                        ) { Text("${i + 1}", color = Color.White, style = MaterialTheme.typography.labelMedium) }
                                    }
                                }
                            }
                            CollageKind.TEXT -> {
                                Box(Modifier.width(big).heightIn(min = big * 0.8f).background(Color(item.color)).padding(24.dp)) {
                                    Text(
                                        item.text.ifBlank { "Note" }, color = noteInk(item.color),
                                        style = MaterialTheme.typography.headlineSmall.let { s -> s.copy(fontSize = s.fontSize * item.textSize, lineHeight = s.lineHeight * item.textSize) },
                                    )
                                }
                            }
                            CollageKind.IDEA, CollageKind.DESIGN -> Box(Modifier.width(big)) {
                                CollageItemContent(item.copy(w = 1f), ideas, designs, big, depth = 0)
                            }
                        }
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).testTag("collage-viewer-close")) {
                    Icon(Icons.Filled.Close, "Close", tint = Color.White)
                }
                if (item.kind == CollageKind.PHOTO) {
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        openPin?.let { i -> item.pins.getOrNull(i) }?.let { pin ->
                            val i = openPin!!
                            Row(
                                Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)).padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${i + 1}. ${pin.text}", modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                                TextButton(onClick = { editPin = i }) { Text("Edit", color = Color.White) }
                                IconButton(onClick = { onChange(current.copy(pins = current.pins.filterIndexed { j, _ -> j != i })); openPin = null }) {
                                    Icon(Icons.Filled.Delete, "Remove pin", tint = Color.White)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(if (pinning) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f))
                                .clickable { pinning = !pinning; openPin = null }.padding(horizontal = 16.dp, vertical = 8.dp).testTag("collage-pin-mode"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.PushPin, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (pinning) "Tap a spot to pin a note · Done" else "Pin a note", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
    newPinAt?.let { at ->
        TextPrompt("Pin a note", "Rivet here, fade this seam…", "", singleLine = false, onDone = { text ->
            if (text.isNotBlank()) onChange(current.copy(pins = current.pins + com.boro.notes.studio.CollagePin(at.x, at.y, text.trim())))
        }, onDismiss = { newPinAt = null })
    }
    editPin?.let { i ->
        TextPrompt("Edit note", "", current.pins.getOrNull(i)?.text.orEmpty(), singleLine = false, onDone = { text ->
            onChange(current.copy(pins = current.pins.mapIndexed { j, p -> if (j == i) p.copy(text = text.trim()) else p }))
        }, onDismiss = { editPin = null })
    }
}

package com.boro.notes.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.boro.notes.notes.DrawingBlock
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.InkStroke
import com.boro.notes.notes.PhotoCrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

const val TAG_NOTE_IMAGE = "noteImage"
const val TAG_NOTE_DRAWING = "noteDrawing"
const val TAG_IMAGE_RESIZE = "imageResize"

/** Ink colours for drawings: graphite, indigo, rust, sage, ochre, plum, red, white. */
val INK_COLORS = listOf(
    0xFF2B2B2B, 0xFF2E4A7D, 0xFFB5562B, 0xFF5E8259, 0xFFC08A1E, 0xFF7A3E6E, 0xFFD32F2F, 0xFFFFFFFF,
)

private fun imagesDir(context: Context) = File(context.filesDir, "images").apply { mkdirs() }

/**
 * Copies a picked photo into the app (scaled to at most 2048 px, JPEG) so notes keep it even if the
 * original is deleted. Returns the stored file name, or null if it couldn't be read.
 */
suspend fun importImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null
        // Cameras save photos sideways and note the turn in EXIF; bake it in so the photo stands upright.
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val bitmap = upright(decoded, orientation)
        val name = "${UUID.randomUUID()}.jpg"
        File(imagesDir(context), name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        name
    }.getOrNull()
}

private fun upright(b: Bitmap, orientation: Int): Bitmap {
    val m = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
        else -> return b
    }
    return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
}

/** Saves a copy of a stored photo turned a quarter ([clockwise] or not). Returns the new file name. */
suspend fun rotateStoredImage(context: Context, name: String, clockwise: Boolean): String? = withContext(Dispatchers.IO) {
    runCatching {
        val src = BitmapFactory.decodeFile(File(imagesDir(context), name).path) ?: return@runCatching null
        val turned = Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(if (clockwise) 90f else -90f) }, true)
        val out = "${UUID.randomUUID()}.jpg"
        File(imagesDir(context), out).outputStream().use { turned.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        out
    }.getOrNull()
}

/** Removes a stored photo file nothing points at any more. */
fun deleteStoredImage(context: Context, name: String) {
    runCatching { File(imagesDir(context), name).delete() }
}

internal fun loadImage(context: Context, name: String): ImageBitmap? = runCatching {
    val file = File(imagesDir(context), name)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()

/** A stored photo cut down to [crop] (null = all of it). */
internal fun loadPhoto(context: Context, name: String, crop: PhotoCrop?): ImageBitmap? {
    val whole = loadImage(context, name) ?: return null
    if (crop == null || crop.whole) return whole
    return runCatching {
        val b = whole.asAndroidBitmap()
        val x = (crop.l * b.width).roundToInt().coerceIn(0, b.width - 1)
        val y = (crop.t * b.height).roundToInt().coerceIn(0, b.height - 1)
        val w = ((crop.r - crop.l) * b.width).roundToInt().coerceIn(1, b.width - x)
        val h = ((crop.b - crop.t) * b.height).roundToInt().coerceIn(1, b.height - y)
        Bitmap.createBitmap(b, x, y, w, h).asImageBitmap()
    }.getOrDefault(whole)
}

/**
 * The dot on a selected photo's corner: drag it to resize. Photos sit in the middle of the page, so
 * the width changes by twice what the finger moves and the corner stays under it.
 */
@Composable
private fun ResizeHandle(editor: DocEditor, width: Float, onWidth: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier) {
    val now by rememberUpdatedState(width)
    val change by rememberUpdatedState(onWidth)
    val done by rememberUpdatedState(onDone)
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .size(48.dp)
            .pointerInput(editor) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    editor.sizing = true
                    try {
                        var w = now
                        val page = (editor.pageWidthDp * density).coerceAtLeast(1f)
                        drag(down.id) { c ->
                            w += 2 * c.positionChange().x / page
                            c.consume()
                            change(ImageBlock.snapWidth(w))
                        }
                        done()
                    } finally {
                        editor.sizing = false
                    }
                }
            }
            .semantics { contentDescription = "Drag to resize" }
            .testTag(TAG_IMAGE_RESIZE),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).background(cs.primary, CircleShape).border(2.dp, Color.White, CircleShape))
    }
}

/** A photo with a caption. Tap it to select (its tools show, and a corner to resize it by); hold and drag to move it. */
@Composable
internal fun ImageBlockView(editor: DocEditor, block: ImageBlock, /** Next to another small photo: its place is already photo-sized. */ paired: Boolean = false) {
    val context = LocalContext.current
    // Not cleared when the photo is turned or cropped: the old picture shows until the new one is ready.
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(block.file, block.crop) { bitmap = withContext(Dispatchers.IO) { loadPhoto(context, block.file, block.crop) } }
    val focus = LocalFocusManager.current
    // The width while its corner is dragged; saved when the finger lifts.
    var width by remember(block.width) { mutableStateOf(block.width) }
    val selected = editor.focused == block.id
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag(TAG_NOTE_IMAGE), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(if (paired) 1f else width.coerceIn(ImageBlock.MIN, 1f))) {
          Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(if (selected) 3.dp else 0.dp, if (selected) cs.primary else Color.Transparent, RoundedCornerShape(12.dp))
                // Letting go of the text shuts the keyboard, and lets a tap on the words take over again.
                .clickable(enabled = !editor.readOnly) { focus.clearFocus(); editor.focused = block.id }
                .dragToMove(editor, block.id) { bitmap },
        ) {
            val b = bitmap
            if (b != null) {
                Image(b, contentDescription = block.caption.ifBlank { "Photo" }, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
            } else {
                Box(Modifier.fillMaxWidth().height(160.dp).background(cs.surfaceVariant), contentAlignment = Alignment.Center) {
                    Text("Photo", color = cs.onSurfaceVariant)
                }
            }
          }
          // Two side by side share the row evenly: those change size from the tools.
          if (selected && !paired && !editor.readOnly) ResizeHandle(
              editor, width,
              onWidth = { width = it },
              onDone = { editor.latest(block).let { if (it.width != width) editor.update(editor.doc.replace(it.copy(width = width))) } },
              modifier = Modifier.align(Alignment.BottomEnd),
          )
        }
        Caption(editor, block.id, block.caption) { editor.update(editor.doc.replace(editor.latest(block).copy(caption = it))) }
    }
}

/** The caption under a photo or drawing. An empty one only shows while its block is selected. */
@Composable
private fun Caption(editor: DocEditor, id: String, value: String, onChange: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var typing by remember { mutableStateOf(false) }
    if (value.isEmpty() && (editor.readOnly || (editor.focused != id && !typing))) return
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = MaterialTheme.typography.bodySmall.copy(color = cs.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
        cursorBrush = SolidColor(cs.primary),
        singleLine = true,
        readOnly = editor.readOnly,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (value.isEmpty() && !editor.readOnly) Text("Add a caption", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant.copy(alpha = 0.6f))
                inner()
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).liftAboveKeyboard().onFocusChanged {
            typing = it.isFocused
            // Writing the caption shows the photo's tools, not those of the text typed in before.
            if (it.isFocused && !editor.readOnly) editor.focused = id
        },
    )
}

/**
 * A placed drawing. It's locked so scrolling over it never draws: tap to select it, then
 * Edit drawing (or tap it again) opens the paint overlay. Hold and drag moves it.
 */
@Composable
internal fun DrawingBlockView(editor: DocEditor, block: DrawingBlock) {
    val cs = MaterialTheme.colorScheme
    val selected = editor.focused == block.id
    val clear = block.paper == 0L
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth()) {
        InkCanvas(
            block,
            Modifier
                .fillMaxWidth()
                .height(block.height.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    if (selected) 3.dp else if (clear) 0.dp else 1.dp,
                    if (selected) cs.primary else if (clear) Color.Transparent else cs.outlineVariant,
                    RoundedCornerShape(12.dp),
                )
                .clickable(enabled = !editor.readOnly) {
                    focus.clearFocus()
                    if (selected) { editor.eraser = false; editor.sketching = editor.latest(block) } else editor.focused = block.id
                }
                .dragToMove(editor, block.id)
                .testTag(TAG_NOTE_DRAWING),
        )
        Caption(editor, block.id, block.caption) { editor.update(editor.doc.replace(editor.latest(block).copy(caption = it))) }
    }
}

/** The canvas colour behind [block]: its own, or a soft card that follows the page. */
@Composable
internal fun drawingPaper(block: DrawingBlock): Color = when (val p = block.paper) {
    null -> MaterialTheme.colorScheme.surfaceContainerLow
    0L -> Color.Transparent
    else -> Color(p)
}

/** Draws a drawing's canvas, guide pattern and strokes, plus [live] (the stroke being drawn, in px). */
@Composable
internal fun InkCanvas(
    block: DrawingBlock,
    modifier: Modifier,
    live: List<Offset> = emptyList(),
    liveColor: Color = Color.Unspecified,
    liveWidth: Float = 0f,
) {
    val bg = drawingPaper(block)
    val guide = if (block.paper != null && block.paper != 0L && Color(block.paper).luminance() < 0.4f) Color.White.copy(alpha = 0.18f)
    else MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.background(bg)) {
        val step = 24.dp.toPx()
        when (block.pattern) {
            1 -> {
                var y = step
                while (y < size.height) {
                    var x = step
                    while (x < size.width) { drawCircle(guide, 1.3f * density, Offset(x, y)); x += step }
                    y += step
                }
            }
            2 -> {
                var x = step
                while (x < size.width) { drawLine(guide, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                var y = step
                while (y < size.height) { drawLine(guide, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
            3 -> {
                var y = step
                while (y < size.height) { drawLine(guide, Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
        }
        val w = size.width
        block.strokes.forEach { s -> drawInk(s.toPx(w, density), Color(s.color), s.width.dp.toPx()) }
        if (live.isNotEmpty()) drawInk(live, liveColor, liveWidth.dp.toPx())
    }
}

internal fun InkStroke.toPx(width: Float, density: Float): List<Offset> =
    points.chunked(2).mapNotNull { if (it.size == 2) Offset(it[0] * width, it[1] * density) else null }

/** A smooth stroke through [pts] (quadratic curves between midpoints). */
private fun DrawScope.drawInk(pts: List<Offset>, color: Color, width: Float) {
    if (pts.isEmpty()) return
    if (pts.size == 1) {
        drawCircle(color, width / 2, pts[0])
        return
    }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size - 1) {
            val mid = Offset((pts[i].x + pts[i + 1].x) / 2, (pts[i].y + pts[i + 1].y) / 2)
            quadraticTo(pts[i].x, pts[i].y, mid.x, mid.y)
        }
        lineTo(pts.last().x, pts.last().y)
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

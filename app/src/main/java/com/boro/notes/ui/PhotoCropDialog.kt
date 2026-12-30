package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boro.notes.notes.PhotoCrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

const val TAG_PHOTO_CROP = "photoCrop"

/** Shapes a crop can start from; the corners still move freely afterwards. */
private val SHAPES = listOf("Square" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f)

/** The whole photo on a [width] x [height] canvas, as big as fits with room for a finger around it. */
private fun photoRect(photo: ImageBitmap, width: Float, height: Float, margin: Float): Rect {
    val scale = minOf((width - 2 * margin) / photo.width, (height - 2 * margin) / photo.height).coerceAtLeast(0.001f)
    val w = photo.width * scale
    val h = photo.height * scale
    return Rect(Offset((width - w) / 2, (height - h) / 2), Size(w, h))
}

private fun PhotoCrop.on(photo: Rect) = Rect(
    photo.left + l * photo.width, photo.top + t * photo.height,
    photo.left + r * photo.width, photo.top + b * photo.height,
)

/**
 * Full-screen crop: drag a corner of the frame, or drag inside it to move the whole frame. The
 * photo itself isn't cut, so cropping again starts from all of it. [onDone] gets null for "all of it".
 */
@Composable
internal fun PhotoCropDialog(file: String, crop: PhotoCrop?, onDone: (PhotoCrop?) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var photo by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file) { photo = withContext(Dispatchers.IO) { loadImage(context, file) } }
    var frame by remember(file) { mutableStateOf(crop ?: PhotoCrop()) }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().testTag(TAG_PHOTO_CROP), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { onDone(frame.takeIf { !it.whole }) }, modifier = Modifier.testTag("crop-done")) { Text("Done") }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    photo?.let { b -> CropCanvas(b, frame, Modifier.fillMaxSize()) { frame = it } }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = frame.whole, onClick = { frame = PhotoCrop() }, label = { Text("Whole photo") }, modifier = Modifier.testTag("crop-whole"))
                    SHAPES.forEach { (name, ratio) ->
                        FilterChip(
                            selected = false,
                            enabled = photo != null,
                            onClick = { photo?.let { frame = PhotoCrop.shaped(ratio, it.width.toFloat() / it.height) } },
                            label = { Text(name) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CropCanvas(photo: ImageBitmap, frame: PhotoCrop, modifier: Modifier, onFrame: (PhotoCrop) -> Unit) {
    val current by androidx.compose.runtime.rememberUpdatedState(frame)
    val change by androidx.compose.runtime.rememberUpdatedState(onFrame)
    Canvas(
        modifier.pointerInput(photo) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val rect = photoRect(photo, size.width.toFloat(), size.height.toFloat(), 28.dp.toPx())
                val start = current
                val box = start.on(rect)
                val corners = listOf(box.topLeft, box.topRight, box.bottomRight, box.bottomLeft)
                val near = corners.indices.minBy { (corners[it] - down.position).getDistance() }
                val handle = when {
                    (corners[near] - down.position).getDistance() <= 44.dp.toPx() -> near
                    box.contains(down.position) -> 4
                    else -> return@awaitEachGesture
                }
                down.consume()
                drag(down.id) { c ->
                    // From where the drag began, so the corner stays under the finger past an edge and back.
                    val moved = c.position - down.position
                    c.consume()
                    change(start.drag(handle, moved.x / rect.width, moved.y / rect.height))
                }
            }
        },
    ) {
        val rect = photoRect(photo, size.width, size.height, 28.dp.toPx())
        drawImage(
            photo,
            dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
            dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt()),
        )
        val box = frame.on(rect)
        clipRect(box.left, box.top, box.right, box.bottom, ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.55f), rect.topLeft, rect.size)
        }
        drawRect(Color.White, box.topLeft, box.size, style = Stroke(2.dp.toPx()))
        for (i in 1..2) {
            val x = box.left + box.width * i / 3
            val y = box.top + box.height * i / 3
            val thin = Color.White.copy(alpha = 0.4f)
            drawLine(thin, Offset(x, box.top), Offset(x, box.bottom), 1.dp.toPx())
            drawLine(thin, Offset(box.left, y), Offset(box.right, y), 1.dp.toPx())
        }
        listOf(box.topLeft, box.topRight, box.bottomRight, box.bottomLeft).forEach {
            drawCircle(Color.White, 10.dp.toPx(), it)
            drawCircle(Color(0xFF3B5BA9), 7.dp.toPx(), it)
        }
    }
}

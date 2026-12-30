package com.boro.notes.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.boro.notes.tv.CAPTION_MAX
import com.boro.notes.tv.Crop4x3
import com.boro.notes.tv.PhotoUpload
import com.boro.notes.tv.TV_PIC_H
import com.boro.notes.tv.TV_PIC_W
import com.boro.notes.tv.TV_THUMB_H
import com.boro.notes.tv.TV_THUMB_W
import com.boro.notes.tv.TV_ASPECT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val TAG_TV_CROP = "tv-crop"

/**
 * Crops one picked photo to the TV's 4:3: drag to move, pinch to zoom, double-tap to start over.
 * [left] counts this photo and the ones still waiting. [onDone] runs after Add or Skip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CropDialog(
    file: String,
    left: Int,
    albums: List<String>,
    onAdd: (upload: PhotoUpload, caption: String, album: String, showNow: Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The stored copy at full size (at most 2048 px), so the TV's 1280 × 960 picture stays sharp.
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(PaintController.fileFor(context, file).path)?.asImageBitmap() }.getOrNull()
        }
    }
    var crop by remember(file) { mutableStateOf(Crop4x3()) }
    var caption by remember(file) { mutableStateOf("") }
    var album by remember(file) { mutableStateOf("") }
    var busy by remember(file) { mutableStateOf(false) }

    fun add(show: Boolean) {
        val img = image ?: return
        busy = true
        scope.launch {
            val upload = withContext(Dispatchers.Default) { cropUpload(img, crop) }
            onAdd(upload, caption, album, show)
            onDone()
        }
    }

    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().testTag(TAG_TV_CROP), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Crop for the TV", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Drag and pinch the photo. Double-tap to reset." + if (left > 1) " $left photos to go." else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDone, modifier = Modifier.testTag("tv-crop-skip")) { Icon(Icons.Filled.Close, "Skip this photo") }
                }
                CropSurface(image, crop, { crop = it }, Modifier.widthIn(max = 720.dp).fillMaxWidth())
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(caption, { caption = it.take(CAPTION_MAX) }, label = { Text("Caption") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tv-crop-caption"))
                    OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (albums.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            albums.forEach { a ->
                                val on = a == album
                                Text(
                                    a,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { album = if (on) "" else a }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = { add(false) }, enabled = image != null && !busy, modifier = Modifier.weight(1f).testTag("tv-crop-add")) {
                            Text("Add to slideshow")
                        }
                        Button(onClick = { add(true) }, enabled = image != null && !busy, modifier = Modifier.weight(1f).testTag("tv-crop-show")) {
                            Icon(Icons.Filled.Tv, null); Spacer(Modifier.width(6.dp)); Text("Add & show")
                        }
                    }
                }
            }
        }
    }
}

/** The 4:3 window onto the photo. The frame stays still; the photo moves under the finger. */
@Composable
private fun CropSurface(image: ImageBitmap?, crop: Crop4x3, onCrop: (Crop4x3) -> Unit, modifier: Modifier) {
    BoxWithConstraints(
        modifier
            .aspectRatio(TV_ASPECT)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .border(2.dp, Color(0xFFFFE14D), RoundedCornerShape(12.dp)),
    ) {
        if (image == null) return@BoxWithConstraints
        val latest = androidx.compose.runtime.rememberUpdatedState(crop)
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(image) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        onCrop(latest.value.moved(image.width, image.height, size.width.toFloat(), pan.x, pan.y, zoom))
                    }
                }
                .pointerInput(image) { detectTapGestures(onDoubleTap = { onCrop(Crop4x3()) }) },
        ) {
            val r = crop.rect(image.width, image.height)
            drawImage(
                image,
                srcOffset = IntOffset(r.left, r.top),
                srcSize = IntSize(r.width, r.height),
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )
            // Rule-of-thirds guides.
            val guide = Color.White.copy(alpha = 0.35f)
            for (i in 1..2) {
                drawLine(guide, androidx.compose.ui.geometry.Offset(size.width * i / 3, 0f), androidx.compose.ui.geometry.Offset(size.width * i / 3, size.height), 1.5f)
                drawLine(guide, androidx.compose.ui.geometry.Offset(0f, size.height * i / 3), androidx.compose.ui.geometry.Offset(size.width, size.height * i / 3), 1.5f)
            }
        }
    }
}

/**
 * Everything the Pi asks for a new photo: the frame cut out at exactly 1280 × 960, a 320 × 240 thumb,
 * the uncropped photo at most 1600 px long, and where the frame sat.
 */
internal fun cropUpload(image: ImageBitmap, crop: Crop4x3): PhotoUpload {
    val src = image.asAndroidBitmap()
    val r = crop.rect(src.width, src.height)
    val cut = Bitmap.createBitmap(src, r.left, r.top, r.width, r.height)
    val pic = Bitmap.createScaledBitmap(cut, TV_PIC_W, TV_PIC_H, true)
    val thumb = Bitmap.createScaledBitmap(pic, TV_THUMB_W, TV_THUMB_H, true)
    val (ow, oh) = Crop4x3.origSize(src.width, src.height)
    val orig = if (ow == src.width) src else Bitmap.createScaledBitmap(src, ow, oh, true)
    return PhotoUpload(jpeg(pic), jpeg(thumb), jpeg(orig), crop.toTv())
}

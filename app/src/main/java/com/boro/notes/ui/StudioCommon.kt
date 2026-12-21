package com.boro.notes.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialTheme
import androidx.core.content.FileProvider
import com.boro.notes.studio.FABRICS
import com.boro.notes.studio.Fabric
import com.boro.notes.studio.Weave
import com.boro.notes.studio.PadStroke
import com.boro.notes.studio.SketchPad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Opens the camera or the photo picker; the photo is copied into the app and [onPhoto] gets its file name. */
class PhotoSource internal constructor(val camera: () -> Unit, val gallery: () -> Unit)

@Composable
fun rememberPhotoSource(onPhoto: (String) -> Unit): PhotoSource {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val import = { uri: Uri -> scope.launch { importImage(context, uri)?.let(onPhoto) }; Unit }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(import) }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pending
        pending = null
        if (ok && path != null) {
            val file = File(path)
            scope.launch {
                importImage(context, Uri.fromFile(file))?.let(onPhoto)
                withContext(Dispatchers.IO) { file.delete() }
            }
        }
    }
    return remember(pick, shoot) {
        PhotoSource(
            camera = {
                runCatching {
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                    pending = file.path
                    shoot.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
                }
            },
            gallery = { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
        )
    }
}

/** A photo stored in the app's images, loaded off the main thread. */
@Composable
fun rememberStoredImage(file: String?, version: Any? = null): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file, version) {
        bitmap = if (file == null) null else withContext(Dispatchers.IO) { loadImage(context, file) }
    }
    return bitmap
}

@Composable
fun StoredImage(file: String?, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, alpha: Float = 1f) {
    val bitmap = rememberStoredImage(file)
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, contentScale = contentScale, alpha = alpha, modifier = modifier)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {}
    }
}

/** Fills [path] with [fabric]: a soft solid colour with a fine twill grain (and woven stripes for hickory). */
fun DrawScope.fillFabric(path: Path, fabric: Fabric, unit: Float) {
    val base = Color(fabric.base)
    drawPath(path, base)
    fabric.swatch?.let { s ->
        // A milled fabric: its motif tiled from the shape's corner, then the base texture over it.
        val r = path.getBounds()
        val brush = swatchBrush(s, unit, r.left, r.top)
        if (brush != null) drawPath(path, brush)
        clipPath(path) { drawWeave(r, s.weave, base, unit) }
        return
    }
    clipPath(path) {
        // Only over the shape itself (not the whole canvas), so many filled pieces stay quick.
        val r = path.getBounds()
        val stripe = fabric.stripe
        if (stripe != null) {
            val pitch = 6f * unit
            var x = r.left
            while (x < r.right) {
                drawRect(Color(stripe), topLeft = Offset(x, r.top), size = androidx.compose.ui.geometry.Size(2.2f * unit, r.height))
                x += pitch
            }
        }
        drawWeave(r, fabric.weave, base, unit)
    }
}

/** A milled tile drawn as a bitmap, kept for the next frame (it only changes with the swatch or the cell size). */
private val swatchTiles = object : LinkedHashMap<Triple<com.boro.notes.studio.Swatch, Int, Int>, android.graphics.Bitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Triple<com.boro.notes.studio.Swatch, Int, Int>, android.graphics.Bitmap>?) = size > 48
}

/** Cell size in px for a swatch at [unit]: a thread crossing, or a knit stitch (wider than tall). */
internal fun swatchCell(s: com.boro.notes.studio.Swatch, unit: Float): Pair<Int, Int> {
    val knit = s.base == com.boro.notes.studio.Base.KNIT
    val w = (if (knit) 3f else 1.6f) * unit
    val h = (if (knit) 2.6f else 1.6f) * unit
    return w.toInt().coerceIn(1, 64) to h.toInt().coerceIn(1, 64)
}

/** The swatch as a repeating shader brush starting at ([x], [y]), or null if it can't be made. */
internal fun swatchBrush(s: com.boro.notes.studio.Swatch, unit: Float, x: Float, y: Float): androidx.compose.ui.graphics.ShaderBrush? = runCatching {
    val (cw, ch) = swatchCell(s, unit)
    val key = Triple(s.copy(name = "", id = ""), cw, ch)
    val bmp = synchronized(swatchTiles) {
        swatchTiles.getOrPut(key) {
            val t = com.boro.notes.studio.Loom.tile(s)
            val w = t.w * cw
            val h = t.h * ch
            val px = IntArray(w * h) { i -> t[(i % w) / cw, (i / w) / ch] }
            android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888)
        }
    }
    val shader = android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    shader.setLocalMatrix(android.graphics.Matrix().apply { setTranslate(x, y) })
    androidx.compose.ui.graphics.ShaderBrush(shader)
}.getOrNull()

/**
 * The texture over a fill, as a couple of light and dark paths drawn once each (rather than
 * hundreds of separate lines), so it reads as cloth rather than paint.
 */
private fun DrawScope.drawWeave(r: androidx.compose.ui.geometry.Rect, weave: Weave, base: Color, unit: Float) {
    val dim = base.luminanceApprox() < 0.4f
    val light = Color.White.copy(alpha = if (dim) 0.07f else 0.16f)
    val dark = Color.Black.copy(alpha = if (dim) 0.12f else 0.07f)
    val lights = Path()
    val darks = Path()
    var lw = 0.8f * unit
    var dw = 0.6f * unit
    fun hLines(p: Path, step: Float, from: Float) { var y = r.top + from; while (y < r.bottom) { p.moveTo(r.left, y); p.lineTo(r.right, y); y += step } }
    fun vLines(p: Path, step: Float, from: Float) { var x = r.left + from; while (x < r.right) { p.moveTo(x, r.top); p.lineTo(x, r.bottom); x += step } }
    when (weave) {
        Weave.TWILL -> {
            val step = 3f * unit
            val h = r.height
            var d = r.left - h
            while (d < r.right) {
                lights.moveTo(d, r.bottom); lights.lineTo(d + h, r.top)
                darks.moveTo(d + step / 2, r.bottom); darks.lineTo(d + step / 2 + h, r.top)
                d += step
            }
        }
        Weave.PLAIN, Weave.CANVAS -> {
            val step = (if (weave == Weave.CANVAS) 3.6f else 2.4f) * unit
            if (weave == Weave.CANVAS) { lw = 1.2f * unit; dw = 0.9f * unit }
            hLines(lights, step, 0f); vLines(lights, step, step / 2)
            hLines(darks, step, step / 2); vLines(darks, step, 0f)
        }
        Weave.KNIT -> {
            // Columns of little Vs: each row a zigzag, light on top, dark just under.
            val col = 3f * unit
            val row = 2.6f * unit
            var y = r.top - row
            while (y < r.bottom + row) {
                var x = r.left - col
                lights.moveTo(x, y); darks.moveTo(x, y + row * 0.45f)
                while (x < r.right + col) {
                    lights.lineTo(x + col / 2, y + row); lights.lineTo(x + col, y)
                    darks.lineTo(x + col / 2, y + row * 1.45f); darks.lineTo(x + col, y + row * 0.45f)
                    x += col
                }
                y += row
            }
        }
        Weave.RIB -> {
            val step = 2.6f * unit
            lw = 1.2f * unit; dw = 0.9f * unit
            vLines(lights, step, 0f); vLines(darks, step, step / 2)
        }
        Weave.CORDUROY -> {
            // Wide soft wales with a dark groove between.
            val step = 4f * unit
            lw = 2.2f * unit; dw = 0.8f * unit
            vLines(lights, step, step * 0.4f); vLines(darks, step, 0f)
        }
        Weave.HERRINGBONE -> {
            val col = 6f * unit
            val step = 2.4f * unit
            var x = r.left
            var up = true
            while (x < r.right) {
                var y = r.top - col
                while (y < r.bottom + col) {
                    if (up) { lights.moveTo(x, y + col); lights.lineTo(x + col, y) } else { lights.moveTo(x, y); lights.lineTo(x + col, y + col) }
                    y += step
                }
                darks.moveTo(x, r.top); darks.lineTo(x, r.bottom)
                x += col
                up = !up
            }
        }
        Weave.RIPSTOP -> {
            val fine = 2.2f * unit
            hLines(lights, fine, 0f); vLines(lights, fine, fine / 2)
            val grid = 13f * unit
            dw = 1.1f * unit
            hLines(darks, grid, grid / 2); vLines(darks, grid, grid / 2)
        }
        Weave.WAFFLE -> {
            val cell = 5f * unit
            lw = 1.4f * unit; dw = 0.8f * unit
            hLines(lights, cell, 0f); vLines(lights, cell, 0f)
            hLines(darks, cell, cell * 0.2f); vLines(darks, cell, cell * 0.2f)
        }
        Weave.SMOOTH -> return
    }
    drawPath(lights, light, style = androidx.compose.ui.graphics.drawscope.Stroke(lw))
    drawPath(darks, dark, style = androidx.compose.ui.graphics.drawscope.Stroke(dw))
}

/**
 * Your own colour: a big grid of swatches (hues from deep to pale, then greys) for contrast, plus a
 * hex box for an exact colour.
 */
@Composable
internal fun HexColourPicker(selected: Long?, tagPrefix: String, onPick: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        com.boro.notes.studio.SWATCHES.chunked(com.boro.notes.studio.SWATCH_COLUMNS).forEachIndexed { row, colours ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                colours.forEachIndexed { i, c ->
                    val on = c == selected
                    Box(
                        Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(c))
                            .border(if (on) 3.dp else 0.5.dp, if (on) cs.primary else cs.outline.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .clickable { onPick(c) }.testTag("$tagPrefix-${row * com.boro.notes.studio.SWATCH_COLUMNS + i}"),
                    )
                }
            }
        }
        var text by remember(selected) { mutableStateOf(selected?.let { com.boro.notes.studio.hex(it) } ?: "#") }
        val parsed = com.boro.notes.studio.parseHex(text)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Color(parsed ?: selected ?: 0L)).border(1.dp, cs.outline, RoundedCornerShape(8.dp)))
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = v.take(7)
                    com.boro.notes.studio.parseHex(text)?.let { if (text.removePrefix("#").length == 6) onPick(it) }
                },
                label = { Text("Hex") },
                singleLine = true,
                isError = text.length > 1 && parsed == null && text.removePrefix("#").length >= 6,
                modifier = Modifier.padding(start = 8.dp).weight(1f).testTag("$tagPrefix-hex"),
            )
        }
    }
}

/** Fabric textures as little swatches, drawn in [colour]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeaveDots(selected: Weave, colour: Long, options: List<Weave> = Weave.entries, onPick: (Weave) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { wv ->
                val on = wv == selected
                Canvas(
                    Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (on) 3.dp else 1.dp, if (on) cs.primary else cs.outline, RoundedCornerShape(8.dp))
                        .clickable { onPick(wv) }.testTag("weave-${wv.name}"),
                ) {
                    val path = Path().apply { addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }
                    fillFabric(path, Fabric(wv.label, colour, weave = wv), density * 1.4f)
                }
            }
        }
        Text(selected.label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

private fun Color.luminanceApprox() = 0.299f * red + 0.587f * green + 0.114f * blue

/** The stroke as a path in px; the pad is [w] px wide. */
fun padPath(s: PadStroke, w: Float): Path {
    val pts = s.points.chunked(2).mapNotNull { if (it.size == 2) Offset(it[0] * w, it[1] * w) else null }
    return Path().apply {
        if (pts.isEmpty()) return@apply
        moveTo(pts[0].x, pts[0].y)
        if (s.smooth && pts.size > 2) {
            for (i in 1 until pts.size - 1) {
                val mid = Offset((pts[i].x + pts[i + 1].x) / 2, (pts[i].y + pts[i + 1].y) / 2)
                quadraticTo(pts[i].x, pts[i].y, mid.x, mid.y)
            }
            lineTo(pts.last().x, pts.last().y)
        } else {
            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        }
        if (s.closed) close()
    }
}

/** Draws a sketch's fills, then its strokes; [unit] is the px size of one pad unit. */
fun DrawScope.drawPadStrokes(strokes: List<PadStroke>, unit: Float) {
    // Widths are dp on a 360 dp wide pad, so they scale with the pad.
    val px = unit / 360f
    strokes.forEach { s ->
        val fabric = s.fill?.let { FABRICS.getOrNull(it) } ?: return@forEach
        if (s.closed) fillFabric(padPath(s, unit), fabric, px * 1.6f)
    }
    strokes.forEach { s ->
        if (s.width <= 0f) return@forEach // a fill on its own
        val width = (s.width * px).coerceAtLeast(1f)
        if (s.points.size == 2) {
            drawCircle(Color(s.color), width / 2, Offset(s.points[0] * unit, s.points[1] * unit))
        } else {
            drawPath(padPath(s, unit), Color(s.color), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Draws each shown layer, bottom first, faded as a whole (so overlaps don't darken). */
fun DrawScope.drawPadLayers(pad: SketchPad, unit: Float) {
    pad.layers.forEach { layer ->
        if (!layer.visible || layer.strokes.isEmpty()) return@forEach
        if (layer.alpha >= 1f) {
            drawPadStrokes(layer.strokes, unit)
        } else {
            val canvas = drawContext.canvas
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = layer.alpha.coerceIn(0f, 1f) })
            drawPadStrokes(layer.strokes, unit)
            canvas.restore()
        }
    }
}

/** The sketch paper colour. */
val PAD_PAPER = Color(0xFFFBF8F1)

/**
 * A sketch at [width]: paper, the trace photo (placed, sized and turned as saved) and the strokes,
 * plus [overlay] drawn on top (live strokes in the editor). [photoContent] lets the editor show the
 * photo even while hidden for thumbnails.
 */
@Composable
fun PadSurface(pad: SketchPad, width: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, overlay: DrawScope.(unit: Float) -> Unit = {}) {
    val unitDp = width / pad.padW
    val paint = pad.paint
    if (paint != null) {
        // A Paint picture: its pixels, kept crisp (no smoothing) like MS Paint.
        val bitmap = rememberStoredImage(paint.file, paint.rev)
        Box(modifier.size(width, unitDp * pad.padH).clipToBounds().background(Color(paint.bg))) {
            if (bitmap != null) {
                Image(bitmap, null, contentScale = ContentScale.FillBounds, filterQuality = androidx.compose.ui.graphics.FilterQuality.None, modifier = Modifier.matchParentSize())
            }
        }
        return
    }
    Box(modifier.size(width, unitDp * pad.padH).clipToBounds().background(PAD_PAPER).drawBehind { drawGrain(0.8f) }) {
        if (pad.photo != null && pad.showPhoto) {
            val bitmap = rememberStoredImage(pad.photo)
            if (bitmap != null) {
                Image(
                    bitmap, null, contentScale = ContentScale.FillWidth, alpha = pad.photoAlpha,
                    modifier = Modifier
                        .offset(unitDp * pad.photoX, unitDp * pad.photoY)
                        .width(unitDp * pad.photoW)
                        .aspectRatio(bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1))
                        .graphicsLayer { rotationZ = pad.photoRot },
                )
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val unit = size.width / pad.padW
            drawPadLayers(pad, unit)
            overlay(unit)
        }
    }
}

/** A small, read-only view of a sketch, fitted into [modifier]'s box. */
@Composable
fun PadThumbnail(pad: SketchPad, modifier: Modifier) {
    BoxWithConstraints(modifier.background(PAD_PAPER).drawBehind { drawGrain(0.8f) }.testTag(if (pad.paint != null) "paint-thumb" else "pad-thumb"), contentAlignment = Alignment.Center) {
        val w = minOf(maxWidth, maxHeight * (pad.padW / pad.padH))
        PadSurface(pad, w)
    }
}

// ---- The standard tool popup: tap a tool, get one panel with all its settings. ----

/**
 * A toolbar tool that selects itself ([onSelect]) and opens one popup with all its settings. Every
 * tool menu in the app uses this, built from [PopupSection], [ColourDots], [SizeDots], [ChoiceChips],
 * [ToggleRow] and [ActionRow], so menus look and work the same everywhere.
 */
@Composable
internal fun ToolPopup(
    icon: ImageVector,
    description: String,
    tag: String,
    selected: Boolean = false,
    accent: Color? = null,
    onSelect: () -> Unit = {},
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton(icon, description, tag, selected = selected || open, accent = accent) { onSelect(); open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.widthIn(min = 240.dp, max = 320.dp).padding(bottom = 4.dp).testTag("$tag-popup")) {
                Text(description, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp))
                content { open = false }
            }
        }
    }
}

/** A titled section inside a tool popup. */
@Composable
internal fun PopupSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColourDots(colours: List<Long>, selected: Long?, tagPrefix: String, onPick: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        colours.forEachIndexed { i, c ->
            val on = c == selected
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { onPick(c) }.testTag("$tagPrefix-$i"), contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (on) 30.dp else 24.dp).background(Color(c), CircleShape).border(if (on) 3.dp else 1.dp, if (on) cs.primary else cs.outline, CircleShape))
            }
        }
    }
}

/** Sizes as dots you can see at a glance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SizeDots(sizes: List<Pair<String, Float>>, selected: Float, colour: Color, tagPrefix: String, onPick: (Float) -> Unit) {
    val cs = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        sizes.forEach { (name, w) ->
            val on = w == selected
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) cs.primary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onPick(w) }.padding(horizontal = 8.dp, vertical = 4.dp).testTag("$tagPrefix-${name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size((w.coerceAtMost(22f)).dp + 2.dp).background(colour, CircleShape).border(1.dp, cs.outline, CircleShape))
                }
                Text(name, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceChips(options: List<String>, selected: Int, tagPrefix: String, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, o ->
            FilterChip(selected = i == selected, onClick = { onPick(i) }, label = { Text(o) }, modifier = Modifier.testTag("$tagPrefix-$i"))
        }
    }
}

@Composable
internal fun ToggleRow(label: String, hint: String?, checked: Boolean, tag: String, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle(!checked) }.padding(horizontal = 16.dp, vertical = 2.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
internal fun ActionRow(icon: ImageVector, label: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) }, onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag))
}

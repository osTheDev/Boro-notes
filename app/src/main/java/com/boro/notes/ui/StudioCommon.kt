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
import kotlin.math.pow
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

/** A Paint picture as it looks: its pixels, with the garment outline when it has one. */
@Composable
fun rememberPainting(ref: com.boro.notes.studio.PaintRef): ImageBitmap? {
    if (ref.outline == null) return rememberStoredImage(ref.file, ref.rev)
    val context = LocalContext.current
    var bitmap by remember(ref.file) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(ref) { bitmap = withContext(Dispatchers.IO) { PaintController.picture(context, ref) } }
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
fun DrawScope.fillFabric(path: Path, fabric: Fabric, rawUnit: Float) {
    // Texture tiles come in a few sizes only (steps of about a fifth), so pinching to zoom reuses
    // cached tiles instead of making new bitmaps every frame.
    val unit = tileUnit(rawUnit)
    val base = Color(fabric.base)
    drawPath(path, base)
    fabric.swatch?.let { s ->
        // A milled fabric: its motif tiled from the shape's corner, then the base texture over it.
        val r = path.getBounds()
        val brush = swatchBrush(s, unit, r.left, r.top)
        if (brush != null) drawPath(path, brush)
        // Boro patches sit on the cloth, the weave shows through everything, sashiko is stitched on top.
        if (s.patches != com.boro.notes.studio.Patching.NONE) drawSwatchExtras(path, r, s, unit, 0)
        clipPath(path) { drawWeave(r, s.weave, base, unit) }
        if (s.sashiko != com.boro.notes.studio.Stitch.NONE) drawSwatchExtras(path, r, s, unit, 1)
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

/** [u] snapped to quarter steps on a doubling scale (…, 1, 1.19, 1.41, 1.68, 2, …). */
internal fun tileUnit(u: Float): Float {
    val q = kotlin.math.round(kotlin.math.log2(u.coerceIn(0.05f, 64f)) * 4f)
    return 2f.pow(q / 4f)
}

/** A milled tile drawn as a bitmap, kept for the next frame (it only changes with the swatch or the cell size). */
private val swatchTiles = TileCache<Triple<com.boro.notes.studio.Swatch, Int, Int>>(48)

/** The motif repeats themselves (cells, before they're drawn at a size). */
private val motifTiles = object : LinkedHashMap<com.boro.notes.studio.Swatch, com.boro.notes.studio.Tile>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<com.boro.notes.studio.Swatch, com.boro.notes.studio.Tile>?) = size > 48
}

/** Cell size in px for a swatch at [unit]: a thread crossing, or a knit stitch (wider than tall). */
internal fun swatchCell(s: com.boro.notes.studio.Swatch, unit: Float): Pair<Int, Int> {
    val knit = s.base == com.boro.notes.studio.Base.KNIT
    val w = (if (knit) 3f else 1.6f) * unit
    val h = (if (knit) 2.6f else 1.6f) * unit
    return w.toInt().coerceIn(1, 64) to h.toInt().coerceIn(1, 64)
}

/** The swatch as a repeating shader brush starting at ([x], [y]), or null if it can't be made. */
internal fun swatchBrush(s: com.boro.notes.studio.Swatch, unit: Float, x: Float, y: Float): androidx.compose.ui.graphics.ShaderBrush? {
    val motifKey = s.copy(name = "", id = "", sashiko = com.boro.notes.studio.Stitch.NONE, thread = null, patches = com.boro.notes.studio.Patching.NONE, stitchSize = 1f)
    val t0 = synchronized(motifTiles) { motifTiles.getOrPut(motifKey) { com.boro.notes.studio.Loom.tile(s) } }
    var (cw, ch) = swatchCell(s, unit)
    // Keep a repeat under about 2 MP (a big plaid zoomed right in would otherwise be huge).
    while (t0.w * cw * t0.h * ch > 2_000_000 && (cw > 1 || ch > 1)) { cw = (cw * 3 / 4).coerceAtLeast(1); ch = (ch * 3 / 4).coerceAtLeast(1) }
    // Only the motif and colours shape this tile (not the name, sashiko or patches).
    val key = Triple(motifKey, cw, ch)
    val bmp = swatchTiles.get(key) {
        val t = t0
        val w = t.w * cw
        val h = t.h * ch
        val px = IntArray(w * h) { i -> t[(i % w) / cw, (i / w) / ch] }
        android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888)
    } ?: return null
    return tileBrush(bmp, x, y)
}

/**
 * The texture over a fill. Each weave is one small repeat drawn once into a bitmap (light and dark
 * threads) and tiled as a shader, so a big filled piece costs one draw instead of thousands of
 * lines a frame.
 */
private fun DrawScope.drawWeave(r: androidx.compose.ui.geometry.Rect, weave: Weave, base: Color, unit: Float) {
    if (weave == Weave.SMOOTH) return
    val bmp = weaveTile(weave, base.luminanceApprox() < 0.4f, unit) ?: return
    drawRect(tileBrush(bmp, r.left, r.top), topLeft = r.topLeft, size = r.size)
}

/** A repeating shader of [bmp], starting at ([x], [y]) so the pattern moves with the shape. */
private fun tileBrush(bmp: android.graphics.Bitmap, x: Float, y: Float): androidx.compose.ui.graphics.ShaderBrush {
    val shader = android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    shader.setLocalMatrix(android.graphics.Matrix().apply { setTranslate(x, y) })
    return androidx.compose.ui.graphics.ShaderBrush(shader)
}

/** Small LRU caches of drawn tiles, keyed by what they depend on. */
private class TileCache<K>(private val max: Int) {
    private val map = object : LinkedHashMap<K, android.graphics.Bitmap?>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, android.graphics.Bitmap?>?) = size > max
    }
    fun get(key: K, make: () -> android.graphics.Bitmap?): android.graphics.Bitmap? = synchronized(map) {
        if (map.containsKey(key)) map[key] else runCatching(make).getOrNull().also { map[key] = it }
    }
}

private val weaveTiles = TileCache<Triple<Weave, Boolean, Int>>(64)

/** Draws [draw] into a [w] x [h] tile, again shifted a tile each way so lines wrap across the edges. */
private fun wrappedTile(w: Int, h: Int, draw: (android.graphics.Canvas) -> Unit): android.graphics.Bitmap {
    val bmp = android.graphics.Bitmap.createBitmap(w.coerceIn(1, 1024), h.coerceIn(1, 1024), android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    for (dx in -1..1) for (dy in -1..1) {
        c.save(); c.translate(dx * w.toFloat(), dy * h.toFloat()); draw(c); c.restore()
    }
    return bmp
}

private fun strokePaint(argb: Int, width: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
    style = android.graphics.Paint.Style.STROKE; color = argb; strokeWidth = width
}

/** One repeat of a weave's threads at [unit] (quantised so a repeat is whole pixels). */
private fun weaveTile(weave: Weave, dim: Boolean, unit: Float): android.graphics.Bitmap? {
    val uq = (unit * 4f).toInt().coerceAtLeast(1)
    return weaveTiles.get(Triple(weave, dim, uq)) {
        val u = uq / 4f
        fun px(f: Float) = (f * u).toInt().coerceAtLeast(2)
        val light = android.graphics.Color.argb(if (dim) 18 else 41, 255, 255, 255)
        val dark = android.graphics.Color.argb(if (dim) 31 else 18, 0, 0, 0)
        var lw = 0.8f * u
        var dw = 0.6f * u
        val lp = android.graphics.Path()
        val dp = android.graphics.Path()
        fun line(p: android.graphics.Path, x0: Float, y0: Float, x1: Float, y1: Float) { p.moveTo(x0, y0); p.lineTo(x1, y1) }
        val (w, h) = when (weave) {
            Weave.TWILL -> { val s = px(3f).toFloat(); line(lp, 0f, s, s, 0f); line(dp, s / 2, s, s * 1.5f, 0f); s to s }
            Weave.PLAIN, Weave.CANVAS -> {
                val s = px(if (weave == Weave.CANVAS) 3.6f else 2.4f).toFloat()
                if (weave == Weave.CANVAS) { lw = 1.2f * u; dw = 0.9f * u }
                line(lp, 0f, 0f, s, 0f); line(lp, s / 2, 0f, s / 2, s)
                line(dp, 0f, s / 2, s, s / 2); line(dp, 0f, 0f, 0f, s)
                s to s
            }
            Weave.KNIT -> {
                // A row of little Vs: light on top, dark just under.
                val col = px(3f).toFloat(); val row = px(2.6f).toFloat()
                lp.moveTo(0f, 0f); lp.lineTo(col / 2, row); lp.lineTo(col, 0f)
                dp.moveTo(0f, row * 0.45f); dp.lineTo(col / 2, row * 1.45f); dp.lineTo(col, row * 0.45f)
                col to row
            }
            Weave.RIB -> { val s = px(2.6f).toFloat(); lw = 1.2f * u; dw = 0.9f * u; line(lp, 0f, 0f, 0f, s); line(dp, s / 2, 0f, s / 2, s); s to s }
            Weave.CORDUROY -> { val s = px(4f).toFloat(); lw = 2.2f * u; dw = 0.8f * u; line(lp, s * 0.4f, 0f, s * 0.4f, s); line(dp, 0f, 0f, 0f, s); s to s }
            Weave.HERRINGBONE -> {
                val col = px(6f).toFloat()
                val n = (col / (2.4f * u)).toInt().coerceAtLeast(2)
                for (k in -n..n) {
                    val y = k * col / n
                    line(lp, 0f, y + col, col, y)
                    line(lp, col, y, 2 * col, y + col)
                }
                line(dp, 0f, 0f, 0f, col); line(dp, col, 0f, col, col)
                2 * col to col
            }
            Weave.RIPSTOP -> {
                val fine = px(2.2f).toFloat(); val grid = fine * 6
                for (k in 0 until 6) { line(lp, 0f, k * fine, grid, k * fine); line(lp, k * fine + fine / 2, 0f, k * fine + fine / 2, grid) }
                dw = 1.1f * u
                line(dp, 0f, grid / 2, grid, grid / 2); line(dp, grid / 2, 0f, grid / 2, grid)
                grid to grid
            }
            Weave.WAFFLE -> {
                val cell = px(5f).toFloat(); lw = 1.4f * u; dw = 0.8f * u
                line(lp, 0f, 0f, cell, 0f); line(lp, 0f, 0f, 0f, cell)
                line(dp, 0f, cell * 0.2f, cell, cell * 0.2f); line(dp, cell * 0.2f, 0f, cell * 0.2f, cell)
                cell to cell
            }
            Weave.SMOOTH -> return@get null
        }
        val lpaint = strokePaint(light, lw); val dpaint = strokePaint(dark, dw)
        wrappedTile(w.toInt(), h.toInt()) { c -> c.drawPath(lp, lpaint); c.drawPath(dp, dpaint) }
    }
}

private val patchTiles = TileCache<Pair<com.boro.notes.studio.Swatch, Int>>(24)
private val stitchTiles = TileCache<Triple<com.boro.notes.studio.Swatch, Int, Int>>(24)

/** The swatch's boro patches, one patch repeat as a tile: offcuts with a running stitch round them. */
private fun patchTile(s: com.boro.notes.studio.Swatch, unit: Float): android.graphics.Bitmap? {
    val size = (70f * unit * s.scale.coerceIn(0.5f, 3f)).toInt().coerceIn(24, 1024)
    return patchTiles.get(s.copy(name = "", id = "", sashiko = com.boro.notes.studio.Stitch.NONE) to size) {
        val list = com.boro.notes.studio.Loom.patches(s)
        if (list.isEmpty()) return@get null
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val shadow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(40, 0, 0, 0) }
        val sew = strokePaint(s.threadColour.toInt(), 0.9f * unit).apply {
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(2.4f * unit, 1.6f * unit), 0f)
        }
        wrappedTile(size, size) { c ->
            list.forEach { p ->
                val l = p.x * size; val t = p.y * size
                val rect = android.graphics.RectF(l, t, l + p.w * size, t + p.h * size)
                c.drawRect(android.graphics.RectF(rect.left + unit, rect.top + 1.5f * unit, rect.right + unit, rect.bottom + 1.5f * unit), shadow)
                fill.color = (p.colour or 0xFF000000).toInt()
                c.drawRect(rect, fill)
                val inset = 2.2f * unit
                c.drawRect(android.graphics.RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset), sew)
            }
        }
    }
}

/** The swatch's sashiko, one repeat as a tile of dashed running stitch. */
private fun stitchTile(s: com.boro.notes.studio.Swatch, unit: Float): android.graphics.Bitmap? {
    val tile = com.boro.notes.studio.Loom.stitches(s.sashiko, s.seed) ?: return null
    val g = (9f * unit * s.stitchSize.coerceIn(0.5f, 3f)).coerceAtLeast(6f)
    val gq = (g * 2f).toInt()
    return stitchTiles.get(Triple(s.copy(name = "", id = "", patches = com.boro.notes.studio.Patching.NONE), gq, (unit * 4).toInt())) {
        val gg = gq / 2f
        val paint = strokePaint(s.threadColour.toInt(), (0.85f * unit).coerceAtLeast(1f)).apply {
            strokeCap = android.graphics.Paint.Cap.ROUND
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(gg * 0.16f, gg * 0.09f), gg * 0.04f)
        }
        val path = android.graphics.Path()
        tile.lines.forEach { pl ->
            path.moveTo(pl[0] * gg, pl[1] * gg)
            var i = 2
            while (i + 1 < pl.size) { path.lineTo(pl[i] * gg, pl[i + 1] * gg); i += 2 }
        }
        wrappedTile((tile.w * gg).toInt().coerceAtLeast(2), (tile.h * gg).toInt().coerceAtLeast(2)) { c -> c.drawPath(path, paint) }
    }
}

/** Sashiko and boro patches over a milled fill, in the shape [path] (bounds [r]). */
private fun DrawScope.drawSwatchExtras(path: Path, r: androidx.compose.ui.geometry.Rect, s: com.boro.notes.studio.Swatch, unit: Float, layer: Int) {
    val bmp = (if (layer == 0) patchTile(s, unit) else stitchTile(s, unit)) ?: return
    drawPath(path, tileBrush(bmp, r.left, r.top))
}

/**
 * Your own colour: a big grid of swatches (hues from deep to pale, then greys) for contrast, plus a
 * hex box for an exact colour.
 */
@Composable
internal fun HexColourPicker(selected: Long?, tagPrefix: String, onSquare: () -> Unit = {}, onPick: (Long) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        com.boro.notes.studio.SWATCHES.chunked(com.boro.notes.studio.SWATCH_COLUMNS).forEachIndexed { row, colours ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                colours.forEachIndexed { i, c ->
                    val on = c == selected
                    Box(
                        Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(c))
                            .border(if (on) 3.dp else 0.5.dp, if (on) cs.primary else cs.outline.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .clickable { onPick(c); onSquare() }.testTag("$tagPrefix-${row * com.boro.notes.studio.SWATCH_COLUMNS + i}"),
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
        val bitmap = rememberPainting(paint)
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

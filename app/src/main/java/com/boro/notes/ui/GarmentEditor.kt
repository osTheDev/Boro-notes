package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.garment.DotKind
import com.boro.notes.garment.GBounds
import com.boro.notes.garment.Dims
import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentDrawing
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.Landmark
import com.boro.notes.garment.LineKind
import com.boro.notes.garment.Mark
import com.boro.notes.garment.MarkStyle
import com.boro.notes.garment.Marks
import com.boro.notes.garment.Pattern
import com.boro.notes.garment.Piece
import com.boro.notes.garment.PieceKind
import com.boro.notes.garment.Pieces
import com.boro.notes.garment.Sections
import com.boro.notes.garment.Side4
import com.boro.notes.garment.Units
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.FABRICS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val TAG_GARMENT_EDITOR = "garmentEditor"
const val TAG_GARMENT_CANVAS = "garmentCanvas"

private enum class GTool { MOVE, POINTS, MARK, HARDWARE, FILL, SECTION }

/** Bright enough to read on the dark canvas (the app is mostly used in dark mode). */
private val TOPSTITCH = Color(0xFFE3A93C)
private val SASHIKO_THREAD = Color(0xFFF1ECE2)
private val RIVET = Color(0xFFC9703F)
private val BRASS = Color(0xFFC8A951)

/** A base panel's outline and its fabric, ready to draw. */
private typealias Panel = Pair<List<Pt>, com.boro.notes.studio.Fabric>

/** Works out the filled base panels off the main thread (they follow every size change). */
@Composable
private fun rememberPanels(g: Garment, side: GarmentSide): List<Panel> {
    val panels by produceState(initialValue = emptyList<Panel>(), g, side) {
        // Wait for the finger to settle: a drag changes the garment every frame, and each panel is
        // a flood fill, so only the last change is worked out (piling them up ran out of memory).
        kotlinx.coroutines.delay(150)
        if (g.art(side).fills.isEmpty()) { value = emptyList(); return@produceState }
        value = withContext(Dispatchers.Default) {
            Garments.filled(g, side)
        }
    }
    return panels
}

/** How the garment is drawn: the colours that suit the canvas behind it. */
private data class Inks(val line: Color, val paper: Color, val guide: Color, val select: Color)

/** Draws a side: base fills and lines, landmark guides, then each piece in layer order. */
private fun DrawScope.drawGarment(
    d: GarmentDrawing,
    art: com.boro.notes.garment.SideArt,
    panels: List<Panel>,
    scale: Float,
    origin: Offset,
    inks: Inks,
    lineScale: Float = 1f,
    selected: String? = null,
    showPoints: Boolean = false,
    text: TextMeasurer? = null,
    fabric: com.boro.notes.studio.Fabric? = null,
    handles: List<Pt> = emptyList(),
    live: Mark? = null,
    /** Section lines on the base (see Sections.lines). */
    sections: List<List<Pt>> = emptyList(),
) {
    fun px(p: Pt) = Offset(origin.x + p.x * scale, origin.y + p.y * scale)
    fun path(pts: List<Pt>, closed: Boolean) = Path().apply {
        if (pts.isEmpty()) return@apply
        moveTo(px(pts[0]).x, px(pts[0]).y)
        for (i in 1 until pts.size) lineTo(px(pts[i]).x, px(pts[i]).y)
        if (closed) close()
    }
    val w = density * lineScale
    // Topstitching is thread: as thin as real thread when zoomed out (so rows and rivets don't
    // blur into one band), never thicker than a fine line when zoomed in.
    val thread = threadWidth(w, scale)
    val dash = PathEffect.dashPathEffect(floatArrayOf(STITCH_ON * scale, STITCH_OFF * scale))
    // The garment's own fabric under everything, then panel fills.
    fabric?.let { f -> d.lines.firstOrNull { it.kind == LineKind.OUTLINE }?.let { fillFabric(path(it.pts, true), f, w * 0.9f) } }
    panels.forEach { (poly, cloth) -> fillFabric(path(poly, true), cloth, w * 0.9f) }
    d.lines.forEach { l ->
        when (l.kind) {
            LineKind.OUTLINE -> drawPath(path(l.pts, l.closed), inks.line, style = Stroke(2.2f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            LineKind.SEAM -> drawPath(path(l.pts, l.closed), inks.line.copy(alpha = 0.85f), style = Stroke(1.3f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            LineKind.STITCH -> drawPath(path(l.pts, l.closed), TOPSTITCH, style = Stroke(thread, cap = StrokeCap.Butt, pathEffect = dash))
            LineKind.GUIDE -> if (text != null) {
                drawPath(path(l.pts, false), inks.guide, style = Stroke(1f * w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f * w, 6f * w))))
                l.label?.let { label ->
                    val at = px(l.pts.last())
                    // Measured first and only drawn when on screen: drawText with a string throws once the
                    // label is pushed past the canvas edge (zoomed in on a piece), which crashed the app.
                    val tl = Offset(at.x + 2f * w, at.y - 7f * w)
                    if (tl.x >= 0f && tl.x < size.width - 4f && tl.y > -20f && tl.y < size.height) {
                        drawText(text.measure(label, TextStyle(color = inks.guide, fontSize = (10f * lineScale).sp)), topLeft = tl)
                    }
                }
            }
        }
    }
    // A section line is a seam like the garment's own.
    sections.forEach { drawPath(path(it, false), inks.line.copy(alpha = 0.85f), style = Stroke(1.3f * w, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    d.dots.forEach { dot -> drawDot(px(dot.at), dot.r * scale, dot.kind, inks, w) }
    drawMarks(Marks.all(art.marks), ::px, scale, w)
    art.pieces.filter { !it.hidden }.forEach { p ->
        drawPiece(p, ::px, scale, origin, inks, w, selected = p.id == selected, showPoints = showPoints && p.id == selected, garmentFabric = fabric, dims = d.dims)
    }
    // The line or point being placed, with a ring on each snapped end.
    live?.let { m ->
        if (m.split) Marks.all(listOf(m)).forEach { drawPath(path(it.pts(), false), inks.select, style = Stroke(2f * w, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        else drawMarks(Marks.all(listOf(m)), ::px, scale, w)
        m.pts().let { if (m.split && it.size > 2) listOf(it.first(), it.last()) else it }.forEach { drawCircle(inks.select, 6f * w, px(it), style = Stroke(1.5f * w)) }
    }
    // Resize handles: a bar on the middle of each side of the picked piece.
    handles.forEach { h ->
        val c = px(h)
        val u = density * lineScale
        drawRoundRect(Color.White, Offset(c.x - 9f * u, c.y - 9f * u), androidx.compose.ui.geometry.Size(18f * u, 18f * u), androidx.compose.ui.geometry.CornerRadius(5f * u))
        drawRoundRect(inks.select, Offset(c.x - 6f * u, c.y - 6f * u), androidx.compose.ui.geometry.Size(12f * u, 12f * u), androidx.compose.ui.geometry.CornerRadius(3f * u))
    }
}

/** Stitch length and gap, inches (about 7 stitches to the inch). */
private const val STITCH_ON = 0.1f
private const val STITCH_OFF = 0.045f

/** Real thread is about 0.04 in; on screen it's kept between a hairline and a fine line. */
private fun threadWidth(w: Float, scale: Float) = (0.04f * scale).coerceIn(0.45f * w, 1.1f * w)

/** Dotted-line dots: about five to the inch. */
private const val DOT_EVERY = 0.2f

/** Points and stitch/dot lines: thread-thin when zoomed out, never thicker than a fine line. */
private fun DrawScope.drawMarks(marks: List<Mark>, px: (Pt) -> Offset, scale: Float, w: Float) {
    if (marks.isEmpty()) return
    val thread = threadWidth(w, scale)
    for (m in marks) {
        val pts = m.pts()
        if (pts.isEmpty() || m.split) continue
        if (pts.size == 1) {
            val c = px(pts[0])
            val r = (0.09f * scale).coerceIn(2.6f * w, 5f * w)
            drawCircle(TOPSTITCH, r, c)
            drawCircle(Color.Black.copy(alpha = 0.45f), r, c, style = Stroke(0.8f * w))
            continue
        }
        val path = Path().apply { moveTo(px(pts[0]).x, px(pts[0]).y); for (i in 1 until pts.size) lineTo(px(pts[i]).x, px(pts[i]).y) }
        when (m.style) {
            MarkStyle.STITCH -> drawPath(path, TOPSTITCH, style = Stroke(thread, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(STITCH_ON * scale, STITCH_OFF * scale))))
            MarkStyle.DOTS -> {
                val dot = (thread * 2.4f).coerceAtLeast(2f * w)
                val gap = (DOT_EVERY * scale).coerceAtLeast(dot * 1.8f)
                drawPath(path, TOPSTITCH, style = Stroke(dot, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, gap))))
            }
            MarkStyle.LINE -> drawPath(path, SASHIKO_THREAD, style = Stroke(1.3f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            MarkStyle.ZIP -> drawZip(path, px(pts[0]), px(pts[1]), scale, w)
        }
    }
}

/**
 * A zipper at real size: a tape about 1 in wide, metal teeth down the middle and a pull at the
 * start of the line, so it reads as a zip at any zoom.
 */
private fun DrawScope.drawZip(path: Path, start: Offset, next: Offset, scale: Float, w: Float) {
    val tape = (0.75f * scale).coerceAtLeast(3f * w)
    val teeth = (0.28f * scale).coerceAtLeast(1.6f * w)
    val pitch = (0.12f * scale).coerceAtLeast(1.4f * w)
    drawPath(path, ZIP_TAPE, style = Stroke(tape, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(path, Color.Black.copy(alpha = 0.25f), style = Stroke(teeth + 1.2f * w, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(path, BRASS, style = Stroke(teeth, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(pitch * 0.55f, pitch * 0.45f))))
    // The pull: a tab hanging off the slider at the start.
    val dx = next.x - start.x
    val dy = next.y - start.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.01f)
    val ux = dx / len
    val uy = dy / len
    val slider = (0.45f * scale).coerceAtLeast(4f * w)
    val tab = Path().apply {
        moveTo(start.x - uy * slider * 0.35f, start.y + ux * slider * 0.35f)
        lineTo(start.x + uy * slider * 0.35f, start.y - ux * slider * 0.35f)
        lineTo(start.x + ux * slider * 1.6f + uy * slider * 0.25f, start.y + uy * slider * 1.6f - ux * slider * 0.25f)
        lineTo(start.x + ux * slider * 1.6f - uy * slider * 0.25f, start.y + uy * slider * 1.6f + ux * slider * 0.25f)
        close()
    }
    drawPath(tab, BRASS)
    drawPath(tab, Color.Black.copy(alpha = 0.45f), style = Stroke(0.8f * w))
    drawCircle(BRASS, slider * 0.45f, start)
    drawCircle(Color.Black.copy(alpha = 0.45f), slider * 0.45f, start, style = Stroke(0.8f * w))
}

private val ZIP_TAPE = Color(0xFF2E2B28)

private fun DrawScope.drawDot(c: Offset, r: Float, kind: DotKind, inks: Inks, w: Float) {
    // The rim never outweighs the rivet itself when zoomed out.
    val rim = minOf(0.8f * w, r * 0.3f)
    when (kind) {
        DotKind.RIVET -> {
            drawCircle(RIVET, r, c)
            drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(rim))
        }
        DotKind.SNAP -> {
            drawCircle(BRASS, r, c)
            drawCircle(Color.Black.copy(alpha = 0.3f), r * 0.55f, c, style = Stroke(rim))
        }
        DotKind.BUTTON -> {
            drawCircle(Color(0xFF8E8E8C), r, c)
            drawCircle(inks.line, r, c, style = Stroke(rim))
        }
    }
}

/** A piece's shapes in inches, built once per change of the piece and reused every frame. */
private class PieceGeo(p: Piece) {
    val outlines = Pieces.outlines(p)
    val fills = outlines.map { path(it, true) }
    val clips = outlines.map { path(Pieces.inset(it, 0.12f), true) }
    val pattern: Path? = if (p.pattern == Pattern.NONE) null else Path().apply {
        outlines.forEach { o -> Pieces.patternLines(o, p.pattern, p.spacing).forEach { addLines(this, it, false) } }
    }
    val bands = Path()
    /** The opening's stitching and the first topstitch row. */
    val stitches = Path()
    /** Second and third rows: left out when zoomed so far out they'd merge with the first. */
    val moreRows = Path()
    val ticks = Path()
    val outline = Path().apply { outlines.forEach { addLines(this, it, true) } }
    /** Its coloured sections, and the lines between them. */
    val sections = Sections.filled(p).map { (poly, cloth) -> path(poly, true) to cloth }
    val sectionLines: Path? = Sections.lines(p).takeIf { it.isNotEmpty() }?.let { lines ->
        Path().apply { lines.forEach { l -> addLines(this, l, false); if (p.mirror) addLines(this, Garments.mirror(l), false) } }
    }

    init {
        outlines.forEach { pts ->
            val edge = Pieces.edgeFacing(pts, Pieces.opening(p))
            if (edge >= 0) {
                addLines(bands, Pieces.openingBand(pts, edge), true)
                val inner = Pieces.inset(pts, 0.6f)
                addLines(stitches, listOf(inner[edge], inner[(edge + 1) % pts.size]), false)
            }
            for (k in 1..p.topstitch) addLines(if (k == 1) stitches else moreRows, Pieces.inset(pts, ROW_FIRST + ROW_GAP * (k - 1)), true)
            if (p.blanket && Pieces.takesBlanket(p)) Pieces.blanketTicks(pts).forEach { (a, b) -> ticks.moveTo(a.x, a.y); ticks.lineTo(b.x, b.y) }
        }
    }

    companion object {
        /** Topstitch rows: the first just inside the edge, then a presser foot apart. */
        const val ROW_FIRST = 0.12f
        const val ROW_GAP = 0.22f

        fun path(pts: List<Pt>, closed: Boolean) = Path().apply { addLines(this, pts, closed) }

        fun addLines(path: Path, pts: List<Pt>, closed: Boolean) {
            if (pts.isEmpty()) return
            path.moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
            if (closed) path.close()
        }

        private val cache = object : LinkedHashMap<Piece, PieceGeo>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Piece, PieceGeo>?) = size > 96
        }

        fun of(p: Piece): PieceGeo = synchronized(cache) { cache.getOrPut(p) { PieceGeo(p) } }
    }
}

/** Draws a piece from its cached shapes, scaled from inches onto the canvas in one transform. */
private fun DrawScope.drawPiece(
    p: Piece,
    px: (Pt) -> Offset,
    scale: Float,
    origin: Offset,
    inks: Inks,
    w: Float,
    selected: Boolean,
    showPoints: Boolean,
    garmentFabric: com.boro.notes.studio.Fabric? = null,
    dims: Dims? = null,
) {
    val geo = PieceGeo.of(p)
    // Inside the transform one unit is an inch: screen-pixel sizes are divided by the scale.
    val k = 1f / scale
    val thread = threadWidth(w, scale) * k
    val dash = PathEffect.dashPathEffect(floatArrayOf(STITCH_ON, STITCH_OFF))
    // Screen pixels between topstitch rows (w is density / zoom).
    val rowGapOnScreen = PieceGeo.ROW_GAP * scale * density / w
    // The cloth is filled on screen (not inside the inch transform) so its texture tiles are drawn
    // at screen size, the same as the garment's own fabric.
    val toScreen = android.graphics.Matrix().apply { setScale(scale, scale); postTranslate(origin.x, origin.y) }
    geo.fills.forEachIndexed { i, fill ->
        // A piece covers what's under it, like real cloth; with no fill of its own it's cut from the garment's fabric.
        val fabric = p.cloth ?: garmentFabric
        val onScreen = android.graphics.Path(fill.asAndroidPath()).apply { transform(toScreen) }.asComposePath()
        if (fabric != null) fillFabric(onScreen, fabric, w * 0.9f) else drawPath(onScreen, inks.paper)
    }
    geo.sections.forEach { (part, cloth) ->
        fillFabric(android.graphics.Path(part.asAndroidPath()).apply { transform(toScreen) }.asComposePath(), cloth, w * 0.9f)
    }
    withTransform({ translate(origin.x, origin.y); scale(scale, scale, Offset.Zero) }) {
        geo.fills.forEachIndexed { i, _ ->
            geo.pattern?.let { pat ->
                clipPath(geo.clips[i]) {
                    drawPath(
                        pat, if (p.pattern.sashiko) SASHIKO_THREAD else TOPSTITCH,
                        style = Stroke(if (p.pattern.sashiko) thread * 1.4f else thread, cap = StrokeCap.Butt, pathEffect = if (p.pattern.sashiko) null else dash),
                    )
                }
            }
        }
        // A shadow inside an opening edge plus its stitching: a hemmed opening, not a sealed patch.
        drawPath(geo.bands, Color.Black.copy(alpha = 0.38f))
        drawPath(geo.stitches, TOPSTITCH, style = Stroke(thread, pathEffect = dash))
        if (rowGapOnScreen >= 3f * density) drawPath(geo.moreRows, TOPSTITCH, style = Stroke(thread, pathEffect = dash))
        drawPath(geo.ticks, SASHIKO_THREAD, style = Stroke(thread * 1.4f, cap = StrokeCap.Round))
        // Outlines thin out when zoomed far out too, so a small piece still reads as a shape.
        val edge = ((if (selected) 0.12f else 0.07f)).coerceIn((if (selected) 1.6f else 0.8f) * w * k, (if (selected) 2.6f else 1.6f) * w * k)
        geo.sectionLines?.let { drawPath(it, inks.line, style = Stroke(0.07f.coerceIn(0.8f * w * k, 1.4f * w * k), cap = StrokeCap.Butt, join = StrokeJoin.Round)) }
        drawPath(geo.outline, if (selected) inks.select else inks.line, style = Stroke(edge, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawMarks(Marks.of(p), px, scale, w)
    Pieces.hardware(p).forEach { h ->
        val r = when (h.kind) { DotKind.SNAP -> 0.32f; DotKind.BUTTON -> 0.3f; DotKind.RIVET -> 0.15f }
        drawDot(px(Pt(h.x, h.y)), r * scale, h.kind, inks, w)
    }
    if (showPoints) {
        val pts = p.pts()
        Pieces.handles(p, dims).map { pts[it] }.forEach { pt ->
            drawCircle(Color.White, 7f * w, px(pt))
            drawCircle(inks.select, 4.5f * w, px(pt))
        }
    }
}

/** A small read-only drawing of a garment's front, fitted into [modifier]. */
@Composable
fun GarmentPreview(g: Garment, modifier: Modifier, ink: Color = Color(0xFF2B2B2B), side: GarmentSide = GarmentSide.FRONT) {
    val d = remember(g, side) { Garments.draw(g, side) }
    val panels = rememberPanels(g, side)
    val sections = remember(d, g, side) { Sections.lines(d, g.art(side)) }
    val paper = MaterialTheme.colorScheme.surface
    Canvas(modifier) {
        val b = d.bounds
        val scale = minOf(size.width / b.width, size.height / b.height)
        val origin = Offset((size.width - b.width * scale) / 2 - b.minX * scale, (size.height - b.height * scale) / 2 - b.minY * scale)
        drawGarment(d, g.art(side), panels, scale, origin, Inks(ink, paper, ink.copy(alpha = 0.3f), ink), lineScale = 0.6f, fabric = g.cloth, sections = sections)
    }
}

/**
 * The blueprint editor. The base garment is generated from your measurements and locked; it
 * changes only through typed sizes. Pieces sit on it as layers: pick one in Layers (or tap it) and
 * only that one moves, takes points, hardware or fabric. Tools follow the app's one-popup pattern.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GarmentEditor(draft: GarmentDraft, vm: DesignsViewModel) {
    val cs = MaterialTheme.colorScheme
    val g = draft.garment
    val side = draft.side
    val art = g.art(side)
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    var tool by rememberSaveable { mutableStateOf(GTool.MOVE) }
    var selectedId by rememberSaveable(side) { mutableStateOf<String?>(null) }
    val selected = art.pieces.firstOrNull { it.id == selectedId }
    var removePoints by rememberSaveable { mutableStateOf(false) }
    var hardwareKind by rememberSaveable { mutableStateOf(DotKind.RIVET) }
    var markLine by rememberSaveable { mutableStateOf(true) }
    var markStyle by rememberSaveable { mutableStateOf(MarkStyle.STITCH) }
    var markMirror by rememberSaveable { mutableStateOf(false) }
    var markErase by rememberSaveable { mutableStateOf(false) }
    var sectionCurve by rememberSaveable { mutableStateOf(false) }
    var sectionBoth by rememberSaveable { mutableStateOf(true) }
    var sectionErase by rememberSaveable { mutableStateOf(false) }
    // Starts on a colour that shows on this garment: its own would seem to do nothing.
    var fabric by rememberSaveable { mutableStateOf(Sections.contrast(g)) }
    var fillBoth by rememberSaveable { mutableStateOf(false) }
    // Your own colour for fills (null = the fabric's), and the texture they're drawn with.
    var fillColour by rememberSaveable { mutableStateOf<Long?>(null) }
    var fillWeave by rememberSaveable { mutableStateOf(com.boro.notes.studio.Weave.TWILL) }
    // A fabric from the mill or your swatch book, over the rest (kept as JSON so it survives a turn of the phone).
    var fillSwatchJson by rememberSaveable { mutableStateOf<String?>(null) }
    val fillSwatch = remember(fillSwatchJson) { fillSwatchJson?.let { com.boro.notes.studio.Loom.decode("[$it]").firstOrNull() } }
    fun setFillSwatch(sw: com.boro.notes.studio.Swatch?) { fillSwatchJson = sw?.let { com.boro.notes.studio.Loom.encode(listOf(it)).removePrefix("[").removeSuffix("]") } }
    val swatchBook by vm.swatches.collectAsStateWithLifecycle()
    val fillCloth = com.boro.notes.studio.cloth(fabric, fillColour, fillWeave, fillSwatch)!!
    var clearFill by rememberSaveable { mutableStateOf(false) }
    var pickedLandmark by rememberSaveable(g.kind) { mutableStateOf(Garments.mainLandmark(g.kind)) }
    val landmarks = Garments.landmarks(g.kind)
    val landmark = if (pickedLandmark in landmarks) pickedLandmark else Garments.mainLandmark(g.kind)
    // Pieces and marks mirror onto the other leg, or the other side of a top.
    val pair = if (g.kind.top) "sides" else "legs"
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chip by remember { mutableStateOf<String?>(null) }
    // A fabric sent over from the mill: pick up the Fill tool with it.
    val pendingFill by vm.pendingFill.collectAsStateWithLifecycle()
    LaunchedEffect(pendingFill) {
        pendingFill?.let { sw ->
            setFillSwatch(sw)
            clearFill = false
            tool = GTool.FILL
            chip = "Tap any piece or panel to fill it with ${sw.name}"
            vm.consumePendingFill()
        }
    }
    // The base only changes with sizes and features, not with pieces, so dragging a piece doesn't redraw it.
    val baseKey = g.copy(front = com.boro.notes.garment.SideArt(), back = com.boro.notes.garment.SideArt())
    val drawing = remember(baseKey, side) { Garments.draw(g, side) }
    val panels = rememberPanels(g, side)
    val sections = remember(drawing, art.marks) { Sections.lines(drawing, art) }
    val text = rememberTextMeasurer()
    val current by rememberUpdatedState(g)
    val currentSelected by rememberUpdatedState(selected)
    val inks = Inks(line = cs.onSurface, paper = cs.surfaceContainer, guide = cs.primary.copy(alpha = 0.7f), select = cs.primary)
    val units = g.units
    fun updatePiece(record: Boolean = true, change: (Piece) -> Piece) {
        val id = selectedId ?: return
        vm.changeGarment(record) { Pieces.update(it, side, id, change) }
    }

    // A tap with Fill (or with Sections): the piece, panel or section under the finger takes the fabric.
    fun fillAt(at: Pt) {
        val now = vm.garment.value?.garment ?: return
        // Any piece you tap takes the fabric (the top one under your finger), not only the picked one.
        val hit = now.art(side).pieces.lastOrNull { p -> !p.hidden && Pieces.outlines(p).any { com.boro.notes.studio.Pad.contains(it, at) } }
        if (hit != null && hit.locked) { chip = "${hit.name} is locked"; return }
        if (hit == null && Garments.spot(now, side, at) == null) { chip = "Tap inside the garment to colour it"; return }
        if (hit == null && clearFill) { vm.changeGarment { Garments.unfill(it, side, at) }; return }
        // A rolled fabric goes into your swatch book the first time it's used.
        val sw = if (clearFill) null else fillSwatch?.let { if (it.id.isEmpty()) vm.keepSwatch(it).also { k -> setFillSwatch(k) } else it }
        val seed = if (clearFill) null else com.boro.notes.garment.FillSeed(at.x, at.y, fabric, fillColour, fillWeave, sw)
        if (hit != null) selectedId = hit.id
        // A line drawn across with Marks divides what it crosses, like one drawn with Sections.
        val cut = if (seed == null) now else Sections.cutAtMarks(now, side, at)
        val next = if (hit != null) Pieces.update(cut, side, hit.id) { x ->
            // Only the section under your finger, when the piece has sections.
            Sections.fill(x, at, seed) ?: if (seed == null) x.copy(fabric = null, colour = null, weave = null, swatch = null) else x.copy(fabric = fabric, colour = fillColour, weave = fillWeave, swatch = sw)
        } else Garments.fill(cut, side, at, fabric, fillColour, fillWeave, sw).let { if (fillBoth) Garments.fillMirrored(it, side, at, fabric, fillColour, fillWeave, sw) else it }
        if (seed != null && Sections.clothAt(now, side, at) == seed.cloth && (next == now || Sections.clothAt(next, side, at) == seed.cloth) && cut == now) chip = "It's ${seed.cloth?.name ?: "that colour"} already · pick another colour in Fill"
        vm.changeGarment { next }
    }

    Surface(Modifier.fillMaxSize().testTag(TAG_GARMENT_EDITOR), color = cs.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::close, modifier = Modifier.testTag(TAG_BACK)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Box(Modifier.weight(1f)) {
                    PlainField(draft.name, vm::rename, Garments.name(g.kind, g.fit), MaterialTheme.typography.titleLarge, Modifier.testTag("garment-name"))
                }
                Box {
                    var open by remember { mutableStateOf(false) }
                    IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(text = { Text("Measurements") }, leadingIcon = { Icon(Icons.Filled.Straighten, null) }, onClick = { open = false; vm.openMeasurements(g.profileId) })
                        DropdownMenuItem(text = { Text("Delete design") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { open = false; confirmDelete = true })
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // One button for the side: it shows the side you're on and turns the garment over.
                val other = if (side == GarmentSide.FRONT) GarmentSide.BACK else GarmentSide.FRONT
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(cs.secondaryContainer).clickable { vm.setGarmentSide(other) }
                        .padding(horizontal = 12.dp, vertical = 9.dp).testTag("garment-side-swap"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.SwapHoriz, "Turn to the ${other.label.lowercase()}", tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text(" " + side.label, style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer)
                }
                // Used less often, so they live up here: add a piece, the base garment, its features.
                ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                    ToolPopup(Icons.Filled.AddBox, "Add piece", "garment-add") { close ->
                        fun added(make: (com.boro.notes.garment.Garment) -> Pair<com.boro.notes.garment.Garment, String>) {
                            close()
                            var newId: String? = null
                            vm.changeGarment { gg -> make(gg).also { newId = it.second }.first }
                            selectedId = newId
                            tool = GTool.MOVE
                        }
                        if (!g.kind.top) ActionRow(Icons.Filled.Add, "Double knee", "add-KNEE") { added { Pieces.add(it, side, PieceKind.KNEE) } }
                        if (Pieces.makeElbow(drawing.dims, "x") != null) {
                            ActionRow(Icons.Filled.Add, "Elbow patch", "add-ELBOW") { added { gg -> Pieces.addElbow(gg, side) ?: (gg to "") } }
                        }
                        ActionRow(Icons.Filled.Add, "Patch pocket", "add-PATCH") { added { Pieces.add(it, side, PieceKind.PATCH) } }
                        ActionRow(Icons.Filled.Add, "Rectangle panel", "add-PANEL") { added { Pieces.add(it, side, PieceKind.PANEL) } }
                        ActionRow(Icons.Filled.Add, "Round panel", "add-ROUND") { added { Pieces.addRound(it, side) } }
                    }

                    ToolPopup(Icons.Filled.Checkroom, "Garment", "garment-sizes") { _ ->
                        if (profiles.isNotEmpty()) {
                            PopupSection("Measurements") {
                                ChoiceChips(profiles.map { it.name.ifBlank { "Untitled" } }, profiles.indexOfFirst { it.id == g.profileId }, "garment-profile") { i ->
                                    vm.changeGarment { Garments.applyProfile(it, profiles[i]) }
                                }
                            }
                        }
                        ActionRow(Icons.Filled.Straighten, if (profiles.isEmpty()) "Add your measurements" else "Edit measurements", "garment-edit-measurements") { vm.openMeasurements(g.profileId) }
                        if (g.kind.fits.size > 1) {
                            PopupSection("Fit") {
                                ChoiceChips(g.kind.fits.map { it.label }, g.kind.fits.indexOf(g.fit), "garment-fit") { i -> vm.changeGarment { it.copy(fit = g.kind.fits[i]) } }
                            }
                        }
                        PopupSection("Garment fabric") {
                            Column {
                                FabricDots(if (g.colour == null && g.swatch == null) g.fabric ?: -1 else -1) { f -> vm.changeGarment { it.copy(fabric = f, colour = null, swatch = null) } }
                                if (g.cloth != null) TextButton(onClick = { vm.changeGarment { it.copy(fabric = null, colour = null, swatch = null) } }) { Text("No fabric (line drawing)") }
                            }
                        }
                        if (swatchBook.isNotEmpty()) SwatchStrip("Garment from your swatch book", swatchBook, g.swatch?.id, cs.onSurfaceVariant, "garment-swatch") { sw ->
                            vm.changeGarment { it.copy(swatch = sw) }
                        }
                        PopupSection("Garment colour") {}
                        HexColourPicker(g.colour, "garment-colour") { c -> vm.changeGarment { it.copy(colour = c, fabric = it.fabric ?: 0, swatch = null) } }
                        PopupSection("Garment texture") {}
                        WeaveDots(g.swatch?.weave ?: g.weave ?: com.boro.notes.studio.Weave.TWILL, (g.cloth ?: FABRICS[0]).base) { wv ->
                            vm.changeGarment { it.copy(weave = wv, fabric = it.fabric ?: 0, swatch = it.swatch?.copy(weave = wv)) }
                        }
                        PopupSection("Units") {
                            ChoiceChips(Units.entries.map { it.label }, units.ordinal, "garment-units") { i -> vm.changeGarment { it.copy(units = Units.entries[i]) } }
                        }
                    }
                    ToolPopup(Icons.Filled.Straighten, "Sizes", "garment-measure-sizes") { _ ->
                        PopupSection("Sizes, laid flat · tap a number to type it") {}
                        Garments.sizes(g.kind).forEach { s ->
                            NumberStepper(s.label, drawing.dims.get(s.key), units, "size-${s.key}", tweaked = g.tweaks.containsKey(s.key)) { v ->
                                vm.changeGarment { Garments.setSize(it, s.key, v) }
                            }
                        }
                        PopupSection(if (g.kind.top) "Landmarks, down from the shoulder" else "Landmarks, down from the waist") {
                            Column {
                                Garments.landmarkLines(drawing.dims).forEach { (label, v) ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(Garments.format(v, units), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        ActionRow(Icons.Filled.RestartAlt, "Back to my measurements", "garment-reset", enabled = g.tweaks.isNotEmpty()) { vm.changeGarment { Garments.resetSizes(it) } }
                    }
                    ToolPopup(Icons.Filled.Tune, "Features", "garment-features") { _ ->
                        val ft = g.features
                        Garments.featureToggles(g.kind).groupBy { it.group }.forEach { (group, toggles) ->
                            PopupSection(group) {}
                            toggles.forEach { t ->
                                ToggleRow(t.label, null, t.get(ft), "feature-${t.key}") { v -> vm.changeGarment { it.copy(features = t.set(it.features, v)) } }
                            }
                        }
                        if (!g.kind.top) Text(
                            "Double knees are a piece now: Add piece › Double knee, then shape it.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    selected?.name ?: "Base (locked)",
                    style = MaterialTheme.typography.labelLarge, color = if (selected != null) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp).clickable { selectedId = null }.testTag("garment-selected"),
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().deskPaper(rememberDesk())) {
                val dens = LocalDensity.current
                val wPx = with(dens) { maxWidth.toPx() }
                val hPx = with(dens) { maxHeight.toPx() }
                val f: GBounds = drawing.bounds
                val fit = minOf(wPx / f.width, hPx / f.height) * 0.94f
                val baseOrigin = Offset((wPx - f.width * fit) / 2 - f.minX * fit, (hPx - f.height * fit) / 2 - f.minY * fit)
                // Pan and zoom move the drawn layer on the GPU (graphicsLayer below), so a drag doesn't
                // recompose or redraw the garment; only the gesture reads them, not composition.
                val currentFit by rememberUpdatedState(fit)
                val currentBaseOrigin by rememberUpdatedState(baseOrigin)
                val touch = with(dens) { 24.dp.toPx() }
                val live = remember { mutableStateListOf<Pt>() }
                val currentArt by rememberUpdatedState(art)
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .testTag(TAG_GARMENT_CANVAS)
                        .pointerInput(tool, removePoints, hardwareKind, fabric, fillColour, fillWeave, fillSwatchJson, clearFill, side, selectedId, markLine, markStyle, markMirror, markErase, sectionCurve, sectionBoth, sectionErase) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                chip = null
                                fun inches(o: Offset): Pt {
                                    val sc = currentFit * zoom
                                    val or = currentBaseOrigin * zoom + pan
                                    return Pt((o.x - or.x) / sc, (o.y - or.y) / sc)
                                }
                                down.consume()
                                val start = inches(down.position)
                                val tol = touch / (currentFit * zoom)
                                val piece = currentSelected?.takeIf { !it.locked }
                                // What a drag does: move a point, move the piece, or pan.
                                val vertex = if (tool == GTool.POINTS && piece != null && !removePoints) Pieces.nearestVertex(piece, start, tol, drawing.dims) else null
                                // Marks: everything they can snap to, worked out once per touch.
                                val sectionTool = tool == GTool.SECTION && !sectionErase
                                val markTool = (tool == GTool.MARK && !markErase) || sectionTool
                                val targets = if (markTool) Marks.targets(drawing, currentArt) else emptyList()
                                val corners = if (markTool) Marks.corners(targets) else emptyList()
                                val markStart = if (markTool) Marks.snap(start, targets, tol * 0.8f, corners)?.at ?: start else start
                                val drawsLine = sectionTool || (markTool && markLine)
                                val seams = Garments.seams(drawing.dims)
                                // A side handle (Move tool): drag it to lengthen or widen the piece from that side.
                                val sideHandle = if (tool == GTool.MOVE && piece != null) Pieces.sideHandles(piece).filter { it.second.dist(start) <= tol * 1.1f }.minByOrNull { it.second.dist(start) }?.first else null
                                val onPiece = piece != null && Pieces.outlines(piece).any { com.boro.notes.studio.Pad.contains(it, start) }
                                val mirrored = piece != null && piece.mirror && !com.boro.notes.studio.Pad.contains(piece.pts(), start)
                                val dragsPiece = tool == GTool.MOVE && onPiece && sideHandle == null
                                if (vertex != null || dragsPiece || sideHandle != null) vm.garmentCheckpoint()
                                var multi = false
                                var moved = false
                                // How far and how long the finger went: a wobbly tap still fills.
                                var reach = 0f
                                var lasted = 0L
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2 && vertex == null && !dragsPiece && sideHandle == null && !(drawsLine && moved)) {
                                        multi = true
                                        live.clear()
                                        val c = event.calculateCentroid()
                                        val newZoom = (zoom * event.calculateZoom()).coerceIn(0.6f, 6f)
                                        val k = newZoom / zoom
                                        pan = c - (c - pan) * k + event.calculatePan()
                                        zoom = newZoom
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    reach = maxOf(reach, (ch.position - down.position).getDistance())
                                    lasted = ch.uptimeMillis - down.uptimeMillis
                                    if (reach > viewConfiguration.touchSlop) moved = true
                                    ch.consume()
                                    if (multi || !moved) continue
                                    val at = inches(ch.position)
                                    when {
                                        drawsLine -> {
                                            if (sectionTool && sectionCurve) {
                                                // A curve follows the finger; its ends find the edges by themselves.
                                                if (live.isEmpty()) live.add(markStart)
                                                if (at.dist(live.last()) > 0.15f) live.add(at)
                                                continue
                                            }
                                            val end = Marks.lineEnd(markStart, at, targets, Pieces.seamDirection(seams, at), tol * 0.8f, corners)
                                            live.clear()
                                            live.addAll(listOf(markStart, end))
                                            chip = "Line " + Garments.number(end.dist(markStart), units) + " " + units.label
                                        }
                                        sideHandle != null -> {
                                            val horizontal = sideHandle == Side4.LEFT || sideHandle == Side4.RIGHT
                                            val v = Garments.snapToStep(if (horizontal) at.x else at.y, units)
                                            val stretched = Pieces.stretch(piece!!, sideHandle, v, drawing.dims)
                                            updatePiece(record = false) { stretched }
                                            val b = Pieces.bounds(stretched)
                                            chip = if (horizontal) "Width " + Garments.number(b.width, units) + " " + units.label
                                            else "Height " + Garments.number(b.height, units) + " " + units.label
                                        }
                                        vertex != null -> {
                                            val pts = piece!!.pts()
                                            val n = listOf(pts[(vertex - 1 + pts.size) % pts.size], pts[(vertex + 1) % pts.size])
                                            val snapped = Pieces.snapPoint(at, n, current, tol * 0.7f)
                                            updatePiece(record = false) { Pieces.movePoint(piece, vertex, snapped, drawing.dims) }
                                            chip = "Point · " + Garments.format(snapped.y, units) + " down from waist"
                                        }
                                        dragsPiece -> {
                                            val dx = (at.x - start.x) * if (mirrored) -1f else 1f
                                            val (sx, sy) = Pieces.snapMove(piece!!, dx, at.y - start.y, units)
                                            val movedPiece = Pieces.move(piece, sx, sy)
                                            updatePiece(record = false) { movedPiece }
                                            val main = Garments.mainLandmark(g.kind)
                                            val above = Pieces.topFrom(movedPiece, drawing.dims, main)
                                            val word = main.label.lowercase()
                                            chip = "Top " + Garments.number(kotlin.math.abs(above), units) + " " + units.label + if (above >= 0) " above $word" else " below $word"
                                        }
                                        else -> pan += ch.position - ch.previousPosition
                                    }
                                }
                                if (moved || multi) chip = null
                                if (drawsLine && moved && !multi && sectionTool && live.size >= 2) {
                                    val raw = live.toList()
                                    val line = if (raw.size == 2) raw else Garments.smooth(com.boro.notes.sketch.Geometry.rdp(raw, 0.3f), 6)
                                    val next = Sections.add(current, side, line, sectionBoth, currentSelected?.id)
                                    if (next == null) chip = "Draw it across a panel or piece"
                                    else { vm.changeGarment { next }; chip = "Cut in two · tap a section to colour it" }
                                } else if (drawsLine && moved && !multi && live.size == 2 && live[0].dist(live[1]) > 0.15f) {
                                    val m = Mark(Pieces.flat(live.toList()), markStyle, markMirror)
                                    vm.changeGarment { Marks.add(it, side, m) }
                                }
                                live.clear()
                                val wobble = tool == GTool.FILL && !multi && reach < touch * 0.8f && lasted < 300
                                if (multi || (moved && !wobble)) return@awaitEachGesture
                                // A tap.
                                when (tool) {
                                    GTool.MOVE -> selectedId = Pieces.pieceAt(current.art(side), start)?.id
                                    GTool.POINTS -> if (piece != null) {
                                        val i = Pieces.nearestVertex(piece, start, tol, drawing.dims)
                                        if (removePoints && i != null) updatePiece { Pieces.removePoint(it, i) }
                                        else if (i == null) Pieces.insertPoint(piece, start, tol)?.let { np -> updatePiece { np } }
                                    } else selectedId = Pieces.pieceAt(current.art(side), start)?.id
                                    GTool.MARK -> when {
                                        markErase -> vm.changeGarment { Marks.removeNear(it, side, start, tol) }
                                        !markLine -> vm.changeGarment { Marks.add(it, side, Mark(Pieces.flat(listOf(markStart)), markStyle, markMirror)) }
                                        else -> chip = "Drag to draw a line · its ends snap to edges and corners"
                                    }
                                    GTool.SECTION -> if (sectionErase) vm.changeGarment { Sections.removeNear(it, side, start, tol) }
                                    else fillAt(start)
                                    GTool.HARDWARE -> if (piece != null) updatePiece { Pieces.toggleHardware(it, start, hardwareKind, tol * 1.5f) }
                                    else selectedId = Pieces.pieceAt(current.art(side), start)?.id
                                    GTool.FILL -> fillAt(start)
                                }
                            }
                        }
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                ) {
                    // Lines keep their width on screen however far you zoom (this redraws on zoom, not on pan).
                    drawGarment(
                        drawing, art, panels, fit, baseOrigin, inks, lineScale = 1f / zoom,
                        selected = selectedId, showPoints = tool == GTool.POINTS, text = text, fabric = g.cloth,
                        handles = if (tool == GTool.MOVE && selected != null && !selected.locked) Pieces.sideHandles(selected).map { it.second } else emptyList(),
                        live = when {
                            live.isEmpty() -> null
                            tool == GTool.SECTION -> Mark(Pieces.flat(live.toList()), MarkStyle.LINE, split = true)
                            else -> Mark(Pieces.flat(live.toList()), markStyle, markMirror)
                        },
                        sections = sections,
                    )
                }
                val hint = chip ?: when {
                    selected?.locked == true -> "This layer is locked · unlock it in Layers"
                    tool == GTool.MOVE && selected == null -> "Tap a piece to pick it · Add piece to start · pinch to zoom"
                    tool == GTool.MOVE -> "Drag the piece, or a side handle to lengthen or widen it"
                    tool == GTool.POINTS && selected == null -> "Pick a piece to change its points"
                    tool == GTool.POINTS && removePoints -> "Tap a point to take it away"
                    tool == GTool.POINTS -> "Drag a point (it squares up and snaps to seams) · tap an edge to add one"
                    tool == GTool.MARK && markErase -> "Tap a point or line to take it away"
                    tool == GTool.MARK && markLine && markStyle == MarkStyle.ZIP -> "Drag to draw a zip · its ends snap to edges, corners and seams"
                    tool == GTool.MARK && markLine -> "Drag to draw a ${when (markStyle) { MarkStyle.STITCH -> "stitch"; MarkStyle.DOTS -> "dotted"; MarkStyle.LINE, MarkStyle.ZIP -> "solid" }} line · ends snap to edges, corners and pocket lines"
                    tool == GTool.MARK -> "Tap to add a point · it snaps to edges, corners and pocket lines"
                    tool == GTool.HARDWARE && selected == null -> "Pick a piece, then tap its corners or edges"
                    tool == GTool.HARDWARE && !Pieces.takesHardware(selected!!) -> "Round panels don't take hardware"
                    tool == GTool.HARDWARE -> "Tap a corner or edge to add ${hardwareKind.label.lowercase()} · tap it again to remove"
                    tool == GTool.SECTION && sectionErase -> "Tap a section line to take it away"
                    tool == GTool.SECTION -> "Drag across a panel or piece to cut it in two · tap a section to colour it"
                    tool == GTool.FILL && clearFill -> "Tap a piece to give it the garment's fabric again, or a panel to clear it"
                    tool == GTool.FILL -> "Tap any piece, panel or section to fill it"
                    else -> null
                }
                if (hint != null) {
                    Text(
                        hint, style = MaterialTheme.typography.labelLarge, color = cs.inverseOnSurface,
                        modifier = Modifier.align(Alignment.TopCenter).padding(10.dp).clip(RoundedCornerShape(50)).background(cs.inverseSurface.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp, vertical = 6.dp).testTag("garment-hint"),
                    )
                }
                val moved by remember { androidx.compose.runtime.derivedStateOf { zoom != 1f || pan != Offset.Zero } }
                if (moved) {
                    Text(
                        "Fit view", style = MaterialTheme.typography.labelLarge, color = cs.onPrimary,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(cs.primary)
                            .clickable { zoom = 1f; pan = Offset.Zero }.padding(horizontal = 12.dp, vertical = 6.dp).testTag("garment-fit"),
                    )
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Layers: list, the picked piece's size and place, its stitching.
                ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                    ToolPopup(Icons.Filled.Layers, "Layers", "garment-layers") { _ ->
                        art.pieces.asReversed().forEach { p ->
                            LayerRow(
                                p, selected = p.id == selectedId, units = units, pair = pair,
                                onPick = { selectedId = p.id },
                                onHide = { vm.changeGarment { Pieces.update(it, side, p.id) { x -> x.copy(hidden = !x.hidden) } } },
                                onLock = { vm.changeGarment { Pieces.update(it, side, p.id) { x -> x.copy(locked = !x.locked) } } },
                                onUp = { vm.changeGarment { Pieces.reorder(it, side, p.id, 1) } },
                                onDown = { vm.changeGarment { Pieces.reorder(it, side, p.id, -1) } },
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().clickable { selectedId = null }
                                .background(if (selectedId == null) cs.primary.copy(alpha = 0.14f) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 10.dp).testTag("layer-base"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Text("  Base · ${Garments.name(g.kind, g.fit)}", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (art.pieces.isEmpty()) {
                            Text(
                                "No pieces on the ${side.label.lowercase()} yet. Add piece puts one on top.",
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                    ToolPopup(Icons.Filled.Edit, "Piece", "garment-piece") { close ->
                        if (selected == null) {
                            Text(
                                "Pick a piece first: tap it, or choose it in Layers.",
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        } else {
                            PieceSettings(
                                selected, drawing.dims, units, landmark, landmarks, pair, { pickedLandmark = it },
                                onChange = { change -> updatePiece(change = change) },
                                onDuplicate = {
                                    close()
                                    var newId: String? = null
                                    vm.changeGarment { gg -> Pieces.duplicate(gg, side, selected.id).also { newId = it.second }.first }
                                    selectedId = newId
                                },
                                onSplit = {
                                    close()
                                    var newId: String? = null
                                    vm.changeGarment { gg -> Pieces.split(gg, side, selected.id).also { newId = it.second }.first }
                                    if (newId != null) chip = "Split · drag a side handle to shorten each part"
                                },
                                onDelete = {
                                    close()
                                    vm.changeGarment { Pieces.remove(it, side, selected.id) }
                                    selectedId = null
                                },
                            )
                        }
                    }
                    ToolPopup(Icons.Filled.Texture, "Stitching", "garment-stitch") { _ ->
                        if (selected == null) {
                            Text(
                                "Pick a piece first: tap it, or choose it in Layers.",
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        } else StitchSettings(selected) { change -> updatePiece(change = change) }
                    }
                }
                // What a touch on the canvas does.
                ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                    ToolPopup(Icons.Filled.OpenWith, "Move", "garment-move", selected = tool == GTool.MOVE, onSelect = { tool = GTool.MOVE }) { _ ->
                        Text(
                            "Tap a piece to pick it, then drag it. It lands on ¼ in steps; type exact spots in Piece.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    ToolPopup(Icons.Filled.Timeline, "Points", "garment-points", selected = tool == GTool.POINTS, onSelect = { tool = GTool.POINTS }) { _ ->
                        ToggleRow("Take points away", "Tap a point to remove it", removePoints, "garment-remove-points") { removePoints = it }
                        Text(
                            "Drag a point: it squares up with its neighbours (level, plumb, or square to the seam) and sits on a seam or landmark when near. Tap an edge to add a point, e.g. to angle a double knee's bottom. A double knee shows only its corners: its sides follow the seam.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    ToolPopup(Icons.Filled.LinearScale, "Marks", "garment-marks", selected = tool == GTool.MARK, accent = TOPSTITCH, onSelect = { tool = GTool.MARK }) { close ->
                        PopupSection("Add") {
                            ChoiceChips(listOf("Line", "Point"), if (markLine) 0 else 1, "mark-kind") { markLine = it == 0; markErase = false; close() }
                        }
                        PopupSection("Line look") {
                            ChoiceChips(MarkStyle.entries.map { it.label }, markStyle.ordinal, "mark-style") { markStyle = MarkStyle.entries[it] }
                        }
                        ToggleRow("Both $pair", "Off a piece, also draw it on the other ${pair.dropLast(1)}", markMirror, "mark-mirror") { markMirror = it }
                        ToggleRow("Rub out", "Tap a point or line to take it away", markErase, "mark-erase") { markErase = it }
                        ActionRow(Icons.Filled.Delete, "Clear marks off the base", "mark-clear", enabled = art.marks.any { !it.split }) { close(); vm.changeGarment { Marks.clearBase(it, side) } }
                        Text(
                            "Ends snap to piece corners and edges, seams, the outline and pocket lines. A line squares up (level, plumb, along or across the seam). Drawn on a piece, it moves with that piece.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    ToolPopup(Icons.Filled.RadioButtonChecked, "Hardware", "garment-hardware", selected = tool == GTool.HARDWARE, accent = if (hardwareKind == DotKind.RIVET) RIVET else BRASS, onSelect = { tool = GTool.HARDWARE }) { close ->
                        PopupSection("Tap a corner or edge of the piece") {
                            ChoiceChips(DotKind.entries.map { it.label }, hardwareKind.ordinal, "hardware-kind") { hardwareKind = DotKind.entries[it]; close() }
                        }
                        // A zip is a line, so it's drawn with the Marks tool: its ends snap to edges and corners.
                        ActionRow(Icons.Filled.Add, "Zipper · drag along an edge or seam", "hardware-zip") {
                            close()
                            tool = GTool.MARK
                            markLine = true
                            markStyle = MarkStyle.ZIP
                            markErase = false
                        }
                    }
                    ToolPopup(Icons.Filled.Splitscreen, "Sections", "garment-sections", selected = tool == GTool.SECTION, onSelect = { tool = GTool.SECTION }) { close ->
                        if (g.kind.top) {
                            ActionRow(Icons.Filled.Add, "Yoke across the top", "section-yoke") {
                                close()
                                val next = Sections.addYoke(g, side)
                                if (next != null) vm.changeGarment { next }
                                // Straight on to colouring it, both halves of a front at once.
                                tool = GTool.FILL
                                clearFill = false
                                fillBoth = true
                                chip = if (next == null) "There's a yoke already · tap it to colour it" else "Yoke added · tap it to colour it"
                            }
                        }
                        PopupSection(if (g.kind.top) "Or drag your own line" else "Drag a line across") {
                            ChoiceChips(listOf("Straight", "Curved"), if (sectionCurve) 1 else 0, "section-line") { sectionCurve = it == 1; sectionErase = false; close() }
                        }
                        ToggleRow("Both $pair", "A line on one half also cuts the other", sectionBoth, "section-both") { sectionBoth = it }
                        ToggleRow("Rub out", "Tap a section line to take it away", sectionErase, "section-erase") { sectionErase = it; if (it) close() }
                        ActionRow(Icons.Filled.Delete, "Clear sections on the ${side.label.lowercase()}", "section-clear", enabled = Sections.any(art)) { close(); vm.changeGarment { Sections.clear(it, side) } }
                        Text(
                            "A line cuts what it crosses in two, right to the edges. Then tap a section to colour it; pick the colour in Fill.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    ToolPopup(
                        Icons.Filled.FormatColorFill, "Fabric fill", "garment-fill", selected = tool == GTool.FILL,
                        accent = Color(fillCloth.base), onSelect = { tool = GTool.FILL },
                    ) { close ->
                        PopupSection("Fabric · then tap a piece or panel") {
                            FabricDots(if (fillColour == null && fillSwatch == null) fabric else -1) { fabric = it; fillColour = null; setFillSwatch(null); clearFill = false; close() }
                        }
                        // Patterned cloth from the fabric mill: your kept swatches, a random roll, or the mill itself.
                        SwatchStrip(
                            if (swatchBook.isEmpty()) "Swatch book · roll one or keep some in the mill" else "Swatch book",
                            swatchBook, fillSwatch?.id?.ifEmpty { null }, cs.onSurfaceVariant, "fill-swatch",
                        ) { setFillSwatch(it); clearFill = false; close() }
                        if (fillSwatch != null && fillSwatch.id.isEmpty()) {
                            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                SwatchSquare(fillSwatch, true, size = 32.dp)
                                Text("  " + fillSwatch.name, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                        ActionRow(Icons.Filled.Casino, "Roll a random fabric", "fill-roll") { setFillSwatch(vm.rollFill()); clearFill = false }
                        ActionRow(Icons.Filled.Texture, "Open the fabric mill", "fill-mill") { vm.openMill() }
                        PopupSection("Or your own colour") {}
                        HexColourPicker(fillColour, "fill-colour", onSquare = close) { fillColour = it; setFillSwatch(null); clearFill = false }
                        PopupSection("Texture") {}
                        WeaveDots(fillSwatch?.weave ?: fillWeave, fillCloth.base) { wv -> if (fillSwatch != null) setFillSwatch(fillSwatch.copy(weave = wv)) else fillWeave = wv; clearFill = false }
                        ToggleRow("Both sides", "Also colour the same panel on the other side", fillBoth, "garment-fill-both") { fillBoth = it }
                        ToggleRow("Remove fill", "Pieces go back to the garment's fabric", clearFill, "garment-clear-fill") { clearFill = it }
                    }
                }
                ToolGroup(cs.surfaceContainerHighest, cs.onSurface) {
                    ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", "garment-undo", enabled = draft.canUndo) { vm.undo() }
                    ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", "garment-redo", enabled = draft.canRedo) { vm.redo() }
                }
            }
        }
    }
    if (confirmDelete) ConfirmDeleteDialog("this design", onConfirm = vm::deleteOpenDesign, onDismiss = { confirmDelete = false })
}

/** One layer in the Layers popup: pick, show/hide, lock, move up/down. */
@Composable
private fun LayerRow(p: Piece, selected: Boolean, units: Units, pair: String, onPick: () -> Unit, onHide: () -> Unit, onLock: () -> Unit, onUp: () -> Unit, onDown: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(if (selected) cs.primary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onPick).padding(start = 12.dp).testTag("layer-${p.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(p.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Pieces.sizeLabel(p, units) + if (p.mirror) " · both $pair" else "", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        IconButton(onClick = onHide, modifier = Modifier.size(36.dp).testTag("layer-hide-${p.id}")) {
            Icon(if (p.hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (p.hidden) "Show" else "Hide", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onLock, modifier = Modifier.size(36.dp).testTag("layer-lock-${p.id}")) {
            Icon(if (p.locked) Icons.Filled.Lock else Icons.Filled.LockOpen, if (p.locked) "Unlock" else "Lock", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onUp, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.ArrowUpward, "Up", modifier = Modifier.size(18.dp)) }
        IconButton(onClick = onDown, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.ArrowDownward, "Down", modifier = Modifier.size(18.dp)) }
    }
}

/** The picked piece's settings: placement by number, size, stitching, opening, pattern, mirror. */
@Composable
private fun PieceSettings(
    p: Piece,
    d: com.boro.notes.garment.Dims,
    units: Units,
    landmark: Landmark,
    landmarks: List<Landmark>,
    pair: String,
    onLandmark: (Landmark) -> Unit,
    onChange: ((Piece) -> Piece) -> Unit,
    onDuplicate: () -> Unit,
    onSplit: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val b = Pieces.bounds(p)
    Text(p.name, style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(horizontal = 16.dp))
    PopupSection("Place the top edge from") {
        ChoiceChips(landmarks.map { it.label }, landmarks.indexOf(landmark), "piece-landmark") { onLandmark(landmarks[it]) }
    }
    val above = Pieces.topFrom(p, d, landmark)
    NumberStepper(if (above >= 0) "Top, above ${landmark.label.lowercase()}" else "Top, below ${landmark.label.lowercase()} (minus)", above, units, "piece-top") { v ->
        onChange { Pieces.setTopFrom(it, d, landmark, v) }
    }
    if (p.kind != PieceKind.KNEE && p.kind != PieceKind.PATCH) {
        PopupSection("Shape") {
            ChoiceChips(listOf("Rectangle", "Circle"), if (p.round) 1 else 0, "piece-shape") { i -> onChange { Pieces.setShape(it, i == 1) } }
        }
        if (p.round) ToggleRow("Keep it round", "Off: stretch it into an oval", p.keepRatio, "piece-keep-ratio") { v -> onChange { it.copy(keepRatio = v) } }
    }
    NumberStepper(if (p.round) "Height (across)" else "Height", b.height, units, "piece-height") { v -> onChange { Pieces.setHeight(it, v, d) } }
    if (p.kind != PieceKind.KNEE && !(p.round && p.keepRatio)) NumberStepper("Width", b.width, units, "piece-width") { v -> onChange { Pieces.setWidth(it, v) } }
    ToggleRow("Both $pair", "Mirror it onto the other ${pair.dropLast(1)}", p.mirror, "piece-mirror") { v -> onChange { it.copy(mirror = v) } }
    if (!p.round) ActionRow(Icons.Filled.ContentCut, "Split in two", "piece-split", onClick = onSplit)
    ActionRow(Icons.Filled.ContentCopy, "Duplicate", "piece-duplicate", onClick = onDuplicate)
    ActionRow(Icons.Filled.Delete, "Delete piece", "piece-delete", onClick = onDelete)
}

/** The picked piece's stitching: topstitch rows, opening, quilting or sashiko, edge, hardware. Only what suits the piece shows. */
@Composable
private fun StitchSettings(p: Piece, onChange: ((Piece) -> Piece) -> Unit) {
    Text(p.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
    PopupSection("Topstitch rows") {
        ChoiceChips(listOf("0", "1", "2", "3"), p.topstitch, "piece-topstitch") { i -> onChange { it.copy(topstitch = i) } }
    }
    val openings = Pieces.openings(p)
    if (openings.size > 1) {
        PopupSection(if (p.kind == PieceKind.KNEE) "Left open (knee-pad slot)" else "Opening (hemmed edge)") {
            ChoiceChips(openings.map { it.label }, openings.indexOf(Pieces.opening(p)), "piece-opening") { i -> onChange { it.copy(opening = openings[i]) } }
        }
    }
    PopupSection("Quilting") {
        val quilts = Pattern.entries.filter { !it.sashiko && it != Pattern.NONE }
        ChoiceChips(quilts.map { it.label }, quilts.indexOf(p.pattern), "piece-quilt") { i -> onChange { Pieces.setPattern(it, quilts[i]) } }
    }
    PopupSection("Sashiko") {
        val sashiko = Pattern.entries.filter { it.sashiko }
        ChoiceChips(sashiko.map { it.label }, sashiko.indexOf(p.pattern), "piece-sashiko") { i -> onChange { Pieces.setPattern(it, sashiko[i]) } }
    }
    if (p.pattern != Pattern.NONE) {
        ActionRow(Icons.Filled.Delete, "Remove ${p.pattern.label.lowercase()}", "piece-no-pattern") { onChange { Pieces.setPattern(it, Pattern.NONE) } }
        PopupSection("Pattern scale") {
            ChoiceChips(com.boro.notes.garment.PatternScale.entries.map { it.label }, Pieces.scaleOf(p).ordinal, "piece-scale") { i ->
                onChange { Pieces.setScale(it, com.boro.notes.garment.PatternScale.entries[i]) }
            }
        }
    }
    if (Pieces.takesBlanket(p)) ToggleRow("Blanket stitch edge", "Like a sashiko patch", p.blanket, "piece-blanket") { v -> onChange { it.copy(blanket = v) } }
    if (p.hardware.isNotEmpty()) {
        ActionRow(Icons.Filled.Delete, "Remove its hardware", "piece-clear-hardware") { onChange { it.copy(hardware = emptyList()) } }
    }
}

/** A size you set exactly: − and + by ¼ in (½ cm), or tap the number to type it. */
@Composable
private fun NumberStepper(label: String, inches: Float, units: Units, tag: String, tweaked: Boolean = false, onSet: (Float) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var typing by remember { mutableStateOf(false) }
    val step = units.step / units.perInch
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label + if (tweaked) " •" else "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 2)
        IconButton(onClick = { onSet(Garments.snapToStep(inches - step, units)) }, modifier = Modifier.size(36.dp).testTag("$tag-minus")) { Icon(Icons.Filled.Remove, "Less") }
        Text(
            Garments.number(inches, units) + " " + units.label,
            style = MaterialTheme.typography.bodyLarge, color = cs.primary,
            modifier = Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(8.dp)).clickable { typing = true }.padding(horizontal = 6.dp, vertical = 6.dp).testTag("$tag-value"),
        )
        IconButton(onClick = { onSet(Garments.snapToStep(inches + step, units)) }, modifier = Modifier.size(36.dp).testTag("$tag-plus")) { Icon(Icons.Filled.Add, "More") }
    }
    if (typing) {
        var text by remember { mutableStateOf("%.2f".format(inches * units.perInch).trimEnd('0').trimEnd('.')) }
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    text, { text = it }, singleLine = true, suffix = { Text(units.label) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.testTag("$tag-input"),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    text.replace(',', '.').toFloatOrNull()?.let { onSet(it / units.perInch) }
                    typing = false
                }, modifier = Modifier.testTag("$tag-ok")) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { typing = false }) { Text("Cancel") } },
        )
    }
}

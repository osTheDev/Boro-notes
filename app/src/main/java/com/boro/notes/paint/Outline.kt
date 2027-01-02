package com.boro.notes.paint

import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.LineKind
import com.boro.notes.garment.MarkStyle
import com.boro.notes.garment.Marks
import com.boro.notes.garment.Pieces
import com.boro.notes.garment.Sections
import com.boro.notes.sketch.Pt
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * A garment outline locked under a painting. It is never part of the pixels: it's kept as lines
 * (canvas px) next to the picture, so no tool can paint over, erase or move it for good. Each time
 * pixels are shown it is laid in ([OutlineMask.compose]), and the paint bucket stops at its seams.
 */

/** EDGE is the silhouette, SEAM a seam or pocket edge, DETAIL stitching, buttons and rivets. */
@Serializable
enum class OutlineKind { EDGE, SEAM, DETAIL }

/** UNDER shows only where nothing is painted yet; OVER stays on top of the paint. */
@Serializable
enum class OutlinePlace(val label: String) { UNDER("Under paint"), OVER("On top"), HIDDEN("Hidden") }

/** One line, as x,y pairs in canvas px. [covers]: a patch, hiding the lines beneath it. */
@Serializable
data class OutlineLine(
    val points: List<Int>,
    val kind: OutlineKind,
    val closed: Boolean = false,
    val dashed: Boolean = false,
    val covers: Boolean = false,
) {
    fun pts(): List<PPt> = points.chunked(2).mapNotNull { if (it.size == 2) PPt(it[0] + 0.5f, it[1] + 0.5f) else null }
}

@Serializable
data class PaintOutline(
    /** What it was made from, e.g. "Hoodie, back"; names an untitled painting. */
    val name: String,
    val lines: List<OutlineLine>,
    /** x of the garment's centre line, which Mirror paints across. */
    val axis: Float,
    val place: OutlinePlace = OutlinePlace.UNDER,
    val faint: Boolean = false,
    val details: Boolean = true,
    /** The paint bucket stops at the outline and seams, even where paint covers them. */
    val stopsFill: Boolean = true,
    /** Background colours the canvas has had: pixels in one of these count as not painted. */
    val grounds: List<Long> = listOf(0xFFFFFFFF),
)

/** A garment laid out on a new canvas of [w] × [h] px. */
class OutlinedCanvas(val w: Int, val h: Int, val outline: PaintOutline)

object GarmentOutline {
    /** Long side of a tall (trousers) or wide (sleeves out) canvas; both give about 20 px an inch. */
    private const val TALL_W = 720
    private const val TALL_H = 960
    private const val WIDE_W = 1280
    private const val WIDE_H = 960
    private const val MARGIN = 28

    /** [g]'s [side] with its visible pieces and marks, centred on a canvas that suits its shape. */
    fun of(g: Garment, side: GarmentSide, name: String): OutlinedCanvas {
        val d = Garments.draw(g, side)
        val art = g.art(side)
        val base = d.lines.filter { it.kind != LineKind.GUIDE }
        val pieces = art.pieces.filter { !it.hidden }
        val all = base.flatMap { it.pts } + pieces.flatMap { p -> Pieces.outlines(p).flatten() }
        // Centred on the centre front, so Mirror matches the garment.
        val halfW = max(1f, all.maxOf { abs(it.x) })
        val minY = all.minOf { it.y }
        val height = max(1f, all.maxOf { it.y } - minY)
        val tall = halfW * 2 <= height
        val w = if (tall) TALL_W else WIDE_W
        val h = if (tall) TALL_H else WIDE_H
        val scale = min((w - 2 * MARGIN) / (halfW * 2), (h - 2 * MARGIN) / height)
        val axis = w / 2f
        val top = (h - height * scale) / 2f
        fun line(pts: List<Pt>, kind: OutlineKind, closed: Boolean = false, dashed: Boolean = false, covers: Boolean = false) =
            OutlineLine(thin(pts.map { PPt(axis + it.x * scale, top + (it.y - minY) * scale) }), kind, closed, dashed, covers)
        fun dot(x: Float, y: Float, r: Float): OutlineLine {
            // At least a ring you can make out.
            val rr = max(r, 2.5f / scale)
            return line((0 until 16).map { i -> val a = 2 * PI * i / 16; Pt(x + rr * cos(a).toFloat(), y + rr * sin(a).toFloat()) }, OutlineKind.DETAIL, closed = true)
        }
        fun marks(marks: List<com.boro.notes.garment.Mark>) = marks.filterNot { it.split }.mapNotNull { m ->
            val pts = m.pts()
            when {
                pts.isEmpty() -> null
                m.isPoint -> dot(pts[0].x, pts[0].y, 0.1f)
                else -> line(pts, OutlineKind.DETAIL, dashed = m.style == MarkStyle.STITCH || m.style == MarkStyle.DOTS)
            }
        }
        val out = ArrayList<OutlineLine>()
        base.filter { it.kind == LineKind.STITCH }.forEach { out += line(it.pts, OutlineKind.DETAIL, it.closed, dashed = true) }
        base.filter { it.kind == LineKind.SEAM }.forEach { out += line(it.pts, OutlineKind.SEAM, it.closed) }
        Sections.lines(d, art).forEach { out += line(it, OutlineKind.SEAM) }
        d.dots.forEach { out += dot(it.at.x, it.at.y, it.r) }
        out += marks(Marks.all(art.marks))
        pieces.forEach { p ->
            Pieces.outlines(p).forEach { out += line(it, OutlineKind.SEAM, closed = true, covers = true) }
            Sections.lines(p).forEach { l -> out += line(l, OutlineKind.SEAM); if (p.mirror) out += line(l.map { Pt(-it.x, it.y) }, OutlineKind.SEAM) }
            Pieces.hardware(p).forEach { out += dot(it.x, it.y, 0.17f) }
            out += marks(Marks.of(p))
        }
        // The silhouette last, so a panel that runs to the seam doesn't thin it.
        base.filter { it.kind == LineKind.OUTLINE }.forEach { out += line(it.pts, OutlineKind.EDGE, it.closed) }
        return OutlinedCanvas(w, h, PaintOutline(name, out, axis))
    }

    /** Whole pixels, without points that are nearly on top of each other. */
    private fun thin(pts: List<PPt>): List<Int> {
        val out = ArrayList<Int>()
        pts.forEachIndexed { i, p ->
            val x = floor(p.x).toInt()
            val y = floor(p.y).toInt()
            val n = out.size
            val near = n >= 2 && abs(out[n - 2] - x) + abs(out[n - 1] - y) < 3
            if (!near || (i == pts.lastIndex && (out[n - 2] != x || out[n - 1] != y))) { out += x; out += y }
        }
        return out
    }
}

/** [outline] drawn at one canvas size: which pixels each kind of line covers. */
class OutlineMask(val outline: PaintOutline, val w: Int, val h: Int) {
    private val cells = Raster(w, h, IntArray(w * h))
    private val grounds = outline.grounds.map { it.toInt() }.toIntArray()

    init {
        outline.lines.forEach { l ->
            val pts = l.pts()
            if (l.covers && pts.size > 2) cells.fillPolygon(pts, 0)
            if (l.kind == OutlineKind.DETAIL && !outline.details) return@forEach
            val (size, code) = when (l.kind) { OutlineKind.EDGE -> 3 to EDGE; OutlineKind.SEAM -> 2 to SEAM; OutlineKind.DETAIL -> 1 to DETAIL }
            if (l.dashed) dashes(pts, code) else cells.polyline(pts, size, Tip.SQUARE, code, l.closed)
        }
    }

    /** Whether the paint bucket stops at pixel [i]: the outline and seams, not stitching. */
    fun isWall(i: Int) = cells.px[i] >= SEAM

    /** The walls the bucket keeps to now, or null when it may run through. */
    val walls: ((Int) -> Boolean)? = if (outline.stopsFill && outline.place != OutlinePlace.HIDDEN) ::isWall else null

    /** [r]'s pixels in [rect] (inside the canvas) with the outline laid in, row by row. */
    fun compose(r: Raster, rect: IRect): IntArray {
        val out = IntArray(rect.w * rect.h)
        for (y in rect.t until rect.b) {
            System.arraycopy(r.px, y * w + rect.l, out, (y - rect.t) * rect.w, rect.w)
            if (outline.place == OutlinePlace.HIDDEN) continue
            for (x in rect.l until rect.r) {
                val code = cells.px[y * w + x]
                if (code == 0) continue
                val i = (y - rect.t) * rect.w + (x - rect.l)
                if (outline.place == OutlinePlace.OVER || out[i] in grounds) out[i] = ink(out[i], code)
            }
        }
        return out
    }

    /** The line's colour over [under]: dark on light, light on dark, so it always shows. */
    private fun ink(under: Int, code: Int): Int {
        val r = (under shr 16) and 255
        val g = (under shr 8) and 255
        val b = under and 255
        val line = if (0.299f * r + 0.587f * g + 0.114f * b < 105f) 0xF2EDE2 else 0x2B2B2B
        val k = (if (code == DETAIL) 0.6f else 0.9f) * (if (outline.faint) 0.35f else 1f)
        fun mix(from: Int, to: Int) = (from + (to - from) * k).roundToInt()
        return 0xFF000000.toInt() or (mix(r, (line shr 16) and 255) shl 16) or (mix(g, (line shr 8) and 255) shl 8) or mix(b, line and 255)
    }

    private fun dashes(pts: List<PPt>, code: Int) {
        var along = 0f
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val n = max(1, hypot(b.x - a.x, b.y - a.y).roundToInt())
            for (k in 0 until n) {
                if ((along + k) % (DASH_ON + DASH_OFF) < DASH_ON) {
                    val t = k.toFloat() / n
                    cells.set(floor(a.x + (b.x - a.x) * t).toInt(), floor(a.y + (b.y - a.y) * t).toInt(), code)
                }
            }
            along += n
        }
    }

    private companion object {
        const val DETAIL = 1
        const val SEAM = 2
        const val EDGE = 3
        const val DASH_ON = 5
        const val DASH_OFF = 3
    }
}

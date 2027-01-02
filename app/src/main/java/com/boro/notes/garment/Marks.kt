package com.boro.notes.garment

import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos

/*
 * Marks: points and stitch/dot lines you put on a garment with a finger. Their ends snap to piece
 * corners and edges, the base's seams, outline and pocket lines, and other marks; a line squares
 * up (level, plumb, along or across the seam) unless an edge is closer. A mark drawn on a piece
 * belongs to it and moves, stretches and mirrors with it; anywhere else it sits on the base.
 * Plain Kotlin, tested in GarmentTest.
 */

@Serializable
enum class MarkStyle(val label: String) { STITCH("Stitch"), DOTS("Dots"), LINE("Line"), ZIP("Zip") }

@Serializable
data class Mark(
    /** x,y pairs in inches: one pair is a point, two or more a line. */
    val points: List<Float>,
    val style: MarkStyle = MarkStyle.STITCH,
    /** Also drawn on the other leg (marks on a piece follow the piece's own mirror instead). */
    val mirror: Boolean = false,
    /** A section line: it cuts the panel or piece it crosses in two (see Sections.kt). */
    val split: Boolean = false,
) {
    fun pts(): List<Pt> = points.chunked(2).mapNotNull { if (it.size == 2) Pt(it[0], it[1]) else null }
    val isPoint get() = points.size <= 2
}

/** Where a finger lands: on a corner, on an edge (the segment it sits on), or free. */
data class MarkSnap(val at: Pt, val corner: Boolean, val edge: Pair<Pt, Pt>?)

object Marks {
    /** A turn sharper than this makes a vertex a corner you can snap to (curves stay smooth). */
    private const val CORNER_DEG = 25.0

    /** Every line a mark can snap to: base lines (not landmark guides), visible pieces and other marks. */
    fun targets(d: GarmentDrawing, art: SideArt): List<List<Pt>> =
        d.lines.filter { it.kind != LineKind.GUIDE }.map { if (it.closed) it.pts + it.pts.first() else it.pts } +
            art.pieces.filter { !it.hidden }.flatMap { p -> Pieces.outlines(p).map { it + it.first() } + of(p).map { it.pts() } } +
            all(art.marks).map { it.pts() }

    /** Ends of open lines and sharp turns: the spots worth landing on exactly. */
    fun corners(lines: List<List<Pt>>): List<Pt> {
        val out = ArrayList<Pt>()
        for (l in lines) {
            if (l.isEmpty()) continue
            val closed = l.size > 2 && l.first().dist(l.last()) < 1e-3f
            if (l.size == 1) { out += l[0]; continue }
            if (!closed) { out += l.first(); out += l.last() }
            val n = if (closed) l.size - 1 else l.size
            for (i in 0 until n) {
                if (!closed && (i == 0 || i == n - 1)) continue
                val a = l[(i - 1 + n) % n]
                val b = l[i]
                val c = l[(i + 1) % n]
                if (turn(a, b, c) > CORNER_DEG) out += b
            }
        }
        return out
    }

    private fun turn(a: Pt, b: Pt, c: Pt): Double {
        val u = b - a
        val v = c - b
        val lu = u.length()
        val lv = v.length()
        if (lu < 1e-5f || lv < 1e-5f) return 0.0
        val k = ((u.x * v.x + u.y * v.y) / (lu * lv)).toDouble().coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(k))
    }

    fun nearestOnSegment(p: Pt, a: Pt, b: Pt): Pt {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        if (len2 == 0f) return a
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        return Pt(a.x + ab.x * t, a.y + ab.y * t)
    }

    /** The corner within [tol], else the nearest point on an edge within [tol], else null. */
    fun snap(at: Pt, lines: List<List<Pt>>, tol: Float, corners: List<Pt> = corners(lines)): MarkSnap? {
        corners.minByOrNull { it.dist(at) }?.takeIf { it.dist(at) <= tol }?.let { return MarkSnap(it, true, null) }
        var best: MarkSnap? = null
        var bestD = tol
        for (l in lines) for (i in 0 until l.size - 1) {
            val q = nearestOnSegment(at, l[i], l[i + 1])
            val dd = q.dist(at)
            if (dd < bestD) { bestD = dd; best = MarkSnap(q, false, l[i] to l[i + 1]) }
        }
        return best
    }

    /** Where a line's far end lands: a corner, else squared up with [start], slid onto a nearby edge. */
    fun lineEnd(start: Pt, at: Pt, lines: List<List<Pt>>, seamDir: Pt, tol: Float, corners: List<Pt> = corners(lines)): Pt {
        val s = snap(at, lines, tol, corners)
        if (s != null && s.corner) return s.at
        val v = at - start
        val len = v.length()
        var dir: Pt? = null
        if (len > 0.2f) {
            val dirs = listOf(Pt(1f, 0f), Pt(0f, 1f), seamDir, Pt(-seamDir.y, seamDir.x))
            dir = dirs.firstOrNull { d -> abs((v.x * d.x + v.y * d.y) / len) > cos(Math.toRadians(7.0)).toFloat() }
        }
        if (dir != null) {
            val t = v.x * dir.x + v.y * dir.y
            val squared = Pt(start.x + dir.x * t, start.y + dir.y * t)
            // Squared and on an edge both: where the squared line meets that edge.
            if (s?.edge != null) {
                val hit = cross(start, dir, s.edge.first, s.edge.second)
                if (hit != null && hit.dist(at) <= tol * 1.5f) return hit
                return s.at
            }
            // Squared, and an edge just past or short of it along the same line.
            snap(squared, lines, tol * 0.6f, emptyList())?.edge?.let { e -> cross(start, dir, e.first, e.second)?.let { if (it.dist(squared) <= tol) return it } }
            return squared
        }
        return s?.at ?: at
    }

    /** Where the line through [p] along [dir] crosses the segment a–b, if it does. */
    private fun cross(p: Pt, dir: Pt, a: Pt, b: Pt): Pt? {
        val e = b - a
        val den = dir.x * e.y - dir.y * e.x
        if (abs(den) < 1e-6f) return null
        val u = ((a.x - p.x) * dir.y - (a.y - p.y) * dir.x) / den
        if (u < -0.01f || u > 1.01f) return null
        return Pt(a.x + e.x * u, a.y + e.y * u)
    }

    /** A piece's marks as drawn: mirrored with the piece. */
    fun of(p: Piece): List<Mark> = if (p.mirror) p.marks + p.marks.map(::mirrored) else p.marks

    /** Marks on the base as drawn, mirrored ones twice. */
    fun all(marks: List<Mark>): List<Mark> = marks + marks.filter { it.mirror }.map(::mirrored)

    private fun mirrored(m: Mark) = m.copy(points = m.points.mapIndexed { i, v -> if (i % 2 == 0) -v else v }, mirror = false)

    /** True if [pt] is inside the outline or on its edge. */
    private fun onOrIn(outline: List<Pt>, pt: Pt): Boolean {
        if (Pad.contains(outline, pt)) return true
        for (i in outline.indices) if (nearestOnSegment(pt, outline[i], outline[(i + 1) % outline.size]).dist(pt) < 0.06f) return true
        return false
    }

    /** Adds [mark] to the top unlocked piece it lies on (so it moves with it), else to the base. */
    fun add(g: Garment, side: GarmentSide, mark: Mark): Garment {
        val art = g.art(side)
        val pts = mark.pts()
        if (pts.isEmpty()) return g
        val owner = art.pieces.lastOrNull { p -> !p.hidden && !p.locked && p.pts().size >= 3 && pts.all { onOrIn(p.pts(), it) } }
        if (owner != null) return Pieces.update(g, side, owner.id) { it.copy(marks = it.marks + mark.copy(mirror = false)) }
        return g.withArt(side, art.copy(marks = art.marks + mark))
    }

    /** How far [at] is from the mark. */
    fun distance(m: Mark, at: Pt): Float {
        val pts = m.pts()
        if (pts.size == 1) return pts[0].dist(at)
        return (0 until pts.size - 1).minOfOrNull { nearestOnSegment(at, pts[it], pts[it + 1]).dist(at) } ?: Float.MAX_VALUE
    }

    /** Takes away the mark or section line nearest [at] (within [tol]). */
    fun removeNear(g: Garment, side: GarmentSide, at: Pt, tol: Float): Garment =
        removeMark(g, side, at, tol).let { if (it == g) Sections.removeNear(g, side, at, tol) else it }

    /** Pieces' marks first, top layer first; section lines are left to [Sections]. */
    private fun removeMark(g: Garment, side: GarmentSide, at: Pt, tol: Float): Garment {
        val art = g.art(side)
        for (p in art.pieces.asReversed()) {
            if (p.hidden || p.locked) continue
            val i = p.marks.indices.filter { k -> val m = p.marks[k]; !m.split && (distance(m, at) <= tol || (p.mirror && distance(mirrored(m), at) <= tol)) }
                .minByOrNull { k -> minOf(distance(p.marks[k], at), distance(mirrored(p.marks[k]), at)) }
            if (i != null) return Pieces.update(g, side, p.id) { it.copy(marks = it.marks.filterIndexed { k, _ -> k != i }) }
        }
        val i = art.marks.indices.filter { k -> val m = art.marks[k]; !m.split && (distance(m, at) <= tol || (m.mirror && distance(mirrored(m), at) <= tol)) }
            .minByOrNull { k -> minOf(distance(art.marks[k], at), distance(mirrored(art.marks[k]), at)) } ?: return g
        return g.withArt(side, art.copy(marks = art.marks.filterIndexed { k, _ -> k != i }))
    }

    /** Takes every mark off the base of this side (pieces keep theirs, and so do sections). */
    fun clearBase(g: Garment, side: GarmentSide): Garment = g.art(side).let { a -> g.withArt(side, a.copy(marks = a.marks.filter { it.split })) }
}

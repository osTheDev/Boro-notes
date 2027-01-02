package com.boro.notes.garment

import com.boro.notes.sketch.Geometry
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * Sections: a line across a panel of the base or across a piece cuts it in two, and each side takes
 * its own colour or fabric (a yoke across the top of a jacket). The lines are marks with
 * [Mark.split] set; their ends always run to the edge of what they cross, also after the sizes or
 * the piece change. The base's section colours are its [SideArt.fills], a piece's its
 * [Piece.fills]. Plain Kotlin, tested in SectionsTest.
 */
object Sections {
    /** An end this close to an edge (inches) sits on it. */
    private const val ON = 0.06f

    /** An end that ran past an edge by less than this is pulled back to it. */
    private const val PAST = 0.6f

    /** Cutting lines run on a bit: a flood-filled panel is a little bigger than its seams. */
    private const val RUN_ON = 0.4f

    /** Smaller parts (square inches) are slips of the finger, not sections. */
    private const val MIN_AREA = 0.15f

    /** With "both sides" on, an end this near the centre front lands on it, so the two halves join. */
    private const val CENTRE = 0.6f

    // ---- The lines as drawn ----

    /** The base's section lines, their ends on the garment's own seams and outline. */
    fun lines(d: GarmentDrawing, art: SideArt): List<List<Pt>> {
        val marks = art.marks.filter { it.split }
        if (marks.isEmpty()) return emptyList()
        val outline = d.lines.firstOrNull { it.kind == LineKind.OUTLINE }?.pts ?: return emptyList()
        return fitAll(marks, outline, baseWalls(d))
    }

    /** A piece's section lines (without its mirror copy), their ends on its outline. */
    fun lines(p: Piece): List<List<Pt>> {
        val marks = p.marks.filter { it.split }
        val pts = p.pts()
        if (marks.isEmpty() || pts.size < 3) return emptyList()
        return fitAll(marks, pts, listOf(pts + pts.first()))
    }

    /** What a section line on the base runs to: the outline and the seams. */
    private fun baseWalls(d: GarmentDrawing): List<List<Pt>> =
        d.lines.filter { it.kind == LineKind.OUTLINE || it.kind == LineKind.SEAM }.map { if (it.closed) it.pts + it.pts.first() else it.pts }

    private fun fitAll(marks: List<Mark>, outline: List<Pt>, walls: List<List<Pt>>): List<List<Pt>> {
        val done = ArrayList<List<Pt>>()
        for (m in marks) {
            // A line may end on one drawn before it.
            val line = fit(m.pts(), outline, walls + done, m.mirror) ?: continue
            if (!m.mirror) { done += line; continue }
            val other = Garments.mirror(line)
            // Two halves that meet on the centre are one line (a pointed yoke).
            when {
                abs(line.last().x) < 0.01f -> done += line + other.reversed().drop(1)
                abs(line.first().x) < 0.01f -> done += other.reversed() + line.drop(1)
                else -> { done += line; done += other }
            }
        }
        return done
    }

    /**
     * [line] with its ends on [walls]: parts outside [outline] cut off, an end just past an edge
     * pulled back to it, any other end carried on to the next edge. Null when it misses the outline.
     */
    private fun fit(line: List<Pt>, outline: List<Pt>, walls: List<List<Pt>>, mirror: Boolean): List<Pt>? {
        if (line.size < 2) return null
        val a = trim(line, outline) ?: return null
        val b = trim(a.reversed(), outline)?.reversed() ?: return null
        fun onCentre(p: Pt) = mirror && abs(p.x) < 0.01f
        val s = if (onCentre(b.first())) b else reach(b.reversed(), walls).reversed()
        return if (onCentre(s.last())) s else reach(s, walls)
    }

    /** Drops the start of [line] that lies outside [outline]. */
    private fun trim(line: List<Pt>, outline: List<Pt>): List<Pt>? {
        if (Pad.contains(outline, line.first()) || onEdge(line.first(), outline)) return line
        for (i in 0 until line.size - 1) {
            val hit = hits(line[i], line[i + 1], outline).minByOrNull { it.t } ?: continue
            return listOf(hit.at) + line.drop(i + 1)
        }
        return null
    }

    private fun onEdge(p: Pt, ring: List<Pt>) = ring.indices.any { Marks.nearestOnSegment(p, ring[it], ring[(it + 1) % ring.size]).dist(p) < ON }

    /** Puts the last point of [line] on a wall. */
    private fun reach(line: List<Pt>, walls: List<List<Pt>>): List<Pt> {
        val end = line.last()
        val onWall = walls.any { w -> (0 until w.size - 1).any { Marks.nearestOnSegment(end, w[it], w[it + 1]).dist(end) < ON } }
        if (onWall) return line
        val from = line[line.size - 2]
        val len = from.dist(end)
        if (len < 1e-4f) return line
        val far = 100f
        val dir = (end - from) * (1f / len)
        var back: Pt? = null
        var on: Pt? = null
        for (w in walls) for (h in hits(from, end + dir * far, w, closed = false)) {
            val along = h.t * (len + far) - len
            if (along <= 0f) {
                // Pulled back only when it just ran past, and not all the way to the line's own start.
                if (-along <= min(PAST, len * 0.5f) && (back == null || h.at.dist(end) < back!!.dist(end))) back = h.at
            } else if (on == null || h.at.dist(end) < on!!.dist(end)) on = h.at
        }
        val b = back
        val o = on
        val to = when { b == null -> o; o == null -> b; else -> if (o.dist(end) <= b.dist(end)) o else b } ?: return line
        return line.dropLast(1) + to
    }

    private class Hit(val at: Pt, val t: Float, val edge: Int, val u: Float)

    /** Where the segment [a]-[b] crosses [ring]'s edges. */
    private fun hits(a: Pt, b: Pt, ring: List<Pt>, closed: Boolean = true): List<Hit> {
        val r = b - a
        val out = ArrayList<Hit>()
        for (i in 0 until if (closed) ring.size else ring.size - 1) {
            val c = ring[i]
            val e = ring[(i + 1) % ring.size] - c
            val den = r.x * e.y - r.y * e.x
            if (abs(den) < 1e-7f) continue
            val w = c - a
            val t = (w.x * e.y - w.y * e.x) / den
            val u = (w.x * r.y - w.y * r.x) / den
            // The far end belongs to the next edge, so a line through a corner counts once.
            if (t < 0f || t > 1f || u < 0f || (if (closed) u >= 1f else u > 1f)) continue
            out += Hit(a + r * t, t, i, u)
        }
        return out
    }

    // ---- Cutting ----

    /** [poly] cut by every line that runs right across it (or across a part of it). */
    fun cut(poly: List<Pt>, lines: List<List<Pt>>): List<List<Pt>> {
        var parts = listOf(poly)
        // A line can end on another one, so go round until nothing more is cut.
        repeat(lines.size + 1) {
            val next = parts.flatMap { p -> lines.fold(listOf(p)) { acc, l -> acc.flatMap { cutAll(it, l, 0) } } }
            if (next.size == parts.size) return parts
            parts = next
        }
        return parts
    }

    private fun cutAll(poly: List<Pt>, line: List<Pt>, depth: Int): List<List<Pt>> {
        val (a, b) = cutOnce(poly, line).takeIf { depth < 12 } ?: return listOf(poly)
        return cutAll(a, line, depth + 1) + cutAll(b, line, depth + 1)
    }

    private class Cross(val at: Pt, val s: Float, val seg: Int, val edge: Int, val u: Float)

    /** The two sides of the first stretch of [line] that runs through [poly], or null. */
    private fun cutOnce(poly: List<Pt>, line: List<Pt>): Pair<List<Pt>, List<Pt>>? {
        if (poly.size < 3 || line.size < 2) return null
        val n = line.size
        fun out(from: Pt, to: Pt) = (to - from).let { v -> to + v * (RUN_ON / max(1e-4f, v.length())) }
        val ext = line.toMutableList().apply { this[0] = out(line[1], line[0]); this[n - 1] = out(line[n - 2], line[n - 1]) }
        val at = FloatArray(n)
        for (i in 1 until n) at[i] = at[i - 1] + ext[i].dist(ext[i - 1])
        val crossings = (0 until n - 1).flatMap { i ->
            hits(ext[i], ext[i + 1], poly).map { Cross(it.at, at[i] + it.t * (at[i + 1] - at[i]), i, it.edge, it.u) }
        }.sortedBy { it.s }
        for ((p, q) in crossings.zipWithNext()) {
            val mid = (p.s + q.s) / 2
            // Only where the line itself runs, not its run-on.
            if (q.s - p.s < 0.05f || mid < RUN_ON || mid > at[n - 1] - RUN_ON) continue
            val i = (0 until n - 1).first { mid <= at[it + 1] || it == n - 2 }
            val k = (mid - at[i]) / max(1e-6f, at[i + 1] - at[i])
            if (!Pad.contains(poly, ext[i] + (ext[i + 1] - ext[i]) * k)) continue
            val chord = listOf(p.at) + ext.subList(p.seg + 1, q.seg + 1) + q.at
            val one = tidy(chord + walk(poly, q, p))
            val two = tidy(chord.reversed() + walk(poly, p, q))
            if (one.size >= 3 && two.size >= 3 && area(one) >= MIN_AREA && area(two) >= MIN_AREA) return one to two
        }
        return null
    }

    /** The corners of [poly] passed going forward from [a] to [b], both on its edges. */
    private fun walk(poly: List<Pt>, a: Cross, b: Cross): List<Pt> {
        if (a.edge == b.edge && b.u >= a.u) return emptyList()
        val out = ArrayList<Pt>()
        var i = a.edge
        do { i = (i + 1) % poly.size; out += poly[i] } while (i != b.edge)
        return out
    }

    private fun tidy(ring: List<Pt>) = ring.filterIndexed { i, p -> p.dist(ring[(i + ring.size - 1) % ring.size]) > 1e-4f }

    fun area(poly: List<Pt>) = Geometry.polygonArea(poly).let { abs(it) }

    /** A point well inside [poly]; then other, tighter ones. */
    private fun insides(poly: List<Pt>): List<Pt> {
        val top = poly.minOf { it.y }
        val h = poly.maxOf { it.y } - top
        val out = ArrayList<Pair<Pt, Float>>()
        for (k in 1..11) {
            val y = top + h * k / 12f + 0.0007f
            val xs = poly.indices.mapNotNull { i ->
                val a = poly[i]
                val b = poly[(i + 1) % poly.size]
                if ((a.y > y) != (b.y > y)) a.x + (b.x - a.x) * (y - a.y) / (b.y - a.y) else null
            }.sorted()
            xs.chunked(2).forEach { if (it.size == 2) out += Pt((it[0] + it[1]) / 2, y) to min(it[1] - it[0], min(k, 12 - k) * h / 6f) }
        }
        return out.sortedByDescending { it.second }.map { it.first }
    }

    // ---- Pieces ----

    /** The parts a piece is cut into: just its outline when no line crosses it. */
    fun of(p: Piece): List<List<Pt>> = p.pts().let { if (it.size < 3) emptyList() else cut(it, lines(p)) }

    /** The piece's coloured sections, ready to fill, mirrored too. */
    fun filled(p: Piece): List<Pair<List<Pt>, com.boro.notes.studio.Fabric>> {
        if (p.fills.isEmpty()) return emptyList()
        val parts = of(p)
        val own = p.fills.mapNotNull { f -> f.cloth?.let { c -> parts.firstOrNull { Pad.contains(it, Pt(f.x, f.y)) }?.let { it to c } } }
        return if (p.mirror) own + own.map { (poly, c) -> Garments.mirror(poly) to c } else own
    }

    /** Fills the section of [p] under [at], or gives it the piece's own cloth back ([seed] null). Null when the piece has no sections. */
    fun fill(p: Piece, at: Pt, seed: FillSeed?): Piece? {
        val parts = of(p)
        if (parts.size < 2) return null
        val spot = if (p.mirror && !Pad.contains(p.pts(), at)) Pt(-at.x, at.y) else at
        val part = parts.firstOrNull { Pad.contains(it, spot) } ?: return p
        val rest = p.fills.filterNot { Pad.contains(part, Pt(it.x, it.y)) }
        return p.copy(fills = if (seed == null) rest else rest + seed.copy(x = spot.x, y = spot.y))
    }

    /** [to]'s sections coloured the way [from] was in the same spots (after a line is added or removed, or the piece is cut in two). */
    fun carry(from: Piece, to: Piece): Piece {
        if (from.fills.isEmpty()) return to
        val old = of(from)
        fun seedAt(q: Pt): FillSeed? = old.firstOrNull { Pad.contains(it, q) }?.let { part -> from.fills.lastOrNull { Pad.contains(part, Pt(it.x, it.y)) } }
        val fills = of(to).mapNotNull { part -> insides(part).firstOrNull()?.let { q -> seedAt(q)?.copy(x = q.x, y = q.y) } }
        if (of(to).size > 1) return to.copy(fills = fills)
        // One section left: its colour is the piece's own again.
        val f = fills.firstOrNull() ?: return to.copy(fills = emptyList())
        return to.copy(fills = emptyList(), fabric = f.fabric, colour = f.colour, weave = f.weave, swatch = f.swatch)
    }

    // ---- Adding and taking away ----

    /**
     * Cuts what [pts] runs across in two: the [picked] piece if the line crosses it, else the top
     * piece the line lies on, else the base. With [both], a line on one half of the base also cuts
     * the other half. Colours stay as they were until you fill a section. Null when it cuts nothing.
     */
    fun add(g: Garment, side: GarmentSide, pts: List<Pt>, both: Boolean = false, picked: String? = null): Garment? {
        if (pts.size < 2) return null
        val art = g.art(side)
        fun usable(p: Piece) = !p.hidden && !p.locked && p.pts().size >= 3
        fun lands(p: Piece, line: List<Pt>): Piece? {
            val next = p.copy(marks = p.marks + Mark(Pieces.flat(line), MarkStyle.LINE, split = true))
            return if (of(next).size > of(p).size) carry(p, next) else null
        }
        fun onto(p: Piece): Garment? = (lands(p, pts) ?: if (p.mirror) lands(p, Garments.mirror(pts)) else null)?.let { n -> Pieces.update(g, side, p.id) { n } }
        art.pieces.firstOrNull { it.id == picked && usable(it) }?.let { p -> onto(p)?.let { return it } }
        art.pieces.lastOrNull { p -> usable(p) && Pieces.outlines(p).any { o -> pts.all { Pad.contains(o, it) || onEdge(it, o) } } }
            ?.let { p -> onto(p)?.let { return it } }

        val d = Garments.draw(g, side)
        val mark = baseMark(pts, both)
        val before = lines(d, art)
        val after = lines(d, art.copy(marks = art.marks + mark))
        val added = after.drop(before.size)
        if (added.sumOf { l -> l.zipWithNext { p, q -> p.dist(q).toDouble() }.sum() } < 0.5) return null
        val next = g.withArt(side, art.copy(marks = art.marks + mark))
        // A filled panel keeps its colour on both sides of the new line.
        val extra = ArrayList<FillSeed>()
        for (f in art.fills) {
            val was = Garments.panel(g, side, Pt(f.x, f.y)) ?: continue
            val parts = cut(was, added)
            if (parts.size < 2) continue
            parts.filterNot { Pad.contains(it, Pt(f.x, f.y)) }.forEach { part ->
                // Not a spot on a pocket inside the panel: that would fill the pocket.
                insides(part).take(6).firstOrNull { q -> Garments.panel(next, side, q)?.let { area(it) > area(part) * 0.6f } == true }
                    ?.let { extra += f.copy(x = it.x, y = it.y) }
            }
        }
        val a = next.art(side)
        return next.withArt(side, a.copy(fills = a.fills + extra))
    }

    /** The mark for a line on the base; [both] only for one that stays on its half. */
    private fun baseMark(pts: List<Pt>, both: Boolean): Mark {
        fun mark(line: List<Pt>, mirror: Boolean) = Mark(Pieces.flat(line), MarkStyle.LINE, mirror, split = true)
        if (!both) return mark(pts, false)
        val s = if (pts.sumOf { it.x.toDouble() } >= 0) 1f else -1f
        if (pts.any { it.x * s < -CENTRE }) return mark(pts, false)
        val line = pts.toMutableList()
        fun pin(i: Int, inner: Int) {
            if (line[i].x * s >= CENTRE || abs(line[inner].x) < CENTRE) return
            // Along the line to the centre, or straight across when it runs down beside it.
            val a = line[inner]
            val b = line[i]
            val y = if (abs(a.x - b.x) < 0.2f) b.y else a.y + (b.y - a.y) * a.x / (a.x - b.x)
            line[i] = Pt(0f, if (abs(y - b.y) < CENTRE * 2) y else b.y)
        }
        pin(0, 1)
        pin(line.lastIndex, line.lastIndex - 1)
        return mark(line.map { if (it.x * s < 0f) Pt(0f, it.y) else it }, true)
    }

    /** Takes away the section line nearest [at] (within [tol]); the bigger side's colour stays. */
    fun removeNear(g: Garment, side: GarmentSide, at: Pt, tol: Float): Garment {
        val art = g.art(side)
        fun off(line: List<Pt>, q: Pt) = Marks.distance(Mark(Pieces.flat(line)), q)
        for (p in art.pieces.asReversed()) {
            if (p.hidden || p.locked) continue
            val ends = listOf(p.pts() + p.pts().take(1))
            val i = p.marks.indices.filter { p.marks[it].split }.map { k ->
                val line = fit(p.marks[k].pts(), p.pts(), ends, false) ?: p.marks[k].pts()
                k to (if (p.mirror) min(off(line, at), off(line, Pt(-at.x, at.y))) else off(line, at))
            }.filter { it.second <= tol }.minByOrNull { it.second }?.first ?: continue
            return Pieces.update(g, side, p.id) { carry(it, it.copy(marks = it.marks.filterIndexed { k, _ -> k != i })) }
        }
        val d = Garments.draw(g, side)
        val i = art.marks.indices.filter { art.marks[it].split }.map { k ->
            k to (lines(d, art.copy(marks = listOf(art.marks[k]))).minOfOrNull { off(it, at) } ?: Float.MAX_VALUE)
        }.filter { it.second <= tol }.minByOrNull { it.second }?.first ?: return g
        return withMarks(g, side, art.marks.filterIndexed { k, _ -> k != i })
    }

    /** Takes every section line off this side, pieces included. */
    fun clear(g: Garment, side: GarmentSide): Garment {
        val next = withMarks(g, side, g.art(side).marks.filterNot { it.split })
        val art = next.art(side)
        return next.withArt(side, art.copy(pieces = art.pieces.map { p -> if (has(p)) carry(p, p.copy(marks = p.marks.filterNot { it.split })) else p }))
    }

    fun has(p: Piece) = p.marks.any { it.split }
    fun any(art: SideArt) = art.marks.any { it.split } || art.pieces.any(::has)

    /** Swaps the base's marks; where fills end up in one panel, the biggest one's colour stays. */
    private fun withMarks(g: Garment, side: GarmentSide, marks: List<Mark>): Garment {
        val art = g.art(side)
        if (marks == art.marks) return g
        val next = g.withArt(side, art.copy(marks = marks))
        val kept = ArrayList<Pair<FillSeed, List<Pt>>>()
        art.fills.map { it to (Garments.panel(g, side, Pt(it.x, it.y))?.let(::area) ?: 0f) }.sortedByDescending { it.second }.forEach { (f, _) ->
            val at = Pt(f.x, f.y)
            val panel = Garments.panel(next, side, at) ?: emptyList()
            if (kept.none { (k, poly) -> Pad.contains(poly, at) && Pad.contains(panel, Pt(k.x, k.y)) }) kept += f to panel
        }
        val keep = kept.map { it.first }
        return next.withArt(side, next.art(side).copy(fills = art.fills.filter { f -> keep.any { it === f } }))
    }

    // ---- Colouring ----

    /** A fabric to start filling with that shows on [g]: an index into FABRICS. */
    fun contrast(g: Garment): Int {
        val own = g.cloth?.base ?: return 0
        fun light(c: Long) = 0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)
        // Duck brown, unless that's close to the garment; then ecru or indigo.
        return listOf(4, 3, 0).firstOrNull { abs(light(com.boro.notes.studio.FABRICS[it].base) - light(own)) > 45f } ?: 0
    }

    /** The cloth you see at [at]: the piece or section there, else the base panel's, else the garment's own. */
    fun clothAt(g: Garment, side: GarmentSide, at: Pt): com.boro.notes.studio.Fabric? {
        val p = g.art(side).pieces.lastOrNull { p -> !p.hidden && Pieces.outlines(p).any { Pad.contains(it, at) } }
        if (p != null) return filled(p).lastOrNull { Pad.contains(it.first, at) }?.second ?: p.cloth ?: g.cloth
        val spot = Garments.spot(g, side, at) ?: return g.cloth
        return Garments.filled(g, side).lastOrNull { Pad.contains(it.first, spot) }?.second ?: g.cloth
    }

    /** A line closer than this to an edge (on average) is topstitching, not a divider. */
    private const val MIN_WIDE = 1f

    /**
     * Before filling at [at]: stitch, solid and zip lines drawn with Marks that run right across the
     * panel or piece there become section lines too, so the colour stops at them.
     */
    fun cutAtMarks(g: Garment, side: GarmentSide, at: Pt): Garment {
        val art = g.art(side)
        fun divides(m: Mark) = !m.split && m.style != MarkStyle.DOTS && m.pts().size >= 2
        fun crosses(area: List<Pt>, line: List<Pt>): Boolean {
            val parts = cut(area, listOf(line))
            val len = line.zipWithNext().sumOf { (a, b) -> a.dist(b).toDouble() }.toFloat()
            return parts.size > 1 && parts.all { area(it) / max(0.1f, len) >= MIN_WIDE }
        }
        val p = art.pieces.lastOrNull { p -> !p.hidden && Pieces.outlines(p).any { Pad.contains(it, at) } }
        if (p != null) {
            val spot = if (p.mirror && !Pad.contains(p.pts(), at)) Pt(-at.x, at.y) else at
            val next = p.marks.filter(::divides).fold(p) { acc, m ->
                val part = of(acc).firstOrNull { Pad.contains(it, spot) } ?: return@fold acc
                if (crosses(part, m.pts())) carry(acc, acc.copy(marks = acc.marks + m.copy(style = MarkStyle.LINE, mirror = false, split = true))) else acc
            }
            return if (next == p) g else Pieces.update(g, side, p.id) { next }
        }
        val bare = g.withArt(side, art.copy(pieces = emptyList()))
        val next = art.marks.filter(::divides).fold(bare) { acc, m ->
            val panel = Garments.spot(acc, side, at)?.let { Garments.panel(acc, side, it) } ?: return@fold acc
            if (Marks.all(listOf(m)).any { crosses(panel, it.pts()) }) add(acc, side, m.pts(), m.mirror) ?: acc else acc
        }
        return if (next == bare) g else next.withArt(side, next.art(side).copy(pieces = art.pieces))
    }

    // ---- A yoke in one tap ----

    /** A level line across the top of a top, armhole to armhole; null where there's nothing to cut. */
    fun addYoke(g: Garment, side: GarmentSide): Garment? {
        if (!g.kind.top) return null
        val d = Garments.dims(g)
        val y = Tops.yokeY(d)
        val x = Garments.xAt(Tops.shape(d, g.features).armhole, y)
        val base = g.art(side)
        // There's a yoke already: the garment's own (Features) or a line you drew.
        val there = listOf(Pt(x * 0.55f, y - 0.6f), Pt(x * 0.55f, y + 0.6f))
        val drawing = Garments.draw(g, side)
        if ((baseWalls(drawing) + lines(drawing, base)).any { w -> hits(there[0], there[1], w, closed = false).isNotEmpty() }) return null
        // On the base itself, whatever piece lies there.
        val bare = add(g.withArt(side, base.copy(pieces = emptyList())), side, listOf(Pt(-x, y), Pt(x, y))) ?: return null
        return bare.withArt(side, bare.art(side).copy(pieces = base.pieces))
    }
}

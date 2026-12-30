package com.boro.notes.garment

import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Pieces: whole shapes laid on the locked base, one layer each (patch pockets, panels, double
 * knees, knee patches, sashiko patches). Each is a closed outline in inches you can move, resize
 * by number, add points to or cut shorter, with its own topstitching, opening edge, fill and
 * hardware. Plain Kotlin, tested in GarmentTest.
 */

@Serializable
enum class PieceKind(val label: String, val inMenu: Boolean = true) {
    PATCH("Patch pocket"),
    PANEL("Panel"),
    KNEE("Double knee"),
    // Older pieces, still drawn but no longer offered: a panel does both now (any shape, any pattern).
    KNEE_PATCH("Knee patch", inMenu = false),
    SASHIKO("Sashiko patch", inMenu = false),
}

/** Stitching drawn inside a piece: quilting or sashiko. */
@Serializable
enum class Pattern(val label: String, val sashiko: Boolean = false, val spacing: Float = 1.25f) {
    NONE("None"),
    DIAMOND("Diamond quilt", spacing = 2f),
    LINES("Line quilt", spacing = 1.25f),
    GRID("Grid quilt", spacing = 1.5f),
    JUJI("Crosses", sashiko = true, spacing = 0.5f),
    HITOMEZASHI("Hitomezashi", sashiko = true, spacing = 0.4f),
    WAVES("Waves", sashiko = true, spacing = 0.6f),
}

/** How big a pattern is drawn, as a multiple of its own spacing. */
enum class PatternScale(val label: String, val k: Float) { XS("Tiny", 0.5f), S("Small", 0.75f), M("Medium", 1f), L("Large", 1.5f), XL("Huge", 2f) }

/** Which edge of a piece is a hemmed opening (a pocket mouth). */
@Serializable
enum class Side4(val label: String) { NONE("None"), TOP("Top"), BOTTOM("Bottom"), LEFT("Left"), RIGHT("Right") }

@Serializable
data class Hardware(val x: Float, val y: Float, val kind: DotKind = DotKind.RIVET)

@Serializable
data class Piece(
    val id: String,
    val name: String,
    val kind: PieceKind,
    /** The closed outline: x,y pairs in inches. */
    val points: List<Float>,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    /** Also drawn on the other leg. */
    val mirror: Boolean = false,
    val fabric: Int? = null,
    /** Your own colour (ARGB) instead of the fabric's, and the texture it's drawn with. */
    val colour: Long? = null,
    val weave: com.boro.notes.studio.Weave? = null,
    /** A fabric from the mill, over the rest. */
    val swatch: com.boro.notes.studio.Swatch? = null,
    val pattern: Pattern = Pattern.NONE,
    /** Pattern spacing, inches. */
    val spacing: Float = 1.25f,
    val topstitch: Int = 2,
    val opening: Side4 = Side4.NONE,
    /** Blanket stitch round the edge, like a sashiko patch. */
    val blanket: Boolean = false,
    val hardware: List<Hardware> = emptyList(),
    /** A circle or oval instead of a straight-sided shape. */
    val round: Boolean = false,
    /** Resizing keeps its proportions (a circle stays a circle). */
    val keepRatio: Boolean = true,
    /** Points and stitch/dot lines drawn on the piece; they move and mirror with it. */
    val marks: List<Mark> = emptyList(),
    /** Colours of the sections its section lines cut it into (see Sections.kt); the rest is in its own cloth. */
    val fills: List<FillSeed> = emptyList(),
) {
    fun pts(): List<Pt> = points.chunked(2).mapNotNull { if (it.size == 2) Pt(it[0], it[1]) else null }

    /** The piece's own cloth, or null to be cut from the garment's. */
    val cloth get() = if (fabric == null && colour == null && swatch == null) null else com.boro.notes.studio.cloth(fabric ?: 0, colour, weave, swatch)
}

data class PieceBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width get() = maxX - minX
    val height get() = maxY - minY
    val centre get() = Pt((minX + maxX) / 2, (minY + maxY) / 2)
}

object Pieces {
    /** The biggest a typed size can be, inches. */
    const val MAX_SIZE = 60f

    // ---- What each piece is for ----
    // Double knee: a reinforcing layer seam to seam; its top or bottom can be left open (a knee-pad slot).
    // Patch pocket: a pocket, so it has an opening on any side.
    // Panel (rectangle or round): a patch or decorative panel, sewn down all round: no opening;
    // it's the one that takes a blanket-stitch edge. Round panels take no hardware.

    /** Edges this piece can leave open. */
    fun openings(p: Piece): List<Side4> = when (p.kind) {
        PieceKind.PATCH -> Side4.entries.toList()
        PieceKind.KNEE -> listOf(Side4.NONE, Side4.TOP, Side4.BOTTOM)
        else -> listOf(Side4.NONE)
    }

    /** The opening actually drawn (an older piece may carry one it no longer allows). */
    fun opening(p: Piece): Side4 = if (p.opening in openings(p)) p.opening else Side4.NONE

    fun takesBlanket(p: Piece): Boolean = p.kind != PieceKind.PATCH && p.kind != PieceKind.KNEE

    fun takesHardware(p: Piece): Boolean = !p.round

    fun flat(pts: List<Pt>) = pts.flatMap { listOf(it.x, it.y) }

    fun bounds(pts: List<Pt>) = PieceBounds(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })

    fun bounds(p: Piece) = bounds(p.pts())

    /** The piece's outline, plus its mirror on the other leg when [Piece.mirror] is on. */
    fun outlines(p: Piece): List<List<Pt>> {
        val pts = p.pts()
        if (pts.size < 3) return emptyList()
        return if (p.mirror) listOf(pts, Garments.mirror(pts).reversed()) else listOf(pts)
    }

    /** The piece's hardware, mirrored too. */
    fun hardware(p: Piece): List<Hardware> = if (p.mirror) p.hardware + p.hardware.map { it.copy(x = -it.x) } else p.hardware

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1))

    /** A rectangle with its corners clipped by [c]. */
    private fun clipped(x0: Float, y0: Float, x1: Float, y1: Float, c: Float) = listOf(
        Pt(x0 + c, y0), Pt(x1 - c, y0), Pt(x1, y0 + c), Pt(x1, y1 - c), Pt(x1 - c, y1), Pt(x0 + c, y1), Pt(x0, y1 - c), Pt(x0, y0 + c),
    )

    /** A new piece of [kind], sized and placed for this garment on the right leg. */
    fun make(kind: PieceKind, g: Garment, id: String): Piece {
        val d = Garments.dims(g)
        if (g.kind.top) return makeOnTop(kind, d, id)
        val seams = Garments.legSeams(d)
        val k = d.kneeLine
        // The middle of the right leg at height y.
        fun mid(y: Float) = (Garments.xAt(seams[0], y) + Garments.xAt(seams[1], y)) / 2
        return when (kind) {
            PieceKind.PATCH -> {
                val y0 = k - 11f
                val cx = mid(y0 + 3.5f)
                val pts = rect(cx - 3f, y0, cx + 3f, y0 + 7f)
                Piece(
                    id, kind.label, kind, flat(pts), opening = Side4.TOP,
                    hardware = listOf(Hardware(cx - 2.7f, y0 + 0.3f), Hardware(cx + 2.7f, y0 + 0.3f)),
                )
            }
            PieceKind.PANEL -> {
                val y0 = k - 8f
                val cx = mid(y0 + 2f)
                Piece(id, kind.label, kind, flat(rect(cx - 2.5f, y0, cx + 2.5f, y0 + 4f)))
            }
            // The classic carpenter double knee: from just below the crotch to well under the knee,
            // seam to seam on both legs.
            PieceKind.KNEE -> Piece(id, kind.label, kind, flat(kneePanel(d, d.rise - 1f, minOf(k + 5f, d.inseam + d.rise - 3f))), mirror = true)
            PieceKind.KNEE_PATCH -> {
                val cx = mid(k)
                Piece(id, kind.label, kind, flat(clipped(cx - 3.25f, k - 2.75f, cx + 3.25f, k + 2.75f, 0.9f)), pattern = Pattern.LINES, spacing = Pattern.LINES.spacing)
            }
            PieceKind.SASHIKO -> {
                val c = Pt(mid(k - 8f), k - 8f)
                val pts = (0 until 24).map { i -> val a = i * 2 * PI / 24; Pt(c.x + 2f * cos(a).toFloat(), c.y + 2f * sin(a).toFloat()) }
                Piece(id, kind.label, kind, flat(pts), fabric = 0, pattern = Pattern.JUJI, spacing = Pattern.JUJI.spacing, topstitch = 0, blanket = true)
            }
        }
    }

    /**
     * A double knee panel on the right leg from [y0] to [y1]. Its sides follow the leg seams point
     * for point, so it hugs the curve of the leg and a split stays on the seams.
     */
    fun kneePanel(d: Dims, y0: Float, y1: Float): List<Pt> {
        val seams = Garments.legSeams(d)
        val out = seams[0]
        val inn = seams[1]
        // The seams' own heights, read back with xAt so every point agrees with the seam lookup
        // used everywhere else (the inseam curls slightly at the crotch).
        fun side(seam: List<Pt>) = seam.map { it.y }.filter { it > y0 + 0.05f && it < y1 - 0.05f }.distinct().sorted().map { Pt(Garments.xAt(seam, it), it) }
        val outSide = side(out)
        val inSide = side(inn).reversed()
        return listOf(Pt(Garments.xAt(inn, y0), y0), Pt(Garments.xAt(out, y0), y0)) + outSide +
            listOf(Pt(Garments.xAt(out, y1), y1), Pt(Garments.xAt(inn, y1), y1)) + inSide
    }

    /** A double knee nobody has reshaped: still exactly seam to seam with straight top and bottom. */
    fun isPlainKnee(p: Piece, d: Dims): Boolean {
        if (p.kind != PieceKind.KNEE) return false
        val b = bounds(p)
        val seams = Garments.legSeams(d).take(2)
        val pts = p.pts()
        // Every point on a seam, and a level top and bottom (two corners each).
        // A point you added (shown as a handle) makes it reshaped, even if it sits on the seam.
        if (handles(p, d).size != 4) return false
        return pts.all { pt -> seams.any { abs(Garments.xAt(it, pt.y) - pt.x) < 0.03f } } &&
            pts.count { abs(it.y - b.minY) < 0.01f } == 2 && pts.count { abs(it.y - b.maxY) < 0.01f } == 2
    }

    /** An oval of [n] points filling the box. */
    fun oval(x0: Float, y0: Float, x1: Float, y1: Float, n: Int = 48): List<Pt> {
        val c = Pt((x0 + x1) / 2, (y0 + y1) / 2)
        val rx = (x1 - x0) / 2
        val ry = (y1 - y0) / 2
        return (0 until n).map { i -> val a = i * 2 * PI / n - PI / 2; Pt(c.x + rx * cos(a).toFloat(), c.y + ry * sin(a).toFloat()) }
    }

    /** The middle of a top's body (right half) across from the centre to the side, at height [y]. */
    private fun bodyMid(d: Dims, y: Float): Float {
        val side = Garments.seams(d).first()
        return (Garments.xAt(side, y) + d.neck / 2) / 2 + 0.4f
    }

    /** A new piece on a top: a chest pocket, a panel on the front, or an elbow patch. */
    private fun makeOnTop(kind: PieceKind, d: Dims, id: String): Piece = when (kind) {
        PieceKind.PATCH -> {
            val y0 = d.chestLine - 2.5f
            val cx = bodyMid(d, y0)
            Piece(id, kind.label, kind, flat(rect(cx - 2.5f, y0, cx + 2.5f, y0 + 5.75f)), opening = Side4.TOP)
        }
        PieceKind.KNEE -> makeElbow(d, id) ?: makeOnTop(PieceKind.PANEL, d, id)
        else -> {
            val y0 = (d.chestLine + 2.5f).coerceAtMost(d.length - 5f)
            val cx = bodyMid(d, y0)
            Piece(id, kind.label, kind, flat(rect(cx - 2.5f, y0, cx + 2.5f, y0 + 4f)))
        }
    }

    /**
     * A boro elbow patch on a long sleeve, along the sleeve (the sleeve is drawn at an angle) and on
     * both arms, with crosses stitched through it; null on a top without long sleeves.
     */
    fun makeElbow(d: Dims, id: String): Piece? {
        if (!d.kind.sleeves || d.sleeve < 14f) return null
        val (c, axis, w) = Tops.sleeveAt(d, 0.56f) ?: return null
        val across = Pt(-axis.y, axis.x)
        val hw = (w * 0.38f).coerceAtLeast(1.5f)
        val hl = 3f
        val cut = 0.7f
        // A long octagon: a rectangle with clipped corners, turned to lie along the sleeve.
        val local = listOf(
            Pt(-hw + cut, -hl), Pt(hw - cut, -hl), Pt(hw, -hl + cut), Pt(hw, hl - cut),
            Pt(hw - cut, hl), Pt(-hw + cut, hl), Pt(-hw, hl - cut), Pt(-hw, -hl + cut),
        )
        val pts = local.map { c + across * it.x + axis * it.y }
        return Piece(id, "Elbow patch", PieceKind.PANEL, flat(pts), mirror = true, pattern = Pattern.JUJI, spacing = Pattern.JUJI.spacing, topstitch = 1)
    }

    /** Adds an elbow patch on top (long sleeves only). */
    fun addElbow(g: Garment, side: GarmentSide): Pair<Garment, String>? {
        val id = nextId(g)
        val art = g.art(side)
        val piece = makeElbow(Garments.dims(g), id) ?: return null
        val count = art.pieces.count { it.name.startsWith("Elbow patch") }
        return g.withArt(side, art.copy(pieces = art.pieces + if (count > 0) piece.copy(name = "Elbow patch ${count + 1}") else piece)) to id
    }

    /** A new round panel: a 5 in circle a little above the knee (on a top, on the front below the chest). */
    fun makeRound(g: Garment, id: String): Piece {
        val d = Garments.dims(g)
        if (g.kind.top) {
            val y = (d.chestLine + 4.5f).coerceAtMost(d.length - 3f)
            val cx = bodyMid(d, y)
            return Piece(id, "Round panel", PieceKind.PANEL, flat(oval(cx - 2f, y - 2f, cx + 2f, y + 2f)), round = true)
        }
        val seams = Garments.legSeams(d)
        val y = d.kneeLine - 6f
        val cx = (Garments.xAt(seams[0], y) + Garments.xAt(seams[1], y)) / 2
        return Piece(id, "Round panel", PieceKind.PANEL, flat(oval(cx - 2.5f, y - 2.5f, cx + 2.5f, y + 2.5f)), round = true)
    }

    /** Turns a panel into a rectangle or a circle the size of its box (a circle takes the shorter side). */
    fun setShape(p: Piece, round: Boolean): Piece {
        if (p.kind == PieceKind.KNEE || p.kind == PieceKind.PATCH) return p
        val b = bounds(p)
        val kind = PieceKind.PANEL
        return if (round) {
            val r = minOf(b.width, b.height) / 2
            val c = b.centre
            p.copy(kind = kind, round = true, keepRatio = true, points = flat(oval(c.x - r, c.y - r, c.x + r, c.y + r)), opening = Side4.NONE, hardware = emptyList())
        } else {
            p.copy(kind = kind, round = false, points = flat(rect(b.minX, b.minY, b.maxX, b.maxY)))
        }
    }

    /** Cuts the piece across at [y] (default: halfway) into a top and a bottom piece, e.g. a segmented double knee. */
    fun split(g: Garment, side: GarmentSide, id: String, y: Float? = null): Pair<Garment, String?> {
        val art = g.art(side)
        val p = art.pieces.firstOrNull { it.id == id } ?: return g to null
        val b = bounds(p)
        val cut = y ?: Garments.snapToStep(b.centre.y, g.units)
        if (cut <= b.minY + 0.5f || cut >= b.maxY - 0.5f) return g to null
        val top = clipY(p.pts(), cut, keepAbove = true)
        val bottom = clipY(p.pts(), cut, keepAbove = false)
        if (top.size < 3 || bottom.size < 3) return g to null
        val nid = nextId(g)
        if (isPlainKnee(p, Garments.dims(g))) {
            val d = Garments.dims(g)
            return split(g, side, id, cut, kneePanel(d, b.minY, cut), kneePanel(d, cut, b.maxY), nid)
        }
        return split(g, side, id, cut, top, bottom, nid)
    }

    private fun split(g: Garment, side: GarmentSide, id: String, cut: Float, top: List<Pt>, bottom: List<Pt>, nid: String): Pair<Garment, String?> {
        val art = g.art(side)
        val p = art.pieces.first { it.id == id }
        fun above(m: Mark) = m.pts().let { q -> q.sumOf { it.y.toDouble() } / q.size.coerceAtLeast(1) } < cut
        val a = p.copy(name = p.name + " top", points = flat(top), round = false, hardware = p.hardware.filter { it.y < cut }, marks = p.marks.filter { it.split || above(it) }).let { half(p, it) }
        val z = p.copy(id = nid, name = p.name + " bottom", points = flat(bottom), round = false, hardware = p.hardware.filter { it.y >= cut }, marks = p.marks.filter { it.split || !above(it) }).let { half(p, it) }
        val i = art.pieces.indexOf(p)
        val list = art.pieces.toMutableList().apply { set(i, a); add(i + 1, z) }
        return g.withArt(side, art.copy(pieces = list)) to nid
    }

    /** A half of [p] keeps only the section lines that cross it, and the colours it had there. */
    private fun half(p: Piece, half: Piece): Piece {
        val plain = half.copy(marks = half.marks.filterNot { it.split })
        val lines = half.marks.filter { it.split }.fold(plain) { acc, m ->
            acc.copy(marks = acc.marks + m).takeIf { Sections.of(it).size > Sections.of(acc).size } ?: acc
        }
        return Sections.carry(p, lines)
    }

    /** The part of a closed outline above (or below) the line y = [cut]. */
    private fun clipY(pts: List<Pt>, cut: Float, keepAbove: Boolean): List<Pt> {
        fun inside(q: Pt) = if (keepAbove) q.y <= cut else q.y >= cut
        val out = ArrayList<Pt>()
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            if (inside(a)) out += a
            if (inside(a) != inside(b) && a.y != b.y) {
                val t = (cut - a.y) / (b.y - a.y)
                out += Pt(a.x + (b.x - a.x) * t, cut)
            }
        }
        // Drop repeats where a corner sat right on the cut.
        return out.filterIndexed { i, q -> i == 0 || q.dist(out[i - 1]) > 1e-4f }
    }

    // ---- Layers ----

    fun nextId(g: Garment): String {
        val n = (g.front.pieces + g.back.pieces).mapNotNull { it.id.removePrefix("p").toIntOrNull() }.maxOrNull() ?: 0
        return "p${n + 1}"
    }

    /** Adds a new piece of [kind] on top. */
    fun add(g: Garment, side: GarmentSide, kind: PieceKind): Pair<Garment, String> {
        val id = nextId(g)
        val art = g.art(side)
        val count = art.pieces.count { it.kind == kind }
        val piece = make(kind, g, id).let { if (count > 0) it.copy(name = "${kind.label} ${count + 1}") else it }
        return g.withArt(side, art.copy(pieces = art.pieces + piece)) to id
    }

    /** Adds a round panel on top. */
    fun addRound(g: Garment, side: GarmentSide): Pair<Garment, String> {
        val id = nextId(g)
        val art = g.art(side)
        val count = art.pieces.count { it.round }
        val piece = makeRound(g, id).let { if (count > 0) it.copy(name = "Round panel ${count + 1}") else it }
        return g.withArt(side, art.copy(pieces = art.pieces + piece)) to id
    }

    fun update(g: Garment, side: GarmentSide, id: String, change: (Piece) -> Piece): Garment {
        val art = g.art(side)
        return g.withArt(side, art.copy(pieces = art.pieces.map { if (it.id == id) change(it) else it }))
    }

    fun remove(g: Garment, side: GarmentSide, id: String): Garment {
        val art = g.art(side)
        return g.withArt(side, art.copy(pieces = art.pieces.filterNot { it.id == id }))
    }

    fun duplicate(g: Garment, side: GarmentSide, id: String): Pair<Garment, String> {
        val art = g.art(side)
        val p = art.pieces.firstOrNull { it.id == id } ?: return g to id
        val nid = nextId(g)
        val copy = move(p, 1f, 1f).copy(id = nid, name = p.name + " copy")
        val i = art.pieces.indexOf(p)
        return g.withArt(side, art.copy(pieces = art.pieces.toMutableList().apply { add(i + 1, copy) })) to nid
    }

    /** Moves a layer up (towards the top, [by] = 1) or down. */
    fun reorder(g: Garment, side: GarmentSide, id: String, by: Int): Garment {
        val art = g.art(side)
        val i = art.pieces.indexOfFirst { it.id == id }
        val j = (i + by).coerceIn(0, art.pieces.size - 1)
        if (i < 0 || i == j) return g
        val list = art.pieces.toMutableList()
        val p = list.removeAt(i)
        list.add(j, p)
        return g.withArt(side, art.copy(pieces = list))
    }

    /** The top visible, unlocked piece under [at]. */
    fun pieceAt(art: SideArt, at: Pt): Piece? =
        art.pieces.lastOrNull { p -> !p.hidden && !p.locked && outlines(p).any { Pad.contains(it, at) } }

    // ---- Shape editing ----

    fun move(p: Piece, dx: Float, dy: Float): Piece = p.copy(
        points = p.points.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy },
        hardware = p.hardware.map { it.copy(x = it.x + dx, y = it.y + dy) },
        marks = p.marks.map { m -> m.copy(points = m.points.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy }) },
        fills = p.fills.map { it.copy(x = it.x + dx, y = it.y + dy) },
    )

    fun nearestVertex(p: Piece, at: Pt, tol: Float, d: Dims? = null): Int? {
        val pts = p.pts()
        val i = handles(p, d).minByOrNull { pts[it].dist(at) } ?: return null
        return if (pts[i].dist(at) <= tol) i else null
    }

    /**
     * The points you can grab. A double knee's sides follow the leg seam point for point (so it
     * hugs the leg); those in-between seam points aren't shown or grabbed, only its corners and
     * any point that leaves the seam.
     */
    fun handles(p: Piece, d: Dims?): List<Int> {
        val pts = p.pts()
        if (p.kind != PieceKind.KNEE || d == null || pts.size < 5) return pts.indices.toList()
        val seams = Garments.legSeams(d)
        fun seamOf(q: Pt): Int = seams.indexOfFirst { abs(Garments.xAt(it, q.y) - q.x) < 0.05f }
        return pts.indices.filter { i ->
            val s = seamOf(pts[i])
            // A point you added sits between the seam's own points, so it stays showing.
            s < 0 || seamOf(pts[(i - 1 + pts.size) % pts.size]) != s || seamOf(pts[(i + 1) % pts.size]) != s ||
                seams[s].none { abs(it.y - pts[i].y) < 1e-3f }
        }
    }

    /**
     * A double knee with its hidden seam-following points worked out afresh: [keep] are the points
     * you placed (corners and added points); between two of them on the same seam, the seam's own
     * points are put back so the side still hugs the leg.
     */
    private fun reseam(keep: List<Pt>, d: Dims): List<Pt> {
        val seams = Garments.legSeams(d)
        fun seamOf(q: Pt): Int = seams.indexOfFirst { abs(Garments.xAt(it, q.y) - q.x) < 0.05f }
        val out = ArrayList<Pt>()
        for (i in keep.indices) {
            val a = keep[i]
            val b = keep[(i + 1) % keep.size]
            out += a
            val s = seamOf(a)
            if (s < 0 || seamOf(b) != s) continue
            val lo = minOf(a.y, b.y) + 0.05f
            val hi = maxOf(a.y, b.y) - 0.05f
            val ys = seams[s].map { it.y }.filter { it > lo && it < hi }.distinct().sorted()
            (if (a.y < b.y) ys else ys.reversed()).forEach { y -> out += Pt(Garments.xAt(seams[s], y), y) }
        }
        return out
    }

    /** Moves one of a piece's points; a double knee's sides follow the seam to where its corners now are. */
    fun movePoint(p: Piece, i: Int, to: Pt, d: Dims?): Piece {
        if (p.kind != PieceKind.KNEE || d == null) return movePoint(p, i, to)
        val pts = p.pts()
        if (i !in pts.indices) return p
        val keep = handles(p, d)
        if (i !in keep) return movePoint(p, i, to)
        val moved = keep.map { if (it == i) to else pts[it] }
        return p.copy(points = flat(reseam(moved, d)))
    }

    private fun nearestOnSegment(p: Pt, a: Pt, b: Pt): Pt {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        if (len2 == 0f) return a
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        return Pt(a.x + ab.x * t, a.y + ab.y * t)
    }

    /** Adds a point on the edge nearest [at] (within [tol]), e.g. to angle a double knee's bottom. */
    fun insertPoint(p: Piece, at: Pt, tol: Float): Piece? {
        val pts = p.pts()
        var best = -1
        var bestD = tol
        var bestQ = at
        for (i in pts.indices) {
            val q = nearestOnSegment(at, pts[i], pts[(i + 1) % pts.size])
            val dd = q.dist(at)
            if (dd < bestD) { bestD = dd; best = i; bestQ = q }
        }
        if (best < 0) return null
        val list = pts.toMutableList().apply { add(best + 1, bestQ) }
        return p.copy(points = flat(list))
    }

    fun removePoint(p: Piece, i: Int): Piece {
        val pts = p.pts()
        if (pts.size <= 3 || i !in pts.indices) return p
        return p.copy(points = flat(pts.filterIndexed { j, _ -> j != i }))
    }

    fun movePoint(p: Piece, i: Int, to: Pt): Piece {
        val pts = p.pts().toMutableList()
        if (i !in pts.indices) return p
        pts[i] = to
        return p.copy(points = flat(pts))
    }

    /** The seam direction (unit) nearest [at], or straight down. */
    fun seamDirection(seams: List<List<Pt>>, at: Pt): Pt {
        var best: Pt? = null
        var bestD = Float.MAX_VALUE
        for (s in seams) for (i in 0 until s.size - 1) {
            val q = nearestOnSegment(at, s[i], s[i + 1])
            val dd = q.dist(at)
            if (dd < bestD) {
                bestD = dd
                val v = s[i + 1] - s[i]
                val len = v.length()
                if (len > 0f) best = Pt(v.x / len, v.y / len)
            }
        }
        return best ?: Pt(0f, 1f)
    }

    /**
     * Where a dragged point lands: on a leg seam or a body landmark when close, squared up with its
     * neighbours (level, plumb, or square to / along the nearest seam), else on the ¼ in grid.
     */
    fun snapPoint(to: Pt, neighbours: List<Pt>, g: Garment, tol: Float, square: Boolean = true): Pt {
        val d = Garments.dims(g)
        val seams = Garments.seams(d)
        var p = to
        // Seams first: a point on a seam stays on it.
        var onSeam: Pt? = null
        var bestD = tol
        for (s in seams) for (i in 0 until s.size - 1) {
            val q = nearestOnSegment(to, s[i], s[i + 1])
            val dd = q.dist(to)
            if (dd < bestD) { bestD = dd; onSeam = q }
        }
        if (onSeam != null) p = onSeam
        if (square) {
            val sd = seamDirection(seams, p)
            val dirs = listOf(Pt(1f, 0f), Pt(0f, 1f), sd, Pt(-sd.y, sd.x))
            for (n in neighbours) {
                val v = p - n
                val len = v.length()
                if (len < 0.2f) continue
                for (dir in dirs) {
                    val cos = abs((v.x * dir.x + v.y * dir.y) / len)
                    if (cos > cos(Math.toRadians(6.0)).toFloat()) {
                        val t = v.x * dir.x + v.y * dir.y
                        val q = Pt(n.x + dir.x * t, n.y + dir.y * t)
                        if (onSeam == null) p = q else {
                            // Keep it on the seam: slide along the seam to where it's square.
                            p = if (d.kind.top) onNearestSeam(seams, q)
                            else Pt(Garments.xAt(seams.minBy { s -> abs(Garments.xAt(s, q.y) - q.x) }, q.y), q.y)
                        }
                        break
                    }
                }
            }
        }
        if (onSeam == null) {
            val landmarks = Garments.landmarks(d.kind).map { Garments.landmarkY(d, it) }
            val ly = landmarks.minBy { abs(it - p.y) }
            p = if (abs(ly - p.y) < tol * 0.6f) Pt(p.x, ly) else p
        }
        return p
    }

    /** The nearest point on any seam (a top's seams run every way, so it can't go by height). */
    private fun onNearestSeam(seams: List<List<Pt>>, q: Pt): Pt {
        var best = q
        var bestD = Float.MAX_VALUE
        for (s in seams) for (i in 0 until s.size - 1) {
            val c = nearestOnSegment(q, s[i], s[i + 1])
            val dd = c.dist(q)
            if (dd < bestD) { bestD = dd; best = c }
        }
        return best
    }

    /** Snaps a whole-piece move so its top lands on a quarter inch. */
    fun snapMove(p: Piece, dx: Float, dy: Float, units: Units): Pair<Float, Float> {
        val b = bounds(p)
        val top = Garments.snapToStep(b.minY + dy, units)
        val left = Garments.snapToStep(b.minX + dx, units)
        return (left - b.minX) to (top - b.minY)
    }

    // ---- Typed placement ----

    /** How far the piece's top edge sits above [l] (negative = below). */
    fun topFrom(p: Piece, d: Dims, l: Landmark): Float = Garments.landmarkY(d, l) - bounds(p).minY

    fun setTopFrom(p: Piece, d: Dims, l: Landmark, above: Float): Piece =
        if (above.isNaN() || kotlin.math.abs(above) > MAX_SIZE) p else move(p, 0f, Garments.landmarkY(d, l) - above - bounds(p).minY)

    /** Stretches the piece to [h] tall, keeping its top; a double knee keeps its sides on the seams. */
    fun setHeight(p: Piece, h: Float, d: Dims? = null): Piece {
        val b = bounds(p)
        if (b.height <= 0f || h < 0.5f || h > MAX_SIZE || h.isNaN()) return p
        val k = h / b.height
        val cx = b.centre.x
        val kx = if (p.round && p.keepRatio) k else 1f
        val out = mapPts(p, { cx + (it - cx) * kx }, { b.minY + (it - b.minY) * k })
        return knee(p, out, d)
    }

    /** A stretched double knee: rebuilt seam to seam if it was plain, else its seam points put back on the seams. */
    private fun knee(before: Piece, after: Piece, d: Dims?): Piece {
        if (before.kind != PieceKind.KNEE || d == null) return after
        if (isPlainKnee(before, d)) {
            val b = bounds(after)
            return after.copy(points = flat(kneePanel(d, b.minY, b.maxY)))
        }
        // A reshaped knee: keep the points you placed (back on the seam), then let the sides hug the seam again.
        val keep = handles(before, d)
        val placed = onSeams(after, d).pts().filterIndexed { k, _ -> k in keep }
        return after.copy(points = flat(reseam(placed, d)))
    }

    /** Stretches the piece to [w] wide about its middle. */
    fun setWidth(p: Piece, w: Float): Piece {
        val b = bounds(p)
        if (b.width <= 0f || w < 0.5f || w > MAX_SIZE || w.isNaN()) return p
        val k = w / b.width
        val c = b.centre
        val ky = if (p.round && p.keepRatio) k else 1f
        return mapPts(p, { c.x + (it - c.x) * k }, { c.y + (it - c.y) * ky })
    }

    /** Picks a pattern at its own natural spacing. */
    fun setPattern(p: Piece, pattern: Pattern): Piece = p.copy(pattern = pattern, spacing = pattern.spacing)

    fun setScale(p: Piece, scale: PatternScale): Piece = p.copy(spacing = p.pattern.spacing * scale.k)

    /** The scale nearest the piece's spacing. */
    fun scaleOf(p: Piece): PatternScale = PatternScale.entries.minBy { abs(p.pattern.spacing * it.k - p.spacing) }

    /** The middle of each side of the piece, for the resize handles. */
    fun sideHandles(p: Piece): List<Pair<Side4, Pt>> {
        val b = bounds(p)
        val c = b.centre
        val sides = listOf(Side4.TOP to Pt(c.x, b.minY), Side4.BOTTOM to Pt(c.x, b.maxY))
        return if (p.kind == PieceKind.KNEE) sides else sides + listOf(Side4.LEFT to Pt(b.minX, c.y), Side4.RIGHT to Pt(b.maxX, c.y))
    }

    /** Drags one side of the piece to [to] (y for top/bottom, x for left/right); the opposite side stays put. */
    fun stretch(p: Piece, side: Side4, to: Float, d: Dims? = null): Piece {
        val b = bounds(p)
        fun along(v: Float, lo: Float, hi: Float, newLo: Float, newHi: Float) = if (hi - lo < 1e-4f) v else newLo + (v - lo) * (newHi - newLo) / (hi - lo)
        val min = 0.5f
        val out = when (side) {
            Side4.TOP -> { val t = to.coerceIn(b.maxY - MAX_SIZE, b.maxY - min); mapPts(p, { it }, { along(it, b.minY, b.maxY, t, b.maxY) }) }
            Side4.BOTTOM -> { val t = to.coerceIn(b.minY + min, b.minY + MAX_SIZE); mapPts(p, { it }, { along(it, b.minY, b.maxY, b.minY, t) }) }
            Side4.LEFT -> { val t = to.coerceIn(b.maxX - MAX_SIZE, b.maxX - min); mapPts(p, { along(it, b.minX, b.maxX, t, b.maxX) }, { it }) }
            Side4.RIGHT -> { val t = to.coerceIn(b.minX + min, b.minX + MAX_SIZE); mapPts(p, { along(it, b.minX, b.maxX, b.minX, t) }, { it }) }
            Side4.NONE -> p
        }
        if (p.round && p.keepRatio && side != Side4.NONE) {
            // A circle grows the same both ways: the other axis follows, about its middle.
            val nb = bounds(out)
            val k = if (side == Side4.TOP || side == Side4.BOTTOM) nb.height / b.height else nb.width / b.width
            val c = nb.centre
            return if (side == Side4.TOP || side == Side4.BOTTOM) mapPts(out, { c.x + (it - c.x) * k }, { it })
            else mapPts(out, { it }, { c.y + (it - c.y) * k })
        }
        return knee(p, out, d)
    }

    private fun mapPts(p: Piece, fx: (Float) -> Float, fy: (Float) -> Float): Piece = p.copy(
        points = flat(p.pts().map { Pt(fx(it.x), fy(it.y)) }),
        hardware = p.hardware.map { it.copy(x = fx(it.x), y = fy(it.y)) },
        marks = p.marks.map { m -> m.copy(points = m.points.mapIndexed { i, v -> if (i % 2 == 0) fx(v) else fy(v) }) },
        fills = p.fills.map { it.copy(x = fx(it.x), y = fy(it.y)) },
    )

    /** Puts points that were on a leg seam back on it (after the piece is stretched). */
    private fun onSeams(p: Piece, d: Dims): Piece {
        val seams = Garments.legSeams(d)
        val b = bounds(p)
        val pts = p.pts().map { pt ->
            val near = seams.minBy { abs(Garments.xAt(it, pt.y) - pt.x) }
            val x = Garments.xAt(near, pt.y)
            if (abs(x - pt.x) < 0.6f || abs(pt.x - b.minX) < 0.01f || abs(pt.x - b.maxX) < 0.01f) Pt(x, pt.y) else pt
        }
        return p.copy(points = flat(pts))
    }

    // ---- Hardware ----

    /** Where hardware tapped at [at] lands: just inside the nearest corner, else just inside the nearest edge. */
    fun hardwareSpot(p: Piece, at: Pt, tol: Float): Pt? {
        val pts = p.pts()
        if (pts.size < 3) return null
        val inset = 0.3f
        val c = centroid(pts)
        val corner = pts.minBy { it.dist(at) }
        if (corner.dist(at) <= tol) {
            val v = c - corner
            val len = v.length().coerceAtLeast(0.01f)
            return Pt(corner.x + v.x / len * inset * 1.2f, corner.y + v.y / len * inset * 1.2f)
        }
        var best: Pt? = null
        var bestD = tol
        var normal = Pt(0f, 0f)
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val q = nearestOnSegment(at, a, b)
            val dd = q.dist(at)
            if (dd < bestD) {
                bestD = dd
                best = q
                val e = b - a
                val len = e.length().coerceAtLeast(0.01f)
                var n = Pt(-e.y / len, e.x / len)
                if ((c - q).let { it.x * n.x + it.y * n.y } < 0) n = n * -1f
                normal = n
            }
        }
        return best?.let { it + normal * inset }
    }

    /** Adds (or, tapped again, removes) hardware on the piece. */
    fun toggleHardware(p: Piece, at: Pt, kind: DotKind, tol: Float): Piece {
        if (!takesHardware(p)) return p
        val near = p.hardware.indexOfFirst { hypot(it.x - at.x, it.y - at.y) < 0.4f }
        if (near >= 0) return p.copy(hardware = p.hardware.filterIndexed { i, _ -> i != near })
        val spot = hardwareSpot(p, at, tol) ?: return p
        return p.copy(hardware = p.hardware + Hardware(spot.x, spot.y, kind))
    }

    // ---- Drawing helpers ----

    fun centroid(pts: List<Pt>) = Pt(pts.sumOf { it.x.toDouble() }.toFloat() / pts.size, pts.sumOf { it.y.toDouble() }.toFloat() / pts.size)

    private fun signedArea(pts: List<Pt>): Float {
        var a = 0f
        for (i in pts.indices) { val p = pts[i]; val q = pts[(i + 1) % pts.size]; a += p.x * q.y - q.x * p.y }
        return a / 2
    }

    /** The outline moved [by] inches inwards (for topstitching). */
    fun inset(pts: List<Pt>, by: Float): List<Pt> {
        val n = pts.size
        if (n < 3) return pts
        val sign = if (signedArea(pts) > 0) 1f else -1f
        // Each edge pushed inwards, then neighbouring edges met.
        val edges = (0 until n).map { i ->
            val a = pts[i]
            val b = pts[(i + 1) % n]
            val e = b - a
            val len = e.length().coerceAtLeast(1e-4f)
            val nrm = Pt(-e.y / len, e.x / len) * (by * sign)
            Pair(a + nrm, b + nrm)
        }
        return (0 until n).map { i ->
            val (a1, b1) = edges[(i - 1 + n) % n]
            val (a2, b2) = edges[i]
            intersect(a1, b1, a2, b2) ?: a2
        }
    }

    private fun intersect(a1: Pt, b1: Pt, a2: Pt, b2: Pt): Pt? {
        val d1 = b1 - a1
        val d2 = b2 - a2
        val den = d1.x * d2.y - d1.y * d2.x
        if (abs(den) < 1e-5f) return null
        val t = ((a2.x - a1.x) * d2.y - (a2.y - a1.y) * d2.x) / den
        return Pt(a1.x + d1.x * t, a1.y + d1.y * t)
    }

    /** The edge (index i: point i to i+1) that faces [side], or -1. */
    fun edgeFacing(pts: List<Pt>, side: Side4): Int {
        if (side == Side4.NONE || pts.size < 3) return -1
        val c = centroid(pts)
        return pts.indices.maxBy { i ->
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val m = Pt((a.x + b.x) / 2 - c.x, (a.y + b.y) / 2 - c.y)
            val len = (b - a).length()
            val dir = when (side) { Side4.TOP -> -m.y; Side4.BOTTOM -> m.y; Side4.LEFT -> -m.x; Side4.RIGHT -> m.x; Side4.NONE -> 0f }
            dir + len * 0.05f
        }
    }

    /** The shaded strip inside an opening edge, so it reads as a pocket mouth. */
    fun openingBand(pts: List<Pt>, edge: Int, depth: Float = 0.55f): List<Pt> {
        if (edge < 0) return emptyList()
        val a = pts[edge]
        val b = pts[(edge + 1) % pts.size]
        val inner = inset(pts, depth)
        return listOf(a, b, inner[(edge + 1) % pts.size], inner[edge])
    }

    /** Short ticks round the edge, like blanket stitch. */
    fun blanketTicks(pts: List<Pt>, every: Float = 0.3f, depth: Float = 0.22f): List<Pair<Pt, Pt>> {
        val inner = inset(pts, depth)
        val out = ArrayList<Pair<Pt, Pt>>()
        for (i in pts.indices) {
            val a = pts[i]; val b = pts[(i + 1) % pts.size]
            val ia = inner[i]; val ib = inner[(i + 1) % pts.size]
            val len = (b - a).length()
            val n = (len / every).roundToInt().coerceAtLeast(1)
            for (k in 0 until n) {
                val t = (k + 0.5f) / n
                out += Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) to Pt(ia.x + (ib.x - ia.x) * t, ia.y + (ib.y - ia.y) * t)
            }
        }
        return out
    }

    /** The pattern's stitch lines over the piece's bounds (the canvas clips them to the outline). */
    fun patternLines(pts: List<Pt>, pattern: Pattern, spacing: Float): List<List<Pt>> {
        if (pattern == Pattern.NONE || pts.size < 3) return emptyList()
        val b = bounds(pts)
        // Never more than a few thousand stitches, however big the piece or fine the spacing.
        var s = spacing.coerceAtLeast(0.2f)
        while ((b.width / s + 2) * (b.height / s + 2) > 2500f) s *= 1.25f
        val out = ArrayList<List<Pt>>()
        val x0 = floor(b.minX / s) * s
        val y0 = floor(b.minY / s) * s
        val cols = ceil((b.maxX - x0) / s).toInt() + 1
        val rows = ceil((b.maxY - y0) / s).toInt() + 1
        when (pattern) {
            Pattern.LINES -> for (i in 0..cols) out += listOf(Pt(x0 + i * s, b.minY), Pt(x0 + i * s, b.maxY))
            Pattern.GRID -> {
                for (i in 0..cols) out += listOf(Pt(x0 + i * s, b.minY), Pt(x0 + i * s, b.maxY))
                for (j in 0..rows) out += listOf(Pt(b.minX, y0 + j * s), Pt(b.maxX, y0 + j * s))
            }
            Pattern.DIAMOND -> {
                val span = b.width + b.height
                val n = ceil(span / s).toInt() + 2
                for (i in -n..n) {
                    val c = b.minX + i * s
                    out += listOf(Pt(c, b.minY), Pt(c + span, b.minY + span))
                    out += listOf(Pt(c, b.minY), Pt(c - span, b.minY + span))
                }
            }
            Pattern.JUJI -> {
                val h = s * 0.28f
                for (i in 0..cols) for (j in 0..rows) {
                    val c = Pt(x0 + i * s, y0 + j * s)
                    out += listOf(Pt(c.x - h, c.y), Pt(c.x + h, c.y))
                    out += listOf(Pt(c.x, c.y - h), Pt(c.x, c.y + h))
                }
            }
            Pattern.HITOMEZASHI -> {
                // Rows and columns of running stitch, each starting on or off the beat.
                for (j in 0..rows) {
                    val y = y0 + j * s
                    var x = x0 + (if (j % 2 == 0) 0f else s)
                    while (x < b.maxX) { out += listOf(Pt(x, y), Pt(x + s, y)); x += 2 * s }
                }
                for (i in 0..cols) {
                    val x = x0 + i * s
                    var y = y0 + (if ((i * 7 / 3) % 2 == 0) 0f else s)
                    while (y < b.maxY) { out += listOf(Pt(x, y), Pt(x, y + s)); y += 2 * s }
                }
            }
            Pattern.WAVES -> {
                for (j in 0..rows) {
                    val y = y0 + j * s
                    val pts2 = ArrayList<Pt>()
                    var x = b.minX
                    while (x <= b.maxX + 0.1f) {
                        pts2 += Pt(x, y + (s * 0.3f) * sin(x / s * PI).toFloat())
                        x += s / 6
                    }
                    out += pts2
                }
            }
            Pattern.NONE -> {}
        }
        return out
    }

    /** A piece's size as text, e.g. for the layer list. */
    fun sizeLabel(p: Piece, units: Units): String {
        val b = bounds(p)
        return Garments.number(b.width, units) + " × " + Garments.number(b.height, units) + " " + units.label
    }
}

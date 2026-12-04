package com.boro.notes.garment

import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import com.boro.notes.studio.PadStroke
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The Designs engine: preset garments drawn from a handful of measurements (inches, flat), so the
 * preset lines can't be deleted or knocked loose, only reshaped with handles. Your own lines and
 * fills sit on top, per side (front and back share one silhouette). Plain Kotlin, tested in
 * GarmentTest.
 */

@Serializable
enum class GarmentKind(val label: String) {
    JEAN("Base jean"),
    CARPENTER("Base carpenter"),
}

@Serializable
enum class GarmentSide(val label: String) { FRONT("Front"), BACK("Back") }

@Serializable
enum class Units(val label: String, val perInch: Float) { IN("in", 1f), CM("cm", 2.54f) }

/** A point added to a seam to flare or nip it: [dx] inches out from where the seam would run at [y]. */
@Serializable
data class Flare(val y: Float, val dx: Float = 0f, val inseam: Boolean = false)

/** One leg, as flat widths in inches. */
@Serializable
data class Leg(
    val thigh: Float = 10.5f,
    val knee: Float = 8.25f,
    val hem: Float = 7.75f,
    val flares: List<Flare> = emptyList(),
)

@Serializable
data class Features(
    val coinPocket: Boolean = true,
    val backPockets: Boolean = true,
    val yoke: Boolean = true,
    val beltLoops: Boolean = true,
    val rivets: Boolean = true,
    val hammerLoop: Boolean = false,
    val rulePocket: Boolean = false,
    val doubleKnee: Boolean = false,
)

/** A line you drew: x,y pairs in inches. */
@Serializable
data class UserLine(
    val points: List<Float>,
    val color: Long = 0xFF2B2B2B,
    val width: Float = 3f,
    val stitch: Boolean = false,
    val closed: Boolean = false,
) {
    fun pts(): List<Pt> = points.chunked(2).mapNotNull { if (it.size == 2) Pt(it[0], it[1]) else null }
}

/** A fill: the panel around ([x], [y]) is filled with [fabric] (an index into FABRICS), and follows reshaping. */
@Serializable
data class FillSeed(val x: Float, val y: Float, val fabric: Int)

@Serializable
data class SideArt(val lines: List<UserLine> = emptyList(), val fills: List<FillSeed> = emptyList())

@Serializable
data class Garment(
    val kind: GarmentKind = GarmentKind.JEAN,
    /** Flat widths and lengths, inches. */
    val waist: Float = 16f,
    val hip: Float = 19.5f,
    val rise: Float = 10.5f,
    val inseam: Float = 32f,
    /** The leg on the right of the drawing; the left mirrors it while [left] is null. */
    val right: Leg = Leg(),
    val left: Leg? = null,
    /** Front pocket opening: along the waistband from the side, down the side seam, and how much it scoops (0..1). */
    val pocketWidth: Float = 5.5f,
    val pocketDepth: Float = 3.75f,
    val pocketCurve: Float = 0.5f,
    val backPocket: Float = 6f,
    val features: Features = Features(),
    val front: SideArt = SideArt(),
    val back: SideArt = SideArt(),
    val units: Units = Units.IN,
) {
    val mirrored get() = left == null
    fun leftLeg(): Leg = left ?: right
    fun art(side: GarmentSide) = if (side == GarmentSide.FRONT) front else back
    fun withArt(side: GarmentSide, art: SideArt) = if (side == GarmentSide.FRONT) copy(front = art) else copy(back = art)
}

/** How a preset line is drawn. */
enum class LineKind { OUTLINE, SEAM, STITCH }

data class GLine(val pts: List<Pt>, val kind: LineKind, val closed: Boolean = false)

enum class DotKind { RIVET, BUTTON }

data class GDot(val at: Pt, val r: Float, val kind: DotKind)

/** A drag handle on the drawing. */
data class Handle(val id: String, val at: Pt, val label: String)

data class GBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width get() = maxX - minX
    val height get() = maxY - minY
}

data class GarmentDrawing(val lines: List<GLine>, val dots: List<GDot>, val handles: List<Handle>, val bounds: GBounds)

object Garments {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Doc(val garment: Garment)

    /** A garment design's JSON starts with an object; older free-drawn designs are a shape list. */
    fun isGarment(s: String): Boolean = s.trimStart().startsWith("{")

    fun decode(s: String): Garment? = runCatching { json.decodeFromString<Doc>(s).garment }.getOrNull()

    fun encode(g: Garment): String = json.encodeToString(Doc.serializer(), Doc(g))

    fun preset(kind: GarmentKind): Garment = when (kind) {
        GarmentKind.JEAN -> Garment()
        GarmentKind.CARPENTER -> Garment(
            kind = GarmentKind.CARPENTER,
            waist = 16.5f, hip = 21f, rise = 11.25f, inseam = 32f,
            right = Leg(thigh = 11.75f, knee = 10f, hem = 9.75f),
            pocketWidth = 5.75f, pocketDepth = 4f, pocketCurve = 0.35f, backPocket = 6.75f,
            features = Features(coinPocket = false, hammerLoop = true, rulePocket = true, doubleKnee = false),
        )
    }

    // ---- Geometry ----

    const val BAND = 1.5f
    private fun hipY(g: Garment) = g.rise * 0.62f
    private fun kneeY(g: Garment) = g.rise + g.inseam * 0.45f
    private fun hemY(g: Garment) = g.rise + g.inseam
    private fun centre(leg: Leg) = leg.thigh / 2f + 0.15f

    /** The right-hand outseam's guide points (before flares), top to bottom. */
    private fun outBase(g: Garment, leg: Leg): List<Pt> {
        val c = centre(leg)
        return listOf(
            Pt(g.waist / 2f, 0f),
            Pt(g.hip / 2f, hipY(g)),
            Pt(c + leg.thigh / 2f, g.rise + 1f),
            Pt(c + leg.knee / 2f, kneeY(g)),
            Pt(c + leg.hem / 2f, hemY(g)),
        )
    }

    private fun inBase(g: Garment, leg: Leg): List<Pt> {
        val c = centre(leg)
        return listOf(
            Pt(0f, g.rise),
            Pt(c - leg.thigh / 2f, g.rise + 1f),
            Pt(c - leg.knee / 2f, kneeY(g)),
            Pt(c - leg.hem / 2f, hemY(g)),
        )
    }

    /** x of a polyline at height [y] (linear between guide points). */
    private fun xAt(pts: List<Pt>, y: Float): Float {
        if (y <= pts.first().y) return pts.first().x
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            if (y <= b.y) return if (b.y == a.y) b.x else a.x + (b.x - a.x) * (y - a.y) / (b.y - a.y)
        }
        return pts.last().x
    }

    /** Guide points with the leg's flares slotted in (outward = away from the leg's middle). */
    private fun withFlares(base: List<Pt>, flares: List<Flare>, outward: Float): List<Pt> {
        if (flares.isEmpty()) return base
        val top = base.first().y
        val bottom = base.last().y
        val extra = flares.filter { it.y > top + 0.5f && it.y < bottom - 0.5f }
            .map { Pt(xAt(base, it.y) + it.dx * outward, it.y) }
        return (base + extra).sortedBy { it.y }
    }

    /** A smooth curve through [pts] (Catmull-Rom), [n] samples per span. */
    fun smooth(pts: List<Pt>, n: Int = 10): List<Pt> {
        if (pts.size < 3) return pts
        val out = ArrayList<Pt>()
        for (i in 0 until pts.size - 1) {
            val p0 = pts[max(0, i - 1)]
            val p1 = pts[i]
            val p2 = pts[i + 1]
            val p3 = pts[min(pts.size - 1, i + 2)]
            for (k in 0 until n) {
                val t = k.toFloat() / n
                val t2 = t * t
                val t3 = t2 * t
                fun c(a: Float, b: Float, cc: Float, d: Float) =
                    0.5f * (2 * b + (-a + cc) * t + (2 * a - 5 * b + 4 * cc - d) * t2 + (-a + 3 * b - 3 * cc + d) * t3)
                out += Pt(c(p0.x, p1.x, p2.x, p3.x), c(p0.y, p1.y, p2.y, p3.y))
            }
        }
        out += pts.last()
        return out
    }

    private fun mirror(pts: List<Pt>) = pts.map { Pt(-it.x, it.y) }

    /** The right outseam as drawn (smooth, with flares). */
    private fun outseam(g: Garment, leg: Leg) = smooth(withFlares(outBase(g, leg), leg.flares.filter { !it.inseam }, 1f))

    private fun inseamLine(g: Garment, leg: Leg) = smooth(withFlares(inBase(g, leg), leg.flares.filter { it.inseam }, -1f))

    /** x of the drawn right outseam at height [y]. */
    private fun outX(g: Garment, leg: Leg, y: Float) = xAt(outseam(g, leg), y)

    private fun quad(a: Pt, c: Pt, b: Pt, n: Int = 14): List<Pt> = (0..n).map { k ->
        val t = k.toFloat() / n
        val u = 1 - t
        Pt(u * u * a.x + 2 * u * t * c.x + t * t * b.x, u * u * a.y + 2 * u * t * c.y + t * t * b.y)
    }

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1))

    /** Front pocket opening on the right: from the waistband to the side seam, scooped by [Garment.pocketCurve]. */
    private fun pocketPoints(g: Garment, leg: Leg = g.right): Triple<Pt, Pt, Pt> {
        val sideTop = outX(g, leg, BAND)
        val a = Pt(sideTop - g.pocketWidth, BAND)
        val by = BAND + g.pocketDepth
        val b = Pt(outX(g, leg, by), by)
        val corner = Pt(sideTop, BAND)
        val mid = Pt((a.x + b.x) / 2, (a.y + b.y) / 2)
        val ctrl = Pt(mid.x + (mid.x - corner.x) * g.pocketCurve, mid.y + (mid.y - corner.y) * g.pocketCurve)
        return Triple(a, ctrl, b)
    }

    private fun backPocketTop(g: Garment) = if (g.features.yoke) 5.4f else 4f

    fun draw(g: Garment, side: GarmentSide): GarmentDrawing {
        val lines = ArrayList<GLine>()
        val dots = ArrayList<GDot>()
        val handles = ArrayList<Handle>()
        val r = g.right
        val l = g.leftLeg()
        val outR = outseam(g, r)
        val inR = inseamLine(g, r)
        val outL = mirror(outseam(g, l))
        val inL = mirror(inseamLine(g, l))
        // The silhouette, one closed line: right side down, round the legs, left side up.
        val outline = outR + inR.reversed() + inL + outL.reversed()
        lines += GLine(outline, LineKind.OUTLINE, closed = true)
        // Waistband.
        val bandR = outX(g, r, BAND)
        val bandL = -outX(g, l, BAND)
        lines += GLine(listOf(Pt(bandL, BAND), Pt(bandR, BAND)), LineKind.SEAM)
        lines += GLine(listOf(Pt(bandL + 0.1f, BAND - 0.2f), Pt(bandR - 0.1f, BAND - 0.2f)), LineKind.STITCH)
        lines += GLine(listOf(Pt(-g.waist / 2 + 0.1f, 0.2f), Pt(g.waist / 2 - 0.1f, 0.2f)), LineKind.STITCH)
        // Hems.
        val hy = hemY(g) - 0.75f
        lines += GLine(listOf(Pt(xAt(inR, hy), hy), Pt(xAt(outR, hy), hy)), LineKind.STITCH)
        lines += GLine(listOf(Pt(xAt(outL, hy), hy), Pt(xAt(inL, hy), hy)), LineKind.STITCH)
        // Centre seam.
        lines += GLine(listOf(Pt(0f, BAND), Pt(0f, g.rise)), LineKind.SEAM)
        if (g.features.beltLoops) {
            val xs = if (side == GarmentSide.FRONT) listOf(bandR - 0.6f, 2.6f, -2.6f, bandL + 0.6f) else listOf(bandR - 0.4f, g.waist / 4f, 0f, -g.waist / 4f, bandL + 0.4f)
            xs.forEach { x -> lines += GLine(rect(x - 0.25f, -0.15f, x + 0.25f, BAND + 0.25f), LineKind.SEAM, closed = true) }
        }
        if (side == GarmentSide.FRONT) {
            // Fly and button.
            lines += GLine(smooth(listOf(Pt(1.6f, BAND), Pt(1.6f, g.rise - 3.2f), Pt(1.15f, g.rise - 2f), Pt(0f, g.rise - 1.4f))), LineKind.STITCH)
            dots += GDot(Pt(0f, BAND / 2), 0.35f, DotKind.BUTTON)
            // Front pockets, mirrored.
            val (a, c, b) = pocketPoints(g)
            val pocketR = quad(a, c, b)
            val (la, lc, lb) = pocketPoints(g, l)
            val pocketL = mirror(quad(la, lc, lb))
            lines += GLine(pocketR, LineKind.SEAM)
            lines += GLine(pocketL, LineKind.SEAM)
            if (g.features.rivets) {
                listOf(a, b, pocketL.first(), pocketL.last()).forEach { dots += GDot(Pt(it.x + if (it.x > 0) -0.25f else 0.25f, it.y + 0.25f), 0.17f, DotKind.RIVET) }
            }
            if (g.features.coinPocket) {
                // On the wearer's right, which is the left of a front view.
                val x0 = bandL + 0.7f
                val coin = rect(x0, BAND + 0.2f, x0 + 2.8f, BAND + 3.3f)
                lines += GLine(listOf(coin[0], coin[3], coin[2], coin[1]), LineKind.SEAM)
                if (g.features.rivets) {
                    dots += GDot(Pt(x0 + 0.2f, BAND + 0.45f), 0.14f, DotKind.RIVET)
                    dots += GDot(Pt(x0 + 2.6f, BAND + 0.45f), 0.14f, DotKind.RIVET)
                }
            }
            if (g.features.rulePocket) {
                // Long rule pocket down the right leg's side seam.
                val y0 = g.rise + 1.2f
                val y1 = y0 + 7.5f
                val x0 = xAt(outR, y0) - 2.8f
                lines += GLine(listOf(Pt(xAt(outR, y0), y0), Pt(x0, y0), Pt(x0 + 0.2f, y1), Pt(xAt(outR, y1), y1)), LineKind.SEAM)
            }
            if (g.features.hammerLoop) {
                // Hammer loop hanging off the left leg's side seam.
                val y0 = g.rise - 0.5f
                val y1 = g.rise + 3.5f
                val x = xAt(outL, y0)
                lines += GLine(listOf(Pt(x, y0), Pt(x + 1.1f, y0), Pt(xAt(outL, y1) + 1.1f, y1), Pt(xAt(outL, y1), y1)), LineKind.SEAM)
            }
            if (g.features.doubleKnee) doubleKnee(g, outR, inR, outL, inL, lines)
            // Handles: silhouette, pocket.
            handles += Handle("pocket-width", a, "Pocket opening")
            handles += Handle("pocket-depth", b, "Pocket depth")
            handles += Handle("pocket-curve", quad(a, c, b)[7], "Pocket curve")
        } else {
            // Back: yoke, back pockets.
            if (g.features.yoke) {
                lines += GLine(listOf(Pt(xAt(outL, 3f), 3f), Pt(0f, 4.5f), Pt(xAt(outR, 3f), 3f)), LineKind.SEAM)
                lines += GLine(listOf(Pt(xAt(outL, 3.3f) + 0.1f, 3.3f), Pt(0f, 4.8f), Pt(xAt(outR, 3.3f) - 0.1f, 3.3f)), LineKind.STITCH)
            }
            if (g.features.backPockets) {
                val top = backPocketTop(g)
                listOf(1f, -1f).forEach { s ->
                    val cx = s * (if (s > 0) bandR else -bandL) * 0.5f
                    val w = g.backPocket
                    val h = w * 1.1f
                    val pts = if (g.kind == GarmentKind.CARPENTER) {
                        listOf(Pt(cx - w / 2, top), Pt(cx + w / 2, top), Pt(cx + w / 2, top + h - 0.8f), Pt(cx + w / 2 - 0.8f, top + h), Pt(cx - w / 2 + 0.8f, top + h), Pt(cx - w / 2, top + h - 0.8f))
                    } else {
                        listOf(Pt(cx - w / 2, top), Pt(cx + w / 2, top), Pt(cx + w / 2, top + h * 0.82f), Pt(cx, top + h), Pt(cx - w / 2, top + h * 0.82f))
                    }
                    lines += GLine(pts, LineKind.SEAM, closed = true)
                    lines += GLine(listOf(Pt(cx - w / 2 + 0.15f, top + 0.6f), Pt(cx + w / 2 - 0.15f, top + 0.6f)), LineKind.STITCH)
                    if (s > 0) handles += Handle("back-pocket", Pt(cx + w / 2, top), "Back pocket")
                }
            }
            if (g.features.doubleKnee) doubleKnee(g, outR, inR, outL, inL, lines)
        }
        // Silhouette handles (both sides).
        val cR = centre(r)
        handles += Handle("waist", Pt(g.waist / 2, 0f), "Waist")
        handles += Handle("hip", Pt(g.hip / 2, hipY(g)), "Hip")
        handles += Handle("rise", Pt(0f, g.rise), "Rise")
        handles += Handle("thigh-r", Pt(cR + r.thigh / 2, g.rise + 1f), "Thigh")
        handles += Handle("knee-r", Pt(cR + r.knee / 2, kneeY(g)), "Knee")
        handles += Handle("hem-r", Pt(cR + r.hem / 2, hemY(g)), "Leg opening")
        r.flares.forEachIndexed { i, f -> handles += Handle("flare-r-$i", flarePoint(g, r, f, 1f), "Seam point") }
        if (!g.mirrored) {
            val cL = centre(l)
            handles += Handle("thigh-l", Pt(-(cL + l.thigh / 2), g.rise + 1f), "Thigh")
            handles += Handle("knee-l", Pt(-(cL + l.knee / 2), kneeY(g)), "Knee")
            handles += Handle("hem-l", Pt(-(cL + l.hem / 2), hemY(g)), "Leg opening")
            l.flares.forEachIndexed { i, f -> handles += Handle("flare-l-$i", flarePoint(g, l, f, -1f), "Seam point") }
        }
        val all = lines.flatMap { it.pts } + handles.map { it.at }
        val bounds = GBounds(all.minOf { it.x } - 1f, all.minOf { it.y } - 1f, all.maxOf { it.x } + 1f, all.maxOf { it.y } + 1f)
        return GarmentDrawing(lines, dots, handles, bounds)
    }

    private fun flarePoint(g: Garment, leg: Leg, f: Flare, sign: Float): Pt {
        val base = if (f.inseam) inBase(g, leg) else outBase(g, leg)
        val x = xAt(base, f.y) + f.dx * (if (f.inseam) -1f else 1f)
        return Pt(x * sign, f.y)
    }

    private fun doubleKnee(g: Garment, outR: List<Pt>, inR: List<Pt>, outL: List<Pt>, inL: List<Pt>, lines: MutableList<GLine>) {
        val y0 = kneeY(g) - 5f
        val y1 = kneeY(g) + 4f
        listOf(y0, y1).forEach { y ->
            lines += GLine(listOf(Pt(xAt(inR, y), y), Pt(xAt(outR, y), y)), LineKind.SEAM)
            lines += GLine(listOf(Pt(xAt(outL, y), y), Pt(xAt(inL, y), y)), LineKind.SEAM)
            val sy = y + if (y == y0) 0.25f else -0.25f
            lines += GLine(listOf(Pt(xAt(inR, sy), sy), Pt(xAt(outR, sy), sy)), LineKind.STITCH)
            lines += GLine(listOf(Pt(xAt(outL, sy), sy), Pt(xAt(inL, sy), sy)), LineKind.STITCH)
        }
    }

    // ---- Editing ----

    /** The handle within [tolerance] of [at], nearest first. */
    fun handleAt(d: GarmentDrawing, at: Pt, tolerance: Float): Handle? =
        d.handles.filter { it.at.dist(at) <= tolerance }.minByOrNull { it.at.dist(at) }

    /** Moves handle [id] to [to], reshaping the garment. Mirrored legs change together. */
    fun drag(g: Garment, id: String, to: Pt): Garment {
        fun legR(change: (Leg) -> Leg) = g.copy(right = change(g.right))
        fun legL(change: (Leg) -> Leg) = g.copy(left = change(g.leftLeg()))
        return when {
            id == "waist" -> g.copy(waist = (to.x * 2).coerceIn(8f, g.hip))
            id == "hip" -> g.copy(hip = (to.x * 2).coerceIn(g.waist, 40f))
            id == "rise" -> g.copy(rise = to.y.coerceIn(6f, 18f))
            id == "thigh-r" -> legR { it.copy(thigh = (to.x - 0.15f).coerceIn(4f, 20f)) }
            id == "knee-r" -> legR { it.copy(knee = (2 * (to.x - centre(it))).coerceIn(3f, 24f)) }
            id == "hem-r" -> legR { it.copy(hem = (2 * (to.x - centre(it))).coerceIn(3f, 30f)) }.copy(inseam = (to.y - g.rise).coerceIn(4f, 40f))
            id == "thigh-l" -> legL { it.copy(thigh = (-to.x - 0.15f).coerceIn(4f, 20f)) }
            id == "knee-l" -> legL { it.copy(knee = (2 * (-to.x - centre(it))).coerceIn(3f, 24f)) }
            id == "hem-l" -> legL { it.copy(hem = (2 * (-to.x - centre(it))).coerceIn(3f, 30f)) }.copy(inseam = (to.y - g.rise).coerceIn(4f, 40f))
            id.startsWith("flare-r-") -> legR { moveFlare(g, it, id.removePrefix("flare-r-").toInt(), Pt(to.x, to.y)) }
            id.startsWith("flare-l-") -> legL { moveFlare(g, it, id.removePrefix("flare-l-").toInt(), Pt(-to.x, to.y)) }
            id == "pocket-width" -> g.copy(pocketWidth = (outX(g, g.right, BAND) - to.x).coerceIn(2f, g.waist / 2 - 1f))
            id == "pocket-depth" -> g.copy(pocketDepth = (to.y - BAND).coerceIn(1.5f, g.rise - BAND - 1f))
            id == "pocket-curve" -> {
                val (a, _, b) = pocketPoints(g)
                val corner = Pt(outX(g, g.right, BAND), BAND)
                val mid = Pt((a.x + b.x) / 2, (a.y + b.y) / 2)
                val away = mid - corner
                val len = away.length().coerceAtLeast(0.01f)
                // How far past the straight line, towards the body, the curve is pulled.
                val along = ((to - mid).x * away.x + (to - mid).y * away.y) / len
                g.copy(pocketCurve = (along / len * 2f).coerceIn(-0.6f, 1.2f))
            }
            id == "back-pocket" -> {
                val bandR = outX(g, g.right, BAND)
                g.copy(backPocket = (2 * (to.x - bandR * 0.5f)).coerceIn(3f, bandR - 0.5f))
            }
            else -> g
        }
    }

    private fun moveFlare(g: Garment, leg: Leg, i: Int, to: Pt): Leg {
        val f = leg.flares.getOrNull(i) ?: return leg
        val base = if (f.inseam) inBase(g, leg) else outBase(g, leg)
        val y = to.y.coerceIn(base.first().y + 0.6f, base.last().y - 0.6f)
        val dx = (to.x - xAt(base, y)) * (if (f.inseam) -1f else 1f)
        return leg.copy(flares = leg.flares.mapIndexed { j, o -> if (j == i) Flare(y, dx.coerceIn(-8f, 8f), f.inseam) else o })
    }

    /** Adds a point to the seam nearest [at] (within [tolerance]), for flaring or nipping it. */
    fun addFlare(g: Garment, at: Pt, tolerance: Float): Garment? {
        val rightSide = at.x >= 0f
        val leg = if (rightSide) g.right else g.leftLeg()
        val p = if (rightSide) at else Pt(-at.x, at.y)
        val out = outseam(g, leg)
        val inn = inseamLine(g, leg)
        if (p.y < g.rise + 1.2f || p.y > hemY(g) - 0.8f) return null
        val dOut = abs(xAt(out, p.y) - p.x)
        val dIn = abs(xAt(inn, p.y) - p.x)
        if (min(dOut, dIn) > tolerance) return null
        val flare = Flare(p.y, 0f, inseam = dIn < dOut)
        val updated = leg.copy(flares = leg.flares + flare)
        return if (rightSide || g.mirrored) g.copy(right = updated) else g.copy(left = updated)
    }

    fun removeFlare(g: Garment, id: String): Garment = when {
        id.startsWith("flare-r-") -> g.copy(right = g.right.copy(flares = g.right.flares.filterIndexed { i, _ -> i != id.removePrefix("flare-r-").toInt() }))
        id.startsWith("flare-l-") && g.left != null -> g.copy(left = g.left.copy(flares = g.left.flares.filterIndexed { i, _ -> i != id.removePrefix("flare-l-").toInt() }))
        else -> g
    }

    /** Unlocks the legs (the left starts as a copy of the right) or locks them back to mirror the right. */
    fun setMirrored(g: Garment, mirrored: Boolean): Garment =
        if (mirrored) g.copy(left = null) else g.copy(left = g.left ?: g.right)

    // ---- Your lines and fills ----

    /** The preset lines that bound panels (stitching doesn't split a panel). */
    private fun walls(d: GarmentDrawing, art: SideArt): List<List<Pt>> =
        d.lines.filter { it.kind != LineKind.STITCH }.map { if (it.closed) it.pts + it.pts.first() else it.pts } +
            art.lines.filter { !it.stitch }.map { if (it.closed) it.pts() + it.pts().first() else it.pts() }

    /** Pulls the ends of a new line onto the nearest garment line within [tolerance], so it meets the seam cleanly. */
    fun snapEnds(points: List<Pt>, g: Garment, side: GarmentSide, tolerance: Float = 0.6f): List<Pt> {
        if (points.size < 2) return points
        val d = draw(g, side)
        val targets = d.lines.filter { it.kind != LineKind.STITCH }.map { if (it.closed) it.pts + it.pts.first() else it.pts } +
            g.art(side).lines.map { it.pts() }
        fun snap(p: Pt): Pt {
            var best: Pt? = null
            var bestD = tolerance
            for (line in targets) for (i in 0 until line.size - 1) {
                val q = nearestOnSegment(p, line[i], line[i + 1])
                val dd = q.dist(p)
                if (dd < bestD) { bestD = dd; best = q }
            }
            return best ?: p
        }
        return listOf(snap(points.first())) + points.subList(1, points.size - 1) + snap(points.last())
    }

    private fun nearestOnSegment(p: Pt, a: Pt, b: Pt): Pt {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        if (len2 == 0f) return a
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        return Pt(a.x + ab.x * t, a.y + ab.y * t)
    }

    /** The panel around [at] (the area the garment's lines and yours enclose), or null if it's open. */
    fun panel(g: Garment, side: GarmentSide, at: Pt): List<Pt>? {
        val d = draw(g, side)
        val walls = walls(d, g.art(side))
        // The flood fill works from the origin, so shift everything into positive space.
        val ox = d.bounds.minX
        val oy = d.bounds.minY
        val strokes = walls.filter { it.size >= 2 }.map { pts -> PadStroke(0xFF000000, 0.001f, pts.flatMap { listOf(it.x - ox, it.y - oy) }, smooth = false) }
        val poly = Pad.floodFill(strokes, Pt(at.x - ox, at.y - oy), d.bounds.width, d.bounds.height, gap = 0.12f) ?: return null
        return poly.map { Pt(it.x + ox, it.y + oy) }
    }

    /** The fill tool: fills the panel at [at] with [fabric], or changes the fabric of a filled one. */
    fun fill(g: Garment, side: GarmentSide, at: Pt, fabric: Int): Garment {
        val art = g.art(side)
        val existing = art.fills.indexOfLast { s -> panel(g, side, Pt(s.x, s.y))?.let { Pad.contains(it, at) } == true }
        if (existing >= 0) return g.withArt(side, art.copy(fills = art.fills.mapIndexed { i, s -> if (i == existing) s.copy(fabric = fabric) else s }))
        if (panel(g, side, at) == null) return g
        return g.withArt(side, art.copy(fills = art.fills + FillSeed(at.x, at.y, fabric)))
    }

    /** The eraser: takes away your lines it touches, fills it rubs inside, and seam points. Preset lines stay. */
    fun erase(g: Garment, side: GarmentSide, path: List<Pt>, radius: Float): Garment {
        var out = g
        val d = draw(g, side)
        d.handles.filter { it.id.startsWith("flare-") && path.any { p -> p.dist(it.at) < radius * 1.5f } }
            .sortedByDescending { it.id.substringAfterLast('-').toInt() }
            .forEach { out = removeFlare(out, it.id) }
        val art = out.art(side)
        val strokes = art.lines.map { PadStroke(it.color, it.width, it.points, closed = it.closed, smooth = false) }
        val hit = Pad.touched(strokes, path, radius)
        val lines = art.lines.filterIndexed { i, _ -> i !in hit }
        val fills = if (hit.isNotEmpty()) art.fills else art.fills.filterNot { s ->
            panel(out, side, Pt(s.x, s.y))?.let { poly -> path.any { Pad.contains(poly, it) } } == true
        }
        return out.withArt(side, art.copy(lines = lines, fills = fills))
    }

    // ---- Measurements ----

    data class Measure(val label: String, val inches: Float)

    fun measures(g: Garment): List<Measure> {
        val l = g.leftLeg()
        val legs = if (g.mirrored) listOf(
            Measure("Thigh", g.right.thigh), Measure("Knee", g.right.knee), Measure("Leg opening", g.right.hem),
        ) else listOf(
            Measure("Thigh (right)", g.right.thigh), Measure("Thigh (left)", l.thigh),
            Measure("Knee (right)", g.right.knee), Measure("Knee (left)", l.knee),
            Measure("Leg opening (right)", g.right.hem), Measure("Leg opening (left)", l.hem),
        )
        return listOf(Measure("Waist", g.waist), Measure("Hip", g.hip), Measure("Front rise", g.rise), Measure("Inseam", g.inseam)) + legs +
            listOf(Measure("Front pocket", g.pocketWidth), Measure("Back pocket", g.backPocket))
    }

    /** "16.0 in" or "40.6 cm". */
    fun format(inches: Float, units: Units): String = "%.1f %s".format(inches * units.perInch, units.label)

    /** What a handle measures right now, for the chip shown while dragging it. */
    fun handleMeasure(g: Garment, id: String): String? {
        val l = g.leftLeg()
        val v = when (id) {
            "waist" -> g.waist
            "hip" -> g.hip
            "rise" -> g.rise
            "thigh-r" -> g.right.thigh
            "knee-r" -> g.right.knee
            "hem-r" -> g.right.hem
            "thigh-l" -> l.thigh
            "knee-l" -> l.knee
            "hem-l" -> l.hem
            "pocket-width" -> g.pocketWidth
            "pocket-depth" -> g.pocketDepth
            "back-pocket" -> g.backPocket
            else -> return null
        }
        val extra = if (id.startsWith("hem")) " · inseam ${format(g.inseam, g.units)}" else ""
        return format(v, g.units) + " flat" + extra
    }
}

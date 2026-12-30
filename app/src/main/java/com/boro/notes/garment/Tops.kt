package com.boro.notes.garment

import com.boro.notes.sketch.Pt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Tops: the Detroit jacket, type one jacket, hoodie, chore vest and button-up shirts (long and
 * short sleeve), generated from the upper-body measurements like the jeans are from the lower.
 * Drawn flat like a tech flat in inches: y = 0 is the top of the shoulder by the neck, x = 0 the
 * centre front; sleeves sit out at an angle so pockets and panels on the body stay clear. The
 * base is locked, sizes are typed tweaks on top, and pieces go on as layers (see Pieces.kt).
 * Plain Kotlin, tested in GarmentTest.
 */
object Tops {
    /** How a kind of top is cut: ease and lengths added to the body, its sleeve and its trims. */
    private data class Spec(
        /** Added to the chest round. */
        val ease: Float,
        /** Body length past the back length (nape to waist). */
        val over: Float,
        val shoulderPlus: Float,
        /** Sleeve length past your arm length, or a fixed length for short sleeves. */
        val sleevePlus: Float,
        val shortSleeve: Boolean = false,
        val bicepEase: Float,
        val cuffEase: Float,
        /** Hem width less than the chest (a band pulls it in). */
        val sweepLess: Float,
        /** How much lower than the body's underarm the armhole sits. */
        val armDrop: Float,
        val frontNeck: Float,
        val slope: Float,
        /** Sleeve angle out from straight down, degrees. */
        val angle: Float,
        /** Waistband or rib hem height (0 = a plain hem). */
        val band: Float,
        val cuffH: Float,
        val stand: Float,
        /** Collar point: across from the centre and down from the front neck; and how far the collar spreads onto the shoulder. */
        val pointX: Float,
        val pointY: Float,
        val spread: Float,
        /** A shirt's curved tail. */
        val tail: Float = 0f,
        val placket: Float = 0.6f,
    )

    private fun spec(k: GarmentKind): Spec = when (k) {
        GarmentKind.SHIRT_LONG -> Spec(6f, 11f, 0.5f, 0.5f, false, 3f, 2.5f, 0f, 0f, 2.6f, 1.75f, 33f, 0f, 2.5f, 1.25f, 1.9f, 0.9f, 0.4f, tail = 2.25f)
        GarmentKind.SHIRT_SHORT -> Spec(6f, 11f, 0.5f, 9.5f, true, 3f, 0f, 0f, 0f, 2.6f, 1.75f, 50f, 0f, 0f, 1.25f, 1.9f, 0.9f, 0.4f, tail = 2.25f)
        GarmentKind.DETROIT -> Spec(9f, 7.5f, 1.5f, 1f, false, 5f, 3f, 1.5f, 0.75f, 3f, 1.75f, 33f, 2.25f, 2.5f, 1.5f, 3.4f, 2.2f, 1.4f)
        GarmentKind.TYPE_ONE -> Spec(9f, 5f, 1.5f, 0.75f, false, 5f, 3f, 0.5f, 0.75f, 2.8f, 1.75f, 33f, 2f, 2f, 1.25f, 2.5f, 1.4f, 0.9f, placket = 0.75f)
        GarmentKind.HOODIE -> Spec(7f, 9.5f, 3f, -1f, false, 4f, 0.5f, 2f, 1.5f, 3.2f, 1.25f, 30f, 2.5f, 2.5f, 0f, 0f, 0f, 0f)
        GarmentKind.CHORE_VEST -> Spec(6f, 9f, -1f, 0f, false, 0f, 0f, 0f, 2f, 6f, 1.75f, 0f, 0f, 0f, 1.25f, 1.9f, 0.9f, 0.4f)
        else -> spec(GarmentKind.SHIRT_LONG)
    }

    /** What each kind starts with switched on. */
    fun features(k: GarmentKind): Features = when (k) {
        GarmentKind.SHIRT_LONG, GarmentKind.SHIRT_SHORT -> Features(collar = true, chestPocket = true, pocketFlap = false, lowerPockets = false, yoke = true, backPleat = true)
        GarmentKind.DETROIT -> Features(collar = true, chestPocket = true, lowerPockets = true, waistband = true, zip = true, yoke = false)
        GarmentKind.TYPE_ONE -> Features(collar = true, chestPocket = true, pocketFlap = true, lowerPockets = false, yoke = true, pleats = true, cinch = true)
        GarmentKind.HOODIE -> Features(collar = false, chestPocket = false, lowerPockets = false, hood = true, kangaroo = true, drawcords = true, zip = false)
        GarmentKind.CHORE_VEST -> Features(collar = false, chestPocket = true, twoChestPockets = true, lowerPockets = true, cinch = false, yoke = false)
        else -> Features()
    }

    /** The Features menu for a kind of top. */
    fun toggles(k: GarmentKind): List<FeatureToggle> {
        val out = ArrayList<FeatureToggle>()
        fun t(key: String, label: String, group: String, get: (Features) -> Boolean, set: (Features, Boolean) -> Features) { out += FeatureToggle(key, label, group, get, set) }
        if (k == GarmentKind.HOODIE) {
            t("hood", "Hood", "Front", { it.hood }, { f, v -> f.copy(hood = v) })
            t("drawcords", "Drawcords", "Front", { it.drawcords }, { f, v -> f.copy(drawcords = v) })
            t("kangaroo", "Kangaroo pocket", "Front", { it.kangaroo }, { f, v -> f.copy(kangaroo = v) })
        } else {
            t("collar", "Collar", "Front", { it.collar }, { f, v -> f.copy(collar = v) })
        }
        if (k == GarmentKind.DETROIT || k == GarmentKind.HOODIE) t("zip", "Zip front", "Front", { it.zip }, { f, v -> f.copy(zip = v) })
        if (k != GarmentKind.HOODIE) {
            t("chest-pocket", "Chest pocket", "Pockets", { it.chestPocket }, { f, v -> f.copy(chestPocket = v) })
            t("two-chest", "Both sides", "Pockets", { it.twoChestPockets }, { f, v -> f.copy(twoChestPockets = v) })
            t("flap", "Pocket flaps", "Pockets", { it.pocketFlap }, { f, v -> f.copy(pocketFlap = v) })
        }
        if (k == GarmentKind.DETROIT || k == GarmentKind.CHORE_VEST) t("lower-pockets", "Lower pockets", "Pockets", { it.lowerPockets }, { f, v -> f.copy(lowerPockets = v) })
        if (k == GarmentKind.TYPE_ONE) {
            t("yoke", "Front yoke", "Front", { it.yoke }, { f, v -> f.copy(yoke = v) })
            t("pleats", "Front pleats", "Front", { it.pleats }, { f, v -> f.copy(pleats = v) })
        }
        if (k == GarmentKind.SHIRT_LONG || k == GarmentKind.SHIRT_SHORT) {
            t("yoke", "Back yoke", "Back", { it.yoke }, { f, v -> f.copy(yoke = v) })
            t("back-pleat", "Box pleat", "Back", { it.backPleat }, { f, v -> f.copy(backPleat = v) })
        }
        if (k == GarmentKind.TYPE_ONE || k == GarmentKind.CHORE_VEST) t("cinch", "Cinch back", "Back", { it.cinch }, { f, v -> f.copy(cinch = v) })
        if (k.sleeves && !spec(k).shortSleeve) t("cuffs", if (k == GarmentKind.HOODIE) "Rib cuffs" else "Cuffs", "Sleeves", { it.cuffs }, { f, v -> f.copy(cuffs = v) })
        if (spec(k).band > 0f) t("waistband", if (k == GarmentKind.HOODIE) "Rib hem" else "Waistband", "Hem", { it.waistband }, { f, v -> f.copy(waistband = v) })
        return out
    }

    fun sizes(k: GarmentKind): List<SizeField> {
        val out = mutableListOf(SizeField("chest", "Chest, pit to pit"), SizeField("length", "Body length"), SizeField("shoulder", "Shoulder width"))
        if (k.sleeves) {
            out += SizeField("sleeve", "Sleeve length")
            out += SizeField("bicep", "Bicep, flat")
            out += SizeField("cuff", if (spec(k).shortSleeve) "Sleeve opening, flat" else "Cuff, flat")
        }
        out += SizeField("sweep", "Hem width")
        out += SizeField("neck", "Neck width")
        return out
    }

    fun generated(g: Garment): Dims {
        fun b(k: String) = Body.get(g.body, k)
        val s = spec(g.kind)
        val chest = (b("chest") + s.ease) / 2
        val bicep = if (g.kind.sleeves) (b("bicep") + s.bicepEase) / 2 else 0f
        return Dims(
            kind = g.kind,
            chest = chest,
            length = b("backLength") + s.over,
            shoulder = b("shoulder") + s.shoulderPlus,
            sleeve = when {
                !g.kind.sleeves -> 0f
                s.shortSleeve -> s.sleevePlus
                else -> b("armLength") + s.sleevePlus
            },
            bicep = bicep,
            cuff = when {
                !g.kind.sleeves -> 0f
                s.shortSleeve -> bicep - 0.75f
                else -> (b("wrist") + s.cuffEase) / 2
            },
            sweep = chest - s.sweepLess,
            neck = b("neck") / 3f + 0.75f,
            chestLine = b("chest") / 4f + 0.25f + s.armDrop,
            waistLine = b("backLength"),
        )
    }

    private fun Float.within(lo: Float, hi: Float) = if (hi < lo) lo else coerceIn(lo, hi)

    fun dims(g: Garment): Dims {
        val d = generated(g)
        val s = spec(g.kind)
        fun t(k: String) = g.tweaks[k] ?: 0f
        val chest = (d.chest + t("chest")).within(10f, 40f)
        val length = (d.length + t("length")).within(10f, 48f)
        val shoulder = (d.shoulder + t("shoulder")).within(8f, chest + 8f)
        val sleeve = if (!g.kind.sleeves) 0f else (d.sleeve + t("sleeve")).within(2f, if (s.shortSleeve) 20f else 40f)
        val bicep = if (!g.kind.sleeves) 0f else (d.bicep + t("bicep")).within(3f, 16f)
        val cuff = if (!g.kind.sleeves) 0f else (d.cuff + t("cuff")).within(2.5f, bicep)
        val neck = (d.neck + t("neck")).within(3.5f, shoulder - 2f)
        val chestLine = d.chestLine.within(s.slope + 2f, length - s.band - 2f)
        return d.copy(
            chest = chest, length = length, shoulder = shoulder, sleeve = sleeve, bicep = bicep, cuff = cuff,
            sweep = (d.sweep + t("sweep")).within(8f, 50f), neck = neck,
            chestLine = chestLine,
            waistLine = d.waistLine.within(chestLine + 1f, max(chestLine + 1f, length + 4f)),
        )
    }

    // ---- Geometry ----

    /** How far down a front yoke sits. */
    fun yokeY(d: Dims) = d.chestLine * 0.42f + 0.6f

    /** The right half's key points and lines, worked out once per size change. */
    class Shape(
        val d: Dims,
        val neckPt: Pt,
        val shoulderPt: Pt,
        val underarm: Pt,
        /** The side seam from the underarm to the hem. */
        val side: List<Pt>,
        /** Where the sleeve meets the side seam (or the underarm when it doesn't reach it). */
        val meet: Pt,
        /** Sleeve: top line from the shoulder, cuff corners, and the axis. */
        val cuffTop: Pt?,
        val cuffIn: Pt?,
        val axis: Pt,
        /** The armhole seam you can see, shoulder down to [meet]. */
        val armhole: List<Pt>,
        /** The hem from the side to the centre. */
        val hem: List<Pt>,
        val frontNeck: Float,
        val band: Float,
        val stand: Float,
    )

    fun shape(d: Dims, f: Features): Shape {
        val s = spec(d.kind)
        val nw = d.neck / 2
        val n = Pt(nw, 0f)
        val sh = Pt(d.shoulder / 2, s.slope)
        val a = Pt(d.chest / 2, d.chestLine)
        val bandH = if (f.waistband) s.band else 0f
        val tail = if (s.tail > 0f) min(s.tail, (d.length - d.chestLine) * 0.4f) else 0f
        val sideEnd = Pt(d.sweep / 2, d.length - tail)
        val side = listOf(a, sideEnd)
        val hem = if (tail > 0f) Garments.quad(sideEnd, Pt(d.sweep / 2 * 0.55f, d.length), Pt(0f, d.length), 10) else listOf(sideEnd, Pt(0f, d.length))
        val th = Math.toRadians(s.angle.toDouble())
        val u = Pt(sin(th).toFloat(), cos(th).toFloat())
        if (!d.kind.sleeves) {
            val arm = Garments.quad(sh, Pt(sh.x + 0.2f, a.y), a, 12)
            return Shape(d, n, sh, a, side, a, null, null, u, arm, hem, s.frontNeck, bandH, s.stand)
        }
        // Perpendicular to the sleeve, towards its underarm.
        val nv = Pt(-u.y, u.x)
        val c1 = sh + u * d.sleeve
        val c2 = c1 + nv * d.cuff
        val inner = sh + nv * d.bicep + u * 1f
        val meet = crossing(c2, inner, a, sideEnd) ?: a
        val arm = Garments.quad(sh, Pt(sh.x + (meet.x - sh.x) * 0.1f, sh.y + (meet.y - sh.y) * 0.75f), meet, 12)
        return Shape(d, n, sh, a, if (meet == a) side else listOf(meet, sideEnd), meet, c1, c2, u, arm, hem, s.frontNeck, bandH, s.stand)
    }

    /** Where the line from [p] towards [q] crosses the segment [a]-[b], if it does (past [p]). */
    private fun crossing(p: Pt, q: Pt, a: Pt, b: Pt): Pt? {
        val r = q - p
        val sv = b - a
        val den = r.x * sv.y - r.y * sv.x
        if (kotlin.math.abs(den) < 1e-5f) return null
        val w = a - p
        val t = (w.x * sv.y - w.y * sv.x) / den
        val k = (w.x * r.y - w.y * r.x) / den
        return if (t >= 0f && k in 0f..1f) p + r * t else null
    }

    /** Where the collar's outer edge meets the shoulder seam. */
    private fun collarEdge(sp: Shape, spread: Float): Pt {
        val n = sp.neckPt
        val sh = sp.shoulderPt
        val x = min(n.x + spread, sh.x - 0.5f)
        return Pt(x, n.y + (sh.y - n.y) * (x - n.x) / (sh.x - n.x).coerceAtLeast(0.1f))
    }

    private fun collared(g: Garment) = g.kind != GarmentKind.HOODIE && g.features.collar
    private fun hooded(g: Garment) = g.kind == GarmentKind.HOODIE && g.features.hood

    private fun hoodOutline(nw: Float) = Garments.smooth(listOf(Pt(0f, -12.5f), Pt(nw + 1.6f, -11.2f), Pt(nw + 3f, -7.5f), Pt(nw + 2.6f, -3.5f), Pt(nw + 0.6f, 0.3f)), 8)

    /** The right half of the outline, from the top of the centre line round to the centre of the hem. */
    private fun rightHalf(g: Garment, sp: Shape, side: GarmentSide): List<Pt> {
        val d = sp.d
        val nw = d.neck / 2
        val top: List<Pt> = when {
            hooded(g) -> hoodOutline(nw)
            // The collar rolls over onto the shoulder, so the outline goes round it.
            collared(g) -> listOf(Pt(0f, -sp.stand), Pt(nw - 0.15f, -sp.stand + 0.1f), collarEdge(sp, spec(g.kind).spread))
            else -> {
                val depth = if (side == GarmentSide.FRONT) sp.frontNeck else 0.75f
                // A vest buttons up to a V; a hoodie without its hood has a round neck.
                if (side == GarmentSide.FRONT && g.kind == GarmentKind.CHORE_VEST) Garments.quad(Pt(0f, depth), Pt(nw * 0.75f, depth * 0.4f), sp.neckPt, 10)
                else Garments.quad(Pt(0f, depth), Pt(nw, depth), sp.neckPt, 10)
            }
        }
        val arm = if (sp.cuffTop != null && sp.cuffIn != null) listOf(sp.shoulderPt, sp.cuffTop, sp.cuffIn, sp.meet) else sp.armhole
        return top + arm + sp.side.drop(1) + sp.hem.drop(1)
    }

    fun outline(g: Garment, sp: Shape, side: GarmentSide): List<Pt> {
        val r = rightHalf(g, sp, side)
        return r + Garments.mirror(r).reversed().drop(1).dropLast(1)
    }

    /** x of the side seam at [y] (the body's edge). */
    private fun sideX(sp: Shape, y: Float) = Garments.xAt(listOf(sp.underarm, sp.side.last()), y)

    /** The point on the sleeve's inner edge level with [along] down its top line, for cuffs and hems. */
    private fun across(sp: Shape, fromEnd: Float): Pair<Pt, Pt> {
        val c1 = sp.cuffTop!!
        val c2 = sp.cuffIn!!
        val t1 = c1 - sp.axis * fromEnd
        val back = c2 - sp.meet
        val along = back.x * sp.axis.x + back.y * sp.axis.y
        val k = if (along > 0.1f) (fromEnd / along).coerceIn(0f, 1f) else 0f
        return t1 to (c2 + (sp.meet - c2) * k)
    }

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1))

    /** Mirrors every line in [lines] onto the left too. */
    private fun both(lines: List<GLine>): List<GLine> = lines.map { if (oneSided(it)) it.copy(label = null) else it } +
        lines.filterNot { oneSided(it) }.map { it.copy(pts = Garments.mirror(it.pts)) }

    /** Mirrors [dot] onto the left too. */
    private fun MutableList<GDot>.both(dot: GDot) { add(dot); add(dot.copy(at = Pt(-dot.at.x, dot.at.y))) }

    fun draw(g: Garment, side: GarmentSide): GarmentDrawing {
        val d = dims(g)
        val f = g.features
        val s = spec(g.kind)
        val sp = shape(d, f)
        val nw = d.neck / 2
        val lines = ArrayList<GLine>()
        val dots = ArrayList<GDot>()
        val front = side == GarmentSide.FRONT
        lines += GLine(outline(g, sp, side), LineKind.OUTLINE, closed = true)
        val right = ArrayList<GLine>()
        // Sleeves: the armhole seam, then a cuff or a hem.
        val cTop = sp.cuffTop
        val cIn = sp.cuffIn
        if (cTop != null && cIn != null) {
            right += GLine(sp.armhole, LineKind.SEAM)
            if (g.kind != GarmentKind.HOODIE) right += GLine(sp.armhole.map { Pt(it.x - 0.2f, it.y) }, LineKind.STITCH)
            if (!s.shortSleeve && f.cuffs) {
                val (a, b) = across(sp, s.cuffH)
                right += GLine(listOf(a, b), LineKind.SEAM)
                val (a2, b2) = across(sp, s.cuffH - 0.2f)
                right += GLine(listOf(a2, b2), LineKind.STITCH)
                if (g.kind != GarmentKind.HOODIE) {
                    val m = Pt((a.x + cTop.x) / 2, (a.y + cTop.y) / 2)
                    val mi = Pt((b.x + cIn.x) / 2, (b.y + cIn.y) / 2)
                    if (!front) dots.both(GDot(m + (mi - m) * 0.3f, 0.25f, DotKind.BUTTON))
                }
            } else {
                val (a, b) = across(sp, 0.75f)
                right += GLine(listOf(a, b), LineKind.STITCH)
            }
        } else {
            // A vest's armhole is bound: a row of stitching round it.
            right += GLine(sp.armhole.map { Pt(it.x - 0.3f, it.y) }, LineKind.STITCH)
        }
        // The hem: a band (waistband or rib) or a turned hem.
        val bandTop = d.length - sp.band
        if (sp.band > 0f) {
            val x = sideX(sp, bandTop)
            right += GLine(listOf(Pt(0f, bandTop), Pt(x, bandTop)), LineKind.SEAM)
            right += GLine(listOf(Pt(0f, bandTop + 0.2f), Pt(x - 0.05f, bandTop + 0.2f)), LineKind.STITCH)
            right += GLine(listOf(Pt(0f, d.length - 0.25f), Pt(d.sweep / 2 - 0.1f, d.length - 0.25f)), LineKind.STITCH)
            if (g.kind != GarmentKind.HOODIE && front) dots.both(GDot(Pt(x - 1.2f, bandTop + sp.band / 2), 0.25f, DotKind.BUTTON))
        } else {
            right += GLine(sp.hem.map { Pt(it.x - if (it.x > 0.01f) 0.05f else 0f, it.y - 0.5f) }, LineKind.STITCH)
        }
        // Shoulder seam topstitch.
        if (!hooded(g)) right += GLine(listOf(Pt(sp.neckPt.x + 0.1f, 0.25f), Pt(sp.shoulderPt.x - 0.1f, sp.shoulderPt.y + 0.25f)), LineKind.STITCH)
        // The armhole x at a height, for yokes.
        fun armX(y: Float) = if (y <= sp.armhole.last().y) Garments.xAt(sp.armhole, y) else sideX(sp, y)
        if (front) drawFront(g, sp, right, dots, ::armX) else drawBack(g, sp, right, dots, ::armX)
        lines += both(right)
        // Centre front: buttons, a zip, or nothing (a pullover).
        if (front) {
            val top = if (hooded(g) || !collared(g)) sp.frontNeck else sp.frontNeck + 0.1f
            val bottom = d.length
            val buttoned = g.kind != GarmentKind.HOODIE && !(g.kind == GarmentKind.DETROIT && f.zip)
            if (buttoned) {
                val pw = s.placket
                lines += GLine(listOf(Pt(pw, top), Pt(pw, bottom)), LineKind.SEAM)
                lines += GLine(listOf(Pt(-pw, top + 0.3f), Pt(-pw, bottom)), LineKind.SEAM)
                lines += GLine(listOf(Pt(pw - 0.15f, top + 0.2f), Pt(pw - 0.15f, bottom - 0.3f)), LineKind.STITCH)
                val last = if (sp.band > 0f) d.length - sp.band / 2 else d.length - 3.5f
                val count = max(3, ((last - top - 0.6f) / 3.6f).toInt() + 1)
                for (i in 0 until count) dots += GDot(Pt(0f, top + 0.6f + (last - top - 0.6f) * i / (count - 1)), 0.27f, DotKind.BUTTON)
            } else if (f.zip) {
                lines += GLine(listOf(Pt(0f, top), Pt(0f, bottom)), LineKind.SEAM)
                lines += GLine(listOf(Pt(0.45f, top), Pt(0.45f, bottom - 0.2f)), LineKind.STITCH)
                lines += GLine(listOf(Pt(-0.45f, top), Pt(-0.45f, bottom - 0.2f)), LineKind.STITCH)
            }
        } else {
            if (hooded(g)) lines += GLine(listOf(Pt(0f, -12.4f), Pt(0f, 0.3f)), LineKind.SEAM)
        }
        // Landmarks across the body.
        listOf(Landmark.CHEST to d.chestLine, Landmark.WAIST to d.waistLine).filter { it.second < d.length - 0.5f }.forEach { (l, y) ->
            val x = sideX(sp, y) + 0.6f
            lines += GLine(listOf(Pt(-x, y), Pt(x, y)), LineKind.GUIDE, label = l.label)
        }
        val all = lines.flatMap { it.pts }
        val bounds = GBounds(all.minOf { it.x } - 1.5f, all.minOf { it.y } - 1f, all.maxOf { it.x } + 1.5f, all.maxOf { it.y } + 1f)
        return GarmentDrawing(lines, dots, bounds, d)
    }

    private fun drawFront(g: Garment, sp: Shape, right: MutableList<GLine>, dots: MutableList<GDot>, armX: (Float) -> Float) {
        val d = sp.d
        val f = g.features
        val s = spec(g.kind)
        val nw = d.neck / 2
        if (collared(g)) {
            val leaf = listOf(
                Pt(nw - 0.15f, -sp.stand + 0.1f), collarEdge(sp, s.spread), Pt(s.pointX, sp.frontNeck + s.pointY),
                Pt(0.25f, sp.frontNeck + 0.1f), Pt(nw * 0.5f, sp.frontNeck * 0.45f), Pt(nw - 0.45f, -sp.stand + 0.45f),
            )
            right += GLine(leaf, LineKind.SEAM, closed = true)
            right += GLine(Pieces.inset(leaf, 0.15f).slice(1..3), LineKind.STITCH)
            // The neck edge between the collar's ends, so the inside of the neck is a panel of its own.
            right += GLine(listOf(Pt(0f, sp.frontNeck + 0.1f), leaf[3]), LineKind.SEAM)
        }
        if (hooded(g)) {
            val face = Garments.smooth(listOf(Pt(0f, sp.frontNeck - 0.3f), Pt(nw - 0.2f, 0f), Pt(nw + 1.1f, -4f), Pt(nw + 0.8f, -7.5f), Pt(0f, -9.8f)), 8)
            right += GLine(face, LineKind.SEAM)
            // The neck seam: the hood and the body are panels of their own.
            right += GLine(Garments.quad(Pt(0f, sp.frontNeck + 0.4f), Pt(nw * 0.75f, sp.frontNeck + 0.4f), Pt(nw + 0.6f, 0.3f), 10), LineKind.SEAM)
            right += GLine(face.map { Pt(it.x + 0.35f, it.y) }.dropLast(3), LineKind.STITCH)
            if (f.drawcords) {
                right += GLine(listOf(Pt(1f, sp.frontNeck - 0.4f), Pt(1.25f, sp.frontNeck + 6f)), LineKind.SEAM)
                // Aglets at the ends, eyelets where the cord comes out.
                dots.both(GDot(Pt(1.25f, sp.frontNeck + 6.1f), 0.2f, DotKind.SNAP))
                dots.both(GDot(Pt(1f, sp.frontNeck - 0.1f), 0.18f, DotKind.RIVET))
            }
        }
        // Chest pockets: on the wearer's left (the right of the drawing), or both.
        if (g.kind != GarmentKind.HOODIE && f.chestPocket) {
            val w = if (g.kind == GarmentKind.CHORE_VEST) 4.75f else if (g.kind == GarmentKind.DETROIT) 5.5f else 5f
            val h = w * 1.12f
            val cx = nw + (d.chest / 2 - nw) * 0.42f + 0.4f
            val top = d.chestLine - 2.6f
            val pts = if (g.kind == GarmentKind.SHIRT_LONG || g.kind == GarmentKind.SHIRT_SHORT) {
                listOf(Pt(cx - w / 2, top), Pt(cx + w / 2, top), Pt(cx + w / 2, top + h - 0.7f), Pt(cx, top + h), Pt(cx - w / 2, top + h - 0.7f))
            } else rect(cx - w / 2, top, cx + w / 2, top + h)
            val pocket = ArrayList<GLine>()
            pocket += GLine(pts, LineKind.SEAM, closed = true)
            pocket += GLine(Pieces.inset(pts, 0.15f).let { it.drop(1) + it.first() }, LineKind.STITCH)
            if (g.kind == GarmentKind.DETROIT) pocket += GLine(listOf(Pt(cx - w / 2 + 1.3f, top), Pt(cx - w / 2 + 1.3f, top + h)), LineKind.STITCH)
            else pocket += GLine(listOf(Pt(cx - w / 2 + 0.1f, top + 0.6f), Pt(cx + w / 2 - 0.1f, top + 0.6f)), LineKind.STITCH)
            if (f.pocketFlap) {
                val flap = listOf(Pt(cx - w / 2 - 0.1f, top - 0.4f), Pt(cx + w / 2 + 0.1f, top - 0.4f), Pt(cx + w / 2 + 0.1f, top + 1.4f), Pt(cx, top + 2.1f), Pt(cx - w / 2 - 0.1f, top + 1.4f))
                pocket += GLine(flap, LineKind.SEAM, closed = true)
                pocket += GLine(Pieces.inset(flap, 0.15f).let { it.drop(1) + it.first() }, LineKind.STITCH)
                dots += GDot(Pt(cx, top + 1.5f), 0.25f, DotKind.BUTTON)
                if (f.twoChestPockets) dots += GDot(Pt(-cx, top + 1.5f), 0.25f, DotKind.BUTTON)
            }
            if (f.twoChestPockets) right += pocket else pocket.forEach { addOneSide(right, it) }
        }
        // Lower pockets.
        if (g.kind == GarmentKind.DETROIT && f.lowerPockets) {
            // Slash hand pockets: a welt leaning in towards the centre at the top.
            val y1 = d.length - sp.band - 1.2f
            val y0 = y1 - 6.5f
            val x1 = sideX(sp, y1) - 2.6f
            val x0 = x1 - 1.6f
            right += GLine(listOf(Pt(x0, y0), Pt(x0 + 0.7f, y0), Pt(x1 + 0.7f, y1), Pt(x1, y1)), LineKind.SEAM, closed = true)
            right += GLine(listOf(Pt(x0 + 0.35f, y0 + 0.15f), Pt(x1 + 0.35f, y1 - 0.15f)), LineKind.STITCH)
        }
        if (g.kind == GarmentKind.CHORE_VEST && f.lowerPockets) {
            val w = 6.25f
            val y1 = d.length - 1.5f
            val y0 = y1 - 6.75f
            val cx = (s.placket + sideX(sp, y0)) / 2
            val pts = rect(cx - w / 2, y0, cx + w / 2, y1)
            right += GLine(pts, LineKind.SEAM, closed = true)
            right += GLine(Pieces.inset(pts, 0.15f).let { it.drop(1) + it.first() }, LineKind.STITCH)
            right += GLine(listOf(Pt(cx - w / 2 + 0.1f, y0 + 0.7f), Pt(cx + w / 2 - 0.1f, y0 + 0.7f)), LineKind.STITCH)
        }
        if (g.kind == GarmentKind.HOODIE && f.kangaroo) {
            val y1 = d.length - sp.band
            val y0 = y1 - 7.5f
            val tw = d.chest * 0.22f
            val bw = min(d.chest * 0.32f, sideX(sp, y1) - 1f)
            // One half, mirrored: across the middle it's one piece, or two either side of a zip. Its bottom is the band seam.
            val pts = if (f.zip) listOf(Pt(0.5f, y1), Pt(0.5f, y0), Pt(tw, y0), Pt(bw, y1)) else listOf(Pt(0f, y0), Pt(tw, y0), Pt(bw, y1))
            right += GLine(pts, LineKind.SEAM)
            right += GLine(listOf(Pt(tw - 0.35f, y0 + 0.25f), Pt(bw - 0.35f, y1 - 0.2f)), LineKind.STITCH)
        }
        // Type one: a straight front yoke, and a pleat each side of the placket.
        if (g.kind == GarmentKind.TYPE_ONE) {
            val yy = yokeY(d)
            if (f.yoke) {
                right += GLine(listOf(Pt(s.placket, yy), Pt(armX(yy), yy)), LineKind.SEAM)
                right += GLine(listOf(Pt(s.placket, yy + 0.25f), Pt(armX(yy + 0.25f) - 0.05f, yy + 0.25f)), LineKind.STITCH)
            }
            if (f.pleats) {
                val x = s.placket + 1.6f
                val from = if (f.yoke) yy + 0.25f else 3f
                right += GLine(listOf(Pt(x, from), Pt(x, d.length - sp.band)), LineKind.SEAM)
                right += GLine(listOf(Pt(x - 0.3f, from + 0.5f), Pt(x, from + 0.5f)), LineKind.STITCH)
            }
        }
    }

    /** Adds [l] as it is, not mirrored (a single chest pocket): [both] mirrors everything else. */
    private fun addOneSide(right: MutableList<GLine>, l: GLine) {
        right += l.copy(label = ONE_SIDE)
    }

    private const val ONE_SIDE = "\u0000one-side"

    private fun drawBack(g: Garment, sp: Shape, right: MutableList<GLine>, dots: MutableList<GDot>, armX: (Float) -> Float) {
        val d = sp.d
        val f = g.features
        val s = spec(g.kind)
        val nw = d.neck / 2
        if (collared(g)) {
            val edge = Garments.smooth(listOf(Pt(0f, 1.3f), Pt(nw * 0.8f, 1.1f), collarEdge(sp, s.spread)), 6)
            right += GLine(edge, LineKind.SEAM)
            right += GLine(edge.map { Pt(it.x - 0.05f, it.y - 0.18f) }, LineKind.STITCH)
            right += GLine(listOf(Pt(0f, -sp.stand + 0.2f), Pt(nw - 0.3f, -sp.stand + 0.3f)), LineKind.STITCH)
        } else if (!hooded(g)) {
            right += GLine(Garments.quad(Pt(0f, 1.6f), Pt(nw + 0.3f, 1.6f), Pt(nw + 0.4f, 0.1f), 10), LineKind.STITCH)
        }
        if ((g.kind == GarmentKind.SHIRT_LONG || g.kind == GarmentKind.SHIRT_SHORT) && f.yoke) {
            val yy = 4.25f
            val yoke = listOf(Pt(0f, yy + 0.4f), Pt(armX(yy), yy))
            right += GLine(yoke, LineKind.SEAM)
            right += GLine(yoke.map { Pt(it.x - 0.05f, it.y + 0.22f) }, LineKind.STITCH)
            if (f.backPleat) right += GLine(listOf(Pt(0.8f, yy + 0.4f), Pt(0.8f, yy + 3f)), LineKind.SEAM)
        }
        if ((g.kind == GarmentKind.TYPE_ONE || g.kind == GarmentKind.CHORE_VEST) && f.cinch) {
            val mid = if (sp.band > 0f) d.length - sp.band / 2 else min(d.waistLine, d.length - 2f)
            val h = if (sp.band > 0f) sp.band - 0.6f else 1.4f
            right += GLine(rect(0.7f, mid - h / 2, 3.6f, mid + h / 2), LineKind.SEAM, closed = true)
            right += GLine(listOf(Pt(1f, mid - h / 2 + 0.15f), Pt(3.5f, mid - h / 2 + 0.15f)), LineKind.STITCH)
            dots += GDot(Pt(0f, mid), 0.3f, DotKind.SNAP)
        }
    }

    /** Lines a piece's points snap to: side, sleeve and armhole seams, the shoulder, the centre and the hem band. */
    fun seams(d: Dims): List<List<Pt>> {
        val sp = shape(d, Features())
        val r = ArrayList<List<Pt>>()
        r += listOf(sp.underarm, sp.side.last())
        r += sp.armhole
        r += listOf(sp.neckPt, sp.shoulderPt)
        if (sp.cuffTop != null && sp.cuffIn != null) {
            r += listOf(sp.shoulderPt, sp.cuffTop)
            r += listOf(sp.meet, sp.cuffIn)
        }
        if (sp.band > 0f) r += listOf(Pt(0f, d.length - sp.band), Pt(Garments.xAt(listOf(sp.underarm, sp.side.last()), d.length - sp.band), d.length - sp.band))
        val all = r + r.map { Garments.mirror(it) }
        return all + listOf(listOf(Pt(0f, sp.frontNeck), Pt(0f, d.length)))
    }

    /** The middle of the right sleeve at [frac] of the way down, and the sleeve's width there. */
    fun sleeveAt(d: Dims, frac: Float): Triple<Pt, Pt, Float>? {
        val sp = shape(d, Features())
        val c1 = sp.cuffTop ?: return null
        val c2 = sp.cuffIn ?: return null
        val top = sp.shoulderPt + (c1 - sp.shoulderPt) * frac
        val wTop = d.bicep
        val w = wTop + (d.cuff - wTop) * frac
        val nv = (c2 - c1) * (1f / (c2 - c1).length().coerceAtLeast(0.01f))
        return Triple(top + nv * (w / 2), sp.axis, w)
    }

    internal fun oneSided(l: GLine) = l.label == ONE_SIDE
}

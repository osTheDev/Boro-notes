package com.boro.notes.garment

import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import com.boro.notes.studio.PadStroke
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The Designs engine: a blueprint garment generated from your body measurements and a fit, drawn
 * flat in inches (x = 0 is the centre front, y = 0 the top of the waistband). The base is locked:
 * it only changes through typed sizes. Pieces (patches, panels, knees, sashiko) sit on top as
 * layers (see Pieces.kt). Plain Kotlin, tested in GarmentTest.
 */

@Serializable
enum class GarmentKind(val label: String, val top: Boolean = false, val short: String = label) {
    JEAN("Jeans"),
    CARPENTER("Carpenter"),
    DETROIT("Detroit jacket", top = true, short = "Detroit"),
    TYPE_ONE("Type one jacket", top = true, short = "Type one"),
    HOODIE("Hoodie", top = true),
    CHORE_VEST("Chore vest", top = true),
    SHIRT_LONG("Long sleeve shirt", top = true, short = "Shirt"),
    SHIRT_SHORT("Short sleeve shirt", top = true, short = "Short sleeve"),
    ;

    val fits: List<Fit> get() = if (this == JEAN) listOf(Fit.SLIM, Fit.STRAIGHT, Fit.WIDE) else listOf(Fit.BASIC)

    /** Has sleeves (a vest doesn't). */
    val sleeves: Boolean get() = top && this != CHORE_VEST
}

@Serializable
enum class Fit(val label: String) { SLIM("Slim"), STRAIGHT("Straight"), WIDE("Wide"), BASIC("Basic") }

@Serializable
enum class GarmentSide(val label: String) { FRONT("Front"), BACK("Back") }

@Serializable
enum class Units(val label: String, val perInch: Float, val step: Float) { IN("in", 1f, 0.25f), CM("cm", 2.54f, 0.5f) }

/** One body measurement a profile holds: [default] inches, and how to take it on yourself. */
data class BodyField(val key: String, val label: String, val default: Float, val tip: String, val group: String)

object Body {
    const val LOWER = "Lower body"
    const val LANDMARKS = "Landmarks (from your waist, down)"
    const val UPPER = "Upper body"

    val FIELDS = listOf(
        BodyField("waist", "Waist", 32f, "Round your waist where your jeans sit, tape snug but not tight.", LOWER),
        BodyField("highHip", "High hip", 36f, "Round the top of your hip bones, about 4 in below the waist.", LOWER),
        BodyField("seat", "Seat", 39f, "Round the fullest part of your seat, feet together.", LOWER),
        BodyField("thigh", "Thigh", 23f, "Round one thigh at its fullest, just below the crotch.", LOWER),
        BodyField("knee", "Knee", 15f, "Round one knee, standing straight.", LOWER),
        BodyField("calf", "Calf", 15f, "Round one calf at its fullest.", LOWER),
        BodyField("ankle", "Ankle", 9.5f, "Round the ankle bone.", LOWER),
        BodyField("frontRise", "Front rise", 10.5f, "On jeans that fit: crotch seam to the top of the front waistband.", LOWER),
        BodyField("backRise", "Back rise", 15f, "On jeans that fit: crotch seam to the top of the back waistband.", LOWER),
        BodyField("inseam", "Inseam", 32f, "Crotch to where you want the hem, down the inside leg.", LOWER),
        BodyField("outseam", "Outseam", 42f, "Waist to where you want the hem, down the outside leg.", LOWER),
        BodyField("toHip", "Waist to hip line", 4f, "Down the side from your waist to the top of your hip bone.", LANDMARKS),
        BodyField("toSeat", "Waist to seat line", 8f, "Down the side from your waist to the fullest part of your seat.", LANDMARKS),
        BodyField("toKnee", "Waist to knee", 22.5f, "Down the side from your waist to the middle of your knee cap.", LANDMARKS),
        BodyField("neck", "Neck", 15.5f, "Round the base of your neck.", UPPER),
        BodyField("chest", "Chest", 40f, "Round the fullest part of your chest, under the arms.", UPPER),
        BodyField("shoulder", "Shoulder width", 18f, "Across your back from one shoulder point to the other.", UPPER),
        BodyField("backLength", "Back length", 18f, "From the bone at the base of your neck down to your waist.", UPPER),
        BodyField("armLength", "Arm length", 25f, "Shoulder point, over a slightly bent elbow, to the wrist bone.", UPPER),
        BodyField("bicep", "Bicep", 13f, "Round the fullest part of your upper arm.", UPPER),
        BodyField("wrist", "Wrist", 7f, "Round the wrist bone.", UPPER),
    )

    fun get(body: Map<String, Float>, key: String): Float = body[key] ?: FIELDS.first { it.key == key }.default
}

/** A saved set of your measurements (inches), also kept as a reference card. */
@Serializable
data class Profile(
    val id: String,
    val name: String = "Me",
    val body: Map<String, Float> = emptyMap(),
    val notes: String = "",
    /** Epoch millis of the last time you measured. */
    val measuredAt: Long? = null,
    val units: Units = Units.IN,
)

object Profiles {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(list: List<Profile>): String = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Profile.serializer()), list)
    fun decode(s: String?): List<Profile> = if (s.isNullOrBlank()) emptyList() else runCatching {
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Profile.serializer()), s)
    }.getOrDefault(emptyList())
}

@Serializable
data class Features(
    val coinPocket: Boolean = true,
    val backPockets: Boolean = true,
    val yoke: Boolean = true,
    val beltLoops: Boolean = true,
    val rivets: Boolean = true,
    val hammerLoop: Boolean = false,
    val rulePocket: Boolean = false,
    // Tops (see Tops.kt). [yoke] is the shirt's back yoke and the type one's front yoke.
    val collar: Boolean = true,
    val chestPocket: Boolean = true,
    val twoChestPockets: Boolean = false,
    val pocketFlap: Boolean = false,
    val lowerPockets: Boolean = true,
    val cuffs: Boolean = true,
    val waistband: Boolean = true,
    val zip: Boolean = false,
    val hood: Boolean = true,
    val kangaroo: Boolean = true,
    val drawcords: Boolean = true,
    val pleats: Boolean = true,
    val cinch: Boolean = false,
    val backPleat: Boolean = true,
)

/** One on/off feature of a garment kind, for the Features menu. */
class FeatureToggle(val key: String, val label: String, val group: String, val get: (Features) -> Boolean, val set: (Features, Boolean) -> Features)

/** A fill on the base: the panel around ([x], [y]) is filled with [fabric] (an index into FABRICS). */
@Serializable
data class FillSeed(
    val x: Float,
    val y: Float,
    val fabric: Int,
    /** Your own colour (ARGB) instead of the fabric's. */
    val colour: Long? = null,
    val weave: com.boro.notes.studio.Weave? = null,
    /** A fabric from the mill (pattern + colours + texture), over the rest. */
    val swatch: com.boro.notes.studio.Swatch? = null,
) {
    val cloth get() = com.boro.notes.studio.cloth(fabric, colour, weave, swatch)
}

/** What sits on one side of the garment: base fills, base marks and the pieces, bottom layer first. */
@Serializable
data class SideArt(
    val fills: List<FillSeed> = emptyList(),
    val pieces: List<Piece> = emptyList(),
    /** Points and stitch/dot lines on the base (not on any piece). */
    val marks: List<Mark> = emptyList(),
)

@Serializable
data class Garment(
    val kind: GarmentKind = GarmentKind.JEAN,
    val fit: Fit = Fit.STRAIGHT,
    /** The measurements this garment was generated from (a copy of the profile's). */
    val body: Map<String, Float> = emptyMap(),
    val profileId: String? = null,
    /** Your typed changes to the generated sizes: flat inches added per [Dims] key. */
    val tweaks: Map<String, Float> = emptyMap(),
    val features: Features = Features(),
    /** The garment's own fabric (an index into FABRICS), or null for a plain line drawing. */
    val fabric: Int? = null,
    /** Your own colour (ARGB) for the garment's fabric, and its texture. */
    val colour: Long? = null,
    val weave: com.boro.notes.studio.Weave? = null,
    /** A fabric from the mill for the whole garment. */
    val swatch: com.boro.notes.studio.Swatch? = null,
    val front: SideArt = SideArt(),
    val back: SideArt = SideArt(),
    val units: Units = Units.IN,
) {
    /** The garment's own cloth, or null for a line drawing. */
    val cloth get() = if (fabric == null && colour == null && swatch == null) null else com.boro.notes.studio.cloth(fabric ?: 0, colour, weave, swatch)

    fun art(side: GarmentSide) = if (side == GarmentSide.FRONT) front else back
    fun withArt(side: GarmentSide, art: SideArt) = if (side == GarmentSide.FRONT) copy(front = art) else copy(back = art)
}

/** The garment's flat sizes in inches (widths are half the round measurement, like a photo of it laid flat). */
data class Dims(
    val waist: Float = 0f,
    val hip: Float = 0f,
    val rise: Float = 0f,
    val inseam: Float = 0f,
    val thigh: Float = 0f,
    val knee: Float = 0f,
    val hem: Float = 0f,
    val pocketWidth: Float = 0f,
    val pocketDepth: Float = 0f,
    val backPocket: Float = 0f,
    val pocketCurve: Float = 0f,
    /** Body landmarks, down from the top of the waistband. */
    val hipLine: Float = 0f,
    val seatLine: Float = 0f,
    val kneeLine: Float = 0f,
    val kind: GarmentKind = GarmentKind.JEAN,
    // Tops, laid flat (y = 0 is the top of the shoulder by the neck, x = 0 the centre front).
    /** Pit to pit. */
    val chest: Float = 0f,
    /** Top of the shoulder to the hem. */
    val length: Float = 0f,
    /** Shoulder point to shoulder point. */
    val shoulder: Float = 0f,
    /** Shoulder point to the end of the cuff. */
    val sleeve: Float = 0f,
    val bicep: Float = 0f,
    val cuff: Float = 0f,
    /** Across the hem. */
    val sweep: Float = 0f,
    /** Across the neck opening. */
    val neck: Float = 0f,
    /** Landmarks of a top, down from the shoulder: the underarm (chest) line and the waist. */
    val chestLine: Float = 0f,
    val waistLine: Float = 0f,
) {
    fun get(key: String): Float = when (key) {
        "waist" -> waist; "hip" -> hip; "rise" -> rise; "inseam" -> inseam; "thigh" -> thigh; "knee" -> knee; "hem" -> hem
        "pocketWidth" -> pocketWidth; "pocketDepth" -> pocketDepth; "backPocket" -> backPocket
        "chest" -> chest; "length" -> length; "shoulder" -> shoulder; "sleeve" -> sleeve; "bicep" -> bicep; "cuff" -> cuff
        "sweep" -> sweep; "neck" -> neck
        else -> 0f
    }
}

/** A size you can type or step: [key] in [Dims]. */
data class SizeField(val key: String, val label: String)

/** How a preset line is drawn. GUIDE is a body landmark (knee, hip, seat). */
enum class LineKind { OUTLINE, SEAM, STITCH, GUIDE }

data class GLine(val pts: List<Pt>, val kind: LineKind, val closed: Boolean = false, val label: String? = null)

@Serializable
enum class DotKind(val label: String) { RIVET("Rivet"), BUTTON("Button"), SNAP("Snap") }

data class GDot(val at: Pt, val r: Float, val kind: DotKind)

data class GBounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width get() = maxX - minX
    val height get() = maxY - minY
}

data class GarmentDrawing(val lines: List<GLine>, val dots: List<GDot>, val bounds: GBounds, val dims: Dims)

/** A body landmark a piece can be placed from. */
enum class Landmark(val label: String) { WAIST("Waist"), HIP("Hip"), SEAT("Seat"), KNEE("Knee"), HEM("Hem"), SHOULDER("Shoulder"), CHEST("Chest") }

object Garments {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Doc(val garment: Garment)

    /** A garment design's JSON starts with an object; older free-drawn designs are a shape list. */
    fun isGarment(s: String): Boolean = s.trimStart().startsWith("{")

    fun decode(s: String): Garment? = runCatching { json.decodeFromString<Doc>(s).garment }.getOrNull()

    fun encode(g: Garment): String = json.encodeToString(Doc.serializer(), Doc(g))

    fun name(kind: GarmentKind, fit: Fit) = if (kind.fits.size > 1) "${fit.label} ${kind.label.lowercase()}" else kind.label

    /** A new garment generated from [profile] (or standard sizes). */
    fun create(kind: GarmentKind, fit: Fit, profile: Profile?, fabric: Int? = null): Garment = Garment(
        fabric = fabric,
        // A hoodie is sweatshirt knit.
        weave = if (kind == GarmentKind.HOODIE) com.boro.notes.studio.Weave.KNIT else null,
        kind = kind,
        fit = if (fit in kind.fits) fit else kind.fits.first(),
        body = profile?.body ?: emptyMap(),
        profileId = profile?.id,
        features = when {
            kind == GarmentKind.CARPENTER -> Features(coinPocket = false, hammerLoop = true, rulePocket = true)
            kind.top -> Tops.features(kind)
            else -> Features()
        },
        units = profile?.units ?: Units.IN,
    )

    /** The sizes you can type for this kind of garment. */
    fun sizes(kind: GarmentKind): List<SizeField> = if (kind.top) Tops.sizes(kind) else SIZES

    /** The landmarks pieces can be placed from, top to bottom. */
    fun landmarks(kind: GarmentKind): List<Landmark> =
        if (kind.top) listOf(Landmark.SHOULDER, Landmark.CHEST, Landmark.WAIST, Landmark.HEM)
        else listOf(Landmark.WAIST, Landmark.HIP, Landmark.SEAT, Landmark.KNEE, Landmark.HEM)

    /** The landmark a new piece is measured from. */
    fun mainLandmark(kind: GarmentKind): Landmark = if (kind.top) Landmark.CHEST else Landmark.KNEE

    /** The landmark lines shown in Sizes, with how far down they sit. */
    fun landmarkLines(d: Dims): List<Pair<String, Float>> =
        if (d.kind.top) listOf("Chest line" to d.chestLine, "Waist line" to d.waistLine)
        else listOf("Hip line" to d.hipLine, "Seat line" to d.seatLine, "Knee line" to d.kneeLine)

    /** The Features menu for this kind, grouped. */
    fun featureToggles(kind: GarmentKind): List<FeatureToggle> = if (kind.top) Tops.toggles(kind) else listOf(
        FeatureToggle("coin", "Coin pocket", "Front", { it.coinPocket }, { f, v -> f.copy(coinPocket = v) }),
        FeatureToggle("rivets", "Rivets", "Front", { it.rivets }, { f, v -> f.copy(rivets = v) }),
        FeatureToggle("loops", "Belt loops", "Front", { it.beltLoops }, { f, v -> f.copy(beltLoops = v) }),
        FeatureToggle("yoke", "Yoke", "Back", { it.yoke }, { f, v -> f.copy(yoke = v) }),
        FeatureToggle("back-pockets", "Back pockets", "Back", { it.backPockets }, { f, v -> f.copy(backPockets = v) }),
        FeatureToggle("hammer", "Hammer loop", "Workwear", { it.hammerLoop }, { f, v -> f.copy(hammerLoop = v) }),
        FeatureToggle("rule", "Rule pocket", "Workwear", { it.rulePocket }, { f, v -> f.copy(rulePocket = v) }),
    )

    val SIZES = listOf(
        SizeField("waist", "Waist"),
        SizeField("hip", "Seat"),
        SizeField("rise", "Front rise"),
        SizeField("inseam", "Inseam"),
        SizeField("thigh", "Thigh"),
        SizeField("knee", "Knee"),
        SizeField("hem", "Leg opening"),
        SizeField("pocketWidth", "Front pocket opening"),
        SizeField("pocketDepth", "Front pocket depth"),
        SizeField("backPocket", "Back pocket width"),
    )

    private data class Ease(val waist: Float, val seat: Float, val thigh: Float, val knee: Float, val ankle: Float, val rise: Float)

    private fun ease(g: Garment) = when (g.fit) {
        Fit.SLIM -> Ease(0.5f, 1.5f, 2f, 2.5f, 3.5f, 0f)
        Fit.STRAIGHT -> Ease(0.5f, 2.5f, 3f, 4.5f, 6f, 0f)
        Fit.WIDE -> Ease(0.75f, 4f, 5f, 8.5f, 11f, 0.25f)
        Fit.BASIC -> Ease(1f, 4f, 5.5f, 7.5f, 10f, 0.5f)
    }

    /** The sizes generated from the body and fit, before your tweaks. */
    fun generated(g: Garment): Dims {
        if (g.kind.top) return Tops.generated(g)
        fun b(k: String) = Body.get(g.body, k)
        val e = ease(g)
        val waist = (b("waist") + e.waist) / 2
        val hip = max(waist + 0.5f, (b("seat") + e.seat) / 2)
        val rise = b("frontRise") + e.rise
        val thigh = (b("thigh") + e.thigh) / 2
        val knee = min(thigh, (b("knee") + e.knee) / 2)
        val hem = (b("ankle") + e.ankle) / 2
        return Dims(
            waist = waist, hip = hip, rise = rise, inseam = b("inseam"), thigh = thigh, knee = knee, hem = hem,
            pocketWidth = waist * 0.34f, pocketDepth = rise * 0.36f,
            backPocket = hip * if (g.kind == GarmentKind.CARPENTER) 0.33f else 0.31f,
            pocketCurve = if (g.kind == GarmentKind.CARPENTER) 0.35f else 0.5f,
            hipLine = b("toHip"), seatLine = b("toSeat"), kneeLine = b("toKnee"), kind = g.kind,
        )
    }

    /** The sizes the garment is drawn at: generated, plus your tweaks, kept sensible. */
    fun dims(g: Garment): Dims {
        if (g.kind.top) return Tops.dims(g)
        val d = generated(g)
        fun t(k: String) = g.tweaks[k] ?: 0f
        val waist = (d.waist + t("waist")).coerceIn(8f, 40f)
        val hip = (d.hip + t("hip")).coerceIn(waist, 50f)
        val rise = (d.rise + t("rise")).coerceIn(6f, 18f)
        val inseam = (d.inseam + t("inseam")).coerceIn(4f, 40f)
        val thigh = (d.thigh + t("thigh")).coerceIn(4f, hip)
        val knee = (d.knee + t("knee")).coerceIn(3f, 24f)
        val hem = (d.hem + t("hem")).coerceIn(3f, 30f)
        return d.copy(
            waist = waist, hip = hip, rise = rise, inseam = inseam, thigh = thigh, knee = knee, hem = hem,
            pocketWidth = (d.pocketWidth + t("pocketWidth")).coerceIn(2f, waist / 2 - 0.5f),
            pocketDepth = (d.pocketDepth + t("pocketDepth")).coerceIn(1.5f, rise - BAND - 1f),
            backPocket = (d.backPocket + t("backPocket")).coerceIn(3f, hip / 2 - 0.5f),
            hipLine = d.hipLine.coerceIn(1f, rise - 0.5f),
            seatLine = d.seatLine.coerceIn(2f, rise + 2f),
            // Short inseams (say while typing "3" on the way to "32") must not crash.
            kneeLine = d.kneeLine.coerceIn(rise + 1f, rise + max(1.5f, inseam - 1f)),
        )
    }

    /** Sets size [key] to [inches] (flat), stored as a tweak on the generated size. */
    fun setSize(g: Garment, key: String, inches: Float): Garment {
        val delta = inches - generated(g).get(key)
        val tweaks = if (kotlin.math.abs(delta) < 0.01f) g.tweaks - key else g.tweaks + (key to delta)
        return g.copy(tweaks = tweaks)
    }

    fun resetSizes(g: Garment): Garment = g.copy(tweaks = emptyMap())

    /** Regenerates from a profile's (new) measurements; your tweaks and pieces stay. */
    fun applyProfile(g: Garment, p: Profile): Garment = g.copy(body = p.body, profileId = p.id)

    /** Rounds to the units' step (¼ in or ½ cm), in inches. */
    fun snapToStep(inches: Float, units: Units): Float {
        val v = inches * units.perInch
        return (v / units.step).roundToInt() * units.step / units.perInch
    }

    // ---- Geometry ----

    const val BAND = 1.5f
    private fun kneeY(d: Dims) = d.kneeLine
    fun hemY(d: Dims) = d.rise + d.inseam
    fun landmarkY(d: Dims, l: Landmark): Float = when (l) {
        Landmark.WAIST -> if (d.kind.top) d.waistLine else 0f
        Landmark.HIP -> d.hipLine
        Landmark.SEAT -> d.seatLine
        Landmark.KNEE -> d.kneeLine
        Landmark.HEM -> if (d.kind.top) d.length else hemY(d)
        Landmark.SHOULDER -> 0f
        Landmark.CHEST -> d.chestLine
    }

    /**
     * The leg as seen from the front, laid flat: at the crotch both legs together are only as wide
     * as the seat (a flat thigh measurement includes the back panel, which you can't see), then each
     * leg hangs straight down from there, widening only if the knee or hem is wider than it.
     */
    private data class LegShape(val outThigh: Float, val inThigh: Float, val outKnee: Float, val inKnee: Float, val outHem: Float, val inHem: Float)

    private fun legShape(d: Dims): LegShape {
        val outThigh = d.hip / 2f
        val inThigh = max(0.2f, outThigh - d.thigh)
        val c = (outThigh + inThigh) / 2f
        val hemC = max(c, d.hem / 2f + 0.25f)
        val outHem = hemC + d.hem / 2f
        val inHem = hemC - d.hem / 2f
        // The knee never bows the leg out (or in) past a straight line from thigh to hem.
        val t = ((kneeY(d) - d.rise - 1f) / (hemY(d) - d.rise - 1f)).coerceIn(0f, 1f)
        val kneeC = max(c, d.knee / 2f + 0.25f)
        val outKnee = min(kneeC + d.knee / 2f, outThigh + (outHem - outThigh) * t)
        val inKnee = max(kneeC - d.knee / 2f, inThigh + (inHem - inThigh) * t)
        return LegShape(outThigh, inThigh, outKnee, inKnee, outHem, inHem)
    }

    /** The right-hand outseam's guide points, top to bottom. */
    private fun outBase(d: Dims): List<Pt> {
        val l = legShape(d)
        val hipY = min(d.seatLine, d.rise - 0.5f)
        return listOf(
            Pt(d.waist / 2f, 0f),
            Pt(d.hip / 2f, hipY),
            Pt(l.outThigh, d.rise + 1f),
            Pt(l.outKnee, kneeY(d)),
            Pt(l.outHem, hemY(d)),
        )
    }

    private fun inBase(d: Dims): List<Pt> {
        val l = legShape(d)
        return listOf(
            Pt(0f, d.rise),
            Pt(l.inThigh, d.rise + 1f),
            Pt(l.inKnee, kneeY(d)),
            Pt(l.inHem, hemY(d)),
        )
    }

    /** x of a polyline at height [y] (linear between points). */
    fun xAt(pts: List<Pt>, y: Float): Float {
        if (y <= pts.first().y) return pts.first().x
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            if (y <= b.y) return if (b.y == a.y) b.x else a.x + (b.x - a.x) * (y - a.y) / (b.y - a.y)
        }
        return pts.last().x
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

    fun mirror(pts: List<Pt>) = pts.map { Pt(-it.x, it.y) }

    /** The right leg's outseam and inseam as drawn, top to bottom. */
    /**
     * The right outseam as drawn: a hip curve from the waist that arrives at the seat running
     * straight down (no shoulder or kink), then a smooth leg.
     */
    fun outseam(d: Dims): List<Pt> {
        val b = outBase(d)
        val w = b[0]
        val h = b[1]
        val c1 = Pt(w.x + (h.x - w.x) * 0.45f, h.y * 0.25f)
        val c2 = Pt(h.x, h.y * 0.55f)
        val hipCurve = (0..14).map { k ->
            val t = k / 14f
            val u = 1 - t
            Pt(
                u * u * u * w.x + 3 * u * u * t * c1.x + 3 * u * t * t * c2.x + t * t * t * h.x,
                u * u * u * w.y + 3 * u * u * t * c1.y + 3 * u * t * t * c2.y + t * t * t * h.y,
            )
        }
        return hipCurve + smooth(b.drop(1)).drop(1)
    }
    fun inseamLine(d: Dims) = smooth(inBase(d))

    /** Every seam a piece's point can snap to or square up against. */
    fun seams(d: Dims): List<List<Pt>> = if (d.kind.top) Tops.seams(d) else legSeams(d)

    /** The leg seams a piece can snap to or follow: right out, right in, left out, left in. */
    fun legSeams(d: Dims): List<List<Pt>> {
        val o = outseam(d)
        val i = inseamLine(d)
        return listOf(o, i, mirror(o), mirror(i))
    }

    fun quad(a: Pt, c: Pt, b: Pt, n: Int = 14): List<Pt> = (0..n).map { k ->
        val t = k.toFloat() / n
        val u = 1 - t
        Pt(u * u * a.x + 2 * u * t * c.x + t * t * b.x, u * u * a.y + 2 * u * t * c.y + t * t * b.y)
    }

    private fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = listOf(Pt(x0, y0), Pt(x1, y0), Pt(x1, y1), Pt(x0, y1))

    /** Front pocket opening on the right: from the waistband to the side seam. */
    private fun pocketPoints(d: Dims, out: List<Pt>): Triple<Pt, Pt, Pt> {
        val sideTop = xAt(out, BAND)
        val a = Pt(sideTop - d.pocketWidth, BAND)
        val by = BAND + d.pocketDepth
        val b = Pt(xAt(out, by), by)
        val corner = Pt(sideTop, BAND)
        val mid = Pt((a.x + b.x) / 2, (a.y + b.y) / 2)
        val ctrl = Pt(mid.x + (mid.x - corner.x) * d.pocketCurve, mid.y + (mid.y - corner.y) * d.pocketCurve)
        return Triple(a, ctrl, b)
    }

    /** The locked base: silhouette, seams, topstitching, hardware and body landmark guides. */
    fun draw(g: Garment, side: GarmentSide): GarmentDrawing {
        if (g.kind.top) return Tops.draw(g, side)
        val d = dims(g)
        val lines = ArrayList<GLine>()
        val dots = ArrayList<GDot>()
        val outR = outseam(d)
        val inR = inseamLine(d)
        val outL = mirror(outR)
        val inL = mirror(inR)
        lines += GLine(outR + inR.reversed() + inL + outL.reversed(), LineKind.OUTLINE, closed = true)
        val bandR = xAt(outR, BAND)
        val bandL = -bandR
        lines += GLine(listOf(Pt(bandL, BAND), Pt(bandR, BAND)), LineKind.SEAM)
        lines += GLine(listOf(Pt(bandL + 0.1f, BAND - 0.2f), Pt(bandR - 0.1f, BAND - 0.2f)), LineKind.STITCH)
        lines += GLine(listOf(Pt(-d.waist / 2 + 0.1f, 0.2f), Pt(d.waist / 2 - 0.1f, 0.2f)), LineKind.STITCH)
        val hy = hemY(d) - 0.75f
        lines += GLine(listOf(Pt(xAt(inR, hy), hy), Pt(xAt(outR, hy), hy)), LineKind.STITCH)
        lines += GLine(listOf(Pt(xAt(outL, hy), hy), Pt(xAt(inL, hy), hy)), LineKind.STITCH)
        lines += GLine(listOf(Pt(0f, BAND), Pt(0f, d.rise)), LineKind.SEAM)
        if (g.features.beltLoops) {
            val xs = if (side == GarmentSide.FRONT) listOf(bandR - 0.6f, 2.6f, -2.6f, bandL + 0.6f) else listOf(bandR - 0.4f, d.waist / 4f, 0f, -d.waist / 4f, bandL + 0.4f)
            xs.forEach { x -> lines += GLine(rect(x - 0.25f, -0.15f, x + 0.25f, BAND + 0.25f), LineKind.SEAM, closed = true) }
        }
        if (side == GarmentSide.FRONT) {
            lines += GLine(smooth(listOf(Pt(1.6f, BAND), Pt(1.6f, d.rise - 3.2f), Pt(1.15f, d.rise - 2f), Pt(0f, d.rise - 1.4f))), LineKind.STITCH)
            dots += GDot(Pt(0f, BAND / 2), 0.35f, DotKind.BUTTON)
            val (a, c, b) = pocketPoints(d, outR)
            val pocketR = quad(a, c, b)
            val pocketL = mirror(pocketR)
            lines += GLine(pocketR, LineKind.SEAM)
            lines += GLine(pocketL, LineKind.SEAM)
            if (g.features.rivets) {
                listOf(a, b, pocketL.first(), pocketL.last()).forEach { dots += GDot(Pt(it.x + if (it.x > 0) -0.25f else 0.25f, it.y + 0.25f), 0.17f, DotKind.RIVET) }
            }
            if (g.features.coinPocket) {
                val x0 = bandL + 0.7f
                val coin = rect(x0, BAND + 0.2f, x0 + 2.8f, BAND + 3.3f)
                lines += GLine(listOf(coin[0], coin[3], coin[2], coin[1]), LineKind.SEAM)
                if (g.features.rivets) {
                    dots += GDot(Pt(x0 + 0.2f, BAND + 0.45f), 0.14f, DotKind.RIVET)
                    dots += GDot(Pt(x0 + 2.6f, BAND + 0.45f), 0.14f, DotKind.RIVET)
                }
            }
            if (g.features.rulePocket) {
                val y0 = d.rise + 1.2f
                val y1 = y0 + 7.5f
                val x0 = xAt(outR, y0) - 2.8f
                lines += GLine(listOf(Pt(xAt(outR, y0), y0), Pt(x0, y0), Pt(x0 + 0.2f, y1), Pt(xAt(outR, y1), y1)), LineKind.SEAM)
            }
            if (g.features.hammerLoop) {
                val y0 = d.rise - 0.5f
                val y1 = d.rise + 3.5f
                val x = xAt(outL, y0)
                lines += GLine(listOf(Pt(x, y0), Pt(x + 1.1f, y0), Pt(xAt(outL, y1) + 1.1f, y1), Pt(xAt(outL, y1), y1)), LineKind.SEAM)
            }
        } else {
            if (g.features.yoke) {
                lines += GLine(listOf(Pt(xAt(outL, 3f), 3f), Pt(0f, 4.5f), Pt(xAt(outR, 3f), 3f)), LineKind.SEAM)
                lines += GLine(listOf(Pt(xAt(outL, 3.3f) + 0.1f, 3.3f), Pt(0f, 4.8f), Pt(xAt(outR, 3.3f) - 0.1f, 3.3f)), LineKind.STITCH)
            }
            if (g.features.backPockets) {
                val top = if (g.features.yoke) 5.4f else 4f
                listOf(1f, -1f).forEach { s ->
                    val cx = s * bandR * 0.5f
                    val w = d.backPocket
                    val h = w * 1.1f
                    val pts = if (g.kind == GarmentKind.CARPENTER) {
                        listOf(Pt(cx - w / 2, top), Pt(cx + w / 2, top), Pt(cx + w / 2, top + h - 0.8f), Pt(cx + w / 2 - 0.8f, top + h), Pt(cx - w / 2 + 0.8f, top + h), Pt(cx - w / 2, top + h - 0.8f))
                    } else {
                        listOf(Pt(cx - w / 2, top), Pt(cx + w / 2, top), Pt(cx + w / 2, top + h * 0.82f), Pt(cx, top + h), Pt(cx - w / 2, top + h * 0.82f))
                    }
                    lines += GLine(pts, LineKind.SEAM, closed = true)
                    lines += GLine(listOf(Pt(cx - w / 2 + 0.15f, top + 0.6f), Pt(cx + w / 2 - 0.15f, top + 0.6f)), LineKind.STITCH)
                }
            }
        }
        // Body landmarks, across both legs.
        listOf(Landmark.HIP to d.hipLine, Landmark.SEAT to d.seatLine, Landmark.KNEE to d.kneeLine).forEach { (l, y) ->
            lines += GLine(listOf(Pt(xAt(outL, y) - 0.6f, y), Pt(xAt(outR, y) + 0.6f, y)), LineKind.GUIDE, label = l.label)
        }
        val all = lines.flatMap { it.pts }
        val bounds = GBounds(all.minOf { it.x } - 1.5f, all.minOf { it.y } - 1f, all.maxOf { it.x } + 1.5f, all.maxOf { it.y } + 1f)
        return GarmentDrawing(lines, dots, bounds, d)
    }

    // ---- Base fills ----

    /** The lines that bound base panels: seams and outline, plus the outlines of visible pieces. */
    private fun walls(d: GarmentDrawing, art: SideArt): List<List<Pt>> =
        d.lines.filter { it.kind == LineKind.OUTLINE || it.kind == LineKind.SEAM }.map { if (it.closed) it.pts + it.pts.first() else it.pts } +
            art.pieces.filter { !it.hidden }.flatMap { p -> Pieces.outlines(p).map { it + it.first() } }

    /** The base panel (or the section of it) around [at], or null if it's open. */
    fun panel(g: Garment, side: GarmentSide, at: Pt): List<Pt>? {
        val d = draw(g, side)
        val walls = walls(d, g.art(side))
        val whole = flood(d, walls, at) ?: return null
        val lines = Sections.lines(d, g.art(side))
        if (lines.isEmpty()) return whole
        // Section lines cut the panel exactly, so the colours meet right on the line.
        val part = Sections.cut(whole, lines).firstOrNull { Pad.contains(it, at) } ?: return whole
        // A line that ends on something inside the panel (a pocket) only divides it together with that.
        val inner = lines.filter { l -> l.zipWithNext().any { (a, b) -> (1..3).any { k -> inside(part, a + (b - a) * (k / 4f)) } } }
        if (inner.isEmpty()) return part
        val again = flood(d, walls + inner, at) ?: return part
        return Sections.cut(again, lines).firstOrNull { Pad.contains(it, at) } ?: again
    }

    /** Well inside [poly], not on its edge. */
    private fun inside(poly: List<Pt>, p: Pt) =
        Pad.contains(poly, p) && poly.indices.all { Marks.nearestOnSegment(p, poly[it], poly[(it + 1) % poly.size]).dist(p) > 0.3f }

    private fun flood(d: GarmentDrawing, walls: List<List<Pt>>, at: Pt): List<Pt>? {
        val ox = d.bounds.minX
        val oy = d.bounds.minY
        val strokes = walls.filter { it.size >= 2 }.map { pts -> PadStroke(0xFF000000, 0.001f, pts.flatMap { listOf(it.x - ox, it.y - oy) }, smooth = false) }
        val poly = Pad.floodFill(strokes, Pt(at.x - ox, at.y - oy), d.bounds.width, d.bounds.height, gap = 0.12f) ?: return null
        return poly.map { Pt(it.x + ox, it.y + oy) }
    }

    /** The fill of the panel at [at], or -1: a pocket on a filled panel is a panel of its own. */
    private fun fillAt(g: Garment, side: GarmentSide, at: Pt): Int {
        val mine = panel(g, side, at)
        return g.art(side).fills.indexOfLast { s ->
            (mine == null || Pad.contains(mine, Pt(s.x, s.y))) && panel(g, side, Pt(s.x, s.y))?.let { Pad.contains(it, at) } == true
        }
    }

    /** The filled base panels, big ones first so a pocket's colour lies on its panel's. */
    fun filled(g: Garment, side: GarmentSide): List<Pair<List<Pt>, com.boro.notes.studio.Fabric>> =
        g.art(side).fills.mapNotNull { s -> s.cloth?.let { c -> panel(g, side, Pt(s.x, s.y))?.let { it to c } } }
            .sortedByDescending { Sections.area(it.first) }

    /** [at], or the nearest spot inside a panel when it's right on a line; null off the garment. */
    fun spot(g: Garment, side: GarmentSide, at: Pt): Pt? {
        if (panel(g, side, at) != null) return at
        for (r in listOf(0.25f, 0.45f)) for (k in 0 until 8) {
            val a = k * kotlin.math.PI.toFloat() / 4
            val p = Pt(at.x + r * kotlin.math.cos(a), at.y + r * kotlin.math.sin(a))
            if (panel(g, side, p) != null) return p
        }
        return null
    }

    /** Fills the panel across the centre from [at] too, unless it's the same one or there's none. */
    fun fillMirrored(g: Garment, side: GarmentSide, at: Pt, fabric: Int, colour: Long? = null, weave: com.boro.notes.studio.Weave? = null, swatch: com.boro.notes.studio.Swatch? = null): Garment {
        val here = spot(g, side, at) ?: return g
        val there = spot(g, side, Pt(-here.x, here.y)) ?: return g
        if (panel(g, side, here)?.let { Pad.contains(it, there) } == true) return g
        return fill(g, side, there, fabric, colour, weave, swatch)
    }

    /** Fills the base panel at [at] with [fabric], or changes a filled one's fabric. */
    fun fill(g: Garment, side: GarmentSide, tap: Pt, fabric: Int, colour: Long? = null, weave: com.boro.notes.studio.Weave? = null, swatch: com.boro.notes.studio.Swatch? = null): Garment {
        val art = g.art(side)
        val at = spot(g, side, tap) ?: return g
        val existing = fillAt(g, side, at)
        if (existing >= 0) return g.withArt(side, art.copy(fills = art.fills.mapIndexed { i, s -> if (i == existing) s.copy(fabric = fabric, colour = colour, weave = weave, swatch = swatch) else s }))
        return g.withArt(side, art.copy(fills = art.fills + FillSeed(at.x, at.y, fabric, colour, weave, swatch)))
    }

    /** Takes away the base fill under [at]. */
    fun unfill(g: Garment, side: GarmentSide, tap: Pt): Garment {
        val at = spot(g, side, tap) ?: return g
        val art = g.art(side)
        val i = fillAt(g, side, at)
        return if (i < 0) g else g.withArt(side, art.copy(fills = art.fills.filterIndexed { j, _ -> j != i }))
    }

    // ---- Measurements ----

    data class Measure(val label: String, val inches: Float)

    fun measures(g: Garment): List<Measure> {
        val d = dims(g)
        val from = if (g.kind.top) "shoulder" else "waist"
        return sizes(g.kind).map { Measure(it.label, d.get(it.key)) } + landmarkLines(d).map { (l, v) -> Measure("$l (from $from)", v) }
    }

    /** "16.0 in" or "40.6 cm". */
    fun format(inches: Float, units: Units): String = "%.1f %s".format(inches * units.perInch, units.label)

    /** "16" or "16¼" style number in the units (no unit label). */
    fun number(inches: Float, units: Units): String {
        val v = inches * units.perInch
        return if (units == Units.IN) {
            val q = (v * 4).roundToInt()
            val whole = q / 4
            val frac = when (kotlin.math.abs(q % 4)) { 1 -> "¼"; 2 -> "½"; 3 -> "¾"; else -> "" }
            if (whole == 0 && frac.isNotEmpty()) (if (q < 0) "-" else "") + frac else "$whole$frac"
        } else {
            "%.1f".format(v)
        }
    }
}

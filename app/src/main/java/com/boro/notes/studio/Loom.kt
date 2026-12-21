package com.boro.notes.studio

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.random.Random

/**
 * The fabric mill: procedurally generated cloth. A [Swatch] is a base (a weave or a knit), a
 * [Motif] (stripes, houndstooth, plaid...) laid out from its [Swatch.seed], and a palette from a
 * colour [Harmony]. [Loom.tile] turns it into one repeat of coloured cells (threads or stitches),
 * which the app tiles over a fill. Plain Kotlin, tested in StudioTest.
 */

/** Woven or knitted: which textures belong to which. */
enum class Base(val label: String) {
    WOVEN("Woven"),
    KNIT("Knit"),
}

val Weave.base: Base get() = if (this == Weave.KNIT || this == Weave.RIB || this == Weave.WAFFLE) Base.KNIT else Base.WOVEN

/** Textures the mill picks from for each base. */
fun Base.weaves(): List<Weave> = when (this) {
    Base.WOVEN -> listOf(Weave.TWILL, Weave.PLAIN, Weave.CANVAS, Weave.RIPSTOP, Weave.CORDUROY, Weave.SMOOTH)
    Base.KNIT -> listOf(Weave.KNIT, Weave.RIB, Weave.WAFFLE)
}

/** The pattern: each knows how many colours it uses. */
@Serializable
enum class Motif(val label: String, val colours: IntRange) {
    STRIPES("Stripes", 2..5),
    PINSTRIPE("Pinstripe", 2..3),
    GINGHAM("Gingham", 2..2),
    PLAID("Plaid", 3..5),
    WINDOWPANE("Windowpane", 2..3),
    HOUNDSTOOTH("Houndstooth", 2..2),
    HERRINGBONE("Herringbone", 2..2),
    CHEVRON("Chevron", 2..4),
    DOTS("Polka dots", 2..3),
    ARGYLE("Argyle", 3..4),
}

/** How the colours are chosen around the colour wheel. */
@Serializable
enum class Harmony(val label: String) {
    COMPLEMENTARY("Complementary"),
    SPLIT("Split complementary"),
    TRIADIC("Triadic"),
    ANALOGOUS("Analogous"),
    TONAL("Tonal"),
}

/** Sashiko stitched over a milled fabric. */
@Serializable
enum class Stitch(val label: String) {
    NONE("None"),
    JUJI("Crosses"),
    HITOMEZASHI("Hitomezashi"),
    ASANOHA("Hemp leaf"),
    KIKKO("Tortoiseshell"),
    SHIPPO("Seven treasures"),
    RUNNING("Running rows"),
}

/** Thread colours for sashiko: the classic ecru and white on indigo, and a few more. */
val SASHIKO_THREADS: List<Pair<String, Long>> = listOf(
    "Ecru" to 0xFFEDE4CF, "White" to 0xFFF8F6F0, "Indigo" to 0xFF26324F, "Red" to 0xFFB3362E,
    "Ochre" to 0xFFC8962E, "Charcoal" to 0xFF2A2826,
)

/** How many boro patches sit on the cloth. */
@Serializable
enum class Patching(val label: String, val count: Int) {
    NONE("None", 0),
    FEW("A few", 2),
    LOTS("Lots", 4),
    BORO("Boro", 7),
}

/** A boro patch in a patch repeat: position and size as fractions of the repeat, and its colour. */
data class Patch(val x: Float, val y: Float, val w: Float, val h: Float, val colour: Long)

/** One repeat of sashiko: [w] x [h] in stitch-grid units, the stitched lines as polylines (x, y pairs). */
class StitchTile(val w: Float, val h: Float, val lines: List<FloatArray>)

/** One generated fabric. [colours] are opaque ARGB, ground first; the motif uses the first few. */
@Serializable
data class Swatch(
    val weave: Weave = Weave.TWILL,
    val motif: Motif = Motif.STRIPES,
    val harmony: Harmony = Harmony.COMPLEMENTARY,
    val colours: List<Long> = listOf(0xFF2B3A55, 0xFFC9A66B),
    /** Lays out the motif (stripe widths, sett, spacing), so the same seed gives the same cloth. */
    val seed: Int = 0,
    /** Pattern size: 1 is normal; bigger cells, bigger repeat. */
    val scale: Float = 1f,
    val name: String = "",
    /** Set once it's in your swatch book. */
    val id: String = "",
    /** Sashiko stitched on top, its thread (null = ecru on dark cloth, indigo on pale) and grid size (1 = normal). */
    val sashiko: Stitch = Stitch.NONE,
    val thread: Long? = null,
    val stitchSize: Float = 1f,
    /** Boro patches on top. */
    val patches: Patching = Patching.NONE,
) {
    /** The sashiko thread, picked to stand out if you haven't chosen one. */
    val threadColour: Long get() = thread ?: if (Loom.lightness(ground) < 0.5f) SASHIKO_THREADS[0].second else SASHIKO_THREADS[2].second
    val ground: Long get() = colours.firstOrNull() ?: 0xFF888888
    val base: Base get() = weave.base
}

/** One repeat of the motif: [w] x [h] cells, each an ARGB colour (row by row). */
class Tile(val w: Int, val h: Int, val px: IntArray) {
    operator fun get(x: Int, y: Int): Int = px[Math.floorMod(y, h) * w + Math.floorMod(x, w)]
}

/** What a shuffle may change. */
data class Locks(val base: Boolean = false, val motif: Boolean = false, val colours: Boolean = false)

object Loom {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encode(list: List<Swatch>): String = json.encodeToString(list)
    fun decode(text: String?): List<Swatch> = text?.let { runCatching { json.decodeFromString<List<Swatch>>(it) }.getOrNull() } ?: emptyList()

    /** How many of the swatch's colours its motif uses (2..5), fixed by its seed. */
    fun used(s: Swatch): Int {
        val r = s.motif.colours
        val n = if (r.first == r.last) r.first else r.first + Math.floorMod(s.seed * 31 + 7, r.last - r.first + 1)
        return n.coerceAtMost(s.colours.size.coerceAtLeast(1))
    }

    /**
     * A new swatch. [base] limits the textures (null = woven or knit), [harmony] the colours (null
     * = any); [locks] keep parts of [from].
     */
    fun roll(random: Random, from: Swatch? = null, locks: Locks = Locks(), base: Base? = null, harmony: Harmony? = null, extras: Boolean = false): Swatch {
        val keepBase = locks.base && from != null
        val weave = if (keepBase) from!!.weave else {
            val pool = (base?.weaves() ?: (Base.WOVEN.weaves() + Base.KNIT.weaves())).let { p -> if (from != null && p.size > 1) p - from.weave else p }
            pool[random.nextInt(pool.size)]
        }
        val keepMotif = locks.motif && from != null
        val motif = if (keepMotif) from!!.motif else {
            val pool = Motif.entries.let { if (from != null) it - from.motif else it }
            pool[random.nextInt(pool.size)]
        }
        val seed = if (keepMotif) from!!.seed else random.nextInt(1, Int.MAX_VALUE)
        val keepColours = locks.colours && from != null
        val h = if (keepColours) from!!.harmony else harmony ?: Harmony.entries[random.nextInt(Harmony.entries.size)]
        val colours = if (keepColours) from!!.colours else palette(h, random)
        // Sashiko and patches stay as you set them, unless the shuffle may surprise you with them.
        val sashiko = if (extras) (if (random.nextFloat() < 0.55f) Stitch.entries[1 + random.nextInt(Stitch.entries.size - 1)] else Stitch.NONE) else from?.sashiko ?: Stitch.NONE
        val patches = if (extras) (if (random.nextFloat() < 0.5f) Patching.entries[1 + random.nextInt(Patching.entries.size - 1)] else Patching.NONE) else from?.patches ?: Patching.NONE
        val s = Swatch(
            weave, motif, h, colours, seed, from?.scale ?: 1f,
            sashiko = sashiko, thread = if (extras) null else from?.thread, stitchSize = from?.stitchSize ?: 1f, patches = patches,
        )
        return s.copy(name = if (keepColours && keepMotif && keepBase) from!!.name else name(s, random))
    }

    /** Five colours from [harmony]: a ground (a deep or pale one) then accents that stand off it. */
    fun palette(harmony: Harmony, random: Random): List<Long> {
        val h0 = random.nextFloat() * 360f
        val hues = when (harmony) {
            Harmony.COMPLEMENTARY -> listOf(h0, h0 + 180f, h0, h0 + 180f, h0 + 165f)
            Harmony.SPLIT -> listOf(h0, h0 + 150f, h0 + 210f, h0, h0 + 150f)
            Harmony.TRIADIC -> listOf(h0, h0 + 120f, h0 + 240f, h0, h0 + 120f)
            Harmony.ANALOGOUS -> listOf(h0, h0 + 30f, h0 - 30f, h0 + 55f, h0 + 15f)
            Harmony.TONAL -> listOf(h0, h0, h0 + 8f, h0 - 8f, h0)
        }
        // Often a cloth sits on a natural ground: ecru, indigo, charcoal, oat.
        val darkGround = random.nextBoolean()
        val natural = random.nextFloat() < 0.35f
        val ground = if (natural) {
            val n = NATURALS[random.nextInt(NATURALS.size)]
            hsl(n.first, n.second, n.third)
        } else hsl(hues[0], 0.18f + random.nextFloat() * 0.3f, if (darkGround) 0.16f + random.nextFloat() * 0.12f else 0.78f + random.nextFloat() * 0.1f)
        val gl = lightness(ground)
        val out = mutableListOf(ground)
        for (i in 1 until 5) {
            // Accents swing between a mid and a strong lightness, always well off the ground.
            val tonal = harmony == Harmony.TONAL
            var l = if (i % 2 == 1) 0.42f + random.nextFloat() * 0.18f else if (gl < 0.5f) 0.68f + random.nextFloat() * 0.16f else 0.22f + random.nextFloat() * 0.14f
            if (tonal) l = if (gl < 0.5f) 0.36f + i * 0.13f else 0.7f - i * 0.13f
            if (abs(l - gl) < 0.28f) l = if (gl < 0.5f) gl + 0.32f else gl - 0.32f
            // Pale and deep accents stay soft (no neon); mid ones can be bright.
            val sat = if (tonal) 0.25f + random.nextFloat() * 0.25f
            else (0.38f + random.nextFloat() * 0.4f) * (if (abs(l - 0.5f) > 0.15f) 0.6f else 1f)
            out += hsl(hues[i], sat, l.coerceIn(0.08f, 0.92f))
        }
        return out
    }

    private val NATURALS = listOf(
        Triple(42f, 0.32f, 0.86f), // ecru
        Triple(225f, 0.45f, 0.18f), // indigo
        Triple(30f, 0.06f, 0.17f), // charcoal
        Triple(36f, 0.22f, 0.72f), // oat
        Triple(28f, 0.35f, 0.3f), // brown duck
    )

    /** Lightness (0..1) of an ARGB colour. */
    fun lightness(argb: Long): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (maxOf(r, g, b) + minOf(r, g, b)) / 2f
    }

    /** Hue in degrees of an ARGB colour. */
    fun hue(argb: Long): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val d = max - minOf(r, g, b)
        if (d < 1e-4f) return 0f
        val h = when (max) {
            r -> ((g - b) / d).mod(6f)
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        }
        return h * 60f
    }

    private fun saturation(argb: Long): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b)
        val l = (max + min) / 2f
        return if (max == min) 0f else (max - min) / (1f - abs(2f * l - 1f))
    }

    /** A plain word for a colour, as a cloth merchant might say it. */
    fun colourWord(argb: Long): String {
        val l = lightness(argb)
        val s = saturation(argb)
        if (s < 0.14f) return when { l < 0.22f -> "Charcoal"; l < 0.45f -> "Slate"; l < 0.75f -> "Stone"; else -> "Ecru" }
        val h = hue(argb)
        val dark = l < 0.32f
        val pale = l > 0.72f
        return when {
            h < 15f || h >= 345f -> if (dark) "Oxblood" else if (pale) "Rose" else "Brick"
            h < 40f -> if (dark) "Walnut" else if (pale) "Peach" else "Rust"
            h < 55f -> if (dark) "Tobacco" else if (pale) "Oat" else "Ochre"
            h < 70f -> if (dark) "Olive" else if (pale) "Butter" else "Mustard"
            h < 100f -> if (dark) "Olive" else if (pale) "Pistachio" else "Moss"
            h < 160f -> if (dark) "Pine" else if (pale) "Sage" else "Fern"
            h < 195f -> if (dark) "Spruce" else if (pale) "Seafoam" else "Teal"
            h < 215f -> if (dark) "Storm" else if (pale) "Sky" else "Chambray"
            h < 250f -> if (dark) "Indigo" else if (pale) "Cornflower" else "Cobalt"
            h < 290f -> if (dark) "Aubergine" else if (pale) "Lilac" else "Violet"
            else -> if (dark) "Plum" else if (pale) "Blush" else "Berry"
        }
    }

    private val PLACES = listOf(
        "Harbour", "Dockside", "Mill", "Foundry", "Orchard", "Rail yard", "Workshop", "Tidal", "Prairie",
        "Night shift", "Sunday", "Market", "Lantern", "Hillside", "Ferry", "Allotment", "Boatyard", "Quarry",
    )

    /** A fun name like "Dockside Rust Houndstooth" (a knit says so). */
    fun name(s: Swatch, random: Random = Random(s.seed)): String {
        val accent = s.colours.getOrNull(1) ?: s.ground
        val word = colourWord(accent).let { a -> colourWord(s.ground).let { g -> if (g == a) a else "$a & $g" } }
        val knit = if (s.base == Base.KNIT) " knit" else ""
        return "${PLACES[random.nextInt(PLACES.size)]} $word ${s.motif.label.lowercase()}$knit"
    }

    /**
     * The boro patches in one patch repeat (a square that tiles): offcuts in the swatch's other
     * colours, or a shade off its ground, laid so they overlap like real mending.
     */
    fun patches(s: Swatch): List<Patch> {
        val n = s.patches.count
        if (n == 0) return emptyList()
        val r = Random(s.seed * 17 + 3)
        return (0 until n).map { i ->
            val w = 0.18f + r.nextFloat() * (if (s.patches == Patching.BORO) 0.32f else 0.22f)
            val h = 0.16f + r.nextFloat() * (if (s.patches == Patching.BORO) 0.3f else 0.2f)
            // Mostly offcuts of the same cloth (a shade off), now and then one of its other colours, toned down.
            val base = if (r.nextFloat() < 0.35f && s.colours.size > 2) {
                Loom.blend(s.colours[2 + r.nextInt(s.colours.size - 2)].toInt(), s.ground.toInt()).toLong() and 0xFFFFFFFFL
            } else s.ground
            Patch(r.nextFloat(), r.nextFloat(), w, h, shade(base, (r.nextFloat() - 0.5f) * 0.16f + if (i % 2 == 0) 0.05f else -0.05f))
        }
    }

    /** [argb] made lighter (+) or darker (-) by [d] in lightness. */
    fun shade(argb: Long, d: Float): Long = hsl(hue(argb), saturation(argb), (lightness(argb) + d).coerceIn(0.05f, 0.95f))

    /** One repeat of [kind] sashiko, in stitch-grid units (one unit = one grid square). */
    fun stitches(kind: Stitch, seed: Int = 0): StitchTile? {
        val sq3 = kotlin.math.sqrt(3f)
        fun l(vararg v: Float) = v
        return when (kind) {
            Stitch.NONE -> null
            // A cross at every grid point (jujizashi).
            Stitch.JUJI -> StitchTile(1f, 1f, listOf(l(-0.25f, 0f, 0.25f, 0f), l(0f, -0.25f, 0f, 0.25f)))
            Stitch.HITOMEZASHI -> {
                // Each row and column starts on or off its first stitch: the seed picks which, and the pattern grows from it.
                val n = 8
                val r = Random(seed)
                val rows = BooleanArray(n) { r.nextBoolean() }
                val cols = BooleanArray(n) { r.nextBoolean() }
                val out = ArrayList<FloatArray>()
                for (j in 0 until n) for (k in 0 until n / 2) {
                    val x = (2 * k + if (rows[j]) 1 else 0) * 0.5f
                    out += l(x, j * 0.5f, x + 0.5f, j * 0.5f)
                }
                for (i in 0 until n) for (k in 0 until n / 2) {
                    val y = (2 * k + if (cols[i]) 1 else 0) * 0.5f
                    out += l(i * 0.5f, y, i * 0.5f, y + 0.5f)
                }
                StitchTile(n * 0.5f, n * 0.5f, out)
            }
            Stitch.ASANOHA -> {
                // A triangle grid with each triangle's middle joined to its corners: the hemp leaf star.
                val a = 1.2f
                val h = a * sq3 / 2f
                val out = ArrayList<FloatArray>()
                out += l(0f, 0f, a, 0f); out += l(0f, h, a, h)
                out += l(0f, 0f, a / 2f, h); out += l(a, 0f, a / 2f, h); out += l(a / 2f, h, a, 2 * h); out += l(a / 2f, h, 0f, 2 * h)
                out += l(-a / 2f, h, 0f, 0f)
                fun star(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float) {
                    val cx = (x0 + x1 + x2) / 3f; val cy = (y0 + y1 + y2) / 3f
                    out += l(x0, y0, cx, cy); out += l(x1, y1, cx, cy); out += l(x2, y2, cx, cy)
                }
                star(0f, 0f, a, 0f, a / 2f, h)
                star(a / 2f, h, a, 0f, 1.5f * a, h)
                star(0f, 0f, a / 2f, h, -a / 2f, h)
                star(-a / 2f, h, a / 2f, h, 0f, 2 * h)
                star(a / 2f, h, 1.5f * a, h, a, 2 * h)
                star(0f, 2 * h, a / 2f, h, a, 2 * h)
                StitchTile(a, 2 * h, out)
            }
            Stitch.KIKKO -> {
                // Honeycomb: flat-topped hexagons.
                val s0 = 0.6f
                val hh = s0 * sq3 / 2f
                val out = ArrayList<FloatArray>()
                fun hex(cx: Float, cy: Float) {
                    val pts = (0..6).flatMap { k ->
                        val ang = Math.toRadians(60.0 * k)
                        listOf(cx + s0 * kotlin.math.cos(ang).toFloat(), cy + s0 * kotlin.math.sin(ang).toFloat())
                    }
                    out += pts.toFloatArray()
                }
                hex(0f, 0f); hex(1.5f * s0, hh)
                StitchTile(3f * s0, 2f * hh, out)
            }
            Stitch.SHIPPO -> {
                // Overlapping circles on a square grid.
                val rad = 1f / kotlin.math.sqrt(2f)
                val circle = (0..40).flatMap { k ->
                    val ang = 2.0 * Math.PI * k / 40
                    listOf(rad * kotlin.math.cos(ang).toFloat(), rad * kotlin.math.sin(ang).toFloat())
                }.toFloatArray()
                StitchTile(1f, 1f, listOf(circle))
            }
            Stitch.RUNNING -> StitchTile(1f, 1.4f, listOf(l(0f, 0f, 1f, 0f), l(0.5f, 0.7f, 1.5f, 0.7f)))
        }
    }

    /** One repeat of the swatch's motif, cell by cell (a cell is a thread crossing, or a stitch). */
    fun tile(s: Swatch): Tile {
        val r = Random(s.seed)
        val n = used(s)
        val c = IntArray(5) { s.colours.getOrElse(it % s.colours.size.coerceAtLeast(1)) { 0xFF888888 }.toInt() }
        val ground = c[0]
        val accents = (1 until n).map { c[it] }.ifEmpty { listOf(c[1]) }
        val woven = s.base == Base.WOVEN
        val k = s.scale.coerceIn(0.5f, 3f)
        fun sz(v: Int) = (v * k).toInt().coerceAtLeast(1)
        return when (s.motif) {
            Motif.STRIPES -> {
                // A run of bands, with the ground between some of them. Knits stripe across.
                val across = !woven || r.nextBoolean()
                val bands = ArrayList<Int>()
                (0 until 2 + r.nextInt(3)).forEach { i ->
                    val col = if (i % 2 == 0) ground else accents[r.nextInt(accents.size)]
                    repeat(sz(1 + r.nextInt(if (i % 2 == 0) 8 else 5))) { bands += col }
                }
                if (bands.toSet().size < 2) repeat(sz(2)) { bands += accents[0] }
                stripes(bands.toIntArray(), across)
            }
            Motif.PINSTRIPE -> {
                val pitch = sz(7 + r.nextInt(8))
                val line = IntArray(pitch) { ground }
                line[0] = accents[0]
                if (accents.size > 1 && pitch > 6) line[pitch / 2] = accents[1]
                stripes(line, across = false)
            }
            Motif.GINGHAM -> {
                val b = sz(3 + r.nextInt(6))
                val set = IntArray(b * 2) { if (it < b) 1 else 0 }
                check(set, set, ground, accents[0])
            }
            Motif.PLAID -> {
                // A sett: coloured stripes, mirrored, the same in warp and weft.
                val half = ArrayList<Int>()
                (0 until 3 + r.nextInt(3)).forEach { i ->
                    val col = if (i == 0) ground else c[1 + r.nextInt((n - 1).coerceAtLeast(1))]
                    repeat(sz(if (i == 0) 4 + r.nextInt(8) else 1 + r.nextInt(6))) { half += col }
                }
                val sett = (half + half.reversed()).toIntArray()
                weave(sett, sett, woven)
            }
            Motif.WINDOWPANE -> {
                val p = sz(12 + r.nextInt(8))
                val px = IntArray(p * p) { ground }
                for (i in 0 until p) {
                    px[i] = accents[0]; px[i * p] = accents[0]
                    if (accents.size > 1) { px[(p / 2) * p + i] = blend(ground, accents[1]); px[i * p + p / 2] = blend(ground, accents[1]) }
                }
                Tile(p, p, px)
            }
            Motif.HOUNDSTOOTH -> {
                // Four dark, four light in warp and weft, woven 2/2 twill: the broken check appears.
                val b = sz(4)
                val set = IntArray(b * 2) { if (it < b) accents[0] else ground }
                interlace(set, set) { x, y -> Math.floorMod(x + y, 4) < 2 }
            }
            Motif.HERRINGBONE -> {
                // A twill that turns back every few threads, dark warp over a light weft.
                val col = 4 * (1 + r.nextInt(2))
                val w = col * 2
                val warp = IntArray(w) { accents[0] }
                val weft = IntArray(4) { ground }
                interlace(warp, weft) { x, y -> if (x < col) Math.floorMod(x + y, 4) < 2 else Math.floorMod(x - y, 4) < 2 }.scaled(sz(1))
            }
            Motif.CHEVRON -> {
                val p = sz(5 + r.nextInt(6))
                val band = sz(2 + r.nextInt(3))
                val cols = (listOf(ground) + accents).take(n.coerceAtLeast(2))
                val w = p * 2
                val h = band * cols.size
                val px = IntArray(w * h) { i ->
                    val x = i % w; val y = i / w
                    val v = y + abs(x - p)
                    cols[Math.floorMod(v / band, cols.size)]
                }
                Tile(w, h, px)
            }
            Motif.DOTS -> {
                val sp = sz(8 + r.nextInt(6))
                val rad = (sp * (0.18f + r.nextFloat() * 0.12f)).coerceAtLeast(1f)
                val px = IntArray(sp * sp) { ground }
                val centres = listOf(0f to 0f, sp.toFloat() to 0f, 0f to sp.toFloat(), sp.toFloat() to sp.toFloat(), sp / 2f to sp / 2f)
                for (y in 0 until sp) for (x in 0 until sp) {
                    centres.forEachIndexed { ci, (cx, cy) ->
                        val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                        if (dx * dx + dy * dy <= rad * rad) px[y * sp + x] = if (ci == 4 && accents.size > 1) accents[1] else accents[0]
                    }
                }
                Tile(sp, sp, px)
            }
            Motif.ARGYLE -> {
                val a = sz(6 + r.nextInt(5))
                val w = a * 2
                val h = a * 3
                val line = accents.getOrElse(2) { accents.last() }
                val px = IntArray(w * h) { i ->
                    val x = i % w; val y = i / w
                    // Tall diamonds: one in the middle, the corners make the other colour.
                    val inside = abs(x + 0.5f - a) / a + abs(y + 0.5f - h / 2f) / (h / 2f) <= 1f
                    // Thin overcheck lines crossing through the diamonds' corners and middles.
                    val cx = x + 0.5f; val cy = y + 0.5f
                    val len = kotlin.math.sqrt((w * w + h * h).toFloat())
                    val onLine = (abs(cx * h - cy * w) / len < 0.55f || abs((w - cx) * h - cy * w) / len < 0.55f) && Math.floorMod(x + y, 3) != 0
                    when { onLine -> line; inside -> accents[0]; else -> if (accents.size > 1) accents[1].let { if (it == line) ground else it } else ground }
                }
                Tile(w, h, px)
            }
        }
    }

    private fun stripes(bands: IntArray, across: Boolean): Tile =
        if (across) Tile(1, bands.size, bands.copyOf()) else Tile(bands.size, 1, bands.copyOf())

    /** Gingham-style: where both sets are on, the colour; where one is, half; where neither, ground. */
    private fun check(warp: IntArray, weft: IntArray, ground: Int, colour: Int): Tile {
        val half = blend(ground, colour)
        val px = IntArray(warp.size * weft.size) { i ->
            val x = i % warp.size; val y = i / warp.size
            when (warp[x] + weft[y]) { 2 -> colour; 1 -> half; else -> ground }
        }
        return Tile(warp.size, weft.size, px)
    }

    /** Woven: warp and weft colours through a 2/2 twill. Knitted (printed): the two mixed. */
    private fun weave(warp: IntArray, weft: IntArray, woven: Boolean): Tile =
        if (woven) interlace(warp, weft) { x, y -> Math.floorMod(x + y, 4) < 2 }
        else Tile(warp.size, weft.size, IntArray(warp.size * weft.size) { i -> blend(warp[i % warp.size], weft[i / warp.size]) })

    /** Where [up] the warp thread shows, else the weft. The repeat covers the 4-thread twill. */
    private fun interlace(warp: IntArray, weft: IntArray, up: (Int, Int) -> Boolean): Tile {
        val w = lcm(warp.size, 4)
        val h = lcm(weft.size, 4)
        val px = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            if (up(x, y)) warp[x % warp.size] else weft[y % weft.size]
        }
        return Tile(w, h, px)
    }

    private fun Tile.scaled(k: Int): Tile {
        if (k <= 1) return this
        return Tile(w * k, h * k, IntArray(w * k * h * k) { i -> this[(i % (w * k)) / k, (i / (w * k)) / k] })
    }

    private fun lcm(a: Int, b: Int): Int { var x = a; var y = b; while (y != 0) { val t = x % y; x = y; y = t }; return a / x * b }

    /** Half way between two ARGB colours. */
    fun blend(a: Int, b: Int): Int {
        fun ch(v: Int, s: Int) = (v shr s) and 0xFF
        val r = (ch(a, 16) + ch(b, 16)) / 2
        val g = (ch(a, 8) + ch(b, 8)) / 2
        val bl = (ch(a, 0) + ch(b, 0)) / 2
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
}

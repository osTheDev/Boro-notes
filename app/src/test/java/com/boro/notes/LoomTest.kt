package com.boro.notes

import com.boro.notes.garment.FillSeed
import com.boro.notes.garment.Fit
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.Garments
import com.boro.notes.studio.Base
import com.boro.notes.studio.Harmony
import com.boro.notes.studio.Locks
import com.boro.notes.studio.Loom
import com.boro.notes.studio.Motif
import com.boro.notes.studio.base
import com.boro.notes.studio.weaves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The fabric mill (plain Kotlin). */
class LoomTest {
    @Test
    fun everyMotifMakesATileWithTwoOrMoreColours() {
        val r = Random(1)
        for (m in Motif.entries) for (b in Base.entries) repeat(5) {
            val s = Loom.roll(r, base = b).copy(motif = m)
            val t = Loom.tile(s)
            assertTrue("$m tile", t.w in 1..400 && t.h in 1..400)
            assertEquals(t.w * t.h, t.px.size)
            assertTrue("$m shows its pattern", t.px.toSet().size >= 2)
        }
    }

    @Test
    fun theSameSwatchWeavesTheSameCloth() {
        val s = Loom.roll(Random(7))
        assertTrue(Loom.tile(s).px.contentEquals(Loom.tile(s.copy()).px))
    }

    @Test
    fun houndstoothIsTwoColoursInAnEightThreadRepeat() {
        val s = Loom.roll(Random(3)).copy(motif = Motif.HOUNDSTOOTH, weave = com.boro.notes.studio.Weave.TWILL, scale = 1f)
        val t = Loom.tile(s)
        assertEquals(8, t.w)
        assertEquals(8, t.h)
        assertEquals(setOf(s.colours[0].toInt(), s.colours[1].toInt()), t.px.toSet())
    }

    @Test
    fun locksKeepWhatTheySay() {
        val r = Random(11)
        val a = Loom.roll(r)
        val keepColours = Loom.roll(r, a, Locks(colours = true))
        assertEquals(a.colours, keepColours.colours)
        val keepMotif = Loom.roll(r, a, Locks(motif = true))
        assertEquals(a.motif, keepMotif.motif)
        assertEquals(a.seed, keepMotif.seed)
        val keepBase = Loom.roll(r, a, Locks(base = true))
        assertEquals(a.weave, keepBase.weave)
        // Unlocked, a shuffle always moves on to another pattern.
        assertNotEquals(a.motif, Loom.roll(r, a).motif)
    }

    @Test
    fun knitOnlyRollsKnits() {
        val r = Random(2)
        repeat(30) { assertEquals(Base.KNIT, Loom.roll(r, base = Base.KNIT).weave.base) }
        assertTrue(Base.KNIT.weaves().all { it.base == Base.KNIT })
    }

    @Test
    fun accentsStandOffTheGround() {
        val r = Random(5)
        for (h in Harmony.entries) repeat(20) {
            val p = Loom.palette(h, r)
            assertEquals(5, p.size)
            val g = Loom.lightness(p[0])
            p.drop(1).forEach { assertTrue("$h contrast", kotlin.math.abs(Loom.lightness(it) - g) > 0.2f) }
        }
    }

    @Test
    fun complementaryAccentSitsAcrossTheWheel() {
        val r = Random(9)
        repeat(20) {
            val p = Loom.palette(Harmony.COMPLEMENTARY, r)
            // The first accent is opposite the base hue (the ground may be a natural, so test the two accents).
            val d = kotlin.math.abs(Loom.hue(p[1]) - Loom.hue(p[2])).let { if (it > 180f) 360f - it else it }
            assertTrue("hues $d apart", d > 140f)
        }
    }

    @Test
    fun swatchesRoundTripAndRideOnFills() {
        val s = Loom.roll(Random(4)).copy(id = "s1")
        assertEquals(listOf(s), Loom.decode(Loom.encode(listOf(s))))
        assertTrue(Loom.decode("not json").isEmpty())
        assertTrue(s.name.isNotBlank())
        // A swatch on a garment, a base fill and a piece survives the design JSON.
        val g = Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, null).copy(swatch = s)
        val back = Garments.decode(Garments.encode(g))
        assertEquals(s, back!!.swatch)
        assertEquals(s, back.cloth!!.swatch)
        assertEquals(s.ground or 0xFF000000, FillSeed(0f, 0f, 0, swatch = s).cloth!!.base)
        // Old designs (no swatch) still read.
        assertNotNull(Garments.decode(Garments.encode(g.copy(swatch = null))))
    }

    @Test
    fun everySashikoHasStitchesInsideItsRepeat() {
        for (k in com.boro.notes.studio.Stitch.entries) {
            val t = Loom.stitches(k, 5)
            if (k == com.boro.notes.studio.Stitch.NONE) { assertTrue(t == null); continue }
            assertNotNull(t)
            assertTrue("$k", t!!.w > 0f && t.h > 0f && t.lines.isNotEmpty())
            t.lines.forEach { assertTrue("$k polyline", it.size >= 4 && it.size % 2 == 0) }
        }
        // Hitomezashi follows its seed.
        val a = Loom.stitches(com.boro.notes.studio.Stitch.HITOMEZASHI, 1)!!.lines.map { it.toList() }
        assertEquals(a, Loom.stitches(com.boro.notes.studio.Stitch.HITOMEZASHI, 1)!!.lines.map { it.toList() })
    }

    @Test
    fun patchesCountAndSitInTheRepeat() {
        val s = Loom.roll(Random(8))
        assertTrue(Loom.patches(s).isEmpty())
        for (p in com.boro.notes.studio.Patching.entries) {
            val list = Loom.patches(s.copy(patches = p))
            assertEquals(p.count, list.size)
            list.forEach { assertTrue(it.x in 0f..1f && it.y in 0f..1f && it.w > 0f && it.h > 0f) }
        }
    }

    @Test
    fun sashikoAndPatchesStayThroughShufflesUnlessSurprised() {
        val r = Random(12)
        val a = Loom.roll(r).copy(sashiko = com.boro.notes.studio.Stitch.ASANOHA, patches = com.boro.notes.studio.Patching.FEW, thread = 0xFFB3362E)
        val b = Loom.roll(r, a)
        assertEquals(a.sashiko, b.sashiko)
        assertEquals(a.patches, b.patches)
        assertEquals(a.thread, b.thread)
        // Surprise: over a few shuffles some come stitched and some plain.
        val rolls = (0 until 40).map { Loom.roll(r, a, extras = true) }
        assertTrue(rolls.any { it.sashiko == com.boro.notes.studio.Stitch.NONE } && rolls.any { it.sashiko != com.boro.notes.studio.Stitch.NONE })
        assertTrue(rolls.any { it.patches != com.boro.notes.studio.Patching.NONE })
        // Thread stands out on dark and pale cloth.
        val dark = a.copy(colours = listOf(0xFF1B2238, 0xFF888888), thread = null)
        val pale = a.copy(colours = listOf(0xFFEDE4CF, 0xFF888888), thread = null)
        assertTrue(Loom.lightness(dark.threadColour) > 0.6f)
        assertTrue(Loom.lightness(pale.threadColour) < 0.4f)
        // And it all survives the JSON.
        assertEquals(listOf(a), Loom.decode(Loom.encode(listOf(a))))
    }
}

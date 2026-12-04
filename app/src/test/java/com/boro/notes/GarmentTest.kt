package com.boro.notes

import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.LineKind
import com.boro.notes.garment.UserLine
import com.boro.notes.garment.Units
import com.boro.notes.sketch.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GarmentTest {
    private val jean = Garments.preset(GarmentKind.JEAN)

    private fun outlineOf(g: com.boro.notes.garment.Garment, side: GarmentSide = GarmentSide.FRONT) =
        Garments.draw(g, side).lines.first { it.kind == LineKind.OUTLINE }

    @Test
    fun presetIsOneClosedSymmetricSilhouette() {
        val outline = outlineOf(jean)
        assertTrue(outline.closed)
        val xs = outline.pts.map { it.x }
        assertEquals(xs.max(), -xs.min(), 0.01f)
        // Front and back share the silhouette.
        assertEquals(outline.pts, outlineOf(jean, GarmentSide.BACK).pts)
        // Round-trips through JSON, and old shape-list designs aren't mistaken for garments.
        assertEquals(jean, Garments.decode(Garments.encode(jean)))
        assertTrue(Garments.isGarment(Garments.encode(jean)))
        assertFalse(Garments.isGarment("[]"))
        assertNull(Garments.decode("[]"))
    }

    @Test
    fun handlesReshapeAndMirroredLegsMoveTogether() {
        val d = Garments.draw(jean, GarmentSide.FRONT)
        val hem = d.handles.first { it.id == "hem-r" }
        val wider = Garments.drag(jean, "hem-r", Pt(hem.at.x + 1f, hem.at.y + 2f))
        assertEquals(jean.right.hem + 2f, wider.right.hem, 0.01f)
        assertEquals(jean.inseam + 2f, wider.inseam, 0.01f)
        val xs = outlineOf(wider).pts.map { it.x }
        assertEquals(xs.max(), -xs.min(), 0.01f)
        // No left-leg handles while mirrored.
        assertTrue(d.handles.none { it.id.endsWith("-l") })
    }

    @Test
    fun unlockedLegsGoTheirOwnWay() {
        val unlocked = Garments.setMirrored(jean, false)
        assertFalse(unlocked.mirrored)
        val hemL = Garments.draw(unlocked, GarmentSide.FRONT).handles.first { it.id == "hem-l" }
        val flared = Garments.drag(unlocked, "hem-l", Pt(hemL.at.x - 2f, hemL.at.y))
        assertEquals(jean.right.hem, flared.right.hem, 0.01f)
        assertEquals(jean.right.hem + 4f, flared.leftLeg().hem, 0.01f)
        // Only the left leg's opening widened.
        val bottom = outlineOf(flared).pts.filter { it.y > flared.rise + flared.inseam - 0.01f }.map { it.x }
        assertEquals(jean.right.hem + 4f, -bottom.min() - (jean.right.thigh / 2 + 0.15f) + (jean.right.hem + 4f) / 2, 0.05f)
        assertTrue(-bottom.min() > bottom.max() + 1.5f)
        // Locking again mirrors the right leg.
        assertTrue(Garments.setMirrored(flared, true).mirrored)
    }

    @Test
    fun seamPointsFlareTheLeg() {
        val d = Garments.draw(jean, GarmentSide.FRONT)
        val knee = d.handles.first { it.id == "knee-r" }.at
        val added = Garments.addFlare(jean, Pt(knee.x, knee.y + 6f).let { Pt(it.x + 0.1f, it.y) }, 1f)
        assertNotNull(added)
        assertEquals(1, added!!.right.flares.size)
        assertFalse(added.right.flares.single().inseam)
        val handle = Garments.draw(added, GarmentSide.FRONT).handles.first { it.id == "flare-r-0" }
        val out = Garments.drag(added, "flare-r-0", Pt(handle.at.x + 1.5f, handle.at.y))
        assertEquals(1.5f, out.right.flares.single().dx, 0.05f)
        // Far from any seam: nothing added. Erasing the point takes it away.
        assertNull(Garments.addFlare(jean, Pt(30f, knee.y + 6f), 1f))
        assertTrue(Garments.removeFlare(out, "flare-r-0").right.flares.isEmpty())
    }

    @Test
    fun featuresToggleTheirLines() {
        val plain = jean.copy(features = jean.features.copy(coinPocket = false, beltLoops = false, rivets = false))
        val dFull = Garments.draw(jean, GarmentSide.FRONT)
        val dPlain = Garments.draw(plain, GarmentSide.FRONT)
        assertTrue(dFull.lines.size > dPlain.lines.size)
        assertTrue(dPlain.dots.none { it.kind == com.boro.notes.garment.DotKind.RIVET })
        val noYoke = jean.copy(features = jean.features.copy(yoke = false, backPockets = false))
        assertTrue(Garments.draw(jean, GarmentSide.BACK).lines.size > Garments.draw(noYoke, GarmentSide.BACK).lines.size)
        val carpenter = Garments.preset(GarmentKind.CARPENTER)
        val kneeOn = carpenter.copy(features = carpenter.features.copy(doubleKnee = true))
        assertEquals(8, Garments.draw(kneeOn, GarmentSide.FRONT).lines.size - Garments.draw(carpenter, GarmentSide.FRONT).lines.size)
    }

    @Test
    fun fillFollowsThePanelAndYourLinesSplitIt() {
        // A point on the right leg, below the pocket.
        val at = Pt(5f, jean.rise + 8f)
        val panel = Garments.panel(jean, GarmentSide.FRONT, at)
        assertNotNull(panel)
        val filled = Garments.fill(jean, GarmentSide.FRONT, at, 2)
        assertEquals(1, filled.front.fills.size)
        // Tapping again changes the fabric instead of stacking another fill.
        assertEquals(4, Garments.fill(filled, GarmentSide.FRONT, at, 4).front.fills.single().fabric)
        // Outside the garment there's nothing to fill.
        assertEquals(jean, Garments.fill(jean, GarmentSide.FRONT, Pt(30f, 30f), 2))
        // A line across the leg makes a smaller panel.
        val y = jean.rise + 6f
        val line = Garments.snapEnds(listOf(Pt(-0.2f, y), Pt(12f, y)), jean, GarmentSide.FRONT, 2f)
        val withLine = jean.copy(front = jean.front.copy(lines = listOf(UserLine(line.flatMap { listOf(it.x, it.y) }))))
        val smaller = Garments.panel(withLine, GarmentSide.FRONT, at)!!
        val area = { p: List<Pt> -> abs(p.indices.sumOf { i -> val a = p[i]; val b = p[(i + 1) % p.size]; (a.x * b.y - b.x * a.y).toDouble() }) / 2 }
        assertTrue(area(smaller) < area(panel!!) * 0.8)
        // The eraser takes your line away but never the preset.
        val erased = Garments.erase(withLine, GarmentSide.FRONT, listOf(Pt(5f, y)), 0.5f)
        assertTrue(erased.front.lines.isEmpty())
        assertEquals(Garments.draw(jean, GarmentSide.FRONT).lines.size, Garments.draw(erased, GarmentSide.FRONT).lines.size)
    }

    @Test
    fun snappedEndsLandOnTheSeam() {
        val y = jean.rise + 6f
        val snapped = Garments.snapEnds(listOf(Pt(0.4f, y), Pt(5f, y + 0.2f), Pt(10.3f, y)), jean, GarmentSide.FRONT, 1f)
        assertNotEquals(0.4f, snapped.first().x)
        assertEquals(Pt(5f, y + 0.2f), snapped[1])
    }

    @Test
    fun measurementsInBothUnits() {
        assertEquals("16.0 in", Garments.format(16f, Units.IN))
        assertEquals("40.6 cm", Garments.format(16f, Units.CM))
        assertEquals("7.8 in flat · inseam 32.0 in", Garments.handleMeasure(jean, "hem-r"))
        assertTrue(Garments.measures(Garments.setMirrored(jean, false)).any { it.label == "Knee (left)" })
    }
}

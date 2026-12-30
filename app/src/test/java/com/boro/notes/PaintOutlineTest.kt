package com.boro.notes

import com.boro.notes.garment.Fit
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.PieceKind
import com.boro.notes.garment.Pieces
import com.boro.notes.paint.GarmentOutline
import com.boro.notes.paint.OutlineKind
import com.boro.notes.paint.OutlineMask
import com.boro.notes.paint.OutlinePlace
import com.boro.notes.paint.Raster
import com.boro.notes.paint.Tip
import com.boro.notes.paint.WHITE
import com.boro.notes.studio.PaintRef
import com.boro.notes.studio.SketchPad
import com.boro.notes.studio.StudioJson
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Garment outlines locked under a painting. */
class PaintOutlineTest {
    private val red = 0xFFCC2222.toInt()
    private val jeans = GarmentOutline.of(Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, null), GarmentSide.FRONT, "Jeans, front")

    @Test
    fun everyGarmentFitsItsCanvasAndKeepsFillsInside() {
        for (kind in GarmentKind.entries) for (fit in kind.fits) for (side in GarmentSide.entries) {
            val c = GarmentOutline.of(Garments.create(kind, fit, null), side, "x")
            val what = "$kind $fit $side"
            c.outline.lines.flatMap { it.pts() }.forEach { assertTrue(what, it.x in 1f..c.w - 1f && it.y in 1f..c.h - 1f) }
            val mask = OutlineMask(c.outline, c.w, c.h)
            // Poured outside, the bucket goes round the garment and never into it.
            val r = Raster(c.w, c.h)
            r.flood(0, 0, red, walls = mask.walls)
            val edge = c.outline.lines.last { it.kind == OutlineKind.EDGE }.pts()
            val inside = com.boro.notes.paint.PaintGeometry.polygonMask(edge, c.w, c.h)!!
            var leaked = 0
            for (y in 0 until c.h) for (x in 0 until c.w) if (r[x, y] == red && inside.has(x, y)) leaked++
            assertTrue("$what leaked $leaked", leaked < 60)
        }
    }

    @Test
    fun underShowsOnlyWhereNothingIsPaintedAndErasingBringsItBack() {
        val r = Raster(jeans.w, jeans.h)
        val mask = OutlineMask(jeans.outline, r.w, r.h)
        val wall = (0 until r.w * r.h).first { mask.isWall(it) }
        val x = wall % r.w
        val y = wall / r.w
        assertNotEquals(WHITE, mask.compose(r, r.full)[wall])
        r.dab(x, y, 9, Tip.SQUARE, red)
        assertEquals(red, mask.compose(r, r.full)[wall])
        val over = OutlineMask(jeans.outline.copy(place = OutlinePlace.OVER), r.w, r.h)
        assertNotEquals(red, over.compose(r, r.full)[wall])
        assertEquals("the paint itself is untouched", red, r.px[wall])
        r.dab(x, y, 9, Tip.SQUARE, WHITE)
        assertNotEquals(WHITE, mask.compose(r, r.full)[wall])
        val hidden = OutlineMask(jeans.outline.copy(place = OutlinePlace.HIDDEN), r.w, r.h)
        assertArrayEquals(r.px, hidden.compose(r, r.full))
        assertEquals(null, hidden.walls)
    }

    @Test
    fun aNewBackgroundStillShowsTheOutline() {
        val paper = 0xFFFBF8F1
        val o = jeans.outline.copy(grounds = jeans.outline.grounds + paper)
        val r = Raster(jeans.w, jeans.h, IntArray(jeans.w * jeans.h) { paper.toInt() })
        val mask = OutlineMask(o, r.w, r.h)
        assertTrue(mask.compose(r, r.full).any { it != paper.toInt() })
    }

    @Test
    fun fillKeepsToOnePanelUnlessTold() {
        val leg = { walls: ((Int) -> Boolean)? -> Raster(jeans.w, jeans.h).flood(jeans.w / 2 + 80, jeans.h / 2, red, walls = walls) }
        val mask = OutlineMask(jeans.outline, jeans.w, jeans.h)
        assertTrue(leg(mask.walls).w < jeans.w / 2)
        assertEquals(jeans.w, leg(OutlineMask(jeans.outline.copy(stopsFill = false), jeans.w, jeans.h).walls).w)
        // A tap right on a line fills beside it.
        val wall = (0 until jeans.w * jeans.h).first { mask.isWall(it) }
        assertTrue(!Raster(jeans.w, jeans.h).flood(wall % jeans.w, wall / jeans.w, red, walls = mask.walls).isEmpty)
    }

    @Test
    fun yourPiecesComeAlongAndItSavesWithThePicture() {
        val plain = Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, null)
        val (g, _) = Pieces.add(plain, GarmentSide.FRONT, PieceKind.KNEE)
        val o = GarmentOutline.of(g, GarmentSide.FRONT, "Mine, front").outline
        assertTrue(o.lines.any { it.covers })
        val pad = SketchPad(paint = PaintRef("p.png", 720, 960, outline = o))
        assertEquals(o, StudioJson.pad(StudioJson.encode(pad)).paint!!.outline)
        assertTrue("small enough to keep with the idea", StudioJson.encode(pad).length < 60_000)
    }
}

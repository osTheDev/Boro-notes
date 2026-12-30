package com.boro.notes

import com.boro.notes.paint.FabricInk
import com.boro.notes.paint.IRect
import com.boro.notes.paint.PPt
import com.boro.notes.paint.PaintGeometry
import com.boro.notes.paint.PaintHistory
import com.boro.notes.paint.PaintShape
import com.boro.notes.paint.Patch
import com.boro.notes.paint.Raster
import com.boro.notes.paint.ShapeStyle
import com.boro.notes.paint.Tip
import com.boro.notes.paint.WHITE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The Paint pixel engine (plain Kotlin, no Android). */
class PaintTest {
    private val black = 0xFF000000.toInt()
    private val red = 0xFFD32F2F.toInt()
    private val blue = 0xFF2E4A7D.toInt()

    @Test
    fun onePixelPencilLineHasNoGaps() {
        val r = Raster(20, 20)
        r.line(0, 0, 19, 7, 1, Tip.ROUND, black)
        // Every column has exactly one pixel set: no gaps and no doubles.
        for (x in 0 until 20) assertEquals("column $x", 1, (0 until 20).count { y -> r[x, y] == black })
    }

    @Test
    fun brushTipsHaveTheirSize() {
        val sq = Raster(20, 20)
        val d = sq.dab(10, 10, 4, Tip.SQUARE, black)
        assertEquals(16, sq.px.count { it == black })
        assertEquals(IRect(8, 8, 12, 12), d)
        val round = Raster(20, 20)
        round.dab(10, 10, 6, Tip.ROUND, black)
        val n = round.px.count { it == black }
        assertTrue("round dab is smaller than its square ($n)", n in 24 until 36)
        assertEquals(WHITE, round[7, 7])
    }

    @Test
    fun dirtyAreaCoversEveryChangedPixel() {
        val r = Raster(40, 40)
        val before = r.copy()
        val d = r.line(3, 30, 35, 4, 5, Tip.SLANT, black)
        for (y in 0 until 40) for (x in 0 until 40) {
            if (r[x, y] != before[x, y]) assertTrue("($x,$y) outside $d", d.contains(x, y))
        }
    }

    @Test
    fun bucketFillsInsideTheLinesOnly() {
        val r = Raster(30, 30)
        r.shape(PaintShape.BOX, PPt(5f, 5f), PPt(24f, 24f), 1, black, black, ShapeStyle.OUTLINE)
        r.flood(15, 15, red)
        assertEquals(red, r[15, 15])
        assertEquals(red, r[6, 6])
        assertEquals(black, r[5, 5])
        assertEquals(WHITE, r[2, 2])
        assertEquals(WHITE, r[27, 27])
        // Filling the outside leaves the inside alone.
        r.flood(0, 0, blue)
        assertEquals(blue, r[29, 29])
        assertEquals(red, r[20, 20])
    }

    @Test
    fun bucketFillsABigCanvasWithoutDroppingAnyPixel() {
        val r = Raster(720, 960)
        // A comb of lines makes many separate spans.
        for (x in 10 until 710 step 6) r.line(x, 5, x, 900, 1, Tip.ROUND, black)
        r.flood(0, 950, red)
        assertEquals(0, r.px.count { it == WHITE })
    }

    @Test
    fun fabricFillHasTwillGrain() {
        val r = Raster(20, 20)
        r.flood(0, 0, 0, fabric = FabricInk(blue))
        assertTrue(r.px.distinct().size >= 2)
        assertTrue(r.px.none { it == WHITE })
        val stripes = Raster(20, 20).apply { flood(0, 0, 0, fabric = FabricInk(blue, stripe = WHITE)) }
        assertEquals(WHITE, stripes[0, 0])
    }

    @Test
    fun shapesOutlineFillOrBoth() {
        val filled = Raster(30, 30).apply { shape(PaintShape.OVAL, PPt(2f, 2f), PPt(27f, 27f), 2, black, red, ShapeStyle.FILLED) }
        assertEquals(black, filled[15, 15])
        val both = Raster(30, 30).apply { shape(PaintShape.ROUNDED, PPt(2f, 2f), PPt(27f, 27f), 1, black, red, ShapeStyle.BOTH) }
        assertEquals(red, both[15, 15])
        assertEquals(black, both[15, 2])
        // The rounded box's corner is cut off.
        assertEquals(WHITE, both[2, 2])
        val outline = Raster(30, 30).apply { shape(PaintShape.TRIANGLE, PPt(2f, 2f), PPt(27f, 27f), 1, black, red, ShapeStyle.OUTLINE) }
        assertEquals(WHITE, outline[15, 20])
    }

    @Test
    fun curveBendsTowardsItsPullPoint() {
        val pts = PaintGeometry.outline(PaintShape.CURVE, PPt(0f, 50f), PPt(100f, 50f), bend = PPt(50f, 0f))
        val mid = pts[pts.size / 2]
        assertEquals(25f, mid.y, 0.5f)
        assertEquals(PPt(0f, 50f), pts.first())
        assertEquals(PPt(100f, 50f), pts.last())
    }

    @Test
    fun linesSnapToAnglesAndBoxesToSquares() {
        val b = PaintGeometry.constrain(PaintShape.LINE, PPt(0f, 0f), PPt(100f, 8f), 15, false)
        assertEquals(0f, b.y, 0.01f)
        val diag = PaintGeometry.constrain(PaintShape.LINE, PPt(0f, 0f), PPt(100f, 90f), 45, false)
        assertEquals(diag.x, diag.y, 0.01f)
        val sq = PaintGeometry.constrain(PaintShape.BOX, PPt(10f, 10f), PPt(40f, 20f), 0, true)
        assertEquals(PPt(40f, 40f), sq)
        assertEquals(PPt(40f, 20f), PaintGeometry.constrain(PaintShape.BOX, PPt(10f, 10f), PPt(40f, 20f), 0, false))
    }

    @Test
    fun freeformMaskPicksOnlyInside() {
        val tri = listOf(PPt(0f, 0f), PPt(20f, 0f), PPt(0f, 20f))
        val m = PaintGeometry.polygonMask(tri, 30, 30)!!
        assertTrue(m.has(2, 2))
        assertFalse(m.has(18, 18))
        assertFalse(m.has(25, 25))
    }

    @Test
    fun selectionLiftsMovesAndStampsWithSeeThrough() {
        val r = Raster(20, 20)
        r.dab(5, 5, 2, Tip.SQUARE, red)
        val p = r.lift(IRect(4, 4, 6, 6)).without(WHITE)
        r.clear(IRect(4, 4, 6, 6), WHITE)
        assertTrue(r.px.all { it == WHITE })
        r.dab(15, 15, 6, Tip.SQUARE, blue)
        r.stamp(Patch(3, 1, intArrayOf(red, 0, red)), 13, 15)
        assertEquals(red, r[13, 15])
        assertEquals(blue, r[14, 15]) // see-through pixel kept the canvas
        r.stamp(p, 0, 0)
        assertEquals(red, r[0, 0])
    }

    @Test
    fun patchesFlipTurnAndStretch() {
        val p = Patch(3, 2, intArrayOf(1, 2, 3, 4, 5, 6))
        assertEquals(listOf(3, 2, 1, 6, 5, 4), p.flippedH().px.toList())
        assertEquals(listOf(4, 5, 6, 1, 2, 3), p.flippedV().px.toList())
        val t = p.turned()
        assertEquals(2, t.w)
        assertEquals(3, t.h)
        // Turned clockwise: the bottom-left (4) comes to the top-left.
        assertEquals(listOf(4, 1, 5, 2, 6, 3), t.px.toList())
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 4, 4, 5, 5, 6, 6), p.scaled(6, 4).px.toList())
    }

    @Test
    fun undoAndRedoRestoreExactPixels() {
        val r = Raster(50, 50)
        val h = PaintHistory()
        h.begin(r)
        val d1 = r.line(0, 0, 49, 49, 3, Tip.ROUND, black)
        h.end(r, d1)
        val afterLine = r.px.copyOf()
        h.begin(r)
        h.end(r, r.flood(40, 5, red))
        assertNotEquals(afterLine.toList(), r.px.toList())
        assertTrue(h.undo(r) != null)
        assertEquals(afterLine.toList(), r.px.toList())
        h.undo(r)
        assertTrue(r.px.all { it == WHITE })
        assertFalse(h.canUndo)
        h.redo(r); h.redo(r)
        assertEquals(red, r[40, 5])
    }

    @Test
    fun cancelPutsBackAStrokeWhenTwoFingersTakeOver() {
        val r = Raster(20, 20)
        val h = PaintHistory()
        h.begin(r)
        r.line(0, 0, 19, 0, 2, Tip.SQUARE, black)
        h.cancel(r)
        assertTrue(r.px.all { it == WHITE })
        assertFalse(h.canUndo)
    }

    @Test
    fun resizeKeepsThePaintingAndUndoes() {
        val r = Raster(10, 10)
        r.set(9, 9, red)
        val big = r.resized(20, 15, blue)
        assertEquals(red, big[9, 9])
        assertEquals(blue, big[15, 12])
        val h = PaintHistory()
        h.replaced(r, big)
        val (back, _) = h.undo(big)!!
        assertEquals(10, back.w)
        assertEquals(red, back[9, 9])
        val (again, _) = h.redo(back)!!
        assertEquals(20, again.w)
        assertEquals(blue, again[15, 12])
    }

    @Test
    fun historyStaysWithinItsBudget() {
        val r = Raster(100, 100)
        val h = PaintHistory(maxPixels = 30_000)
        repeat(10) { i ->
            h.begin(r)
            h.end(r, r.clear(r.full, if (i % 2 == 0) red else blue))
        }
        var steps = 0
        while (h.undo(r) != null) steps++
        assertTrue("kept $steps steps", steps in 1..2)
    }

    @Test
    fun sprayStaysInsideItsRadius() {
        val r = Raster(40, 40)
        val d = r.spray(20, 20, 6, 80, black, Random(1))
        assertTrue(r.px.count { it == black } > 20)
        for (y in 0 until 40) for (x in 0 until 40) if (r[x, y] == black) assertTrue(d.contains(x, y))
    }

    @Test
    fun shapePreviewRedrawsFromTheCanvasBeforeIt() {
        val r = Raster(30, 30)
        r.set(20, 20, red)
        val h = PaintHistory()
        h.begin(r)
        val first = r.shape(PaintShape.BOX, PPt(2f, 2f), PPt(25f, 25f), 1, black, black, ShapeStyle.FILLED)
        h.revert(r, first)
        assertEquals(red, r[20, 20])
        assertEquals(WHITE, r[10, 10])
        val second = r.shape(PaintShape.LINE, PPt(0f, 0f), PPt(5f, 0f), 1, black, black, ShapeStyle.OUTLINE)
        h.end(r, first.union(second))
        h.undo(r)
        assertEquals(red, r[20, 20])
        assertEquals(1, r.px.count { it != WHITE })
    }
}

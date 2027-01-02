package com.boro.notes

import com.boro.notes.garment.FillSeed
import com.boro.notes.garment.Fit
import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.Marks
import com.boro.notes.garment.PieceKind
import com.boro.notes.garment.Pieces
import com.boro.notes.garment.Sections
import com.boro.notes.garment.Side4
import com.boro.notes.paint.GarmentOutline
import com.boro.notes.paint.OutlineMask
import com.boro.notes.paint.Raster
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Pad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Section lines: a panel or piece cut in two, each side with its own colour. */
class SectionsTest {
    private val front = GarmentSide.FRONT
    private val back = GarmentSide.BACK
    private fun top(kind: GarmentKind) = Garments.create(kind, Fit.BASIC, null, fabric = 1)
    private fun fabricAt(g: Garment, side: GarmentSide, at: Pt): Int? =
        g.art(side).fills.lastOrNull { f -> Garments.panel(g, side, Pt(f.x, f.y))?.let { Pad.contains(it, at) } == true }?.fabric

    private val square = listOf(Pt(0f, 0f), Pt(10f, 0f), Pt(10f, 10f), Pt(0f, 10f))

    @Test
    fun cutsKeepTheWholeAreaWhateverTheLine() {
        fun check(parts: Int, vararg lines: List<Pt>) {
            val cut = Sections.cut(square, lines.toList())
            assertEquals(parts, cut.size)
            assertEquals(100f, cut.map { Sections.area(it) }.sum(), 0.05f)
        }
        val level = listOf(Pt(0f, 4f), Pt(10f, 4f))
        check(2, level)
        check(2, listOf(Pt(0f, 0f), Pt(10f, 10f))) // corner to corner
        check(4, level, listOf(Pt(5f, 0f), Pt(5f, 10f)))
        // The second ends on the first, whichever comes first.
        check(3, level, listOf(Pt(5f, 4f), Pt(5f, 10f)))
        check(3, listOf(Pt(5f, 4f), Pt(5f, 10f)), level)
        // A wavy line in and out of the top edge.
        check(4, listOf(Pt(0f, 3f), Pt(3f, -1f), Pt(6f, 3f), Pt(8f, -1f), Pt(10f, 3f)))
        // Stopping short, or along an edge, cuts nothing.
        check(1, listOf(Pt(0f, 4f), Pt(6f, 4f)))
        check(1, listOf(Pt(0f, 0f), Pt(10f, 0f)))
    }

    @Test
    fun aYokeGoesAcrossEveryTopAndTakesItsOwnColour() {
        for (kind in GarmentKind.entries.filter { it.top }) for (side in GarmentSide.entries) {
            val what = "$kind $side"
            val g = top(kind)
            val yoked = Sections.addYoke(g, side)
            if (yoked == null) {
                // Only where the garment has a yoke of its own.
                assertTrue(what, (kind == GarmentKind.TYPE_ONE && side == front) || (side == back && (kind == GarmentKind.SHIRT_LONG || kind == GarmentKind.SHIRT_SHORT)))
                continue
            }
            assertNull(what, Sections.addYoke(yoked, side))
            val d = Garments.draw(g, side)
            val line = Sections.lines(d, yoked.art(side)).single()
            val y = line.first().y
            val x = line.last().x * 0.6f
            val above = Garments.panel(yoked, side, Pt(x, y - 0.6f))
            val below = Garments.panel(yoked, side, Pt(x, y + 0.6f))
            assertNotNull(what, above)
            assertNotNull(what, below)
            assertTrue(what, above!!.maxOf { it.y } < y + 0.2f)
            assertTrue(what, below!!.minOf { it.y } > y - 0.2f)
            val filled = Garments.fill(yoked, side, Pt(x, y - 0.6f), 4)
            assertEquals(what, 4, fabricAt(filled, side, Pt(x, y - 0.6f)))
            assertNull(what, fabricAt(filled, side, Pt(x, y + 0.6f)))
            assertEquals(filled, Garments.decode(Garments.encode(filled)))
        }
    }

    @Test
    fun aShortLineRunsToTheEdgesAndFollowsNewSizes() {
        val g = Sections.add(top(GarmentKind.HOODIE), back, listOf(Pt(-2f, 6f), Pt(3f, 6f)))!!
        fun width(g: Garment) = Sections.lines(Garments.draw(g, back), g.back).single().let { it.last().x - it.first().x }
        val w = width(g)
        assertTrue(w > 15f)
        val wide = Garments.setSize(g, "shoulder", Garments.dims(g).shoulder + 4f)
        assertTrue(width(wide) > w + 2f)
        assertNotNull(Garments.panel(wide, back, Pt(3f, 4f)))
        assertTrue(Garments.panel(wide, back, Pt(3f, 4f))!!.maxOf { it.y } < 6.3f)
    }

    @Test
    fun halvesOnBothSidesMeetInAPoint() {
        // From the left armhole down towards the centre: a pointed yoke on the hoodie's back.
        val g = Sections.add(top(GarmentKind.HOODIE), back, listOf(Pt(-7f, 5f), Pt(-0.3f, 8f)), both = true)!!
        val line = Sections.lines(Garments.draw(g, back), g.back).single()
        assertEquals(0f, line.first().x + line.last().x, 0.01f)
        assertTrue(line.any { it.x == 0f && it.y > 7.5f })
        val f = Garments.fill(g, back, Pt(4f, 4f), 3)
        assertEquals(3, fabricAt(f, back, Pt(-4f, 4f)))
        assertNull(fabricAt(f, back, Pt(4f, 12f)))
        // Across the middle it's one line, not two.
        val level = Sections.add(top(GarmentKind.HOODIE), back, listOf(Pt(-5f, 6f), Pt(5f, 6.5f)), both = true)!!
        assertFalse(level.back.marks.single().mirror)
    }

    @Test
    fun aFilledPanelKeepsItsColourWhenCutAndTheBiggerOneWinsWhenJoined() {
        val low = Pt(5f, 15f)
        val high = Pt(5f, 3f)
        val plain = Garments.fill(top(GarmentKind.HOODIE), back, low, 2)
        val cut = Sections.add(plain, back, listOf(Pt(-5f, 6f), Pt(5f, 6f)))!!
        assertEquals(2, fabricAt(cut, back, high))
        assertEquals(2, fabricAt(cut, back, low))
        val two = Garments.fill(cut, back, high, 5)
        assertEquals(5, fabricAt(two, back, high))
        assertEquals(2, fabricAt(two, back, low))
        assertEquals(two, Marks.clearBase(two, back))
        val joined = Marks.removeNear(two, back, Pt(1f, 6.1f), 0.4f)
        assertTrue(joined.back.marks.isEmpty())
        assertEquals(2, joined.back.fills.single().fabric)
        assertEquals(joined, Sections.clear(two, back))
    }

    @Test
    fun aPocketOnAFilledPanelTakesItsOwnColour() {
        val g = top(GarmentKind.DETROIT)
        val pocket = Garments.draw(g, front).lines.first { l -> l.closed && l.pts.size == 4 && l.pts.all { it.x > 1f } && l.pts[1].x - l.pts[0].x > 4f }.pts
        val inPocket = Pt((pocket[0].x + pocket[1].x) / 2, (pocket[0].y + pocket[2].y) / 2)
        val beside = Pt(inPocket.x, pocket[2].y + 1.5f)
        val f = Garments.fill(Garments.fill(g, front, inPocket, 3), front, beside, 4)
        assertEquals(setOf(3, 4), f.front.fills.map { it.fabric }.toSet())
        // Drawn over the panel, whichever was filled last.
        val areas = Garments.filled(f, front).map { Sections.area(it.first) }
        assertEquals(areas.sortedDescending(), areas)
        // A line from the armhole that only reaches the pocket, and one on from it: together they cut.
        val side = pocket[2].y - 2f
        val a = Sections.add(g, front, listOf(Pt(pocket[1].x + 1.5f, side), Pt(pocket[1].x, side)))!!
        val b = Sections.add(a, front, listOf(Pt(pocket[0].x, side), Pt(pocket[0].x - 1f, side)))!!
        val above = Garments.panel(b, front, Pt(pocket[0].x - 0.7f, side - 1.5f))!!
        assertFalse(Pad.contains(above, Pt(pocket[0].x - 0.7f, side + 1.5f)))
    }

    @Test
    fun aPieceIsCutToo() {
        val (g, id) = Pieces.add(Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, null), front, PieceKind.PATCH)
        val b = Pieces.bounds(g.front.pieces.single())
        val y = b.minY + 2f
        val cut = Sections.add(g, front, listOf(Pt(b.minX + 1f, y), Pt(b.maxX - 1f, y)), both = true)!!
        assertTrue(cut.front.marks.isEmpty())
        val p = cut.front.pieces.first { it.id == id }
        assertEquals(2, Sections.of(p).size)
        val up = Pt(b.centre.x, y - 0.5f)
        val down = Pt(b.centre.x, y + 0.5f)
        val filled = Sections.fill(p, up, FillSeed(0f, 0f, 4))!!
        assertTrue(Pad.contains(Sections.filled(filled).single().first, up))
        assertFalse(Pad.contains(Sections.filled(filled).single().first, down))
        // It moves, stretches and mirrors with the piece.
        val moved = Pieces.move(filled, 2f, 3f)
        assertTrue(Pad.contains(Sections.filled(moved).single().first, up + Pt(2f, 3f)))
        assertEquals(2, Sections.of(Pieces.stretch(filled, Side4.RIGHT, b.maxX + 5f)).size)
        assertEquals(2, Sections.filled(filled.copy(mirror = true)).size)
        val mirrored = Sections.fill(filled.copy(mirror = true), Pt(-down.x, down.y), FillSeed(0f, 0f, 5))!!
        assertEquals(2, mirrored.fills.size)
        // Cut across, each half keeps its colours; a half that is all one section is simply that colour.
        val g2 = Pieces.update(cut, front, id) { mirrored }
        val (halves, _) = Pieces.split(g2, front, id, y + 1f)
        assertEquals(2, Sections.of(halves.front.pieces[0]).size)
        assertEquals(listOf(4, 5), halves.front.pieces[0].fills.map { it.fabric }.sorted())
        assertEquals(5, halves.front.pieces[1].fabric)
        assertTrue(halves.front.pieces[1].fills.isEmpty() && !Sections.has(halves.front.pieces[1]))
        // Without its line it's one piece again; without sections, filling is left to the piece.
        val whole = Sections.clear(g2, front).front.pieces.single()
        assertTrue(whole.fills.isEmpty())
        assertEquals(5, whole.fabric)
        assertNull(Sections.fill(whole, up, null))
    }

    @Test
    fun fillStartsOnAColourThatShows() {
        for (i in com.boro.notes.studio.FABRICS.indices) {
            val g = Garments.create(GarmentKind.DETROIT, Fit.BASIC, null, fabric = i)
            assertTrue(Sections.contrast(g) != i)
        }
    }

    @Test
    fun aTapRightOnALineStillFillsAndBothSidesGoTogether() {
        val g = Sections.addYoke(top(GarmentKind.DETROIT), front)!!
        val line = Sections.lines(Garments.draw(g, front), g.front).single()
        val y = line.first().y
        assertEquals(1, Garments.fill(g, front, Pt(6f, y), 4).front.fills.size)
        assertEquals(g, Garments.fill(g, front, Pt(0f, -20f), 4))
        val both = Garments.fillMirrored(Garments.fill(g, front, Pt(6f, y - 1f), 4), front, Pt(6f, y - 1f), 4)
        assertEquals(4, fabricAt(both, front, Pt(-6f, y - 1f)))
        assertEquals(4, fabricAt(both, front, Pt(6f, y - 1f)))
        assertNull(fabricAt(both, front, Pt(6f, y + 1f)))
        // A back yoke is one panel: nothing more to fill.
        val b = Garments.fill(Sections.addYoke(top(GarmentKind.DETROIT), back)!!, back, Pt(6f, y - 1f), 4)
        assertEquals(b, Garments.fillMirrored(b, back, Pt(6f, y - 1f), 4))
    }

    @Test
    fun fillStopsAtALineDrawnWithMarksButNotAtTopstitching() {
        val g = top(GarmentKind.HOODIE)
        val arm = Sections.lines(Garments.draw(g, back), Sections.add(g, back, listOf(Pt(-5f, 6f), Pt(5f, 6f)))!!.back).single()
        fun mark(vararg p: Pt) = com.boro.notes.garment.Mark(Pieces.flat(p.toList()))
        val marked = Marks.add(g, back, mark(arm.first(), arm.last()))
        val cut = Sections.cutAtMarks(marked, back, Pt(4f, 4f))
        val f = Garments.fill(cut, back, Pt(4f, 4f), 3)
        assertEquals(3, fabricAt(f, back, Pt(-4f, 4f)))
        assertNull(fabricAt(f, back, Pt(4f, 9f)))
        // The stitching itself is still there, and it isn't cut twice.
        assertTrue(f.back.marks.any { !it.split })
        assertEquals(f, Sections.cutAtMarks(f, back, Pt(4f, 4f)))
        // Stopping short of the edges it's decoration.
        val short = Marks.add(g, back, mark(Pt(-3f, 6f), Pt(3f, 6f)))
        assertEquals(short, Sections.cutAtMarks(short, back, Pt(4f, 4f)))
        // On a pocket: a line across divides it, a row close to the edge doesn't.
        val (withPocket, id) = Pieces.add(g, back, PieceKind.PATCH)
        val b = Pieces.bounds(withPocket.back.pieces.single())
        val at = Pt(b.centre.x, b.maxY - 0.5f)
        val near = Marks.add(withPocket, back, mark(Pt(b.minX, b.minY + 0.5f), Pt(b.maxX, b.minY + 0.5f)))
        assertEquals(near, Sections.cutAtMarks(near, back, at))
        val across = Marks.add(withPocket, back, mark(Pt(b.minX, b.centre.y), Pt(b.maxX, b.centre.y)))
        assertEquals(2, Sections.of(Sections.cutAtMarks(across, back, at).back.pieces.first { it.id == id }).size)
    }

    @Test
    fun olderDesignsStillRead() {
        val g = top(GarmentKind.DETROIT)
        val (p, _) = Pieces.add(g, front, PieceKind.PATCH)
        val old = Garments.encode(p).replace(",\"fills\":[]}", "}")
        assertEquals(p, Garments.decode(old))
    }

    @Test
    fun thePaintBucketStopsAtASectionLine() {
        val g = Sections.addYoke(top(GarmentKind.DETROIT), back)!!
        val c = GarmentOutline.of(g, back, "x")
        val mask = OutlineMask(c.outline, c.w, c.h)
        val r = Raster(c.w, c.h)
        val red = 0xFFCC2222.toInt()
        val yoke = c.outline.lines.first { l -> l.points.size == 4 && l.pts()[0].y == l.pts()[1].y && l.kind == com.boro.notes.paint.OutlineKind.SEAM }.pts()
        val y = yoke[0].y.toInt()
        r.flood(c.w / 2 + 40, y - 20, red, walls = mask.walls)
        assertEquals(red, r[c.w / 2 - 40, y - 20])
        assertTrue((0 until c.w).none { r[it, y + 10] == red })
    }
}

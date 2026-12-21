package com.boro.notes

import com.boro.notes.garment.DotKind
import com.boro.notes.garment.Fit
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.Landmark
import com.boro.notes.garment.LineKind
import com.boro.notes.garment.Mark
import com.boro.notes.garment.MarkStyle
import com.boro.notes.garment.Marks
import com.boro.notes.garment.Pattern
import com.boro.notes.garment.PieceKind
import com.boro.notes.garment.Pieces
import com.boro.notes.garment.Profile
import com.boro.notes.garment.Profiles
import com.boro.notes.garment.Side4
import com.boro.notes.garment.Units
import com.boro.notes.sketch.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GarmentTest {
    private val me = Profile("a", "Me", mapOf("waist" to 30f, "seat" to 38f, "inseam" to 30f, "toKnee" to 21f))
    private val jean = Garments.create(GarmentKind.JEAN, Fit.STRAIGHT, me)

    private fun outlineOf(g: com.boro.notes.garment.Garment, side: GarmentSide = GarmentSide.FRONT) =
        Garments.draw(g, side).lines.first { it.kind == LineKind.OUTLINE }

    @Test
    fun baseIsGeneratedFromTheProfileAndFit() {
        val d = Garments.dims(jean)
        assertEquals((30f + 0.5f) / 2, d.waist, 0.01f)
        assertEquals(30f, d.inseam, 0.01f)
        assertEquals(21f, d.kneeLine, 0.01f)
        val outline = outlineOf(jean)
        assertTrue(outline.closed)
        val xs = outline.pts.map { it.x }
        assertEquals(xs.max(), -xs.min(), 0.01f)
        assertEquals(outline.pts, outlineOf(jean, GarmentSide.BACK).pts)
        // Fits change the leg, not the waist.
        val slim = Garments.dims(Garments.create(GarmentKind.JEAN, Fit.SLIM, me))
        val wide = Garments.dims(Garments.create(GarmentKind.JEAN, Fit.WIDE, me))
        assertTrue(slim.hem < d.hem && d.hem < wide.hem)
        assertTrue(slim.knee <= slim.thigh)
        // Carpenter has its one fit and its own features.
        val carp = Garments.create(GarmentKind.CARPENTER, Fit.SLIM, null)
        assertEquals(Fit.BASIC, carp.fit)
        assertTrue(carp.features.hammerLoop)
        // Body landmarks are drawn as guides.
        assertEquals(3, Garments.draw(jean, GarmentSide.FRONT).lines.count { it.kind == LineKind.GUIDE })
        // JSON round trip; old shape lists aren't garments.
        assertEquals(jean, Garments.decode(Garments.encode(jean)))
        assertTrue(Garments.isGarment(Garments.encode(jean)))
        assertFalse(Garments.isGarment("[]"))
        assertNull(Garments.decode("[]"))
        assertEquals(listOf(me), Profiles.decode(Profiles.encode(listOf(me))))
    }

    @Test
    fun typedSizesAreTweaksThatSurviveANewProfile() {
        val wider = Garments.setSize(jean, "hem", 9f)
        assertEquals(9f, Garments.dims(wider).hem, 0.01f)
        val remeasured = Garments.applyProfile(wider, me.copy(body = me.body + ("ankle" to 10.5f)))
        // The tweak rides on top of the new measurements.
        assertEquals(9.5f, Garments.dims(remeasured).hem, 0.01f)
        assertEquals(Garments.generated(jean).hem, Garments.dims(Garments.resetSizes(wider)).hem, 0.01f)
        // Typing "3" on the way to "32" (or a silly number) never crashes.
        listOf(0.5f, 3f, 5f, 400f).forEach { v ->
            Garments.draw(Garments.create(GarmentKind.JEAN, Fit.WIDE, me.copy(body = me.body + ("inseam" to v) + ("frontRise" to v))), GarmentSide.FRONT)
        }
        assertEquals(0.25f, Garments.snapToStep(0.3f, Units.IN), 0.001f)
        assertEquals("16¼", Garments.number(16.25f, Units.IN))
        assertEquals("40.6 cm", Garments.format(16f, Units.CM))
    }

    @Test
    fun piecesAreLayersYouPlaceByNumber() {
        val (g1, patch) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PATCH)
        val (g2, knee) = Pieces.add(g1, GarmentSide.FRONT, PieceKind.KNEE)
        assertEquals(listOf(patch, knee), g2.front.pieces.map { it.id })
        assertTrue(g2.back.pieces.isEmpty())
        // The patch is a whole rectangle with an opening at the top.
        val p = g2.front.pieces.first()
        assertEquals(4, p.pts().size)
        assertEquals(Side4.TOP, p.opening)
        assertEquals(0, Pieces.edgeFacing(p.pts(), Side4.TOP))
        // "Top 2 in above the knee".
        val d = Garments.dims(g2)
        val placed = Pieces.setTopFrom(p, d, Landmark.KNEE, 2f)
        assertEquals(2f, Pieces.topFrom(placed, d, Landmark.KNEE), 0.01f)
        assertEquals(d.kneeLine - 2f, Pieces.bounds(placed).minY, 0.01f)
        // Hardware moves with it.
        assertEquals(p.hardware.first().y + (Pieces.bounds(placed).minY - Pieces.bounds(p).minY), placed.hardware.first().y, 0.01f)
        // Shorter, keeping the top.
        val short = Pieces.setHeight(placed, 5f)
        assertEquals(5f, Pieces.bounds(short).height, 0.01f)
        assertEquals(Pieces.bounds(placed).minY, Pieces.bounds(short).minY, 0.01f)
        // Reorder and hit-testing respect hidden and locked layers.
        val up = Pieces.reorder(g2, GarmentSide.FRONT, patch, 1)
        assertEquals(listOf(knee, patch), up.front.pieces.map { it.id })
        val at = Pieces.bounds(p).centre
        assertEquals(patch, Pieces.pieceAt(g1.front, at)?.id)
        val hidden = Pieces.update(g1, GarmentSide.FRONT, patch) { it.copy(hidden = true) }
        assertNull(Pieces.pieceAt(hidden.front, at))
        assertTrue(Pieces.remove(g2, GarmentSide.FRONT, patch).front.pieces.none { it.id == patch })
    }

    @Test
    fun doubleKneeSitsOnTheSeamsAndTakesAnAngledBottom() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.KNEE)
        val k = g.front.pieces.single { it.id == id }
        assertTrue(k.mirror)
        assertEquals(2, Pieces.outlines(k).size)
        val d = Garments.dims(g)
        val seams = Garments.legSeams(d)
        k.pts().forEach { pt -> assertTrue(seams.take(2).any { abs(Garments.xAt(it, pt.y) - pt.x) < 0.01f }) }
        // Add a point in the middle of the bottom edge and drop it: an angled bottom.
        val b = Pieces.bounds(k)
        val withPoint = Pieces.insertPoint(k, Pt(b.centre.x, b.maxY + 0.1f), 0.5f)
        assertNotNull(withPoint)
        assertEquals(k.pts().size + 1, withPoint!!.pts().size)
        val i = Pieces.nearestVertex(withPoint, Pt(b.centre.x, b.maxY), 0.3f)!!
        val angled = Pieces.movePoint(withPoint, i, Pt(b.centre.x, b.maxY + 2f))
        assertEquals(b.maxY + 2f, Pieces.bounds(angled).maxY, 0.01f)
        assertEquals(k.pts().size, Pieces.removePoint(angled, i).pts().size)
        // Taller keeps the sides on the seams.
        val taller = Pieces.setHeight(k, 12f, d)
        taller.pts().forEach { pt -> assertTrue(seams.take(2).any { abs(Garments.xAt(it, pt.y) - pt.x) < 0.01f }) }
        // The classic carpenter knee: from just under the crotch to below the knee.
        assertEquals(d.rise - 1f, b.minY, 0.01f)
        assertTrue(b.maxY > d.kneeLine + 3f)
        assertTrue(Pieces.isPlainKnee(k, d))
        // Shortened from the bottom it is rebuilt seam to seam, so it still hugs the leg.
        val short = Pieces.stretch(k, Side4.BOTTOM, d.kneeLine, d)
        assertEquals(d.kneeLine, Pieces.bounds(short).maxY, 0.01f)
        assertTrue(Pieces.isPlainKnee(short, d))
        // Split into segments, both still on the seams and stacked.
        val (split, bottomId) = Pieces.split(g, GarmentSide.FRONT, id, d.kneeLine)
        assertNotNull(bottomId)
        val (top, bottom) = split.front.pieces
        assertEquals(d.kneeLine, Pieces.bounds(top).maxY, 0.01f)
        assertEquals(d.kneeLine, Pieces.bounds(bottom).minY, 0.01f)
        assertTrue(Pieces.isPlainKnee(top, d))
        assertTrue(Pieces.isPlainKnee(bottom, d))
        assertTrue(bottom.mirror)
    }

    @Test
    fun roundPanelsStayRoundUntilUnlocked() {
        val (g, id) = Pieces.addRound(jean, GarmentSide.FRONT)
        val c = g.front.pieces.single { it.id == id }
        assertTrue(c.round && c.keepRatio)
        val b = Pieces.bounds(c)
        assertEquals(b.width, b.height, 0.01f)
        // Dragging one side grows it both ways.
        val big = Pieces.bounds(Pieces.stretch(c, Side4.RIGHT, b.maxX + 2f))
        assertEquals(big.width, big.height, 0.02f)
        assertEquals(Pieces.bounds(Pieces.setWidth(c, 8f)).height, 8f, 0.02f)
        // Unlocked, it stretches into an oval.
        val oval = Pieces.bounds(Pieces.stretch(c.copy(keepRatio = false), Side4.BOTTOM, b.maxY + 3f))
        assertEquals(b.width, oval.width, 0.01f)
        assertEquals(b.height + 3f, oval.height, 0.01f)
        // A rectangle panel becomes a circle and back.
        val (g2, rid) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PANEL)
        val rect = g2.front.pieces.single { it.id == rid }
        val round = Pieces.setShape(rect, true)
        assertTrue(round.round)
        assertEquals(Pieces.bounds(round).width, Pieces.bounds(round).height, 0.01f)
        assertEquals(4, Pieces.setShape(round, false).pts().size)
        // Each piece only takes what suits it: round panels have no opening or hardware, pockets no blanket edge.
        assertEquals(listOf(Side4.NONE), Pieces.openings(c))
        assertEquals(Side4.NONE, Pieces.opening(c.copy(opening = Side4.TOP)))
        assertTrue(Pieces.toggleHardware(c, Pt(b.maxX, b.centre.y), DotKind.RIVET, 0.6f).hardware.isEmpty())
        assertTrue(Pieces.takesBlanket(c))
        val (g3, pid) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PATCH)
        val pocket = g3.front.pieces.single { it.id == pid }
        assertEquals(Side4.TOP, Pieces.opening(pocket))
        assertFalse(Pieces.takesBlanket(pocket))
        // Old sashiko patches and knee patches aren't offered any more.
        assertTrue(PieceKind.entries.filter { it.inMenu }.none { it == PieceKind.SASHIKO || it == PieceKind.KNEE_PATCH })
    }

    @Test
    fun sidesStretchAndPatternsScale() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PANEL)
        val p = g.front.pieces.single { it.id == id }
        val b = Pieces.bounds(p)
        val longer = Pieces.stretch(p, com.boro.notes.garment.Side4.BOTTOM, b.maxY + 2f)
        assertEquals(b.height + 2f, Pieces.bounds(longer).height, 0.01f)
        assertEquals(b.minY, Pieces.bounds(longer).minY, 0.01f)
        val wider = Pieces.stretch(p, com.boro.notes.garment.Side4.LEFT, b.minX - 1f)
        assertEquals(b.width + 1f, Pieces.bounds(wider).width, 0.01f)
        assertEquals(b.maxX, Pieces.bounds(wider).maxX, 0.01f)
        // Never inside out.
        assertTrue(Pieces.bounds(Pieces.stretch(p, com.boro.notes.garment.Side4.TOP, b.maxY + 5f)).height >= 0.5f - 0.01f)
        // A double knee has no side handles (its sides sit on the seams).
        val (g2, k) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.KNEE)
        assertEquals(2, Pieces.sideHandles(g2.front.pieces.single { it.id == k }).size)
        // Patterns start at their own spacing and scale from there.
        val sashiko = Pieces.setPattern(p, Pattern.JUJI)
        assertEquals(Pattern.JUJI.spacing, sashiko.spacing, 0.001f)
        val large = Pieces.setScale(sashiko, com.boro.notes.garment.PatternScale.L)
        assertEquals(Pattern.JUJI.spacing * 1.5f, large.spacing, 0.001f)
        assertEquals(com.boro.notes.garment.PatternScale.L, Pieces.scaleOf(large))
    }

    @Test
    fun draggedPointsSquareUpAndSnapToSeams() {
        val d = Garments.dims(jean)
        val y = d.kneeLine - 4f
        // Nearly level with its neighbour: made level.
        val n = Pt(5f, y)
        val p = Pieces.snapPoint(Pt(8f, y + 0.2f), listOf(n), jean, 0.3f)
        assertEquals(y, p.y, 0.01f)
        // Near the outseam: put on it.
        val out = Garments.legSeams(d)[0]
        val onSeam = Pieces.snapPoint(Pt(Garments.xAt(out, y) + 0.2f, y), emptyList(), jean, 0.4f)
        assertEquals(Garments.xAt(out, onSeam.y), onSeam.x, 0.02f)
    }

    @Test
    fun hardwareSnapsToCornersAndEdges() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PANEL)
        val p = g.front.pieces.single { it.id == id }.copy(hardware = emptyList())
        val b = Pieces.bounds(p)
        val corner = Pieces.toggleHardware(p, Pt(b.maxX + 0.1f, b.maxY + 0.1f), DotKind.RIVET, 0.6f)
        val r = corner.hardware.single()
        assertTrue(r.x < b.maxX && r.x > b.maxX - 0.6f && r.y < b.maxY && r.y > b.maxY - 0.6f)
        val edge = Pieces.toggleHardware(p, Pt(b.centre.x, b.minY - 0.2f), DotKind.SNAP, 0.6f)
        assertEquals(b.minY + 0.3f, edge.hardware.single().y, 0.01f)
        assertEquals(b.centre.x, edge.hardware.single().x, 0.01f)
        // Tapping it again takes it off.
        assertTrue(Pieces.toggleHardware(edge, Pt(edge.hardware.single().x, edge.hardware.single().y), DotKind.SNAP, 0.6f).hardware.isEmpty())
    }

    @Test
    fun stitchingOpeningsAndPatterns() {
        val sq = listOf(Pt(0f, 0f), Pt(4f, 0f), Pt(4f, 4f), Pt(0f, 4f))
        val inner = Pieces.inset(sq, 0.5f)
        assertEquals(Pt(0.5f, 0.5f), inner[0])
        assertEquals(Pt(3.5f, 3.5f), inner[2])
        // Same inwards whichever way round the outline runs.
        assertEquals(Pt(0.5f, 0.5f), Pieces.inset(sq.reversed(), 0.5f).first { it.x < 1f && it.y < 1f })
        assertEquals(4, Pieces.openingBand(sq, Pieces.edgeFacing(sq, Side4.TOP)).size)
        assertTrue(Pieces.blanketTicks(sq).size >= 40)
        Pattern.entries.filter { it != Pattern.NONE }.forEach { assertTrue(it.name, Pieces.patternLines(sq, it, 1f).isNotEmpty()) }
        assertTrue(Pieces.patternLines(sq, Pattern.NONE, 1f).isEmpty())
        // However fine the spacing, the stitch count stays bounded.
        val big = listOf(Pt(0f, 0f), Pt(40f, 0f), Pt(40f, 40f), Pt(0f, 40f))
        assertTrue(Pieces.patternLines(big, Pattern.JUJI, 0.2f).size <= 6000)
    }

    @Test
    fun baseFillsFollowPanelsAndPiecesSplitThem() {
        val d = Garments.dims(jean)
        val at = Pt(5f, d.rise + 3f)
        val panel = Garments.panel(jean, GarmentSide.FRONT, at)
        assertNotNull(panel)
        val filled = Garments.fill(jean, GarmentSide.FRONT, at, 2)
        assertEquals(1, filled.front.fills.size)
        assertEquals(4, Garments.fill(filled, GarmentSide.FRONT, at, 4).front.fills.single().fabric)
        assertTrue(Garments.unfill(filled, GarmentSide.FRONT, at).front.fills.isEmpty())
        assertEquals(jean, Garments.fill(jean, GarmentSide.FRONT, Pt(40f, 40f), 2))
        // A double knee across the leg makes the panel above it smaller.
        val (withKnee, _) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.KNEE)
        val smaller = Garments.panel(withKnee, GarmentSide.FRONT, Pt(5f, d.rise + 3f))!!
        val area = { p: List<Pt> -> abs(p.indices.sumOf { i -> val a = p[i]; val b = p[(i + 1) % p.size]; (a.x * b.y - b.x * a.y).toDouble() }) / 2 }
        assertTrue(area(smaller) < area(panel!!) * 0.8)
    }

    @Test
    fun doubleKneeShowsOnlyItsCorners() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.KNEE)
        val d = Garments.dims(g)
        val knee = g.front.pieces.first { it.id == id }
        assertTrue(knee.pts().size > 6)
        val handles = Pieces.handles(knee, d)
        assertEquals(4, handles.size)
        val b = Pieces.bounds(knee)
        handles.forEach { i -> val y = knee.pts()[i].y; assertTrue(abs(y - b.minY) < 0.01f || abs(y - b.maxY) < 0.01f) }
        // A side point can't be grabbed; a corner can.
        val side = knee.pts().first { it.y > b.minY + 2f && it.y < b.maxY - 2f }
        assertNull(Pieces.nearestVertex(knee, side, 0.3f, d))
        assertNotNull(Pieces.nearestVertex(knee, knee.pts()[0], 0.3f, d))
        // Other pieces keep every point.
        val patch = Pieces.make(PieceKind.PATCH, jean, "x")
        assertEquals(4, Pieces.handles(patch, d).size)
    }

    @Test
    fun marksSnapToEdgesAndMoveWithTheirPiece() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.PATCH)
        val patch = g.front.pieces.first { it.id == id }
        val b = Pieces.bounds(patch)
        val drawing = Garments.draw(g, GarmentSide.FRONT)
        val targets = Marks.targets(drawing, g.front)
        val corners = Marks.corners(targets)
        // A point near a corner lands on it; near an edge, on the edge.
        val c = Marks.snap(Pt(b.minX + 0.1f, b.minY + 0.1f), targets, 0.3f, corners)!!
        assertTrue(c.corner)
        assertEquals(b.minX, c.at.x, 0.01f)
        val e = Marks.snap(Pt(b.minX + 2f, b.minY + 0.15f), targets, 0.3f, corners)!!
        assertEquals(b.minY, e.at.y, 0.01f)
        // A line drawn across the pocket, a touch off level and short of the far side, ends level on that side.
        val start = Pt(b.minX, b.minY + 2f)
        val end = Marks.lineEnd(start, Pt(b.maxX - 0.15f, b.minY + 2.1f), targets, Pt(0f, 1f), 0.3f, corners)
        assertEquals(b.maxX, end.x, 0.02f)
        assertEquals(start.y, end.y, 0.01f)
        // Drawn on the pocket, it belongs to the pocket and moves with it.
        val line = Mark(Pieces.flat(listOf(start, end)), MarkStyle.DOTS)
        val g2 = Marks.add(g, GarmentSide.FRONT, line)
        assertTrue(g2.front.marks.isEmpty())
        val p2 = g2.front.pieces.first { it.id == id }
        assertEquals(1, p2.marks.size)
        val movedPiece = Pieces.move(p2, 1f, 2f)
        assertEquals(start.x + 1f, movedPiece.marks[0].pts()[0].x, 0.001f)
        assertEquals(start.y + 2f, movedPiece.marks[0].pts()[0].y, 0.001f)
        // Off every piece (e.g. on a front pocket line) it sits on the base, and can mirror.
        val pocket = drawing.lines.filter { it.kind == LineKind.SEAM }.first { l -> l.pts.size > 10 && l.pts.all { it.x > 0 } }
        val onPocket = Marks.snap(pocket.pts[5] + Pt(0.1f, 0f), targets, 0.3f, corners)!!
        assertTrue(onPocket.at.dist(pocket.pts[5]) < 0.15f)
        val g3 = Marks.add(g2, GarmentSide.FRONT, Mark(Pieces.flat(listOf(onPocket.at)), mirror = true))
        assertEquals(1, g3.front.marks.size)
        assertEquals(2, Marks.all(g3.front.marks).size)
        // JSON keeps them; rubbing out takes the nearest away.
        assertEquals(g3, Garments.decode(Garments.encode(g3)))
        val g4 = Marks.removeNear(g3, GarmentSide.FRONT, Pt(-onPocket.at.x, onPocket.at.y), 0.3f)
        assertTrue(g4.front.marks.isEmpty())
        val g5 = Marks.removeNear(g4, GarmentSide.FRONT, Pt((start.x + end.x) / 2, start.y + 0.1f), 0.3f)
        assertTrue(g5.front.pieces.first { it.id == id }.marks.isEmpty())
        // Old designs with no marks still read.
        assertEquals(jean, Garments.decode(Garments.encode(jean).replace(",\"marks\":[]", "")))
    }

    @Test
    fun pointsCanBeAddedToAnyPreset() {
        val (g, id) = Pieces.add(jean, GarmentSide.FRONT, PieceKind.KNEE)
        val d = Garments.dims(g)
        val knee = g.front.pieces.first { it.id == id }
        val b = Pieces.bounds(knee)
        // A point added on the knee's side shows and can be grabbed, though it sits on the seam.
        val side = knee.pts().first { it.y > b.minY + 3f && it.y < b.maxY - 3f && it.x > b.centre.x }
        val tapAt = Pt(side.x, side.y + 0.37f)
        val withPoint = Pieces.insertPoint(knee, tapAt, 0.5f)!!
        assertEquals(5, Pieces.handles(withPoint, d).size)
        assertFalse(Pieces.isPlainKnee(withPoint, d))
        val i = Pieces.nearestVertex(withPoint, tapAt, 0.3f, d)!!
        // Dragged inwards it leaves the seam; the sides either side still follow the seam.
        val moved = Pieces.movePoint(withPoint, i, Pt(tapAt.x - 1f, tapAt.y), d)
        assertEquals(5, Pieces.handles(moved, d).size)
        assertTrue(moved.pts().size > 10)
        // Stretching keeps the added point and doesn't spread dots up the sides.
        val longer = Pieces.stretch(moved, Side4.BOTTOM, b.maxY + 2f, d)
        assertEquals(5, Pieces.handles(longer, d).size)
        assertEquals(b.maxY + 2f, Pieces.bounds(longer).maxY, 0.01f)
        // Dragging a corner down the seam keeps the side on the seam, with only the corners showing.
        val corner = Pieces.handles(knee, d).first { knee.pts()[it].y > b.maxY - 0.01f }
        val seams = Garments.legSeams(d)
        val cy = b.maxY + 1f
        val target = knee.pts()[corner].let { c -> Pt(Garments.xAt(seams.minBy { s -> abs(Garments.xAt(s, c.y) - c.x) }, cy), cy) }
        val dragged = Pieces.movePoint(knee, corner, target, d)
        assertEquals(4, Pieces.handles(dragged, d).size)
        // Every other preset takes a point on any edge.
        listOf(PieceKind.PATCH, PieceKind.PANEL).forEach { k ->
            val p = Pieces.make(k, jean, "x")
            val e = p.pts()
            val mid = Pt((e[0].x + e[1].x) / 2, (e[0].y + e[1].y) / 2)
            assertEquals(e.size + 1, Pieces.insertPoint(p, mid, 0.3f)!!.pts().size)
        }
        val round = Pieces.makeRound(jean, "r")
        assertEquals(round.pts().size + 1, Pieces.insertPoint(round, round.pts()[0], 0.3f)!!.pts().size)
    }

    private val upper = Profile("u", "Me", mapOf("chest" to 40f, "shoulder" to 18f, "backLength" to 18f, "armLength" to 25f, "bicep" to 13f, "wrist" to 7f, "neck" to 15.5f))
    private val tops = GarmentKind.entries.filter { it.top }

    @Test
    fun everyTopIsGeneratedFromTheUpperBody() {
        assertEquals(6, tops.size)
        for (k in tops) {
            val g = Garments.create(k, Fit.STRAIGHT, upper)
            assertEquals(Fit.BASIC, g.fit)
            val d = Garments.dims(g)
            assertEquals(k, d.kind)
            assertTrue("$k chest has ease", d.chest > 20f)
            assertTrue("$k chest line above the hem", d.chestLine < d.length)
            for (side in GarmentSide.entries) {
                val dr = Garments.draw(g, side)
                val outline = dr.lines.single { it.kind == LineKind.OUTLINE }
                val xs = outline.pts.map { it.x }
                // Symmetric, and the hem's middle is at the body length (a long sleeve may hang lower).
                assertEquals("$k $side", xs.max(), -xs.min(), 0.01f)
                assertTrue(outline.pts.any { abs(it.x) < 0.01f && abs(it.y - d.length) < 0.01f })
                assertTrue(dr.lines.any { it.kind == LineKind.GUIDE && it.label == "Chest" })
                assertTrue(dr.bounds.width > d.chest)
            }
            assertEquals(g, Garments.decode(Garments.encode(g)))
            // The sizes menu types into tweaks like the jeans do.
            Garments.sizes(k).forEach { s ->
                val v = d.get(s.key)
                val t = Garments.setSize(g, s.key, v - 0.5f)
                assertEquals("$k ${s.key}", v - 0.5f, Garments.dims(t).get(s.key), 0.01f)
            }
            assertTrue(Garments.featureToggles(k).isNotEmpty())
            assertEquals(Landmark.CHEST, Garments.mainLandmark(k))
        }
        // Sleeves: long ones reach past the wrist, short ones don't; the vest has none.
        val shirt = Garments.dims(Garments.create(GarmentKind.SHIRT_LONG, Fit.BASIC, upper))
        val short = Garments.dims(Garments.create(GarmentKind.SHIRT_SHORT, Fit.BASIC, upper))
        val vest = Garments.dims(Garments.create(GarmentKind.CHORE_VEST, Fit.BASIC, upper))
        assertTrue(shirt.sleeve > 24f && short.sleeve < 12f)
        assertTrue(Garments.sizes(GarmentKind.CHORE_VEST).none { it.key == "sleeve" })
        assertEquals(0f, vest.sleeve, 0f)
        // A cropped type one is shorter than a Detroit, which is shorter than a shirt.
        val type1 = Garments.dims(Garments.create(GarmentKind.TYPE_ONE, Fit.BASIC, upper))
        val detroit = Garments.dims(Garments.create(GarmentKind.DETROIT, Fit.BASIC, upper))
        assertTrue(type1.length < detroit.length && detroit.length < shirt.length)
    }

    @Test
    fun topsSurviveSillyTypedSizes() {
        for (k in tops) for (v in listOf(0f, 1f, 3f, 100f)) {
            var g = Garments.create(k, Fit.BASIC, upper)
            Garments.sizes(k).forEach { g = Garments.setSize(g, it.key, v) }
            GarmentSide.entries.forEach { Garments.draw(g, it) }
            Pieces.add(g, GarmentSide.FRONT, PieceKind.PATCH)
            Pieces.addRound(g, GarmentSide.FRONT)
        }
    }

    @Test
    fun topsTakePiecesAndFeatures() {
        val shirt = Garments.create(GarmentKind.SHIRT_LONG, Fit.BASIC, upper)
        val d = Garments.dims(shirt)
        // A patch pocket lands on the chest, on the body.
        val (g1, id) = Pieces.add(shirt, GarmentSide.FRONT, PieceKind.PATCH)
        val pocket = g1.front.pieces.single { it.id == id }
        val b = Pieces.bounds(pocket)
        assertTrue(b.minY < d.chestLine && b.maxY > d.chestLine - 1f)
        assertTrue(b.minX > d.neck / 2 - 0.5f && b.maxX < d.chest / 2)
        assertEquals(Side4.TOP, pocket.opening)
        // Placed by number from the chest line.
        val placed = Pieces.setTopFrom(pocket, d, Landmark.CHEST, 3f)
        assertEquals(3f, Pieces.topFrom(placed, d, Landmark.CHEST), 0.01f)
        // Elbow patches go on both long sleeves, outside the body; not on short sleeves or a vest.
        val (g2, eid) = Pieces.addElbow(shirt, GarmentSide.FRONT)!!
        val elbow = g2.front.pieces.single { it.id == eid }
        assertTrue(elbow.mirror)
        assertTrue(Pieces.bounds(elbow).centre.x > d.chest / 2)
        assertNull(Pieces.addElbow(Garments.create(GarmentKind.SHIRT_SHORT, Fit.BASIC, upper), GarmentSide.FRONT))
        assertNull(Pieces.addElbow(Garments.create(GarmentKind.CHORE_VEST, Fit.BASIC, upper), GarmentSide.FRONT))
        // A dragged point snaps onto the side seam.
        val sideX = Garments.xAt(Garments.seams(d).first(), d.waistLine)
        val snapped = Pieces.snapPoint(Pt(sideX - 0.2f, d.waistLine), emptyList(), shirt, 0.5f)
        assertEquals(sideX, snapped.x, 0.05f)
        // Features change the drawing: no pocket, no dots on the front but the buttons.
        val front = Garments.draw(shirt, GarmentSide.FRONT)
        val plain = Garments.draw(shirt.copy(features = shirt.features.copy(chestPocket = false)), GarmentSide.FRONT)
        assertTrue(plain.lines.size < front.lines.size)
        val hoodie = Garments.create(GarmentKind.HOODIE, Fit.BASIC, upper)
        val hooded = Garments.draw(hoodie, GarmentSide.FRONT).bounds
        val bare = Garments.draw(hoodie.copy(features = hoodie.features.copy(hood = false)), GarmentSide.FRONT).bounds
        assertTrue(hooded.minY < bare.minY - 5f)
        // Base fills work on a top's panels: the hoodie's kangaroo pocket is its own panel.
        val kd = Garments.dims(hoodie)
        val inPocket = Pt(0f, kd.length - 2.5f - 3f)
        val panel = Garments.panel(hoodie, GarmentSide.FRONT, inPocket)
        assertNotNull(panel)
        assertTrue(Pieces.bounds(panel!!).height < 9f)
    }

    @Test
    fun fillsTakeYourOwnColourAndTexture() {
        // Hex in and out, short forms, rubbish rejected.
        assertEquals(0xFF1E2A47, com.boro.notes.studio.parseHex("#1e2a47"))
        assertEquals(0xFFAABBCC, com.boro.notes.studio.parseHex("abc"))
        assertNull(com.boro.notes.studio.parseHex("#12345"))
        assertNull(com.boro.notes.studio.parseHex("#zzzzzz"))
        assertEquals("#1E2A47", com.boro.notes.studio.hex(0xFF1E2A47))
        // Lots of distinct swatches, all opaque.
        val sw = com.boro.notes.studio.SWATCHES
        assertTrue(sw.size >= 80)
        assertTrue(sw.distinct().size > sw.size - 4)
        assertTrue(sw.all { it ushr 24 == 0xFFL })
        // A custom colour replaces the fabric's (and its stripe); the texture is kept.
        val hickory = com.boro.notes.studio.cloth(5, 0xFF990000, com.boro.notes.studio.Weave.CORDUROY)!!
        assertEquals(0xFF990000, hickory.base)
        assertNull(hickory.stripe)
        assertEquals(com.boro.notes.studio.Weave.CORDUROY, hickory.weave)
        assertEquals(com.boro.notes.studio.FABRICS[5].stripe, com.boro.notes.studio.cloth(5)!!.stripe)
        assertNull(com.boro.notes.studio.cloth(null))
        // Panels and pieces keep it, through JSON.
        val at = Pt(-6f, 30f)
        val filled = Garments.fill(jean, GarmentSide.FRONT, at, 1, 0xFF336699, com.boro.notes.studio.Weave.KNIT)
        val seed = filled.front.fills.single()
        assertEquals(0xFF336699, seed.cloth!!.base)
        assertEquals(com.boro.notes.studio.Weave.KNIT, seed.cloth!!.weave)
        val (g2, id) = Pieces.add(filled, GarmentSide.FRONT, PieceKind.PATCH)
        val g3 = Pieces.update(g2, GarmentSide.FRONT, id) { it.copy(colour = 0xFFFFCC00, weave = com.boro.notes.studio.Weave.RIPSTOP) }
        val back = Garments.decode(Garments.encode(g3))!!
        assertEquals(g3, back)
        assertEquals(0xFFFFCC00, back.front.pieces.single().cloth!!.base)
        // A hoodie starts out as knit; older garments with no colour still decode.
        assertEquals(com.boro.notes.studio.Weave.KNIT, Garments.create(GarmentKind.HOODIE, Fit.BASIC, null, 0).cloth!!.weave)
        assertNull(Garments.create(GarmentKind.JEAN, Fit.SLIM, null).cloth)
        // A zip is a mark style, so it snaps and moves like the others.
        val zipped = Marks.add(jean, GarmentSide.FRONT, Mark(listOf(1f, 3f, 1f, 8f), MarkStyle.ZIP))
        assertEquals(MarkStyle.ZIP, Garments.decode(Garments.encode(zipped))!!.front.marks.single().style)
    }
}

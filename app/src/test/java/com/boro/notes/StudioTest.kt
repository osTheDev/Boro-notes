package com.boro.notes

import com.boro.notes.sketch.Pt
import com.boro.notes.studio.Collage
import com.boro.notes.studio.CollageItem
import com.boro.notes.studio.CollageKind
import com.boro.notes.studio.Pad
import com.boro.notes.studio.PadShape
import com.boro.notes.studio.PadStroke
import com.boro.notes.studio.SketchPad
import com.boro.notes.studio.StudioJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sketch pad and collage model (plain Kotlin). */
class StudioTest {
    @Test
    fun mirrorFlipsAcrossTheMiddle() {
        val s = Pad.shape(PadShape.LINE, Pt(0.1f, 0.2f), Pt(0.3f, 0.4f), 0xFF000000, 4f)!!
        val m = Pad.mirror(s)
        listOf(0.9f, 0.2f, 0.7f, 0.4f).zip(m.points).forEach { (want, got) -> assertEquals(want, got, 0.0001f) }
    }

    @Test
    fun shapesCloseAndFillByTapInside() {
        val box = Pad.shape(PadShape.BOX, Pt(0.2f, 0.2f), Pt(0.6f, 0.6f), 0xFF000000, 4f)!!
        val line = Pad.shape(PadShape.LINE, Pt(0.1f, 0.1f), Pt(0.9f, 0.1f), 0xFF000000, 4f)!!
        assertTrue(box.closed)
        assertFalse(line.closed)
        val strokes = listOf(box, line)
        assertEquals(0, Pad.fillTarget(strokes, Pt(0.4f, 0.4f)))
        assertNull(Pad.fillTarget(strokes, Pt(0.8f, 0.8f)))
        assertNull(Pad.shape(PadShape.OVAL, Pt(0.5f, 0.5f), Pt(0.5f, 0.5f), 0, 4f))
    }

    @Test
    fun straightenedStrokeComesOutClean() {
        // A wobbly L: straight down then across.
        val raw = (0..40).map { Pt(0.2f + (if (it % 2 == 0) 0.002f else -0.002f), 0.2f + it * 0.01f) } +
            (1..40).map { Pt(0.2f + it * 0.01f, 0.6f + (if (it % 2 == 0) 0.002f else -0.002f)) }
        val s = Pad.stroke(raw, 0xFF000000, 4f, straighten = true)!!
        assertFalse(s.smooth)
        assertTrue("an L keeps few points, got ${s.pts().size}", s.pts().size <= 4)
        val loose = Pad.stroke(raw, 0xFF000000, 4f, straighten = false)!!
        assertTrue(loose.smooth)
    }

    @Test
    fun aTapLeavesADot() {
        val s = Pad.stroke(listOf(Pt(0.5f, 0.5f)), 0xFF000000, 4f, straighten = false)
        assertEquals(2, s!!.points.size)
    }

    @Test
    fun eraserFindsStrokesItCrosses() {
        val a = Pad.shape(PadShape.LINE, Pt(0.1f, 0.1f), Pt(0.9f, 0.1f), 0, 4f)!!
        val b = Pad.shape(PadShape.LINE, Pt(0.1f, 0.5f), Pt(0.9f, 0.5f), 0, 4f)!!
        assertEquals(setOf(1), Pad.touched(listOf(a, b), listOf(Pt(0.5f, 0.49f), Pt(0.5f, 0.51f)), 0.02f))
    }

    @Test
    fun contentRoundTrips() {
        val pad = Pad.editActive(SketchPad(photo = "a.jpg")) { listOf(Pad.shape(PadShape.BOX, Pt(0f, 0f), Pt(0.5f, 0.5f), 1, 2f)!!.copy(fill = 3)) }
        assertEquals(pad, StudioJson.pad(StudioJson.encode(pad)))
        // A sketch saved before layers opens with its strokes on Layer 1.
        val old = StudioJson.pad("""{"strokes":[{"color":1,"width":2.0,"points":[0.1,0.1,0.2,0.2]}],"photo":"b.jpg"}""")
        assertEquals(1, old.layers.size)
        assertEquals(1, old.layers[0].strokes.size)
        assertTrue(old.legacyStrokes.isEmpty())
        assertEquals("b.jpg", old.photo)
        val collage = Collage(listOf(CollageItem("x", CollageKind.TEXT, text = "Hem", rot = 4f)), paper = 0xFF000000)
        assertEquals(collage, StudioJson.collage(StudioJson.encode(collage)))
        assertNotNull(StudioJson.pad("not json"))
    }

    @Test
    fun autoLevelSnapsStraightRunsToTheAngleStep() {
        // A slightly crooked L: both legs snap square at 90°.
        val pts = listOf(Pt(0f, 0f), Pt(1f, 0.08f), Pt(1.06f, 1f))
        val out = Pad.level(pts, listOf(true, true, true), 90)
        assertEquals(0f, out[1].y, 1e-4f)
        assertEquals(out[1].x, out[2].x, 1e-4f)
        // At 45° a near-diagonal becomes a true diagonal.
        val d = Pad.level(listOf(Pt(0f, 0f), Pt(1f, 0.9f)), listOf(true, true), 45)
        assertEquals(d[1].x, d[1].y, 1e-4f)
        // Off leaves it alone.
        assertEquals(pts, Pad.level(pts, listOf(true, true, true), 0))
    }

    @Test
    fun padGrowsAndTrims() {
        val pad = Pad.editActive(SketchPad()) { listOf(com.boro.notes.studio.PadStroke(0xFF000000, 3f, listOf(0.2f, 0.3f, 0.4f, 0.5f))) }
        val left = Pad.grow(pad, com.boro.notes.studio.PadSide.LEFT, 0.5f)
        assertEquals(1.5f, left.padW, 1e-5f)
        // Growing left keeps the drawing where it was on the paper by shifting it right.
        assertEquals(0.7f, left.strokes[0].points[0], 1e-5f)
        val down = Pad.grow(pad, com.boro.notes.studio.PadSide.BOTTOM, 0.5f)
        assertEquals(pad.padH + 0.5f, down.padH, 1e-5f)
        assertEquals(0.3f, down.strokes[0].points[1], 1e-5f)
        val trimmed = Pad.trim(left)
        assertEquals(0.5f, trimmed.padW, 1e-5f)
        assertEquals(0.06f, trimmed.strokes[0].points[0], 1e-5f)
        assertEquals(0.06f, trimmed.strokes[0].points[1], 1e-5f)
    }

    @Test
    fun smudgeEraserCutsOnlyWhatItTouches() {
        val line = PadStroke(1, 2f, listOf(0f, 0.5f, 1f, 0.5f), smooth = false)
        val out = Pad.eraseArea(listOf(line), listOf(Pt(0.5f, 0.5f)), 0.05f)
        assertEquals(2, out.size)
        assertTrue(out[0].points.chunked(2).all { it[0] < 0.46f })
        assertTrue(out[1].points.chunked(2).all { it[0] > 0.54f })
        // Missing it leaves it alone.
        assertEquals(listOf(line), Pad.eraseArea(listOf(line), listOf(Pt(0.5f, 0.9f)), 0.05f))
        // Cutting a filled box's outline keeps the fill.
        val box = Pad.shape(PadShape.BOX, Pt(0.2f, 0.2f), Pt(0.6f, 0.6f), 1, 2f)!!.copy(fill = 2)
        val cut = Pad.eraseArea(listOf(box), listOf(Pt(0.4f, 0.2f)), 0.03f)
        assertTrue(cut.any { it.fill == 2 && it.closed && it.width == 0f })
        assertTrue(cut.filter { it.width > 0f }.all { !it.closed && it.fill == null })
    }

    @Test
    fun fillFindsShapesMadeOfSeveralStrokesWithSmallGaps() {
        // A pocket drawn as three strokes, with a small gap at one corner.
        val sides = listOf(
            PadStroke(1, 3f, listOf(0.2f, 0.2f, 0.2f, 0.6f, 0.6f, 0.6f), smooth = false),
            PadStroke(1, 3f, listOf(0.6f, 0.6f, 0.6f, 0.2f), smooth = false),
            PadStroke(1, 3f, listOf(0.6f, 0.2f, 0.21f, 0.2f), smooth = false),
        )
        val poly = Pad.floodFill(sides, Pt(0.4f, 0.4f), 1f, 4f / 3f)
        assertNotNull(poly)
        val xs = poly!!.map { it.x }
        val ys = poly.map { it.y }
        assertTrue("fill reaches the lines", xs.min() < 0.22f && xs.max() > 0.58f && ys.min() < 0.22f && ys.max() > 0.58f)
        assertTrue("fill stays inside", xs.min() > 0.17f && xs.max() < 0.63f)
        assertTrue(Pad.contains(poly, Pt(0.4f, 0.4f)))
        // Outside any shape, or with a gap too big to jump, there's nothing to fill.
        assertNull(Pad.floodFill(sides, Pt(0.9f, 0.9f), 1f, 4f / 3f))
        val open = listOf(PadStroke(1, 3f, listOf(0.2f, 0.2f, 0.2f, 0.6f, 0.6f, 0.6f), smooth = false))
        assertNull(Pad.floodFill(open, Pt(0.4f, 0.4f), 1f, 4f / 3f))
        // The fill tool puts the area under the lines, and a second tap recolours it.
        val pad = Pad.editActive(SketchPad()) { sides }
        val filled = Pad.fill(pad, Pt(0.4f, 0.4f), 3)
        assertEquals(4, filled.strokes.size)
        assertEquals(3, filled.strokes.first().fill)
        assertEquals(0f, filled.strokes.first().width)
        assertEquals(5, Pad.fill(filled, Pt(0.4f, 0.4f), 5).strokes.first().fill)
        assertEquals(filled, Pad.fill(filled, Pt(0.9f, 0.9f), 3))
    }

    @Test
    fun layersAddMoveAndDelete() {
        var pad = SketchPad()
        pad = Pad.editActive(pad) { listOf(PadStroke(1, 2f, listOf(0.1f, 0.1f))) }
        pad = Pad.addLayer(pad)
        assertEquals(2, pad.layers.size)
        assertEquals(1, pad.active)
        assertEquals("Layer 2", pad.activeLayer.name)
        pad = Pad.editActive(pad) { it + PadStroke(2, 2f, listOf(0.2f, 0.2f)) }
        assertEquals(1, pad.layers[1].strokes.size)
        assertEquals(2, pad.strokes.size)
        pad = Pad.moveLayer(pad, 1, up = false)
        assertEquals("Layer 2", pad.layers[0].name)
        assertEquals(0, pad.active)
        pad = Pad.updateLayer(pad, 1) { it.copy(alpha = 0.25f, visible = false) }
        assertFalse(pad.layers[1].visible)
        pad = Pad.deleteLayer(pad, 0)
        assertEquals(listOf("Layer 1"), pad.layers.map { it.name })
        assertEquals(0, pad.active)
        assertEquals(pad, Pad.deleteLayer(pad, 0))
        // Drawing on a hidden layer shows it again.
        assertTrue(Pad.editActive(pad) { it }.layers[0].visible)
    }

    @Test
    fun boardSnapsTurnsTiesYarnAndLaysOutAMosaic() {
        assertEquals(90f, com.boro.notes.studio.Board.snapTurn(86f), 0f)
        assertEquals(-180f, com.boro.notes.studio.Board.snapTurn(-176.5f), 0f)
        assertEquals(30f, com.boro.notes.studio.Board.snapTurn(30f), 0f)

        val photos = (1..5).map { CollageItem("p$it", CollageKind.PHOTO, ref = "$it.jpg", x = it * 0.3f) }
        val note = CollageItem("n", CollageKind.TEXT, text = "Pocket idea")
        var c = Collage(photos + note)
        c = com.boro.notes.studio.Board.setMosaic(c, true)
        c = c.copy(mosaic = c.mosaic.copy(columns = 2, gap = 0.1f, w = 1.1f, x = 0f, y = 0f))
        val slots = com.boro.notes.studio.Board.mosaicSlots(c)
        assertEquals(5, slots.size)
        assertEquals(0.5f, slots.getValue("p1").w, 1e-5f)
        assertEquals(0.6f, slots.getValue("p2").x, 1e-5f)
        assertEquals(0.6f, slots.getValue("p3").y, 1e-5f)
        assertFalse("n" in slots)
        // Turning it off leaves the photos where the grid put them.
        val off = com.boro.notes.studio.Board.setMosaic(c, false)
        assertEquals(0.6f, off.items.first { it.id == "p2" }.x, 1e-5f)
        assertTrue(off.items.none { it.inMosaic })

        c = com.boro.notes.studio.Board.toggleLink(c, "p1", "n")
        assertEquals(1, c.links.size)
        assertEquals(c, com.boro.notes.studio.Board.toggleLink(c, "n", "n"))
        assertEquals(0, com.boro.notes.studio.Board.toggleLink(c, "n", "p1").links.size)
        val gone = com.boro.notes.studio.Board.remove(c, "n")
        assertTrue(gone.links.isEmpty())
        assertEquals(c, StudioJson.collage(StudioJson.encode(c)))
        val pinned = c.copy(items = c.items.map { if (it.id == "p1") it.copy(pins = listOf(com.boro.notes.studio.CollagePin(0.3f, 0.6f, "Bar tack"))) else it })
        assertEquals(pinned, StudioJson.collage(StudioJson.encode(pinned)))
        // Old collages (no yarn, no mosaic) still open.
        assertEquals(1, StudioJson.collage("""{"items":[{"id":"a","kind":"TEXT"}]}""").items.size)
    }

    @Test
    fun penMarksThinOutDrawArrowsAndRubOut() {
        val B = com.boro.notes.studio.Board
        // A slow finger: many points 0.001 apart along a line, kept about every 0.004.
        val raw = (0..100).map { Pt(0.1f + it * 0.001f, 0.2f) }
        val mark = B.penMark(raw, 0xFFC62828, 2.5f, arrow = true)!!
        assertTrue(mark.points.size / 2 in 20..30)
        assertEquals(0.2f, mark.points[mark.points.size - 2], 1e-5f) // keeps the real end
        assertNull(B.penMark(listOf(Pt(0f, 0f)), 0, 1f, false))

        // Arrow pointing right: tip at the end, barbs behind it, one above and one below.
        val head = B.arrowHead(mark.points, 0.03f)!!
        assertEquals(0.2f, head[2], 1e-5f)
        assertTrue(head[0] < 0.2f && head[4] < 0.2f)
        assertTrue((head[1] - 0.2f) * (head[5] - 0.2f) < 0f)
        assertNull(B.arrowHead(listOf(0.1f, 0.1f), 0.03f))

        val c = Collage(marks = listOf(mark, mark.copy(points = listOf(0.5f, 0.5f, 0.6f, 0.6f))))
        assertFalse(c.isEmpty)
        // Rubbing on the line takes only that mark; rubbing far away changes nothing.
        assertEquals(1, B.eraseMarks(c, 0.15f, 0.201f, 0.005f).marks.size)
        assertEquals(c, B.eraseMarks(c, 0.9f, 0.9f, 0.005f))
        // Marks count toward the board's size for thumbnails, and survive saving.
        val far = Collage(marks = listOf(mark.copy(points = listOf(1.5f, 2f, 1.6f, 2.2f))))
        assertTrue(B.bounds(far).h >= 2.2f)
        val styled = c.copy(grid = 2, oldPrint = true)
        assertEquals(styled, StudioJson.collage(StudioJson.encode(styled)))
        // Older boards open with the desk's grid and plain photos.
        val old = StudioJson.collage("""{"items":[{"id":"a","kind":"TEXT"}]}""")
        assertNull(old.grid)
        assertFalse(old.oldPrint)
    }

    @Test
    fun eraserSmudgesPenButTakesArrowsAndYarnWhole() {
        val B = com.boro.notes.studio.Board
        val pen = com.boro.notes.studio.BoardMark((0..20).flatMap { listOf(0.1f + it * 0.02f, 0.5f) })
        val arrow = com.boro.notes.studio.BoardMark(listOf(0.1f, 0.8f, 0.5f, 0.8f), arrow = true)
        var c = Collage(
            items = listOf(CollageItem("a", CollageKind.TEXT, x = 0f, y = 0f, w = 0.2f), CollageItem("b", CollageKind.TEXT, x = 0.8f, y = 0f, w = 0.2f)),
            marks = listOf(pen, arrow),
        )
        c = B.toggleLink(c, "a", "b")
        // Rubbing the middle of the pen line splits it in two; the arrow stays.
        val smudged = B.rub(c, 0.3f, 0.5f, 0.03f)
        assertEquals(3, smudged.marks.size)
        assertTrue(smudged.marks.any { it.arrow })
        // Touching the arrow anywhere takes it all.
        assertTrue(B.rub(c, 0.45f, 0.81f, 0.02f).marks.none { it.arrow })
        // The yarn sags between the two pins; rubbing its middle cuts it.
        val mid = B.yarn(c, c.links.single())!![12]
        assertTrue(mid.y > 0.012f)
        assertTrue(B.rub(c, mid.x, mid.y, 0.01f).links.isEmpty())
        assertEquals(c, B.rub(c, 0.5f, 0.3f, 0.01f))
        // Double-tap finders.
        assertEquals(0, B.linkAt(c, mid.x, mid.y, 0.01f))
        assertEquals(1, B.markAt(c, 0.3f, 0.8f, 0.01f))
        assertNull(B.markAt(c, 0.3f, 0.65f, 0.01f))
        val moved = B.moveMark(c, 1, 0.1f, -0.1f)
        assertEquals(0.2f, moved.marks[1].points[0], 1e-5f)
        assertEquals(0.7f, moved.marks[1].points[1], 1e-5f)
    }

    @Test
    fun straightenedArrowsAndLoops() {
        val B = com.boro.notes.studio.Board
        // A wobbly finger line becomes a clean straight arrow.
        val wobbly = (0..40).map { Pt(0.1f + it * 0.01f, 0.3f + if (it % 2 == 0) 0.002f else -0.002f) }
        val arrow = B.penMark(wobbly, 0xFFC62828, 2.5f, arrow = true, straighten = true, scale = 24f)!!
        assertFalse(arrow.smooth)
        assertTrue(arrow.arrow)
        arrow.pts().forEach { assertEquals(0.3f, it.y, 0.01f) }
        // A loop around something closes (and drops its arrow head).
        val loop = (0..60).map { i ->
            val a = i / 60.0 * 2 * Math.PI
            Pt(0.5f + 0.2f * kotlin.math.cos(a).toFloat(), 0.5f + 0.15f * kotlin.math.sin(a).toFloat())
        }
        val circle = B.penMark(loop, 0xFFC62828, 2.5f, arrow = true, straighten = true, scale = 24f)!!
        assertTrue(circle.closed)
        assertFalse(circle.arrow)
    }

    @Test
    fun itemsAreFoundUnderAFingerEvenWhenTurned() {
        val B = com.boro.notes.studio.Board
        val c = Collage(
            items = listOf(
                CollageItem("under", CollageKind.TEXT, x = 0f, y = 0f, w = 0.5f),
                CollageItem("top", CollageKind.TEXT, x = 0.3f, y = 0.3f, w = 0.4f, rot = 45f),
            ),
        )
        val heights = mapOf("under" to 0.5f, "top" to 0.1f)
        assertEquals("under", B.itemAt(c, heights, 0.1f, 0.1f))
        // The turned strip's centre is (0.5, 0.35); along its diagonal it's found, off it it isn't.
        assertEquals("top", B.itemAt(c, heights, 0.6f, 0.45f))
        assertEquals("under", B.itemAt(c, heights, 0.45f, 0.2f))
        assertNull(B.itemAt(c, heights, 0.9f, 0.9f))
        // Layer order: forward and back one step.
        assertEquals(listOf("top", "under"), B.restack(c, "under", 1).items.map { it.id })
        assertEquals(c, B.restack(c, "top", 1))
    }

    @Test
    fun photosAddInBulkAndTheViewFitsThem() {
        val B = com.boro.notes.studio.Board
        var n = 0
        val grid = com.boro.notes.studio.Mosaic(on = true, columns = 2, gap = 0f, shape = 1f, w = 0.8f)
        val c = B.addPhotos(Collage(), listOf("a.jpg", "b.jpg", "c.jpg"), 0.5f, 0.5f, grid) { "p${n++}" }
        assertTrue(c.mosaic.on)
        assertEquals(2, c.mosaic.columns)
        assertEquals(0.1f, c.mosaic.x, 1e-5f) // centred on the drop point
        val slots = B.mosaicSlots(c)
        assertEquals(3, slots.size)
        assertEquals(0.5f, slots.getValue("p2").y, 1e-5f) // third photo starts row two
        val loose = B.addPhotos(Collage(), listOf("a.jpg", "b.jpg"), 0.5f, 0.5f, null) { "q${n++}" }
        assertFalse(loose.mosaic.on)
        assertEquals(2, loose.items.size)
        assertTrue(loose.items.none { it.inMosaic })

        // Fit: everything (0.1..0.9 wide) fills a 1000 x 1000 px view with a margin, centred.
        val (zoom, pan) = B.fit(c, emptyMap(), 1000f, 1000f)
        assertEquals(0.88f / 0.8f, zoom, 1e-3f)
        assertEquals(500f, pan.x + 0.5f * 1000f * zoom, 1f)
        assertEquals(1f, B.fit(Collage(), emptyMap(), 1000f, 1000f).first, 0f)
        // Crops and note text sizes survive saving.
        val cropped = c.copy(items = c.items.map { it.copy(cropL = 0.1f, cropB = 0.7f, textSize = 1.3f) })
        assertEquals(cropped, StudioJson.collage(StudioJson.encode(cropped)))
        assertTrue(cropped.items.first().cropped)
    }

    @Test
    fun noteHandlesStretchAndKeepTheOppositeEdge() {
        val B = com.boro.notes.studio.Board
        val note = CollageItem("n", CollageKind.TEXT, text = "Potato sack duffel bag", x = 0.2f, y = 0.3f, w = 0.3f)
        val h = note.noteH
        // The right-middle handle widens it; left edge, top and height stay; text keeps its size.
        assertEquals(3, B.noteHandleAt(note, h, 0.5f, 0.3f + h / 2, 0.02f))
        val wide = B.resizeNote(note, h, 3, 0.2f, 0.05f)
        assertEquals(0.2f, wide.x, 1e-4f)
        assertEquals(0.3f, wide.y, 1e-4f)
        assertEquals(0.5f, wide.w, 1e-4f)
        assertEquals(h, wide.h, 1e-4f)
        assertEquals(0.3f, wide.textW, 1e-4f)
        // The top-left corner moves both its edges; the bottom-right stays.
        val tl = B.resizeNote(note, h, 0, -0.1f, -0.1f)
        assertEquals(0.1f, tl.x, 1e-4f)
        assertEquals(0.2f, tl.y, 1e-4f)
        assertEquals(0.5f, tl.x + tl.w, 1e-4f)
        assertEquals(0.3f + h, tl.y + tl.h, 1e-4f)
        // It never squashes past the text's height.
        assertEquals(0.2f, B.resizeNote(note, h, 5, 0f, -1f, minH = 0.2f).h, 1e-4f)
        // A turned note keeps its opposite edge's middle where it was on the board.
        val turned = note.copy(rot = 90f)
        fun leftMid(n: CollageItem): Pt {
            val (cx, cy) = n.x + n.w / 2 to n.y + n.noteH / 2
            // Left middle in the note's frame is (-w/2, 0) from the centre; turned 90° it is (0, -w/2).
            return Pt(cx, cy - n.w / 2)
        }
        val stretched = B.resizeNote(turned, h, 3, 0.2f, 0f)
        assertEquals(leftMid(turned).x, leftMid(stretched).x, 1e-4f)
        assertEquals(leftMid(turned).y, leftMid(stretched).y, 1e-4f)
        assertEquals(stretched, StudioJson.collage(StudioJson.encode(Collage(items = listOf(stretched)))).items.first())
    }

    @Test
    fun cropInPlaceKeepsThePhotoStill() {
        val B = com.boro.notes.studio.Board
        // A 2:1 photo, 0.4 wide at (0.1, 0.2): full height 0.2.
        val photo = CollageItem("p", CollageKind.PHOTO, x = 0.1f, y = 0.2f, w = 0.4f)
        // Pull the top-left corner in by 0.1 across and 0.05 down.
        val c1 = B.dragCrop(photo, 2f, 0, 0.1f, 0.05f)
        assertEquals(0.25f, c1.cropL, 1e-4f)
        assertEquals(0.25f, c1.cropT, 1e-4f)
        assertEquals(0.2f, c1.x, 1e-4f)
        assertEquals(0.25f, c1.y, 1e-4f)
        assertEquals(0.3f, c1.w, 1e-4f)
        // Sliding inside moves the photo under the frame: the frame stays, the crop shifts.
        val slid = B.dragCrop(c1, 2f, 4, 0.04f, 0f)
        assertEquals(c1.x, slid.x, 1e-6f)
        assertEquals(0.15f, slid.cropL, 1e-4f)
        // It can't slide past the photo's edge.
        assertEquals(0f, B.dragCrop(c1, 2f, 4, 1f, 0f).cropL, 1e-4f)
        // A square crop, then back to the whole photo where it started.
        val sq = B.cropShape(c1, 2f, 1f)
        assertEquals(0.5f, sq.cropR - sq.cropL, 1e-4f)
        assertEquals(1f, sq.cropB - sq.cropT, 1e-4f)
        val whole = B.cropShape(sq, 2f, null)
        assertEquals(photo.x, whole.x, 1e-4f)
        assertEquals(photo.y, whole.y, 1e-4f)
        assertEquals(photo.w, whole.w, 1e-4f)
        // Handles: corners within reach, inside is 4, outside null.
        assertEquals(2, B.cropHandleAt(photo, 0.2f, 0.5f, 0.4f, 0.02f))
        assertEquals(4, B.cropHandleAt(photo, 0.2f, 0.3f, 0.3f, 0.02f))
        assertNull(B.cropHandleAt(photo, 0.2f, 0.9f, 0.9f, 0.02f))
    }
}

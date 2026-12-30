package com.boro.notes

import com.boro.notes.notes.CheckBlock
import com.boro.notes.notes.ColumnsBlock
import com.boro.notes.notes.DividerBlock
import com.boro.notes.notes.DrawingBlock
import com.boro.notes.notes.HtmlLines
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.InkStroke
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.PaperPattern
import com.boro.notes.notes.PaperColor
import com.boro.notes.notes.Paper
import com.boro.notes.notes.PhotoCrop
import com.boro.notes.notes.Spot
import com.boro.notes.notes.TableBlock
import com.boro.notes.notes.TextBlock
import com.boro.notes.notes.TextKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteDocTest {
    @Test
    fun oldPlainNotesLoadAsText() {
        val doc = NoteDoc.load(null, "Raw selvedge\n14oz")
        val block = doc.blocks.single() as TextBlock
        assertEquals("Raw selvedge\n14oz", block.text)
        assertEquals("Raw selvedge\n14oz", doc.plainText())
        assertEquals(doc.blocks.size, NoteDoc.load("not json", "x").blocks.size)
    }

    @Test
    fun everyBlockTypeSurvivesSaving() {
        val doc = NoteDoc(
            listOf(
                TextBlock("a", "<p><b>Bold</b> plan</p>", TextKind.HEADING),
                CheckBlock("b", "Buy rivets", checked = true),
                TableBlock("c", listOf(listOf("Fabric", "Yards"), listOf("Denim", "3"))),
                ColumnsBlock("d", listOf("<p>Left</p>", "<p>Right</p>")),
                DividerBlock("e"),
                TextBlock("f"),
            )
        )
        assertEquals(doc, NoteDoc.load(doc.encode(), ""))
        val plain = doc.plainText()
        assertTrue(plain.contains("Bold plan"))
        assertTrue(plain.contains("Buy rivets"))
        assertTrue(plain.contains("Denim  3"))
        assertTrue(plain.contains("Right"))
    }

    @Test
    fun insertingKeepsATextBlockAtTheEnd() {
        val doc = NoteDoc(listOf(TextBlock("a"))).insertAfter("a", TableBlock.blank())
        assertEquals(3, doc.blocks.size)
        assertTrue(doc.blocks[1] is TableBlock)
        assertTrue(doc.blocks.last() is TextBlock)
        val removed = doc.remove(doc.blocks.last().id).remove("a")
        assertTrue(removed.blocks.last() is TextBlock)
    }

    @Test
    fun tableRowsAndColumns() {
        var t = TableBlock.blank(2, 2).setCell(0, 0, "A")
        t = t.addRow(0).addColumn(0)
        assertEquals(3, t.rowCount)
        assertEquals(3, t.columnCount)
        assertEquals(listOf("A", "", ""), t.rows[0])
        t = t.removeRow(1).removeColumn(1)
        assertEquals(2, t.rowCount)
        assertEquals(2, t.columnCount)
        // Never removes the last row or column.
        assertEquals(1, TableBlock.blank(1, 1).removeRow(0).rowCount)
    }

    /** The blocks as a short sketch: text as its lines, anything else as its id. */
    private fun NoteDoc.sketch() = blocks.map { b ->
        (b as? TextBlock)?.let { t -> HtmlLines.split(t.html).joinToString("|") { if (it.blank) "_" else NoteDoc.stripHtml(it.html) } } ?: b.id
    }

    private val photo = ImageBlock("photo", "x.jpg")

    @Test
    fun movingBlocks() {
        val doc = NoteDoc(listOf(CheckBlock("a", "x"), DividerBlock("b"), CheckBlock("c", "y"), TextBlock("t")))
        assertEquals(listOf("b", "a", "c", "t"), doc.step("b", down = false).blocks.map { it.id })
        assertEquals(listOf("a", "c", "b", "t"), doc.step("b", down = true).blocks.map { it.id })
        assertEquals(doc, doc.step("a", down = false))
    }

    @Test
    fun photoStepsThroughTextALineAtATime() {
        val text = "<p>One</p><p>Two <b>bold</b></p><p>Three</p>"
        var doc = NoteDoc(listOf(TextBlock("t", text), photo, TextBlock("end")))
        val seen = mutableListOf<List<String>>()
        repeat(4) { doc = doc.step("photo", down = false); seen += doc.sketch() }
        assertEquals(
            listOf(
                listOf("One|Two bold", "photo", "Three"),
                listOf("One", "photo", "Two bold|Three"),
                listOf("photo", "One|Two bold|Three"),
                listOf("photo", "One|Two bold|Three"),
            ),
            seen,
        )
        // Back down: the text closes up behind it with its formatting, and it stops at the bottom.
        repeat(5) { doc = doc.step("photo", down = true) }
        assertEquals(listOf("One|Two bold|Three", "photo", ""), doc.sketch())
        assertEquals(text, (doc.blocks[0] as TextBlock).html)
    }

    @Test
    fun blankLinesStayWhereTheyWereWhenAPhotoPasses() {
        val text = "<p>One</p><br><br><p>Two</p>"
        var doc = NoteDoc(listOf(TextBlock("t", text), photo, TextBlock("end")))
        doc = doc.step("photo", down = false)
        assertEquals(listOf("One", "photo", "_|_|Two"), doc.sketch())
        doc = doc.step("photo", down = true)
        assertEquals(text, (doc.blocks[0] as TextBlock).html)
    }

    @Test
    fun photoSplitsAndRejoinsLists() {
        val text = "<p>Buy</p><ul><li>Thread</li><ul><li>Red</li></ul><li>Pins</li></ul><p>Done</p>"
        val doc = NoteDoc(listOf(TextBlock("t", text), photo, TextBlock("end")))
        val inside = doc.moveTo("photo", Spot("t", 3))
        assertEquals("<p>Buy</p><ul><li>Thread</li><ul><li>Red</li></ul></ul>", (inside.blocks[0] as TextBlock).html)
        assertEquals("<ul><li>Pins</li></ul><p>Done</p>", (inside.blocks[2] as TextBlock).html)
        val back = inside.moveTo("photo", Spot(inside.blocks[2].id, 2))
        assertEquals(text, (back.blocks[0] as TextBlock).html)
    }

    @Test
    fun differentTextStylesAreNotJoined() {
        val doc = NoteDoc(listOf(TextBlock("a", "<p>Head</p>", TextKind.HEADING), photo, TextBlock("b", "<p>Body</p>")))
        assertEquals(listOf("a", "b", "photo"), doc.step("photo", down = true).blocks.map { it.id }.take(3))
    }

    @Test
    fun insertingInTextGoesUnderTheCursorsLine() {
        val doc = NoteDoc(listOf(TextBlock("t", "<p>One</p><br><p>Two</p>")))
        assertEquals(listOf("One", "photo", "_|Two"), doc.insertInText("t", 0, photo).sketch())
        // On the empty line, the photo sits under the words above and the empty line stays below it.
        assertEquals(listOf("One", "photo", "_|Two"), doc.insertInText("t", 1, photo).sketch())
        assertEquals(listOf("One|_|Two", "photo", ""), doc.insertInText("t", 2, photo).sketch())
        assertEquals(listOf("", "photo", ""), NoteDoc(listOf(TextBlock("t"))).insertInText("t", 0, photo).sketch())
    }

    @Test
    fun smallPhotosPairUp() {
        fun small(id: String) = ImageBlock(id, "x.jpg", width = 0.4f)
        val doc = NoteDoc(listOf(small("a"), small("b"), small("c"), photo, small("d"), TextBlock("t"), small("e"), TextBlock("end")))
        assertEquals(
            listOf(listOf("a", "b"), listOf("c"), listOf("photo"), listOf("d"), listOf("t"), listOf("e"), listOf("end")),
            doc.rows().map { row -> row.map { it.id } },
        )
        // A second photo added from the empty line under the first goes right next to it.
        assertEquals(listOf("a", "b", "t"), NoteDoc(listOf(small("a"), TextBlock("t"))).insertInText("t", 0, small("b")).blocks.map { it.id })
    }

    @Test
    fun oldPlainTextCanBeSplitToo() {
        val doc = NoteDoc(listOf(TextBlock("t", text = "a < b\n\nc"), photo))
        assertEquals(listOf("a < b", "photo", "_|c"), doc.step("photo", down = false).sketch())
    }

    @Test
    fun stripsHtmlForSearch() {
        assertEquals("Hi & bye\nnext", NoteDoc.stripHtml("<p>Hi &amp; <b>bye</b></p><p>next</p>"))
    }

    @Test
    fun paperRoundTripsAndOldContentGetsPlainPaper() {
        val doc = NoteDoc.empty().copy(paper = Paper(PaperColor.KRAFT, PaperPattern.RULED, margin = true))
        assertEquals(doc, NoteDoc.load(doc.encode(), ""))
        val old = """{"blocks":[{"type":"text","id":"a","html":"<p>hi</p>"}]}"""
        assertEquals(Paper(), NoteDoc.load(old, "").paper)
        // Removing the last block keeps the paper.
        assertEquals(doc.paper, doc.remove(doc.blocks.single().id).paper)
    }

    @Test
    fun mediaBlocksRoundTrip() {
        val doc = NoteDoc(listOf(
            ImageBlock("a", "x.jpg", caption = "Moss", width = 0.6f),
            DrawingBlock("b", listOf(InkStroke(0xFF2B2B2B, 3f, listOf(0.1f, 2f, 0.5f, 40f))), height = 360, caption = "Leaf"),
        ))
        val back = NoteDoc.load(doc.encode(), "")
        // A text line is added after them so there is somewhere to type.
        assertEquals(doc.blocks, back.blocks.take(2))
        assertTrue(back.blocks.last() is TextBlock)
        assertTrue(doc.plainText().contains("Moss"))
        assertTrue(doc.plainText().contains("Leaf"))
    }

    private val three = NoteDoc(listOf(TextBlock("t", "<p>One</p><p>Two</p><p>Three</p>")))

    @Test
    fun oneLineTakesAStyleAndGivesItBack() {
        val (doc, line) = three.restyle("t", 1, 1, TextKind.HEADING)!!
        assertEquals(listOf("One", "Two", "Three"), doc.sketch())
        assertEquals(listOf(TextKind.BODY, TextKind.HEADING, TextKind.BODY), doc.blocks.map { (it as TextBlock).kind })
        assertEquals("t", doc.blocks[1].id)
        assertEquals(0, line)

        val (back, at) = doc.restyle("t", 0, 0, TextKind.BODY)!!
        assertEquals(listOf("One|Two|Three"), back.sketch())
        assertEquals("t", back.blocks.single().id)
        assertEquals(1, at)
        assertEquals(null, back.restyle("t", 0, 0, TextKind.BODY))
    }

    @Test
    fun blankLinesAroundARestyledLineAreKept() {
        val doc = NoteDoc(listOf(TextBlock("t", "<p>One</p><br><p>Two</p><br><p>Three</p>"))).restyle("t", 2, 2, TextKind.TITLE)!!.first
        assertEquals(listOf("One", "", "Two", "_|Three"), doc.sketch())
        val back = doc.restyle("t", 0, 0, TextKind.BODY)!!.first
        assertEquals(listOf("One|_|Two|_|Three"), back.sketch())
    }

    @Test
    fun deletingAPhotoClosesUpTheText() {
        val doc = NoteDoc(listOf(TextBlock("a", "<p>One</p>"), photo, TextBlock("b", "<p>Two</p>")))
        assertEquals(listOf("One|Two"), doc.delete("photo").sketch())
    }

    @Test
    fun textJoinsTheTextAbove() {
        val doc = NoteDoc(listOf(TextBlock("a", "<p>Head</p>", TextKind.HEADING), TextBlock("b", "<p>Body</p>")))
        val (joined, line) = doc.joinUp("b")!!
        assertEquals(listOf("Head|Body"), joined.sketch())
        assertEquals("b", joined.blocks.single().id)
        assertEquals(1, line)
        assertEquals(null, doc.joinUp("a"))
    }

    @Test
    fun photosCropTurnAndSave() {
        val crop = PhotoCrop().drag(0, 0.25f, 0.5f)
        assertEquals(PhotoCrop(0.25f, 0.5f, 1f, 1f), crop)
        // The frame moves whole and stops at the photo's edge.
        assertEquals(PhotoCrop(0f, 0f, 0.75f, 0.5f), crop.drag(4, -1f, -1f))
        // The bottom right part is at the bottom left once turned clockwise.
        assertEquals(PhotoCrop(0f, 0.25f, 0.5f, 1f), crop.turned())
        assertEquals(crop, crop.turned().turned().turned().turned())
        assertEquals(PhotoCrop(0.25f, 0f, 0.75f, 1f), PhotoCrop.shaped(1f, 2f))

        val saved = NoteDoc(listOf(photo.copy(crop = crop), TextBlock("t")))
        assertEquals(saved, NoteDoc.load(saved.encode(), ""))
        assertEquals(0.4f, ImageBlock.snapWidth(0.42f))
        assertEquals(0.5f, ImageBlock.snapWidth(0.5f))
        assertEquals(1f, ImageBlock.snapWidth(1.4f))
    }
}

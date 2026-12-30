package com.boro.notes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.data.Note
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.TextBlock
import com.boro.notes.ui.DocEditor
import com.boro.notes.ui.JournalScreen
import com.boro.notes.ui.JournalViewModel
import com.boro.notes.ui.NotesScreen
import com.boro.notes.ui.NotesViewModel
import com.boro.notes.ui.TAG_LEFT_PAGE
import com.boro.notes.ui.TAG_NOTE_EDITOR
import com.boro.notes.ui.TAG_NOTE_IMAGE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Photos move between the lines of a page: with the arrows, by hold and drag, and when inserted. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class MovePhotoTest {
    @get:Rule val rule = createComposeRule()

    private val html = "<p>One</p><p><b>Two</b></p><ul><li>Three</li><li>Four</li></ul>"
    private val photo = ImageBlock("photo", "missing.jpg", width = 0.4f)
    private val doc = NoteDoc(listOf(TextBlock("t", html), photo, TextBlock("end")))

    private fun DocEditor.above() = doc.blocks.takeWhile { it.id != "photo" }.map { rich[it.id]!!.annotatedString.text.trim() }

    @Test
    fun arrowsKeepTheFormattingOfTheTextTheyPass() {
        val editor = DocEditor(doc)
        val before = (editor.snapshot().blocks[0] as TextBlock).html
        val counts = mutableListOf<Int>()
        repeat(4) {
            editor.step("photo", down = false)
            counts += editor.above().firstOrNull()?.split(Regex("\\s+"))?.count { it.any(Char::isLetter) } ?: 0
        }
        assertEquals(listOf(3, 2, 1, 0), counts)
        repeat(4) { editor.step("photo", down = true) }
        assertEquals(before, (editor.snapshot().blocks[0] as TextBlock).html)
        assertEquals("photo", editor.doc.blocks[1].id)
    }

    @Test
    fun insertsUnderTheCursorsLine() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("t", html))))
        editor.focused = "t"
        editor.rich["t"]!!.selection = TextRange(1)
        editor.insert(photo)
        assertEquals(listOf("One"), editor.above())
        assertEquals("photo", editor.focused)
    }

    private fun hold(tag: String, to: () -> Offset) {
        // Measured before the hold: picking the photo up shows its caption, which moves its middle.
        val end = to()
        rule.onNodeWithTag(tag).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_000)
        // In steps, as a finger moves.
        rule.onNodeWithTag(tag).performTouchInput {
            repeat(10) { moveBy(end / 10f) }
        }
        rule.waitForIdle()
        rule.onNodeWithTag(tag).performTouchInput { up() }
        rule.waitForIdle()
    }

    // A little above and below the gap: both are nearer to it than to the next gap.
    @Test fun holdAndDragDropsInTheGapJustBelowTheFinger() = dragNearTheMiddleGap(-8f)
    @Test fun holdAndDragDropsInTheGapJustAboveTheFinger() = dragNearTheMiddleGap(8f)

    private fun dragNearTheMiddleGap(offDp: Float) {
        val vm = NotesViewModel(FakeNoteRepository(listOf(Note(id = 1, title = "Moss", body = "x", content = doc.encode()))), SavedStateHandle())
        vm.open(1)
        rule.setContent { NotesScreen(vm) }
        rule.waitForIdle()

        hold(TAG_NOTE_IMAGE) {
            // From the photo's middle to the gap after the second of the four lines.
            val image = rule.onNodeWithTag(TAG_NOTE_IMAGE).getUnclippedBoundsInRoot()
            val text = rule.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag(TAG_NOTE_EDITOR)))[0].getUnclippedBoundsInRoot()
            val dy = (text.top + text.bottom) / 2 - (image.top + image.bottom) / 2
            Offset(0f, with(rule.density) { dy.toPx() + offDp * density })
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()

        val saved = NoteDoc.load(vm.editor.value!!.content, "")
        val at = saved.indexOf("photo")
        assertEquals(saved.encode(), 1, at)
        assertEquals("One\nTwo", NoteDoc.stripHtml((saved.blocks[0] as TextBlock).html))
        assertEquals("Three\nFour", NoteDoc.stripHtml((saved.blocks[2] as TextBlock).html))

        // The arrows take it from there.
        rule.onNodeWithTag("block-up").performScrollTo().performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        assertEquals("One", NoteDoc.stripHtml((NoteDoc.load(vm.editor.value!!.content, "").blocks[0] as TextBlock).html))
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h780dp")
    fun draggingAPhotoSidewaysInABookDoesNotTurnThePage() {
        val journals = FakeJournalRepository()
        runBlocking {
            val book = journals.createJournal("Days", 1, 2)
            // Oldest first: the photo is on the left page of the first spread.
            val first = journals.createPage(book, 20_000)
            journals.savePage(first, "Moss", "x", doc.encode())
            journals.createPage(book, 20_001)
        }
        val vm = JournalViewModel(journals)
        rule.setContent { JournalScreen(vm, wide = true) }
        rule.onNodeWithTag("book-1").performClick()
        rule.waitForIdle()
        val start = vm.spreadStart()

        hold(TAG_NOTE_IMAGE) {
            val image = rule.onNodeWithTag(TAG_NOTE_IMAGE).getUnclippedBoundsInRoot()
            val text = rule.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag(TAG_NOTE_EDITOR)) and hasAnyAncestor(hasTestTag(TAG_LEFT_PAGE)))[0].getUnclippedBoundsInRoot()
            val dy = text.top - (image.top + image.bottom) / 2
            Offset(with(rule.density) { dy.toPx() * 1.5f }, with(rule.density) { dy.toPx() })
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()

        assertEquals(start, vm.spreadStart())
        val page = (vm.drafts.value.values + listOfNotNull(vm.page.value)).last { it.title == "Moss" }
        val saved = NoteDoc.load(page.content, "")
        assertEquals(saved.encode(), 0, saved.indexOf("photo"))
    }

    @Test
    fun smallPhotosLieSideBySideAndSwapByDragging() {
        fun small(id: String) = ImageBlock(id, "missing.jpg", width = 0.4f)
        val start = NoteDoc(listOf(small("a"), TextBlock("t", "<p>One</p>"), small("b"), TextBlock("end")))
        val vm = NotesViewModel(FakeNoteRepository(listOf(Note(id = 1, title = "Moss", body = "x", content = start.encode()))), SavedStateHandle())
        vm.open(1)
        rule.setContent { NotesScreen(vm) }
        rule.waitForIdle()
        val photos = rule.onAllNodesWithTag(TAG_NOTE_IMAGE)
        fun bounds(i: Int) = photos[i].getUnclippedBoundsInRoot()
        fun drag(i: Int, move: Offset) {
            photos[i].performTouchInput { down(center) }
            rule.mainClock.advanceTimeBy(1_000)
            photos[i].performTouchInput { repeat(10) { moveBy(move / 10f) } }
            rule.waitForIdle()
            photos[i].performTouchInput { up() }
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(1_000)
            rule.waitForIdle()
        }
        fun order() = NoteDoc.load(vm.editor.value!!.content, "").blocks.map { it.id }

        // Onto the right half of the other photo: next to it.
        assertTrue(bounds(1).top >= bounds(0).bottom)
        val up = with(rule.density) { (bounds(0).top - bounds(1).top).toPx() }
        drag(1, Offset(with(rule.density) { 40.dp.toPx() }, up))
        assertEquals(listOf("a", "b"), order().take(2))
        assertEquals(bounds(0).top, bounds(1).top)
        assertTrue(bounds(1).left >= bounds(0).right)

        // The right one dragged to the far left swaps them.
        val across = with(rule.density) { (bounds(0).left - bounds(1).right).toPx() } / 2
        drag(1, Offset(across * 1.4f, 0f))
        assertEquals(listOf("b", "a"), order().take(2))
    }
}

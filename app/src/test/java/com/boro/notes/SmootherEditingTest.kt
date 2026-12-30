package com.boro.notes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.data.Note
import com.boro.notes.notes.ImageBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.TextBlock
import com.boro.notes.notes.TextKind
import com.boro.notes.ui.DocEditor
import com.boro.notes.ui.JournalScreen
import com.boro.notes.ui.JournalViewModel
import com.boro.notes.ui.NotesScreen
import com.boro.notes.ui.NotesViewModel
import com.boro.notes.ui.TAG_IMAGE_RESIZE
import com.boro.notes.ui.TAG_LEFT_PAGE
import com.boro.notes.ui.TAG_NOTE_EDITOR
import com.boro.notes.ui.TAG_NOTE_IMAGE
import com.boro.notes.ui.TAG_RIGHT_PAGE
import com.boro.notes.ui.TAG_SPREAD_TOOLBAR
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Undo, headings a line at a time, and going between words, photos and pages. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class SmootherEditingTest {
    @get:Rule val rule = createComposeRule()

    private val photo = ImageBlock("photo", "missing.jpg")
    private fun DocEditor.words(id: String) = rich[id]!!.annotatedString.text.trim()
    private fun DocEditor.kinds() = doc.blocks.map { (it as? TextBlock)?.kind }

    @Test
    fun undoBringsBackADeletedPhotoAndWords() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("t", "<p>One</p>"), photo, TextBlock("end", "<p>Two</p>"))))
        assertFalse(editor.canUndo)
        editor.rich["t"]!!.setText("One more")
        editor.settle()
        editor.focused = "photo"
        editor.delete("photo")
        assertEquals("One more Two", editor.words(editor.doc.blocks.single().id))
        editor.undo()
        assertEquals(listOf("t", "photo", "end"), editor.doc.blocks.map { it.id })
        assertEquals("One more", editor.words("t"))
        editor.undo()
        assertEquals("One", editor.words("t"))
        assertFalse(editor.canUndo)
        editor.redo()
        assertEquals("One more", editor.words("t"))
        editor.redo()
        assertEquals(1, editor.doc.blocks.size)
        assertFalse(editor.canRedo)
    }

    @Test
    fun aHeadingIsOnlyTheCursorsLine() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("t", "<p>One</p><p>Two</p><p>Three</p>"))))
        editor.focused = "t"
        editor.rich["t"]!!.selection = TextRange(5) // "One T|wo Three"
        editor.restyle(TextKind.HEADING)
        assertEquals(listOf(TextKind.BODY, TextKind.HEADING, TextKind.BODY), editor.kinds())
        assertEquals("Two", editor.words("t"))
        assertEquals(TextRange(1), editor.rich["t"]!!.selection)
        editor.restyle(TextKind.BODY)
        assertEquals("One Two Three", editor.words("t"))
        assertEquals(TextRange(5), editor.rich["t"]!!.selection)
    }

    @Test
    fun enterAfterAHeadingGoesBackToWriting() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("t", "<p>Head</p>", TextKind.HEADING), TextBlock("end"))))
        editor.focused = "t"
        editor.rich["t"]!!.setText("Head\n")
        editor.leaveHeading("t")
        assertEquals("Head", editor.words("t"))
        assertEquals("end", editor.pendingFocus)
    }

    @Test
    fun backspaceAtTheStartJoinsTheLineAbove() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("a", "<p>Den</p>", TextKind.HEADING), TextBlock("b", "<p>im</p>"))))
        assertTrue(editor.joinAbove("b"))
        assertEquals("Denim", editor.words("b"))
        assertEquals(TextRange(3), editor.rich["b"]!!.selection)
        assertEquals(listOf(TextKind.HEADING), editor.kinds().take(1))
    }

    private fun openNote(doc: NoteDoc): NotesViewModel {
        val vm = NotesViewModel(FakeNoteRepository(listOf(Note(id = 1, title = "Moss", body = "x", content = doc.encode()))), SavedStateHandle())
        vm.open(1)
        rule.setContent { NotesScreen(vm) }
        rule.waitForIdle()
        return vm
    }

    private fun words(page: String? = null): SemanticsNodeInteraction {
        val field = hasSetTextAction() and hasAnyAncestor(hasTestTag(TAG_NOTE_EDITOR))
        return rule.onAllNodes(if (page == null) field else field and hasAnyAncestor(hasTestTag(page)))[0]
    }

    @Test
    fun toolsFollowTapsBetweenWordsAndPhoto() {
        openNote(NoteDoc(listOf(TextBlock("t", "<p>One</p>"), photo, TextBlock("end"))))
        repeat(2) {
            words().performClick()
            rule.waitForIdle()
            rule.onNodeWithTag("format-bold").assertExists()
            rule.onNodeWithTag(TAG_IMAGE_RESIZE).assertDoesNotExist()
            rule.onNodeWithTag(TAG_NOTE_IMAGE).performTouchInput { click(topCenter + Offset(0f, 40f)) }
            rule.waitForIdle()
            rule.onNodeWithTag("format-bold").assertDoesNotExist()
            rule.onNodeWithTag("image-crop").assertExists()
        }
    }

    @Test
    fun aPhotoResizesByItsCornerAndUndoes() {
        val vm = openNote(NoteDoc(listOf(photo, TextBlock("end"))))
        fun width() = (NoteDoc.load(vm.editor.value!!.content, "").blocks[0] as ImageBlock).width
        fun settle() { rule.mainClock.advanceTimeBy(1_000); rule.waitForIdle() }
        rule.onNodeWithTag("format-undo").assertIsNotEnabled()
        rule.onNodeWithTag(TAG_NOTE_IMAGE).performTouchInput { click(topCenter + Offset(0f, 40f)) }
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_IMAGE_RESIZE).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-8f * density, 0f)) }
            up()
        }
        rule.waitForIdle()
        settle()
        assertTrue("width ${width()}", width() in 0.35f..0.7f)
        rule.onNodeWithTag("format-undo").performScrollTo().assertIsEnabled().performClick()
        rule.waitForIdle()
        settle()
        assertEquals(1f, width())
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h780dp")
    fun theBarCrossesToThePageNotBeingWorkedOn() {
        val journals = FakeJournalRepository()
        val page = NoteDoc(listOf(TextBlock("t", "<p>Words</p>"))).encode()
        runBlocking {
            val book = journals.createJournal("Days", 1, 2)
            for (day in 20_000L..20_001L) journals.savePage(journals.createPage(book, day), "Moss", "Words", page)
        }
        val vm = JournalViewModel(journals)
        rule.setContent { JournalScreen(vm, wide = true) }
        rule.onNodeWithTag("book-1").performClick()
        rule.waitForIdle()
        if (!vm.formatPinned.value) rule.onNodeWithTag("spread-format").performClick()
        rule.waitForIdle()
        fun barOver(side: String) = rule.onNode(hasTestTag(TAG_SPREAD_TOOLBAR) and hasAnyAncestor(hasTestTag(side)))

        // Everything is on the bar at once: nothing is off its edge.
        words(TAG_LEFT_PAGE).performClick()
        rule.waitForIdle()
        for (tool in listOf("format-undo", "format-highlight", "format-bullets", "insert-check", "insert-drawing", "format-page")) {
            rule.onNodeWithTag(tool).assertIsDisplayed()
        }
        rule.onNodeWithTag("format-indent").assertDoesNotExist()

        // Back and forth, below the bar where the page is free.
        repeat(2) {
            for ((mine, other) in listOf(TAG_LEFT_PAGE to TAG_RIGHT_PAGE, TAG_RIGHT_PAGE to TAG_LEFT_PAGE)) {
                rule.onNodeWithTag(mine).performTouchInput { click(Offset(centerX, height * 0.8f)) }
                rule.waitForIdle()
                rule.mainClock.advanceTimeBy(1_000)
                rule.waitForIdle()
                barOver(other).assertIsDisplayed()
                barOver(mine).assertDoesNotExist()
            }
        }

        // The bar's look is chosen in the Page style menu, which stays open.
        rule.onNodeWithTag("format-page").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("bar-look-1").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("bar-look-1").assertIsSelected()
    }
}

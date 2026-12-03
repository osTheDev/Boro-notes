package com.boro.notes

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.data.Note
import com.boro.notes.notes.CheckBlock
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.TextBlock
import com.boro.notes.ui.DocEditor
import com.boro.notes.ui.NotesScreen
import com.boro.notes.ui.NotesViewModel
import com.boro.notes.ui.TAG_NOTE_CHECK
import com.mohamedrejeb.richeditor.model.RichTextState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Backspace removes checkboxes and list bullets the way other editors do. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class BackspaceTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun checklistItemJoinsTheItemAbove() {
        val editor = DocEditor(NoteDoc(listOf(CheckBlock("a", "Pocket"), CheckBlock("b", " flap"), TextBlock("t"))))
        editor.backspaceCheck(editor.doc.blocks[1] as CheckBlock)
        val items = editor.doc.blocks.filterIsInstance<CheckBlock>()
        assertEquals(listOf("Pocket flap"), items.map { it.text })
        assertEquals("a" to 6, editor.checkCursor)
    }

    @Test
    fun checklistItemUnderTextLosesItsCheckbox() {
        val editor = DocEditor(NoteDoc(listOf(TextBlock("t", text = "Ideas"), CheckBlock("b", "flap"))))
        editor.backspaceCheck(editor.doc.blocks[1] as CheckBlock)
        val line = editor.doc.blocks[1] as TextBlock
        assertEquals("flap", editor.rich[line.id]!!.annotatedString.text.trim())
        assertTrue(editor.doc.blocks.none { it is CheckBlock })
    }

    @Test
    fun emptyFirstItemBecomesALine() {
        val editor = DocEditor(NoteDoc(listOf(CheckBlock("b"))))
        editor.backspaceCheck(editor.doc.blocks[0] as CheckBlock)
        assertTrue(editor.doc.blocks.single() is TextBlock)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun backspaceAtStartOfFilledItemRemovesCheckbox() {
        val doc = NoteDoc(listOf(TextBlock("t", text = "Ideas"), CheckBlock("b", "flap"), TextBlock("e")))
        val vm = NotesViewModel(FakeNoteRepository(listOf(Note(id = 1, title = "Pockets", body = "Ideas\nflap", content = doc.encode()))), SavedStateHandle())
        vm.open(1)
        rule.setContent { NotesScreen(vm) }
        rule.waitForIdle()

        val field = rule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(TAG_NOTE_CHECK)))
        field.performClick()
        field.performTextInputSelection(TextRange(0))
        rule.waitForIdle()
        field.performKeyInput { pressKey(Key.Backspace) }
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_NOTE_CHECK).assertDoesNotExist()
    }

    /** The soft keyboard deletes the character before the cursor, as Samsung's keyboard does. */
    private fun RichTextState.imeBackspace() {
        val get = RichTextState::class.java.declaredMethods.first { it.name.startsWith("getTextFieldValue") }.apply { isAccessible = true }
        val set = RichTextState::class.java.declaredMethods.first { it.name.startsWith("onTextFieldValueChange") }.apply { isAccessible = true }
        val v = get.invoke(this) as TextFieldValue
        val c = v.selection.min
        set.invoke(this, TextFieldValue(v.text.removeRange(c - 1, c), TextRange(c - 1)))
    }

    private fun RichTextState.fieldText(): String {
        val get = RichTextState::class.java.declaredMethods.first { it.name.startsWith("getTextFieldValue") }.apply { isAccessible = true }
        return (get.invoke(this) as TextFieldValue).text
    }

    /** Just after the last line's bullet or number (its prefix ends in a space of some kind). */
    private fun startOfLastItem(s: RichTextState): Int {
        val t = s.fieldText().trimEnd()
        val line = t.lastIndexOf('\n') + 1
        val gap = (line until t.length).firstOrNull { Character.isWhitespace(t[it]) || Character.isSpaceChar(t[it]) }
        val dump = t.map { "%04x".format(it.code) }
        return (gap ?: error("no list prefix in '$t' $dump / '${s.annotatedString.text}'")) + 1
    }

    /** Builds the list the way the toolbar does: type lines, then tap Bullets or Numbers on the last. */
    private fun listState(lines: List<String>, numbered: Boolean) = RichTextState().apply {
        setText(lines.joinToString("\n"))
        selection = TextRange(annotatedString.text.length)
        if (numbered) toggleOrderedList() else toggleUnorderedList()
    }

    @Test
    fun backspaceAtStartOfBulletRemovesBullet() {
        val cases = listOf(listOf("abc") to false, listOf("") to false, listOf("top", "abc") to false, listOf("abc") to true)
        for ((lines, numbered) in cases) {
            val s = listState(lines, numbered)
            val before = "${s.annotatedString.text}|${s.fieldText()}|ul=${s.isUnorderedList} ol=${s.isOrderedList}"
            s.selection = TextRange(startOfLastItem(s))
            s.imeBackspace()
            assertFalse("$lines numbered=$numbered: $before -> '${s.fieldText()}' ${s.toHtml()}", s.isUnorderedList || s.isOrderedList)
            assertTrue(s.annotatedString.text.contains(lines.last()))
        }
    }
}

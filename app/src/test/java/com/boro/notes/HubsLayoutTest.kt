package com.boro.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.ui.DesignsViewModel
import com.boro.notes.ui.NotesViewModel
import com.boro.notes.ui.TAG_HOME
import com.boro.notes.ui.TAG_HUB_TAB_JOURNAL
import com.boro.notes.ui.TAG_HUB_TAB_NOTES
import com.boro.notes.ui.TAG_JOURNAL
import com.boro.notes.ui.TAG_LIST_PANE
import com.boro.notes.ui.TAG_TASKS
import com.boro.notes.ui.TAG_TAROT_GRID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Home plus four hubs: the bar has five spots and the Notes hub remembers its last tab. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class CoverHubsLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun barHoldsFourHubsAndNotesHubRemembersItsTab() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designsVm = DesignsViewModel(FakeDesignRepository(), notes, SavedStateHandle())
        rule.setContent { testRoot(notesVm, designsVm) }

        rule.onNodeWithTag(TAG_HOME).assertIsDisplayed()
        listOf("navHome", "navNotes", "navDesigns", "navTasks", "navCards").forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
        rule.onNodeWithTag("navJournal").assertDoesNotExist()
        listOf("hub-notes", "hub-designs", "hub-tasks", "hub-tarot").forEach { rule.onNodeWithTag(it).assertExists() }

        rule.onNodeWithTag("navNotes").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_LIST_PANE).assertIsDisplayed()
        rule.onNodeWithTag(TAG_HUB_TAB_NOTES).assertIsDisplayed()

        rule.onNodeWithTag(TAG_HUB_TAB_JOURNAL).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_JOURNAL).assertExists()

        rule.onNodeWithTag("navTasks").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_TASKS).assertExists()

        // Back to the Notes hub lands on the tab used last.
        rule.onNodeWithTag("navNotes").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_JOURNAL).assertExists()

        rule.onNodeWithTag("navCards").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(TAG_TAROT_GRID).assertExists()
    }

    @Test
    fun recentStripResumesNotesAndDesigns() {
        val notes = FakeNoteRepository(listOf(com.boro.notes.data.Note(id = 1, title = "Pocket idea", body = "Pocket idea\nangled flap", updatedAt = 5_000)))
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designsVm = DesignsViewModel(
            FakeDesignRepository(listOf(com.boro.notes.data.Design(id = 2, name = "Chore coat", updatedAt = 9_000))),
            notes,
            SavedStateHandle(),
        )
        rule.setContent { testRoot(notesVm, designsVm) }

        rule.onNodeWithTag(com.boro.notes.ui.TAG_HOME_RECENT).assertIsDisplayed()
        rule.onNodeWithTag("recent-design-2").assertIsDisplayed().performClick()
        rule.waitForIdle()
        org.junit.Assert.assertEquals(2L, designsVm.sketch.value?.id)
        designsVm.close()

        rule.onNodeWithTag("navHome").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("recent-note-1").assertIsDisplayed().performClick()
        rule.waitForIdle()
        org.junit.Assert.assertEquals(1L, notesVm.editor.value?.id)
        rule.onNodeWithTag(com.boro.notes.ui.TAG_EDITOR_PANE).assertIsDisplayed()
    }
}

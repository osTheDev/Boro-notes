package com.boro.notes

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boro.notes.data.Idea
import com.boro.notes.data.IdeaKind
import com.boro.notes.ui.DesignsViewModel
import com.boro.notes.ui.IdeasViewModel
import com.boro.notes.ui.NotesViewModel
import com.boro.notes.ui.ProjectsViewModel
import com.boro.notes.ui.TAG_BACK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Designs tab on the cover screen: tabs, a sketch pad and a project, each full screen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class CoverStudioLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun brushPopupHoldsAllItsSettings() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = ideasVm) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-sketch").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("pad-draw").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("pad-draw-popup").assertIsDisplayed()
        rule.onNodeWithTag("pad-mirror").assertIsDisplayed()
        rule.onNodeWithTag("pad-straighten").assertIsDisplayed()
        rule.onNodeWithTag("pad-level-1").performClick()
        rule.waitForIdle()
    }

    @Test
    fun paintOpensWithRibbonColoursAndCog() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = ideasVm) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-paint").performClick()
        rule.waitForIdle()
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasTestTag(com.boro.notes.ui.TAG_PAINT_CANVAS)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PAINT).assertIsDisplayed()
        // Every tool sits in the ribbon, undo/redo and the cog in the title bar, colours along the bottom.
        listOf("paint-pencil", "paint-brush", "paint-spray", "paint-eraser", "paint-bucket", "paint-picker", "paint-shapes", "paint-text", "paint-select", "paint-undo", "paint-redo", "paint-cog", "paint-colours", "paint-mixer")
            .forEach { rule.onNodeWithTag(it).assertIsDisplayed() }
        // A stroke makes the picture worth keeping and can be undone.
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PAINT_CANVAS).performTouchInput { swipe(center, center + Offset(80f, 40f)) }
        rule.waitForIdle()
        assertTrue((ideasVm.open.value?.pad?.paint?.rev ?: 0) >= 1)
        rule.onNodeWithTag("paint-undo").performClick()
        rule.waitForIdle()

        rule.onNodeWithTag("paint-cog").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("paint-cog-popup").assertIsDisplayed()
        rule.onNodeWithTag("paint-size-2").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Size · 1080 × 1440 px").assertIsDisplayed()
    }

    @Test
    fun paintsOnAGarmentOutline() {
        val notes = FakeNoteRepository()
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val designs = FakeDesignRepository()
        rule.setContent {
            testRoot(NotesViewModel(notes, SavedStateHandle()), DesignsViewModel(designs, notes, SavedStateHandle()), projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas), ideasVm = ideasVm)
        }
        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-paint-garment").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("outline-side-1").performClick()
        rule.onNodeWithTag("outline-JEAN-STRAIGHT").performClick()
        rule.waitForIdle()
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasTestTag("paint-outline")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PAINT_CANVAS).performTouchInput { swipe(center, center + Offset(80f, 40f)) }
        rule.waitForIdle()
        assertEquals("Straight jeans, back", ideasVm.open.value?.idea?.title)
        rule.onNodeWithTag("paint-outline").assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("paint-outline-place-1").performClick()
        rule.waitForIdle()
        assertEquals(com.boro.notes.paint.OutlinePlace.OVER, ideasVm.open.value?.pad?.paint?.outline?.place)
        rule.onNodeWithTag("paint-outline-walls").assertIsDisplayed()
    }

    @Test
    fun paintShapesPopupHoldsAllItsSettings() {
        val notes = FakeNoteRepository()
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val designs = FakeDesignRepository()
        rule.setContent {
            testRoot(NotesViewModel(notes, SavedStateHandle()), DesignsViewModel(designs, notes, SavedStateHandle()), projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas), ideasVm = ideasVm)
        }
        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-paint").performClick()
        rule.waitForIdle()
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasTestTag("paint-shapes")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("paint-shapes").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("paint-shapes-popup").assertIsDisplayed()
        rule.onNodeWithTag("paint-shape-6").assertIsDisplayed()
        rule.onNodeWithTag("paint-shape-style-2").assertIsDisplayed()
        rule.onNodeWithTag("paint-shape-square").assertIsDisplayed()
    }

    @Test
    fun deskPaperIsSetFromTheTabBar() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas)
        var look by mutableStateOf(com.boro.notes.ui.theme.LookSettings())
        rule.setContent {
            com.boro.notes.ui.BoroRoot(
                notesVm, designsVm,
                com.boro.notes.ui.TasksViewModel(FakeTaskRepository()),
                com.boro.notes.ui.JournalViewModel(FakeJournalRepository()),
                com.boro.notes.ui.TrashViewModel(FakeNoteRepository(), FakeDesignRepository(), FakeJournalRepository(), FakeProjectRepository(), FakeIdeaRepository()),
                projectsVm, ideasVm,
                look = look, onLookChange = { look = it },
            )
        }
        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        // On the cover screen the four tabs and the desk button share one row.
        rule.onNodeWithTag("studio-tab-PROJECTS").assertIsDisplayed()
        rule.onNodeWithTag("studio-desk").assertIsDisplayed()
        rule.onNodeWithTag("studio-desk").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("desk-paper-3").performClick()
        rule.onNodeWithTag("desk-grid-2").performClick()
        rule.onNodeWithTag("desk-grain").performClick()
        rule.waitForIdle()
        assertEquals(3, look.deskPaper)
        assertEquals(com.boro.notes.ui.theme.DeskGrid.GRAPH, look.deskGrid)
        assertEquals(false, look.deskGrain)
    }

    @Test
    fun eachPageKeepsItsOwnView() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val projects = FakeProjectRepository(
            listOf(com.boro.notes.data.Project(id = 1, name = "Crane jeans", step = com.boro.notes.data.ProjectStep.SEWING))
        )
        val projectsVm = ProjectsViewModel(projects, designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = IdeasViewModel(ideas)) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        // The view button sits beside the desk button on the cover screen, all in one row.
        rule.onNodeWithTag("studio-view").assertIsDisplayed()
        rule.onNodeWithTag("studio-desk").assertIsDisplayed()
        rule.onNodeWithTag("studio-tab-PROJECTS").performClick()
        rule.waitForIdle()
        for (v in com.boro.notes.ui.ShelfView.entries) {
            rule.onNodeWithTag("studio-view").performClick()
            rule.waitForIdle()
            rule.onNodeWithTag("view-${v.name}").performClick()
            rule.waitForIdle()
            rule.onNodeWithTag("${com.boro.notes.ui.TAG_PROJECT_PREFIX}1").assertIsDisplayed()
        }
        // Projects ends on the small list; Sketch keeps the tiles it had.
        val prefs = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("studio", android.content.Context.MODE_PRIVATE)
        assertEquals("ROWS", prefs.getString("view-PROJECTS", null))
        assertEquals(null, prefs.getString("view-SKETCH", null))
        // Pattern has nothing to lay out, so no view button.
        rule.onNodeWithTag("studio-tab-PATTERN").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-view").assertDoesNotExist()
    }

    @Test
    fun sketchAndProjectOpenFullScreen() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val ideasVm = IdeasViewModel(ideas)
        val projects = FakeProjectRepository()
        val projectsVm = ProjectsViewModel(projects, designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = ideasVm) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_DESIGN_LIST).assertIsDisplayed()
        rule.onNodeWithTag("studio-tab-PATTERN").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("patternSoon").assertIsDisplayed()

        // Sketch: a new sketch opens the pad over everything; Back returns to the board.
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_SKETCH_BOARD).assertIsDisplayed()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-sketch").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_SKETCH_PAD).assertIsDisplayed()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PAD_CANVAS).assertIsDisplayed()
        rule.onNodeWithTag("navDesigns").assertDoesNotExist()
        rule.onNodeWithTag("pad-fill").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("fabric-0").assertIsDisplayed()
        rule.onNodeWithTag("fabric-0").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("idea-title").performTextReplacement("Scoop pocket")
        rule.onNodeWithTag(TAG_BACK).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_SKETCH_BOARD).assertIsDisplayed()
        assertEquals("Scoop pocket", ideas.ideas.value.single().title)

        // Projects: a new project opens its page; its name shows on the card after Back.
        rule.onNodeWithTag("studio-tab-PROJECTS").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PROJECTS).assertIsDisplayed()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_PROJECT).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_PROJECT_EDITOR).assertIsDisplayed()
        rule.onNodeWithTag("project-name").performTextReplacement("Crane jeans")
        rule.onNodeWithTag("step-SEWING").performScrollTo().performClick()
        rule.onNodeWithTag("todo-field").performScrollTo().performTextReplacement("Buy rivets")
        rule.onNodeWithTag("todo-add").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("todo-check-0").assertExists()
        rule.onNodeWithTag(TAG_BACK).performClick()
        rule.waitForIdle()
        val saved = projects.projects.value.single()
        assertEquals("Crane jeans", saved.name)
        rule.onNodeWithTag("${com.boro.notes.ui.TAG_PROJECT_PREFIX}${saved.id}").assertIsDisplayed()
    }
}

/** Inner screen: a collage with a saved sketch pinned to it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w840dp-h780dp")
class InnerStudioLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun projectsOnTheTableAndFinishedShareOnePage() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository()
        val projects = FakeProjectRepository(
            listOf(
                com.boro.notes.data.Project(id = 1, name = "Crane jeans", step = com.boro.notes.data.ProjectStep.SEWING),
                com.boro.notes.data.Project(id = 2, name = "Chore coat", step = com.boro.notes.data.ProjectStep.FINISHED),
            )
        )
        val projectsVm = ProjectsViewModel(projects, designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = IdeasViewModel(ideas)) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-PROJECTS").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("projects-table").assertIsDisplayed()
        rule.onNodeWithTag("${com.boro.notes.ui.TAG_PROJECT_PREFIX}1").assertIsDisplayed()
        rule.onNodeWithTag("projects-finished").assertIsDisplayed()
        rule.onNodeWithTag("${com.boro.notes.ui.TAG_PROJECT_PREFIX}2").assertIsDisplayed()
    }

    @Test
    fun collagePinsASavedIdea() {
        val notes = FakeNoteRepository()
        val notesVm = NotesViewModel(notes, SavedStateHandle())
        val designs = FakeDesignRepository()
        val designsVm = DesignsViewModel(designs, notes, SavedStateHandle())
        val ideas = FakeIdeaRepository(listOf(Idea(id = 1, kind = IdeaKind.SKETCH, title = "Hem idea", content = "{}")))
        val ideasVm = IdeasViewModel(ideas)
        val projectsVm = ProjectsViewModel(FakeProjectRepository(), designs, ideas)
        rule.setContent { testRoot(notesVm, designsVm, projectsVm = projectsVm, ideasVm = ideasVm) }

        rule.onNodeWithTag("navDesigns").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("studio-tab-SKETCH").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("${com.boro.notes.ui.TAG_IDEA_PREFIX}1").assertIsDisplayed()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_NEW_IDEA).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("new-collage").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_COLLAGE).assertIsDisplayed()
        rule.onNodeWithTag("collage-add").performClick()
        rule.waitForIdle()
        // + opens small squares beside it.
        rule.onNodeWithTag("add-sketch").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("pick-1").performClick()
        rule.waitForIdle()
        val items = ideasVm.open.value!!.collage.items
        assertEquals(1, items.size)
        val itemTag = "collage-item-${items.single().id}"
        rule.onNodeWithTag(itemTag).assertExists()
        // A new thing is picked, with its own tools; Done lets go, double-tap picks it again.
        rule.onNodeWithTag("collage-selected").assertIsDisplayed()
        rule.onNodeWithTag("picked-done").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("collage-selected").assertDoesNotExist()
        rule.onNodeWithTag(itemTag).performTouchInput { doubleClick() }
        rule.waitForIdle()
        rule.onNodeWithTag("collage-selected").assertIsDisplayed()
        // The photo grid popup: columns and gaps.
        rule.onNodeWithTag("collage-mosaic").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("collage-mosaic-on").assertIsDisplayed()
        rule.onNodeWithTag("collage-mosaic-cols-2").performClick()
        rule.waitForIdle()
        assertEquals(4, ideasVm.open.value!!.collage.mosaic.columns)
        assertTrue(ideasVm.open.value!!.collage.mosaic.on)
        // View mode: nothing moves, and a tap opens the item large.
        rule.onNodeWithTag("collage-view-mode").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("collage-edit-mode").assertIsDisplayed()
        rule.onNodeWithTag(itemTag).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("collage-viewer").assertIsDisplayed()
        rule.onNodeWithTag("collage-viewer-close").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("collage-viewer").assertDoesNotExist()
        rule.onNodeWithTag("collage-edit-mode").performClick()
        rule.waitForIdle()

        // Mark up: an arrow drawn with one finger (auto-straightened), then rubbed out whole.
        rule.onNodeWithTag("collage-mark").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("mark-arrow").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_COLLAGE_BOARD).performTouchInput {
            swipe(Offset(width * 0.1f, height * 0.85f), Offset(width * 0.6f, height * 0.85f), durationMillis = 300)
        }
        rule.waitForIdle()
        val marks = ideasVm.open.value!!.collage.marks
        assertEquals(1, marks.size)
        assertTrue(marks.single().arrow)
        assertEquals(1, ideasVm.open.value!!.collage.items.size) // drawing doesn't move things
        rule.onNodeWithTag("collage-eraser").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(com.boro.notes.ui.TAG_COLLAGE_BOARD).performTouchInput {
            swipe(Offset(width * 0.35f, height * 0.75f), Offset(width * 0.35f, height * 0.95f), durationMillis = 300)
        }
        rule.waitForIdle()
        assertTrue(ideasVm.open.value!!.collage.marks.isEmpty())
        rule.onNodeWithTag("collage-undo").performClick()
        rule.waitForIdle()
        assertEquals(1, ideasVm.open.value!!.collage.marks.size)
    }
}

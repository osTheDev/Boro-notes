package com.boro.notes

import com.boro.notes.data.Note
import com.boro.notes.ui.JournalViewModel
import com.boro.notes.ui.TrashKind
import com.boro.notes.ui.TrashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class JournalViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 11, 27)
    private lateinit var repo: FakeJournalRepository
    private lateinit var vm: JournalViewModel

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeJournalRepository()
        vm = JournalViewModel(repo) { today }
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun newJournalOpensWithTodaysPage() = runTest(dispatcher) {
        vm.createJournal("  Field guide ", color = 2, pattern = 1)
        advanceUntilIdle()
        val book = vm.journals.value.single()
        assertEquals("Field guide", book.title)
        assertEquals(book.id, vm.openId.value)

        vm.openFirstPage()
        advanceUntilIdle()
        val page = vm.page.value
        assertNotNull(page)
        assertEquals(today, vm.dayOfOpenPage())
        // New pages start on notebook paper.
        assertTrue(page!!.content!!.contains("CREAM"))
    }

    @Test fun pagesSaveAndTodayIsReused() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        vm.newPageToday()
        advanceUntilIdle()
        val id = vm.page.value!!.id
        vm.onTitleChange("Moss")
        vm.onDocChange("{}", "green and soft")
        advanceTimeBy(1_000)
        advanceUntilIdle()
        assertEquals("Moss", repo.getPage(id)!!.title)

        // Asking for today's page again opens the same page.
        vm.newPageToday()
        advanceUntilIdle()
        assertEquals(id, vm.page.value!!.id)
        assertEquals(1, vm.pages.value.size)
    }

    @Test fun newPageTurnsToAFreshPageAndBlankOnesAreDropped() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        vm.newPageToday()
        advanceUntilIdle()
        val first = vm.page.value!!.id
        vm.onDocChange("{}", "written")
        vm.newPage()
        advanceUntilIdle()
        val second = vm.page.value!!.id
        assertTrue(second != first)
        assertEquals(2, repo.pages.value.size)
        // Flipping back from the blank page drops it.
        vm.openPage(first)
        advanceUntilIdle()
        assertEquals(listOf(first), repo.pages.value.map { it.id })
    }

    @Test fun newPageOnABlankPageDoesNotStackEmptyPages() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        vm.newPageToday()
        advanceUntilIdle()
        val first = vm.page.value!!.id
        vm.newPage()
        advanceUntilIdle()
        assertEquals(first, vm.page.value!!.id)
        assertEquals(1, repo.pages.value.size)
    }

    @Test fun blankPageIsDroppedWhenLeft() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        vm.newPageToday()
        advanceUntilIdle()
        vm.closeBook()
        advanceUntilIdle()
        assertTrue(repo.pages.value.isEmpty())
        assertNull(vm.openId.value)
    }

    @Test fun trashAndRestore() = runTest(dispatcher) {
        val notes = FakeNoteRepository(listOf(Note(id = 1, title = "Old note")))
        val designs = FakeDesignRepository()
        val trash = TrashViewModel(notes, designs, repo, FakeProjectRepository(), FakeIdeaRepository())
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        vm.newPageToday()
        advanceUntilIdle()
        vm.onTitleChange("Rain")
        vm.trashOpenPage()
        val book = vm.journals.value.single().id
        vm.trashJournal(book)
        notes.trash(1)
        advanceUntilIdle()

        assertTrue(vm.journals.value.isEmpty())
        assertEquals(setOf(TrashKind.NOTE, TrashKind.JOURNAL, TrashKind.PAGE), trash.items.value.map { it.kind }.toSet())

        trash.restore(trash.items.value.first { it.kind == TrashKind.JOURNAL })
        trash.restore(trash.items.value.first { it.kind == TrashKind.PAGE })
        advanceUntilIdle()
        assertEquals(1, vm.journals.value.size)
        assertEquals(listOf("Rain"), repo.pages.value.map { it.title })

        trash.emptyTrash()
        advanceUntilIdle()
        assertTrue(trash.items.value.isEmpty())
        assertNull(notes.get(1))
    }

    @Test fun daysLeftCountsDown() {
        val day = 24L * 60 * 60 * 1000
        assertEquals(7, TrashViewModel.daysLeft(0, now = 1))
        assertEquals(1, TrashViewModel.daysLeft(0, now = 6 * day + 1))
        assertEquals(0, TrashViewModel.daysLeft(0, now = 8 * day))
    }

    @Test fun bookViewTurnsEndlesslyOntoFreshPages() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        assertTrue(vm.bookView.value) // unfolded books open straight into book view

        // An empty book still shows two pages ready to write on.
        vm.ensureSpread()
        advanceUntilIdle()
        assertEquals(2, vm.spreadPages().size)
        // Blank pages don't turn into more blank pages.
        assertFalse(vm.turnForward())

        // Both facing pages are written in place, neither one primary.
        val (left, right) = vm.spreadPages()
        vm.spreadTitle(left, "Left")
        vm.spreadTitle(right, "Right")
        advanceUntilIdle()
        assertEquals(listOf("Left", "Right"), vm.bookOrder().map { it.title })

        // Past the end, a turn always gives two fresh pages.
        assertTrue(vm.turnForward())
        advanceUntilIdle()
        assertEquals(2, vm.spreadStart())
        assertEquals(4, vm.bookOrder().size)
        vm.spreadTitle(vm.spreadPages()[0], "Third")
        advanceUntilIdle()
        assertTrue(vm.turnForward())
        advanceUntilIdle()
        assertEquals(4, vm.spreadStart())
        assertEquals(6, vm.bookOrder().size)

        // Turning back drops the untouched pages left at the end.
        assertTrue(vm.turnBack())
        advanceUntilIdle()
        assertEquals(listOf("Left", "Right", "Third", ""), vm.bookOrder().map { it.title })
        assertTrue(vm.turnBack())
        advanceUntilIdle()
        assertEquals(listOf("Left", "Right", "Third"), vm.bookOrder().map { it.title })
        assertFalse(vm.turnBack())
    }

    /** A book with pages called [titles], written and saved. */
    private fun kotlinx.coroutines.test.TestScope.bookOf(vararg titles: String) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        titles.forEach { t ->
            vm.addPage()
            advanceUntilIdle()
            val blank = vm.bookOrder().first { vm.stateOf(it).title.isBlank() }
            vm.spreadTitle(blank, t)
            advanceUntilIdle()
        }
    }

    private fun titles() = vm.bookOrder().map { vm.stateOf(it).title }.filter { it.isNotEmpty() }

    /** The outline in words: "# chapter", "## sub-heading", page titles; blank pages left out. */
    private fun shape(): List<String> {
        val pages = vm.pages.value.associateBy { it.id }
        return vm.outline.value.mapNotNull { e ->
            e.chapter?.let { "# $it" } ?: e.sub?.let { "## $it" } ?: vm.stateOf(pages.getValue(e.page!!)).title.ifEmpty { null }
        }
    }

    @Test fun chaptersStartAtAPageAndCanBeRenamedAndRemoved() = runTest(dispatcher) {
        bookOf("Intro", "Moss", "Rain")
        vm.startHeading(vm.bookOrder()[1].id, " Spring ", sub = false)
        advanceUntilIdle()
        vm.startHeading(vm.bookOrder()[2].id, "April", sub = true)
        advanceUntilIdle()
        assertEquals(listOf("Intro", "# Spring", "Moss", "## April", "Rain"), shape())
        val spring = vm.outline.value.first { it.chapter != null }.id
        vm.renameHeading(spring, "Summer")
        vm.renameHeading(spring, "  ") // blank names are ignored
        advanceUntilIdle()
        assertEquals("# Summer", shape()[1])
        vm.removeHeading(spring)
        advanceUntilIdle()
        assertEquals(listOf("Intro", "Moss", "## April", "Rain"), shape())
    }

    @Test fun pagesMoveIntoANewChapterAndNewPagesJoinIt() = runTest(dispatcher) {
        bookOf("One", "Two", "Three")
        vm.addHeading("Later", sub = false)
        advanceUntilIdle()
        assertEquals(listOf("One", "Two", "Three", "# Later"), shape())
        // Drag "One" to the end, under the new chapter.
        val keys = vm.outline.value.map { it.key }
        vm.arrange(keys.drop(1) + keys.first())
        advanceUntilIdle()
        assertEquals(listOf("Two", "Three", "# Later", "One"), shape())
        assertEquals(listOf("Two", "Three", "One"), titles())
        assertEquals(listOf("Two", "Three", "One"), repo.observePagesNow().map { it.title }.filter { it.isNotEmpty() })
    }

    @Test fun aPageAddedToAChapterGoesAtItsEnd() = runTest(dispatcher) {
        bookOf("One", "Two", "Three")
        vm.startHeading(vm.bookOrder()[0].id, "First", sub = false)
        advanceUntilIdle()
        vm.startHeading(vm.bookOrder()[2].id, "Second", sub = false)
        advanceUntilIdle()
        vm.addPage(heading = vm.outline.value.first { it.chapter == "First" }.id)
        advanceUntilIdle()
        val fresh = vm.bookOrder()[2]
        assertEquals("", vm.stateOf(fresh).title)
        // The book turned to it, and it's still there to write on.
        assertTrue(vm.spreadPages().any { it.id == fresh.id })
        vm.spreadTitle(fresh, "Two and a half")
        advanceUntilIdle()
        assertEquals(listOf("# First", "One", "Two", "Two and a half", "# Second", "Three"), shape())
    }

    @Test fun frontPagesOpenTheBookOnce() = runTest(dispatcher) {
        bookOf("One")
        vm.addFront(com.boro.notes.data.FrontPage.INTRO)
        advanceUntilIdle()
        vm.addFront(com.boro.notes.data.FrontPage.INDEX)
        advanceUntilIdle()
        vm.addFront(com.boro.notes.data.FrontPage.INTRO)
        advanceUntilIdle()
        assertEquals(listOf("Introduction", "Index", "One"), titles())
        assertEquals(0, vm.spreadStart())
        assertTrue(vm.isIndex(vm.bookOrder()[1].id))
        // Made today, but not today's page.
        vm.newPageToday()
        advanceUntilIdle()
        assertEquals("One", vm.page.value!!.title)
    }

    @Test fun aRestoredPageGoesBackToItsPlace() = runTest(dispatcher) {
        bookOf("One", "Two", "Three")
        vm.arrange(vm.outline.value.map { it.key }.reversed())
        advanceUntilIdle()
        assertEquals(listOf("Three", "Two", "One"), titles())
        val two = vm.bookOrder().first { it.title == "Two" }.id
        vm.trashSpreadPage(two)
        advanceUntilIdle()
        vm.addHeading("End", sub = false)
        advanceUntilIdle()
        repo.restorePage(two)
        advanceUntilIdle()
        assertEquals(listOf("Three", "Two", "One", "# End"), shape())
    }

    private suspend fun FakeJournalRepository.observePagesNow() = observePages(vm.openId.value!!).first().reversed()

    @Test fun pagesOnDefaultPaperShowAsNotebookPaper() {
        val plain = com.boro.notes.notes.NoteDoc.fromPlain("hello").encode()
        assertTrue("\"paper\"" !in plain)
        listOf(null, plain).forEach { content ->
            val page = com.boro.notes.data.JournalPage(id = 7, journalId = 1, day = 1, body = "hello", content = content)
            val doc = com.boro.notes.notes.NoteDoc.load(vm.pageState(page).content, "hello")
            assertEquals(com.boro.notes.notes.PaperPattern.RULED, doc.paper.pattern)
            assertEquals("hello", doc.plainText().trim())
        }
    }

    @Test fun bookPaperRepapersPagesButKeepsCustomOnes() = runTest(dispatcher) {
        vm.createJournal("Days", 0, 0)
        advanceUntilIdle()
        repeat(2) { vm.addPage(); advanceUntilIdle() }
        val (plain, custom) = vm.bookOrder()
        vm.spreadTitle(plain, "On the book paper")
        // One page gets its own paper.
        val own = com.boro.notes.notes.NoteDoc.load(vm.stateOf(custom).content, "")
            .copy(paper = com.boro.notes.notes.Paper(com.boro.notes.notes.PaperColor.SAGE)).encode()
        vm.spreadDoc(custom, own, "mine")
        advanceUntilIdle()

        val sky = com.boro.notes.notes.Paper(com.boro.notes.notes.PaperColor.SKY, com.boro.notes.notes.PaperPattern.GRID)
        vm.updateJournal(vm.journals.value.single().copy(paper = com.boro.notes.notes.NoteDoc.encodePaper(sky)))
        advanceUntilIdle()
        val papers = vm.bookOrder().map { com.boro.notes.notes.NoteDoc.load(it.content, it.body).paper.color }
        assertEquals(listOf(com.boro.notes.notes.PaperColor.SKY, com.boro.notes.notes.PaperColor.SAGE), papers)
        // New pages start on the book's paper.
        assertEquals(sky, vm.bookPaper())
        assertEquals(sky, com.boro.notes.notes.NoteDoc.load(vm.blankPaper(0).content, "").paper)
    }
}

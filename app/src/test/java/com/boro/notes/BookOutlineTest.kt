package com.boro.notes

import com.boro.notes.data.BookOutline
import com.boro.notes.data.FrontPage
import com.boro.notes.data.JournalPage
import com.boro.notes.data.OutlineEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookOutlineTest {
    private fun page(id: Long, day: Long = 1, chapter: String? = null) = JournalPage(id = id, journalId = 1, day = day, chapter = chapter)
    private fun p(id: Long) = OutlineEntry(page = id)
    private fun c(id: Int, name: String = "C$id") = OutlineEntry(chapter = name, id = id)
    private fun s(id: Int, name: String = "S$id") = OutlineEntry(sub = name, id = id)
    private fun keys(l: List<OutlineEntry>) = l.map { it.key.replace("page-", "p").replace("heading-", "h") }.joinToString(" ")

    @Test fun oldBooksReadByDateWithTheirChapters() {
        val pages = listOf(page(3, 5), page(1, 9, "Late"), page(2, 5))
        assertEquals("p2 p3 h1 p1", keys(BookOutline.of(null, pages)))
        assertEquals("p2 p3 h1 p1", keys(BookOutline.of("not json", pages)))
    }

    @Test fun newPagesComeLastAndMissingOnesAreSkipped() {
        val stored = BookOutline.encode(listOf(p(9), c(1), p(2), p(1)))
        assertEquals(listOf(2L, 1L, 3L), BookOutline.ordered(stored, listOf(page(1), page(2), page(3))).map { it.id })
        assertEquals("h1 p2 p1 p3", keys(BookOutline.of(stored, listOf(page(1), page(2), page(3)))))
    }

    @Test fun hiddenPagesKeepTheirPlaceWhenTheRestMoves() {
        val stored = BookOutline.encode(listOf(p(1), p(2), p(3)))
        val before = BookOutline.of(stored, listOf(page(1), page(3)))
        assertEquals("p3 p1 p2", keys(BookOutline.keepHidden(stored, before.reversed(), before)))
    }

    @Test fun arrangingNeverLosesAnEntry() {
        val all = listOf(p(1), c(1), p(2), p(3))
        assertEquals("p2 p3 p1 h1", keys(BookOutline.arrange(all, listOf("page-2", "page-1", "page-7"))))
    }

    @Test fun chaptersFoldUpWithEverythingInThem() {
        val all = listOf(p(1), c(1), p(2), s(2), p(3), c(3), p(4))
        assertEquals(listOf("p1", "h1 p2 h2 p3", "h3 p4"), BookOutline.rows(all, foldChapters = true).map(::keys))
        assertEquals(7, BookOutline.rows(all, foldChapters = false).size)
    }

    @Test fun headingsAndPlaces() {
        val all = listOf(p(1), c(1), p(2), s(2), p(3), c(3), p(4))
        assertEquals(5, BookOutline.endOf(all, 1))
        assertEquals(5, BookOutline.endOf(all, 2))
        assertEquals(7, BookOutline.endOf(all, 3))
        assertEquals("p1 h1 p2 h2 p3 h3 h4 p4", keys(BookOutline.addHeading(all, "New", sub = false, blank = setOf(4))))
        assertEquals("p4 p1 h1 p2 h2 p3 h3", keys(BookOutline.place(all, 4, 0)))
        assertEquals("h1 p2 h2 p3 p1 h3 p4", keys(BookOutline.place(all, 1, 5)))
        assertNull(BookOutline.chapterOf(all, 1))
        assertEquals("C1", BookOutline.chapterOf(all, 3))
        assertEquals(mapOf(1L to 1, 2L to 2, 3L to 3, 4L to 4), BookOutline.numbers(all))
        val front = BookOutline.place(all, 9, BookOutline.frontEnd(all), FrontPage.INTRO)
        assertEquals("p9 p1", keys(front.take(2)))
        assertEquals(1, BookOutline.frontEnd(front))
    }
}

package com.boro.notes.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The special pages a book can open with. The index writes itself from the outline. */
enum class FrontPage(val label: String, val title: String) {
    INTRO("Introduction", "Introduction"),
    INDEX("Index", "Index"),
    ABOUT("About", "About this book"),
    DEDICATION("Dedication", "Dedication"),
}

/** One line of a book's outline: a page, a chapter name or a sub-heading. Exactly one of the three is set. */
@Serializable
data class OutlineEntry(
    val page: Long? = null,
    val chapter: String? = null,
    val sub: String? = null,
    /** Tells headings apart (pages have their own id). */
    val id: Int = 0,
    /** Front pages: the [FrontPage] name. */
    val kind: String? = null,
) {
    val key: String get() = if (page != null) "page-$page" else "heading-$id"
    val isHeading: Boolean get() = page == null
}

/**
 * How a book is put together: its pages in reading order with the chapters and sub-headings
 * between them. A page belongs to the last heading before it. Plain Kotlin.
 *
 * Stored as JSON on the journal; null (books from before it existed) reads the old way, by date,
 * with chapters starting at the pages that name them. Pages the stored outline doesn't list (new
 * ones) come last, and entries whose page isn't there (in the Trash) are skipped but kept, so a
 * restored page goes back to its place.
 */
object BookOutline {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(entries: List<OutlineEntry>): String = json.encodeToString(entries)

    fun decode(stored: String?): List<OutlineEntry>? =
        stored?.let { runCatching { json.decodeFromString<List<OutlineEntry>>(it) }.getOrNull() }

    /** The outline to show: [stored] matched up with the pages the book has now. */
    fun of(stored: String?, pages: List<JournalPage>): List<OutlineEntry> {
        val byDate = pages.sortedWith(compareBy({ it.day }, { it.id }))
        val saved = decode(stored)
        if (saved == null) {
            var id = 0
            return byDate.flatMap { p ->
                listOfNotNull(p.chapter?.let { OutlineEntry(chapter = it, id = ++id) }, OutlineEntry(page = p.id))
            }
        }
        val live = pages.mapTo(HashSet()) { it.id }
        val shown = saved.filter { it.page == null || it.page in live }.distinctBy { it.key }
        val listed = shown.mapNotNullTo(HashSet()) { it.page }
        return shown + byDate.filter { it.id !in listed }.map { OutlineEntry(page = it.id) }
    }

    /** [pages] in reading order. */
    fun ordered(stored: String?, pages: List<JournalPage>): List<JournalPage> {
        val byId = pages.associateBy { it.id }
        return of(stored, pages).mapNotNull { e -> e.page?.let(byId::get) }
    }

    /** Puts entries of [stored] that [shown] left out (pages in the Trash) back beside their old neighbour. */
    fun keepHidden(stored: String?, shown: List<OutlineEntry>, before: List<OutlineEntry>): List<OutlineEntry> {
        val saved = decode(stored) ?: return shown
        val visible = before.mapTo(HashSet()) { it.key }
        val out = shown.toMutableList()
        var previous: String? = null
        for (e in saved) {
            if (e.page != null && e.key !in visible) {
                val at = if (previous == null) 0 else out.indexOfFirst { it.key == previous } + 1
                // Its neighbour is gone (a removed heading): the end is the safe place.
                out.add(if (previous != null && at == 0) out.size else at, e)
            }
            previous = e.key
        }
        return out
    }

    /** The entries in the order of [keys]; any that [keys] doesn't mention stay after the entry they followed. */
    fun arrange(entries: List<OutlineEntry>, keys: List<String>): List<OutlineEntry> {
        val byKey = entries.associateBy { it.key }
        val out = keys.distinct().mapNotNullTo(mutableListOf(), byKey::get)
        val placed = out.mapTo(HashSet()) { it.key }
        entries.forEachIndexed { i, e ->
            if (e.key !in placed) {
                val at = if (i == 0) 0 else out.indexOfFirst { it.key == entries[i - 1].key } + 1
                out.add(at, e)
                placed += e.key
            }
        }
        return out
    }

    private fun nextId(entries: List<OutlineEntry>) = (entries.maxOfOrNull { it.id } ?: 0) + 1

    private fun heading(entries: List<OutlineEntry>, name: String, sub: Boolean) =
        if (sub) OutlineEntry(sub = name, id = nextId(entries)) else OutlineEntry(chapter = name, id = nextId(entries))

    /** A new heading at the end of the book, ahead of the [blank] pages waiting there to be written on. */
    fun addHeading(entries: List<OutlineEntry>, name: String, sub: Boolean, blank: Set<Long> = emptySet()): List<OutlineEntry> {
        val at = entries.indexOfLast { it.page == null || it.page !in blank } + 1
        return entries.toMutableList().apply { add(at, heading(entries, name, sub)) }
    }

    /** A new heading right before a page. */
    fun startAt(entries: List<OutlineEntry>, page: Long, name: String, sub: Boolean): List<OutlineEntry> {
        val at = entries.indexOfFirst { it.page == page }
        if (at < 0) return entries
        return entries.toMutableList().apply { add(at, heading(entries, name, sub)) }
    }

    fun rename(entries: List<OutlineEntry>, id: Int, name: String): List<OutlineEntry> = entries.map {
        if (!it.isHeading || it.id != id) it else if (it.chapter != null) it.copy(chapter = name) else it.copy(sub = name)
    }

    /** Takes a heading out; its pages join whatever comes before. */
    fun remove(entries: List<OutlineEntry>, id: Int): List<OutlineEntry> = entries.filterNot { it.isHeading && it.id == id }

    /** Where the run of pages under heading [id] ends (exclusive): the next heading, or for a chapter the next chapter. */
    fun endOf(entries: List<OutlineEntry>, id: Int): Int {
        val at = entries.indexOfFirst { it.isHeading && it.id == id }
        if (at < 0) return entries.size
        val chapter = entries[at].chapter != null
        for (i in at + 1 until entries.size) if (entries[i].chapter != null || (!chapter && entries[i].isHeading)) return i
        return entries.size
    }

    /** Places [page] at [index], taking it out of wherever it was. */
    fun place(entries: List<OutlineEntry>, page: Long, index: Int, kind: FrontPage? = null): List<OutlineEntry> {
        val old = entries.indexOfFirst { it.page == page }
        val out = entries.toMutableList()
        if (old >= 0) out.removeAt(old)
        val at = if (old in 0 until index) index - 1 else index
        out.add(at.coerceIn(0, out.size), OutlineEntry(page = page, kind = kind?.name))
        return out
    }

    /** Where the next front page goes: after the front pages already opening the book. */
    fun frontEnd(entries: List<OutlineEntry>): Int = entries.indexOfFirst { it.kind == null }.let { if (it < 0) entries.size else it }

    /**
     * The outline as rows that move together. Normally each entry is its own row; while a chapter
     * is dragged each chapter folds up with everything in it, so it can only land between chapters.
     */
    fun rows(entries: List<OutlineEntry>, foldChapters: Boolean): List<List<OutlineEntry>> {
        if (!foldChapters) return entries.map { listOf(it) }
        val rows = mutableListOf<MutableList<OutlineEntry>>()
        var inChapter = false
        for (e in entries) {
            if (e.chapter != null) inChapter = true
            if (e.chapter != null || !inChapter) rows += mutableListOf(e) else rows.last() += e
        }
        return rows
    }

    /** Each page's number in the book, from 1. */
    fun numbers(entries: List<OutlineEntry>): Map<Long, Int> =
        entries.mapNotNull { it.page }.withIndex().associate { (i, p) -> p to i + 1 }

    /** The chapter a page is in, if any. */
    fun chapterOf(entries: List<OutlineEntry>, page: Long): String? {
        val at = entries.indexOfFirst { it.page == page }
        return if (at < 0) null else entries.subList(0, at).lastOrNull { it.chapter != null }?.chapter
    }
}

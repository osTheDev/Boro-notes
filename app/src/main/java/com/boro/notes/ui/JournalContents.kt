package com.boro.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.boro.notes.data.BookOutline
import com.boro.notes.data.FrontPage
import com.boro.notes.data.JournalPage
import com.boro.notes.data.OutlineEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

const val TAG_BOOK_ADD = "bookAdd"
const val TAG_OUTLINE = "bookOutline"
const val TAG_INDEX_PAGE = "indexPage"

/** Width of the grip at the end of each row, where a touch drags instead of scrolling. */
private val GRIP = 44.dp

private fun FrontPage.icon(): ImageVector = when (this) {
    FrontPage.INTRO -> Icons.Filled.AutoStories
    FrontPage.INDEX -> Icons.AutoMirrored.Filled.FormatListBulleted
    FrontPage.ABOUT -> Icons.Filled.Info
    FrontPage.DEDICATION -> Icons.Filled.FavoriteBorder
}

/** A heading being named: a new one (at [page], or at the end of the book), or the one in [entry]. */
internal data class HeadingEdit(val entry: OutlineEntry? = null, val page: Long? = null, val sub: Boolean = false)

/** Everything that can be added to a book, in one popup. */
@Composable
internal fun BookAddMenu(ink: Color, onPage: () -> Unit, onHeading: (sub: Boolean) -> Unit, onFront: (FrontPage) -> Unit) {
    CompositionLocalProvider(LocalContentColor provides ink) {
        ToolPopup(Icons.Filled.Add, "Add to the book", TAG_BOOK_ADD) { close ->
            ActionRow(Icons.AutoMirrored.Filled.NoteAdd, "Page", "add-page") { close(); onPage() }
            ActionRow(Icons.Filled.Bookmark, "Chapter", TAG_NEW_CHAPTER) { close(); onHeading(false) }
            ActionRow(Icons.Filled.Title, "Sub-heading", "add-sub") { close(); onHeading(true) }
            PopupSection("Front of the book") {}
            FrontPage.entries.forEach { kind ->
                ActionRow(kind.icon(), kind.label, "add-${kind.name.lowercase()}") { close(); onFront(kind) }
            }
        }
    }
}

/** Names a chapter or sub-heading, and saves, renames or removes it. */
@Composable
internal fun HeadingDialog(vm: JournalViewModel, edit: HeadingEdit, onDismiss: () -> Unit) {
    val entry = edit.entry
    var name by remember { mutableStateOf(entry?.chapter ?: entry?.sub.orEmpty()) }
    var sub by remember { mutableStateOf(entry?.sub != null || edit.sub) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    entry != null -> if (sub) "Sub-heading" else "Chapter"
                    edit.page != null -> "Start here"
                    else -> if (sub) "New sub-heading" else "New chapter"
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (entry == null) ChoiceChips(listOf("Chapter", "Sub-heading"), if (sub) 1 else 0, "heading-kind") { sub = it == 1 }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    placeholder = { Text(if (sub) "Sub-heading" else "Chapter name") },
                    modifier = Modifier.fillMaxWidth().testTag(TAG_CHAPTER_NAME),
                )
                if (entry != null) Text("Removing it keeps its pages in the book.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    when {
                        entry != null -> vm.renameHeading(entry.id, name)
                        edit.page != null -> vm.startHeading(edit.page, name, sub)
                        else -> vm.addHeading(name, sub)
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag(TAG_CHAPTER_SAVE),
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (entry != null) TextButton(onClick = { onDismiss(); vm.removeHeading(entry.id) }, modifier = Modifier.testTag("chapter-remove")) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/**
 * The book's outline: pages under their chapters and sub-headings, in reading order. Dragging the
 * grip at the end of a row moves it: a page anywhere, a sub-heading to where it should start, a
 * chapter together with everything in it (the chapters fold up while it moves).
 */
@Composable
internal fun OutlineList(
    entries: List<OutlineEntry>,
    pages: Map<Long, JournalPage>,
    titleOf: (JournalPage) -> String,
    showing: Set<Long>,
    ink: Color,
    paper: Color,
    accent: Color,
    onOpen: (Long) -> Unit,
    onHeading: (HeadingEdit) -> Unit,
    onAddPage: (heading: Int) -> Unit,
    onArrange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    /** Colour of the date stamps, which carry white text. */
    stamp: Color = accent,
    /** Off in read only: just the list, nothing to change. */
    editable: Boolean = true,
    /** Pages carry a date stamp and first line (the dated list) rather than their page number. */
    dates: Boolean = false,
    onSorting: (Boolean) -> Unit = {},
) {
    val list = rememberLazyListState((entries.indexOfFirst { it.page in showing } - 3).coerceAtLeast(0))
    // While dragging (and until the new order is saved) the rows as they'd land; null follows [entries].
    var moved by remember { mutableStateOf<List<List<OutlineEntry>>?>(null) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var grab by remember { mutableFloatStateOf(0f) }
    // Room above and below while the chapters are folded, so the held one stays under the finger.
    var padTop by remember { mutableFloatStateOf(0f) }
    var padBottom by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(entries) { moved = null; dragKey = null; padTop = 0f; padBottom = 0f }
    val rows = moved ?: remember(entries) { BookOutline.rows(entries, foldChapters = false) }
    val numbers = remember(rows) { BookOutline.numbers(rows.flatten()) }
    val current by rememberUpdatedState(entries)
    val arrange by rememberUpdatedState(onArrange)
    val sorting by rememberUpdatedState(onSorting)
    val gripPx = with(LocalDensity.current) { GRIP.toPx() }
    val edgePx = with(LocalDensity.current) { 56.dp.toPx() }
    val stepPx = with(LocalDensity.current) { 7.dp.toPx() }

    /** Moves the dragged row to where the finger is. */
    fun settle() {
        val order = moved ?: return
        val from = order.indexOfFirst { it.first().key == dragKey }
        val info = list.layoutInfo
        // Wait for the last move to be laid out before judging the next one.
        if (from < 0 || info.totalItemsCount != order.size || info.visibleItemsInfo.none { it.key == dragKey && it.index == from }) return
        val y = pointerY - padTop
        val over = info.visibleItemsInfo.lastOrNull { it.offset <= y } ?: info.visibleItemsInfo.first()
        val middle = over.offset + over.size / 2f
        if (over.index > from && y < middle || over.index < from && y > middle) return
        // A chapter lands between chapters, never among the pages that open the book.
        val first = if (order[from].first().chapter != null) order.indexOfFirst { it.first().chapter != null } else 0
        val to = over.index.coerceAtLeast(first)
        if (to == from) return
        // The list holds on to its top row; without this it would scroll along with it.
        if (from == list.firstVisibleItemIndex || to == list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        moved = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    // A quick drag can outrun the layout, so catch up with the finger as soon as it's settled.
    LaunchedEffect(dragKey) { if (dragKey != null) snapshotFlow { list.layoutInfo }.collect { settle() } }

    /** Folds the chapters up around the one held at [top], rather than letting it jump away from the finger. */
    fun fold(key: String, top: Float) {
        val folded = BookOutline.rows(current, foldChapters = true)
        val at = folded.indexOfFirst { it.first().key == key }
        val sizes = list.layoutInfo.visibleItemsInfo.associate { it.key to it.size }
        val above = folded.take(at).sumOf { row -> sizes[row.first().key] ?: gripPx.toInt() }
        padTop = (top - above).coerceAtLeast(0f)
        padBottom = if (padTop > 0f) 0f else list.layoutInfo.viewportSize.height / 2f
        moved = folded
        list.requestScrollToItem(at, (padTop - top).toInt())
    }

    // Held near the top or bottom, the list scrolls along.
    val edge by remember {
        derivedStateOf {
            val height = list.layoutInfo.viewportSize.height
            when {
                dragKey == null -> 0
                pointerY < edgePx -> -1
                pointerY > height - edgePx -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(edge) {
        while (edge != 0) {
            withFrameNanos {}
            if (list.scrollBy(edge * stepPx) == 0f) break
            settle()
        }
    }

    LazyColumn(
        modifier
            .testTag(TAG_OUTLINE)
            .pointerInput(editable) {
                if (!editable) return@pointerInput
                // Watched here rather than on each row, because the rows move under the finger.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val y = down.position.y
                    if (down.position.x < size.width - gripPx) return@awaitEachGesture
                    val row = list.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return@awaitEachGesture
                    down.consume()
                    sorting(true)
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            if (dragKey == null) {
                                if (abs(change.position.y - y) < viewConfiguration.touchSlop) continue
                                val entry = current.firstOrNull { it.key == row.key } ?: break
                                grab = y - row.offset
                                if (entry.chapter != null) fold(entry.key, row.offset.toFloat()) else moved = BookOutline.rows(current, foldChapters = false)
                                dragKey = entry.key
                            }
                            // The book changed underneath (moved was reset): let go.
                            if (moved == null) break
                            pointerY = change.position.y
                            settle()
                        }
                    } finally {
                        val order = moved?.flatten()
                        if (dragKey != null && order != null) {
                            if (order == current) moved = null
                            else {
                                moved = order.map { listOf(it) }
                                arrange(order.map { it.key })
                            }
                        }
                        if (order != null && (padTop > 0f || padBottom > 0f)) {
                            // Unfolding again: the chapter stays where it was let go.
                            val at = order.indexOfFirst { it.key == dragKey }
                            if (at >= 0) list.requestScrollToItem(at, (grab - pointerY).toInt())
                        }
                        padTop = 0f
                        padBottom = 0f
                        dragKey = null
                        sorting(false)
                    }
                }
            },
        state = list,
        contentPadding = with(LocalDensity.current) { PaddingValues(top = padTop.toDp(), bottom = padBottom.toDp()) },
    ) {
        itemsIndexed(rows, key = { _, row -> row.first().key }) { index, row ->
            val entry = row.first()
            val dragged = entry.key == dragKey
            Box(
                Modifier
                    .then(if (dragged) Modifier.zIndex(1f) else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                    .graphicsLayer {
                        if (dragged) {
                            val at = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == entry.key }?.offset
                            if (at != null) translationY = pointerY - padTop - grab - at
                            shadowElevation = 6.dp.toPx()
                        }
                    }
                    .background(if (dragged) paper else Color.Transparent),
            ) {
                val page = entry.page?.let(pages::get)
                val headed = rows.getOrNull(index - 1)?.last()?.isHeading == true
                val indent = if (dates) 12.dp else {
                    val above = rows.subList(0, index).flatten().lastOrNull { it.isHeading }
                    when {
                        above == null -> 16.dp
                        above.sub != null -> 40.dp
                        else -> 28.dp
                    }
                }
                if (entry.isHeading) {
                    val empty = row.size == 1 && rows.getOrNull(index + 1)?.first().let { it == null || it.chapter != null || (entry.sub != null && it.isHeading) }
                    HeadingRow(entry, row.count { it.page != null }.takeIf { row.size > 1 }, empty && dragKey == null, ink, accent, editable, onHeading, onAddPage)
                } else if (page != null) {
                    PageRow(
                        entry, page, titleOf(page), numbers[page.id] ?: 0, page.id in showing, indent, ink, accent, stamp, editable, dates,
                        onOpen = { onOpen(page.id) },
                        onStart = if (headed || entry.kind != null) null else ({ onHeading(HeadingEdit(page = page.id)) }),
                    )
                }
            }
        }
    }
}

@Composable
private fun Grip(key: String, ink: Color) {
    Box(
        Modifier.width(GRIP).heightIn(min = 44.dp).semantics(mergeDescendants = true) { contentDescription = "Drag to move" }.testTag("drag-$key"),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.DragHandle, null, tint = ink.copy(alpha = 0.45f), modifier = Modifier.size(20.dp)) }
}

@Composable
private fun HeadingRow(
    entry: OutlineEntry,
    /** Folded up for dragging: how many pages move with it. */
    folded: Int?,
    empty: Boolean,
    ink: Color,
    accent: Color,
    editable: Boolean,
    onHeading: (HeadingEdit) -> Unit,
    onAddPage: (Int) -> Unit,
) {
    val sub = entry.sub != null
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = editable) { onHeading(HeadingEdit(entry = entry)) }
            .padding(start = if (sub) 28.dp else 16.dp, top = if (sub) 0.dp else 8.dp)
            .heightIn(min = 44.dp)
            .testTag(entry.key),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.chapter ?: entry.sub.orEmpty(),
                style = if (sub) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                fontWeight = if (sub) FontWeight.Medium else FontWeight.SemiBold,
                fontStyle = if (sub) FontStyle.Italic else FontStyle.Normal,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val hint = when {
                folded != null -> if (folded == 1) "1 page" else "$folded pages"
                empty && editable -> "Nothing here yet. Tap + or drag pages in."
                else -> null
            }
            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.55f))
        }
        if (editable) {
            IconButton(onClick = { onAddPage(entry.id) }, modifier = Modifier.testTag("add-in-${entry.key}")) {
                Icon(Icons.Filled.Add, "Add a page here", tint = ink.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
            }
            Grip(entry.key, ink)
        }
    }
}

@Composable
private fun PageRow(
    entry: OutlineEntry,
    page: JournalPage,
    title: String,
    number: Int,
    showing: Boolean,
    indent: androidx.compose.ui.unit.Dp,
    ink: Color,
    accent: Color,
    stamp: Color,
    editable: Boolean,
    dates: Boolean,
    onOpen: () -> Unit,
    onStart: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (showing) ink.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onOpen)
            .padding(start = indent)
            .heightIn(min = 44.dp)
            .testTag("page-${page.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val kind = FrontPage.entries.firstOrNull { it.name == entry.kind }
        val date = LocalDate.ofEpochDay(page.day)
        if (kind != null) {
            Icon(kind.icon(), null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
        } else if (dates) {
            DateStamp(date, stamp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(
                title.ifBlank { if (dates) date.format(DateTimeFormatter.ofPattern("EEEE")) else "Untitled page" },
                style = if (dates) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge,
                fontFamily = if (dates) null else FontFamily.Serif,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (dates && kind == null && page.body.isNotBlank()) {
                Text(page.body.lineSequence().first(), style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (editable && onStart != null) {
            IconButton(onClick = onStart, modifier = Modifier.size(36.dp).testTag("start-chapter-${page.id}")) {
                Icon(Icons.Filled.BookmarkAdd, "Start a chapter here", tint = ink.copy(alpha = 0.45f), modifier = Modifier.size(20.dp))
            }
        }
        if (!dates) {
            Text("$number", style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Serif, color = ink.copy(alpha = 0.6f), modifier = Modifier.padding(start = 6.dp, end = if (editable) 0.dp else 16.dp))
        }
        if (editable) Grip(entry.key, ink)
    }
}

/** The book's index page: chapters, sub-headings and pages with their page numbers, always up to date. Tap one to turn to it. */
@Composable
internal fun IndexPage(
    entries: List<OutlineEntry>,
    pages: Map<Long, JournalPage>,
    titleOf: (JournalPage) -> String,
    ink: Color,
    accent: Color,
    onOpen: (Long) -> Unit,
) {
    val numbers = remember(entries) { BookOutline.numbers(entries) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 32.dp).testTag(TAG_INDEX_PAGE),
    ) {
        Text("Index", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif, color = ink, modifier = Modifier.padding(bottom = 8.dp))
        var level = 0
        entries.forEachIndexed { i, e ->
            val page = e.page?.let(pages::get)
            when {
                e.isHeading -> {
                    level = if (e.chapter != null) 1 else 2
                    val end = BookOutline.endOf(entries, e.id)
                    val first = entries.subList(i, end).firstNotNullOfOrNull { it.page }
                    IndexLine(e.chapter ?: e.sub.orEmpty(), first?.let(numbers::get), if (e.sub != null) 12 else 0, accent, chapter = e.chapter != null, heading = true, tag = "index-${e.key}") { first?.let(onOpen) }
                }
                page != null && e.kind != FrontPage.INDEX.name -> {
                    // Pages nobody has named or written on yet aren't worth listing.
                    val title = titleOf(page).ifBlank { page.body.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty() }
                    if (title.isNotEmpty()) IndexLine(title, numbers[page.id], level * 12, ink, chapter = false, heading = false, tag = "index-${e.key}") { onOpen(page.id) }
                }
            }
        }
        if (entries.none { it.isHeading } && numbers.size <= 1) {
            Text("Chapters and pages show up here by themselves.", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun IndexLine(text: String, number: Int?, indent: Int, color: Color, chapter: Boolean, heading: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = number != null, onClick = onClick).padding(start = indent.dp, top = if (chapter) 14.dp else 6.dp, bottom = 6.dp).testTag(tag),
        verticalAlignment = Alignment.Bottom,
    ) {
        val style = if (chapter) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge
        var textEnd by remember { mutableFloatStateOf(0f) }
        // A row of dots runs from the title across to the page number.
        Box(
            Modifier.weight(1f).drawBehind {
                val from = textEnd + 8.dp.toPx()
                val to = size.width - 8.dp.toPx()
                val y = size.height - 6.dp.toPx()
                if (number != null && from < to) drawLine(
                    color.copy(alpha = 0.4f), Offset(from, y), Offset(to, y),
                    1.6.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(0.1f, 6.dp.toPx())),
                )
            },
        ) {
            Text(
                text, style = style, fontFamily = FontFamily.Serif, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (chapter) FontWeight.SemiBold else FontWeight.Normal,
                fontStyle = if (heading && !chapter) FontStyle.Italic else FontStyle.Normal,
                onTextLayout = { textEnd = it.size.width.toFloat() },
            )
        }
        if (number != null) Text("$number", style = style, fontFamily = FontFamily.Serif, color = color)
    }
}

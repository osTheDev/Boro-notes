package com.boro.notes.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.TextFormat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.data.BookOutline
import com.boro.notes.data.FrontPage
import com.boro.notes.data.Journal
import com.boro.notes.data.JournalPage
import com.boro.notes.data.OutlineEntry
import com.boro.notes.ui.theme.HomePattern
import com.boro.notes.notes.NoteDoc
import com.boro.notes.notes.Paper
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val TAG_JOURNAL = "journalScreen"
const val TAG_NEW_JOURNAL = "newJournal"
const val TAG_CLOSED_BOOK = "closedBook"
const val TAG_OPEN_HERE = "openHere"
const val TAG_OPEN_BOOK = "openBook"
const val TAG_PAGE_LIST = "pageList"
const val TAG_PAGE_TITLE = "pageTitle"
const val TAG_TODAY_PAGE = "todayPage"
const val TAG_COVER_TITLE = "coverTitle"
const val TAG_COVER_SAVE = "coverSave"
const val TAG_BOOK_VIEW = "bookView"
const val TAG_NEW_PAGE = "page-new"
const val TAG_LIST_NEW_PAGE = "page-list-new"
const val TAG_CONTENTS = "spreadContents"
const val TAG_BOOK_PAPER = "bookPaper"
const val TAG_SPREAD_TOOLBAR = "spreadToolbar"
const val TAG_NEW_CHAPTER = "newChapter"
const val TAG_CHAPTER_NAME = "chapterName"
const val TAG_CHAPTER_SAVE = "chapterSave"
const val TAG_BOOK_SPREAD = "bookSpread"
const val TAG_BOOK_INFO = "bookInfo"
const val TAG_READ_MODE = "readMode"
const val TAG_LEFT_PAGE = "leftPage"
const val TAG_RIGHT_PAGE = "rightPage"

/** Cover colours: indigo, rust, sage, ochre, plum, teal, oxblood, slate (same as the punch cards). */
private fun coverColor(i: Int) = PUNCH_COLORS[i.mod(PUNCH_COLORS.size)]

/** Cover patterns, stitched over the cloth. */
private val COVER_PATTERNS = HomePattern.entries

/**
 * Journals: a shelf of books. On the cover screen a picked book stays closed (its cover fills the
 * screen) until the phone is unfolded, then it opens to its dated pages.
 */
@Composable
fun JournalScreen(vm: JournalViewModel, wide: Boolean) {
    val journals by vm.journals.collectAsStateWithLifecycle()
    val openId by vm.openId.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.flush() }
    val book = journals.firstOrNull { it.id == openId }
    Box(Modifier.fillMaxSize().testTag(TAG_JOURNAL)) {
        if (book == null) {
            Shelf(journals, wide, vm)
        } else {
            BackHandler { vm.closeBook() }
            var openHere by rememberSaveable(book.id) { mutableStateOf(false) }
            if (wide || openHere) {
                OpenBook(vm, book, wide, onBack = { if (wide) vm.closeBook() else openHere = false })
            } else {
                ClosedBook(book, vm, onOpenHere = { openHere = true })
            }
        }
    }
}

/** What the cover editor is editing: a new book, or an existing one. */
private data class CoverDraft(val id: Long?, val title: String, val color: Int, val pattern: Int, val paper: Paper = JournalViewModel.JOURNAL_PAPER)

private fun Journal.draft() = CoverDraft(id, title, color, pattern, NoteDoc.decodePaper(paper) ?: JournalViewModel.JOURNAL_PAPER)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun Shelf(journals: List<Journal>, wide: Boolean, vm: JournalViewModel) {
    var draft by remember { mutableStateOf<CoverDraft?>(null) }
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().background(cs.background)) {
        val columns = when {
            maxWidth >= 840.dp -> 5
            maxWidth >= 600.dp -> 4
            else -> 2
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text("Journals", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (journals.isEmpty()) "Start a book for field notes, days, anything worth keeping"
                    else "Tap a book to pick it · hold to change its cover",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
            draft?.let { d ->
                CoverEditor(
                    d,
                    onChange = { draft = it },
                    onSave = {
                        if (d.id == null) vm.createJournal(d.title, d.color, d.pattern, d.paper)
                        else journals.firstOrNull { it.id == d.id }?.let { vm.updateJournal(it.copy(title = d.title, color = d.color, pattern = d.pattern, paper = NoteDoc.encodePaper(d.paper))) }
                        draft = null
                    },
                    onCancel = { draft = null },
                    onDelete = d.id?.let { id -> { vm.trashJournal(id); draft = null } },
                )
            }
            val tiles: List<Journal?> = journals + listOf(null)
            tiles.chunked(columns).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEachIndexed { c, j ->
                        val mod = Modifier.weight(1f).popIn(r * columns + c)
                        if (j == null) {
                            NewBook(mod) { draft = CoverDraft(null, "", journals.size % PUNCH_COLORS.size, 1) }
                        } else {
                            Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
                                BookCover(
                                    j.title, j.color, j.pattern,
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { vm.select(j.id) },
                                            onLongClick = { draft = j.draft() },
                                        )
                                        .testTag("book-${j.id}"),
                                )
                                Text(
                                    "Updated ${shortDate(j.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The "+ New journal" spot on the shelf: an empty book outline in running stitch. */
@Composable
private fun NewBook(modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .aspectRatio(0.72f)
            // Clickable outside the clip: hit tests on uneven rounded corners need Path ops.
            .clickable(onClick = onClick)
            .testTag(TAG_NEW_JOURNAL)
            .clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp, topStart = 4.dp, bottomStart = 4.dp))
            .background(cs.surfaceContainerLow)
            .drawBehind {
                val i = 6.dp.toPx()
                drawRoundRect(
                    cs.outline,
                    topLeft = Offset(i, i),
                    size = Size(size.width - 2 * i, size.height - 2 * i),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx()))),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Add, null, tint = cs.primary, modifier = Modifier.size(36.dp))
            Text("New journal", style = MaterialTheme.typography.labelLarge, color = cs.primary)
        }
    }
}

/** Title, cloth colour and stitch pattern for a book. Inline (not a dialog) so it sits on the shelf. */
@Composable
private fun CoverEditor(
    draft: CoverDraft,
    onChange: (CoverDraft) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete && onDelete != null) {
        ConfirmDeleteDialog("“${draft.title.ifBlank { "Journal" }}”", onConfirm = onDelete, onDismiss = { confirmDelete = false })
    }
    Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 2.dp, color = cs.surfaceContainer) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BookCover(draft.title, draft.color, draft.pattern, Modifier.width(96.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (draft.id == null) "New journal" else "Edit cover", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { onChange(draft.copy(title = it)) },
                    label = { Text("Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().liftAboveKeyboard().testTag(TAG_COVER_TITLE),
                )
                SwatchPicker(selected = draft.color, onPick = { onChange(draft.copy(color = it)) }, tagPrefix = "cover-colour", swatch = 32.dp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COVER_PATTERNS.forEachIndexed { i, p ->
                        val selected = draft.pattern == i
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Canvas(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(coverColor(draft.color))
                                    .border(if (selected) 3.dp else 0.dp, if (selected) cs.onSurface else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { onChange(draft.copy(pattern = i)) }
                                    .testTag("cover-pattern-$i"),
                            ) { drawHomePattern(p, Color.White.copy(alpha = 0.55f), 14.dp.toPx()) }
                            Text(p.label.substringBefore(' '), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                // The paper every page in the book is on; a page can still have its own from its toolbar.
                Text("Pages", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                Column(Modifier.testTag(TAG_BOOK_PAPER)) { PageMenu(draft.paper) { onChange(draft.copy(paper = it)) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onSave, modifier = Modifier.testTag(TAG_COVER_SAVE)) { Text(if (draft.id == null) "Make book" else "Save") }
                    TextButton(onClick = onCancel) { Text("Cancel") }
                    Spacer(Modifier.weight(1f))
                    if (onDelete != null) {
                        IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("cover-delete")) {
                            Icon(Icons.Filled.Delete, "Delete journal", tint = cs.error)
                        }
                    }
                }
            }
        }
    }
}

/** A cloth-bound book: coloured cover, stitched pattern, a darker spine and a title label. */
@Composable
private fun BookCover(title: String, color: Int, pattern: Int, modifier: Modifier, big: Boolean = false) {
    val cloth = coverColor(color)
    val dark = lerp(cloth, Color.Black, 0.3f)
    val shape = RoundedCornerShape(topEnd = if (big) 22.dp else 12.dp, bottomEnd = if (big) 22.dp else 12.dp, topStart = 4.dp, bottomStart = 4.dp)
    Box(
        modifier
            .aspectRatio(0.72f)
            .clip(shape)
            .background(cloth)
            .drawBehind {
                drawHomePattern(COVER_PATTERNS[pattern.mod(COVER_PATTERNS.size)], Color.White.copy(alpha = 0.16f), (if (big) 34 else 20).dp.toPx())
                // Spine, with a running stitch where the cover folds.
                val spine = size.width * 0.1f
                drawRect(dark.copy(alpha = 0.85f), size = Size(spine, size.height))
                drawLine(
                    Color.White.copy(alpha = 0.5f), Offset(spine + 4.dp.toPx(), 6.dp.toPx()), Offset(spine + 4.dp.toPx(), size.height - 6.dp.toPx()),
                    1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // The title label, like a paper plate glued on the cloth.
        Box(
            Modifier
                .padding(start = if (big) 30.dp else 14.dp, end = if (big) 22.dp else 8.dp)
                .clip(RoundedCornerShape(if (big) 10.dp else 6.dp))
                .background(Color(0xFFF7F0E1))
                .border(1.dp, dark.copy(alpha = 0.4f), RoundedCornerShape(if (big) 10.dp else 6.dp))
                .padding(horizontal = if (big) 18.dp else 8.dp, vertical = if (big) 14.dp else 6.dp),
        ) {
            Text(
                title.ifBlank { "Journal" },
                style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF2B2420),
                textAlign = TextAlign.Center,
                maxLines = if (big) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Cover screen: the picked book shown closed, waiting to be unfolded. */
@Composable
private fun ClosedBook(book: Journal, vm: JournalViewModel, onOpenHere: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<CoverDraft?>(null) }
    // The book drops onto the table with a little bounce.
    val drop = remember(book.id) { Animatable(0.85f) }
    LaunchedEffect(book.id) { drop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
    Column(
        Modifier
            .fillMaxSize()
            .background(cs.surfaceContainerLowest)
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(20.dp)
            .testTag(TAG_CLOSED_BOOK),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::closeBook, modifier = Modifier.testTag("journal-shelf")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the shelf")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { editing = book.draft() }, modifier = Modifier.testTag("journal-edit-cover")) {
                Icon(Icons.Filled.Edit, "Edit cover")
            }
        }
        val e = editing
        if (e != null) {
            CoverEditor(
                e,
                onChange = { editing = it },
                onSave = { vm.updateJournal(book.copy(title = e.title, color = e.color, pattern = e.pattern, paper = NoteDoc.encodePaper(e.paper))); editing = null },
                onCancel = { editing = null },
                onDelete = { vm.trashJournal(book.id); editing = null },
            )
        } else {
            BookCover(
                book.title, book.color, book.pattern,
                Modifier
                    .fillMaxWidth(0.78f)
                    .widthIn(max = 360.dp)
                    .graphicsLayer { scaleX = drop.value; scaleY = drop.value; rotationZ = (1f - drop.value) * -12f },
                big = true,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.UnfoldMore, null, tint = cs.primary, modifier = Modifier.graphicsLayer { rotationZ = 90f })
            Spacer(Modifier.width(8.dp))
            Text("Unfold your phone to open", style = MaterialTheme.typography.titleMedium, color = cs.primary)
        }
        OutlinedButton(onClick = onOpenHere, modifier = Modifier.testTag(TAG_OPEN_HERE)) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open here instead")
        }
    }
}

/** The open book: its dated pages beside (or, on the cover screen, instead of) the page being written. */
@Composable
private fun OpenBook(vm: JournalViewModel, book: Journal, wide: Boolean, onBack: () -> Unit) {
    val pages by vm.pages.collectAsStateWithLifecycle()
    val page by vm.page.collectAsStateWithLifecycle()
    val bookView by vm.bookView.collectAsStateWithLifecycle()
    // Book view writes both facing pages in place, so there's no single page to open first.
    LaunchedEffect(book.id, wide && bookView) { if (!(wide && bookView)) vm.openFirstPage() }
    // The cover swings open the first time the book is shown open.
    val swing = remember(book.id) { Animatable(0f) }
    LaunchedEffect(book.id) { swing.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    var listOpen by rememberSaveable(book.id) { mutableStateOf(false) }
    val outline by vm.outline.collectAsStateWithLifecycle()
    var heading by remember { mutableStateOf<HeadingEdit?>(null) }
    heading?.let { HeadingDialog(vm, it, onDismiss = { heading = null }) }

    Box(Modifier.fillMaxSize().testTag(TAG_OPEN_BOOK)) {
        if (wide && bookView) {
            // Book view is the default when unfolded, so back closes the book.
            BookSpread(vm, book, pages, onBack = onBack)
        } else if (wide) {
            Row(Modifier.fillMaxSize()) {
                PageList(
                    vm, book, pages, outline, page?.id,
                    onOpen = vm::openPage,
                    onToday = vm::newPageToday,
                    onNew = vm::newPage,
                    onBack = onBack,
                    onHeading = { heading = it },
                    modifier = Modifier.width(300.dp).fillMaxHeight(),
                )
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val p = page
                    if (p != null) PageEditor(vm, book, p, wide = true, nav = {}, extra = { BookViewToggle(vm, on = false) })
                    else EmptyPage(vm::newPageToday)
                }
            }
        } else if (listOpen || page == null) {
            PageList(
                vm, book, pages, outline, page?.id,
                onOpen = { vm.openPage(it); listOpen = false },
                onToday = { vm.newPageToday(); listOpen = false },
                onNew = { vm.newPage(); listOpen = false },
                onBack = { if (listOpen && page != null) listOpen = false else onBack() },
                onHeading = { heading = it },
                onAdded = { listOpen = false },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            BackHandler { onBack() }
            PageEditor(
                vm, book, page!!, wide = false,
                nav = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("journal-close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close the book")
                    }
                },
                extra = {
                    IconButton(onClick = vm::newPage, modifier = Modifier.testTag(TAG_NEW_PAGE)) {
                        Icon(Icons.Filled.Add, "New page")
                    }
                    TextButton(onClick = { listOpen = true }, modifier = Modifier.testTag("journal-pages")) { Text("Pages") }
                },
            )
        }
        // Book view opens straight onto the spread; the swinging cover is for the other layouts.
        if (swing.value < 1f && !(wide && bookView)) {
            // The front cover, hinged on the left, turning away to show the pages.
            BookCover(
                book.title, book.color, book.pattern,
                Modifier
                    .fillMaxHeight()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = -110f * swing.value
                        cameraDistance = 16f * density
                        alpha = if (swing.value > 0.8f) (1f - swing.value) * 5f else 1f
                    },
                big = true,
            )
        }
    }
}

/** Switches the open book between the normal layout and the full-screen two-page spread. */
@Composable
private fun BookViewToggle(vm: JournalViewModel, on: Boolean) {
    IconButton(onClick = { vm.setBookView(!on) }, modifier = Modifier.testTag(TAG_BOOK_VIEW)) {
        Icon(if (on) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull, if (on) "Leave book view" else "Book view")
    }
}

/**
 * The whole inner screen as an open book: the cloth cover frames two facing pages with a stitched
 * spine between. Both pages are written in place, like a real book; swipe across them to turn to
 * the next two. The contents (titles grouped by chapter) open over the left page.
 */
@Composable
private fun BookSpread(vm: JournalViewModel, book: Journal, pages: List<JournalPage>, onBack: () -> Unit) {
    val cloth = coverColor(book.color)
    val spine = lerp(cloth, Color.Black, 0.3f)
    val paperColor = Color(0xFFFBF5E6)
    val ink = Color(0xFF3A322C)
    // Even corners: uneven rounded clips hit-test through Path ops, which tests can't run.
    val pageShape = RoundedCornerShape(8.dp)
    val formatPinned by vm.formatPinned.collectAsStateWithLifecycle()
    val reading by vm.reading.collectAsStateWithLifecycle()
    val spreadAt by vm.spread.collectAsStateWithLifecycle()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val open by vm.page.collectAsStateWithLifecycle()
    var showContents by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<JournalPage?>(null) }
    // One formatting bar for the spread: it drops down over the page you're not writing on.
    val editors = remember { mutableStateMapOf<String, DocEditor>() }
    var activeSide by remember { mutableStateOf("left") }
    val focusedSide = listOf("left", "right").firstOrNull { editors[it]?.focused != null }
    if (focusedSide != null && focusedSide != activeSide) SideEffect { activeSide = focusedSide }
    // The bar's look, for every book: paper or dark, both dyed to match the cover.
    val lookPrefs = androidx.compose.ui.platform.LocalContext.current.let { c -> remember { c.getSharedPreferences("look", android.content.Context.MODE_PRIVATE) } }
    var darkBar by remember { mutableStateOf(lookPrefs.getBoolean("journalBarDark", false)) }
    fun setDarkBar(on: Boolean) { darkBar = on; lookPrefs.edit().putBoolean("journalBarDark", on).apply() }
    // A tap anywhere on a page makes it the one being worked on: the bar crosses to the other one.
    // The page left behind lets go of what was selected, or it would hold on to the bar.
    fun workOn(side: String) {
        if (side == activeSide) return
        editors[activeSide]?.focused = null
        activeSide = side
    }
    var heading by remember { mutableStateOf<HeadingEdit?>(null) }
    val outline by vm.outline.collectAsStateWithLifecycle()
    // A row being dragged in the contents isn't a page turn either.
    var sorting by remember { mutableStateOf(false) }
    BackHandler(enabled = showContents) { showContents = false }

    val order = vm.bookOrder(pages)
    val start = remember(spreadAt, pages.size) { vm.spreadStart(pages.size) }
    // Both pages of the spread always exist to write on, past the end of the book too.
    LaunchedEffect(start, pages.size, reading) { vm.ensureSpread() }
    val left = order.getOrNull(start)
    val right = order.getOrNull(start + 1)
    // Opening the book: keep the pages hidden until this book's pages are loaded (and made, for a
    // fresh spread), then fade them in whole, rather than showing empty paper that fills in.
    val loadedFor by vm.pagesFor.collectAsStateWithLifecycle()
    var ready by remember(book.id) { mutableStateOf(false) }
    if (!ready && loadedFor == book.id && (reading || right != null)) SideEffect { ready = true }
    LaunchedEffect(book.id) { delay(700); ready = true } // never stay hidden if something's slow
    val pagesAlpha by androidx.compose.animation.core.animateFloatAsState(if (ready) 1f else 0f, tween(180), label = "pages")
    fun stateOf(p: JournalPage) = open?.takeIf { it.id == p.id } ?: drafts[p.id] ?: vm.pageState(p)
    // Words in the whole book, so turning pages doesn't change it.
    val words = order.sumOf { p -> ((open?.takeIf { it.id == p.id } ?: drafts[p.id])?.body ?: p.body).split(Regex("\\s+")).count { it.isNotBlank() } }

    // No turning animation: the pages' text and numbers simply change. Nowhere to turn: nothing happens.
    fun forward() { if (vm.turnForward()) showContents = false }
    fun back() { if (vm.turnBack()) showContents = false }
    // The gesture below lives across recompositions; always call the latest versions.
    val onForward by rememberUpdatedState(::forward)
    val onBack2 by rememberUpdatedState(::back)
    val localDensity = androidx.compose.ui.platform.LocalDensity.current
    // A short drag (about a finger's width) or a quick flick turns the page.
    val swipeDistance = with(localDensity) { 48.dp.toPx() }
    val flickSpeed = with(localDensity) { 600.dp.toPx() }

    confirmDelete?.let { p ->
        ConfirmDeleteDialog("this page", onConfirm = { vm.trashSpreadPage(p.id) }, onDismiss = { confirmDelete = null })
    }
    heading?.let { HeadingDialog(vm, it, onDismiss = { heading = null }) }

    Column(
        Modifier
            .fillMaxSize()
            .background(cloth)
            .drawBehind { drawHomePattern(COVER_PATTERNS[book.pattern.mod(COVER_PATTERNS.size)], Color.White.copy(alpha = 0.12f), 26.dp.toPx()) }
            .testTag(TAG_BOOK_SPREAD),
    ) {
        // The strip by the camera, otherwise dead space: quiet stats that barely change as pages turn.
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars), contentAlignment = Alignment.Center) {
            Text(
                listOf(
                    book.title.ifBlank { "Journal" },
                    "pages ${start + 1}–${start + 2}",
                    if (words == 1) "1 word" else "$words words",
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.testTag(TAG_BOOK_INFO),
            )
        }
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
                .graphicsLayer { alpha = pagesAlpha }
                // A sideways swipe anywhere on the pages turns them; up and down still scrolls a page.
                // Watched on the way down (Initial pass), before the text on the page can claim the
                // drag for selecting; a clearly sideways drag is then taken for the turn.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val velocity = VelocityTracker()
                        velocity.addPosition(down.uptimeMillis, down.position)
                        var dx = 0f
                        var dy = 0f
                        var turning = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            velocity.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) break
                            val delta = change.position - change.previousPosition
                            dx += delta.x
                            dy += delta.y
                            // A photo being dragged or resized isn't a page turn.
                            if (sorting || editors.values.any { it.handling }) continue
                            if (!turning && abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) turning = true
                            if (turning) change.consume()
                        }
                        if (turning) {
                            val vx = velocity.calculateVelocity().x
                            when {
                                dx < -swipeDistance || vx < -flickSpeed -> onForward()
                                dx > swipeDistance || vx > flickSpeed -> onBack2()
                            }
                        }
                    }
                },
        ) {
            // Left page.
            Box(Modifier.weight(1f).fillMaxHeight().clip(pageShape).background(paperColor).testTag(TAG_LEFT_PAGE)) {
                if (showContents) {
                    SpreadContents(
                        vm, outline, pages, ::stateOf, setOfNotNull(left?.id, right?.id), ink, paperColor, cloth, reading,
                        onOpen = { id -> showContents = false; vm.turnTo(order.indexOfFirst { it.id == id }) },
                        onClose = { showContents = false },
                        onHeading = { heading = it },
                        onSorting = { sorting = it },
                    )
                } else {
                    SpreadPage(
                        vm, left, if (left != null) stateOf(left) else null, "left", ink, reading, outline, pages, ::stateOf, cloth,
                        onTap = { workOn("left") },
                        onEditor = { editors["left"] = it },
                        onDelete = { confirmDelete = it },
                        leading = {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("journal-back-spread")) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close the book", tint = LocalContentColor.current) }
                        },
                        trailing = {
                            IconButton(onClick = { showContents = true }, modifier = Modifier.testTag("spread-contents")) {
                                Icon(Icons.AutoMirrored.Filled.List, "Contents", tint = LocalContentColor.current)
                            }
                        },
                    )
                }
                SpreadToolbar(editors["right"].takeIf { right != null && !vm.isIndex(right.id) }, over = editors["left"], cloth = cloth, dark = darkBar, onDark = ::setDarkBar, visible = formatPinned && !reading && activeSide == "right")
            }
            // The spine: a darker band of cloth with a running stitch down it.
            Box(
                Modifier
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(spine)
                    .drawBehind {
                        drawLine(
                            Color.White.copy(alpha = 0.45f),
                            Offset(size.width / 2, 8.dp.toPx()), Offset(size.width / 2, size.height - 8.dp.toPx()),
                            1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                        )
                    },
            )
            // Right page.
            Box(Modifier.weight(1f).fillMaxHeight().clip(pageShape).background(paperColor).testTag(TAG_RIGHT_PAGE)) {
                SpreadPage(
                    vm, right, if (right != null) stateOf(right) else null, "right", ink, reading, outline, pages, ::stateOf, cloth,
                    onTap = { workOn("right") },
                    onEditor = { editors["right"] = it },
                    onDelete = { confirmDelete = it },
                    leading = {},
                    trailing = {
                        SpreadToggle(Icons.Filled.TextFormat, if (formatPinned) "Hide formatting" else "Show formatting", formatPinned && !reading, LocalContentColor.current, enabled = !reading, tag = "spread-format", onClick = vm::toggleFormat)
                        SpreadToggle(Icons.Filled.AutoStories, if (reading) "Edit" else "Read only", reading, LocalContentColor.current, tag = TAG_READ_MODE, onClick = vm::toggleReading)
                        IconButton(onClick = { vm.setBookView(false) }, modifier = Modifier.testTag(TAG_BOOK_VIEW)) { Icon(Icons.Filled.CloseFullscreen, "Leave book view", tint = LocalContentColor.current) }
                    },
                )
                SpreadToolbar(editors["left"].takeIf { left != null && !showContents && !vm.isIndex(left.id) }, over = editors["right"], cloth = cloth, dark = darkBar, onDark = ::setDarkBar, visible = formatPinned && !reading && activeSide == "left")
            }
        }
    }
}

/** One side of the book view: its header (date and controls) over the page itself, written in place. */
@Composable
private fun SpreadPage(
    vm: JournalViewModel,
    page: JournalPage?,
    state: EditorState?,
    side: String,
    ink: Color,
    reading: Boolean,
    outline: List<OutlineEntry>,
    pages: List<JournalPage>,
    stateOf: (JournalPage) -> EditorState,
    cloth: Color,
    onTap: () -> Unit,
    onEditor: (DocEditor) -> Unit,
    onDelete: (JournalPage) -> Unit,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    // Book pages are cream paper whatever the app theme, so the writing stays dark ink on them.
    val cs = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = cs.copy(
            surface = Color(0xFFFBF5E6), onSurface = Color(0xFF1F1B16), onSurfaceVariant = Color(0xFF1F1B16).copy(alpha = 0.6f),
            outline = Color(0xFF1F1B16).copy(alpha = 0.45f), outlineVariant = Color(0xFF1F1B16).copy(alpha = 0.25f),
            primary = Color(0xFF3B5BA9),
        ),
    ) {
    // The header sits on the page's own paper, with ink that reads on it.
    val paper = remember(state?.content) { NoteDoc.load(state?.content ?: vm.blankPaper(0).content, state?.body.orEmpty()).paper }
    val headerInk = if (paper.color.dark) Color(0xFFF1EEE8) else ink
    Column(Modifier.fillMaxSize().background(paper.color.argb?.let { Color(it) } ?: Color(0xFFFBF5E6))) {
      CompositionLocalProvider(LocalContentColor provides headerInk) {
        PageHeader(headerInk) {
            leading()
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    page?.let { LocalDate.ofEpochDay(it.day).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")) }.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Serif,
                    color = headerInk.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("spread-date-$side"),
                )
                // The running head: which chapter this is and the page number, like a printed book.
                val number = page?.let { p -> remember(outline) { BookOutline.numbers(outline) }[p.id] }
                if (page != null && number != null) {
                    Text(
                        listOfNotNull(BookOutline.chapterOf(outline, page.id), "page $number").joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Serif,
                        color = headerInk.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("spread-head-$side"),
                    )
                }
            }
            if (page != null && !reading) {
                IconButton(onClick = { onDelete(page) }, modifier = Modifier.testTag("spread-delete-$side")) { Icon(Icons.Filled.Delete, "Delete page", tint = headerInk) }
            }
            trailing()
        }
      }
        val tapped by rememberUpdatedState(onTap)
        Box(
            Modifier.weight(1f).fillMaxWidth().imePadding()
                // Seen on the way down, before the words or a photo take the tap. Scrolls and page
                // turns aren't taps.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            if (!change.pressed) { tapped(); break }
                        }
                    }
                },
        ) {
            if (page != null && outline.any { it.page == page.id && it.kind == FrontPage.INDEX.name }) {
                IndexPage(
                    outline, pages.associateBy { it.id }, { stateOf(it).title }, headerInk,
                    if (paper.color.dark) headerInk else lerp(cloth, ink, 0.35f),
                    onOpen = { id -> vm.turnTo(vm.bookOrder(pages).indexOfFirst { it.id == id }) },
                )
            } else if (page != null && state != null) {
                NoteEditor(
                    note = state,
                    onChange = { content, plain -> vm.spreadDoc(page, content, plain) },
                    wide = true,
                    modifier = Modifier.fillMaxSize(),
                    toolbarAtTop = true,
                    showToolbar = false,
                    readOnly = reading,
                    onEditor = onEditor,
                    header = {
                        TextField(
                            value = state.title,
                            onValueChange = { vm.spreadTitle(page, it) },
                            readOnly = reading,
                            placeholder = { Text("Title") },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().liftAboveKeyboard().testTag("spread-title-$side"),
                        )
                    },
                )
            } else {
                // No page here yet: the same ruled paper, so the spread looks like a book either way.
                NoteEditor(
                    note = vm.blankPaper(if (side == "left") 0 else 1),
                    onChange = { _, _ -> },
                    wide = true,
                    modifier = Modifier.fillMaxSize(),
                    toolbarAtTop = true,
                    showToolbar = false,
                    readOnly = true,
                )
            }
        }
    }
    }
}

/**
 * The book view's one formatting bar, for [editor] (the page being written), dropping down from
 * under the header of the facing page so it never covers the words being typed.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.SpreadToolbar(editor: DocEditor?, /** The page it lies on, which shows through it. */ over: DocEditor?, cloth: Color, dark: Boolean, onDark: (Boolean) -> Unit, visible: Boolean) {
    AnimatedVisibility(
        visible = visible && editor != null,
        modifier = Modifier.align(Alignment.TopCenter).padding(start = 8.dp, end = 8.dp, top = 52.dp),
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        // Keep the last editor while folding away, so the bar doesn't blank out as it closes.
        var shown by remember { mutableStateOf(editor) }
        if (editor != null) shown = editor
        shown?.let { ed ->
            SeeThroughTheme(over?.doc?.paper ?: ed.doc.paper, cloth, dark) {
                val cs = MaterialTheme.colorScheme
                // No shadow: it would show through as a dark smudge.
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surface.copy(alpha = 0.82f),
                    contentColor = cs.onSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, cs.onSurface.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth().testTag(TAG_SPREAD_TOOLBAR),
                ) {
                    FormattingBar(ed, atTop = true, block = true, pageExtras = {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        PopupSection("Toolbar") { ChoiceChips(listOf("Paper", "Dark"), if (dark) 1 else 0, "bar-look") { onDark(it == 1) } }
                    })
                }
            }
        }
    }
}

/** The book's contents over the left page: pages grouped under chapters and sub-headings, to open, add to and rearrange. */
@Composable
private fun SpreadContents(
    vm: JournalViewModel,
    outline: List<OutlineEntry>,
    pages: List<JournalPage>,
    stateOf: (JournalPage) -> EditorState,
    showing: Set<Long>,
    ink: Color,
    paper: Color,
    cloth: Color,
    reading: Boolean,
    onOpen: (Long) -> Unit,
    onClose: () -> Unit,
    onHeading: (HeadingEdit) -> Unit,
    onSorting: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxSize().testTag(TAG_CONTENTS)) {
        PageHeader(ink) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("contents-close")) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to the pages", tint = ink) }
            Text("Contents", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, color = ink, modifier = Modifier.weight(1f))
            if (!reading) {
                BookAddMenu(
                    ink,
                    onPage = { onClose(); vm.addPage() },
                    onHeading = { sub -> onHeading(HeadingEdit(sub = sub)) },
                    onFront = { kind -> onClose(); vm.addFront(kind) },
                )
            }
        }
        if (outline.isEmpty()) {
            Text("No pages yet", color = ink.copy(alpha = 0.6f), modifier = Modifier.padding(16.dp))
        }
        OutlineList(
            outline, pages.associateBy { it.id }, { stateOf(it).title }, showing, ink, paper, lerp(cloth, ink, 0.35f),
            onOpen = onOpen,
            onHeading = onHeading,
            onAddPage = { id -> onClose(); vm.addPage(id) },
            onArrange = vm::arrange,
            modifier = Modifier.weight(1f),
            editable = !reading,
            onSorting = onSorting,
        )
    }
}

/** A slim row of controls along the top of a page in the book view. */
@Composable
private fun PageHeader(ink: Color, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** A round on/off control along the top of the book view's page. */
@Composable
private fun SpreadToggle(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, on: Boolean, ink: Color, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .clip(CircleShape)
            .background(if (on) ink.copy(alpha = 0.14f) else Color.Transparent)
            .testTag(tag),
    ) { Icon(icon, description, tint = ink.copy(alpha = if (enabled) 1f else 0.35f)) }
}

@Composable
private fun PageList(
    vm: JournalViewModel,
    book: Journal,
    pages: List<JournalPage>,
    outline: List<OutlineEntry>,
    selectedId: Long?,
    onOpen: (Long) -> Unit,
    onToday: () -> Unit,
    /** Adds a fresh page even when today already has one. */
    onNew: () -> Unit,
    onBack: () -> Unit,
    onHeading: (HeadingEdit) -> Unit,
    modifier: Modifier,
    /** A page was added from here and is opening. */
    onAdded: () -> Unit = {},
) {
    val cloth = coverColor(book.color)
    val cs = MaterialTheme.colorScheme
    Column(modifier.background(cs.surfaceContainerLow).safeDrawingPadding().testTag(TAG_PAGE_LIST)) {
        // The book's inside cover: its colour, title and the page count.
        val headInk = Color.White
        Row(
            Modifier
                .fillMaxWidth()
                .background(cloth)
                .drawBehind { drawHomePattern(COVER_PATTERNS[book.pattern.mod(COVER_PATTERNS.size)], Color.White.copy(alpha = 0.14f), 22.dp.toPx()) }
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("journal-back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = headInk)
            }
            Column(Modifier.weight(1f)) {
                Text(book.title.ifBlank { "Journal" }, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, color = headInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (pages.size == 1) "1 page" else "${pages.size} pages", style = MaterialTheme.typography.labelMedium, color = headInk.copy(alpha = 0.7f))
            }
            BookAddMenu(
                headInk,
                onPage = { onAdded(); vm.addPage(single = true) },
                onHeading = { sub -> onHeading(HeadingEdit(sub = sub)) },
                onFront = { kind -> onAdded(); vm.addFront(kind, single = true) },
            )
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onToday,
                modifier = Modifier.weight(1f).testTag(TAG_TODAY_PAGE),
            ) {
                Icon(Icons.Filled.Today, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Today's page")
            }
            FilledTonalButton(onClick = onNew, modifier = Modifier.weight(1f).testTag(TAG_LIST_NEW_PAGE)) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("New page")
            }
        }
        OutlineList(
            outline, pages.associateBy { it.id }, { it.title }, setOfNotNull(selectedId), cs.onSurface, cs.surfaceContainerLow, readable(cloth, cs.onSurface),
            onOpen = onOpen,
            onHeading = onHeading,
            onAddPage = { id -> onAdded(); vm.addPage(id, single = true) },
            onArrange = vm::arrange,
            modifier = Modifier.weight(1f),
            stamp = cloth,
            dates = true,
        )
    }
}

/** The cover's colour pulled towards the text colour, so headings in it read in light and dark. */
private fun readable(cloth: Color, ink: Color) = lerp(cloth, ink, 0.45f)

/** A little calendar-page stamp: month over day number. */
@Composable
internal fun DateStamp(date: LocalDate, color: Color) {
    Column(
        Modifier
            .width(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.format(DateTimeFormatter.ofPattern("MMM")).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(color).padding(vertical = 1.dp),
        )
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun EmptyPage(onToday: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Pick a page, or start today's", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onToday) { Text("Today's page") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PageEditor(
    vm: JournalViewModel,
    book: Journal,
    page: EditorState,
    wide: Boolean,
    nav: @Composable () -> Unit,
    extra: @Composable () -> Unit,
    /** Pad below the status bar (off when the book view frame already does). */
    insetTop: Boolean = true,
    /** Book view: the actions live in the band above the pages instead. */
    showActions: Boolean = true,
    showToolbar: Boolean = true,
    readOnly: Boolean = false,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val outline by vm.outline.collectAsStateWithLifecycle()
    val pages by vm.pages.collectAsStateWithLifecycle()
    val isIndex = outline.any { it.page == page.id && it.kind == FrontPage.INDEX.name }
    if (confirmDelete) ConfirmDeleteDialog("this page", onConfirm = vm::trashOpenPage, onDismiss = { confirmDelete = false })
    val actions: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            extra()
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("page-delete")) {
                Icon(Icons.Filled.Delete, "Delete page")
            }
        }
    }
    // Wide: the toolbar is the top bar, so keep it below the status bar and camera.
    Column(Modifier.fillMaxSize().then(if (wide && insetTop) Modifier.statusBarsPadding() else Modifier)) {
        if (!wide) {
            TopAppBar(
                title = { Text(book.title.ifBlank { "Journal" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = nav,
                actions = { actions() },
            )
        }
        if (isIndex) {
            // The index writes itself, so there's no formatting bar; its actions still need a home.
            if (wide) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { nav(); Spacer(Modifier.weight(1f)); if (showActions) actions() }
            val cs = MaterialTheme.colorScheme
            IndexPage(outline, pages.associateBy { it.id }, { it.title }, cs.onSurface, readable(coverColor(book.color), cs.onSurface), onOpen = vm::openPage)
        } else Box(Modifier.weight(1f).fillMaxWidth().imePadding()) {
            NoteEditor(
                note = page,
                onChange = vm::onDocChange,
                wide = wide,
                modifier = Modifier.fillMaxSize(),
                toolbarAtTop = wide,
                barStart = nav,
                barEnd = { if (showActions) actions() },
                showToolbar = showToolbar,
                readOnly = readOnly,
                header = {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        Text(
                            vm.dayOfOpenPage()?.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")) ?: "",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Serif,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextField(
                        value = page.title,
                        onValueChange = vm::onTitleChange,
                        readOnly = readOnly,
                        placeholder = { Text("Title") },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().liftAboveKeyboard().testTag(TAG_PAGE_TITLE),
                    )
                },
            )
        }
    }
}

private fun shortDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d"))

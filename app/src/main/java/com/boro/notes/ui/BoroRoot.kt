package com.boro.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Tv
import com.boro.notes.ui.theme.LookSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** A note filling the screen, with a small button that slides the notes list in and out. */
@Composable
private fun FullScreenNote(note: EditorState, vm: NotesViewModel, fromDesign: Boolean) {
    var listOpen by rememberSaveable { mutableStateOf(false) }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    // Back from a design's note returns to the sketch; from Notes it closes the note.
    val back = { if (fromDesign) vm.setFullScreen(false) else vm.close() }
    BackHandler { if (listOpen) listOpen = false else back() }

    Row(Modifier.fillMaxSize().imePadding()) {
        if (listOpen && !fromDesign) {
            NoteListPane(
                notes = notes,
                query = query,
                selectedId = note.id,
                onQueryChange = vm::onQueryChange,
                onOpen = { vm.open(it) },
                onCreate = vm::createNote,
                modifier = Modifier.width(300.dp).fillMaxHeight().testTag(TAG_LIST_PANE),
            )
            VerticalDivider()
        }
        EditorPane(
            note,
            vm,
            onBack = back,
            showDelete = !fromDesign,
            modifier = Modifier.weight(1f),
            extraActions = {
                if (!fromDesign) {
                    TextButton(onClick = { listOpen = !listOpen }, modifier = Modifier.testTag(TAG_LIST_TOGGLE)) {
                        Text(if (listOpen) "Hide list" else "All notes")
                    }
                }
            },
        )
    }
}

const val TAG_LIST_TOGGLE = "listToggle"

/** A screen of the app. Each one lives in a [Hub]. */
enum class Section(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    NOTES("Notes", Icons.Filled.EditNote),
    DESIGNS("Designs", Icons.Filled.Checkroom),
    TASKS("Tasks", Icons.Filled.TaskAlt),
    JOURNAL("Journal", Icons.Filled.AutoStories),
    TAROT("Cards", Icons.Filled.Style),
    /** Fish Network, the Pi TV: its own Home tile, not a bar spot. */
    TV("Fish Network", Icons.Filled.Tv),
}

/**
 * The spots in the bottom bar (cover screen) and side rail (inner screen): Home and four hubs.
 * New features go into a hub as a tab, so the bar never grows past five.
 */
enum class Hub(val label: String, val icon: ImageVector, val tag: String, val sections: List<Section>) {
    HOME("Home", Icons.Filled.Home, "navHome", listOf(Section.HOME, Section.TV)),
    NOTES("Notes", Icons.Filled.EditNote, "navNotes", listOf(Section.NOTES, Section.JOURNAL)),
    DESIGNS("Designs", Icons.Filled.Checkroom, "navDesigns", listOf(Section.DESIGNS)),
    TASKS("Tasks", Icons.Filled.TaskAlt, "navTasks", listOf(Section.TASKS)),
    CARDS("Cards", Icons.Filled.Style, "navCards", listOf(Section.TAROT)),
}

val Section.hub: Hub get() = Hub.entries.first { this in it.sections }

/** Top level: Home and the four hubs (Notes, Designs, Tasks, Cards), with a bottom bar on the cover screen and a side rail on the inner screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoroRoot(
    notesVm: NotesViewModel,
    designsVm: DesignsViewModel,
    tasksVm: TasksViewModel,
    journalVm: JournalViewModel,
    trashVm: TrashViewModel,
    projectsVm: ProjectsViewModel,
    ideasVm: IdeasViewModel,
    tarotVm: TarotViewModel = androidx.compose.runtime.remember { TarotViewModel(InMemoryTarotStore()) },
    look: LookSettings = LookSettings(),
    onLookChange: (LookSettings) -> Unit = {},
    tvVm: FishTvViewModel = androidx.compose.runtime.remember { FishTvViewModel(com.boro.notes.tv.HttpFishApi()) },
) {
    var section by rememberSaveable { mutableStateOf(Section.HOME) }
    // The tab last used in each hub, so tapping the hub returns to it.
    var lastNotesTab by rememberSaveable { mutableStateOf(Section.NOTES) }
    val go = { s: Section ->
        if (s.hub == Hub.NOTES) lastNotesTab = s
        section = s
    }
    val goHub = { h: Hub ->
        when {
            h == section.hub && h != Hub.HOME -> Unit
            h == Hub.NOTES -> section = lastNotesTab
            h == Hub.HOME -> section = Section.HOME
            else -> section = h.sections.first()
        }
    }
    // Sent to the TV from a painting outside the TV screen: say how it went with a toast.
    val tvMessage by tvVm.message.collectAsStateWithLifecycle()
    val toastContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(tvMessage, section) {
        val m = tvMessage
        if (m != null && section != Section.TV) {
            android.widget.Toast.makeText(toastContext, m, android.widget.Toast.LENGTH_SHORT).show()
            tvVm.consumeMessage()
        }
    }
    var trashOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = section != Section.HOME) { section = Section.HOME }
    if (trashOpen) {
        BackHandler { trashOpen = false }
        TrashScreen(trashVm, onBack = { trashOpen = false })
        return
    }
    val bookOpen = journalVm.openId.collectAsStateWithLifecycle().value != null
    val bookView by journalVm.bookView.collectAsStateWithLifecycle()
    val noteOpen = notesVm.editor.collectAsStateWithLifecycle().value != null
    val sketchOpen = designsEditorOpen(designsVm, projectsVm, ideasVm)
    val fullScreen by notesVm.fullScreen.collectAsStateWithLifecycle()
    val openNote = notesVm.editor.collectAsStateWithLifecycle().value

    val sketch by designsVm.sketch.collectAsStateWithLifecycle()

    // A note in full screen covers everything, side menu included. From Designs it must be the
    // design's own note (it may still be loading just after "Notes" is tapped).
    val fullScreenNote = openNote?.takeIf {
        fullScreen && (section == Section.NOTES || it.id == sketch?.noteId)
    }
    if (fullScreenNote != null) {
        FullScreenNote(fullScreenNote, notesVm, fromDesign = section == Section.DESIGNS)
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= TWO_PANE_MIN_WIDTH
        // Every screen ends at the top of the keyboard, so whatever is being typed in can sit just
        // above it (see liftAboveKeyboard).
        val sendToTv = remember(tvVm) { { jpeg: ByteArray, caption: String, show: Boolean -> tvVm.addPhoto(jpeg, caption, "", show) } }
        val content = @Composable { modifier: Modifier ->
            androidx.compose.runtime.CompositionLocalProvider(LocalSendToTv provides sendToTv) {
            Box(modifier.imePadding()) {
                when (section) {
                    Section.HOME -> {
                        val notes by notesVm.notes.collectAsStateWithLifecycle()
                        val designs by designsVm.all.collectAsStateWithLifecycle()
                        val habits by tasksVm.habits.collectAsStateWithLifecycle()
                        val todos by tasksVm.todos.collectAsStateWithLifecycle()
                        val journals by journalVm.journals.collectAsStateWithLifecycle()
                        val todayIndex = tasksVm.todayDate().dayOfWeek.value - 1
                        HomeScreen(
                            stats = HomeStats(
                                notes = notes.size,
                                designs = designs.size,
                                punchCards = habits.size,
                                punchedToday = if (tasksVm.isThisWeek) habits.count { it.punched[todayIndex] } else 0,
                                openTodos = todos.count { !it.done },
                                journals = journals.size,
                                tarotOnMat = tarotVm.mat.collectAsStateWithLifecycle().value.placed.size,
                            ),
                            look = look,
                            onLookChange = onLookChange,
                            onOpen = go,
                            onTrash = { trashOpen = true },
                            recent = androidx.compose.runtime.remember(notes, designs) { recentItems(notes, designs) },
                            onResume = { item ->
                                when (item) {
                                    is RecentItem.NoteItem -> {
                                        notesVm.open(item.id)
                                        // Notes open full screen, as they do from the list on the inner screen.
                                        if (wide) notesVm.setFullScreen(true)
                                        go(Section.NOTES)
                                    }
                                    is RecentItem.DesignItem -> {
                                        designsVm.open(item.id)
                                        go(Section.DESIGNS)
                                    }
                                }
                            },
                        )
                    }
                    Section.NOTES, Section.JOURNAL -> NotesHub(
                        section = section,
                        onTab = go,
                        showTabs = !noteOpen && !bookOpen,
                    ) {
                        if (section == Section.NOTES) NotesScreen(notesVm) else JournalScreen(journalVm, wide)
                    }
                    Section.DESIGNS -> DesignsScreen(designsVm, notesVm, wide, projectsVm, ideasVm, look, onLookChange)
                    Section.TASKS -> TasksScreen(tasksVm, wide)
                    Section.TAROT -> TarotScreen(tarotVm, wide)
                    Section.TV -> FishTvScreen(tvVm, ideasVm, wide)
                }
            }
            }
        }

        if (wide) {
            val rail = @Composable { onPick: () -> Unit ->
                // A solid panel casting a shadow, so the side menu reads as its own surface
                // and the textured screens sit beside it instead of just stopping.
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .zIndex(1f)
                        .shadow(8.dp),
                ) {
                    Hub.entries.forEach { s ->
                        NavigationRailItem(
                            selected = section.hub == s,
                            onClick = { onPick(); goHub(s) },
                            icon = { Icon(s.icon, contentDescription = null) },
                            label = { Text(s.label) },
                            modifier = Modifier.testTag(s.tag),
                        )
                    }
                }
            }
            // An open design, sketch or project gets the whole width: the side menu tucks away
            // behind a pull-out handle on the left edge.
            val tucked = section == Section.DESIGNS && sketchOpen
            var railOut by remember(tucked) { mutableStateOf(false) }
            Box(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxSize()) {
                    // The journal's book view takes the whole screen, side menu included.
                    if (!(section == Section.JOURNAL && bookOpen && bookView) && !tucked) rail {}
                    content(Modifier.weight(1f).fillMaxSize())
                }
                if (tucked) {
                    if (railOut) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f))
                                .pointerInput(Unit) { detectTapGestures { railOut = false } }
                                .testTag("rail-scrim"),
                        )
                        Box(Modifier.fillMaxHeight()) { rail { railOut = false } }
                    } else {
                        RailHandle(Modifier.align(Alignment.CenterStart)) { railOut = true }
                    }
                }
            }
        } else {
            // The bottom bar steps aside while typing, so the field gets the space right above the keys.
            val typing = keyboardUp()
            val ideaOpen = ideasVm.open.collectAsStateWithLifecycle().value != null
            // Full-screen editors hide the bar so the note or canvas gets the whole cover screen.
            val showBar = when (section) {
                Section.NOTES -> !noteOpen
                Section.DESIGNS -> !sketchOpen
                // An open book gets the whole cover screen (closed cover or pages).
                Section.JOURNAL -> !bookOpen
                // A painting for the TV gets the whole cover screen too.
                Section.TV -> !ideaOpen
                Section.HOME, Section.TASKS, Section.TAROT -> true
            } && !typing
            Column(Modifier.fillMaxSize()) {
                content(
                    Modifier
                        .weight(1f)
                        .then(if (showBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)
                )
                if (showBar) {
                    NavigationBar {
                        Hub.entries.forEach { s ->
                            NavigationBarItem(
                                selected = section.hub == s,
                                onClick = { goHub(s) },
                                icon = { Icon(s.icon, contentDescription = null) },
                                label = { Text(s.label) },
                                modifier = Modifier.testTag(s.tag),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The pull-out tab for the tucked side menu: tap it or pull it to the right. */
@Composable
private fun RailHandle(modifier: Modifier, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .width(20.dp)
            .height(76.dp)
            .shadow(4.dp, RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
            .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
            .background(cs.surfaceContainerHigh)
            .clickable(onClick = onOpen)
            .pointerInput(Unit) {
                var pulled = 0f
                detectHorizontalDragGestures(onDragStart = { pulled = 0f }) { _, dx ->
                    pulled += dx
                    if (pulled > 24f) { pulled = -1e6f; onOpen() }
                }
            }
            .testTag("rail-handle"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Show menu", tint = cs.onSurfaceVariant)
    }
}

package com.boro.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Texture
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.data.Design
import com.boro.notes.data.Stage
import com.boro.notes.sketch.Edits
import com.boro.notes.sketch.FillPattern
import com.boro.notes.sketch.Preset
import com.boro.notes.sketch.SketchCodec
import com.boro.notes.sketch.Stamp

const val TAG_DESIGN_LIST = "designList"
const val TAG_NEW_DESIGN = "newDesign"
const val TAG_SKETCH_EDITOR = "sketchEditor"
const val TAG_DESIGN_PREFIX = "design-"
const val TAG_LINKED_NOTE = "linkedNote"
const val TAG_LINK_NOTE_BUTTON = "linkNote"
const val TAG_NOTES_TOGGLE = "notesToggle"
const val TAG_PRESET_PREFIX = "preset-"

/** Tools that drag out a perfect shape and preview it while dragging. */
private val SHAPE_TOOLS = setOf(Tool.LINE, Tool.BOX, Tool.OVAL)

/** The four tabs of the Designs section. */
enum class StudioTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    DESIGNS("Designs", Icons.Filled.Checkroom),
    PATTERN("Pattern", Icons.Filled.ContentCut),
    SKETCH("Sketch", Icons.Filled.Brush),
    PROJECTS("Projects", Icons.Filled.Inventory2),
}

/** True while something in the Designs section is open full screen (so the cover screen hides its bar). */
@Composable
fun designsEditorOpen(designsVm: DesignsViewModel, projectsVm: ProjectsViewModel, ideasVm: IdeasViewModel): Boolean =
    designsVm.sketch.collectAsStateWithLifecycle().value != null ||
        designsVm.garment.collectAsStateWithLifecycle().value != null ||
        designsVm.measurements.collectAsStateWithLifecycle().value != null ||
        designsVm.mill.collectAsStateWithLifecycle().value != null ||
        projectsVm.open.collectAsStateWithLifecycle().value != null ||
        ideasVm.open.collectAsStateWithLifecycle().value != null

/**
 * Designs: preset garments to edit, pattern pieces (coming), quick sketches and collages, and the
 * projects on the table. Something opened from a project (a linked design or sketch) sits over it,
 * so Back returns to the project.
 */
@Composable
fun DesignsScreen(
    designsVm: DesignsViewModel,
    notesVm: NotesViewModel,
    wide: Boolean,
    projectsVm: ProjectsViewModel,
    ideasVm: IdeasViewModel,
    look: com.boro.notes.ui.theme.LookSettings = com.boro.notes.ui.theme.LookSettings(),
    onLookChange: (com.boro.notes.ui.theme.LookSettings) -> Unit = {},
) {
    // Everything in Designs sits on the desk paper picked here (or on Home).
    androidx.compose.runtime.CompositionLocalProvider(LocalLook provides look) {
        DesignsContent(designsVm, notesVm, wide, projectsVm, ideasVm, look, onLookChange)
    }
}

@Composable
private fun DesignsContent(
    designsVm: DesignsViewModel,
    notesVm: NotesViewModel,
    wide: Boolean,
    projectsVm: ProjectsViewModel,
    ideasVm: IdeasViewModel,
    look: com.boro.notes.ui.theme.LookSettings,
    onLookChange: (com.boro.notes.ui.theme.LookSettings) -> Unit,
) {
    val sketch by designsVm.sketch.collectAsStateWithLifecycle()
    val garment by designsVm.garment.collectAsStateWithLifecycle()
    val measuring by designsVm.measurements.collectAsStateWithLifecycle()
    val millOpen = designsVm.mill.collectAsStateWithLifecycle().value != null
    val project by projectsVm.open.collectAsStateWithLifecycle()
    val idea by ideasVm.open.collectAsStateWithLifecycle()
    val designs by designsVm.all.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(StudioTab.DESIGNS) }
    val views = rememberShelfViews()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        designsVm.flush()
        projectsVm.flush()
        ideasVm.flush()
    }

    val currentSketch = sketch
    val currentGarment = garment
    val currentIdea = idea
    val currentProject = project
    when {
        millOpen -> {
            // The mill sits over whatever is open, so Back returns to it (e.g. the design you're filling).
            BackHandler { designsVm.closeMill() }
            FabricMill(designsVm)
        }
        measuring != null -> {
            BackHandler { designsVm.closeMeasurements() }
            MeasurementsScreen(designsVm)
        }
        currentGarment != null -> {
            BackHandler { designsVm.close() }
            GarmentEditor(currentGarment, designsVm)
        }
        currentSketch != null -> {
            BackHandler { designsVm.close() }
            SketchEditor(currentSketch, designsVm, notesVm, wide)
        }
        currentIdea != null -> {
            BackHandler { ideasVm.close() }
            IdeaEditor(currentIdea, ideasVm, designs)
        }
        currentProject != null -> {
            BackHandler { projectsVm.close() }
            ProjectEditor(
                currentProject, projectsVm,
                onOpenDesign = designsVm::open,
                onOpenIdea = ideasVm::openIdea,
            )
        }
        else -> Column(Modifier.fillMaxSize().deskPaper(rememberDesk())) {
            StudioTabs(tab, look, onLookChange, view = if (tab == StudioTab.PATTERN) null else views[tab.name], onView = { views[tab.name] = it }, onMill = designsVm::openMill) { tab = it }
            when (tab) {
                StudioTab.DESIGNS -> DesignGrid(designsVm, Modifier.weight(1f), views[tab.name])
                StudioTab.PATTERN -> PatternComingSoon(Modifier.weight(1f))
                StudioTab.SKETCH -> SketchBoard(ideasVm, designs, Modifier.weight(1f), views[tab.name], profile = designsVm.profiles.collectAsStateWithLifecycle().value.firstOrNull())
                StudioTab.PROJECTS -> ProjectsList(projectsVm, Modifier.weight(1f), views[tab.name])
            }
        }
    }
}

/** The Designs hub's tabs, in the same strip every hub uses. */
@Composable
private fun StudioTabs(
    tab: StudioTab,
    look: com.boro.notes.ui.theme.LookSettings,
    onLookChange: (com.boro.notes.ui.theme.LookSettings) -> Unit,
    view: ShelfView?,
    onView: (ShelfView) -> Unit,
    onMill: () -> Unit = {},
    onPick: (StudioTab) -> Unit,
) {
    val desk = rememberDesk()
    HubTabs(
        tabs = StudioTab.entries.map { HubTab(it.label, it.icon, "studio-tab-${it.name}") },
        selected = tab.ordinal,
        onPick = { onPick(StudioTab.entries[it]) },
        trailing = {
            // The page's view (tiles or list, big or small) and the desk paper for all of Designs, right in the tab bar.
            Row(Modifier.paperCard(desk, RoundedCornerShape(14.dp), lift = 2.dp).padding(2.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides desk.onCard) {
                    // The fabric mill: roll random cloth for ideas.
                    ToolButton(Icons.Filled.Casino, "Fabric mill", "studio-mill", onClick = onMill)
                    if (view != null) {
                        ToolPopup(view.icon, "View", "studio-view") { close ->
                            ShelfViewChoices(view) { onView(it); close() }
                        }
                    }
                    ToolPopup(Icons.Filled.Texture, "Desk paper", "studio-desk", accent = desk.paper) { _ ->
                        DeskSettings(look, onLookChange)
                    }
                }
            }
        },
    )
}

@Composable
private fun PatternComingSoon(modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().padding(32.dp).testTag("patternSoon"), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.ContentCut, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(8.dp))
            Text("Pattern pieces are coming", style = MaterialTheme.typography.titleSmall)
            Text(
                "Flat pieces at true size, with seam allowance, grainline, notches and cut labels.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            )
        }
    }
}

/** Designs, newest first, as tiles or a list in the picked [view]. */
@Composable
private fun DesignGrid(vm: DesignsViewModel, modifier: Modifier, view: ShelfView = ShelfView.MEDIUM) {
    val all by vm.all.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val desk = rememberDesk()
    Box(modifier.fillMaxSize().testTag(TAG_DESIGN_LIST)) {
        if (all.isEmpty()) {
            EmptyDesigns(Modifier.fillMaxSize())
        } else {
            LazyVerticalGrid(
                columns = view.columns,
                contentPadding = SHELF_PADDING,
                horizontalArrangement = Arrangement.spacedBy(view.spacing),
                verticalArrangement = Arrangement.spacedBy(view.spacing),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(all, key = { it.id }) { design ->
                    val name = design.name.ifBlank { "Untitled design" }
                    if (view.isList) {
                        ShelfRow(view, name, "$TAG_DESIGN_PREFIX${design.id}", onOpen = { vm.open(design.id) },
                            thumb = { DesignThumbnail(design, it, background = Color.Transparent) }) { small ->
                            Text(designKind(design), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!small) Text(editedLabel(design.updatedAt), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    } else {
                        Column(
                            Modifier
                                .paperCard(desk)
                                .clickable { vm.open(design.id) }
                                .testTag("$TAG_DESIGN_PREFIX${design.id}"),
                        ) {
                            DesignThumbnail(design, Modifier.fillMaxWidth().aspectRatio(1f), background = Color.Transparent)
                            Text(
                                name,
                                style = if (view == ShelfView.SMALL) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = if (view == ShelfView.SMALL) 6.dp else 10.dp, vertical = if (view == ShelfView.SMALL) 4.dp else 8.dp),
                            )
                        }
                    }
                }
            }
        }
        NewDesignFab(vm)
    }
}

/** What a design is, for list rows: the garment's name, or "Sketch" for an old freehand design. */
@Composable
private fun designKind(design: Design): String = remember(design.shapes) {
    if (com.boro.notes.garment.Garments.isGarment(design.shapes)) {
        com.boro.notes.garment.Garments.decode(design.shapes)?.let { g -> runCatching { com.boro.notes.garment.Garments.name(g.kind, g.fit) }.getOrNull() } ?: "Garment"
    } else "Sketch"
}

/** One spoke of the + wheel. */
private data class WheelItem(val tag: String, val label: String, val garment: com.boro.notes.garment.Garment?, val action: () -> Unit)

/**
 * The + button fans out a wheel of garments, big enough to tell apart at a glance. Tap one, pick
 * its fabric (or none), and it opens on the canvas, generated from your measurements.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NewDesignFab(vm: DesignsViewModel) {
    var fanned by remember { mutableStateOf(false) }
    var freeform by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Pair<com.boro.notes.garment.GarmentKind, com.boro.notes.garment.Fit>?>(null) }
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    // Bottoms or tops: the wheel shows one family at a time so each garment stays big.
    var tops by rememberSaveable { mutableStateOf(false) }
    val garments = remember(profiles, tops) {
        com.boro.notes.garment.GarmentKind.entries.filter { it.top == tops }.flatMap { kind ->
            kind.fits.map { fit ->
                WheelItem("wheel-${kind.name}-${fit.name}", if (kind.top) kind.short else com.boro.notes.garment.Garments.name(kind, fit),
                    com.boro.notes.garment.Garments.create(kind, fit, profiles.firstOrNull())) { picked = kind to fit }
            }
        }
    }
    val inner = listOf(
        WheelItem("wheel-freeform", "Freeform", null) { fanned = false; freeform = true },
        WheelItem("wheel-measurements", "Measurements", null) { fanned = false; vm.openMeasurements() },
    )
    Box(Modifier.fillMaxSize()) {
        if (fanned) {
            Box(Modifier.fillMaxSize().background(cs.scrim.copy(alpha = 0.82f)).clickable { fanned = false; picked = null }.testTag("wheel-scrim"))
        }
        val corner = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)
        val choice = picked
        if (fanned && choice != null) {
            // Step two: the fabric, with a big preview of the garment in it.
            var fabric by remember(choice) { mutableStateOf<Int?>(0) }
            val preview = remember(choice, fabric, profiles) { com.boro.notes.garment.Garments.create(choice.first, choice.second, profiles.firstOrNull(), fabric) }
            Column(
                Modifier.align(Alignment.Center).padding(24.dp).clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerHigh)
                    .clickable(enabled = false) {}.padding(20.dp).widthIn(max = 420.dp).testTag("wheel-fabric"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(com.boro.notes.garment.Garments.name(choice.first, choice.second), style = MaterialTheme.typography.titleLarge)
                GarmentPreview(preview, Modifier.size(200.dp).padding(8.dp), ink = cs.onSurface)
                Text("Fabric", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, modifier = Modifier.align(Alignment.Start))
                FabricDots(fabric ?: -1) { fabric = it }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { fabric = null }, modifier = Modifier.testTag("wheel-no-fabric")) { Text("No fabric") }
                    TextButton(onClick = { picked = null }) { Text("Back") }
                    androidx.compose.material3.Button(
                        onClick = { fanned = false; picked = null; vm.createGarment(choice.first, choice.second, fabric) },
                        modifier = Modifier.testTag("wheel-open"),
                    ) { Text("Open") }
                }
            }
        } else if (fanned) {
            fun place(items: List<WheelItem>, radius: Float, from: Float, to: Float) = items.mapIndexed { i, item ->
                val a = if (items.size == 1) from else from + (to - from) * i / (items.size - 1)
                val rad = Math.toRadians(a.toDouble())
                Triple(item, (radius * kotlin.math.cos(rad)).toFloat(), (radius * kotlin.math.sin(rad)).toFloat())
            }
            // Tops are six, so they sit on two rings.
            val spokes = if (garments.size > 4) place(garments.take(3), 190f, 180f, 270f) + place(garments.drop(3), 290f, 210f, 250f)
            else place(garments, 250f, 180f, 270f)
            Row(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp).clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh).padding(4.dp),
            ) {
                listOf(false to "Bottoms", true to "Tops").forEach { (t, label) ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tops == t) cs.onPrimary else cs.onSurface,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (tops == t) cs.primary else Color.Transparent)
                            .clickable { tops = t }.padding(horizontal = 18.dp, vertical = 10.dp).testTag(if (t) "wheel-tops" else "wheel-bottoms"),
                    )
                }
            }
            (spokes + place(inner, 112f, 195f, 255f)).forEach { (item, dx, dy) ->
                val big = item.garment != null
                val disc = if (big) 92.dp else 60.dp
                // Centred on the + button's centre, then pushed out along its spoke.
                Column(
                    corner.offset((dx + 28f - (if (big) 56f else 52f)).dp, (dy + 28f - (if (big) 46f else 30f)).dp).width(if (big) 112.dp else 104.dp)
                        .clip(RoundedCornerShape(16.dp)).clickable { item.action() }.testTag(item.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(disc).clip(CircleShape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        if (item.garment != null) GarmentPreview(item.garment, Modifier.size(disc - 12.dp), ink = cs.onSurface)
                        else Icon(if (item.tag == "wheel-freeform") Icons.Filled.Brush else Icons.Filled.Straighten, null, tint = cs.onSurface)
                    }
                    Text(item.label, style = MaterialTheme.typography.labelLarge, color = Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
                }
            }
        }
        FloatingActionButton(onClick = { fanned = !fanned; picked = null }, modifier = corner.testTag(TAG_NEW_DESIGN)) {
            Icon(if (fanned) Icons.Filled.Close else Icons.Filled.Add, contentDescription = "New design")
        }
    }
    if (freeform) {
        AlertDialog(
            onDismissRequest = { freeform = false },
            title = { Text("Freeform shapes") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Preset.entries.forEach { preset ->
                        TextButton(
                            onClick = { freeform = false; vm.createDesign(preset) },
                            modifier = Modifier.fillMaxWidth().testTag("$TAG_PRESET_PREFIX${preset.name}"),
                        ) { Text(preset.label, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { freeform = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EmptyDesigns(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text("No designs yet. Tap + to start from a garment.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun DesignThumbnail(
    design: Design,
    modifier: Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    background: Color = MaterialTheme.colorScheme.surface,
) {
    val garment = remember(design.shapes) { if (com.boro.notes.garment.Garments.isGarment(design.shapes)) com.boro.notes.garment.Garments.decode(design.shapes) else null }
    if (garment != null) {
        GarmentPreview(garment, modifier.background(background).padding(8.dp), ink = ink)
        return
    }
    val shapes = remember(design.shapes) { SketchCodec.decode(design.shapes) }
    Canvas(modifier.background(background).padding(8.dp)) { drawThumbnail(shapes, ink) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SketchEditor(state: SketchState, vm: DesignsViewModel, notesVm: NotesViewModel, wide: Boolean) {
    // On the cover screen the linked note opens over the canvas; on the inner screen it sits beside it.
    var showNote by rememberSaveable(state.id) { mutableStateOf(false) }
    val noteEditor by notesVm.editor.collectAsStateWithLifecycle()

    LaunchedEffect(state.noteId) { state.noteId?.let(notesVm::open) }

    if (!wide && showNote) {
        BackHandler { showNote = false }
        LinkedNotePane(state, noteEditor, vm, notesVm, onBack = { showNote = false }, Modifier.fillMaxSize())
        return
    }

    Scaffold(
        modifier = Modifier.testTag(TAG_SKETCH_EDITOR),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = vm::close) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    TextField(
                        value = state.name,
                        onValueChange = vm::rename,
                        placeholder = { Text("Design name") },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                },
                actions = {
                    if (!wide) {
                        TextButton(onClick = {
                            if (state.noteId == null) vm.createLinkedNote()
                            showNote = true
                        }) { Text("Note") }
                    } else {
                        // Inner screen: the design's note opens full screen.
                        TextButton(
                            onClick = {
                                if (state.noteId == null) vm.createLinkedNote()
                                notesVm.setFullScreen(true)
                            },
                            modifier = Modifier.testTag(TAG_NOTES_TOGGLE),
                        ) { Text("Notes") }
                    }
                    EditorOverflow(vm)
                },
            )
        },
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                SketchCanvas(
                    shapes = state.shapes,
                    onStroke = vm::addStroke,
                    onTap = vm::tap,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    previewShape = if (state.tool in SHAPE_TOOLS) vm::shapeFor else null,
                    editing = state.selectedShape?.let { state.shapes.getOrNull(it) }.takeIf { state.tool == Tool.POINTS },
                    selectedPoint = state.selectedPoint,
                    selection = state.selection,
                    onDragStart = if (state.tool == Tool.POINTS || state.tool == Tool.SELECT) vm::beginDrag else null,
                    onDrag = vm::drag,
                    onDragEnd = vm::endDrag,
                )
                HorizontalDivider()
                ToolBar(state, vm)
            }
        }
    }
}

@Composable
private fun LinkedNotePane(
    state: SketchState,
    noteEditor: EditorState?,
    vm: DesignsViewModel,
    notesVm: NotesViewModel,
    onBack: (() -> Unit)?,
    modifier: Modifier,
) {
    val note = noteEditor?.takeIf { it.id == state.noteId }
    Box(modifier.testTag(TAG_LINKED_NOTE)) {
        if (note != null) {
            EditorPane(
                note,
                notesVm,
                onBack = onBack,
                showDelete = false,
                // Inner screen: blow the note up to the whole screen.
                onExpand = if (onBack == null) ({ notesVm.setFullScreen(true) }) else null,
            )
        } else {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (state.noteId == null) "Keep fabric, measurements and ideas for this design in a linked note."
                    else "Opening note…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                if (state.noteId == null) {
                    Button(onClick = vm::createLinkedNote, modifier = Modifier.testTag(TAG_LINK_NOTE_BUTTON)) {
                        Text("Add a linked note")
                    }
                }
                if (onBack != null) {
                    TextButton(onClick = onBack) { Text("Back to sketch") }
                }
            }
        }
    }
}

@Composable
private fun EditorOverflow(vm: DesignsViewModel) {
    var open by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) ConfirmDeleteDialog("this design", onConfirm = vm::deleteOpenDesign, onDismiss = { confirmDelete = false })
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Clear canvas") }, onClick = { vm.clearCanvas(); open = false })
            DropdownMenuItem(text = { Text("Unlink note") }, onClick = { vm.unlinkNote(); open = false })
            DropdownMenuItem(
                text = { Text("Delete design") },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = { open = false; confirmDelete = true },
            )
        }
    }
}

private data class ToolGroup(val label: String, val tools: List<Tool>)

private val TOOL_GROUPS = listOf(
    ToolGroup("Draw", listOf(Tool.DRAW, Tool.LINE, Tool.BOX, Tool.OVAL)),
    ToolGroup("Edit", listOf(Tool.SELECT, Tool.POINTS, Tool.ERASE)),
    ToolGroup("Add", listOf(Tool.FILL, Tool.HARDWARE)),
)

private val Tool.hint: String
    get() = when (this) {
        Tool.DRAW -> "Freehand, cleaned up"
        Tool.LINE -> "Drag a straight line"
        Tool.BOX -> "Drag corner to corner"
        Tool.OVAL -> "Drag corner to corner"
        Tool.SELECT -> "Pick, move and change pieces"
        Tool.POINTS -> "Move, add and shape points"
        Tool.ERASE -> "Tap a line to remove it"
        Tool.FILL -> "Tap inside to colour"
        Tool.HARDWARE -> "Rivets, snaps, buttons"
    }

/** A chip that opens a menu; shows ▾ so it reads as a menu. */
@Composable
private fun MenuChip(
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable (close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text("$label ▾") },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            content { open = false }
        }
    }
}

@Composable
private fun ToolBar(state: SketchState, vm: DesignsViewModel) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 4.dp)) {
        // Main row: tool groups, grid settings, undo/redo.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TOOL_GROUPS.forEach { group ->
                val active = state.tool in group.tools
                MenuChip(
                    label = if (active) state.tool.label else group.label,
                    selected = active,
                    modifier = Modifier.testTag("group-${group.label}"),
                ) { close ->
                    group.tools.forEach { tool ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(tool.label)
                                    Text(tool.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            trailingIcon = { if (state.tool == tool) Text("✓") },
                            onClick = { vm.setTool(tool); close() },
                            modifier = Modifier.testTag("tool-${tool.name}"),
                        )
                    }
                }
            }
            MenuChip("Grid") { close ->
                DropdownMenuItem(
                    text = { Text("Snap to grid") },
                    trailingIcon = { if (state.options.snapToGrid) Text("✓") },
                    onClick = { vm.toggleSnap(); close() },
                )
                DropdownMenuItem(
                    text = { Text("Auto-straighten") },
                    trailingIcon = { if (state.options.straighten) Text("✓") },
                    onClick = { vm.toggleStraighten(); close() },
                )
            }
            VerticalDivider(Modifier.height(24.dp))
            IconButton(onClick = vm::undo, enabled = state.canUndo) { Text("↶", fontSize = 22.sp) }
            IconButton(onClick = vm::redo, enabled = state.canRedo) { Text("↷", fontSize = 22.sp) }
        }

        // Second row: what the current tool can do.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state.tool) {
                Tool.SELECT -> SelectActions(state, vm)
                Tool.POINTS -> PointActions(state, vm)
                Tool.FILL -> FillSwatches(state, vm)
                Tool.HARDWARE -> {
                    Stamp.entries.forEach { stamp ->
                        FilterChip(selected = state.stamp == stamp, onClick = { vm.setStamp(stamp) }, label = { Text(stamp.label) })
                    }
                    Hint("Tap to place")
                }
                else -> Hint(state.tool.hint)
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun SelectActions(state: SketchState, vm: DesignsViewModel) {
    if (state.selection.isEmpty()) {
        Hint("Tap pieces to select them, then drag to move")
        return
    }
    Text("${state.selection.size} selected", style = MaterialTheme.typography.labelLarge)
    val grouped = state.selection.any { state.shapes.getOrNull(it)?.group != null }
    MenuChip("Arrange", modifier = Modifier.testTag("menu-arrange")) { close ->
        DropdownMenuItem(text = { Text(if (grouped) "Ungroup" else "Group") }, onClick = {
            if (grouped) vm.ungroupSelection() else vm.groupSelection(); close()
        })
        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { vm.duplicateSelection(mirror = false); close() })
        DropdownMenuItem(text = { Text("Mirror copy") }, onClick = { vm.duplicateSelection(mirror = true); close() })
        DropdownMenuItem(text = { Text("Flip") }, onClick = { vm.flipSelection(); close() })
    }
    val stitched = state.selection.any { Edits.topstitchOf(state.shapes, it) != null }
    MenuChip("Stitching", modifier = Modifier.testTag("menu-stitching")) { close ->
        DropdownMenuItem(
            text = { Text(if (stitched) "Remove topstitch" else "Topstitch inside") },
            onClick = { vm.topstitchSelection(); close() },
            modifier = Modifier.testTag("action-topstitch"),
        )
        DropdownMenuItem(text = { Text("Make stitch line / solid line") }, onClick = { vm.toggleStitchStyle(); close() })
        HorizontalDivider()
        FillPattern.entries.forEach { pattern ->
            DropdownMenuItem(text = { Text("Quilting: ${pattern.label}") }, onClick = { vm.setPattern(pattern); close() })
        }
        DropdownMenuItem(text = { Text("No quilting") }, onClick = { vm.setPattern(null); close() })
    }
    MenuChip("Corners") { close ->
        DropdownMenuItem(text = { Text("Clip all corners") }, onClick = { vm.clipCorners(); close() })
        DropdownMenuItem(text = { Text("Round all corners") }, onClick = { vm.roundCorners(); close() })
        Text(
            "For one corner, use Edit › Points",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
    TextButton(onClick = vm::deleteSelection) { Text("Delete") }
    TextButton(onClick = vm::clearSelection) { Text("Done") }
}

@Composable
private fun PointActions(state: SketchState, vm: DesignsViewModel) {
    val point = state.selectedPoint
    val shape = state.selectedShape?.let { state.shapes.getOrNull(it) }
    when {
        shape == null -> Hint("Tap a line to edit its points")
        point == null -> Hint("Drag a point to move it. Tap the line to add one.")
        else -> {
            val isCorner = shape.corners.getOrElse(point) { true }
            FilterChip(selected = isCorner, onClick = { if (!isCorner) vm.toggleSelectedCorner() }, label = { Text("Corner") })
            FilterChip(selected = !isCorner, onClick = { if (isCorner) vm.toggleSelectedCorner() }, label = { Text("Smooth") })
            if (isCorner) {
                TextButton(onClick = { vm.styleSelectedCorner(Edits.CornerStyle.CLIPPED) }) { Text("Clip") }
                TextButton(onClick = { vm.styleSelectedCorner(Edits.CornerStyle.ROUNDED) }) { Text("Round") }
            }
            TextButton(onClick = vm::deleteSelectedPoint) { Text("Delete point") }
        }
    }
}

@Composable
private fun FillSwatches(state: SketchState, vm: DesignsViewModel) {
    FILL_COLORS.forEach { color ->
        val selected = state.fillColor == color
        Box(
            Modifier
                .size(32.dp)
                .background(color?.let { Color(it) } ?: MaterialTheme.colorScheme.surface, CircleShape)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                )
                .clickable { vm.setFillColor(color) },
            contentAlignment = Alignment.Center,
        ) {
            if (color == null) Text("✕", fontSize = 14.sp)
        }
    }
    Hint("Tap inside a shape")
}

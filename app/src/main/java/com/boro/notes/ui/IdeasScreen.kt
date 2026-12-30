package com.boro.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.data.Design
import com.boro.notes.data.Idea
import com.boro.notes.data.IdeaKind
import com.boro.notes.studio.Collage
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.GridView
import com.boro.notes.studio.Board
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import com.boro.notes.studio.CollageItem
import com.boro.notes.studio.CollageKind
import com.boro.notes.studio.StudioJson
import com.boro.notes.studio.BoardMark
import com.boro.notes.sketch.Pt
import com.boro.notes.ui.theme.DeskGrid
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import java.util.UUID
import kotlin.math.roundToInt

const val TAG_SKETCH_BOARD = "sketchBoard"
const val TAG_NEW_IDEA = "newIdea"
const val TAG_IDEA_PREFIX = "idea-"

/** The Sketch tab: a grid of quick ideas (sketches and collages), filtered by collection. */
@Composable
fun SketchBoard(vm: IdeasViewModel, designs: List<Design>, modifier: Modifier = Modifier, view: ShelfView = ShelfView.MEDIUM, profile: com.boro.notes.garment.Profile? = null) {
    val shown by vm.shown.collectAsStateWithLifecycle()
    val all by vm.ideas.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val current by vm.collection.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val desk = rememberDesk()
    Box(modifier.fillMaxSize().deskPaper(desk).testTag(TAG_SKETCH_BOARD)) {
        Column(Modifier.fillMaxSize()) {
            if (collections.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { FilterChip(selected = current == null, onClick = { vm.showCollection(null) }, label = { Text("All ${all.size}") }) }
                    items(collections) { c ->
                        FilterChip(
                            selected = current == c,
                            onClick = { vm.showCollection(if (current == c) null else c) },
                            leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(16.dp)) },
                            label = { Text("$c ${all.count { it.collection == c }}") },
                            modifier = Modifier.testTag("collection-$c"),
                        )
                    }
                }
            }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Lightbulb, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Quick ideas live here", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Sketch a silhouette, trace over a photo of something you spotted, or pin ideas together in a collage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = view.columns,
                    contentPadding = SHELF_PADDING,
                    horizontalArrangement = Arrangement.spacedBy(view.spacing),
                    verticalArrangement = Arrangement.spacedBy(view.spacing),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { it.id }) { idea ->
                        val kindIcon = when { idea.isPaint -> Icons.Filled.Palette; idea.kind == IdeaKind.SKETCH -> Icons.Filled.Brush; else -> Icons.Filled.Dashboard }
                        val title = idea.title.ifBlank { idea.kindName }
                        if (view.isList) {
                            ShelfRow(view, title, "$TAG_IDEA_PREFIX${idea.id}", onOpen = { vm.openIdea(idea.id) },
                                thumb = { IdeaThumbnail(idea, all, designs, it) }) { small ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(kindIcon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        listOfNotNull(idea.kindName, idea.collection).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!small && idea.note.isNotBlank()) {
                                    Text(idea.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (!small) Text(editedLabel(idea.updatedAt), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        } else {
                            val tiny = view == ShelfView.SMALL
                            Column(
                                Modifier
                                    .paperCard(desk)
                                    .clickable { vm.openIdea(idea.id) }
                                    .testTag("$TAG_IDEA_PREFIX${idea.id}"),
                            ) {
                                IdeaThumbnail(idea, all, designs, Modifier.fillMaxWidth().aspectRatio(if (idea.kind == IdeaKind.SKETCH) 0.75f else 1f))
                                Column(Modifier.padding(horizontal = if (tiny) 6.dp else 10.dp, vertical = if (tiny) 4.dp else 6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(kindIcon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(if (tiny) 12.dp else 14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            title,
                                            style = if (tiny) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!tiny && idea.note.isNotBlank()) {
                                        Text(idea.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = if (view == ShelfView.LARGE) 2 else 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        NewIdeaFab(vm, designs, profile, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp))
    }
}

@Composable
private fun NewIdeaFab(vm: IdeasViewModel, designs: List<Design>, profile: com.boro.notes.garment.Profile?, modifier: Modifier) {
    var picking by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    val photos = rememberPhotoSource { file -> vm.create(IdeaKind.SKETCH, photo = file) }
    Box(modifier) {
        FloatingActionButton(onClick = { open = true }, modifier = Modifier.testTag(TAG_NEW_IDEA)) {
            Icon(Icons.Filled.Add, contentDescription = "New idea")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Sketch") }, leadingIcon = { Icon(Icons.Filled.Brush, null) },
                onClick = { open = false; vm.create(IdeaKind.SKETCH) }, modifier = Modifier.testTag("new-sketch"),
            )
            DropdownMenuItem(
                text = { Text("Paint") }, leadingIcon = { Icon(Icons.Filled.Palette, null) },
                onClick = { open = false; vm.createPaint() }, modifier = Modifier.testTag("new-paint"),
            )
            DropdownMenuItem(
                text = { Text("Paint on a garment") }, leadingIcon = { Icon(Icons.Filled.Checkroom, null) },
                onClick = { open = false; picking = true }, modifier = Modifier.testTag("new-paint-garment"),
            )
            DropdownMenuItem(
                text = { Text("Trace a photo") }, leadingIcon = { Icon(Icons.Filled.PhotoCamera, null) },
                onClick = { open = false; photos.camera() },
            )
            DropdownMenuItem(
                text = { Text("Trace from gallery") }, leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) },
                onClick = { open = false; photos.gallery() },
            )
            DropdownMenuItem(
                text = { Text("Collage") }, leadingIcon = { Icon(Icons.Filled.Dashboard, null) },
                onClick = { open = false; vm.create(IdeaKind.COLLAGE) }, modifier = Modifier.testTag("new-collage"),
            )
        }
    }
    if (picking) GarmentOutlinePicker(designs, profile, onPick = { picking = false; vm.createPaint(it) }, onDismiss = { picking = false })
}

/** A Paint picture (a sketch whose pixels live in a PNG). The content check is cheap: no JSON parse. */
val Idea.isPaint: Boolean get() = kind == IdeaKind.SKETCH && content.contains("\"paint\":{")

/** What to call an untitled idea. */
val Idea.kindName: String get() = when { isPaint -> "Painting"; kind == IdeaKind.SKETCH -> "Sketch"; else -> "Collage" }

@Composable
fun IdeaThumbnail(idea: Idea, ideas: List<Idea>, designs: List<Design>, modifier: Modifier, depth: Int = 0) {
    when (idea.kind) {
        IdeaKind.SKETCH -> PadThumbnail(remember(idea.content) { StudioJson.pad(idea.content) }, modifier)
        IdeaKind.COLLAGE -> CollageView(remember(idea.content) { StudioJson.collage(idea.content) }, ideas, designs, modifier, depth = depth)
    }
}

/**
 * Title, one-line note, collection and delete, above a sketch or collage. With [actions] (the most
 * used tools of the screen, e.g. undo/redo and a cog) the collection moves into the ⋮ menu to make room.
 */
@Composable
internal fun IdeaHeader(draft: IdeaDraft, vm: IdeasViewModel, collections: List<String>, what: String, actions: (@Composable () -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    var confirmDelete by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var grouping by remember { mutableStateOf(false) }
    @Composable
    fun CollectionMenu() {
        DropdownMenu(expanded = grouping, onDismissRequest = { grouping = false }) {
            MenuLabel("Group it in")
            collections.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c) },
                    trailingIcon = { if (c == draft.idea.collection) Text("✓") },
                    onClick = { vm.setCollection(c); grouping = false },
                )
            }
            DropdownMenuItem(
                text = { Text("New collection…") }, leadingIcon = { Icon(Icons.Filled.Add, null) },
                onClick = { grouping = false; naming = true }, modifier = Modifier.testTag("new-collection"),
            )
            if (draft.idea.collection != null) {
                DropdownMenuItem(text = { Text("Not in a collection") }, onClick = { vm.setCollection(null); grouping = false })
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = vm::close, modifier = Modifier.testTag(TAG_BACK)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) {
            PlainField(draft.idea.title, vm::rename, "Name this $what", MaterialTheme.typography.titleMedium, Modifier.testTag("idea-title"))
            PlainField(draft.idea.note, vm::setNote, "Add a note", MaterialTheme.typography.bodySmall.copy(color = cs.onSurfaceVariant))
        }
        if (actions == null) {
            Box {
                FilterChip(
                    selected = draft.idea.collection != null,
                    onClick = { grouping = true },
                    leadingIcon = { Icon(Icons.Filled.Folder, null, Modifier.size(16.dp)) },
                    label = { Text(draft.idea.collection ?: "Collection", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = IntrinsicWidthCap)) },
                    modifier = Modifier.testTag("idea-collection"),
                )
                CollectionMenu()
            }
        } else {
            actions()
        }
        Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }, modifier = Modifier.testTag("idea-more")) { Icon(Icons.Filled.MoreVert, "More") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                if (actions != null) {
                    DropdownMenuItem(
                        text = { Text(draft.idea.collection?.let { "Collection: $it" } ?: "Add to a collection") },
                        leadingIcon = { Icon(Icons.Filled.Folder, null) },
                        onClick = { open = false; grouping = true }, modifier = Modifier.testTag("idea-collection"),
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete $what") }, leadingIcon = { Icon(Icons.Filled.Delete, null) },
                    onClick = { open = false; confirmDelete = true },
                )
            }
            if (actions != null) CollectionMenu()
        }
    }
    if (confirmDelete) ConfirmDeleteDialog("this $what", onConfirm = vm::deleteOpen, onDismiss = { confirmDelete = false })
    if (naming) {
        TextPrompt("New collection", "Pockets, hems, silhouettes…", "", onDone = { vm.setCollection(it) }, onDismiss = { naming = false })
    }
}

private val IntrinsicWidthCap: Dp = 96.dp

/** A borderless one-line text field with a faint placeholder. */
@Composable
internal fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val textStyle = if (style.color == Color.Unspecified) style.copy(color = cs.onSurface) else style
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = singleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(cs.primary),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = textStyle.copy(color = cs.onSurfaceVariant.copy(alpha = 0.6f)))
                inner()
            }
        },
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp).liftAboveKeyboard(),
    )
}

/** A small dialog asking for one line of text. */
@Composable
internal fun TextPrompt(title: String, hint: String, initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit, singleLine: Boolean = true) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, placeholder = { Text(hint) }, singleLine = singleLine,
                modifier = Modifier.fillMaxWidth().testTag("prompt-field"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); if (text.isNotBlank()) onDone(text.trim()) }, modifier = Modifier.testTag("prompt-ok")) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The open idea: sketch pad or collage. */
@Composable
fun IdeaEditor(draft: IdeaDraft, vm: IdeasViewModel, designs: List<Design>) {
    val collections by vm.collections.collectAsStateWithLifecycle()
    when (draft.idea.kind) {
        IdeaKind.SKETCH -> if (draft.pad.paint != null) PaintScreen(draft, vm, collections) else SketchPadScreen(draft, vm, collections)
        IdeaKind.COLLAGE -> CollageEditor(draft, vm, collections, designs)
    }
}

/** A list of things to pick one from. */
@Composable
internal fun PickerDialog(title: String, entries: List<Pair<Long, String>>, empty: String, onPick: (Long) -> Unit, onDismiss: () -> Unit, picked: Set<Long> = emptySet()) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (entries.isEmpty()) Text(empty)
            else LazyColumn(Modifier.height(320.dp)) {
                items(entries) { (id, name) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPick(id); onDismiss() }.padding(12.dp).testTag("pick-$id"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (id in picked) Text("✓", color = MaterialTheme.colorScheme.primary)
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

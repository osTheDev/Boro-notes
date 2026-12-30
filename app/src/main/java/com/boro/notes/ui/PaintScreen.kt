package com.boro.notes.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.boro.notes.paint.OutlinePlace
import com.boro.notes.paint.PPt
import com.boro.notes.paint.PaintShape
import com.boro.notes.paint.Patch
import com.boro.notes.paint.ShapeStyle
import com.boro.notes.paint.Tip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val TAG_PAINT = "paintScreen"
const val TAG_PAINT_CANVAS = "paintCanvas"

/** MS Paint-style basics (black, white, greys, brights and softs), then the app's dyes. */
private val PAINT_BASICS = listOf(
    0xFF000000, 0xFFFFFFFF, 0xFF7F7F7F, 0xFFC3C3C3, 0xFF880015, 0xFFB97A57, 0xFFED1C24, 0xFFFFAEC9,
    0xFFFF7F27, 0xFFFFC90E, 0xFFFFF200, 0xFFEFE4B0, 0xFF22B14C, 0xFFB5E61D, 0xFF00A2E8, 0xFF99D9EA,
    0xFF3F48CC, 0xFF7092BE, 0xFFA349A4, 0xFFC8BFE7,
)

private val CANVAS_SIZES = listOf(
    "Small" to (480 to 640), "Medium" to (720 to 960), "Large" to (1080 to 1440), "Square" to (960 to 960), "Wide" to (1280 to 720),
    "TV 4:3" to (TV_PAINT_W to TV_PAINT_H),
)

/** Background colours: what the eraser paints and new canvas grows in. */
private val BACKGROUNDS = listOf("White" to 0xFFFFFFFF, "Paper" to 0xFFFBF8F1, "Kraft" to 0xFFD9C3A0, "Black" to 0xFF1B1B1D)

private val TEXT_SIZES = listOf("S" to 20, "M" to 32, "L" to 48, "XL" to 72)
private val SNAPS = listOf("Off" to 0, "15°" to 15, "45°" to 45, "90°" to 90)

private fun PaintShape.label() = when (this) {
    PaintShape.LINE -> "Line"; PaintShape.CURVE -> "Curve"; PaintShape.BOX -> "Box"; PaintShape.ROUNDED -> "Rounded"
    PaintShape.OVAL -> "Oval"; PaintShape.TRIANGLE -> "Triangle"; PaintShape.POLYGON -> "Polygon"
}

private fun PaintShape.icon(): ImageVector = when (this) {
    PaintShape.LINE -> Icons.Filled.HorizontalRule; PaintShape.CURVE -> Icons.Filled.Gesture
    PaintShape.BOX -> Icons.Filled.CheckBoxOutlineBlank; PaintShape.ROUNDED -> Icons.Filled.CropSquare
    PaintShape.OVAL -> Icons.Filled.PanoramaFishEye; PaintShape.TRIANGLE -> Icons.Filled.ChangeHistory
    PaintShape.POLYGON -> Icons.Filled.Timeline
}

/**
 * Paint: an MS Paint-style pixel canvas on the Sketch board. One finger paints, two zoom and pan.
 * Tools sit in a ribbon under the title (each opens one popup with its settings), colours in a strip
 * along the bottom (tap for the main colour, hold for the second), undo/redo and the cog up top.
 */
@Composable
fun PaintScreen(draft: IdeaDraft, vm: IdeasViewModel, collections: List<String>) {
    val ref = draft.pad.paint ?: return
    val context = LocalContext.current
    val id = draft.idea.id
    val file = remember(ref.file) { PaintController.fileFor(context, ref.file) }
    var edits by remember(id) { mutableIntStateOf(0) }
    var saved by remember(id) { mutableIntStateOf(0) }
    var ctrl by remember(id) { mutableStateOf<PaintController?>(null) }
    LaunchedEffect(id) {
        val bg = ref.bg.toInt()
        val raster = withContext(Dispatchers.IO) { PaintController.load(file, ref.w, ref.h, bg) }
        ctrl = PaintController(raster, bg, ref.outline, onOutline = vm::setPaintOutline) { edits++; vm.paintTouched() }
    }

    fun save() {
        val c = ctrl ?: return
        if (edits == saved) return
        saved = edits
        val r = c.raster
        val px = r.px.copyOf()
        vm.savePaint(id, r.w, r.h, c.bg.toLong() and 0xFFFFFFFFL) { PaintController.save(file, px, r.w, r.h) }
    }
    LaunchedEffect(edits) {
        if (edits > saved) { delay(1200); save() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { ctrl?.finishPending(); save() }
    DisposableEffect(id) { onDispose { ctrl?.finishPending(); save() } }

    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var sendingToTv by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize().testTag(TAG_PAINT), color = cs.surface) {
        Column(Modifier.fillMaxSize()) {
            val c = ctrl
            IdeaHeader(draft, vm, collections, what = "painting", actions = {
                ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                    ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", "paint-undo", enabled = c != null && (c.canUndo || c.floating != null || c.curve != null || c.polygon.isNotEmpty())) { c?.undo() }
                    ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", "paint-redo", enabled = c?.canRedo == true) { c?.redo() }
                    if (c != null) CanvasCog(c, title = draft.idea.title, onBackground = { edits++ })
                }
                val sendToTv = LocalSendToTv.current
                if (c != null && sendToTv != null) {
                    Spacer(Modifier.width(4.dp))
                    ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                        ToolButton(Icons.Filled.Tv, "Send to TV", "paint-send-tv") { sendingToTv = true }
                    }
                    if (sendingToTv) {
                        LaunchedEffect(Unit) { sendToTv.refreshPhotos() }
                        val tvAlbums = sendToTv.photos.collectAsStateWithLifecycle().value.albums.filterNot { it.prep }.map { it.name }
                        SendToTvDialog(draft.idea.title, tvAlbums, onSend = { caption, album, show ->
                            c.finishPending()
                            val r = c.raster
                            val px = c.flattened()
                            val (w, h, bg) = Triple(r.w, r.h, c.bg)
                            scope.launch {
                                val upload = withContext(Dispatchers.Default) { paintingForTv(px, w, h, bg) }
                                sendToTv.addPhoto(upload, caption, album, show)
                            }
                        }, onDismiss = { sendingToTv = false })
                    }
                }
            })
            if (c == null) {
                Box(Modifier.weight(1f).fillMaxWidth().deskPaper(rememberDesk()))
                return@Column
            }
            PaintRibbon(c)
            PaintCanvas(c, Modifier.weight(1f).fillMaxWidth())
            ColourStrip(c)
        }
    }
    val c = ctrl
    val at = c?.textAt
    if (c != null && at != null) {
        TextDialog(onDone = { text ->
            textPatch(text, c.textSize, c.textBold, c.primary)?.let { c.placeText(it, at) } ?: run { c.textAt = null }
        }, onDismiss = { c.textAt = null })
    }
}

/** The tools, grouped by colour: pens, colour, shapes and text, selection. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaintRibbon(c: PaintController) {
    val cs = MaterialTheme.colorScheme
    val ink = Color(c.primary)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
            ToolPopup(Icons.Filled.Edit, "Pencil", "paint-pencil", selected = c.tool == PaintTool.PENCIL, accent = ink, onSelect = { c.pick(PaintTool.PENCIL) }) { _ ->
                PopupSection("Size · crisp pixels") {
                    ChoiceChips(listOf("1 px", "2 px", "3 px"), c.pencilSize - 1, "paint-pencil-size") { c.pencilSize = it + 1 }
                }
                PenToggles(c, "paint-pencil")
            }
            ToolPopup(Icons.Filled.Brush, "Brush", "paint-brush", selected = c.tool == PaintTool.BRUSH, accent = ink, onSelect = { c.pick(PaintTool.BRUSH) }) { _ ->
                PopupSection("Tip") {
                    ChoiceChips(listOf("Round", "Square", "Slanted"), c.brushTip.ordinal, "paint-tip") { c.brushTip = Tip.entries[it] }
                }
                PopupSection("Size") {
                    SizeDots(listOf("S" to 3f, "M" to 6f, "L" to 10f, "XL" to 16f, "XXL" to 24f), c.brushSize.toFloat(), ink, "paint-brush-size") { c.brushSize = it.toInt() }
                }
                PenToggles(c, "paint-brush")
            }
            ToolPopup(Icons.Filled.Grain, "Spray can", "paint-spray", selected = c.tool == PaintTool.SPRAY, accent = ink, onSelect = { c.pick(PaintTool.SPRAY) }) { _ ->
                PopupSection("Size") {
                    val sizes = listOf(8, 16, 28)
                    ChoiceChips(listOf("Small", "Medium", "Large"), sizes.indexOf(c.spraySize), "paint-spray-size") { c.spraySize = sizes[it] }
                }
                PopupSection("Density") {
                    val dens = listOf(10, 24, 50)
                    ChoiceChips(listOf("Light", "Medium", "Heavy"), dens.indexOf(c.sprayDensity), "paint-spray-density") { c.sprayDensity = dens[it] }
                }
                ToggleRow("Mirror", "Paint both halves at once", c.mirror, "paint-spray-mirror") { c.mirror = it }
            }
            ToolPopup(Icons.Filled.AutoFixNormal, "Eraser", "paint-eraser", selected = c.tool == PaintTool.ERASER, onSelect = { c.pick(PaintTool.ERASER) }) { close ->
                PopupSection("Size") {
                    val sizes = listOf(6, 16, 32, 56)
                    ChoiceChips(listOf("Small", "Medium", "Large", "Huge"), sizes.indexOf(c.eraserSize), "paint-eraser-size") { c.eraserSize = sizes[it] }
                }
                Hint("Paints the background colour (set it under the cog).")
                ToggleRow("Mirror", "Erase both halves at once", c.mirror, "paint-eraser-mirror") { c.mirror = it }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                ActionRow(Icons.Filled.DeleteSweep, "Clear the whole canvas", "paint-clear") { close(); c.clearCanvas() }
            }
        }
        ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
            ToolPopup(Icons.Filled.FormatColorFill, "Fill", "paint-bucket", selected = c.tool == PaintTool.BUCKET, accent = if (c.fillFabric >= 0) Color(com.boro.notes.studio.FABRICS[c.fillFabric].base) else ink, onSelect = { c.pick(PaintTool.BUCKET) }) { _ ->
                PopupSection("Fill with · then tap an area") {
                    ChoiceChips(listOf("Main colour", "Fabric"), if (c.fillFabric >= 0) 1 else 0, "paint-fill-mode") { c.fillFabric = if (it == 0) -1 else max(0, c.fillFabric) }
                }
                if (c.fillFabric >= 0) PopupSection("Fabric") { FabricDots(c.fillFabric) { c.fillFabric = it } }
                PopupSection("Spreads over") {
                    ChoiceChips(listOf("Exact colour", "Near colours"), if (c.tolerance > 0) 1 else 0, "paint-fill-spread") { c.tolerance = if (it == 0) 0 else 48 }
                }
            }
            ToolButton(Icons.Filled.Colorize, "Pick a colour", "paint-picker", selected = c.tool == PaintTool.PICKER) { c.pick(PaintTool.PICKER) }
        }
        ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
            ToolPopup(c.shape.icon(), "Shapes", "paint-shapes", selected = c.tool == PaintTool.SHAPE, accent = ink, onSelect = { c.pick(PaintTool.SHAPE) }) { _ ->
                PopupSection("Shape · drag corner to corner") {
                    ChoiceChips(PaintShape.entries.map { it.label() }, c.shape.ordinal, "paint-shape") { c.finishPending(); c.shape = PaintShape.entries[it] }
                }
                if (c.shape == PaintShape.CURVE) Hint("Drag a line, then drag again to bend it.")
                if (c.shape == PaintShape.POLYGON) Hint("Tap or drag each corner; tap the first corner to close it.")
                PopupSection("Style") {
                    ChoiceChips(listOf("Outline", "Solid", "Outline + 2nd colour"), c.shapeStyle.ordinal, "paint-shape-style") { c.shapeStyle = ShapeStyle.entries[it] }
                }
                PopupSection("Line size") {
                    val sizes = listOf(1, 2, 4, 8)
                    ChoiceChips(sizes.map { "$it px" }, sizes.indexOf(c.shapeSize), "paint-shape-size") { c.shapeSize = sizes[it] }
                }
                PopupSection("Snap line angles") {
                    ChoiceChips(SNAPS.map { it.first }, SNAPS.indexOfFirst { it.second == c.snapDeg }, "paint-shape-snap") { c.snapDeg = SNAPS[it].second }
                }
                ToggleRow("Perfect square / circle", "Boxes and ovals keep even sides", c.square, "paint-shape-square") { c.square = it }
            }
            ToolPopup(Icons.Filled.TextFields, "Text", "paint-text", selected = c.tool == PaintTool.TEXT, accent = ink, onSelect = { c.pick(PaintTool.TEXT) }) { _ ->
                Hint("Tap where the text goes, type it, then drag it into place.")
                PopupSection("Size") {
                    ChoiceChips(TEXT_SIZES.map { it.first }, TEXT_SIZES.indexOfFirst { it.second == c.textSize }, "paint-text-size") { c.textSize = TEXT_SIZES[it].second }
                }
                ToggleRow("Bold", null, c.textBold, "paint-text-bold") { c.textBold = it }
            }
            ToolPopup(Icons.Filled.CropFree, "Select", "paint-select", selected = c.tool == PaintTool.SELECT, onSelect = { c.pick(PaintTool.SELECT) }) { close ->
                PopupSection("Select by") {
                    ChoiceChips(listOf("Box", "Freeform"), if (c.selectFree) 1 else 0, "paint-select-mode") { c.selectFree = it == 1 }
                }
                ToggleRow("See-through background", "The background colour doesn't cover what's under it", c.selectClear, "paint-select-clear") { c.selectClear = it }
                ToggleRow("Keep its shape", "Stretching keeps the same proportions", c.square, "paint-select-ratio") { c.square = it }
                Hint("Drag it to move, the corner dot to stretch; flip, turn and copy appear above the canvas.")
                ActionRow(Icons.Filled.SelectAll, "Select all", "paint-select-all") { close(); c.selectAll() }
            }
        }
        c.outline?.let { o ->
            ToolGroup(cs.surfaceContainerHighest, cs.onSurface) {
                ToolPopup(Icons.Filled.Checkroom, "Garment outline", "paint-outline") { _ ->
                    Hint("${o.name}. Locked: painting and erasing never change it.")
                    PopupSection("Show it") {
                        ChoiceChips(OutlinePlace.entries.map { it.label }, o.place.ordinal, "paint-outline-place") { i -> c.changeOutline { it.copy(place = OutlinePlace.entries[i]) } }
                    }
                    if (o.place != OutlinePlace.HIDDEN) {
                        PopupSection("Lines") {
                            ChoiceChips(listOf("Clear", "Faint"), if (o.faint) 1 else 0, "paint-outline-faint") { i -> c.changeOutline { it.copy(faint = i == 1) } }
                        }
                        ToggleRow("Stitching and buttons", null, o.details, "paint-outline-details") { on -> c.changeOutline { it.copy(details = on) } }
                        ToggleRow("Fill stops at the seams", "The paint bucket fills one panel at a time", o.stopsFill, "paint-outline-walls") { on -> c.changeOutline { it.copy(stopsFill = on) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun PenToggles(c: PaintController, tag: String) {
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    ToggleRow("Mirror", "Paint both halves at once", c.mirror, "$tag-mirror") { c.mirror = it }
    ToggleRow("Straighten", "Clean straight lines and corners when you lift", c.straighten, "$tag-straighten") { c.straighten = it }
    if (c.straighten) {
        PopupSection("Level lines") {
            ChoiceChips(SNAPS.map { it.first }, SNAPS.indexOfFirst { it.second == c.snapDeg }, "$tag-level") { c.snapDeg = SNAPS[it].second }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}

/** The cog: canvas size and background, grids, zoom, share and clear. */
@Composable
private fun CanvasCog(c: PaintController, title: String, onBackground: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    ToolPopup(Icons.Filled.Settings, "Canvas", "paint-cog") { close ->
        PopupSection("Size · ${c.raster.w} × ${c.raster.h} px") {
            ChoiceChips(CANVAS_SIZES.map { it.first }, CANVAS_SIZES.indexOfFirst { it.second == (c.raster.w to c.raster.h) }, "paint-size") {
                val (w, h) = CANVAS_SIZES[it].second
                c.resize(w, h)
            }
        }
        Hint("Growing adds background on the right and bottom; shrinking crops from there. Undo puts it back.")
        PopupSection("Background") {
            ChoiceChips(BACKGROUNDS.map { it.first }, BACKGROUNDS.indexOfFirst { it.second.toInt() == c.bg }, "paint-bg") {
                c.changeBackground(BACKGROUNDS[it].second.toInt())
                onBackground()
            }
        }
        ToggleRow("Pixel grid", "Shows each pixel when zoomed right in", c.pixelGrid, "paint-pixel-grid") { c.pixelGrid = it }
        ToggleRow("Guide grid", "Faint squares to line things up", c.guideGrid, "paint-guide-grid") { c.guideGrid = it }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        ActionRow(Icons.Filled.ZoomOutMap, "Fit to screen", "paint-zoom-fit") { close(); c.resetView() }
        ActionRow(Icons.Filled.ZoomIn, "Actual pixels", "paint-zoom-1") { close(); c.zoomTo(1f) }
        ActionRow(Icons.Filled.ZoomIn, "Zoom in close (8×)", "paint-zoom-8") { close(); c.zoomTo(8f) }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        ActionRow(Icons.Filled.Share, "Share as PNG", "paint-share") {
            close()
            c.finishPending()
            val r = c.raster
            val px = c.flattened()
            scope.launch { sharePng(context, px, r.w, r.h, title) }
        }
        ActionRow(Icons.Filled.DeleteSweep, "Clear canvas", "paint-cog-clear") { close(); c.clearCanvas() }
    }
}

private suspend fun sharePng(context: Context, px: IntArray, w: Int, h: Int, title: String) {
    val name = title.ifBlank { "Painting" }.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "Painting" } + ".png"
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        File(dir, name).takeIf { PaintController.save(it, px, w, h) }
    } ?: return
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share painting").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** The picture on the desk, with the live selection, grids and the chips for half-done work. */
@Composable
private fun PaintCanvas(c: PaintController, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val dens = LocalDensity.current.density
    c.density = dens
    Box(
        modifier
            .clipToBounds()
            .deskPaper(rememberDesk())
            .onSizeChanged { c.viewW = it.width.toFloat(); c.viewH = it.height.toFloat() }
            .testTag(TAG_PAINT_CANVAS)
            .pointerInput(c) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val session = c.begin(c.toCanvas(down.position))
                    var multi = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            if (!multi) { multi = true; session?.cancel() }
                            c.zoomBy(event.calculateCentroid(), event.calculateZoom(), event.calculatePan())
                            event.changes.forEach { it.consume() }
                        } else if (!multi) {
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            ch.consume()
                            session?.move(c.toCanvas(ch.position))
                        }
                    }
                    if (!multi) session?.end()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val v = c.version
            val r = c.raster
            val s = c.scale
            val o = c.origin + c.pan
            // A sheet lying on the desk.
            drawRect(Color.Black.copy(alpha = 0.18f), topLeft = o + Offset(2 * density, 4 * density), size = Size(r.w * s, r.h * s))
            translate(o.x, o.y) {
                scale(s, s, pivot = Offset.Zero) {
                    drawImage(c.image, srcOffset = IntOffset.Zero, srcSize = IntSize(r.w, r.h), dstOffset = IntOffset.Zero, dstSize = IntSize(r.w, r.h), filterQuality = FilterQuality.None)
                    val hair = 1f / s
                    val left = max(0, floor(-o.x / s).toInt()); val right = min(r.w, ceil((size.width - o.x) / s).toInt())
                    val top = max(0, floor(-o.y / s).toInt()); val bottom = min(r.h, ceil((size.height - o.y) / s).toInt())
                    if (c.guideGrid) {
                        val ink = Color(0xFF2E4A7D).copy(alpha = 0.22f)
                        var x = 0; while (x <= r.w) { if (x in left..right) drawLine(ink, Offset(x.toFloat(), top.toFloat()), Offset(x.toFloat(), bottom.toFloat()), hair); x += 40 }
                        var y = 0; while (y <= r.h) { if (y in top..bottom) drawLine(ink, Offset(left.toFloat(), y.toFloat()), Offset(right.toFloat(), y.toFloat()), hair); y += 40 }
                    }
                    if (c.pixelGrid && s >= 8f) {
                        val ink = Color(0xFF7F7F7F).copy(alpha = 0.35f)
                        for (x in left..right) drawLine(ink, Offset(x.toFloat(), top.toFloat()), Offset(x.toFloat(), bottom.toFloat()), hair)
                        for (y in top..bottom) drawLine(ink, Offset(left.toFloat(), y.toFloat()), Offset(right.toFloat(), y.toFloat()), hair)
                    }
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6 * density / s, 4 * density / s))
                    if (c.mirror && c.tool in setOf(PaintTool.PENCIL, PaintTool.BRUSH, PaintTool.SPRAY, PaintTool.ERASER)) {
                        drawLine(Color(0xFF2E4A7D).copy(alpha = 0.45f), Offset(c.mirrorX, 0f), Offset(c.mirrorX, r.h.toFloat()), 1.5f * density / s, pathEffect = dash)
                    }
                    c.floating?.let { f ->
                        drawImage(f.image, srcOffset = IntOffset.Zero, srcSize = IntSize(f.patch.w, f.patch.h), dstOffset = IntOffset(f.ix, f.iy), dstSize = IntSize(f.iw, f.ih), filterQuality = FilterQuality.None)
                        drawRect(Color.White, Offset(f.x, f.y), Size(f.w, f.h), style = Stroke(2 * density / s))
                        drawRect(Color(0xFF2E4A7D), Offset(f.x, f.y), Size(f.w, f.h), style = Stroke(1.5f * density / s, pathEffect = dash))
                        drawCircle(Color.White, 8 * density / s, Offset(f.x + f.w, f.y + f.h))
                        drawCircle(Color(0xFF2E4A7D), 6 * density / s, Offset(f.x + f.w, f.y + f.h))
                    }
                    if (c.selecting.size >= 2) {
                        val path = Path().apply {
                            moveTo(c.selecting[0].x, c.selecting[0].y)
                            c.selecting.drop(1).forEach { lineTo(it.x, it.y) }
                            close()
                        }
                        drawPath(path, Color.White, style = Stroke(2 * density / s))
                        drawPath(path, Color(0xFF2E4A7D), style = Stroke(1.5f * density / s, pathEffect = dash))
                    }
                    c.polygon.firstOrNull()?.let { first ->
                        drawCircle(Color(0xFFD32F2F), 9 * density / s, Offset(first.x, first.y), style = Stroke(2 * density / s))
                    }
                }
            }
        }
        // Chips for work in progress, over the top of the canvas.
        val f = c.floating
        Row(Modifier.align(Alignment.TopStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                f != null -> ToolGroup(cs.inverseSurface, cs.inverseOnSurface) {
                    ToolButton(Icons.Filled.Flip, "Flip across", "paint-flip-h") { c.flipFloating(horizontal = true) }
                    Box(Modifier.graphicsLayer { rotationZ = 90f }) { ToolButton(Icons.Filled.Flip, "Flip upside down", "paint-flip-v") { c.flipFloating(horizontal = false) } }
                    ToolButton(Icons.Filled.Rotate90DegreesCw, "Turn", "paint-turn") { c.turnFloating() }
                    ToolButton(Icons.Filled.ContentCopy, "Stamp a copy", "paint-copy") { c.copyFloating() }
                    ToolButton(Icons.Filled.Delete, "Delete", "paint-sel-delete") { c.deleteFloating() }
                    ToolButton(Icons.Filled.Check, "Put it down", "paint-sel-done") { c.commitFloating() }
                }
                c.curve != null -> PaintChip("Drag to bend it · Done", cs.primary, cs.onPrimary, "paint-curve-done") { c.finishPending() }
                c.polygon.isNotEmpty() -> PaintChip("Tap the first corner, or Done", cs.primary, cs.onPrimary, "paint-polygon-done") { c.closePolygon() }
            }
        }
        if (c.zoom != 1f || c.pan != Offset.Zero) {
            PaintChip("${(c.scale * 100).roundToInt()}%", cs.inverseSurface, cs.inverseOnSurface, "paint-zoom-reset", Modifier.align(Alignment.TopEnd).padding(8.dp)) { c.resetView() }
        }
    }
}

@Composable
private fun PaintChip(text: String, bg: Color, fg: Color, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp).testTag(tag),
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelLarge) }
}

/**
 * The colours: the main colour over the second (tap to swap), the palette in two rows like Paint
 * (tap a swatch for the main colour, hold it for the second), then the mixer for your own.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ColourStrip(c: PaintController) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val custom = remember { mutableStateListOf<Long>().apply { addAll(loadCustomColours(context)) } }
    var mixing by remember { mutableStateOf(false) }
    val palette = PAINT_BASICS + PUNCH_COLORS.map { it.toArgb().toLong() and 0xFFFFFFFFL } + custom
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).clickable { c.swapColours() }.testTag("paint-colours")) {
            Box(Modifier.size(30.dp).align(Alignment.BottomEnd).background(Color(c.secondary)).border(1.dp, cs.outline))
            Box(Modifier.size(30.dp).align(Alignment.TopStart).background(Color(c.primary)).border(2.dp, cs.onSurface))
            Icon(Icons.Filled.SwapHoriz, "Swap colours", Modifier.size(14.dp).align(Alignment.BottomStart), tint = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            palette.chunked(2).forEachIndexed { col, pair ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    pair.forEachIndexed { row, colour ->
                        val argb = colour.toInt()
                        val on = argb == c.primary
                        Box(
                            Modifier.size(22.dp)
                                .background(Color(argb))
                                .border(if (on) 2.dp else 1.dp, if (on) cs.primary else cs.outline)
                                .combinedClickable(onClick = { c.primary = argb }, onLongClick = { c.secondary = argb })
                                .testTag("paint-swatch-${col * 2 + row}"),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(cs.tertiaryContainer).clickable { mixing = true }.testTag("paint-mixer"),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Palette, "Mix a colour", tint = cs.onTertiaryContainer) }
    }
    if (mixing) {
        ColourMixer(c.primary, onUse = { argb ->
            c.primary = argb
            val l = argb.toLong() and 0xFFFFFFFFL
            if (l !in palette) {
                custom.add(0, l)
                while (custom.size > 12) custom.removeAt(custom.size - 1)
                saveCustomColours(context, custom)
            }
        }, onDismiss = { mixing = false })
    }
}

private fun loadCustomColours(context: Context): List<Long> =
    context.getSharedPreferences("paint", Context.MODE_PRIVATE).getString("custom", "").orEmpty()
        .split(',').mapNotNull { it.trim().toLongOrNull(16) }

private fun saveCustomColours(context: Context, colours: List<Long>) {
    context.getSharedPreferences("paint", Context.MODE_PRIVATE).edit().putString("custom", colours.joinToString(",") { it.toString(16) }).apply()
}

/** Mix a colour by hue, strength and brightness (or type its hex). */
@Composable
private fun ColourMixer(initial: Int, onUse: (Int) -> Unit, onDismiss: () -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableStateOf(start[0]) }
    var sat by remember { mutableStateOf(start[1]) }
    var value by remember { mutableStateOf(start[2]) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    var hex by remember { mutableStateOf("%06X".format(initial and 0xFFFFFF)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mix a colour") },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(argb)).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(8.dp))
                Text("Hue", style = MaterialTheme.typography.labelMedium)
                Slider(hue, { hue = it; hex = "%06X".format(android.graphics.Color.HSVToColor(floatArrayOf(it, sat, value)) and 0xFFFFFF) }, valueRange = 0f..360f, modifier = Modifier.testTag("mix-hue"))
                Text("Strength", style = MaterialTheme.typography.labelMedium)
                Slider(sat, { sat = it; hex = "%06X".format(android.graphics.Color.HSVToColor(floatArrayOf(hue, it, value)) and 0xFFFFFF) }, modifier = Modifier.testTag("mix-sat"))
                Text("Brightness", style = MaterialTheme.typography.labelMedium)
                Slider(value, { value = it; hex = "%06X".format(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, it)) and 0xFFFFFF) }, modifier = Modifier.testTag("mix-value"))
                OutlinedTextField(
                    hex,
                    { t ->
                        hex = t.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        if (hex.length == 6) {
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV((0xFF000000 or hex.toLong(16)).toInt(), hsv)
                            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                        }
                    },
                    label = { Text("Hex") }, prefix = { Text("#") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mix-hex"),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onUse(argb); onDismiss() }, modifier = Modifier.testTag("mix-use")) { Text("Use") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TextDialog(onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text") },
        text = {
            OutlinedTextField(text, { text = it }, placeholder = { Text("Type here") }, modifier = Modifier.fillMaxWidth().testTag("paint-text-field"))
        },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onDone(text) else onDismiss() }, modifier = Modifier.testTag("paint-text-ok")) { Text("Place") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Renders [text] as crisp (not smoothed) pixels in [colour], ready to float on the canvas. */
fun textPatch(text: String, size: Int, bold: Boolean, colour: Int): Patch? {
    val paint = android.graphics.Paint().apply {
        isAntiAlias = false
        textSize = size.toFloat()
        color = colour
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
    val lines = text.trimEnd().lines()
    if (lines.all { it.isBlank() }) return null
    val fm = paint.fontMetrics
    val lineH = ceil(fm.descent - fm.ascent).toInt().coerceAtLeast(1)
    val w = (ceil(lines.maxOf { paint.measureText(it) }).toInt() + 2).coerceIn(1, 4096)
    val h = (lineH * lines.size).coerceIn(1, 4096)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    lines.forEachIndexed { i, line -> canvas.drawText(line, 1f, -fm.ascent + i * lineH, paint) }
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    return Patch(w, h, px)
}

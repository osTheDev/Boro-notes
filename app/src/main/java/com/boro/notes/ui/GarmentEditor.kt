package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.boro.notes.garment.DotKind
import com.boro.notes.garment.GBounds
import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentDrawing
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.LineKind
import com.boro.notes.garment.Units
import com.boro.notes.garment.UserLine
import com.boro.notes.sketch.DrawOptions
import com.boro.notes.sketch.Geometry
import com.boro.notes.sketch.Pt
import com.boro.notes.studio.FABRICS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val TAG_GARMENT_EDITOR = "garmentEditor"
const val TAG_GARMENT_CANVAS = "garmentCanvas"

private enum class GTool { SHAPE, DRAW, FILL, ERASE }

private val GARMENT_PEN_SIZES = listOf("Fine" to 1.5f, "Pen" to 2.5f, "Bold" to 4f)
private val TOPSTITCH = Color(0xFFC08A1E)
private val RIVET = Color(0xFFB5562B)

/** A panel's outline and its fabric, ready to draw. */
private typealias Panel = Pair<List<Pt>, Int>

/** Works out the filled panels off the main thread (they follow every reshape). */
@Composable
private fun rememberPanels(g: Garment, side: GarmentSide): List<Panel> {
    val panels by produceState(initialValue = emptyList<Panel>(), g, side) {
        value = withContext(Dispatchers.Default) {
            g.art(side).fills.mapNotNull { s -> Garments.panel(g, side, Pt(s.x, s.y))?.let { it to s.fabric } }
        }
    }
    return panels
}

/** Draws a garment side: fills, preset lines, hardware, your lines; [toPx] maps inches to the canvas. */
private fun DrawScope.drawGarment(
    d: GarmentDrawing,
    art: com.boro.notes.garment.SideArt,
    panels: List<Panel>,
    scale: Float,
    origin: Offset,
    ink: Color,
    lineScale: Float = 1f,
) {
    fun px(p: Pt) = Offset(origin.x + p.x * scale, origin.y + p.y * scale)
    fun path(pts: List<Pt>, closed: Boolean) = Path().apply {
        if (pts.isEmpty()) return@apply
        moveTo(px(pts[0]).x, px(pts[0]).y)
        for (i in 1 until pts.size) lineTo(px(pts[i]).x, px(pts[i]).y)
        if (closed) close()
    }
    panels.forEach { (poly, fabric) -> FABRICS.getOrNull(fabric)?.let { fillFabric(path(poly, true), it, density * 0.9f) } }
    val w = density * lineScale
    d.lines.forEach { l ->
        when (l.kind) {
            LineKind.OUTLINE -> drawPath(path(l.pts, l.closed), ink, style = Stroke(2.2f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            LineKind.SEAM -> drawPath(path(l.pts, l.closed), ink, style = Stroke(1.3f * w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            LineKind.STITCH -> drawPath(
                path(l.pts, l.closed), TOPSTITCH,
                style = Stroke(1.1f * w, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * w, 3f * w))),
            )
        }
    }
    d.dots.forEach { dot ->
        val c = px(dot.at)
        val r = dot.r * scale
        if (dot.kind == DotKind.RIVET) {
            drawCircle(RIVET, r, c)
            drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(0.8f * w))
        } else {
            drawCircle(Color(0xFF8E8E8C), r, c)
            drawCircle(ink, r, c, style = Stroke(1f * w))
        }
    }
    art.lines.forEach { l ->
        val effect = if (l.stitch) PathEffect.dashPathEffect(floatArrayOf(4f * w, 3f * w)) else null
        drawPath(path(l.pts(), l.closed), Color(l.color), style = Stroke(l.width * w, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
    }
}

/** A small read-only drawing of a garment's front, fitted into [modifier]. */
@Composable
fun GarmentPreview(g: Garment, modifier: Modifier, ink: Color = Color(0xFF2B2B2B), side: GarmentSide = GarmentSide.FRONT) {
    val d = remember(g, side) { Garments.draw(g, side) }
    val panels = rememberPanels(g, side)
    Canvas(modifier) {
        val b = d.bounds
        val scale = minOf(size.width / b.width, size.height / b.height)
        val origin = Offset((size.width - b.width * scale) / 2 - b.minX * scale, (size.height - b.height * scale) / 2 - b.minY * scale)
        drawGarment(d, g.art(side), panels, scale, origin, ink, lineScale = 0.6f)
    }
}

/**
 * The garment editor: preset lines are locked and reshaped only with handles; your lines and
 * fills go on top. Tools follow the app's one-popup pattern.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GarmentEditor(draft: GarmentDraft, vm: DesignsViewModel) {
    val cs = MaterialTheme.colorScheme
    val g = draft.garment
    val side = draft.side
    var tool by rememberSaveable { mutableStateOf(GTool.SHAPE) }
    var addPoints by rememberSaveable { mutableStateOf(false) }
    var ink by rememberSaveable { mutableStateOf(INK_COLORS[0]) }
    var penWidth by rememberSaveable { mutableStateOf(2.5f) }
    var straighten by rememberSaveable { mutableStateOf(true) }
    var stitch by rememberSaveable { mutableStateOf(false) }
    var mirrorLines by rememberSaveable { mutableStateOf(true) }
    var fabric by rememberSaveable { mutableStateOf(1) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val live = remember { mutableStateListOf<Pt>() }
    val drawing = remember(g, side) { Garments.draw(g, side) }
    val panels = rememberPanels(g, side)
    // The frame stays put while a handle is dragged, so the handle stays under the finger.
    var frame by remember(draft.id) { mutableStateOf(drawing.bounds) }
    LaunchedEffect(drawing.bounds, dragging) { if (dragging == null) frame = drawing.bounds }
    val current by rememberUpdatedState(g)
    val currentDrawing by rememberUpdatedState(drawing)

    Surface(Modifier.fillMaxSize().testTag(TAG_GARMENT_EDITOR), color = cs.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::close, modifier = Modifier.testTag(TAG_BACK)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Box(Modifier.weight(1f)) {
                    PlainField(draft.name, vm::rename, g.kind.label, MaterialTheme.typography.titleLarge, Modifier.testTag("garment-name"))
                }
                Box {
                    var open by remember { mutableStateOf(false) }
                    IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(text = { Text("Delete design") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { open = false; confirmDelete = true })
                    }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GarmentSide.entries.forEach { s ->
                    FilterChip(selected = side == s, onClick = { vm.setGarmentSide(s) }, label = { Text(s.label) }, modifier = Modifier.testTag("garment-side-${s.name}"))
                }
                Text(
                    if (g.mirrored) "Legs mirrored" else "Legs unlocked",
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds().background(cs.surfaceContainerHighest.copy(alpha = 0.5f))) {
                val dens = LocalDensity.current
                val wPx = with(dens) { maxWidth.toPx() }
                val hPx = with(dens) { maxHeight.toPx() }
                val f: GBounds = frame
                val fit = minOf(wPx / f.width, hPx / f.height) * 0.94f
                val baseOrigin = Offset((wPx - f.width * fit) / 2 - f.minX * fit, (hPx - f.height * fit) / 2 - f.minY * fit)
                val scale = fit * zoom
                val origin = baseOrigin * zoom + pan
                val currentScale by rememberUpdatedState(scale)
                val currentOrigin by rememberUpdatedState(origin)
                val touch = with(dens) { 26.dp.toPx() }
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .testTag(TAG_GARMENT_CANVAS)
                        .pointerInput(tool, addPoints, ink, penWidth, straighten, stitch, mirrorLines, fabric, side) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun inches(o: Offset) = Pt((o.x - currentOrigin.x) / currentScale, (o.y - currentOrigin.y) / currentScale)
                                down.consume()
                                val start = inches(down.position)
                                val tol = touch / currentScale
                                // Handles win in the Shape tool.
                                val handle = if (tool == GTool.SHAPE) Garments.handleAt(currentDrawing, start, tol) else null
                                var multi = false
                                var moved = false
                                if (handle != null) {
                                    dragging = handle.id
                                    vm.garmentCheckpoint()
                                }
                                live.clear()
                                if (handle == null && tool != GTool.SHAPE) live.add(start)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2 && dragging == null) {
                                        multi = true
                                        live.clear()
                                        val c = event.calculateCentroid()
                                        val newZoom = (zoom * event.calculateZoom()).coerceIn(0.6f, 6f)
                                        val k = newZoom / zoom
                                        pan = c - (c - pan) * k + event.calculatePan()
                                        zoom = newZoom
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }
                                    val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                    ch.consume()
                                    if (multi) continue
                                    val at = inches(ch.position)
                                    when {
                                        handle != null -> vm.changeGarment(record = false) { Garments.drag(it, handle.id, at) }
                                        tool == GTool.SHAPE -> if (moved) pan += ch.position - ch.previousPosition
                                        else -> live.add(at)
                                    }
                                }
                                dragging = null
                                val pts = live.toList()
                                live.clear()
                                if (multi || handle != null) return@awaitEachGesture
                                when (tool) {
                                    GTool.SHAPE -> if (!moved && addPoints) {
                                        vm.changeGarment { Garments.addFlare(it, start, tol * 1.2f) ?: it }
                                    }
                                    GTool.DRAW -> {
                                        val line = makeLine(pts, current, side, straighten, ink, penWidth, stitch) ?: return@awaitEachGesture
                                        vm.changeGarment { gg ->
                                            val art = gg.art(side)
                                            val extra = if (mirrorLines) listOf(line.copy(points = line.points.mapIndexed { i, v -> if (i % 2 == 0) -v else v })) else emptyList()
                                            gg.withArt(side, art.copy(lines = art.lines + line + extra))
                                        }
                                    }
                                    GTool.FILL -> {
                                        val at = pts.lastOrNull() ?: start
                                        vm.changeGarment { Garments.fill(it, side, at, fabric) }
                                    }
                                    GTool.ERASE -> vm.changeGarment { Garments.erase(it, side, pts, tol * 0.6f) }
                                }
                            }
                        },
                ) {
                    drawGarment(drawing, g.art(side), panels, scale, origin, Color(0xFF2B2B2B))
                    // The line being drawn, or the eraser's trail.
                    if (live.size > 1) {
                        val p = Path().apply {
                            moveTo(origin.x + live[0].x * scale, origin.y + live[0].y * scale)
                            for (i in 1 until live.size) lineTo(origin.x + live[i].x * scale, origin.y + live[i].y * scale)
                        }
                        val eraser = tool == GTool.ERASE
                        drawPath(p, if (eraser) Color(0x55D32F2F) else Color(ink), style = Stroke(if (eraser) touch * 0.9f else penWidth * density, cap = StrokeCap.Round))
                    }
                    if (tool == GTool.SHAPE) {
                        drawing.handles.forEach { h ->
                            val c = Offset(origin.x + h.at.x * scale, origin.y + h.at.y * scale)
                            val on = h.id == dragging
                            drawCircle(Color.White, (if (on) 11f else 8f) * density, c)
                            drawCircle(if (h.id.startsWith("flare")) Color(0xFFB3261E) else Color(0xFF2E4A7D), (if (on) 8f else 5.5f) * density, c)
                        }
                    }
                }
                // While dragging, what the handle measures.
                val chip = dragging?.let { id -> Garments.handleMeasure(g, id)?.let { (drawing.handles.firstOrNull { it.id == id }?.label ?: "") + " · " + it } }
                val hint = when {
                    chip != null -> chip
                    tool == GTool.SHAPE && addPoints -> "Tap a side seam or inseam to add a point, then drag it"
                    tool == GTool.SHAPE -> "Drag a dot to reshape · pinch to zoom"
                    tool == GTool.FILL -> "Tap inside a panel to fill it"
                    tool == GTool.ERASE -> "Rub out your lines, fills and seam points (the garment stays)"
                    else -> null
                }
                if (hint != null) {
                    Text(
                        hint, style = MaterialTheme.typography.labelLarge, color = cs.inverseOnSurface,
                        modifier = Modifier.align(Alignment.TopCenter).padding(10.dp).clip(RoundedCornerShape(50)).background(cs.inverseSurface.copy(alpha = 0.85f))
                            .padding(horizontal = 12.dp, vertical = 6.dp).testTag("garment-hint"),
                    )
                }
                if (zoom != 1f || pan != Offset.Zero) {
                    Text(
                        "Fit", style = MaterialTheme.typography.labelLarge, color = cs.onPrimary,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(cs.primary)
                            .clickable { zoom = 1f; pan = Offset.Zero }.padding(horizontal = 12.dp, vertical = 6.dp).testTag("garment-fit"),
                    )
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToolGroup(cs.primaryContainer, cs.onPrimaryContainer) {
                    ToolPopup(Icons.Filled.OpenWith, "Shape", "garment-shape", selected = tool == GTool.SHAPE, onSelect = { tool = GTool.SHAPE }) { _ ->
                        ToggleRow("Legs mirror", if (g.mirrored) "Both legs change together" else "Each leg has its own handles", g.mirrored, "garment-mirror") { on ->
                            vm.changeGarment { Garments.setMirrored(it, on) }
                        }
                        ToggleRow("Add seam points", "Tap a seam to add a point you can drag to flare or nip it", addPoints, "garment-add-points") { addPoints = it }
                    }
                    ToolPopup(Icons.Filled.Tune, "Features", "garment-features") { _ ->
                        val ft = g.features
                        fun set(change: (com.boro.notes.garment.Features) -> com.boro.notes.garment.Features) = vm.changeGarment { it.copy(features = change(it.features)) }
                        PopupSection("Front") {}
                        ToggleRow("Coin pocket", null, ft.coinPocket, "feature-coin") { v -> set { it.copy(coinPocket = v) } }
                        ToggleRow("Rivets", null, ft.rivets, "feature-rivets") { v -> set { it.copy(rivets = v) } }
                        ToggleRow("Belt loops", null, ft.beltLoops, "feature-loops") { v -> set { it.copy(beltLoops = v) } }
                        PopupSection("Back") {}
                        ToggleRow("Yoke", null, ft.yoke, "feature-yoke") { v -> set { it.copy(yoke = v) } }
                        ToggleRow("Back pockets", null, ft.backPockets, "feature-back-pockets") { v -> set { it.copy(backPockets = v) } }
                        PopupSection("Workwear") {}
                        ToggleRow("Hammer loop", null, ft.hammerLoop, "feature-hammer") { v -> set { it.copy(hammerLoop = v) } }
                        ToggleRow("Rule pocket", null, ft.rulePocket, "feature-rule") { v -> set { it.copy(rulePocket = v) } }
                        ToggleRow("Double knee", null, ft.doubleKnee, "feature-knee") { v -> set { it.copy(doubleKnee = v) } }
                    }
                    ToolPopup(Icons.Filled.Brush, "Draw", "garment-draw", selected = tool == GTool.DRAW, accent = Color(ink), onSelect = { tool = GTool.DRAW }) { _ ->
                        PopupSection("Colour") { ColourDots(INK_COLORS, ink, "garment-ink") { ink = it } }
                        PopupSection("Size") { SizeDots(GARMENT_PEN_SIZES, penWidth, Color(ink), "garment-size") { penWidth = it } }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        ToggleRow("Straighten", "Clean lines; ends snap onto the garment", straighten, "garment-straighten") { straighten = it }
                        ToggleRow("Stitch line", "Dashed, like topstitching", stitch, "garment-stitch") { stitch = it }
                        ToggleRow("Mirror", "Draw on both legs at once", mirrorLines, "garment-mirror-lines") { mirrorLines = it }
                    }
                    ToolPopup(
                        Icons.Filled.FormatColorFill, "Fabric fill", "garment-fill", selected = tool == GTool.FILL,
                        accent = Color(FABRICS[fabric].base), onSelect = { tool = GTool.FILL },
                    ) { close ->
                        PopupSection("Fabric · then tap a panel") { FabricDots(fabric) { fabric = it; close() } }
                    }
                    ToolPopup(Icons.Filled.AutoFixNormal, "Eraser", "garment-erase", selected = tool == GTool.ERASE, onSelect = { tool = GTool.ERASE }) { _ ->
                        Text(
                            "Rubs out your own lines, fills and seam points. The garment's lines are locked.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                ToolGroup(cs.tertiaryContainer, cs.onTertiaryContainer) {
                    ToolPopup(Icons.Filled.Straighten, "Measurements", "garment-measure") { _ ->
                        PopupSection("Units") {
                            ChoiceChips(Units.entries.map { it.label }, g.units.ordinal, "garment-units") { i -> vm.changeGarment { it.copy(units = Units.entries[i]) } }
                        }
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Garments.measures(g).forEach { m ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(m.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(Garments.format(m.inches, g.units), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Text("Flat widths, laid out like a photo of the garment.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                ToolGroup(cs.secondaryContainer, cs.onSecondaryContainer) {
                    ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", "garment-undo", enabled = draft.canUndo) { vm.undo() }
                    ToolButton(Icons.AutoMirrored.Filled.Redo, "Redo", "garment-redo", enabled = draft.canRedo) { vm.redo() }
                }
            }
        }
    }
    if (confirmDelete) ConfirmDeleteDialog("this design", onConfirm = vm::deleteOpenDesign, onDismiss = { confirmDelete = false })
}

/** Turns a finger stroke (inches) into one of your lines: straightened, with its ends snapped onto the garment. */
private fun makeLine(raw: List<Pt>, g: Garment, side: GarmentSide, straighten: Boolean, color: Long, width: Float, stitch: Boolean): UserLine? {
    if (raw.size < 2 || Geometry.pathLength(raw) < 0.3f) return null
    var closed = false
    val pts: List<Pt> = if (straighten) {
        val shape = Geometry.recognize(raw, emptyList(), DrawOptions(snapToGrid = false, straighten = true)) ?: return null
        closed = shape.closed
        Geometry.outline(shape)
    } else {
        Geometry.rdp(raw, 0.04f)
    }
    val snapped = if (closed) pts else Garments.snapEnds(pts, g, side)
    return UserLine(snapped.flatMap { listOf(it.x, it.y) }, color, width, stitch, closed)
}

/** The kinds of preset garment the New menu offers. */
val GARMENT_PRESETS = GarmentKind.entries

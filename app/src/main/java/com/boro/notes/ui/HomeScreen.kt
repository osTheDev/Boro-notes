package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boro.notes.ui.theme.DarkMode
import com.boro.notes.ui.theme.HomePattern
import com.boro.notes.ui.theme.LookSettings
import com.boro.notes.ui.theme.ThemePreset
import com.boro.notes.ui.theme.TileCorners
import com.boro.notes.ui.theme.TileStitch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Numbers shown on the home tiles. */
data class HomeStats(
    val notes: Int = 0,
    val designs: Int = 0,
    val punchCards: Int = 0,
    val punchedToday: Int = 0,
    val openTodos: Int = 0,
    val journals: Int = 0,
    val tarotOnMat: Int = 0,
)

/** A shortcut inside a hub tile. [section] null means it's coming in a later update. */
private data class TileChip(val label: String, val tag: String, val section: Section?)

/**
 * A home tile: one per hub. [key] is also where its colour, texture and stitch are saved, so the
 * keys of the old Notes, Designs, Tasks and Tarot tiles carry their looks over.
 */
private data class HomeTile(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val defaultColor: Int,
    val section: Section,
    val chips: List<TileChip> = emptyList(),
)

private val TILES = listOf(
    HomeTile(
        "NOTES", "Notes", Icons.Filled.EditNote, 0, Section.NOTES,
        chips = listOf(TileChip("Notes", "tile-notes", Section.NOTES), TileChip("Journal", "tile-journal", Section.JOURNAL)),
    ),
    HomeTile(
        "DESIGNS", "Designs", Icons.Filled.Checkroom, 1, Section.DESIGNS,
        chips = listOf(TileChip("Sashiko soon", "tile-sashiko", null)),
    ),
    HomeTile("TASKS", "Tasks", Icons.Filled.TaskAlt, 2, Section.TASKS),
    HomeTile("TAROT", "Cards", Icons.Filled.Style, 4, Section.TAROT),
    HomeTile("TV", "Fish Network", Icons.Filled.Tv, 3, Section.TV),
)

const val TAG_HOME = "homeScreen"
const val TAG_HOME_CUSTOMIZE = "homeCustomize"
const val TAG_HOME_TRASH = "homeTrash"
const val TAG_HOME_TODAY = "homeToday"

/** The landing page: a Today strip and a tile for each hub over a faint sashiko pattern. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    stats: HomeStats,
    look: LookSettings,
    onLookChange: (LookSettings) -> Unit,
    onOpen: (Section) -> Unit,
    onTrash: () -> Unit = {},
) {
    var customizing by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().background(cs.background).testTag(TAG_HOME)) {
        val columns = 2
        val today = todayItems(stats)
        // Tiles share out the screen's height (within reason) instead of leaving a gap below.
        val rows = (TILES.size + columns - 1) / columns
        val header = if (today.isEmpty()) 170.dp else 224.dp
        val tileHeight = ((maxHeight - header) / rows - 14.dp).coerceIn(160.dp, 380.dp)
        val pattern = cs.primary.copy(alpha = 0.07f)
        Canvas(Modifier.fillMaxSize()) { drawHomePattern(look.pattern, pattern, 36.dp.toPx()) }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(greeting(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = cs.onBackground)
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                // The two header tools sit together on one small solid pill, clear of the pattern.
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(cs.surfaceContainerHigh),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onTrash, modifier = Modifier.testTag(TAG_HOME_TRASH)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Trash", tint = cs.onSurfaceVariant)
                    }
                    IconButton(onClick = { customizing = true }, modifier = Modifier.testTag(TAG_HOME_CUSTOMIZE)) {
                        Icon(Icons.Filled.Palette, contentDescription = "Customise look", tint = cs.primary)
                    }
                }
            }
            if (today.isNotEmpty()) TodayStrip(today, onOpen)
            Spacer(Modifier.height(4.dp))
            TILES.chunked(columns).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEachIndexed { c, tile ->
                        Tile(
                            tile,
                            subtitle = subtitleFor(tile, stats),
                            look = look,
                            onClick = { onOpen(tile.section) },
                            onChip = onOpen,
                            height = tileHeight,
                            // Tiles rise in one after another; a short last row stretches to fill it.
                            modifier = Modifier.weight(1f).popIn(r * columns + c),
                        )
                    }
                }
            }
        }
    }
    if (customizing) {
        // Opens fully: the sheet is long, and a half-open sheet leaves the tile tools off screen.
        ModalBottomSheet(onDismissRequest = { customizing = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            CustomizeSheet(look, onLookChange)
        }
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Hello, night owl"
}

/** One pill on the Today strip. */
private data class TodayItem(val text: String, val icon: ImageVector, val section: Section, val tag: String)

private fun todayItems(s: HomeStats): List<TodayItem> = buildList {
    if (s.punchCards > 0) add(TodayItem("${s.punchedToday}/${s.punchCards} punched", Icons.Filled.TaskAlt, Section.TASKS, "today-punch"))
    if (s.openTodos > 0) add(TodayItem(if (s.openTodos == 1) "1 to-do" else "${s.openTodos} to-dos", Icons.Filled.Checklist, Section.TASKS, "today-todos"))
    if (s.tarotOnMat > 0) add(TodayItem(if (s.tarotOnMat == 1) "1 card on the mat" else "${s.tarotOnMat} cards on the mat", Icons.Filled.Style, Section.TAROT, "today-mat"))
}

/** Today at a glance: small solid pills that jump to where each thing lives. */
@Composable
private fun TodayStrip(items: List<TodayItem>, onOpen: (Section) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.horizontalScroll(rememberScrollState()).testTag(TAG_HOME_TODAY),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, item ->
            Row(
                Modifier
                    .popIn(i)
                    .clip(RoundedCornerShape(50))
                    .background(cs.surfaceContainerHigh)
                    .clickable { onOpen(item.section) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(item.tag),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icon, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(item.text, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
            }
        }
    }
}

private fun subtitleFor(tile: HomeTile, s: HomeStats): String = when (tile.key) {
    "NOTES" -> buildList {
        add(if (s.notes == 1) "1 note" else "${s.notes} notes")
        if (s.journals > 0) add(if (s.journals == 1) "1 book" else "${s.journals} books")
    }.joinToString(" · ")
    "DESIGNS" -> if (s.designs == 1) "1 design" else "${s.designs} designs"
    "TASKS" -> buildList {
        if (s.punchCards > 0) add("${s.punchedToday}/${s.punchCards} punched today")
        add(if (s.openTodos == 1) "1 to-do" else "${s.openTodos} to-dos")
    }.joinToString(" · ")
    "TAROT" -> if (s.tarotOnMat == 0) "78 cards · the mat" else "${s.tarotOnMat} on the mat"
    "TV" -> "Remote · slideshow · paint"
    else -> "Coming soon"
}

private fun tileColor(look: LookSettings, tile: HomeTile) =
    PUNCH_COLORS[(look.tileColors[tile.key] ?: tile.defaultColor).mod(PUNCH_COLORS.size)]

/**
 * A tile's patch: its dye, an optional sashiko texture and its stitched edge, inside its corner
 * shape. Drawn the same on Home and in the customise sheet's previews ([scale] shrinks it).
 */
private fun Modifier.tilePatch(look: LookSettings, tile: HomeTile, scale: Float = 1f): Modifier {
    val radius = (look.tileCorners.radius * scale).dp
    val texture = look.tileTextures[tile.key] ?: HomePattern.NONE
    val stitch = look.tileStitches[tile.key] ?: TileStitch.RUNNING
    return clip(RoundedCornerShape(radius))
        .background(tileColor(look, tile))
        .drawBehind {
            if (texture != HomePattern.NONE) drawHomePattern(texture, Color.White.copy(alpha = 0.13f), 30.dp.toPx() * scale)
        }
        .stitchedBorder(stitch, Color.White.copy(alpha = 0.6f), inset = 7.dp * scale, radius = (radius - 6.dp * scale).coerceAtLeast(0.dp), scale)
}

/** A coloured tile with a stitched border, like a sashiko patch, with shortcut chips for its tabs. */
@Composable
private fun Tile(
    tile: HomeTile,
    subtitle: String,
    look: LookSettings,
    onClick: () -> Unit,
    onChip: (Section) -> Unit,
    height: Dp,
    modifier: Modifier,
) {
    val big = height >= 200.dp
    val source = remember { MutableInteractionSource() }
    val color = tileColor(look, tile)
    Box(
        modifier
            .height(height)
            .bounce(source)
            .tilePatch(look, tile)
            .clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick)
            .padding(18.dp)
            .testTag("hub-${tile.key.lowercase()}"),
    ) {
        Icon(tile.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (big) 44.dp else 34.dp).align(Alignment.TopStart))
        Column(Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(tile.label, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(subtitle, style = if (big) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 2)
            }
            if (tile.chips.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tile.chips.forEach { chip ->
                        val soon = chip.section == null
                        Text(
                            chip.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (soon) Color.White else color,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (soon) Modifier.border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(50)).alpha(0.75f)
                                    else Modifier.background(Color.White.copy(alpha = 0.92f))
                                )
                                .clickable(enabled = !soon) { chip.section?.let(onChip) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag(chip.tag),
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.stitchedBorder(stitch: TileStitch, color: Color, inset: Dp, radius: Dp, scale: Float = 1f) = drawBehind {
    if (stitch == TileStitch.NONE) return@drawBehind
    val width = 1.6.dp.toPx() * scale.coerceAtLeast(0.6f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx() * scale, 6.dp.toPx() * scale))
    fun ring(i: Float, r: Float) = drawRoundRect(
        color = color,
        topLeft = Offset(i, i),
        size = Size(size.width - 2 * i, size.height - 2 * i),
        cornerRadius = CornerRadius(r.coerceAtLeast(0f)),
        style = Stroke(width = width, pathEffect = if (stitch == TileStitch.SOLID) null else dash),
    )
    val i = inset.toPx()
    val r = radius.toPx()
    ring(i, r)
    if (stitch == TileStitch.DOUBLE) {
        val gap = 5.dp.toPx() * scale
        ring(i + gap, r - gap)
    }
}

/** Draws a repeating sashiko pattern over the whole area, one motif per [cell]. */
fun DrawScope.drawHomePattern(pattern: HomePattern, color: Color, cell: Float) {
    val w = 1.4f * density
    when (pattern) {
        HomePattern.NONE -> Unit
        HomePattern.JUJI -> {
            // Jujizashi: small crosses on a grid.
            val arm = cell * 0.2f
            var y = cell / 2
            while (y < size.height + cell) {
                var x = cell / 2
                while (x < size.width + cell) {
                    drawLine(color, Offset(x - arm, y), Offset(x + arm, y), w)
                    drawLine(color, Offset(x, y - arm), Offset(x, y + arm), w)
                    x += cell
                }
                y += cell
            }
        }
        HomePattern.SEIGAIHA -> {
            // Seigaiha: rings of waves, each row overlapping the one above. Drawn on a layer of its
            // own, every ring first clears what's behind it, so the waves above stop at its edge
            // instead of their lines running through.
            val r = cell * 0.75f
            drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint()) }
            var row = 0
            var y = -r
            while (y < size.height + r * 2) {
                var x = if (row % 2 == 0) 0f else r
                while (x < size.width + r * 2) {
                    val c = Offset(x, y)
                    drawCircle(Color.Black, r, c, blendMode = BlendMode.Clear)
                    for (k in 1..3) drawCircle(color, r * k / 3f, c, style = Stroke(w))
                    x += r * 2
                }
                y += r / 2
                row++
            }
            drawIntoCanvas { it.restore() }
        }
        HomePattern.STITCH -> {
            // Rows of running stitch, alternating offset.
            val dash = PathEffect.dashPathEffect(floatArrayOf(cell * 0.3f, cell * 0.2f), 0f)
            val dash2 = PathEffect.dashPathEffect(floatArrayOf(cell * 0.3f, cell * 0.2f), cell * 0.25f)
            var y = cell / 2
            var row = 0
            while (y < size.height) {
                drawLine(color, Offset(0f, y), Offset(size.width, y), w, pathEffect = if (row % 2 == 0) dash else dash2)
                y += cell / 2
                row++
            }
        }
        HomePattern.DOTS -> {
            var y = cell / 2
            while (y < size.height + cell) {
                var x = cell / 2
                while (x < size.width + cell) {
                    drawCircle(color, 2.2f * density, Offset(x, y))
                    x += cell / 1.5f
                }
                y += cell / 1.5f
            }
        }
    }
}

@Composable
private fun CustomizeSheet(look: LookSettings, onChange: (LookSettings) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Make it yours", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        SheetLabel("Theme")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemePreset.entries.forEachIndexed { i, t ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.popIn(i)) {
                    val selected = look.theme == t
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (t.primary == null) Brush.sweepGradient(listOf(Color(0xFFE57373), Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFBA68C8), Color(0xFFE57373)))
                                else Brush.linearGradient(listOf(t.primary, t.primary, t.tertiary!!))
                            )
                            .border(if (selected) 3.dp else 1.dp, if (selected) cs.onSurface else cs.outlineVariant, CircleShape)
                            .clickable { onChange(look.copy(theme = t)) }
                            .testTag("theme-${t.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Icon(Icons.Filled.Check, null, tint = Color.White) }
                    Text(t.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        SheetLabel("Light or dark")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DarkMode.entries.forEach { m ->
                val icon = when (m) {
                    DarkMode.AUTO -> Icons.Filled.BrightnessAuto
                    DarkMode.LIGHT -> Icons.Filled.LightMode
                    DarkMode.DARK -> Icons.Filled.DarkMode
                }
                FilterChip(
                    selected = look.mode == m,
                    onClick = { onChange(look.copy(mode = m)) },
                    label = { Text(m.label) },
                    leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("mode-${m.name.lowercase()}"),
                )
            }
        }

        SheetLabel("Home pattern")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomePattern.entries.forEach { p ->
                val selected = look.pattern == p
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val ink = cs.primary.copy(alpha = 0.5f)
                    Canvas(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surfaceContainerHigh)
                            .border(if (selected) 3.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable { onChange(look.copy(pattern = p)) }
                            .testTag("pattern-${p.name.lowercase()}")
                    ) { drawHomePattern(p, ink, 18.dp.toPx()) }
                    Text(p.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        SheetLabel("Designs desk")
        Column { DeskSettings(look, onChange) }

        HorizontalDivider()
        TilesSection(look, onChange)
    }
}

/**
 * Tile customisation: tap a tile preview to pick it, then set its dye, texture and edge stitch.
 * Corners apply to every tile.
 */
@Composable
private fun TilesSection(look: LookSettings, onChange: (LookSettings) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var picked by remember { mutableStateOf(TILES.first().key) }
    val tile = TILES.first { it.key == picked }
    val texture = look.tileTextures[tile.key] ?: HomePattern.NONE
    val stitch = look.tileStitches[tile.key] ?: TileStitch.RUNNING

    SheetLabel("Tiles")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TILES.forEach { t ->
            val on = t.key == picked
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(64.dp)
                        .border(if (on) 3.dp else 0.dp, if (on) cs.onSurface else Color.Transparent, RoundedCornerShape((look.tileCorners.radius * 0.5f + 3).dp))
                        .padding(4.dp)
                        .tilePatch(look, t, scale = 0.5f)
                        .clickable { picked = t.key }
                        .testTag("tilepick-${t.key.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                Text(t.label, style = MaterialTheme.typography.labelSmall, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }

    SheetLabel("${tile.label} colour")
    SwatchPicker(
        selected = look.tileColors[tile.key] ?: tile.defaultColor,
        onPick = { onChange(look.copy(tileColors = look.tileColors + (tile.key to it))) },
        tagPrefix = "tilecolor-${tile.key.lowercase()}",
        swatch = 30.dp,
    )

    SheetLabel("${tile.label} texture")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HomePattern.entries.forEach { p ->
            val on = texture == p
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileColor(look, tile))
                        .border(if (on) 3.dp else 0.dp, if (on) cs.onSurface else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { onChange(look.copy(tileTextures = look.tileTextures + (tile.key to p))) }
                        .testTag("tiletex-${p.name.lowercase()}")
                ) { drawHomePattern(p, Color.White.copy(alpha = 0.45f), 16.dp.toPx()) }
                Text(p.label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    SheetLabel("${tile.label} edge stitch")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TileStitch.entries.forEach { st ->
            val on = stitch == st
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileColor(look, tile))
                        .stitchedBorder(st, Color.White.copy(alpha = 0.8f), inset = 6.dp, radius = 6.dp, scale = 0.7f)
                        .border(if (on) 3.dp else 0.dp, if (on) cs.onSurface else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { onChange(look.copy(tileStitches = look.tileStitches + (tile.key to st))) }
                        .testTag("tilestitch-${st.name.lowercase()}"),
                )
                Text(st.label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    TextButton(
        onClick = {
            onChange(
                look.copy(
                    tileTextures = TILES.associate { it.key to texture },
                    tileStitches = TILES.associate { it.key to stitch },
                )
            )
        },
        modifier = Modifier.testTag("tile-style-all"),
    ) {
        Icon(Icons.Filled.CopyAll, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Use this texture and stitch on every tile")
    }

    SheetLabel("Corners (all tiles)")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TileCorners.entries.forEach { c ->
            FilterChip(
                selected = look.tileCorners == c,
                onClick = { onChange(look.copy(tileCorners = c)) },
                label = { Text(c.label) },
                leadingIcon = {
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape((c.radius / 3f).dp))
                            .background(tileColor(look, tile))
                    )
                },
                modifier = Modifier.testTag("tilecorners-${c.name.lowercase()}"),
            )
        }
    }

    TextButton(
        onClick = { onChange(look.copy(tileColors = emptyMap(), tileTextures = emptyMap(), tileStitches = emptyMap(), tileCorners = TileCorners.ROUND)) },
        modifier = Modifier.testTag("tile-reset"),
    ) {
        Icon(Icons.Filled.RestartAlt, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Reset tiles")
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

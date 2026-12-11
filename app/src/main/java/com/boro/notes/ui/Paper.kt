package com.boro.notes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boro.notes.ui.theme.DeskGrid
import com.boro.notes.ui.theme.LookSettings
import kotlin.math.floor
import kotlin.random.Random

/**
 * Paper tints for the Designs desk, saved as an index (only append). A null tint follows the
 * theme's colour. Each tint makes a pale paper in light mode and a dark paper in dark mode.
 */
val DESK_PAPERS: List<Pair<String, Long?>> = listOf(
    "Theme" to null,
    "Newsprint" to 0xFF8E8C86,
    "Cream" to 0xFFC8A96A,
    "Kraft" to 0xFFA87A48,
    "Sage" to 0xFF6F8A6A,
    "Indigo" to 0xFF2E4A7D,
    "Rust" to 0xFFA6492A,
    "Plum" to 0xFF6F3A66,
)

/** The look settings the Designs hub is drawn with (provided by [DesignsScreen]). */
val LocalLook = staticCompositionLocalOf { LookSettings() }

/** Colours for the paper desk and the paper cards that sit on it. */
@Immutable
data class Desk(
    val paper: Color,
    val card: Color,
    val onCard: Color,
    val onCardMuted: Color,
    val grid: Color,
    val gridKind: DeskGrid,
    val grain: Boolean,
    val dark: Boolean,
)

/** Desk colours for a [tint] (the dye the paper was soaked in). */
fun deskFor(tint: Color, dark: Boolean, grid: DeskGrid = DeskGrid.DOTS, grain: Boolean = true): Desk =
    if (!dark) {
        Desk(
            paper = lerp(Color(0xFFF1EDE4), tint, 0.10f),
            card = lerp(Color(0xFFFCFAF5), tint, 0.025f),
            onCard = Color(0xFF2B2A27),
            onCardMuted = Color(0xFF6E6A62),
            grid = lerp(Color(0xFF3C3A35), tint, 0.35f).copy(alpha = 0.24f),
            gridKind = grid, grain = grain, dark = false,
        )
    } else {
        Desk(
            paper = lerp(Color(0xFF161618), tint, 0.13f),
            card = lerp(Color(0xFF242427), tint, 0.10f),
            onCard = Color(0xFFEDE9E1),
            onCardMuted = Color(0xFFADA89F),
            grid = lerp(Color.White, tint, 0.3f).copy(alpha = 0.15f),
            gridKind = grid, grain = grain, dark = true,
        )
    }

/** The desk for the current look and theme. */
@Composable
fun rememberDesk(): Desk {
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.4f
    val tint = DESK_PAPERS.getOrNull(look.deskPaper)?.second?.let { Color(it) } ?: cs.primary
    return remember(tint, dark, look.deskGrid, look.deskGrain) { deskFor(tint, dark, look.deskGrid, look.deskGrain) }
}

/** A grid colour that shows on [paper], light or dark. */
fun gridInkOn(paper: Color): Color =
    if (paper.luminance() > 0.35f) Color(0xFF2E2C28).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.14f)

// ---- Paper grain: one small tile of fibres and specks, repeated. ----

private const val GRAIN_TILE = 192

/** Dark and light specks plus a few fibres, so one tile reads as paper on pale and dark sheets alike. */
private val grainTile: ImageBitmap by lazy {
    val bmp = ImageBitmap(GRAIN_TILE, GRAIN_TILE)
    runCatching {
        val canvas = androidx.compose.ui.graphics.Canvas(bmp)
        val paint = Paint()
        val rnd = Random(11)
        val s = GRAIN_TILE.toFloat()
        // Draw each mark nine times (wrapped) so the tile repeats without seams.
        fun wrapped(draw: (Float, Float) -> Unit) {
            for (dx in listOf(-s, 0f, s)) for (dy in listOf(-s, 0f, s)) draw(dx, dy)
        }
        repeat(1700) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val r = 0.35f + rnd.nextFloat() * rnd.nextFloat() * 1.1f
            paint.color = (if (rnd.nextFloat() < 0.55f) Color.Black else Color.White).copy(alpha = 0.03f + rnd.nextFloat() * 0.07f)
            wrapped { dx, dy -> canvas.drawCircle(Offset(x + dx, y + dy), r, paint) }
        }
        paint.style = PaintingStyle.Stroke
        paint.strokeCap = StrokeCap.Round
        repeat(70) {
            val x = rnd.nextFloat() * s
            val y = rnd.nextFloat() * s
            val len = 4f + rnd.nextFloat() * 12f
            val a = rnd.nextFloat() * Math.PI.toFloat() * 2f
            val bend = (rnd.nextFloat() - 0.5f) * len * 0.6f
            paint.strokeWidth = 0.5f + rnd.nextFloat() * 0.5f
            paint.color = (if (rnd.nextBoolean()) Color.Black else Color.White).copy(alpha = 0.05f + rnd.nextFloat() * 0.05f)
            val ex = kotlin.math.cos(a) * len
            val ey = kotlin.math.sin(a) * len
            wrapped { dx, dy ->
                val p = Path().apply {
                    moveTo(x + dx, y + dy)
                    quadraticTo(x + dx + ex / 2 - ey / len * bend, y + dy + ey / 2 + ex / len * bend, x + dx + ex, y + dy + ey)
                }
                canvas.drawPath(p, paint)
            }
        }
    }
    bmp
}

private val grainBrush: ShaderBrush by lazy { ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated)) }

/** Paper fibres over the whole draw area. */
fun DrawScope.drawGrain(alpha: Float = 1f) {
    runCatching { drawRect(grainBrush, alpha = alpha) }
}

/**
 * The grid printed on the desk. [cellPx] is one square; [origin] is where a grid line crosses, so
 * a zoomed or panned board carries its grid with it. Squares that get too small merge (dots
 * double up, graph squares jump to the bold every-fifth lines) so it never turns to mush.
 */
fun DrawScope.drawDeskGrid(kind: DeskGrid, color: Color, cellPx: Float, origin: Offset = Offset.Zero) {
    if (kind == DeskGrid.NONE || cellPx <= 0f || color.alpha == 0f) return
    var cell = cellPx
    val min = 10.dp.toPx()
    while (cell < min) cell *= if (kind == DeskGrid.GRAPH) 5f else 2f
    val x0 = origin.x - floor(origin.x / cell) * cell
    val y0 = origin.y - floor(origin.y / cell) * cell
    when (kind) {
        DeskGrid.DOTS -> {
            val pts = ArrayList<Offset>()
            var y = y0
            while (y < size.height) {
                var x = x0
                while (x < size.width) { pts += Offset(x, y); x += cell }
                y += cell
            }
            drawPoints(pts, PointMode.Points, color, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
        }
        DeskGrid.GRAPH -> {
            val minor = Path()
            val major = Path()
            fun isMajor(v: Float, o: Float) = Math.floorMod(Math.round((v - o) / cell), 5) == 0
            var x = x0
            while (x < size.width) {
                (if (isMajor(x, origin.x)) major else minor).apply { moveTo(x, 0f); lineTo(x, size.height) }
                x += cell
            }
            var y = y0
            while (y < size.height) {
                (if (isMajor(y, origin.y)) major else minor).apply { moveTo(0f, y); lineTo(size.width, y) }
                y += cell
            }
            drawPath(minor, color.copy(alpha = color.alpha * 0.7f), style = Stroke(0.7.dp.toPx()))
            drawPath(major, color, style = Stroke(1.1.dp.toPx()))
        }
        DeskGrid.NONE -> Unit
    }
}

/** Standard square size on the desk. */
val DESK_CELL = 22.dp

/** The desk behind a screen: tinted paper, grain and the grid. */
fun Modifier.deskPaper(desk: Desk): Modifier = drawBehind {
    drawRect(desk.paper)
    if (desk.grain) drawGrain()
    drawDeskGrid(desk.gridKind, desk.grid, DESK_CELL.toPx())
}

/**
 * A paper card: it sits on the desk with a soft shadow, has fibres of its own, and in dark mode a
 * faint edge so it still lifts off a dark desk.
 */
fun Modifier.paperCard(desk: Desk, shape: Shape = RoundedCornerShape(6.dp), lift: Dp = 3.dp, color: Color = desk.card): Modifier =
    this
        .shadow(lift, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = Color.Black.copy(alpha = 0.6f))
        .clip(shape)
        .background(color)
        .then(if (desk.grain) Modifier.drawBehind { drawGrain(0.8f) } else Modifier)
        .then(if (desk.dark) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.08f), shape) else Modifier)

/** A warm, faded print tone for photos ("old print" on a board). */
val OLD_PRINT: ColorFilter by lazy {
    val k = 0.6f // how far toward sepia
    val sepia = floatArrayOf(
        0.393f, 0.769f, 0.189f,
        0.349f, 0.686f, 0.168f,
        0.272f, 0.534f, 0.131f,
    )
    val m = FloatArray(20)
    for (r in 0..2) {
        for (c in 0..2) {
            val id = if (r == c) 1f else 0f
            // Slightly flattened contrast, like ink sinking into paper.
            m[r * 5 + c] = (id * (1 - k) + sepia[r * 3 + c] * k) * 0.9f
        }
        m[r * 5 + 4] = 18f
    }
    m[18] = 1f
    ColorFilter.colorMatrix(ColorMatrix(m))
}

/**
 * Desk settings: paper tint (swatches show the actual paper with its grid), grid and grain. Used in
 * the Designs hub's desk popup and on Home's customise sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeskSettings(look: LookSettings, onChange: (LookSettings) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.background.luminance() < 0.4f
    PopupSection("Paper · tinted, ${if (dark) "dark" else "light"} to match the theme") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DESK_PAPERS.forEachIndexed { i, (name, tint) ->
                val desk = deskFor(tint?.let { Color(it) } ?: cs.primary, dark, look.deskGrid, look.deskGrain)
                val on = look.deskPaper == i
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(if (on) 3.dp else 1.dp, if (on) cs.primary else cs.outlineVariant, RoundedCornerShape(10.dp))
                            .clickable { onChange(look.copy(deskPaper = i)) }
                            .testTag("desk-paper-$i"),
                    ) {
                        drawRect(desk.paper)
                        if (desk.grain) drawGrain()
                        drawDeskGrid(look.deskGrid, desk.grid, 9.dp.toPx(), Offset(4.dp.toPx(), 4.dp.toPx()))
                    }
                    Text(name, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    PopupSection("Grid") {
        ChoiceChips(DeskGrid.entries.map { it.label }, look.deskGrid.ordinal, "desk-grid") { i ->
            onChange(look.copy(deskGrid = DeskGrid.entries[i]))
        }
    }
    ToggleRow("Paper grain", "Fibres and specks on the desk and cards", look.deskGrain, "desk-grain") { onChange(look.copy(deskGrain = it)) }
}

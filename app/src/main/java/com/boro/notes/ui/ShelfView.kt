package com.boro.notes.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How a Designs-hub page lays out its cards: three tile sizes and two list sizes. Each tab keeps its
 * own choice (SharedPreferences `studio`, key `view-<tab>`). Saved by name, so reordering is safe.
 */
enum class ShelfView(val label: String, val icon: ImageVector) {
    LARGE("Big tiles", Icons.Filled.GridView),
    MEDIUM("Tiles", Icons.Filled.ViewModule),
    SMALL("Small tiles", Icons.Filled.Apps),
    LIST("Big list", Icons.Filled.ViewAgenda),
    ROWS("Small list", Icons.Filled.ViewList);

    val isList: Boolean get() = this == LIST || this == ROWS

    /** Tiles fill the width by size; lists are one column on the cover screen and two on the inner. */
    val columns: GridCells
        get() = when (this) {
            LARGE -> GridCells.Adaptive(230.dp)
            MEDIUM -> GridCells.Adaptive(150.dp)
            SMALL -> GridCells.Adaptive(100.dp)
            LIST, ROWS -> GridCells.Adaptive(330.dp)
        }

    val spacing: Dp get() = when (this) { SMALL, ROWS -> 6.dp; else -> 10.dp }

    /** The thumbnail's side in a list row. */
    val thumb: Dp get() = if (this == LIST) 112.dp else 52.dp
}

/** Grid padding shared by every page (room at the bottom for the + button). */
internal val SHELF_PADDING = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp)

/** Remembered views, one per tab. */
class ShelfViews internal constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("studio", Context.MODE_PRIVATE)
    private val cache = mutableStateMapOf<String, ShelfView>()

    operator fun get(tab: String): ShelfView = cache.getOrPut(tab) {
        prefs.getString("view-$tab", null)?.let { n -> ShelfView.entries.firstOrNull { it.name == n } } ?: ShelfView.MEDIUM
    }

    operator fun set(tab: String, view: ShelfView) {
        cache[tab] = view
        prefs.edit().putString("view-$tab", view.name).apply()
    }
}

@Composable
fun rememberShelfViews(): ShelfViews {
    val context = LocalContext.current.applicationContext
    return remember(context) { ShelfViews(context) }
}

/** The view picker's popup body: one row per view, the current one ticked. */
@Composable
internal fun ColumnScope.ShelfViewChoices(current: ShelfView, onPick: (ShelfView) -> Unit) {
    val cs = MaterialTheme.colorScheme
    PopupSection("View") {}
    ShelfView.entries.forEach { v ->
        val on = v == current
        Row(
            Modifier.fillMaxWidth().clickable { onPick(v) }.padding(horizontal = 16.dp, vertical = 10.dp).testTag("view-${v.name}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(v.icon, null, tint = if (on) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(v.label, style = MaterialTheme.typography.bodyMedium, color = if (on) cs.primary else cs.onSurface, modifier = Modifier.weight(1f))
            if (on) Text("✓", color = cs.primary)
        }
    }
}

/**
 * One entry in a list view: thumbnail on the left, title and details beside it, on a paper card.
 * Small list rows keep only the first detail line.
 */
@Composable
internal fun ShelfRow(
    view: ShelfView,
    title: String,
    tag: String,
    onOpen: () -> Unit,
    thumb: @Composable (Modifier) -> Unit,
    details: @Composable ColumnScope.(small: Boolean) -> Unit = {},
) {
    val desk = rememberDesk()
    val small = view == ShelfView.ROWS
    Row(
        Modifier.fillMaxWidth().paperCard(desk).clickable(onClick = onOpen).padding(if (small) 6.dp else 8.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(view.thumb).clip(RoundedCornerShape(4.dp))) { thumb(Modifier.size(view.thumb)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = if (small) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            details(small)
        }
    }
}

/** "Edited 3 Dec" for list rows. */
internal fun editedLabel(millis: Long): String = "Edited ${photoDate(millis)}"

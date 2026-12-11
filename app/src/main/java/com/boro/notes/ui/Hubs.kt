package com.boro.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** One tab in a hub's tab strip. */
data class HubTab(val label: String, val icon: ImageVector, val tag: String)

/**
 * Icon tabs across the top of a hub, each with its own colour when picked. Shared by every hub
 * that holds more than one screen (Notes: Notes + Journal; Designs: its four tabs), so they all
 * look and work the same.
 */
@Composable
fun HubTabs(
    tabs: List<HubTab>,
    selected: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** A tool at the end of the strip (e.g. the Designs desk paper). */
    trailing: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val tints: List<Pair<Color, Color>> = listOf(
        cs.primaryContainer to cs.onPrimaryContainer,
        cs.tertiaryContainer to cs.onTertiaryContainer,
        cs.secondaryContainer to cs.onSecondaryContainer,
        cs.primary to cs.onPrimary,
    )
    BoxWithConstraints(modifier.fillMaxWidth().statusBarsPadding()) {
        // On a narrow screen with a tool at the end, only the picked tab spells out its name.
        val compact = trailing != null && maxWidth < 480.dp
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                val (bg, fg) = tints[i % tints.size]
                val label = !compact || on
                Row(
                    Modifier
                        .weight(if (compact && on) 2.2f else 1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) bg else cs.surfaceContainer)
                        .clickable { onPick(i) }
                        .testTag(t.tag),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon, if (label) null else t.label, tint = if (on) fg else cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    if (label) {
                        Spacer(Modifier.width(4.dp))
                        Text(t.label, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = if (on) fg else cs.onSurfaceVariant)
                    }
                }
            }
            if (trailing != null) trailing()
        }
    }
}

private val NOTES_HUB = listOf(Section.NOTES, Section.JOURNAL)
const val TAG_HUB_TAB_NOTES = "hubtab-notes"
const val TAG_HUB_TAB_JOURNAL = "hubtab-journal"

/**
 * The Notes hub: notes and journals under one tab strip. The strip steps aside while a note or a
 * book is open, so they keep the whole screen.
 */
@Composable
fun NotesHub(section: Section, onTab: (Section) -> Unit, showTabs: Boolean, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (showTabs) {
            HubTabs(
                tabs = listOf(
                    HubTab("Notes", Section.NOTES.icon, TAG_HUB_TAB_NOTES),
                    HubTab("Journal", Section.JOURNAL.icon, TAG_HUB_TAB_JOURNAL),
                ),
                selected = NOTES_HUB.indexOf(section),
                onPick = { onTab(NOTES_HUB[it]) },
            )
        }
        // The strip already sits below the status bar, so the screen under it doesn't pad again.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (showTabs) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
        ) { content() }
    }
}

package com.boro.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The shared dye palette for punch cards, journal covers and home tiles, saved as an index.
 * Only ever append: the first eight are the original dyes and saved indices point at them.
 */
val PUNCH_COLORS = listOf(
    // Dyes: indigo, rust, sage, ochre, plum, teal, brick, slate.
    Color(0xFF2E4A7D), Color(0xFFB5562B), Color(0xFF5E8259), Color(0xFFC08A1E),
    Color(0xFF7A3E6E), Color(0xFF2D7C7A), Color(0xFF9C3D35), Color(0xFF4F5B66),
    // Deep dyes: aizome, sumi, kuro, bengara, olive, forest, oxblood, hickory, deep teal, aubergine.
    Color(0xFF1C2B47), Color(0xFF34373B), Color(0xFF222326), Color(0xFF6B2C1A),
    Color(0xFF4F5424), Color(0xFF26443A), Color(0xFF5B1E28), Color(0xFF4A3527),
    Color(0xFF1D4447), Color(0xFF3B2340),
)

val PUNCH_COLOR_NAMES = listOf(
    "Indigo", "Rust", "Sage", "Ochre", "Plum", "Teal", "Brick", "Slate",
    "Aizome", "Sumi", "Kuro", "Bengara", "Olive", "Forest", "Oxblood", "Hickory", "Deep teal", "Aubergine",
)

/** Where the deep dyes start in [PUNCH_COLORS]. */
const val DEEP_DYES_FROM = 8

/** Round dye swatches in two labelled groups (dyes, deep dyes) that wrap to fit the width. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwatchPicker(selected: Int, onPick: (Int) -> Unit, tagPrefix: String, swatch: Dp = 30.dp, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val current = selected.mod(PUNCH_COLORS.size)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Dyes" to (0 until DEEP_DYES_FROM), "Deep dyes" to (DEEP_DYES_FROM until PUNCH_COLORS.size)).forEach { (label, range) ->
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                range.forEach { i ->
                    val on = i == current
                    Box(
                        Modifier
                            .size(swatch)
                            .clip(CircleShape)
                            .background(PUNCH_COLORS[i])
                            .border(if (on) 3.dp else 1.dp, if (on) cs.onSurface else cs.outlineVariant, CircleShape)
                            .clickable { onPick(i) }
                            .semantics { contentDescription = PUNCH_COLOR_NAMES[i] }
                            .testTag("$tagPrefix-$i"),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(swatch * 0.5f)) }
                }
            }
        }
    }
}

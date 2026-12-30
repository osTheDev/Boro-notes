package com.boro.notes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boro.notes.data.Design
import com.boro.notes.garment.Garment
import com.boro.notes.garment.GarmentKind
import com.boro.notes.garment.GarmentSide
import com.boro.notes.garment.Garments
import com.boro.notes.garment.Profile
import com.boro.notes.paint.GarmentOutline
import com.boro.notes.paint.OutlinedCanvas

private class Choice(val tag: String, val name: String, val garment: Garment)

/** Picks the garment to paint on: one of your designs (with its patches and pockets) or a plain template, front or back. */
@Composable
internal fun GarmentOutlinePicker(designs: List<Design>, profile: Profile?, onPick: (OutlinedCanvas) -> Unit, onDismiss: () -> Unit) {
    var side by rememberSaveable { mutableStateOf(GarmentSide.FRONT) }
    val yours = remember(designs) {
        designs.mapNotNull { d ->
            val g = if (Garments.isGarment(d.shapes)) Garments.decode(d.shapes) else null
            g?.let { Choice("outline-design-${d.id}", d.name.ifBlank { Garments.name(it.kind, it.fit) }, it) }
        }
    }
    val templates = remember(profile) {
        GarmentKind.entries.flatMap { kind ->
            kind.fits.map { fit -> Choice("outline-${kind.name}-${fit.name}", Garments.name(kind, fit), Garments.create(kind, fit, profile)) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paint on a garment") },
        text = {
            Column {
                ChoiceChips(GarmentSide.entries.map { it.label }, side.ordinal, "outline-side") { side = GarmentSide.entries[it] }
                LazyVerticalGrid(
                    GridCells.Adaptive(88.dp),
                    Modifier.fillMaxWidth().heightIn(max = 460.dp).testTag("outline-picker"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Your designs" to yours, "Templates" to templates).forEach { (title, choices) ->
                        if (choices.isEmpty()) return@forEach
                        item(key = title, span = { GridItemSpan(maxLineSpan) }) {
                            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
                        items(choices, key = { it.tag }) { c ->
                            Column(
                                Modifier.clip(RoundedCornerShape(10.dp))
                                    .clickable { onPick(GarmentOutline.of(c.garment, side, "${c.name}, ${side.label.lowercase()}")) }
                                    .padding(4.dp).testTag(c.tag),
                            ) {
                                GarmentPreview(c.garment, Modifier.fillMaxWidth().aspectRatio(1f), ink = MaterialTheme.colorScheme.onSurface, side = side)
                                Text(
                                    c.name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

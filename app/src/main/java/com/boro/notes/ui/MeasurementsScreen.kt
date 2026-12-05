package com.boro.notes.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boro.notes.garment.Body
import com.boro.notes.garment.BodyField
import com.boro.notes.garment.Profile
import com.boro.notes.garment.Units
import java.text.DateFormat
import java.util.Date

const val TAG_MEASUREMENTS = "measurements"

/**
 * Your measurement profiles: typed once, each with a tip on how to take it yourself, kept as a
 * reference card too. Garments are generated from the first profile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasurementsScreen(vm: DesignsViewModel) {
    val cs = MaterialTheme.colorScheme
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val openId by vm.measurements.collectAsStateWithLifecycle()
    val p = profiles.firstOrNull { it.id == openId } ?: profiles.firstOrNull() ?: return
    var confirmDelete by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize().testTag(TAG_MEASUREMENTS), color = cs.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = vm::closeMeasurements, modifier = Modifier.testTag(TAG_BACK)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Measurements", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { confirmDelete = true }, enabled = profiles.size > 1) { Icon(Icons.Filled.Delete, "Delete profile") }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding(),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEachIndexed { i, pr ->
                        FilterChip(
                            selected = pr.id == p.id, onClick = { vm.openMeasurements(pr.id) },
                            label = { Text(if (i == 0) "${pr.name.ifBlank { "Untitled" }} ★" else pr.name.ifBlank { "Untitled" }) },
                            modifier = Modifier.testTag("profile-${pr.id}"),
                        )
                    }
                    AssistChip(onClick = { vm.addProfile() }, label = { Text("New") }, leadingIcon = { Icon(Icons.Filled.Add, null) }, modifier = Modifier.testTag("profile-add"))
                }
                OutlinedTextField(
                    p.name, { vm.updateProfile(p.copy(name = it)) }, label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("profile-name").liftAboveKeyboard(),
                )
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChoiceChips(Units.entries.map { it.label }, p.units.ordinal, "profile-units") { vm.updateProfile(p.copy(units = Units.entries[it])) }
                    Spacer(Modifier.weight(1f))
                    if (profiles.firstOrNull()?.id != p.id) {
                        TextButton(onClick = { vm.makeDefaultProfile(p.id) }) { Text("Use for new garments") }
                    } else {
                        Text("★ Used for new garments", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        p.measuredAt?.let { "Last measured " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) } ?: "Not measured yet",
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.updateProfile(p.copy(measuredAt = System.currentTimeMillis())) }, modifier = Modifier.testTag("profile-measured")) {
                        Text("Measured today")
                    }
                }
                Body.FIELDS.groupBy { it.group }.forEach { (group, fields) ->
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(group, style = MaterialTheme.typography.titleSmall, color = cs.primary)
                    fields.forEach { f -> MeasureRow(p, f) { v -> vm.updateProfile(p.copy(body = p.body + (f.key to v))) } }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                OutlinedTextField(
                    p.notes, { vm.updateProfile(p.copy(notes = it)) }, label = { Text("Notes") }, minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("profile-notes").liftAboveKeyboard(),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (confirmDelete) ConfirmDeleteDialog("“${p.name}”", toTrash = false, onConfirm = { vm.deleteProfile(p.id) }, onDismiss = { confirmDelete = false })
}

/** One measurement: label, how to take it, and a number box in the profile's units. */
@Composable
private fun MeasureRow(p: Profile, f: BodyField, onSet: (Float) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val stored = p.body[f.key]
    fun shown(inches: Float?) = inches?.let { "%.2f".format(it * p.units.perInch).trimEnd('0').trimEnd('.') } ?: ""
    var text by remember(p.id, p.units, f.key) { mutableStateOf(shown(stored)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(f.label, style = MaterialTheme.typography.bodyLarge)
            Text(f.tip, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                text = t
                t.replace(',', '.').toFloatOrNull()?.takeIf { it > 0f }?.let { onSet(it / p.units.perInch) }
            },
            placeholder = { Text(shown(f.default)) },
            suffix = { Text(p.units.label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(112.dp).testTag("measure-${f.key}").liftAboveKeyboard(),
        )
    }
}

package com.boro.notes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

const val TAG_UPDATE_NEEDED = "updateNeeded"
private const val RELEASES_URL = "https://github.com/osTheDev/Boro-notes/releases"

/**
 * Shown instead of the app when the notes on the phone were saved by a newer build. The data is
 * left exactly as it is, so installing the newest build brings everything back.
 */
@Composable
fun UpdateNeededScreen() {
    val uri = LocalUriHandler.current
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().testTag(TAG_UPDATE_NEEDED)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
            Text("Install the newest build", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "Your notes were saved by a newer version of Boro Notes than this one. They're safe and untouched. " +
                    "Install the newest build to open them again. Don't uninstall or clear storage.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { runCatching { uri.openUri(RELEASES_URL) } }) { Text("Open builds") }
        }
    }
}

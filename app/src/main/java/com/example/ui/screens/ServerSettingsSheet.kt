package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ConnectionMode
import com.example.ui.components.NoteCallout
import com.example.ui.components.SkillgrahPrimaryButton
import com.example.ui.components.SkillgrahSecondaryButton
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.MutedInk

@Composable
fun ServerSettingsDialog(
    currentUrl: String,
    connectionMode: ConnectionMode,
    lastSyncMs: Long,
    onSaveAndConnect: (String) -> Unit,
    onSwitchToDemoPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    var draftUrl by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Flask Backend Connection", style = MaterialTheme.typography.headlineMedium, color = DeepNavy)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "The existing SKILLGRAH Flask server is the single authoritative backend. Room is used strictly for caching and queued drafts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk
                )
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    label = { Text("Flask BASE_URL") },
                    placeholder = { Text("https://api.skillgrah.example") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("server_url_input")
                )
                NoteCallout(
                    text = "HTTPS is enforced for remote servers. http://10.0.2.2:5000 or http://localhost:5000 are allowed only for local development.",
                    accentColor = BrandPurple
                )
                Text(
                    "Current mode: ${connectionMode.name.replace('_', ' ')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DeepNavy
                )
                if (lastSyncMs > 0L) {
                    Text(
                        "Last catalogue sync recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkillgrahSecondaryButton(
                        text = "Demo Preview",
                        onClick = {
                            onSwitchToDemoPreview()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SkillgrahPrimaryButton(
                        text = "Connect & Sync",
                        onClick = {
                            onSaveAndConnect(draftUrl)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).testTag("connect_sync_button")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

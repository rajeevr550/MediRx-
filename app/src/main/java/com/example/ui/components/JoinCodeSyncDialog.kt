package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp

@Composable
fun JoinCodeSyncDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    onPublish: (String) -> Unit,
    onJoinAndSync: (String) -> Unit,
) {
    if (!isOpen) return

    var joinCodeInput by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "☁️ Clinic Join Code Sync",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Enter a shared Clinic Join Code (e.g. 'DELHI-CLINIC-01') to instantly sync and pull patient prescriptions from the cloud, or publish your data under a code to share with other clinic devices.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { joinCodeInput = it },
                    label = { Text("Clinic Join Code") },
                    placeholder = { Text("e.g. MYCLINIC2026") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_code_input_field"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (joinCodeInput.isNotBlank()) {
                        onJoinAndSync(joinCodeInput)
                    }
                },
                enabled = joinCodeInput.isNotBlank(),
                modifier = Modifier.testTag("dialog_join_sync_button"),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Join & Sync Data")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = {
                        if (joinCodeInput.isNotBlank()) {
                            onPublish(joinCodeInput)
                        }
                    },
                    enabled = joinCodeInput.isNotBlank(),
                    modifier = Modifier.testTag("dialog_publish_code_button"),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Publish")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_close_join_code_button"),
                ) {
                    Text("Close")
                }
            }
        },
    )
}

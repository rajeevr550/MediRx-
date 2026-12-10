package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.PrescriptionRecord
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.RxPrintHelper

@Composable
fun ProtocolTemplatesBar(
    templates: List<CustomProtocolTemplate>,
    onSelectTemplate: (CustomProtocolTemplate) -> Unit,
    onDeleteTemplate: (CustomProtocolTemplate) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (templates.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.protocol_templates_header),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            templates.forEach { template ->
                Surface(
                    onClick = { onSelectTemplate(template) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (template.isStarter) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (template.isStarter) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        },
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("protocol_chip_${template.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = if (template.isStarter) 12.dp else 4.dp,
                            top = 6.dp,
                            bottom = 6.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Column {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (template.isStarter) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${template.medicines.size} med · ${template.labTests.size} lab",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        if (!template.isStarter) {
                            IconButton(
                                onClick = { onDeleteTemplate(template) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("delete_protocol_${template.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Delete ${template.name}",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReturningPatientBannerCard(
    lastRecord: PrescriptionRecord,
    onRepeatFollowUpRx: () -> Unit,
    onViewLastRx: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lastVisitDate = remember(lastRecord.dateIso) {
        RxPrintHelper.formatDisplayDate(lastRecord.dateIso)
    }
    val bpVal = lastRecord.bloodPressure.ifBlank { "—" }
    val wtVal = lastRecord.weight.ifBlank { "—" }
    val pulseVal = lastRecord.pulse.ifBlank { "—" }
    val spo2Val = lastRecord.spo2.ifBlank { "—" }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("returning_patient_banner"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = "Returning patient history",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "🕒 Returning Patient · Last Visit: $lastVisitDate · Last Vitals: BP $bpVal, Wt $wtVal, Pulse $pulseVal, SpO2 $spo2Val",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = "Previous Rx: ${lastRecord.rxId} · ${lastRecord.medicines.size} medicine(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onRepeatFollowUpRx,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("returning_repeat_rx_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.repeat_followup_rx),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                OutlinedButton(
                    onClick = onViewLastRx,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("returning_view_last_rx_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.view_last_rx),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveProtocolTemplateDialog(
    initialSuggestedName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember(initialSuggestedName) { mutableStateOf(initialSuggestedName) }
    val suggestions = remember {
        listOf("Viral Fever Kit", "Typhoid Protocol", "Acute Gastritis", "URTI / Cough Care")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Save Full-Rx Protocol Template",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saves Chief Complaints, Clinical Notes, Lab Tests, and all Prescribed Medicines (with Hindi instructions) for 1-click reuse.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Protocol Name *") },
                    placeholder = { Text("e.g., Viral Fever Kit, Typhoid Protocol") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("protocol_name_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    suggestions.forEach { preset ->
                        FilterChip(
                            selected = name.equals(preset, ignoreCase = true),
                            onClick = { name = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_protocol_button"),
            ) {
                Text("Save Protocol")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun ApplyTemplateConfirmDialog(
    template: CustomProtocolTemplate,
    onReplaceExisting: () -> Unit,
    onAppendMedicines: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Apply '${template.name}'?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Text(
                text = "Medicines are already entered in the prescription. Choose whether to replace them with this protocol or append cleanly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onAppendMedicines,
                    modifier = Modifier.testTag("confirm_append_protocol_button"),
                ) {
                    Text("Append")
                }
                Button(
                    onClick = onReplaceExisting,
                    modifier = Modifier.testTag("confirm_replace_protocol_button"),
                ) {
                    Text("Replace")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun LastVisitPreviewDialog(
    record: PrescriptionRecord,
    onDismiss: () -> Unit,
    onRepeatFollowUpRx: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Previous Visit · ${record.rxId}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${record.patientName} (${record.formattedAge}, ${record.gender.label}) · ${RxPrintHelper.formatDisplayDate(record.dateIso)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val vitalsSummary = listOf(
                    "BP: ${record.bloodPressure.ifBlank { "—" }}",
                    "Wt: ${record.weight.ifBlank { "—" }}",
                    "Pulse: ${record.pulse.ifBlank { "—" }}",
                    "SpO2: ${record.spo2.ifBlank { "—" }}",
                ).joinToString("  ·  ")

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = vitalsSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        modifier = Modifier.padding(10.dp),
                    )
                }

                if (record.diagnosis.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Complaints & Clinical Notes",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = record.diagnosis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (record.labTests.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Advised Lab Tests",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = record.labTests.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "℞ Prescribed Medicines (${record.medicines.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )

                if (record.medicines.isEmpty()) {
                    Text(
                        text = "No medicines recorded in previous visit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    record.medicines.forEachIndexed { idx, med ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${idx + 1}. ${med.name}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            val meta = listOf(med.doseFrequency, med.timingInstructions, med.duration)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (med.hindiInstruction.isNotBlank()) {
                                Text(
                                    text = med.hindiInstruction,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                if (record.followUpDateIso.isNotBlank()) {
                    Text(
                        text = "Advised Follow-up: ${RxPrintHelper.formatDisplayDate(record.followUpDateIso)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onRepeatFollowUpRx()
                },
                modifier = Modifier.testTag("dialog_repeat_rx_button"),
            ) {
                Text(stringResource(R.string.repeat_followup_rx))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.data.model.MedicineItem
import com.example.data.model.RxCatalog
import com.example.data.model.SavedMedicine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineRowEditor(
    index: Int,
    item: MedicineItem,
    savedMedicines: List<SavedMedicine>,
    canDelete: Boolean,
    onUpdate: ((MedicineItem) -> MedicineItem) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDrugSuggestions by remember(item.id) { mutableStateOf(false) }
    val suggestions = remember(item.name, savedMedicines) {
        RxCatalog.suggestCombined(item.name, savedMedicines)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("medicine_row_card_$index"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "Rx #${index + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    // Quick Dosage Form Prefix Chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RxCatalog.dosageFormPrefixes.forEach { prefix ->
                            val isApplied = item.name.startsWith(prefix, ignoreCase = true)
                            Surface(
                                onClick = {
                                    onUpdate { current ->
                                        val stripped = RxCatalog.dosageFormPrefixes
                                            .firstOrNull { current.name.startsWith(it, ignoreCase = true) }
                                            ?.let { current.name.removePrefix(it) }
                                            ?: current.name
                                        current.copy(name = "$prefix${stripped.trimStart()}")
                                    }
                                    showDrugSuggestions = true
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isApplied) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isApplied) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                ),
                            ) {
                                Text(
                                    text = prefix.trim(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isApplied) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    enabled = canDelete || item.name.isNotBlank(),
                    modifier = Modifier.testTag("delete_medicine_button_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove_medicine),
                        tint = if (canDelete || item.name.isNotBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    )
                }
            }

            // Drug / Medicine Name with Short-Name & Auto-Learned Suggestions Dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { updated ->
                        onUpdate { it.copy(name = updated) }
                        showDrugSuggestions = updated.trim().isNotEmpty()
                    },
                    label = { Text(stringResource(R.string.medicine_name_label)) },
                    placeholder = { Text("Type full or short name (e.g., dolo, pcm, amc)...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Medication,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medicine_name_input_$index"),
                )

                DropdownMenu(
                    expanded = showDrugSuggestions && suggestions.isNotEmpty() &&
                        suggestions.none { it.fullName.equals(item.name.trim(), ignoreCase = true) },
                    onDismissRequest = { showDrugSuggestions = false },
                    properties = PopupProperties(focusable = false),
                    modifier = Modifier.fillMaxWidth(0.88f),
                ) {
                    suggestions.forEach { suggestion ->
                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = suggestion.fullName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (suggestion.isSavedCustom) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (suggestion.isSavedCustom) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Text(
                                                    text = "Saved",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (suggestion.isSavedCustom) {
                                        val meta = listOf(
                                            suggestion.doseFrequency,
                                            suggestion.timingInstructions,
                                            suggestion.duration,
                                        ).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            },
                            onClick = {
                                onUpdate { current ->
                                    if (suggestion.isSavedCustom) {
                                        current.copy(
                                            name = suggestion.fullName,
                                            doseFrequency = suggestion.doseFrequency.ifBlank { current.doseFrequency },
                                            timingInstructions = suggestion.timingInstructions.ifBlank { current.timingInstructions },
                                            duration = suggestion.duration.ifBlank { current.duration },
                                            hindiInstruction = suggestion.hindiInstruction.ifBlank { current.hindiInstruction },
                                        )
                                    } else {
                                        current.copy(name = suggestion.fullName)
                                    }
                                }
                                showDrugSuggestions = false
                            },
                        )
                    }
                }
            }

            // Dose / Frequency + Duration side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ComboDropdownField(
                    value = item.doseFrequency,
                    onValueChange = { updated -> onUpdate { it.copy(doseFrequency = updated) } },
                    label = stringResource(R.string.dose_frequency_label),
                    placeholder = "1-0-1 (BD)",
                    options = RxCatalog.doseFrequencyOptions,
                    testTag = "medicine_dose_input_$index",
                    modifier = Modifier.weight(1f),
                )

                ComboDropdownField(
                    value = item.duration,
                    onValueChange = { updated -> onUpdate { it.copy(duration = updated) } },
                    label = stringResource(R.string.days_duration_label),
                    placeholder = "5 Days",
                    options = RxCatalog.durationOptions,
                    testTag = "medicine_duration_input_$index",
                    modifier = Modifier.weight(0.85f),
                )
            }

            // Timing / Instructions
            ComboDropdownField(
                value = item.timingInstructions,
                onValueChange = { updated -> onUpdate { it.copy(timingInstructions = updated) } },
                label = stringResource(R.string.timing_instructions_label),
                placeholder = "After Food",
                options = RxCatalog.timingOptions,
                testTag = "medicine_timing_input_$index",
                modifier = Modifier.fillMaxWidth(),
            )

            // Hindi + English Dosage Instruction Field & Quick-Tap Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = item.hindiInstruction,
                    onValueChange = { updated -> onUpdate { it.copy(hindiInstruction = updated) } },
                    label = { Text(stringResource(R.string.bilingual_instruction_label), maxLines = 1) },
                    placeholder = { Text("सुबह - शाम (खाने के बाद) or custom note...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = if (item.hindiInstruction.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { onUpdate { it.copy(hindiInstruction = "") } },
                                modifier = Modifier.testTag("clear_hindi_instruction_$index"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear instruction note",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medicine_hindi_instruction_input_$index"),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RxCatalog.bilingualDosageInstructions.forEachIndexed { chipIdx, phrase ->
                        val isSelected = item.hindiInstruction.trim() == phrase
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onUpdate { current ->
                                    current.copy(
                                        hindiInstruction = if (current.hindiInstruction.trim() == phrase) "" else phrase
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = phrase,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier.testTag("hindi_chip_${index}_$chipIdx"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComboDropdownField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    options: List<String>,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, maxLines = 1) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            trailingIcon = {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("${testTag}_dropdown_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = "Choose $label",
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, style = MaterialTheme.typography.bodyMedium) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

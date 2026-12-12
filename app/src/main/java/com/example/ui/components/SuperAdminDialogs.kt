package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.ComplaintItem
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.MedicineItem
import com.example.data.model.SavedMedicine
import com.example.util.ClinicAuthManager
import java.util.UUID

@Composable
fun AdminMedicineEditorDialog(
    initial: SavedMedicine?,
    onDismiss: () -> Unit,
    onSave: (oldKey: String?, fullName: String, dose: String, timing: String, duration: String, hindi: String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.fullName ?: "") }
    var dose by remember(initial) { mutableStateOf(initial?.defaultDoseFrequency ?: "1-0-1 (BD)") }
    var timing by remember(initial) { mutableStateOf(initial?.defaultTiming ?: "After Food") }
    var duration by remember(initial) { mutableStateOf(initial?.defaultDuration ?: "5 Days") }
    var hindi by remember(initial) { mutableStateOf(initial?.defaultHindiInstruction ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Medicine to Master" else "Edit Medicine") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine Name * (e.g. Tab. Paracetamol 650mg)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_med_name_input"),
                )
                OutlinedTextField(
                    value = dose,
                    onValueChange = { dose = it },
                    label = { Text("Default Dose / Frequency") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = timing,
                    onValueChange = { timing = it },
                    label = { Text("Default Timing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it },
                    label = { Text("Default Duration") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hindi,
                    onValueChange = { hindi = it },
                    label = { Text("Hindi Dosage Instruction") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        errorText = "Please enter a valid medicine name (min 2 characters)."
                    } else {
                        onSave(initial?.normalizedKey, name.trim(), dose.trim(), timing.trim(), duration.trim(), hindi.trim())
                    }
                },
                modifier = Modifier.testTag("admin_med_save_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AdminDietEditorDialog(
    initial: ClinicalDietPreset?,
    onDismiss: () -> Unit,
    onSave: (ClinicalDietPreset) -> Unit,
) {
    var condition by remember(initial) { mutableStateOf(initial?.condition ?: "") }
    var conditionHindi by remember(initial) { mutableStateOf(initial?.conditionHindi ?: "") }
    var keywordsCsv by remember(initial) { mutableStateOf(initial?.keywords?.joinToString(", ") ?: "") }
    var foodsToEat by remember(initial) { mutableStateOf(initial?.foodsToEat ?: "") }
    var foodsToAvoid by remember(initial) { mutableStateOf(initial?.foodsToAvoid ?: "") }
    var lifestyle by remember(initial) { mutableStateOf(initial?.lifestyleAdvice ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Hindi Diet Plan" else "Edit Hindi Diet Plan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("Chip Label * (e.g. बुखार / वायरल)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_diet_condition_input"),
                )
                OutlinedTextField(
                    value = conditionHindi,
                    onValueChange = { conditionHindi = it },
                    label = { Text("Hindi Print Heading (समस्या का नाम)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = keywordsCsv,
                    onValueChange = { keywordsCsv = it },
                    label = { Text("Auto-Match Keywords (comma separated)") },
                    placeholder = { Text("fever, bukhar, बुखार, viral") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = foodsToEat,
                    onValueChange = { foodsToEat = it },
                    label = { Text("🟢 क्या खाएं (Hindi)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = foodsToAvoid,
                    onValueChange = { foodsToAvoid = it },
                    label = { Text("🔴 क्या न खाएं / परहेज (Hindi)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = lifestyle,
                    onValueChange = { lifestyle = it },
                    label = { Text("🏃 दिनचर्या एवं व्यायाम (Hindi)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanCond = condition.trim()
                    if (cleanCond.isBlank()) {
                        errorText = "Please enter condition name."
                    } else {
                        val kws = keywordsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            .ifEmpty { listOf(cleanCond.lowercase()) }
                        onSave(
                            ClinicalDietPreset(
                                condition = cleanCond,
                                conditionHindi = conditionHindi.trim().ifBlank { cleanCond },
                                keywords = kws,
                                foodsToEat = foodsToEat.trim(),
                                foodsToAvoid = foodsToAvoid.trim(),
                                lifestyleAdvice = lifestyle.trim(),
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("admin_diet_save_button"),
            ) {
                Text("Save Diet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AdminTemplateEditorDialog(
    initial: CustomProtocolTemplate?,
    onDismiss: () -> Unit,
    onSave: (CustomProtocolTemplate) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var complaintsCsv by remember(initial) {
        mutableStateOf(initial?.complaints?.joinToString(", ") { it.text } ?: "")
    }
    var notes by remember(initial) { mutableStateOf(initial?.clinicalNotes ?: "") }
    var labsCsv by remember(initial) { mutableStateOf(initial?.labTests?.joinToString(", ") ?: "") }
    var meds by remember(initial) {
        mutableStateOf(
            initial?.medicines?.takeIf { it.isNotEmpty() } ?: listOf(MedicineItem())
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Protocol Template" else "Edit Protocol Template") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Template Name * (e.g. Viral Fever)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_template_name_input"),
                )
                OutlinedTextField(
                    value = complaintsCsv,
                    onValueChange = { complaintsCsv = it },
                    label = { Text("Complaints (comma separated)") },
                    placeholder = { Text("Fever, Body Ache") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Diagnosis / Clinical Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = labsCsv,
                    onValueChange = { labsCsv = it },
                    label = { Text("Lab Tests (comma separated)") },
                    placeholder = { Text("CBC, ESR, Widal Test") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Template Medicines (${meds.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    FilledTonalButton(
                        onClick = { meds = meds + MedicineItem() },
                        modifier = Modifier.testTag("admin_template_add_med_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Add")
                    }
                }

                meds.forEachIndexed { idx, med ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Medicine #${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (meds.size > 1) {
                                    IconButton(
                                        onClick = { meds = meds.filterIndexed { i, _ -> i != idx } },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Remove medicine",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = med.name,
                                onValueChange = { v ->
                                    meds = meds.mapIndexed { i, m -> if (i == idx) m.copy(name = v) else m }
                                },
                                label = { Text("Medicine Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = med.doseFrequency,
                                    onValueChange = { v ->
                                        meds = meds.mapIndexed { i, m -> if (i == idx) m.copy(doseFrequency = v) else m }
                                    },
                                    label = { Text("Dose") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = med.duration,
                                    onValueChange = { v ->
                                        meds = meds.mapIndexed { i, m -> if (i == idx) m.copy(duration = v) else m }
                                    },
                                    label = { Text("Days") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedTextField(
                                value = med.timingInstructions,
                                onValueChange = { v ->
                                    meds = meds.mapIndexed { i, m -> if (i == idx) m.copy(timingInstructions = v) else m }
                                },
                                label = { Text("Timing") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = med.hindiInstruction,
                                onValueChange = { v ->
                                    meds = meds.mapIndexed { i, m -> if (i == idx) m.copy(hindiInstruction = v) else m }
                                },
                                label = { Text("Hindi Note") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) {
                        errorText = "Template name is required."
                    } else {
                        val cleanedComplaints = complaintsCsv.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { ComplaintItem(text = it) }
                        val cleanedLabs = labsCsv.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val cleanedMeds = meds.filter { it.name.isNotBlank() }
                        onSave(
                            CustomProtocolTemplate(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                name = cleanName,
                                complaints = cleanedComplaints,
                                clinicalNotes = notes.trim(),
                                labTests = cleanedLabs,
                                medicines = cleanedMeds,
                                isStarter = initial?.isStarter ?: false,
                                updatedAtMillis = System.currentTimeMillis(),
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("admin_template_save_button"),
            ) {
                Text("Save Template")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AdminSimpleItemDialog(
    title: String,
    label: String,
    initialValue: String,
    isNumeric: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { raw ->
                    value = if (isNumeric) raw.filter { it.isDigit() }.take(6) else raw
                },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isNumeric) KeyboardType.Number else KeyboardType.Text,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_simple_item_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = value.trim()
                    if (clean.isNotEmpty()) onSave(clean)
                },
                modifier = Modifier.testTag("admin_simple_item_save_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AdminChangePinDialog(
    onDismiss: () -> Unit,
    onUpdated: (String) -> Unit,
) {
    val context = LocalContext.current
    var curId by remember { mutableStateOf(ClinicAuthManager.getSavedUserId(context)) }
    var curPin by remember { mutableStateOf("") }
    var newId by remember { mutableStateOf(ClinicAuthManager.getSavedUserId(context)) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change User ID / PIN") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = curId,
                    onValueChange = { curId = it.take(32) },
                    label = { Text("Current User ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = curPin,
                    onValueChange = { curPin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Current PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newId,
                    onValueChange = { newId = it.take(32) },
                    label = { Text("New User ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("New PIN (4–6 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !ClinicAuthManager.verifyCredentials(context, curId, curPin) ->
                            errorText = "Current User ID or PIN is incorrect."
                        !ClinicAuthManager.isValidUserId(newId) ->
                            errorText = "New User ID must be 3–32 valid characters."
                        !ClinicAuthManager.isValidPin(newPin) ->
                            errorText = "New PIN must be 4–6 numeric digits."
                        newPin != confirmPin ->
                            errorText = "New PIN and Confirm PIN do not match."
                        else -> {
                            ClinicAuthManager.changeCredentials(context, curId, curPin, newId, newPin)
                            onUpdated("User ID & PIN updated successfully.")
                        }
                    }
                },
                modifier = Modifier.testTag("admin_change_pin_save_button"),
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

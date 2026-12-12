package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MedicineItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.ClinicalSafetyEngine

@Composable
fun PediatricDoseCalculatorDialog(
    isOpen: Boolean,
    initialWeightText: String,
    patientName: String,
    onDismiss: () -> Unit,
    onAddMedicineToRx: (MedicineItem, Double) -> Unit,
) {
    if (!isOpen) return

    val initialKg = remember(initialWeightText) {
        ClinicalSafetyEngine.parseWeightKg(initialWeightText)?.let {
            if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
        } ?: "12"
    }
    var weightInput by remember(initialWeightText) { mutableStateOf(initialKg) }
    var searchQuery by remember { mutableStateOf("") }

    val parsedWeight = ClinicalSafetyEngine.parseWeightKg(weightInput)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val doseBadgeBg = if (isDark) Color(0xFF0E2A28) else Color(0xFFCCFBF1)
    val doseBadgeText = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
    val capWarnColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)

    val quickWeights = listOf("6", "8", "10", "12", "15", "18", "20", "25", "30")

    val filteredFormulas = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            ClinicalSafetyEngine.pediatricFormulas
        } else {
            ClinicalSafetyEngine.pediatricFormulas.filter { f ->
                f.displayName.lowercase().contains(q) ||
                    f.saltName.lowercase().contains(q) ||
                    f.category.lowercase().contains(q) ||
                    f.keywords.any { it.contains(q) }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ChildCare,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Column {
                    Text(
                        text = "Pediatric Dose Calculator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (patientName.isNotBlank()) "वजन के हिसाब से सटीक ml डोज · $patientName"
                        else "बच्चे के वजन (kg) से सटीक ml सिरप डोज",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Child Weight Input + Quick Chips
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { input ->
                        if (input.length <= 6 && input.all { it.isDigit() || it == '.' }) {
                            weightInput = input
                        }
                    },
                    label = { Text("Child Weight (kg) / बच्चे का वजन") },
                    suffix = { Text("kg", fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pediatric_weight_input"),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(quickWeights) { w ->
                        FilterChip(
                            selected = weightInput == w,
                            onClick = { weightInput = w },
                            label = {
                                Text(
                                    text = "$w kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                )
                            },
                            modifier = Modifier.testTag("pediatric_weight_chip_$w"),
                        )
                    }
                }

                // Filter drug list
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search syrup (e.g., Paracetamol, Cefixime...)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pediatric_search_input"),
                )

                if (parsedWeight == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "कृपया सही वजन (2–65 kg) दर्ज करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredFormulas, key = { it.id }) { formula ->
                            val calc = remember(formula, parsedWeight) {
                                ClinicalSafetyEngine.calculatePediatricDose(formula, parsedWeight)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = formula.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${formula.category} · ${formula.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = doseBadgeBg,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                Text(
                                                    text = "${calc.formattedDose} (${calc.singleDoseMg.toInt()} mg)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = doseBadgeText,
                                                )
                                                Text(
                                                    text = calc.formattedHindi,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = doseBadgeText.copy(alpha = 0.9f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (calc.isCappedAtMax) {
                                                    Text(
                                                        text = "⚠️ Capped at max safe pediatric single dose",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = capWarnColor,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Button(
                                            onClick = { onAddMedicineToRx(calc.toMedicineItem(), parsedWeight) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(42.dp)
                                                .testTag("add_pediatric_med_${formula.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = "Add",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_pediatric_calculator_button"),
            ) {
                Text("Done")
            }
        },
    )
}

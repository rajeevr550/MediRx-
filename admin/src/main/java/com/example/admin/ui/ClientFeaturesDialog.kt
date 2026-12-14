package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.data.CLINIC_FEATURE_CATALOG
import com.example.admin.data.ClinicSeat
import com.example.admin.data.parseClinicFeatureFlags
import java.util.Locale

@Composable
fun ClientFeaturesDialog(
    seat: ClinicSeat,
    onDismiss: () -> Unit,
    onSave: (Map<String, Boolean>, onComplete: () -> Unit) -> Unit,
) {
    var flags by remember(seat.id, seat.featuresJson) {
        mutableStateOf(parseClinicFeatureFlags(seat.featuresJson))
    }
    var search by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val enabledCount = flags.values.count { it }
    val totalCount = CLINIC_FEATURE_CATALOG.size
    val categories = remember { CLINIC_FEATURE_CATALOG.map { it.category }.distinct() }

    val filteredCatalog = remember(search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isBlank()) CLINIC_FEATURE_CATALOG
        else CLINIC_FEATURE_CATALOG.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.subtitle.lowercase(Locale.US).contains(q) ||
                it.category.lowercase(Locale.US).contains(q)
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 800.dp)
                .testTag("admin_client_features_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(8.dp).size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${seat.clinicName.ifBlank { "Clinic" }} · Feature Control",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${seat.customerEmail} · $enabledCount/$totalCount Features ON",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("admin_features_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Feature Control")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Quick Presets + Search
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                flags = CLINIC_FEATURE_CATALOG.associate { it.key to true }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 40.dp).testTag("admin_features_enable_all"),
                        ) { Text("Enable All", style = MaterialTheme.typography.labelMedium) }

                        OutlinedButton(
                            onClick = {
                                val basicOn = setOf(
                                    "lab_tests", "safety_alerts", "hindi_convert",
                                    "protocol_templates", "billing_fees", "whatsapp_share",
                                    "print_modes", "saved_records", "backup_export", "clinic_settings",
                                )
                                flags = CLINIC_FEATURE_CATALOG.associate { it.key to (it.key in basicOn) }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 40.dp).testTag("admin_features_preset_basic"),
                        ) { Text("Basic OPD", style = MaterialTheme.typography.labelMedium) }

                        OutlinedButton(
                            onClick = {
                                val dentalOff = setOf("body_map", "pediatric_calc", "demo_link")
                                flags = CLINIC_FEATURE_CATALOG.associate { it.key to (it.key !in dentalOff) }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 40.dp).testTag("admin_features_preset_dental"),
                        ) { Text("Dental Pro", style = MaterialTheme.typography.labelMedium) }

                        OutlinedButton(
                            onClick = {
                                flags = CLINIC_FEATURE_CATALOG.associate { it.key to false }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 40.dp).testTag("admin_features_disable_all"),
                        ) { Text("Disable All", style = MaterialTheme.typography.labelMedium) }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Filter features...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_features_search_input"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Categories & Feature Switches
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    categories.forEach { category ->
                        val itemsInCategory = filteredCatalog.filter { it.category == category }
                        if (itemsInCategory.isNotEmpty()) {
                            val catOn = itemsInCategory.count { flags[it.key] != false }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$category ($catOn/${itemsInCategory.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = {
                                                val next = flags.toMutableMap()
                                                itemsInCategory.forEach { next[it.key] = true }
                                                flags = next
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) { Text("All ON", style = MaterialTheme.typography.labelSmall) }
                                        TextButton(
                                            onClick = {
                                                val next = flags.toMutableMap()
                                                itemsInCategory.forEach { next[it.key] = false }
                                                flags = next
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        ) { Text("All OFF", style = MaterialTheme.typography.labelSmall) }
                                    }
                                }

                                itemsInCategory.forEach { def ->
                                    val isOn = flags[def.key] != false
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isOn) {
                                            MaterialTheme.colorScheme.surfaceContainerLowest
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isOn) {
                                                MaterialTheme.colorScheme.outlineVariant
                                            } else {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                            },
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = def.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                                Text(
                                                    text = def.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = isOn,
                                                onCheckedChange = { checked ->
                                                    val next = flags.toMutableMap()
                                                    next[def.key] = checked
                                                    flags = next
                                                },
                                                modifier = Modifier.testTag("admin_feature_switch_${def.key}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            isSaving = true
                            onSave(flags) {
                                isSaving = false
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_features_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Save & Push Live", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

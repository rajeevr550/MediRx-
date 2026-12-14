package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.ClinicSeat
import com.example.admin.data.CloudBroadcastConfig
import com.example.admin.data.CloudRenewalConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BroadcastRenewalScreen(
    seats: List<ClinicSeat>,
    broadcastConfig: CloudBroadcastConfig,
    renewalConfig: CloudRenewalConfig,
    onSaveBroadcast: (CloudBroadcastConfig, onDone: () -> Unit) -> Unit,
    onSaveRenewal: (CloudRenewalConfig, onDone: () -> Unit) -> Unit,
) {
    // Broadcast state synced with latest remote revision
    var bActive by remember(broadcastConfig.revision, broadcastConfig.active) { mutableStateOf(broadcastConfig.active) }
    var bTitle by remember(broadcastConfig.revision, broadcastConfig.title) { mutableStateOf(broadcastConfig.title) }
    var bMessage by remember(broadcastConfig.revision, broadcastConfig.message) { mutableStateOf(broadcastConfig.message) }
    var bType by remember(broadcastConfig.revision, broadcastConfig.type) { mutableStateOf(broadcastConfig.type.ifBlank { "info" }) }
    var bTargetMode by remember(broadcastConfig.revision, broadcastConfig.targetMode) { mutableStateOf(broadcastConfig.targetMode.ifBlank { "all" }) }
    val selectedEmails = remember(broadcastConfig.revision, broadcastConfig.targetEmails) {
        mutableStateListOf<String>().apply { addAll(broadcastConfig.targetEmails) }
    }
    var bCtaText by remember(broadcastConfig.revision, broadcastConfig.ctaText) { mutableStateOf(broadcastConfig.ctaText) }
    var bCtaUrl by remember(broadcastConfig.revision, broadcastConfig.ctaUrl) { mutableStateOf(broadcastConfig.ctaUrl) }
    var savingBroadcast by remember { mutableStateOf(false) }

    // Renewal UPI state synced with latest remote doc
    var rEnabled by remember(renewalConfig.updatedAt, renewalConfig.enabled) { mutableStateOf(renewalConfig.enabled) }
    var rDays by remember(renewalConfig.updatedAt, renewalConfig.daysBeforeExpiry) { mutableStateOf(renewalConfig.daysBeforeExpiry.toString()) }
    var rUpiId by remember(renewalConfig.updatedAt, renewalConfig.upiId) { mutableStateOf(renewalConfig.upiId) }
    var rPayee by remember(renewalConfig.updatedAt, renewalConfig.upiPayeeName) { mutableStateOf(renewalConfig.upiPayeeName) }
    var rWhatsApp by remember(renewalConfig.updatedAt, renewalConfig.whatsappNumber) { mutableStateOf(renewalConfig.whatsappNumber) }
    var rMonthly by remember(renewalConfig.updatedAt, renewalConfig.monthlyAmount) { mutableStateOf(renewalConfig.monthlyAmount.toString()) }
    var rQuarterly by remember(renewalConfig.updatedAt, renewalConfig.quarterlyAmount) { mutableStateOf(renewalConfig.quarterlyAmount.toString()) }
    var rYearly by remember(renewalConfig.updatedAt, renewalConfig.yearlyAmount) { mutableStateOf(renewalConfig.yearlyAmount.toString()) }
    var rLifetime by remember(renewalConfig.updatedAt, renewalConfig.lifetimeAmount) { mutableStateOf(renewalConfig.lifetimeAmount.toString()) }
    var rNote by remember(renewalConfig.updatedAt, renewalConfig.customNote) { mutableStateOf(renewalConfig.customNote) }
    var savingRenewal by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Card 1: Cloud Central Live Broadcast Notice
            item(key = "broadcast_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column {
                                    Text(
                                        text = "Live Client Broadcast Notice",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Push instant offer, update or alert banner to Web & Android clients",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = bActive,
                                onCheckedChange = { bActive = it },
                                modifier = Modifier.testTag("broadcast_active_switch"),
                            )
                        }

                        // Notice Type chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "info" to "Info Notice",
                                "offer" to "Offer / Promo",
                                "update" to "App Update",
                                "urgent" to "Urgent Alert",
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = bType == key,
                                    onClick = { bType = key },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("broadcast_type_$key"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = bTitle,
                            onValueChange = { bTitle = it.take(120) },
                            label = { Text("Headline / Title") },
                            placeholder = { Text("e.g., Festive Renewal Offer — Save 25% Today!") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broadcast_title_input"),
                        )

                        OutlinedTextField(
                            value = bMessage,
                            onValueChange = { bMessage = it.take(1000) },
                            label = { Text("Broadcast Message") },
                            placeholder = { Text("Write announcement, update details or festival discount offer...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broadcast_message_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = bCtaText,
                                onValueChange = { bCtaText = it.take(40) },
                                label = { Text("Button Text (Optional)") },
                                placeholder = { Text("Renew Now") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("broadcast_cta_text_input"),
                            )
                            OutlinedTextField(
                                value = bCtaUrl,
                                onValueChange = { bCtaUrl = it.take(300) },
                                label = { Text("Link or RENEWAL_POPUP") },
                                placeholder = { Text("RENEWAL_POPUP or https://...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("broadcast_cta_url_input"),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    bCtaText = "Renew via UPI"
                                    bCtaUrl = "RENEWAL_POPUP"
                                },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Quick Fill: Open UPI Popup", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Audience targeting
                        Text(
                            text = "Target Audience",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = bTargetMode == "all",
                                onClick = { bTargetMode = "all" },
                                label = { Text("All Clients (${seats.size})") },
                                modifier = Modifier.testTag("broadcast_target_all"),
                            )
                            FilterChip(
                                selected = bTargetMode == "selected",
                                onClick = { bTargetMode = "selected" },
                                label = { Text("Selected Clients (${selectedEmails.size})") },
                                modifier = Modifier.testTag("broadcast_target_selected"),
                            )
                        }

                        if (bTargetMode == "selected") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (seats.isEmpty()) {
                                        Text(
                                            text = "No registered clients yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        seats.forEach { seat ->
                                            val email = seat.customerEmail.trim().lowercase()
                                            val checked = selectedEmails.contains(email)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = { isChecked ->
                                                        if (isChecked && !selectedEmails.contains(email)) {
                                                            selectedEmails.add(email)
                                                        } else if (!isChecked) {
                                                            selectedEmails.remove(email)
                                                        }
                                                    },
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = seat.clinicName.ifBlank { seat.customerName.ifBlank { email } },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = email,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                savingBroadcast = true
                                onSaveBroadcast(
                                    CloudBroadcastConfig(
                                        active = bActive,
                                        title = bTitle,
                                        message = bMessage,
                                        type = bType,
                                        targetMode = bTargetMode,
                                        targetEmails = selectedEmails.toList(),
                                        ctaText = bCtaText,
                                        ctaUrl = bCtaUrl,
                                    )
                                ) {
                                    savingBroadcast = false
                                }
                            },
                            enabled = !savingBroadcast,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_broadcast_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (savingBroadcast) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (bActive) "Publish Live Broadcast" else "Save (Broadcast OFF)")
                            }
                        }
                    }
                }
            }

            // Card 2: Auto-Renewal UPI Payment Popup Config
            item(key = "renewal_upi_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column {
                                    Text(
                                        text = "Auto-Renewal UPI Popup",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Shows UPI QR popup automatically before plan expiry",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = rEnabled,
                                onCheckedChange = { rEnabled = it },
                                modifier = Modifier.testTag("renewal_enabled_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = rUpiId,
                                onValueChange = { rUpiId = it.take(100) },
                                label = { Text("Owner UPI ID") },
                                placeholder = { Text("e.g., 7903545432@ybl") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("renewal_upi_id_input"),
                            )
                            OutlinedTextField(
                                value = rDays,
                                onValueChange = { rDays = it.filter(Char::isDigit).take(2) },
                                label = { Text("Days Before") },
                                placeholder = { Text("3") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.7f)
                                    .testTag("renewal_days_input"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = rPayee,
                                onValueChange = { rPayee = it.take(100) },
                                label = { Text("UPI Payee Name") },
                                placeholder = { Text("MediRx Pro") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("renewal_payee_input"),
                            )
                            OutlinedTextField(
                                value = rWhatsApp,
                                onValueChange = { rWhatsApp = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20) },
                                label = { Text("WhatsApp No.") },
                                placeholder = { Text("917903545432") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("renewal_whatsapp_input"),
                            )
                        }

                        Text(
                            text = "Plan Renewal Amounts (₹)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = rMonthly,
                                onValueChange = { rMonthly = it.filter(Char::isDigit).take(6) },
                                label = { Text("1 Month ₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = rQuarterly,
                                onValueChange = { rQuarterly = it.filter(Char::isDigit).take(6) },
                                label = { Text("3 Months ₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = rYearly,
                                onValueChange = { rYearly = it.filter(Char::isDigit).take(6) },
                                label = { Text("1 Year ₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = rLifetime,
                                onValueChange = { rLifetime = it.filter(Char::isDigit).take(6) },
                                label = { Text("Lifetime ₹") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        OutlinedTextField(
                            value = rNote,
                            onValueChange = { rNote = it.take(300) },
                            label = { Text("Renewal Popup Note") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("renewal_note_input"),
                        )

                        Button(
                            onClick = {
                                savingRenewal = true
                                onSaveRenewal(
                                    CloudRenewalConfig(
                                        enabled = rEnabled,
                                        daysBeforeExpiry = (rDays.toIntOrNull() ?: 3).coerceIn(1, 30),
                                        upiId = rUpiId,
                                        upiPayeeName = rPayee.ifBlank { "MediRx Pro" },
                                        whatsappNumber = rWhatsApp,
                                        monthlyAmount = rMonthly.toIntOrNull() ?: 499,
                                        quarterlyAmount = rQuarterly.toIntOrNull() ?: 1299,
                                        yearlyAmount = rYearly.toIntOrNull() ?: 3999,
                                        lifetimeAmount = rLifetime.toIntOrNull() ?: 9999,
                                        customNote = rNote,
                                    )
                                ) {
                                    savingRenewal = false
                                }
                            },
                            enabled = !savingRenewal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_renewal_config_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (savingRenewal) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save & Sync Renewal UPI Settings")
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

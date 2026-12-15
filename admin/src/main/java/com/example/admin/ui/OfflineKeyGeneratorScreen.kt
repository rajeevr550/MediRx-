package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.LicensePlan
import com.example.admin.data.OfflineLicenseKeyGenerator
import com.example.admin.data.SubscriptionCodeRecord
import com.example.admin.data.countEnabledFeatures
import com.example.admin.data.parseSubscriptionCodeControlJson
import com.example.admin.data.parseSubscriptionDeviceLogs

private val DEVICE_LIMIT_PRESETS = listOf(
    1 to "1 Device",
    2 to "2 Devices",
    3 to "3 Devices",
    5 to "5 Devices",
    10 to "10 Devices",
)

@Composable
fun OfflineKeyGeneratorScreen(
    subscriptionCodes: List<SubscriptionCodeRecord>,
    onCreateSubscriptionCode: (
        plan: LicensePlan,
        targetInstallId: String,
        universal: Boolean,
        maxDevices: Int,
        label: String,
        onComplete: (Boolean, String?) -> Unit,
    ) -> Unit,
    onIncrementMaxDevices: (SubscriptionCodeRecord) -> Unit,
    onDecrementMaxDevices: (SubscriptionCodeRecord) -> Unit,
    onOpenControlPanel: (SubscriptionCodeRecord) -> Unit,
    onToggleCodeStatus: (SubscriptionCodeRecord) -> Unit,
    onFreeDeviceSlot: (SubscriptionCodeRecord, String) -> Unit,
    onDeleteCode: (SubscriptionCodeRecord) -> Unit,
    onNotify: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var selectedPlan by remember { mutableStateOf(LicensePlan.YEARLY_1Y) }
    var maxDevices by remember { mutableIntStateOf(1) }
    var maxDevicesText by remember { mutableStateOf("1") }
    var labelInput by remember { mutableStateOf("") }
    var targetInstallId by remember { mutableStateOf("") }
    var isUniversal by remember { mutableStateOf(true) }
    var generatedKey by remember { mutableStateOf("") }
    var generatedLimitLabel by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Multi-Device Code Generator",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "MRX2",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = "Generate subscription codes and control exactly how many devices can run with 1 code across Web & Android.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "1. Plan Duration",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LicensePlan.entries) { plan ->
                                FilterChip(
                                    selected = selectedPlan == plan,
                                    onClick = { selectedPlan = plan },
                                    label = { Text(plan.shortChip) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "2. Kitne Devices me chalega (Max Devices)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = OfflineLicenseKeyGenerator.formatDeviceLimitLabel(maxDevices),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DEVICE_LIMIT_PRESETS) { (count, label) ->
                                FilterChip(
                                    selected = maxDevices == count,
                                    onClick = {
                                        maxDevices = count
                                        maxDevicesText = count.toString()
                                        if (count != 1) isUniversal = true
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("admin_code_dev_preset_$count"),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = maxDevicesText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                maxDevicesText = digits
                                val parsed = (digits.toIntOrNull() ?: 1).coerceIn(1, 999)
                                maxDevices = parsed
                                if (parsed != 1) isUniversal = true
                            },
                            label = { Text("Custom Max Devices (1–999)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_code_max_devices_input"),
                        )

                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it.take(120) },
                            label = { Text("Customer / Clinic Label (optional)") },
                            placeholder = { Text("e.g. Dr. Verma 3-Device License") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Any Device up to Max Limit",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (maxDevices == 1) {
                                        "Turn off to bind this 1-device code to a specific Install ID"
                                    } else {
                                        "Multi-device codes work on any device up to $maxDevices slot(s)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = isUniversal || maxDevices != 1,
                                enabled = maxDevices == 1,
                                onCheckedChange = { isUniversal = it },
                            )
                        }

                        if (!isUniversal && maxDevices == 1) {
                            OutlinedTextField(
                                value = targetInstallId,
                                onValueChange = { targetInstallId = it.uppercase() },
                                label = { Text("Specific Clinic Install ID") },
                                placeholder = { Text("MRX-XXXX-XXXX") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_offline_target_id_input"),
                            )
                        }

                        Button(
                            onClick = {
                                isGenerating = true
                                onCreateSubscriptionCode(
                                    selectedPlan,
                                    targetInstallId,
                                    isUniversal || maxDevices != 1,
                                    maxDevices,
                                    labelInput,
                                ) { ok, code ->
                                    isGenerating = false
                                    if (ok && !code.isNullOrBlank()) {
                                        generatedKey = code
                                        generatedLimitLabel = OfflineLicenseKeyGenerator.formatDeviceLimitLabel(maxDevices)
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("admin_offline_generate_button"),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Generate Multi-Device Code", fontWeight = FontWeight.Bold)
                        }

                        if (generatedKey.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Generated Code",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = generatedLimitLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Text(
                                        text = generatedKey,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.testTag("admin_offline_generated_key_text"),
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(generatedKey))
                                            onNotify("Copied subscription code to clipboard!")
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy Subscription Code")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Issued Codes & Device Slots (${subscriptionCodes.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (subscriptionCodes.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No multi-device subscription codes generated yet. Pick Plan & Max Devices above to issue one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(subscriptionCodes, key = { it.id }) { code ->
                    SubscriptionCodeItemCard(
                        record = code,
                        onCopy = {
                            clipboard.setText(AnnotatedString(code.fullCode))
                            onNotify("Copied subscription code!")
                        },
                        onIncrementMax = { onIncrementMaxDevices(code) },
                        onDecrementMax = { onDecrementMaxDevices(code) },
                        onOpenControlPanel = { onOpenControlPanel(code) },
                        onToggleStatus = { onToggleCodeStatus(code) },
                        onFreeSlot = { installId -> onFreeDeviceSlot(code, installId) },
                        onDelete = { onDeleteCode(code) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionCodeItemCard(
    record: SubscriptionCodeRecord,
    onCopy: () -> Unit,
    onIncrementMax: () -> Unit,
    onDecrementMax: () -> Unit,
    onOpenControlPanel: () -> Unit,
    onToggleStatus: () -> Unit,
    onFreeSlot: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val logs = remember(record.devicesJson) { parseSubscriptionDeviceLogs(record.devicesJson) }
    val logMap = remember(logs) { logs.associateBy { it.installId } }
    val effectiveMax = record.maxDevices.coerceAtLeast(1)
    val limitText = "${record.activeInstallIds.size} / $effectiveMax Device${if (effectiveMax == 1) "" else "s"}"
    val planName = LicensePlan.fromCode(record.planCode)?.displayName ?: record.planCode
    val (featOn, featTotal) = remember(record.featuresJson) { countEnabledFeatures(record.featuresJson) }
    val ctrl = remember(record.controlJson) { parseSubscriptionCodeControlJson(record.controlJson) }
    val hasCustomPanel = featOn < featTotal ||
        ctrl.overrideExpiresAtMs > 0L ||
        !ctrl.superAdminEnabled ||
        ctrl.clinicName.isNotBlank() ||
        ctrl.appName.isNotBlank() ||
        ctrl.codeNoticeActive

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (record.isRevoked) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.label.ifBlank { planName },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = record.fullCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (record.isRevoked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = if (record.isRevoked) "REVOKED" else limitText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (record.isRevoked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (featOn < featTotal) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "$featOn/$featTotal Features",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (!ctrl.superAdminEnabled) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = "SuperAdmin OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (ctrl.codeNoticeActive) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = "Notice ON",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (ctrl.overrideExpiresAtMs > 0L) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = if (ctrl.overrideExpiresAtMs <= System.currentTimeMillis()) "Override: Locked" else "Validity Override",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (record.activeInstallIds.isEmpty()) {
                Text(
                    text = "No devices activated on this code yet · $planName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    record.activeInstallIds.forEach { installId ->
                        val meta = logMap[installId]
                        val metaLabel = listOfNotNull(
                            meta?.platform?.takeIf { it.isNotBlank() },
                            meta?.email?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = installId,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (metaLabel.isNotBlank()) {
                                        Text(
                                            text = metaLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(onClick = { onFreeSlot(installId) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Free device slot $installId",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", style = MaterialTheme.typography.labelMedium)
                }
                if (record.maxDevices > 0) {
                    OutlinedButton(
                        onClick = onDecrementMax,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_dec_dev_${record.id}"),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Reduce 1 Device", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("1 Dev", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onIncrementMax,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_inc_dev_${record.id}"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add 1 Device", modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("1 Dev", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (hasCustomPanel) {
                    Button(
                        onClick = onOpenControlPanel,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_control_panel_${record.id}"),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Control Panel", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onOpenControlPanel,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_control_panel_${record.id}"),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Control Panel", style = MaterialTheme.typography.labelMedium)
                    }
                }
                FilledTonalButton(
                    onClick = onToggleStatus,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (record.isRevoked) "Activate" else "Revoke", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete code", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

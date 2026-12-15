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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.data.CLINIC_FEATURE_CATALOG
import com.example.admin.data.LicensePlan
import com.example.admin.data.SubscriptionCodeControlConfig
import com.example.admin.data.SubscriptionCodeRecord
import com.example.admin.data.parseClinicFeatureFlags
import com.example.admin.data.parseSubscriptionCodeControlJson
import com.example.admin.data.parseSubscriptionDeviceLogs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DAY_MS = 24L * 60L * 60L * 1000L

@Composable
fun CodeControlPanelDialog(
    record: SubscriptionCodeRecord,
    onDismiss: () -> Unit,
    onFreeSlot: (String) -> Unit,
    onFreeAllSlots: () -> Unit,
    onSave: (
        label: String,
        maxDevices: Int,
        active: Boolean,
        featureFlags: Map<String, Boolean>,
        controlConfig: SubscriptionCodeControlConfig,
        onComplete: () -> Unit,
    ) -> Unit,
    onNotify: (String) -> Unit,
) {
    val initialCtrl = remember(record.id, record.controlJson) {
        parseSubscriptionCodeControlJson(record.controlJson)
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var label by remember(record.id) { mutableStateOf(record.label) }
    var isActive by remember(record.id) { mutableStateOf(!record.isRevoked) }
    var maxDevices by remember(record.id) { mutableIntStateOf(record.maxDevices.coerceAtLeast(1)) }
    var maxDevicesText by remember(record.id) { mutableStateOf(record.maxDevices.coerceAtLeast(1).toString()) }

    var overrideExpiresAtMs by remember(record.id) { mutableLongStateOf(initialCtrl.overrideExpiresAtMs) }
    var superAdminEnabled by remember(record.id) { mutableStateOf(initialCtrl.superAdminEnabled) }
    var appName by remember(record.id) { mutableStateOf(initialCtrl.appName) }
    var clinicName by remember(record.id) { mutableStateOf(initialCtrl.clinicName) }
    var doctorName by remember(record.id) { mutableStateOf(initialCtrl.doctorName) }
    var qualification by remember(record.id) { mutableStateOf(initialCtrl.qualification) }
    var registrationNo by remember(record.id) { mutableStateOf(initialCtrl.registrationNo) }
    var contactNumber by remember(record.id) { mutableStateOf(initialCtrl.contactNumber) }
    var address by remember(record.id) { mutableStateOf(initialCtrl.address) }
    var codeNoticeActive by remember(record.id) { mutableStateOf(initialCtrl.codeNoticeActive) }
    var codeNoticeTitle by remember(record.id) { mutableStateOf(initialCtrl.codeNoticeTitle) }
    var codeNoticeMessage by remember(record.id) { mutableStateOf(initialCtrl.codeNoticeMessage) }

    var featureFlags by remember(record.id, record.featuresJson) {
        mutableStateOf(parseClinicFeatureFlags(record.featuresJson))
    }
    var featureSearch by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val planName = LicensePlan.fromCode(record.planCode)?.displayName ?: record.planCode
    val logs = remember(record.devicesJson) { parseSubscriptionDeviceLogs(record.devicesJson) }
    val logMap = remember(logs) { logs.associateBy { it.installId } }
    val activeIds = record.activeInstallIds
    val featOnCount = featureFlags.values.count { it }
    val featTotalCount = CLINIC_FEATURE_CATALOG.size
    val categories = remember { CLINIC_FEATURE_CATALOG.map { it.category }.distinct() }

    val filteredCatalog = remember(featureSearch) {
        val q = featureSearch.trim().lowercase(Locale.US)
        if (q.isBlank()) CLINIC_FEATURE_CATALOG
        else CLINIC_FEATURE_CATALOG.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.subtitle.lowercase(Locale.US).contains(q) ||
                it.category.lowercase(Locale.US).contains(q)
        }
    }

    val now = System.currentTimeMillis()
    val validitySummary = remember(overrideExpiresAtMs, planName) {
        when {
            overrideExpiresAtMs <= 0L -> "Default ($planName duration from activation)"
            overrideExpiresAtMs <= now -> "Force Locked / Expired (${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(overrideExpiresAtMs))})"
            overrideExpiresAtMs > now + 36500L * DAY_MS -> "Remote Override: Lifetime Unlimited"
            else -> "Remote Override: Valid until ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(overrideExpiresAtMs))}"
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
                .widthIn(max = 700.dp)
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .heightIn(max = 820.dp)
                .testTag("admin_code_control_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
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
                                text = "${label.ifBlank { planName }} · Code Control",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${record.fullCode} · ${activeIds.size}/$maxDevices Dev · $featOnCount/$featTotalCount ON",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("admin_code_control_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Code Control Panel")
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Controls & Devices") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Features ($featOnCount/$featTotalCount)") },
                    )
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 1. Status, Label & Device Limit
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isActive) "Code Status: ACTIVE" else "Code Status: REVOKED",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    )
                                    Switch(
                                        checked = isActive,
                                        onCheckedChange = { isActive = it },
                                        modifier = Modifier.testTag("admin_code_control_status_switch"),
                                    )
                                }

                                OutlinedTextField(
                                    value = label,
                                    onValueChange = { label = it.take(120) },
                                    label = { Text("Code Label / Clinic Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Text(
                                    text = "Max Device Limit (${activeIds.size} active slots occupied)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (maxDevices <= 1) {
                                                onNotify("Minimum 1 Device limit required.")
                                            } else if (maxDevices - 1 < activeIds.size) {
                                                onNotify("Already ${activeIds.size} slots active. Free a slot first.")
                                            } else {
                                                maxDevices -= 1
                                                maxDevicesText = maxDevices.toString()
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_control_dev_minus"),
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease limit", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("-1")
                                    }
                                    OutlinedTextField(
                                        value = maxDevicesText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(3)
                                            maxDevicesText = digits
                                            val parsed = (digits.toIntOrNull() ?: 1).coerceIn(activeIds.size.coerceAtLeast(1), 999)
                                            maxDevices = parsed
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            maxDevices = (maxDevices + 1).coerceAtMost(999)
                                            maxDevicesText = maxDevices.toString()
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_code_control_dev_plus"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase limit", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+1")
                                    }
                                }
                            }
                        }

                        // 2. Active Device Slots
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        text = "Active Device Slots (${activeIds.size}/$maxDevices)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (activeIds.isNotEmpty()) {
                                        TextButton(onClick = onFreeAllSlots) {
                                            Text("Free All Slots", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                if (activeIds.isEmpty()) {
                                    Text(
                                        text = "No devices occupying slots right now.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    activeIds.forEach { instId ->
                                        val meta = logMap[instId]
                                        val metaLabel = listOfNotNull(
                                            meta?.platform?.takeIf { it.isNotBlank() },
                                            meta?.email?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(instId, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                                    if (metaLabel.isNotBlank()) {
                                                        Text(metaLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                                TextButton(onClick = { onFreeSlot(instId) }) {
                                                    Text("Free", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Remote Validity Override
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Remote Validity Override",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = validitySummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterChip(
                                        selected = overrideExpiresAtMs <= 0L,
                                        onClick = { overrideExpiresAtMs = 0L },
                                        label = { Text("Default") },
                                    )
                                    listOf(
                                        7L to "+7d",
                                        30L to "+1M",
                                        90L to "+3M",
                                        365L to "+1Y",
                                        365_000L to "Lifetime",
                                    ).forEach { (days, chipLabel) ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { overrideExpiresAtMs = System.currentTimeMillis() + days * DAY_MS },
                                            label = { Text(chipLabel) },
                                        )
                                    }
                                    FilterChip(
                                        selected = overrideExpiresAtMs in 1..now,
                                        onClick = { overrideExpiresAtMs = System.currentTimeMillis() - 60_000L },
                                        label = { Text("Expire / Lock") },
                                    )
                                }
                            }
                        }

                        // 4. Super Admin & Clinic Header Overrides
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        text = "Allow Customer Super Admin",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Switch(
                                        checked = superAdminEnabled,
                                        onCheckedChange = { superAdminEnabled = it },
                                    )
                                }
                                OutlinedTextField(value = appName, onValueChange = { appName = it.take(60) }, label = { Text("Override App Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = clinicName, onValueChange = { clinicName = it.take(160) }, label = { Text("Override Clinic Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = doctorName, onValueChange = { doctorName = it.take(120) }, label = { Text("Override Doctor Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = qualification, onValueChange = { qualification = it.take(160) }, label = { Text("Override Qualification (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = registrationNo, onValueChange = { registrationNo = it.take(80) }, label = { Text("Override Reg No (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = contactNumber, onValueChange = { contactNumber = it.take(40) }, label = { Text("Override Phone (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = address, onValueChange = { address = it.take(300) }, label = { Text("Override Address (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        // 5. Per-Code Notice Banner
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        text = "Per-Code Notice Banner",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Switch(
                                        checked = codeNoticeActive,
                                        onCheckedChange = { codeNoticeActive = it },
                                    )
                                }
                                OutlinedTextField(
                                    value = codeNoticeTitle,
                                    onValueChange = { codeNoticeTitle = it.take(120) },
                                    label = { Text("Notice Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = codeNoticeMessage,
                                    onValueChange = { codeNoticeMessage = it.take(600) },
                                    label = { Text("Message shown only for this code") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else {
                    // Tab 1: 27-Feature Control for this code
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { featureFlags = CLINIC_FEATURE_CATALOG.associate { it.key to true } },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) { Text("Enable All", style = MaterialTheme.typography.labelMedium) }

                            OutlinedButton(
                                onClick = {
                                    val basicOn = setOf(
                                        "lab_tests", "safety_alerts", "hindi_convert",
                                        "protocol_templates", "billing_fees", "whatsapp_share",
                                        "print_modes", "saved_records", "backup_export", "clinic_settings",
                                    )
                                    featureFlags = CLINIC_FEATURE_CATALOG.associate { it.key to (it.key in basicOn) }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) { Text("Basic OPD", style = MaterialTheme.typography.labelMedium) }

                            OutlinedButton(
                                onClick = {
                                    val dentalOff = setOf("body_map", "pediatric_calc", "demo_link")
                                    featureFlags = CLINIC_FEATURE_CATALOG.associate { it.key to (it.key !in dentalOff) }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) { Text("Dental Pro", style = MaterialTheme.typography.labelMedium) }

                            OutlinedButton(
                                onClick = { featureFlags = CLINIC_FEATURE_CATALOG.associate { it.key to false } },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) { Text("Disable All", style = MaterialTheme.typography.labelMedium) }
                        }

                        OutlinedTextField(
                            value = featureSearch,
                            onValueChange = { featureSearch = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = { Text("Filter features...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        categories.forEach { category ->
                            val itemsInCat = filteredCatalog.filter { it.category == category }
                            if (itemsInCat.isNotEmpty()) {
                                val catOn = itemsInCat.count { featureFlags[it.key] != false }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "$category ($catOn/${itemsInCat.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    val next = featureFlags.toMutableMap()
                                                    itemsInCat.forEach { next[it.key] = true }
                                                    featureFlags = next
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                            ) { Text("All ON", style = MaterialTheme.typography.labelSmall) }
                                            TextButton(
                                                onClick = {
                                                    val next = featureFlags.toMutableMap()
                                                    itemsInCat.forEach { next[it.key] = false }
                                                    featureFlags = next
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                            ) { Text("All OFF", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }

                                    itemsInCat.forEach { def ->
                                        val isOn = featureFlags[def.key] != false
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isOn) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isOn) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                    Text(def.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                    Text(def.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Switch(
                                                    checked = isOn,
                                                    onCheckedChange = { checked ->
                                                        val next = featureFlags.toMutableMap()
                                                        next[def.key] = checked
                                                        featureFlags = next
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            isSaving = true
                            val safeMax = maxDevices.coerceIn(activeIds.size.coerceAtLeast(1), 999)
                            onSave(
                                label,
                                safeMax,
                                isActive,
                                featureFlags,
                                SubscriptionCodeControlConfig(
                                    overrideExpiresAtMs = overrideExpiresAtMs,
                                    superAdminEnabled = superAdminEnabled,
                                    appName = appName,
                                    clinicName = clinicName,
                                    doctorName = doctorName,
                                    qualification = qualification,
                                    registrationNo = registrationNo,
                                    contactNumber = contactNumber,
                                    address = address,
                                    codeNoticeActive = codeNoticeActive,
                                    codeNoticeTitle = codeNoticeTitle,
                                    codeNoticeMessage = codeNoticeMessage,
                                ),
                            ) {
                                isSaving = false
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_code_control_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Save Code Control", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

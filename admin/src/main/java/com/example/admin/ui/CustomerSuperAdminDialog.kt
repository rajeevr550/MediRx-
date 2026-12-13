package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.data.ClinicSeat
import com.example.admin.data.CustomerSuperAdminConfig
import com.example.admin.data.SuperAdminMedicineItem
import com.example.admin.data.encodeCustomerMastersJson
import com.example.admin.data.parseCustomerMastersJson
import java.text.SimpleDateFormat
import java.util.Locale

private enum class SuperAdminMasterTab(val label: String) {
    LABS("Lab Tests"),
    COMPLAINTS("Complaints"),
    FEES("Fees ₹"),
    MEDICINES("Medicines"),
}

@Composable
fun CustomerSuperAdminDialog(
    seat: ClinicSeat,
    initialConfig: CustomerSuperAdminConfig?,
    onDismiss: () -> Unit,
    onSave: (CustomerSuperAdminConfig, onComplete: () -> Unit) -> Unit,
) {
    val parsedInitial = remember(seat.id, initialConfig?.mastersJson, initialConfig?.dietsCount, initialConfig?.templatesCount) {
        parseCustomerMastersJson(
            mastersJson = initialConfig?.mastersJson.orEmpty(),
            existingDietsCount = initialConfig?.dietsCount ?: 0,
            existingTemplatesCount = initialConfig?.templatesCount ?: 0,
        )
    }

    var superAdminEnabled by remember(seat.id, initialConfig?.superAdminEnabled) {
        mutableStateOf(initialConfig?.superAdminEnabled ?: true)
    }
    var appName by remember(seat.id, initialConfig?.appName) {
        mutableStateOf(initialConfig?.appName?.ifBlank { "MediRx Pro" } ?: "MediRx Pro")
    }
    var clinicName by remember(seat.id, initialConfig?.clinicName, seat.clinicName) {
        mutableStateOf(initialConfig?.clinicName?.ifBlank { seat.clinicName } ?: seat.clinicName)
    }
    var doctorName by remember(seat.id, initialConfig?.doctorName, seat.customerName) {
        mutableStateOf(initialConfig?.doctorName?.ifBlank { seat.customerName } ?: seat.customerName)
    }
    var qualification by remember(seat.id, initialConfig?.qualification) {
        mutableStateOf(initialConfig?.qualification.orEmpty())
    }
    var registrationNo by remember(seat.id, initialConfig?.registrationNo) {
        mutableStateOf(initialConfig?.registrationNo.orEmpty())
    }
    var contactNumber by remember(seat.id, initialConfig?.contactNumber, seat.phone) {
        mutableStateOf(initialConfig?.contactNumber?.ifBlank { seat.phone } ?: seat.phone)
    }
    var address by remember(seat.id, initialConfig?.address) {
        mutableStateOf(initialConfig?.address.orEmpty())
    }

    var labTests by remember(seat.id, parsedInitial) { mutableStateOf(parsedInitial.labTests) }
    var quickComplaints by remember(seat.id, parsedInitial) { mutableStateOf(parsedInitial.quickComplaints) }
    var feePresets by remember(seat.id, parsedInitial) { mutableStateOf(parsedInitial.feePresets) }
    var savedMedicines by remember(seat.id, parsedInitial) { mutableStateOf(parsedInitial.savedMedicines) }

    var activeTab by remember { mutableStateOf(SuperAdminMasterTab.LABS) }
    var newLabInput by remember { mutableStateOf("") }
    var newComplaintInput by remember { mutableStateOf("") }
    var newFeeInput by remember { mutableStateOf("") }
    var medNameInput by remember { mutableStateOf("") }
    var medDoseInput by remember { mutableStateOf("1-0-1 (BD)") }
    var medTimingInput by remember { mutableStateOf("After Food") }
    var medDurationInput by remember { mutableStateOf("5 Days") }
    var medHindiInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val updatedText = remember(initialConfig?.updatedAt, initialConfig?.updatedBy) {
        val ts = initialConfig?.updatedAt?.toDate()
        val by = initialConfig?.updatedBy?.ifBlank { "owner" } ?: "not synced"
        if (ts != null) {
            "Last synced ($by): ${SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(ts)}"
        } else {
            "Not synced by customer yet — saving pushes your settings immediately"
        }
    }

    val totalPatients = initialConfig?.totalPatients ?: 0
    val todayVisits = initialConfig?.todayVisits ?: 0
    val totalFees = initialConfig?.totalFees ?: 0.0
    val templatesCount = parsedInitial.templatesCount
    val dietsCount = parsedInitial.dietsCount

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
                .heightIn(max = 780.dp)
                .testTag("admin_customer_superadmin_dialog"),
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
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(8.dp).size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${seat.clinicName.ifBlank { "Clinic" }} · Super Admin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${seat.customerEmail} · $updatedText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("admin_csa_close_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Super Admin dialog")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // KPI Summary
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth >= 520.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SuperAdminKpiBox("Patients / Rx", "$totalPatients", Modifier.weight(1f))
                                SuperAdminKpiBox("Today Visits", "$todayVisits", Modifier.weight(1f))
                                SuperAdminKpiBox("Total Fees", "₹${totalFees.toInt()}", Modifier.weight(1f))
                                SuperAdminKpiBox("Tpl / Diet", "$templatesCount / $dietsCount", Modifier.weight(1f))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SuperAdminKpiBox("Patients / Rx", "$totalPatients", Modifier.weight(1f))
                                    SuperAdminKpiBox("Today Visits", "$todayVisits", Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SuperAdminKpiBox("Total Fees", "₹${totalFees.toInt()}", Modifier.weight(1f))
                                    SuperAdminKpiBox("Tpl / Diet", "$templatesCount / $dietsCount", Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Super Admin Access Toggle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (superAdminEnabled) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Allow Customer Super Admin Access",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Disable to hide the Super Admin panel from this customer's Android app and web browser.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = superAdminEnabled,
                                onCheckedChange = { superAdminEnabled = it },
                                modifier = Modifier.testTag("admin_csa_enabled_switch"),
                            )
                        }
                    }

                    // Branding & Letterhead Fields
                    Text(
                        text = "App Branding & Clinic Letterhead",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it.take(60) },
                        label = { Text("App Name (Branding)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_csa_app_name_input"),
                    )
                    OutlinedTextField(
                        value = clinicName,
                        onValueChange = { clinicName = it.take(160) },
                        label = { Text("Clinic / Hospital Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_csa_clinic_name_input"),
                    )
                    OutlinedTextField(
                        value = doctorName,
                        onValueChange = { doctorName = it.take(120) },
                        label = { Text("Doctor Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_csa_doctor_name_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = qualification,
                            onValueChange = { qualification = it.take(160) },
                            label = { Text("Qualification") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = registrationNo,
                            onValueChange = { registrationNo = it.take(80) },
                            label = { Text("Reg. No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = contactNumber,
                        onValueChange = { contactNumber = it.take(40) },
                        label = { Text("Contact Phone / WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it.take(300) },
                        label = { Text("Clinic Address") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Master Catalogs Section
                    Text(
                        text = "Customer Master Catalogs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SuperAdminMasterTab.entries.forEach { tab ->
                            val count = when (tab) {
                                SuperAdminMasterTab.LABS -> labTests.size
                                SuperAdminMasterTab.COMPLAINTS -> quickComplaints.size
                                SuperAdminMasterTab.FEES -> feePresets.size
                                SuperAdminMasterTab.MEDICINES -> savedMedicines.size
                            }
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text("${tab.label} ($count)") },
                                modifier = Modifier.testTag("admin_csa_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }

                    when (activeTab) {
                        SuperAdminMasterTab.LABS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newLabInput,
                                    onValueChange = { newLabInput = it },
                                    label = { Text("Add Lab Test (e.g. CBC, HbA1c)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = newLabInput.trim()
                                        if (clean.isNotEmpty() && labTests.none { it.equals(clean, ignoreCase = true) }) {
                                            labTests = listOf(clean) + labTests
                                            newLabInput = ""
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                            MasterStringList(
                                items = labTests,
                                emptyMessage = "No synced lab tests yet. Add one above to push to this customer.",
                                onRemove = { idx ->
                                    labTests = labTests.filterIndexed { i, _ -> i != idx }
                                },
                            )
                        }

                        SuperAdminMasterTab.COMPLAINTS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newComplaintInput,
                                    onValueChange = { newComplaintInput = it },
                                    label = { Text("Add Quick Complaint (e.g. Fever)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val clean = newComplaintInput.trim()
                                        if (clean.isNotEmpty() && quickComplaints.none { it.equals(clean, ignoreCase = true) }) {
                                            quickComplaints = listOf(clean) + quickComplaints
                                            newComplaintInput = ""
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                            MasterStringList(
                                items = quickComplaints,
                                emptyMessage = "No synced complaints yet.",
                                onRemove = { idx ->
                                    quickComplaints = quickComplaints.filterIndexed { i, _ -> i != idx }
                                },
                            )
                        }

                        SuperAdminMasterTab.FEES -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newFeeInput,
                                    onValueChange = { newFeeInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Add Fee Preset ₹ (e.g. 300)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val fee = newFeeInput.trim().toIntOrNull()
                                        if (fee != null && fee >= 0 && fee !in feePresets) {
                                            feePresets = (feePresets + fee).sorted()
                                            newFeeInput = ""
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                            MasterStringList(
                                items = feePresets.map { "₹$it" },
                                emptyMessage = "No synced fee presets yet.",
                                onRemove = { idx ->
                                    feePresets = feePresets.filterIndexed { i, _ -> i != idx }
                                },
                            )
                        }

                        SuperAdminMasterTab.MEDICINES -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = medNameInput,
                                        onValueChange = { medNameInput = it },
                                        label = { Text("Medicine Full Name *") },
                                        placeholder = { Text("Tab. Azithromycin 500mg") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = medDoseInput,
                                            onValueChange = { medDoseInput = it },
                                            label = { Text("Dose") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = medTimingInput,
                                            onValueChange = { medTimingInput = it },
                                            label = { Text("Timing") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = medDurationInput,
                                            onValueChange = { medDurationInput = it },
                                            label = { Text("Duration") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = medHindiInput,
                                            onValueChange = { medHindiInput = it },
                                            label = { Text("Hindi Note") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val cleanName = medNameInput.trim()
                                            if (cleanName.length >= 2) {
                                                val item = SuperAdminMedicineItem(
                                                    fullName = cleanName,
                                                    dose = medDoseInput.trim().ifBlank { "1-0-1 (BD)" },
                                                    timing = medTimingInput.trim().ifBlank { "After Food" },
                                                    dur = medDurationInput.trim().ifBlank { "5 Days" },
                                                    hindi = medHindiInput.trim(),
                                                )
                                                savedMedicines = listOf(item) + savedMedicines.filterNot {
                                                    it.fullName.equals(cleanName, ignoreCase = true)
                                                }
                                                medNameInput = ""
                                                medHindiInput = ""
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Medicine to Customer Catalog")
                                    }
                                }
                            }

                            if (savedMedicines.isEmpty()) {
                                Text(
                                    text = "No saved medicines synced yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    savedMedicines.forEachIndexed { idx, med ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = med.fullName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = listOf(med.dose, med.timing, med.dur, med.hindi)
                                                            .filter { it.isNotBlank() }
                                                            .joinToString(" · "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        savedMedicines = savedMedicines.filterIndexed { i, _ -> i != idx }
                                                    },
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Delete,
                                                        contentDescription = "Remove ${med.fullName}",
                                                        tint = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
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
                            val nextParsed = parsedInitial.copy(
                                labTests = labTests,
                                quickComplaints = quickComplaints,
                                feePresets = feePresets,
                                savedMedicines = savedMedicines,
                            )
                            val updatedMastersJson = encodeCustomerMastersJson(nextParsed)
                            val nextConfig = (initialConfig ?: CustomerSuperAdminConfig(
                                id = seat.id,
                                seatId = seat.id,
                                customerEmail = seat.customerEmail,
                            )).copy(
                                seatId = seat.id,
                                customerEmail = seat.customerEmail,
                                superAdminEnabled = superAdminEnabled,
                                appName = appName.trim().ifBlank { "MediRx Pro" }.take(60),
                                clinicName = clinicName.trim().take(160),
                                doctorName = doctorName.trim().take(120),
                                qualification = qualification.trim().take(160),
                                registrationNo = registrationNo.trim().take(80),
                                contactNumber = contactNumber.trim().take(40),
                                address = address.trim().take(300),
                                totalPatients = totalPatients,
                                todayVisits = todayVisits,
                                totalFees = totalFees,
                                medicinesCount = savedMedicines.size,
                                templatesCount = templatesCount,
                                dietsCount = dietsCount,
                                labsCount = labTests.size,
                                complaintsCount = quickComplaints.size,
                                feesCount = feePresets.size,
                                mastersJson = updatedMastersJson,
                                updatedBy = "owner",
                            )
                            onSave(nextConfig) {
                                isSaving = false
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_csa_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Save & Push", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SuperAdminKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MasterStringList(
    items: List<String>,
    emptyMessage: String,
    onRemove: (Int) -> Unit,
) {
    if (items.isEmpty()) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { idx, value ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRemove(idx) }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove $value",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

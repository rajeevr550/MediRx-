package com.example.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.data.AdminSeatFilter
import com.example.admin.data.AdminSeatsUiState
import com.example.admin.data.CUSTOMER_WEB_URL
import com.example.admin.data.ClinicSeat
import com.example.admin.data.CustomerSuperAdminConfig
import com.example.admin.data.LicensePlan
import com.example.admin.data.WorkspaceInspectorState
import com.example.admin.data.countEnabledFeatures
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerSeatsScreen(
    seatsState: AdminSeatsUiState,
    superAdminBySeatId: Map<String, CustomerSuperAdminConfig>,
    searchQuery: String,
    selectedFilter: AdminSeatFilter,
    workspaceInspector: WorkspaceInspectorState,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (AdminSeatFilter) -> Unit,
    onSaveSeat: (
        existing: ClinicSeat?,
        email: String,
        name: String,
        clinicName: String,
        phone: String,
        planCode: String,
        status: String,
        expiresAtMillis: Long,
        notes: String,
        onComplete: (Boolean) -> Unit,
    ) -> Unit,
    onExtendSeat: (ClinicSeat, LicensePlan) -> Unit,
    onToggleSeatStatus: (ClinicSeat) -> Unit,
    onDeleteSeat: (ClinicSeat) -> Unit,
    onInspectWorkspace: (ClinicSeat) -> Unit,
    onOpenCustomerSuperAdmin: (ClinicSeat) -> Unit,
    onOpenSeatFeatures: (ClinicSeat) -> Unit,
    onCloseInspector: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showEditor by remember { mutableStateOf(false) }
    var editingSeat by remember { mutableStateOf<ClinicSeat?>(null) }
    var deleteCandidate by remember { mutableStateOf<ClinicSeat?>(null) }

    val now = System.currentTimeMillis()
    val allSeats = (seatsState as? AdminSeatsUiState.Success)?.seats ?: emptyList()
    val activeCount = allSeats.count { it.isActiveAndValid(now) }
    val expiredCount = allSeats.count { !it.isSuspended && it.isExpired(now) }
    val lifetimeCount = allSeats.count { !it.isSuspended && it.isLifetime }

    val filteredSeats = remember(allSeats, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        allSeats.filter { seat ->
            val matchesFilter = when (selectedFilter) {
                AdminSeatFilter.ALL -> true
                AdminSeatFilter.ACTIVE -> seat.isActiveAndValid(now)
                AdminSeatFilter.EXPIRED -> !seat.isSuspended && seat.isExpired(now)
                AdminSeatFilter.SUSPENDED -> seat.isSuspended
            }
            val matchesQuery = q.isBlank() ||
                seat.clinicName.lowercase(Locale.US).contains(q) ||
                seat.customerName.lowercase(Locale.US).contains(q) ||
                seat.customerEmail.lowercase(Locale.US).contains(q) ||
                seat.phone.lowercase(Locale.US).contains(q)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clinic License Directory",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Real-time sync with $CUSTOMER_WEB_URL & MediRx Pro App",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            editingSeat = null
                            showEditor = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_add_customer_seat_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Clinic", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SeatKpiTile("Total", "${allSeats.size}", Modifier.weight(1f))
                    SeatKpiTile("Active", "$activeCount", Modifier.weight(1f))
                    SeatKpiTile("Locked", "$expiredCount", Modifier.weight(1f))
                    SeatKpiTile("Lifetime", "$lifetimeCount", Modifier.weight(1f))
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Search clinic, doctor, email or phone...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_search_seats_input"),
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(AdminSeatFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("admin_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            when (seatsState) {
                AdminSeatsUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is AdminSeatsUiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = seatsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                is AdminSeatsUiState.Success -> {
                    if (filteredSeats.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (allSeats.isEmpty()) "No Customer Clinics Added Yet" else "No Matching Clinics",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Tap '+ Add Clinic' and enter a clinic's Gmail address. Once added, they can log into MediRx Pro Web or Android immediately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredSeats, key = { it.id }) { seat ->
                            ClinicSeatCard(
                                seat = seat,
                                superAdminConfig = superAdminBySeatId[seat.id],
                                onEdit = {
                                    editingSeat = seat
                                    showEditor = true
                                },
                                onExtend = { plan -> onExtendSeat(seat, plan) },
                                onToggleStatus = { onToggleSeatStatus(seat) },
                                onInspectBackup = { onInspectWorkspace(seat) },
                                onOpenSuperAdmin = { onOpenCustomerSuperAdmin(seat) },
                                onOpenFeatures = { onOpenSeatFeatures(seat) },
                                onCopyInvite = {
                                    val msg = buildString {
                                        append("Namaste ${seat.customerName.ifBlank { seat.clinicName }},\n")
                                        append("Aapka MediRx Pro Cloud account activate ho gaya hai!\n")
                                        append("Web Browser Link: $CUSTOMER_WEB_URL\n")
                                        append("Google Login Email: ${seat.customerEmail}\n")
                                        append("Active Plan: ${LicensePlan.fromCode(seat.planCode)?.displayName ?: seat.planCode}")
                                    }
                                    clipboard.setText(AnnotatedString(msg))
                                    onNotify("Copied invite for ${seat.clinicName}!")
                                },
                                onDelete = { deleteCandidate = seat },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ClinicSeatEditorDialog(
            initialSeat = editingSeat,
            onDismiss = { showEditor = false },
            onSave = { email, name, clinic, phone, planCode, status, expiresAt, notes ->
                onSaveSeat(editingSeat, email, name, clinic, phone, planCode, status, expiresAt, notes) { ok ->
                    if (ok) {
                        showEditor = false
                        editingSeat = null
                    }
                }
            },
        )
    }

    val pendingDelete = deleteCandidate
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Remove Clinic License?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove cloud access for ${pendingDelete.clinicName} (${pendingDelete.customerEmail})? Their saved cloud backup remains untouched unless separately deleted.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSeat(pendingDelete)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidate = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }

    if (workspaceInspector !is WorkspaceInspectorState.Closed) {
        WorkspaceInspectorDialog(
            state = workspaceInspector,
            onDismiss = onCloseInspector,
            onCopyJson = { json ->
                clipboard.setText(AnnotatedString(json))
                onNotify("Copied clinic cloud backup JSON to clipboard!")
            },
        )
    }
}

@Composable
private fun SeatKpiTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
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
            )
        }
    }
}

@Composable
private fun ClinicSeatCard(
    seat: ClinicSeat,
    superAdminConfig: CustomerSuperAdminConfig?,
    onEdit: () -> Unit,
    onExtend: (LicensePlan) -> Unit,
    onToggleStatus: () -> Unit,
    onInspectBackup: () -> Unit,
    onOpenSuperAdmin: () -> Unit,
    onOpenFeatures: () -> Unit,
    onCopyInvite: () -> Unit,
    onDelete: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val isActive = seat.isActiveAndValid(now)
    val statusText = when {
        seat.isSuspended -> "SUSPENDED"
        seat.isExpired(now) -> "EXPIRED / LOCKED"
        seat.isLifetime -> "LIFETIME PRO"
        else -> "ACTIVE · ${seat.remainingDays(now)}d left"
    }
    val expiryFormatted = remember(seat.expiresAtMillis, seat.isLifetime) {
        if (seat.isLifetime) "Never (Lifetime)"
        else if (seat.expiresAtMillis <= 0L) "Not set"
        else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(seat.expiresAtMillis))
    }
    val lastLoginFormatted = remember(seat.lastLoginAtMillis) {
        if (seat.lastLoginAtMillis <= 0L) "Never logged in"
        else SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(seat.lastLoginAtMillis))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_seat_card_${seat.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = seat.clinicName.ifBlank { "MediRx Clinic" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = listOf(seat.customerName, seat.phone).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = seat.customerEmail,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            val platformLabel = seat.lastDevicePlatform.ifBlank { "—" }.uppercase(Locale.US)
            Text(
                text = "Plan: ${LicensePlan.fromCode(seat.planCode)?.displayName ?: seat.planCode} · Expires: $expiryFormatted · Device: $platformLabel · Seen: $lastLoginFormatted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (seat.notes.isNotBlank()) {
                Text(
                    text = "Notes: ${seat.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Customer-wise live Super Admin summary strip
            val saEnabled = superAdminConfig?.superAdminEnabled ?: true
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (superAdminConfig != null) {
                            "${superAdminConfig.totalPatients} Rx · Today ${superAdminConfig.todayVisits} · ₹${superAdminConfig.totalFees.toInt()} · ${superAdminConfig.medicinesCount} Meds · ${superAdminConfig.labsCount} Labs"
                        } else {
                            "Super Admin: Awaiting first customer sync"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (saEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                    ) {
                        Text(
                            text = if (saEnabled) "Super Admin: ON" else "Super Admin: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (saEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = { onExtend(LicensePlan.TRIAL) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("+7d", style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = { onExtend(LicensePlan.MONTHLY_1M) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("+1M", style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = { onExtend(LicensePlan.YEARLY_1Y) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("+1Y", style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = { onExtend(LicensePlan.LIFETIME) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Lifetime", style = MaterialTheme.typography.labelMedium) }
                FilledTonalButton(
                    onClick = onToggleStatus,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (seat.isSuspended) "Activate" else "Suspend", style = MaterialTheme.typography.labelMedium)
                }
            }

            val (enabledFeatCount, totalFeatCount) = remember(seat.featuresJson) {
                countEnabledFeatures(seat.featuresJson)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onOpenFeatures,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_seat_features_${seat.id}"),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Features ($enabledFeatCount/$totalFeatCount)")
                    }
                    FilledTonalButton(
                        onClick = onOpenSuperAdmin,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_seat_superadmin_${seat.id}"),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Super Admin")
                    }
                    TextButton(
                        onClick = onCopyInvite,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Invite")
                    }
                    TextButton(
                        onClick = onInspectBackup,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Backup")
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit seat")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete seat", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClinicSeatEditorDialog(
    initialSeat: ClinicSeat?,
    onDismiss: () -> Unit,
    onSave: (
        email: String,
        name: String,
        clinicName: String,
        phone: String,
        planCode: String,
        status: String,
        expiresAtMillis: Long,
        notes: String,
    ) -> Unit,
) {
    val now = System.currentTimeMillis()
    var email by remember(initialSeat) { mutableStateOf(initialSeat?.customerEmail.orEmpty()) }
    var name by remember(initialSeat) { mutableStateOf(initialSeat?.customerName.orEmpty()) }
    var clinic by remember(initialSeat) { mutableStateOf(initialSeat?.clinicName.orEmpty()) }
    var phone by remember(initialSeat) { mutableStateOf(initialSeat?.phone.orEmpty()) }
    var plan by remember(initialSeat) {
        mutableStateOf(LicensePlan.fromCode(initialSeat?.planCode.orEmpty()) ?: LicensePlan.TRIAL)
    }
    var statusActive by remember(initialSeat) { mutableStateOf(initialSeat?.isSuspended != true) }
    var notes by remember(initialSeat) { mutableStateOf(initialSeat?.notes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSeat == null) "Add Cloud Customer Clinic" else "Edit Clinic License",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; validationError = null },
                    label = { Text("Customer Google Email *") },
                    placeholder = { Text("doctor.clinic@gmail.com") },
                    enabled = initialSeat == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_seat_email_input"),
                )
                OutlinedTextField(
                    value = clinic,
                    onValueChange = { clinic = it },
                    label = { Text("Clinic / Hospital Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_seat_clinic_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Doctor Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_seat_doctor_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("WhatsApp / Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Select Subscription Plan", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LicensePlan.entries.forEach { p ->
                        FilterChip(
                            selected = plan == p,
                            onClick = { plan = p },
                            label = { Text(p.shortChip) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = statusActive,
                        onClick = { statusActive = true },
                        label = { Text("Active") },
                    )
                    FilterChip(
                        selected = !statusActive,
                        onClick = { statusActive = false },
                        label = { Text("Suspended") },
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Owner Notes (Payment / City)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = email.trim().lowercase(Locale.US)
                    if (!clean.contains("@")) {
                        validationError = "Enter a valid Gmail address."
                        return@Button
                    }
                    val expiresAt = if (initialSeat != null && initialSeat.planCode == plan.code && initialSeat.expiresAtMillis > now) {
                        initialSeat.expiresAtMillis
                    } else {
                        now + plan.durationDays.toLong() * 24L * 60L * 60L * 1000L
                    }
                    onSave(
                        clean,
                        name,
                        clinic,
                        phone,
                        plan.code,
                        if (statusActive) "active" else "suspended",
                        expiresAt,
                        notes,
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_seat_save_button"),
            ) {
                Text("Save Seat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun WorkspaceInspectorDialog(
    state: WorkspaceInspectorState,
    onDismiss: () -> Unit,
    onCopyJson: (String) -> Unit,
) {
    val seat = when (state) {
        is WorkspaceInspectorState.Loading -> state.seat
        is WorkspaceInspectorState.Loaded -> state.seat
        is WorkspaceInspectorState.Error -> state.seat
        WorkspaceInspectorState.Closed -> return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("${seat.clinicName} · Cloud Backup", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state) {
                    is WorkspaceInspectorState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Loading cloud snapshot...", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    is WorkspaceInspectorState.Error -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    is WorkspaceInspectorState.Loaded -> {
                        val snap = state.snapshot
                        if (snap == null || snap.backupJson.isBlank()) {
                            Text(
                                text = "This clinic has not synced a workspace backup to the cloud yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val updatedText = snap.updatedAt?.toDate()?.let {
                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(it)
                            } ?: "Just now"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Saved Records: ${snap.recordCount} Rx", fontWeight = FontWeight.Bold)
                                    Text("Last Synced: $updatedText", style = MaterialTheme.typography.bodySmall)
                                    Text("Payload Size: ${(snap.backupJson.length / 1024.0).let { "%.1f KB".format(it) }}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                text = snap.backupJson.take(360) + if (snap.backupJson.length > 360) "..." else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    WorkspaceInspectorState.Closed -> Unit
                }
            }
        },
        confirmButton = {
            if (state is WorkspaceInspectorState.Loaded && !state.snapshot?.backupJson.isNullOrBlank()) {
                Button(
                    onClick = { onCopyJson(state.snapshot!!.backupJson) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy JSON")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        },
    )
}

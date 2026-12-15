package com.example.admin.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.admin.data.AdminCloudRepository
import com.example.admin.data.AdminGateState
import com.example.admin.data.AdminNavTab
import com.example.admin.data.AdminSeatFilter
import com.example.admin.data.AdminSeatsUiState
import com.example.admin.data.ClinicSeat
import com.example.admin.data.CloudBroadcastConfig
import com.example.admin.data.CloudRenewalConfig
import com.example.admin.data.CustomerSuperAdminConfig
import com.example.admin.data.LicensePlan
import com.example.admin.data.OfflineLicenseKeyGenerator
import com.example.admin.data.SubscriptionCodeControlConfig
import com.example.admin.data.SubscriptionCodeRecord
import com.example.admin.data.WorkspaceInspectorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "AdminViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val repository: AdminCloudRepository,
    val currentUserId: String,
    currentUserEmail: String,
    currentEmailVerified: Boolean,
) : ViewModel() {

    private val normalizedEmail = currentUserEmail.trim().lowercase(Locale.US)

    private val _gateState = MutableStateFlow<AdminGateState>(
        if (normalizedEmail.isBlank()) {
            AdminGateState.Error("No email found on this Google account.", "")
        } else {
            AdminGateState.Verifying(normalizedEmail)
        }
    )
    val gateState: StateFlow<AdminGateState> = _gateState.asStateFlow()

    private val _activeTab = MutableStateFlow(AdminNavTab.CUSTOMERS)
    val activeTab: StateFlow<AdminNavTab> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _seatFilter = MutableStateFlow(AdminSeatFilter.ALL)
    val seatFilter: StateFlow<AdminSeatFilter> = _seatFilter.asStateFlow()

    private val _workspaceInspector = MutableStateFlow<WorkspaceInspectorState>(WorkspaceInspectorState.Closed)
    val workspaceInspector: StateFlow<WorkspaceInspectorState> = _workspaceInspector.asStateFlow()

    private val _selectedSuperAdminSeat = MutableStateFlow<ClinicSeat?>(null)
    val selectedSuperAdminSeat: StateFlow<ClinicSeat?> = _selectedSuperAdminSeat.asStateFlow()

    private val _selectedFeaturesSeat = MutableStateFlow<ClinicSeat?>(null)
    val selectedFeaturesSeat: StateFlow<ClinicSeat?> = _selectedFeaturesSeat.asStateFlow()

    private val _selectedControlCodeId = MutableStateFlow<String?>(null)
    val selectedControlCodeId: StateFlow<String?> = _selectedControlCodeId.asStateFlow()

    init {
        if (normalizedEmail.isNotBlank()) {
            viewModelScope.launch {
                val allowed = repository.verifyOwnerAccess(
                    uid = currentUserId,
                    email = normalizedEmail,
                    emailVerified = currentEmailVerified,
                )
                _gateState.value = if (allowed) {
                    AdminGateState.Authorized(email = normalizedEmail, uid = currentUserId)
                } else {
                    AdminGateState.AccessDenied(email = normalizedEmail, uid = currentUserId)
                }
            }
        }
    }

    val seatsState: StateFlow<AdminSeatsUiState> = _gateState
        .flatMapLatest { gate ->
            if (gate is AdminGateState.Authorized) {
                repository.observeAllSeats()
                    .map<List<ClinicSeat>, AdminSeatsUiState> { AdminSeatsUiState.Success(it) }
                    .catch { err ->
                        Log.w(TAG, "Failed to observe clinicSeats", err)
                        emit(AdminSeatsUiState.Error(err.localizedMessage ?: "Failed to load clinic seats"))
                    }
            } else {
                flowOf(AdminSeatsUiState.Loading)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AdminSeatsUiState.Loading,
        )

    val superAdminBySeatId: StateFlow<Map<String, CustomerSuperAdminConfig>> = _gateState
        .flatMapLatest { gate ->
            if (gate is AdminGateState.Authorized) {
                repository.observeAllCustomerSuperAdmins()
                    .catch { err ->
                        Log.w(TAG, "Failed to observe customerSuperAdmins", err)
                        emit(emptyMap())
                    }
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap(),
        )

    val subscriptionCodes: StateFlow<List<SubscriptionCodeRecord>> = _gateState
        .flatMapLatest { gate ->
            if (gate is AdminGateState.Authorized) {
                repository.observeSubscriptionCodes()
                    .catch { err ->
                        Log.w(TAG, "Failed to observe subscriptionCodes", err)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    val broadcastConfig: StateFlow<CloudBroadcastConfig> = _gateState
        .flatMapLatest { gate ->
            if (gate is AdminGateState.Authorized) {
                repository.observeBroadcastConfig()
            } else {
                flowOf(CloudBroadcastConfig())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudBroadcastConfig(),
        )

    val renewalConfig: StateFlow<CloudRenewalConfig> = _gateState
        .flatMapLatest { gate ->
            if (gate is AdminGateState.Authorized) {
                repository.observeRenewalConfig()
            } else {
                flowOf(CloudRenewalConfig())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudRenewalConfig(),
        )

    fun selectTab(tab: AdminNavTab) {
        _activeTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: AdminSeatFilter) {
        _seatFilter.value = filter
    }

    fun saveCustomerSeat(
        existingSeat: ClinicSeat?,
        customerEmail: String,
        customerName: String,
        clinicName: String,
        phone: String,
        planCode: String,
        status: String,
        expiresAtMillis: Long,
        notes: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveOrUpdateSeat(
                existingSeat = existingSeat,
                customerEmail = customerEmail,
                customerName = customerName,
                clinicName = clinicName,
                phone = phone,
                planCode = planCode,
                status = status,
                expiresAtMillis = expiresAtMillis,
                notes = notes,
            )
            if (res.isSuccess) {
                onResult(true, "Saved clinic seat for ${customerEmail.trim().lowercase(Locale.US)}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to save seat")
            }
        }
    }

    fun extendCustomerSeat(
        seat: ClinicSeat,
        plan: LicensePlan,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.extendSeat(seat, plan)
            if (res.isSuccess) {
                onResult(true, "${seat.clinicName}: Extended with ${plan.displayName}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to extend plan")
            }
        }
    }

    fun toggleSeatStatus(
        seat: ClinicSeat,
        onResult: (Boolean, String) -> Unit,
    ) {
        val nextActive = seat.isSuspended
        viewModelScope.launch {
            val res = repository.setSeatStatus(seat.id, nextActive)
            if (res.isSuccess) {
                onResult(true, "${seat.clinicName} is now ${if (nextActive) "ACTIVE" else "SUSPENDED"}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to update status")
            }
        }
    }

    fun deleteCustomerSeat(
        seat: ClinicSeat,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.deleteSeat(seat.id)
            if (res.isSuccess) {
                onResult(true, "Removed cloud seat for ${seat.customerEmail}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to remove seat")
            }
        }
    }

    fun openWorkspaceInspector(seat: ClinicSeat) {
        _workspaceInspector.value = WorkspaceInspectorState.Loading(seat)
        viewModelScope.launch {
            val res = repository.fetchWorkspaceSnapshot(seat.id)
            _workspaceInspector.value = if (res.isSuccess) {
                WorkspaceInspectorState.Loaded(seat = seat, snapshot = res.getOrNull())
            } else {
                WorkspaceInspectorState.Error(
                    seat = seat,
                    message = res.exceptionOrNull()?.localizedMessage ?: "Failed to load cloud backup",
                )
            }
        }
    }

    fun closeWorkspaceInspector() {
        _workspaceInspector.value = WorkspaceInspectorState.Closed
    }

    fun openCustomerSuperAdmin(seat: ClinicSeat) {
        _selectedSuperAdminSeat.value = seat
    }

    fun closeCustomerSuperAdmin() {
        _selectedSuperAdminSeat.value = null
    }

    fun openSeatFeatures(seat: ClinicSeat) {
        _selectedFeaturesSeat.value = seat
    }

    fun closeSeatFeatures() {
        _selectedFeaturesSeat.value = null
    }

    fun saveSeatFeatures(
        seat: ClinicSeat,
        flags: Map<String, Boolean>,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveSeatFeatures(seat.id, flags)
            if (res.isSuccess) {
                val enabledCount = flags.values.count { it }
                _selectedFeaturesSeat.value = null
                onResult(true, "Updated features ($enabledCount/${flags.size} ON) for ${seat.clinicName.ifBlank { seat.customerEmail }}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to update client features")
            }
        }
    }

    fun saveCustomerSuperAdmin(
        seat: ClinicSeat,
        config: CustomerSuperAdminConfig,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveCustomerSuperAdmin(seat, config)
            if (res.isSuccess) {
                _selectedSuperAdminSeat.value = null
                onResult(true, "Saved & pushed Super Admin config to ${seat.clinicName.ifBlank { seat.customerEmail }}")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to save Super Admin config")
            }
        }
    }

    fun createSubscriptionCode(
        plan: LicensePlan,
        targetInstallId: String,
        universal: Boolean,
        maxDevices: Int,
        label: String,
        onResult: (Boolean, String?, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.createSubscriptionCode(
                plan = plan,
                targetInstallId = targetInstallId,
                universal = universal,
                maxDevices = maxDevices,
                label = label,
            )
            if (res.isSuccess) {
                val code = res.getOrThrow()
                onResult(
                    true,
                    code,
                    "Generated ${OfflineLicenseKeyGenerator.formatDeviceLimitLabel(maxDevices)} code!",
                )
            } else {
                onResult(
                    false,
                    null,
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to create subscription code",
                )
            }
        }
    }

    fun incrementSubscriptionCodeDevices(
        record: SubscriptionCodeRecord,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.incrementCodeMaxDevices(record)
            if (res.isSuccess) {
                val next = res.getOrThrow()
                onResult(if (next == 0) "Already Unlimited Devices." else "Device limit increased to $next Devices.")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Failed to update device limit")
            }
        }
    }

    fun decrementSubscriptionCodeDevices(
        record: SubscriptionCodeRecord,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.decrementCodeMaxDevices(record)
            if (res.isSuccess) {
                val next = res.getOrThrow()
                onResult("Device limit reduced to $next Device${if (next == 1) "" else "s"}.")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Unable to reduce device limit")
            }
        }
    }

    fun openCodeControlPanel(record: SubscriptionCodeRecord) {
        _selectedControlCodeId.value = record.id
    }

    fun closeCodeControlPanel() {
        _selectedControlCodeId.value = null
    }

    fun saveSubscriptionCodeControlPanel(
        record: SubscriptionCodeRecord,
        label: String,
        maxDevices: Int,
        active: Boolean,
        featureFlags: Map<String, Boolean>,
        controlConfig: SubscriptionCodeControlConfig,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveSubscriptionCodeControlPanel(
                record = record,
                label = label,
                maxDevices = maxDevices,
                active = active,
                featureFlags = featureFlags,
                controlConfig = controlConfig,
            )
            if (res.isSuccess) {
                _selectedControlCodeId.value = null
                val onCount = featureFlags.values.count { it }
                onResult(true, "Saved Code Control ($onCount/${featureFlags.size} features ON, max $maxDevices Dev)!")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to save Code Control")
            }
        }
    }

    fun freeAllSubscriptionCodeSlots(
        record: SubscriptionCodeRecord,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.freeAllCodeDeviceSlots(record)
            if (res.isSuccess) {
                onResult("Freed all active device slots")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Failed to free slots")
            }
        }
    }

    fun toggleSubscriptionCodeStatus(
        record: SubscriptionCodeRecord,
        onResult: (String) -> Unit,
    ) {
        val nextActive = record.isRevoked
        viewModelScope.launch {
            val res = repository.setSubscriptionCodeStatus(record.id, nextActive)
            if (res.isSuccess) {
                onResult("Code is now ${if (nextActive) "ACTIVE" else "REVOKED"}")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Failed to update code status")
            }
        }
    }

    fun freeSubscriptionCodeSlot(
        record: SubscriptionCodeRecord,
        installId: String,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.freeCodeDeviceSlot(record, installId)
            if (res.isSuccess) {
                onResult("Freed device slot $installId")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Failed to free slot")
            }
        }
    }

    fun deleteSubscriptionCode(
        record: SubscriptionCodeRecord,
        onResult: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.deleteSubscriptionCode(record.id)
            if (res.isSuccess) {
                onResult("Deleted subscription code")
            } else {
                onResult(res.exceptionOrNull()?.localizedMessage ?: "Failed to delete code")
            }
        }
    }

    fun saveBroadcastConfig(
        config: CloudBroadcastConfig,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveBroadcastConfig(config)
            if (res.isSuccess) {
                val msg = if (config.active) {
                    "Broadcast notice pushed live to ${if (config.targetMode == "selected") "${config.targetEmails.size} selected client(s)" else "all clients"}!"
                } else {
                    "Broadcast banner turned OFF for all clients."
                }
                onResult(true, msg)
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to save broadcast")
            }
        }
    }

    fun saveRenewalConfig(
        config: CloudRenewalConfig,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveRenewalConfig(config)
            if (res.isSuccess) {
                onResult(true, "Auto-Renewal UPI settings saved & synced live!")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Failed to save renewal UPI settings")
            }
        }
    }
}

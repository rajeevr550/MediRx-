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
import com.example.admin.data.LicensePlan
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
}

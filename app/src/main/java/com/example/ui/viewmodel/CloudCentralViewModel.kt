package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudBroadcastConfig
import com.example.data.cloud.CloudCentralRepository
import com.example.data.cloud.CloudRenewalConfig
import com.example.data.cloud.CloudSeatSessionState
import com.example.data.cloud.CloudSubscriptionCodeState
import com.example.data.cloud.CustomerSuperAdminConfig
import com.example.data.cloud.OWNER_MASTER_EMAIL
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

private const val TAG = "CloudCentralVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class CloudCentralViewModel(
    private val repository: CloudCentralRepository,
    val currentUserId: String,
    currentUserEmail: String,
    currentEmailVerified: Boolean,
) : ViewModel() {

    private val normalizedEmail: String = currentUserEmail.trim().lowercase(Locale.US)
    val isOwnerMaster: Boolean = normalizedEmail == OWNER_MASTER_EMAIL && currentEmailVerified

    private var heartbeatSentForSeatId: String? = null

    val sessionState: StateFlow<CloudSeatSessionState> = if (normalizedEmail.isBlank()) {
        MutableStateFlow<CloudSeatSessionState>(
            CloudSeatSessionState.Error("No email address associated with this Google account.", "")
        ).asStateFlow()
    } else if (isOwnerMaster) {
        MutableStateFlow<CloudSeatSessionState>(
            CloudSeatSessionState.OwnerMaster(email = normalizedEmail, uid = currentUserId)
        ).asStateFlow()
    } else {
        repository.observeCustomerSeatByEmail(normalizedEmail)
            .map { seat ->
                when {
                    seat == null -> CloudSeatSessionState.UnregisteredCustomer(
                        email = normalizedEmail,
                        uid = currentUserId,
                    )
                    seat.isSuspended -> CloudSeatSessionState.LockedCustomer(
                        seat = seat,
                        reason = "Account suspended by Owner. Contact MediRx Pro Admin.",
                        email = normalizedEmail,
                        uid = currentUserId,
                    )
                    seat.isExpired() -> CloudSeatSessionState.LockedCustomer(
                        seat = seat,
                        reason = "Cloud subscription expired. Ask Owner to renew your plan.",
                        email = normalizedEmail,
                        uid = currentUserId,
                    )
                    else -> {
                        if (heartbeatSentForSeatId != seat.id) {
                            heartbeatSentForSeatId = seat.id
                            viewModelScope.launch {
                                repository.recordCustomerLoginHeartbeat(seat.id)
                            }
                        }
                        CloudSeatSessionState.ActiveCustomer(
                            seat = seat,
                            email = normalizedEmail,
                            uid = currentUserId,
                        )
                    }
                }
            }
            .catch { err ->
                Log.w(TAG, "Error observing customer seat", err)
                emit(
                    CloudSeatSessionState.Error(
                        message = err.localizedMessage ?: "Failed to verify cloud license",
                        email = normalizedEmail,
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudSeatSessionState.Checking(normalizedEmail),
            )
    }

    val customerSuperAdminConfig: StateFlow<CustomerSuperAdminConfig?> = sessionState
        .flatMapLatest { session ->
            if (session is CloudSeatSessionState.ActiveCustomer) {
                repository.observeCustomerSuperAdmin(session.seat.id)
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val broadcastConfig: StateFlow<CloudBroadcastConfig?> = repository.observeBroadcastConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val renewalConfig: StateFlow<CloudRenewalConfig?> = repository.observeRenewalConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    private val _activeCodeHash = MutableStateFlow("")

    fun setActiveCodeHash(codeHash: String) {
        _activeCodeHash.value = codeHash.trim()
    }

    val activeCodeState: StateFlow<CloudSubscriptionCodeState?> = _activeCodeHash
        .flatMapLatest { hash ->
            if (isOwnerMaster || hash.isBlank()) flowOf(null)
            else repository.observeSubscriptionCode(hash)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    fun syncCustomerSuperAdmin(
        seatId: String,
        customerEmail: String,
        config: CustomerSuperAdminConfig,
    ) {
        viewModelScope.launch {
            repository.pushCustomerSuperAdmin(
                seatId = seatId,
                customerEmail = customerEmail,
                config = config,
            ).onFailure { err ->
                Log.w(TAG, "Customer Super Admin cloud sync failed", err)
            }
        }
    }

    fun pushWorkspace(
        seatId: String,
        customerEmail: String,
        clinicName: String,
        backupJson: String,
        recordCount: Int,
        onResult: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.pushWorkspaceSnapshot(
                seatId = seatId,
                customerEmail = customerEmail,
                clinicName = clinicName,
                backupJson = backupJson,
                recordCount = recordCount,
            )
            if (res.isSuccess) {
                onResult(true, "Clinic workspace synced safely to cloud ($recordCount Rx)")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Cloud sync upload failed")
            }
        }
    }

    fun pullWorkspace(
        seatId: String,
        onResult: (Boolean, String?, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.pullWorkspaceSnapshot(seatId)
            if (res.isSuccess) {
                val json = res.getOrNull()
                if (json.isNullOrBlank()) {
                    onResult(false, null, "No cloud workspace backup found yet for this account.")
                } else {
                    onResult(true, json, "Pulled cloud clinic workspace backup.")
                }
            } else {
                onResult(false, null, res.exceptionOrNull()?.localizedMessage ?: "Cloud sync download failed")
            }
        }
    }
}

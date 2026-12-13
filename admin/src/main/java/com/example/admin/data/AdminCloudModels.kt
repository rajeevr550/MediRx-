package com.example.admin.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.ceil

const val OWNER_MASTER_EMAIL = "rajeevr550@gmail.com"
const val CUSTOMER_WEB_URL = "https://medirxpro.in"

enum class LicensePlan(
    val code: String,
    val displayName: String,
    val shortChip: String,
    val durationDays: Int,
) {
    TRIAL("TR", "7-Day Free Trial", "+7d Trial", 7),
    MONTHLY_1M("1M", "1 Month Pro", "1 Month", 30),
    QUARTERLY_3M("3M", "3 Months Pro", "3 Months", 90),
    YEARLY_1Y("1Y", "1 Year Pro", "1 Year", 365),
    LIFETIME("LT", "Lifetime Pro", "Lifetime", 365_000),
    ;

    companion object {
        fun fromCode(code: String): LicensePlan? = when (code.trim().uppercase()) {
            "TR" -> TRIAL
            "1M" -> MONTHLY_1M
            "3M" -> QUARTERLY_3M
            "1Y" -> YEARLY_1Y
            "LT" -> LIFETIME
            else -> null
        }
    }
}

enum class AdminSeatFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXPIRED("Expired / Locked"),
    SUSPENDED("Suspended"),
}

enum class AdminNavTab {
    CUSTOMERS,
    KEYS,
}

@Keep
@IgnoreExtraProperties
data class ClinicSeat(
    @DocumentId val id: String = "",
    val customerEmail: String = "",
    val customerName: String = "",
    val clinicName: String = "",
    val phone: String = "",
    val planCode: String = LicensePlan.TRIAL.code,
    val status: String = "active",
    val expiresAtMillis: Long = 0L,
    val notes: String = "",
    val lastLoginAtMillis: Long = 0L,
    val lastDevicePlatform: String = "",
    val ownerUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val isLifetime: Boolean
        get() = planCode.equals(LicensePlan.LIFETIME.code, ignoreCase = true)

    val isSuspended: Boolean
        get() = !status.equals("active", ignoreCase = true)

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isLifetime) return false
        return expiresAtMillis <= nowMillis
    }

    fun isActiveAndValid(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return !isSuspended && !isExpired(nowMillis)
    }

    fun remainingDays(nowMillis: Long = System.currentTimeMillis()): Int {
        if (isLifetime) return 365_000
        val diff = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
        if (diff <= 0L) return 0
        return ceil(diff.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(1)
    }
}

@Keep
@IgnoreExtraProperties
data class ClinicWorkspaceSnapshot(
    @DocumentId val id: String = "",
    val seatId: String = "",
    val customerEmail: String = "",
    val clinicName: String = "",
    val backupJson: String = "",
    val recordCount: Long = 0L,
    val updatedByUid: String = "",
    val updatedAt: Timestamp? = null,
)

sealed interface AdminGateState {
    data object SignedOut : AdminGateState
    data class Verifying(val email: String) : AdminGateState
    data class Authorized(val email: String, val uid: String) : AdminGateState
    data class AccessDenied(val email: String, val uid: String) : AdminGateState
    data class Error(val message: String, val email: String) : AdminGateState
}

sealed interface AdminSeatsUiState {
    data object Loading : AdminSeatsUiState
    data class Success(val seats: List<ClinicSeat>) : AdminSeatsUiState
    data class Error(val message: String) : AdminSeatsUiState
}

sealed interface WorkspaceInspectorState {
    data object Closed : WorkspaceInspectorState
    data class Loading(val seat: ClinicSeat) : WorkspaceInspectorState
    data class Loaded(val seat: ClinicSeat, val snapshot: ClinicWorkspaceSnapshot?) : WorkspaceInspectorState
    data class Error(val seat: ClinicSeat, val message: String) : WorkspaceInspectorState
}

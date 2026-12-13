package com.example.data.cloud

import androidx.annotation.Keep
import com.example.util.SubscriptionPlan
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.ceil

const val OWNER_MASTER_EMAIL = "rajeevr550@gmail.com"

@Keep
@IgnoreExtraProperties
data class ClinicSeat(
    @DocumentId val id: String = "",
    val customerEmail: String = "",
    val customerName: String = "",
    val clinicName: String = "",
    val phone: String = "",
    val planCode: String = SubscriptionPlan.TRIAL.code,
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
        get() = planCode.equals(SubscriptionPlan.LIFETIME.code, ignoreCase = true)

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
data class ClinicWorkspace(
    @DocumentId val id: String = "",
    val seatId: String = "",
    val customerEmail: String = "",
    val clinicName: String = "",
    val backupJson: String = "",
    val recordCount: Long = 0L,
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

sealed interface CloudSeatSessionState {
    data object SignedOut : CloudSeatSessionState
    data class Checking(val email: String) : CloudSeatSessionState
    data class OwnerMaster(val email: String, val uid: String) : CloudSeatSessionState
    data class ActiveCustomer(val seat: ClinicSeat, val email: String, val uid: String) : CloudSeatSessionState
    data class LockedCustomer(
        val seat: ClinicSeat,
        val reason: String,
        val email: String,
        val uid: String,
    ) : CloudSeatSessionState
    data class UnregisteredCustomer(val email: String, val uid: String) : CloudSeatSessionState
    data class Error(val message: String, val email: String) : CloudSeatSessionState
}

@Keep
@IgnoreExtraProperties
data class CustomerSuperAdminConfig(
    @DocumentId val id: String = "",
    val seatId: String = "",
    val customerEmail: String = "",
    val superAdminEnabled: Boolean = true,
    val appName: String = "",
    val clinicName: String = "",
    val doctorName: String = "",
    val qualification: String = "",
    val registrationNo: String = "",
    val contactNumber: String = "",
    val address: String = "",
    val totalPatients: Int = 0,
    val todayVisits: Int = 0,
    val totalFees: Double = 0.0,
    val medicinesCount: Int = 0,
    val templatesCount: Int = 0,
    val dietsCount: Int = 0,
    val labsCount: Int = 0,
    val complaintsCount: Int = 0,
    val feesCount: Int = 0,
    val mastersJson: String = "",
    val updatedBy: String = "customer",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)


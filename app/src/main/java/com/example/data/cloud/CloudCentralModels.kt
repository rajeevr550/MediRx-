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
    val featuresJson: String = "",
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

data class ClinicFeatureFlags(
    val map: Map<String, Boolean> = emptyMap(),
) {
    fun isEnabled(key: String): Boolean = map[key] != false

    val xrayAi: Boolean get() = isEnabled("xray_ai")
    val reportOcr: Boolean get() = isEnabled("report_ocr")
    val visitPhotos: Boolean get() = isEnabled("visit_photos")
    val labTests: Boolean get() = isEnabled("lab_tests")
    val pediatricCalc: Boolean get() = isEnabled("pediatric_calc")
    val safetyAlerts: Boolean get() = isEnabled("safety_alerts")
    val voiceRx: Boolean get() = isEnabled("voice_rx")
    val autoGenerateRx: Boolean get() = isEnabled("auto_generate_rx")
    val hindiConvert: Boolean get() = isEnabled("hindi_convert")
    val protocolTemplates: Boolean get() = isEnabled("protocol_templates")
    val dietChart: Boolean get() = isEnabled("diet_chart")
    val careLeaflets: Boolean get() = isEnabled("care_leaflets")
    val billingFees: Boolean get() = isEnabled("billing_fees")
    val whatsappShare: Boolean get() = isEnabled("whatsapp_share")
    val printModes: Boolean get() = isEnabled("print_modes")
    val savedRecords: Boolean get() = isEnabled("saved_records")
    val backupExport: Boolean get() = isEnabled("backup_export")
    val cloudJoinSync: Boolean get() = isEnabled("cloud_join_sync")
    val clinicSettings: Boolean get() = isEnabled("clinic_settings")
    val superAdmin: Boolean get() = isEnabled("super_admin")
    val drugInteractions: Boolean get() = isEnabled("drug_interactions")
    val emergencyTriage: Boolean get() = isEnabled("emergency_triage")
    val cloudAutosyncVault: Boolean get() = isEnabled("cloud_autosync_vault")

    fun mergedWith(other: ClinicFeatureFlags): ClinicFeatureFlags {
        if (other.map.isEmpty()) return this
        if (this.map.isEmpty()) return other
        val merged = mutableMapOf<String, Boolean>()
        (map.keys + other.map.keys).forEach { key ->
            merged[key] = (map[key] != false) && (other.map[key] != false)
        }
        return ClinicFeatureFlags(merged)
    }

    companion object {
        val ALL_ENABLED = ClinicFeatureFlags(emptyMap())

        fun fromJson(featuresJson: String?): ClinicFeatureFlags {
            if (featuresJson.isNullOrBlank()) return ALL_ENABLED
            return try {
                val obj = org.json.JSONObject(featuresJson)
                val parsed = buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optBoolean(k, true))
                    }
                }
                ClinicFeatureFlags(parsed)
            } catch (_: Exception) {
                ALL_ENABLED
            }
        }
    }
}

@Keep
data class SubscriptionCodeControlConfig(
    val overrideExpiresAtMs: Long = 0L,
    val superAdminEnabled: Boolean = true,
    val appName: String = "",
    val clinicName: String = "",
    val doctorName: String = "",
    val qualification: String = "",
    val registrationNo: String = "",
    val contactNumber: String = "",
    val address: String = "",
    val codeNoticeActive: Boolean = false,
    val codeNoticeTitle: String = "",
    val codeNoticeMessage: String = "",
)

@Keep
@IgnoreExtraProperties
data class CloudSubscriptionCodeState(
    @DocumentId val id: String = "",
    val codeHash: String = "",
    val label: String = "",
    val planCode: String = "",
    val targetHex: String = "",
    val maxDevices: Int = 1,
    val activeInstallIds: List<String> = emptyList(),
    val featuresJson: String = "",
    val controlJson: String = "",
    val status: String = "active",
    val updatedAt: Timestamp? = null,
) {
    val isRevoked: Boolean
        get() = status.equals("revoked", ignoreCase = true)

    fun parsedControl(): SubscriptionCodeControlConfig {
        if (controlJson.isBlank()) return SubscriptionCodeControlConfig()
        return try {
            val obj = org.json.JSONObject(controlJson)
            SubscriptionCodeControlConfig(
                overrideExpiresAtMs = obj.optLong("overrideExpiresAtMs", 0L).coerceAtLeast(0L),
                superAdminEnabled = obj.optBoolean("superAdminEnabled", true),
                appName = obj.optString("appName", "").trim(),
                clinicName = obj.optString("clinicName", "").trim(),
                doctorName = obj.optString("doctorName", "").trim(),
                qualification = obj.optString("qualification", "").trim(),
                registrationNo = obj.optString("registrationNo", "").trim(),
                contactNumber = obj.optString("contactNumber", "").trim(),
                address = obj.optString("address", "").trim(),
                codeNoticeActive = obj.optBoolean("codeNoticeActive", false),
                codeNoticeTitle = obj.optString("codeNoticeTitle", "").trim(),
                codeNoticeMessage = obj.optString("codeNoticeMessage", "").trim(),
            )
        } catch (_: Exception) {
            SubscriptionCodeControlConfig()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudBroadcastConfig(
    @DocumentId val id: String = "broadcast",
    val active: Boolean = false,
    val title: String = "",
    val message: String = "",
    val type: String = "info",
    val targetMode: String = "all",
    val targetEmails: List<String> = emptyList(),
    val ctaText: String = "",
    val ctaUrl: String = "",
    val revision: Long = 0L,
    val ownerUid: String = "",
    val updatedAt: Timestamp? = null,
) {
    fun appliesToEmail(email: String?): Boolean {
        if (!active || (title.isBlank() && message.isBlank())) return false
        if (targetMode != "selected") return true
        val normalized = email.orEmpty().trim().lowercase()
        if (normalized.isBlank()) return false
        return targetEmails.any { it.trim().lowercase() == normalized }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudRenewalConfig(
    @DocumentId val id: String = "renewal",
    val enabled: Boolean = true,
    val daysBeforeExpiry: Int = 3,
    val upiId: String = "",
    val upiPayeeName: String = "MediRx Pro",
    val whatsappNumber: String = "",
    val monthlyAmount: Int = 499,
    val quarterlyAmount: Int = 1299,
    val yearlyAmount: Int = 3999,
    val lifetimeAmount: Int = 9999,
    val customNote: String = "Scan UPI QR to renew your MediRx Pro plan and share payment screenshot on WhatsApp for instant activation.",
    val ownerUid: String = "",
    val updatedAt: Timestamp? = null,
)




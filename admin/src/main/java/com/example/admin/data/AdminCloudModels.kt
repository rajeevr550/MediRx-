package com.example.admin.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject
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
    BROADCAST,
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
    val featuresJson: String = "",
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

@Keep
@IgnoreExtraProperties
data class CustomerSuperAdminConfig(
    @DocumentId val id: String = "",
    val seatId: String = "",
    val customerEmail: String = "",
    val superAdminEnabled: Boolean = true,
    val appName: String = "MediRx Pro",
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
    val updatedBy: String = "owner",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
data class SuperAdminMedicineItem(
    val fullName: String,
    val dose: String = "1-0-1 (BD)",
    val timing: String = "After Food",
    val dur: String = "5 Days",
    val hindi: String = "",
)

data class ParsedCustomerMasters(
    val labTests: List<String> = emptyList(),
    val quickComplaints: List<String> = emptyList(),
    val feePresets: List<Int> = emptyList(),
    val savedMedicines: List<SuperAdminMedicineItem> = emptyList(),
    val dietPresetsJson: String = "[]",
    val templatesJson: String = "[]",
    val dietsCount: Int = 0,
    val templatesCount: Int = 0,
)

fun parseCustomerMastersJson(mastersJson: String, existingDietsCount: Int = 0, existingTemplatesCount: Int = 0): ParsedCustomerMasters {
    if (mastersJson.isBlank()) {
        return ParsedCustomerMasters(
            dietsCount = existingDietsCount.coerceAtLeast(0),
            templatesCount = existingTemplatesCount.coerceAtLeast(0),
        )
    }
    return try {
        val root = JSONObject(mastersJson)
        val labs = buildList {
            val arr = root.optJSONArray("labTests")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        val complaints = buildList {
            val arr = root.optJSONArray("quickComplaints")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        val fees = buildList {
            val arr = root.optJSONArray("feePresets")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val n = arr.optInt(i, -1)
                    if (n >= 0) add(n)
                }
            }
        }.distinct().sorted()

        val meds = buildList {
            val arr = root.optJSONArray("savedMedicines")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val full = obj.optString("fullName", "").trim()
                    if (full.length >= 2) {
                        add(
                            SuperAdminMedicineItem(
                                fullName = full,
                                dose = obj.optString("dose", obj.optString("defaultDoseFrequency", "1-0-1 (BD)"))
                                    .trim().ifBlank { "1-0-1 (BD)" },
                                timing = obj.optString("timing", obj.optString("defaultTiming", "After Food"))
                                    .trim().ifBlank { "After Food" },
                                dur = obj.optString("dur", obj.optString("defaultDuration", "5 Days"))
                                    .trim().ifBlank { "5 Days" },
                                hindi = obj.optString("hindi", obj.optString("defaultHindiInstruction", "")).trim(),
                            )
                        )
                    }
                }
            }
        }

        val dietsArr = root.optJSONArray("dietPresets")
        val templatesArr = root.optJSONArray("templates")

        ParsedCustomerMasters(
            labTests = labs,
            quickComplaints = complaints,
            feePresets = fees,
            savedMedicines = meds,
            dietPresetsJson = dietsArr?.toString() ?: "[]",
            templatesJson = templatesArr?.toString() ?: "[]",
            dietsCount = (dietsArr?.length() ?: existingDietsCount).coerceAtLeast(0),
            templatesCount = (templatesArr?.length() ?: existingTemplatesCount).coerceAtLeast(0),
        )
    } catch (_: Exception) {
        ParsedCustomerMasters(
            dietsCount = existingDietsCount.coerceAtLeast(0),
            templatesCount = existingTemplatesCount.coerceAtLeast(0),
        )
    }
}

fun encodeCustomerMastersJson(parsed: ParsedCustomerMasters): String {
    val root = JSONObject()
    root.put("labTests", JSONArray(parsed.labTests))
    root.put("quickComplaints", JSONArray(parsed.quickComplaints))
    root.put("feePresets", JSONArray(parsed.feePresets))

    val dietsArr = runCatching { JSONArray(parsed.dietPresetsJson.ifBlank { "[]" }) }.getOrDefault(JSONArray())
    root.put("dietPresets", dietsArr)

    val medsArr = JSONArray()
    parsed.savedMedicines.take(200).forEach { m ->
        val obj = JSONObject()
        obj.put("fullName", m.fullName)
        obj.put("dose", m.dose)
        obj.put("timing", m.timing)
        obj.put("dur", m.dur)
        obj.put("hindi", m.hindi)
        medsArr.put(obj)
    }
    root.put("savedMedicines", medsArr)

    val tplArr = runCatching { JSONArray(parsed.templatesJson.ifBlank { "[]" }) }.getOrDefault(JSONArray())
    root.put("templates", tplArr)

    return root.toString()
}

@Keep
@IgnoreExtraProperties
data class SubscriptionCodeRecord(
    @DocumentId val id: String = "",
    val codeHash: String = "",
    val fullCode: String = "",
    val codeMasked: String = "",
    val label: String = "",
    val planCode: String = LicensePlan.YEARLY_1Y.code,
    val targetHex: String = OfflineLicenseKeyGenerator.UNIVERSAL_TARGET,
    val maxDevices: Int = 1,
    val activeInstallIds: List<String> = emptyList(),
    val devicesJson: String = "[]",
    val featuresJson: String = "",
    val controlJson: String = "",
    val status: String = "active",
    val ownerUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val isRevoked: Boolean
        get() = status.equals("revoked", ignoreCase = true)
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

fun parseSubscriptionCodeControlJson(controlJson: String): SubscriptionCodeControlConfig {
    if (controlJson.isBlank()) return SubscriptionCodeControlConfig()
    return try {
        val obj = JSONObject(controlJson)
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

fun encodeSubscriptionCodeControlJson(config: SubscriptionCodeControlConfig): String {
    return JSONObject()
        .put("overrideExpiresAtMs", config.overrideExpiresAtMs.coerceAtLeast(0L))
        .put("superAdminEnabled", config.superAdminEnabled)
        .put("appName", config.appName.trim().take(60))
        .put("clinicName", config.clinicName.trim().take(160))
        .put("doctorName", config.doctorName.trim().take(120))
        .put("qualification", config.qualification.trim().take(160))
        .put("registrationNo", config.registrationNo.trim().take(80))
        .put("contactNumber", config.contactNumber.trim().take(40))
        .put("address", config.address.trim().take(300))
        .put("codeNoticeActive", config.codeNoticeActive)
        .put("codeNoticeTitle", config.codeNoticeTitle.trim().take(120))
        .put("codeNoticeMessage", config.codeNoticeMessage.trim().take(600))
        .toString()
        .take(19_000)
}

data class SubscriptionCodeDeviceLog(
    val installId: String,
    val platform: String = "",
    val email: String = "",
    val activatedAtMillis: Long = 0L,
)

fun parseSubscriptionDeviceLogs(devicesJson: String): List<SubscriptionCodeDeviceLog> {
    if (devicesJson.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(devicesJson)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("installId", "").trim()
                if (id.isNotEmpty()) {
                    add(
                        SubscriptionCodeDeviceLog(
                            installId = id,
                            platform = obj.optString("platform", "").trim(),
                            email = obj.optString("email", "").trim(),
                            activatedAtMillis = obj.optLong("activatedAtMillis", 0L),
                        )
                    )
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

fun encodeSubscriptionDeviceLogs(logs: List<SubscriptionCodeDeviceLog>): String {
    val arr = JSONArray()
    logs.forEach { l ->
        arr.put(
            JSONObject()
                .put("installId", l.installId)
                .put("platform", l.platform)
                .put("email", l.email)
                .put("activatedAtMillis", l.activatedAtMillis)
        )
    }
    return arr.toString().take(48_000)
}

data class ClinicFeatureDef(
    val key: String,
    val title: String,
    val subtitle: String,
    val category: String,
)

val CLINIC_FEATURE_CATALOG: List<ClinicFeatureDef> = listOf(
    ClinicFeatureDef("xray_ai", "X-Ray & Radiology AI", "X-Ray upload, AI scan & Rx auto-fill", "Diagnostics & Visual"),
    ClinicFeatureDef("report_ocr", "Report & Disease Photo OCR", "Lab report PDF/photo & skin/condition photo scan", "Diagnostics & Visual"),
    ClinicFeatureDef("dental_chart", "Dental Tooth Chart", "32-teeth Adult/Pediatric FDI odontogram (Web)", "Diagnostics & Visual"),
    ClinicFeatureDef("body_map", "Body Pain & Skin Map", "Interactive anatomical pin & dermatology map (Web)", "Diagnostics & Visual"),
    ClinicFeatureDef("visit_photos", "Visit Timeline & Before/After Photos", "Multi-visit skin/dental/ortho photo timeline & compare slider", "Diagnostics & Visual"),
    ClinicFeatureDef("lab_tests", "Lab Tests & Auto-Suggest", "Recommended lab chips & smart auto-suggest", "Diagnostics & Visual"),
    ClinicFeatureDef("pediatric_calc", "Pediatric ml Dose Calculator", "Weight-based syrup dose calculator", "Diagnostics & Visual"),
    ClinicFeatureDef("safety_alerts", "Safety, Allergy & Red-Flag Alerts", "Drug interaction, duplicate salt & emergency triage", "Diagnostics & Visual"),
    ClinicFeatureDef("voice_rx", "Voice-to-Rx Dictation", "Hindi/English voice symptoms & auto mode", "Smart Rx & Education"),
    ClinicFeatureDef("auto_generate_rx", "Auto-Generate Rx", "1-click smart Rx generator & condition picker", "Smart Rx & Education"),
    ClinicFeatureDef("hindi_convert", "1-Click Hindi Translation", "Convert complaints & medicine timing to Hindi", "Smart Rx & Education"),
    ClinicFeatureDef("protocol_templates", "Protocol Templates & Fast Rx", "Full-Rx templates, save template & quick presets", "Smart Rx & Education"),
    ClinicFeatureDef("diet_chart", "Auto Diet & Lifestyle Chart", "Condition-wise Hindi/English diet chart", "Smart Rx & Education"),
    ClinicFeatureDef("care_leaflets", "Patient Care Leaflets", "Printable patient care education handouts", "Smart Rx & Education"),
    ClinicFeatureDef("billing_fees", "Consultation Fees, UPI QR & Receipts", "OPD fee, UPI QR payment & fee receipt printing", "Billing & Print"),
    ClinicFeatureDef("whatsapp_share", "WhatsApp Rx Sharing", "Send prescription & advice on WhatsApp", "Billing & Print"),
    ClinicFeatureDef("print_modes", "Letterhead & A4/A5 Print Modes", "Pre-printed letterhead margins & paper sizes", "Billing & Print"),
    ClinicFeatureDef("opd_register", "Daily OPD & Lab Register", "Daily OPD patient & lab referral register (Web)", "Clinic Operations"),
    ClinicFeatureDef("saved_records", "Saved Patient Records", "Patient history search, filter & repeat visit", "Clinic Operations"),
    ClinicFeatureDef("backup_export", "Backup, Restore & Excel Export", "Full JSON backup, restore & Excel/CSV hub", "Clinic Operations"),
    ClinicFeatureDef("cloud_join_sync", "Cloud Join Code Sync", "Multi-device staff sync via Join Code", "Clinic Operations"),
    ClinicFeatureDef("clinic_settings", "Edit Clinic Profile & Letterhead", "Allow client to edit clinic header, logo & stamp", "Clinic Operations"),
    ClinicFeatureDef("super_admin", "Customer Super Admin Panel", "Allow client access to in-app Super Admin panel", "Clinic Operations"),
    ClinicFeatureDef("demo_link", "Live Demo Link & Mode", "Shareable live interactive demo mode button", "Clinic Operations"),
    ClinicFeatureDef("drug_interactions", "Smart Drug Interaction Safety Shield", "Real-time cross-drug interaction & duplicate salt alerts", "Diagnostics & Visual"),
    ClinicFeatureDef("emergency_triage", "Emergency Triage & Vital Signs Risk Score", "Automated NEWS2 vital signs risk badge & emergency triage", "Diagnostics & Visual"),
    ClinicFeatureDef("cloud_autosync_vault", "Real-Time Cloud Auto-Sync Vault", "Instant multi-device cloud synchronization across clinic tablets & PCs", "Clinic Operations"),
)

fun parseClinicFeatureFlags(featuresJson: String): Map<String, Boolean> {
    val defaults = CLINIC_FEATURE_CATALOG.associate { it.key to true }.toMutableMap()
    if (featuresJson.isBlank()) return defaults
    return try {
        val obj = JSONObject(featuresJson)
        CLINIC_FEATURE_CATALOG.forEach { def ->
            if (obj.has(def.key)) {
                defaults[def.key] = obj.optBoolean(def.key, true)
            }
        }
        defaults
    } catch (_: Exception) {
        defaults
    }
}

fun encodeClinicFeatureFlags(flags: Map<String, Boolean>): String {
    val obj = JSONObject()
    CLINIC_FEATURE_CATALOG.forEach { def ->
        obj.put(def.key, flags[def.key] != false)
    }
    return obj.toString().take(9_500)
}

fun countEnabledFeatures(featuresJson: String): Pair<Int, Int> {
    val map = parseClinicFeatureFlags(featuresJson)
    val enabled = CLINIC_FEATURE_CATALOG.count { map[it.key] != false }
    return enabled to CLINIC_FEATURE_CATALOG.size
}

@Keep
@IgnoreExtraProperties
data class CloudBroadcastConfig(
    @DocumentId val id: String = "broadcast",
    val active: Boolean = false,
    val title: String = "",
    val message: String = "",
    val type: String = "info", // info, offer, urgent, update
    val targetMode: String = "all", // all, selected
    val targetEmails: List<String> = emptyList(),
    val ctaText: String = "",
    val ctaUrl: String = "",
    val revision: Long = 0L,
    val ownerUid: String = "",
    val updatedAt: Timestamp? = null,
)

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




package com.example.admin.data

import android.content.Context
import android.util.Log
import com.example.admin.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val DAY_MS = 24L * 60L * 60L * 1000L

class AdminCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun verifyOwnerAccess(
        uid: String,
        email: String,
        emailVerified: Boolean,
    ): Boolean {
        val cleanEmail = email.trim().lowercase(Locale.US)
        if (cleanEmail == OWNER_MASTER_EMAIL && emailVerified) return true
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, "get", "admins/$uid")
            false
        }
    }

    fun observeAllSeats(): Flow<List<ClinicSeat>> = db.collection("clinicSeats")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(ClinicSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            logFirestoreError(firestoreError ?: error, "list", "clinicSeats")
            throw (firestoreError ?: error)
        }

    suspend fun saveOrUpdateSeat(
        existingSeat: ClinicSeat?,
        customerEmail: String,
        customerName: String,
        clinicName: String,
        phone: String,
        planCode: String,
        status: String,
        expiresAtMillis: Long,
        notes: String,
    ): Result<String> = try {
        val currentUser = auth.currentUser
            ?: error("Sign in with Owner Google account ($OWNER_MASTER_EMAIL) first.")
        val cleanEmail = customerEmail.trim().lowercase(Locale.US)
        require(cleanEmail.contains("@") && cleanEmail.length in 3..160) {
            "Enter a valid Google email address."
        }
        val cleanClinic = clinicName.trim().ifBlank { "MediRx Clinic" }.take(160)
        val cleanName = customerName.trim().take(120)
        val cleanPhone = phone.trim().take(40)
        val cleanNotes = notes.trim().take(500)
        val cleanPlan = LicensePlan.fromCode(planCode)?.code ?: LicensePlan.TRIAL.code
        val cleanStatus = if (status.equals("suspended", ignoreCase = true)) "suspended" else "active"

        val seatId = existingSeat?.id?.takeIf { it.isNotBlank() } ?: seatIdForEmail(cleanEmail)
        val docRef = db.collection("clinicSeats").document(seatId)
        val existingSnap = docRef.get().await()

        if (existingSnap.exists()) {
            docRef.update(
                mapOf(
                    "customerEmail" to cleanEmail,
                    "customerName" to cleanName,
                    "clinicName" to cleanClinic,
                    "phone" to cleanPhone,
                    "planCode" to cleanPlan,
                    "status" to cleanStatus,
                    "expiresAtMillis" to expiresAtMillis,
                    "notes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "customerEmail" to cleanEmail,
                    "customerName" to cleanName,
                    "clinicName" to cleanClinic,
                    "phone" to cleanPhone,
                    "planCode" to cleanPlan,
                    "status" to cleanStatus,
                    "expiresAtMillis" to expiresAtMillis,
                    "notes" to cleanNotes,
                    "lastLoginAtMillis" to 0L,
                    "lastDevicePlatform" to "",
                    "ownerUid" to currentUser.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(seatId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "write", "clinicSeats")
        Result.failure(e)
    }

    suspend fun extendSeat(seat: ClinicSeat, plan: LicensePlan): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val now = System.currentTimeMillis()
        val nextExpiry = if (plan == LicensePlan.LIFETIME) {
            now + 365_000L * DAY_MS
        } else {
            val base = if (seat.expiresAtMillis > now && !seat.isLifetime) seat.expiresAtMillis else now
            base + plan.durationDays.toLong() * DAY_MS
        }
        db.document("clinicSeats/${seat.id}").update(
            mapOf(
                "planCode" to plan.code,
                "status" to "active",
                "expiresAtMillis" to nextExpiry,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "clinicSeats/${seat.id}")
        Result.failure(e)
    }

    suspend fun setSeatStatus(seatId: String, active: Boolean): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.document("clinicSeats/$seatId").update(
            mapOf(
                "status" to if (active) "active" else "suspended",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun saveSeatFeatures(seatId: String, flags: Map<String, Boolean>): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val encoded = encodeClinicFeatureFlags(flags)
        db.document("clinicSeats/$seatId").update(
            mapOf(
                "featuresJson" to encoded,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun deleteSeat(seatId: String): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.collection("clinicSeats").document(seatId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "delete", "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun fetchWorkspaceSnapshot(seatId: String): Result<ClinicWorkspaceSnapshot?> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val snap = db.collection("clinicWorkspaces").document(seatId).get().await()
        if (!snap.exists()) {
            Result.success(null)
        } else {
            Result.success(
                snap.toObject(
                    ClinicWorkspaceSnapshot::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "get", "clinicWorkspaces/$seatId")
        Result.failure(e)
    }

    fun observeAllCustomerSuperAdmins(): Flow<Map<String, CustomerSuperAdminConfig>> =
        db.collection("customerSuperAdmins")
            .snapshots()
            .map { snapshot ->
                buildMap {
                    snapshot.documents.forEach { doc ->
                        val item = doc.toObject(
                            CustomerSuperAdminConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                        if (item != null) {
                            put(doc.id, item)
                        }
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                logFirestoreError(firestoreError ?: error, "list", "customerSuperAdmins")
                throw (firestoreError ?: error)
            }

    suspend fun saveCustomerSuperAdmin(
        seat: ClinicSeat,
        config: CustomerSuperAdminConfig,
    ): Result<Unit> = try {
        val currentUser = auth.currentUser
            ?: error("Sign in with Owner Google account ($OWNER_MASTER_EMAIL) first.")
        val seatId = seat.id.takeIf { it.isNotBlank() } ?: seatIdForEmail(seat.customerEmail)
        val docRef = db.collection("customerSuperAdmins").document(seatId)
        val existingSnap = docRef.get().await()

        val commonFields = hashMapOf<String, Any>(
            "superAdminEnabled" to config.superAdminEnabled,
            "appName" to config.appName.trim().ifBlank { "MediRx Pro" }.take(60),
            "clinicName" to config.clinicName.trim().take(160),
            "doctorName" to config.doctorName.trim().take(120),
            "qualification" to config.qualification.trim().take(160),
            "registrationNo" to config.registrationNo.trim().take(80),
            "contactNumber" to config.contactNumber.trim().take(40),
            "address" to config.address.trim().take(300),
            "totalPatients" to config.totalPatients.coerceAtLeast(0),
            "todayVisits" to config.todayVisits.coerceAtLeast(0),
            "totalFees" to config.totalFees.coerceAtLeast(0.0),
            "medicinesCount" to config.medicinesCount.coerceAtLeast(0),
            "templatesCount" to config.templatesCount.coerceAtLeast(0),
            "dietsCount" to config.dietsCount.coerceAtLeast(0),
            "labsCount" to config.labsCount.coerceAtLeast(0),
            "complaintsCount" to config.complaintsCount.coerceAtLeast(0),
            "feesCount" to config.feesCount.coerceAtLeast(0),
            "mastersJson" to config.mastersJson.take(500_000),
            "updatedBy" to "owner",
            "updatedByUid" to currentUser.uid,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        if (existingSnap.exists()) {
            docRef.update(commonFields).await()
        } else {
            val createFields = commonFields.toMutableMap().apply {
                put("seatId", seatId)
                put("customerEmail", seat.customerEmail.trim().lowercase(Locale.US).take(160))
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(createFields).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "write", "customerSuperAdmins/${seat.id}")
        Result.failure(e)
    }

    fun observeSubscriptionCodes(): Flow<List<SubscriptionCodeRecord>> =
        db.collection("subscriptionCodes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        SubscriptionCodeRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                logFirestoreError(firestoreError ?: error, "list", "subscriptionCodes")
                throw (firestoreError ?: error)
            }

    suspend fun createSubscriptionCode(
        plan: LicensePlan,
        targetInstallId: String,
        universal: Boolean,
        maxDevices: Int,
        label: String,
    ): Result<String> = try {
        val currentUser = auth.currentUser
            ?: error("Sign in with Owner Google account ($OWNER_MASTER_EMAIL) first.")
        val cleanMax = maxDevices.coerceIn(1, 999)
        val fullCode = OfflineLicenseKeyGenerator.generateKey(
            plan = plan,
            targetInstallId = targetInstallId,
            universal = universal,
            maxDevices = cleanMax,
        )
        val codeHash = OfflineLicenseKeyGenerator.codeHash(fullCode)
        val targetHex = if (universal || cleanMax != 1 || targetInstallId.isBlank()) {
            OfflineLicenseKeyGenerator.UNIVERSAL_TARGET
        } else {
            OfflineLicenseKeyGenerator.normalizeTargetHex(targetInstallId)
        }
        val parts = fullCode.split("-")
        val masked = if (parts.size >= 5) {
            "MRX2-${parts[1]}-${parts[3]}-${parts[4]}••••"
        } else {
            fullCode.take(24)
        }
        db.collection("subscriptionCodes").document(codeHash).set(
            mapOf(
                "codeHash" to codeHash,
                "fullCode" to fullCode,
                "codeMasked" to masked,
                "label" to label.trim().take(120),
                "planCode" to plan.code,
                "targetHex" to targetHex,
                "maxDevices" to cleanMax,
                "activeInstallIds" to emptyList<String>(),
                "devicesJson" to "[]",
                "featuresJson" to "",
                "controlJson" to "",
                "status" to "active",
                "ownerUid" to currentUser.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(fullCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "create", "subscriptionCodes")
        Result.failure(e)
    }

    suspend fun incrementCodeMaxDevices(record: SubscriptionCodeRecord): Result<Int> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        if (record.maxDevices <= 0) return Result.success(0)
        val nextMax = (record.maxDevices + 1).coerceAtMost(999)
        db.collection("subscriptionCodes").document(record.id).update(
            mapOf(
                "maxDevices" to nextMax,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(nextMax)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/${record.id}")
        Result.failure(e)
    }

    suspend fun decrementCodeMaxDevices(record: SubscriptionCodeRecord): Result<Int> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val currentMax = record.maxDevices.coerceAtLeast(1)
        if (currentMax <= 1) {
            error("Minimum 1 Device limit required.")
        }
        val nextMax = (currentMax - 1).coerceAtLeast(1)
        val activeCount = record.activeInstallIds.size
        if (nextMax < activeCount) {
            error("Already $activeCount/$currentMax devices active. Free an active device slot first.")
        }
        db.collection("subscriptionCodes").document(record.id).update(
            mapOf(
                "maxDevices" to nextMax,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(nextMax)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/${record.id}")
        Result.failure(e)
    }

    suspend fun setSubscriptionCodeStatus(codeId: String, active: Boolean): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.collection("subscriptionCodes").document(codeId).update(
            mapOf(
                "status" to if (active) "active" else "revoked",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/$codeId")
        Result.failure(e)
    }

    suspend fun freeCodeDeviceSlot(record: SubscriptionCodeRecord, installId: String): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val nextIds = record.activeInstallIds.filterNot { it == installId }
        val nextLogs = parseSubscriptionDeviceLogs(record.devicesJson).filterNot { it.installId == installId }
        db.collection("subscriptionCodes").document(record.id).update(
            mapOf(
                "activeInstallIds" to nextIds,
                "devicesJson" to encodeSubscriptionDeviceLogs(nextLogs),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/${record.id}")
        Result.failure(e)
    }

    suspend fun freeAllCodeDeviceSlots(record: SubscriptionCodeRecord): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.collection("subscriptionCodes").document(record.id).update(
            mapOf(
                "activeInstallIds" to emptyList<String>(),
                "devicesJson" to "[]",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/${record.id}")
        Result.failure(e)
    }

    suspend fun saveSubscriptionCodeControlPanel(
        record: SubscriptionCodeRecord,
        label: String,
        maxDevices: Int,
        active: Boolean,
        featureFlags: Map<String, Boolean>,
        controlConfig: SubscriptionCodeControlConfig,
    ): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val safeMax = maxDevices.coerceIn(record.activeInstallIds.size.coerceAtLeast(1), 999)
        db.collection("subscriptionCodes").document(record.id).update(
            mapOf(
                "label" to label.trim().take(120),
                "maxDevices" to safeMax,
                "status" to if (active) "active" else "revoked",
                "featuresJson" to encodeClinicFeatureFlags(featureFlags),
                "controlJson" to encodeSubscriptionCodeControlJson(controlConfig),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "update", "subscriptionCodes/${record.id}")
        Result.failure(e)
    }

    suspend fun deleteSubscriptionCode(codeId: String): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.collection("subscriptionCodes").document(codeId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "delete", "subscriptionCodes/$codeId")
        Result.failure(e)
    }

    fun observeBroadcastConfig(): Flow<CloudBroadcastConfig> =
        db.collection("cloudConfig").document("broadcast")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) CloudBroadcastConfig()
                else snap.toObject(CloudBroadcastConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: CloudBroadcastConfig()
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                logFirestoreError(firestoreError ?: error, "get", "cloudConfig/broadcast")
                emit(CloudBroadcastConfig())
            }

    suspend fun saveBroadcastConfig(config: CloudBroadcastConfig): Result<Unit> = try {
        val currentUser = auth.currentUser
            ?: error("Sign in with Owner Google account ($OWNER_MASTER_EMAIL) first.")
        val cleanType = if (config.type in listOf("info", "offer", "urgent", "update")) config.type else "info"
        val cleanMode = if (config.targetMode == "selected") "selected" else "all"
        val cleanTargets = config.targetEmails
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.contains("@") }
            .distinct()
            .take(200)
        db.collection("cloudConfig").document("broadcast").set(
            mapOf(
                "id" to "broadcast",
                "active" to config.active,
                "title" to config.title.trim().take(120),
                "message" to config.message.trim().take(1000),
                "type" to cleanType,
                "targetMode" to cleanMode,
                "targetEmails" to cleanTargets,
                "ctaText" to config.ctaText.trim().take(40),
                "ctaUrl" to config.ctaUrl.trim().take(300),
                "revision" to System.currentTimeMillis(),
                "ownerUid" to currentUser.uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "write", "cloudConfig/broadcast")
        Result.failure(e)
    }

    fun observeRenewalConfig(): Flow<CloudRenewalConfig> =
        db.collection("cloudConfig").document("renewal")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) CloudRenewalConfig()
                else snap.toObject(CloudRenewalConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: CloudRenewalConfig()
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                logFirestoreError(firestoreError ?: error, "get", "cloudConfig/renewal")
                emit(CloudRenewalConfig())
            }

    suspend fun saveRenewalConfig(config: CloudRenewalConfig): Result<Unit> = try {
        val currentUser = auth.currentUser
            ?: error("Sign in with Owner Google account ($OWNER_MASTER_EMAIL) first.")
        db.collection("cloudConfig").document("renewal").set(
            mapOf(
                "id" to "renewal",
                "enabled" to config.enabled,
                "daysBeforeExpiry" to config.daysBeforeExpiry.coerceIn(1, 30),
                "upiId" to config.upiId.trim().take(100),
                "upiPayeeName" to config.upiPayeeName.trim().ifBlank { "MediRx Pro" }.take(100),
                "whatsappNumber" to config.whatsappNumber.trim().take(30),
                "monthlyAmount" to config.monthlyAmount.coerceIn(0, 999_999),
                "quarterlyAmount" to config.quarterlyAmount.coerceIn(0, 999_999),
                "yearlyAmount" to config.yearlyAmount.coerceIn(0, 999_999),
                "lifetimeAmount" to config.lifetimeAmount.coerceIn(0, 999_999),
                "customNote" to config.customNote.trim().take(300),
                "ownerUid" to currentUser.uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logFirestoreError(e, "write", "cloudConfig/renewal")
        Result.failure(e)
    }

    private fun logFirestoreError(exception: Throwable, operation: String, path: String) {
        val root = generateSequence(exception) { it.cause }
            .firstOrNull { it is FirebaseFirestoreException }
            ?: exception
        val user = runCatching { auth.currentUser }.getOrNull()
        val providers = user?.providerData?.map {
            JSONObject().put("providerId", it.providerId).put("email", it.email)
        } ?: emptyList()
        val info = JSONObject()
            .put("error", root.message ?: root.toString())
            .put("operationType", operation)
            .put("path", path)
            .put(
                "authInfo",
                JSONObject()
                    .put("userId", user?.uid)
                    .put("email", user?.email)
                    .put("emailVerified", user?.isEmailVerified)
                    .put("providerInfo", JSONArray(providers)),
            )
        Log.e("AdminFirestoreError", info.toString())
    }

    companion object {
        fun seatIdForEmail(email: String): String {
            val clean = email.trim().lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(100)
            return "seat_${clean.ifBlank { "clinic" }}"
        }
    }
}

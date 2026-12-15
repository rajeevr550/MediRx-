package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.SubscriptionPlan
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val TAG = "CloudCentralRepo"
private const val DAY_MS = 24L * 60L * 60L * 1000L

class CloudCentralRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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
            handleFirestoreError(firestoreError ?: error, OperationType.LIST, "clinicSeats")
            throw (firestoreError ?: error)
        }

    fun observeCustomerSeatByEmail(email: String): Flow<ClinicSeat?> {
        val normalized = email.trim().lowercase(Locale.US)
        if (normalized.isBlank()) return flow { emit(null) }
        return db.collection("clinicSeats")
            .whereEqualTo("customerEmail", normalized)
            .limit(1)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.firstOrNull()
                    ?.toObject(ClinicSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "clinicSeats?customerEmail=$normalized")
                throw (firestoreError ?: error)
            }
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
            ?: error("Sign in with Google as Owner (${OWNER_MASTER_EMAIL}) first.")
        val cleanEmail = customerEmail.trim().lowercase(Locale.US)
        require(cleanEmail.contains("@") && cleanEmail.length in 3..160) {
            "Enter a valid Google email address."
        }
        val cleanClinic = clinicName.trim().ifBlank { "MediRx Clinic" }.take(160)
        val cleanName = customerName.trim().take(120)
        val cleanPhone = phone.trim().take(40)
        val cleanNotes = notes.trim().take(500)
        val cleanPlan = SubscriptionPlan.fromCode(planCode)?.code ?: SubscriptionPlan.TRIAL.code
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
        handleFirestoreError(e, OperationType.WRITE, "clinicSeats")
        Result.failure(e)
    }

    suspend fun extendSeat(seat: ClinicSeat, plan: SubscriptionPlan): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val now = System.currentTimeMillis()
        val nextExpiry = if (plan == SubscriptionPlan.LIFETIME) {
            now + 365_000L * DAY_MS
        } else {
            val base = if (seat.expiresAtMillis > now && !seat.isLifetime) seat.expiresAtMillis else now
            base + plan.durationDays.toLong() * DAY_MS
        }
        val path = "clinicSeats/${seat.id}"
        db.document(path).update(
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
        handleFirestoreError(e, OperationType.UPDATE, "clinicSeats/${seat.id}")
        Result.failure(e)
    }

    suspend fun setSeatStatus(seatId: String, active: Boolean): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        val path = "clinicSeats/$seatId"
        db.document(path).update(
            mapOf(
                "status" to if (active) "active" else "suspended",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun deleteSeat(seatId: String): Result<Unit> = try {
        requireNotNull(auth.currentUser) { "Owner must be signed in." }
        db.collection("clinicSeats").document(seatId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun recordCustomerLoginHeartbeat(seatId: String): Result<Unit> = try {
        val path = "clinicSeats/$seatId"
        db.document(path).update(
            mapOf(
                "lastLoginAtMillis" to System.currentTimeMillis(),
                "lastDevicePlatform" to "android",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "clinicSeats/$seatId")
        Result.failure(e)
    }

    suspend fun pushWorkspaceSnapshot(
        seatId: String,
        customerEmail: String,
        clinicName: String,
        backupJson: String,
        recordCount: Int,
    ): Result<Unit> = try {
        val currentUser = auth.currentUser ?: error("Sign in with Google first.")
        val cleanSeatId = seatId.ifBlank { "owner_master" }
        val docRef = db.collection("clinicWorkspaces").document(cleanSeatId)
        val existingSnap = docRef.get().await()

        if (existingSnap.exists()) {
            docRef.update(
                mapOf(
                    "clinicName" to clinicName.trim().take(160),
                    "backupJson" to backupJson,
                    "recordCount" to recordCount.coerceAtLeast(0).toLong(),
                    "updatedByUid" to currentUser.uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "seatId" to cleanSeatId,
                    "customerEmail" to customerEmail.trim().lowercase(Locale.US),
                    "clinicName" to clinicName.trim().take(160),
                    "backupJson" to backupJson,
                    "recordCount" to recordCount.coerceAtLeast(0).toLong(),
                    "updatedByUid" to currentUser.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "clinicWorkspaces/$seatId")
        Result.failure(e)
    }

    suspend fun pullWorkspaceSnapshot(seatId: String): Result<String?> = try {
        val cleanSeatId = seatId.ifBlank { "owner_master" }
        val snap = db.collection("clinicWorkspaces").document(cleanSeatId).get().await()
        if (!snap.exists()) {
            Result.success(null)
        } else {
            Result.success(snap.getString("backupJson"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "clinicWorkspaces/$seatId")
        Result.failure(e)
    }

    fun observeCustomerSuperAdmin(seatId: String): Flow<CustomerSuperAdminConfig?> {
        val cleanSeatId = seatId.trim()
        if (cleanSeatId.isBlank()) return flow { emit(null) }
        return db.collection("customerSuperAdmins").document(cleanSeatId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CustomerSuperAdminConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "customerSuperAdmins/$cleanSeatId")
                emit(null)
            }
    }

    fun observeBroadcastConfig(): Flow<CloudBroadcastConfig?> =
        db.collection("cloudConfig").document("broadcast")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudBroadcastConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "cloudConfig/broadcast")
                emit(null)
            }

    fun observeRenewalConfig(): Flow<CloudRenewalConfig?> =
        db.collection("cloudConfig").document("renewal")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudRenewalConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "cloudConfig/renewal")
                emit(null)
            }

    fun observeSubscriptionCode(codeHash: String): Flow<CloudSubscriptionCodeState?> {
        val cleanHash = codeHash.trim().uppercase(Locale.US)
        if (cleanHash.length < 16) return flow { emit(null) }
        return db.collection("subscriptionCodes").document(cleanHash)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudSubscriptionCodeState::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "subscriptionCodes/$cleanHash")
                emit(null)
            }
    }

    suspend fun pushCustomerSuperAdmin(
        seatId: String,
        customerEmail: String,
        config: CustomerSuperAdminConfig,
    ): Result<Unit> = try {
        val currentUser = auth.currentUser ?: error("Sign in with Google first.")
        val cleanSeatId = seatId.trim()
        require(cleanSeatId.isNotBlank()) { "Valid seatId is required." }
        val cleanEmail = customerEmail.trim().lowercase(Locale.US)
        val docRef = db.collection("customerSuperAdmins").document(cleanSeatId)
        val existingSnap = docRef.get().await()

        val commonFields = mapOf(
            "appName" to config.appName.trim().take(60),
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
            "mastersJson" to config.mastersJson.take(480_000),
            "updatedBy" to "customer",
            "updatedByUid" to currentUser.uid,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        if (existingSnap.exists()) {
            docRef.update(commonFields).await()
        } else {
            val fullPayload = HashMap<String, Any>(commonFields)
            fullPayload["seatId"] = cleanSeatId
            fullPayload["customerEmail"] = cleanEmail
            fullPayload["superAdminEnabled"] = true
            fullPayload["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(fullPayload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "customerSuperAdmins/$seatId")
        Result.failure(e)
    }

    data class SubscriptionCodeClaimResult(
        val success: Boolean,
        val notSignedIn: Boolean = false,
        val hardReject: Boolean = false,
        val usedCount: Int = 0,
        val maxDevices: Int = 0,
        val message: String = "",
    )

    suspend fun claimSubscriptionCodeSlot(
        codeHash: String,
        installId: String,
        expectedMaxDevices: Int,
    ): SubscriptionCodeClaimResult {
        val currentUser = auth.currentUser
            ?: return SubscriptionCodeClaimResult(
                success = false,
                notSignedIn = true,
                message = "Sign in with Google first to verify device limit.",
            )
        val userEmail = currentUser.email.orEmpty().trim().lowercase(Locale.US)
        val docRef = db.collection("subscriptionCodes").document(codeHash)

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    return@runTransaction SubscriptionCodeClaimResult(
                        success = false,
                        hardReject = true,
                        message = "Subscription code not registered in Cloud Central. Contact Provider.",
                    )
                }
                val status = snap.getString("status").orEmpty()
                if (status.equals("revoked", ignoreCase = true)) {
                    return@runTransaction SubscriptionCodeClaimResult(
                        success = false,
                        hardReject = true,
                        message = "This subscription code has been revoked by Owner.",
                    )
                }
                val allowedMax = (snap.getLong("maxDevices")?.toInt()?.takeIf { it > 0 } ?: expectedMaxDevices).coerceAtLeast(1)
                @Suppress("UNCHECKED_CAST")
                val currentIds = (snap.get("activeInstallIds") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableList()
                    ?: mutableListOf()

                val alreadyPresent = currentIds.contains(installId)
                if (!alreadyPresent && currentIds.size >= allowedMax) {
                    return@runTransaction SubscriptionCodeClaimResult(
                        success = false,
                        hardReject = true,
                        usedCount = currentIds.size,
                        maxDevices = allowedMax,
                        message = "Ye activation code max $allowedMax device(s) ke liye hai aur ${currentIds.size}/$allowedMax device(s) par pehle hi active ho chuka hai. Isse zyada devices par login nahi ho sakta.",
                    )
                }

                if (!alreadyPresent) {
                    currentIds.add(installId)
                }

                val existingLogs = runCatching {
                    JSONArray(snap.getString("devicesJson") ?: "[]")
                }.getOrDefault(JSONArray())
                val filteredLogs = JSONArray()
                for (i in 0 until existingLogs.length()) {
                    val obj = existingLogs.optJSONObject(i) ?: continue
                    if (obj.optString("installId", "") != installId) {
                        filteredLogs.put(obj)
                    }
                }
                filteredLogs.put(
                    JSONObject()
                        .put("installId", installId)
                        .put("platform", "android")
                        .put("email", userEmail)
                        .put("activatedAtMillis", System.currentTimeMillis())
                )

                tx.update(
                    docRef,
                    mapOf(
                        "activeInstallIds" to currentIds,
                        "devicesJson" to filteredLogs.toString().take(48_000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                SubscriptionCodeClaimResult(
                    success = true,
                    usedCount = currentIds.size,
                    maxDevices = allowedMax,
                )
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subscriptionCodes/$codeHash")
            SubscriptionCodeClaimResult(
                success = false,
                hardReject = false,
                message = e.localizedMessage ?: "Unable to verify device slot online.",
            )
        }
    }

    data class TrialLedgerResult(
        val success: Boolean,
        val trialStartedAtMs: Long = 0L,
        val expiresAtMs: Long = 0L,
        val isActive: Boolean = false,
        val alreadyExhausted: Boolean = false,
        val message: String = "",
    )

    suspend fun claimOrRestoreTrialLedger(
        deviceHash: String,
        installId: String,
        localTrialStartedAtMs: Long,
        localExpiresAtMs: Long,
    ): TrialLedgerResult {
        val currentUser = auth.currentUser
            ?: return TrialLedgerResult(
                success = false,
                message = "Sign in with Google to verify your 1-time 7-Day Free Trial.",
            )
        if (!currentUser.isEmailVerified) {
            return TrialLedgerResult(
                success = false,
                message = "Verified Google account required to start 7-Day Free Trial.",
            )
        }
        val cleanEmail = currentUser.email.orEmpty().trim().lowercase(Locale.US)
        if (cleanEmail.isBlank()) {
            return TrialLedgerResult(success = false, message = "Google email missing.")
        }

        val emailHash = sha256Hex("MEDIRX_USER_V1|$cleanEmail")
        val devClaimId = "dev_$deviceHash"
        val usrClaimId = "usr_$emailHash"
        val devRef = db.collection("trialClaims").document(devClaimId)
        val usrRef = db.collection("trialClaims").document(usrClaimId)
        val trialDurationMs = 7L * DAY_MS
        val now = System.currentTimeMillis()

        fun resolveDocWindow(snap: DocumentSnapshot): Pair<Long, Long>? {
            if (!snap.exists()) return null
            val storedStart = snap.getLong("trialStartedAtMs") ?: 0L
            val storedEnd = snap.getLong("expiresAtMs") ?: 0L
            val serverTs = snap.getTimestamp("createdAt")?.toDate()?.time ?: 0L
            val effStart = when {
                storedStart > 0L -> storedStart
                serverTs > 0L -> serverTs
                else -> now
            }
            val effEnd = when {
                storedEnd > 0L -> minOf(storedEnd, effStart + trialDurationMs)
                else -> effStart + trialDurationMs
            }
            return effStart to effEnd
        }

        return try {
            val txOutcome = db.runTransaction { tx ->
                val devSnap = tx.get(devRef)
                val usrSnap = tx.get(usrRef)

                val devWin = resolveDocWindow(devSnap)
                val usrWin = resolveDocWindow(usrSnap)

                if (devWin != null || usrWin != null) {
                    val existing = listOfNotNull(devWin, usrWin).minBy { it.first }
                    // Backfill missing counterpart doc only if the recovered trial is still active
                    if (existing.second > now) {
                        if (devWin == null) {
                            tx.set(
                                devRef,
                                mapOf(
                                    "claimId" to devClaimId,
                                    "claimType" to "device",
                                    "deviceHash" to deviceHash,
                                    "emailHash" to emailHash,
                                    "installId" to installId.take(32),
                                    "email" to cleanEmail,
                                    "trialStartedAtMs" to existing.first,
                                    "expiresAtMs" to existing.second,
                                    "platform" to "android",
                                    "ownerUid" to currentUser.uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        }
                        if (usrWin == null) {
                            tx.set(
                                usrRef,
                                mapOf(
                                    "claimId" to usrClaimId,
                                    "claimType" to "email",
                                    "deviceHash" to deviceHash,
                                    "emailHash" to emailHash,
                                    "installId" to installId.take(32),
                                    "email" to cleanEmail,
                                    "trialStartedAtMs" to existing.first,
                                    "expiresAtMs" to existing.second,
                                    "platform" to "android",
                                    "ownerUid" to currentUser.uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        }
                    }
                    return@runTransaction Triple(false, existing.first, existing.second)
                }

                // Neither device nor email has claimed yet.
                // If migrating an active/expired pre-update local trial, preserve it; otherwise 0L -> serverTimestamp!
                val safeStart = if (localTrialStartedAtMs > 0L) {
                    localTrialStartedAtMs.coerceAtMost(now)
                } else {
                    0L
                }
                val safeEnd = if (safeStart > 0L) {
                    localExpiresAtMs.coerceIn(safeStart, safeStart + trialDurationMs)
                } else {
                    0L
                }

                val basePayload = mapOf(
                    "deviceHash" to deviceHash,
                    "emailHash" to emailHash,
                    "installId" to installId.take(32),
                    "email" to cleanEmail,
                    "trialStartedAtMs" to safeStart,
                    "expiresAtMs" to safeEnd,
                    "platform" to "android",
                    "ownerUid" to currentUser.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.set(
                    devRef,
                    HashMap<String, Any>(basePayload).apply {
                        put("claimId", devClaimId)
                        put("claimType", "device")
                    },
                )
                tx.set(
                    usrRef,
                    HashMap<String, Any>(basePayload).apply {
                        put("claimId", usrClaimId)
                        put("claimType", "email")
                    },
                )
                Triple(safeStart == 0L, safeStart, safeEnd)
            }.await()

            var resolvedStart = txOutcome.second
            var resolvedEnd = txOutcome.third
            if (txOutcome.first || resolvedStart <= 0L) {
                val freshSnap = devRef.get().await()
                val serverMs = freshSnap.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                resolvedStart = serverMs
                resolvedEnd = serverMs + trialDurationMs
            }

            val evalNow = System.currentTimeMillis()
            val stillActive = resolvedEnd > evalNow
            val msg = if (stillActive) {
                ""
            } else {
                "Is device ya Google account par 7-Day Free Trial pehle hi samapt ho chuka hai. App reinstall karne par naya trial nahi milta."
            }
            TrialLedgerResult(
                success = true,
                trialStartedAtMs = resolvedStart,
                expiresAtMs = resolvedEnd,
                isActive = stillActive,
                alreadyExhausted = !stillActive,
                message = msg,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "trialClaims/$devClaimId")
            TrialLedgerResult(
                success = false,
                message = e.localizedMessage ?: "Unable to verify trial history online.",
            )
        }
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

        private fun sha256Hex(input: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

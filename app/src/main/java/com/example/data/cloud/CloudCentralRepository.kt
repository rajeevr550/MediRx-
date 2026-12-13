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

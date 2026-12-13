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

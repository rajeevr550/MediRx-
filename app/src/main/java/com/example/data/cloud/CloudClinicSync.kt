package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.repository.ClinicRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

private const val TAG = "CloudClinicSync"

object CloudClinicSync {
    private fun getFirestore(context: Context): FirebaseFirestore {
        return FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    }

    suspend fun publishClinicData(
        context: Context,
        joinCode: String,
        repository: ClinicRepository,
    ): Result<Unit> {
        val code = joinCode.trim().uppercase()
        return try {
            if (code.length < 4) throw IllegalArgumentException("Join code must be at least 4 characters.")
            val uid = Firebase.auth.currentUser?.uid
                ?: throw IllegalStateException("Please sign in with Google first to publish to Cloud Sync.")

            val jsonBackup = repository.exportJsonBackup()
            val db = getFirestore(context)
            val docData = mapOf(
                "joinCode" to code,
                "updatedAtMillis" to System.currentTimeMillis(),
                "backupJson" to jsonBackup,
                "ownerUid" to uid,
            )
            db.collection("clinic_shares").document(code).set(docData).await()
            Log.d(TAG, "Successfully published clinic backup to join code: $code")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "clinic_shares/$code")
            Result.failure(e)
        }
    }

    suspend fun pullAndMergeClinicData(
        context: Context,
        joinCode: String,
        repository: ClinicRepository,
    ): Result<Int> {
        val code = joinCode.trim().uppercase()
        return try {
            if (code.length < 4) throw IllegalArgumentException("Join code must be at least 4 characters.")
            if (Firebase.auth.currentUser == null) {
                throw IllegalStateException("Please sign in with Google first to sync from Cloud.")
            }

            val db = getFirestore(context)
            val snapshot = db.collection("clinic_shares").document(code).get().await()
            if (!snapshot.exists()) {
                throw IllegalStateException("No shared clinic found for join code '$code'.")
            }

            val backupJson = snapshot.getString("backupJson")
                ?: throw IllegalStateException("Shared clinic data is empty or invalid.")

            val resultCount = repository.importJsonBackup(backupJson).getOrThrow()
            Log.d(TAG, "Successfully pulled and merged $resultCount records from join code: $code")
            Result.success(resultCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "clinic_shares/$code")
            Result.failure(e)
        }
    }
}

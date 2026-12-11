package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import com.example.data.repository.ClinicRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

private const val TAG = "CloudClinicSync"

object CloudClinicSync {
    private fun getFirestore(context: Context): FirebaseFirestore {
        return FirebaseFirestore.getInstance()
    }

    suspend fun publishClinicData(context: Context, joinCode: String, repository: ClinicRepository): Result<Unit> {
        return runCatching {
            val code = joinCode.trim().uppercase()
            if (code.length < 4) throw IllegalArgumentException("Join code must be at least 4 characters.")
            
            val jsonBackup = repository.exportJsonBackup()
            val db = getFirestore(context)
            
            val docData = mapOf(
                "joinCode" to code,
                "updatedAtMillis" to System.currentTimeMillis(),
                "backupJson" to jsonBackup,
            )
            db.collection("clinic_shares").document(code).set(docData).await()
            Log.d(TAG, "Successfully published clinic backup to join code: $code")
        }
    }

    suspend fun pullAndMergeClinicData(context: Context, joinCode: String, repository: ClinicRepository): Result<Int> {
        return runCatching {
            val code = joinCode.trim().uppercase()
            if (code.length < 4) throw IllegalArgumentException("Join code must be at least 4 characters.")

            val db = getFirestore(context)
            val snapshot = db.collection("clinic_shares").document(code).get().await()
            if (!snapshot.exists()) {
                throw IllegalStateException("No shared clinic found for join code '$code'.")
            }

            val backupJson = snapshot.getString("backupJson")
                ?: throw IllegalStateException("Shared clinic data is empty or invalid.")

            val resultCount = repository.importJsonBackup(backupJson).getOrThrow()
            Log.d(TAG, "Successfully pulled and merged $resultCount records from join code: $code")
            resultCount
        }
    }
}

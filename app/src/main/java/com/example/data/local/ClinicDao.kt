package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClinicDao {
    @Query("SELECT * FROM clinic_profile WHERE id = 1 LIMIT 1")
    fun observeClinicProfile(): Flow<ClinicProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClinicProfile(profile: ClinicProfileEntity)

    @Query("SELECT * FROM prescriptions ORDER BY updatedAtMillis DESC, localId DESC")
    fun observeAllPrescriptions(): Flow<List<PrescriptionEntity>>

    @Query("SELECT rxId FROM prescriptions WHERE rxId LIKE :prefixPattern")
    suspend fun getRxIdsByPrefix(prefixPattern: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrescription(entity: PrescriptionEntity): Long

    @Update
    suspend fun updatePrescription(entity: PrescriptionEntity)

    @Query("DELETE FROM prescriptions WHERE localId = :localId")
    suspend fun deletePrescriptionById(localId: Long)

    @Query("SELECT * FROM saved_medicines ORDER BY usageCount DESC, lastUsedMillis DESC")
    fun observeSavedMedicines(): Flow<List<SavedMedicineEntity>>

    @Query("SELECT * FROM saved_medicines WHERE normalizedKey = :key LIMIT 1")
    suspend fun getSavedMedicineByKey(key: String): SavedMedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedMedicine(entity: SavedMedicineEntity)

    @Query("SELECT * FROM prescriptions")
    suspend fun getAllPrescriptionsOnce(): List<PrescriptionEntity>
}

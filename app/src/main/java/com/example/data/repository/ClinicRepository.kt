package com.example.data.repository

import com.example.data.local.ClinicDao
import com.example.data.local.ClinicProfileEntity
import com.example.data.local.PrescriptionEntity
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.Locale

class ClinicRepository(private val clinicDao: ClinicDao) {
    val clinicProfile: Flow<ClinicProfile> = clinicDao.observeClinicProfile().map { entity ->
        entity?.toDomain() ?: ClinicProfile()
    }

    val prescriptions: Flow<List<PrescriptionRecord>> = clinicDao.observeAllPrescriptions().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun saveClinicProfile(profile: ClinicProfile) {
        clinicDao.upsertClinicProfile(ClinicProfileEntity.fromDomain(profile))
    }

    suspend fun savePrescription(record: PrescriptionRecord): PrescriptionRecord {
        val now = System.currentTimeMillis()
        return if (record.localId == 0L) {
            val toInsert = record.copy(createdAtMillis = now, updatedAtMillis = now)
            val generatedId = clinicDao.insertPrescription(PrescriptionEntity.fromDomain(toInsert))
            toInsert.copy(localId = generatedId)
        } else {
            val toUpdate = record.copy(updatedAtMillis = now)
            clinicDao.updatePrescription(PrescriptionEntity.fromDomain(toUpdate))
            toUpdate
        }
    }

    suspend fun deletePrescription(localId: Long) {
        clinicDao.deletePrescriptionById(localId)
    }

    suspend fun generateNextRxId(year: Int = Calendar.getInstance().get(Calendar.YEAR)): String {
        val prefix = "RX-$year-"
        val existingIds = clinicDao.getRxIdsByPrefix("$prefix%")
        val maxSequence = existingIds.mapNotNull { id ->
            id.removePrefix(prefix).toIntOrNull()
        }.maxOrNull() ?: 0
        return String.format(Locale.US, "%s%03d", prefix, maxSequence + 1)
    }
}

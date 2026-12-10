package com.example.data.repository

import com.example.data.local.ClinicDao
import com.example.data.local.ClinicProfileEntity
import com.example.data.local.PrescriptionEntity
import com.example.data.local.ProtocolTemplateEntity
import com.example.data.local.SavedMedicineEntity
import com.example.data.model.ClinicProfile
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.MedicineItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.ProtocolTemplateDefaults
import com.example.data.model.RxCatalog
import com.example.data.model.SavedMedicine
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

    val savedMedicines: Flow<List<SavedMedicine>> = clinicDao.observeSavedMedicines().map { list ->
        list.map { it.toDomain() }
    }

    val protocolTemplates: Flow<List<CustomProtocolTemplate>> = clinicDao.observeProtocolTemplates().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun saveClinicProfile(profile: ClinicProfile) {
        clinicDao.upsertClinicProfile(ClinicProfileEntity.fromDomain(profile))
    }

    suspend fun savePrescription(record: PrescriptionRecord): PrescriptionRecord {
        val now = System.currentTimeMillis()
        val saved = if (record.localId == 0L) {
            val toInsert = record.copy(createdAtMillis = now, updatedAtMillis = now)
            val generatedId = clinicDao.insertPrescription(PrescriptionEntity.fromDomain(toInsert))
            toInsert.copy(localId = generatedId)
        } else {
            val toUpdate = record.copy(updatedAtMillis = now)
            clinicDao.updatePrescription(PrescriptionEntity.fromDomain(toUpdate))
            toUpdate
        }
        learnMedicines(saved.medicines, now)
        return saved
    }

    suspend fun learnMedicines(medicines: List<MedicineItem>, timestampMillis: Long = System.currentTimeMillis()) {
        for (med in medicines) {
            val cleanName = med.name.trim()
            if (cleanName.length < 2) continue
            val key = cleanName.lowercase(Locale.US)
            val existing = clinicDao.getSavedMedicineByKey(key)
            val entity = SavedMedicineEntity(
                normalizedKey = key,
                fullName = cleanName,
                shortName = RxCatalog.buildShortName(cleanName),
                defaultDoseFrequency = med.doseFrequency.trim().ifBlank { existing?.defaultDoseFrequency ?: "1-0-1 (BD)" },
                defaultTiming = med.timingInstructions.trim().ifBlank { existing?.defaultTiming ?: "After Food" },
                defaultDuration = med.duration.trim().ifBlank { existing?.defaultDuration ?: "5 Days" },
                defaultHindiInstruction = med.hindiInstruction.trim().ifBlank { existing?.defaultHindiInstruction ?: "" },
                usageCount = (existing?.usageCount ?: 0) + 1,
                lastUsedMillis = timestampMillis,
            )
            clinicDao.upsertSavedMedicine(entity)
        }
    }

    suspend fun backfillSavedMedicinesFromHistory() {
        val all = clinicDao.getAllPrescriptionsOnce()
        for (entity in all) {
            val meds = PrescriptionEntity.decodeMedicines(entity.medicinesJson)
            for (med in meds) {
                val cleanName = med.name.trim()
                if (cleanName.length < 2) continue
                val key = cleanName.lowercase(Locale.US)
                if (clinicDao.getSavedMedicineByKey(key) == null) {
                    clinicDao.upsertSavedMedicine(
                        SavedMedicineEntity(
                            normalizedKey = key,
                            fullName = cleanName,
                            shortName = RxCatalog.buildShortName(cleanName),
                            defaultDoseFrequency = med.doseFrequency.trim().ifBlank { "1-0-1 (BD)" },
                            defaultTiming = med.timingInstructions.trim().ifBlank { "After Food" },
                            defaultDuration = med.duration.trim().ifBlank { "5 Days" },
                            defaultHindiInstruction = med.hindiInstruction.trim(),
                            usageCount = 1,
                            lastUsedMillis = entity.updatedAtMillis,
                        )
                    )
                }
            }
        }
    }

    suspend fun deletePrescription(localId: Long) {
        clinicDao.deletePrescriptionById(localId)
    }

    suspend fun seedStarterProtocolsIfNeeded() {
        if (clinicDao.getProtocolTemplatesCount() == 0) {
            ProtocolTemplateDefaults.starterTemplates.forEach { template ->
                clinicDao.upsertProtocolTemplate(ProtocolTemplateEntity.fromDomain(template))
            }
        }
    }

    suspend fun saveProtocolTemplate(template: CustomProtocolTemplate) {
        clinicDao.upsertProtocolTemplate(ProtocolTemplateEntity.fromDomain(template))
    }

    suspend fun deleteProtocolTemplate(id: String) {
        clinicDao.deleteProtocolTemplateById(id)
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

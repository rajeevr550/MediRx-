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
import com.example.util.RxPrintHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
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

    suspend fun deleteAllPrescriptions() {
        clinicDao.deleteAllPrescriptions()
    }

    suspend fun upsertSavedMedicineAdmin(
        oldKey: String?,
        fullName: String,
        doseFrequency: String,
        timing: String,
        duration: String,
        hindiInstruction: String,
    ) {
        val cleanName = fullName.trim()
        if (cleanName.length < 2) return
        val newKey = cleanName.lowercase(Locale.US)
        if (!oldKey.isNullOrBlank() && oldKey != newKey) {
            clinicDao.deleteSavedMedicineByKey(oldKey)
        }
        val existing = clinicDao.getSavedMedicineByKey(newKey)
        clinicDao.upsertSavedMedicine(
            SavedMedicineEntity(
                normalizedKey = newKey,
                fullName = cleanName,
                shortName = RxCatalog.buildShortName(cleanName),
                defaultDoseFrequency = doseFrequency.trim().ifBlank { "1-0-1 (BD)" },
                defaultTiming = timing.trim().ifBlank { "After Food" },
                defaultDuration = duration.trim().ifBlank { "5 Days" },
                defaultHindiInstruction = hindiInstruction.trim(),
                usageCount = existing?.usageCount ?: 1,
                lastUsedMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteSavedMedicine(normalizedKey: String) {
        clinicDao.deleteSavedMedicineByKey(normalizedKey)
    }

    suspend fun replaceSavedMedicinesFromCloud(meds: List<SavedMedicine>) {
        val existingByKey = clinicDao.getAllSavedMedicinesOnce().associateBy { it.normalizedKey }
        val incomingByKey = meds.mapNotNull { m ->
            val clean = m.fullName.trim()
            if (clean.length < 2) null else clean.lowercase(Locale.US) to m.copy(
                normalizedKey = clean.lowercase(Locale.US),
                fullName = clean,
                shortName = RxCatalog.buildShortName(clean),
            )
        }.toMap()

        existingByKey.keys.forEach { oldKey ->
            if (oldKey !in incomingByKey) {
                clinicDao.deleteSavedMedicineByKey(oldKey)
            }
        }
        val now = System.currentTimeMillis()
        incomingByKey.forEach { (key, item) ->
            val prev = existingByKey[key]
            clinicDao.upsertSavedMedicine(
                SavedMedicineEntity(
                    normalizedKey = key,
                    fullName = item.fullName,
                    shortName = item.shortName,
                    defaultDoseFrequency = item.defaultDoseFrequency.ifBlank { prev?.defaultDoseFrequency ?: "1-0-1 (BD)" },
                    defaultTiming = item.defaultTiming.ifBlank { prev?.defaultTiming ?: "After Food" },
                    defaultDuration = item.defaultDuration.ifBlank { prev?.defaultDuration ?: "5 Days" },
                    defaultHindiInstruction = item.defaultHindiInstruction,
                    usageCount = prev?.usageCount ?: 1,
                    lastUsedMillis = prev?.lastUsedMillis ?: now,
                )
            )
        }
    }

    suspend fun seedStarterProtocolsIfNeeded() {
        if (clinicDao.getProtocolTemplatesCount() == 0) {
            ProtocolTemplateDefaults.starterTemplates.forEach { template ->
                clinicDao.upsertProtocolTemplate(ProtocolTemplateEntity.fromDomain(template))
            }
        }
    }

    suspend fun restoreStarterProtocols() {
        ProtocolTemplateDefaults.starterTemplates.forEach { template ->
            clinicDao.upsertProtocolTemplate(ProtocolTemplateEntity.fromDomain(template))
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

    suspend fun exportJsonBackup(): String {
        val profile = clinicDao.getClinicProfileOnce()?.toDomain()
        val prescriptions = clinicDao.getAllPrescriptionsOnce().map { it.toDomain() }
        val templates = clinicDao.getAllProtocolTemplatesOnce().map { it.toDomain() }
        val savedMeds = clinicDao.getAllSavedMedicinesOnce().map { it.toDomain() }

        val root = JSONObject()
        root.put("version", 1)
        root.put("exportTimestamp", System.currentTimeMillis())

        if (profile != null) {
            val pObj = JSONObject()
            pObj.put("clinicName", profile.clinicName)
            pObj.put("doctorName", profile.doctorName)
            pObj.put("qualification", profile.qualification)
            pObj.put("registrationNo", profile.registrationNo)
            pObj.put("address", profile.address)
            pObj.put("contactNumber", profile.contactNumber)
            pObj.put("hideHeaderOnPrint", profile.hideHeaderOnPrint)
            pObj.put("hideFooterOnPrint", profile.hideFooterOnPrint)
            pObj.put("hideWorkspaceHeader", profile.hideWorkspaceHeader)
            root.put("clinicProfile", pObj)
        }

        val rxArray = JSONArray()
        prescriptions.forEach { rx ->
            val obj = JSONObject()
            obj.put("rxId", rx.rxId)
            obj.put("dateIso", rx.dateIso)
            obj.put("followUpDateIso", rx.followUpDateIso)
            obj.put("patientName", rx.patientName)
            obj.put("ageValue", rx.ageValue)
            obj.put("ageUnit", rx.ageUnit.name)
            obj.put("gender", rx.gender.name)
            obj.put("phone", rx.phone)
            obj.put("address", rx.address)
            obj.put("bloodPressure", rx.bloodPressure)
            obj.put("weight", rx.weight)
            obj.put("pulse", rx.pulse)
            obj.put("spo2", rx.spo2)
            obj.put("diagnosis", rx.diagnosis)
            obj.put("consultationFee", rx.consultationFee)
            obj.put("paymentMode", rx.paymentMode.name)
            obj.put("createdAtMillis", rx.createdAtMillis)
            obj.put("updatedAtMillis", rx.updatedAtMillis)
            obj.put("labTestsJson", PrescriptionEntity.encodeLabTests(rx.labTests))
            obj.put("medicinesJson", PrescriptionEntity.encodeMedicines(rx.medicines))
            rxArray.put(obj)
        }
        root.put("prescriptions", rxArray)

        return root.toString(2)
    }

    suspend fun importJsonBackup(jsonString: String): Result<Int> {
        return runCatching {
            val root = JSONObject(jsonString)
            var importedCount = 0
            if (root.has("prescriptions")) {
                val array = root.getJSONArray("prescriptions")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val rxId = obj.optString("rxId", "")
                    if (rxId.isBlank()) continue
                    val record = PrescriptionRecord(
                        localId = 0L,
                        rxId = rxId,
                        dateIso = obj.optString("dateIso", RxPrintHelper.todayIso()),
                        followUpDateIso = obj.optString("followUpDateIso", ""),
                        patientName = obj.optString("patientName", ""),
                        ageValue = obj.optString("ageValue", ""),
                        ageUnit = com.example.data.model.AgeUnit.fromName(obj.optString("ageUnit", "Years")),
                        gender = com.example.data.model.Gender.fromName(obj.optString("gender", "Male")),
                        phone = obj.optString("phone", ""),
                        address = obj.optString("address", ""),
                        bloodPressure = obj.optString("bloodPressure", ""),
                        weight = obj.optString("weight", ""),
                        pulse = obj.optString("pulse", ""),
                        spo2 = obj.optString("spo2", ""),
                        diagnosis = obj.optString("diagnosis", ""),
                        labTests = PrescriptionEntity.decodeLabTests(obj.optString("labTestsJson", "[]")),
                        medicines = PrescriptionEntity.decodeMedicines(obj.optString("medicinesJson", "[]")),
                        consultationFee = obj.optInt("consultationFee", 0),
                        paymentMode = com.example.data.model.PaymentMode.fromName(obj.optString("paymentMode", "Cash")),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                    )
                    savePrescription(record)
                    importedCount++
                }
            }
            if (root.has("clinicProfile") && !root.isNull("clinicProfile")) {
                val pObj = root.getJSONObject("clinicProfile")
                val profile = ClinicProfile(
                    clinicName = pObj.optString("clinicName", "MediRx Care Clinic"),
                    doctorName = pObj.optString("doctorName", "Dr. Ananya Sharma"),
                    qualification = pObj.optString("qualification", ""),
                    registrationNo = pObj.optString("registrationNo", ""),
                    address = pObj.optString("address", ""),
                    contactNumber = pObj.optString("contactNumber", ""),
                    hideHeaderOnPrint = pObj.optBool("hideHeaderOnPrint", false),
                    hideFooterOnPrint = pObj.optBool("hideFooterOnPrint", false),
                    hideWorkspaceHeader = pObj.optBool("hideWorkspaceHeader", false),
                )
                saveClinicProfile(profile)
            }
            importedCount
        }
    }
}

private fun JSONObject.optBool(key: String, fallback: Boolean): Boolean {
    if (!has(key)) return fallback
    return try {
        getBoolean(key)
    } catch (_: Exception) {
        fallback
    }
}

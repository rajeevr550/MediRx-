package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AgeUnit
import com.example.data.model.ClinicProfile
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.data.model.PaymentMode
import com.example.data.model.PrescriptionRecord
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "clinic_profile")
data class ClinicProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val clinicName: String,
    val doctorName: String,
    val qualification: String,
    val registrationNo: String,
    val address: String,
    val contactNumber: String,
    val hideHeaderOnPrint: Boolean = false,
    val hideFooterOnPrint: Boolean = false,
    val hideWorkspaceHeader: Boolean = false,
) {
    fun toDomain(): ClinicProfile = ClinicProfile(
        clinicName = clinicName,
        doctorName = doctorName,
        qualification = qualification,
        registrationNo = registrationNo,
        address = address,
        contactNumber = contactNumber,
        hideHeaderOnPrint = hideHeaderOnPrint,
        hideFooterOnPrint = hideFooterOnPrint,
        hideWorkspaceHeader = hideWorkspaceHeader,
    )

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(profile: ClinicProfile): ClinicProfileEntity = ClinicProfileEntity(
            id = SINGLETON_ID,
            clinicName = profile.clinicName,
            doctorName = profile.doctorName,
            qualification = profile.qualification,
            registrationNo = profile.registrationNo,
            address = profile.address,
            contactNumber = profile.contactNumber,
            hideHeaderOnPrint = profile.hideHeaderOnPrint,
            hideFooterOnPrint = profile.hideFooterOnPrint,
            hideWorkspaceHeader = profile.hideWorkspaceHeader,
        )
    }
}

@Entity(tableName = "prescriptions")
data class PrescriptionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val rxId: String,
    val dateIso: String,
    val followUpDateIso: String = "",
    val patientName: String,
    val ageValue: String,
    val ageUnit: String,
    val gender: String,
    val phone: String,
    val address: String,
    val bloodPressure: String,
    val weight: String,
    val pulse: String,
    val spo2: String,
    val diagnosis: String,
    val labTestsJson: String = "[]",
    val medicinesJson: String,
    val consultationFee: Int = 0,
    val paymentMode: String = PaymentMode.CASH.name,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    fun toDomain(): PrescriptionRecord = PrescriptionRecord(
        localId = localId,
        rxId = rxId,
        dateIso = dateIso,
        followUpDateIso = followUpDateIso,
        patientName = patientName,
        ageValue = ageValue,
        ageUnit = AgeUnit.fromName(ageUnit),
        gender = Gender.fromName(gender),
        phone = phone,
        address = address,
        bloodPressure = bloodPressure,
        weight = weight,
        pulse = pulse,
        spo2 = spo2,
        diagnosis = diagnosis,
        labTests = decodeLabTests(labTestsJson),
        medicines = decodeMedicines(medicinesJson),
        consultationFee = consultationFee,
        paymentMode = PaymentMode.fromName(paymentMode),
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
    )

    companion object {
        fun fromDomain(record: PrescriptionRecord): PrescriptionEntity = PrescriptionEntity(
            localId = record.localId,
            rxId = record.rxId,
            dateIso = record.dateIso,
            followUpDateIso = record.followUpDateIso,
            patientName = record.patientName,
            ageValue = record.ageValue,
            ageUnit = record.ageUnit.name,
            gender = record.gender.name,
            phone = record.phone,
            address = record.address,
            bloodPressure = record.bloodPressure,
            weight = record.weight,
            pulse = record.pulse,
            spo2 = record.spo2,
            diagnosis = record.diagnosis,
            labTestsJson = encodeLabTests(record.labTests),
            medicinesJson = encodeMedicines(record.medicines),
            consultationFee = record.consultationFee,
            paymentMode = record.paymentMode.name,
            createdAtMillis = record.createdAtMillis,
            updatedAtMillis = record.updatedAtMillis,
        )

        fun encodeLabTests(tests: List<String>): String {
            val array = JSONArray()
            tests.map { it.trim() }.filter { it.isNotEmpty() }.forEach { array.put(it) }
            return array.toString()
        }

        fun decodeLabTests(rawJson: String): List<String> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val value = array.optString(i, "").trim()
                        if (value.isNotEmpty()) add(value)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeMedicines(items: List<MedicineItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("name", item.name)
                obj.put("doseFrequency", item.doseFrequency)
                obj.put("timingInstructions", item.timingInstructions)
                obj.put("duration", item.duration)
                obj.put("hindiInstruction", item.hindiInstruction)
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeMedicines(rawJson: String): List<MedicineItem> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        add(
                            MedicineItem(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                name = obj.optString("name", ""),
                                doseFrequency = obj.optString("doseFrequency", ""),
                                timingInstructions = obj.optString("timingInstructions", ""),
                                duration = obj.optString("duration", ""),
                                hindiInstruction = obj.optString("hindiInstruction", ""),
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Entity(tableName = "saved_medicines")
data class SavedMedicineEntity(
    @PrimaryKey val normalizedKey: String,
    val fullName: String,
    val shortName: String,
    val defaultDoseFrequency: String,
    val defaultTiming: String,
    val defaultDuration: String,
    val defaultHindiInstruction: String = "",
    val usageCount: Int,
    val lastUsedMillis: Long,
) {
    fun toDomain(): com.example.data.model.SavedMedicine = com.example.data.model.SavedMedicine(
        normalizedKey = normalizedKey,
        fullName = fullName,
        shortName = shortName,
        defaultDoseFrequency = defaultDoseFrequency,
        defaultTiming = defaultTiming,
        defaultDuration = defaultDuration,
        defaultHindiInstruction = defaultHindiInstruction,
        usageCount = usageCount,
        lastUsedMillis = lastUsedMillis,
    )
}

@Entity(tableName = "protocol_templates")
data class ProtocolTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val complaintsJson: String = "[]",
    val clinicalNotes: String = "",
    val labTestsJson: String = "[]",
    val medicinesJson: String = "[]",
    val isStarter: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toDomain(): com.example.data.model.CustomProtocolTemplate =
        com.example.data.model.CustomProtocolTemplate(
            id = id,
            name = name,
            complaints = decodeComplaints(complaintsJson),
            clinicalNotes = clinicalNotes,
            labTests = PrescriptionEntity.decodeLabTests(labTestsJson),
            medicines = PrescriptionEntity.decodeMedicines(medicinesJson),
            isStarter = isStarter,
            updatedAtMillis = updatedAtMillis,
        )

    companion object {
        fun fromDomain(template: com.example.data.model.CustomProtocolTemplate): ProtocolTemplateEntity =
            ProtocolTemplateEntity(
                id = template.id,
                name = template.name.trim(),
                complaintsJson = encodeComplaints(template.complaints),
                clinicalNotes = template.clinicalNotes.trim(),
                labTestsJson = PrescriptionEntity.encodeLabTests(template.labTests),
                medicinesJson = PrescriptionEntity.encodeMedicines(template.medicines),
                isStarter = template.isStarter,
                updatedAtMillis = template.updatedAtMillis,
            )

        fun encodeComplaints(items: List<com.example.data.model.ComplaintItem>): String {
            val array = JSONArray()
            items.forEach { item ->
                val text = item.text.trim()
                if (text.isNotEmpty()) {
                    val obj = JSONObject()
                    obj.put("id", item.id)
                    obj.put("text", text)
                    obj.put("duration", item.duration.trim())
                    array.put(obj)
                }
            }
            return array.toString()
        }

        fun decodeComplaints(rawJson: String): List<com.example.data.model.ComplaintItem> {
            if (rawJson.isBlank()) return emptyList()
            return try {
                val array = JSONArray(rawJson)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val text = obj.optString("text", "").trim()
                        if (text.isNotEmpty()) {
                            add(
                                com.example.data.model.ComplaintItem(
                                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                    text = text,
                                    duration = obj.optString("duration", "").trim(),
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}



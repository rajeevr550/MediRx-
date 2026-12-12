package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.ClinicProfile
import com.example.data.model.CustomProtocolTemplate
import com.example.data.model.PrescriptionRecord
import com.example.data.model.SavedMedicine
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Manages Smart Weekly Auto-Backup Reminder state and 1-Tap Full Clinic Snapshot JSON export.
 */
object ClinicBackupManager {
    private const val PREFS_NAME = "medirx_backup_tracker_prefs"
    private const val KEY_LAST_BACKUP_MS = "last_backup_millis"
    private const val KEY_SNOOZE_UNTIL_MS = "snooze_until_millis"
    private val REMINDER_INTERVAL_MS = TimeUnit.DAYS.toMillis(7)
    private val SNOOZE_DURATION_MS = TimeUnit.HOURS.toMillis(24)

    data class BackupStatus(
        val lastBackupMillis: Long,
        val daysSinceLastBackup: Int?,
        val isDue: Boolean,
        val lastBackupFormatted: String,
    )

    fun getStatus(context: Context, totalRecords: Int): BackupStatus {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong(KEY_LAST_BACKUP_MS, 0L)
        val snoozeUntil = prefs.getLong(KEY_SNOOZE_UNTIL_MS, 0L)
        val now = System.currentTimeMillis()
        val isSnoozed = snoozeUntil > now

        val daysSince = if (lastMs > 0L) {
            TimeUnit.MILLISECONDS.toDays((now - lastMs).coerceAtLeast(0L)).toInt()
        } else {
            null
        }
        val formatted = if (lastMs > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(lastMs))
        } else {
            "Never backed up"
        }

        val due = !isSnoozed && totalRecords >= 1 && (lastMs == 0L || (now - lastMs) >= REMINDER_INTERVAL_MS)
        return BackupStatus(
            lastBackupMillis = lastMs,
            daysSinceLastBackup = daysSince,
            isDue = due,
            lastBackupFormatted = formatted,
        )
    }

    fun markBackupCompleted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_MS, System.currentTimeMillis())
            .remove(KEY_SNOOZE_UNTIL_MS)
            .apply()
    }

    fun snoozeReminder(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZE_UNTIL_MS, System.currentTimeMillis() + SNOOZE_DURATION_MS)
            .apply()
    }

    fun defaultSnapshotFileName(): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "MediRx_Snapshot_$dateStr.json"
    }

    fun buildSnapshotJson(
        clinic: ClinicProfile,
        records: List<PrescriptionRecord>,
        savedMedicines: List<SavedMedicine>,
        customTemplates: List<CustomProtocolTemplate>,
    ): String {
        val root = JSONObject()
        root.put("formatVersion", 1)
        root.put("exportedAtIso", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("app", "MediRx Pro")

        root.put(
            "clinic",
            JSONObject().apply {
                put("clinicName", clinic.clinicName)
                put("doctorName", clinic.doctorName)
                put("qualification", clinic.qualification)
                put("registrationNo", clinic.registrationNo)
                put("address", clinic.address)
                put("contactNumber", clinic.contactNumber)
                put("hideHeaderOnPrint", clinic.hideHeaderOnPrint)
                put("hideFooterOnPrint", clinic.hideFooterOnPrint)
            },
        )

        val recordsArr = JSONArray()
        records.forEach { rec ->
            recordsArr.put(
                JSONObject().apply {
                    put("rxId", rec.rxId)
                    put("dateIso", rec.dateIso)
                    put("followUpDateIso", rec.followUpDateIso)
                    put("patientName", rec.patientName)
                    put("ageValue", rec.ageValue)
                    put("ageUnit", rec.ageUnit.label)
                    put("gender", rec.gender.label)
                    put("phone", rec.phone)
                    put("address", rec.address)
                    put("bp", rec.bloodPressure)
                    put("weight", rec.weight)
                    put("pulse", rec.pulse)
                    put("spo2", rec.spo2)
                    put("diagnosis", rec.diagnosis)
                    put("consultationFee", rec.consultationFee)
                    put("paymentMode", rec.paymentMode.label)
                    put("labTests", JSONArray(rec.labTests))
                    put(
                        "medicines",
                        JSONArray().apply {
                            rec.medicines.forEach { m ->
                                put(
                                    JSONObject().apply {
                                        put("name", m.name)
                                        put("dose", m.doseFrequency)
                                        put("timing", m.timingInstructions)
                                        put("duration", m.duration)
                                        put("hindiInstruction", m.hindiInstruction)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
        root.put("records", recordsArr)

        val savedMedsArr = JSONArray()
        savedMedicines.forEach { sm ->
            savedMedsArr.put(
                JSONObject().apply {
                    put("name", sm.fullName)
                    put("dose", sm.defaultDoseFrequency)
                    put("timing", sm.defaultTiming)
                    put("duration", sm.defaultDuration)
                    put("hindiInstruction", sm.defaultHindiInstruction)
                },
            )
        }
        root.put("savedMeds", savedMedsArr)

        val tplArr = JSONArray()
        customTemplates.forEach { t ->
            tplArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("complaints", JSONArray(t.complaints))
                    put("labTests", JSONArray(t.labTests))
                    put(
                        "medicines",
                        JSONArray().apply {
                            t.medicines.forEach { m ->
                                put(
                                    JSONObject().apply {
                                        put("name", m.name)
                                        put("dose", m.doseFrequency)
                                        put("timing", m.timingInstructions)
                                        put("duration", m.duration)
                                        put("hindiInstruction", m.hindiInstruction)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
        root.put("customTemplates", tplArr)

        return root.toString(2)
    }

    fun writeSnapshotToUri(context: Context, uri: Uri, jsonContent: String): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            markBackupCompleted(context)
            true
        } catch (_: Exception) {
            false
        }
    }
}

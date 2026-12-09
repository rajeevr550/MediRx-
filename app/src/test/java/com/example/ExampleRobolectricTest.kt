package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PrescriptionEntity
import com.example.data.model.AgeUnit
import com.example.data.model.ClinicProfile
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.RxCatalog
import com.example.util.RxPrintHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name resource is MediRx Pro`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MediRx Pro", appName)
    }

    @Test
    fun `medicine json round trip preserves all fields`() {
        val medicines = listOf(
            MedicineItem(
                id = "m1",
                name = "Tab. Paracetamol 500mg",
                doseFrequency = "1-0-1 (BD)",
                timingInstructions = "After Food",
                duration = "5 Days",
            ),
            MedicineItem(
                id = "m2",
                name = "Cap. Omeprazole 20mg",
                doseFrequency = "1-0-0 (OD)",
                timingInstructions = "Empty Stomach",
                duration = "7 Days",
            ),
        )
        val encoded = PrescriptionEntity.encodeMedicines(medicines)
        val decoded = PrescriptionEntity.decodeMedicines(encoded)
        assertEquals(medicines, decoded)
    }

    @Test
    fun `autocomplete suggests matching clinical drugs`() {
        val suggestions = RxCatalog.suggestMedicines("Paracetamol")
        assertTrue(suggestions.any { it.contains("Paracetamol", ignoreCase = true) })
    }

    @Test
    fun `A4 html generator includes letterhead, patient, vitals, and medicines`() {
        val clinic = ClinicProfile(clinicName = "Greenleaf Clinic", doctorName = "Dr. Patel")
        val record = PrescriptionRecord(
            localId = 1L,
            rxId = "RX-2026-001",
            dateIso = "2026-12-09",
            patientName = "Rohan Mehta",
            ageValue = "42",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.MALE,
            phone = "9876543210",
            address = "12 Oak Street",
            bloodPressure = "120/80 mmHg",
            weight = "72 kg",
            pulse = "76 bpm",
            spo2 = "99%",
            diagnosis = "Seasonal viral fever",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Paracetamol 500mg",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "After Food",
                    duration = "5 Days",
                )
            ),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val html = RxPrintHelper.buildA4PrescriptionHtml(clinic, record)
        assertTrue(html.contains("Greenleaf Clinic"))
        assertTrue(html.contains("RX-2026-001"))
        assertTrue(html.contains("Rohan Mehta"))
        assertTrue(html.contains("120/80 mmHg"))
        assertTrue(html.contains("Tab. Paracetamol 500mg"))
    }
}

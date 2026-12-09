package com.example.data.model

import java.util.UUID

data class ClinicProfile(
    val clinicName: String = "MediRx Care Clinic",
    val doctorName: String = "Dr. Ananya Sharma",
    val qualification: String = "MBBS, MD (General Medicine)",
    val registrationNo: String = "Reg. No. MCI-2026-4812",
    val address: String = "204 Health Plaza, Park Avenue, Central District",
    val contactNumber: String = "+1 (555) 234-8910",
)

enum class Gender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");

    companion object {
        fun fromName(raw: String): Gender =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: MALE
    }
}

enum class AgeUnit(val label: String, val shortLabel: String) {
    YEARS("Years", "Yrs"),
    MONTHS("Months", "Mos");

    companion object {
        fun fromName(raw: String): AgeUnit =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: YEARS
    }
}

data class MedicineItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val doseFrequency: String = "1-0-1 (BD)",
    val timingInstructions: String = "After Food",
    val duration: String = "5 Days",
)

data class PrescriptionRecord(
    val localId: Long = 0L,
    val rxId: String,
    val dateIso: String,
    val patientName: String,
    val ageValue: String,
    val ageUnit: AgeUnit,
    val gender: Gender,
    val phone: String,
    val address: String,
    val bloodPressure: String,
    val weight: String,
    val pulse: String,
    val spo2: String,
    val diagnosis: String,
    val medicines: List<MedicineItem>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
) {
    val formattedAge: String
        get() = if (ageValue.isBlank()) "—" else "${ageValue.trim()} ${ageUnit.shortLabel}"
}

object RxCatalog {
    val dosageFormPrefixes = listOf(
        "Tab. ",
        "Cap. ",
        "Syp. ",
        "Inj. ",
        "Oint. ",
        "Drops ",
        "Inh. ",
    )

    val commonMedicines = listOf(
        "Tab. Paracetamol 500mg",
        "Tab. Paracetamol 650mg",
        "Tab. Amoxicillin + Clavulanate 625mg",
        "Cap. Amoxicillin 500mg",
        "Tab. Azithromycin 500mg",
        "Tab. Cefixime 200mg",
        "Cap. Omeprazole 20mg",
        "Tab. Pantoprazole 40mg",
        "Cap. Rabeprazole + Domperidone",
        "Tab. Cetirizine 10mg",
        "Tab. Levocetirizine 5mg",
        "Tab. Montelukast + Levocetirizine",
        "Tab. Ibuprofen 400mg",
        "Tab. Aceclofenac + Paracetamol",
        "Tab. Diclofenac Sodium 50mg",
        "Tab. Metformin 500mg",
        "Tab. Amlodipine 5mg",
        "Tab. Telmisartan 40mg",
        "Tab. Atorvastatin 10mg",
        "Tab. Aspirin 75mg",
        "Tab. Ondansetron 4mg",
        "Tab. Vitamin D3 60,000 IU",
        "Cap. B-Complex + Zinc",
        "Syp. Ambroxol + Guaifenesin",
        "Syp. Dextromethorphan + CPM",
        "Syp. Paracetamol 250mg/5ml",
        "Syp. Antacid + Simethicone",
        "Inj. Diclofenac 75mg IM",
        "Inj. Ceftriaxone 1g IV",
        "Inj. Pantoprazole 40mg IV",
        "Oint. Mupirocin 2%",
        "Oint. Betamethasone + Neomycin",
        "Oint. Diclofenac Gel",
        "Drops Moxifloxacin Eye 0.5%",
        "Drops Xylometazoline Nasal",
        "Inh. Salbutamol 100mcg MDI",
        "Inh. Budesonide + Formoterol",
    )

    val doseFrequencyOptions = listOf(
        "1-0-1 (BD)",
        "1-1-1 (TDS)",
        "1-0-0 (OD)",
        "0-0-1 (HS)",
        "0-1-0",
        "1-0-1-1 (QID)",
        "SOS",
        "Stat",
    )

    val timingOptions = listOf(
        "After Food",
        "Before Food",
        "Empty Stomach",
        "With Warm Water",
        "At Bedtime",
        "Apply Locally",
    )

    val durationOptions = listOf(
        "3 Days",
        "5 Days",
        "7 Days",
        "10 Days",
        "15 Days",
        "1 Month",
        "Continue",
    )

    fun suggestMedicines(query: String, limit: Int = 6): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val startsWith = commonMedicines.filter { it.startsWith(trimmed, ignoreCase = true) }
        val contains = commonMedicines.filter {
            !it.startsWith(trimmed, ignoreCase = true) && it.contains(trimmed, ignoreCase = true)
        }
        return (startsWith + contains).take(limit)
    }

    val quickTemplates = listOf(
        RxQuickTemplate(
            title = "Viral Fever",
            diagnosis = "Acute viral pyrexia with mild body ache",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Paracetamol 650mg",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                ),
                MedicineItem(
                    name = "Tab. Pantoprazole 40mg",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "Empty Stomach",
                    duration = "5 Days",
                ),
            ),
        ),
        RxQuickTemplate(
            title = "URTI / Cough",
            diagnosis = "Upper respiratory tract infection with cough",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Azithromycin 500mg",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                ),
                MedicineItem(
                    name = "Syp. Ambroxol + Guaifenesin",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "With Warm Water",
                    duration = "5 Days",
                ),
                MedicineItem(
                    name = "Tab. Levocetirizine 5mg",
                    doseFrequency = "0-0-1 (HS)",
                    timingInstructions = "At Bedtime",
                    duration = "5 Days",
                ),
            ),
        ),
        RxQuickTemplate(
            title = "Gastritis / GERD",
            diagnosis = "Acid peptic disease / epigastric discomfort",
            medicines = listOf(
                MedicineItem(
                    name = "Cap. Rabeprazole + Domperidone",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "Empty Stomach",
                    duration = "10 Days",
                ),
                MedicineItem(
                    name = "Syp. Antacid + Simethicone",
                    doseFrequency = "1-0-1 (BD)",
                    timingInstructions = "After Food",
                    duration = "7 Days",
                ),
            ),
        ),
        RxQuickTemplate(
            title = "Allergy / Rhinitis",
            diagnosis = "Allergic rhinitis with sneezing and congestion",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Montelukast + Levocetirizine",
                    doseFrequency = "0-0-1 (HS)",
                    timingInstructions = "At Bedtime",
                    duration = "7 Days",
                ),
                MedicineItem(
                    name = "Drops Xylometazoline Nasal",
                    doseFrequency = "1-0-1 (BD)",
                    timingInstructions = "Apply Locally",
                    duration = "5 Days",
                ),
            ),
        ),
    )
}

data class RxQuickTemplate(
    val title: String,
    val diagnosis: String,
    val medicines: List<MedicineItem>,
)


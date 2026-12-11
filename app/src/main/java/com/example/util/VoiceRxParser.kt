package com.example.util

import com.example.data.model.ComplaintItem
import com.example.data.model.MedicineItem

data class ParsedVoiceRx(
    val detectedDiagnosis: String = "",
    val detectedComplaints: List<ComplaintItem> = emptyList(),
    val detectedMedicines: List<MedicineItem> = emptyList(),
    val detectedVitals: Map<String, String> = emptyMap(),
    val rawText: String = "",
)

object VoiceRxParser {

    fun parseSpokenClinicalText(text: String): ParsedVoiceRx {
        val lower = text.lowercase()
        val complaints = mutableListOf<ComplaintItem>()
        val medicines = mutableListOf<MedicineItem>()
        val vitals = mutableMapOf<String, String>()
        var diagnosis = ""

        // Extract BP
        val bpRegex = Regex("(?:bp|blood pressure)?\\s*(\\d{2,3})\\s*(?:by|/|over)\\s*(\\d{2,3})")
        bpRegex.find(lower)?.let {
            vitals["bp"] = "${it.groupValues[1]}/${it.groupValues[2]}"
        }

        // Extract Weight
        val wtRegex = Regex("(?:weight|wt)?\\s*(\\d{2,3}(?:\\.\\d+)?)\\s*(?:kg|kilos)")
        wtRegex.find(lower)?.let {
            vitals["weight"] = it.groupValues[1]
        }

        // Extract Pulse
        val pulseRegex = Regex("(?:pulse|heart rate)\\s*(\\d{2,3})")
        pulseRegex.find(lower)?.let {
            vitals["pulse"] = it.groupValues[1]
        }

        // Extract Complaints
        val clinicalComplaints = listOf(
            "fever" to "Fever (Bukhar)",
            "bukhar" to "Fever (Bukhar)",
            "cough" to "Cough (Khasi)",
            "khansi" to "Cough (Khasi)",
            "cold" to "Cold / Nasal Congestion",
            "jukam" to "Cold / Nasal Congestion",
            "headache" to "Headache (Sar Dard)",
            "sar dard" to "Headache (Sar Dard)",
            "sir dard" to "Headache (Sar Dard)",
            "body ache" to "Body Ache",
            "badan dard" to "Body Ache",
            "throat pain" to "Sore Throat",
            "sore throat" to "Sore Throat",
            "gale me" to "Sore Throat",
            "stomach pain" to "Abdominal Pain",
            "pet dard" to "Abdominal Pain",
            "acidity" to "Acidity / GERD",
            "gas" to "Acidity / GERD",
            "jalan" to "Acidity / GERD",
            "vomiting" to "Vomiting / Nausea",
            "ulti" to "Vomiting / Nausea",
            "loose motion" to "Acute Diarrhea",
            "diarrhea" to "Acute Diarrhea",
            "dast" to "Acute Diarrhea",
            "weakness" to "General Debility",
            "kamzori" to "General Debility",
            "back pain" to "Back Ache",
            "kamar dard" to "Back Ache",
            "joint pain" to "Arthralgia / Joint Pain",
            "jodon me dard" to "Arthralgia / Joint Pain",
            "pathri" to "Renal Calculus / Stone",
            "stone" to "Renal Calculus / Stone",
            "sugar" to "Diabetes Mellitus",
            "saans" to "Dyspnea / Breathlessness",
            "asthma" to "Bronchial Asthma",
            "khujli" to "Skin Allergy / Rash",
            "allergy" to "Allergy / Urticaria",
        )

        for ((trigger, label) in clinicalComplaints) {
            if (lower.contains(trigger)) {
                val durRegex = Regex("$trigger\\s*(?:for|since)?\\s*(\\d+)\\s*(days|day|hrs|hours|weeks)")
                val durMatch = durRegex.find(lower)
                val dur = durMatch?.let { "${it.groupValues[1]} ${it.groupValues[2]}" } ?: "2-3 days"
                complaints.add(ComplaintItem(text = label, duration = dur))
            }
        }

        // Extract Diagnosis
        when {
            lower.contains("gastritis") || lower.contains("acidity") -> diagnosis = "Acute Gastritis / Dyspepsia"
            lower.contains("urti") || lower.contains("respiratory") -> diagnosis = "Upper Respiratory Tract Infection"
            lower.contains("viral") -> diagnosis = "Acute Viral Syndrome"
            lower.contains("hypertension") -> diagnosis = "Essential Hypertension"
            lower.contains("diabetes") -> diagnosis = "Type 2 Diabetes Mellitus"
            lower.contains("migraine") -> diagnosis = "Migraine Headache"
            lower.contains("typhoid") -> diagnosis = "Enteric Illness"
            lower.contains("gastroenteritis") -> diagnosis = "Acute Gastroenteritis"
        }

        // Generic Salts & Medicines
        val genericMeds = listOf(
            "paracetamol" to Triple("Tab. Paracetamol 650mg", "1-0-1 (BD)", "After Food"),
            "pantoprazole" to Triple("Tab. Pantoprazole 40mg", "1-0-0 (OD)", "30 min Before Breakfast"),
            "rabeprazole" to Triple("Tab. Rabeprazole 20mg", "1-0-0 (OD)", "Before Breakfast"),
            "azithromycin" to Triple("Tab. Azithromycin 500mg", "1-0-0 (OD)", "After Food"),
            "amoxicillin" to Triple("Cap. Amoxicillin 500mg", "1-0-1 (BD)", "After Food"),
            "cetirizine" to Triple("Tab. Cetirizine 10mg", "0-0-1 (HS)", "At Bedtime"),
            "levocetirizine" to Triple("Tab. Levocetirizine 5mg", "0-0-1 (HS)", "At Bedtime"),
            "ondansetron" to Triple("Tab. Ondansetron 4mg", "1-0-1 (SOS)", "Before Food"),
            "metronidazole" to Triple("Tab. Metronidazole 400mg", "1-0-1 (BD)", "After Food"),
            "ors" to Triple("Oral Rehydration Salts (ORS)", "1 Sachet in 1L Water", "Throughout Day"),
        )

        for ((trigger, defaultMed) in genericMeds) {
            if (lower.contains(trigger)) {
                medicines.add(
                    MedicineItem(
                        name = defaultMed.first,
                        doseFrequency = defaultMed.second,
                        timingInstructions = defaultMed.third,
                        duration = "5 Days",
                    )
                )
            }
        }

        return ParsedVoiceRx(
            detectedDiagnosis = diagnosis,
            detectedComplaints = complaints,
            detectedMedicines = medicines,
            detectedVitals = vitals,
            rawText = text,
        )
    }
}

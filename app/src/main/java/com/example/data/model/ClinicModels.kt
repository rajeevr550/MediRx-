package com.example.data.model

import java.util.UUID

data class ClinicProfile(
    val clinicName: String = "MediRx Care Clinic",
    val doctorName: String = "Dr. Ananya Sharma",
    val qualification: String = "MBBS, MD (General Medicine)",
    val registrationNo: String = "Reg. No. MCI-2026-4812",
    val address: String = "204 Health Plaza, Park Avenue, Central District",
    val contactNumber: String = "+1 (555) 234-8910",
    val hideHeaderOnPrint: Boolean = false,
    val hideFooterOnPrint: Boolean = false,
    val hideWorkspaceHeader: Boolean = false,
)

data class ComplaintItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val duration: String = "",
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

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI");

    companion object {
        fun fromName(raw: String): PaymentMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: CASH
    }
}

data class MedicineItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val doseFrequency: String = "1-0-1 (BD)",
    val timingInstructions: String = "After Food",
    val duration: String = "5 Days",
    val hindiInstruction: String = "",
)

data class PrescriptionRecord(
    val localId: Long = 0L,
    val rxId: String,
    val dateIso: String,
    val followUpDateIso: String = "",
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
    val labTests: List<String> = emptyList(),
    val medicines: List<MedicineItem>,
    val consultationFee: Int = 0,
    val paymentMode: PaymentMode = PaymentMode.CASH,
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

    val bilingualDosageInstructions = listOf(
        "सुबह - शाम (खाने के बाद)",
        "सुबह - दोपहर - शाम (खाने के बाद)",
        "सुबह खाली पेट (नाश्ते से पहले)",
        "रात को सोने से पहले",
        "दोपहर - रात (खाने के बाद)",
        "जरूरत पड़ने पर (बुखार / दर्द)",
    )

    val commonLabTests = listOf(
        "CBC, ESR",
        "BT, CT",
        "ABO RH Typing (H/W)",
        "RPR (H/W)",
        "MP Kit, Typhoid Kit",
        "Dengue Test",
        "B. Sugar (R)",
        "B. Sugar (F) & (PP)",
        "HbA1c",
        "B. Urea, S. Creat.",
        "Serum Electrolyte",
        "S. Uric Acid",
        "T3, T4, TSH",
        "HIV I/II, HBsAg",
        "Anti HCV",
        "Total Lipid Profile",
        "Total IgE levels",
        "RA Factor",
        "ASO Titer",
        "Serum Bilirubin",
        "SGPT",
        "Tropo Kit",
        "R/E of Urine/Stool",
        "C/S of Urine/Stool",
        "Widal Test",
        "Dengue NS1",
        "Malaria Antigen",
        "LFT",
        "KFT",
        "Chest X-Ray",
    )

    val consultationFeePresets = listOf(0, 100, 200, 300, 500)

    val quickComplaints = listOf(
        "Fever",
        "Cough",
        "Cold / Runny Nose",
        "Sore Throat",
        "Headache",
        "Body Ache",
        "Acidity / Gas",
        "Abdominal Pain",
        "Loose Motion",
        "Nausea / Vomiting",
        "Weakness",
        "Allergy / Itching",
        "Back / Joint Pain",
        "High BP",
    )

    fun formatComplaintsAndNotes(complaints: List<ComplaintItem>, notes: String): String {
        val cleaned = complaints
            .map { it.copy(text = it.text.trim(), duration = it.duration.trim()) }
            .filter { it.text.isNotEmpty() }
        val parts = mutableListOf<String>()
        if (cleaned.isNotEmpty()) {
            val lines = cleaned.joinToString("\n") { c ->
                if (c.duration.isNotEmpty()) "• ${c.text} (${c.duration})" else "• ${c.text}"
            }
            parts.add(lines)
        }
        val trimmedNotes = notes.trim()
        if (trimmedNotes.isNotEmpty()) {
            parts.add(if (cleaned.isNotEmpty()) "Notes: $trimmedNotes" else trimmedNotes)
        }
        return parts.joinToString("\n")
    }

    fun parseComplaintsAndNotes(raw: String): Pair<List<ComplaintItem>, String> {
        if (raw.isBlank()) return listOf(ComplaintItem()) to ""
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val complaints = mutableListOf<ComplaintItem>()
        val noteLines = mutableListOf<String>()
        val bulletRegex = Regex("^[•\\-*]\\s*(.+?)(?:\\s*\\(([^)]+)\\))?$")

        for (line in lines) {
            val match = bulletRegex.matchEntire(line)
            if (match != null) {
                complaints.add(
                    ComplaintItem(
                        text = match.groupValues[1].trim(),
                        duration = match.groupValues.getOrNull(2)?.trim().orEmpty(),
                    )
                )
            } else if (line.startsWith("Notes:", ignoreCase = true)) {
                noteLines.add(line.substringAfter(":").trim())
            } else {
                noteLines.add(line)
            }
        }
        return (complaints.ifEmpty { listOf(ComplaintItem()) }) to noteLines.joinToString("\n")
    }

    fun stripDosagePrefix(fullName: String): String {
        val trimmed = fullName.trim()
        for (prefix in dosageFormPrefixes) {
            if (trimmed.startsWith(prefix, ignoreCase = true)) {
                return trimmed.substring(prefix.length).trim()
            }
        }
        return trimmed
    }

    fun buildShortName(fullName: String): String {
        val core = stripDosagePrefix(fullName)
        if (core.isEmpty()) return fullName.trim()
        return if (core.length <= 18) core else core.take(18).trimEnd() + "…"
    }

    fun buildAcronym(fullName: String): String {
        val core = stripDosagePrefix(fullName)
        return core
            .split(Regex("[\\s+\\-/]+"))
            .filter { it.isNotBlank() && it.first().isLetter() }
            .joinToString("") { it.first().lowercaseChar().toString() }
    }

    fun matchesShortQuery(fullName: String, query: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        val lowerFull = fullName.trim().lowercase()
        val lowerCore = stripDosagePrefix(fullName).lowercase()
        val acronym = buildAcronym(fullName)

        return when {
            lowerCore == q || lowerFull == q -> 100
            lowerCore.startsWith(q) -> 90
            lowerFull.startsWith(q) -> 85
            acronym.isNotEmpty() && acronym.startsWith(q) -> 80
            lowerCore.split(Regex("[\\s+\\-/]+")).any { it.startsWith(q) } -> 75
            lowerCore.contains(q) -> 65
            q.length >= 2 && isOrderedSubsequence(lowerCore, q) -> 55
            else -> 0
        }
    }

    private fun isOrderedSubsequence(text: String, pattern: String): Boolean {
        var pi = 0
        for (ch in text) {
            if (ch == pattern[pi]) {
                pi++
                if (pi == pattern.length) return true
            }
        }
        return false
    }

    fun suggestMedicines(query: String, limit: Int = 6): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return commonMedicines
            .map { it to matchesShortQuery(it, trimmed) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
    }

    fun suggestCombined(
        query: String,
        savedMedicines: List<SavedMedicine>,
        limit: Int = 8,
    ): List<MedicineSuggestion> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val savedMatches = savedMedicines
            .map { med -> med to matchesShortQuery(med.fullName, trimmed) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<SavedMedicine, Int>> { it.second }
                    .thenByDescending { it.first.usageCount }
                    .thenByDescending { it.first.lastUsedMillis }
            )
            .map { (med, _) ->
                MedicineSuggestion(
                    fullName = med.fullName,
                    shortLabel = buildShortName(med.fullName),
                    doseFrequency = med.defaultDoseFrequency,
                    timingInstructions = med.defaultTiming,
                    duration = med.defaultDuration,
                    hindiInstruction = med.defaultHindiInstruction,
                    isSavedCustom = true,
                    usageCount = med.usageCount,
                )
            }

        val savedLowerNames = savedMatches.map { it.fullName.lowercase() }.toSet()
        val catalogMatches = suggestMedicines(trimmed, limit)
            .filterNot { it.lowercase() in savedLowerNames }
            .map { name ->
                MedicineSuggestion(
                    fullName = name,
                    shortLabel = buildShortName(name),
                    doseFrequency = "",
                    timingInstructions = "",
                    duration = "",
                    hindiInstruction = "",
                    isSavedCustom = false,
                    usageCount = 0,
                )
            }

        return (savedMatches + catalogMatches).take(limit)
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

    private val hindiProblemTranslations: List<Pair<String, String>> = listOf(
        "Upper respiratory tract infection (URTI) with cough & throat irritation" to "ऊपरी श्वसन तंत्र का संक्रमण (खांसी व गले में खराश)",
        "Acute viral pyrexia with generalized body ache" to "तेज वायरल बुखार व पूरे शरीर में बदन दर्द",
        "Upper respiratory tract infection (URTI) with cough" to "गले व श्वसन तंत्र का संक्रमण व खांसी",
        "Upper respiratory tract infection (URTI)" to "गले व श्वसन तंत्र का संक्रमण (URTI)",
        "Acid peptic disease / epigastric discomfort" to "एसिडिटी व पेट में जलन",
        "Acid peptic disease / acute gastritis" to "एसिडिटी व गैस की समस्या",
        "Allergic rhinitis with sneezing and congestion" to "एलर्जी, छींक व नाक बंद होना",
        "Allergic rhinitis / hypersensitivity reaction" to "एलर्जी / छींक व नाक बहना",
        "Acute musculoskeletal pain / cephalalgia" to "मांसपेशियों / जोड़ों का दर्द व सिरदर्द",
        "Uncomplicated urinary tract infection" to "पेशाब नली का संक्रमण (UTI)",
        "Localized skin infection / dermatitis" to "त्वचा का संक्रमण / एलर्जी",
        "General debility / nutritional deficiency" to "शारीरिक कमजोरी व पोषण की कमी",
        "Type 2 Diabetes Mellitus review" to "डायबिटीज (शुगर) जांच",
        "Acute viral pyrexia" to "तेज वायरल बुखार",
        "Acute gastroenteritis" to "पेट का संक्रमण / दस्त",
        "Acute nausea / emesis" to "मतली व उल्टी की समस्या",
        "Essential hypertension" to "उच्च रक्तचाप (हाई बीपी)",
        "Advise hydration, rest & temperature charting" to "खूब पानी पिएं, आराम करें और बुखार की जांच करते रहें",
        "Advise adequate hydration & rest" to "पर्याप्त पानी पिएं और पूरा आराम करें",
        "Advise ORS hydration after every loose stool" to "हर दस्त के बाद ORS घोल पिएं",
        "Advise warm saline gargles & steam inhalation" to "गुनगुने नमक के पानी से गरारे करें और भाप लें",
        "Advise warm saline gargles 3 times daily" to "दिन में 3 बार गुनगुने नमक के पानी से गरारे करें",
        "Advise plenty of oral water intake" to "दिन भर खूब पानी पिएं",
        "Advise small sips of oral fluids" to "थोड़ा-थोड़ा करके पानी व तरल पदार्थ पिएं",
        "Advise low-salt diet & regular BP monitoring" to "कम नमक वाला भोजन लें और नियमित बीपी जांच कराएं",
        "Advise diabetic diet & daily walk" to "कम चीनी वाला संतुलित आहार लें और रोज टहलें",
        "Advise balanced protein-rich diet" to "संतुलित व प्रोटीन युक्त पौष्टिक आहार लें",
        "Avoid spicy, oily & late-night meals" to "मसालेदार, तला-भुना और देर रात भोजन न करें",
        "Avoid spicy & oily food" to "मसालेदार व तला-भुना खाना न खाएं",
        "Keep affected area clean & dry" to "प्रभावित हिस्से को साफ व सूखा रखें",
        "Cold / Runny Nose" to "जुकाम / नाक बहना",
        "Cold / Sore Throat" to "जुकाम / गले में खराश",
        "Acidity / Gas" to "एसिडिटी / गैस",
        "Allergy / Itching" to "एलर्जी / खुजली",
        "Back / Joint Pain" to "कमर / जोड़ों का दर्द",
        "Joint / Back Pain" to "जोड़ों / कमर दर्द",
        "Nausea / Vomiting" to "मतली / उल्टी",
        "Abdominal Pain" to "पेट दर्द",
        "Stomach Pain" to "पेट दर्द",
        "Loose Motion" to "दस्त",
        "Burning Urine" to "पेशाब में जलन",
        "Sore Throat" to "गले में खराश",
        "Body Ache" to "बदन दर्द",
        "High BP" to "हाई बीपी (उच्च रक्तचाप)",
        "Chest Pain" to "सीने में दर्द",
        "Shortness of Breath" to "सांस फूलना",
        "Breathlessness" to "सांस फूलना",
        "Skin Rash" to "त्वचा पर दाने",
        "Headache" to "सिरदर्द",
        "Weakness" to "कमजोरी",
        "Vomiting" to "उल्टी",
        "Constipation" to "कब्ज",
        "Dizziness" to "चक्कर आना",
        "Fever" to "बुखार",
        "Cough" to "खांसी",
        "Nausea" to "मतली",
        "Pain" to "दर्द",
    ).sortedByDescending { it.first.length }

    fun translateProblemToHindi(raw: String): String {
        if (raw.isBlank()) return raw
        return raw.lines().joinToString("\n") { line ->
            var out = line
            for ((en, hi) in hindiProblemTranslations) {
                val escaped = Regex.escape(en)
                val isSingleWord = en.all { it.isLetter() }
                val pattern = if (isSingleWord) {
                    Regex("\\b$escaped\\b", RegexOption.IGNORE_CASE)
                } else {
                    Regex(escaped, RegexOption.IGNORE_CASE)
                }
                out = pattern.replace(out, hi)
            }
            out
        }
    }

    fun translateDurationToHindi(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        if (trimmed.equals("From Disease Photo", ignoreCase = true)) return "फोटो से पहचाना गया"
        return trimmed
            .replace(Regex("\\byesterday\\b", RegexOption.IGNORE_CASE), "कल से")
            .replace(Regex("\\btoday\\b", RegexOption.IGNORE_CASE), "आज से")
            .replace(Regex("\\bdays?\\b", RegexOption.IGNORE_CASE), "दिन")
            .replace(Regex("\\bweeks?\\b", RegexOption.IGNORE_CASE), "सप्ताह")
            .replace(Regex("\\bmonths?\\b", RegexOption.IGNORE_CASE), "महीने")
            .replace(Regex("\\bhours?\\b", RegexOption.IGNORE_CASE), "घंटे")
            .replace(Regex("\\byears?\\b", RegexOption.IGNORE_CASE), "साल")
            .replace(Regex("\\bsince\\b", RegexOption.IGNORE_CASE), "से")
    }

    fun translateTimingToHindi(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        val lower = trimmed.lowercase()
        return when {
            Regex("empty\\s*stomach").containsMatchIn(lower) -> "खाली पेट (नाश्ते से पहले)"
            Regex("after\\s*(food|meal)").containsMatchIn(lower) -> "खाना खाने के बाद"
            Regex("before\\s*(food|meal)").containsMatchIn(lower) -> "खाना खाने से पहले"
            Regex("bedtime").containsMatchIn(lower) -> "रात को सोने से पहले"
            Regex("warm\\s*water").containsMatchIn(lower) -> "गुनगुने पानी के साथ"
            Regex("apply\\s*locally|topical").containsMatchIn(lower) -> "प्रभावित जगह पर लगाएं"
            else -> trimmed
        }
    }

    fun translateMedicineDurationToHindi(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        if (trimmed.equals("Continue", ignoreCase = true)) return "जारी रखें"
        return trimmed
            .replace(Regex("\\bdays?\\b", RegexOption.IGNORE_CASE), "दिन")
            .replace(Regex("\\bweeks?\\b", RegexOption.IGNORE_CASE), "सप्ताह")
            .replace(Regex("\\bmonths?\\b", RegexOption.IGNORE_CASE), "महीना")
    }

    fun translateDoseTimingToHindi(dose: String, timing: String): String {
        val d = dose.trim().lowercase()
        val t = timing.trim().lowercase()
        var freqHi = when {
            Regex("\\b1-0-1-1\\b|\\b1-1-1-1\\b|\\bqid\\b").containsMatchIn(d) -> "दिन में 4 बार"
            Regex("\\b1-1-1\\b|\\btds\\b").containsMatchIn(d) -> "सुबह - दोपहर - शाम"
            Regex("\\b1-0-1\\b|\\bbd\\b").containsMatchIn(d) -> "सुबह - रात"
            Regex("\\b0-1-1\\b").containsMatchIn(d) -> "दोपहर - रात"
            Regex("\\b1-1-0\\b").containsMatchIn(d) -> "सुबह - दोपहर"
            Regex("\\b0-0-1\\b|\\bhs\\b").containsMatchIn(d) -> "रात को"
            Regex("\\b0-1-0\\b").containsMatchIn(d) -> "दोपहर में"
            Regex("\\b1-0-0\\b|\\bod\\b").containsMatchIn(d) -> "सुबह (दिन में 1 बार)"
            Regex("\\bsos\\b").containsMatchIn(d) -> "जरूरत पड़ने पर"
            Regex("\\bstat\\b").containsMatchIn(d) -> "तुरंत (1 खुराक)"
            else -> ""
        }
        val qtyMatch = Regex("\\b(2\\s*tsf|1\\s*tsf|5\\s*ml|10\\s*ml)\\b", RegexOption.IGNORE_CASE).find(d)
        if (qtyMatch != null && freqHi.isNotEmpty()) {
            val qtyHi = qtyMatch.value.lowercase()
                .replace(Regex("\\s*tsf"), " चम्मच")
                .replace(Regex("\\s*ml"), " मिली")
            freqHi = "$qtyHi $freqHi"
        }
        val timingHi = when {
            Regex("empty\\s*stomach|खाली\\s*पेट").containsMatchIn(t) -> "खाली पेट (नाश्ते से पहले)"
            Regex("after\\s*(food|meal)|खाना\\s*खाने\\s*के\\s*बाद|खाने\\s*के\\s*बाद").containsMatchIn(t) -> "खाना खाने के बाद"
            Regex("before\\s*(food|meal)|खाना\\s*खाने\\s*से\\s*पहले|खाने\\s*से\\s*पहले").containsMatchIn(t) -> "खाना खाने से पहले"
            Regex("bedtime|सोने\\s*से\\s*पहले").containsMatchIn(t) -> "रात को सोने से पहले"
            Regex("warm\\s*water|गुनगुने\\s*पानी").containsMatchIn(t) -> "गुनगुने पानी के साथ"
            Regex("apply\\s*locally|topical|प्रभावित\\s*जगह").containsMatchIn(t) -> "प्रभावित जगह पर लगाएं"
            else -> ""
        }
        if (freqHi.isNotEmpty() && timingHi.isNotEmpty()) {
            if (timingHi.contains("सोने से पहले") && freqHi == "रात को") return timingHi
            if (timingHi.contains("खाली पेट") && freqHi.startsWith("सुबह")) return "सुबह $timingHi"
            return "$freqHi ($timingHi)"
        }
        return freqHi.ifEmpty { timingHi }
    }

    fun convertRecordToHindi(record: PrescriptionRecord): PrescriptionRecord {
        val translatedDiagnosis = if (record.diagnosis.isBlank()) {
            record.diagnosis
        } else {
            val (parsedComplaints, parsedNotes) = parseComplaintsAndNotes(record.diagnosis)
            val hasBullets = parsedComplaints.any { it.text.isNotBlank() }
            if (hasBullets) {
                val hiComplaints = parsedComplaints.map { c ->
                    c.copy(
                        text = translateProblemToHindi(c.text),
                        duration = translateDurationToHindi(c.duration),
                    )
                }
                val hiNotes = translateProblemToHindi(parsedNotes)
                formatComplaintsAndNotes(hiComplaints, hiNotes)
            } else {
                translateProblemToHindi(record.diagnosis)
            }
        }

        val devanagariRegex = Regex("[\\u0900-\\u097F]")
        val translatedMedicines = record.medicines.map { med ->
            val hiTiming = translateTimingToHindi(med.timingInstructions)
            val hiDuration = translateMedicineDurationToHindi(med.duration)
            val hasDevanagari = devanagariRegex.containsMatchIn(med.hindiInstruction)
            val autoHi = translateDoseTimingToHindi(
                dose = med.doseFrequency,
                timing = med.timingInstructions.ifBlank { hiTiming },
            )
            val finalHi = when {
                hasDevanagari -> med.hindiInstruction
                autoHi.isNotBlank() -> autoHi
                else -> med.hindiInstruction
            }
            med.copy(
                timingInstructions = hiTiming,
                duration = hiDuration,
                hindiInstruction = finalHi,
            )
        }

        return record.copy(
            diagnosis = translatedDiagnosis,
            medicines = translatedMedicines,
        )
    }
}

data class RxQuickTemplate(
    val title: String,
    val diagnosis: String,
    val medicines: List<MedicineItem>,
)

data class SavedMedicine(
    val normalizedKey: String,
    val fullName: String,
    val shortName: String,
    val defaultDoseFrequency: String,
    val defaultTiming: String,
    val defaultDuration: String,
    val defaultHindiInstruction: String = "",
    val usageCount: Int = 1,
    val lastUsedMillis: Long = System.currentTimeMillis(),
)

data class MedicineSuggestion(
    val fullName: String,
    val shortLabel: String,
    val doseFrequency: String,
    val timingInstructions: String,
    val duration: String,
    val hindiInstruction: String = "",
    val isSavedCustom: Boolean,
    val usageCount: Int,
)

data class CustomProtocolTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val complaints: List<ComplaintItem> = emptyList(),
    val clinicalNotes: String = "",
    val labTests: List<String> = emptyList(),
    val medicines: List<MedicineItem> = emptyList(),
    val isStarter: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

object ProtocolTemplateDefaults {
    val starterTemplates: List<CustomProtocolTemplate> = listOf(
        CustomProtocolTemplate(
            id = "starter_viral_fever",
            name = "Viral Fever",
            complaints = listOf(
                ComplaintItem(id = "svf_c1", text = "Fever", duration = "3 Days"),
                ComplaintItem(id = "svf_c2", text = "Body Ache", duration = "2 Days"),
            ),
            clinicalNotes = "Acute viral pyrexia with generalized body ache. Advise hydration, rest & temperature charting.",
            labTests = listOf("CBC, ESR", "MP Kit, Typhoid Kit", "Dengue Test"),
            medicines = listOf(
                MedicineItem(
                    id = "svf_m1",
                    name = "Tab. Paracetamol 650mg",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                    hindiInstruction = "जरूरत पड़ने पर (बुखार / दर्द)",
                ),
                MedicineItem(
                    id = "svf_m2",
                    name = "Tab. Pantoprazole 40mg",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "Empty Stomach",
                    duration = "5 Days",
                    hindiInstruction = "सुबह खाली पेट (नाश्ते से पहले)",
                ),
                MedicineItem(
                    id = "svf_m3",
                    name = "Cap. B-Complex + Zinc",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "After Food",
                    duration = "7 Days",
                    hindiInstruction = "सुबह - शाम (खाने के बाद)",
                ),
            ),
            isStarter = true,
            updatedAtMillis = 1L,
        ),
        CustomProtocolTemplate(
            id = "starter_acute_gastritis",
            name = "Acute Gastritis",
            complaints = listOf(
                ComplaintItem(id = "sag_c1", text = "Acidity / Gas", duration = "2 Days"),
                ComplaintItem(id = "sag_c2", text = "Abdominal Pain", duration = "1 Day"),
            ),
            clinicalNotes = "Acid peptic disease / acute gastritis. Avoid spicy, oily & late-night meals.",
            labTests = listOf("CBC, ESR", "LFT", "SGPT"),
            medicines = listOf(
                MedicineItem(
                    id = "sag_m1",
                    name = "Cap. Rabeprazole + Domperidone",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "Empty Stomach",
                    duration = "10 Days",
                    hindiInstruction = "सुबह खाली पेट (नाश्ते से पहले)",
                ),
                MedicineItem(
                    id = "sag_m2",
                    name = "Syp. Antacid + Simethicone",
                    doseFrequency = "1-0-1 (BD)",
                    timingInstructions = "After Food",
                    duration = "7 Days",
                    hindiInstruction = "सुबह - शाम (खाने के बाद)",
                ),
            ),
            isStarter = true,
            updatedAtMillis = 2L,
        ),
        CustomProtocolTemplate(
            id = "starter_urti",
            name = "URTI",
            complaints = listOf(
                ComplaintItem(id = "sur_c1", text = "Cough", duration = "3 Days"),
                ComplaintItem(id = "sur_c2", text = "Sore Throat", duration = "2 Days"),
            ),
            clinicalNotes = "Upper respiratory tract infection (URTI). Advise warm saline gargles & steam inhalation.",
            labTests = listOf("CBC, ESR", "Chest X-Ray"),
            medicines = listOf(
                MedicineItem(
                    id = "sur_m1",
                    name = "Tab. Azithromycin 500mg",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                    hindiInstruction = "सुबह - शाम (खाने के बाद)",
                ),
                MedicineItem(
                    id = "sur_m2",
                    name = "Syp. Ambroxol + Guaifenesin",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "With Warm Water",
                    duration = "5 Days",
                    hindiInstruction = "दोपहर - रात (खाने के बाद)",
                ),
                MedicineItem(
                    id = "sur_m3",
                    name = "Tab. Levocetirizine 5mg",
                    doseFrequency = "0-0-1 (HS)",
                    timingInstructions = "At Bedtime",
                    duration = "5 Days",
                    hindiInstruction = "रात को सोने से पहले",
                ),
            ),
            isStarter = true,
            updatedAtMillis = 3L,
        ),
    )

    fun normalizePhoneLast10(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else ""
    }

    fun findLatestReturningPatient(
        records: List<PrescriptionRecord>,
        patientNameInput: String,
        phoneInput: String,
        excludeLocalId: Long? = null,
    ): PrescriptionRecord? {
        val candidates = if (excludeLocalId != null) {
            records.filterNot { it.localId == excludeLocalId }
        } else {
            records
        }
        if (candidates.isEmpty()) return null

        val sorted = candidates.sortedWith(
            compareByDescending<PrescriptionRecord> { it.dateIso }
                .thenByDescending { it.updatedAtMillis }
                .thenByDescending { it.localId }
        )

        val phone10 = normalizePhoneLast10(phoneInput)
        if (phone10.length == 10) {
            val phoneMatch = sorted.firstOrNull { rec ->
                normalizePhoneLast10(rec.phone) == phone10
            }
            if (phoneMatch != null) return phoneMatch
        }

        val normalizedName = patientNameInput.trim().replace(Regex("\\s+"), " ").lowercase()
        if (normalizedName.length >= 3) {
            return sorted.firstOrNull { rec ->
                rec.patientName.trim().replace(Regex("\\s+"), " ").lowercase() == normalizedName
            }
        }
        return null
    }
}




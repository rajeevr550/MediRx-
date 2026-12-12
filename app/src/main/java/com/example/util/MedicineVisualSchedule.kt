package com.example.util

import com.example.data.model.MedicineItem

/**
 * Parses prescription dosage/timing into visual Morning / Afternoon / Night
 * schedule slots + Before/After Meal indicator for elderly & low-literacy patients.
 */
object MedicineVisualSchedule {

    enum class MealTiming(
        val icon: String,
        val englishLabel: String,
        val hindiLabel: String,
    ) {
        BEFORE_FOOD("🍽️", "Before Food", "खाने से पहले"),
        EMPTY_STOMACH("⏳", "Empty Stomach", "खाली पेट"),
        AFTER_FOOD("🍽️", "After Food", "खाने के बाद"),
        AT_BEDTIME("🌙", "At Bedtime", "सोते समय"),
        NONE("", "", ""),
    }

    data class VisualSchedule(
        val morning: String? = null,
        val afternoon: String? = null,
        val night: String? = null,
        val isSos: Boolean = false,
        val mealTiming: MealTiming = MealTiming.NONE,
    ) {
        val hasAnySlot: Boolean
            get() = morning != null || afternoon != null || night != null || isSos || mealTiming != MealTiming.NONE

        fun toWhatsAppLine(): String {
            if (!hasAnySlot) return ""
            val parts = mutableListOf<String>()
            if (isSos && morning == null && afternoon == null && night == null) {
                parts += "🆘 ज़रूरत पड़ने पर (SOS)"
            } else {
                morning?.let { parts += "☀️ सुबह: $it" }
                afternoon?.let { parts += "🌤️ दोपहर: $it" }
                night?.let { parts += "🌙 रात: $it" }
            }
            val slotStr = parts.joinToString("  |  ")
            val mealStr = if (mealTiming != MealTiming.NONE) {
                "${mealTiming.icon} ${mealTiming.hindiLabel}"
            } else {
                ""
            }
            return listOf(slotStr, mealStr).filter { it.isNotBlank() }.joinToString(" • ")
        }

        fun toThermalLine(): String {
            if (!hasAnySlot) return ""
            val parts = mutableListOf<String>()
            if (isSos && morning == null && afternoon == null && night == null) {
                parts += "जरूरत पड़ने पर (SOS)"
            } else {
                morning?.let { parts += "सुबह:$it" }
                afternoon?.let { parts += "दोपहर:$it" }
                night?.let { parts += "रात:$it" }
            }
            val slotStr = parts.joinToString(" | ")
            val mealStr = if (mealTiming != MealTiming.NONE) "(${mealTiming.hindiLabel})" else ""
            return listOf(slotStr, mealStr).filter { it.isNotBlank() }.joinToString(" ")
        }

        fun toA4Html(): String {
            if (!hasAnySlot) return ""
            val pills = mutableListOf<String>()
            if (isSos && morning == null && afternoon == null && night == null) {
                pills += """<span class="vis-pill vis-sos">🆘 SOS · ज़रूरत पर</span>"""
            } else {
                morning?.let {
                    pills += """<span class="vis-pill vis-morn">☀ सुबह $it</span>"""
                }
                afternoon?.let {
                    pills += """<span class="vis-pill vis-aft">⛅ दोपहर $it</span>"""
                }
                night?.let {
                    pills += """<span class="vis-pill vis-night">☾ रात $it</span>"""
                }
            }
            if (mealTiming != MealTiming.NONE) {
                pills += """<span class="vis-pill vis-meal">${mealTiming.hindiLabel} (${mealTiming.englishLabel})</span>"""
            }
            return """<div class="vis-schedule-row">${pills.joinToString("")}</div>"""
        }
    }

    private val tripletRegex = Regex("""(\d+(?:\.\d+)?|½|1/2)\s*[-–—]\s*(\d+(?:\.\d+)?|½|1/2)\s*[-–—]\s*(\d+(?:\.\d+)?|½|1/2)""")

    fun parse(medicine: MedicineItem): VisualSchedule {
        val dose = medicine.doseFrequency.trim()
        val timing = medicine.timingInstructions.trim()
        val hindi = medicine.hindiInstruction.trim()
        val combined = "$dose $timing $hindi".lowercase()

        var morning: String? = null
        var afternoon: String? = null
        var night: String? = null
        var isSos = false

        val tripletMatch = tripletRegex.find(dose) ?: tripletRegex.find(timing)
        if (tripletMatch != null) {
            val mVal = normalizeQty(tripletMatch.groupValues[1])
            val aVal = normalizeQty(tripletMatch.groupValues[2])
            val nVal = normalizeQty(tripletMatch.groupValues[3])
            if (mVal != null) morning = mVal
            if (aVal != null) afternoon = aVal
            if (nVal != null) night = nVal
        } else {
            val upperDose = dose.uppercase()
            when {
                Regex("""\bQID\b|\b4\s*TIMES\b|\bQ6H\b""").containsMatchIn(upperDose) -> {
                    morning = "1"; afternoon = "1"; night = "1"
                }
                Regex("""\bTDS\b|\bTID\b|\b3\s*TIMES\b|\bQ8H\b""").containsMatchIn(upperDose) -> {
                    morning = "1"; afternoon = "1"; night = "1"
                }
                Regex("""\bBD\b|\bBID\b|\bTWICE\b|\bQ12H\b""").containsMatchIn(upperDose) -> {
                    morning = "1"; night = "1"
                }
                Regex("""\bHS\b|\bBEDTIME\b|\bNIGHT\b""").containsMatchIn(upperDose) -> {
                    night = "1"
                }
                Regex("""\bOD\b|\bONCE\b|\bMORNING\b""").containsMatchIn(upperDose) -> {
                    if (combined.contains("night") || combined.contains("bedtime") || combined.contains("रात") || combined.contains("सोते")) {
                        night = "1"
                    } else {
                        morning = "1"
                    }
                }
            }
            if (Regex("""\bSOS\b|\bPRN\b|\bAS NEEDED\b""").containsMatchIn(upperDose) || combined.contains("ज़रूरत") || combined.contains("बुखार आने पर")) {
                isSos = true
            }
            if (morning == null && afternoon == null && night == null) {
                if (combined.contains("सुबह") || combined.contains("morning")) morning = "1"
                if (combined.contains("दोपहर") || combined.contains("afternoon")) afternoon = "1"
                if (combined.contains("शाम") || combined.contains("रात") || combined.contains("night") || combined.contains("evening")) night = "1"
            }
        }

        val mealTiming = when {
            combined.contains("empty stomach") || combined.contains("खाली पेट") || combined.contains("before breakfast") -> MealTiming.EMPTY_STOMACH
            combined.contains("before food") || combined.contains("before meal") || combined.contains("खाने से पहले") || combined.contains("भोजन से पहले") -> MealTiming.BEFORE_FOOD
            combined.contains("after food") || combined.contains("after meal") || combined.contains("खाने के बाद") || combined.contains("खाना खाने के बाद") -> MealTiming.AFTER_FOOD
            combined.contains("bedtime") || combined.contains("at night") || combined.contains("सोते समय") || combined.contains("सोने से पहले") -> MealTiming.AT_BEDTIME
            else -> MealTiming.NONE
        }

        return VisualSchedule(
            morning = morning,
            afternoon = afternoon,
            night = night,
            isSos = isSos,
            mealTiming = mealTiming,
        )
    }

    private fun normalizeQty(raw: String): String? {
        val clean = raw.trim()
        if (clean == "0" || clean == "0.0") return null
        if (clean == "0.5" || clean == "1/2" || clean == "½") return "½"
        return clean
    }
}

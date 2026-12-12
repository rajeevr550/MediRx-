package com.example.util

/**
 * Formats and normalizes clinical vital-sign entries so doctors can type plain numbers
 * (e.g., "120/80", "65", "78", "99") and have standard clinical units appended automatically.
 */
object VitalUnitFormatter {

    private val bpPairRegex = Regex("""^(\d{2,3})\s*[/\-]\s*(\d{2,3})(?:\s*mm\s*hg)?$""", RegexOption.IGNORE_CASE)
    private val bpPairSpaceRegex = Regex("""^(\d{2,3})\s+(\d{2,3})(?:\s*mm\s*hg)?$""", RegexOption.IGNORE_CASE)
    private val bpSingleNumberRegex = Regex("""^(\d{2,3}(?:\.\d+)?)(?:\s*mm\s*hg)?$""", RegexOption.IGNORE_CASE)
    private val endsWithDigitRegex = Regex("""\d$""")

    private val numberUnitRegex = Regex("""^(\d+(?:\.\d+)?)(?:\s*([a-zA-Z/%]+))?$""")

    fun formatBp(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        bpPairRegex.matchEntire(trimmed)?.let { m ->
            return "${m.groupValues[1]}/${m.groupValues[2]} mmHg"
        }
        bpPairSpaceRegex.matchEntire(trimmed)?.let { m ->
            return "${m.groupValues[1]}/${m.groupValues[2]} mmHg"
        }
        bpSingleNumberRegex.matchEntire(trimmed)?.let { m ->
            return "${m.groupValues[1]} mmHg"
        }

        val cleanedExistingUnit = trimmed.replace(Regex("""\s*mm\s*hg$""", RegexOption.IGNORE_CASE), "")
        if (cleanedExistingUnit.length < trimmed.length && cleanedExistingUnit.isNotBlank()) {
            return "$cleanedExistingUnit mmHg"
        }

        return if (endsWithDigitRegex.containsMatchIn(trimmed)) "$trimmed mmHg" else trimmed
    }

    fun formatWeight(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val cleanedKg = trimmed.replace(Regex("""\s*kg$""", RegexOption.IGNORE_CASE), "")
        if (cleanedKg.length < trimmed.length && cleanedKg.isNotBlank()) {
            return "$cleanedKg kg"
        }

        val match = numberUnitRegex.matchEntire(trimmed)
        if (match != null) {
            val num = match.groupValues[1]
            val unit = match.groupValues[2].lowercase()
            return when {
                unit.isEmpty() || unit == "kg" || unit == "kgs" -> "$num kg"
                else -> trimmed // Preserve explicit custom units like lbs, gm, g
            }
        }

        return if (endsWithDigitRegex.containsMatchIn(trimmed)) "$trimmed kg" else trimmed
    }

    fun formatPulse(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val cleanedBpm = trimmed.replace(Regex("""\s*bpm$""", RegexOption.IGNORE_CASE), "")
        if (cleanedBpm.length < trimmed.length && cleanedBpm.isNotBlank()) {
            return "$cleanedBpm bpm"
        }

        val match = numberUnitRegex.matchEntire(trimmed)
        if (match != null) {
            val num = match.groupValues[1]
            val unit = match.groupValues[2].lowercase()
            return when {
                unit.isEmpty() || unit == "bpm" -> "$num bpm"
                else -> trimmed
            }
        }

        return if (endsWithDigitRegex.containsMatchIn(trimmed)) "$trimmed bpm" else trimmed
    }

    fun formatSpo2(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val cleanedPct = trimmed.replace(Regex("""\s*%$"""), "")
        if (cleanedPct.length < trimmed.length && cleanedPct.isNotBlank()) {
            return "$cleanedPct%"
        }

        val match = numberUnitRegex.matchEntire(trimmed)
        if (match != null) {
            val num = match.groupValues[1]
            val unit = match.groupValues[2]
            return if (unit.isEmpty()) "$num%" else trimmed
        }

        return if (endsWithDigitRegex.containsMatchIn(trimmed)) "$trimmed%" else trimmed
    }

    fun stripTrailingUnit(raw: String, unit: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when (unit.lowercase()) {
            "mmhg" -> trimmed.replace(Regex("""\s*mm\s*hg$""", RegexOption.IGNORE_CASE), "").trim()
            "kg" -> trimmed.replace(Regex("""\s*kg$""", RegexOption.IGNORE_CASE), "").trim()
            "bpm" -> trimmed.replace(Regex("""\s*bpm$""", RegexOption.IGNORE_CASE), "").trim()
            "%" -> trimmed.replace(Regex("""\s*%$"""), "").trim()
            else -> trimmed
        }
    }

    fun hasUnit(raw: String, unit: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return when (unit.lowercase()) {
            "mmhg" -> Regex("""mm\s*hg$""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            "kg" -> Regex("""(kg|kgs|lb|lbs|gm|gms|g)$""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            "bpm" -> Regex("""(bpm|/min)$""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            "%" -> trimmed.contains("%")
            else -> false
        }
    }
}

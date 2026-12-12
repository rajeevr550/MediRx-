package com.example.util

import com.example.data.model.MedicineItem
import kotlin.math.roundToInt

/**
 * Pure-Kotlin clinical engine powering:
 * 1. Pediatric Weight-Based Dose Calculator (exact mg + ml syrup/drops calculation)
 * 2. Allergy, Pregnancy/Lactation, Drug-Drug Interaction & Duplicate Salt Safety Checks
 */
object ClinicalSafetyEngine {

    val commonAllergies: List<String> = listOf(
        "Penicillin",
        "Sulfa",
        "NSAID / Aspirin",
        "Paracetamol",
        "Cephalosporin",
        "Macrolide",
        "Quinolone",
    )

    // -------------------------------------------------------------------------
    // 1. PEDIATRIC WEIGHT-BASED DOSE CALCULATOR
    // -------------------------------------------------------------------------

    data class PediatricDrugFormula(
        val id: String,
        val displayName: String,
        val saltName: String,
        val category: String,
        val strengthMg: Double,
        val strengthMl: Double,
        val mgPerKgPerDose: Double? = null,
        val mgPerKgPerDay: Double? = null,
        val dosesPerDay: Int = 3,
        val maxSingleDoseMg: Double? = null,
        val maxDailyDoseMg: Double? = null,
        val frequencyLabel: String,
        val timingLabel: String,
        val defaultDuration: String,
        val hindiFrequency: String,
        val notes: String,
        val keywords: List<String>,
    )

    data class CalculatedPediatricDose(
        val formula: PediatricDrugFormula,
        val weightKg: Double,
        val singleDoseMg: Double,
        val singleDoseMl: Double,
        val isCappedAtMax: Boolean,
        val formattedDose: String,
        val formattedHindi: String,
    ) {
        fun toMedicineItem(): MedicineItem {
            return MedicineItem(
                name = formula.displayName,
                doseFrequency = formattedDose,
                timingInstructions = formula.timingLabel,
                duration = formula.defaultDuration,
                hindiInstruction = formattedHindi,
            )
        }
    }

    val pediatricFormulas: List<PediatricDrugFormula> = listOf(
        PediatricDrugFormula(
            id = "pcm_syp_250",
            displayName = "Syp. Paracetamol (250mg/5ml)",
            saltName = "Paracetamol",
            category = "Fever & Pain",
            strengthMg = 250.0,
            strengthMl = 5.0,
            mgPerKgPerDose = 15.0,
            dosesPerDay = 4,
            maxSingleDoseMg = 500.0,
            frequencyLabel = "Q6H / SOS",
            timingLabel = "After Food / SOS for Fever",
            defaultDuration = "3 Days",
            hindiFrequency = "बुखार आने पर हर 6 घंटे में पिलाएं",
            notes = "15 mg/kg/dose (max 500 mg/dose)",
            keywords = listOf("paracetamol", "crocin", "calpol", "dolo", "p-250", "p-125", "pcm"),
        ),
        PediatricDrugFormula(
            id = "pcm_drops_100",
            displayName = "Drops Paracetamol (100mg/ml)",
            saltName = "Paracetamol (Infant Drops)",
            category = "Fever & Pain",
            strengthMg = 100.0,
            strengthMl = 1.0,
            mgPerKgPerDose = 15.0,
            dosesPerDay = 4,
            maxSingleDoseMg = 200.0,
            frequencyLabel = "Q6H / SOS",
            timingLabel = "SOS for Fever (>100°F)",
            defaultDuration = "3 Days",
            hindiFrequency = "ड्रॉपर से बुखार आने पर हर 6 घंटे में पिलाएं",
            notes = "Ideal for infants <10 kg (15 mg/kg/dose)",
            keywords = listOf("drops paracetamol", "calpol drops", "crocin drops", "100mg/ml"),
        ),
        PediatricDrugFormula(
            id = "ibuprofen_syp",
            displayName = "Syp. Ibuprofen (100mg/5ml)",
            saltName = "Ibuprofen",
            category = "Fever & Pain",
            strengthMg = 100.0,
            strengthMl = 5.0,
            mgPerKgPerDose = 10.0,
            dosesPerDay = 3,
            maxSingleDoseMg = 400.0,
            frequencyLabel = "TDS (1-1-1)",
            timingLabel = "After Food",
            defaultDuration = "3 Days",
            hindiFrequency = "खाना खाने के बाद दिन में 3 बार पिलाएं",
            notes = "10 mg/kg/dose (Avoid in dengue / <6 months)",
            keywords = listOf("ibuprofen", "ibugesic", "brufen", "combiflam syp"),
        ),
        PediatricDrugFormula(
            id = "amoxyclav_228",
            displayName = "Syp. Amoxyclav (228.5mg/5ml)",
            saltName = "Amoxicillin + Clavulanic Acid",
            category = "Antibiotic",
            strengthMg = 200.0, // Amoxicillin component = 200mg/5ml
            strengthMl = 5.0,
            mgPerKgPerDay = 35.0,
            dosesPerDay = 2,
            maxSingleDoseMg = 500.0,
            frequencyLabel = "BD (1-0-1)",
            timingLabel = "After Food",
            defaultDuration = "5 Days",
            hindiFrequency = "सुबह और शाम खाना खाने के बाद पिलाएं",
            notes = "30-45 mg/kg/day (amox component) in 2 doses",
            keywords = listOf("amoxyclav", "augmentin", "clavam", "moxikind", "amoxicillin clavulanate"),
        ),
        PediatricDrugFormula(
            id = "amox_125",
            displayName = "Syp. Amoxicillin (125mg/5ml)",
            saltName = "Amoxicillin",
            category = "Antibiotic",
            strengthMg = 125.0,
            strengthMl = 5.0,
            mgPerKgPerDay = 40.0,
            dosesPerDay = 3,
            maxSingleDoseMg = 500.0,
            frequencyLabel = "TDS (1-1-1)",
            timingLabel = "After Food",
            defaultDuration = "5 Days",
            hindiFrequency = "सुबह, दोपहर और शाम खाने के बाद पिलाएं",
            notes = "40 mg/kg/day in 3 divided doses",
            keywords = listOf("amoxicillin", "mox", "almox", "novamox"),
        ),
        PediatricDrugFormula(
            id = "azithro_200",
            displayName = "Syp. Azithromycin (200mg/5ml)",
            saltName = "Azithromycin",
            category = "Antibiotic",
            strengthMg = 200.0,
            strengthMl = 5.0,
            mgPerKgPerDay = 10.0,
            dosesPerDay = 1,
            maxSingleDoseMg = 500.0,
            frequencyLabel = "OD (0-0-1)",
            timingLabel = "After Food (Once Daily)",
            defaultDuration = "3 Days",
            hindiFrequency = "दिन में 1 बार (रात को खाने के बाद) 3 दिन तक",
            notes = "10 mg/kg/day OD × 3 days",
            keywords = listOf("azithromycin", "azee", "azithral", "atm"),
        ),
        PediatricDrugFormula(
            id = "cefixime_50",
            displayName = "Syp. Cefixime (50mg/5ml)",
            saltName = "Cefixime",
            category = "Antibiotic",
            strengthMg = 50.0,
            strengthMl = 5.0,
            mgPerKgPerDay = 8.0,
            dosesPerDay = 2,
            maxSingleDoseMg = 200.0,
            frequencyLabel = "BD (1-0-1)",
            timingLabel = "After Food",
            defaultDuration = "5 Days",
            hindiFrequency = "सुबह और शाम खाने के बाद 5 दिन तक पिलाएं",
            notes = "8 mg/kg/day in 2 divided doses (Typhoid/UTI/ENT)",
            keywords = listOf("cefixime", "taxim-o", "taxim o", "zifi", "mahacef"),
        ),
        PediatricDrugFormula(
            id = "ondansetron_2",
            displayName = "Syp. Ondansetron (2mg/5ml)",
            saltName = "Ondansetron",
            category = "Vomiting / GI",
            strengthMg = 2.0,
            strengthMl = 5.0,
            mgPerKgPerDose = 0.15,
            dosesPerDay = 3,
            maxSingleDoseMg = 4.0,
            frequencyLabel = "SOS / TDS",
            timingLabel = "30 min Before Food",
            defaultDuration = "2 Days",
            hindiFrequency = "उल्टी होने पर या खाने से 30 मिनट पहले पिलाएं",
            notes = "0.15 mg/kg/dose (max 4 mg/dose)",
            keywords = listOf("ondansetron", "ondem", "emeset", "vomikind"),
        ),
        PediatricDrugFormula(
            id = "domperidone_1",
            displayName = "Susp. Domperidone (1mg/ml)",
            saltName = "Domperidone",
            category = "Vomiting / GI",
            strengthMg = 1.0,
            strengthMl = 1.0,
            mgPerKgPerDose = 0.25,
            dosesPerDay = 3,
            maxSingleDoseMg = 10.0,
            frequencyLabel = "TDS (1-1-1)",
            timingLabel = "20 min Before Food",
            defaultDuration = "3 Days",
            hindiFrequency = "खाना खाने से 20 मिनट पहले दिन में 3 बार पिलाएं",
            notes = "0.25 mg/kg/dose before meals",
            keywords = listOf("domperidone", "domstal", "vomistop"),
        ),
        PediatricDrugFormula(
            id = "cetirizine_5",
            displayName = "Syp. Cetirizine (5mg/5ml)",
            saltName = "Cetirizine",
            category = "Cold & Allergy",
            strengthMg = 5.0,
            strengthMl = 5.0,
            mgPerKgPerDose = 0.25,
            dosesPerDay = 1,
            maxSingleDoseMg = 10.0,
            frequencyLabel = "OD (HS)",
            timingLabel = "At Bedtime",
            defaultDuration = "5 Days",
            hindiFrequency = "रात को सोने से पहले 1 बार पिलाएं",
            notes = "0.25 mg/kg OD at night (max 10 mg/day)",
            keywords = listOf("cetirizine", "cetzine", "okacet", "zyrtec", "levocet"),
        ),
        PediatricDrugFormula(
            id = "levosalbutamol_ambroxol",
            displayName = "Syp. Levosalbutamol + Ambroxol",
            saltName = "Levosalbutamol 1mg + Ambroxol 30mg/5ml",
            category = "Cough & Wheeze",
            strengthMg = 1.0, // Levosalbutamol 1mg/5ml
            strengthMl = 5.0,
            mgPerKgPerDose = 0.05, // ~0.25 ml/kg (e.g. 10kg -> 2.5ml, 20kg -> 5ml)
            dosesPerDay = 3,
            maxSingleDoseMg = 1.5, // max 7.5 ml
            frequencyLabel = "TDS (1-1-1)",
            timingLabel = "After Food",
            defaultDuration = "5 Days",
            hindiFrequency = "सुबह, दोपहर और शाम खाने के बाद पिलाएं",
            notes = "For productive cough / bronchospasm",
            keywords = listOf("levosalbutamol", "ambroxol", "asthakind", "ambrolite", "ascoril"),
        ),
        PediatricDrugFormula(
            id = "zinc_20",
            displayName = "Syp. Zinc Sulfate (20mg/5ml)",
            saltName = "Elemental Zinc",
            category = "Diarrhea / Immunity",
            strengthMg = 20.0,
            strengthMl = 5.0,
            mgPerKgPerDose = 2.0, // caps cleanly at 20mg (5ml) for >=10kg, 10mg (2.5ml) for ~5kg
            dosesPerDay = 1,
            maxSingleDoseMg = 20.0,
            frequencyLabel = "OD (0-1-0)",
            timingLabel = "After Food (Once Daily)",
            defaultDuration = "14 Days",
            hindiFrequency = "दिन में 1 बार 14 दिन तक लगातार पिलाएं",
            notes = "WHO Diarrhea Protocol: 10 mg (<6mo) or 20 mg (≥6mo) OD × 14d",
            keywords = listOf("zinc", "zinconia", "zincovit"),
        ),
    )

    fun parseWeightKg(rawWeight: String): Double? {
        val match = Regex("""(\d+(?:\.\d+)?)""").find(rawWeight.trim()) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        return if (value in 1.0..150.0) value else null
    }

    fun calculatePediatricDose(
        formula: PediatricDrugFormula,
        weightKg: Double,
    ): CalculatedPediatricDose {
        val safeWeight = weightKg.coerceIn(2.0, 65.0)
        var rawDoseMg = when {
            formula.mgPerKgPerDose != null -> formula.mgPerKgPerDose * safeWeight
            formula.mgPerKgPerDay != null -> (formula.mgPerKgPerDay * safeWeight) / formula.dosesPerDay.coerceAtLeast(1)
            else -> formula.strengthMg
        }

        var capped = false
        formula.maxSingleDoseMg?.let { maxSingle ->
            if (rawDoseMg > maxSingle) {
                rawDoseMg = maxSingle
                capped = true
            }
        }
        formula.maxDailyDoseMg?.let { maxDaily ->
            val maxPerDoseFromDaily = maxDaily / formula.dosesPerDay.coerceAtLeast(1)
            if (rawDoseMg > maxPerDoseFromDaily) {
                rawDoseMg = maxPerDoseFromDaily
                capped = true
            }
        }

        val rawMl = if (formula.strengthMg > 0.0) {
            (rawDoseMg / formula.strengthMg) * formula.strengthMl
        } else {
            0.0
        }

        // Round ml cleanly to nearest 0.5 ml for >= 2 ml, or 0.1 ml for tiny infant drops
        val roundedMl = if (rawMl >= 2.0) {
            (rawMl * 2.0).roundToInt() / 2.0
        } else {
            (rawMl * 10.0).roundToInt() / 10.0
        }.coerceAtLeast(0.2)

        val roundedMg = if (rawDoseMg >= 10.0) rawDoseMg.roundToInt().toDouble() else (rawDoseMg * 10.0).roundToInt() / 10.0
        val mlString = if (roundedMl % 1.0 == 0.0) "${roundedMl.toInt()} ml" else "$roundedMl ml"
        val formattedDose = "$mlString · ${formula.frequencyLabel}"
        val formattedHindi = "$mlString — ${formula.hindiFrequency}"

        return CalculatedPediatricDose(
            formula = formula,
            weightKg = safeWeight,
            singleDoseMg = roundedMg,
            singleDoseMl = roundedMl,
            isCappedAtMax = capped,
            formattedDose = formattedDose,
            formattedHindi = formattedHindi,
        )
    }

    // -------------------------------------------------------------------------
    // 2. ALLERGY, PREGNANCY, DRUG-DRUG INTERACTION & DUPLICATE SALT ENGINE
    // -------------------------------------------------------------------------

    enum class AlertSeverity {
        CRITICAL, // Red — Allergy conflict / Pregnancy contraindication / Major Interaction
        WARNING,  // Amber — Moderate interaction / Duplicate salt
    }

    enum class AlertCategory(val title: String) {
        ALLERGY("Allergy Conflict"),
        PREGNANCY("Pregnancy / Lactation Guard"),
        INTERACTION("Drug-Drug Interaction"),
        DUPLICATE_SALT("Duplicate Salt Warning"),
    }

    data class SafetyAlert(
        val severity: AlertSeverity,
        val category: AlertCategory,
        val title: String,
        val detail: String,
    )

    private val brandToSaltsMap: List<Pair<List<String>, List<String>>> = listOf(
        listOf("paracetamol", "acetaminophen", "dolo", "crocin", "calpol", "pacimol", "sumo", "p-650", "p-500") to listOf("Paracetamol"),
        listOf("combiflam", "ibugesic plus", "flexon") to listOf("Ibuprofen", "Paracetamol"),
        listOf("zerodol-p", "zerodol p", "hifenac-p", "aceclo plus") to listOf("Aceclofenac", "Paracetamol"),
        listOf("zerodol-sp", "zerodol sp", "hifenac-d") to listOf("Aceclofenac", "Paracetamol", "Serratiopeptidase"),
        listOf("zerodol", "aceclofenac", "hifenac") to listOf("Aceclofenac"),
        listOf("ibuprofen", "brufen", "ibugesic") to listOf("Ibuprofen"),
        listOf("diclofenac", "voveran", "dynapar", "diclomol") to listOf("Diclofenac"),
        listOf("nimesulide", "nice", "nise", "nimulid") to listOf("Nimesulide"),
        listOf("mefenamic", "meftal") to listOf("Mefenamic Acid"),
        listOf("aspirin", "ecosprin", "disprin", "loprin") to listOf("Aspirin"),
        listOf("clopidogrel", "clopitab", "deplatt", "clopilet") to listOf("Clopidogrel"),
        listOf("warfarin", "warf", "acitrom", "acenocoumarol") to listOf("Warfarin"),
        listOf("amoxyclav", "augmentin", "clavam", "moxikind") to listOf("Amoxicillin", "Clavulanic Acid"),
        listOf("amoxicillin", "mox", "almox", "novamox", "ampicillin", "penicillin") to listOf("Amoxicillin"),
        listOf("azithromycin", "azee", "azithral", "atm") to listOf("Azithromycin"),
        listOf("clarithromycin", "erythromycin") to listOf("Macrolide"),
        listOf("cefixime", "taxim-o", "zifi", "mahacef", "ceftriaxone", "monocef", "cefuroxime", "ceftum", "cephalexin") to listOf("Cephalosporin"),
        listOf("ciprofloxacin", "ciplox", "ofloxacin", "oflox", "zanocin", "levofloxacin", "levoflox", "norfloxacin", "norflox") to listOf("Fluoroquinolone"),
        listOf("doxycycline", "doxt", "minocycline", "tetracycline") to listOf("Tetracycline"),
        listOf("metronidazole", "flagyl", "metrogyl", "ornidazole", "tinidazole") to listOf("Metronidazole"),
        listOf("sulfamethoxazole", "cotrimoxazole", "septran", "bactrim", "sulfasalazine", "sulfa") to listOf("Sulfonamide"),
        listOf("omeprazole", "omez", "esomeprazole", "nexpro", "sompraz") to listOf("Omeprazole"),
        listOf("pantoprazole", "pantop", "pan-40", "pan 40", "pan-d", "pantocid") to listOf("Pantoprazole"),
        listOf("rabeprazole", "rabez", "razo", "cyra") to listOf("Rabeprazole"),
        listOf("domperidone", "domstal", "pan-d", "pantocid-d", "rabekind-dsr", "omez-d") to listOf("Domperidone"),
        listOf("ondansetron", "ondem", "emeset", "vomikind") to listOf("Ondansetron"),
        listOf("prednisolone", "wysolone", "omnacortil", "dexamethasone", "dexona", "deflazacort", "defcort", "methylprednisolone", "medrol") to listOf("Corticosteroid"),
        listOf("telmisartan", "telma", "tazloc", "losartan", "losar", "olmesartan", "ramipril", "cardace", "enalapril", "envas") to listOf("ACEi/ARB"),
        listOf("atorvastatin", "atorva", "lipitor", "rosuvastatin", "rosuvas") to listOf("Statin"),
        listOf("cetirizine", "cetzine", "okacet", "levocetirizine", "levocet", "montair-lc", "montek-lc") to listOf("Cetirizine"),
        listOf("montelukast", "montair", "montek") to listOf("Montelukast"),
        listOf("isotretinoin", "valproate", "methotrexate", "misoprostol") to listOf("Teratogen"),
        listOf("antacid", "gelusil", "digene", "sucralfate", "calcium", "shelcal", "iron", "autrin", "orofer", "ferrous") to listOf("Mineral/Antacid"),
    )

    private val nsaidSalts = setOf("Ibuprofen", "Diclofenac", "Aceclofenac", "Nimesulide", "Mefenamic Acid", "Aspirin")

    fun extractGenericSalts(medicineName: String): Set<String> {
        val lower = medicineName.trim().lowercase()
        if (lower.isBlank()) return emptySet()
        val found = linkedSetOf<String>()
        for ((keywords, salts) in brandToSaltsMap) {
            if (keywords.any { kw -> lower.contains(kw) }) {
                found.addAll(salts)
            }
        }
        return found
    }

    private data class AllergyRule(
        val allergyName: String,
        val matchingSalts: Set<String>,
        val matchingKeywords: List<String>,
        val message: String,
    )

    private val allergyRules = listOf(
        AllergyRule(
            allergyName = "Penicillin",
            matchingSalts = setOf("Amoxicillin", "Clavulanic Acid"),
            matchingKeywords = listOf("amox", "penicillin", "ampicillin", "augmentin", "clavam", "piperacillin"),
            message = "Beta-lactam / Penicillin allergy conflict",
        ),
        AllergyRule(
            allergyName = "Sulfa",
            matchingSalts = setOf("Sulfonamide"),
            matchingKeywords = listOf("sulfa", "septran", "bactrim", "cotrimoxazole", "furosemide", "torsemide"),
            message = "Sulfonamide (Sulfa) hypersensitivity risk",
        ),
        AllergyRule(
            allergyName = "NSAID / Aspirin",
            matchingSalts = nsaidSalts,
            matchingKeywords = listOf("ibuprofen", "diclofenac", "aceclofenac", "aspirin", "nimesulide", "naproxen", "ketorolac", "piroxicam", "mefenamic", "combiflam", "zerodol", "brufen", "voveran", "ecosprin"),
            message = "NSAID / Aspirin allergy conflict (risk of bronchospasm/angioedema)",
        ),
        AllergyRule(
            allergyName = "Paracetamol",
            matchingSalts = setOf("Paracetamol"),
            matchingKeywords = listOf("paracetamol", "acetaminophen", "dolo", "crocin", "calpol", "combiflam", "zerodol-p"),
            message = "Paracetamol allergy conflict",
        ),
        AllergyRule(
            allergyName = "Cephalosporin",
            matchingSalts = setOf("Cephalosporin"),
            matchingKeywords = listOf("cef", "ceph", "taxim", "zifi", "monocef", "mahacef"),
            message = "Cephalosporin allergy conflict",
        ),
        AllergyRule(
            allergyName = "Macrolide",
            matchingSalts = setOf("Azithromycin", "Macrolide"),
            matchingKeywords = listOf("azithro", "azee", "erythro", "clarithro", "roxithro"),
            message = "Macrolide antibiotic allergy conflict",
        ),
        AllergyRule(
            allergyName = "Quinolone",
            matchingSalts = setOf("Fluoroquinolone"),
            matchingKeywords = listOf("flox", "ciplox", "zanocin", "norflox"),
            message = "Fluoroquinolone allergy conflict",
        ),
    )

    private data class PregnancyRule(
        val matchingSalts: Set<String>,
        val matchingKeywords: List<String>,
        val warning: String,
    )

    private val pregnancyRules = listOf(
        PregnancyRule(
            matchingSalts = nsaidSalts,
            matchingKeywords = listOf("ibuprofen", "diclofenac", "aceclofenac", "nimesulide", "aspirin", "ketorolac", "mefenamic", "combiflam", "zerodol"),
            warning = "NSAIDs contraindicated in pregnancy (especially 3rd trimester — ductus arteriosus risk). Prefer Paracetamol.",
        ),
        PregnancyRule(
            matchingSalts = setOf("Fluoroquinolone"),
            matchingKeywords = listOf("ciprofloxacin", "ofloxacin", "levofloxacin", "norfloxacin", "ciplox", "oflox"),
            warning = "Fluoroquinolones unsafe in pregnancy/lactation (fetal cartilage toxicity).",
        ),
        PregnancyRule(
            matchingSalts = setOf("Tetracycline"),
            matchingKeywords = listOf("doxycycline", "doxt", "tetracycline", "minocycline"),
            warning = "Tetracyclines contraindicated in pregnancy/lactation (fetal teeth & bone staining).",
        ),
        PregnancyRule(
            matchingSalts = setOf("ACEi/ARB"),
            matchingKeywords = listOf("telmisartan", "losartan", "ramipril", "enalapril", "olmesartan", "telma", "losar"),
            warning = "ACE inhibitors / ARBs strictly contraindicated in pregnancy (fetal renal toxicity).",
        ),
        PregnancyRule(
            matchingSalts = setOf("Statin"),
            matchingKeywords = listOf("atorvastatin", "rosuvastatin", "simvastatin"),
            warning = "Statins contraindicated during pregnancy and breastfeeding.",
        ),
        PregnancyRule(
            matchingSalts = setOf("Warfarin", "Teratogen"),
            matchingKeywords = listOf("warfarin", "isotretinoin", "valproate", "methotrexate", "misoprostol"),
            warning = "High teratogenic risk — strictly contraindicated in pregnancy.",
        ),
        PregnancyRule(
            matchingSalts = setOf("Metronidazole"),
            matchingKeywords = listOf("metronidazole", "flagyl", "metrogyl", "tinidazole", "ornidazole"),
            warning = "Avoid Metronidazole/Nitroimidazoles in 1st trimester of pregnancy.",
        ),
    )

    fun evaluateSafety(
        medicines: List<MedicineItem>,
        selectedAllergies: List<String>,
        customAllergiesText: String,
        isFemale: Boolean,
        isPregnantLactating: Boolean,
    ): List<SafetyAlert> {
        val alerts = mutableListOf<SafetyAlert>()
        val filledMeds = medicines
            .mapIndexed { idx, m -> Triple(idx + 1, m.name.trim(), extractGenericSalts(m.name)) }
            .filter { it.second.isNotBlank() }

        if (filledMeds.isEmpty()) return emptyList()

        val allCustomAllergies = customAllergiesText
            .split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.length >= 2 }

        // 1. Allergy Conflict Checks
        for ((rowNum, medName, salts) in filledMeds) {
            val lower = medName.lowercase()
            for (allergy in selectedAllergies) {
                val rule = allergyRules.find { it.allergyName.equals(allergy, ignoreCase = true) }
                if (rule != null) {
                    val hitSalt = salts.firstOrNull { it in rule.matchingSalts }
                    val hitKw = rule.matchingKeywords.firstOrNull { lower.contains(it) }
                    if (hitSalt != null || hitKw != null) {
                        alerts.add(
                            SafetyAlert(
                                severity = AlertSeverity.CRITICAL,
                                category = AlertCategory.ALLERGY,
                                title = "Allergy ($allergy): #$rowNum $medName",
                                detail = "${rule.message} (${hitSalt ?: hitKw})",
                            )
                        )
                    }
                }
            }
            for (custom in allCustomAllergies) {
                val cLower = custom.lowercase()
                if (lower.contains(cLower) || salts.any { it.lowercase().contains(cLower) }) {
                    alerts.add(
                        SafetyAlert(
                            severity = AlertSeverity.CRITICAL,
                            category = AlertCategory.ALLERGY,
                            title = "Allergy ($custom): #$rowNum $medName",
                            detail = "Prescribed medicine matches patient's reported allergy \"$custom\".",
                        )
                    )
                }
            }
        }

        // 2. Pregnancy / Lactation Safety Guard
        if (isFemale && isPregnantLactating) {
            for ((rowNum, medName, salts) in filledMeds) {
                val lower = medName.lowercase()
                val hitRule = pregnancyRules.firstOrNull { rule ->
                    salts.any { it in rule.matchingSalts } || rule.matchingKeywords.any { lower.contains(it) }
                }
                if (hitRule != null) {
                    alerts.add(
                        SafetyAlert(
                            severity = AlertSeverity.CRITICAL,
                            category = AlertCategory.PREGNANCY,
                            title = "Pregnancy Guard: #$rowNum $medName",
                            detail = hitRule.warning,
                        )
                    )
                }
            }
        }

        // 3. Drug-Drug Interaction Checks
        val allSaltsWithMeds = mutableMapOf<String, MutableList<Pair<Int, String>>>()
        for ((rowNum, medName, salts) in filledMeds) {
            for (salt in salts) {
                allSaltsWithMeds.getOrPut(salt) { mutableListOf() }.add(rowNum to medName)
            }
        }

        fun medsFor(saltSet: Set<String>): List<Pair<Int, String>> =
            saltSet.flatMap { allSaltsWithMeds[it].orEmpty() }.distinctBy { it.first }

        val nsaidMeds = medsFor(nsaidSalts)
        val nonAspirinNsaids = medsFor(nsaidSalts - "Aspirin")
        val antiplateletOrAnticoag = medsFor(setOf("Warfarin", "Clopidogrel", "Aspirin"))
        val steroids = medsFor(setOf("Corticosteroid"))
        val aceiArbs = medsFor(setOf("ACEi/ARB"))
        val qtAntibiotics = medsFor(setOf("Azithromycin", "Fluoroquinolone"))
        val qtAntiemetics = medsFor(setOf("Ondansetron", "Domperidone"))
        val quinolones = medsFor(setOf("Fluoroquinolone"))
        val minerals = medsFor(setOf("Mineral/Antacid"))
        val clopidogrel = medsFor(setOf("Clopidogrel"))
        val omeprazole = medsFor(setOf("Omeprazole"))

        // 3a. Dual NSAIDs (2 different NSAIDs prescribed together)
        if (nonAspirinNsaids.size >= 2) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.CRITICAL,
                    category = AlertCategory.INTERACTION,
                    title = "Dual NSAID Warning",
                    detail = "${nonAspirinNsaids.joinToString(" + ") { "#${it.first} ${it.second}" }} — Combining multiple NSAIDs sharply increases GI ulcer & kidney toxicity risk.",
                )
            )
        }

        // 3b. NSAID + Warfarin / Clopidogrel / Aspirin
        if (nonAspirinNsaids.isNotEmpty() && antiplateletOrAnticoag.isNotEmpty()) {
            val left = nonAspirinNsaids.first()
            val right = antiplateletOrAnticoag.firstOrNull { it.first != left.first }
            if (right != null) {
                alerts.add(
                    SafetyAlert(
                        severity = AlertSeverity.CRITICAL,
                        category = AlertCategory.INTERACTION,
                        title = "Major Bleeding Risk (NSAID + Blood Thinner)",
                        detail = "#${left.first} ${left.second} + #${right.first} ${right.second} — High risk of GI bleeding. Add PPI or use Paracetamol instead.",
                    )
                )
            }
        }

        // 3c. NSAID + Corticosteroid
        if (nsaidMeds.isNotEmpty() && steroids.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.CRITICAL,
                    category = AlertCategory.INTERACTION,
                    title = "GI Ulcer / Bleeding Risk (NSAID + Steroid)",
                    detail = "#${nsaidMeds.first().first} ${nsaidMeds.first().second} + #${steroids.first().first} ${steroids.first().second} — Avoid combination or co-prescribe gastroprotection (PPI).",
                )
            )
        }

        // 3d. NSAID + ACEi/ARB
        if (nonAspirinNsaids.isNotEmpty() && aceiArbs.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.WARNING,
                    category = AlertCategory.INTERACTION,
                    title = "BP / Renal Interaction (NSAID + ACEi/ARB)",
                    detail = "#${nonAspirinNsaids.first().first} ${nonAspirinNsaids.first().second} may blunt #${aceiArbs.first().first} ${aceiArbs.first().second} BP control & increase renal strain.",
                )
            )
        }

        // 3e. QT Prolongation (Azithromycin/Quinolone + Ondansetron/Domperidone)
        if (qtAntibiotics.isNotEmpty() && qtAntiemetics.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.WARNING,
                    category = AlertCategory.INTERACTION,
                    title = "QT Prolongation Caution",
                    detail = "#${qtAntibiotics.first().first} ${qtAntibiotics.first().second} + #${qtAntiemetics.first().first} ${qtAntiemetics.first().second} — Additive QT prolongation risk; monitor in cardiac/elderly patients.",
                )
            )
        }

        // 3f. Fluoroquinolone + Antacid / Calcium / Iron
        if (quinolones.isNotEmpty() && minerals.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.WARNING,
                    category = AlertCategory.INTERACTION,
                    title = "Reduced Absorption (Quinolone + Mineral/Antacid)",
                    detail = "Give #${quinolones.first().first} ${quinolones.first().second} at least 2 hours apart from #${minerals.first().first} ${minerals.first().second}.",
                )
            )
        }

        // 3g. Clopidogrel + Omeprazole/Esomeprazole
        if (clopidogrel.isNotEmpty() && omeprazole.isNotEmpty()) {
            alerts.add(
                SafetyAlert(
                    severity = AlertSeverity.CRITICAL,
                    category = AlertCategory.INTERACTION,
                    title = "Clopidogrel + Omeprazole Conflict",
                    detail = "#${omeprazole.first().first} ${omeprazole.first().second} reduces antiplatelet effect of #${clopidogrel.first().first} ${clopidogrel.first().second}. Switch to Pantoprazole.",
                )
            )
        }

        // 4. Duplicate Salt Warnings
        for ((salt, medsList) in allSaltsWithMeds) {
            val uniqueRows = medsList.distinctBy { it.first }
            if (uniqueRows.size >= 2) {
                alerts.add(
                    SafetyAlert(
                        severity = AlertSeverity.WARNING,
                        category = AlertCategory.DUPLICATE_SALT,
                        title = "Duplicate Salt: $salt",
                        detail = "Active ingredient \"$salt\" is present in ${uniqueRows.joinToString(" & ") { "#${it.first} ${it.second}" }} — risk of overdose.",
                    )
                )
            }
        }

        return alerts
    }
}

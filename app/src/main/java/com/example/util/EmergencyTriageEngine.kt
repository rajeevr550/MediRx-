package com.example.util

import com.example.data.model.ComplaintItem
import kotlin.math.roundToInt

/**
 * Pure-Kotlin real-time Emergency Red-Flag & Vitals Triage Engine.
 * Evaluates BP, SpO2, Pulse, Shock Index, Pregnancy Hypertension, High Fever,
 * and bilingual (English + Hindi) emergency red-flag complaints/diagnoses.
 */
object EmergencyTriageEngine {

    enum class TriageSeverity {
        NORMAL,
        CAUTION,
        CRITICAL,
    }

    enum class VitalFieldType {
        BP,
        PULSE,
        SPO2,
    }

    data class VitalStatus(
        val severity: TriageSeverity = TriageSeverity.NORMAL,
        val badge: String = "",
    )

    data class EmergencyAlertItem(
        val id: String,
        val severity: TriageSeverity,
        val badgeText: String,
        val title: String,
        val detail: String,
        val hindiHint: String,
        val actionSteps: List<String>,
    )

    data class EmergencyTriageResult(
        val overallSeverity: TriageSeverity = TriageSeverity.NORMAL,
        val alerts: List<EmergencyAlertItem> = emptyList(),
        val checklist: List<String> = emptyList(),
        val vitalStatuses: Map<VitalFieldType, VitalStatus> = emptyMap(),
    ) {
        val hasAlerts: Boolean get() = alerts.isNotEmpty()
        val criticalCount: Int get() = alerts.count { it.severity == TriageSeverity.CRITICAL }
        val cautionCount: Int get() = alerts.count { it.severity == TriageSeverity.CAUTION }

        fun buildReferralNote(): String {
            val summary = alerts
                .take(3)
                .joinToString("; ") { "${it.title} (${it.badgeText})" }
            return "URGENT ER / HOSPITAL REFERRAL ADVISED — Red Flags: $summary"
        }
    }

    private val bpRegex = Regex("""(\d{2,3})\s*[/\\-]\s*(\d{2,3})""")
    private val numberRegex = Regex("""(\d+(?:\.\d+)?)""")
    private val tempFRegex = Regex("""(10[2-7](?:\.\d)?)\s*(?:°?\s*f|deg|fever|बुखार)?""", RegexOption.IGNORE_CASE)
    private val tempCRegex = Regex("""(39(?:\.[4-9])?|4[0-2](?:\.\d)?)\s*°?\s*c\b""", RegexOption.IGNORE_CASE)

    fun parseBloodPressure(raw: String): Pair<Int, Int>? {
        val match = bpRegex.find(raw.trim()) ?: return null
        val sbp = match.groupValues[1].toIntOrNull() ?: return null
        val dbp = match.groupValues[2].toIntOrNull() ?: return null
        if (sbp !in 40..300 || dbp !in 20..200 || dbp >= sbp) return null
        return sbp to dbp
    }

    fun parsePulse(raw: String): Int? {
        val match = numberRegex.find(raw.trim()) ?: return null
        val value = match.groupValues[1].toDoubleOrNull()?.roundToInt() ?: return null
        return if (value in 20..250) value else null
    }

    fun parseSpo2(raw: String): Int? {
        val match = numberRegex.find(raw.trim()) ?: return null
        val value = match.groupValues[1].toDoubleOrNull()?.roundToInt() ?: return null
        return if (value in 40..100) value else null
    }

    fun evaluate(
        bloodPressure: String,
        pulse: String,
        spo2: String,
        complaints: List<ComplaintItem>,
        diagnosis: String,
        isFemale: Boolean,
        isPregnantLactating: Boolean,
    ): EmergencyTriageResult {
        val alerts = mutableListOf<EmergencyAlertItem>()
        val vitalStatuses = mutableMapOf<VitalFieldType, VitalStatus>()

        val parsedBp = parseBloodPressure(bloodPressure)
        val parsedPulse = parsePulse(pulse)
        val parsedSpo2 = parseSpo2(spo2)

        val clinicalText = buildString {
            complaints.forEach { c ->
                if (c.text.isNotBlank()) {
                    append(c.text).append(' ')
                    if (c.duration.isNotBlank()) append(c.duration).append(' ')
                }
            }
            if (diagnosis.isNotBlank()) append(diagnosis)
        }.trim()
        val lowerText = clinicalText.lowercase()

        // 1. SpO2 Evaluation
        if (parsedSpo2 != null) {
            when {
                parsedSpo2 < 90 -> {
                    vitalStatuses[VitalFieldType.SPO2] = VitalStatus(TriageSeverity.CRITICAL, "SEVERE HYPOXIA")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "spo2_severe",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "SpO2 $parsedSpo2%",
                            title = "Severe Hypoxemia (SpO2 < 90%)",
                            detail = "Life-threatening low oxygen saturation. Re-check probe on warm finger, initiate immediate O2 therapy & arrange urgent ER transfer.",
                            hindiHint = "तुरंत ऑक्सीजन दें और मरीज को इमरजेंसी / अस्पताल रेफर करें।",
                            actionSteps = listOf(
                                "Start immediate O2 support (keep sitting / semi-Fowler position)",
                                "Verify SpO2 probe on warm finger & check respiratory rate",
                                "Auscultate chest & arrange urgent ER / ICU transfer",
                            ),
                        )
                    )
                }

                parsedSpo2 <= 93 -> {
                    vitalStatuses[VitalFieldType.SPO2] = VitalStatus(TriageSeverity.CRITICAL, "HYPOXIA")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "spo2_low",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "SpO2 $parsedSpo2%",
                            title = "Hypoxia Alert (SpO2 $parsedSpo2%)",
                            detail = "Oxygen saturation below 94%. Assess airway/breathing, give O2 supplementation or nebulization if wheezing, and evaluate for hospital admission.",
                            hindiHint = "ऑक्सीजन कम है — तुरंत सांस की जांच करें और ऑक्सीजन सपोर्ट दें।",
                            actionSteps = listOf(
                                "Re-check SpO2 probe & assess respiratory distress",
                                "Start O2 support (target SpO2 ≥ 94%) / nebulize if bronchospasm",
                                "Consider urgent chest evaluation or ER referral",
                            ),
                        )
                    )
                }

                parsedSpo2 == 94 -> {
                    vitalStatuses[VitalFieldType.SPO2] = VitalStatus(TriageSeverity.CAUTION, "BORDERLINE")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "spo2_borderline",
                            severity = TriageSeverity.CAUTION,
                            badgeText = "SpO2 94%",
                            title = "Borderline Oxygen Saturation (94%)",
                            detail = "Monitor closely and repeat SpO2 after 2 minutes; auscultate lungs for crepitations or wheeze.",
                            hindiHint = "ऑक्सीजन बॉर्डरलाइन है — 2 मिनट बाद दोबारा जांचें।",
                            actionSteps = listOf(
                                "Repeat SpO2 reading & check respiratory rate",
                                "Advise patient to seek immediate ER care if breathlessness worsens",
                            ),
                        )
                    )
                }
            }
        }

        // 2. Blood Pressure Evaluation
        if (parsedBp != null) {
            val (sbp, dbp) = parsedBp
            when {
                sbp >= 180 || dbp >= 120 -> {
                    vitalStatuses[VitalFieldType.BP] = VitalStatus(TriageSeverity.CRITICAL, "HTN CRISIS")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "bp_crisis",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "BP $sbp/$dbp",
                            title = "Hypertensive Crisis (BP ≥ 180/120)",
                            detail = "Check for target organ damage (chest pain, severe headache, visual blur, focal weakness, dyspnea). Avoid abrupt sublingual nifedipine drop; urgent stabilization / ER referral.",
                            hindiHint = "बीपी बहुत अधिक है — सीने में दर्द, तेज सिरदर्द या धुंधला दिखने पर तुरंत ER भेजें।",
                            actionSteps = listOf(
                                "Repeat BP after 5 min rest in both arms",
                                "Screen for chest pain, neurological deficit, vision change or dyspnea",
                                "Perform 12-lead ECG & refer urgently if symptomatic",
                            ),
                        )
                    )
                }

                sbp < 90 || (sbp < 100 && dbp < 60) -> {
                    vitalStatuses[VitalFieldType.BP] = VitalStatus(TriageSeverity.CRITICAL, "HYPOTENSION")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "bp_low",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "BP $sbp/$dbp",
                            title = "Hypotension / Shock Risk (BP $sbp/$dbp)",
                            detail = "Assess perfusion, capillary refill, dehydration, sepsis, anaphylaxis or occult bleeding. Lay patient supine with leg elevation & initiate IV fluids / ER transfer.",
                            hindiHint = "बीपी बहुत कम है — मरीज को लिटाएं, पैर ऊपर रखें और IV फ्लूइड / इमरजेंसी की व्यवस्था करें।",
                            actionSteps = listOf(
                                "Lay patient flat with passive leg raise & check mental status",
                                "Check RBS, pulse volume & signs of dehydration/bleeding",
                                "Establish IV access (NS/RL bolus if indicated) & arrange ER transfer",
                            ),
                        )
                    )
                }

                isFemale && isPregnantLactating && (sbp >= 140 || dbp >= 90) -> {
                    vitalStatuses[VitalFieldType.BP] = VitalStatus(TriageSeverity.CRITICAL, "PREGNANCY HTN")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "bp_preeclampsia",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "Preg BP $sbp/$dbp",
                            title = "Pregnancy Hypertension / Pre-eclampsia Risk",
                            detail = "BP ≥ 140/90 in a pregnant patient requires urgent obstetric evaluation. Check urine protein, pedal edema, headache, epigastric pain & visual disturbances.",
                            hindiHint = "गर्भावस्था में बढ़ा हुआ बीपी खतरनाक हो सकता है — तुरंत स्त्री रोग विशेषज्ञ / अस्पताल भेजें।",
                            actionSteps = listOf(
                                "Repeat BP after 15 min rest in left-lateral position",
                                "Ask for headache, blurred vision, epigastric pain or reduced fetal movement",
                                "Order Urine Albumin / CBC / LFT & urgent Obstetrician referral",
                            ),
                        )
                    )
                }

                sbp >= 160 || dbp >= 100 -> {
                    vitalStatuses[VitalFieldType.BP] = VitalStatus(TriageSeverity.CAUTION, "HIGH BP")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "bp_stage2",
                            severity = TriageSeverity.CAUTION,
                            badgeText = "BP $sbp/$dbp",
                            title = "Stage 2 Hypertension (BP $sbp/$dbp)",
                            detail = "Re-check BP after 5 minutes of calm rest; verify antihypertensive compliance and screen for warning symptoms.",
                            hindiHint = "बीपी काफी बढ़ा हुआ है — 5 मिनट आराम के बाद दोबारा जांचें।",
                            actionSteps = listOf(
                                "Repeat BP after 5 minutes of seated rest",
                                "Review antihypertensive adherence & advise low-salt diet",
                            ),
                        )
                    )
                }
            }
        }

        // 3. Pulse Evaluation
        if (parsedPulse != null) {
            when {
                parsedPulse >= 130 -> {
                    vitalStatuses[VitalFieldType.PULSE] = VitalStatus(TriageSeverity.CRITICAL, "SEVERE TACHY")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "pulse_severe_tachy",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "Pulse $parsedPulse bpm",
                            title = "Severe Tachycardia (≥ 130 bpm)",
                            detail = "Assess for arrhythmia (SVT/AF), shock, hypoxia, severe dehydration, sepsis, or thyrotoxicosis. Urgent 12-lead ECG recommended.",
                            hindiHint = "धड़कन बहुत तेज है — तुरंत ECG और BP/SpO2 की जांच करें।",
                            actionSteps = listOf(
                                "Perform urgent 12-lead ECG & check rhythm regularity",
                                "Assess hydration, fever, SpO2 & blood pressure",
                            ),
                        )
                    )
                }

                parsedPulse <= 45 -> {
                    vitalStatuses[VitalFieldType.PULSE] = VitalStatus(TriageSeverity.CRITICAL, "SEVERE BRADY")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "pulse_severe_brady",
                            severity = TriageSeverity.CRITICAL,
                            badgeText = "Pulse $parsedPulse bpm",
                            title = "Severe Bradycardia (≤ 45 bpm)",
                            detail = "Risk of heart block or hemodynamic compromise. Check dizziness/syncope, beta-blocker/digoxin history & obtain immediate 12-lead ECG.",
                            hindiHint = "धड़कन बहुत धीमी है — चक्कर या बेहोशी होने पर तुरंत ECG व अस्पताल रेफर करें।",
                            actionSteps = listOf(
                                "Obtain immediate 12-lead ECG (rule out AV block)",
                                "Review beta-blocker / CCB / digoxin use & check BP",
                                "Refer urgently to Emergency if symptomatic",
                            ),
                        )
                    )
                }

                parsedPulse >= 110 -> {
                    vitalStatuses[VitalFieldType.PULSE] = VitalStatus(TriageSeverity.CAUTION, "TACHYCARDIA")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "pulse_tachy",
                            severity = TriageSeverity.CAUTION,
                            badgeText = "Pulse $parsedPulse bpm",
                            title = "Tachycardia ($parsedPulse bpm)",
                            detail = "Elevated resting heart rate. Correlate with fever, pain, anemia, dehydration, anxiety, or cardiac causes.",
                            hindiHint = "पल्स रेट बढ़ा हुआ है — बुखार, पानी की कमी या घबराहट की जांच करें।",
                            actionSteps = listOf(
                                "Correlate pulse with temperature, hydration & SpO2",
                            ),
                        )
                    )
                }

                parsedPulse <= 54 -> {
                    vitalStatuses[VitalFieldType.PULSE] = VitalStatus(TriageSeverity.CAUTION, "BRADYCARDIA")
                    alerts.add(
                        EmergencyAlertItem(
                            id = "pulse_brady",
                            severity = TriageSeverity.CAUTION,
                            badgeText = "Pulse $parsedPulse bpm",
                            title = "Bradycardia ($parsedPulse bpm)",
                            detail = "Low pulse rate. Check for dizziness, fatigue, thyroid status, or rate-lowering medications.",
                            hindiHint = "पल्स रेट कम है — चक्कर या कमजोरी के लक्षण पूछें।",
                            actionSteps = listOf(
                                "Check for syncope/dizziness & consider baseline ECG",
                            ),
                        )
                    )
                }
            }
        }

        // 4. Shock Index (Pulse / SBP >= 1.0)
        if (parsedPulse != null && parsedBp != null && parsedBp.first > 0) {
            val shockIndex = parsedPulse.toDouble() / parsedBp.first.toDouble()
            if (shockIndex >= 1.0) {
                val formattedSi = String.format("%.2f", shockIndex)
                if (vitalStatuses[VitalFieldType.BP]?.severity != TriageSeverity.CRITICAL) {
                    vitalStatuses[VitalFieldType.BP] = VitalStatus(TriageSeverity.CRITICAL, "SHOCK IDX")
                }
                if (vitalStatuses[VitalFieldType.PULSE]?.severity != TriageSeverity.CRITICAL) {
                    vitalStatuses[VitalFieldType.PULSE] = VitalStatus(TriageSeverity.CRITICAL, "SHOCK IDX")
                }
                alerts.add(
                    EmergencyAlertItem(
                        id = "shock_index",
                        severity = TriageSeverity.CRITICAL,
                        badgeText = "Shock Index $formattedSi",
                        title = "Elevated Shock Index (≥ 1.0) — Occult Shock Risk",
                        detail = "Heart rate ($parsedPulse) exceeds systolic BP (${parsedBp.first}). Early marker of hypovolemia, sepsis, dengue shock, or GI hemorrhage even before overt hypotension.",
                        hindiHint = "शॉक इंडेक्स बढ़ा है — मरीज में डिहाइड्रेशन, सेप्सिस या अंदरूनी कमजोरी का खतरा हो सकता है।",
                        actionSteps = listOf(
                            "Assess capillary refill, urine output & extremities for cold/clammy skin",
                            "Monitor vitals every 10–15 minutes & prepare IV fluid resuscitation / ER transfer",
                        ),
                    )
                )
            }
        }

        // 5. High-Grade Fever / Hyperpyrexia in clinical notes
        if (lowerText.isNotBlank()) {
            val tempFMatch = tempFRegex.find(lowerText)
            val tempF = tempFMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val tempCMatch = tempCRegex.find(lowerText)
            val tempC = tempCMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val hasHighFeverKeyword = listOf("hyperpyrexia", "high grade fever", "high-grade fever", "तेज बुखार").any { lowerText.contains(it) }
            if ((tempF != null && tempF >= 103.0) || (tempC != null && tempC >= 39.4) || (hasHighFeverKeyword && (parsedPulse ?: 0) >= 110)) {
                val tempBadge = when {
                    tempF != null && tempF >= 103.0 -> "Temp ${tempF}°F"
                    tempC != null && tempC >= 39.4 -> "Temp ${tempC}°C"
                    else -> "High Fever + Tachy"
                }
                alerts.add(
                    EmergencyAlertItem(
                        id = "hyperpyrexia",
                        severity = TriageSeverity.CRITICAL,
                        badgeText = tempBadge,
                        title = "Hyperpyrexia / Sepsis Watch",
                        detail = "High-grade fever (≥103°F) or fever with tachycardia. Initiate tepid sponging + antipyretic, check hydration/meningeal signs & rule out dengue/malaria/sepsis.",
                        hindiHint = "बहुत तेज बुखार — ठंडे पानी की पट्टी रखें और डिहाइड्रेशन / झटके (बच्चों में) पर नजर रखें।",
                        actionSteps = listOf(
                            "Start tepid sponging & immediate antipyretic dosing",
                            "Screen for neck stiffness, petechial rash, lethargy or dehydration",
                        ),
                    )
                )
            }

            // 6. Bilingual Red-Flag Symptoms / Diagnosis Rules
            evaluateRedFlagSymptoms(lowerText, alerts)
        }

        // Sort Critical first, then Caution
        val sortedAlerts = alerts.sortedBy { if (it.severity == TriageSeverity.CRITICAL) 0 else 1 }
        val overallSeverity = when {
            sortedAlerts.any { it.severity == TriageSeverity.CRITICAL } -> TriageSeverity.CRITICAL
            sortedAlerts.isNotEmpty() -> TriageSeverity.CAUTION
            else -> TriageSeverity.NORMAL
        }

        val checklist = linkedSetOf<String>()
        sortedAlerts.forEach { alert ->
            alert.actionSteps.forEach { checklist.add(it) }
        }

        return EmergencyTriageResult(
            overallSeverity = overallSeverity,
            alerts = sortedAlerts,
            checklist = checklist.toList(),
            vitalStatuses = vitalStatuses,
        )
    }

    private fun evaluateRedFlagSymptoms(
        lowerText: String,
        alerts: MutableList<EmergencyAlertItem>,
    ) {
        val cardiacKeywords = listOf(
            "chest pain", "chest tightness", "chest heaviness", "angina", "acute mi",
            "myocardial infarction", "radiating to left arm", "radiating to jaw",
            "सीने में दर्द", "छाती में दर्द", "सीने में जकड़न", "छाती में भारीपन",
        )
        if (cardiacKeywords.any { lowerText.contains(it) }) {
            alerts.add(
                EmergencyAlertItem(
                    id = "rf_cardiac",
                    severity = TriageSeverity.CRITICAL,
                    badgeText = "Cardiac Red Flag",
                    title = "Acute Chest Pain / ACS Warning",
                    detail = "Rule out Acute Coronary Syndrome immediately. Perform 12-lead ECG, check BP & SpO2, consider chewable Aspirin 300mg (if no allergy/GI bleed), and refer to Cardiac ER.",
                    hindiHint = "सीने में दर्द को गंभीरता से लें — तुरंत ECG करें और कार्डियक इमरजेंसी में भेजें।",
                    actionSteps = listOf(
                        "Immediate 12-lead ECG within 10 minutes",
                        "Check BP in both arms & SpO2; keep patient resting",
                        "Consider Aspirin 300mg chewable (if no contraindication) & urgent ER transfer",
                    ),
                )
            )
        }

        val neuroKeywords = listOf(
            "stroke", "slurred speech", "facial droop", "hemiparesis", "paralysis",
            "one side weakness", "seizure", "convulsion", "fits", "unconscious",
            "altered sensorium", "syncope", "fainting", "thunderclap headache",
            "लकवा", "मुंह टेढ़ा", "मिर्गी", "झटके", "बेहोशी", "चक्कर आकर गिरना",
        )
        if (neuroKeywords.any { lowerText.contains(it) }) {
            alerts.add(
                EmergencyAlertItem(
                    id = "rf_neuro",
                    severity = TriageSeverity.CRITICAL,
                    badgeText = "Neuro Red Flag",
                    title = "Stroke / Seizure / Altered Sensorium Alert",
                    detail = "Check Airway/Breathing & immediate Random Blood Sugar (RBS). Record exact symptom onset time (stroke golden window) & transfer urgently for CT/ER care.",
                    hindiHint = "तुरंत ब्लड शुगर (RBS) जांचें, लक्षण शुरू होने का समय नोट करें और इमरजेंसी रेफर करें।",
                    actionSteps = listOf(
                        "Check Airway, Breathing, Circulation (ABC) & immediate RBS",
                        "Note exact symptom onset time (Golden Hour for stroke)",
                        "Arrange urgent hospital / CT scan transfer",
                    ),
                )
            )
        }

        val respKeywords = listOf(
            "severe breathlessness", "severe dyspnea", "shortness of breath", "respiratory distress",
            "unable to speak", "stridor", "cyanosis", "status asthmaticus", "gasping",
            "सांस लेने में तकलीफ", "दम घुटना", "तेज सांस फूलना", "सांस फूल रही",
        )
        if (respKeywords.any { lowerText.contains(it) }) {
            alerts.add(
                EmergencyAlertItem(
                    id = "rf_respiratory",
                    severity = TriageSeverity.CRITICAL,
                    badgeText = "Airway / Breathing",
                    title = "Acute Respiratory Distress Red Flag",
                    detail = "Keep patient upright, measure SpO2 immediately, start O2 if <94% & nebulize if bronchospasm/wheeze present. Refer urgently if distress persists.",
                    hindiHint = "मरीज को सीधा बैठाएं, SpO2 जांचें और तुरंत ऑक्सीजन / नेबुलाइजेशन दें।",
                    actionSteps = listOf(
                        "Prop patient upright & measure SpO2 immediately",
                        "Start O2 support or bronchodilator nebulization as indicated",
                        "Arrange urgent ER care if persistent distress or SpO2 < 94%",
                    ),
                )
            )
        }

        val bleedingKeywords = listOf(
            "hematemesis", "blood in vomit", "vomiting blood", "melena", "hemoptysis",
            "coughing blood", "severe bleeding", "dengue shock", "dengue warning",
            "खून की उल्टी", "खून आना", "काला मल", "ब्लीडिंग",
        )
        if (bleedingKeywords.any { lowerText.contains(it) }) {
            alerts.add(
                EmergencyAlertItem(
                    id = "rf_bleeding",
                    severity = TriageSeverity.CRITICAL,
                    badgeText = "Bleeding / Shock",
                    title = "Active Bleeding / Dengue Warning Alert",
                    detail = "Assess BP, pulse & pallor immediately. Avoid NSAIDs/Aspirin, keep NPO if GI bleed, establish IV access & refer to hospital.",
                    hindiHint = "खून आने या डेंगू के खतरे में NSAID/पेनकिलर न दें — तुरंत अस्पताल रेफर करें।",
                    actionSteps = listOf(
                        "Avoid NSAIDs / Aspirin completely",
                        "Check BP, pulse & CBC/Platelets; arrange urgent hospital transfer",
                    ),
                )
            )
        }

        val sugarKeywords = listOf(
            "hypoglycemia", "low sugar", "dka", "ketoacidosis",
            "शुगर कम", "लो शुगर",
        )
        val rbsLow = Regex("""(?:rbs|sugar|fbs|glucose)\s*[:=\-<]?\s*([2-6]\d)\b""").containsMatchIn(lowerText)
        val rbsHigh = Regex("""(?:rbs|sugar|fbs|ppbs|glucose)\s*[:=\->]?\s*([4-9]\d{2})\b""").containsMatchIn(lowerText)
        if (sugarKeywords.any { lowerText.contains(it) } || rbsLow || rbsHigh) {
            val isLow = rbsLow || lowerText.contains("hypoglycemia") || lowerText.contains("low sugar") || lowerText.contains("शुगर कम") || lowerText.contains("लो शुगर")
            alerts.add(
                EmergencyAlertItem(
                    id = "rf_sugar",
                    severity = TriageSeverity.CRITICAL,
                    badgeText = if (isLow) "Hypoglycemia" else "Severe Hyperglycemia",
                    title = if (isLow) "Hypoglycemia Emergency (Low Blood Sugar)" else "Severe Hyperglycemia / DKA Risk",
                    detail = if (isLow) {
                        "Give 15–20g fast-acting oral glucose immediately (if conscious) or IV Dextrose 25%/50% if drowsy/unconscious; recheck RBS in 15 min."
                    } else {
                        "Blood glucose critically high (≥400 mg/dL). Check hydration, breathing pattern (Kussmaul), urine ketones & refer urgently for IV fluids/insulin."
                    },
                    hindiHint = if (isLow) {
                        "मरीज होश में है तो तुरंत ग्लूकोज/मीठा पानी पिलाएं और 15 मिनट में शुगर दोबारा जांचें।"
                    } else {
                        "शुगर बहुत ज्यादा है — पानी की कमी / DKA की जांच के लिए तुरंत अस्पताल भेजें।"
                    },
                    actionSteps = if (isLow) {
                        listOf(
                            "Give oral glucose (if conscious & swallowing safely) or IV Dextrose",
                            "Recheck Random Blood Sugar (RBS) after 15 minutes",
                        )
                    } else {
                        listOf(
                            "Check hydration status, breathing & urine/blood ketones",
                            "Arrange urgent hospital referral for IV fluids & insulin",
                        )
                    },
                )
            )
        }
    }
}

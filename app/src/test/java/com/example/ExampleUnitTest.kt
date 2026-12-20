package com.example

import com.example.data.model.AgeUnit
import com.example.data.model.ClinicProfile
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.data.model.PrescriptionRecord
import com.example.data.model.RxAutoGenerator
import com.example.data.model.RxCatalog
import com.example.util.RxPrintHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun autocompleteSuggestsMatchingClinicalDrugs() {
        val suggestions = RxCatalog.suggestMedicines("Paracetamol")
        assertTrue(suggestions.any { it.contains("Paracetamol", ignoreCase = true) })
    }

    @Test
    fun shortNameMatcherFindsSavedMedicinesByShortPrefixAcronymAndSubsequence() {
        val saved = listOf(
            com.example.data.model.SavedMedicine(
                normalizedKey = "tab. dolo 650",
                fullName = "Tab. Dolo 650",
                shortName = "Dolo 650",
                defaultDoseFrequency = "1-1-1 (TDS)",
                defaultTiming = "After Food",
                defaultDuration = "3 Days",
                usageCount = 5,
            ),
            com.example.data.model.SavedMedicine(
                normalizedKey = "tab. augmentin 625 duo",
                fullName = "Tab. Augmentin 625 Duo",
                shortName = "Augmentin 625 Duo",
                defaultDoseFrequency = "1-0-1 (BD)",
                defaultTiming = "After Food",
                defaultDuration = "5 Days",
                usageCount = 3,
            ),
        )

        val doloMatches = RxCatalog.suggestCombined("dol", saved)
        assertEquals("Tab. Dolo 650", doloMatches.first().fullName)
        assertTrue(doloMatches.first().isSavedCustom)
        assertEquals("1-1-1 (TDS)", doloMatches.first().doseFrequency)

        val subseqMatches = RxCatalog.suggestCombined("pcm", emptyList())
        assertTrue(subseqMatches.any { it.fullName.contains("Paracetamol", ignoreCase = true) })

        val acronymMatches = RxCatalog.suggestCombined("ad", saved)
        assertTrue(acronymMatches.any { it.fullName == "Tab. Augmentin 625 Duo" })
    }

    @Test
    fun formatDisplayDateFormatsIsoDates() {
        assertEquals("09 Dec 2026", RxPrintHelper.formatDisplayDate("2026-12-09"))
    }

    @Test
    fun autoGeneratorSelectsAdultTabletsForAdultFeverAndCough() {
        val result = RxAutoGenerator.generate(
            diagnosisInput = "High fever with cough",
            ageValue = "32",
            ageUnit = AgeUnit.YEARS,
        )
        assertFalse(result.isPediatric)
        assertTrue(result.medicines.any { it.name.contains("Paracetamol", ignoreCase = true) })
        assertTrue(result.medicines.any { it.name.contains("Azithromycin", ignoreCase = true) })
    }

    @Test
    fun autoGeneratorSelectsPediatricSyrupsForChildren() {
        val result = RxAutoGenerator.generate(
            diagnosisInput = "Fever",
            ageValue = "5",
            ageUnit = AgeUnit.YEARS,
        )
        assertTrue(result.isPediatric)
        assertTrue(result.medicines.any { it.name.startsWith("Syp.", ignoreCase = true) })
    }

    @Test
    fun autoGeneratorDetectsElevatedBpAndLowSpo2() {
        val result = RxAutoGenerator.generate(
            diagnosisInput = "Headache",
            ageValue = "55",
            ageUnit = AgeUnit.YEARS,
            bloodPressure = "160/100 mmHg",
            spo2 = "92%",
        )
        assertTrue(result.medicines.any { it.name.contains("Amlodipine", ignoreCase = true) })
        assertTrue(result.suggestedDiagnosis.contains("Low SpO2"))
    }

    @Test
    fun a4HtmlIncludesLetterheadPatientVitalsAndMedicines() {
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

    @Test
    fun multipleComplaintsFormatAndParseRoundTrip() {
        val items = listOf(
            com.example.data.model.ComplaintItem(text = "Fever", duration = "3 days"),
            com.example.data.model.ComplaintItem(text = "Dry Cough", duration = "2 days"),
            com.example.data.model.ComplaintItem(text = "Body Ache", duration = ""),
        )
        val formatted = RxCatalog.formatComplaintsAndNotes(items, "Advise hydration and rest")
        assertTrue(formatted.contains("• Fever (3 days)"))
        assertTrue(formatted.contains("• Dry Cough (2 days)"))
        assertTrue(formatted.contains("• Body Ache"))
        assertTrue(formatted.contains("Notes: Advise hydration and rest"))

        val (parsedComplaints, parsedNotes) = RxCatalog.parseComplaintsAndNotes(formatted)
        assertEquals(3, parsedComplaints.size)
        assertEquals("Fever", parsedComplaints[0].text)
        assertEquals("3 days", parsedComplaints[0].duration)
        assertEquals("Dry Cough", parsedComplaints[1].text)
        assertEquals("2 days", parsedComplaints[1].duration)
        assertEquals("Body Ache", parsedComplaints[2].text)
        assertEquals("", parsedComplaints[2].duration)
        assertEquals("Advise hydration and rest", parsedNotes)
    }

    @Test
    fun a4HtmlHidesHeaderAndReservesMarginWhenHideHeaderOnPrintEnabled() {
        val clinic = ClinicProfile(
            clinicName = "Greenleaf Clinic",
            doctorName = "Dr. Patel",
            hideHeaderOnPrint = true,
        )
        val record = PrescriptionRecord(
            localId = 1L,
            rxId = "RX-2026-002",
            dateIso = "2026-12-09",
            patientName = "Priya Verma",
            ageValue = "29",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.FEMALE,
            phone = "",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "• Fever (2 days)\n• Headache",
            medicines = emptyList(),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val html = RxPrintHelper.buildA4PrescriptionHtml(clinic, record)
        assertFalse(html.contains("Greenleaf Clinic"))
        assertTrue(html.contains("36mm"))
        assertTrue(html.contains("RX-2026-002"))
        assertTrue(html.contains("Priya Verma"))
    }

    @Test
    fun a4HtmlOmitsFooterWhenHideFooterOnPrintEnabled() {
        val clinic = ClinicProfile(
            clinicName = "Greenleaf Clinic",
            doctorName = "Dr. Patel",
            hideFooterOnPrint = true,
        )
        val record = PrescriptionRecord(
            localId = 1L,
            rxId = "RX-2026-003",
            dateIso = "2026-12-09",
            patientName = "Amit Singh",
            ageValue = "35",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.MALE,
            phone = "",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "• Cough",
            medicines = emptyList(),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val html = RxPrintHelper.buildA4PrescriptionHtml(clinic, record)
        assertFalse(html.contains("Generated digitally via MediRx Pro"))
        assertFalse(html.contains("class=\"footer\""))
        assertTrue(html.contains("Greenleaf Clinic"))
        assertTrue(html.contains("RX-2026-003"))
    }

    @Test
    fun reportAnalyzerParsesStructuredJsonResponse() {
        val sampleJson = """
            {
              "patientName": "Vikram Rao",
              "ageValue": "41",
              "ageUnit": "Years",
              "gender": "Male",
              "phone": "9876501234",
              "bloodPressure": "138/88 mmHg",
              "weight": "74 kg",
              "pulse": "84 bpm",
              "spo2": "98%",
              "complaints": [
                {"text": "Low Hemoglobin / Anemia", "duration": "Hb 9.4 g/dL"},
                {"text": "Enteric Fever (Widal Positive)", "duration": "1:160"}
              ],
              "clinicalSummary": "Iron deficiency anemia with enteric fever. Advise hydration.",
              "medicines": [
                {
                  "name": "Tab. Cefixime 200mg",
                  "doseFrequency": "1-0-1 (BD)",
                  "timingInstructions": "After Food",
                  "duration": "7 Days"
                },
                {
                  "name": "Tab. Ferrous Ascorbate + Folic Acid",
                  "doseFrequency": "1-0-0 (OD)",
                  "timingInstructions": "After Food",
                  "duration": "1 Month"
                }
              ]
            }
        """.trimIndent()

        val result = com.example.data.ai.ReportAnalyzer.parseAnalysisJson(sampleJson)
        assertEquals("Vikram Rao", result.patientName)
        assertEquals("41", result.ageValue)
        assertEquals(AgeUnit.YEARS, result.ageUnit)
        assertEquals(Gender.MALE, result.gender)
        assertEquals("9876501234", result.phone)
        assertEquals("138/88 mmHg", result.bloodPressure)
        assertEquals(2, result.complaints.size)
        assertEquals("Low Hemoglobin / Anemia", result.complaints[0].text)
        assertEquals("Hb 9.4 g/dL", result.complaints[0].duration)
        assertTrue(result.clinicalSummary.contains("enteric fever"))
        assertEquals(2, result.medicines.size)
        assertEquals("Tab. Cefixime 200mg", result.medicines[0].name)
        assertEquals("1-0-1 (BD)", result.medicines[0].doseFrequency)
    }

    @Test
    fun reportAnalyzerParsesDiseasePhotoAndMultiReportJson() {
        val sampleJson = """
            {
              "patientName": "",
              "ageValue": "28",
              "ageUnit": "Years",
              "gender": "Female",
              "complaints": [
                {"text": "Tinea Corporis (Fungal Skin Ringworm)", "duration": "Visible on photo"},
                {"text": "Allergic Pruritus", "duration": "From report"}
              ],
              "clinicalSummary": "Superficial dermatophytosis observed on skin photo. Keep affected skin clean and dry.",
              "medicines": [
                {
                  "name": "Tab. Terbinafine 250mg",
                  "doseFrequency": "1-0-0 (OD)",
                  "timingInstructions": "After Food",
                  "duration": "15 Days"
                },
                {
                  "name": "Oint. Clotrimazole 1% Cream",
                  "doseFrequency": "1-0-1 (BD)",
                  "timingInstructions": "Apply Locally",
                  "duration": "15 Days"
                }
              ]
            }
        """.trimIndent()

        val result = com.example.data.ai.ReportAnalyzer.parseAnalysisJson(sampleJson)
        assertEquals("", result.patientName)
        assertEquals(Gender.FEMALE, result.gender)
        assertEquals(2, result.complaints.size)
        assertEquals("Tinea Corporis (Fungal Skin Ringworm)", result.complaints[0].text)
        assertEquals("Visible on photo", result.complaints[0].duration)
        assertEquals(2, result.medicines.size)
        assertEquals("Oint. Clotrimazole 1% Cream", result.medicines[1].name)
        assertEquals("Apply Locally", result.medicines[1].timingInstructions)
    }

    @Test
    fun bilingualDosageChipsAndAddDaysHelperWorkProperly() {
        assertEquals(6, RxCatalog.bilingualDosageInstructions.size)
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("सुबह - शाम (खाने के बाद)"))
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("सुबह - दोपहर - शाम (खाने के बाद)"))
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("सुबह खाली पेट (नाश्ते से पहले)"))
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("रात को सोने से पहले"))
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("दोपहर - रात (खाने के बाद)"))
        assertTrue(RxCatalog.bilingualDosageInstructions.contains("जरूरत पड़ने पर (बुखार / दर्द)"))

        assertEquals("2026-12-14", RxPrintHelper.addDaysToIso("2026-12-09", 5))
        assertEquals("2027-01-03", RxPrintHelper.addDaysToIso("2026-12-29", 5))
    }

    @Test
    fun oneClickHindiTranslatorsCoverProblemsDurationAndDosing() {
        assertEquals("बुखार", RxCatalog.translateProblemToHindi("Fever"))
        assertEquals("जुकाम / गले में खराश", RxCatalog.translateProblemToHindi("Cold / Sore Throat"))
        assertEquals(
            "तेज वायरल बुखार व पूरे शरीर में बदन दर्द. पर्याप्त पानी पिएं और पूरा आराम करें.",
            RxCatalog.translateProblemToHindi("Acute viral pyrexia with generalized body ache. Advise adequate hydration & rest.")
        )
        assertEquals("3 दिन", RxCatalog.translateDurationToHindi("3 days"))
        assertEquals("खाना खाने के बाद", RxCatalog.translateTimingToHindi("After Food"))
        assertEquals("खाली पेट (नाश्ते से पहले)", RxCatalog.translateTimingToHindi("Empty Stomach"))
        assertEquals("5 दिन", RxCatalog.translateMedicineDurationToHindi("5 Days"))
        assertEquals(
            "सुबह - दोपहर - शाम (खाना खाने के बाद)",
            RxCatalog.translateDoseTimingToHindi("1-1-1 (TDS)", "After Food")
        )
        assertEquals(
            "2 चम्मच सुबह - दोपहर - शाम (खाना खाने के बाद)",
            RxCatalog.translateDoseTimingToHindi("2 TSF (TDS)", "खाना खाने के बाद")
        )

        val englishRecord = PrescriptionRecord(
            localId = 99L,
            rxId = "RX-2026-099",
            dateIso = "2026-12-11",
            patientName = "Rajeev Ranjan",
            ageValue = "32",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.MALE,
            phone = "",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "• Fever (2 days)\n• Acidity / Gas (1 day)\nNotes: Avoid spicy & oily food.",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Paracetamol 650mg",
                    doseFrequency = "1-1-1 (TDS)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                    hindiInstruction = "",
                )
            ),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val hindiRecord = RxCatalog.convertRecordToHindi(englishRecord)
        assertTrue(hindiRecord.diagnosis.contains("• बुखार (2 दिन)"))
        assertTrue(hindiRecord.diagnosis.contains("• एसिडिटी / गैस (1 दिन)"))
        assertTrue(hindiRecord.diagnosis.contains("मसालेदार व तला-भुना खाना न खाएं"))
        assertEquals("खाना खाने के बाद", hindiRecord.medicines.first().timingInstructions)
        assertEquals("3 दिन", hindiRecord.medicines.first().duration)
        assertEquals("सुबह - दोपहर - शाम (खाना खाने के बाद)", hindiRecord.medicines.first().hindiInstruction)
    }

    @Test
    fun a4HtmlIncludesHindiInstructionAndFollowUpDate() {
        val clinic = ClinicProfile(clinicName = "Care Clinic", doctorName = "Dr. Sharma")
        val record = PrescriptionRecord(
            localId = 10L,
            rxId = "RX-2026-010",
            dateIso = "2026-12-09",
            followUpDateIso = "2026-12-16",
            patientName = "Sunita Devi",
            ageValue = "38",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.FEMALE,
            phone = "9876543210",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "Fever",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Paracetamol 650mg",
                    doseFrequency = "1-0-1 (BD)",
                    timingInstructions = "After Food",
                    duration = "3 Days",
                    hindiInstruction = "सुबह - शाम (खाने के बाद)",
                )
            ),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )
        val html = RxPrintHelper.buildA4PrescriptionHtml(clinic, record)
        assertTrue(html.contains("Tab. Paracetamol 650mg"))
        assertTrue(html.contains("सुबह - शाम (खाने के बाद)"))
        assertTrue(html.contains("NEXT VISIT / FOLLOW-UP DATE"))
        assertTrue(html.contains("16 Dec 2026"))
    }

    @Test
    fun whatsappShareUrlAndSummaryFormatCorrectlyWithAndWithoutPhone() {
        val clinic = ClinicProfile(clinicName = "MediRx Care", doctorName = "Dr. Ananya Sharma")
        val record = PrescriptionRecord(
            localId = 2L,
            rxId = "RX-2026-011",
            dateIso = "2026-12-09",
            followUpDateIso = "2026-12-14",
            patientName = "Rohan Mehta",
            ageValue = "34",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.MALE,
            phone = "9876543210",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "",
            medicines = listOf(
                MedicineItem(
                    name = "Tab. Pantoprazole 40mg",
                    doseFrequency = "1-0-0 (OD)",
                    timingInstructions = "Empty Stomach",
                    duration = "5 Days",
                    hindiInstruction = "सुबह खाली पेट (नाश्ते से पहले)",
                )
            ),
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )

        val summary = RxPrintHelper.buildWhatsAppRxSummary(clinic, record)
        assertTrue(summary.contains("MediRx Care"))
        assertTrue(summary.contains("Dr. Ananya Sharma"))
        assertTrue(summary.contains("RX-2026-011"))
        assertTrue(summary.contains("Rohan Mehta (34 Yrs, Male)"))
        assertTrue(summary.contains("सुबह खाली पेट (नाश्ते से पहले)"))
        assertTrue(summary.contains("14 Dec 2026"))

        val withTenDigit = RxPrintHelper.buildWhatsAppShareUrl("98765-43210", summary)
        assertTrue(withTenDigit.startsWith("https://wa.me/919876543210?text="))

        val withLeadingZero = RxPrintHelper.buildWhatsAppShareUrl("09876543210", summary)
        assertTrue(withLeadingZero.startsWith("https://wa.me/919876543210?text="))

        val withoutPhone = RxPrintHelper.buildWhatsAppShareUrl("", summary)
        assertTrue(withoutPhone.startsWith("https://wa.me/?text="))
    }

    @Test
    fun labTestsCatalogFeePresetsAndPaymentModeWorkCorrectly() {
        assertEquals(30, RxCatalog.commonLabTests.size)
        assertTrue(RxCatalog.commonLabTests.contains("CBC, ESR"))
        assertTrue(RxCatalog.commonLabTests.contains("BT, CT"))
        assertTrue(RxCatalog.commonLabTests.contains("ABO RH Typing (H/W)"))
        assertTrue(RxCatalog.commonLabTests.contains("RPR (H/W)"))
        assertTrue(RxCatalog.commonLabTests.contains("MP Kit, Typhoid Kit"))
        assertTrue(RxCatalog.commonLabTests.contains("Dengue Test"))
        assertTrue(RxCatalog.commonLabTests.contains("B. Sugar (R)"))
        assertTrue(RxCatalog.commonLabTests.contains("B. Sugar (F) & (PP)"))
        assertTrue(RxCatalog.commonLabTests.contains("HbA1c"))
        assertTrue(RxCatalog.commonLabTests.contains("B. Urea, S. Creat."))
        assertTrue(RxCatalog.commonLabTests.contains("Serum Electrolyte"))
        assertTrue(RxCatalog.commonLabTests.contains("S. Uric Acid"))
        assertTrue(RxCatalog.commonLabTests.contains("T3, T4, TSH"))
        assertTrue(RxCatalog.commonLabTests.contains("HIV I/II, HBsAg"))
        assertTrue(RxCatalog.commonLabTests.contains("Anti HCV"))
        assertTrue(RxCatalog.commonLabTests.contains("Total Lipid Profile"))
        assertTrue(RxCatalog.commonLabTests.contains("Total IgE levels"))
        assertTrue(RxCatalog.commonLabTests.contains("RA Factor"))
        assertTrue(RxCatalog.commonLabTests.contains("ASO Titer"))
        assertTrue(RxCatalog.commonLabTests.contains("Serum Bilirubin"))
        assertTrue(RxCatalog.commonLabTests.contains("SGPT"))
        assertTrue(RxCatalog.commonLabTests.contains("Tropo Kit"))
        assertTrue(RxCatalog.commonLabTests.contains("R/E of Urine/Stool"))
        assertTrue(RxCatalog.commonLabTests.contains("C/S of Urine/Stool"))
        assertTrue(RxCatalog.commonLabTests.contains("Chest X-Ray"))

        assertEquals(listOf(0, 100, 200, 300, 500), RxCatalog.consultationFeePresets)
        assertEquals(com.example.data.model.PaymentMode.CASH, com.example.data.model.PaymentMode.fromName("Cash"))
        assertEquals(com.example.data.model.PaymentMode.UPI, com.example.data.model.PaymentMode.fromName("upi"))
    }

    @Test
    fun autoSuggestsLabTestsBasedOnClinicalProblemsAndVitals() {
        val jointLabs = RxAutoGenerator.suggestLabTests("Severe joint pain and swelling in knee")
        assertTrue(jointLabs.contains("S. Uric Acid"))
        assertTrue(jointLabs.contains("RA Factor"))
        assertTrue(jointLabs.contains("ASO Titer"))

        val jaundiceLabs = RxAutoGenerator.suggestLabTests("Jaundice and elevated bilirubin")
        assertTrue(jaundiceLabs.contains("Serum Bilirubin"))
        assertTrue(jaundiceLabs.contains("SGPT"))
        assertTrue(jaundiceLabs.contains("LFT"))

        val cardiacLabs = RxAutoGenerator.suggestLabTests("Acute chest pain")
        assertTrue(cardiacLabs.contains("Tropo Kit"))
        assertTrue(cardiacLabs.contains("Total Lipid Profile"))

        val ancLabs = RxAutoGenerator.suggestLabTests("Pregnancy ANC checkup")
        assertTrue(ancLabs.contains("ABO RH Typing (H/W)"))
        assertTrue(ancLabs.contains("RPR (H/W)"))
        assertTrue(ancLabs.contains("HIV I/II, HBsAg"))

        val feverRx = RxAutoGenerator.generate(
            diagnosisInput = "High fever since 3 days",
            ageValue = "32",
            ageUnit = AgeUnit.YEARS,
            bloodPressure = "154/96 mmHg",
        )
        assertTrue(feverRx.recommendedLabTests.contains("CBC, ESR"))
        assertTrue(feverRx.recommendedLabTests.contains("MP Kit, Typhoid Kit"))
        assertTrue(feverRx.recommendedLabTests.contains("Dengue Test"))
        assertTrue(feverRx.recommendedLabTests.contains("Total Lipid Profile"))
    }

    @Test
    fun reportAnalyzerParsesRecommendedLabTests() {
        val json = """
            {
              "patientName": "Suresh Verma",
              "ageValue": "42",
              "ageUnit": "Years",
              "gender": "Male",
              "complaints": [{"text": "High grade fever", "duration": "4 days"}],
              "clinicalSummary": "Suspected enteric fever",
              "recommendedLabTests": ["CBC, ESR", "MP Kit, Typhoid Kit", "Widal Test"],
              "medicines": [{"name": "Tab. Cefixime 200mg", "doseFrequency": "1-0-1 (BD)", "timingInstructions": "After Food", "duration": "5 Days"}]
            }
        """.trimIndent()
        val parsed = com.example.data.ai.ReportAnalyzer.parseAnalysisJson(json)
        assertEquals(listOf("CBC, ESR", "MP Kit, Typhoid Kit", "Widal Test"), parsed.recommendedLabTests)
    }

    @Test
    fun a4HtmlAndWhatsAppSummaryIncludeAdvisedLabTests() {
        val clinic = ClinicProfile(clinicName = "MediRx Care", doctorName = "Dr. Sharma")
        val record = PrescriptionRecord(
            localId = 15L,
            rxId = "RX-2026-015",
            dateIso = "2026-12-09",
            patientName = "Kavita Joshi",
            ageValue = "30",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.FEMALE,
            phone = "9811122233",
            address = "",
            bloodPressure = "",
            weight = "",
            pulse = "",
            spo2 = "",
            diagnosis = "• Fever (3 days)",
            labTests = listOf("CBC, ESR", "Dengue NS1", "Widal Test", "Total Lipid Profile"),
            medicines = listOf(
                MedicineItem(name = "Tab. Paracetamol 650mg")
            ),
            consultationFee = 300,
            paymentMode = com.example.data.model.PaymentMode.UPI,
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )

        val html = RxPrintHelper.buildA4PrescriptionHtml(clinic, record)
        assertTrue(html.contains("ADVISED INVESTIGATIONS / LAB TESTS"))
        assertTrue(html.contains("CBC, ESR"))
        assertTrue(html.contains("Dengue NS1"))
        assertTrue(html.contains("Widal Test"))
        assertTrue(html.contains("Total Lipid Profile"))

        val summary = RxPrintHelper.buildWhatsAppRxSummary(clinic, record)
        assertTrue(summary.contains("Advised Investigations / Lab Tests"))
        assertTrue(summary.contains("CBC, ESR, Dengue NS1, Widal Test, Total Lipid Profile"))
    }

    @Test
    fun starterProtocolTemplatesContainThreeOpdProtocolsWithHindiInstructions() {
        val starters = com.example.data.model.ProtocolTemplateDefaults.starterTemplates
        assertEquals(3, starters.size)
        assertEquals(listOf("Viral Fever", "Acute Gastritis", "URTI"), starters.map { it.name })
        assertTrue(starters.all { it.isStarter })
        assertTrue(starters.all { it.complaints.isNotEmpty() && it.labTests.isNotEmpty() && it.medicines.isNotEmpty() })
        assertTrue(starters.all { tpl -> tpl.medicines.any { it.hindiInstruction.isNotBlank() } })
    }

    @Test
    fun returningPatientLookupMatchesNormalizedPhoneOrNameAndExcludesEditedRecord() {
        val olderVisit = PrescriptionRecord(
            localId = 1L,
            rxId = "RX-2026-001",
            dateIso = "2026-11-20",
            patientName = "Rohan Mehta",
            ageValue = "34",
            ageUnit = AgeUnit.YEARS,
            gender = Gender.MALE,
            phone = "+91 98765-43210",
            address = "MG Road",
            bloodPressure = "122/80",
            weight = "70 kg",
            pulse = "78 bpm",
            spo2 = "98%",
            diagnosis = "Fever",
            medicines = listOf(MedicineItem(name = "Tab. Paracetamol 500mg")),
            createdAtMillis = 100L,
            updatedAtMillis = 100L,
        )
        val latestVisit = olderVisit.copy(
            localId = 2L,
            rxId = "RX-2026-020",
            dateIso = "2026-12-05",
            bloodPressure = "130/84",
            createdAtMillis = 200L,
            updatedAtMillis = 200L,
        )
        val records = listOf(olderVisit, latestVisit)

        val phoneMatch = com.example.data.model.ProtocolTemplateDefaults.findLatestReturningPatient(
            records = records,
            patientNameInput = "",
            phoneInput = "09876543210",
        )
        assertEquals("RX-2026-020", phoneMatch?.rxId)
        assertEquals("130/84", phoneMatch?.bloodPressure)

        val nameMatch = com.example.data.model.ProtocolTemplateDefaults.findLatestReturningPatient(
            records = records,
            patientNameInput = "  rohan   mehta ",
            phoneInput = "",
        )
        assertEquals("RX-2026-020", nameMatch?.rxId)

        val excludedMatch = com.example.data.model.ProtocolTemplateDefaults.findLatestReturningPatient(
            records = records,
            patientNameInput = "Rohan Mehta",
            phoneInput = "9876543210",
            excludeLocalId = 2L,
        )
        assertEquals("RX-2026-001", excludedMatch?.rxId)
    }

    @Test
    fun voiceRxParserExtractsVitalsComplaintsAndMedicinesCorrectly() {
        val voiceInput = "Patient has high fever for 3 days and severe headache, bp 130/85, weight 68 kg, prescribe paracetamol and pantoprazole"
        val parsed = com.example.util.VoiceRxParser.parseSpokenClinicalText(voiceInput)

        assertEquals("130/85", parsed.detectedVitals["bp"])
        assertEquals("68", parsed.detectedVitals["weight"])
        assertTrue(parsed.detectedComplaints.any { it.text.contains("Fever", ignoreCase = true) })
        assertTrue(parsed.detectedMedicines.any { it.name.contains("Paracetamol", ignoreCase = true) })
        assertTrue(parsed.detectedMedicines.any { it.name.contains("Pantoprazole", ignoreCase = true) })
    }

    @Test
    fun dietChartPresetMatchesClinicalProblemsAccurately() {
        val acidityIndex = com.example.ui.components.findBestDietPreset("Acute Acidity & GERD", "burning chest")
        val acidityPreset = com.example.ui.components.expandedDietPresets[acidityIndex]
        assertTrue(acidityPreset.condition.contains("Acidity", ignoreCase = true))

        val diabetesIndex = com.example.ui.components.findBestDietPreset("Type 2 Diabetes", "high sugar")
        val diabetesPreset = com.example.ui.components.expandedDietPresets[diabetesIndex]
        assertTrue(diabetesPreset.condition.contains("Diabetes", ignoreCase = true))

        val stoneIndex = com.example.ui.components.findBestDietPreset("Renal Calculus", "kidney stone pain")
        val stonePreset = com.example.ui.components.expandedDietPresets[stoneIndex]
        assertTrue(stonePreset.condition.contains("Stone", ignoreCase = true))
    }

    @Test
    fun voiceRxParserExtractsHindiSymptomWords() {
        val hindiVoiceInput = "Mariz ko bukhar aur khansi hai 3 din se, pet dard aur ulti bhi hai"
        val parsed = com.example.util.VoiceRxParser.parseSpokenClinicalText(hindiVoiceInput)

        assertTrue(parsed.detectedComplaints.any { it.text.contains("Fever", ignoreCase = true) })
        assertTrue(parsed.detectedComplaints.any { it.text.contains("Cough", ignoreCase = true) })
        assertTrue(parsed.detectedComplaints.any { it.text.contains("Abdominal Pain", ignoreCase = true) })
        assertTrue(parsed.detectedComplaints.any { it.text.contains("Vomiting", ignoreCase = true) })
    }

    @Test
    fun autoModeGeneratesStandardMedicinesFromDetectedSymptoms() {
        val voiceInput = "Patient has acute acidity and stomach pain"
        val parsed = com.example.util.VoiceRxParser.parseSpokenClinicalText(voiceInput)

        val autoRx = com.example.data.model.RxAutoGenerator.generate(
            diagnosisInput = parsed.detectedComplaints.joinToString(" ") { it.text } + " " + parsed.rawText,
            ageValue = "35",
            ageUnit = com.example.data.model.AgeUnit.YEARS,
        )

        assertTrue("Auto mode should suggest medicines for acidity", autoRx.medicines.isNotEmpty())
        assertTrue(autoRx.medicines.any { it.name.contains("Rabeprazole", ignoreCase = true) || it.name.contains("Antacid", ignoreCase = true) })
    }

    @Test
    fun reportAnalyzerComputesClinicalRatiosPatternsAndAgeGenderRanges() {
        val rawReport = """
            Name: Sunita Devi
            Age: 42 Female
            Date: 14/12/2026
            Hb: 8.9 g/dL, RBC: 4.5, MCV: 66 fL, MCH: 21 pg
            WBC: 13200, Neutrophils: 78%, Lymphocytes: 16%
            SGOT: 72 U/L, SGPT: 32 U/L, Albumin: 3.4, Globulin: 3.6
            Creatinine: 1.6 mg/dL
            TSH: 8.4 mIU/L, Free T4: 0.65 ng/dL
            Cholesterol: 235, LDL: 148, HDL: 38
        """.trimIndent()

        val result = com.example.data.ai.ReportAnalyzer.analyzeManualReportText(rawReport)

        assertEquals("Sunita Devi", result.patientName)
        assertEquals("42", result.ageValue)
        assertEquals(com.example.data.model.Gender.FEMALE, result.gender)
        assertEquals("14/12/2026", result.sampleDate)

        // Female dynamic Hb range 12.0–15.5 & Female Creatinine 0.5–1.1
        val hbRow = result.parameters.firstOrNull { it.testName.contains("Hemoglobin") }
        org.junit.Assert.assertNotNull(hbRow)
        assertEquals("12.0–15.5", hbRow?.referenceRange)
        assertEquals(com.example.data.ai.ReportSeverity.LOW, hbRow?.status)

        val creatRow = result.parameters.firstOrNull { it.testName.contains("Creatinine") }
        org.junit.Assert.assertNotNull(creatRow)
        assertEquals("0.5–1.1", creatRow?.referenceRange)

        // Auto-calculated clinical ratios
        assertTrue(result.calculatedRatios.any { it.name.contains("Mentzer") })
        assertTrue(result.calculatedRatios.any { it.name.contains("NLR") })
        assertTrue(result.calculatedRatios.any { it.name.contains("A/G") })
        assertTrue(result.calculatedRatios.any { it.name.contains("AST / ALT") })
        assertTrue(result.calculatedRatios.any { it.name.contains("Non-HDL") })
        assertTrue(result.calculatedRatios.any { it.name.contains("eGFR") })

        // Cross-parameter pattern correlations
        assertTrue(result.clinicalPatterns.any { it.pattern.contains("Microcytic Hypochromic Anemia", ignoreCase = true) })
        assertTrue(result.clinicalPatterns.any { it.pattern.contains("Primary Hypothyroidism", ignoreCase = true) })

        // Dual view Hindi / Hinglish / English summaries & disclaimer
        assertTrue(result.patientSimpleView.hindi.isNotBlank())
        assertTrue(result.patientSimpleView.hinglish.isNotBlank())
        assertTrue(result.patientSimpleView.english.isNotBlank())
        assertTrue(result.disclaimer.contains("doctor", ignoreCase = true))
    }

    @Test
    fun reportAnalyzerExtractsAllMultiSystemProblemsWithUrgencySortAndNsaidScrub() {
        val multiSystemReport = """
            Name: Rajesh Kumar
            Age: 46 Male
            Date: 18/12/2026
            Hb: 9.2 g/dL, WBC: 16500 /cumm, Platelets: 38000 /cumm
            CRP: 48 mg/L, Uric Acid: 8.6 mg/dL, Potassium: 6.2 mEq/L
            SGOT: 96 U/L, SGPT: 112 U/L
            Pus Cells: 22 /HPF
            Vitamin D3: 14 ng/mL, Vitamin B12: 145 pg/mL
        """.trimIndent()

        val result = com.example.data.ai.ReportAnalyzer.analyzeManualReportText(multiSystemReport)

        // All problems must be extracted without stopping at 3-4 items
        assertTrue("Expected at least 7 problem findings, got ${result.problemFindings.size}", result.problemFindings.size >= 7)
        assertTrue("Expected non-truncated keyFindings (>4), got ${result.keyFindings.size}", result.keyFindings.size > 4)
        assertTrue(result.problemFindings.any { it.title.contains("CRP", ignoreCase = true) })
        assertTrue(result.problemFindings.any { it.title.contains("Uric Acid", ignoreCase = true) })
        assertTrue(result.problemFindings.any { it.title.contains("Potassium", ignoreCase = true) || it.title.contains("Hyperkalemia", ignoreCase = true) })
        assertTrue(result.problemFindings.any { it.title.contains("Urinary Tract", ignoreCase = true) || it.title.contains("Pus Cells", ignoreCase = true) })
        assertTrue(result.problemFindings.any { it.title.contains("Vitamin D3", ignoreCase = true) })

        // Critical findings sorted first
        assertEquals(com.example.data.ai.ReportSeverity.CRITICAL, result.problemFindings.first().severity)
        assertTrue(result.redFlags.any { it.contains("Platelets", ignoreCase = true) })
        assertTrue(result.redFlags.any { it.contains("Potassium", ignoreCase = true) })

        // NSAID safety scrub when thrombocytopenia exists
        assertFalse(
            "NSAIDs must be scrubbed when platelets are low",
            result.medicines.any {
                it.name.contains("Aceclofenac", ignoreCase = true) ||
                    it.name.contains("Diclofenac", ignoreCase = true) ||
                    it.name.contains("Ibuprofen", ignoreCase = true)
            },
        )
    }

    @Test
    fun parseAnalysisJsonSynthesizesMissingFindingsForEveryAbnormalParameter() {
        val sparseJson = """
            {
              "patientName": "Meera Nair",
              "ageValue": "36",
              "ageUnit": "Years",
              "gender": "Female",
              "parameters": [
                {"testName": "Hemoglobin (Hb)", "observedValue": "9.0", "unit": "g/dL", "referenceRange": "12.0-15.5", "status": "Low"},
                {"testName": "Serum Uric Acid", "observedValue": "7.8", "unit": "mg/dL", "referenceRange": "2.6-6.0", "status": "High"},
                {"testName": "Vitamin D3", "observedValue": "15", "unit": "ng/mL", "referenceRange": "30-100", "status": "Low"},
                {"testName": "Serum Sodium", "observedValue": "122", "unit": "mEq/L", "referenceRange": "135-145", "status": "Critical"},
                {"testName": "Serum Albumin", "observedValue": "3.1", "unit": "g/dL", "referenceRange": "3.5-5.2", "status": "Low"}
              ],
              "problemFindings": [
                {
                  "title": "Low Hemoglobin / Anemia",
                  "system": "Blood / CBC",
                  "measuredValue": "9.0 g/dL",
                  "severity": "Low",
                  "causes": "Iron deficiency",
                  "clinicalMeaning": "Reduced oxygen transport",
                  "hindiExplanation": "खून की कमी है।",
                  "precautions": "Iron rich diet"
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.data.ai.ReportAnalyzer.parseAnalysisJson(sparseJson)

        // All 5 abnormal parameters must yield findings, ranked Critical first
        assertEquals(5, parsed.problemFindings.size)
        assertEquals(com.example.data.ai.ReportSeverity.CRITICAL, parsed.problemFindings.first().severity)
        assertTrue(parsed.problemFindings.first().title.contains("Sodium", ignoreCase = true))
        assertTrue(parsed.problemFindings.any { it.title.contains("Uric Acid", ignoreCase = true) })
        assertTrue(parsed.problemFindings.any { it.title.contains("Vitamin D3", ignoreCase = true) })
        assertTrue(parsed.problemFindings.any { it.title.contains("Albumin", ignoreCase = true) })
        assertTrue(parsed.keyFindings.size >= 5)
    }
}

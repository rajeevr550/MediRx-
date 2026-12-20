package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.data.model.AgeUnit
import com.example.data.model.ComplaintItem
import com.example.data.model.Gender
import com.example.data.model.MedicineItem
import com.example.util.ensureAppCheckConfigured
import com.example.util.ensureFirebaseInitialized
import com.example.util.getAppCheckDiagnosticHint
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "ReportAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIM_PX = 1400
private const val MAX_PDF_PAGES_PER_FILE = 6
private const val MAX_TOTAL_IMAGES = 10

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AttachmentKind {
    LAB_REPORT,
    DISEASE_PHOTO,
    XRAY_IMAGE,
}

enum class ReportSeverity(val label: String) {
    CRITICAL("Critical"),
    HIGH("High"),
    LOW("Low"),
    MODERATE("Borderline"),
    NORMAL("Normal");

    companion object {
        fun fromRaw(raw: String): ReportSeverity {
            val norm = raw.trim().lowercase()
            return when {
                norm.contains("crit") || norm.contains("emerg") || norm.contains("danger") -> CRITICAL
                norm.contains("high") || norm.contains("elev") || norm.contains("pos") -> HIGH
                norm.contains("low") || norm.contains("defic") || norm.contains("hypo") -> LOW
                norm.contains("norm") -> NORMAL
                else -> MODERATE
            }
        }
    }
}

data class LabParameterRow(
    val testName: String,
    val observedValue: String,
    val unit: String = "",
    val referenceRange: String = "",
    val status: ReportSeverity = ReportSeverity.NORMAL,
)

data class ClinicalRatioItem(
    val name: String,
    val value: String,
    val interpretation: String,
    val status: ReportSeverity = ReportSeverity.NORMAL,
)

data class ClinicalPatternItem(
    val pattern: String,
    val evidence: String = "",
    val significance: String = "",
)

data class PatientSimpleExplanations(
    val hindi: String = "",
    val hinglish: String = "",
    val english: String = "",
)

data class ReportProblemFinding(
    val title: String,
    val system: String,
    val measuredValue: String = "",
    val severity: ReportSeverity = ReportSeverity.MODERATE,
    val causes: String = "",
    val clinicalMeaning: String = "",
    val hindiExplanation: String = "",
    val precautions: String = "",
)

data class ReportAttachment(
    val uri: Uri,
    val displayName: String,
    val kind: AttachmentKind = AttachmentKind.LAB_REPORT,
)

data class ReportAnalysisResult(
    val patientName: String,
    val ageValue: String,
    val ageUnit: AgeUnit,
    val gender: Gender,
    val phone: String,
    val bloodPressure: String,
    val weight: String,
    val pulse: String,
    val spo2: String,
    val complaints: List<ComplaintItem>,
    val clinicalSummary: String,
    val medicines: List<MedicineItem>,
    val recommendedLabTests: List<String> = emptyList(),
    val overallStatus: String = "Attention Needed",
    val detectedPanels: List<String> = emptyList(),
    val problemFindings: List<ReportProblemFinding> = emptyList(),
    val redFlags: List<String> = emptyList(),
    val hindiOverview: String = "",
    val dietAndLifestyleAdvice: String = "",
    val sampleDate: String = "",
    val parameters: List<LabParameterRow> = emptyList(),
    val calculatedRatios: List<ClinicalRatioItem> = emptyList(),
    val clinicalPatterns: List<ClinicalPatternItem> = emptyList(),
    val keyFindings: List<String> = emptyList(),
    val possibleCauses: List<String> = emptyList(),
    val dietTipsList: List<String> = emptyList(),
    val patientSimpleView: PatientSimpleExplanations = PatientSimpleExplanations(),
    val disclaimer: String = DEFAULT_CLINICAL_DISCLAIMER,
)

private const val DEFAULT_CLINICAL_DISCLAIMER =
    "Clinical Disclaimer: This AI lab analysis is for clinical decision support & informational purposes only. It must be reviewed and correlated with symptoms by a qualified doctor."

class ReportAnalyzer {

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "patientName" to Schema.string(description = "Patient full name from report, or empty string if absent"),
            "ageValue" to Schema.string(description = "Numeric age only e.g. '34', or empty string if absent"),
            "ageUnit" to Schema.enumeration(
                values = listOf("Years", "Months"),
                description = "Age unit: Years or Months",
            ),
            "gender" to Schema.enumeration(
                values = listOf("Male", "Female", "Other"),
                description = "Patient gender",
            ),
            "sampleDate" to Schema.string(description = "Sample collection or report date if printed, else empty string"),
            "phone" to Schema.string(description = "Phone number if visible on report, else empty string"),
            "bloodPressure" to Schema.string(description = "Blood pressure if noted e.g. '130/85 mmHg', else empty string"),
            "weight" to Schema.string(description = "Weight if noted e.g. '65 kg', else empty string"),
            "pulse" to Schema.string(description = "Pulse if noted e.g. '82 bpm', else empty string"),
            "spo2" to Schema.string(description = "SpO2 if noted e.g. '98%', else empty string"),
            "overallStatus" to Schema.enumeration(
                values = listOf("Critical", "High / Abnormal", "Mild / Borderline", "All Normal"),
                description = "Overall severity triage across all uploaded reports/photos",
            ),
            "detectedPanels" to Schema.array(
                items = Schema.string(description = "Lab panel or study name e.g. 'CBC', 'LFT', 'KFT', 'Lipid Profile', 'Thyroid', 'HbA1c'"),
                description = "All test panels or clinical study types identified across the uploaded files",
            ),
            "parameters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "testName" to Schema.string(description = "Standard parameter name e.g. 'Hemoglobin (Hb)'"),
                        "observedValue" to Schema.string(description = "Observed numeric or qualitative value"),
                        "unit" to Schema.string(description = "Measurement unit e.g. 'g/dL', 'fL', 'mg/dL'"),
                        "referenceRange" to Schema.string(description = "Age and gender adjusted normal reference range"),
                        "status" to Schema.enumeration(
                            values = listOf("Normal", "Borderline", "Low", "High", "Critical"),
                            description = "Dynamic status against age/gender reference range",
                        ),
                    ),
                ),
                description = "Structured table of ALL visible laboratory parameters extracted from the report",
            ),
            "calculatedRatios" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Ratio name e.g. 'Mentzer Index (MCV/RBC)', 'NLR', 'A/G Ratio', 'AST/ALT Ratio', 'LDL/HDL Ratio', 'Total Chol/HDL Ratio', 'Non-HDL Cholesterol', 'Estimated GFR (eGFR)'"),
                        "value" to Schema.string(description = "Calculated value with unit if applicable"),
                        "interpretation" to Schema.string(description = "Clinical interpretation of the ratio"),
                        "status" to Schema.enumeration(
                            values = listOf("Normal", "Borderline", "Low", "High", "Critical"),
                            description = "Status of the calculated ratio",
                        ),
                    ),
                ),
                description = "Calculated clinical ratios and eGFR derived from raw parameters",
            ),
            "clinicalPatterns" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "pattern" to Schema.string(description = "Combined clinical pattern e.g. 'Suggests Microcytic Hypochromic Anemia' or 'Pattern consistent with Primary Hypothyroidism'"),
                        "evidence" to Schema.string(description = "Combined lab parameters supporting this pattern"),
                        "significance" to Schema.string(description = "Clinical correlation and confirmatory check needed"),
                    ),
                ),
                description = "Cross-parameter clinical patterns identified across correlated markers",
            ),
            "keyFindings" to Schema.array(
                items = Schema.string(description = "Concise bullet summary of key abnormal finding"),
                description = "3-4 bullet points highlighting the most important abnormalities",
            ),
            "possibleCauses" to Schema.array(
                items = Schema.string(description = "Non-diagnostic possible medical cause"),
                description = "Common possible medical reasons behind the abnormal values",
            ),
            "dietTipsList" to Schema.array(
                items = Schema.string(description = "Indian-context practical diet or lifestyle tip"),
                description = "Practical Indian-context dietary & lifestyle guidance bullets",
            ),
            "patientSimpleView" to Schema.obj(
                properties = mapOf(
                    "hindi" to Schema.string(description = "Easy-to-understand explanation in Hindi (Devanagari script)"),
                    "hinglish" to Schema.string(description = "Easy-to-understand explanation in Hinglish"),
                    "english" to Schema.string(description = "Easy-to-understand explanation in simple English"),
                ),
                description = "Multilingual simple explanation for the patient",
            ),
            "problemFindings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Clear problem name e.g. 'Low Hemoglobin (Anemia)' or 'Elevated SGPT (ALT)'"),
                        "system" to Schema.string(description = "Organ system or panel e.g. 'Blood / CBC', 'Liver (LFT)', 'Kidney (KFT)', 'Thyroid', 'Blood Sugar'"),
                        "measuredValue" to Schema.string(description = "Exact measured value with unit & reference range"),
                        "severity" to Schema.enumeration(
                            values = listOf("Critical", "High", "Low", "Borderline", "Normal"),
                            description = "Severity flag for this parameter or condition",
                        ),
                        "causes" to Schema.string(description = "Common possible medical causes (non-diagnostic phrasing)"),
                        "clinicalMeaning" to Schema.string(description = "What this problem means clinically and organ impact"),
                        "hindiExplanation" to Schema.string(description = "Simple Hindi/Hinglish explanation for the patient"),
                        "precautions" to Schema.string(description = "Targeted Indian-context diet or safety precautions"),
                    ),
                ),
                description = "Breakdown of EVERY abnormal, borderline, or clinically important finding across all pages/photos",
            ),
            "redFlags" to Schema.array(
                items = Schema.string(description = "Urgent danger warning e.g. 'Platelets < 50,000/cumm: monitor for bleeding & avoid NSAIDs'"),
                description = "Critical/urgent warning signs requiring immediate doctor attention; empty array if none",
            ),
            "complaints" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Detected clinical problem, symptom, or abnormal test finding"),
                        "duration" to Schema.string(description = "Duration or abnormal lab value e.g. 'Hb 9.2 g/dL'"),
                    ),
                ),
                description = "Concise Rx-ready list of every problem or abnormal finding",
            ),
            "clinicalSummary" to Schema.string(description = "Clear clinical interpretation combining abnormalities, patterns & follow-up plan"),
            "hindiOverview" to Schema.string(description = "Simple 2-4 sentence Hindi/Hinglish summary explaining ALL detected problems together"),
            "dietAndLifestyleAdvice" to Schema.string(description = "Combined practical Indian dietary & lifestyle guidance"),
            "medicines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Prescription drug name with form prefix"),
                        "doseFrequency" to Schema.string(description = "Dose frequency e.g. '1-0-1 (BD)'"),
                        "timingInstructions" to Schema.string(description = "Timing e.g. 'After Food'"),
                        "duration" to Schema.string(description = "Duration e.g. '5 Days'"),
                    ),
                ),
                description = "Evidence-based prescription medicines matching detected problems and age",
            ),
            "recommendedLabTests" to Schema.array(
                items = Schema.string(description = "Recommended confirmatory or follow-up pathology/imaging test name"),
                description = "Recommended follow-up / confirmatory lab tests",
            ),
        ),
        optionalProperties = listOf(
            "sampleDate",
            "phone",
            "bloodPressure",
            "weight",
            "pulse",
            "spo2",
            "overallStatus",
            "detectedPanels",
            "parameters",
            "calculatedRatios",
            "clinicalPatterns",
            "keyFindings",
            "possibleCauses",
            "dietTipsList",
            "patientSimpleView",
            "problemFindings",
            "redFlags",
            "hindiOverview",
            "dietAndLifestyleAdvice",
            "recommendedLabTests",
        ),
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert clinical pathologist & physician assistant performing a structured, age-and-gender-aware AI Lab Report Analysis across uploaded reports or clinical photographs.
            Follow this strict clinical protocol:
            1. Extract exact demographics (patientName, ageValue, ageUnit, gender, sampleDate, phone) & vitals. Never invent a fake patient name; use "" if absent.
            2. Dynamically adjust reference ranges based on Age & Gender (e.g., Hemoglobin Male 13.0–17.0 vs Female 12.0–15.5 vs Child 11.0–14.5; Creatinine Male 0.7–1.3 vs Female 0.5–1.1 vs Child 0.3–0.7; HDL Male >=40 vs Female >=50).
            3. Populate "parameters" for EVERY visible test row (Test Name | Observed Value | Unit | Reference Range | Status: Normal / Borderline / Low / High / Critical).
            4. Populate "calculatedRatios" whenever component values exist: Mentzer Index (MCV/RBC), NLR (Neutrophils/Lymphocytes), A/G Ratio (Albumin/Globulin), AST/ALT (De Ritis) Ratio, LDL/HDL Ratio, Total Cholesterol/HDL Ratio, Non-HDL Cholesterol, and eGFR (CKD-EPI when age/gender/creatinine exist).
            5. Identify cross-parameter "clinicalPatterns" (e.g., Low Hb + Low MCV + Low MCH -> "Suggests Microcytic Hypochromic Anemia", Elevated TSH + Low Free T4 -> "Pattern consistent with Primary Hypothyroidism").
            6. Populate structured sections: "keyFindings" (3-4 bullets), "possibleCauses" (non-diagnostic phrasing), "recommendedLabTests" (follow-up confirmatory tests), and "dietTipsList" (practical Indian-context diet/lifestyle guidance).
            7. Populate "patientSimpleView" in Hindi (Devanagari script), Hinglish, and simple English.
            8. Populate "redFlags" for critical values, "problemFindings", "complaints", "clinicalSummary", and age-safe Rx "medicines" (avoiding NSAIDs when platelets/renal stress exists).
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(
        firebaseApp: FirebaseApp,
        modelName: String,
        thinkingLevel: ThinkingLevel,
    ): GenerativeModel = Firebase.ai(app = firebaseApp).generativeModel(
        modelName = modelName,
        generationConfig = buildConfig(thinkingLevel),
        systemInstruction = systemPrompt,
    )

    suspend fun analyzeReportUri(context: Context, uri: Uri): ReportAnalysisResult =
        analyzeAttachments(
            context = context,
            attachments = listOf(ReportAttachment(uri = uri, displayName = "Report")),
        )

    suspend fun analyzeAttachments(
        context: Context,
        attachments: List<ReportAttachment>,
    ): ReportAnalysisResult {
        if (attachments.isEmpty()) {
            throw IllegalArgumentException("Please attach at least one report or disease photo.")
        }

        val labeledBitmaps = withContext(Dispatchers.IO) {
            val collected = mutableListOf<Pair<ReportAttachment, Bitmap>>()
            for (attachment in attachments) {
                if (collected.size >= MAX_TOTAL_IMAGES) break
                val extracted = extractReportBitmaps(context, attachment.uri)
                for (bmp in extracted) {
                    if (collected.size < MAX_TOTAL_IMAGES) {
                        collected.add(attachment to bmp)
                    } else {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                }
            }
            collected
        }

        if (labeledBitmaps.isEmpty()) {
            throw IllegalArgumentException("Could not read the selected file(s). Please choose clear photos or PDFs.")
        }

        val prompt = content {
            labeledBitmaps.forEachIndexed { idx, (att, bmp) ->
                val tag = when (att.kind) {
                    AttachmentKind.DISEASE_PHOTO -> "Attachment ${idx + 1} [Visible Condition/Disease Photo: ${att.displayName}]:"
                    AttachmentKind.XRAY_IMAGE -> "Attachment ${idx + 1} [X-Ray Radiograph: ${att.displayName}]:"
                    AttachmentKind.LAB_REPORT -> "Attachment ${idx + 1} [Medical Report: ${att.displayName}]:"
                }
                text(tag)
                image(bmp)
            }
            text(
                "Perform a complete, parameter-by-parameter clinical analysis across all ${attachments.size} attached report(s)/photo(s). " +
                    "Identify EVERY problem/abnormal parameter with measured value, severity, causes, clinical meaning, Hindi explanation, " +
                    "red flags, diet precautions, patient details, summary, and complete matching Rx medicines & confirmatory tests."
            )
        }

        val firebaseApp = ensureFirebaseInitialized(context)
        ensureAppCheckConfigured(context)
        val primaryModel = createModel(firebaseApp, "gemini-4-hydrogen", ThinkingLevel.LOW)
        val fallbackModel = createModel(firebaseApp, "gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)

        val jsonText = try {
            runWithFallback(primaryModel, fallbackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val rawMsg = e.localizedMessage ?: e.message.orEmpty()
            if (rawMsg.contains("App Check", ignoreCase = true)) {
                val hint = getAppCheckDiagnosticHint(context)
                throw IllegalStateException("$rawMsg ($hint)", e)
            }
            throw e
        } finally {
            labeledBitmaps.forEach { (_, bmp) -> if (!bmp.isRecycled) bmp.recycle() }
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty response for the uploaded files.")
        }

        return parseAnalysisJson(jsonText)
    }

    private suspend fun <T> runWithFallback(
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun extractReportBitmaps(context: Context, uri: Uri): List<Bitmap> {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

        if (isPdf) {
            return renderPdfPages(context, uri)
        }

        val decoded = decodeSampledBitmap(context, uri)
        return if (decoded != null) listOf(decoded) else emptyList()
    }

    private fun renderPdfPages(context: Context, uri: Uri): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = minOf(renderer.pageCount, MAX_PDF_PAGES_PER_FILE)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = minOf(
                            MAX_IMAGE_DIM_PX.toFloat() / maxOf(page.width, 1),
                            2.0f,
                        ).coerceAtLeast(1.0f)
                        val width = (page.width * scale).toInt().coerceIn(400, MAX_IMAGE_DIM_PX)
                        val height = (page.height * scale).toInt().coerceIn(400, MAX_IMAGE_DIM_PX)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bitmap)
                    }
                }
            }
        }
        return result
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > MAX_IMAGE_DIM_PX ||
            (bounds.outHeight / sampleSize) > MAX_IMAGE_DIM_PX
        ) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }

    companion object {
        fun parseAnalysisJson(jsonString: String): ReportAnalysisResult {
            val cleaned = jsonString
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            @Suppress("UNCHECKED_CAST")
            val root = SimpleJsonParser(cleaned).parseValue() as? Map<String, Any?>
                ?: throw IllegalStateException("AI response was not a JSON object.")

            fun Map<String, Any?>.str(key: String): String = when (val v = this[key]) {
                is String -> v.trim()
                is Number, is Boolean -> v.toString().trim()
                else -> ""
            }

            val ageUnitStr = root.str("ageUnit").ifEmpty { "Years" }
            val genderStr = root.str("gender").ifEmpty { "Male" }

            @Suppress("UNCHECKED_CAST")
            val complaintsList = (root["complaints"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val complaints = complaintsList.mapNotNull { item ->
                val text = item.str("text")
                if (text.isNotEmpty()) {
                    ComplaintItem(text = text, duration = item.str("duration"))
                } else {
                    null
                }
            }

            @Suppress("UNCHECKED_CAST")
            val findingsList = (root["problemFindings"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val problemFindings = findingsList.mapNotNull { item ->
                val title = item.str("title")
                if (title.isNotEmpty()) {
                    ReportProblemFinding(
                        title = title,
                        system = item.str("system").ifEmpty { "General Lab" },
                        measuredValue = item.str("measuredValue"),
                        severity = ReportSeverity.fromRaw(item.str("severity").ifEmpty { "Borderline" }),
                        causes = item.str("causes"),
                        clinicalMeaning = item.str("clinicalMeaning"),
                        hindiExplanation = item.str("hindiExplanation"),
                        precautions = item.str("precautions"),
                    )
                } else {
                    null
                }
            }

            @Suppress("UNCHECKED_CAST")
            val medsList = (root["medicines"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val medicines = medsList.mapNotNull { item ->
                val name = item.str("name")
                if (name.isNotEmpty()) {
                    MedicineItem(
                        name = name,
                        doseFrequency = item.str("doseFrequency").ifEmpty { "1-0-1 (BD)" },
                        timingInstructions = item.str("timingInstructions").ifEmpty { "After Food" },
                        duration = item.str("duration").ifEmpty { "5 Days" },
                    )
                } else {
                    null
                }
            }

            val rawLabs = (root["recommendedLabTests"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            val detectedPanels = (root["detectedPanels"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            val redFlags = (root["redFlags"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            @Suppress("UNCHECKED_CAST")
            val parametersList = (root["parameters"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val parameters = parametersList.mapNotNull { item ->
                val testName = item.str("testName")
                if (testName.isNotEmpty()) {
                    LabParameterRow(
                        testName = testName,
                        observedValue = item.str("observedValue"),
                        unit = item.str("unit"),
                        referenceRange = item.str("referenceRange"),
                        status = ReportSeverity.fromRaw(item.str("status").ifEmpty { "Normal" }),
                    )
                } else null
            }

            @Suppress("UNCHECKED_CAST")
            val ratiosList = (root["calculatedRatios"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val parsedRatios = ratiosList.mapNotNull { item ->
                val name = item.str("name")
                if (name.isNotEmpty()) {
                    ClinicalRatioItem(
                        name = name,
                        value = item.str("value"),
                        interpretation = item.str("interpretation"),
                        status = ReportSeverity.fromRaw(item.str("status").ifEmpty { "Normal" }),
                    )
                } else null
            }

            @Suppress("UNCHECKED_CAST")
            val patternsList = (root["clinicalPatterns"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
                .orEmpty()
            val parsedPatterns = patternsList.mapNotNull { item ->
                val pat = item.str("pattern")
                if (pat.isNotEmpty()) {
                    ClinicalPatternItem(
                        pattern = pat,
                        evidence = item.str("evidence"),
                        significance = item.str("significance"),
                    )
                } else null
            }

            val parsedKeyFindings = (root["keyFindings"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            val parsedPossibleCauses = (root["possibleCauses"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            val parsedDietTips = (root["dietTipsList"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            @Suppress("UNCHECKED_CAST")
            val pViewMap = root["patientSimpleView"] as? Map<String, Any?>
            val parsedAgeUnit = AgeUnit.fromName(ageUnitStr)
            val parsedGender = Gender.fromName(genderStr)
            val ageValStr = root.str("ageValue")

            val resolvedRatios = parsedRatios.ifEmpty {
                computeClinicalRatios(parameters, ageValStr, parsedAgeUnit, parsedGender)
            }
            val resolvedPatterns = parsedPatterns.ifEmpty {
                detectClinicalPatterns(parameters, resolvedRatios)
            }

            val resolvedComplaints = if (complaints.isNotEmpty()) {
                complaints
            } else {
                problemFindings
                    .filter { it.severity != ReportSeverity.NORMAL }
                    .map { finding ->
                        ComplaintItem(
                            text = finding.title,
                            duration = finding.measuredValue.ifBlank { "From Report" },
                        )
                    }
            }

            val defaultStatus = when {
                redFlags.isNotEmpty() ||
                    problemFindings.any { it.severity == ReportSeverity.CRITICAL } ||
                    parameters.any { it.status == ReportSeverity.CRITICAL } -> "Critical"
                problemFindings.any { it.severity == ReportSeverity.HIGH || it.severity == ReportSeverity.LOW } ||
                    parameters.any { it.status == ReportSeverity.HIGH || it.status == ReportSeverity.LOW } -> "High / Abnormal"
                problemFindings.any { it.severity == ReportSeverity.MODERATE } ||
                    parameters.any { it.status == ReportSeverity.MODERATE } -> "Mild / Borderline"
                else -> "All Normal"
            }

            val rawHindiOverview = root.str("hindiOverview")
            val rawDietAdvice = root.str("dietAndLifestyleAdvice")
            val resolvedDietTips = parsedDietTips.ifEmpty {
                rawDietAdvice.split('|', '\n').map { it.trim() }.filter { it.isNotEmpty() }
                    .ifEmpty {
                        listOf(
                            "Prefer balanced home-cooked Indian meals (dal, sabzi, whole grains, palak/chana) & stay well hydrated.",
                            "Limit deep-fried items, excess sugar, maida, and packaged foods.",
                        )
                    }
            }
            val resolvedKeyFindings = parsedKeyFindings.ifEmpty {
                problemFindings.filter { it.severity != ReportSeverity.NORMAL }.take(4).map { f ->
                    "${f.title}${if (f.measuredValue.isNotBlank()) " (${f.measuredValue})" else ""} — ${f.severity.label}"
                }.ifEmpty {
                    parameters.filter { it.status != ReportSeverity.NORMAL }.take(4).map { p ->
                        "${p.testName}: ${p.observedValue} ${p.unit} [${p.status.label}]"
                    }
                }
            }
            val resolvedCauses = parsedPossibleCauses.ifEmpty {
                problemFindings.mapNotNull { it.causes.takeIf { c -> c.isNotBlank() } }.take(4)
            }
            val summaryEng = root.str("clinicalSummary")
            val pHindi = pViewMap?.str("hindi").orEmpty().ifBlank {
                if (resolvedKeyFindings.isEmpty()) {
                    "आपकी जांच रिपोर्ट के मुख्य मानक सामान्य सीमा में हैं। संतुलित घर का खाना व नियमित दिनचर्या बनाए रखें।"
                } else {
                    "आपकी रिपोर्ट में ${resolvedKeyFindings.take(2).joinToString("; ")} पाया गया है। कृपया नीचे दी गई सलाह का पालन करें और डॉक्टर से परामर्श लें।"
                }
            }
            val pHinglish = pViewMap?.str("hinglish").orEmpty().ifBlank {
                rawHindiOverview.ifBlank {
                    "Aapki report ka analysis complete ho gaya hai. Kripya doctor se milkar confirm karein."
                }
            }
            val pEnglish = pViewMap?.str("english").orEmpty().ifBlank {
                summaryEng.ifBlank { "Lab parameters reviewed. Please discuss follow-up tests and lifestyle steps with your physician." }
            }

            return ReportAnalysisResult(
                patientName = root.str("patientName"),
                ageValue = ageValStr,
                ageUnit = parsedAgeUnit,
                gender = parsedGender,
                phone = root.str("phone"),
                bloodPressure = root.str("bloodPressure"),
                weight = root.str("weight"),
                pulse = root.str("pulse"),
                spo2 = root.str("spo2"),
                complaints = resolvedComplaints,
                clinicalSummary = summaryEng,
                medicines = medicines,
                recommendedLabTests = rawLabs,
                overallStatus = root.str("overallStatus").ifEmpty { defaultStatus },
                detectedPanels = detectedPanels,
                problemFindings = problemFindings,
                redFlags = redFlags,
                hindiOverview = rawHindiOverview.ifBlank { pHinglish },
                dietAndLifestyleAdvice = rawDietAdvice.ifBlank { resolvedDietTips.joinToString(" | ") },
                sampleDate = root.str("sampleDate"),
                parameters = parameters,
                calculatedRatios = resolvedRatios,
                clinicalPatterns = resolvedPatterns,
                keyFindings = resolvedKeyFindings,
                possibleCauses = resolvedCauses,
                dietTipsList = resolvedDietTips,
                patientSimpleView = PatientSimpleExplanations(
                    hindi = pHindi,
                    hinglish = pHinglish,
                    english = pEnglish,
                ),
                disclaimer = DEFAULT_CLINICAL_DISCLAIMER,
            )
        }

        fun computeClinicalRatios(
            parameters: List<LabParameterRow>,
            ageValue: String,
            ageUnit: AgeUnit,
            gender: Gender,
        ): List<ClinicalRatioItem> {
            fun findVal(vararg tokens: String): Double? {
                for (tok in tokens) {
                    val rx = Regex("""\b${Regex.escape(tok)}s?\b""", RegexOption.IGNORE_CASE)
                    val match = parameters.firstOrNull { row ->
                        if (tok.equals("hdl", ignoreCase = true) && row.testName.contains("non-hdl", ignoreCase = true)) {
                            false
                        } else {
                            rx.containsMatchIn(row.testName)
                        }
                    }
                    if (match != null) {
                        val parsed = Regex("""-?\d+(?:\.\d+)?""").find(match.observedValue.replace(",", ""))?.value?.toDoubleOrNull()
                        if (parsed != null) return parsed
                    }
                }
                return null
            }

            val ratios = mutableListOf<ClinicalRatioItem>()
            val mcv = findVal("mcv")
            val rbc = findVal("rbc")
            val hb = findVal("hemoglobin", "haemoglobin", "hb")
            if (mcv != null && rbc != null && rbc > 0.0) {
                val mi = mcv / rbc
                ratios += ClinicalRatioItem(
                    name = "Mentzer Index (MCV/RBC)",
                    value = String.format(java.util.Locale.US, "%.1f", mi),
                    interpretation = if (mi < 13.0) "< 13: Suggests possible Beta-Thalassemia trait (if microcytic)"
                    else "> 13: Suggests Iron Deficiency Anemia (correlate Ferritin)",
                    status = if (hb != null && hb < 12.0) ReportSeverity.MODERATE else ReportSeverity.NORMAL,
                )
            }

            val neut = findVal("neutrophil")
            val lymph = findVal("lymphocyte")
            if (neut != null && lymph != null && lymph > 0.0) {
                val nlr = neut / lymph
                ratios += ClinicalRatioItem(
                    name = "NLR (Neutrophil/Lymphocyte)",
                    value = String.format(java.util.Locale.US, "%.2f", nlr),
                    interpretation = if (nlr > 3.5) "Elevated (> 3.5): Acute inflammatory / bacterial stress" else "Normal range (0.8–3.5)",
                    status = when {
                        nlr > 6.0 -> ReportSeverity.HIGH
                        nlr > 3.5 -> ReportSeverity.MODERATE
                        else -> ReportSeverity.NORMAL
                    },
                )
            }

            val alb = findVal("albumin").takeIf { parameters.none { p -> p.testName.contains("urine", true) && p.testName.contains("albumin", true) } }
                ?: parameters.firstOrNull { it.testName.contains("albumin", true) && !it.testName.contains("urine", true) }
                    ?.observedValue?.replace(",", "")?.let { Regex("""\d+(?:\.\d+)?""").find(it)?.value?.toDoubleOrNull() }
            val glob = findVal("globulin")
            if (alb != null && glob != null && glob > 0.0) {
                val ag = alb / glob
                ratios += ClinicalRatioItem(
                    name = "A/G Ratio (Albumin/Globulin)",
                    value = String.format(java.util.Locale.US, "%.2f", ag),
                    interpretation = when {
                        ag < 1.0 -> "< 1.0: Low A/G (chronic inflammation / liver stress)"
                        ag > 2.2 -> "> 2.2: Elevated A/G ratio"
                        else -> "Normal (1.1–2.2)"
                    },
                    status = if (ag < 1.0 || ag > 2.2) ReportSeverity.MODERATE else ReportSeverity.NORMAL,
                )
            }

            val ast = findVal("sgot", "ast")
            val alt = findVal("sgpt", "alt")
            if (ast != null && alt != null && alt > 0.0) {
                val dr = ast / alt
                ratios += ClinicalRatioItem(
                    name = "AST / ALT (De Ritis) Ratio",
                    value = String.format(java.util.Locale.US, "%.2f", dr),
                    interpretation = when {
                        dr > 2.0 -> "> 2.0: Consider alcoholic liver / muscle etiology"
                        dr < 1.0 -> "< 1.0: Typical NAFLD / viral hepatitis pattern"
                        else -> "Balanced (0.8–1.5)"
                    },
                    status = if (dr > 2.0) ReportSeverity.HIGH else ReportSeverity.NORMAL,
                )
            }

            val tc = findVal("total cholesterol", "cholesterol")
            val ldl = findVal("ldl")
            val hdl = findVal("hdl")
            if (ldl != null && hdl != null && hdl > 0.0) {
                val r = ldl / hdl
                ratios += ClinicalRatioItem(
                    name = "LDL / HDL Ratio",
                    value = String.format(java.util.Locale.US, "%.2f", r),
                    interpretation = if (r > 3.5) "> 3.5: Elevated cardiovascular risk" else "Optimal (< 3.0)",
                    status = when {
                        r > 3.5 -> ReportSeverity.HIGH
                        r > 3.0 -> ReportSeverity.MODERATE
                        else -> ReportSeverity.NORMAL
                    },
                )
            }
            if (tc != null && hdl != null && hdl > 0.0) {
                val tcHdl = tc / hdl
                val nonHdl = tc - hdl
                ratios += ClinicalRatioItem(
                    name = "Total Chol / HDL Ratio",
                    value = String.format(java.util.Locale.US, "%.2f", tcHdl),
                    interpretation = if (tcHdl > 5.0) "> 5.0: Elevated atherogenic risk" else "Desirable (< 4.5)",
                    status = when {
                        tcHdl > 5.0 -> ReportSeverity.HIGH
                        tcHdl > 4.5 -> ReportSeverity.MODERATE
                        else -> ReportSeverity.NORMAL
                    },
                )
                ratios += ClinicalRatioItem(
                    name = "Non-HDL Cholesterol",
                    value = "${kotlin.math.round(nonHdl).toInt()} mg/dL",
                    interpretation = when {
                        nonHdl >= 160.0 -> ">= 160: Elevated atherogenic cholesterol"
                        nonHdl >= 130.0 -> "130–159: Borderline elevated"
                        else -> "Optimal (< 130 mg/dL)"
                    },
                    status = when {
                        nonHdl >= 160.0 -> ReportSeverity.HIGH
                        nonHdl >= 130.0 -> ReportSeverity.MODERATE
                        else -> ReportSeverity.NORMAL
                    },
                )
            }

            val creat = findVal("creatinine")
            val ageNum = ageValue.trim().toDoubleOrNull()?.let { if (ageUnit == AgeUnit.MONTHS) it / 12.0 else it }
            if (creat != null && creat > 0.0 && ageNum != null && ageNum in 18.0..110.0) {
                val isFemale = gender == Gender.FEMALE
                val kappa = if (isFemale) 0.7 else 0.9
                val alpha = if (isFemale) -0.241 else -0.302
                val ratio = creat / kappa
                val egfr = kotlin.math.round(
                    142.0 *
                        Math.pow(minOf(ratio, 1.0), alpha) *
                        Math.pow(maxOf(ratio, 1.0), -1.200) *
                        Math.pow(0.9938, ageNum) *
                        (if (isFemale) 1.012 else 1.0)
                ).toInt()
                ratios += ClinicalRatioItem(
                    name = "Estimated GFR (eGFR / CKD-EPI)",
                    value = "$egfr mL/min/1.73m²",
                    interpretation = when {
                        egfr >= 90 -> "G1 Normal filtration (>= 90)"
                        egfr >= 60 -> "G2 Mildly reduced (60–89)"
                        egfr >= 30 -> "G3 Reduced renal filtration — nephrology review"
                        else -> "< 30 Severe CKD alert"
                    },
                    status = when {
                        egfr < 30 -> ReportSeverity.CRITICAL
                        egfr < 60 -> ReportSeverity.HIGH
                        egfr < 90 -> ReportSeverity.MODERATE
                        else -> ReportSeverity.NORMAL
                    },
                )
            }
            return ratios
        }

        fun detectClinicalPatterns(
            parameters: List<LabParameterRow>,
            ratios: List<ClinicalRatioItem>,
        ): List<ClinicalPatternItem> {
            fun num(vararg tokens: String): Double? {
                for (tok in tokens) {
                    val rx = Regex("""\b${Regex.escape(tok)}s?\b""", RegexOption.IGNORE_CASE)
                    val m = parameters.firstOrNull { rx.containsMatchIn(it.testName) }
                    if (m != null) {
                        val parsed = Regex("""-?\d+(?:\.\d+)?""").find(m.observedValue.replace(",", ""))?.value?.toDoubleOrNull()
                        if (parsed != null) return parsed
                    }
                }
                return null
            }

            val patterns = mutableListOf<ClinicalPatternItem>()
            val hb = num("hemoglobin", "haemoglobin", "hb")
            val mcv = num("mcv")
            val mch = num("mch")
            val tsh = num("tsh")
            val ft4 = num("free t4", "ft4")
            val fbs = num("fasting", "fbs")
            val ppbs = num("ppbs", "post prandial")
            val hba1c = num("hba1c")
            val wbc = num("wbc", "tlc", "leukocyte")
            val crp = num("crp")
            val ast = num("sgot", "ast")
            val alt = num("sgpt", "alt")
            val bili = num("bilirubin")
            val creat = num("creatinine")
            val nlrRatio = ratios.firstOrNull { it.name.contains("NLR") }
            val egfrRatio = ratios.firstOrNull { it.name.contains("GFR") }

            if (hb != null && hb < 12.0 && mcv != null && mcv < 80.0) {
                patterns += ClinicalPatternItem(
                    pattern = "Suggests Microcytic Hypochromic Anemia",
                    evidence = "Low Hb ($hb) + Low MCV ($mcv fL)" + if (mch != null && mch < 27.0) " + Low MCH ($mch pg)" else "",
                    significance = "Correlate Serum Ferritin, Iron Profile & Mentzer Index to differentiate iron deficiency from thalassemia trait.",
                )
            } else if (hb != null && hb < 12.0 && mcv != null && mcv > 100.0) {
                patterns += ClinicalPatternItem(
                    pattern = "Suggests Macrocytic Anemia",
                    evidence = "Low Hb ($hb) + High MCV ($mcv fL)",
                    significance = "Commonly linked with Vitamin B12 or Folate deficiency; advise Serum B12 & Folate.",
                )
            }
            if (tsh != null && tsh > 4.6) {
                patterns += ClinicalPatternItem(
                    pattern = if (ft4 != null && ft4 < 0.85) "Pattern consistent with Primary Hypothyroidism"
                    else "Elevated TSH — Evaluate Free T4 for Hypothyroidism",
                    evidence = "TSH $tsh mIU/L" + if (ft4 != null) " + Free T4 $ft4 ng/dL" else "",
                    significance = "Indicates underactive thyroid hormone axis; correlate clinically & repeat in 6–8 weeks.",
                )
            }
            if ((hba1c != null && hba1c >= 6.5) || (fbs != null && fbs >= 126.0 && ppbs != null && ppbs >= 200.0)) {
                patterns += ClinicalPatternItem(
                    pattern = "Sustained Hyperglycemia — Diabetes Mellitus Pattern",
                    evidence = listOfNotNull(
                        hba1c?.let { "HbA1c $it%" },
                        fbs?.let { "FBS $it mg/dL" },
                        ppbs?.let { "PPBS $it mg/dL" },
                    ).joinToString(" + "),
                    significance = "Indicates elevated glycemic burden; screen lipids and Urine ACR.",
                )
            }
            if (wbc != null && wbc > 11000.0 && ((nlrRatio?.value?.toDoubleOrNull() ?: 0.0) > 3.5 || (crp ?: 0.0) > 6.0)) {
                patterns += ClinicalPatternItem(
                    pattern = "Acute Bacterial / Inflammatory Response Pattern",
                    evidence = "WBC ${wbc.toInt()} + ${nlrRatio?.value?.let { "NLR $it" } ?: "CRP ${crp ?: ""}"}",
                    significance = "Supports active infectious/inflammatory focus; correlate with fever and cultures.",
                )
            }
            if (((ast ?: 0.0) > 45.0 || (alt ?: 0.0) > 45.0) && (bili ?: 0.0) > 1.3) {
                patterns += ClinicalPatternItem(
                    pattern = "Hepatocellular / Cholestatic Liver Stress Pattern",
                    evidence = "SGOT ${ast ?: "-"} / SGPT ${alt ?: "-"} + Bilirubin $bili",
                    significance = "Screen viral hepatitis (HBsAg/HAV/HEV), drug exposure & USG Abdomen.",
                )
            }
            if ((creat != null && creat > 1.3) || (egfrRatio != null && (Regex("""\d+""").find(egfrRatio.value)?.value?.toIntOrNull() ?: 999) < 60)) {
                patterns += ClinicalPatternItem(
                    pattern = "Reduced Renal Filtration Pattern",
                    evidence = listOfNotNull(creat?.let { "Creatinine $it mg/dL" }, egfrRatio?.let { "eGFR ${it.value}" }).joinToString(" · "),
                    significance = "Avoid nephrotoxic NSAIDs; advise Urine R/M, Electrolytes & Renal USG.",
                )
            }
            return patterns
        }

        fun analyzeManualReportText(
            rawText: String,
            fallbackGender: Gender = Gender.MALE,
        ): ReportAnalysisResult {
            val text = rawText.replace("\r", "\n")
            val name = Regex("""(?:patient(?:'s)?\s*name|name)\s*[:\-]\s*([A-Za-z.\s]{3,48})""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.split(Regex("""\b(?:age|sex|gender|date|sample)\b""", RegexOption.IGNORE_CASE))?.firstOrNull()?.trim().orEmpty()
            val sampleDate = Regex("""(?:sample\s*date|collected\s*on|report\s*date|date)\s*[:\-]\s*(\d{1,2}[/\-][A-Za-z0-9]{2,3}[/\-]\d{2,4}|\d{4}-\d{2}-\d{2}|\d{1,2}\s+[A-Za-z]{3,9}\s+\d{4})""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val ageSex = Regex(
                """age\s*[:\-]?\s*(\d{1,3})(?:\s*(yrs?|years?|mos?|months?))?(?:[\s/,]+(female|male|other|\bf\b|\bm\b))?""",
                RegexOption.IGNORE_CASE,
            ).find(text)
            val ageValue = ageSex?.groupValues?.getOrNull(1).orEmpty()
            val ageUnit = if (ageSex?.groupValues?.getOrNull(2)?.lowercase()?.contains("mo") == true) AgeUnit.MONTHS else AgeUnit.YEARS
            val gRaw = ageSex?.groupValues?.getOrNull(3)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                ?: Regex("""(?:sex|gender)\s*[:\-]?\s*(female|male|other|\bf\b|\bm\b)""", RegexOption.IGNORE_CASE)
                    .find(text)?.groupValues?.getOrNull(1)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                ?: ""
            val gender = when (gRaw) {
                "f", "female" -> Gender.FEMALE
                "m", "male" -> Gender.MALE
                "other" -> Gender.OTHER
                else -> fallbackGender
            }
            val isPed = ageValue.toIntOrNull()?.let { ageUnit == AgeUnit.MONTHS || it < 12 } == true
            val isFem = gender == Gender.FEMALE

            fun numMatch(rx: String): Double? =
                Regex(rx, RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()

            val params = mutableListOf<LabParameterRow>()
            val findings = mutableListOf<ReportProblemFinding>()
            val redFlags = mutableListOf<String>()
            val labs = linkedSetOf<String>()
            val dietTips = mutableListOf<String>()
            val meds = mutableListOf<MedicineItem>()

            fun checkParam(
                nameLabel: String,
                value: Double?,
                unit: String,
                min: Double,
                max: Double,
                critLow: Double? = null,
                critHigh: Double? = null,
                refText: String = "$min–$max",
                formatInt: Boolean = false,
            ): ReportSeverity {
                if (value == null) return ReportSeverity.NORMAL
                val sev = when {
                    critLow != null && value <= critLow -> ReportSeverity.CRITICAL
                    critHigh != null && value >= critHigh -> ReportSeverity.CRITICAL
                    value < min -> if ((min - value) <= maxOf(0.4, min * 0.06)) ReportSeverity.MODERATE else ReportSeverity.LOW
                    value > max -> if ((value - max) <= maxOf(0.5, max * 0.12)) ReportSeverity.MODERATE else ReportSeverity.HIGH
                    else -> ReportSeverity.NORMAL
                }
                val obsStr = if (formatInt) value.toInt().toString() else String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
                params += LabParameterRow(
                    testName = nameLabel,
                    observedValue = obsStr,
                    unit = unit,
                    referenceRange = refText,
                    status = sev,
                )
                return sev
            }

            val hb = numMatch("""(?:haemoglobin|hemoglobin|\bhb\b)\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            val hbMin = if (isPed) 11.0 else if (isFem) 12.0 else 13.0
            val hbMax = if (isPed) 14.5 else if (isFem) 15.5 else 17.0
            val hbSev = checkParam("Hemoglobin (Hb)", hb, "g/dL", hbMin, hbMax, critLow = 7.0, critHigh = 19.0)
            if (hb != null && hbSev != ReportSeverity.NORMAL) {
                if (hbSev == ReportSeverity.CRITICAL) redFlags += "Critical Hb ($hb g/dL): Urgent medical review needed."
                findings += ReportProblemFinding(
                    title = if (hb < hbMin) "Low Hemoglobin (Anemia)" else "Elevated Hemoglobin",
                    system = "Blood / CBC",
                    measuredValue = "$hb g/dL (Ref: $hbMin–$hbMax)",
                    severity = hbSev,
                    causes = "Iron deficiency, Vitamin B12/Folate deficiency, or chronic blood loss.",
                    clinicalMeaning = "Reduced oxygen delivery causing fatigue and dizziness.",
                    hindiExplanation = "हीमोग्लोबिन ($hb g/dL) सामान्य सीमा से बाहर है।",
                    precautions = "Include palak, roasted chana, beetroot, dates & Vitamin C foods; avoid tea right after meals.",
                )
                dietTips += "Include palak, chana, beetroot, dates & citrus foods for iron absorption."
                if (hb < hbMin) {
                    labs += listOf("Iron Profile / Serum Ferritin", "Peripheral Smear")
                    meds += MedicineItem(name = if (isPed) "Syp. Iron + Folic Acid" else "Tab. Ferrous Ascorbate + Folic Acid", doseFrequency = "1-0-0 (OD)", timingInstructions = "After Food", duration = "1 Month")
                }
            }

            val rbc = numMatch("""\brbc(?:\s+count)?\s*[:=\-]?\s*(\d(?:\.\d+)?)""")
            checkParam("RBC Count", rbc, "M/µL", if (isFem) 3.9 else 4.5, if (isFem) 5.2 else 5.9)
            val mcv = numMatch("""\bmcv\b\s*[:=\-]?\s*(\d{2,3}(?:\.\d+)?)""")
            checkParam("MCV", mcv, "fL", 80.0, 100.0)
            val mch = numMatch("""\bmch\b\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            checkParam("MCH", mch, "pg", 27.0, 33.0)

            val wbc = numMatch("""(?:tlc|wbc|total\s+leukocyte\s*count)\s*[:=\-]?\s*(\d{3,6})""")
            val wbcSev = checkParam("Total WBC / TLC", wbc, "/cumm", 4000.0, 11000.0, critLow = 2000.0, critHigh = 25000.0, formatInt = true)
            if (wbc != null && wbcSev != ReportSeverity.NORMAL) {
                findings += ReportProblemFinding(
                    title = if (wbc > 11000) "Elevated WBC / Leukocytosis" else "Low WBC (Leukopenia)",
                    system = "Blood / CBC",
                    measuredValue = "${wbc.toInt()} /cumm",
                    severity = wbcSev,
                    causes = if (wbc > 11000) "Acute bacterial infection or inflammation." else "Viral illness (Dengue/Typhoid) or bone marrow stress.",
                    clinicalMeaning = "White cell immune response indicator.",
                    hindiExplanation = "रिपोर्ट में WBC (${wbc.toInt()}) असामान्य है।",
                )
            }
            val neut = numMatch("""neutrophil[s]?\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            checkParam("Neutrophils", neut, "%", 40.0, 75.0)
            val lymph = numMatch("""lymphocyte[s]?\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            checkParam("Lymphocytes", lymph, "%", 20.0, 45.0)

            val pltRaw = Regex("""platelet[s]?\s*(?:count)?\s*[:=\-]?\s*([0-9]+(?:\.\d+)?)(?:\s*(lakh|lac))?""", RegexOption.IGNORE_CASE).find(text)
            val plt = pltRaw?.let { m ->
                val v = m.groupValues[1].toDoubleOrNull() ?: return@let null
                if (m.groupValues[2].isNotBlank() && v < 50.0) v * 100000.0 else if (v < 600.0) v * 1000.0 else v
            }
            val pltSev = checkParam("Platelet Count", plt, "/cumm", 150000.0, 450000.0, critLow = 50000.0, refText = "1.5–4.5 Lakh", formatInt = true)
            if (plt != null && pltSev != ReportSeverity.NORMAL) {
                if (plt < 50000.0) redFlags += "Critical Low Platelets (${plt.toInt()}/cumm): Avoid NSAIDs & watch for bleeding."
                findings += ReportProblemFinding(
                    title = "Low Platelets (Thrombocytopenia)",
                    system = "Blood / CBC",
                    measuredValue = "${plt.toInt()} /cumm",
                    severity = pltSev,
                    causes = "Dengue, viral fever, malaria, or typhoid.",
                    hindiExplanation = "प्लेटलेट्स (${plt.toInt()}) कम हैं — पर्याप्त ORS और तरल लें।",
                    precautions = "Drink ORS, coconut water & fluids; avoid NSAID painkillers.",
                )
                dietTips += "Stay hydrated with ORS & coconut water; avoid NSAIDs."
            }

            val bili = numMatch("""(?:total\s+)?bilirubin\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            checkParam("Total Bilirubin", bili, "mg/dL", 0.2, 1.2, critHigh = 5.0)
            val ast = numMatch("""(?:sgot|ast)\s*[:=\-]?\s*(\d{1,4}(?:\.\d+)?)""")
            val astSev = checkParam("SGOT (AST)", ast, "U/L", 8.0, 40.0, critHigh = 250.0)
            val alt = numMatch("""(?:sgpt|alt)\s*[:=\-]?\s*(\d{1,4}(?:\.\d+)?)""")
            val altSev = checkParam("SGPT (ALT)", alt, "U/L", 7.0, 45.0, critHigh = 250.0)
            val alb = numMatch("""(?:serum\s+)?albumin\s*[:=\-]?\s*(\d(?:\.\d+)?)""")
            checkParam("Serum Albumin", alb, "g/dL", 3.5, 5.2)
            val glob = numMatch("""(?:serum\s+)?globulin\s*[:=\-]?\s*(\d(?:\.\d+)?)""")
            checkParam("Serum Globulin", glob, "g/dL", 2.0, 3.5)
            if (astSev != ReportSeverity.NORMAL || altSev != ReportSeverity.NORMAL || (bili ?: 0.0) > 1.3) {
                findings += ReportProblemFinding(
                    title = "Elevated Liver Enzymes / Bilirubin (LFT)",
                    system = "Liver (LFT)",
                    measuredValue = listOfNotNull(bili?.let { "Bili $it" }, ast?.let { "SGOT $it" }, alt?.let { "SGPT $it" }).joinToString(", "),
                    severity = if (astSev == ReportSeverity.CRITICAL || altSev == ReportSeverity.CRITICAL) ReportSeverity.CRITICAL else ReportSeverity.HIGH,
                    causes = "Fatty liver, viral hepatitis, or medication stress.",
                    hindiExplanation = "लिवर एंजाइम/बिलीरुबिन बढ़े हैं — तला-भुना व शराब बिल्कुल बंद करें।",
                    precautions = "Low-oil home diet (moong dal, khichdi, papaya); strictly avoid alcohol.",
                )
                labs += listOf("HBsAg / Anti-HCV", "USG Abdomen")
                dietTips += "Strict low-oil bland Indian diet; avoid fried food & alcohol."
            }

            val creat = numMatch("""(?:serum\s+)?creatinine\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            val creatMin = if (isPed) 0.3 else if (isFem) 0.5 else 0.7
            val creatMax = if (isPed) 0.7 else if (isFem) 1.1 else 1.3
            val creatSev = checkParam("Serum Creatinine", creat, "mg/dL", creatMin, creatMax, critHigh = 2.5)
            val urea = numMatch("""(?:blood\s+)?urea\b\s*[:=\-]?\s*(\d{1,3}(?:\.\d+)?)""")
            checkParam("Blood Urea", urea, "mg/dL", 15.0, 42.0, critHigh = 90.0)
            if (creatSev != ReportSeverity.NORMAL) {
                if (creatSev == ReportSeverity.CRITICAL) redFlags += "High Creatinine ($creat mg/dL): Nephrology review needed."
                findings += ReportProblemFinding(
                    title = "Elevated Creatinine (Renal Stress)",
                    system = "Kidney (KFT)",
                    measuredValue = "$creat mg/dL (Ref: $creatMin–$creatMax)",
                    severity = creatSev,
                    causes = "Dehydration, diabetes, hypertension, or NSAID use.",
                    hindiExplanation = "क्रिएटिनिन ($creat mg/dL) बढ़ा है। बिना डॉक्टर दर्द की गोली न लें।",
                    precautions = "Avoid NSAIDs & excess salt; monitor BP & urine output.",
                )
                labs += listOf("Urine R/M & ACR", "Serum Electrolytes")
            }

            val fbs = numMatch("""(?:fasting\s+blood\s+sugar|\bfbs\b)\s*[:=\-]?\s*(\d{2,3}(?:\.\d+)?)""")
            val fbsSev = checkParam("Fasting Blood Sugar", fbs, "mg/dL", 70.0, 99.0, critLow = 60.0, critHigh = 280.0)
            val ppbs = numMatch("""(?:\bppbs\b|\brbs\b)\s*[:=\-]?\s*(\d{2,3}(?:\.\d+)?)""")
            val ppbsSev = checkParam("PP / Random Blood Sugar", ppbs, "mg/dL", 70.0, 140.0, critLow = 60.0, critHigh = 320.0)
            val hba1c = numMatch("""\bhba1c\b\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            val hba1cSev = checkParam("HbA1c", hba1c, "%", 4.0, 5.6, critHigh = 9.0)
            if (fbsSev != ReportSeverity.NORMAL || ppbsSev != ReportSeverity.NORMAL || hba1cSev != ReportSeverity.NORMAL) {
                findings += ReportProblemFinding(
                    title = "Abnormal Blood Glucose / HbA1c",
                    system = "Blood Sugar",
                    measuredValue = listOfNotNull(hba1c?.let { "HbA1c $it%" }, fbs?.let { "FBS $it" }, ppbs?.let { "PPBS $it" }).joinToString(", "),
                    severity = listOf(fbsSev, ppbsSev, hba1cSev).firstOrNull { it == ReportSeverity.CRITICAL }
                        ?: listOf(fbsSev, ppbsSev, hba1cSev).firstOrNull { it == ReportSeverity.HIGH || it == ReportSeverity.LOW }
                        ?: ReportSeverity.MODERATE,
                    causes = "Insulin resistance, refined carbs/sugar intake, or stress.",
                    hindiExplanation = "ब्लड शुगर सामान्य से अलग है — मीठा, मैदा और जूस से परहेज करें।",
                    precautions = "High-fiber low-GI meals (methi, sprouts, whole wheat/jowar roti) & 30 min walk daily.",
                )
                labs += "HbA1c / Urine Microalbumin"
                dietTips += "Replace white rice & sweets with high-fiber roti, dal, green vegetables & 30 min walk."
            }

            val tsh = numMatch("""\btsh\b\s*[:=\-]?\s*(\d{1,3}(?:\.\d+)?)""")
            val tshSev = checkParam("TSH", tsh, "mIU/L", 0.4, 4.5, critLow = 0.05, critHigh = 20.0)
            val ft4 = numMatch("""(?:free\s*t4|\bft4\b)\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            checkParam("Free T4", ft4, "ng/dL", 0.8, 1.8)
            if (tshSev != ReportSeverity.NORMAL && tsh != null) {
                findings += ReportProblemFinding(
                    title = if (tsh > 4.5) "Elevated TSH (Hypothyroidism)" else "Low TSH",
                    system = "Thyroid",
                    measuredValue = "$tsh mIU/L (Ref: 0.4–4.5)",
                    severity = tshSev,
                    causes = "Underactive or overactive thyroid gland.",
                    hindiExplanation = "थायराइड TSH ($tsh mIU/L) असामान्य है।",
                    precautions = "Take thyroid tablet empty stomach & repeat TSH + Free T4 in 6–8 weeks.",
                )
                labs += "Free T3, Free T4"
            }

            val chol = numMatch("""(?:total\s+)?cholesterol\s*[:=\-]?\s*(\d{2,3}(?:\.\d+)?)""")
            val ldl = numMatch("""\bldl\b(?:\s*cholesterol)?\s*[:=\-]?\s*(\d{2,3}(?:\.\d+)?)""")
            val hdl = numMatch("""\bhdl\b(?:\s*cholesterol)?\s*[:=\-]?\s*(\d{1,2}(?:\.\d+)?)""")
            val tg = numMatch("""triglyceride[s]?\s*[:=\-]?\s*(\d{2,4}(?:\.\d+)?)""")
            val cSev = checkParam("Total Cholesterol", chol, "mg/dL", 120.0, 199.0)
            val lSev = checkParam("LDL Cholesterol", ldl, "mg/dL", 0.0, 99.0, critHigh = 190.0)
            val hSev = checkParam("HDL Cholesterol", hdl, "mg/dL", if (isFem) 50.0 else 40.0, 90.0)
            val tSev = checkParam("Triglycerides", tg, "mg/dL", 0.0, 149.0, critHigh = 500.0)
            if (listOf(cSev, lSev, hSev, tSev).any { it != ReportSeverity.NORMAL }) {
                findings += ReportProblemFinding(
                    title = "Dyslipidemia (Lipid Profile Abnormality)",
                    system = "Lipid Profile",
                    measuredValue = listOfNotNull(chol?.let { "Chol $it" }, ldl?.let { "LDL $it" }, hdl?.let { "HDL $it" }, tg?.let { "TG $it" }).joinToString(", "),
                    severity = if (tSev == ReportSeverity.CRITICAL || lSev == ReportSeverity.CRITICAL) ReportSeverity.CRITICAL else ReportSeverity.HIGH,
                    causes = "High saturated fat/fried food diet, sedentary routine, or genetic dyslipidemia.",
                    hindiExplanation = "कोलेस्ट्रॉल/लिपिड प्रोफाइल बढ़ा है — घी, मक्खन और तला भोजन कम करें।",
                    precautions = "Use minimal healthy oil, eat walnuts/flaxseed/oats & exercise 30–40 min daily.",
                )
                dietTips += "Limit ghee, butter, fried snacks & bakery fats; walk 30–40 min daily."
            }

            val ratios = computeClinicalRatios(params, ageValue, ageUnit, gender)
            val patterns = detectClinicalPatterns(params, ratios)
            val overallStatus = when {
                redFlags.isNotEmpty() || findings.any { it.severity == ReportSeverity.CRITICAL } || params.any { it.status == ReportSeverity.CRITICAL } -> "Critical"
                findings.any { it.severity == ReportSeverity.HIGH || it.severity == ReportSeverity.LOW } || params.any { it.status == ReportSeverity.HIGH || it.status == ReportSeverity.LOW } -> "High / Abnormal"
                findings.any { it.severity == ReportSeverity.MODERATE } || params.any { it.status == ReportSeverity.MODERATE } -> "Mild / Borderline"
                else -> "All Normal"
            }

            val keyBullets = findings.filter { it.severity != ReportSeverity.NORMAL }.take(4)
                .map { "${it.title} (${it.measuredValue}) — ${it.severity.label}" }
                .ifEmpty { listOf("Screened laboratory parameters appear within reference bounds.") }
            val dietResolved = dietTips.distinct().ifEmpty {
                listOf("Eat balanced home-cooked Indian meals and stay well hydrated (2.5–3 L water daily).")
            }
            val hindiSummary = if (findings.isEmpty()) {
                "आपकी रिपोर्ट के दर्ज किए गए सभी प्रमुख मानक सामान्य सीमा में हैं। संतुलित आहार और नियमित दिनचर्या बनाए रखें।"
            } else {
                "आपकी रिपोर्ट में ${findings.take(3).joinToString(", ") { it.title }} पाया गया है। कृपया नीचे दी गई आहार सलाह का पालन करें और डॉक्टर से परामर्श लें।"
            }
            val hinglishSummary = if (findings.isEmpty()) {
                "Aapki lab report ke major values normal range me hain. Healthy diet aur hydration maintain karein."
            } else {
                findings.joinToString(" ") { it.hindiExplanation.ifBlank { it.title } }
            }
            val englishSummary = if (findings.isEmpty()) {
                "Entered laboratory markers fall within expected reference limits for age and gender."
            } else {
                "Key abnormalities detected: ${keyBullets.joinToString("; ")}. Review confirmatory tests and lifestyle guidance with your doctor."
            }

            return ReportAnalysisResult(
                patientName = name,
                ageValue = ageValue,
                ageUnit = ageUnit,
                gender = gender,
                phone = "",
                bloodPressure = "",
                weight = "",
                pulse = "",
                spo2 = "",
                complaints = findings.filter { it.severity != ReportSeverity.NORMAL }
                    .map { ComplaintItem(text = it.title, duration = it.measuredValue) }
                    .ifEmpty { listOf(ComplaintItem(text = "Routine Lab Screening", duration = "Normal")) },
                clinicalSummary = patterns.joinToString(" ") { "${it.pattern} (${it.evidence})." }
                    .ifBlank { englishSummary },
                medicines = meds,
                recommendedLabTests = labs.toList(),
                overallStatus = overallStatus,
                detectedPanels = params.map {
                    when {
                        it.testName.contains("Hb", true) || it.testName.contains("WBC", true) || it.testName.contains("Platelet", true) -> "CBC"
                        it.testName.contains("Bilirubin", true) || it.testName.contains("SGOT", true) || it.testName.contains("SGPT", true) -> "LFT"
                        it.testName.contains("Creatinine", true) || it.testName.contains("Urea", true) -> "KFT"
                        it.testName.contains("Sugar", true) || it.testName.contains("HbA1c", true) -> "Blood Sugar"
                        it.testName.contains("TSH", true) || it.testName.contains("T4", true) -> "Thyroid"
                        it.testName.contains("Cholesterol", true) || it.testName.contains("LDL", true) || it.testName.contains("HDL", true) -> "Lipid Profile"
                        else -> "Lab Panel"
                    }
                }.distinct(),
                problemFindings = findings,
                redFlags = redFlags,
                hindiOverview = hinglishSummary,
                dietAndLifestyleAdvice = dietResolved.joinToString(" | "),
                sampleDate = sampleDate,
                parameters = params,
                calculatedRatios = ratios,
                clinicalPatterns = patterns,
                keyFindings = keyBullets,
                possibleCauses = findings.mapNotNull { it.causes.takeIf { c -> c.isNotBlank() } }.distinct().take(4),
                dietTipsList = dietResolved,
                patientSimpleView = PatientSimpleExplanations(
                    hindi = hindiSummary,
                    hinglish = hinglishSummary,
                    english = englishSummary,
                ),
                disclaimer = DEFAULT_CLINICAL_DISCLAIMER,
            )
        }
    }
}

private class SimpleJsonParser(private val src: String) {
    private var idx = 0

    private fun skipWs() {
        while (idx < src.length && src[idx].isWhitespace()) idx++
    }

    fun parseValue(): Any? {
        skipWs()
        if (idx >= src.length) throw IllegalStateException("Unexpected end of JSON")
        return when (val c = src[idx]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> { idx += 4; true }
            'f' -> { idx += 5; false }
            'n' -> { idx += 4; null }
            else -> if (c == '-' || c.isDigit()) parseNumber() else throw IllegalStateException("Unexpected char '$c' at $idx")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        idx++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (idx < src.length && src[idx] == '}') { idx++; return map }
        while (idx < src.length) {
            skipWs()
            val key = parseString()
            skipWs()
            if (idx >= src.length || src[idx] != ':') throw IllegalStateException("Expected ':' at $idx")
            idx++
            map[key] = parseValue()
            skipWs()
            if (idx < src.length && src[idx] == ',') {
                idx++
            } else if (idx < src.length && src[idx] == '}') {
                idx++
                return map
            } else {
                throw IllegalStateException("Expected ',' or '}' at $idx")
            }
        }
        return map
    }

    private fun parseArray(): List<Any?> {
        idx++ // '['
        val list = ArrayList<Any?>()
        skipWs()
        if (idx < src.length && src[idx] == ']') { idx++; return list }
        while (idx < src.length) {
            list.add(parseValue())
            skipWs()
            if (idx < src.length && src[idx] == ',') {
                idx++
            } else if (idx < src.length && src[idx] == ']') {
                idx++
                return list
            } else {
                throw IllegalStateException("Expected ',' or ']' at $idx")
            }
        }
        return list
    }

    private fun parseString(): String {
        if (src[idx] != '"') throw IllegalStateException("Expected '\"' at $idx")
        idx++
        val sb = StringBuilder()
        while (idx < src.length) {
            val c = src[idx++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (idx >= src.length) break
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, minOf(idx + 4, src.length))
                            sb.append(hex.toInt(16).toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalStateException("Unterminated string")
    }

    private fun parseNumber(): String {
        val start = idx
        while (idx < src.length && src[idx] in "-0123456789.eE+") idx++
        return src.substring(start, idx)
    }
}

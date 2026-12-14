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
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val MAX_IMAGE_DIM_PX = 1400
private const val MAX_PDF_PAGES_PER_FILE = 3
private const val MAX_TOTAL_IMAGES = 8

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
)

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
            "phone" to Schema.string(description = "Phone number if visible on report, else empty string"),
            "bloodPressure" to Schema.string(description = "Blood pressure if noted e.g. '130/85 mmHg', else empty string"),
            "weight" to Schema.string(description = "Weight if noted e.g. '65 kg', else empty string"),
            "pulse" to Schema.string(description = "Pulse if noted e.g. '82 bpm', else empty string"),
            "spo2" to Schema.string(description = "SpO2 if noted e.g. '98%', else empty string"),
            "complaints" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Detected clinical problem, symptom, or abnormal test finding"),
                        "duration" to Schema.string(description = "Duration or abnormal lab value e.g. 'Hb 9.2 g/dL' or '3 days'"),
                    ),
                ),
                description = "List of problems, abnormal lab findings, or diagnoses identified from the report",
            ),
            "clinicalSummary" to Schema.string(description = "Concise clinical interpretation, diagnosis & dietary/follow-up advice"),
            "medicines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Prescription drug name with form prefix like 'Tab. ...', 'Cap. ...', 'Syp. ...'"),
                        "doseFrequency" to Schema.string(description = "Dose frequency e.g. '1-0-1 (BD)', '1-1-1 (TDS)', '1-0-0 (OD)', '0-0-1 (HS)'"),
                        "timingInstructions" to Schema.string(description = "Timing e.g. 'After Food', 'Empty Stomach', 'Before Food', 'At Bedtime'"),
                        "duration" to Schema.string(description = "Duration e.g. '5 Days', '7 Days', '15 Days', '1 Month'"),
                    ),
                ),
                description = "Recommended evidence-based prescription medicines matching the report problems and patient age",
            ),
            "recommendedLabTests" to Schema.array(
                items = Schema.string(description = "Recommended confirmatory or follow-up pathology/imaging test name"),
                description = "Recommended lab tests/investigations based on patient problem and findings",
            ),
        ),
        optionalProperties = listOf("phone", "bloodPressure", "weight", "pulse", "spo2", "recommendedLabTests"),
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert clinical medical assistant helping a licensed physician draft a prescription from one or more uploaded medical files:
            - Files may include MULTIPLE diagnostic/lab reports (CBC, LFT, KFT, Blood Sugar, Widal, Dengue, Urine, Thyroid, Lipid, X-ray/USG reports) AND/OR
            - CLINICAL PHOTOGRAPHS of a visible illness or symptom (such as skin rash, ringworm/tinea, eczema, urticaria/hives, wound/boil/abscess, burn, acne, eye redness/conjunctivitis, swollen tonsils/throat, mouth ulcer, herpes/shingles, nail/ear infection, joint swelling, or pallor/jaundice).

            Carefully correlate ALL attached images/pages together for the same patient:
            1. Extract exact patient demographics (Name, Age, Gender, Phone) and vitals if printed on any report. If only condition photos are provided with no text header, leave missing demographic fields as empty string "" — never invent a fake patient name.
            2. List EVERY abnormal lab finding AND EVERY visible illness/condition observed in the photos under 'complaints' (put abnormal lab value, duration, or visual observation like 'Visible on photo' in 'duration').
            3. Provide a clear, concise 'clinicalSummary' combining findings across all uploaded reports/photos, likely clinical diagnosis, and supportive hygiene/dietary precautions.
            4. Suggest clinically appropriate, evidence-based prescription 'medicines' tailored to ALL detected problems and the patient's age (use pediatric syrups/drops when age is in Months or < 12 Years; include topical ointments/creams/eye or ear drops for visible skin/eye/oral/wound conditions along with oral medicines when indicated). Use standard clinical naming ('Tab. ...', 'Cap. ...', 'Syp. ...', 'Oint. ...', 'Drops ...', 'Gel ...', 'Inj. ...').
            5. Suggest relevant confirmatory or follow-up investigations under 'recommendedLabTests' from standard tests (such as 'CBC, ESR', 'BT, CT', 'ABO RH Typing (H/W)', 'RPR (H/W)', 'MP Kit, Typhoid Kit', 'Dengue Test', 'B. Sugar (R)', 'B. Sugar (F) & (PP)', 'HbA1c', 'B. Urea, S. Creat.', 'Serum Electrolyte', 'S. Uric Acid', 'T3, T4, TSH', 'HIV I/II, HBsAg', 'Anti HCV', 'Total Lipid Profile', 'Total IgE levels', 'RA Factor', 'ASO Titer', 'Serum Bilirubin', 'SGPT', 'Tropo Kit', 'R/E of Urine/Stool', 'C/S of Urine/Stool', 'Chest X-Ray') whenever clinically indicated for the patient's problem.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 4096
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
                "Analyze all ${attachments.size} attached report(s)/condition photo(s) together. " +
                    "Extract patient name, age, gender, vitals, all clinical problems or visible conditions, " +
                    "summary, and recommend complete matching medicines."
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

            fun Map<String, Any?>.str(key: String): String =
                (this[key] as? String)?.trim().orEmpty()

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

            return ReportAnalysisResult(
                patientName = root.str("patientName"),
                ageValue = root.str("ageValue"),
                ageUnit = AgeUnit.fromName(ageUnitStr),
                gender = Gender.fromName(genderStr),
                phone = root.str("phone"),
                bloodPressure = root.str("bloodPressure"),
                weight = root.str("weight"),
                pulse = root.str("pulse"),
                spo2 = root.str("spo2"),
                complaints = complaints,
                clinicalSummary = root.str("clinicalSummary"),
                medicines = medicines,
                recommendedLabTests = rawLabs,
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

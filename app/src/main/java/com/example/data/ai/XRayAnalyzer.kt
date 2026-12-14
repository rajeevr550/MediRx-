package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.data.model.ComplaintItem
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
import org.json.JSONObject

private const val XRAY_TAG = "XRayAnalyzer"
private const val XRAY_PRIMARY_TIMEOUT_MS = 25_000L
private const val XRAY_FALLBACK_TIMEOUT_MS = 35_000L
private const val XRAY_MAX_DIM_PX = 1600

private val XRAY_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val XRAY_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val XRAY_TRANSIENT_PHRASES = listOf(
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

enum class XRayRegion(val label: String, val promptHint: String) {
    AUTO("Auto-Detect", "Automatically identify the anatomical region and radiographic view"),
    CHEST("Chest (PA/AP)", "Chest radiograph: evaluate lung fields, heart size/CTR, mediastinum, hila, costophrenic angles, diaphragm, trachea, and bony thorax"),
    ORTHOPEDIC("Bone / Joint", "Orthopedic musculoskeletal X-ray: evaluate cortical continuity/fracture lines, alignment/dislocation, joint spaces, bone density, and soft tissue swelling"),
    SPINE("Spine", "Cervical/Thoracic/Lumbar spine X-ray: evaluate vertebral alignment, body heights, disc spaces, pedicles, and degenerative/traumatic changes"),
    DENTAL("Dental / OPG", "Dental radiograph (OPG/IOPA): evaluate caries, periapical radiolucency, alveolar bone loss, impacted teeth, and restorations"),
    ABDOMEN("Abdomen / KUB", "Abdominal/KUB radiograph: evaluate bowel gas pattern, air-fluid levels, radiopaque calculi, organ outlines, and psoas shadows"),
    SKULL_PNS("Skull / PNS", "Skull or Paranasal Sinus (Water's view) X-ray: evaluate sinus haziness/fluid levels, nasal septum, and bony vault"),
}

enum class XRayUrgency(val label: String) {
    NORMAL("Normal"),
    ROUTINE("Routine Follow-up"),
    URGENT("Urgent Review"),
    EMERGENCY("Emergency Alert");

    companion object {
        fun fromRaw(raw: String): XRayUrgency {
            val normalized = raw.trim().lowercase()
            return when {
                normalized.contains("emerg") || normalized.contains("critical") -> EMERGENCY
                normalized.contains("urgent") || normalized.contains("high") -> URGENT
                normalized.contains("normal") || normalized.contains("unremarkable") -> NORMAL
                else -> ROUTINE
            }
        }
    }
}

enum class FindingStatus(val label: String) {
    NORMAL("Normal"),
    ABNORMAL("Abnormal"),
    EQUIVOCAL("Equivocal");

    companion object {
        fun fromRaw(raw: String): FindingStatus {
            val normalized = raw.trim().lowercase()
            return when {
                normalized.contains("abnorm") || normalized.contains("positive") -> ABNORMAL
                normalized.contains("equiv") || normalized.contains("border") || normalized.contains("suspic") -> EQUIVOCAL
                else -> NORMAL
            }
        }
    }
}

data class XRayFinding(
    val region: String,
    val observation: String,
    val status: FindingStatus,
)

data class XRayFocalMarker(
    val label: String,
    val xPercent: Float,
    val yPercent: Float,
    val radiusPercent: Float = 9f,
    val severity: String = "Fracture",
    val isManual: Boolean = false,
)

data class XRayAnalysisResult(
    val studyType: String,
    val imageQuality: String,
    val urgency: XRayUrgency,
    val findings: List<XRayFinding>,
    val impression: String,
    val differentialDiagnoses: List<String>,
    val recommendedNextSteps: List<String>,
    val suggestedComplaints: List<ComplaintItem>,
    val suggestedMedicines: List<MedicineItem>,
    val hindiSummary: String,
    val clinicalDisclaimer: String,
    val focalMarkers: List<XRayFocalMarker> = emptyList(),
)

class XRayAnalyzer {

    private val xraySchema = Schema.obj(
        properties = mapOf(
            "studyType" to Schema.string(description = "Identified radiograph type and projection, e.g. 'Chest X-Ray (PA View)' or 'Right Wrist X-Ray (AP)'"),
            "imageQuality" to Schema.string(description = "Brief technical quality assessment: positioning, exposure/contrast, rotation, or artifacts"),
            "urgencyLevel" to Schema.enumeration(
                values = listOf("Normal", "Routine", "Urgent", "Emergency"),
                description = "Clinical urgency level based on radiographic findings",
            ),
            "findings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "region" to Schema.string(description = "Anatomical structure or zone evaluated, e.g. 'Lung Fields', 'Cardiac Silhouette', 'Bony Cortex'"),
                        "observation" to Schema.string(description = "Clear, objective radiological observation for this structure"),
                        "status" to Schema.enumeration(
                            values = listOf("Normal", "Abnormal", "Equivocal"),
                            description = "Finding status",
                        ),
                    ),
                ),
                description = "Systematic anatomical region-by-region radiographic findings (4 to 7 key structures)",
            ),
            "impression" to Schema.string(description = "Concise primary radiological impression summarizing the key abnormality or normal study"),
            "differentialDiagnoses" to Schema.array(
                items = Schema.string(),
                description = "Top 2-4 clinical differential considerations to correlate with patient history",
            ),
            "recommendedNextSteps" to Schema.array(
                items = Schema.string(),
                description = "Actionable confirmatory labs, follow-up imaging (e.g. HRCT, Sputum AFB, Orthopedic review, CBC, ESR), or clinical checks",
            ),
            "suggestedComplaints" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Short clinical finding/diagnosis suitable for prescription chief complaints"),
                        "duration" to Schema.string(description = "Short tag such as 'On X-Ray' or 'Radiology Finding'"),
                    ),
                ),
                description = "1-3 concise complaint/finding items ready to insert into a clinic prescription",
            ),
            "suggestedMedicines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Standard supportive/initial prescription drug e.g. 'Tab. ...', 'Syp. ...', 'Gel ...'"),
                        "doseFrequency" to Schema.string(description = "Dose frequency e.g. '1-0-1 (BD)', '1-0-0 (OD)', 'SOS'"),
                        "timingInstructions" to Schema.string(description = "Timing e.g. 'After Food', 'Apply Locally'"),
                        "duration" to Schema.string(description = "Duration e.g. '5 Days', '7 Days'"),
                    ),
                ),
                description = "Optional supportive/initial clinician-review medicines if clinically relevant; empty array if normal study or surgical/emergency referral only",
            ),
            "hindiSummary" to Schema.string(description = "Simple, reassuring Hindi/Hinglish patient-friendly explanation (2-3 short sentences) of the X-ray findings"),
            "clinicalDisclaimer" to Schema.string(description = "Short clinical decision-support disclaimer noting radiologist correlation is advised"),
            "focalMarkers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Short 1-4 word label for the highlighted site, e.g. 'Distal Radius Fracture', 'Hairline Crack', 'Lower Zone Opacity'"),
                        "xPercent" to Schema.double(description = "Horizontal center of the fracture/abnormality as a percentage 0 to 100 from the left edge of the image"),
                        "yPercent" to Schema.double(description = "Vertical center of the fracture/abnormality as a percentage 0 to 100 from the top edge of the image"),
                        "radiusPercent" to Schema.double(description = "Circle radius percentage (5 to 20) enclosing the fracture or focal lesion"),
                        "severity" to Schema.enumeration(
                            values = listOf("Fracture", "Abnormal", "Suspicious"),
                            description = "Type of focal highlight",
                        ),
                    ),
                ),
                description = "Exact image coordinates for red highlight circles on detected fractures, cortical breaks, lung opacities, effusions, calculi, or focal abnormalities. Return empty array if the X-ray is normal.",
            ),
        ),
        optionalProperties = listOf("differentialDiagnoses", "suggestedMedicines", "focalMarkers"),
    )

    private val systemPrompt = content {
        text(
            """
            You are an expert radiology clinical decision-support assistant helping a licensed doctor systematically inspect X-ray radiographs inside a clinic workflow.

            Rules:
            1. First verify whether the uploaded image is an actual X-ray / medical radiograph. If the image is NOT an X-ray (for example, a blurry random photo, document, or unreadable blank image), state that clearly in 'studyType', 'imageQuality', and 'impression', set urgencyLevel to 'Routine', and return empty suggestedMedicines and focalMarkers.
            2. For valid X-rays, perform a systematic region-by-region anatomical inspection appropriate to the body region (e.g., for Chest X-ray: Airway/Trachea, Lung Fields, Cardiac Silhouette & CTR, Hila & Mediastinum, Costophrenic Angles & Diaphragm, Bony Thorax; for Orthopedic X-ray: Bony Cortex & Fracture Lines, Joint Space & Alignment, Bone Density, Soft Tissue; for Dental/Spine/Abdomen/PNS: standard systematic zones).
            3. Mark each finding strictly as 'Normal', 'Abnormal', or 'Equivocal' with objective descriptive radiology terminology (opacity, consolidation, pleural blunting, cardiomegaly, fracture line, joint space narrowing, osteophytes, etc.).
            4. Flag 'Emergency' for critical findings (e.g., pneumothorax, large pleural effusion, displaced/open fracture, bowel obstruction/free air under diaphragm) and 'Urgent' for significant pathology needing prompt workup.
            5. IMPORTANT LOCALIZATION: Whenever a fracture, hairline crack, dislocation, cortical break, consolidation/opacity, pleural effusion, cavity, calculus/stone, or focal abnormality is visible, ALWAYS return 1 to 4 accurate entries in 'focalMarkers' with xPercent (0-100 from left), yPercent (0-100 from top), and radiusPercent (6-18) centered directly on the abnormality so the app draws a red highlight circle on the exact spot. If the study is completely normal, return an empty focalMarkers array.
            6. Provide practical confirmatory investigations ('recommendedNextSteps'), concise prescription-ready findings ('suggestedComplaints'), and optional supportive medicines ('suggestedMedicines') strictly as a clinical draft for physician review.
            7. Provide a clear, empathetic 2-3 sentence 'hindiSummary' in easy Hinglish/Hindi that the doctor can use to explain the X-ray to the patient.
            8. Always remind in 'clinicalDisclaimer' that AI X-ray analysis is a clinical aid and final diagnosis must be confirmed by a qualified physician/radiologist.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = xraySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(
        firebaseApp: FirebaseApp,
        modelName: String,
        level: ThinkingLevel,
    ): GenerativeModel = Firebase.ai(app = firebaseApp).generativeModel(
        modelName = modelName,
        generationConfig = buildConfig(level),
        systemInstruction = systemPrompt,
    )

    suspend fun analyzeXRay(
        context: Context,
        uri: Uri,
        region: XRayRegion,
        clinicalNotes: String,
        rotationDegrees: Int = 0,
        patientSummary: String = "",
    ): XRayAnalysisResult {
        val bitmap = withContext(Dispatchers.IO) {
            decodeXRayBitmap(context, uri, rotationDegrees)
        } ?: throw IllegalArgumentException(
            "Unable to read this X-ray image or PDF. Please pick a clear X-ray photo or PDF."
        )

        val prompt = content {
            image(bitmap)
            text(
                buildString {
                    appendLine("Perform a systematic clinical radiology analysis of this X-ray image.")
                    appendLine("Selected Region Mode: ${region.label} (${region.promptHint}).")
                    if (patientSummary.isNotBlank()) {
                        appendLine("Patient Context: $patientSummary")
                    }
                    if (clinicalNotes.isNotBlank()) {
                        appendLine("Doctor's Clinical Notes / Symptoms: $clinicalNotes")
                    }
                    append("Return structured JSON following the schema.")
                }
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
            if (!bitmap.isRecycled) bitmap.recycle()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty X-ray analysis response.")
        }

        return parseXRayJson(jsonText)
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(XRAY_PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(XRAY_TAG, "Primary X-ray model timed out after ${XRAY_PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(XRAY_TAG, "Primary X-ray model hit transient error; falling back", e)
        }
        return withTimeout(XRAY_FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || XRAY_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return XRAY_TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                XRAY_TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    companion object {
        fun decodeXRayBitmap(context: Context, uri: Uri, rotationDegrees: Int = 0): Bitmap? {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")

            val base = if (isPdf) {
                renderFirstPdfPage(context, uri)
            } else {
                decodeSampledImage(context, uri)
            } ?: return null

            val normalizedRot = ((rotationDegrees % 360) + 360) % 360
            if (normalizedRot == 0) return base

            val matrix = Matrix().apply { postRotate(normalizedRot.toFloat()) }
            val rotated = Bitmap.createBitmap(base, 0, 0, base.width, base.height, matrix, true)
            if (rotated != base && !base.isRecycled) {
                base.recycle()
            }
            return rotated
        }

        private fun renderFirstPdfPage(context: Context, uri: Uri): Bitmap? {
            return try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (renderer.pageCount <= 0) return null
                        renderer.openPage(0).use { page ->
                            val scale = minOf(
                                XRAY_MAX_DIM_PX.toFloat() / maxOf(page.width, 1),
                                2.0f,
                            ).coerceAtLeast(1.0f)
                            val w = (page.width * scale).toInt().coerceIn(500, XRAY_MAX_DIM_PX)
                            val h = (page.height * scale).toInt().coerceIn(500, XRAY_MAX_DIM_PX)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.BLACK)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(XRAY_TAG, "Failed to render PDF X-ray", e)
                null
            }
        }

        private fun decodeSampledImage(context: Context, uri: Uri): Bitmap? {
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

                var sampleSize = 1
                while ((bounds.outWidth / sampleSize) > XRAY_MAX_DIM_PX ||
                    (bounds.outHeight / sampleSize) > XRAY_MAX_DIM_PX
                ) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            } catch (e: Exception) {
                Log.e(XRAY_TAG, "Failed to decode X-ray bitmap", e)
                null
            }
        }

        fun parseXRayJson(jsonString: String): XRayAnalysisResult {
            val root = JSONObject(jsonString)

            val findingsArr = root.optJSONArray("findings")
            val findings = buildList {
                if (findingsArr != null) {
                    for (i in 0 until findingsArr.length()) {
                        val obj = findingsArr.optJSONObject(i) ?: continue
                        val region = obj.optString("region").trim()
                        val obs = obj.optString("observation").trim()
                        if (region.isNotEmpty() || obs.isNotEmpty()) {
                            add(
                                XRayFinding(
                                    region = region.ifEmpty { "Observation ${i + 1}" },
                                    observation = obs,
                                    status = FindingStatus.fromRaw(obj.optString("status", "Normal")),
                                )
                            )
                        }
                    }
                }
            }

            fun optStringList(key: String): List<String> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }

            val complaintsArr = root.optJSONArray("suggestedComplaints")
            val complaints = buildList {
                if (complaintsArr != null) {
                    for (i in 0 until complaintsArr.length()) {
                        val obj = complaintsArr.optJSONObject(i) ?: continue
                        val text = obj.optString("text").trim()
                        if (text.isNotEmpty()) {
                            add(
                                ComplaintItem(
                                    text = text,
                                    duration = obj.optString("duration").trim().ifEmpty { "On X-Ray" },
                                )
                            )
                        }
                    }
                }
            }

            val medsArr = root.optJSONArray("suggestedMedicines")
            val medicines = buildList {
                if (medsArr != null) {
                    for (i in 0 until medsArr.length()) {
                        val obj = medsArr.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        if (name.isNotEmpty()) {
                            add(
                                MedicineItem(
                                    name = name,
                                    doseFrequency = obj.optString("doseFrequency").trim().ifEmpty { "1-0-1 (BD)" },
                                    timingInstructions = obj.optString("timingInstructions").trim().ifEmpty { "After Food" },
                                    duration = obj.optString("duration").trim().ifEmpty { "5 Days" },
                                )
                            )
                        }
                    }
                }
            }

            val markersArr = root.optJSONArray("focalMarkers")
            val focalMarkers = buildList {
                if (markersArr != null) {
                    for (i in 0 until markersArr.length()) {
                        val obj = markersArr.optJSONObject(i) ?: continue
                        val x = obj.optDouble("xPercent", Double.NaN)
                        val y = obj.optDouble("yPercent", Double.NaN)
                        if (x.isNaN() || y.isNaN()) continue
                        val r = obj.optDouble("radiusPercent", 9.0)
                        val label = obj.optString("label").trim().ifEmpty { "Focal Finding ${i + 1}" }
                        val severity = obj.optString("severity").trim().ifEmpty { "Fracture" }
                        add(
                            XRayFocalMarker(
                                label = label,
                                xPercent = x.toFloat().coerceIn(4f, 96f),
                                yPercent = y.toFloat().coerceIn(4f, 96f),
                                radiusPercent = (if (r.isNaN()) 9f else r.toFloat()).coerceIn(5f, 22f),
                                severity = severity,
                            )
                        )
                    }
                }
            }

            return XRayAnalysisResult(
                studyType = root.optString("studyType").trim().ifEmpty { "X-Ray Study" },
                imageQuality = root.optString("imageQuality").trim().ifEmpty { "Standard diagnostic view" },
                urgency = XRayUrgency.fromRaw(root.optString("urgencyLevel", "Routine")),
                findings = findings,
                impression = root.optString("impression").trim().ifEmpty { "See structured findings above." },
                differentialDiagnoses = optStringList("differentialDiagnoses"),
                recommendedNextSteps = optStringList("recommendedNextSteps"),
                suggestedComplaints = complaints,
                suggestedMedicines = medicines,
                hindiSummary = root.optString("hindiSummary").trim(),
                clinicalDisclaimer = root.optString("clinicalDisclaimer").trim().ifEmpty {
                    "AI-assisted radiology observation for clinical decision support only. Confirm with clinical correlation and a qualified radiologist."
                },
                focalMarkers = focalMarkers,
            )
        }
    }
}

package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.ai.FindingStatus
import com.example.data.ai.XRayAnalysisResult
import com.example.data.ai.XRayFocalMarker
import com.example.data.ai.XRayUrgency
import com.example.data.model.ClinicProfile
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object XRayReportPrintHelper {

    fun printXRayReportA4(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        clinicalNotes: String,
        result: XRayAnalysisResult,
        thumbnailBitmap: Bitmap? = null,
        focalMarkers: List<XRayFocalMarker> = result.focalMarkers,
        onError: (String) -> Unit = {},
    ) {
        try {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean = false

                override fun onPageFinished(view: WebView, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager == null) {
                        onError("Print service is unavailable on this device.")
                        return
                    }
                    val safePatient = patientName.ifBlank { "Patient" }.replace(Regex("[^A-Za-z0-9_-]"), "_").take(20)
                    val jobName = "MediRx_XRay_${safePatient}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildXRayReportHtml(
                clinic = clinic,
                patientName = patientName,
                clinicalNotes = clinicalNotes,
                result = result,
                thumbnailBase64 = thumbnailBitmap?.let { encodeThumbnailJpeg(it, focalMarkers) },
            )
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch X-ray report print preview.")
        }
    }

    fun shareXRaySummary(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        result: XRayAnalysisResult,
        onError: (String) -> Unit = {},
    ) {
        try {
            val text = buildPlainSummary(clinic, patientName, result)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "X-Ray Analysis Report - ${result.studyType}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, "Share X-Ray Analysis"))
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to share X-ray summary.")
        }
    }

    private fun buildPlainSummary(
        clinic: ClinicProfile,
        patientName: String,
        result: XRayAnalysisResult,
    ): String = buildString {
        appendLine("*${clinic.clinicName}*")
        if (clinic.doctorName.isNotBlank()) {
            append(clinic.doctorName)
            if (clinic.qualification.isNotBlank()) append(" (${clinic.qualification})")
            appendLine()
        }
        appendLine("------------------------")
        appendLine("*AI X-RAY OBSERVATION REPORT*")
        if (patientName.isNotBlank()) appendLine("*Patient:* $patientName")
        appendLine("*Study:* ${result.studyType}")
        appendLine("*Urgency:* ${result.urgency.label}")
        appendLine()
        appendLine("*Primary Impression:*")
        appendLine(result.impression)
        if (result.findings.isNotEmpty()) {
            appendLine()
            appendLine("*Systematic Findings:*")
            result.findings.forEach { f ->
                appendLine("• ${f.region} [${f.status.label}]: ${f.observation}")
            }
        }
        if (result.recommendedNextSteps.isNotEmpty()) {
            appendLine()
            appendLine("*Recommended Next Steps:*")
            result.recommendedNextSteps.forEach { step -> appendLine("• $step") }
        }
        if (result.hindiSummary.isNotBlank()) {
            appendLine()
            appendLine("*Patient Summary (Hindi):*")
            appendLine(result.hindiSummary)
        }
        appendLine()
        appendLine("Note: ${result.clinicalDisclaimer}")
    }

    private fun encodeThumbnailJpeg(
        bitmap: Bitmap,
        markers: List<XRayFocalMarker> = emptyList(),
    ): String? = try {
        val maxDim = 640
        val scale = minOf(maxDim.toFloat() / maxOf(bitmap.width, 1), maxDim.toFloat() / maxOf(bitmap.height, 1), 1f)
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }
        val mutable = if (scaled.isMutable) scaled else scaled.copy(Bitmap.Config.ARGB_8888, true).also {
            if (scaled != bitmap && !scaled.isRecycled) scaled.recycle()
        }
        if (markers.isNotEmpty()) {
            val canvas = Canvas(mutable)
            val minSide = minOf(mutable.width, mutable.height).toFloat()
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(42, 239, 68, 68)
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(239, 68, 68)
                style = Paint.Style.STROKE
                strokeWidth = (minSide * 0.012f).coerceIn(3f, 7f)
            }
            val textBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 185, 28, 28)
                style = Paint.Style.FILL
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (minSide * 0.036f).coerceIn(13f, 22f)
                isFakeBoldText = true
            }
            markers.forEach { m ->
                val cx = (m.xPercent / 100f) * mutable.width
                val cy = (m.yPercent / 100f) * mutable.height
                val r = ((m.radiusPercent / 100f) * minSide).coerceIn(14f, minSide * 0.3f)
                canvas.drawCircle(cx, cy, r, fillPaint)
                canvas.drawCircle(cx, cy, r, strokePaint)
                val label = m.label.take(24)
                val tw = textPaint.measureText(label)
                val padX = 8f
                val padY = 5f
                val boxLeft = (cx - tw / 2f - padX).coerceIn(4f, (mutable.width - tw - padX * 2f - 4f).coerceAtLeast(4f))
                val boxBottom = (cy - r - 6f).coerceAtLeast(textPaint.textSize + padY * 2f + 4f)
                val boxTop = boxBottom - textPaint.textSize - padY * 2f
                canvas.drawRoundRect(boxLeft, boxTop, boxLeft + tw + padX * 2f, boxBottom, 8f, 8f, textBgPaint)
                canvas.drawText(label, boxLeft + padX, boxBottom - padY - 2f, textPaint)
            }
        }
        val out = ByteArrayOutputStream()
        mutable.compress(Bitmap.CompressFormat.JPEG, 86, out)
        if (mutable != bitmap && !mutable.isRecycled) mutable.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildXRayReportHtml(
        clinic: ClinicProfile,
        patientName: String,
        clinicalNotes: String,
        result: XRayAnalysisResult,
        thumbnailBase64: String?,
    ): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val urgencyColor = when (result.urgency) {
            XRayUrgency.EMERGENCY -> "#B91C1C"
            XRayUrgency.URGENT -> "#B45309"
            XRayUrgency.NORMAL -> "#047857"
            XRayUrgency.ROUTINE -> "#0F766E"
        }
        val findingsRows = result.findings.joinToString("") { f ->
            val badgeBg = when (f.status) {
                FindingStatus.ABNORMAL -> "#FEE2E2;color:#991B1B"
                FindingStatus.EQUIVOCAL -> "#FEF3C7;color:#92400E"
                FindingStatus.NORMAL -> "#DCFCE7;color:#166534"
            }
            """
            <tr>
              <td style="padding:7px 10px;border-bottom:1px solid #E2E8F0;font-weight:700;width:26%;">${esc(f.region)}</td>
              <td style="padding:7px 10px;border-bottom:1px solid #E2E8F0;width:16%;">
                <span style="display:inline-block;padding:2px 8px;border-radius:12px;font-size:11px;font-weight:700;background:$badgeBg;">${esc(f.status.label)}</span>
              </td>
              <td style="padding:7px 10px;border-bottom:1px solid #E2E8F0;">${esc(f.observation)}</td>
            </tr>
            """.trimIndent()
        }
        val diffHtml = if (result.differentialDiagnoses.isNotEmpty()) {
            "<p style=\"margin:6px 0 0;font-size:12px;color:#334155;\"><strong>Differential Considerations:</strong> ${
                result.differentialDiagnoses.joinToString(" · ") { esc(it) }
            }</p>"
        } else ""
        val nextStepsHtml = if (result.recommendedNextSteps.isNotEmpty()) {
            """
            <div style="margin-top:14px;">
              <div style="font-size:12px;font-weight:800;letter-spacing:0.6px;color:#0F766E;text-transform:uppercase;margin-bottom:6px;">Recommended Next Steps / Confirmatory Investigations</div>
              <ul style="margin:0;padding-left:18px;font-size:12.5px;color:#1E293B;">
                ${result.recommendedNextSteps.joinToString("") { "<li style=\"margin-bottom:3px;\">${esc(it)}</li>" }}
              </ul>
            </div>
            """.trimIndent()
        } else ""
        val hindiHtml = if (result.hindiSummary.isNotBlank()) {
            """
            <div style="margin-top:14px;padding:10px 12px;background:#F0FDFA;border:1px solid #99F6E4;border-radius:8px;">
              <div style="font-size:11px;font-weight:800;color:#0F766E;text-transform:uppercase;">Patient Explanation (Hindi)</div>
              <div style="margin-top:4px;font-size:12.5px;color:#134E4A;">${esc(result.hindiSummary)}</div>
            </div>
            """.trimIndent()
        } else ""
        val imgHtml = if (!thumbnailBase64.isNullOrBlank()) {
            """
            <div style="text-align:center;background:#0B1117;border-radius:8px;padding:8px;margin-bottom:14px;">
              <img src="data:image/jpeg;base64,$thumbnailBase64" style="max-height:210px;max-width:100%;object-fit:contain;border-radius:4px;" />
            </div>
            """.trimIndent()
        } else ""

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="UTF-8" />
          <style>
            @page { size: A4; margin: 12mm; }
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; color: #0F172A; margin: 0; padding: 18px; font-size: 13px; line-height: 1.45; }
          </style>
        </head>
        <body>
          <div style="border-bottom:2px solid #0F766E;padding-bottom:10px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:flex-start;">
            <div>
              <div style="font-size:20px;font-weight:800;color:#0F766E;">${esc(clinic.clinicName)}</div>
              <div style="font-size:12px;color:#334155;margin-top:2px;">${esc(clinic.doctorName)} ${if (clinic.qualification.isNotBlank()) "· ${esc(clinic.qualification)}" else ""}</div>
              ${if (clinic.address.isNotBlank()) "<div style=\"font-size:11px;color:#64748B;\">${esc(clinic.address)}</div>" else ""}
            </div>
            <div style="text-align:right;font-size:11.5px;color:#475569;">
              <div style="font-weight:800;color:#0F172A;">X-RAY OBSERVATION REPORT</div>
              <div>Date: ${esc(dateStr)}</div>
              ${if (clinic.contactNumber.isNotBlank()) "<div>Tel: ${esc(clinic.contactNumber)}</div>" else ""}
            </div>
          </div>

          <div style="display:flex;justify-content:space-between;align-items:center;background:#F8FAFC;border:1px solid #E2E8F0;border-radius:8px;padding:10px 12px;margin-bottom:14px;">
            <div>
              <div><strong>Patient:</strong> ${esc(patientName.ifBlank { "Not specified" })}</div>
              <div><strong>Study:</strong> ${esc(result.studyType)}</div>
              <div><strong>Image Quality:</strong> ${esc(result.imageQuality)}</div>
              ${if (clinicalNotes.isNotBlank()) "<div><strong>Clinical Notes:</strong> ${esc(clinicalNotes)}</div>" else ""}
            </div>
            <div style="padding:5px 12px;border-radius:16px;background:$urgencyColor;color:#FFFFFF;font-size:11.5px;font-weight:800;">
              ${esc(result.urgency.label)}
            </div>
          </div>

          $imgHtml

          <div style="padding:10px 12px;background:#F8FAFC;border-left:4px solid #0F766E;border-radius:6px;margin-bottom:14px;">
            <div style="font-size:11px;font-weight:800;color:#0F766E;text-transform:uppercase;">Primary Radiological Impression</div>
            <div style="margin-top:4px;font-size:13.5px;font-weight:700;color:#0F172A;">${esc(result.impression)}</div>
            $diffHtml
          </div>

          <div style="font-size:12px;font-weight:800;letter-spacing:0.6px;color:#0F766E;text-transform:uppercase;margin-bottom:6px;">Systematic Region-by-Region Findings</div>
          <table style="width:100%;border-collapse:collapse;font-size:12.5px;border:1px solid #E2E8F0;">
            <thead>
              <tr style="background:#F1F5F9;text-align:left;">
                <th style="padding:7px 10px;border-bottom:1px solid #CBD5E1;">Structure / Zone</th>
                <th style="padding:7px 10px;border-bottom:1px solid #CBD5E1;">Status</th>
                <th style="padding:7px 10px;border-bottom:1px solid #CBD5E1;">Observation</th>
              </tr>
            </thead>
            <tbody>
              $findingsRows
            </tbody>
          </table>

          $nextStepsHtml
          $hindiHtml

          <div style="margin-top:18px;padding:8px 10px;background:#FFFBEB;border:1px solid #FDE68A;border-radius:6px;font-size:11px;color:#78350F;">
            <strong>Clinical Decision-Support Notice:</strong> ${esc(result.clinicalDisclaimer)}
          </div>
        </body>
        </html>
        """.trimIndent()
    }
}

package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.ClinicProfile
import com.example.data.model.PrescriptionRecord
import com.example.ui.components.findMatchingDietPreset
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object RxPrintHelper {

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun addDaysToIso(baseIso: String, days: Int): String {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val baseDate = try {
            if (baseIso.isNotBlank()) parser.parse(baseIso) else null
        } catch (_: Exception) {
            null
        } ?: Date()
        val cal = Calendar.getInstance().apply {
            time = baseDate
            add(Calendar.DAY_OF_YEAR, days)
        }
        return parser.format(cal.time)
    }

    fun formatDisplayDate(isoDate: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US)
            val parsed = parser.parse(isoDate)
            if (parsed != null) formatter.format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun printPrescriptionA4(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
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
                    val safeName = record.rxId.replace(Regex("[^A-Za-z0-9_-]"), "_")
                    val jobName = "MediRx_${safeName}_${record.patientName.take(20)}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildA4PrescriptionHtml(clinic, record)
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch print preview.")
        }
    }

    fun buildWhatsAppRxSummary(
        clinic: ClinicProfile,
        record: PrescriptionRecord,
    ): String = buildString {
        appendLine("*${clinic.clinicName}*")
        append(clinic.doctorName)
        if (clinic.qualification.isNotBlank()) append(" (${clinic.qualification})")
        appendLine()
        if (clinic.contactNumber.isNotBlank()) appendLine("Tel: ${clinic.contactNumber}")
        appendLine("------------------------")
        appendLine("*Rx ID:* ${record.rxId}  |  *Date:* ${formatDisplayDate(record.dateIso)}")
        appendLine("*Patient:* ${record.patientName} (${record.formattedAge}, ${record.gender.label})")
        val vitals = buildList {
            if (record.bloodPressure.isNotBlank()) add("BP: ${record.bloodPressure}")
            if (record.weight.isNotBlank()) add("Wt: ${record.weight}")
            if (record.pulse.isNotBlank()) add("Pulse: ${record.pulse}")
            if (record.spo2.isNotBlank()) add("SpO2: ${record.spo2}")
        }
        if (vitals.isNotEmpty()) appendLine("*Vitals:* ${vitals.joinToString(" | ")}")
        if (record.diagnosis.isNotBlank()) {
            appendLine()
            appendLine("*Diagnosis / Complaints:*")
            appendLine(record.diagnosis)
        }
        if (record.labTests.isNotEmpty()) {
            appendLine()
            appendLine("*🔬 Advised Investigations / Lab Tests:*")
            appendLine(record.labTests.joinToString(", "))
        }
        appendLine()
        appendLine("*℞ Prescribed Medicines:*")
        if (record.medicines.isEmpty()) {
            appendLine("  (No medicines listed)")
        } else {
            record.medicines.forEachIndexed { index, med ->
                val details = listOf(med.doseFrequency, med.timingInstructions, med.duration)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                val visualLine = MedicineVisualSchedule.parse(med).toWhatsAppLine()
                appendLine("${index + 1}. *${med.name}*")
                if (details.isNotBlank()) appendLine("   $details")
                if (visualLine.isNotBlank()) appendLine("   $visualLine")
                if (med.hindiInstruction.isNotBlank()) appendLine("   _${med.hindiInstruction.trim()}_")
            }
        }
        val matchedDiet = findMatchingDietPreset(record.diagnosis)
        if (matchedDiet != null) {
            appendLine()
            appendLine("*🥗 आहार एवं दिनचर्या सलाह (${matchedDiet.conditionHindi}):*")
            appendLine("🟢 *क्या खाएं:* ${matchedDiet.foodsToEat}")
            appendLine("🔴 *परहेज (क्या न खाएं):* ${matchedDiet.foodsToAvoid}")
            appendLine("🏃 *दिनचर्या:* ${matchedDiet.lifestyleAdvice}")
        }
        if (record.followUpDateIso.isNotBlank()) {
            appendLine()
            appendLine("*Next Follow-up Visit:* ${formatDisplayDate(record.followUpDateIso)}")
        }
    }.trimEnd()

    fun buildWhatsAppShareUrl(phone: String, message: String): String {
        val encodedText = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
        val digits = phone.replace(Regex("\\D"), "")
        val targetPhone = when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.substring(1)}"
            digits.length >= 11 -> digits
            else -> ""
        }
        return if (targetPhone.isNotEmpty()) {
            "https://wa.me/$targetPhone?text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }
    }

    fun openWhatsAppRxShare(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        onError: (String) -> Unit = {},
    ) {
        try {
            val summary = buildWhatsAppRxSummary(clinic, record)
            val url = buildWhatsAppShareUrl(record.phone, summary)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to open WhatsApp share link.")
        }
    }

    fun openWhatsAppFollowUpReminder(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
        onError: (String) -> Unit = {},
    ) {
        try {
            val message = buildString {
                appendLine("Hello *${record.patientName}*,")
                appendLine()
                appendLine("This is a gentle follow-up reminder regarding your visit to *${clinic.clinicName}* (Dr. ${clinic.doctorName}).")
                if (record.followUpDateIso.isNotBlank()) {
                    appendLine("Your scheduled follow-up / next visit date is *${formatDisplayDate(record.followUpDateIso)}*.")
                }
                appendLine()
                appendLine("Please feel free to visit the clinic or contact us at ${clinic.contactNumber.ifBlank { "the clinic" }} if you have any questions.")
                appendLine()
                appendLine("Regards,")
                appendLine("*${clinic.clinicName}*")
            }.trim()

            val url = buildWhatsAppShareUrl(record.phone, message)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to open WhatsApp.")
        }
    }

    fun sharePrescriptionSummary(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
    ) {
        val text = buildWhatsAppRxSummary(clinic, record).replace("*", "").replace("_", "")
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Prescription ${record.rxId} - ${record.patientName}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Prescription"))
    }

    fun buildA4PrescriptionHtml(clinic: ClinicProfile, record: PrescriptionRecord): String {
        val vitalsCells = listOf(
            "BP" to record.bloodPressure.ifBlank { "—" },
            "Weight" to record.weight.ifBlank { "—" },
            "Pulse" to record.pulse.ifBlank { "—" },
            "SpO2" to record.spo2.ifBlank { "—" },
        ).joinToString("") { (label, value) ->
            """
            <div class="vital-box">
              <div class="vital-label">${escapeHtml(label)}</div>
              <div class="vital-val">${escapeHtml(value)}</div>
            </div>
            """.trimIndent()
        }

        val medicineRows = if (record.medicines.isEmpty()) {
            """<tr><td colspan="5" style="text-align:center;color:#64748b;padding:18px;">No medicines prescribed</td></tr>"""
        } else {
            record.medicines.mapIndexed { idx, med ->
                val visualHtml = MedicineVisualSchedule.parse(med).toA4Html()
                val hindiHtml = if (med.hindiInstruction.isNotBlank()) {
                    """<div class="drug-hindi">${escapeHtml(med.hindiInstruction)}</div>"""
                } else ""
                """
                <tr>
                  <td class="col-num">${idx + 1}</td>
                  <td class="col-drug">
                    <div>${escapeHtml(med.name)}</div>
                    $visualHtml
                    $hindiHtml
                  </td>
                  <td class="col-dose">${escapeHtml(med.doseFrequency.ifBlank { "—" })}</td>
                  <td class="col-timing">${escapeHtml(med.timingInstructions.ifBlank { "—" })}</td>
                  <td class="col-days">${escapeHtml(med.duration.ifBlank { "—" })}</td>
                </tr>
                """.trimIndent()
            }.joinToString("\n")
        }

        val diagnosisBlock = if (record.diagnosis.isNotBlank()) {
            """
            <div class="diagnosis-card">
              <div class="section-label">DIAGNOSIS / CHIEF COMPLAINTS</div>
              <div class="diagnosis-text">${escapeHtml(record.diagnosis).replace("\n", "<br/>")}</div>
            </div>
            """.trimIndent()
        } else ""

        val labTestsBlock = if (record.labTests.isNotEmpty()) {
            val pills = record.labTests.joinToString("") { test ->
                """<span class="lab-pill">${escapeHtml(test)}</span>"""
            }
            """
            <div class="labs-card">
              <div class="section-label">ADVISED INVESTIGATIONS / LAB TESTS</div>
              <div class="labs-list">$pills</div>
            </div>
            """.trimIndent()
        } else ""

        val headerHtml = if (clinic.hideHeaderOnPrint) {
            """<div style="height: 36mm;"></div>"""
        } else {
            """
            <div class="header">
              <div>
                <div class="clinic-name">${escapeHtml(clinic.clinicName)}</div>
                <div class="clinic-meta">${escapeHtml(clinic.address)}</div>
                <div class="clinic-meta">Contact: ${escapeHtml(clinic.contactNumber)}</div>
              </div>
              <div class="doc-block">
                <div class="doc-name">${escapeHtml(clinic.doctorName)}</div>
                <div class="doc-qual">${escapeHtml(clinic.qualification)}</div>
                <div class="doc-reg">${escapeHtml(clinic.registrationNo)}</div>
              </div>
            </div>
            """.trimIndent()
        }

        val matchedDiet = findMatchingDietPreset(record.diagnosis)
        val dietAdviceHtml = if (matchedDiet != null) {
            """
            <div style="background:#f0fdf4; border:1px solid #86efac; border-left:4px solid #16a34a; border-radius:6px; padding:10px 14px; margin-bottom:14px; font-size:12px; line-height:1.6; font-family:'Noto Sans Devanagari', 'Nirmala UI', 'Mangal', sans-serif;">
              <div style="font-size:11.5px; font-weight:700; color:#166534; margin-bottom:5px;">
                🥗 आहार एवं दिनचर्या सलाह (डाइट चार्ट) &middot; ${escapeHtml(matchedDiet.conditionHindi)}
              </div>
              <div style="color:#14532d; margin-bottom:4px;"><strong>🟢 क्या खाएं:</strong> ${escapeHtml(matchedDiet.foodsToEat)}</div>
              <div style="color:#991b1b; margin-bottom:4px;"><strong>🔴 परहेज (क्या न खाएं):</strong> ${escapeHtml(matchedDiet.foodsToAvoid)}</div>
              <div style="color:#1e3a8a;"><strong>🏃 दिनचर्या:</strong> ${escapeHtml(matchedDiet.lifestyleAdvice)}</div>
            </div>
            """.trimIndent()
        } else ""

        val followUpHtml = if (record.followUpDateIso.isNotBlank()) {
            """
            <div class="followup-banner">
              <span class="followup-label">NEXT VISIT / FOLLOW-UP DATE:</span>
              <span class="followup-date">${escapeHtml(formatDisplayDate(record.followUpDateIso))}</span>
            </div>
            """.trimIndent()
        } else ""

        val footerHtml = if (clinic.hideFooterOnPrint) {
            ""
        } else {
            """
            <div class="footer">
              <div class="footer-note">
                Generated digitally via MediRx Pro.<br/>
                Please bring this prescription on your next follow-up visit.
              </div>
              <div class="sig-block">
                <div class="sig-line">${escapeHtml(clinic.doctorName)}</div>
                <div class="sig-sub">${escapeHtml(clinic.qualification)}</div>
                <div class="sig-sub">${escapeHtml(clinic.registrationNo)}</div>
              </div>
            </div>
            """.trimIndent()
        }

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <style>
            @page { size: A4; margin: 14mm; }
            @media print {
              body { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
            }
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
              color: #0f2020;
              background: #ffffff;
              padding: 18px 22px;
              line-height: 1.45;
            }
            .header {
              display: flex;
              justify-content: space-between;
              align-items: flex-start;
              border-bottom: 3px solid #0b5e5b;
              padding-bottom: 14px;
              margin-bottom: 16px;
            }
            .clinic-name {
              font-family: Georgia, "Times New Roman", serif;
              font-size: 24px;
              font-weight: 700;
              color: #0b5e5b;
              letter-spacing: -0.3px;
            }
            .clinic-meta {
              font-size: 11.5px;
              color: #475569;
              margin-top: 4px;
            }
            .doc-block { text-align: right; }
            .doc-name {
              font-size: 16px;
              font-weight: 700;
              color: #0f2020;
            }
            .doc-qual {
              font-size: 12px;
              color: #0b5e5b;
              font-weight: 600;
              margin-top: 2px;
            }
            .doc-reg {
              font-size: 11px;
              color: #64748b;
              margin-top: 2px;
            }
            .rx-meta-bar {
              display: flex;
              justify-content: space-between;
              background: #f3f7f7;
              border: 1px solid #d0dfdf;
              border-radius: 6px;
              padding: 10px 14px;
              margin-bottom: 14px;
              font-size: 12.5px;
            }
            .rx-id {
              font-family: "Courier New", monospace;
              font-weight: 700;
              color: #0b5e5b;
              font-size: 13px;
            }
            .patient-grid {
              display: grid;
              grid-template-columns: 2fr 1fr 1fr;
              gap: 8px 16px;
              margin-bottom: 14px;
              font-size: 12.5px;
            }
            .field-label {
              font-size: 10px;
              text-transform: uppercase;
              letter-spacing: 0.6px;
              color: #64748b;
              font-weight: 600;
            }
            .field-val {
              font-weight: 600;
              color: #0f2020;
              margin-top: 2px;
            }
            .vitals-row {
              display: grid;
              grid-template-columns: repeat(4, 1fr);
              gap: 8px;
              margin-bottom: 16px;
            }
            .vital-box {
              border: 1px solid #d0dfdf;
              border-radius: 6px;
              padding: 7px 10px;
              background: #f9fbfb;
            }
            .vital-label {
              font-size: 9.5px;
              text-transform: uppercase;
              color: #4b6262;
              font-weight: 700;
              letter-spacing: 0.5px;
            }
            .vital-val {
              font-family: "Courier New", monospace;
              font-size: 13px;
              font-weight: 700;
              color: #0f2020;
              margin-top: 2px;
            }
            .diagnosis-card {
              border-left: 3px solid #0b5e5b;
              background: #f8fafa;
              padding: 10px 14px;
              margin-bottom: 18px;
              border-radius: 0 6px 6px 0;
            }
            .section-label {
              font-size: 10px;
              text-transform: uppercase;
              letter-spacing: 0.8px;
              color: #0b5e5b;
              font-weight: 700;
              margin-bottom: 4px;
            }
            .diagnosis-text { font-size: 12.5px; color: #1e293b; }
            .labs-card {
              border: 1px solid #cbd5e1;
              border-left: 3px solid #0284c7;
              background: #f8fafc;
              padding: 10px 14px;
              margin-bottom: 18px;
              border-radius: 6px;
            }
            .labs-list {
              display: flex;
              flex-wrap: wrap;
              gap: 6px;
              margin-top: 6px;
            }
            .lab-pill {
              display: inline-block;
              font-size: 11.5px;
              font-weight: 600;
              color: #0c4a6e;
              background: #e0f2fe;
              border: 1px solid #bae6fd;
              border-radius: 5px;
              padding: 2px 8px;
            }
            .rx-heading {
              display: flex;
              align-items: baseline;
              gap: 8px;
              margin-bottom: 8px;
            }
            .rx-symbol {
              font-family: Georgia, "Times New Roman", serif;
              font-size: 32px;
              font-weight: 700;
              color: #0b5e5b;
              line-height: 1;
            }
            .rx-title {
              font-size: 12px;
              text-transform: uppercase;
              letter-spacing: 1px;
              color: #4b6262;
              font-weight: 700;
            }
            table {
              width: 100%;
              border-collapse: collapse;
              margin-bottom: 36px;
              font-size: 12.5px;
            }
            th {
              background: #0b5e5b;
              color: #ffffff;
              text-align: left;
              padding: 9px 10px;
              font-size: 11px;
              text-transform: uppercase;
              letter-spacing: 0.5px;
            }
            td {
              padding: 10px;
              border-bottom: 1px solid #e2ecec;
              vertical-align: top;
            }
            tr:nth-child(even) td { background: #fafcfc; }
            .col-num { width: 32px; color: #64748b; font-weight: 700; }
            .col-drug { font-weight: 700; color: #0f2020; }
            .drug-hindi { font-size: 11px; font-weight: 500; color: #0b5e5b; margin-top: 3px; }
            .vis-schedule-row { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 4px; }
            .vis-pill { display: inline-block; font-size: 10px; font-weight: 700; padding: 2px 6px; border-radius: 999px; border: 1px solid #cbd5e1; line-height: 1.25; }
            .vis-morn { background: #fef3c7; border-color: #f59e0b; color: #92400e; }
            .vis-aft { background: #ffedd5; border-color: #fb923c; color: #9a3412; }
            .vis-night { background: #e0e7ff; border-color: #6366f1; color: #312e81; }
            .vis-sos { background: #fee2e2; border-color: #ef4444; color: #991b1b; }
            .vis-meal { background: #f1f5f9; border-color: #94a3b8; color: #334155; }
            .col-dose { font-family: "Courier New", monospace; font-weight: 600; color: #0b5e5b; }
            .followup-banner {
              display: flex;
              align-items: center;
              justify-content: space-between;
              background: #f0fdfa;
              border: 1px solid #99f6e4;
              border-left: 4px solid #0b5e5b;
              border-radius: 6px;
              padding: 9px 14px;
              margin-top: 12px;
              margin-bottom: 12px;
            }
            .followup-label { font-size: 10.5px; font-weight: 700; color: #0b5e5b; letter-spacing: 0.5px; }
            .followup-date { font-size: 13px; font-weight: 700; color: #0f2020; }
            .footer {
              margin-top: 32px;
              display: flex;
              justify-content: space-between;
              align-items: flex-end;
              border-top: 1px solid #d0dfdf;
              padding-top: 16px;
            }
            .footer-note { font-size: 10.5px; color: #64748b; max-width: 55%; }
            .sig-block { text-align: right; min-width: 180px; }
            .sig-line {
              border-top: 1.5px solid #0f2020;
              margin-bottom: 6px;
              padding-top: 6px;
              font-size: 12.5px;
              font-weight: 700;
            }
            .sig-sub { font-size: 10.5px; color: #4b6262; }
          </style>
        </head>
        <body>
          $headerHtml

          <div class="rx-meta-bar">
            <div><span class="field-label">Prescription ID: </span><span class="rx-id">${escapeHtml(record.rxId)}</span></div>
            <div><span class="field-label">Date: </span><strong>${escapeHtml(formatDisplayDate(record.dateIso))}</strong></div>
          </div>

          <div class="patient-grid">
            <div>
              <div class="field-label">Patient Name</div>
              <div class="field-val">${escapeHtml(record.patientName)}</div>
            </div>
            <div>
              <div class="field-label">Age / Gender</div>
              <div class="field-val">${escapeHtml(record.formattedAge)} / ${escapeHtml(record.gender.label)}</div>
            </div>
            <div>
              <div class="field-label">Phone</div>
              <div class="field-val">${escapeHtml(record.phone.ifBlank { "—" })}</div>
            </div>
            ${if (record.address.isNotBlank()) """
            <div style="grid-column: span 3;">
              <div class="field-label">Address</div>
              <div class="field-val">${escapeHtml(record.address)}</div>
            </div>
            """ else ""}
          </div>

          <div class="vitals-row">
            $vitalsCells
          </div>

          $diagnosisBlock
          $labTestsBlock

          <div class="rx-heading">
            <span class="rx-symbol">&#8478;</span>
            <span class="rx-title">Prescribed Medicines</span>
          </div>

          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Medicine Name</th>
                <th>Dose / Frequency</th>
                <th>Timing / Instructions</th>
                <th>Duration</th>
              </tr>
            </thead>
            <tbody>
              $medicineRows
            </tbody>
          </table>

          $dietAdviceHtml
          $followUpHtml
          $footerHtml
        </body>
        </html>
        """.trimIndent()
    }

    fun printPrescriptionThermal80mm(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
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
                    val safeName = record.rxId.replace(Regex("[^A-Za-z0-9_-]"), "_")
                    val jobName = "MediRx_Thermal_${safeName}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val thermalSize = PrintAttributes.MediaSize("thermal_80mm", "80mm Thermal Receipt", 3150, 11690)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(thermalSize)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildThermalReceiptHtml(clinic, record)
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch thermal print.")
        }
    }

    private fun formatDoctorDisplay(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("dr.", ignoreCase = true) || trimmed.startsWith("dr ", ignoreCase = true)) {
            trimmed
        } else {
            "Dr. $trimmed"
        }
    }

    private fun buildThermalReceiptHtml(clinic: ClinicProfile, record: PrescriptionRecord): String {
        val medsList = record.medicines.mapIndexed { idx, m ->
            val details = listOf(m.doseFrequency, m.timingInstructions, m.duration).filter { it.isNotBlank() }.joinToString(" • ")
            """
            <div style="margin-top: 4px;"><strong>${idx + 1}. ${escapeHtml(m.name)}</strong></div>
            ${if (details.isNotBlank()) "<div style=\"font-size: 10px; margin-left: 10px;\">${escapeHtml(details)}</div>" else ""}
            ${if (m.hindiInstruction.isNotBlank()) "<div style=\"font-size: 10px; margin-left: 10px; font-style: italic;\">${escapeHtml(m.hindiInstruction)}</div>" else ""}
            """.trimIndent()
        }.joinToString("\n")

        val docDisplay = formatDoctorDisplay(clinic.doctorName)
        val docLine = if (docDisplay.isNotBlank()) {
            if (clinic.qualification.isNotBlank()) "$docDisplay (${clinic.qualification})" else docDisplay
        } else ""
        val headerHtml = if (clinic.hideHeaderOnPrint) {
            ""
        } else {
            """
            <div class="center bold" style="font-size: 14px;">${escapeHtml(clinic.clinicName)}</div>
            ${if (docLine.isNotBlank()) "<div class=\"center\">${escapeHtml(docLine)}</div>" else ""}
            ${if (clinic.address.isNotBlank()) "<div class=\"center\" style=\"font-size: 10px;\">${escapeHtml(clinic.address)}</div>" else ""}
            ${if (clinic.contactNumber.isNotBlank()) "<div class=\"center\" style=\"font-size: 10px;\">Tel: ${escapeHtml(clinic.contactNumber)}</div>" else ""}
            <div class="line"></div>
            """.trimIndent()
        }
        val footerHtml = if (clinic.hideFooterOnPrint) {
            ""
        } else {
            """
            <div class="line"></div>
            <div class="center" style="font-size: 10px;">Thank You • Get Well Soon!</div>
            """.trimIndent()
        }

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <style>
            body { font-family: 'Noto Sans Devanagari', 'Nirmala UI', 'Mangal', 'Courier New', monospace; font-size: 12px; width: 72mm; margin: 0; padding: 4mm; color: #000; background: #fff; }
            .center { text-align: center; }
            .bold { font-weight: bold; }
            .line { border-bottom: 1px dashed #000; margin: 6px 0; }
          </style>
        </head>
        <body>
          $headerHtml
          <div><strong>Rx ID:</strong> ${escapeHtml(record.rxId)} &nbsp;&nbsp; <strong>Date:</strong> ${formatDisplayDate(record.dateIso)}</div>
          <div><strong>Patient:</strong> ${escapeHtml(record.patientName)} (${escapeHtml(record.formattedAge)}, ${record.gender.label})</div>
          ${if (record.phone.isNotBlank()) "<div><strong>Phone:</strong> ${escapeHtml(record.phone)}</div>" else ""}
          ${if (record.bloodPressure.isNotBlank() || record.weight.isNotBlank()) "<div><strong>Vitals:</strong> BP: ${escapeHtml(record.bloodPressure.ifBlank { "—" })} | Wt: ${escapeHtml(record.weight.ifBlank { "—" })}</div>" else ""}
          <div class="line"></div>
          ${if (record.diagnosis.isNotBlank()) "<div><strong>Diagnosis:</strong> ${escapeHtml(record.diagnosis)}</div><div class=\"line\"></div>" else ""}
          <div class="bold">PRESCRIBED MEDICINES:</div>
          ${if (record.medicines.isEmpty()) "<div>No medicines prescribed.</div>" else medsList}
          ${if (record.labTests.isNotEmpty()) "<div class=\"line\"></div><div><strong>Advised Labs:</strong> ${escapeHtml(record.labTests.joinToString(", "))}</div>" else ""}
          ${if (record.followUpDateIso.isNotBlank()) "<div class=\"line\"></div><div class=\"center\"><strong>Follow-up:</strong> ${formatDisplayDate(record.followUpDateIso)}</div>" else ""}
          $footerHtml
        </body>
        </html>
        """.trimIndent()
    }

    fun printPrescriptionThermal58mm(
        context: Context,
        clinic: ClinicProfile,
        record: PrescriptionRecord,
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
                    val safeName = record.rxId.replace(Regex("[^A-Za-z0-9_-]"), "_")
                    val jobName = "MediRx_Thermal58_${safeName}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val thermalSize = PrintAttributes.MediaSize("thermal_58mm", "58mm (2-Inch) Thermal Receipt", 2000, 11690)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(thermalSize)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildThermal58mmReceiptHtml(clinic, record)
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch 58mm thermal print.")
        }
    }

    private fun buildThermal58mmReceiptHtml(clinic: ClinicProfile, record: PrescriptionRecord): String {
        val medsList = record.medicines.mapIndexed { idx, m ->
            val details = listOf(m.doseFrequency, m.timingInstructions, m.duration).filter { it.isNotBlank() }.joinToString(" • ")
            """
            <div style="margin-top: 3px;"><strong>${idx + 1}. ${escapeHtml(m.name)}</strong></div>
            ${if (details.isNotBlank()) "<div style=\"font-size: 9.5px; margin-left: 8px;\">${escapeHtml(details)}</div>" else ""}
            ${if (m.hindiInstruction.isNotBlank()) "<div style=\"font-size: 9.5px; margin-left: 8px; font-style: italic;\">${escapeHtml(m.hindiInstruction)}</div>" else ""}
            """.trimIndent()
        }.joinToString("\n")

        val docDisplay = formatDoctorDisplay(clinic.doctorName)
        val headerHtml = if (clinic.hideHeaderOnPrint) {
            ""
        } else {
            """
            <div class="center bold" style="font-size: 13px;">${escapeHtml(clinic.clinicName)}</div>
            ${if (docDisplay.isNotBlank()) "<div class=\"center\" style=\"font-size: 10px;\">${escapeHtml(docDisplay)}</div>" else ""}
            ${if (clinic.qualification.isNotBlank()) "<div class=\"center\" style=\"font-size: 9px;\">${escapeHtml(clinic.qualification)}</div>" else ""}
            ${if (clinic.address.isNotBlank()) "<div class=\"center\" style=\"font-size: 9px;\">${escapeHtml(clinic.address)}</div>" else ""}
            ${if (clinic.contactNumber.isNotBlank()) "<div class=\"center\" style=\"font-size: 9px;\">Tel: ${escapeHtml(clinic.contactNumber)}</div>" else ""}
            <div class="line"></div>
            """.trimIndent()
        }
        val footerHtml = if (clinic.hideFooterOnPrint) {
            ""
        } else {
            """
            <div class="line"></div>
            <div class="center" style="font-size: 9px;">Thank You • Get Well Soon!</div>
            """.trimIndent()
        }

        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <style>
            body { font-family: 'Noto Sans Devanagari', 'Nirmala UI', 'Mangal', 'Courier New', monospace; font-size: 11px; width: 48mm; margin: 0; padding: 2mm; color: #000; background: #fff; }
            .center { text-align: center; }
            .bold { font-weight: bold; }
            .line { border-bottom: 1px dashed #000; margin: 4px 0; }
          </style>
        </head>
        <body>
          $headerHtml
          <div><strong>Rx:</strong> ${escapeHtml(record.rxId)} | <strong>Dt:</strong> ${formatDisplayDate(record.dateIso)}</div>
          <div><strong>Pt:</strong> ${escapeHtml(record.patientName)} (${escapeHtml(record.formattedAge)}, ${record.gender.label})</div>
          ${if (record.phone.isNotBlank()) "<div><strong>Ph:</strong> ${escapeHtml(record.phone)}</div>" else ""}
          ${if (record.bloodPressure.isNotBlank() || record.weight.isNotBlank()) "<div><strong>Vit:</strong> BP: ${escapeHtml(record.bloodPressure.ifBlank { "—" })} | Wt: ${escapeHtml(record.weight.ifBlank { "—" })}</div>" else ""}
          <div class="line"></div>
          ${if (record.diagnosis.isNotBlank()) "<div><strong>Diag:</strong> ${escapeHtml(record.diagnosis)}</div><div class=\"line\"></div>" else ""}
          <div class="bold">MEDICINES:</div>
          ${if (record.medicines.isEmpty()) "<div>No medicines.</div>" else medsList}
          ${if (record.labTests.isNotEmpty()) "<div class=\"line\"></div><div><strong>Labs:</strong> ${escapeHtml(record.labTests.joinToString(", "))}</div>" else ""}
          ${if (record.followUpDateIso.isNotBlank()) "<div class=\"line\"></div><div class=\"center\"><strong>Follow-up:</strong> ${formatDisplayDate(record.followUpDateIso)}</div>" else ""}
          $footerHtml
        </body>
        </html>
        """.trimIndent()
    }

    fun printMedicalCertificate(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        ageGender: String,
        fromDate: String,
        toDate: String,
        diagnosis: String,
        fitDate: String,
        onError: (String) -> Unit = {},
    ) {
        try {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
                override fun onPageFinished(view: WebView, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager == null) {
                        onError("Print service is unavailable.")
                        return
                    }
                    val jobName = "Medical_Certificate_${patientName.take(15)}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildMedicalCertificateHtml(clinic, patientName, ageGender, fromDate, toDate, diagnosis, fitDate)
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch medical certificate print.")
        }
    }

    private fun buildMedicalCertificateHtml(
        clinic: ClinicProfile,
        patientName: String,
        ageGender: String,
        fromDate: String,
        toDate: String,
        diagnosis: String,
        fitDate: String,
    ): String {
        return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <style>
            body { font-family: 'Plus Jakarta Sans', Arial, sans-serif; margin: 0; padding: 20mm; color: #0f2020; background: #fff; }
            .header { text-align: center; border-bottom: 2px solid #0b5e5b; padding-bottom: 12px; margin-bottom: 20px; }
            .title { font-size: 22px; font-weight: bold; color: #074341; text-transform: uppercase; letter-spacing: 1px; margin-top: 10px; }
            .subtitle { font-size: 14px; color: #555; }
            .content { font-size: 15px; line-height: 1.8; margin-top: 30px; }
            .bold { font-weight: bold; }
            .footer { margin-top: 60px; display: flex; justify-content: space-between; align-items: flex-end; }
            .sig-box { text-align: right; }
          </style>
        </head>
        <body>
          <div class="header">
            <div class="subtitle bold" style="font-size: 18px; color: #0b5e5b;">${escapeHtml(clinic.clinicName)}</div>
            <div class="subtitle">Dr. ${escapeHtml(clinic.doctorName)} &middot; ${escapeHtml(clinic.qualification)}</div>
            <div class="subtitle" style="font-size: 11px;">${escapeHtml(clinic.address)} | Tel: ${escapeHtml(clinic.contactNumber)}</div>
            <div class="title">Medical Fitness &amp; Leave Certificate</div>
          </div>
          <div class="content">
            <p>This is to certify that Mr./Ms. <strong>${escapeHtml(patientName)}</strong> (${escapeHtml(ageGender)}), residing at clinic records, has been under my medical observation / treatment.</p>
            <p>Diagnosis / Illness: <strong>${escapeHtml(diagnosis.ifBlank { "General Debility / Viral Illness" })}</strong>.</p>
            <p>In my medical opinion, the patient required medical rest and was unfit for duty / attendance from <strong>${formatDisplayDate(fromDate)}</strong> to <strong>${formatDisplayDate(toDate)}</strong>.</p>
            <p>The patient has recovered satisfactorily and is now <strong style="color: #0b5e5b;">fit to resume normal duties / school</strong> with effect from <strong>${formatDisplayDate(fitDate)}</strong>.</p>
          </div>
          <div class="footer">
            <div>
              <p style="font-size: 12px; color: #666;">Date: ${formatDisplayDate(todayIso())}</p>
              <p style="font-size: 12px; color: #666;">Place: Clinic Premises</p>
            </div>
            <div class="sig-box">
              <div style="height: 45px;"></div>
              <div style="border-top: 1px solid #333; width: 200px; padding-top: 4px; font-weight: bold;">Dr. ${escapeHtml(clinic.doctorName)}</div>
              <div style="font-size: 11px; color: #555;">${escapeHtml(clinic.registrationNo)}</div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    fun printDietChart(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        condition: String,
        foodsToEat: String,
        foodsToAvoid: String,
        lifestyleAdvice: String,
        onError: (String) -> Unit = {},
    ) {
        try {
            val webView = WebView(context)
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
                override fun onPageFinished(view: WebView, url: String?) {
                    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    if (printManager == null) {
                        onError("Print service is unavailable.")
                        return
                    }
                    val jobName = "Diet_Chart_${patientName.take(15)}"
                    val adapter = view.createPrintDocumentAdapter(jobName)
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }
            }
            val html = buildDietChartHtml(clinic, patientName, condition, foodsToEat, foodsToAvoid, lifestyleAdvice)
            webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch diet chart print.")
        }
    }

    fun shareDietChartOnWhatsApp(
        context: Context,
        clinic: ClinicProfile,
        patientName: String,
        condition: String,
        foodsToEat: String,
        foodsToAvoid: String,
        lifestyleAdvice: String,
        onError: (String) -> Unit = {},
    ) {
        try {
            val message = buildString {
                appendLine("🥗 *आहार एवं दिनचर्या सलाह चार्ट (डाइट प्लान)*")
                appendLine("*${clinic.clinicName}* (Dr. ${clinic.doctorName})")
                appendLine("मरीज़ का नाम: *${patientName}*")
                appendLine("समस्या: *${condition}*")
                appendLine("------------------------")
                appendLine("🟢 *क्या खाएं (अनुशंसित आहार):*")
                appendLine(foodsToEat)
                appendLine()
                appendLine("🔴 *क्या न खाएं (सख्त परहेज):*")
                appendLine(foodsToAvoid)
                appendLine()
                appendLine("🏃 *दिनचर्या एवं व्यायाम:*")
                appendLine(lifestyleAdvice)
                appendLine("------------------------")
                appendLine("जल्द स्वस्थ हों!")
                if (clinic.contactNumber.isNotBlank()) appendLine("संपर्क: ${clinic.contactNumber}")
            }.trim()

            val url = buildWhatsAppShareUrl("", message)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to open WhatsApp.")
        }
    }

    private fun buildDietChartHtml(
        clinic: ClinicProfile,
        patientName: String,
        condition: String,
        foodsToEat: String,
        foodsToAvoid: String,
        lifestyleAdvice: String,
    ): String {
        return """
        <!DOCTYPE html>
        <html lang="hi">
        <head>
          <meta charset="utf-8">
          <style>
            @page { size: A4; margin: 14mm; }
            @media print {
              body { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
            }
            body { font-family: 'Noto Sans Devanagari', 'Nirmala UI', 'Mangal', 'Plus Jakarta Sans', Arial, sans-serif; margin: 0; padding: 14mm; color: #0f2020; background: #fff; }
            .header { text-align: center; border-bottom: 2px solid #0b5e5b; padding-bottom: 12px; margin-bottom: 20px; }
            .title { font-size: 21px; font-weight: bold; color: #074341; margin-top: 8px; }
            .badge { display: inline-block; background: #d4f1ec; color: #074341; padding: 5px 14px; border-radius: 6px; font-size: 13.5px; font-weight: bold; margin-top: 8px; }
            .patient-strip { display: flex; justify-content: space-between; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px 14px; margin-bottom: 18px; font-size: 13.5px; font-weight: bold; }
            .card { border-radius: 10px; padding: 14px 16px; margin-bottom: 14px; }
            .eat-card { background: #f0fdf4; border: 1.5px solid #86efac; color: #14532d; }
            .avoid-card { background: #fef2f2; border: 1.5px solid #fca5a5; color: #7f1d1d; }
            .lifestyle-card { background: #eff6ff; border: 1.5px solid #93c5fd; color: #1e3a8a; }
            .card-title { font-size: 15.5px; font-weight: bold; margin-bottom: 7px; display: flex; align-items: center; }
            .card-text { font-size: 14px; line-height: 1.75; }
            .footer { margin-top: 30px; display: flex; justify-content: space-between; align-items: flex-end; border-top: 1px solid #cbd5e1; padding-top: 14px; }
            .sig-box { text-align: right; }
          </style>
        </head>
        <body>
          <div class="header">
            <div style="font-size: 19px; font-weight: bold; color: #0b5e5b;">${escapeHtml(clinic.clinicName)}</div>
            <div style="font-size: 13px; color: #555;">Dr. ${escapeHtml(clinic.doctorName)} &middot; ${escapeHtml(clinic.qualification)}</div>
            <div style="font-size: 11px; color: #777;">${escapeHtml(clinic.address)} | संपर्क: ${escapeHtml(clinic.contactNumber)}</div>
            <div class="title">🥗 आहार एवं दिनचर्या सलाह चार्ट</div>
            <div class="badge">समस्या: ${escapeHtml(condition)}</div>
          </div>

          <div class="patient-strip">
            <span>मरीज़ का नाम: ${escapeHtml(patientName)}</span>
            <span>दिनांक: ${formatDisplayDate(todayIso())}</span>
          </div>

          <div class="card eat-card">
            <div class="card-title">&#128994; क्या खाएं (अनुशंसित आहार):</div>
            <div class="card-text">${escapeHtml(foodsToEat)}</div>
          </div>

          <div class="card avoid-card">
            <div class="card-title">&#128308; क्या न खाएं (सख्त परहेज):</div>
            <div class="card-text">${escapeHtml(foodsToAvoid)}</div>
          </div>

          <div class="card lifestyle-card">
            <div class="card-title">&#127939; दिनचर्या एवं व्यायाम सलाह:</div>
            <div class="card-text">${escapeHtml(lifestyleAdvice)}</div>
          </div>

          <div class="footer">
            <div style="font-size: 12px; color: #475569;">
              <p>जल्द स्वस्थ हों! बेहतर और तेज़ आराम के लिए नियमित रूप से इस सलाह का पालन करें।</p>
            </div>
            <div class="sig-box">
              <div style="font-weight: bold;">Dr. ${escapeHtml(clinic.doctorName)}</div>
              <div style="font-size: 11px; color: #64748b;">${escapeHtml(clinic.registrationNo)}</div>
            </div>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}

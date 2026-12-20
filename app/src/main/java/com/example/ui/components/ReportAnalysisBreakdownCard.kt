package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.ReportAnalysisResult
import com.example.data.ai.ReportProblemFinding
import com.example.data.ai.ReportSeverity
import com.example.data.model.ClinicProfile
import com.example.util.RxPrintHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportAnalysisBreakdownCard(
    result: ReportAnalysisResult,
    onAddFindingToRx: (ReportProblemFinding) -> Unit,
    onReapplyAllToRx: () -> Unit,
    modifier: Modifier = Modifier,
    clinicProfile: ClinicProfile = ClinicProfile(),
    patientPhoneFallback: String = "",
    onAttachSummaryToRx: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(true) }
    var isDoctorView by rememberSaveable { mutableStateOf(true) }
    var patientLang by rememberSaveable { mutableStateOf("hindi") } // "hindi" | "hinglish" | "english"
    var abnormalOnly by rememberSaveable { mutableStateOf(false) }
    var urgentFindingsOnly by rememberSaveable { mutableStateOf(false) }

    val effectiveFindings = if (result.problemFindings.isNotEmpty()) {
        result.problemFindings
    } else {
        result.complaints.map { c ->
            ReportProblemFinding(
                title = c.text,
                system = "Clinical Finding",
                measuredValue = c.duration,
                severity = ReportSeverity.MODERATE,
            )
        }
    }
    val abnormalFindings = effectiveFindings.filter { it.severity != ReportSeverity.NORMAL }
    val criticalCount = effectiveFindings.count { it.severity == ReportSeverity.CRITICAL }
    val highLowCount = effectiveFindings.count { it.severity == ReportSeverity.HIGH || it.severity == ReportSeverity.LOW }
    val borderlineCount = effectiveFindings.count { it.severity == ReportSeverity.MODERATE }
    val displayedFindings = if (urgentFindingsOnly) {
        effectiveFindings.filter {
            it.severity == ReportSeverity.CRITICAL ||
                it.severity == ReportSeverity.HIGH ||
                it.severity == ReportSeverity.LOW
        }
    } else {
        effectiveFindings
    }

    val isCritical = result.redFlags.isNotEmpty() ||
        result.overallStatus.contains("crit", ignoreCase = true) ||
        effectiveFindings.any { it.severity == ReportSeverity.CRITICAL } ||
        result.parameters.any { it.status == ReportSeverity.CRITICAL }
    val isHighAbn = !isCritical && (
        result.overallStatus.contains("high", ignoreCase = true) ||
            result.overallStatus.contains("urgent", ignoreCase = true) ||
            effectiveFindings.any { it.severity == ReportSeverity.HIGH || it.severity == ReportSeverity.LOW } ||
            result.parameters.any { it.status == ReportSeverity.HIGH || it.status == ReportSeverity.LOW }
        )
    val isAmber = !isCritical && !isHighAbn && (
        result.overallStatus.contains("border", ignoreCase = true) ||
            result.overallStatus.contains("mild", ignoreCase = true) ||
            result.overallStatus.contains("attention", ignoreCase = true) ||
            effectiveFindings.any { it.severity == ReportSeverity.MODERATE } ||
            result.parameters.any { it.status == ReportSeverity.MODERATE }
        )

    val pulseTransition = rememberInfiniteTransition(label = "critical_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "critical_pulse_alpha",
    )

    val (bannerBg, bannerFg, bannerAccent, bannerTitle) = when {
        isCritical -> QuadColor(
            bg = Color(0xFF7F1D1D).copy(alpha = pulseAlpha),
            fg = Color.White,
            accent = Color(0xFF991B1B),
            title = "Critical Alert — Immediate Medical Attention",
        )
        isHighAbn -> QuadColor(
            bg = Color(0xFFFEE2E2),
            fg = Color(0xFF991B1B),
            accent = Color(0xFFDC2626),
            title = "High / Abnormal — Needs Physician Review",
        )
        isAmber -> QuadColor(
            bg = Color(0xFFFEF3C7),
            fg = Color(0xFF92400E),
            accent = Color(0xFFD97706),
            title = "Mild / Borderline — Monitor & Lifestyle",
        )
        else -> QuadColor(
            bg = Color(0xFFD1FAE5),
            fg = Color(0xFF065F46),
            accent = Color(0xFF059669),
            title = "All Normal / Routine",
        )
    }

    val filteredParams = if (abnormalOnly) {
        result.parameters.filter { it.status != ReportSeverity.NORMAL }
    } else {
        result.parameters
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, bannerAccent.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("report_analysis_breakdown_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Color-Coded Risk Stratification Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bannerBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("report_risk_banner"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isCritical || isHighAbn) Icons.Filled.Warning else Icons.Filled.MedicalInformation,
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = bannerTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = bannerFg,
                            )
                            val meta = buildList {
                                if (result.patientName.isNotBlank()) add(result.patientName)
                                if (result.ageValue.isNotBlank()) add("${result.ageValue} ${result.ageUnit.label}")
                                if (result.patientName.isNotBlank() || result.ageValue.isNotBlank()) add(result.gender.label)
                                if (result.sampleDate.isNotBlank()) add("Sample: ${result.sampleDate}")
                            }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bannerFg.copy(alpha = 0.9f),
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("toggle_report_breakdown_button"),
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (expanded) "Collapse report details" else "Expand report details",
                            tint = bannerFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Dual View Switcher: Doctor Clinical View vs Patient Simple View
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = isDoctorView,
                            onClick = { isDoctorView = true },
                            label = { Text("Doctor Clinical View") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("doctor_view_chip"),
                        )
                        FilterChip(
                            selected = !isDoctorView,
                            onClick = { isDoctorView = false },
                            label = { Text("Patient Simple View") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("patient_view_chip"),
                        )
                    }

                    if (abnormalFindings.isNotEmpty() || result.detectedPanels.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_triage_summary_strip"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val summaryParts = buildList {
                                    if (abnormalFindings.isNotEmpty()) {
                                        add("${abnormalFindings.size} Problems Found")
                                    } else {
                                        add("No Critical Issues")
                                    }
                                    if (criticalCount > 0) add("$criticalCount Critical")
                                    if (highLowCount > 0) add("$highLowCount High/Low")
                                    if (borderlineCount > 0) add("$borderlineCount Borderline")
                                }.joinToString(" • ")
                                Text(
                                    text = summaryParts,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (result.detectedPanels.isNotEmpty()) {
                                    Text(
                                        text = "Panels: ${result.detectedPanels.joinToString(" • ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    if (result.redFlags.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Urgent Red Flag Alerts",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                result.redFlags.forEach { flag ->
                                    Text(
                                        text = "• $flag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }

                    if (!isDoctorView) {
                        // Patient Simple View with Hindi (Devanagari), Hinglish, English toggle
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("patient_simple_view_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Translate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Patient-Friendly Explanation",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    listOf(
                                        "hindi" to "हिन्दी (Hindi)",
                                        "hinglish" to "Hinglish",
                                        "english" to "English",
                                    ).forEach { (id, label) ->
                                        FilterChip(
                                            selected = patientLang == id,
                                            onClick = { patientLang = id },
                                            label = { Text(label) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("patient_lang_$id"),
                                        )
                                    }
                                }

                                val simpleMsg = when (patientLang) {
                                    "hindi" -> result.patientSimpleView.hindi.ifBlank { result.hindiOverview }
                                    "english" -> result.patientSimpleView.english.ifBlank { result.clinicalSummary }
                                    else -> result.patientSimpleView.hinglish.ifBlank { result.hindiOverview }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = simpleMsg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }

                                effectiveFindings.forEach { f ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = "${f.title} [${f.severity.label}]",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            )
                                            val exp = f.hindiExplanation.ifBlank { f.clinicalMeaning }
                                            if (exp.isNotBlank()) {
                                                Text(text = exp, style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (f.precautions.isNotBlank()) {
                                                Text(
                                                    text = "सावधानी / Precaution: ${f.precautions}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Doctor Clinical View: Patterns, Calculated Ratios, Parameter Table, Detailed Findings
                        if (result.clinicalPatterns.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Biotech,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Cross-Parameter Clinical Patterns",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                    result.clinicalPatterns.forEach { pat ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = pat.pattern,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (pat.evidence.isNotBlank()) {
                                                Text(
                                                    text = pat.evidence,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            if (pat.significance.isNotBlank()) {
                                                Text(
                                                    text = pat.significance,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (result.calculatedRatios.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Auto-Calculated Ratios & eGFR",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    result.calculatedRatios.forEach { ratio ->
                                        val (rBg, rFg, rBorder) = severityPalette(ratio.status)
                                        Surface(
                                            color = rBg.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, rBorder.copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = ratio.name,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    )
                                                    Text(
                                                        text = ratio.value,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                        color = rFg,
                                                    )
                                                }
                                                Text(
                                                    text = ratio.interpretation,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (result.parameters.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Structured Lab Parameters (${filteredParams.size}/${result.parameters.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilterChip(
                                        selected = abnormalOnly,
                                        onClick = { abnormalOnly = !abnormalOnly },
                                        label = { Text("Abnormal Only") },
                                        modifier = Modifier.height(48.dp),
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                        ) {
                                            Text("Test", Modifier.weight(1.4f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                            Text("Value", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                            Text("Ref Range", Modifier.weight(1.1f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                            Text("Status", Modifier.weight(0.8f), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                        }
                                        filteredParams.forEach { param ->
                                            val (pBg, pFg, _) = severityPalette(param.status)
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        if (param.status != ReportSeverity.NORMAL) pBg.copy(alpha = 0.35f)
                                                        else Color.Transparent
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = param.testName,
                                                    modifier = Modifier.weight(1.4f),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${param.observedValue} ${param.unit}".trim(),
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                )
                                                Text(
                                                    text = param.referenceRange.ifBlank { "—" },
                                                    modifier = Modifier.weight(1.1f),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Surface(
                                                    color = pBg,
                                                    shape = RoundedCornerShape(999.dp),
                                                    modifier = Modifier.weight(0.8f),
                                                ) {
                                                    Text(
                                                        text = param.status.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = pFg,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (effectiveFindings.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Problem-by-Problem Deep Analysis (${displayedFindings.size})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilterChip(
                                        selected = urgentFindingsOnly,
                                        onClick = { urgentFindingsOnly = !urgentFindingsOnly },
                                        label = { Text(if (urgentFindingsOnly) "Critical & High" else "All (${effectiveFindings.size})") },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("filter_urgent_findings_chip"),
                                    )
                                }
                                displayedFindings.forEachIndexed { idx, finding ->
                                    ProblemFindingCard(
                                        finding = finding,
                                        index = idx,
                                        onAddToRx = { onAddFindingToRx(finding) },
                                    )
                                }
                            }
                        }
                    }

                    // 4 Structured Breakdown Cards (Exhaustive — no truncation)
                    if (result.keyFindings.isNotEmpty()) {
                        BreakdownBulletSection(
                            title = "1. Key Findings Summary (${result.keyFindings.size})",
                            bullets = result.keyFindings,
                        )
                    }
                    if (result.possibleCauses.isNotEmpty()) {
                        BreakdownBulletSection(
                            title = "2. Possible Causes (Non-Diagnostic)",
                            bullets = result.possibleCauses,
                        )
                    }
                    if (result.recommendedLabTests.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "3. Suggested Next Steps / Follow-up Tests",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = result.recommendedLabTests.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                    if (result.dietTipsList.isNotEmpty() || result.dietAndLifestyleAdvice.isNotBlank()) {
                        Surface(
                            color = Color(0xFFECFDF5).copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Restaurant,
                                        contentDescription = null,
                                        tint = Color(0xFF065F46),
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "4. Diet & Lifestyle Guidance (Indian Context)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF065F46),
                                    )
                                }
                                val tips = result.dietTipsList.ifEmpty { listOf(result.dietAndLifestyleAdvice) }
                                tips.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF064E3B),
                                    )
                                }
                            }
                        }
                    }

                    // Medical Disclaimer
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = result.disclaimer,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Workflow Action Buttons (48.dp touch targets)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { (onAttachSummaryToRx ?: onReapplyAllToRx).invoke() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attach_summary_to_rx_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddCircleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attach Summary to Rx", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = {
                                val waLang = if (patientLang == "english") "hinglish" else patientLang
                                val shareText = buildPatientReportShareText(result, effectiveFindings, clinicProfile, waLang)
                                val rawPhone = result.phone.ifBlank { patientPhoneFallback }
                                val waUrl = RxPrintHelper.buildWhatsAppShareUrl(rawPhone, shareText)
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                } catch (_: Exception) {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Lab Summary"))
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("share_report_analysis_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp Summary", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                printAnalysisPdf(
                                    context = context,
                                    clinic = clinicProfile,
                                    result = result,
                                    findings = effectiveFindings,
                                ) { err ->
                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("print_report_analysis_pdf_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print / PDF", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onReapplyAllToRx,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reapply_report_to_rx_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-Apply Full Rx", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private data class QuadColor(
    val bg: Color,
    val fg: Color,
    val accent: Color,
    val title: String,
)

private fun severityPalette(sev: ReportSeverity): Triple<Color, Color, Color> = when (sev) {
    ReportSeverity.CRITICAL -> Triple(Color(0xFFFEE2E2), Color(0xFF991B1B), Color(0xFFDC2626))
    ReportSeverity.HIGH -> Triple(Color(0xFFFFF7ED), Color(0xFF9A3412), Color(0xFFF97316))
    ReportSeverity.LOW -> Triple(Color(0xFFFEFCE8), Color(0xFF854D0E), Color(0xFFEAB308))
    ReportSeverity.MODERATE -> Triple(Color(0xFFFEF3C7), Color(0xFF92400E), Color(0xFFD97706))
    ReportSeverity.NORMAL -> Triple(Color(0xFFECFDF5), Color(0xFF065F46), Color(0xFF10B981))
}

@Composable
private fun BreakdownBulletSection(
    title: String,
    bullets: List<String>,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            )
            bullets.forEach { bullet ->
                Text(
                    text = "• $bullet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProblemFindingCard(
    finding: ReportProblemFinding,
    index: Int,
    onAddToRx: () -> Unit,
) {
    val (bg, fg, borderTint) = severityPalette(finding.severity)

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderTint.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_finding_card_$index"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = finding.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = finding.severity.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = finding.system,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                if (finding.measuredValue.isNotBlank()) {
                    Text(
                        text = "• ${finding.measuredValue}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (finding.causes.isNotBlank()) {
                Text(
                    text = "Possible Causes: ${finding.causes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (finding.clinicalMeaning.isNotBlank()) {
                Text(
                    text = "Clinical Impact: ${finding.clinicalMeaning}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (finding.precautions.isNotBlank()) {
                Text(
                    text = "Precautions: ${finding.precautions}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (finding.hindiExplanation.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "सरल हिंदी: ${finding.hindiExplanation}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            if (finding.severity != ReportSeverity.NORMAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onAddToRx,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_finding_to_rx_$index"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add to Rx")
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Within normal limits",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF065F46),
                    )
                }
            }
        }
    }
}

private fun buildPatientReportShareText(
    result: ReportAnalysisResult,
    findings: List<ReportProblemFinding>,
    clinic: ClinicProfile,
    lang: String,
): String = buildString {
    appendLine("*${clinic.clinicName.ifBlank { "MediRx Pro" }} — Lab Report Summary*")
    if (clinic.doctorName.isNotBlank()) appendLine("Reviewed by: ${clinic.doctorName}")
    if (result.patientName.isNotBlank()) {
        appendLine("Patient: *${result.patientName}* (${result.ageValue} ${result.ageUnit.label}, ${result.gender.label})")
    }
    if (result.sampleDate.isNotBlank()) appendLine("Sample Date: ${result.sampleDate}")
    appendLine("Status: *${result.overallStatus}*")
    if (result.redFlags.isNotEmpty()) {
        appendLine("\n⚠️ *Urgent Alerts:*")
        result.redFlags.forEach { appendLine("• $it") }
    }
    if (result.keyFindings.isNotEmpty()) {
        appendLine("\n🔍 *All Key Findings (${result.keyFindings.size}):*")
        result.keyFindings.take(20).forEach { appendLine("• $it") }
    } else if (findings.isNotEmpty()) {
        appendLine("\n🔍 *Detected Problems (${findings.size}):*")
        findings.take(20).forEach { f -> appendLine("• ${f.title} [${f.severity.label}]${if (f.measuredValue.isNotBlank()) " — ${f.measuredValue}" else ""}") }
    }
    val explanation = when (lang) {
        "hindi" -> result.patientSimpleView.hindi.ifBlank { result.hindiOverview }
        else -> result.patientSimpleView.hinglish.ifBlank { result.hindiOverview }
    }
    if (explanation.isNotBlank()) {
        appendLine("\n🗣️ *Patient Summary:*\n$explanation")
    }
    if (result.recommendedLabTests.isNotEmpty()) {
        appendLine("\n🔬 *Follow-Up Tests:* ${result.recommendedLabTests.joinToString(", ")}")
    }
    if (result.dietTipsList.isNotEmpty()) {
        appendLine("\n🥗 *Diet & Lifestyle:*")
        result.dietTipsList.take(6).forEach { appendLine("• $it") }
    }
    appendLine("\n_Informational support only — review with your doctor._")
    append("_Powered by MediRx Pro (medirxpro.in)_")
}

private fun printAnalysisPdf(
    context: Context,
    clinic: ClinicProfile,
    result: ReportAnalysisResult,
    findings: List<ReportProblemFinding>,
    onError: (String) -> Unit,
) {
    try {
        val esc = { s: String -> TextUtils.htmlEncode(s) }
        val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val rowsHtml = if (result.parameters.isEmpty()) {
            """<tr><td colspan="5" style="padding:10px;text-align:center;color:#64748b;">See clinical findings summary below.</td></tr>"""
        } else {
            result.parameters.joinToString("") { p ->
                val bg = when (p.status) {
                    ReportSeverity.CRITICAL, ReportSeverity.HIGH, ReportSeverity.LOW -> "background:#fef2f2;color:#991b1b;font-weight:700;"
                    ReportSeverity.MODERATE -> "background:#fffbeb;color:#92400e;font-weight:700;"
                    ReportSeverity.NORMAL -> ""
                }
                """<tr style="$bg">
                  <td style="padding:6px 8px;border-bottom:1px solid #e2e8f0;">${esc(p.testName)}</td>
                  <td style="padding:6px 8px;border-bottom:1px solid #e2e8f0;">${esc(p.observedValue)}</td>
                  <td style="padding:6px 8px;border-bottom:1px solid #e2e8f0;">${esc(p.unit)}</td>
                  <td style="padding:6px 8px;border-bottom:1px solid #e2e8f0;">${esc(p.referenceRange)}</td>
                  <td style="padding:6px 8px;border-bottom:1px solid #e2e8f0;">${esc(p.status.label)}</td>
                </tr>"""
            }
        }
        val html = """<!DOCTYPE html><html><head><meta charset="utf-8"><style>
          @page{size:A4;margin:14mm;}
          body{font-family:Arial,sans-serif;font-size:12px;color:#0f172a;line-height:1.45;}
          .hdr{border-bottom:2px solid #0f766e;padding-bottom:8px;margin-bottom:10px;display:flex;justify-content:space-between;}
          .box{border:1px solid #cbd5e1;border-radius:8px;padding:8px 10px;margin-bottom:8px;}
          table{width:100%;border-collapse:collapse;margin-bottom:10px;}
          th{background:#0f766e;color:#fff;padding:6px 8px;text-align:left;font-size:11px;}
        </style></head><body>
          <div class="hdr">
            <div>
              <div style="font-size:17px;font-weight:800;color:#0f766e;">${esc(clinic.clinicName.ifBlank { "MediRx Pro" })}</div>
              <div style="font-size:12px;font-weight:700;">${esc(clinic.doctorName)} ${esc(clinic.qualification)}</div>
              <div style="font-size:11px;color:#475569;">${esc(clinic.address)} ${if (clinic.contactNumber.isNotBlank()) "| Ph: ${esc(clinic.contactNumber)}" else ""}</div>
            </div>
            <div style="text-align:right;">
              <div style="font-weight:800;">AI LAB REPORT ANALYSIS</div>
              <div style="font-size:11px;color:#475569;">Date: $today</div>
            </div>
          </div>
          <div class="box" style="background:#f8fafc;">
            <strong>Patient:</strong> ${esc(result.patientName.ifBlank { "Patient" })} &nbsp;|&nbsp;
            <strong>Age/Gender:</strong> ${esc(result.ageValue.ifBlank { "-" })} ${esc(result.ageUnit.label)} / ${esc(result.gender.label)}
            ${if (result.sampleDate.isNotBlank()) " &nbsp;|&nbsp; <strong>Sample:</strong> ${esc(result.sampleDate)}" else ""}
            &nbsp;|&nbsp; <strong>Status:</strong> <span style="color:#b91c1c;font-weight:800;">${esc(result.overallStatus)}</span>
          </div>
          <table><thead><tr><th>Test Name</th><th>Observed</th><th>Unit</th><th>Ref Range</th><th>Status</th></tr></thead><tbody>$rowsHtml</tbody></table>
          ${if (findings.isNotEmpty()) """<div class="box"><strong>Problem-by-Problem Deep Findings (${findings.size}):</strong><br/>${findings.joinToString("<br/><br/>") { f -> "<strong>[${esc(f.severity.label)}] ${esc(f.title)}</strong> (${esc(f.system)}${if (f.measuredValue.isNotBlank()) " &bull; ${esc(f.measuredValue)}" else ""})<br/>${if (f.clinicalMeaning.isNotBlank()) "Impact: ${esc(f.clinicalMeaning)}<br/>" else ""}${if (f.causes.isNotBlank()) "Causes: ${esc(f.causes)}<br/>" else ""}${if (f.precautions.isNotBlank()) "Precautions: ${esc(f.precautions)}" else ""}" }}</div>""" else ""}
          ${if (result.calculatedRatios.isNotEmpty()) """<div class="box"><strong>Calculated Ratios &amp; eGFR:</strong><br/>${result.calculatedRatios.joinToString("<br/>") { "&bull; <strong>${esc(it.name)}:</strong> ${esc(it.value)} — ${esc(it.interpretation)}" }}</div>""" else ""}
          ${if (result.clinicalPatterns.isNotEmpty()) """<div class="box"><strong>Clinical Patterns:</strong><br/>${result.clinicalPatterns.joinToString("<br/>") { "&bull; <strong>${esc(it.pattern)}</strong> (${esc(it.evidence)})" }}</div>""" else ""}
          <div class="box"><strong>1. Key Findings (${result.keyFindings.size}):</strong><br/>${result.keyFindings.joinToString("<br/>") { "&bull; ${esc(it)}" }}</div>
          <div class="box"><strong>2. Possible Causes:</strong><br/>${result.possibleCauses.joinToString("<br/>") { "&bull; ${esc(it)}" }}</div>
          <div class="box"><strong>3. Follow-Up Tests:</strong> ${esc(result.recommendedLabTests.joinToString(", ").ifBlank { "As advised" })}</div>
          <div class="box"><strong>4. Diet &amp; Lifestyle:</strong><br/>${result.dietTipsList.joinToString("<br/>") { "&bull; ${esc(it)}" }}</div>
          <p style="font-size:10px;color:#64748b;">${esc(result.disclaimer)}</p>
        </body></html>"""

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: run {
                    onError("Print service unavailable.")
                    return
                }
                val jobName = "MediRx_LabAnalysis_${result.patientName.take(18).ifBlank { "Patient" }}"
                val attrs = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                pm.print(jobName, view.createPrintDocumentAdapter(jobName), attrs)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null)
    } catch (e: Exception) {
        onError(e.localizedMessage ?: "Unable to print Lab Analysis PDF.")
    }
}

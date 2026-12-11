package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PrescriptionRecord
import com.example.util.RxPrintHelper

data class VitalPoint(
    val label: String,
    val value: Float,
    val display: String,
)

@Composable
fun PatientVitalsTrendDialog(
    isOpen: Boolean,
    patientName: String,
    patientRecords: List<PrescriptionRecord>,
    onDismiss: () -> Unit,
) {
    if (!isOpen) return

    val chronological = remember(patientRecords) {
        patientRecords.sortedBy { it.dateIso }
    }

    val latest = chronological.lastOrNull() ?: return

    val bpSysPoints = remember(chronological) {
        chronological.mapNotNull { rec ->
            val num = extractBp(rec.bloodPressure)
            if (num != null) VitalPoint(RxPrintHelper.formatDisplayDate(rec.dateIso), num.first.toFloat(), "${num.first}/${num.second}")
            else null
        }
    }

    val bpDiaPoints = remember(chronological) {
        chronological.mapNotNull { rec ->
            val num = extractBp(rec.bloodPressure)
            if (num != null) VitalPoint(RxPrintHelper.formatDisplayDate(rec.dateIso), num.second.toFloat(), "${num.second}")
            else null
        }
    }

    val weightPoints = remember(chronological) {
        chronological.mapNotNull { rec ->
            val w = extractNumeric(rec.weight)
            if (w != null) VitalPoint(RxPrintHelper.formatDisplayDate(rec.dateIso), w, "${rec.weight} kg")
            else null
        }
    }

    val pulsePoints = remember(chronological) {
        chronological.mapNotNull { rec ->
            val p = extractNumeric(rec.pulse)
            if (p != null) VitalPoint(RxPrintHelper.formatDisplayDate(rec.dateIso), p, "${rec.pulse} bpm")
            else null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.ShowChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Vitals Trend: $patientName",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        text = "${latest.formattedAge} · ${latest.gender.label} · ${chronological.size} Recorded Visits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(450.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Blood pressure graph
                item {
                    VitalGraphCard(
                        title = "Blood Pressure (Systolic / Diastolic)",
                        subtitle = if (bpSysPoints.isNotEmpty()) "Latest: ${bpSysPoints.last().display} mmHg" else "No BP readings recorded",
                        primaryPoints = bpSysPoints,
                        secondaryPoints = bpDiaPoints,
                        primaryColor = Color(0xFFDC2626),
                        secondaryColor = Color(0xFFF87171),
                        unit = "mmHg",
                    )
                }

                // Weight graph
                item {
                    VitalGraphCard(
                        title = "Body Weight Trend",
                        subtitle = if (weightPoints.isNotEmpty()) "Latest: ${weightPoints.last().display}" else "No weight recorded",
                        primaryPoints = weightPoints,
                        secondaryPoints = emptyList(),
                        primaryColor = Color(0xFF0D9488),
                        secondaryColor = Color.Transparent,
                        unit = "kg",
                    )
                }

                // Pulse graph
                item {
                    VitalGraphCard(
                        title = "Pulse Rate Trend",
                        subtitle = if (pulsePoints.isNotEmpty()) "Latest: ${pulsePoints.last().display}" else "No pulse recorded",
                        primaryPoints = pulsePoints,
                        secondaryPoints = emptyList(),
                        primaryColor = Color(0xFF2563EB),
                        secondaryColor = Color.Transparent,
                        unit = "bpm",
                    )
                }

                // Past Visits Summary Log
                item {
                    Text(
                        text = "Recorded Clinical Visits Log",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                items(chronological.reversed()) { rec ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = RxPrintHelper.formatDisplayDate(rec.dateIso),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = rec.rxId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            val vitalsSummary = buildList {
                                if (rec.bloodPressure.isNotBlank()) add("BP: ${rec.bloodPressure}")
                                if (rec.weight.isNotBlank()) add("Wt: ${rec.weight}")
                                if (rec.pulse.isNotBlank()) add("Pulse: ${rec.pulse}")
                                if (rec.spo2.isNotBlank()) add("SpO2: ${rec.spo2}")
                            }.joinToString("  •  ")

                            if (vitalsSummary.isNotBlank()) {
                                Text(
                                    text = vitalsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (rec.diagnosis.isNotBlank()) {
                                Text(
                                    text = "Dx: ${rec.diagnosis}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun VitalGraphCard(
    title: String,
    subtitle: String,
    primaryPoints: List<VitalPoint>,
    secondaryPoints: List<VitalPoint>,
    primaryColor: Color,
    secondaryColor: Color,
    unit: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (primaryPoints.size >= 2) {
                SparklineChart(
                    primaryPoints = primaryPoints,
                    secondaryPoints = secondaryPoints,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = primaryPoints.first().label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, fontSize = 9.sp)
                    Text(text = primaryPoints.last().label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, fontSize = 9.sp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(45.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (primaryPoints.size == 1) "1 reading recorded (${primaryPoints[0].display})" else "Need at least 2 readings for trend",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SparklineChart(
    primaryPoints: List<VitalPoint>,
    secondaryPoints: List<VitalPoint>,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val allValues = (primaryPoints.map { it.value } + secondaryPoints.map { it.value }).filter { it > 0f }
        if (allValues.isEmpty()) return@Canvas

        val minVal = (allValues.minOrNull() ?: 0f) * 0.9f
        val maxVal = (allValues.maxOrNull() ?: 100f) * 1.1f
        val range = if (maxVal - minVal > 0f) maxVal - minVal else 1f

        val width = size.width
        val height = size.height
        val pad = 12f

        // Draw horizontal grid lines
        drawLine(Color(0xFFE2E8F0), Offset(0f, height * 0.25f), Offset(width, height * 0.25f), strokeWidth = 1f)
        drawLine(Color(0xFFE2E8F0), Offset(0f, height * 0.75f), Offset(width, height * 0.75f), strokeWidth = 1f)

        fun drawSeries(points: List<VitalPoint>, strokeColor: Color) {
            if (points.size < 2) return
            val path = Path()
            val stepX = (width - 2 * pad) / (points.size - 1)

            points.forEachIndexed { i, pt ->
                val x = pad + i * stepX
                val normalizedY = (pt.value - minVal) / range
                val y = height - pad - (normalizedY * (height - 2 * pad))

                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color = strokeColor, radius = 4f, center = Offset(x, y))
                drawCircle(color = Color.White, radius = 2f, center = Offset(x, y))
            }
            drawPath(path = path, color = strokeColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
        }

        if (secondaryPoints.isNotEmpty()) {
            drawSeries(secondaryPoints, secondaryColor)
        }
        drawSeries(primaryPoints, primaryColor)
    }
}

private fun extractBp(bp: String): Pair<Int, Int>? {
    val regex = Regex("(\\d{2,3})\\s*/\\s*(\\d{2,3})")
    val match = regex.find(bp) ?: return null
    val sys = match.groupValues[1].toIntOrNull() ?: return null
    val dia = match.groupValues[2].toIntOrNull() ?: return null
    return Pair(sys, dia)
}

private fun extractNumeric(str: String): Float? {
    val regex = Regex("(\\d+(\\.\\d+)?)")
    val match = regex.find(str) ?: return null
    return match.groupValues[1].toFloatOrNull()
}

package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.util.EmergencyTriageEngine

@Composable
fun EmergencyRedFlagBanner(
    triage: EmergencyTriageEngine.EmergencyTriageResult,
    onAddEmergencyNoteToRx: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isCritical = triage.overallSeverity == EmergencyTriageEngine.TriageSeverity.CRITICAL

    var checklistExpanded by rememberSaveable { mutableStateOf(true) }
    val checkedSteps = remember { mutableStateMapOf<String, Boolean>() }

    val containerColor = when {
        isCritical && isDark -> Color(0xFF3A1216)
        isCritical -> Color(0xFFFEF2F2)
        isDark -> Color(0xFF33240B)
        else -> Color(0xFFFFFBEB)
    }
    val borderColor = when {
        isCritical && isDark -> Color(0xFFEF4444)
        isCritical -> Color(0xFFDC2626)
        isDark -> Color(0xFFF59E0B)
        else -> Color(0xFFD97706)
    }
    val headerTextColor = when {
        isCritical && isDark -> Color(0xFFFECACA)
        isCritical -> Color(0xFF991B1B)
        isDark -> Color(0xFFFDE68A)
        else -> Color(0xFF92400E)
    }
    val bodyTextColor = when {
        isCritical && isDark -> Color(0xFFFEE2E2)
        isCritical -> Color(0xFF7F1D1D)
        isDark -> Color(0xFFFEF3C7)
        else -> Color(0xFF78350F)
    }
    val badgeBg = if (isCritical) Color(0xFFDC2626) else Color(0xFFD97706)

    AnimatedVisibility(
        visible = triage.hasAlerts,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(if (isCritical) 2.dp else 1.5.dp, borderColor),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("emergency_red_flag_banner"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            color = badgeBg,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = if (isCritical) Icons.Filled.LocalHospital else Icons.Filled.Warning,
                                contentDescription = "Emergency Triage Alert",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(18.dp),
                            )
                        }
                        Column {
                            Text(
                                text = if (isCritical) {
                                    "EMERGENCY RED-FLAG ALERT"
                                } else {
                                    "VITALS & CLINICAL CAUTION"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = headerTextColor,
                            )
                            Text(
                                text = buildString {
                                    if (triage.criticalCount > 0) append("${triage.criticalCount} Critical")
                                    if (triage.criticalCount > 0 && triage.cautionCount > 0) append(" · ")
                                    if (triage.cautionCount > 0) append("${triage.cautionCount} Caution")
                                    append(" — Immediate evaluation needed")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = bodyTextColor.copy(alpha = 0.88f),
                            )
                        }
                    }

                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = if (isCritical) "URGENT" else "WATCH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }

                // Individual Triggered Red Flags
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    triage.alerts.forEach { alert ->
                        val itemIsCritical = alert.severity == EmergencyTriageEngine.TriageSeverity.CRITICAL
                        Surface(
                            color = if (isDark) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (itemIsCritical) Color(0xFFEF4444).copy(alpha = 0.45f)
                                else Color(0xFFF59E0B).copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Surface(
                                        color = if (itemIsCritical) Color(0xFFDC2626) else Color(0xFFD97706),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = alert.badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    Text(
                                        text = alert.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    text = alert.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = alert.hindiHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (itemIsCritical) {
                                        if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                    } else {
                                        if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    },
                                )
                            }
                        }
                    }
                }

                // Immediate Action Checklist
                if (triage.checklist.isNotEmpty()) {
                    HorizontalDivider(color = borderColor.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { checklistExpanded = !checklistExpanded }
                            .padding(vertical = 2.dp)
                            .testTag("emergency_checklist_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val doneCount = triage.checklist.count { checkedSteps[it] == true }
                        Text(
                            text = "Immediate Action Checklist ($doneCount/${triage.checklist.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = headerTextColor,
                        )
                        Icon(
                            imageVector = if (checklistExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle checklist",
                            tint = headerTextColor,
                        )
                    }

                    AnimatedVisibility(visible = checklistExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            triage.checklist.forEach { step ->
                                val isChecked = checkedSteps[step] == true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { checkedSteps[step] = !isChecked }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isChecked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                        contentDescription = if (isChecked) "Completed" else "Pending",
                                        tint = if (isChecked) Color(0xFF15803D) else borderColor,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isChecked) bodyTextColor.copy(alpha = 0.6f) else bodyTextColor,
                                        textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Emergency Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onAddEmergencyNoteToRx(triage.buildReferralNote()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = badgeBg,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("add_er_referral_note_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddAlert,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add ER Referral Note",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    if (isCritical) {
                        OutlinedButton(
                            onClick = {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:108"))
                                context.startActivity(dialIntent)
                            },
                            border = BorderStroke(1.5.dp, borderColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = headerTextColor),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("dial_108_emergency_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Dial 108 Ambulance",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "108",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

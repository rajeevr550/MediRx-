package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.cloud.CloudBroadcastConfig
import com.example.data.cloud.CloudRenewalConfig
import com.example.util.QrBitmapGenerator
import java.net.URLEncoder

@Composable
fun CloudBroadcastBanner(
    broadcast: CloudBroadcastConfig,
    onActionClick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, border, accent, icon) = when (broadcast.type.lowercase()) {
        "offer" -> Quad(
            Color(0xFFFFFBEB),
            Color(0xFFF59E0B),
            Color(0xFFB45309),
            Icons.Default.LocalOffer
        )
        "update" -> Quad(
            Color(0xFFEFF6FF),
            Color(0xFF3B82F6),
            Color(0xFF1D4ED8),
            Icons.Default.SystemUpdate
        )
        "urgent" -> Quad(
            Color(0xFFFEF2F2),
            Color(0xFFEF4444),
            Color(0xFFB91C1C),
            Icons.Default.Warning
        )
        else -> Quad(
            Color(0xFFF0FDFA),
            Color(0xFF0D9488),
            Color(0xFF0F766E),
            Icons.Default.Campaign
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("cloud_broadcast_banner"),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, border.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Broadcast Notice",
                    tint = accent,
                    modifier = Modifier.size(20.dp).padding(top = 2.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = broadcast.title.ifBlank { "MediRx Pro Notice" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    if (broadcast.message.isNotBlank()) {
                        Text(
                            text = broadcast.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF334155)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp).testTag("broadcast_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss broadcast",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (broadcast.ctaText.isNotBlank() && broadcast.ctaUrl.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onActionClick(broadcast.ctaUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("broadcast_cta_button")
                    ) {
                        Text(
                            text = broadcast.ctaText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private data class RenewalPlanOption(
    val code: String,
    val label: String,
    val amountInr: Int
)

@Composable
fun AutoRenewalUpiDialog(
    renewalConfig: CloudRenewalConfig,
    remainingDays: Int,
    currentPlanLabel: String,
    clinicName: String,
    customerEmail: String,
    installId: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val plans = remember(renewalConfig) {
        listOf(
            RenewalPlanOption("1M", "1 Month", renewalConfig.monthlyAmount),
            RenewalPlanOption("3M", "3 Months", renewalConfig.quarterlyAmount),
            RenewalPlanOption("1Y", "1 Year Pro", renewalConfig.yearlyAmount),
            RenewalPlanOption("LT", "Lifetime", renewalConfig.lifetimeAmount)
        )
    }
    var selectedPlanCode by remember { mutableStateOf("1Y") }
    val selectedPlan = plans.firstOrNull { it.code == selectedPlanCode } ?: plans[2]

    val upiUri = remember(renewalConfig, selectedPlan, clinicName) {
        val pa = URLEncoder.encode(renewalConfig.upiId.trim(), "UTF-8")
        val pn = URLEncoder.encode(renewalConfig.upiPayeeName.ifBlank { "MediRx Pro" }, "UTF-8")
        val tn = URLEncoder.encode(
            "MediRx Pro ${selectedPlan.label} Renewal ${clinicName.take(24)}".trim(),
            "UTF-8"
        )
        val amPart = if (selectedPlan.amountInr > 0) "&am=${selectedPlan.amountInr}" else ""
        "upi://pay?pa=$pa&pn=$pn$amPart&cu=INR&tn=$tn"
    }

    val qrBitmap = remember(upiUri) {
        QrBitmapGenerator.generateBitmap(upiUri, sizePx = 560)
    }

    val urgencyText = when {
        remainingDays <= 0 -> "Your $currentPlanLabel subscription has expired."
        remainingDays == 1 -> "Only 1 day left in your $currentPlanLabel plan!"
        else -> "Only $remainingDays days left in your $currentPlanLabel plan."
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 480.dp)
                .testTag("auto_renewal_upi_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F766E))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "UPI Renewal",
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Instant UPI Plan Renewal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = urgencyText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCCFBF1)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("renewal_dialog_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close renewal popup",
                                tint = Color.White
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Plan chips
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Select Renewal Plan",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            plans.take(2).forEach { plan ->
                                RenewalPlanChip(
                                    plan = plan,
                                    selected = selectedPlanCode == plan.code,
                                    onClick = { selectedPlanCode = plan.code },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            plans.drop(2).forEach { plan ->
                                RenewalPlanChip(
                                    plan = plan,
                                    selected = selectedPlanCode == plan.code,
                                    onClick = { selectedPlanCode = plan.code },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // QR Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "UPI QR Code for ${selectedPlan.label}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(200.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Text(
                                text = if (selectedPlan.amountInr > 0) {
                                    "Scan & Pay ₹${selectedPlan.amountInr} (${selectedPlan.label})"
                                } else {
                                    "Scan & Pay via Any UPI App"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = renewalConfig.upiId,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF0F766E),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (renewalConfig.customNote.isNotBlank()) {
                        Text(
                            text = renewalConfig.customNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Direct Pay via UPI App button
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                onNotify("No UPI app detected — scan the QR code or copy UPI ID.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("renewal_pay_upi_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (selectedPlan.amountInr > 0) {
                                "Pay ₹${selectedPlan.amountInr} via UPI App"
                            } else {
                                "Open UPI App to Pay"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("UPI ID", renewalConfig.upiId))
                                onNotify("UPI ID copied: ${renewalConfig.upiId}")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("renewal_copy_upi_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Copy UPI", fontWeight = FontWeight.Bold)
                        }

                        val waDigits = renewalConfig.whatsappNumber.filter { it.isDigit() }
                        if (waDigits.length >= 10) {
                            Button(
                                onClick = {
                                    val msg = buildString {
                                        append("Namaste! MediRx Pro renewal payment done.\n")
                                        append("Plan: ${selectedPlan.label} (₹${selectedPlan.amountInr})\n")
                                        if (clinicName.isNotBlank()) append("Clinic: $clinicName\n")
                                        if (customerEmail.isNotBlank()) append("Email: $customerEmail\n")
                                        if (installId.isNotBlank()) append("Install ID: $installId\n")
                                        append("Please activate my subscription.")
                                    }
                                    val encoded = URLEncoder.encode(msg, "UTF-8")
                                    val waUrl = "https://wa.me/$waDigits?text=$encoded"
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                                    } catch (_: Exception) {
                                        onNotify("Could not open WhatsApp.")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp)
                                    .testTag("renewal_whatsapp_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("WhatsApp Proof", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenewalPlanChip(
    plan: RenewalPlanOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFFCCFBF1) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) Color(0xFF0D9488) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = plan.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color(0xFF115E59) else MaterialTheme.colorScheme.onSurface
            )
            if (plan.amountInr > 0) {
                Text(
                    text = "₹${plan.amountInr}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) Color(0xFF0F766E) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

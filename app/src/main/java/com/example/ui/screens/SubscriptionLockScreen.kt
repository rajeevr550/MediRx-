package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.example.R
import com.example.data.cloud.CloudCentralRepository
import com.example.data.cloud.CloudSeatSessionState
import com.example.ui.components.CloudSignInCard
import com.example.util.ActivationResult
import com.example.util.SubscriptionManager
import com.example.util.SubscriptionStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private suspend fun activateSubscriptionCodeAsync(
    context: android.content.Context,
    rawKey: String,
    installId: String,
): ActivationResult {
    val preStatus = SubscriptionManager.ensureInitialized(context)
    val parsedRes = SubscriptionManager.parseAndValidateKey(context, rawKey)
    if (parsedRes.isFailure) {
        return ActivationResult(
            success = false,
            message = parsedRes.exceptionOrNull()?.message ?: "Invalid license key.",
            status = preStatus,
        )
    }
    val parsed = parsedRes.getOrThrow()
    var suffix = ""
    if (parsed.version == "MRX2") {
        val claim = CloudCentralRepository(context).claimSubscriptionCodeSlot(
            codeHash = parsed.codeHash,
            installId = installId,
            expectedMaxDevices = parsed.maxDevices,
        )
        if (claim.notSignedIn) {
            if (parsed.requiresCloudDeviceCheck) {
                return ActivationResult(
                    success = false,
                    message = "Ye code max ${parsed.maxDevices} device(s) ke liye hai. Device slot verify karne ke liye neeche 'Sign in with Google' karein, phir Activate dabayein.",
                    status = preStatus,
                )
            }
        } else if (!claim.success) {
            if (parsed.requiresCloudDeviceCheck || claim.hardReject) {
                return ActivationResult(
                    success = false,
                    message = claim.message,
                    status = preStatus,
                )
            }
        } else {
            suffix = if (claim.maxDevices > 0) {
                " (Device ${claim.usedCount} of ${claim.maxDevices})"
            } else {
                " (Device ${claim.usedCount} · Unlimited)"
            }
        }
    }
    return SubscriptionManager.commitValidatedKeyActivation(context, parsed, suffix)
}

@Composable
fun SubscriptionLockScreen(
    clinicName: String,
    status: SubscriptionStatus,
    onActivated: (SubscriptionStatus, String) -> Unit,
    onExportBackupSnapshot: () -> Unit,
    cloudSession: CloudSeatSessionState = CloudSeatSessionState.SignedOut,
    signedInEmail: String? = null,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var licenseInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }
    var isActivating by remember { mutableStateOf(false) }

    fun submitActivation() {
        if (isActivating || licenseInput.isBlank()) return
        isActivating = true
        scope.launch {
            try {
                val result = activateSubscriptionCodeAsync(
                    context = context,
                    rawKey = licenseInput,
                    installId = status.installId,
                )
                feedbackMessage = result.message
                isFeedbackError = !result.success
                if (result.success) {
                    licenseInput = ""
                    onActivated(result.status, result.message)
                }
            } finally {
                isActivating = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Hero Header Card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            )
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (status.clockTampered) Icons.Filled.Warning else Icons.Filled.LockClock,
                                        contentDescription = stringResource(R.string.cd_subscription_lock),
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = clinicName.ifBlank { stringResource(R.string.app_name) },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Text(
                                    text = when {
                                        status.cloudLockedReason.isNotBlank() -> stringResource(R.string.sub_cloud_locked_title)
                                        status.clockTampered -> stringResource(R.string.sub_clock_tampered_title)
                                        status.trialClaimRequired -> stringResource(R.string.sub_trial_verify_title)
                                        else -> stringResource(R.string.sub_trial_expired_title)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                        Text(
                            text = when {
                                status.cloudLockedReason.isNotBlank() ->
                                    "${status.cloudLockedReason} (${status.cloudAccountEmail}). Patient records stay 100% safe."
                                status.clockTampered ->
                                    "Device date/time piche ki gayi lagti hai. Sahi date set karein ya valid license key se unlock karein."
                                status.trialClaimRequired ->
                                    "Ek device ya Google account par sirf 1 baar 7-Day Free Trial milta hai. Trial shuru (ya bache hue din restore) karne ke liye neeche 'Sign in with Google' karein, ya License Key daalein. App uninstall karke dobara install karne par naya trial nahi milta."
                                status.trialLedgerMessage.isNotBlank() ->
                                    status.trialLedgerMessage
                                else ->
                                    "Aapka 7-din ka free trial samapt ho gaya hai aur workspace auto-lock ho chuka hai. Aapke sabhi patient records aur prescriptions 100% safe hain — continue karne ke liye subscription key enter karein ya Cloud Clinic Google login karein."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }
            }

            // Install ID Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CLINIC INSTALL ID (SEND TO OWNER FOR KEY)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = status.installId,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("sub_lock_install_id"),
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(status.installId))
                            feedbackMessage = "Install ID copied: ${status.installId}"
                            isFeedbackError = false
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sub_lock_copy_install_id"),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy ID")
                    }
                }
            }

            // Plans Overview Strip
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Available Pro Subscription Plans",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlanBadgeTile("1 Month", "30 Days · Full Access", Modifier.weight(1f))
                        PlanBadgeTile("3 Months", "90 Days · Clinic Pack", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlanBadgeTile("1 Year Pro", "365 Days · Best Value", Modifier.weight(1f))
                        PlanBadgeTile("Lifetime", "One-Time · Forever", Modifier.weight(1f))
                    }
                }
            }

            // Activation Key Input Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Enter License Activation Key",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isFeedbackError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = feedbackMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFeedbackError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("sub_lock_feedback"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = licenseInput,
                        onValueChange = { licenseInput = it.uppercase() },
                        label = { Text("Subscription Code (MRX2-... / MRX1-...)") },
                        placeholder = { Text("MRX2-1Y-ALL00000-D003-XXXX-XXXXXXXX") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitActivation() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sub_lock_key_input"),
                    )

                    Button(
                        onClick = ::submitActivation,
                        enabled = !isActivating && licenseInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("sub_lock_activate_button"),
                    ) {
                        if (isActivating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Activate & Unlock MediRx Pro", fontWeight = FontWeight.Bold)
                    }
                }
            }

            CloudSignInCard(
                cloudSession = cloudSession,
                signedInEmail = signedInEmail,
                onNotify = onNotify,
            )

            // Data Safety + Owner Admin Row
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Your patient records stay safely on this device even while locked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onExportBackupSnapshot,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sub_lock_export_backup_button"),
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Backup Snapshot (JSON)")
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanBadgeTile(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SubscriptionStatusDialog(
    status: SubscriptionStatus,
    onDismiss: () -> Unit,
    onActivated: (SubscriptionStatus, String) -> Unit,
    cloudSession: CloudSeatSessionState = CloudSeatSessionState.SignedOut,
    signedInEmail: String? = null,
    onPushWorkspaceToCloud: (() -> Unit)? = null,
    onPullWorkspaceFromCloud: (() -> Unit)? = null,
    onNotify: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var keyInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isActivating by remember { mutableStateOf(false) }

    val formattedExpiry = remember(status.expiresAtMs, status.isLifetime) {
        if (status.isLifetime) {
            "Never (Lifetime License)"
        } else {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(status.expiresAtMs))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Subscription & 7-Day Trial",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = status.statusTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Valid until: $formattedExpiry",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        if (status.activatedKeyMasked.isNotBlank()) {
                            Text(
                                text = "Key: ${status.activatedKeyMasked}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }

                CloudSignInCard(
                    cloudSession = cloudSession,
                    signedInEmail = signedInEmail,
                    onPushWorkspaceToCloud = onPushWorkspaceToCloud,
                    onPullWorkspaceFromCloud = onPullWorkspaceFromCloud,
                    onNotify = { msg ->
                        feedback = msg
                        isError = false
                        onNotify(msg)
                    },
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Install ID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = status.installId,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(status.installId))
                                feedback = "Install ID copied: ${status.installId}"
                                isError = false
                            },
                            modifier = Modifier.testTag("sub_dialog_copy_id"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Install ID")
                        }
                    }
                }

                if (!feedback.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = feedback!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it.uppercase() },
                    label = { Text("Activate / Extend Subscription Code") },
                    placeholder = { Text("MRX2-1Y-ALL00000-D003-XXXX-XXXXXXXX") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sub_dialog_key_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isActivating || keyInput.isBlank()) return@Button
                    isActivating = true
                    scope.launch {
                        try {
                            val res = activateSubscriptionCodeAsync(
                                context = context,
                                rawKey = keyInput,
                                installId = status.installId,
                            )
                            feedback = res.message
                            isError = !res.success
                            if (res.success) {
                                keyInput = ""
                                onActivated(res.status, res.message)
                            }
                        } finally {
                            isActivating = false
                        }
                    }
                },
                enabled = !isActivating && keyInput.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sub_dialog_activate_button"),
            ) {
                if (isActivating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Activate Key")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Close")
            }
        },
    )
}

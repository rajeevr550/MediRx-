package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.cloud.CloudAuthHelper
import com.example.data.cloud.CloudSeatSessionState

@Composable
fun CloudSignInCard(
    cloudSession: CloudSeatSessionState,
    signedInEmail: String?,
    onPushWorkspaceToCloud: (() -> Unit)? = null,
    onPullWorkspaceFromCloud: (() -> Unit)? = null,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var localAuthMessage by remember { mutableStateOf<String?>(null) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Optional: Clinic Cloud Sync (Google)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Optional cloud backup · Trial & License Keys bina login aur bina SHA-1/SHA-256 ke bhi chalte hain",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (signedInEmail.isNullOrBlank()) {
                if (!localAuthMessage.isNullOrBlank()) {
                    val errText = localAuthMessage!!
                    val showShaCopy = errText.contains("SHA-1", ignoreCase = true) ||
                        errText.contains("certificate hash", ignoreCase = true) ||
                        errText.contains("signing", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = errText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (showShaCopy) {
                                TextButton(
                                    onClick = {
                                        val sha1 = CloudAuthHelper.getInstalledApkSha1Colon(context) ?: "Unavailable"
                                        val sha256 = CloudAuthHelper.getInstalledApkSha256Colon(context) ?: "Unavailable"
                                        val payload = "Package: ${context.packageName}\nSHA-1: $sha1\nSHA-256: $sha256"
                                        clipboard.setText(AnnotatedString(payload))
                                        onNotify("Copied SHA-1 & SHA-256 for ${context.packageName}")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_auth_sha_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "Copy SHA-1 & SHA-256",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        isLoading = true
                        localAuthMessage = null
                        CloudAuthHelper.onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = {
                                isLoading = false
                                localAuthMessage = null
                                onNotify("Customer Google login successful!")
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                localAuthMessage = msg
                                onNotify(msg)
                            },
                            onAuthCancelled = {
                                isLoading = false
                                localAuthMessage = "Google Sign-In cancelled. Retry karein ya neeche 'Customer Login via Browser' use karein."
                            },
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cloud_google_sign_in_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Customer Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        isLoading = true
                        localAuthMessage = null
                        CloudAuthHelper.signInWithBrowserOAuth(
                            context = context,
                            onAuthSuccess = {
                                isLoading = false
                                localAuthMessage = null
                                onNotify("Customer Google login successful!")
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                localAuthMessage = msg
                                onNotify(msg)
                            },
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("cloud_google_browser_sign_in_button"),
                ) {
                    Text("Customer Login via Browser (Google)", fontWeight = FontWeight.SemiBold)
                }
            } else {
                val badgeText = when (cloudSession) {
                    is CloudSeatSessionState.OwnerMaster -> "Verified Lifetime Pro · Sync Active"
                    is CloudSeatSessionState.ActiveCustomer ->
                        "${cloudSession.seat.clinicName} · Active (${cloudSession.seat.remainingDays()}d left)"
                    is CloudSeatSessionState.LockedCustomer ->
                        "${cloudSession.seat.clinicName} · LOCKED (${cloudSession.reason})"
                    is CloudSeatSessionState.UnregisteredCustomer ->
                        "Not registered as a MediRx Pro customer yet"
                    is CloudSeatSessionState.Checking -> "Checking customer license..."
                    is CloudSeatSessionState.Error -> cloudSession.message
                    CloudSeatSessionState.SignedOut -> "Signed out"
                }

                val isWarning = cloudSession is CloudSeatSessionState.LockedCustomer ||
                    cloudSession is CloudSeatSessionState.UnregisteredCustomer ||
                    cloudSession is CloudSeatSessionState.Error

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isWarning) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = signedInEmail,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isWarning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isWarning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            },
                        )
                    }
                }

                if (cloudSession is CloudSeatSessionState.UnregisteredCustomer) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(signedInEmail))
                            onNotify("Copied email $signedInEmail — share with your MediRx Pro provider to activate.")
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Email for Activation")
                    }
                }

                if ((cloudSession is CloudSeatSessionState.ActiveCustomer || cloudSession is CloudSeatSessionState.OwnerMaster) &&
                    onPushWorkspaceToCloud != null &&
                    onPullWorkspaceFromCloud != null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onPushWorkspaceToCloud,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cloud_push_workspace_button"),
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save to Cloud", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onPullWorkspaceFromCloud,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cloud_pull_workspace_button"),
                        ) {
                            Text("Load from Cloud", maxLines = 1)
                        }
                    }
                }

                TextButton(
                    onClick = {
                        CloudAuthHelper.signOut(credentialManager, scope) {
                            onNotify("Signed out of Customer Google account.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cloud_google_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out / Switch Google Account")
                }
            }
        }
    }
}

package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "CloudAuthHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object CloudAuthHelper {
    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit = {},
        onUnauthenticated: () -> Unit = {},
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        Firebase.auth.pendingAuthResult?.addOnSuccessListener { result ->
            if (result.user != null) onAuthSuccess()
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun getInstalledApkSha1Colon(context: Context): String? {
        return computeInstalledApkDigestColon(context, "SHA-1")
    }

    fun getInstalledApkSha256Colon(context: Context): String? {
        return computeInstalledApkDigestColon(context, "SHA-256")
    }

    @Suppress("DEPRECATION")
    private fun computeInstalledApkDigestColon(context: Context, algorithm: String): String? {
        return runCatching {
            val pm = context.applicationContext.packageManager
            val pkgName = context.applicationContext.packageName
            val sigBytes: ByteArray? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(
                    pkgName,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES,
                )
                val signingInfo = pkgInfo.signingInfo
                val sigs = if (signingInfo != null) {
                    if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
                } else {
                    null
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val pkgInfo = pm.getPackageInfo(
                    pkgName,
                    android.content.pm.PackageManager.GET_SIGNATURES,
                )
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (sigBytes == null) return@runCatching null
            val digest = java.security.MessageDigest.getInstance(algorithm).digest(sigBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrNull()
    }

    private fun formatAuthFailureMessage(
        context: Context,
        rawError: String?,
        priorCredentialFailure: String? = null,
    ): String {
        val msg = rawError?.trim().orEmpty().ifBlank { "Google Sign-In failed" }
        val isCertOrDeveloperError = msg.contains("certificate hash", ignoreCase = true) ||
            msg.contains("INVALID_CERT_HASH", ignoreCase = true) ||
            msg.contains("developer_error", ignoreCase = true) ||
            msg.contains("10:", ignoreCase = true) ||
            (priorCredentialFailure?.contains("10:", ignoreCase = true) == true) ||
            (priorCredentialFailure?.contains("DEVELOPER", ignoreCase = true) == true)

        if (!isCertOrDeveloperError) {
            return msg
        }

        val actualSha1 = getInstalledApkSha1Colon(context)
        val actualSha256 = getInstalledApkSha256Colon(context)
        val expectedNoColons = setOf(
            "61ae9e956c4ca3c051b311ca2765043972da5817",
            "238a0ef6f864254fd2d2c0c3af0750b52be09475",
        )
        val actualNoColons = actualSha1?.replace(":", "")?.lowercase().orEmpty()
        return buildString {
            if (actualSha1 != null && actualNoColons !in expectedNoColons) {
                append("APK signing key mismatch! Is APK ka SHA-1 ($actualSha1) Firebase me registered key se match nahi kar raha (purana ya custom build APK). ")
                append("Naya APK AI Studio ya latest GitHub Release se install karein, ya Firebase Console me Package '${context.packageName}' ke liye ye SHA-1 aur SHA-256 add karein.")
            } else {
                append(msg)
                if (actualSha1 != null) {
                    append("\nPackage: ${context.packageName}\nSHA-1: $actualSha1")
                }
                if (actualSha256 != null) {
                    append("\nSHA-256: $actualSha256")
                }
                append("\nFirebase Console me is package ke SHA-1 / SHA-256 verify karein aur latest APK install karein.")
            }
            if (!priorCredentialFailure.isNullOrBlank()) {
                append("\n(${priorCredentialFailure.take(140)})")
            }
        }
    }

    fun signInWithBrowserOAuth(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        priorCredentialFailure: String? = null,
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Browser Google Sign-In without an Activity context.")
            return
        }
        val pending = Firebase.auth.pendingAuthResult
        if (pending != null) {
            pending.addOnSuccessListener { onAuthSuccess() }
                .addOnFailureListener { err ->
                    onAuthError(formatAuthFailureMessage(context, err.localizedMessage, priorCredentialFailure))
                }
            return
        }
        val provider = OAuthProvider.newBuilder("google.com")
            .addCustomParameter("prompt", "select_account")
            .build()
        Firebase.auth.startActivityForSignInWithProvider(activity, provider)
            .addOnSuccessListener {
                onAuthSuccess()
            }
            .addOnFailureListener { err ->
                Log.e(TAG, "Browser Google OAuth failed", err)
                onAuthError(formatAuthFailureMessage(context, err.localizedMessage, priorCredentialFailure))
            }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {},
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            Log.w(TAG, "default_web_client_id missing, falling back to browser OAuth")
            signInWithBrowserOAuth(context, onAuthSuccess, onAuthError, "default_web_client_id missing")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    signInWithBrowserOAuth(context, onAuthSuccess, onAuthError, "Unsupported credential type: ${cred.type}")
                }
            } catch (e: GetCredentialCancellationException) {
                val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                Log.w(TAG, "Google Sign-In cancelled after ${elapsedMs}ms: ${e.message}", e)
                if (elapsedMs < 900L) {
                    signInWithBrowserOAuth(
                        context,
                        onAuthSuccess,
                        onAuthError,
                        "CredentialManager fast cancel (${elapsedMs}ms): ${e.message.orEmpty()}",
                    )
                } else {
                    onAuthCancelled()
                }
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No CredentialManager account available, launching browser OAuth", e)
                signInWithBrowserOAuth(context, onAuthSuccess, onAuthError, "NoCredential: ${e.message.orEmpty()}")
            } catch (e: GetCredentialException) {
                Log.w(TAG, "CredentialManager error (${e.type}): ${e.message}", e)
                signInWithBrowserOAuth(context, onAuthSuccess, onAuthError, "${e.type}: ${e.message.orEmpty()}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(formatAuthFailureMessage(context, e.localizedMessage))
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {},
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }
}

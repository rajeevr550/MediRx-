package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val firebaseInitLock = Any()

@Volatile
private var appCheckInstalled = false

fun ensureFirebaseInitialized(context: Context): FirebaseApp {
    val appContext = context.applicationContext ?: context
    synchronized(firebaseInitLock) {
        FirebaseApp.getApps(appContext).firstOrNull()?.let { return it }

        FirebaseApp.initializeApp(appContext)?.let { initialized ->
            Log.d(TAG, "FirebaseApp initialized via default resources.")
            return initialized
        }

        val fallbackOptions = buildFirebaseOptionsFromResources(appContext)
        if (fallbackOptions != null) {
            FirebaseApp.initializeApp(appContext, fallbackOptions)?.let { initialized ->
                Log.d(TAG, "FirebaseApp initialized via explicit resource fallback.")
                return initialized
            }
        }

        throw IllegalStateException(
            "Firebase configuration (google-services.json) is missing from this APK build. " +
                "Please rebuild the APK from AI Studio or ensure app/google-services.json is included."
        )
    }
}

private fun buildFirebaseOptionsFromResources(context: Context): FirebaseOptions? {
    val candidatePackages = listOf(
        context.packageName,
        BuildConfig.APPLICATION_ID,
        "com.example",
    ).distinct()

    fun findStringResource(name: String): String? {
        for (pkg in candidatePackages) {
            val resId = context.resources.getIdentifier(name, "string", pkg)
            if (resId != 0) {
                val value = runCatching { context.getString(resId) }.getOrNull()?.trim()
                if (!value.isNullOrEmpty()) return value
            }
        }
        return null
    }

    val applicationId = findStringResource("google_app_id") ?: return null
    val apiKey = findStringResource("google_api_key") ?: return null
    val projectId = findStringResource("project_id")
    val gcmSenderId = findStringResource("gcm_defaultSenderId")
    val storageBucket = findStringResource("google_storage_bucket")
    val databaseUrl = findStringResource("firebase_database_url")

    return FirebaseOptions.Builder()
        .setApplicationId(applicationId)
        .setApiKey(apiKey)
        .apply {
            if (!projectId.isNullOrEmpty()) setProjectId(projectId)
            if (!gcmSenderId.isNullOrEmpty()) setGcmSenderId(gcmSenderId)
            if (!storageBucket.isNullOrEmpty()) setStorageBucket(storageBucket)
            if (!databaseUrl.isNullOrEmpty()) setDatabaseUrl(databaseUrl)
        }
        .build()
}

private const val APPCHECK_META_PREFS = "medirx_appcheck_meta"
private const val KEY_EXPLICIT_DEBUG_TOKEN = "explicit_debug_token_supplied"
private const val EXPECTED_FIREBASE_SHA1 = "61ae9e956c4ca3c051b311ca2765043972da5817"

@Volatile
private var activeAppCheckProvider: String = "None"

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        val firebaseApp = ensureFirebaseInitialized(appContext)
        synchronized(firebaseInitLock) {
            val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
                val persistenceKey = firebaseApp.persistenceKey
                val debugPrefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                val metaPrefs = appContext.getSharedPreferences(
                    APPCHECK_META_PREFS,
                    Context.MODE_PRIVATE
                )

                if (!debugToken.isNullOrEmpty()) {
                    // CRITICAL: Synchronous commit() ensures the debug token is persisted before factory init.
                    debugPrefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    metaPrefs.edit()
                        .putBoolean(KEY_EXPLICIT_DEBUG_TOKEN, true)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured from launch intent.")
                }

                // Only trust DebugAppCheckProviderFactory if a debug token was explicitly supplied by the harness
                // (never get trapped on an unregistered random UUID auto-generated by the Debug SDK on a real phone).
                val hasExplicitDebugToken = !debugToken.isNullOrEmpty() || (
                    metaPrefs.getBoolean(KEY_EXPLICIT_DEBUG_TOKEN, false) &&
                        !debugPrefs.getString(DEBUG_SECRET_KEY, null).isNullOrEmpty()
                    )
                val siteKey = resolveRecaptchaSiteKey(appContext)

                if (hasExplicitDebugToken || siteKey.isNullOrBlank()) {
                    if (!appCheckInstalled || !debugToken.isNullOrEmpty()) {
                        appCheck.installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        appCheck.setTokenAutoRefreshEnabled(true)
                        appCheckInstalled = true
                        activeAppCheckProvider = "Debug"
                        Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                    }
                } else if (!appCheckInstalled) {
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheck.setTokenAutoRefreshEnabled(true)
                    appCheckInstalled = true
                    activeAppCheckProvider = "reCAPTCHA"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for standalone debug launch.")
                }
            } else if (!appCheckInstalled) {
                val siteKey = resolveRecaptchaSiteKey(appContext)
                if (!siteKey.isNullOrBlank()) {
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheck.setTokenAutoRefreshEnabled(true)
                    appCheckInstalled = true
                    activeAppCheckProvider = "reCAPTCHA"
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is missing or blank.")
                }
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun ensureAppCheckConfigured(context: Context) {
    if (!appCheckInstalled) {
        configureAppCheck(context, null)
    }
}

fun getAppCheckDiagnosticHint(context: Context): String {
    val sha1 = getCurrentApkSha1Hex(context)
    val buildType = if (BuildConfig.DEBUG) "debug" else "release"
    if (sha1 != null && !sha1.equals(EXPECTED_FIREBASE_SHA1, ignoreCase = true)) {
        return "APK signature mismatch ($buildType, ${sha1.take(8)}… ≠ registered Firebase key). " +
            "Download APK directly from AI Studio, or add DEBUG_KEYSTORE_BASE64 in GitHub Secrets and rebuild."
    }
    return "Provider: $activeAppCheckProvider ($buildType). Check internet & Google Play Services."
}

@Suppress("DEPRECATION")
private fun getCurrentApkSha1Hex(context: Context): String? {
    return try {
        val pm = context.packageManager
        val sigBytes: ByteArray? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = pkgInfo.signingInfo
            val sigs = if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
            } else null
            sigs?.firstOrNull()?.toByteArray()
        } else {
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                android.content.pm.PackageManager.GET_SIGNATURES
            )
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (sigBytes == null) return null
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(sigBytes)
        digest.joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        null
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val direct = runCatching { context.getString(R.string.recaptcha_site_key) }.getOrNull()?.trim()
    if (!direct.isNullOrEmpty()) return direct

    for (pkg in listOf(context.packageName, BuildConfig.APPLICATION_ID, "com.example").distinct()) {
        val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", pkg)
        if (resId != 0) {
            val value = runCatching { context.getString(resId) }.getOrNull()?.trim()
            if (!value.isNullOrEmpty()) return value
        }
    }
    return null
}

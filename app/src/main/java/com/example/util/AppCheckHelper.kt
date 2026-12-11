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

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        val firebaseApp = ensureFirebaseInitialized(appContext)
        synchronized(firebaseInitLock) {
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )

                if (!debugToken.isNullOrEmpty()) {
                    // Synchronous commit() ensures the debug token is persisted before factory init.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                } else {
                    Log.w(TAG, "No debug token found in Intent extra.")
                }

                val hasStoredDebugToken = !debugToken.isNullOrEmpty() ||
                    !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrEmpty()
                val siteKey = resolveRecaptchaSiteKey(appContext)

                if (hasStoredDebugToken || siteKey.isNullOrBlank()) {
                    if (!appCheckInstalled || !debugToken.isNullOrEmpty()) {
                        FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        appCheckInstalled = true
                        Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                    }
                } else if (!appCheckInstalled) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for standalone debug launch.")
                }
            } else if (!appCheckInstalled) {
                val siteKey = resolveRecaptchaSiteKey(appContext)
                if (!siteKey.isNullOrBlank()) {
                    FirebaseAppCheck.getInstance(firebaseApp).installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheckInstalled = true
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

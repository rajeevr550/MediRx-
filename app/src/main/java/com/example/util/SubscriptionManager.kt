package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.ceil

enum class SubscriptionPlan(
    val code: String,
    val displayName: String,
    val durationDays: Int,
) {
    TRIAL("TR", "7-Day Free Trial", 7),
    MONTHLY_1M("1M", "1 Month Pro", 30),
    QUARTERLY_3M("3M", "3 Months Pro", 90),
    YEARLY_1Y("1Y", "1 Year Pro", 365),
    LIFETIME("LT", "Lifetime Pro", 365_000),
    EXPIRED("EX", "Trial / Plan Expired", 0),
    ;

    companion object {
        fun fromCode(code: String): SubscriptionPlan? = when (code.trim().uppercase()) {
            "TR" -> TRIAL
            "1M" -> MONTHLY_1M
            "3M" -> QUARTERLY_3M
            "1Y" -> YEARLY_1Y
            "LT" -> LIFETIME
            else -> null
        }
    }
}

data class SubscriptionStatus(
    val installId: String,
    val plan: SubscriptionPlan,
    val isUnlocked: Boolean,
    val isExpired: Boolean,
    val clockTampered: Boolean,
    val trialStartedAtMs: Long,
    val expiresAtMs: Long,
    val remainingMs: Long,
    val remainingDays: Int,
    val remainingHours: Int,
    val activatedKeyMasked: String,
    val cloudSeatActive: Boolean = false,
    val cloudLockedReason: String = "",
    val cloudAccountEmail: String = "",
    val trialClaimRequired: Boolean = false,
    val trialLedgerMessage: String = "",
    val activeCodeHash: String = "",
) {
    val isLifetime: Boolean get() = plan == SubscriptionPlan.LIFETIME && isUnlocked

    val compactBadgeLabel: String
        get() = when {
            cloudLockedReason.isNotBlank() -> "Cloud Locked"
            clockTampered -> "Clock Locked"
            trialClaimRequired -> "Verify Trial"
            !isUnlocked -> "Trial Expired"
            cloudSeatActive && plan == SubscriptionPlan.LIFETIME -> "Cloud Lifetime"
            cloudSeatActive -> {
                if (remainingDays > 1) "Cloud ${remainingDays}d"
                else "Cloud ${remainingHours.coerceAtLeast(1)}h"
            }
            plan == SubscriptionPlan.LIFETIME -> "Lifetime Pro"
            plan == SubscriptionPlan.TRIAL -> {
                if (remainingDays > 1) "Trial ${remainingDays}d left"
                else "Trial ${remainingHours.coerceAtLeast(1)}h left"
            }
            else -> {
                if (remainingDays > 1) "Pro ${remainingDays}d"
                else "Pro ${remainingHours.coerceAtLeast(1)}h"
            }
        }

    val statusTitle: String
        get() = when {
            cloudLockedReason.isNotBlank() -> cloudLockedReason
            clockTampered -> "Device Clock Tampering Detected"
            trialClaimRequired -> "Verify 1-Time 7-Day Free Trial with Google"
            !isUnlocked -> "7-Day Free Trial Expired — Subscription Required"
            cloudSeatActive && plan == SubscriptionPlan.LIFETIME -> "Cloud Owner / Lifetime Active ($cloudAccountEmail)"
            cloudSeatActive -> "Cloud ${plan.displayName} Active (${remainingDays}d remaining)"
            plan == SubscriptionPlan.LIFETIME -> "Lifetime Pro Subscription Active"
            plan == SubscriptionPlan.TRIAL -> "7-Day Free Trial Active (${remainingDays}d remaining)"
            else -> "${plan.displayName} Active (${remainingDays}d remaining)"
        }
}

data class ActivationResult(
    val success: Boolean,
    val message: String,
    val status: SubscriptionStatus,
)

data class ParsedSubscriptionKey(
    val normalizedCode: String,
    val codeHash: String,
    val fingerprint: String,
    val version: String,
    val plan: SubscriptionPlan,
    val targetHex: String,
    val maxDevices: Int,
    val maskedKey: String,
    val requiresCloudDeviceCheck: Boolean,
)

private data class CloudLicenseOverride(
    val email: String = "",
    val planCode: String = "",
    val expiresAtMs: Long = 0L,
    val isOwnerMaster: Boolean = false,
    val lockedReason: String = "",
)

private data class CloudCodeControlOverride(
    val codeHash: String = "",
    val lockedReason: String = "",
    val overrideExpiresAtMs: Long = 0L,
)

/**
 * Offline-first 7-day trial & signed license key manager for MediRx Pro,
 * with live Cloud Central Dashboard seat enforcement and anti-reinstall
 * per-device + per-account trial ledger via Firestore when signed in via Google.
 */
object SubscriptionManager {
    private const val PREFS_NAME = "medirx_subscription_v1"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_TRIAL_STARTED_AT = "trial_started_at_ms"
    private const val KEY_EXPIRES_AT = "expires_at_ms"
    private const val KEY_MAX_SEEN_TIME = "max_seen_time_ms"
    private const val KEY_PLAN_CODE = "active_plan_code"
    private const val KEY_ACTIVATED_KEY_MASKED = "activated_key_masked"
    private const val KEY_ACTIVE_CODE_HASH = "active_code_hash"
    private const val KEY_REDEEMED_KEYS = "redeemed_keys_json"
    private const val KEY_TRIAL_CLAIM_REQUIRED = "trial_claim_required_v2"
    private const val KEY_TRIAL_LEDGER_MSG = "trial_ledger_msg_v2"

    private const val LICENSE_SECRET = "MEDIRX_SUB_2026_SECRET_V1"
    const val UNIVERSAL_TARGET = "ALL00000"
    const val TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val HOUR_MS = 60L * 60L * 1000L
    private const val CLOCK_BACKWARD_TOLERANCE_MS = 120_000L // 2 minutes

    private val KEY_PATTERN_V1 = Regex("^MRX1-(1M|3M|1Y|LT|TR)-(ALL00000|[0-9A-F]{8})-([0-9A-F]{4})-([0-9A-F]{8})$")
    private val KEY_PATTERN_V2 = Regex("^MRX2-(1M|3M|1Y|LT|TR)-(ALL00000|[0-9A-F]{8})-D([0-9]{3})-([0-9A-F]{4})-([0-9A-F]{8})$")

    private val _status = MutableStateFlow<SubscriptionStatus?>(null)
    val status: StateFlow<SubscriptionStatus?> = _status.asStateFlow()

    @Volatile
    private var cloudOverride: CloudLicenseOverride? = null

    @Volatile
    private var codeControlOverride: CloudCodeControlOverride? = null

    fun applyCloudLicenseOverride(
        context: Context,
        email: String,
        planCode: String,
        expiresAtMs: Long,
        isOwnerMaster: Boolean = false,
        lockedReason: String = "",
    ): SubscriptionStatus {
        cloudOverride = CloudLicenseOverride(
            email = email,
            planCode = planCode,
            expiresAtMs = expiresAtMs,
            isOwnerMaster = isOwnerMaster,
            lockedReason = lockedReason,
        )
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun clearCloudLicenseOverride(context: Context): SubscriptionStatus {
        cloudOverride = null
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun applyCodeControlOverride(
        context: Context,
        codeHash: String,
        lockedReason: String = "",
        overrideExpiresAtMs: Long = 0L,
    ): SubscriptionStatus {
        codeControlOverride = CloudCodeControlOverride(
            codeHash = codeHash,
            lockedReason = lockedReason,
            overrideExpiresAtMs = overrideExpiresAtMs,
        )
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun clearCodeControlOverride(context: Context): SubscriptionStatus {
        codeControlOverride = null
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    /**
     * Stable zero-permission device fingerprint hash derived from Settings.Secure.ANDROID_ID
     * (persists across uninstall/reinstall and Clear App Data on Android 8+).
     */
    @SuppressLint("HardwareIds")
    fun deviceFingerprintHash(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.applicationContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().trim()
        return if (androidId.isNotBlank()) {
            sha256Hex("MEDIRX_ANDROID_DEV_V1|$androidId")
        } else {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val fallbackId = prefs.getString(KEY_INSTALL_ID, null).orEmpty().ifBlank { createInstallId(context) }
            sha256Hex("MEDIRX_ANDROID_INST_V1|$fallbackId")
        }
    }

    fun ensureInitialized(context: Context): SubscriptionStatus {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        var dirty = false
        val editor = prefs.edit()

        if (prefs.getString(KEY_INSTALL_ID, null).isNullOrBlank()) {
            editor.putString(KEY_INSTALL_ID, createInstallId(context))
            dirty = true
        }
        // Brand-new OR uninstalled/cleared-data install: require cloud trial ledger verification
        // (via Google Sign-In) or license key before unlocking 7-day trial, so reinstalling never resets trial.
        if (!prefs.contains(KEY_TRIAL_STARTED_AT)) {
            editor.putLong(KEY_TRIAL_STARTED_AT, 0L)
            editor.putLong(KEY_EXPIRES_AT, 0L)
            editor.putString(KEY_PLAN_CODE, SubscriptionPlan.EXPIRED.code)
            editor.putLong(KEY_MAX_SEEN_TIME, now)
            editor.putBoolean(KEY_TRIAL_CLAIM_REQUIRED, true)
            editor.putString(
                KEY_TRIAL_LEDGER_MSG,
                "Sign in with Google to start your 1-time 7-Day Free Trial (or restore remaining trial days).",
            )
            dirty = true
        }
        if (dirty) editor.apply()
        return evaluateAndPublish(context, now)
    }

    fun applyCloudTrialLedger(
        context: Context,
        trialStartedAtMs: Long,
        expiresAtMs: Long,
        ledgerMessage: String = "",
    ): SubscriptionStatus {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val storedPlanCode = prefs.getString(KEY_PLAN_CODE, SubscriptionPlan.EXPIRED.code).orEmpty()
        val storedPlan = SubscriptionPlan.fromCode(storedPlanCode)
        val storedExp = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val alreadyHasPaidPlan = storedPlan != null &&
            storedPlan != SubscriptionPlan.TRIAL &&
            storedPlan != SubscriptionPlan.EXPIRED &&
            (storedPlan == SubscriptionPlan.LIFETIME || storedExp > now)

        if (alreadyHasPaidPlan) {
            prefs.edit()
                .putBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
                .putString(KEY_TRIAL_LEDGER_MSG, "")
                .apply()
            return evaluateAndPublish(context, now)
        }

        val currentMaxSeen = prefs.getLong(KEY_MAX_SEEN_TIME, 0L)
        prefs.edit()
            .putLong(KEY_TRIAL_STARTED_AT, trialStartedAtMs.coerceAtLeast(0L))
            .putLong(KEY_EXPIRES_AT, expiresAtMs.coerceAtLeast(0L))
            .putString(
                KEY_PLAN_CODE,
                if (expiresAtMs > now) SubscriptionPlan.TRIAL.code else SubscriptionPlan.EXPIRED.code,
            )
            .putLong(KEY_MAX_SEEN_TIME, maxOf(currentMaxSeen, now))
            .putBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
            .putString(KEY_TRIAL_LEDGER_MSG, ledgerMessage)
            .apply()
        return evaluateAndPublish(context, now)
    }

    fun setTrialLedgerMessage(context: Context, message: String): SubscriptionStatus {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TRIAL_LEDGER_MSG, message).apply()
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun getStatus(context: Context): SubscriptionStatus {
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun refresh(context: Context): SubscriptionStatus {
        return evaluateAndPublish(context, System.currentTimeMillis())
    }

    fun installIdTargetHex(installId: String): String {
        val hex = installId.uppercase().removePrefix("MRX-").replace("-", "").filter { it in '0'..'9' || it in 'A'..'F' }
        return hex.padEnd(8, '0').take(8)
    }

    fun generateActivationKey(
        plan: SubscriptionPlan,
        targetInstallId: String = "",
        universal: Boolean = false,
        maxDevices: Int = 1,
    ): String {
        val validPlan = if (plan == SubscriptionPlan.EXPIRED) SubscriptionPlan.MONTHLY_1M else plan
        val cleanMax = maxDevices.coerceIn(0, 999)
        val targetHex = if (universal || cleanMax != 1 || targetInstallId.isBlank()) {
            UNIVERSAL_TARGET
        } else {
            installIdTargetHex(targetInstallId)
        }
        val devToken = "D%03d".format(cleanMax)
        val nonceBytes = ByteArray(2).also { SecureRandom().nextBytes(it) }
        val nonce = nonceBytes.joinToString("") { "%02X".format(it) }
        val sig = computeSignatureHex8(validPlan.code, targetHex, nonce, devToken)
        return "MRX2-${validPlan.code}-$targetHex-$devToken-$nonce-$sig"
    }

    fun parseAndValidateKey(context: Context, rawKey: String): Result<ParsedSubscriptionKey> {
        val preStatus = ensureInitialized(context)
        val normalized = rawKey.trim().uppercase().replace(" ", "")

        val m2 = KEY_PATTERN_V2.matchEntire(normalized)
        val version: String
        val planCode: String
        val targetHex: String
        val maxDevices: Int
        val devToken: String
        val nonce: String
        val sig: String

        if (m2 != null) {
            version = "MRX2"
            planCode = m2.groupValues[1]
            targetHex = m2.groupValues[2]
            maxDevices = m2.groupValues[3].toIntOrNull() ?: 1
            devToken = "D${m2.groupValues[3]}"
            nonce = m2.groupValues[4]
            sig = m2.groupValues[5]
        } else {
            val m1 = KEY_PATTERN_V1.matchEntire(normalized)
                ?: return Result.failure(IllegalArgumentException("Invalid key format. Example: MRX2-1Y-ALL00000-D003-XXXX-XXXXXXXX"))
            version = "MRX1"
            planCode = m1.groupValues[1]
            targetHex = m1.groupValues[2]
            maxDevices = if (targetHex == UNIVERSAL_TARGET) 0 else 1
            devToken = ""
            nonce = m1.groupValues[3]
            sig = m1.groupValues[4]
        }

        val expectedSig = computeSignatureHex8(planCode, targetHex, nonce, devToken)
        if (!MessageDigest.isEqual(sig.toByteArray(), expectedSig.toByteArray())) {
            return Result.failure(IllegalArgumentException("Invalid or tampered license key signature."))
        }

        val myTargetHex = installIdTargetHex(preStatus.installId)
        if (targetHex != UNIVERSAL_TARGET && targetHex != myTargetHex) {
            return Result.failure(
                IllegalArgumentException(
                    "This key is issued for Install ID MRX-${targetHex.take(4)}-${targetHex.drop(4)}, not this device."
                )
            )
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val redeemed = readRedeemedKeys(prefs)
        val fullHash = sha256Hex(normalized)
        val fingerprint = fullHash.take(16)
        if (redeemed.contains(fingerprint)) {
            return Result.failure(IllegalArgumentException("This license key has already been redeemed on this device."))
        }

        val plan = SubscriptionPlan.fromCode(planCode) ?: SubscriptionPlan.MONTHLY_1M
        val masked = if (devToken.isNotEmpty()) {
            "MRX2-$planCode-$devToken-${sig.take(4)}"
        } else {
            "MRX1-$planCode-${targetHex.take(4)}••••-${sig.take(4)}"
        }

        return Result.success(
            ParsedSubscriptionKey(
                normalizedCode = normalized,
                codeHash = fullHash,
                fingerprint = fingerprint,
                version = version,
                plan = plan,
                targetHex = targetHex,
                maxDevices = maxDevices.coerceAtLeast(1),
                maskedKey = masked,
                requiresCloudDeviceCheck = (targetHex == UNIVERSAL_TARGET),
            )
        )
    }

    fun commitValidatedKeyActivation(
        context: Context,
        parsed: ParsedSubscriptionKey,
        extraMessageSuffix: String = "",
    ): ActivationResult {
        val preStatus = ensureInitialized(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val redeemed = readRedeemedKeys(prefs)
        val now = System.currentTimeMillis()

        val updatedExpiresAt = if (parsed.plan == SubscriptionPlan.LIFETIME) {
            Long.MAX_VALUE
        } else {
            val baseMs = if (!preStatus.clockTampered && preStatus.expiresAtMs > now && preStatus.expiresAtMs < Long.MAX_VALUE) {
                preStatus.expiresAtMs
            } else {
                now
            }
            baseMs + parsed.plan.durationDays.toLong() * DAY_MS
        }

        redeemed.add(parsed.fingerprint)
        prefs.edit()
            .putString(KEY_PLAN_CODE, parsed.plan.code)
            .putLong(KEY_EXPIRES_AT, updatedExpiresAt)
            .putLong(KEY_MAX_SEEN_TIME, now)
            .putString(KEY_ACTIVATED_KEY_MASKED, parsed.maskedKey)
            .putString(KEY_ACTIVE_CODE_HASH, parsed.codeHash)
            .putString(KEY_REDEEMED_KEYS, JSONArray(redeemed.toList()).toString())
            .putBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
            .putString(KEY_TRIAL_LEDGER_MSG, "")
            .apply()

        val newStatus = evaluateAndPublish(context, now)
        return ActivationResult(
            success = true,
            message = "${parsed.plan.displayName} activated successfully!$extraMessageSuffix",
            status = newStatus,
        )
    }

    fun activateWithKey(context: Context, rawKey: String): ActivationResult {
        val preStatus = ensureInitialized(context)
        val parsedRes = parseAndValidateKey(context, rawKey)
        if (parsedRes.isFailure) {
            return ActivationResult(
                success = false,
                message = parsedRes.exceptionOrNull()?.message ?: "Invalid license key.",
                status = preStatus,
            )
        }
        val parsed = parsedRes.getOrThrow()
        if (parsed.requiresCloudDeviceCheck) {
            return ActivationResult(
                success = false,
                message = "Ye code max ${parsed.maxDevices} device(s) ke liye hai. Device slot verify karne ke liye pehle Sign in with Google karein.",
                status = preStatus,
            )
        }
        return commitValidatedKeyActivation(context, parsed)
    }

    /**
     * Owner/Super Admin helper to verify auto-lock immediately without waiting 7 days.
     */
    fun simulateTrialExpiredForTest(context: Context): SubscriptionStatus {
        ensureInitialized(context)
        val now = System.currentTimeMillis()
        val expiredStart = now - TRIAL_DURATION_MS - HOUR_MS
        val expiredEnd = now - 60_000L
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAN_CODE, SubscriptionPlan.TRIAL.code)
            .putLong(KEY_TRIAL_STARTED_AT, expiredStart)
            .putLong(KEY_EXPIRES_AT, expiredEnd)
            .putLong(KEY_MAX_SEEN_TIME, now)
            .putString(KEY_ACTIVATED_KEY_MASKED, "")
            .putString(KEY_ACTIVE_CODE_HASH, "")
            .putBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
            .apply()
        codeControlOverride = null
        return evaluateAndPublish(context, now)
    }

    /**
     * Owner/Super Admin helper to restore a clean 7-day trial.
     */
    fun resetFresh7DayTrialForTest(context: Context): SubscriptionStatus {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_INSTALL_ID, null).isNullOrBlank()) {
            prefs.edit().putString(KEY_INSTALL_ID, createInstallId(context)).apply()
        }
        val now = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_PLAN_CODE, SubscriptionPlan.TRIAL.code)
            .putLong(KEY_TRIAL_STARTED_AT, now)
            .putLong(KEY_EXPIRES_AT, now + TRIAL_DURATION_MS)
            .putLong(KEY_MAX_SEEN_TIME, now)
            .putString(KEY_ACTIVATED_KEY_MASKED, "")
            .putString(KEY_ACTIVE_CODE_HASH, "")
            .putBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
            .putString(KEY_TRIAL_LEDGER_MSG, "")
            .remove(KEY_REDEEMED_KEYS)
            .apply()
        codeControlOverride = null
        return evaluateAndPublish(context, now)
    }

    private fun evaluateAndPublish(context: Context, now: Long): SubscriptionStatus {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val installId = prefs.getString(KEY_INSTALL_ID, null).takeUnless { it.isNullOrBlank() }
            ?: createInstallId(context).also { prefs.edit().putString(KEY_INSTALL_ID, it).apply() }

        val trialStarted = prefs.getLong(KEY_TRIAL_STARTED_AT, 0L)
        val activeCodeHash = prefs.getString(KEY_ACTIVE_CODE_HASH, "") ?: ""
        val cloud = cloudOverride
        if (cloud != null) {
            if (cloud.lockedReason.isNotBlank()) {
                val locked = SubscriptionStatus(
                    installId = installId,
                    plan = SubscriptionPlan.EXPIRED,
                    isUnlocked = false,
                    isExpired = true,
                    clockTampered = false,
                    trialStartedAtMs = trialStarted,
                    expiresAtMs = cloud.expiresAtMs,
                    remainingMs = 0L,
                    remainingDays = 0,
                    remainingHours = 0,
                    activatedKeyMasked = "",
                    cloudSeatActive = false,
                    cloudLockedReason = cloud.lockedReason,
                    cloudAccountEmail = cloud.email,
                    activeCodeHash = activeCodeHash,
                )
                _status.value = locked
                return locked
            }

            val cloudPlan = if (cloud.isOwnerMaster) {
                SubscriptionPlan.LIFETIME
            } else {
                SubscriptionPlan.fromCode(cloud.planCode) ?: SubscriptionPlan.TRIAL
            }
            val isLifetime = cloud.isOwnerMaster || cloudPlan == SubscriptionPlan.LIFETIME
            val remainingMs = if (isLifetime) Long.MAX_VALUE else (cloud.expiresAtMs - now).coerceAtLeast(0L)
            val unlocked = isLifetime || remainingMs > 0L
            val days = when {
                !unlocked -> 0
                isLifetime -> 365_000
                else -> ceil(remainingMs.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
            }
            val hours = when {
                !unlocked -> 0
                isLifetime -> 8_760_000
                else -> ceil(remainingMs.toDouble() / HOUR_MS.toDouble()).toInt().coerceAtLeast(1)
            }
            val evaluatedCloud = SubscriptionStatus(
                installId = installId,
                plan = if (unlocked) cloudPlan else SubscriptionPlan.EXPIRED,
                isUnlocked = unlocked,
                isExpired = !unlocked,
                clockTampered = false,
                trialStartedAtMs = trialStarted,
                expiresAtMs = if (isLifetime) Long.MAX_VALUE else cloud.expiresAtMs,
                remainingMs = remainingMs,
                remainingDays = days,
                remainingHours = hours,
                activatedKeyMasked = "CLOUD:${cloud.email}",
                cloudSeatActive = unlocked,
                cloudLockedReason = if (unlocked) "" else "Cloud license expired. Contact Owner.",
                cloudAccountEmail = cloud.email,
                activeCodeHash = activeCodeHash,
            )
            _status.value = evaluatedCloud
            return evaluatedCloud
        }

        val maskedKey = prefs.getString(KEY_ACTIVATED_KEY_MASKED, "") ?: ""
        val codeCtrl = codeControlOverride?.takeIf { it.codeHash.isBlank() || it.codeHash == activeCodeHash }
        if (codeCtrl != null && codeCtrl.lockedReason.isNotBlank()) {
            val lockedByCode = SubscriptionStatus(
                installId = installId,
                plan = SubscriptionPlan.EXPIRED,
                isUnlocked = false,
                isExpired = true,
                clockTampered = false,
                trialStartedAtMs = trialStarted,
                expiresAtMs = 0L,
                remainingMs = 0L,
                remainingDays = 0,
                remainingHours = 0,
                activatedKeyMasked = maskedKey,
                cloudSeatActive = false,
                cloudLockedReason = codeCtrl.lockedReason,
                activeCodeHash = activeCodeHash,
            )
            _status.value = lockedByCode
            return lockedByCode
        }

        val trialClaimRequired = prefs.getBoolean(KEY_TRIAL_CLAIM_REQUIRED, false)
        val ledgerMsg = prefs.getString(KEY_TRIAL_LEDGER_MSG, "") ?: ""
        val baseExpiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val maxSeenTime = prefs.getLong(KEY_MAX_SEEN_TIME, trialStarted)
        val storedPlanCode = prefs.getString(KEY_PLAN_CODE, SubscriptionPlan.EXPIRED.code) ?: SubscriptionPlan.EXPIRED.code
        val storedPlan = SubscriptionPlan.fromCode(storedPlanCode) ?: SubscriptionPlan.EXPIRED

        val hasOverrideExpiry = (codeCtrl?.overrideExpiresAtMs ?: 0L) > 0L
        val storedExpiresAt = if (hasOverrideExpiry) codeCtrl!!.overrideExpiresAtMs else baseExpiresAt
        val isOverrideLifetime = hasOverrideExpiry && storedExpiresAt >= now + 36_500L * DAY_MS

        val clockTampered = !trialClaimRequired &&
            storedPlan != SubscriptionPlan.LIFETIME &&
            !isOverrideLifetime &&
            storedPlan != SubscriptionPlan.EXPIRED &&
            (now + CLOCK_BACKWARD_TOLERANCE_MS < maxSeenTime)

        if (!clockTampered && now > maxSeenTime) {
            prefs.edit().putLong(KEY_MAX_SEEN_TIME, now).apply()
        }

        val isLifetime = !trialClaimRequired && (storedPlan == SubscriptionPlan.LIFETIME || isOverrideLifetime)
        val remainingMs = when {
            trialClaimRequired || clockTampered -> 0L
            isLifetime -> Long.MAX_VALUE
            else -> (storedExpiresAt - now).coerceAtLeast(0L)
        }

        val effectivePlan = when {
            isOverrideLifetime -> SubscriptionPlan.LIFETIME
            hasOverrideExpiry && remainingMs > 0L && storedPlan == SubscriptionPlan.EXPIRED -> SubscriptionPlan.MONTHLY_1M
            else -> storedPlan
        }
        val isUnlocked = !trialClaimRequired && !clockTampered && effectivePlan != SubscriptionPlan.EXPIRED && (isLifetime || remainingMs > 0L)
        val resolvedPlan = if (!isUnlocked) SubscriptionPlan.EXPIRED else effectivePlan
        val remainingDays = when {
            !isUnlocked -> 0
            isLifetime -> 365_000
            else -> ceil(remainingMs.toDouble() / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
        }
        val remainingHours = when {
            !isUnlocked -> 0
            isLifetime -> 8_760_000
            else -> ceil(remainingMs.toDouble() / HOUR_MS.toDouble()).toInt().coerceAtLeast(1)
        }

        val evaluated = SubscriptionStatus(
            installId = installId,
            plan = resolvedPlan,
            isUnlocked = isUnlocked,
            isExpired = !isUnlocked,
            clockTampered = clockTampered,
            trialStartedAtMs = trialStarted,
            expiresAtMs = storedExpiresAt,
            remainingMs = remainingMs,
            remainingDays = remainingDays,
            remainingHours = remainingHours,
            activatedKeyMasked = maskedKey,
            cloudLockedReason = if (hasOverrideExpiry && !isUnlocked && !clockTampered) "Validity override expired by Owner." else "",
            trialClaimRequired = trialClaimRequired,
            trialLedgerMessage = ledgerMsg,
            activeCodeHash = activeCodeHash,
        )
        _status.value = evaluated
        return evaluated
    }

    @SuppressLint("HardwareIds")
    private fun createInstallId(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.applicationContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().trim()
        val hex = if (androidId.isNotBlank()) {
            sha256Hex("MEDIRX_INSTALL_V1|$androidId").take(8)
        } else {
            val bytes = ByteArray(4).also { SecureRandom().nextBytes(it) }
            bytes.joinToString("") { "%02X".format(it) }
        }
        return "MRX-${hex.substring(0, 4)}-${hex.substring(4, 8)}"
    }

    private fun computeSignatureHex8(
        planCode: String,
        targetHex: String,
        nonce: String,
        devToken: String = "",
    ): String {
        val payload = if (devToken.isNotEmpty()) {
            "$LICENSE_SECRET|$planCode|$targetHex|$devToken|$nonce"
        } else {
            "$LICENSE_SECRET|$planCode|$targetHex|$nonce"
        }
        return sha256Hex(payload).take(8)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }
    }

    private fun readRedeemedKeys(prefs: android.content.SharedPreferences): MutableSet<String> {
        val raw = prefs.getString(KEY_REDEEMED_KEYS, null) ?: return mutableSetOf()
        return try {
            val arr = JSONArray(raw)
            val out = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "")
                if (item.isNotBlank()) out.add(item)
            }
            out
        } catch (_: Exception) {
            mutableSetOf()
        }
    }
}

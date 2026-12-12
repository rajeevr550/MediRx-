package com.example.util

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Local credential manager for Doctor User ID + 4-6 digit numeric PIN.
 * Stores only salted PBKDF2-HMAC-SHA256 hashes in private SharedPreferences;
 * never stores plaintext PINs or hardcoded default credentials.
 */
object ClinicAuthManager {
    private const val PREFS_NAME = "medirx_clinic_auth_prefs"
    private const val KEY_USER_ID_DISPLAY = "user_id_display"
    private const val KEY_USER_ID_NORM = "user_id_norm"
    private const val KEY_SALT_B64 = "salt_b64"
    private const val KEY_HASH_B64 = "hash_b64"
    private const val KEY_SUPER_ADMIN_SALT_B64 = "super_admin_salt_b64"
    private const val KEY_SUPER_ADMIN_HASH_B64 = "super_admin_hash_b64"

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val USER_ID_REGEX = Regex("^[A-Za-z0-9._@-]{3,32}$")
    private val PIN_REGEX = Regex("^\\d{4,6}$")
    private val SUPER_ADMIN_PIN_REGEX = Regex("^\\d{6}$")

    fun isValidUserId(userId: String): Boolean = USER_ID_REGEX.matches(userId.trim())

    fun isValidPin(pin: String): Boolean = PIN_REGEX.matches(pin.trim())

    fun isValidSuperAdminPin(pin: String): Boolean = SUPER_ADMIN_PIN_REGEX.matches(pin.trim())

    fun isConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val normId = prefs.getString(KEY_USER_ID_NORM, null)
        val salt = prefs.getString(KEY_SALT_B64, null)
        val hash = prefs.getString(KEY_HASH_B64, null)
        return !normId.isNullOrBlank() && !salt.isNullOrBlank() && !hash.isNullOrBlank()
    }

    fun getSavedUserId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_USER_ID_DISPLAY, "") ?: ""
    }

    fun setupCredentials(context: Context, rawUserId: String, rawPin: String): Boolean {
        val displayId = rawUserId.trim()
        val pin = rawPin.trim()
        if (!isValidUserId(displayId) || !isValidPin(pin)) return false

        val normId = displayId.lowercase()
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash(normId, pin, salt)

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_ID_DISPLAY, displayId)
            .putString(KEY_USER_ID_NORM, normId)
            .putString(KEY_SALT_B64, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH_B64, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifyCredentials(context: Context, rawUserId: String, rawPin: String): Boolean {
        val normInputId = rawUserId.trim().lowercase()
        val pin = rawPin.trim()
        if (!isValidUserId(normInputId) || !isValidPin(pin)) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedNormId = prefs.getString(KEY_USER_ID_NORM, null) ?: return false
        val saltB64 = prefs.getString(KEY_SALT_B64, null) ?: return false
        val storedHashB64 = prefs.getString(KEY_HASH_B64, null) ?: return false

        if (normInputId != storedNormId) return false

        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val storedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
            val candidateHash = deriveHash(normInputId, pin, salt)
            MessageDigest.isEqual(storedHash, candidateHash)
        } catch (_: Exception) {
            false
        }
    }

    fun changeCredentials(
        context: Context,
        currentUserId: String,
        currentPin: String,
        newUserId: String,
        newPin: String,
    ): Boolean {
        if (!verifyCredentials(context, currentUserId, currentPin)) return false
        return setupCredentials(context, newUserId, newPin)
    }

    fun resetCredentials(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_USER_ID_DISPLAY)
            .remove(KEY_USER_ID_NORM)
            .remove(KEY_SALT_B64)
            .remove(KEY_HASH_B64)
            .apply()
    }

    // ---- SEPARATE 6-DIGIT SUPER ADMIN PIN ----
    fun isSuperAdminPinConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_SUPER_ADMIN_SALT_B64, null)
        val hash = prefs.getString(KEY_SUPER_ADMIN_HASH_B64, null)
        return !salt.isNullOrBlank() && !hash.isNullOrBlank()
    }

    fun setupSuperAdminPin(context: Context, rawPin: String): Boolean {
        val pin = rawPin.trim()
        if (!isValidSuperAdminPin(pin)) return false

        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash("super_admin", pin, salt)

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUPER_ADMIN_SALT_B64, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_SUPER_ADMIN_HASH_B64, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifySuperAdminPin(context: Context, rawPin: String): Boolean {
        val pin = rawPin.trim()
        if (!isValidSuperAdminPin(pin)) return false

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_SUPER_ADMIN_SALT_B64, null) ?: return false
        val storedHashB64 = prefs.getString(KEY_SUPER_ADMIN_HASH_B64, null) ?: return false

        return try {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val storedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
            val candidateHash = deriveHash("super_admin", pin, salt)
            MessageDigest.isEqual(storedHash, candidateHash)
        } catch (_: Exception) {
            false
        }
    }

    fun changeSuperAdminPin(
        context: Context,
        currentPin: String,
        newPin: String,
    ): Boolean {
        if (!verifySuperAdminPin(context, currentPin)) return false
        return setupSuperAdminPin(context, newPin)
    }

    fun resetSuperAdminPin(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SUPER_ADMIN_SALT_B64)
            .remove(KEY_SUPER_ADMIN_HASH_B64)
            .apply()
    }

    private fun deriveHash(normUserId: String, pin: String, salt: ByteArray): ByteArray {
        val secretChars = "$normUserId:$pin".toCharArray()
        val spec = PBEKeySpec(secretChars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            secretChars.fill('\u0000')
        }
    }
}

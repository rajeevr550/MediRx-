package com.example.admin.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Generates signed multi-device subscription codes:
 * MRX2-<PLAN>-<TARGET8>-D<MAX3>-<NONCE4>-<SIG8>
 * where MAX3 is 000 (Unlimited) or 001..999 devices.
 */
object OfflineLicenseKeyGenerator {
    private const val LICENSE_SECRET = "MEDIRX_SUB_2026_SECRET_V1"
    const val UNIVERSAL_TARGET = "ALL00000"

    fun normalizeTargetHex(installId: String): String {
        val hex = installId.uppercase()
            .removePrefix("MRX-")
            .replace("-", "")
            .filter { it in '0'..'9' || it in 'A'..'F' }
        return hex.padEnd(8, '0').take(8)
    }

    fun generateKey(
        plan: LicensePlan,
        targetInstallId: String = "",
        universal: Boolean = true,
        maxDevices: Int = 1,
    ): String {
        val cleanMax = maxDevices.coerceIn(0, 999)
        val targetHex = if (universal || cleanMax != 1 || targetInstallId.isBlank()) {
            UNIVERSAL_TARGET
        } else {
            normalizeTargetHex(targetInstallId)
        }
        val devToken = "D%03d".format(cleanMax)
        val nonceBytes = ByteArray(2).also { SecureRandom().nextBytes(it) }
        val nonce = nonceBytes.joinToString("") { "%02X".format(it) }
        val payload = "$LICENSE_SECRET|${plan.code}|$targetHex|$devToken|$nonce"
        val sig = sha256Hex(payload).take(8)
        return "MRX2-${plan.code}-$targetHex-$devToken-$nonce-$sig"
    }

    fun codeHash(fullCode: String): String {
        return sha256Hex(fullCode.trim().uppercase().replace(" ", ""))
    }

    fun formatDeviceLimitLabel(maxDevices: Int): String = when {
        maxDevices <= 0 -> "Unlimited Devices"
        maxDevices == 1 -> "1 Device"
        else -> "$maxDevices Devices"
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }
    }
}

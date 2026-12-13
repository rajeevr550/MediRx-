package com.example.admin.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Generates offline signed license keys (MRX1-<PLAN>-<TARGET8>-<NONCE4>-<SIG8>)
 * cryptographically compatible with MediRx Pro Customer Android App & Web App.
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
        universal: Boolean = false,
    ): String {
        val targetHex = if (universal || targetInstallId.isBlank()) {
            UNIVERSAL_TARGET
        } else {
            normalizeTargetHex(targetInstallId)
        }
        val nonceBytes = ByteArray(2).also { SecureRandom().nextBytes(it) }
        val nonce = nonceBytes.joinToString("") { "%02X".format(it) }
        val payload = "$LICENSE_SECRET|${plan.code}|$targetHex|$nonce"
        val sig = sha256Hex(payload).take(8)
        return "MRX1-${plan.code}-$targetHex-$nonce-$sig"
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02X".format(it) }
    }
}

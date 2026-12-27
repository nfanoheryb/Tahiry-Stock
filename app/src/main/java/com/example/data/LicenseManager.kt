package com.example.data

import java.security.MessageDigest

data class ValidatedLicense(
    val code: String,
    val plan: LicensePlan,
    val expiryMillis: Long,
    val targetCode: String,
)

object LicenseManager {
    const val OWNER_EMAIL = "nfanohery@gmail.com"
    private const val SIGNATURE_NAMESPACE = "TAHIRY-STOCK-LICENSE-SIGN-V1"

    fun isOwnerEmail(email: String): Boolean =
        email.trim().equals(OWNER_EMAIL, ignoreCase = true)

    /**
     * Generates a signed activation code for a plan and optional target shop/device code.
     * Passing blank target creates a universal code ("ALL").
     */
    fun generateCode(plan: LicensePlan, targetCode: String = ""): String {
        require(plan != LicensePlan.TRIAL) { "Tsy afaka mamorona kaody TRIAL." }
        val normalizedTarget = normalizeTarget(targetCode)
        val sig = computeSignature(plan.code, normalizedTarget)
        return "TS-${plan.code}-$normalizedTarget-$sig"
    }

    /**
     * Validates a license code against the device/shop code (or universal "ALL" codes).
     */
    fun validateCode(
        rawInput: String,
        currentShopCode: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<ValidatedLicense> {
        return runCatching {
            val cleaned = rawInput.trim().uppercase().replace(" ", "")
            val parts = cleaned.split("-")
            require(parts.size == 4 && parts[0] == "TS") {
                "Endrika kaody tsy mety. Ohatra: TS-30D-ALL-XXXXXXXX"
            }

            val plan = LicensePlan.entries.firstOrNull { it != LicensePlan.TRIAL && it.code == parts[1] }
                ?: error("Karazana lisansa tsy fantatra.")

            val target = parts[2]
            val providedSig = parts[3]
            val normalizedCurrent = normalizeTarget(currentShopCode)

            require(target == "ALL" || target == normalizedCurrent) {
                "Tsy natao ho an'ity finday/fivarotana ity io kaody io ($normalizedCurrent)."
            }

            val expectedSig = computeSignature(plan.code, target)
            require(providedSig == expectedSig) {
                "Kaody diso na tsy marina ny sonia."
            }

            val expiryMillis = if (plan == LicensePlan.LIFETIME) {
                nowMillis + (36500L * 24L * 60L * 60L * 1000L)
            } else {
                nowMillis + (plan.durationDays.toLong() * 24L * 60L * 60L * 1000L)
            }

            ValidatedLicense(
                code = cleaned,
                plan = plan,
                expiryMillis = expiryMillis,
                targetCode = target,
            )
        }
    }

    private fun normalizeTarget(raw: String): String {
        val cleaned = raw.trim().uppercase().filter { it.isLetterOrDigit() }.take(8)
        return cleaned.ifBlank { "ALL" }
    }

    private fun computeSignature(planCode: String, targetCode: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$SIGNATURE_NAMESPACE|$planCode|$targetCode".toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }
}

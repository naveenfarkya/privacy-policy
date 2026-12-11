package com.example.domain

import java.security.SecureRandom

object ReferralCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateCode(fullName: String = ""): String {
        val prefix = fullName
            .uppercase()
            .filter { it in 'A'..'Z' }
            .take(3)
            .ifEmpty { "STD" }
        val suffix = buildString {
            repeat(5) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }
        return "STUDY${prefix.take(2)}$suffix".take(10)
    }

    fun normalize(raw: String): String =
        raw.trim().uppercase().filter { it.isLetterOrDigit() }

    fun validateEligibility(
        referralSystemEnabled: Boolean,
        studentUid: String,
        studentAlreadyUsedReferral: Boolean,
        studentFirstPaymentDone: Boolean,
        referrerUid: String?,
        codeActive: Boolean
    ): String? {
        if (!referralSystemEnabled) return "Referral system is currently paused by Admin."
        if (studentAlreadyUsedReferral || studentFirstPaymentDone) {
            return "Referral coupons can only be applied on your first eligible admission payment."
        }
        if (referrerUid.isNullOrBlank() || !codeActive) {
            return "Invalid or inactive referral code."
        }
        if (referrerUid == studentUid) {
            return "Self-referral is not allowed. Please enter a friend's referral code."
        }
        return null
    }
}

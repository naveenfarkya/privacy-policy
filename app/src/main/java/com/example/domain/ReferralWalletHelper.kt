package com.example.domain

import android.content.Intent
import android.net.Uri
import com.example.data.model.Admission
import com.example.data.model.Library
import com.example.data.model.UserProfile
import java.util.Date

data class WalletRedemptionStatus(
    val balancePoints: Long,
    val requiredPoints: Long,
    val canRedeem: Boolean,
    val pointsRemaining: Long,
    val progressFraction: Float,
    val walletLibraryName: String
)

data class LibrarySwitchEligibility(
    val canSwitch: Boolean,
    val activeLibraryName: String,
    val lockedUntilDate: Date?
)

/**
 * Business logic for StudySpace's Student Referral Wallet (1 Point = ₹1),
 * automatic 1-Month Free Plan redemption, self-service Library Switching rules,
 * and live WhatsApp Support links.
 */
object ReferralWalletHelper {

    const val POINTS_PER_RUPEE: Long = 1L
    const val REDEEM_PLAN_DURATION_DAYS: Long = 30L

    /**
     * Determines how many wallet points (1 Point = ₹1) are required to redeem 1 Free Month
     * at the student's current library. Uses the library's monthly fee first, falling back
     * to the student's latest admission fee at that library if monthlyFee is 0.
     */
    fun requiredPointsForFreeMonth(
        library: Library?,
        admissions: List<Admission>
    ): Long {
        val fromLibrary = library?.monthlyFee?.takeIf { it > 0L }
        if (fromLibrary != null) return fromLibrary * POINTS_PER_RUPEE

        val libraryId = library?.id.orEmpty()
        val matchingAdmission = admissions
            .filter { libraryId.isBlank() || it.libraryId == libraryId }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
            .firstOrNull { it.originalFee > 0L || it.finalPayableAmount > 0L }

        val fee = matchingAdmission?.originalFee?.takeIf { it > 0L }
            ?: matchingAdmission?.finalPayableAmount?.takeIf { it > 0L }
            ?: 0L
        return fee * POINTS_PER_RUPEE
    }

    fun evaluateWalletStatus(
        profile: UserProfile,
        library: Library?,
        admissions: List<Admission>
    ): WalletRedemptionStatus {
        val balance = profile.walletPoints.coerceAtLeast(0L)
        val required = requiredPointsForFreeMonth(library, admissions)
        val canRedeem = required > 0L && balance >= required && library != null
        val remaining = if (required > 0L) (required - balance).coerceAtLeast(0L) else 0L
        val progress = if (required > 0L) {
            (balance.toFloat() / required.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val libName = library?.libraryName?.takeIf { it.isNotBlank() }
            ?: profile.walletLibraryName
        return WalletRedemptionStatus(
            balancePoints = balance,
            requiredPoints = required,
            canRedeem = canRedeem,
            pointsRemaining = remaining,
            progressFraction = progress,
            walletLibraryName = libName
        )
    }

    /**
     * A student can switch to another library ONLY after their active plan expires.
     * While ANY active unexpired plan exists, switching is blocked.
     */
    fun evaluateLibrarySwitchEligibility(
        admissions: List<Admission>,
        now: Date = Date()
    ): LibrarySwitchEligibility {
        val activeUnexpired = admissions
            .filter { StudentPlanEligibilityHelper.isAdmissionActiveAndUnexpired(it, now) }
            .maxByOrNull { it.expiryDate?.toDate()?.time ?: 0L }

        return if (activeUnexpired != null) {
            LibrarySwitchEligibility(
                canSwitch = false,
                activeLibraryName = activeUnexpired.libraryName,
                lockedUntilDate = activeUnexpired.expiryDate?.toDate()
            )
        } else {
            LibrarySwitchEligibility(
                canSwitch = true,
                activeLibraryName = "",
                lockedUntilDate = null
            )
        }
    }

    /**
     * Normalizes an Indian or international phone number into pure digits suitable for https://wa.me/<digits>.
     */
    fun normalizeWhatsAppNumber(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            digits.length in 11..15 -> digits
            else -> ""
        }
    }

    fun buildWhatsAppChatIntent(phoneNumber: String, prefilledMessage: String): Intent? {
        val normalized = normalizeWhatsAppNumber(phoneNumber)
        if (normalized.isBlank()) return null
        val encodedMsg = Uri.encode(prefilledMessage.trim())
        val uri = Uri.parse("https://wa.me/$normalized?text=$encodedMsg")
        return Intent(Intent.ACTION_VIEW, uri)
    }
}

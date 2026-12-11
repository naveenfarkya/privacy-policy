package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

data class FeeBreakdown(
    val grossFee: Long,
    val planDiscount: Long,
    val referralDiscount: Long,
    val totalStudentDiscount: Long,
    val finalPayableAmount: Long
)

data class CommissionBreakdown(
    val grossFee: Long,
    val studentDiscount: Long,
    val actualCollected: Long,
    val commissionPercent: Long,
    val platformCommission: Long,
    val ownerPayable: Long,
    val referralCashbackLiability: Long
)

data class LedgerSettlementResult(
    val newAlreadyPaid: Long,
    val newRemainingPayout: Long,
    val settlementStatus: String,
    val isPartial: Boolean
)

object AccountingEngine {

    fun calculatePlanFinalPrice(originalPrice: Long, discountAmount: Long): Long {
        val safeOriginal = max(0L, originalPrice)
        val safeDiscount = discountAmount.coerceIn(0L, safeOriginal)
        return safeOriginal - safeDiscount
    }

    fun calculateAdmissionFee(
        originalFee: Long,
        planDiscount: Long,
        referralDiscount: Long
    ): FeeBreakdown {
        val safeOriginal = max(0L, originalFee)
        val safePlanDiscount = planDiscount.coerceIn(0L, safeOriginal)
        val priceAfterPlan = safeOriginal - safePlanDiscount
        val safeReferralDiscount = referralDiscount.coerceIn(0L, priceAfterPlan)
        val finalPayable = priceAfterPlan - safeReferralDiscount
        return FeeBreakdown(
            grossFee = safeOriginal,
            planDiscount = safePlanDiscount,
            referralDiscount = safeReferralDiscount,
            totalStudentDiscount = safePlanDiscount + safeReferralDiscount,
            finalPayableAmount = finalPayable
        )
    }

    /**
     * Commission is computed on the library's plan fee after plan discount (owner's gross receivable)
     * so referral discounts funded by StudySpace stay cleanly separated from library owner earnings.
     * Example: Monthly Fee = ₹1,000, Commission 10% = ₹100, Owner Payable = ₹900.
     */
    fun calculateCommission(
        originalFee: Long,
        planDiscount: Long,
        referralDiscount: Long,
        commissionPercent: Long,
        referralCashbackLiability: Long
    ): CommissionBreakdown {
        val fee = calculateAdmissionFee(originalFee, planDiscount, referralDiscount)
        val libraryNetFee = max(0L, fee.grossFee - fee.planDiscount)
        val safeRate = commissionPercent.coerceIn(0L, 50L)
        val commission = ((libraryNetFee.toDouble() * safeRate.toDouble()) / 100.0).roundToLong()
        val ownerPayable = max(0L, libraryNetFee - commission)
        return CommissionBreakdown(
            grossFee = fee.grossFee,
            studentDiscount = fee.totalStudentDiscount,
            actualCollected = fee.finalPayableAmount,
            commissionPercent = safeRate,
            platformCommission = commission,
            ownerPayable = ownerPayable,
            referralCashbackLiability = max(0L, referralCashbackLiability)
        )
    }

    fun applyOwnerPayout(
        netOwnerEarnings: Long,
        carryForwardIn: Long,
        currentAlreadyPaid: Long,
        payoutAmount: Long
    ): LedgerSettlementResult {
        val totalDue = max(0L, netOwnerEarnings + carryForwardIn)
        val safePayout = max(1L, payoutAmount)
        val newAlreadyPaid = currentAlreadyPaid + safePayout
        val remaining = max(0L, totalDue - newAlreadyPaid)
        val status = when {
            remaining == 0L -> "PAID"
            newAlreadyPaid > 0L -> "PARTIALLY_PAID"
            else -> "OPEN"
        }
        return LedgerSettlementResult(
            newAlreadyPaid = newAlreadyPaid,
            newRemainingPayout = remaining,
            settlementStatus = status,
            isPartial = remaining > 0L
        )
    }

    fun formatInr(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
        return "₹${formatter.format(amount)}"
    }

    fun currentAccountingMonth(date: Date = Date()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(date)
    }

    fun ledgerDocumentId(ownerId: String, accountingMonth: String): String {
        return "${ownerId}_${accountingMonth}"
    }
}

package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    STUDENT, OWNER, ADMIN;
    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class StudentGender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");
    companion object {
        fun fromRaw(raw: String?): StudentGender =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MALE

        fun fromRawOrNull(raw: String?): StudentGender? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("Active"),
    PENDING_APPROVAL("Pending Approval"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended"),
    REMOVED("Removed");
    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_APPROVAL
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING_APPROVAL("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended"),
    REMOVED("Removed");
    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_APPROVAL
    }
}

enum class PlanDurationType(val label: String, val defaultDays: Int) {
    PER_HOUR("Per Hour", 1),
    DAILY("Daily", 1),
    MONTHLY("Monthly", 30),
    THREE_MONTHS("3 Months", 90),
    SIX_MONTHS("6 Months", 180),
    TWELVE_MONTHS("12 Months", 365);
    companion object {
        fun fromRaw(raw: String?): PlanDurationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

enum class AdmissionStatus(val label: String) {
    PENDING_PAYMENT("Pending Payment"),
    PENDING_VERIFICATION("Pending Verification"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    ACTIVE("Active"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled");
    companion object {
        fun fromRaw(raw: String?): AdmissionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_PAYMENT
    }
}

enum class BankVerificationStatus(val label: String) {
    PENDING("Pending Verification"),
    VERIFIED("Verified"),
    REJECTED("Rejected");
    companion object {
        fun fromRaw(raw: String?): BankVerificationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SettlementStatus(val label: String) {
    OPEN("Open"),
    PARTIALLY_PAID("Partially Paid"),
    PAID("Paid");
    companion object {
        fun fromRaw(raw: String?): SettlementStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class CashbackStatus(val label: String) {
    PENDING_APPROVAL("Pending Approval"),
    APPROVED("Approved"),
    PAID("Paid"),
    REJECTED("Rejected");
    companion object {
        fun fromRaw(raw: String?): CashbackStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_APPROVAL
    }
}

enum class PaymentProviderType {
    MANUAL_QR, RAZORPAY, UPI_AUTO;
    companion object {
        fun fromRaw(raw: String?): PaymentProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL_QR
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val role: String = UserRole.STUDENT.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val fullName: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val dateOfBirth: String = "",
    val gender: String = "",
    val state: String = "",
    val district: String = "",
    val city: String = "",
    val pincode: String = "",
    val referralCode: String = "",
    val usedReferralCode: String = "",
    val referredByLibraryId: String = "",
    val walletPoints: Long = 0L,
    val walletLibraryId: String = "",
    val walletLibraryName: String = "",
    val totalReferralPointsEarned: Long = 0L,
    val firstEligiblePaymentCompleted: Boolean = false,
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
    val parsedStatus: AccountStatus get() = AccountStatus.fromRaw(accountStatus)
    val parsedGender: StudentGender? get() = StudentGender.fromRawOrNull(gender)
}

@Keep
@IgnoreExtraProperties
data class Library(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val libraryName: String = "",
    val description: String = "",
    val state: String = "",
    val district: String = "",
    val city: String = "",
    val pincode: String = "",
    val completeAddress: String = "",
    val contactNumber: String = "",
    val openingTime: String = "06:00 AM",
    val closingTime: String = "11:00 PM",
    val totalSeats: Long = 0L,
    val availableSeats: Long = 0L,
    val facilities: List<String> = emptyList(),
    val monthlyFee: Long = 0L,
    val hourlyFee: Long = 0L,
    val coverPhotoBase64: String = "",
    val galleryPhotosBase64: List<String> = emptyList(),
    val approvalStatus: String = ApprovalStatus.PENDING_APPROVAL.name,
    val active: Boolean = false,
    val averageRating: Double = 0.0,
    val reviewCount: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAccuracyMeters: Double = 0.0,
    val locationVerifiedAt: Timestamp? = null,
    val referralProgramEnabled: Boolean = false,
    val referralRewardOffer: String = "",
    val referralRewardAmountInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedApprovalStatus: ApprovalStatus get() = ApprovalStatus.fromRaw(approvalStatus)

    fun hasExactGpsLocation(): Boolean =
        latitude in -90.0..90.0 &&
            longitude in -180.0..180.0 &&
            (kotlin.math.abs(latitude) > 0.0001 || kotlin.math.abs(longitude) > 0.0001)

    fun activeReferralOfferSummary(): String = when {
        !referralProgramEnabled -> ""
        referralRewardOffer.isNotBlank() -> referralRewardOffer.trim()
        referralRewardAmountInr > 0L -> "₹$referralRewardAmountInr Off Next Month Fee"
        else -> "Special Referral Reward"
    }
}

@Keep
@IgnoreExtraProperties
data class LibrarySeatSlot(
    @DocumentId val id: String = "",
    val libraryId: String = "",
    val ownerId: String = "",
    val seatNumber: Long = 0L,
    val gender: String = StudentGender.MALE.name,
    val studentId: String = "",
    val admissionId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedGender: StudentGender get() = StudentGender.fromRaw(gender)
}

@Keep
@IgnoreExtraProperties
data class LibraryReview(
    @DocumentId val id: String = "",
    val libraryId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LibraryPlan(
    @DocumentId val id: String = "",
    val libraryId: String = "",
    val ownerId: String = "",
    val planName: String = "",
    val durationType: String = PlanDurationType.MONTHLY.name,
    val durationDays: Long = 30L,
    val originalPrice: Long = 0L,
    val discountAmount: Long = 0L,
    val finalPrice: Long = 0L,
    val description: String = "",
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedDurationType: PlanDurationType get() = PlanDurationType.fromRaw(durationType)
}

@Keep
@IgnoreExtraProperties
data class OwnerBankDetails(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val upiId: String = "",
    val verificationStatus: String = BankVerificationStatus.PENDING.name,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedVerificationStatus: BankVerificationStatus
        get() = BankVerificationStatus.fromRaw(verificationStatus)
}

@Keep
@IgnoreExtraProperties
data class Admission(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentMobile: String = "",
    val studentEmail: String = "",
    val studentDob: String = "",
    val studentGender: String = "",
    val seatNumber: Long = 0L,
    val claimableByStudent: Boolean = false,
    val libraryId: String = "",
    val libraryName: String = "",
    val ownerId: String = "",
    val planId: String = "",
    val planName: String = "",
    val planDurationType: String = PlanDurationType.MONTHLY.name,
    val planDurationDays: Long = 30L,
    val originalFee: Long = 0L,
    val planDiscount: Long = 0L,
    val referralCodeApplied: String = "",
    val referrerUserId: String = "",
    val referredByStudentName: String = "",
    val ownerReferralRewardStatus: String = "",
    val referralPointsAwarded: Long = 0L,
    val referralPointsCredited: Boolean = false,
    val paidViaWalletPoints: Long = 0L,
    val referralDiscount: Long = 0L,
    val finalPayableAmount: Long = 0L,
    val utrNumber: String = "",
    val paymentScreenshotBase64: String = "",
    val paymentDate: Timestamp? = null,
    val status: String = AdmissionStatus.PENDING_PAYMENT.name,
    val startDate: Timestamp? = null,
    val expiryDate: Timestamp? = null,
    val nextFeeDueDate: Timestamp? = null,
    val adminNote: String = "",
    val paymentProcessed: Boolean = false,
    val accountingMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AdmissionStatus get() = AdmissionStatus.fromRaw(status)
    val parsedGender: StudentGender? get() = StudentGender.fromRawOrNull(studentGender)
    val isReferredByStudent: Boolean get() = referralCodeApplied.isNotBlank() && referrerUserId.isNotBlank()
    val isOwnerReferralRewarded: Boolean get() = ownerReferralRewardStatus.equals("REWARDED", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val admissionId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val libraryId: String = "",
    val libraryName: String = "",
    val ownerId: String = "",
    val planName: String = "",
    val grossFee: Long = 0L,
    val studentDiscount: Long = 0L,
    val actualCollected: Long = 0L,
    val commissionPercent: Long = 10L,
    val platformCommission: Long = 0L,
    val ownerPayable: Long = 0L,
    val referralCashbackLiability: Long = 0L,
    val utrNumber: String = "",
    val paymentProvider: String = PaymentProviderType.MANUAL_QR.name,
    val accountingMonth: String = "",
    val adminNote: String = "",
    val verifiedByAdminId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OwnerMonthlyLedger(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val libraryId: String = "",
    val libraryName: String = "",
    val accountingMonth: String = "",
    val totalAdmissions: Long = 0L,
    val grossFees: Long = 0L,
    val studentDiscounts: Long = 0L,
    val actualCollection: Long = 0L,
    val platformCommission: Long = 0L,
    val netOwnerEarnings: Long = 0L,
    val carryForwardIn: Long = 0L,
    val alreadyPaidAmount: Long = 0L,
    val remainingPayout: Long = 0L,
    val settlementStatus: String = SettlementStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedSettlementStatus: SettlementStatus
        get() = SettlementStatus.fromRaw(settlementStatus)
}

@Keep
@IgnoreExtraProperties
data class OwnerPayout(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val libraryName: String = "",
    val ledgerId: String = "",
    val accountingMonth: String = "",
    val payoutAmount: Long = 0L,
    val transactionId: String = "",
    val payoutDate: Timestamp? = null,
    val internalNote: String = "",
    val partialPayout: Boolean = false,
    val paidByAdminId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val ownerUserId: String = "",
    val ownerName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val admissionId: String = "",
    val referralCode: String = "",
    val referrerUserId: String = "",
    val referrerName: String = "",
    val referredUserId: String = "",
    val referredUserName: String = "",
    val studentDiscountAmount: Long = 0L,
    val cashbackAmount: Long = 0L,
    val cashbackStatus: String = CashbackStatus.PENDING_APPROVAL.name,
    val adminNote: String = "",
    val payoutTransactionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCashbackStatus: CashbackStatus get() = CashbackStatus.fromRaw(cashbackStatus)
}

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "settings",
    val manualPaymentsEnabled: Boolean = true,
    val upiId: String = "",
    val payeeName: String = "StudySpace",
    val paymentInstructions: String = "Tap Pay Now via UPI App to open GPay, PhonePe, or Paytm directly. Your UTR / Transaction ID will auto-fill when available, or enter it manually for fast Admin approval.",
    val qrCodeBase64: String = "",
    val commissionPercent: Long = 10L,
    val referralSystemEnabled: Boolean = true,
    val referralDiscountAmount: Long = 100L,
    val referralCashbackAmount: Long = 100L,
    val festivalOfferEnabled: Boolean = false,
    val festivalOfferTitle: String = "",
    val festivalOfferDescription: String = "",
    val festivalDiscountPercent: Long = 0L,
    val festivalFlatDiscountInr: Long = 0L,
    val festivalValidUntilLabel: String = "",
    val supportWhatsAppNumber: String = "",
    val supportEmail: String = "nitinfarkya0248@gmail.com",
    val privacyPolicyText: String = "",
    val termsText: String = "",
    val privacyPolicyUrl: String = "https://gen-lang-client-0162444314.web.app/privacy-policy.html",
    val termsUrl: String = "https://gen-lang-client-0162444314.web.app/terms.html",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SoftwarePlan(
    @DocumentId val id: String = "",
    val planName: String = "",
    val durationDays: Long = 30L,
    val priceInr: Long = 499L,
    val badge: String = "",
    val description: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    val legacyPlanType: String = SubscriptionPlanType.CUSTOM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val monthlyEquivalentInr: Long
        get() {
            val months = (durationDays.toDouble() / 30.0).coerceAtLeast(1.0)
            return kotlin.math.round(priceInr.toDouble() / months).toLong().coerceAtLeast(1L)
        }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "SYSTEM",
    val read: Boolean = false,
    val relatedEntityId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAlert(
    @DocumentId val id: String = "",
    val senderUserId: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "NEW_PAYMENT_REQUEST",
    val relatedEntityId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class SubscriptionPlanType(
    val label: String,
    val priceInr: Long,
    val monthlyEquivalentInr: Long,
    val durationDays: Long,
    val badge: String
) {
    FREE_TRIAL("1st Month Free Trial", 0L, 0L, 30L, "30 Days Free"),
    MONTHLY_499("Monthly Plan", 499L, 499L, 30L, "₹499 / month"),
    YEARLY_299("Yearly Plan", 3588L, 299L, 365L, "₹299/mo • Save ₹2,400"),
    CUSTOM("Custom Plan", 499L, 499L, 30L, "Custom Subscription");

    companion object {
        fun fromRaw(raw: String?): SubscriptionPlanType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE_TRIAL
    }
}

enum class SubscriptionStatus(val label: String) {
    TRIAL_ACTIVE("Free Trial Active"),
    ACTIVE("Plan Active"),
    PENDING_APPROVAL("Pending Admin Approval"),
    EXPIRED("Plan Expired"),
    REJECTED("Payment Rejected");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPIRED
    }
}

enum class SubscriptionPaymentStatus(val label: String) {
    PENDING_VERIFICATION("Pending Verification"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): SubscriptionPaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_VERIFICATION
    }
}

@Keep
@IgnoreExtraProperties
data class OwnerSubscription(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val libraryId: String = "",
    val libraryName: String = "",
    val planType: String = SubscriptionPlanType.FREE_TRIAL.name,
    val status: String = SubscriptionStatus.TRIAL_ACTIVE.name,
    val trialStartDate: Timestamp? = null,
    val trialEndDate: Timestamp? = null,
    val subscriptionStartDate: Timestamp? = null,
    val subscriptionEndDate: Timestamp? = null,
    val lastPaymentId: String = "",
    val lastAmountPaid: Long = 0L,
    val adminNote: String = "",
    val preferredPlanType: String = SubscriptionPlanType.YEARLY_299.name,
    val autoRenewReminderEnabled: Boolean = true,
    val activePlanId: String = "",
    val activePlanName: String = "",
    val activeDurationDays: Long = 0L,
    val lockedPlanId: String = "",
    val lockedPlanName: String = "",
    val lockedPriceInr: Long = 0L,
    val lockedDurationDays: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPreferredPlanType: SubscriptionPlanType
        get() = SubscriptionPlanType.fromRaw(preferredPlanType).let {
            if (it == SubscriptionPlanType.MONTHLY_499 || it == SubscriptionPlanType.YEARLY_299 || it == SubscriptionPlanType.CUSTOM) it
            else SubscriptionPlanType.YEARLY_299
        }
    val parsedPlanType: SubscriptionPlanType get() = SubscriptionPlanType.fromRaw(planType)
    val parsedStatus: SubscriptionStatus get() = SubscriptionStatus.fromRaw(status)

    fun displayPlanName(): String =
        activePlanName.trim().ifBlank { parsedPlanType.label }

    fun hasGrandfatheredPriceLock(): Boolean =
        lockedPriceInr > 0L && lockedDurationDays > 0L

    fun activeUntilMillis(): Long {
        val subMs = subscriptionEndDate?.toDate()?.time ?: 0L
        val trialMs = trialEndDate?.toDate()?.time ?: 0L
        return maxOf(subMs, trialMs)
    }

    fun isPanelUnlocked(nowMs: Long = System.currentTimeMillis()): Boolean {
        val st = parsedStatus
        if (st == SubscriptionStatus.TRIAL_ACTIVE) {
            val end = trialEndDate?.toDate()?.time ?: 0L
            return end > nowMs
        }
        if (st == SubscriptionStatus.ACTIVE) {
            val end = subscriptionEndDate?.toDate()?.time ?: 0L
            return end > nowMs
        }
        // If owner renewed early while still inside an active trial/paid window, keep unlocked until expiry
        if (st == SubscriptionStatus.PENDING_APPROVAL) {
            return activeUntilMillis() > nowMs
        }
        return false
    }

    fun daysRemaining(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = activeUntilMillis() - nowMs
        if (diff <= 0L) return 0L
        return ((diff + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
    }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPayment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val libraryId: String = "",
    val libraryName: String = "",
    val planType: String = SubscriptionPlanType.MONTHLY_499.name,
    val planId: String = "",
    val planName: String = "",
    val amount: Long = 499L,
    val originalAmount: Long = 0L,
    val festivalOfferTitle: String = "",
    val durationDays: Long = 30L,
    val utrNumber: String = "",
    val paymentScreenshotBase64: String = "",
    val status: String = SubscriptionPaymentStatus.PENDING_VERIFICATION.name,
    val adminNote: String = "",
    val verifiedByAdminId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPlanType: SubscriptionPlanType get() = SubscriptionPlanType.fromRaw(planType)
    val parsedStatus: SubscriptionPaymentStatus get() = SubscriptionPaymentStatus.fromRaw(status)

    fun displayPlanName(): String =
        planName.trim().ifBlank { parsedPlanType.label }
}

@Keep
@IgnoreExtraProperties
data class StudentStudyGoal(
    @DocumentId val id: String = "current",
    val userId: String = "",
    val targetExam: String = "MP Police",
    val selectedSubject: String = "MP GK & Current Affairs",
    val language: String = "English",
    val dailyGoalMinutes: Long = 240L,
    val dailyQuizTarget: Long = 10L,
    val todayDateKey: String = "",
    val todayStudiedMinutes: Long = 0L,
    val todayQuizzesCompleted: Long = 0L,
    val todayCorrectAnswers: Long = 0L,
    val totalQuizzesAttempted: Long = 0L,
    val totalCorrectAnswers: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ExamQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

enum class ChatTopicType(val label: String) {
    QUERY("Query"),
    COMPLAINT("Complaint"),
    INFO("Information");
    companion object {
        fun fromRaw(raw: String?): ChatTopicType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: QUERY
    }
}

enum class ChatThreadStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved");
    companion object {
        fun fromRaw(raw: String?): ChatThreadStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryChatThread(
    @DocumentId val id: String = "",
    val libraryId: String = "",
    val libraryName: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentMobile: String = "",
    val topicType: String = ChatTopicType.QUERY.name,
    val subject: String = "",
    val status: String = ChatThreadStatus.OPEN.name,
    val lastMessageText: String = "",
    val lastSenderRole: String = UserRole.STUDENT.name,
    val unreadByOwner: Boolean = true,
    val unreadByStudent: Boolean = false,
    val resolvedByOwnerId: String = "",
    val resolvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTopicType: ChatTopicType get() = ChatTopicType.fromRaw(topicType)
    val parsedStatus: ChatThreadStatus get() = ChatThreadStatus.fromRaw(status)
    val isResolved: Boolean get() = parsedStatus == ChatThreadStatus.RESOLVED
}

@Keep
@IgnoreExtraProperties
data class LibraryChatMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val libraryId: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.STUDENT.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class LibraryExpenseCategory(
    val label: String,
    val localHint: String,
    val defaultRecurring: Boolean
) {
    RENT("Rent", "Monthly library rent", true),
    CLEANING("Cleaning", "Monthly housekeeping & cleaning", true),
    WATER("Water", "RO / drinking water supply", true),
    INTERNET("Wi-Fi / Internet", "Broadband / fiber bill", true),
    ELECTRICITY("Electricity", "Power & AC bill", true),
    STAFF("Staff Salary", "Desk / helper salary", true),
    MAINTENANCE("Maintenance", "Repairs, lighting, chairs, AC service", false),
    OTHER("Other Expense", "Newspapers, printing, stationery, misc", false);

    companion object {
        fun fromRaw(raw: String?): LibraryExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryExpense(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val libraryId: String = "",
    val expenseMonth: String = "",
    val category: String = LibraryExpenseCategory.RENT.name,
    val title: String = "",
    val amount: Long = 0L,
    val note: String = "",
    val recurring: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: LibraryExpenseCategory get() = LibraryExpenseCategory.fromRaw(category)

    fun displayTitle(): String = title.trim().ifBlank { parsedCategory.label }
}

object ExamCatalog {
    val exams: List<String> = listOf(
        "MP Police",
        "UPSC",
        "MPPSC / State PSC",
        "SSC CGL / CHSL",
        "Banking (IBPS / SBI)",
        "Railways (RRB)",
        "NEET / JEE",
        "Other"
    )

    fun subjectsForExam(exam: String): List<String> = when (exam) {
        "MP Police" -> listOf(
            "MP GK & Current Affairs",
            "General Knowledge",
            "Reasoning & Mental Ability",
            "Mathematics",
            "General Science"
        )
        "UPSC" -> listOf(
            "Indian Polity",
            "Modern History",
            "Geography & Environment",
            "Indian Economy",
            "Current Affairs",
            "CSAT Aptitude"
        )
        "MPPSC / State PSC" -> listOf(
            "MP History & Culture",
            "Indian Polity & Constitution",
            "Geography",
            "Science & Tech",
            "Current Affairs"
        )
        "SSC CGL / CHSL" -> listOf(
            "Quantitative Aptitude",
            "General Intelligence & Reasoning",
            "English Comprehension",
            "General Awareness"
        )
        "Banking (IBPS / SBI)" -> listOf(
            "Quantitative Aptitude",
            "Logical Reasoning",
            "English Language",
            "Banking & Financial Awareness"
        )
        "Railways (RRB)" -> listOf(
            "General Science",
            "Mathematics",
            "General Intelligence",
            "General Awareness"
        )
        "NEET / JEE" -> listOf(
            "Physics",
            "Chemistry",
            "Biology",
            "Mathematics"
        )
        else -> listOf(
            "General Knowledge",
            "Reasoning",
            "Mathematics",
            "General Science",
            "Current Affairs",
            "English / Hindi"
        )
    }
}


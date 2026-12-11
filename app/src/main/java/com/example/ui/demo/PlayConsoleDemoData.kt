package com.example.ui.demo

import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.AppNotification
import com.example.data.model.ApprovalStatus
import com.example.data.model.ChatThreadStatus
import com.example.data.model.ChatTopicType
import com.example.data.model.ExamQuizQuestion
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
import com.example.data.model.LibraryPlan
import com.example.data.model.LibraryReview
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlanDurationType
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.StudentGender
import com.example.data.model.StudentStudyGoal
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.OwnerFinanceCalculator
import com.example.ui.auth.StudySpaceLegalContent
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PlayDemoRole { STUDENT, OWNER }

/**
 * Play Console Reviewer Demo Accounts (Email + Password) for testing only.
 * Regular Library Owners and Students authenticate via Google Sign-In.
 * Sandboxed in memory so reviewers can inspect active Student & Owner flows without
 * requiring Email/Password Auth provisioning or mutating live production records.
 */
object PlayConsoleDemoAuthenticator {
    const val STUDENT_EMAIL = "student.demo@studyspace.app"
    const val OWNER_EMAIL = "owner.demo@studyspace.app"
    const val DEMO_PASSWORD = "StudySpace@2026"

    fun authenticate(email: String, password: String): PlayDemoRole? {
        val cleanEmail = email.trim().lowercase(Locale.ENGLISH)
        val cleanPass = password.trim()
        if (cleanPass != DEMO_PASSWORD) return null
        return when (cleanEmail) {
            STUDENT_EMAIL -> PlayDemoRole.STUDENT
            OWNER_EMAIL -> PlayDemoRole.OWNER
            else -> null
        }
    }
}

object PlayConsoleDemoSeed {
    private const val DAY_MS = 86_400_000L

    private fun offsetTs(daysFromNow: Long): Timestamp =
        Timestamp(Date(System.currentTimeMillis() + daysFromNow * DAY_MS))

    fun demoPlatformConfig(): PlatformConfig = PlatformConfig(
        id = "settings",
        manualPaymentsEnabled = true,
        upiId = "studyspace@upi",
        payeeName = "StudySpace",
        paymentInstructions = "Scan the official StudySpace QR code in any UPI app and paste your 12-digit UTR.",
        supportWhatsAppNumber = "919876543210",
        supportEmail = StudySpaceLegalContent.SUPPORT_EMAIL,
        privacyPolicyUrl = StudySpaceLegalContent.DEFAULT_PRIVACY_POLICY_URL,
        termsUrl = StudySpaceLegalContent.DEFAULT_TERMS_URL
    )

    fun demoStudentProfile(): UserProfile = UserProfile(
        id = "demo_student_uid",
        uid = "demo_student_uid",
        role = UserRole.STUDENT.name,
        accountStatus = AccountStatus.ACTIVE.name,
        fullName = "Aarav Sharma",
        mobileNumber = "9876501234",
        email = PlayConsoleDemoAuthenticator.STUDENT_EMAIL,
        dateOfBirth = "15/08/2001",
        gender = StudentGender.MALE.name,
        state = "Madhya Pradesh",
        district = "Indore",
        city = "Indore",
        pincode = "452001",
        referralCode = "AARAV100",
        walletPoints = 1000L,
        walletLibraryId = "demo_lib_central",
        walletLibraryName = "StudySpace Central Library",
        totalReferralPointsEarned = 1000L,
        referredByLibraryId = "demo_lib_central",
        createdAt = offsetTs(-45),
        updatedAt = offsetTs(-1)
    )

    fun demoOwnerProfile(): UserProfile = UserProfile(
        id = "demo_owner_uid",
        uid = "demo_owner_uid",
        role = UserRole.OWNER.name,
        accountStatus = AccountStatus.ACTIVE.name,
        fullName = "Rajesh Verma",
        mobileNumber = "9826012345",
        email = PlayConsoleDemoAuthenticator.OWNER_EMAIL,
        dateOfBirth = "10/03/1988",
        gender = StudentGender.MALE.name,
        state = "Madhya Pradesh",
        district = "Indore",
        city = "Indore",
        pincode = "452001",
        referralCode = "OWNER500",
        createdAt = offsetTs(-120),
        updatedAt = offsetTs(-1)
    )

    fun demoLibraries(): List<Library> = listOf(
        Library(
            id = "demo_lib_central",
            ownerId = "demo_owner_uid",
            ownerName = "Rajesh Verma",
            libraryName = "StudySpace Central Library",
            description = "Quiet AC reading hall with individual charging sockets, high-speed fiber Wi-Fi, RO water, and CCTV security.",
            state = "Madhya Pradesh",
            district = "Indore",
            city = "Indore",
            pincode = "452001",
            completeAddress = "2nd Floor, Vidya Bhawan, Vijay Nagar Square, Indore",
            latitude = 22.7533,
            longitude = 75.8937,
            locationAccuracyMeters = 8.0,
            contactNumber = "9826012345",
            openingTime = "06:00 AM",
            closingTime = "11:00 PM",
            totalSeats = 40L,
            availableSeats = 14L,
            facilities = listOf("AC", "High-Speed Wi-Fi", "Power Socket", "RO Water", "CCTV", "Locker", "Parking"),
            monthlyFee = 1000L,
            hourlyFee = 40L,
            approvalStatus = ApprovalStatus.APPROVED.name,
            active = true,
            averageRating = 4.8,
            reviewCount = 24L,
            referralProgramEnabled = true,
            referralRewardOffer = "100 Wallet Points (= ₹100) per friend joined",
            referralRewardAmountInr = 100L,
            createdAt = offsetTs(-120),
            updatedAt = offsetTs(-1)
        ),
        Library(
            id = "demo_lib_scholars",
            ownerId = "demo_owner_2",
            ownerName = "Priya Tiwari",
            libraryName = "Scholars Hub Library",
            description = "Peaceful study zone near Bhanwarkuan for UPSC, MPPSC & SSC aspirants with ergonomic chairs.",
            state = "Madhya Pradesh",
            district = "Indore",
            city = "Indore",
            pincode = "452014",
            completeAddress = "Near Bhanwarkuan Square, AB Road, Indore",
            latitude = 22.6926,
            longitude = 75.8676,
            locationAccuracyMeters = 10.0,
            contactNumber = "9893055566",
            openingTime = "07:00 AM",
            closingTime = "10:30 PM",
            totalSeats = 32L,
            availableSeats = 9L,
            facilities = listOf("AC", "High-Speed Wi-Fi", "RO Water", "CCTV", "Daily Newspapers"),
            monthlyFee = 900L,
            hourlyFee = 35L,
            approvalStatus = ApprovalStatus.APPROVED.name,
            active = true,
            averageRating = 4.6,
            reviewCount = 15L,
            referralProgramEnabled = false,
            referralRewardOffer = "",
            referralRewardAmountInr = 0L,
            createdAt = offsetTs(-90),
            updatedAt = offsetTs(-2)
        )
    )

    fun demoPlans(libraryId: String = "demo_lib_central"): List<LibraryPlan> = listOf(
        LibraryPlan(
            id = "${libraryId}_plan_full",
            libraryId = libraryId,
            ownerId = "demo_owner_uid",
            planName = "Full Day Reserved Seat",
            durationType = PlanDurationType.MONTHLY.name,
            durationDays = 30L,
            originalPrice = 1200L,
            discountAmount = 200L,
            finalPrice = 1000L,
            description = "06:00 AM to 11:00 PM • Reserved seat with locker & AC",
            available = true
        ),
        LibraryPlan(
            id = "${libraryId}_plan_morning",
            libraryId = libraryId,
            ownerId = "demo_owner_uid",
            planName = "Morning Shift (6 AM - 2 PM)",
            durationType = PlanDurationType.MONTHLY.name,
            durationDays = 30L,
            originalPrice = 700L,
            discountAmount = 100L,
            finalPrice = 600L,
            description = "8 hours morning shift with Wi-Fi & RO water",
            available = true
        ),
        LibraryPlan(
            id = "${libraryId}_plan_quarter",
            libraryId = libraryId,
            ownerId = "demo_owner_uid",
            planName = "3 Months Exam Saver",
            durationType = PlanDurationType.THREE_MONTHS.name,
            durationDays = 90L,
            originalPrice = 3000L,
            discountAmount = 300L,
            finalPrice = 2700L,
            description = "Save ₹300 on full-day reserved seat for 90 days",
            available = true
        )
    )

    fun demoSeatSlots(libraryId: String = "demo_lib_central"): List<LibrarySeatSlot> = listOf(
        LibrarySeatSlot("seat_1", libraryId, "demo_owner_uid", 1L, StudentGender.MALE.name, "s_1", "adm_owner_1"),
        LibrarySeatSlot("seat_2", libraryId, "demo_owner_uid", 2L, StudentGender.FEMALE.name, "s_2", "adm_owner_2"),
        LibrarySeatSlot("seat_4", libraryId, "demo_owner_uid", 4L, StudentGender.FEMALE.name, "s_3", "adm_owner_3"),
        LibrarySeatSlot("seat_6", libraryId, "demo_owner_uid", 6L, StudentGender.MALE.name, "s_4", "adm_owner_4"),
        LibrarySeatSlot("seat_9", libraryId, "demo_owner_uid", 9L, StudentGender.FEMALE.name, "s_5", "adm_owner_5"),
        LibrarySeatSlot("seat_12", libraryId, "demo_owner_uid", 12L, StudentGender.MALE.name, "demo_student_uid", "adm_demo_student")
    )

    fun demoStudentAdmissions(): List<Admission> {
        val monthKey = OwnerFinanceCalculator.currentMonthKey()
        return listOf(
            Admission(
                id = "adm_demo_student",
                studentId = "demo_student_uid",
                studentName = "Aarav Sharma",
                studentMobile = "9876501234",
                studentEmail = PlayConsoleDemoAuthenticator.STUDENT_EMAIL,
                studentDob = "15/08/2001",
                studentGender = StudentGender.MALE.name,
                seatNumber = 12L,
                libraryId = "demo_lib_central",
                libraryName = "StudySpace Central Library",
                ownerId = "demo_owner_uid",
                planId = "demo_lib_central_plan_full",
                planName = "Full Day Reserved Seat",
                planDurationType = PlanDurationType.MONTHLY.name,
                planDurationDays = 30L,
                originalFee = 1200L,
                planDiscount = 200L,
                finalPayableAmount = 1000L,
                utrNumber = "CASH_ON_COUNTER",
                paymentDate = offsetTs(-6),
                status = AdmissionStatus.ACTIVE.name,
                startDate = offsetTs(-6),
                expiryDate = offsetTs(24),
                nextFeeDueDate = offsetTs(24),
                paymentProcessed = true,
                accountingMonth = monthKey,
                createdAt = offsetTs(-6),
                updatedAt = offsetTs(-6)
            )
        )
    }

    fun demoReferredFriends(): List<Admission> = listOf(
        Admission(
            id = "ref_friend_1",
            studentId = "friend_1",
            studentName = "Rohan Patidar",
            libraryId = "demo_lib_central",
            libraryName = "StudySpace Central Library",
            referralCodeApplied = "AARAV100",
            referrerUserId = "demo_student_uid",
            referredByStudentName = "Aarav Sharma",
            ownerReferralRewardStatus = "REWARDED",
            referralPointsAwarded = 100L,
            referralPointsCredited = true,
            status = AdmissionStatus.ACTIVE.name,
            createdAt = offsetTs(-14)
        ),
        Admission(
            id = "ref_friend_2",
            studentId = "friend_2",
            studentName = "Ananya Joshi",
            libraryId = "demo_lib_central",
            libraryName = "StudySpace Central Library",
            referralCodeApplied = "AARAV100",
            referrerUserId = "demo_student_uid",
            referredByStudentName = "Aarav Sharma",
            ownerReferralRewardStatus = "REWARDED",
            referralPointsAwarded = 100L,
            referralPointsCredited = true,
            status = AdmissionStatus.ACTIVE.name,
            createdAt = offsetTs(-5)
        )
    )

    fun demoOwnerAdmissions(): List<Admission> {
        val monthKey = OwnerFinanceCalculator.currentMonthKey()
        val todayDob = SimpleDateFormat("dd/MM/", Locale.ENGLISH).format(Date()) + "2001"
        return listOf(
            demoStudentAdmissions().first(),
            Admission(
                id = "adm_owner_2",
                studentId = "s_2",
                studentName = "Priya Chauhan",
                studentMobile = "9876541111",
                studentEmail = "priya.chauhan@example.com",
                studentDob = todayDob,
                studentGender = StudentGender.FEMALE.name,
                seatNumber = 2L,
                libraryId = "demo_lib_central",
                libraryName = "StudySpace Central Library",
                ownerId = "demo_owner_uid",
                planId = "demo_lib_central_plan_full",
                planName = "Full Day Reserved Seat",
                planDurationType = PlanDurationType.MONTHLY.name,
                planDurationDays = 30L,
                originalFee = 1000L,
                finalPayableAmount = 1000L,
                utrNumber = "CASH_ON_COUNTER",
                paymentDate = offsetTs(-10),
                status = AdmissionStatus.ACTIVE.name,
                startDate = offsetTs(-10),
                expiryDate = offsetTs(20),
                nextFeeDueDate = offsetTs(20),
                paymentProcessed = true,
                accountingMonth = monthKey,
                createdAt = offsetTs(-10)
            ),
            Admission(
                id = "adm_owner_3",
                studentId = "s_3",
                studentName = "Neha Solanki",
                studentMobile = "9876542222",
                studentEmail = "neha.solanki@example.com",
                studentGender = StudentGender.FEMALE.name,
                seatNumber = 4L,
                libraryId = "demo_lib_central",
                libraryName = "StudySpace Central Library",
                ownerId = "demo_owner_uid",
                planId = "demo_lib_central_plan_morning",
                planName = "Morning Shift (6 AM - 2 PM)",
                planDurationType = PlanDurationType.MONTHLY.name,
                planDurationDays = 30L,
                originalFee = 600L,
                finalPayableAmount = 600L,
                utrNumber = "CASH_ON_COUNTER",
                paymentDate = offsetTs(-26),
                status = AdmissionStatus.ACTIVE.name,
                startDate = offsetTs(-26),
                expiryDate = offsetTs(4),
                nextFeeDueDate = offsetTs(4),
                paymentProcessed = true,
                accountingMonth = monthKey,
                createdAt = offsetTs(-26)
            ),
            Admission(
                id = "adm_owner_4",
                studentId = "walkin_s4",
                studentName = "Karan Malviya",
                studentMobile = "9876543333",
                studentEmail = "karan.malviya@example.com",
                studentGender = StudentGender.MALE.name,
                seatNumber = 6L,
                libraryId = "demo_lib_central",
                libraryName = "StudySpace Central Library",
                ownerId = "demo_owner_uid",
                planId = "demo_lib_central_plan_quarter",
                planName = "3 Months Exam Saver",
                planDurationType = PlanDurationType.THREE_MONTHS.name,
                planDurationDays = 90L,
                originalFee = 2700L,
                finalPayableAmount = 2700L,
                utrNumber = "CASH_ON_COUNTER",
                paymentDate = offsetTs(-12),
                status = AdmissionStatus.ACTIVE.name,
                startDate = offsetTs(-12),
                expiryDate = offsetTs(78),
                nextFeeDueDate = offsetTs(78),
                paymentProcessed = true,
                accountingMonth = monthKey,
                createdAt = offsetTs(-12)
            ),
            Admission(
                id = "adm_owner_pending",
                studentId = "s_pending",
                studentName = "Vikram Rathore",
                studentMobile = "9876544444",
                studentEmail = "vikram.rathore@example.com",
                studentGender = StudentGender.MALE.name,
                seatNumber = 15L,
                libraryId = "demo_lib_central",
                libraryName = "StudySpace Central Library",
                ownerId = "demo_owner_uid",
                planId = "demo_lib_central_plan_full",
                planName = "Full Day Reserved Seat",
                planDurationType = PlanDurationType.MONTHLY.name,
                planDurationDays = 30L,
                originalFee = 1000L,
                finalPayableAmount = 1000L,
                status = AdmissionStatus.PENDING_PAYMENT.name,
                paymentProcessed = false,
                accountingMonth = monthKey,
                createdAt = offsetTs(-1)
            )
        )
    }

    fun demoOwnerSubscription(): OwnerSubscription = OwnerSubscription(
        id = "demo_owner_uid",
        ownerId = "demo_owner_uid",
        ownerName = "Rajesh Verma",
        libraryId = "demo_lib_central",
        libraryName = "StudySpace Central Library",
        planType = SubscriptionPlanType.YEARLY_299.name,
        lockedPlanId = "yearly_299",
        lockedPlanName = "Yearly Pro Plan",
        lockedPriceInr = 3588L,
        lockedDurationDays = 365L,
        status = SubscriptionStatus.ACTIVE.name,
        trialStartDate = offsetTs(-75),
        trialEndDate = offsetTs(-45),
        subscriptionStartDate = offsetTs(-45),
        subscriptionEndDate = offsetTs(320),
        lastPaymentId = "sub_pay_demo_1",
        lastAmountPaid = 3588L,
        autoRenewReminderEnabled = true,
        createdAt = offsetTs(-75),
        updatedAt = offsetTs(-45)
    )

    fun demoSubscriptionPayments(): List<SubscriptionPayment> = listOf(
        SubscriptionPayment(
            id = "sub_pay_demo_1",
            ownerId = "demo_owner_uid",
            ownerName = "Rajesh Verma",
            libraryId = "demo_lib_central",
            libraryName = "StudySpace Central Library",
            planType = SubscriptionPlanType.YEARLY_299.name,
            planId = "yearly_299",
            planName = "Yearly Pro Plan",
            amount = 3588L,
            durationDays = 365L,
            utrNumber = "429183746512",
            status = SubscriptionPaymentStatus.APPROVED.name,
            adminNote = "Verified — Yearly Plan Active",
            createdAt = offsetTs(-45),
            updatedAt = offsetTs(-45)
        )
    )

    fun demoSoftwarePlans(): List<SoftwarePlan> = listOf(
        SoftwarePlan(
            id = "monthly_499",
            planName = "Monthly Plan",
            durationDays = 30L,
            priceInr = 499L,
            badge = "Popular",
            description = "Full library seat, student & profit management for 30 days.",
            active = true,
            sortOrder = 1L,
            legacyPlanType = SubscriptionPlanType.MONTHLY_499.name
        ),
        SoftwarePlan(
            id = "yearly_299",
            planName = "Yearly Pro Plan",
            durationDays = 365L,
            priceInr = 3588L,
            badge = "Best Value • ₹299/mo",
            description = "Save ₹2,400/year with priority WhatsApp support.",
            active = true,
            sortOrder = 2L,
            legacyPlanType = SubscriptionPlanType.YEARLY_299.name
        )
    )

    fun demoExpenses(): List<LibraryExpense> {
        val month = OwnerFinanceCalculator.currentMonthKey()
        return listOf(
            LibraryExpense("exp_1", "demo_owner_uid", "demo_lib_central", month, LibraryExpenseCategory.RENT.name, "Hall Rent", 12000L, "Monthly building rent", true),
            LibraryExpense("exp_2", "demo_owner_uid", "demo_lib_central", month, LibraryExpenseCategory.ELECTRICITY.name, "AC & Power Bill", 3200L, "Electricity meter bill", true),
            LibraryExpense("exp_3", "demo_owner_uid", "demo_lib_central", month, LibraryExpenseCategory.INTERNET.name, "Fiber Wi-Fi", 999L, "200 Mbps dual-band fiber", true),
            LibraryExpense("exp_4", "demo_owner_uid", "demo_lib_central", month, LibraryExpenseCategory.WATER.name, "RO Drinking Water", 600L, "Daily chilled water", true),
            LibraryExpense("exp_5", "demo_owner_uid", "demo_lib_central", month, LibraryExpenseCategory.CLEANING.name, "Housekeeping", 1200L, "Daily cleaning staff", true)
        )
    }

    fun demoReviews(): List<LibraryReview> = listOf(
        LibraryReview(
            id = "rev_1",
            libraryId = "demo_lib_central",
            studentId = "s_2",
            studentName = "Priya Chauhan",
            rating = 5,
            comment = "Very peaceful reading hall, super clean washrooms, and fast Wi-Fi for online test series.",
            createdAt = offsetTs(-9)
        ),
        LibraryReview(
            id = "rev_2",
            libraryId = "demo_lib_central",
            studentId = "demo_student_uid",
            studentName = "Aarav Sharma",
            rating = 5,
            comment = "Comfortable seats and helpful library owner. Highly recommended for UPSC & MPPSC prep.",
            createdAt = offsetTs(-4)
        )
    )

    fun demoChatThreads(): List<LibraryChatThread> = listOf(
        LibraryChatThread(
            id = "demo_thread_1",
            libraryId = "demo_lib_central",
            libraryName = "StudySpace Central Library",
            ownerId = "demo_owner_uid",
            ownerName = "Rajesh Verma",
            studentId = "demo_student_uid",
            studentName = "Aarav Sharma",
            studentMobile = "9876501234",
            topicType = ChatTopicType.QUERY.name,
            subject = "Locker Availability Near Seat #12",
            status = ChatThreadStatus.OPEN.name,
            lastMessageText = "Yes Aarav, Locker #12 is available. Collect the key from the counter.",
            lastSenderRole = UserRole.OWNER.name,
            unreadByOwner = false,
            unreadByStudent = true,
            createdAt = offsetTs(-1),
            updatedAt = offsetTs(0)
        )
    )

    fun demoChatMessages(): List<LibraryChatMessage> = listOf(
        LibraryChatMessage(
            id = "msg_1",
            threadId = "demo_thread_1",
            libraryId = "demo_lib_central",
            ownerId = "demo_owner_uid",
            studentId = "demo_student_uid",
            senderId = "demo_student_uid",
            senderName = "Aarav Sharma",
            senderRole = UserRole.STUDENT.name,
            text = "Hello Sir, is a personal book locker available near Seat #12?",
            createdAt = offsetTs(-1)
        ),
        LibraryChatMessage(
            id = "msg_2",
            threadId = "demo_thread_1",
            libraryId = "demo_lib_central",
            ownerId = "demo_owner_uid",
            studentId = "demo_student_uid",
            senderId = "demo_owner_uid",
            senderName = "StudySpace Central Library",
            senderRole = UserRole.OWNER.name,
            text = "Yes Aarav, Locker #12 is available. Collect the key from the counter.",
            createdAt = offsetTs(0)
        )
    )

    fun demoNotifications(isOwner: Boolean): List<AppNotification> = if (isOwner) {
        listOf(
            AppNotification(
                id = "notif_o1",
                title = "New Seat Request",
                message = "Vikram Rathore requested Seat #15 (Full Day Reserved Seat). Collect cash to activate.",
                category = "ADMISSION",
                read = false,
                createdAt = offsetTs(0)
            ),
            AppNotification(
                id = "notif_o2",
                title = "Yearly Pro Plan Active",
                message = "Your StudySpace Yearly Pro subscription is active with 320 days remaining.",
                category = "SUBSCRIPTION",
                read = true,
                createdAt = offsetTs(-2)
            )
        )
    } else {
        listOf(
            AppNotification(
                id = "notif_s1",
                title = "Referral Wallet Ready to Redeem!",
                message = "You have 1,000 Points (₹1,000) in your wallet — tap Redeem to extend your plan by 1 FREE month!",
                category = "REFERRAL",
                read = false,
                createdAt = offsetTs(0)
            ),
            AppNotification(
                id = "notif_s2",
                title = "Seat #12 Active",
                message = "Your Full Day Reserved Seat at StudySpace Central Library is active for 24 more days.",
                category = "ADMISSION",
                read = true,
                createdAt = offsetTs(-5)
            )
        )
    }

    fun demoStudyGoal(): StudentStudyGoal = StudentStudyGoal(
        id = "current",
        userId = "demo_student_uid",
        targetExam = "UPSC",
        selectedSubject = "Indian Polity & Constitution",
        language = "English",
        dailyGoalMinutes = 240L,
        dailyQuizTarget = 10L,
        todayDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()),
        todayStudiedMinutes = 135L,
        todayQuizzesCompleted = 5L,
        todayCorrectAnswers = 4L,
        totalQuizzesAttempted = 25L,
        totalCorrectAnswers = 21L
    )

    fun demoFallbackQuizQuestions(exam: String, subject: String): List<ExamQuizQuestion> = listOf(
        ExamQuizQuestion(
            question = "Which Article of the Indian Constitution deals with the Right to Constitutional Remedies ($exam - $subject)?",
            options = listOf("Article 19", "Article 21", "Article 32", "Article 44"),
            correctIndex = 2,
            explanation = "Article 32 guarantees the Right to Constitutional Remedies and was called the 'heart and soul' of the Constitution by Dr. B.R. Ambedkar."
        ),
        ExamQuizQuestion(
            question = "Who appoints the Comptroller and Auditor General (CAG) of India?",
            options = listOf("Prime Minister of India", "President of India", "Chief Justice of India", "Speaker of Lok Sabha"),
            correctIndex = 1,
            explanation = "Under Article 148, the CAG of India is appointed by the President of India by warrant under his hand and seal."
        ),
        ExamQuizQuestion(
            question = "Which Constitutional Amendment lowered the voting age in India from 21 years to 18 years?",
            options = listOf("42nd Amendment", "44th Amendment", "61st Amendment", "73rd Amendment"),
            correctIndex = 2,
            explanation = "The 61st Constitutional Amendment Act, 1988 reduced the voting age for Lok Sabha and State Legislative Assembly elections from 21 to 18."
        ),
        ExamQuizQuestion(
            question = "In which Schedule of the Constitution of India are the official languages listed?",
            options = listOf("Seventh Schedule", "Eighth Schedule", "Ninth Schedule", "Tenth Schedule"),
            correctIndex = 1,
            explanation = "The Eighth Schedule of the Indian Constitution lists the 22 officially recognized languages of India."
        ),
        ExamQuizQuestion(
            question = "The concept of 'Directive Principles of State Policy' (DPSP) in the Indian Constitution was borrowed from which country?",
            options = listOf("United States", "United Kingdom", "Ireland", "Canada"),
            correctIndex = 2,
            explanation = "India adopted the Directive Principles of State Policy (Part IV) from the Constitution of Ireland."
        )
    )
}

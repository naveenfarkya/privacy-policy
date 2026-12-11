package com.example

import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.IndiaLocations
import com.example.data.model.Library
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
import com.example.data.model.LibraryPlan
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.StudentGender
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.AccountingEngine
import com.example.domain.AdminDirectoryHelper
import com.example.domain.AiTextFormatter
import com.example.domain.BirthdayHelper
import com.example.domain.ExpiryReminderHelper
import com.example.domain.LibraryMapsHelper
import com.example.domain.LibraryReferralManager
import com.example.domain.OwnerFinanceCalculator
import com.example.domain.OwnerStudentRosterHelper
import com.example.domain.PlanApplyEligibility
import com.example.domain.ReferralCodeGenerator
import com.example.domain.SeatMapHelper
import com.example.domain.SeatOccupancyStatus
import com.example.domain.SoftwarePlanPricingEngine
import com.example.domain.StudentPlanEligibilityHelper
import com.example.domain.TextFormatHelper
import com.example.domain.UpiResponseParser
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import java.util.Calendar
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudySpaceDomainTest {

    @Test
    fun `commission calculation matches 10 percent StudySpace rule`() {
        val result = AccountingEngine.calculateCommission(
            originalFee = 1000L,
            planDiscount = 0L,
            referralDiscount = 0L,
            commissionPercent = 10L,
            referralCashbackLiability = 0L
        )
        assertEquals(1000L, result.grossFee)
        assertEquals(0L, result.studentDiscount)
        assertEquals(1000L, result.actualCollected)
        assertEquals(100L, result.platformCommission)
        assertEquals(900L, result.ownerPayable)
    }

    @Test
    fun `referral discount separates from library owner commission calculation`() {
        val result = AccountingEngine.calculateCommission(
            originalFee = 1000L,
            planDiscount = 0L,
            referralDiscount = 100L,
            commissionPercent = 10L,
            referralCashbackLiability = 100L
        )
        assertEquals(1000L, result.grossFee)
        assertEquals(100L, result.studentDiscount)
        assertEquals(900L, result.actualCollected)
        assertEquals(100L, result.platformCommission)
        assertEquals(900L, result.ownerPayable)
        assertEquals(100L, result.referralCashbackLiability)
    }

    @Test
    fun `monthly owner settlement handles partial payouts and full settlement`() {
        val partial = AccountingEngine.applyOwnerPayout(
            netOwnerEarnings = 90000L,
            carryForwardIn = 0L,
            currentAlreadyPaid = 0L,
            payoutAmount = 50000L
        )
        assertEquals(50000L, partial.newAlreadyPaid)
        assertEquals(40000L, partial.newRemainingPayout)
        assertEquals("PARTIALLY_PAID", partial.settlementStatus)
        assertTrue(partial.isPartial)

        val finalSettle = AccountingEngine.applyOwnerPayout(
            netOwnerEarnings = 90000L,
            carryForwardIn = 0L,
            currentAlreadyPaid = partial.newAlreadyPaid,
            payoutAmount = 40000L
        )
        assertEquals(90000L, finalSettle.newAlreadyPaid)
        assertEquals(0L, finalSettle.newRemainingPayout)
        assertEquals("PAID", finalSettle.settlementStatus)
        assertFalse(finalSettle.isPartial)
    }

    @Test
    fun `referral validation blocks self-referral and repeat use`() {
        val selfErr = ReferralCodeGenerator.validateEligibility(
            referralSystemEnabled = true,
            studentUid = "uid_1",
            studentAlreadyUsedReferral = false,
            studentFirstPaymentDone = false,
            referrerUid = "uid_1",
            codeActive = true
        )
        assertNotNull(selfErr)

        val repeatErr = ReferralCodeGenerator.validateEligibility(
            referralSystemEnabled = true,
            studentUid = "uid_2",
            studentAlreadyUsedReferral = true,
            studentFirstPaymentDone = false,
            referrerUid = "uid_1",
            codeActive = true
        )
        assertNotNull(repeatErr)

        val valid = ReferralCodeGenerator.validateEligibility(
            referralSystemEnabled = true,
            studentUid = "uid_2",
            studentAlreadyUsedReferral = false,
            studentFirstPaymentDone = false,
            referrerUid = "uid_1",
            codeActive = true
        )
        assertNull(valid)
    }

    @Test
    fun `enum parsing falls back safely on unknown values`() {
        assertEquals(UserRole.STUDENT, UserRole.fromRaw("UNKNOWN_ROLE"))
        assertEquals(AdmissionStatus.PENDING_PAYMENT, AdmissionStatus.fromRaw(null))
        assertEquals(AdmissionStatus.ACTIVE, AdmissionStatus.fromRaw("ACTIVE"))
    }

    @Test
    fun `birthday helper normalizes validates and detects today`() {
        assertEquals("05-08-2002", BirthdayHelper.normalizeDob("5/8/2002"))
        assertEquals("14-03-2001", BirthdayHelper.normalizeDob("2001-03-14"))
        assertTrue(BirthdayHelper.isValidDobOrBlank(""))
        assertTrue(BirthdayHelper.isValidDobOrBlank("15-08-2000"))
        assertFalse(BirthdayHelper.isValidDobOrBlank("35-13-2000"))

        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 15, 10, 0, 0)
        }
        assertTrue(BirthdayHelper.isBirthdayToday("15-08-2001", cal.time))
        assertTrue(BirthdayHelper.isBirthdayToday("2001-08-15", cal.time))
        assertFalse(BirthdayHelper.isBirthdayToday("16-08-2001", cal.time))
    }

    @Test
    fun `upi response parser auto-extracts ApprovalRefNo UTR and falls back cleanly`() {
        val npciSuccess = UpiResponseParser.parseUpiResponseString(
            response = "txnId=YBL987654321&responseCode=00&ApprovalRefNo=412345678901&Status=SUCCESS&txnRef=SS12345",
            expectedTxnRef = "SS12345"
        )
        assertTrue(npciSuccess.isSuccess)
        assertEquals("412345678901", npciSuccess.utr)

        val fallbackTxnId = UpiResponseParser.parseUpiResponseString(
            response = "txnId=AXS555444333&Status=SUBMITTED&txnRef=SS12345",
            expectedTxnRef = "SS12345"
        )
        assertTrue(fallbackTxnId.isSubmitted)
        assertEquals("AXS555444333", fallbackTxnId.utr)

        val failed = UpiResponseParser.parseUpiResponseString(
            response = "Status=FAILURE&txnRef=SS12345",
            expectedTxnRef = "SS12345"
        )
        assertFalse(failed.isSuccess)
        assertEquals("FAILURE", failed.status)

        val empty = UpiResponseParser.parseUpiResponseString("")
        assertEquals("UNKNOWN", empty.status)
        assertEquals("", empty.utr)
    }

    @Test
    fun `expiry reminder helper detects 7-day window normalizes phone validates email and builds messages`() {
        val now = Date(1_700_000_000_000L)
        val dayMs = 86_400_000L

        assertEquals(7L, ExpiryReminderHelper.daysUntilExpiry(Date(now.time + 7L * dayMs), now))
        assertTrue(ExpiryReminderHelper.isExpiringWithinWindowOrExpired(Date(now.time + 7L * dayMs), now = now))
        assertFalse(ExpiryReminderHelper.isExpiringWithinWindowOrExpired(Date(now.time + 8L * dayMs), now = now))
        assertTrue(ExpiryReminderHelper.isExpiringWithinWindowOrExpired(Date(now.time - 2L * dayMs), now = now))

        assertEquals("919876543210", ExpiryReminderHelper.normalizeWhatsAppPhone("9876543210"))
        assertEquals("919876543210", ExpiryReminderHelper.normalizeWhatsAppPhone("09876543210"))
        assertEquals("919876543210", ExpiryReminderHelper.normalizeWhatsAppPhone("+91 98765-43210"))

        assertTrue(ExpiryReminderHelper.isValidEmail("student@gmail.com"))
        assertFalse(ExpiryReminderHelper.isValidEmail(""))
        assertFalse(ExpiryReminderHelper.isValidEmail("invalid-email"))
        assertFalse(ExpiryReminderHelper.isValidEmail("bad @gmail.com"))

        val stuMsg = ExpiryReminderHelper.buildStudentExpiryMessage(
            studentName = "Rahul",
            libraryName = "Focus Library",
            planName = "Monthly Seat",
            feeAmountInr = 800L,
            expiryDateLabel = "15 Dec 2026",
            daysLeft = 5L
        )
        assertTrue(stuMsg.contains("Rahul"))
        assertTrue(stuMsg.contains("5 din"))
        assertTrue(stuMsg.contains("₹800"))

        val ownerMsg = ExpiryReminderHelper.buildOwnerPlanExpiryMessage(
            ownerName = "Nitin",
            libraryName = "Focus Library",
            planLabel = "Free Trial",
            expiryDateLabel = "15 Dec 2026",
            daysLeft = 7L
        )
        assertTrue(ownerMsg.contains("Nitin"))
        assertTrue(ownerMsg.contains("7 din"))
        assertTrue(ownerMsg.contains("₹499"))
    }

    @Test
    fun `text format helper enforces proper title case and lowercase email`() {
        assertEquals("Naveen Farkya", TextFormatHelper.toProperTitleCase("naveen farkya"))
        assertEquals("Naveen Farkya", TextFormatHelper.toProperTitleCase("NAVEEN FARKYA"))
        assertEquals("Naveen Farkya", TextFormatHelper.toProperTitleCase("  nAvEeN   fArKyA  "))
        assertEquals("Sector 12, Vijay Nagar", TextFormatHelper.toProperTitleCase("sector 12, VIJAY NAGAR"))
        assertEquals("Naveen ", TextFormatHelper.toLiveTitleCase("naveen "))
        assertEquals("Naveen Farkya", TextFormatHelper.toLiveTitleCase("NAVEEN FARKYA"))
        assertEquals("naveen.farkya@gmail.com", TextFormatHelper.normalizeEmail("  Naveen.Farkya@Gmail.COM "))
    }

    @Test
    fun `student plan eligibility blocks active same plan until expiry but allows upgrade to other plans`() {
        val now = Date(1_700_000_000_000L)
        val dayMs = 86_400_000L
        val monthlyPlan = LibraryPlan(id = "plan_monthly", libraryId = "lib_1", planName = "Monthly Seat", durationDays = 30L)
        val quarterlyPlan = LibraryPlan(id = "plan_quarterly", libraryId = "lib_1", planName = "Quarterly Seat", durationDays = 90L)

        val activeMonthly = Admission(
            id = "adm_1",
            libraryId = "lib_1",
            planId = "plan_monthly",
            planName = "Monthly Seat",
            planDurationDays = 30L,
            status = AdmissionStatus.ACTIVE.name,
            expiryDate = com.google.firebase.Timestamp(Date(now.time + 15L * dayMs))
        )

        // Same active unexpired plan -> blocked
        assertTrue(
            StudentPlanEligibilityHelper.evaluatePlanEligibility(
                admissions = listOf(activeMonthly),
                libraryId = "lib_1",
                plan = monthlyPlan,
                now = now
            ) is PlanApplyEligibility.AlreadyActive
        )

        // Different plan while active -> allowed as Upgrade
        assertTrue(
            StudentPlanEligibilityHelper.evaluatePlanEligibility(
                admissions = listOf(activeMonthly),
                libraryId = "lib_1",
                plan = quarterlyPlan,
                now = now
            ) is PlanApplyEligibility.UpgradeAvailable
        )

        // Expired same plan -> allowed to re-apply
        val expiredMonthly = activeMonthly.copy(expiryDate = com.google.firebase.Timestamp(Date(now.time - dayMs)))
        assertTrue(
            StudentPlanEligibilityHelper.evaluatePlanEligibility(
                admissions = listOf(expiredMonthly),
                libraryId = "lib_1",
                plan = monthlyPlan,
                now = now
            ) is PlanApplyEligibility.CanApply
        )

        // Pending same plan -> blocked until handled
        val pendingQuarterly = Admission(
            id = "adm_2",
            libraryId = "lib_1",
            planId = "plan_quarterly",
            planName = "Quarterly Seat",
            planDurationDays = 90L,
            status = AdmissionStatus.PENDING_PAYMENT.name
        )
        assertTrue(
            StudentPlanEligibilityHelper.evaluatePlanEligibility(
                admissions = listOf(pendingQuarterly),
                libraryId = "lib_1",
                plan = quarterlyPlan,
                now = now
            ) is PlanApplyEligibility.AlreadyPending
        )
    }

    @Test
    fun `student plan upgrade stacks timing right after active plan expiry without losing remaining days`() {
        val now = Date(1_700_000_000_000L)
        val dayMs = 86_400_000L
        val existingExpiry = Date(now.time + 20L * dayMs)

        val activeMonthly = Admission(
            id = "adm_1",
            studentId = "stu_1",
            studentEmail = "rahul@gmail.com",
            libraryId = "lib_1",
            planId = "plan_monthly",
            planName = "1 Month Plan",
            planDurationDays = 30L,
            status = AdmissionStatus.ACTIVE.name,
            startDate = com.google.firebase.Timestamp(Date(now.time - 10L * dayMs)),
            expiryDate = com.google.firebase.Timestamp(existingExpiry)
        )
        val pendingThreeMonthUpgrade = Admission(
            id = "adm_2",
            studentId = "stu_1",
            studentEmail = "rahul@gmail.com",
            libraryId = "lib_1",
            planId = "plan_3m",
            planName = "3 Month Plan",
            planDurationDays = 90L,
            status = AdmissionStatus.PENDING_PAYMENT.name
        )

        val stacked = StudentPlanEligibilityHelper.calculateStackedActivationDates(
            existingLibraryAdmissions = listOf(activeMonthly, pendingThreeMonthUpgrade),
            targetAdmission = pendingThreeMonthUpgrade,
            now = now
        )
        assertTrue(stacked.stackedAfterExistingExpiry)
        assertEquals(existingExpiry.time, stacked.startDate.time)
        assertEquals(existingExpiry.time + 90L * dayMs, stacked.expiryDate.time)

        // When previous plan is already expired, the new plan starts from now
        val expiredMonthly = activeMonthly.copy(
            expiryDate = com.google.firebase.Timestamp(Date(now.time - 2L * dayMs))
        )
        val freshStart = StudentPlanEligibilityHelper.calculateStackedActivationDates(
            existingLibraryAdmissions = listOf(expiredMonthly, pendingThreeMonthUpgrade),
            targetAdmission = pendingThreeMonthUpgrade,
            now = now
        )
        assertFalse(freshStart.stackedAfterExistingExpiry)
        assertEquals(now.time, freshStart.startDate.time)
        assertEquals(now.time + 90L * dayMs, freshStart.expiryDate.time)
    }

    @Test
    fun `owner roster deduplicates multi-plan students and hides expired basic plan from due when newer plan is active`() {
        val now = Date(1_700_000_000_000L)
        val dayMs = 86_400_000L

        val expiredBasicPlan = Admission(
            id = "adm_basic_expired",
            studentId = "stu_1",
            studentName = "Aman Verma",
            studentEmail = "aman@gmail.com",
            studentMobile = "9876543210",
            libraryId = "lib_1",
            planId = "plan_basic",
            planName = "Basic Plan",
            planDurationDays = 30L,
            finalPayableAmount = 600L,
            status = AdmissionStatus.ACTIVE.name,
            startDate = com.google.firebase.Timestamp(Date(now.time - 35L * dayMs)),
            expiryDate = com.google.firebase.Timestamp(Date(now.time - 5L * dayMs))
        )
        val activeThreeMonthPlan = Admission(
            id = "adm_3m_active",
            studentId = "stu_1",
            studentName = "Aman Verma",
            studentEmail = "aman@gmail.com",
            studentMobile = "9876543210",
            libraryId = "lib_1",
            planId = "plan_3m",
            planName = "3 Month Plan",
            planDurationDays = 90L,
            finalPayableAmount = 2000L,
            status = AdmissionStatus.ACTIVE.name,
            startDate = com.google.firebase.Timestamp(Date(now.time - 5L * dayMs)),
            expiryDate = com.google.firebase.Timestamp(Date(now.time + 85L * dayMs))
        )
        val expiringSoonStudent = Admission(
            id = "adm_expiring",
            studentId = "stu_2",
            studentName = "Pooja Sharma",
            studentEmail = "pooja@gmail.com",
            studentMobile = "9988776655",
            libraryId = "lib_1",
            planId = "plan_basic",
            planName = "Basic Plan",
            planDurationDays = 30L,
            finalPayableAmount = 600L,
            status = AdmissionStatus.ACTIVE.name,
            startDate = com.google.firebase.Timestamp(Date(now.time - 26L * dayMs)),
            expiryDate = com.google.firebase.Timestamp(Date(now.time + 4L * dayMs))
        )
        val fullyExpiredStudent = Admission(
            id = "adm_all_expired",
            studentId = "stu_3",
            studentName = "Rohan Patidar",
            studentEmail = "rohan@gmail.com",
            studentMobile = "9123456789",
            libraryId = "lib_1",
            planId = "plan_basic",
            planName = "Basic Plan",
            planDurationDays = 30L,
            finalPayableAmount = 600L,
            status = AdmissionStatus.ACTIVE.name,
            startDate = com.google.firebase.Timestamp(Date(now.time - 40L * dayMs)),
            expiryDate = com.google.firebase.Timestamp(Date(now.time - 10L * dayMs))
        )

        val admissions = listOf(expiredBasicPlan, activeThreeMonthPlan, expiringSoonStudent, fullyExpiredStudent)
        val roster = OwnerStudentRosterHelper.buildRoster(admissions, now = now)

        // 4 admissions belong to 3 unique students -> each student appears ONCE
        assertEquals(3, roster.size)

        val aman = roster.first { it.studentEmail == "aman@gmail.com" }
        assertEquals(2, aman.allAdmissions.size)
        assertTrue(aman.isActivePaid)
        assertFalse(aman.isCashDue)
        assertFalse(aman.isAllPlansExpired)
        assertEquals("3 Month Plan", aman.primaryAdmission.planName)

        val pooja = roster.first { it.studentEmail == "pooja@gmail.com" }
        assertTrue(pooja.isActivePaid)
        assertTrue(pooja.isExpiringSoon)
        assertFalse(pooja.isCashDue)

        val rohan = roster.first { it.studentEmail == "rohan@gmail.com" }
        assertTrue(rohan.isAllPlansExpired)
        assertTrue(rohan.isCashDue)
        assertFalse(rohan.isActivePaid)

        // Only Aman and Pooja currently occupy active seats
        assertEquals(2L, OwnerStudentRosterHelper.countUniqueActiveStudents(admissions, now = now))
        assertEquals(3L, OwnerStudentRosterHelper.calculateRemainingSeats(totalSeats = 5L, admissions = admissions, now = now))
        assertTrue(OwnerStudentRosterHelper.isLowSeatUrgency(totalSeats = 50L, availableSeats = 5L))
        assertFalse(OwnerStudentRosterHelper.isLowSeatUrgency(totalSeats = 50L, availableSeats = 25L))
        assertFalse(OwnerStudentRosterHelper.isLowSeatUrgency(totalSeats = 50L, availableSeats = 0L))

        val csv = OwnerStudentRosterHelper.generateStudentsCsv(roster, libraryName = "StudySpace Library")
        assertTrue(csv.contains("Library,Student Name,Mobile,Email"))
        assertTrue(csv.contains("Aman Verma"))
        assertTrue(csv.contains("3 Month Plan"))
    }

    @Test
    fun `referral manager builds play store url and parses library id and india locations matches states`() {
        val url = LibraryReferralManager.buildPlayStoreReferralUrl("lib_abc123")
        assertTrue(url.startsWith("https://play.google.com/store/apps/details?id="))
        assertTrue(url.contains("referrer=library_id%3Dlib_abc123"))

        assertEquals("lib_abc123", LibraryReferralManager.parseLibraryIdFromReferrer("library_id=lib_abc123&utm_source=qr"))
        assertEquals("lib_abc123", LibraryReferralManager.parseLibraryIdFromReferrer("library_id%3Dlib_abc123"))
        assertNull(LibraryReferralManager.parseLibraryIdFromReferrer("utm_source=organic"))

        assertEquals("Madhya Pradesh", IndiaLocations.matchState("madhya pradesh"))
        assertEquals("Maharashtra", IndiaLocations.matchState("MH"))
        assertTrue(IndiaLocations.districtsFor("Madhya Pradesh").contains("Neemuch"))
        assertTrue(IndiaLocations.districtsFor("Madhya Pradesh").contains("Mandsaur"))
        assertTrue(IndiaLocations.districtsFor("Madhya Pradesh").contains("Indore"))
        assertTrue(IndiaLocations.allStates.size >= 36)
    }

    @Test
    fun `app language supports english hindi and hinglish with safe fallback`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.HINGLISH, AppLanguage.fromCode("hinglish"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))

        assertEquals("Yes", AppStrings.forLanguage(AppLanguage.ENGLISH).yes)
        assertEquals("हाँ", AppStrings.forLanguage(AppLanguage.HINDI).yes)
        assertEquals("Haan", AppStrings.forLanguage(AppLanguage.HINGLISH).yes)
        assertEquals("हिंदी", AppLanguage.HINDI.pick("EN", "हिंदी", "Hinglish"))
    }

    @Test
    fun `geocoder district resolver strips divisions and returns actual district`() {
        // Android Geocoder in MP often returns "Ujjain Division" in subAdminArea even for Neemuch/Mandsaur
        assertEquals(
            "Neemuch",
            IndiaLocations.resolveDistrictFromGeocoder(
                matchedState = "Madhya Pradesh",
                subAdminAreas = listOf("Ujjain Division"),
                localities = listOf("Neemuch")
            )
        )

        // Small town/tehsil where district appears in addressLine while subAdminArea is "Ujjain Division"
        assertEquals(
            "Neemuch",
            IndiaLocations.resolveDistrictFromGeocoder(
                matchedState = "Madhya Pradesh",
                subAdminAreas = listOf("Ujjain Division"),
                localities = listOf("Manasa"),
                addressLines = listOf("Main Road, Manasa, Neemuch, Madhya Pradesh 458110, India")
            )
        )

        // Indore Division -> Dewas
        assertEquals(
            "Dewas",
            IndiaLocations.resolveDistrictFromGeocoder(
                matchedState = "Madhya Pradesh",
                subAdminAreas = listOf("Ujjain Division"),
                localities = listOf("Dewas")
            )
        )

        // Never returns a Division even when town isn't in district list
        val fallbackTown = IndiaLocations.resolveDistrictFromGeocoder(
            matchedState = "Madhya Pradesh",
            subAdminAreas = listOf("Ujjain Division"),
            localities = listOf("Jawad")
        )
        assertEquals("Jawad", fallbackTown)
        assertFalse(IndiaLocations.isDivisionName(fallbackTown))

        // Legacy district name alias (Hoshangabad -> Narmadapuram (Hoshangabad))
        assertEquals(
            "Narmadapuram (Hoshangabad)",
            IndiaLocations.resolveDistrictFromGeocoder(
                matchedState = "Madhya Pradesh",
                subAdminAreas = listOf("Narmadapuram Division"),
                localities = listOf("Hoshangabad")
            )
        )
    }

    @Test
    fun `software plan pricing engine grandfathers existing subscribers and applies festival offers`() {
        // Admin raised Monthly from ₹499 -> ₹699 and Yearly from ₹3,588 -> ₹4,788 (₹399/mo)
        val updatedCatalog = listOf(
            SoftwarePlan(
                id = SoftwarePlanPricingEngine.DEFAULT_YEARLY_ID,
                planName = "Yearly Plan",
                durationDays = 365L,
                priceInr = 4788L,
                active = true,
                sortOrder = 1L,
                legacyPlanType = SubscriptionPlanType.YEARLY_299.name
            ),
            SoftwarePlan(
                id = SoftwarePlanPricingEngine.DEFAULT_MONTHLY_ID,
                planName = "Monthly Plan",
                durationDays = 30L,
                priceInr = 699L,
                active = true,
                sortOrder = 2L,
                legacyPlanType = SubscriptionPlanType.MONTHLY_499.name
            )
        )

        // 1. New Owner (Free Trial only) sees new higher Admin prices
        val trialSub = OwnerSubscription(
            ownerId = "owner_new",
            planType = SubscriptionPlanType.FREE_TRIAL.name,
            status = SubscriptionStatus.TRIAL_ACTIVE.name
        )
        val newOwnerPlans = SoftwarePlanPricingEngine.resolvePlansForOwner(
            remoteCatalog = updatedCatalog,
            subscription = trialSub,
            config = PlatformConfig()
        )
        assertEquals(2, newOwnerPlans.size)
        assertFalse(newOwnerPlans.any { it.isLockedLoyaltyPlan })
        assertEquals(4788L, newOwnerPlans[0].finalPriceInr)
        assertEquals(699L, newOwnerPlans[1].finalPriceInr)

        // 2. Existing Paid Owner who previously bought ₹499 Monthly keeps ₹499 locked forever!
        val loyalSub = OwnerSubscription(
            ownerId = "owner_old",
            planType = SubscriptionPlanType.MONTHLY_499.name,
            status = SubscriptionStatus.ACTIVE.name,
            lastAmountPaid = 499L,
            lockedPlanId = SoftwarePlanPricingEngine.DEFAULT_MONTHLY_ID,
            lockedPlanName = "Monthly Plan",
            lockedPriceInr = 499L,
            lockedDurationDays = 30L
        )
        val loyalOwnerPlans = SoftwarePlanPricingEngine.resolvePlansForOwner(
            remoteCatalog = updatedCatalog,
            subscription = loyalSub,
            config = PlatformConfig()
        )
        val locked = loyalOwnerPlans.first { it.isLockedLoyaltyPlan }
        assertEquals(499L, locked.finalPriceInr)
        assertEquals(30L, locked.durationDays)
        // New raised ₹699 version of same monthly ID is NOT duplicated alongside their locked ₹499 plan
        assertFalse(loyalOwnerPlans.any { !it.isLockedLoyaltyPlan && it.id == SoftwarePlanPricingEngine.DEFAULT_MONTHLY_ID })

        // 3. Festival Offer (10% + ₹100 flat off) reduces prices cleanly and tracks savings
        val festivalConfig = PlatformConfig(
            festivalOfferEnabled = true,
            festivalOfferTitle = "Diwali Dhamaka",
            festivalDiscountPercent = 10L,
            festivalFlatDiscountInr = 100L
        )
        val festivePlans = SoftwarePlanPricingEngine.resolvePlansForOwner(
            remoteCatalog = updatedCatalog,
            subscription = trialSub,
            config = festivalConfig
        )
        // 699 -> 10% (69) + 100 = 169 off -> 530
        val festiveMonthly = festivePlans.first { it.id == SoftwarePlanPricingEngine.DEFAULT_MONTHLY_ID }
        assertEquals(530L, festiveMonthly.finalPriceInr)
        assertEquals(169L, festiveMonthly.discountSavedInr)
        assertEquals("Diwali Dhamaka", festiveMonthly.festivalOfferTitle)
    }

    @Test
    fun `admin directory helper merges registered and walkin students and exports csvs`() {
        val nowMs = System.currentTimeMillis()
        val futureTs = com.google.firebase.Timestamp(Date(nowMs + 15L * 86_400_000L))

        val libraries = listOf(
            Library(
                id = "lib_1",
                ownerId = "owner_1",
                ownerName = "Nitin Sharma",
                libraryName = "StudySpace Central",
                city = "Indore",
                district = "Indore",
                state = "Madhya Pradesh",
                totalSeats = 50L,
                availableSeats = 48L,
                approvalStatus = ApprovalStatus.APPROVED.name,
                active = true
            ),
            Library(
                id = "lib_2",
                ownerId = "owner_2",
                ownerName = "Ravi Joshi",
                libraryName = "Focus Hub",
                city = "Neemuch",
                district = "Neemuch",
                state = "Madhya Pradesh",
                totalSeats = 30L,
                availableSeats = 30L,
                approvalStatus = ApprovalStatus.APPROVED.name,
                active = true
            )
        )
        val users = listOf(
            UserProfile(
                uid = "stu_1",
                role = UserRole.STUDENT.name,
                fullName = "Aman Verma",
                mobileNumber = "9876543210",
                email = "aman@gmail.com"
            )
        )
        val admissions = listOf(
            Admission(
                id = "adm_1",
                studentId = "stu_1",
                studentName = "Aman Verma",
                studentMobile = "9876543210",
                studentEmail = "aman@gmail.com",
                libraryId = "lib_1",
                libraryName = "StudySpace Central",
                planName = "Monthly Plan",
                status = AdmissionStatus.ACTIVE.name,
                expiryDate = futureTs
            ),
            Admission(
                id = "adm_walkin_1",
                studentId = "walkin_999",
                studentName = "Pooja Patidar",
                studentMobile = "9123456789",
                studentEmail = "pooja@gmail.com",
                libraryId = "lib_1",
                libraryName = "StudySpace Central",
                planName = "3 Month Plan",
                status = AdmissionStatus.ACTIVE.name,
                expiryDate = futureTs
            )
        )

        val unified = AdminDirectoryHelper.buildUnifiedStudents(users, admissions, nowMs)
        assertEquals(2, unified.size)
        assertEquals(1, unified.count { it.isWalkInOnly })

        val countsByLib = AdminDirectoryHelper.countStudentsByLibrary(unified)
        assertEquals(2, countsByLib["lib_1"])
        assertEquals(null, countsByLib["lib_2"])

        val libCsv = AdminDirectoryHelper.generateAdminLibrariesCsv(libraries, unified, emptyList(), users)
        assertTrue(libCsv.contains("Library Name,Owner Name"))
        assertTrue(libCsv.contains("StudySpace Central"))
        assertTrue(libCsv.contains("Focus Hub"))

        val stuCsv = AdminDirectoryHelper.generateAdminStudentsCsv(unified)
        assertTrue(stuCsv.contains("Student Name,Mobile,Email"))
        assertTrue(stuCsv.contains("Aman Verma"))
        assertTrue(stuCsv.contains("Pooja Patidar"))
        assertTrue(stuCsv.contains("Walk-In (Owner Added)"))
    }

    @Test
    fun `library brand name validation allows StudySpace NaveenPay eLibrary and blocks all-small or all-caps`() {
        // Valid mixed brand styles
        assertNull(TextFormatHelper.validateLibraryBrandName("StudySpace"))
        assertNull(TextFormatHelper.validateLibraryBrandName("NaveenPay"))
        assertNull(TextFormatHelper.validateLibraryBrandName("eLibrary"))
        assertNull(TextFormatHelper.validateLibraryBrandName("StudySpace AC Library"))
        assertNull(TextFormatHelper.validateLibraryBrandName("iStudy Hub of India"))

        // Invalid ALL-lowercase or ALL-UPPERCASE
        assertNotNull(TextFormatHelper.validateLibraryBrandName("studyspace"))
        assertNotNull(TextFormatHelper.validateLibraryBrandName("STUDYSPACE"))
        assertNotNull(TextFormatHelper.validateLibraryBrandName("NAVEEN LIBRARY"))
        assertNotNull(TextFormatHelper.validateLibraryBrandName("naveen library"))
        assertNotNull(TextFormatHelper.validateLibraryBrandName("StudySpace library"))
        assertNotNull(TextFormatHelper.validateLibraryBrandName("StudySpace LIBRARY"))

        // Auto-fix preserves valid brand names and fixes all-small / all-caps
        assertEquals("StudySpace", TextFormatHelper.autoFixLibraryBrandName("StudySpace"))
        assertEquals("NaveenPay", TextFormatHelper.autoFixLibraryBrandName("NaveenPay"))
        assertEquals("eLibrary", TextFormatHelper.autoFixLibraryBrandName("eLibrary"))
        assertEquals("Naveen Library", TextFormatHelper.autoFixLibraryBrandName("naveen library"))
        assertEquals("Studyspace", TextFormatHelper.autoFixLibraryBrandName("STUDYSPACE"))

        // Custom owner update Title-Case formatting
        assertEquals(
            "Kal Library Subah 7 Baje Khulegi",
            TextFormatHelper.toProperTitleCase("kal library subah 7 baje khulegi")
        )
    }

    @Test
    fun `library exact gps check and directions url builder use pinned gps with address fallback`() {
        val pinnedLibrary = Library(
            id = "lib_gps",
            libraryName = "StudySpace",
            city = "Indore",
            district = "Indore",
            state = "Madhya Pradesh",
            pincode = "452001",
            completeAddress = "Vijay Nagar Square",
            latitude = 22.7533,
            longitude = 75.8937,
            locationAccuracyMeters = 12.0
        )
        assertTrue(pinnedLibrary.hasExactGpsLocation())
        val gpsUrl = LibraryMapsHelper.buildDirectionsUrl(pinnedLibrary)
        assertTrue(gpsUrl.startsWith("https://www.google.com/maps/dir/?api=1&destination=22.7533,75.8937"))

        val legacyLibrary = Library(
            id = "lib_legacy",
            libraryName = "eLibrary",
            city = "Neemuch",
            district = "Neemuch",
            state = "Madhya Pradesh",
            pincode = "458441",
            completeAddress = "Station Road"
        )
        assertFalse(legacyLibrary.hasExactGpsLocation())
        val fallbackUrl = LibraryMapsHelper.buildDirectionsUrl(legacyLibrary)
        assertTrue(fallbackUrl.contains("eLibrary"))
        assertTrue(fallbackUrl.contains("Neemuch"))
    }

    @Test
    fun `ai text formatter eliminates raw asterisks dividers and parses clean headings and bold spans`() {
        val messyGeminiOutput = """
            ### MP Police Exam Tips
            ***
            **Important Subjects:**
            * **General Knowledge:** Focus on *MP GK* daily.
            * ***Mathematics:*** Practice percentage shortcuts.
            ---
            `Daily 2 hours revision`
        """.trimIndent()

        val plain = AiTextFormatter.cleanPlainText(messyGeminiOutput)
        assertFalse(plain.contains("***"))
        assertFalse(plain.contains("**"))
        assertFalse(plain.contains("###"))
        assertFalse(plain.contains("---"))
        assertFalse(plain.contains("`"))
        assertTrue(plain.contains("MP Police Exam Tips"))
        assertTrue(plain.contains("• General Knowledge: Focus on MP GK daily."))
        assertTrue(plain.contains("• Mathematics: Practice percentage shortcuts."))

        val richLines = AiTextFormatter.parseForRichDisplay(messyGeminiOutput)
        assertTrue(richLines.first().isHeading)
        assertEquals("MP Police Exam Tips", richLines.first().segments.joinToString("") { it.text })
        val boldTexts = richLines.flatMap { it.segments }.filter { it.bold }.map { it.text }
        assertTrue(boldTexts.any { it.contains("Important Subjects:") })
        assertTrue(boldTexts.any { it.contains("General Knowledge:") })
        assertTrue(boldTexts.any { it.contains("Mathematics:") })
        // Never leak raw asterisks in any parsed segment
        assertTrue(richLines.flatMap { it.segments }.none { it.text.contains("*") })
    }

    @Test
    fun `owner finance calculator computes monthly net profit after rent cleaning water internet and other expenses`() {
        val admissions = listOf(
            Admission(
                id = "a1",
                status = AdmissionStatus.ACTIVE.name,
                paymentProcessed = true,
                finalPayableAmount = 15000L,
                accountingMonth = "2026-12"
            ),
            Admission(
                id = "a2",
                status = AdmissionStatus.ACTIVE.name,
                paymentProcessed = true,
                finalPayableAmount = 25000L,
                accountingMonth = "2026-12"
            ),
            Admission(
                id = "a3_due",
                status = AdmissionStatus.PENDING_PAYMENT.name,
                paymentProcessed = false,
                finalPayableAmount = 2000L,
                accountingMonth = "2026-12"
            ),
            Admission(
                id = "a4_other_month",
                status = AdmissionStatus.ACTIVE.name,
                paymentProcessed = true,
                finalPayableAmount = 9000L,
                accountingMonth = "2026-11"
            )
        )

        val expenses = listOf(
            LibraryExpense(id = "e1", expenseMonth = "2026-12", category = LibraryExpenseCategory.RENT.name, amount = 12000L),
            LibraryExpense(id = "e2", expenseMonth = "2026-12", category = LibraryExpenseCategory.CLEANING.name, amount = 1500L),
            LibraryExpense(id = "e3", expenseMonth = "2026-12", category = LibraryExpenseCategory.WATER.name, amount = 1000L),
            LibraryExpense(id = "e4", expenseMonth = "2026-12", category = LibraryExpenseCategory.INTERNET.name, amount = 1200L),
            LibraryExpense(id = "e5", expenseMonth = "2026-12", category = LibraryExpenseCategory.OTHER.name, amount = 800L),
            LibraryExpense(id = "e6_prev", expenseMonth = "2026-11", category = LibraryExpenseCategory.RENT.name, amount = 12000L)
        )

        val summary = OwnerFinanceCalculator.calculateMonthlySummary(
            monthKey = "2026-12",
            admissions = admissions,
            expenses = expenses,
            activeStudentsCount = 50L
        )

        assertEquals(40000L, summary.receivedInr)
        assertEquals(2, summary.receivedCount)
        assertEquals(2000L, summary.pendingCashDueInr)
        assertEquals(16500L, summary.totalExpensesInr)
        assertEquals(23500L, summary.netProfitInr)
        assertTrue(summary.isProfit)
        assertEquals(59, summary.profitMarginPercent)
        assertEquals(470L, summary.perActiveStudentProfitInr)
        assertEquals(LibraryExpenseCategory.RENT, summary.categoryTotals.first().category)
        assertEquals("2026-11", OwnerFinanceCalculator.shiftMonthKey("2026-12", -1))
        assertEquals("2027-01", OwnerFinanceCalculator.shiftMonthKey("2026-12", +1))

        val lib = Library(
            id = "lib_growth_1",
            libraryName = "StudySpace",
            city = "Indore",
            totalSeats = 60L,
            monthlyFee = 800L,
            contactNumber = "9876543210"
        )
        val playbook = OwnerFinanceCalculator.buildGrowthPlaybook(lib, activeStudents = 50L, monthlySummary = summary)
        assertTrue(playbook.size >= 5)
        val whatsappPromo = playbook.first().shareableMessage.orEmpty()
        assertTrue(whatsappPromo.contains("StudySpace"))
        assertTrue(whatsappPromo.contains("Indore"))
        assertTrue(whatsappPromo.contains("library_id%3Dlib_growth_1"))
    }

    @Test
    fun `upi qr string omits unverified tr parameter and formats amount cleanly to avoid risk blocks`() {
        val qr = UpiResponseParser.buildUpiQrString(
            upiId = "studyspace@okicici",
            payeeName = "StudySpace • Admin!",
            amountInr = 499L,
            note = "Monthly Plan (₹499)"
        )
        assertTrue(qr.startsWith("upi://pay?"))
        assertTrue(qr.contains("pa=studyspace%40okicici"))
        assertTrue(qr.contains("am=499.00"))
        assertTrue(qr.contains("cu=INR"))
        // Must NOT contain unverified tr= merchant reference parameter
        assertFalse(qr.contains("&tr="))
        assertFalse(qr.contains("?tr="))
    }

    @Test
    fun `seat map helper shows green available seats and male or female booked icons and frees expired seats`() {
        val now = Date(1_750_000_000_000L)
        val futureTs = com.google.firebase.Timestamp(Date(now.time + 10L * 86_400_000L))
        val pastTs = com.google.firebase.Timestamp(Date(now.time - 5L * 86_400_000L))

        val slots = listOf(
            LibrarySeatSlot(id = "seat_2", libraryId = "lib_1", ownerId = "own_1", seatNumber = 2L, gender = StudentGender.FEMALE.name, studentId = "s2", admissionId = "adm_2"),
            LibrarySeatSlot(id = "seat_4", libraryId = "lib_1", ownerId = "own_1", seatNumber = 4L, gender = StudentGender.MALE.name, studentId = "s4", admissionId = "adm_4")
        )

        // Student view (from privacy-safe seatSlots)
        val studentMap = SeatMapHelper.buildSeatMap(totalSeats = 8L, seatSlots = slots, now = now)
        assertEquals(8, studentMap.totalSeats)
        assertEquals(6, studentMap.availableCount)
        assertEquals(1, studentMap.maleCount)
        assertEquals(1, studentMap.femaleCount)
        assertEquals(1, studentMap.firstAvailableSeatNumber())
        assertEquals(SeatOccupancyStatus.AVAILABLE, studentMap.seats[0].status)
        assertEquals(SeatOccupancyStatus.OCCUPIED_FEMALE, studentMap.seats[1].status)
        assertEquals(SeatOccupancyStatus.OCCUPIED_MALE, studentMap.seats[3].status)

        // Owner sync view: expired admission releases its seat back to Green Available
        val admissions = listOf(
            Admission(id = "a_active_f", libraryId = "lib_1", studentId = "sf", studentGender = StudentGender.FEMALE.name, seatNumber = 1L, status = AdmissionStatus.ACTIVE.name, expiryDate = futureTs),
            Admission(id = "a_active_m", libraryId = "lib_1", studentId = "sm", studentGender = StudentGender.MALE.name, seatNumber = 3L, status = AdmissionStatus.ACTIVE.name, expiryDate = futureTs),
            Admission(id = "a_expired", libraryId = "lib_1", studentId = "se", studentGender = StudentGender.MALE.name, seatNumber = 5L, status = AdmissionStatus.ACTIVE.name, expiryDate = pastTs)
        )
        val desired = SeatMapHelper.computeDesiredSeatSlots(
            totalSeats = 6L,
            admissions = admissions,
            libraryId = "lib_1",
            ownerId = "own_1",
            now = now
        )
        assertEquals(2, desired.size)
        assertEquals(StudentGender.FEMALE.name, desired["seat_1"]?.gender)
        assertEquals(StudentGender.MALE.name, desired["seat_3"]?.gender)
        assertNull(desired["seat_5"])
    }

    @Test
    fun `owner referral offer summary respects toggle custom offer and optional amount`() {
        val disabled = Library(referralProgramEnabled = false, referralRewardOffer = "₹100 Off", referralRewardAmountInr = 100L)
        assertEquals("", disabled.activeReferralOfferSummary())

        val textOnly = Library(referralProgramEnabled = true, referralRewardOffer = "7 Days Free Extension", referralRewardAmountInr = 0L)
        assertEquals("7 Days Free Extension", textOnly.activeReferralOfferSummary())

        val amountOnly = Library(referralProgramEnabled = true, referralRewardOffer = "", referralRewardAmountInr = 150L)
        assertEquals("₹150 Off Next Month Fee", amountOnly.activeReferralOfferSummary())

        val adm = Admission(referralCodeApplied = "STU1234", referrerUserId = "ref_1", referredByStudentName = "Aman", ownerReferralRewardStatus = "PENDING")
        assertTrue(adm.isReferredByStudent)
        assertFalse(adm.isOwnerReferralRewarded)
        assertTrue(adm.copy(ownerReferralRewardStatus = "REWARDED").isOwnerReferralRewarded)
    }

    @Test
    fun `referral wallet evaluates 1 point equals 1 rupee progress and redemption threshold`() {
        val library = Library(id = "lib_1", libraryName = "StudySpace Central", monthlyFee = 1000L)

        val partial = com.example.domain.ReferralWalletHelper.evaluateWalletStatus(
            profile = UserProfile(uid = "s1", walletPoints = 300L, walletLibraryId = "lib_1", walletLibraryName = "StudySpace Central"),
            library = library,
            admissions = emptyList()
        )
        assertEquals(300L, partial.balancePoints)
        assertEquals(1000L, partial.requiredPoints)
        assertFalse(partial.canRedeem)
        assertEquals(700L, partial.pointsRemaining)
        assertEquals(0.3f, partial.progressFraction, 0.001f)

        val exact = com.example.domain.ReferralWalletHelper.evaluateWalletStatus(
            profile = UserProfile(uid = "s1", walletPoints = 1000L),
            library = library,
            admissions = emptyList()
        )
        assertTrue(exact.canRedeem)
        assertEquals(0L, exact.pointsRemaining)
        assertEquals(1f, exact.progressFraction, 0.001f)

        val excess = com.example.domain.ReferralWalletHelper.evaluateWalletStatus(
            profile = UserProfile(uid = "s1", walletPoints = 1250L),
            library = library,
            admissions = emptyList()
        )
        assertTrue(excess.canRedeem)
        assertEquals(0L, excess.pointsRemaining)
        assertEquals(1f, excess.progressFraction, 0.001f)

        val zeroFee = com.example.domain.ReferralWalletHelper.evaluateWalletStatus(
            profile = UserProfile(uid = "s1", walletPoints = 500L),
            library = library.copy(monthlyFee = 0L),
            admissions = emptyList()
        )
        assertFalse(zeroFee.canRedeem)
        assertEquals(0L, zeroFee.requiredPoints)
    }

    @Test
    fun `library switch eligibility blocks active plan and allows switch after expiry`() {
        val now = Date(1_750_000_000_000L)
        val futureTs = com.google.firebase.Timestamp(Date(now.time + 5L * 86_400_000L))
        val pastTs = com.google.firebase.Timestamp(Date(now.time - 2L * 86_400_000L))

        val activeList = listOf(
            Admission(id = "a1", libraryId = "lib_1", libraryName = "Focus Hub", status = AdmissionStatus.ACTIVE.name, expiryDate = futureTs)
        )
        val blocked = com.example.domain.ReferralWalletHelper.evaluateLibrarySwitchEligibility(activeList, now)
        assertFalse(blocked.canSwitch)
        assertEquals("Focus Hub", blocked.activeLibraryName)
        assertNotNull(blocked.lockedUntilDate)

        val expiredList = listOf(
            Admission(id = "a1", libraryId = "lib_1", libraryName = "Focus Hub", status = AdmissionStatus.ACTIVE.name, expiryDate = pastTs)
        )
        val allowedAfterExpiry = com.example.domain.ReferralWalletHelper.evaluateLibrarySwitchEligibility(expiredList, now)
        assertTrue(allowedAfterExpiry.canSwitch)

        val noAdmissions = com.example.domain.ReferralWalletHelper.evaluateLibrarySwitchEligibility(emptyList(), now)
        assertTrue(noAdmissions.canSwitch)
    }

    @Test
    fun `normalize whatsapp number handles indian and international phone formats`() {
        assertEquals("919876543210", com.example.domain.ReferralWalletHelper.normalizeWhatsAppNumber("9876543210"))
        assertEquals("919876543210", com.example.domain.ReferralWalletHelper.normalizeWhatsAppNumber("098765 43210"))
        assertEquals("919876543210", com.example.domain.ReferralWalletHelper.normalizeWhatsAppNumber("+91-98765-43210"))
        assertEquals("", com.example.domain.ReferralWalletHelper.normalizeWhatsAppNumber("12345"))
    }

    @Test
    fun `student login invite message includes play store app link student name and login email`() {
        val msg = LibraryReferralManager.buildStudentLoginInviteMessage(
            studentName = "Aman Verma",
            libraryName = "StudySpace Central",
            libraryId = "lib_123",
            planName = "1 Month Plan",
            studentEmail = "aman@gmail.com"
        )
        assertTrue(msg.contains("Aman Verma"))
        assertTrue(msg.contains("StudySpace Central"))
        assertTrue(msg.contains("aman@gmail.com"))
        assertTrue(msg.contains("https://play.google.com/store/apps/details?id="))
        assertTrue(msg.contains("library_id%3Dlib_123"))
    }

    @Test
    fun `play console reviewer demo authenticator validates demo student and owner accounts and rejects wrong credentials`() {
        assertEquals(
            com.example.ui.demo.PlayDemoRole.STUDENT,
            com.example.ui.demo.PlayConsoleDemoAuthenticator.authenticate(
                "  Student.Demo@StudySpace.app ",
                "StudySpace@2026"
            )
        )
        assertEquals(
            com.example.ui.demo.PlayDemoRole.OWNER,
            com.example.ui.demo.PlayConsoleDemoAuthenticator.authenticate(
                "owner.demo@studyspace.app",
                "StudySpace@2026"
            )
        )
        assertNull(
            com.example.ui.demo.PlayConsoleDemoAuthenticator.authenticate(
                "student.demo@studyspace.app",
                "wrongpassword"
            )
        )
        assertNull(
            com.example.ui.demo.PlayConsoleDemoAuthenticator.authenticate(
                "random@gmail.com",
                "StudySpace@2026"
            )
        )

        val config = PlatformConfig()
        assertTrue(config.privacyPolicyUrl.startsWith("https://"))
        assertTrue(config.termsUrl.startsWith("https://"))
    }
}

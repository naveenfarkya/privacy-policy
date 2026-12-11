package com.example.data.remote

import com.example.data.model.AdminAlert
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.AppNotification
import com.example.data.model.Library
import com.example.data.model.LibraryPlan
import com.example.data.model.OwnerMonthlyLedger
import com.example.data.model.OwnerPayout
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralCode
import com.example.data.model.ReferralRecord
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.ReferralCodeGenerator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Future-ready payment provider contract. Defaults to manual QR verification today;
 * Razorpay or UPI autopay implementations can be plugged in without modifying screens.
 */
interface PaymentGateway {
    val providerType: String
}

class ManualQrPaymentProvider : PaymentGateway {
    override val providerType: String = "MANUAL_QR"
}

data class ValidatedReferralResult(
    val code: String,
    val referrerUserId: String,
    val referrerName: String,
    val discountAmount: Long
)

class AdmissionFinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val uid = requireUserId()
        val path = "platformConfig/settings"
        emitAll(
            db.collection("platformConfig").document("settings")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformConfig()
                    } else PlatformConfig()
                }
                .catch { error -> logAndRethrow(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun validateReferralCode(
        rawCode: String,
        student: UserProfile,
        config: PlatformConfig
    ): Result<ValidatedReferralResult> {
        val code = ReferralCodeGenerator.normalize(rawCode)
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Please enter a valid referral code."))
        }
        val path = "referralCodes/$code"
        return try {
            val uid = requireUserId()
            val doc = db.collection("referralCodes").document(code).get().await()
            val referralCode = if (doc.exists()) {
                doc.toObject(ReferralCode::class.java)
            } else null

            val errorMsg = ReferralCodeGenerator.validateEligibility(
                referralSystemEnabled = config.referralSystemEnabled,
                studentUid = uid,
                studentAlreadyUsedReferral = student.usedReferralCode.isNotBlank(),
                studentFirstPaymentDone = student.firstEligiblePaymentCompleted,
                referrerUid = referralCode?.ownerUserId,
                codeActive = referralCode?.active == true
            )
            if (errorMsg != null) {
                Result.failure(IllegalArgumentException(errorMsg))
            } else {
                Result.success(
                    ValidatedReferralResult(
                        code = referralCode!!.code,
                        referrerUserId = referralCode.ownerUserId,
                        referrerName = referralCode.ownerName,
                        discountAmount = config.referralDiscountAmount.coerceAtLeast(0L)
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Looks up a fellow student's Referral Code for Owner-controlled Library Referrals
     * (blocks self-referral and returns the referring student's UID and Name).
     */
    suspend fun lookupStudentReferralCode(
        rawCode: String,
        currentStudentUid: String
    ): Result<ValidatedReferralResult> {
        val code = ReferralCodeGenerator.normalize(rawCode)
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Please enter a valid referral code."))
        }
        val path = "referralCodes/$code"
        return try {
            val uid = requireUserId()
            val effectiveUid = currentStudentUid.ifBlank { uid }
            val doc = db.collection("referralCodes").document(code).get().await()
            if (!doc.exists()) {
                return Result.failure(IllegalArgumentException("Referral code not found. Please check and try again."))
            }
            val referralCode = doc.toObject(ReferralCode::class.java)
                ?: return Result.failure(IllegalArgumentException("Invalid referral code."))
            if (!referralCode.active) {
                return Result.failure(IllegalArgumentException("This referral code is no longer active."))
            }
            if (referralCode.ownerUserId == effectiveUid) {
                return Result.failure(IllegalArgumentException("You cannot use your own referral code."))
            }
            Result.success(
                ValidatedReferralResult(
                    code = referralCode.code,
                    referrerUserId = referralCode.ownerUserId,
                    referrerName = referralCode.ownerName,
                    discountAmount = 0L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Submits a new admission request. NEVER activates automatically — always enters
     * PENDING_VERIFICATION (when UTR & screenshot provided) or PENDING_PAYMENT.
     */
    suspend fun submitAdmissionRequest(
        student: UserProfile,
        library: Library,
        plan: LibraryPlan,
        validatedReferral: ValidatedReferralResult?,
        utrNumber: String,
        paymentScreenshotBase64: String
    ): Result<String> {
        val path = "admissions"
        return try {
            val uid = requireUserId()
            val cleanUtr = utrNumber.trim()
            val hasProof = cleanUtr.length >= 4 && paymentScreenshotBase64.isNotBlank()
            val status = if (hasProof) {
                AdmissionStatus.PENDING_VERIFICATION.name
            } else {
                AdmissionStatus.PENDING_PAYMENT.name
            }

            val feeBreakdown = AccountingEngine.calculateAdmissionFee(
                originalFee = plan.originalPrice,
                planDiscount = plan.discountAmount,
                referralDiscount = validatedReferral?.discountAmount ?: 0L
            )

            val admissionRef = db.collection("admissions").document()
            val payload = mutableMapOf<String, Any>(
                "studentId" to uid,
                "studentName" to student.fullName,
                "studentMobile" to student.mobileNumber,
                "libraryId" to library.id,
                "libraryName" to library.libraryName,
                "ownerId" to library.ownerId,
                "planId" to plan.id,
                "planName" to plan.planName,
                "planDurationType" to plan.durationType,
                "planDurationDays" to plan.durationDays,
                "originalFee" to feeBreakdown.grossFee,
                "planDiscount" to feeBreakdown.planDiscount,
                "referralCodeApplied" to (validatedReferral?.code ?: ""),
                "referrerUserId" to (validatedReferral?.referrerUserId ?: ""),
                "referralDiscount" to feeBreakdown.referralDiscount,
                "finalPayableAmount" to feeBreakdown.finalPayableAmount,
                "utrNumber" to cleanUtr,
                "paymentScreenshotBase64" to paymentScreenshotBase64.take(340_000),
                "status" to status,
                "adminNote" to "",
                "paymentProcessed" to false,
                "accountingMonth" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (hasProof) {
                payload["paymentDate"] = FieldValue.serverTimestamp()
            }

            val alertRef = db.collection("adminAlerts").document()
            val alertPayload = mapOf(
                "senderUserId" to uid,
                "title" to if (hasProof) "Payment Verification Needed" else "New Admission Started",
                "message" to if (hasProof) {
                    "${student.fullName} paid ${AccountingEngine.formatInr(feeBreakdown.finalPayableAmount)} for ${library.libraryName} (${plan.planName}) • UTR: $cleanUtr"
                } else {
                    "${student.fullName} requested ${plan.planName} at ${library.libraryName} (Awaiting payment proof)."
                },
                "category" to if (hasProof) "NEW_PAYMENT_REQUEST" else "NEW_ADMISSION",
                "relatedEntityId" to admissionRef.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(admissionRef, payload)
            batch.set(alertRef, alertPayload)
            batch.commit().await()
            Result.success(admissionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadPaymentProofForPendingAdmission(
        admission: Admission,
        utrNumber: String,
        paymentScreenshotBase64: String
    ): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            val uid = requireUserId()
            val cleanUtr = utrNumber.trim()
            require(cleanUtr.length in 4..64) { "Please enter a valid UTR / Transaction ID (at least 4 characters)." }
            require(paymentScreenshotBase64.isNotBlank()) { "Please upload your payment screenshot." }

            val admRef = db.collection("admissions").document(admission.id)
            val alertRef = db.collection("adminAlerts").document()

            val batch = db.batch()
            batch.update(
                admRef,
                mapOf(
                    "utrNumber" to cleanUtr,
                    "paymentScreenshotBase64" to paymentScreenshotBase64.take(340_000),
                    "paymentDate" to FieldValue.serverTimestamp(),
                    "status" to AdmissionStatus.PENDING_VERIFICATION.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                alertRef,
                mapOf(
                    "senderUserId" to uid,
                    "title" to "Payment Verification Needed",
                    "message" to "${admission.studentName} submitted UTR $cleanUtr for ${admission.libraryName} (${AccountingEngine.formatInr(admission.finalPayableAmount)}).",
                    "category" to "NEW_PAYMENT_REQUEST",
                    "relatedEntityId" to admission.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Student applies online for admission and pays Cash on Counter directly to the Library Owner.
     * Supports selecting an exact visual seat (stored privacy-safely in `seatSlots`) and
     * applying a friend's Student Referral Code (tracked for the Library Owner's referral offer).
     */
    suspend fun submitCashOnCounterAdmission(
        student: UserProfile,
        library: Library,
        plan: LibraryPlan,
        selectedSeatNumber: Long = 0L,
        validatedReferral: ValidatedReferralResult? = null
    ): Result<String> {
        val path = "admissions"
        return try {
            val uid = requireUserId()
            val existingSnap = db.collection("admissions")
                .whereEqualTo("studentId", uid)
                .get()
                .await()
            val existingAdmissions = existingSnap.documents.mapNotNull { doc ->
                doc.toObject(Admission::class.java)?.copy(id = doc.id)
            }
            val eligibility = com.example.domain.StudentPlanEligibilityHelper.evaluatePlanEligibility(
                admissions = existingAdmissions,
                libraryId = library.id,
                plan = plan
            )
            when (eligibility) {
                is com.example.domain.PlanApplyEligibility.AlreadyActive -> {
                    return Result.failure(
                        IllegalStateException(
                            "You already have an active ${plan.planName} plan. You can apply for the same plan again after it expires, or upgrade to another plan."
                        )
                    )
                }
                is com.example.domain.PlanApplyEligibility.AlreadyPending -> {
                    return Result.failure(
                        IllegalStateException(
                            "You already have a pending admission request for ${plan.planName} at ${library.libraryName}."
                        )
                    )
                }
                else -> Unit
            }

            // If student picked a specific seat, verify it is still free before committing
            val safeSeatNumber = selectedSeatNumber.coerceIn(0L, library.totalSeats.coerceAtLeast(5000L))
            if (safeSeatNumber > 0L) {
                val seatDocId = com.example.domain.SeatMapHelper.seatDocId(safeSeatNumber.toInt())
                val existingSeat = db.collection("libraries").document(library.id)
                    .collection("seatSlots").document(seatDocId)
                    .get().await()
                if (existingSeat.exists()) {
                    val occupiedBy = existingSeat.getString("studentId").orEmpty()
                    if (occupiedBy != uid) {
                        return Result.failure(
                            IllegalStateException("Seat S$safeSeatNumber was just booked by another student. Please choose another green seat.")
                        )
                    }
                }
            }

            val feeBreakdown = AccountingEngine.calculateAdmissionFee(
                originalFee = plan.originalPrice,
                planDiscount = plan.discountAmount,
                referralDiscount = 0L
            )
            val cleanStudentName = com.example.domain.TextFormatHelper.toProperTitleCase(student.fullName).ifBlank { "Student" }.take(100)
            val studentGender = student.parsedGender?.name ?: com.example.data.model.StudentGender.MALE.name
            val refCode = validatedReferral?.code?.trim().orEmpty().take(24)
            val refUid = validatedReferral?.referrerUserId?.trim().orEmpty().take(128)
            val refName = validatedReferral?.referrerName?.trim().orEmpty().take(100)
            val hasRef = refCode.isNotBlank() && refUid.isNotBlank() && refUid != uid

            val admissionRef = db.collection("admissions").document()
            val payload = mapOf(
                "studentId" to uid,
                "studentName" to cleanStudentName,
                "studentMobile" to student.mobileNumber.trim().take(15),
                "studentEmail" to com.example.domain.TextFormatHelper.normalizeEmail(student.email).take(120),
                "studentDob" to com.example.domain.BirthdayHelper.normalizeDob(student.dateOfBirth),
                "studentGender" to studentGender,
                "seatNumber" to safeSeatNumber,
                "claimableByStudent" to false,
                "libraryId" to library.id,
                "libraryName" to library.libraryName.trim().take(120),
                "ownerId" to library.ownerId,
                "planId" to plan.id,
                "planName" to plan.planName.trim().take(80),
                "planDurationType" to plan.durationType,
                "planDurationDays" to plan.durationDays,
                "originalFee" to feeBreakdown.grossFee,
                "planDiscount" to feeBreakdown.planDiscount,
                "referralCodeApplied" to if (hasRef) refCode else "",
                "referrerUserId" to if (hasRef) refUid else "",
                "referredByStudentName" to if (hasRef) refName else "",
                "ownerReferralRewardStatus" to if (hasRef) "PENDING" else "",
                "referralDiscount" to 0L,
                "finalPayableAmount" to feeBreakdown.finalPayableAmount,
                "utrNumber" to "CASH_ON_COUNTER",
                "paymentScreenshotBase64" to "",
                "status" to AdmissionStatus.PENDING_PAYMENT.name,
                "adminNote" to "",
                "paymentProcessed" to false,
                "accountingMonth" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(admissionRef, payload)

            // Reserve privacy-safe seatSlot (seat number + gender only, zero PII)
            if (safeSeatNumber > 0L) {
                val seatDocId = com.example.domain.SeatMapHelper.seatDocId(safeSeatNumber.toInt())
                val seatRef = db.collection("libraries").document(library.id)
                    .collection("seatSlots").document(seatDocId)
                batch.set(
                    seatRef,
                    mapOf(
                        "libraryId" to library.id,
                        "ownerId" to library.ownerId,
                        "seatNumber" to safeSeatNumber,
                        "gender" to studentGender,
                        "studentId" to uid,
                        "admissionId" to admissionRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Notify Library Owner immediately with tone when any student purchases or upgrades a plan
            if (library.ownerId.isNotBlank() && library.ownerId != uid) {
                val isUpgrade = eligibility is com.example.domain.PlanApplyEligibility.UpgradeAvailable &&
                    eligibility.currentActiveAdmission.libraryId == library.id
                val seatSuffix = if (safeSeatNumber > 0L) " • Seat S$safeSeatNumber" else ""
                val refSuffix = if (hasRef) " • Referred by $refName ($refCode)" else ""
                val notifTitle = if (isUpgrade) {
                    "Student Plan Upgrade • ${plan.planName}"
                } else {
                    "New Student Plan Purchase • ${plan.planName}"
                }
                val notifMessage = if (isUpgrade) {
                    val prevPlan = (eligibility as com.example.domain.PlanApplyEligibility.UpgradeAvailable).currentActiveAdmission.planName
                    "$cleanStudentName applied to upgrade from $prevPlan to ${plan.planName} (${AccountingEngine.formatInr(feeBreakdown.finalPayableAmount)} Cash)$seatSuffix$refSuffix at ${library.libraryName}."
                } else {
                    "$cleanStudentName applied for ${plan.planName} (${AccountingEngine.formatInr(feeBreakdown.finalPayableAmount)} Cash on Counter)$seatSuffix$refSuffix at ${library.libraryName}."
                }
                val ownerNotifRef = db.collection("users")
                    .document(library.ownerId)
                    .collection("notifications")
                    .document()
                batch.set(
                    ownerNotifRef,
                    mapOf(
                        "title" to notifTitle.take(120),
                        "message" to notifMessage.take(500),
                        "category" to if (isUpgrade) "PLAN_UPGRADE" else "NEW_ADMISSION",
                        "read" to false,
                        "relatedEntityId" to admissionRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(admissionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Library Owner manually adds a walk-in student directly into their library roster.
     * Marked `claimableByStudent = true` so when that student later signs in normally with their
     * mobile number or email, their seat and fee status link automatically to their account.
     */
    suspend fun ownerAddWalkInStudent(
        library: Library,
        studentName: String,
        studentMobile: String,
        studentEmail: String = "",
        studentDob: String = "",
        studentGender: String = com.example.data.model.StudentGender.MALE.name,
        seatNumber: Long = 0L,
        planName: String,
        planId: String,
        durationType: String,
        durationDays: Long,
        feeAmount: Long,
        cashPaidNow: Boolean,
        note: String
    ): Result<String> {
        val path = "admissions"
        return try {
            val ownerUid = requireUserId()
            val cleanName = com.example.domain.TextFormatHelper.toProperTitleCase(studentName)
            val cleanMobile = studentMobile.trim().filter { it.isDigit() }
            val cleanEmail = com.example.domain.TextFormatHelper.normalizeEmail(studentEmail).take(120)
            val cleanDob = com.example.domain.BirthdayHelper.normalizeDob(studentDob)
            val cleanGender = com.example.data.model.StudentGender.fromRaw(studentGender).name
            val safeSeatNumber = seatNumber.coerceIn(0L, library.totalSeats.coerceAtLeast(5000L))
            require(cleanName.length in 2..100) { "Enter student's full name." }
            require(cleanMobile.length in 10..15) { "Enter a valid 10-digit mobile number." }
            require(com.example.domain.ExpiryReminderHelper.isValidEmail(cleanEmail)) {
                "Enter student's valid Email address (mandatory)."
            }
            require(com.example.domain.BirthdayHelper.isValidDobOrBlank(cleanDob)) {
                "Enter Date of Birth as DD-MM-YYYY (or leave blank)."
            }
            require(feeAmount >= 1L) { "Enter a valid fee amount." }

            val now = java.util.Date()
            val days = durationDays.coerceAtLeast(1L)
            val accountingMonth = AccountingEngine.currentAccountingMonth(now)
            val admissionRef = db.collection("admissions").document()
            val walkInId = "walkin_${cleanMobile}_${System.currentTimeMillis() % 10000}"

            val existingLibraryAdmissions = runCatching {
                db.collection("admissions")
                    .whereEqualTo("ownerId", ownerUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toObject(Admission::class.java)?.copy(id = it.id) }
            }.getOrDefault(emptyList())

            // Block enrolling a brand-new student when all library seats are full
            if (library.totalSeats > 0L) {
                val remainingSeats = com.example.domain.OwnerStudentRosterHelper.calculateRemainingSeats(
                    totalSeats = library.totalSeats,
                    admissions = existingLibraryAdmissions,
                    libraryId = library.id,
                    now = now
                )
                val alreadyOccupying = com.example.domain.OwnerStudentRosterHelper.isAlreadyActiveStudent(
                    admissions = existingLibraryAdmissions,
                    libraryId = library.id,
                    studentEmail = cleanEmail,
                    studentMobile = cleanMobile,
                    now = now
                )
                require(remainingSeats > 0L || alreadyOccupying) {
                    "All ${library.totalSeats} seats are currently full! Increase Total Seats in Library Profile or wait for a seat to free up."
                }
            }

            val probeAdmission = Admission(
                id = admissionRef.id,
                studentId = walkInId,
                studentMobile = cleanMobile,
                studentEmail = cleanEmail,
                libraryId = library.id,
                planDurationDays = days
            )
            val stackedDates = com.example.domain.StudentPlanEligibilityHelper.calculateStackedActivationDates(
                existingLibraryAdmissions = existingLibraryAdmissions,
                targetAdmission = probeAdmission,
                now = now
            )

            val payload = mutableMapOf<String, Any>(
                "studentId" to walkInId,
                "studentName" to cleanName,
                "studentMobile" to cleanMobile,
                "studentEmail" to cleanEmail,
                "studentDob" to cleanDob,
                "studentGender" to cleanGender,
                "seatNumber" to safeSeatNumber,
                "claimableByStudent" to true,
                "libraryId" to library.id,
                "libraryName" to library.libraryName,
                "ownerId" to ownerUid,
                "planId" to planId.ifBlank { "custom_plan" },
                "planName" to planName.trim().ifBlank { "Monthly Seat" }.take(80),
                "planDurationType" to durationType,
                "planDurationDays" to days,
                "originalFee" to feeAmount,
                "planDiscount" to 0L,
                "referralCodeApplied" to "",
                "referrerUserId" to "",
                "referredByStudentName" to "",
                "ownerReferralRewardStatus" to "",
                "referralDiscount" to 0L,
                "finalPayableAmount" to feeAmount,
                "utrNumber" to if (cashPaidNow) "CASH_COUNTER" else "CASH_DUE",
                "paymentScreenshotBase64" to "",
                "status" to if (cashPaidNow) AdmissionStatus.ACTIVE.name else AdmissionStatus.PENDING_PAYMENT.name,
                "adminNote" to note.trim().ifBlank { if (cashPaidNow) "Added by Owner • Cash Paid" else "Added by Owner • Cash Due" }.take(500),
                "paymentProcessed" to cashPaidNow,
                "accountingMonth" to if (cashPaidNow) accountingMonth else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cashPaidNow) {
                payload["paymentDate"] = Timestamp(now)
                payload["startDate"] = Timestamp(stackedDates.startDate)
                payload["expiryDate"] = Timestamp(stackedDates.expiryDate)
                payload["nextFeeDueDate"] = Timestamp(stackedDates.expiryDate)
            }
            val batch = db.batch()
            batch.set(admissionRef, payload)
            if (safeSeatNumber > 0L) {
                val seatDocId = com.example.domain.SeatMapHelper.seatDocId(safeSeatNumber.toInt())
                val seatRef = db.collection("libraries").document(library.id)
                    .collection("seatSlots").document(seatDocId)
                batch.set(
                    seatRef,
                    mapOf(
                        "libraryId" to library.id,
                        "ownerId" to ownerUid,
                        "seatNumber" to safeSeatNumber,
                        "gender" to cleanGender,
                        "studentId" to walkInId,
                        "admissionId" to admissionRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(admissionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Automatically finds and links any Owner-added walk-in admissions matching this Student's
     * mobile number or Google email so the Student sees their library seat immediately upon login.
     */
    suspend fun claimWalkInAdmissionsForStudent(student: UserProfile): Int {
        val uid = auth.currentUser?.uid ?: return 0
        if (student.uid != uid) return 0
        val matchedDocIds = linkedSetOf<String>()
        val cleanMobile = student.mobileNumber.trim().filter { it.isDigit() }
        val cleanEmail = (auth.currentUser?.email ?: student.email).trim().lowercase()

        if (cleanMobile.length in 10..15) {
            try {
                val mobileSnap = db.collection("admissions")
                    .whereEqualTo("claimableByStudent", true)
                    .whereEqualTo("studentMobile", cleanMobile)
                    .get().await()
                mobileSnap.documents.forEach { matchedDocIds.add(it.id) }
            } catch (_: Exception) {
                // Non-fatal fallback
            }
        }
        if (cleanEmail.isNotBlank()) {
            try {
                val emailSnap = db.collection("admissions")
                    .whereEqualTo("claimableByStudent", true)
                    .whereEqualTo("studentEmail", cleanEmail)
                    .get().await()
                emailSnap.documents.forEach { matchedDocIds.add(it.id) }
            } catch (_: Exception) {
                // Non-fatal fallback
            }
        }
        if (matchedDocIds.isEmpty()) return 0

        return try {
            val batch = db.batch()
            matchedDocIds.forEach { docId ->
                batch.update(
                    db.collection("admissions").document(docId),
                    mapOf(
                        "studentId" to uid,
                        "claimableByStudent" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Library Seat Linked!",
                    "message" to "Your Library Owner had already added your seat. Your admission and fee plan are now synced to your account.",
                    "category" to "SYSTEM",
                    "read" to false,
                    "relatedEntityId" to matchedDocIds.first(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            matchedDocIds.size
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "admissions")
            0
        }
    }

    /**
     * Allows a Library Owner to send a Birthday Wish or Fee Reminder directly to a linked Student.
     */
    suspend fun sendOwnerNotificationToStudent(
        admission: Admission,
        title: String,
        message: String,
        category: String
    ): Result<Unit> {
        if (admission.studentId.startsWith("walkin_") || admission.studentId.isBlank()) {
            return Result.success(Unit)
        }
        val path = "users/${admission.studentId}/notifications"
        return try {
            requireUserId()
            db.collection("users").document(admission.studentId)
                .collection("notifications").document()
                .set(
                    mapOf(
                        "title" to title.trim().take(120),
                        "message" to message.trim().take(500),
                        "category" to category,
                        "read" to false,
                        "relatedEntityId" to admission.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Allows a Library Owner to broadcast a custom update/announcement (formatted in Title Case)
     * to ALL linked app students of their library OR to a specific student.
     */
    suspend fun sendOwnerCustomUpdateToStudents(
        libraryName: String,
        admissions: List<Admission>,
        targetStudentAdmissionId: String?,
        title: String,
        message: String
    ): Result<Int> {
        val path = "users/notifications"
        return try {
            requireUserId()
            val cleanTitle = com.example.domain.TextFormatHelper.toProperTitleCase(title).take(120)
            val cleanMessage = com.example.domain.TextFormatHelper.toProperTitleCase(message).take(500)
            require(cleanTitle.length >= 2) { "Please enter an update title." }
            require(cleanMessage.length >= 2) { "Please enter an update message." }

            val eligibleAdmissions = admissions.filter { adm ->
                adm.studentId.isNotBlank() &&
                    !adm.studentId.startsWith("walkin_") &&
                    adm.parsedStatus != AdmissionStatus.REJECTED &&
                    adm.parsedStatus != AdmissionStatus.CANCELLED
            }

            val targets: List<Admission> = if (!targetStudentAdmissionId.isNullOrBlank()) {
                val chosen = eligibleAdmissions.firstOrNull { it.id == targetStudentAdmissionId }
                    ?: return Result.failure(
                        IllegalStateException("Selected student has not signed in to the StudySpace app yet.")
                    )
                listOf(chosen)
            } else {
                // One notification per unique linked student (prefer active admission as relatedEntityId)
                eligibleAdmissions
                    .groupBy { it.studentId }
                    .values
                    .map { group ->
                        group.firstOrNull { it.parsedStatus == AdmissionStatus.ACTIVE } ?: group.first()
                    }
            }

            if (targets.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No linked app students found yet. Students receive in-app updates once they sign in to StudySpace.")
                )
            }

            val fullTitle = if (libraryName.isNotBlank() && !cleanTitle.contains(libraryName, ignoreCase = true)) {
                "$cleanTitle • $libraryName".take(120)
            } else {
                cleanTitle
            }

            targets.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { adm ->
                    val notifRef = db.collection("users")
                        .document(adm.studentId)
                        .collection("notifications")
                        .document()
                    batch.set(
                        notifRef,
                        mapOf(
                            "title" to fullTitle,
                            "message" to cleanMessage,
                            "category" to "LIBRARY_UPDATE",
                            "read" to false,
                            "relatedEntityId" to adm.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(targets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Library Owner collects Cash on Counter from an online-applied, upgrade, or due student
     * and activates/renews their seat. If the student already has an active unexpired plan at
     * this library (e.g., 1-Month upgrading to 3-Month), the new plan starts immediately AFTER
     * the existing plan's expiry date so no paid days are lost.
     */
    suspend fun ownerMarkCashPaidAndActivate(
        admission: Admission,
        note: String = "Cash collected at library counter"
    ): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            val ownerUid = requireUserId()
            val now = java.util.Date()
            val existingLibraryAdmissions = runCatching {
                db.collection("admissions")
                    .whereEqualTo("ownerId", ownerUid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.toObject(Admission::class.java)?.copy(id = it.id) }
            }.getOrDefault(emptyList())

            val stacked = com.example.domain.StudentPlanEligibilityHelper.calculateStackedActivationDates(
                existingLibraryAdmissions = existingLibraryAdmissions,
                targetAdmission = admission,
                now = now
            )
            val accountingMonth = AccountingEngine.currentAccountingMonth(now)
            val finalStart = if (admission.parsedStatus == AdmissionStatus.ACTIVE && admission.startDate != null && !stacked.stackedAfterExistingExpiry) {
                admission.startDate
            } else {
                Timestamp(stacked.startDate)
            }

            val batch = db.batch()
            val admissionUpdates = mutableMapOf<String, Any>(
                "status" to AdmissionStatus.ACTIVE.name,
                "paymentProcessed" to true,
                "paymentDate" to Timestamp(now),
                "startDate" to finalStart,
                "expiryDate" to Timestamp(stacked.expiryDate),
                "nextFeeDueDate" to Timestamp(stacked.expiryDate),
                "utrNumber" to "CASH_COUNTER",
                "accountingMonth" to accountingMonth,
                "adminNote" to note.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Automatically credit Student Referral Wallet points (1 Point = ₹1) if referred & not yet credited
            if (admission.isReferredByStudent &&
                !admission.referralPointsCredited &&
                admission.referrerUserId.isNotBlank() &&
                !admission.referrerUserId.startsWith("walkin_") &&
                admission.referrerUserId != admission.studentId &&
                admission.libraryId.isNotBlank()
            ) {
                val libSnap = runCatching {
                    db.collection("libraries").document(admission.libraryId).get().await()
                }.getOrNull()
                val lib = libSnap?.toObject(Library::class.java)?.copy(id = libSnap.id)
                val rewardPoints = if (lib != null && lib.referralProgramEnabled && lib.referralRewardAmountInr > 0L) {
                    lib.referralRewardAmountInr * com.example.domain.ReferralWalletHelper.POINTS_PER_RUPEE
                } else 0L

                if (rewardPoints > 0L && lib != null) {
                    admissionUpdates["referralPointsAwarded"] = rewardPoints
                    admissionUpdates["referralPointsCredited"] = true
                    admissionUpdates["ownerReferralRewardStatus"] = "REWARDED"

                    val referrerRef = db.collection("users").document(admission.referrerUserId)
                    batch.update(
                        referrerRef,
                        mapOf(
                            "walletPoints" to FieldValue.increment(rewardPoints),
                            "walletLibraryId" to lib.id,
                            "walletLibraryName" to lib.libraryName.take(120),
                            "totalReferralPointsEarned" to FieldValue.increment(rewardPoints),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val refNotifRef = referrerRef.collection("notifications").document()
                    batch.set(
                        refNotifRef,
                        mapOf(
                            "title" to "+$rewardPoints Wallet Points Earned!",
                            "message" to "${admission.studentName} joined ${lib.libraryName} using your code! $rewardPoints Points (₹$rewardPoints) added to your Referral Wallet.".take(500),
                            "category" to "REFERRAL_REWARD",
                            "read" to false,
                            "relatedEntityId" to admission.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.update(
                db.collection("admissions").document(admission.id),
                admissionUpdates
            )

            // Notify linked Student with tone about activation & exact validity dates
            if (admission.studentId.isNotBlank() && !admission.studentId.startsWith("walkin_")) {
                val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
                val startStr = fmt.format(finalStart.toDate())
                val endStr = fmt.format(stacked.expiryDate)
                val studentNotifRef = db.collection("users")
                    .document(admission.studentId)
                    .collection("notifications")
                    .document()
                val title = if (stacked.stackedAfterExistingExpiry) {
                    "Plan Upgrade Activated!"
                } else {
                    "Library Plan Activated!"
                }
                val message = if (stacked.stackedAfterExistingExpiry) {
                    "Your upgraded ${admission.planName} at ${admission.libraryName} is confirmed! It starts right after your current plan expires ($startStr) and is valid until $endStr."
                } else {
                    "Your ${admission.planName} at ${admission.libraryName} is now active ($startStr to $endStr)."
                }
                batch.set(
                    studentNotifRef,
                    mapOf(
                        "title" to title.take(120),
                        "message" to message.take(500),
                        "category" to "PLAN_ACTIVATED",
                        "read" to false,
                        "relatedEntityId" to admission.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerRejectAdmission(
        admission: Admission,
        reason: String
    ): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            requireUserId()
            db.collection("admissions").document(admission.id).update(
                mapOf(
                    "status" to AdmissionStatus.REJECTED.name,
                    "adminNote" to reason.trim().ifBlank { "Declined by Library Owner" }.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerDeleteAdmission(admissionId: String): Result<Unit> {
        val path = "admissions/$admissionId"
        return try {
            requireUserId()
            db.collection("admissions").document(admissionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Marks an Owner-controlled Student Referral as REWARDED, credits Referral Wallet points
     * (1 Point = ₹1) if not already credited on activation, and notifies the referring student.
     */
    suspend fun ownerMarkReferralRewardGiven(
        admission: Admission,
        rewardOfferSummary: String = ""
    ): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "ownerReferralRewardStatus" to "REWARDED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var creditedPointsNow = 0L
            if (!admission.referralPointsCredited &&
                admission.referrerUserId.isNotBlank() &&
                !admission.referrerUserId.startsWith("walkin_") &&
                admission.libraryId.isNotBlank()
            ) {
                val libSnap = runCatching {
                    db.collection("libraries").document(admission.libraryId).get().await()
                }.getOrNull()
                val lib = libSnap?.toObject(Library::class.java)?.copy(id = libSnap.id)
                val pts = if (lib != null && lib.referralRewardAmountInr > 0L) {
                    lib.referralRewardAmountInr * com.example.domain.ReferralWalletHelper.POINTS_PER_RUPEE
                } else 0L
                if (pts > 0L && lib != null) {
                    creditedPointsNow = pts
                    updates["referralPointsAwarded"] = pts
                    updates["referralPointsCredited"] = true
                    batch.update(
                        db.collection("users").document(admission.referrerUserId),
                        mapOf(
                            "walletPoints" to FieldValue.increment(pts),
                            "walletLibraryId" to lib.id,
                            "walletLibraryName" to lib.libraryName.take(120),
                            "totalReferralPointsEarned" to FieldValue.increment(pts),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.update(
                db.collection("admissions").document(admission.id),
                updates
            )
            if (admission.referrerUserId.isNotBlank() && !admission.referrerUserId.startsWith("walkin_")) {
                val rewardText = if (creditedPointsNow > 0L) {
                    "$creditedPointsNow Wallet Points (₹$creditedPointsNow)"
                } else {
                    rewardOfferSummary.trim().ifBlank { "your library referral reward" }
                }
                val notifRef = db.collection("users")
                    .document(admission.referrerUserId)
                    .collection("notifications")
                    .document()
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to if (creditedPointsNow > 0L) "+$creditedPointsNow Wallet Points Credited!" else "Referral Reward Given!",
                        "message" to "${admission.libraryName} credited $rewardText for referring ${admission.studentName}.".take(500),
                        "category" to "REFERRAL_REWARD",
                        "read" to false,
                        "relatedEntityId" to admission.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically redeems the Student's Referral Wallet Points (1 Point = ₹1) to automatically
     * extend their plan by 1 full Month (30 days) at their current library.
     */
    suspend fun redeemWalletPointsForOneMonth(
        student: UserProfile,
        library: Library,
        existingAdmissions: List<Admission>
    ): Result<Unit> {
        val path = "admissions"
        return try {
            val uid = requireUserId()
            require(student.uid == uid) { "Please sign in with your Student account." }
            val walletStatus = com.example.domain.ReferralWalletHelper.evaluateWalletStatus(
                profile = student,
                library = library,
                admissions = existingAdmissions
            )
            require(walletStatus.requiredPoints > 0L) {
                "Library monthly fee is not configured yet. Ask your Library Owner to set the Monthly Fee."
            }
            require(walletStatus.canRedeem) {
                "You need ${walletStatus.pointsRemaining} more Points (₹${walletStatus.pointsRemaining}) to redeem 1 Free Month."
            }

            val requiredPoints = walletStatus.requiredPoints
            val newBalance = (student.walletPoints - requiredPoints).coerceAtLeast(0L)
            val now = java.util.Date()
            val accountingMonth = AccountingEngine.currentAccountingMonth(now)
            val latestSeatNumber = existingAdmissions
                .filter { it.libraryId == library.id && it.seatNumber > 0L }
                .maxByOrNull { it.createdAt?.seconds ?: 0L }
                ?.seatNumber ?: 0L

            val admissionRef = db.collection("admissions").document()
            val probeAdmission = Admission(
                id = admissionRef.id,
                studentId = uid,
                studentMobile = student.mobileNumber,
                studentEmail = student.email,
                libraryId = library.id,
                planDurationDays = com.example.domain.ReferralWalletHelper.REDEEM_PLAN_DURATION_DAYS
            )
            val stacked = com.example.domain.StudentPlanEligibilityHelper.calculateStackedActivationDates(
                existingLibraryAdmissions = existingAdmissions,
                targetAdmission = probeAdmission,
                now = now
            )

            val cleanStudentName = com.example.domain.TextFormatHelper.toProperTitleCase(student.fullName).ifBlank { "Student" }.take(100)
            val studentGender = student.parsedGender?.name ?: com.example.data.model.StudentGender.MALE.name
            val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
            val startStr = fmt.format(stacked.startDate)
            val endStr = fmt.format(stacked.expiryDate)

            val admissionPayload = mapOf(
                "studentId" to uid,
                "studentName" to cleanStudentName,
                "studentMobile" to student.mobileNumber.trim().take(15),
                "studentEmail" to com.example.domain.TextFormatHelper.normalizeEmail(student.email).take(120),
                "studentDob" to com.example.domain.BirthdayHelper.normalizeDob(student.dateOfBirth),
                "studentGender" to studentGender,
                "seatNumber" to latestSeatNumber,
                "claimableByStudent" to false,
                "libraryId" to library.id,
                "libraryName" to library.libraryName.trim().take(120),
                "ownerId" to library.ownerId,
                "planId" to "wallet_redeem_1m",
                "planName" to "1 Month Free (Referral Wallet)",
                "planDurationType" to com.example.data.model.PlanDurationType.MONTHLY.name,
                "planDurationDays" to com.example.domain.ReferralWalletHelper.REDEEM_PLAN_DURATION_DAYS,
                "originalFee" to requiredPoints,
                "planDiscount" to 0L,
                "referralCodeApplied" to "",
                "referrerUserId" to "",
                "referredByStudentName" to "",
                "ownerReferralRewardStatus" to "",
                "referralPointsAwarded" to 0L,
                "referralPointsCredited" to false,
                "paidViaWalletPoints" to requiredPoints,
                "referralDiscount" to 0L,
                "finalPayableAmount" to 0L,
                "utrNumber" to "WALLET_REDEEM",
                "paymentScreenshotBase64" to "",
                "paymentDate" to Timestamp(now),
                "status" to AdmissionStatus.ACTIVE.name,
                "startDate" to Timestamp(stacked.startDate),
                "expiryDate" to Timestamp(stacked.expiryDate),
                "nextFeeDueDate" to Timestamp(stacked.expiryDate),
                "adminNote" to "Auto-extended 30 days using $requiredPoints Referral Wallet Points (₹$requiredPoints)",
                "paymentProcessed" to true,
                "accountingMonth" to accountingMonth,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            // 1. Deduct exact points from Student's Referral Wallet
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "walletPoints" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // 2. Create 30-day ACTIVE Wallet-Redeemed Admission
            batch.set(admissionRef, admissionPayload)

            // 3. Notify Student
            val studentNotifRef = db.collection("users").document(uid)
                .collection("notifications").document()
            batch.set(
                studentNotifRef,
                mapOf(
                    "title" to "1 Month Free Plan Activated!",
                    "message" to "Redeemed $requiredPoints Points (₹$requiredPoints) at ${library.libraryName}. Valid from $startStr to $endStr.".take(500),
                    "category" to "WALLET_REDEEM",
                    "read" to false,
                    "relatedEntityId" to admissionRef.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // 4. Notify Library Owner
            if (library.ownerId.isNotBlank() && library.ownerId != uid) {
                val ownerNotifRef = db.collection("users").document(library.ownerId)
                    .collection("notifications").document()
                batch.set(
                    ownerNotifRef,
                    mapOf(
                        "title" to "Student Redeemed 1 Free Month!",
                        "message" to "$cleanStudentName redeemed $requiredPoints Referral Wallet Points (₹$requiredPoints) for 1 Month Free at ${library.libraryName} ($startStr to $endStr).".take(500),
                        "category" to "WALLET_REDEEM",
                        "read" to false,
                        "relatedEntityId" to admissionRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeReferredAdmissionsByStudent(referrerUid: String): Flow<List<Admission>> = flow {
        if (referrerUid.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "admissions"
        emitAll(
            db.collection(path).whereEqualTo("referrerUserId", referrerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Admission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, referrerUid) }
        )
    }

    fun observeStudentAdmissions(studentId: String): Flow<List<Admission>> = flow {
        if (studentId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "admissions"
        emitAll(
            db.collection(path).whereEqualTo("studentId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Admission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, studentId) }
        )
    }

    fun observeOwnerAdmissions(ownerId: String): Flow<List<Admission>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "admissions"
        emitAll(
            db.collection(path).whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Admission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeStudentPayments(studentId: String): Flow<List<PaymentRecord>> = flow {
        if (studentId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "payments"
        emitAll(
            db.collection(path).whereEqualTo("studentId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, studentId) }
        )
    }

    fun observeOwnerLedgers(ownerId: String): Flow<List<OwnerMonthlyLedger>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "ownerLedgers"
        emitAll(
            db.collection(path).whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OwnerMonthlyLedger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.accountingMonth }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeOwnerPayouts(ownerId: String): Flow<List<OwnerPayout>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "ownerPayouts"
        emitAll(
            db.collection(path).whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OwnerPayout::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeStudentReferrals(studentId: String): Flow<List<ReferralRecord>> = flow {
        if (studentId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "referrals"
        emitAll(
            db.collection(path).whereEqualTo("referrerUserId", studentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, studentId) }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        if (userId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    val cutoffMs = System.currentTimeMillis() - NOTIFICATION_RETENTION_MS
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { notif ->
                            val createdMs = notif.createdAt?.toDate()?.time
                            createdMs == null || createdMs >= cutoffMs
                        }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, userId) }
        )
    }

    /**
     * Auto-deletes notifications older than 15 days from Firestore to keep inbox clean & zero-cost.
     */
    suspend fun pruneExpiredNotifications(userId: String) {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return
        try {
            val cutoffMs = System.currentTimeMillis() - NOTIFICATION_RETENTION_MS
            val snap = db.collection("users").document(userId).collection("notifications").get().await()
            val expiredRefs = snap.documents.filter { doc ->
                val ts = doc.getTimestamp("createdAt")?.toDate()?.time ?: return@filter false
                ts < cutoffMs
            }.map { it.reference }
            if (expiredRefs.isEmpty()) return
            expiredRefs.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
        } catch (_: Exception) {
            // Non-fatal cleanup
        }
    }

    suspend fun pruneExpiredAdminAlerts() {
        if (auth.currentUser == null) return
        try {
            val cutoffMs = System.currentTimeMillis() - NOTIFICATION_RETENTION_MS
            val snap = db.collection("adminAlerts").get().await()
            val expiredRefs = snap.documents.filter { doc ->
                val ts = doc.getTimestamp("createdAt")?.toDate()?.time ?: return@filter false
                ts < cutoffMs
            }.map { it.reference }
            if (expiredRefs.isEmpty()) return
            expiredRefs.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
        } catch (_: Exception) {
            // Non-fatal cleanup
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(userId)
                .collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Zero-cost automatic in-app fee reminder generator: runs when the student opens the app
     * and creates deterministic reminder notifications for Upcoming Fee (<=5 days),
     * Fee Due Today (0 days), or Expired Admissions without requiring a paid server.
     */
    suspend fun syncStudentFeeReminders(userId: String, admissions: List<Admission>) {
        if (userId.isBlank() || auth.currentUser?.uid != userId) return
        val nowMs = System.currentTimeMillis()
        val notifCol = db.collection("users").document(userId).collection("notifications")
        admissions.filter { it.parsedStatus == AdmissionStatus.ACTIVE }.forEach { admission ->
            val expiryMs = admission.expiryDate?.toDate()?.time ?: return@forEach
            val diffDays = TimeUnit.MILLISECONDS.toDays(expiryMs - nowMs)
            val (docId, title, message, category) = when {
                diffDays < 0L -> Quad(
                    "rem_exp_${admission.id}",
                    "Admission Expired",
                    "Your ${admission.planName} plan at ${admission.libraryName} has expired. Renew now to keep your seat.",
                    "ADMISSION_EXPIRY"
                )
                diffDays == 0L -> Quad(
                    "rem_due_${admission.id}",
                    "Fee Due Today",
                    "Your library fee for ${admission.libraryName} (${admission.planName}) is due today.",
                    "FEE_DUE_TODAY"
                )
                diffDays in 1L..5L -> Quad(
                    "rem_up_${admission.id}",
                    "Upcoming Fee Reminder",
                    "Your ${admission.planName} plan at ${admission.libraryName} expires in $diffDays day(s). Renew early to avoid interruption.",
                    "FEE_REMINDER"
                )
                else -> return@forEach
            }
            try {
                val docRef = notifCol.document(docId)
                if (!docRef.get().await().exists()) {
                    docRef.set(
                        mapOf(
                            "title" to title,
                            "message" to message,
                            "category" to category,
                            "read" to false,
                            "relatedEntityId" to admission.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
                // Non-fatal reminder sync
            }
        }
    }

    /**
     * Sends an automatic once-per-year Happy Birthday notification to the student if today is their birthday.
     */
    suspend fun syncStudentBirthdayNotification(profile: UserProfile) {
        val uid = auth.currentUser?.uid ?: return
        if (profile.uid != uid) return
        if (!com.example.domain.BirthdayHelper.isBirthdayToday(profile.dateOfBirth)) return
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val docId = "bday_student_$year"
        try {
            val docRef = db.collection("users").document(uid).collection("notifications").document(docId)
            if (!docRef.get().await().exists()) {
                val firstName = profile.fullName.trim().substringBefore(" ").ifBlank { "Student" }
                docRef.set(
                    mapOf(
                        "title" to "Happy Birthday, $firstName!",
                        "message" to "Team StudySpace wishes you a wonderful birthday and great success in your exam preparation!",
                        "category" to "BIRTHDAY_WISH",
                        "read" to false,
                        "relatedEntityId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    /**
     * Creates deterministic Owner notifications for students celebrating their birthday today.
     */
    suspend fun syncOwnerStudentBirthdayNotifications(ownerId: String, admissions: List<Admission>) {
        if (ownerId.isBlank() || auth.currentUser?.uid != ownerId) return
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val notifCol = db.collection("users").document(ownerId).collection("notifications")
        admissions
            .filter { com.example.domain.BirthdayHelper.isBirthdayToday(it.studentDob) }
            .forEach { admission ->
                val docId = "bday_owner_${admission.id}_$year"
                try {
                    val docRef = notifCol.document(docId)
                    if (!docRef.get().await().exists()) {
                        docRef.set(
                            mapOf(
                                "title" to "Student Birthday Today!",
                                "message" to "Today is ${admission.studentName}'s birthday (${admission.libraryName}). Tap Home to send them a quick birthday wish!",
                                "category" to "BIRTHDAY_WISH",
                                "read" to false,
                                "relatedEntityId" to admission.id,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (_: Exception) {
                    // Non-fatal
                }
            }
    }

    fun observeAdminAlerts(): Flow<List<AdminAlert>> = flow {
        val uid = requireUserId()
        val path = "adminAlerts"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    val cutoffMs = System.currentTimeMillis() - NOTIFICATION_RETENTION_MS
                    snap.toObjects(AdminAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { alert ->
                            val createdMs = alert.createdAt?.toDate()?.time
                            createdMs == null || createdMs >= cutoffMs
                        }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    companion object {
        const val NOTIFICATION_RETENTION_MS = 15L * 86_400_000L
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    private data class Quad(val id: String, val title: String, val msg: String, val cat: String)
}

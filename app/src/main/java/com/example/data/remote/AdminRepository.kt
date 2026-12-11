package com.example.data.remote

import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankVerificationStatus
import com.example.data.model.CashbackStatus
import com.example.data.model.OwnerBankDetails
import com.example.data.model.OwnerMonthlyLedger
import com.example.data.model.OwnerPayout
import com.example.data.model.PaymentProviderType
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.SettlementStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.AccountingEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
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
import java.util.Date
import java.util.concurrent.TimeUnit

enum class AdminBroadcastAudience(val label: String) {
    ALL_USERS("All Users"),
    ALL_OWNERS("All Library Owners"),
    ALL_STUDENTS("All Students"),
    SPECIFIC_OWNER("Specific Library Owner")
}

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireAdminUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin must be signed in.")

    fun observeAllUsers(): Flow<List<UserProfile>> = observeCollection("users", UserProfile::class.java)
    fun observeAllBankDetails(): Flow<List<OwnerBankDetails>> = observeCollection("ownerBankDetails", OwnerBankDetails::class.java)
    fun observeAllAdmissions(): Flow<List<Admission>> = observeCollection("admissions", Admission::class.java)
    fun observeAllPayments(): Flow<List<PaymentRecord>> = observeCollection("payments", PaymentRecord::class.java)
    fun observeAllLedgers(): Flow<List<OwnerMonthlyLedger>> = observeCollection("ownerLedgers", OwnerMonthlyLedger::class.java)
    fun observeAllPayouts(): Flow<List<OwnerPayout>> = observeCollection("ownerPayouts", OwnerPayout::class.java)
    fun observeAllReferrals(): Flow<List<ReferralRecord>> = observeCollection("referrals", ReferralRecord::class.java)

    private fun <T : Any> observeCollection(path: String, clazz: Class<T>): Flow<List<T>> = flow {
        val uid = requireAdminUid()
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserAccountStatus(userId: String, status: AccountStatus): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireAdminUid()
            db.collection("users").document(userId).update(
                mapOf(
                    "accountStatus" to status.name,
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

    suspend fun approveLibraryAndOwner(libraryId: String, ownerId: String, libraryName: String): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireAdminUid()
            val batch = db.batch()
            batch.update(
                db.collection("libraries").document(libraryId),
                mapOf(
                    "approvalStatus" to ApprovalStatus.APPROVED.name,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val ownerDoc = db.collection("users").document(ownerId).get().await()
            if (ownerDoc.exists()) {
                batch.update(
                    db.collection("users").document(ownerId),
                    mapOf(
                        "accountStatus" to AccountStatus.ACTIVE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = db.collection("users").document(ownerId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to "Library Approved + 1 Month Free Trial!",
                        "message" to "Congratulations! \"$libraryName\" is now live with a 30-day Free Trial.",
                        "category" to "SYSTEM",
                        "read" to false,
                        "relatedEntityId" to libraryId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val subRef = db.collection("ownerSubscriptions").document(ownerId)
                if (!subRef.get().await().exists()) {
                    val now = Date()
                    val trialEnd = Date(now.time + TimeUnit.DAYS.toMillis(30L))
                    val ownerName = ownerDoc.getString("fullName") ?: "Library Owner"
                    batch.set(
                        subRef,
                        mapOf(
                            "ownerId" to ownerId,
                            "ownerName" to ownerName,
                            "libraryId" to libraryId,
                            "libraryName" to libraryName,
                            "planType" to "FREE_TRIAL",
                            "status" to "TRIAL_ACTIVE",
                            "trialStartDate" to Timestamp(now),
                            "trialEndDate" to Timestamp(trialEnd),
                            "lastPaymentId" to "",
                            "lastAmountPaid" to 0L,
                            "adminNote" to "1st Month Free Trial auto-activated on approval",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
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

    suspend fun updateLibraryStatus(
        libraryId: String,
        ownerId: String,
        approvalStatus: ApprovalStatus,
        active: Boolean,
        syncOwnerStatus: AccountStatus? = null
    ): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireAdminUid()
            val batch = db.batch()
            batch.update(
                db.collection("libraries").document(libraryId),
                mapOf(
                    "approvalStatus" to approvalStatus.name,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (syncOwnerStatus != null) {
                val ownerDoc = db.collection("users").document(ownerId).get().await()
                if (ownerDoc.exists()) {
                    batch.update(
                        db.collection("users").document(ownerId),
                        mapOf(
                            "accountStatus" to syncOwnerStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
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

    private suspend fun deleteRefsInChunks(refs: List<DocumentReference>) {
        if (refs.isEmpty()) return
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    suspend fun deleteLibrary(libraryId: String): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireAdminUid()
            val refs = mutableListOf<DocumentReference>()
            val plansSnap = db.collection("libraries").document(libraryId).collection("plans").get().await()
            plansSnap.documents.forEach { refs.add(it.reference) }
            val admsSnap = db.collection("admissions").whereEqualTo("libraryId", libraryId).get().await()
            admsSnap.documents.forEach { refs.add(it.reference) }
            refs.add(db.collection("libraries").document(libraryId))
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentCompletely(studentUid: String): Result<Unit> {
        val path = "users/$studentUid"
        return try {
            val adminUid = requireAdminUid()
            require(studentUid != adminUid) { "Admin account cannot be deleted." }
            val refs = mutableListOf<DocumentReference>()
            val userRef = db.collection("users").document(studentUid)
            userRef.collection("notifications").get().await().documents.forEach { refs.add(it.reference) }
            userRef.collection("studyGoals").get().await().documents.forEach { refs.add(it.reference) }
            db.collection("admissions").whereEqualTo("studentId", studentUid).get().await()
                .documents.forEach { refs.add(it.reference) }
            db.collection("payments").whereEqualTo("studentId", studentUid).get().await()
                .documents.forEach { refs.add(it.reference) }
            db.collection("referralCodes").whereEqualTo("ownerUserId", studentUid).get().await()
                .documents.forEach { refs.add(it.reference) }
            refs.add(userRef)
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnerBankDetails(ownerId: String): Result<Unit> {
        val path = "ownerBankDetails/$ownerId"
        return try {
            requireAdminUid()
            db.collection("ownerBankDetails").document(ownerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnerSubscription(ownerId: String): Result<Unit> {
        val path = "ownerSubscriptions/$ownerId"
        return try {
            requireAdminUid()
            val refs = mutableListOf<DocumentReference>()
            db.collection("subscriptionPayments").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { refs.add(it.reference) }
            refs.add(db.collection("ownerSubscriptions").document(ownerId))
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes ALL non-Admin users, libraries, plans, bank/UPI details, active subscriptions,
     * admissions, payments, ledgers, payouts, referrals, and alerts so the app starts completely fresh
     * with only the Admin account and Admin UPI settings preserved.
     */
    suspend fun freshResetAllNonAdminData(): Result<Int> {
        val path = "fresh_reset"
        return try {
            val adminUid = requireAdminUid()
            val refs = mutableListOf<DocumentReference>()

            // 1. Delete all non-Admin users and their subcollections
            val allUsers = db.collection("users").get().await()
            for (doc in allUsers.documents) {
                val role = doc.getString("role").orEmpty()
                if (doc.id == adminUid || role.equals(UserRole.ADMIN.name, ignoreCase = true)) {
                    continue
                }
                doc.reference.collection("notifications").get().await()
                    .documents.forEach { refs.add(it.reference) }
                doc.reference.collection("studyGoals").get().await()
                    .documents.forEach { refs.add(it.reference) }
                refs.add(doc.reference)
            }

            // 2. Delete all libraries and their plans subcollections
            val allLibraries = db.collection("libraries").get().await()
            for (libDoc in allLibraries.documents) {
                libDoc.reference.collection("plans").get().await()
                    .documents.forEach { refs.add(it.reference) }
                refs.add(libDoc.reference)
            }

            // 3. Delete all libraryChats and their messages subcollections
            val allChats = db.collection("libraryChats").get().await()
            for (chatDoc in allChats.documents) {
                chatDoc.reference.collection("messages").get().await()
                    .documents.forEach { refs.add(it.reference) }
                refs.add(chatDoc.reference)
            }

            // 4. Delete all remaining business collections
            val collectionsToClear = listOf(
                "ownerBankDetails",
                "ownerSubscriptions",
                "subscriptionPayments",
                "admissions",
                "payments",
                "ownerLedgers",
                "ownerPayouts",
                "referralCodes",
                "referrals",
                "adminAlerts"
            )
            for (col in collectionsToClear) {
                db.collection(col).get().await().documents.forEach { refs.add(it.reference) }
            }

            deleteRefsInChunks(refs)
            Result.success(refs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Admin manually creates a Library Profile and Owner Account (immediately Approved & Active).
     */
    suspend fun adminCreateLibraryAndOwner(
        ownerName: String,
        ownerMobile: String,
        ownerEmail: String,
        libraryName: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        completeAddress: String,
        description: String,
        openingTime: String,
        closingTime: String,
        totalSeats: Long,
        monthlyFee: Long,
        hourlyFee: Long,
        facilities: List<String>,
        coverPhotoBase64: String
    ): Result<Unit> {
        val path = "libraries"
        return try {
            requireAdminUid()
            val cleanOwner = com.example.domain.TextFormatHelper.toProperTitleCase(ownerName)
            val cleanMobile = ownerMobile.trim().filter { it.isDigit() }
            val cleanEmail = com.example.domain.TextFormatHelper.normalizeEmail(ownerEmail)
            val cleanLib = libraryName.trim().replace(Regex("\\s+"), " ")
            val cleanState = com.example.domain.TextFormatHelper.toProperTitleCase(state)
            val cleanDistrict = com.example.domain.TextFormatHelper.toProperTitleCase(district)
            val cleanCity = com.example.domain.TextFormatHelper.toProperTitleCase(city)
            val cleanAddress = com.example.domain.TextFormatHelper.toProperTitleCase(completeAddress)
            val cleanPin = pincode.trim().filter { it.isDigit() }

            require(cleanOwner.length in 2..100) { "Enter Owner Full Name." }
            require(cleanMobile.length in 10..15) { "Enter a valid 10-digit Mobile Number." }
            com.example.domain.TextFormatHelper.validateLibraryBrandName(cleanLib)?.let { err ->
                throw IllegalArgumentException(err)
            }
            require(cleanState.isNotBlank() && cleanDistrict.isNotBlank() && cleanCity.isNotBlank()) { "Enter State, District, and City." }
            require(cleanPin.length in 4..10) { "Enter valid Pincode." }
            require(cleanAddress.length in 4..300) { "Enter Complete Address." }

            val ownerRef = db.collection("users").document()
            val ownerUid = ownerRef.id
            val libRef = db.collection("libraries").document()
            val defaultPlanRef = libRef.collection("plans").document()

            val batch = db.batch()
            batch.set(
                ownerRef,
                mapOf(
                    "uid" to ownerUid,
                    "role" to UserRole.OWNER.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "fullName" to cleanOwner,
                    "mobileNumber" to cleanMobile,
                    "email" to cleanEmail,
                    "state" to cleanState,
                    "district" to cleanDistrict,
                    "city" to cleanCity,
                    "pincode" to cleanPin,
                    "referralCode" to "",
                    "usedReferralCode" to "",
                    "firstEligiblePaymentCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                libRef,
                mapOf(
                    "ownerId" to ownerUid,
                    "ownerName" to cleanOwner,
                    "libraryName" to cleanLib,
                    "description" to description.trim().take(1000),
                    "state" to cleanState,
                    "district" to cleanDistrict,
                    "city" to cleanCity,
                    "pincode" to cleanPin,
                    "completeAddress" to cleanAddress,
                    "contactNumber" to cleanMobile,
                    "openingTime" to openingTime.trim().ifBlank { "06:00 AM" },
                    "closingTime" to closingTime.trim().ifBlank { "11:00 PM" },
                    "totalSeats" to totalSeats.coerceIn(0L, 5000L),
                    "availableSeats" to totalSeats.coerceIn(0L, 5000L),
                    "facilities" to facilities.take(20),
                    "monthlyFee" to monthlyFee.coerceAtLeast(0L),
                    "hourlyFee" to hourlyFee.coerceAtLeast(0L),
                    "coverPhotoBase64" to coverPhotoBase64.take(245_000),
                    "galleryPhotosBase64" to emptyList<String>(),
                    "approvalStatus" to ApprovalStatus.APPROVED.name,
                    "active" to true,
                    "averageRating" to 0.0,
                    "reviewCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (monthlyFee >= 1L) {
                batch.set(
                    defaultPlanRef,
                    mapOf(
                        "libraryId" to libRef.id,
                        "ownerId" to ownerUid,
                        "planName" to "Full-Time Monthly",
                        "durationType" to "MONTHLY",
                        "durationDays" to 30L,
                        "originalPrice" to monthlyFee,
                        "discountAmount" to 0L,
                        "finalPrice" to monthlyFee,
                        "description" to "Full-time reserved study seat for 30 days.",
                        "available" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val now = Date()
            val trialEnd = Date(now.time + TimeUnit.DAYS.toMillis(30L))
            batch.set(
                db.collection("ownerSubscriptions").document(ownerUid),
                mapOf(
                    "ownerId" to ownerUid,
                    "ownerName" to cleanOwner,
                    "libraryId" to libRef.id,
                    "libraryName" to cleanLib,
                    "planType" to "FREE_TRIAL",
                    "status" to "TRIAL_ACTIVE",
                    "trialStartDate" to Timestamp(now),
                    "trialEndDate" to Timestamp(trialEnd),
                    "lastPaymentId" to "",
                    "lastAmountPaid" to 0L,
                    "adminNote" to "1st Month Free Trial",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyOwnerBankDetails(
        ownerId: String,
        status: BankVerificationStatus,
        adminNote: String
    ): Result<Unit> {
        val path = "ownerBankDetails/$ownerId"
        return try {
            requireAdminUid()
            val batch = db.batch()
            batch.update(
                db.collection("ownerBankDetails").document(ownerId),
                mapOf(
                    "verificationStatus" to status.name,
                    "adminNote" to adminNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(ownerId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Bank Account ${status.label}",
                    "message" to if (status == BankVerificationStatus.VERIFIED) {
                        "Your bank details have been verified by Admin for monthly payouts."
                    } else {
                        "Your bank details need attention: ${adminNote.ifBlank { "Please verify account & IFSC details." }}"
                    },
                    "category" to "SYSTEM",
                    "read" to false,
                    "relatedEntityId" to ownerId,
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
     * Atomic Admin Payment Approval:
     * - Prevents duplicate payment processing via deterministic payment doc ID (`admission.id`) + `paymentProcessed` flag.
     * - Activates Student Admission with Start, Expiry, and Next Fee Due Date.
     * - Generates immutable Payment Record with 10% (or configured %) Platform Commission & Owner Payable.
     * - Creates or updates the Owner's separate Monthly Financial Ledger (`ownerId_YYYY-MM`), carrying forward any unpaid balance from prior open months.
     * - Credits Referral Cashback record ONLY if referral is valid and not previously credited for this admission.
     * - Sends real-time in-app notifications to Student, Library Owner, and Referrer.
     */
    suspend fun approveAdmissionPayment(
        admission: Admission,
        config: PlatformConfig,
        adminNote: String
    ): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            val adminUid = requireAdminUid()
            if (admission.paymentProcessed || admission.parsedStatus == AdmissionStatus.ACTIVE) {
                return Result.failure(IllegalStateException("This payment has already been approved and processed."))
            }
            val existingPayment = db.collection("payments").document(admission.id).get().await()
            if (existingPayment.exists()) {
                return Result.failure(IllegalStateException("Duplicate payment approval blocked: payment record already exists."))
            }
            val cleanUtr = admission.utrNumber.trim()
            require(cleanUtr.length >= 4) { "Valid UTR number is required before approving payment." }

            val now = Date()
            val accountingMonth = AccountingEngine.currentAccountingMonth(now)
            val durationDays = admission.planDurationDays.coerceAtLeast(1L)
            val expiryDate = Date(now.time + TimeUnit.DAYS.toMillis(durationDays))

            val hasValidReferral = admission.referralCodeApplied.isNotBlank() &&
                admission.referrerUserId.isNotBlank() &&
                admission.referrerUserId != admission.studentId &&
                config.referralSystemEnabled
            val cashbackLiability = if (hasValidReferral) config.referralCashbackAmount else 0L

            val commission = AccountingEngine.calculateCommission(
                originalFee = admission.originalFee,
                planDiscount = admission.planDiscount,
                referralDiscount = admission.referralDiscount,
                commissionPercent = config.commissionPercent,
                referralCashbackLiability = cashbackLiability
            )

            val ledgerId = AccountingEngine.ledgerDocumentId(admission.ownerId, accountingMonth)
            val ledgerRef = db.collection("ownerLedgers").document(ledgerId)
            val existingLedgerSnap = ledgerRef.get().await()

            val studentDoc = db.collection("users").document(admission.studentId).get().await()
            val studentProfile = studentDoc.toObject(UserProfile::class.java)
            val ownerDoc = db.collection("users").document(admission.ownerId).get().await()
            val ownerName = ownerDoc.getString("fullName") ?: "Library Owner"

            val batch = db.batch()

            // 1. Activate Admission
            batch.update(
                db.collection("admissions").document(admission.id),
                mapOf(
                    "status" to AdmissionStatus.ACTIVE.name,
                    "paymentProcessed" to true,
                    "accountingMonth" to accountingMonth,
                    "startDate" to Timestamp(now),
                    "expiryDate" to Timestamp(expiryDate),
                    "nextFeeDueDate" to Timestamp(expiryDate),
                    "adminNote" to adminNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // 2. Create Immutable Payment Record (ID = admission.id blocks duplicate approval)
            batch.set(
                db.collection("payments").document(admission.id),
                mapOf(
                    "admissionId" to admission.id,
                    "studentId" to admission.studentId,
                    "studentName" to admission.studentName,
                    "libraryId" to admission.libraryId,
                    "libraryName" to admission.libraryName,
                    "ownerId" to admission.ownerId,
                    "planName" to admission.planName,
                    "grossFee" to commission.grossFee,
                    "studentDiscount" to commission.studentDiscount,
                    "actualCollected" to commission.actualCollected,
                    "commissionPercent" to commission.commissionPercent,
                    "platformCommission" to commission.platformCommission,
                    "ownerPayable" to commission.ownerPayable,
                    "referralCashbackLiability" to commission.referralCashbackLiability,
                    "utrNumber" to cleanUtr,
                    "paymentProvider" to PaymentProviderType.MANUAL_QR.name,
                    "accountingMonth" to accountingMonth,
                    "adminNote" to adminNote.trim().take(500),
                    "verifiedByAdminId" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // 3. Create or Update Separate Monthly Owner Financial Ledger
            if (existingLedgerSnap.exists()) {
                val cur = existingLedgerSnap.toObject(OwnerMonthlyLedger::class.java)!!
                val newAdmissions = cur.totalAdmissions + 1L
                val newGross = cur.grossFees + commission.grossFee
                val newDiscounts = cur.studentDiscounts + commission.studentDiscount
                val newCollected = cur.actualCollection + commission.actualCollected
                val newCommission = cur.platformCommission + commission.platformCommission
                val newNet = cur.netOwnerEarnings + commission.ownerPayable
                val newRemaining = (newNet + cur.carryForwardIn - cur.alreadyPaidAmount).coerceAtLeast(0L)
                val newStatus = when {
                    newRemaining == 0L -> SettlementStatus.PAID.name
                    cur.alreadyPaidAmount > 0L -> SettlementStatus.PARTIALLY_PAID.name
                    else -> SettlementStatus.OPEN.name
                }
                batch.update(
                    ledgerRef,
                    mapOf(
                        "totalAdmissions" to newAdmissions,
                        "grossFees" to newGross,
                        "studentDiscounts" to newDiscounts,
                        "actualCollection" to newCollected,
                        "platformCommission" to newCommission,
                        "netOwnerEarnings" to newNet,
                        "remainingPayout" to newRemaining,
                        "settlementStatus" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                // Check previous month unpaid balance for automatic carry-forward
                val priorLedgers = db.collection("ownerLedgers")
                    .whereEqualTo("ownerId", admission.ownerId)
                    .get().await()
                    .toObjects(OwnerMonthlyLedger::class.java)
                    .filter { it.accountingMonth < accountingMonth && it.remainingPayout > 0L }
                    .sortedByDescending { it.accountingMonth }
                val carryForward = priorLedgers.firstOrNull()?.remainingPayout ?: 0L
                val remaining = commission.ownerPayable + carryForward

                batch.set(
                    ledgerRef,
                    mapOf(
                        "ownerId" to admission.ownerId,
                        "ownerName" to ownerName,
                        "libraryId" to admission.libraryId,
                        "libraryName" to admission.libraryName,
                        "accountingMonth" to accountingMonth,
                        "totalAdmissions" to 1L,
                        "grossFees" to commission.grossFee,
                        "studentDiscounts" to commission.studentDiscount,
                        "actualCollection" to commission.actualCollected,
                        "platformCommission" to commission.platformCommission,
                        "netOwnerEarnings" to commission.ownerPayable,
                        "carryForwardIn" to carryForward,
                        "alreadyPaidAmount" to 0L,
                        "remainingPayout" to remaining,
                        "settlementStatus" to SettlementStatus.OPEN.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // 4. Mark student firstEligiblePaymentCompleted & credit referral cashback if eligible
            if (studentProfile != null) {
                val canCreditReferral = hasValidReferral &&
                    !studentProfile.firstEligiblePaymentCompleted &&
                    studentProfile.usedReferralCode.isBlank()

                batch.update(
                    db.collection("users").document(admission.studentId),
                    mapOf(
                        "firstEligiblePaymentCompleted" to true,
                        "usedReferralCode" to if (canCreditReferral) admission.referralCodeApplied else studentProfile.usedReferralCode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (canCreditReferral) {
                    val referrerDoc = db.collection("users").document(admission.referrerUserId).get().await()
                    val referrerName = referrerDoc.getString("fullName") ?: "Student"
                    batch.set(
                        db.collection("referrals").document(admission.id),
                        mapOf(
                            "admissionId" to admission.id,
                            "referralCode" to admission.referralCodeApplied,
                            "referrerUserId" to admission.referrerUserId,
                            "referrerName" to referrerName,
                            "referredUserId" to admission.studentId,
                            "referredUserName" to admission.studentName,
                            "studentDiscountAmount" to admission.referralDiscount,
                            "cashbackAmount" to cashbackLiability,
                            "cashbackStatus" to CashbackStatus.PENDING_APPROVAL.name,
                            "adminNote" to "Auto-generated on verified first payment",
                            "payoutTransactionId" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val refNotif = db.collection("users").document(admission.referrerUserId)
                        .collection("notifications").document()
                    batch.set(
                        refNotif,
                        mapOf(
                            "title" to "Referral Cashback Earned!",
                            "message" to "${admission.studentName}'s admission was verified! ${AccountingEngine.formatInr(cashbackLiability)} cashback is queued for Admin payout.",
                            "category" to "REFERRAL_CASHBACK",
                            "read" to false,
                            "relatedEntityId" to admission.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // 5. Notify Student
            val studentNotif = db.collection("users").document(admission.studentId)
                .collection("notifications").document()
            batch.set(
                studentNotif,
                mapOf(
                    "title" to "Admission Approved & Active!",
                    "message" to "Your payment for ${admission.libraryName} (${admission.planName}) is verified. Welcome to your study space!",
                    "category" to "ADMISSION_APPROVED",
                    "read" to false,
                    "relatedEntityId" to admission.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // 6. Notify Library Owner
            if (ownerDoc.exists()) {
                val ownerNotif = db.collection("users").document(admission.ownerId)
                    .collection("notifications").document()
                batch.set(
                    ownerNotif,
                    mapOf(
                        "title" to "New Verified Admission",
                        "message" to "${admission.studentName} joined ${admission.libraryName} (${admission.planName}). Net earning credited: ${AccountingEngine.formatInr(commission.ownerPayable)}.",
                        "category" to "NEW_ADMISSION",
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
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectAdmissionPayment(admission: Admission, adminNote: String): Result<Unit> {
        val path = "admissions/${admission.id}"
        return try {
            requireAdminUid()
            val reason = adminNote.trim().ifBlank { "Payment could not be verified. Please check UTR and screenshot." }
            val batch = db.batch()
            batch.update(
                db.collection("admissions").document(admission.id),
                mapOf(
                    "status" to AdmissionStatus.REJECTED.name,
                    "adminNote" to reason.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val studentNotif = db.collection("users").document(admission.studentId)
                .collection("notifications").document()
            batch.set(
                studentNotif,
                mapOf(
                    "title" to "Payment Verification Rejected",
                    "message" to "Your admission request for ${admission.libraryName} was rejected: $reason",
                    "category" to "ADMISSION_REJECTED",
                    "read" to false,
                    "relatedEntityId" to admission.id,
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
     * Records an Admin payout (full or partial) against a monthly Owner Ledger without deleting any historical data.
     */
    suspend fun recordOwnerPayout(
        ledger: OwnerMonthlyLedger,
        payoutAmount: Long,
        transactionId: String,
        internalNote: String
    ): Result<Unit> {
        val path = "ownerLedgers/${ledger.id}"
        return try {
            val adminUid = requireAdminUid()
            val cleanTxn = transactionId.trim()
            require(payoutAmount >= 1L) { "Payout amount must be at least ₹1." }
            require(payoutAmount <= ledger.remainingPayout) {
                "Payout cannot exceed remaining balance (${AccountingEngine.formatInr(ledger.remainingPayout)})."
            }
            require(cleanTxn.length in 3..80) { "Enter a valid bank/UPI Transaction ID." }

            val settlement = AccountingEngine.applyOwnerPayout(
                netOwnerEarnings = ledger.netOwnerEarnings,
                carryForwardIn = ledger.carryForwardIn,
                currentAlreadyPaid = ledger.alreadyPaidAmount,
                payoutAmount = payoutAmount
            )

            val payoutRef = db.collection("ownerPayouts").document()
            val batch = db.batch()
            batch.set(
                payoutRef,
                mapOf(
                    "ownerId" to ledger.ownerId,
                    "ownerName" to ledger.ownerName,
                    "libraryName" to ledger.libraryName,
                    "ledgerId" to ledger.id,
                    "accountingMonth" to ledger.accountingMonth,
                    "payoutAmount" to payoutAmount,
                    "transactionId" to cleanTxn,
                    "payoutDate" to FieldValue.serverTimestamp(),
                    "internalNote" to internalNote.trim().take(500),
                    "partialPayout" to settlement.isPartial,
                    "paidByAdminId" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("ownerLedgers").document(ledger.id),
                mapOf(
                    "alreadyPaidAmount" to settlement.newAlreadyPaid,
                    "remainingPayout" to settlement.newRemainingPayout,
                    "settlementStatus" to settlement.settlementStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val ownerDoc = db.collection("users").document(ledger.ownerId).get().await()
            if (ownerDoc.exists()) {
                val notifRef = db.collection("users").document(ledger.ownerId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to "Monthly Payout Sent!",
                        "message" to "StudySpace transferred ${AccountingEngine.formatInr(payoutAmount)} for ${ledger.accountingMonth} (Txn: $cleanTxn). Remaining balance: ${AccountingEngine.formatInr(settlement.newRemainingPayout)}.",
                        "category" to "PAYOUT_RECEIVED",
                        "read" to false,
                        "relatedEntityId" to payoutRef.id,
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

    suspend fun updateReferralCashbackStatus(
        referral: ReferralRecord,
        newStatus: CashbackStatus,
        payoutTxnId: String,
        adminNote: String
    ): Result<Unit> {
        val path = "referrals/${referral.id}"
        return try {
            requireAdminUid()
            val batch = db.batch()
            batch.update(
                db.collection("referrals").document(referral.id),
                mapOf(
                    "cashbackStatus" to newStatus.name,
                    "payoutTransactionId" to payoutTxnId.trim().take(80),
                    "adminNote" to adminNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(referral.referrerUserId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Referral Cashback ${newStatus.label}",
                    "message" to when (newStatus) {
                        CashbackStatus.PAID ->
                            "Your ${AccountingEngine.formatInr(referral.cashbackAmount)} referral cashback for ${referral.referredUserName} has been paid (Ref: ${payoutTxnId.ifBlank { "Settled" }})."
                        CashbackStatus.APPROVED ->
                            "Your ${AccountingEngine.formatInr(referral.cashbackAmount)} referral cashback for ${referral.referredUserName} is approved for payout."
                        CashbackStatus.REJECTED ->
                            "Referral cashback for ${referral.referredUserName} was rejected: ${adminNote.ifBlank { "Did not meet eligibility." }}"
                        else -> "Referral status updated."
                    },
                    "category" to "REFERRAL_CASHBACK",
                    "read" to false,
                    "relatedEntityId" to referral.id,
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

    suspend fun savePlatformConfig(config: PlatformConfig): Result<Unit> {
        val path = "platformConfig/settings"
        return try {
            requireAdminUid()
            db.collection("platformConfig").document("settings").set(
                mapOf(
                    "manualPaymentsEnabled" to config.manualPaymentsEnabled,
                    "upiId" to config.upiId.trim().take(100),
                    "payeeName" to config.payeeName.trim().ifBlank { "StudySpace" }.take(100),
                    "paymentInstructions" to config.paymentInstructions.trim().take(1000),
                    "qrCodeBase64" to config.qrCodeBase64.take(340_000),
                    "commissionPercent" to config.commissionPercent.coerceIn(0L, 50L),
                    "referralSystemEnabled" to config.referralSystemEnabled,
                    "referralDiscountAmount" to config.referralDiscountAmount.coerceIn(0L, 50_000L),
                    "referralCashbackAmount" to config.referralCashbackAmount.coerceIn(0L, 50_000L),
                    "festivalOfferEnabled" to config.festivalOfferEnabled,
                    "festivalOfferTitle" to config.festivalOfferTitle.trim().take(100),
                    "festivalOfferDescription" to config.festivalOfferDescription.trim().take(300),
                    "festivalDiscountPercent" to config.festivalDiscountPercent.coerceIn(0L, 90L),
                    "festivalFlatDiscountInr" to config.festivalFlatDiscountInr.coerceIn(0L, 50_000L),
                    "festivalValidUntilLabel" to config.festivalValidUntilLabel.trim().take(80),
                    "supportWhatsAppNumber" to config.supportWhatsAppNumber.trim().filter { it.isDigit() || it == '+' }.take(20),
                    "supportEmail" to config.supportEmail.trim().ifBlank { "nitinfarkya0248@gmail.com" }.take(120),
                    "privacyPolicyText" to config.privacyPolicyText.trim().take(15_000),
                    "termsText" to config.termsText.trim().take(15_000),
                    "privacyPolicyUrl" to config.privacyPolicyUrl.trim().take(300),
                    "termsUrl" to config.termsUrl.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markAdminAlertRead(alertId: String): Result<Unit> {
        val path = "adminAlerts/$alertId"
        return try {
            requireAdminUid()
            db.collection("adminAlerts").document(alertId).update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Allows Admin to send a custom Title-Case notification to All Users, All Library Owners,
     * All Students, or a Specific Library Owner. Delivered with the app's smooth notification tone.
     */
    suspend fun sendAdminCustomNotification(
        audience: AdminBroadcastAudience,
        specificOwnerId: String?,
        allUsers: List<UserProfile>,
        title: String,
        message: String
    ): Result<Int> {
        val path = "users/notifications"
        return try {
            val adminUid = requireAdminUid()
            val cleanTitle = com.example.domain.TextFormatHelper.toProperTitleCase(title).take(120)
            val cleanMessage = com.example.domain.TextFormatHelper.toProperTitleCase(message).take(500)
            require(cleanTitle.length >= 2) { "Please enter a notification title." }
            require(cleanMessage.length >= 2) { "Please enter a notification message." }

            val nonAdminUsers = allUsers.filter { user ->
                user.uid.isNotBlank() &&
                    user.uid != adminUid &&
                    user.parsedRole != UserRole.ADMIN &&
                    user.parsedStatus != AccountStatus.REMOVED
            }

            val recipientUids: List<String> = when (audience) {
                AdminBroadcastAudience.ALL_USERS -> nonAdminUsers.map { it.uid }
                AdminBroadcastAudience.ALL_OWNERS -> nonAdminUsers
                    .filter { it.parsedRole == UserRole.OWNER }
                    .map { it.uid }
                AdminBroadcastAudience.ALL_STUDENTS -> nonAdminUsers
                    .filter { it.parsedRole == UserRole.STUDENT }
                    .map { it.uid }
                AdminBroadcastAudience.SPECIFIC_OWNER -> {
                    val target = specificOwnerId?.trim().orEmpty()
                    require(target.isNotBlank()) { "Please select a Library Owner." }
                    listOf(target)
                }
            }.distinct()

            if (recipientUids.isEmpty()) {
                return Result.failure(IllegalStateException("No matching recipients found for ${audience.label}."))
            }

            recipientUids.chunked(300).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { uid ->
                    val notifRef = db.collection("users")
                        .document(uid)
                        .collection("notifications")
                        .document()
                    batch.set(
                        notifRef,
                        mapOf(
                            "title" to cleanTitle,
                            "message" to cleanMessage,
                            "category" to "ADMIN_BROADCAST",
                            "read" to false,
                            "relatedEntityId" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(recipientUids.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

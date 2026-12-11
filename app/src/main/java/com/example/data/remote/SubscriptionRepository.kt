package com.example.data.remote

import com.example.data.model.OwnerSubscription
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.SubscriptionStatus
import com.example.domain.AccountingEngine
import com.example.domain.ResolvedOwnerPlan
import com.example.domain.SoftwarePlanPricingEngine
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
import java.util.Date
import java.util.concurrent.TimeUnit

class SubscriptionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in first.")

    fun observeOwnerSubscription(ownerId: String): Flow<OwnerSubscription?> = flow {
        if (ownerId.isBlank()) {
            emit(null); return@flow
        }
        val path = "ownerSubscriptions/$ownerId"
        emitAll(
            db.collection("ownerSubscriptions").document(ownerId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OwnerSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logAndRethrow(error, OperationType.GET, path, ownerId) }
        )
    }

    fun observeOwnerSubscriptionPayments(ownerId: String): Flow<List<SubscriptionPayment>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList()); return@flow
        }
        val path = "subscriptionPayments"
        emitAll(
            db.collection(path).whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeAllOwnerSubscriptions(): Flow<List<OwnerSubscription>> = flow {
        val uid = requireUid()
        val path = "ownerSubscriptions"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OwnerSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllSubscriptionPayments(): Flow<List<SubscriptionPayment>> = flow {
        val uid = requireUid()
        val path = "subscriptionPayments"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeSoftwarePlans(): Flow<List<SoftwarePlan>> = flow {
        val uid = requireUid()
        val path = "softwarePlans"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SoftwarePlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<SoftwarePlan> { it.sortOrder }.thenBy { it.priceInr })
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    /**
     * Admin creates or updates a dynamic Library Software Subscription Plan.
     * If the remote catalog is still empty on first edit, seeds the other default plan too so nothing disappears.
     */
    suspend fun saveSoftwarePlan(
        plan: SoftwarePlan,
        existingRemotePlans: List<SoftwarePlan>
    ): Result<Unit> {
        val path = "softwarePlans"
        return try {
            requireUid()
            val cleanName = plan.planName.trim().take(80)
            require(cleanName.length >= 2) { "Enter a valid plan name." }
            require(plan.durationDays in 1L..3660L) { "Duration must be between 1 and 3660 days." }
            require(plan.priceInr in 1L..100_000L) { "Price must be between ₹1 and ₹1,00,000." }

            val batch = db.batch()
            if (existingRemotePlans.isEmpty()) {
                // Seed defaults that are not the one being edited so catalog stays complete
                SoftwarePlanPricingEngine.defaultCatalogPlans().forEach { def ->
                    if (def.id != plan.id) {
                        batch.set(
                            db.collection(path).document(def.id),
                            mapOf(
                                "planName" to def.planName,
                                "durationDays" to def.durationDays,
                                "priceInr" to def.priceInr,
                                "badge" to def.badge,
                                "description" to def.description,
                                "active" to def.active,
                                "sortOrder" to def.sortOrder,
                                "legacyPlanType" to def.legacyPlanType,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            val docRef = if (plan.id.isBlank()) {
                db.collection(path).document()
            } else {
                db.collection(path).document(plan.id)
            }
            val data = mutableMapOf<String, Any>(
                "planName" to cleanName,
                "durationDays" to plan.durationDays,
                "priceInr" to plan.priceInr,
                "badge" to plan.badge.trim().take(60),
                "description" to plan.description.trim().take(300),
                "active" to plan.active,
                "sortOrder" to plan.sortOrder.coerceIn(0L, 1000L),
                "legacyPlanType" to plan.legacyPlanType.ifBlank { SubscriptionPlanType.CUSTOM.name }.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (plan.createdAt != null) {
                data["createdAt"] = plan.createdAt
            } else {
                data["createdAt"] = FieldValue.serverTimestamp()
            }
            batch.set(docRef, data)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSoftwarePlan(planId: String, existingRemotePlans: List<SoftwarePlan>): Result<Unit> {
        val path = "softwarePlans/$planId"
        return try {
            requireUid()
            if (existingRemotePlans.isEmpty()) {
                // Seed remaining defaults except deleted one
                val batch = db.batch()
                SoftwarePlanPricingEngine.defaultCatalogPlans()
                    .filter { it.id != planId }
                    .forEach { def ->
                        batch.set(
                            db.collection("softwarePlans").document(def.id),
                            mapOf(
                                "planName" to def.planName,
                                "durationDays" to def.durationDays,
                                "priceInr" to def.priceInr,
                                "badge" to def.badge,
                                "description" to def.description,
                                "active" to def.active,
                                "sortOrder" to def.sortOrder,
                                "legacyPlanType" to def.legacyPlanType,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                batch.commit().await()
            } else {
                db.collection("softwarePlans").document(planId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Automatically provisions the 1st-Month Free Trial (30 days) for an approved Library Owner
     * if they do not have a subscription document yet.
     */
    suspend fun ensureFreeTrialInitialized(
        ownerId: String,
        ownerName: String,
        libraryId: String,
        libraryName: String
    ): Result<Unit> {
        val path = "ownerSubscriptions/$ownerId"
        return try {
            requireUid()
            val ref = db.collection("ownerSubscriptions").document(ownerId)
            val existing = ref.get().await()
            if (existing.exists()) return Result.success(Unit)

            val now = Date()
            val trialEnd = Date(now.time + TimeUnit.DAYS.toMillis(30L))
            ref.set(
                mapOf(
                    "ownerId" to ownerId,
                    "ownerName" to ownerName.trim().ifBlank { "Library Owner" }.take(100),
                    "libraryId" to libraryId,
                    "libraryName" to libraryName.trim().take(120),
                    "planType" to SubscriptionPlanType.FREE_TRIAL.name,
                    "status" to SubscriptionStatus.TRIAL_ACTIVE.name,
                    "trialStartDate" to Timestamp(now),
                    "trialEndDate" to Timestamp(trialEnd),
                    "lastPaymentId" to "",
                    "lastAmountPaid" to 0L,
                    "adminNote" to "",
                    "preferredPlanType" to SubscriptionPlanType.YEARLY_299.name,
                    "autoRenewReminderEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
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
     * Library Owner submits Online UPI payment for a resolved plan (dynamic Admin catalog,
     * Festival Offer discounted price, or Owner's own grandfathered loyalty plan).
     * Never self-activates — Admin must verify and approve.
     */
    suspend fun submitOwnerSubscriptionPayment(
        ownerId: String,
        ownerName: String,
        libraryId: String,
        libraryName: String,
        resolvedPlan: ResolvedOwnerPlan,
        utrNumber: String,
        screenshotBase64: String = ""
    ): Result<String> {
        val path = "subscriptionPayments"
        return try {
            val uid = requireUid()
            require(resolvedPlan.finalPriceInr in 1L..100_000L) { "Invalid plan price." }
            require(resolvedPlan.durationDays in 1L..3660L) { "Invalid plan duration." }
            val cleanUtr = utrNumber.trim()
            require(cleanUtr.length in 4..64) { "Enter a valid UPI Transaction ID / UTR (min 4 characters)." }

            val paymentRef = db.collection("subscriptionPayments").document()
            val subRef = db.collection("ownerSubscriptions").document(ownerId)
            val alertRef = db.collection("adminAlerts").document()
            val subSnap = subRef.get().await()

            val safePlanType = resolvedPlan.legacyPlanType.let {
                if (it == SubscriptionPlanType.FREE_TRIAL) SubscriptionPlanType.CUSTOM else it
            }

            val batch = db.batch()
            batch.set(
                paymentRef,
                mapOf(
                    "ownerId" to ownerId,
                    "ownerName" to ownerName.trim().ifBlank { "Library Owner" }.take(100),
                    "libraryId" to libraryId,
                    "libraryName" to libraryName.trim().take(120),
                    "planType" to safePlanType.name,
                    "planId" to resolvedPlan.id.take(128),
                    "planName" to resolvedPlan.planName.trim().take(80),
                    "amount" to resolvedPlan.finalPriceInr,
                    "originalAmount" to resolvedPlan.basePriceInr,
                    "festivalOfferTitle" to resolvedPlan.festivalOfferTitle.trim().take(100),
                    "durationDays" to resolvedPlan.durationDays,
                    "utrNumber" to cleanUtr,
                    "paymentScreenshotBase64" to screenshotBase64.take(340_000),
                    "status" to SubscriptionPaymentStatus.PENDING_VERIFICATION.name,
                    "adminNote" to "",
                    "verifiedByAdminId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (subSnap.exists()) {
                batch.update(
                    subRef,
                    mapOf(
                        "status" to SubscriptionStatus.PENDING_APPROVAL.name,
                        "lastPaymentId" to paymentRef.id,
                        "preferredPlanType" to safePlanType.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val isRenewal = subSnap.exists()
            val alertTitle = if (isRenewal) {
                "Library Plan Renewal • ${libraryName.ifBlank { ownerName }}"
            } else {
                "New Library Plan Purchase • ${libraryName.ifBlank { ownerName }}"
            }
            val offerTag = if (resolvedPlan.festivalOfferTitle.isNotBlank()) " [${resolvedPlan.festivalOfferTitle}]" else ""
            batch.set(
                alertRef,
                mapOf(
                    "senderUserId" to uid,
                    "title" to alertTitle.take(120),
                    "message" to "$ownerName (${libraryName.ifBlank { "Library" }}) ${if (isRenewal) "renewed" else "purchased"} ${resolvedPlan.planName} (${AccountingEngine.formatInr(resolvedPlan.finalPriceInr)})$offerTag • UTR: $cleanUtr",
                    "category" to "SUBSCRIPTION_PAYMENT",
                    "relatedEntityId" to paymentRef.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(paymentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitOwnerSubscriptionPayment(
        ownerId: String,
        ownerName: String,
        libraryId: String,
        libraryName: String,
        planType: SubscriptionPlanType,
        utrNumber: String,
        screenshotBase64: String = ""
    ): Result<String> {
        val fallbackResolved = ResolvedOwnerPlan(
            id = if (planType == SubscriptionPlanType.YEARLY_299) SoftwarePlanPricingEngine.DEFAULT_YEARLY_ID else SoftwarePlanPricingEngine.DEFAULT_MONTHLY_ID,
            planName = planType.label,
            durationDays = planType.durationDays,
            basePriceInr = planType.priceInr,
            finalPriceInr = planType.priceInr,
            discountSavedInr = 0L,
            badge = planType.badge,
            description = "",
            legacyPlanType = planType
        )
        return submitOwnerSubscriptionPayment(
            ownerId = ownerId,
            ownerName = ownerName,
            libraryId = libraryId,
            libraryName = libraryName,
            resolvedPlan = fallbackResolved,
            utrNumber = utrNumber,
            screenshotBase64 = screenshotBase64
        )
    }

    suspend fun updateAutoRenewPreferences(
        ownerId: String,
        preferredPlanType: SubscriptionPlanType,
        enabled: Boolean
    ): Result<Unit> {
        val path = "ownerSubscriptions/$ownerId"
        return try {
            requireUid()
            val safePlan = if (preferredPlanType == SubscriptionPlanType.MONTHLY_499) {
                SubscriptionPlanType.MONTHLY_499.name
            } else {
                SubscriptionPlanType.YEARLY_299.name
            }
            db.collection("ownerSubscriptions").document(ownerId).update(
                mapOf(
                    "preferredPlanType" to safePlan,
                    "autoRenewReminderEnabled" to enabled,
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

    /**
     * Generates deterministic plan expiry reminders for the Library Owner at 7 days, 3 days, 1 day, and Expired.
     */
    suspend fun syncOwnerSubscriptionReminders(ownerId: String, subscription: OwnerSubscription?) {
        if (ownerId.isBlank() || auth.currentUser?.uid != ownerId || subscription == null) return
        val endMs = subscription.activeUntilMillis()
        if (endMs <= 0L) return
        val nowMs = System.currentTimeMillis()
        val daysLeft = subscription.daysRemaining(nowMs)
        val planLabel = subscription.parsedPlanType.label
        val endDayBucket = endMs / 86_400_000L

        val (docId, title, message) = when {
            endMs <= nowMs -> Triple(
                "owner_plan_exp_$endDayBucket",
                "Library Plan Expired — Renew Now",
                "Your $planLabel has ended. Pay ₹499/mo or ₹299/mo (Yearly) via UPI App to bring your panel live instantly."
            )
            daysLeft <= 1L -> Triple(
                "owner_plan_1d_$endDayBucket",
                "Plan Expires Tomorrow!",
                "Your $planLabel ends in 1 day. Tap My Plan to pay directly via UPI App and keep your student roster active."
            )
            daysLeft <= 3L -> Triple(
                "owner_plan_3d_$endDayBucket",
                "Plan Expiring in $daysLeft Days",
                "Your $planLabel expires in $daysLeft days. Renew early via UPI App — remaining days will be added automatically."
            )
            daysLeft <= 7L -> Triple(
                "owner_plan_7d_$endDayBucket",
                "Plan Renewal Reminder ($daysLeft Days Left)",
                "Your $planLabel has $daysLeft days left. Switch to Yearly ₹299/mo to save ₹2,400/year."
            )
            else -> return
        }

        try {
            val docRef = db.collection("users").document(ownerId).collection("notifications").document(docId)
            if (!docRef.get().await().exists()) {
                docRef.set(
                    mapOf(
                        "title" to title,
                        "message" to message,
                        "category" to "PLAN_EXPIRY",
                        "read" to false,
                        "relatedEntityId" to ownerId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    /**
     * Admin approves a Library Owner's UPI subscription payment -> immediately unlocks Owner Panel
     * for 30 days (Monthly ₹499) or 365 days (Yearly ₹3,588).
     */
    suspend fun approveSubscriptionPayment(
        payment: SubscriptionPayment,
        adminNote: String
    ): Result<Unit> {
        val path = "subscriptionPayments/${payment.id}"
        return try {
            val adminUid = requireUid()
            val now = Date()
            val subRef = db.collection("ownerSubscriptions").document(payment.ownerId)
            val existingSubSnap = subRef.get().await()
            val existingSub = if (existingSubSnap.exists()) {
                existingSubSnap.toObject(OwnerSubscription::class.java)
            } else null

            // Extend from current active end date if renewing early, otherwise from now
            val baseStartMs = maxOf(now.time, existingSub?.activeUntilMillis() ?: 0L)
            val newEnd = Date(baseStartMs + TimeUnit.DAYS.toMillis(payment.durationDays.coerceAtLeast(1L)))
            val cleanNote = adminNote.trim().ifBlank { "UPI payment verified & plan activated." }.take(500)

            val displayPlanName = payment.displayPlanName().take(80)
            val resolvedPlanId = payment.planId.ifBlank { payment.planType }.take(128)
            val durationDays = payment.durationDays.coerceAtLeast(1L)
            // Lock the plan's base price permanently for this subscriber so future Admin price increases don't affect them
            val lockBasePrice = payment.originalAmount.takeIf { it > 0L } ?: payment.amount
            val finalLockedPlanId = if (existingSub?.hasGrandfatheredPriceLock() == true &&
                existingSub.lockedPlanId == resolvedPlanId &&
                existingSub.lockedPriceInr <= lockBasePrice
            ) existingSub.lockedPlanId else resolvedPlanId
            val finalLockedPlanName = if (existingSub?.hasGrandfatheredPriceLock() == true &&
                existingSub.lockedPlanId == resolvedPlanId &&
                existingSub.lockedPriceInr <= lockBasePrice
            ) existingSub.lockedPlanName else displayPlanName
            val finalLockedPrice = if (existingSub?.hasGrandfatheredPriceLock() == true &&
                existingSub.lockedPlanId == resolvedPlanId &&
                existingSub.lockedPriceInr <= lockBasePrice
            ) existingSub.lockedPriceInr else lockBasePrice
            val finalLockedDuration = if (existingSub?.hasGrandfatheredPriceLock() == true &&
                existingSub.lockedPlanId == resolvedPlanId &&
                existingSub.lockedPriceInr <= lockBasePrice
            ) existingSub.lockedDurationDays else durationDays

            val batch = db.batch()
            batch.update(
                db.collection("subscriptionPayments").document(payment.id),
                mapOf(
                    "status" to SubscriptionPaymentStatus.APPROVED.name,
                    "verifiedByAdminId" to adminUid,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val subPayload = mapOf(
                "ownerName" to payment.ownerName,
                "libraryId" to payment.libraryId,
                "libraryName" to payment.libraryName,
                "planType" to payment.planType,
                "activePlanId" to resolvedPlanId,
                "activePlanName" to displayPlanName,
                "activeDurationDays" to durationDays,
                "lockedPlanId" to finalLockedPlanId,
                "lockedPlanName" to finalLockedPlanName,
                "lockedPriceInr" to finalLockedPrice,
                "lockedDurationDays" to finalLockedDuration,
                "status" to SubscriptionStatus.ACTIVE.name,
                "subscriptionStartDate" to Timestamp(now),
                "subscriptionEndDate" to Timestamp(newEnd),
                "lastPaymentId" to payment.id,
                "lastAmountPaid" to payment.amount,
                "adminNote" to cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSubSnap.exists()) {
                batch.update(subRef, subPayload)
            } else {
                batch.set(
                    subRef,
                    subPayload + mapOf(
                        "ownerId" to payment.ownerId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Notify Owner
            val notifRef = db.collection("users").document(payment.ownerId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Subscription Activated!",
                    "message" to "Your $displayPlanName (${AccountingEngine.formatInr(payment.amount)}) is approved. Your Library Panel is live & your plan price is locked!",
                    "category" to "SYSTEM",
                    "read" to false,
                    "relatedEntityId" to payment.id,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectSubscriptionPayment(
        payment: SubscriptionPayment,
        adminNote: String
    ): Result<Unit> {
        val path = "subscriptionPayments/${payment.id}"
        return try {
            val adminUid = requireUid()
            val reason = adminNote.trim().ifBlank { "UPI UTR could not be verified. Please re-check your Transaction ID." }.take(500)
            val subRef = db.collection("ownerSubscriptions").document(payment.ownerId)
            val subSnap = subRef.get().await()

            val batch = db.batch()
            batch.update(
                db.collection("subscriptionPayments").document(payment.id),
                mapOf(
                    "status" to SubscriptionPaymentStatus.REJECTED.name,
                    "verifiedByAdminId" to adminUid,
                    "adminNote" to reason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (subSnap.exists()) {
                val existingSub = subSnap.toObject(OwnerSubscription::class.java)
                val stillActive = (existingSub?.activeUntilMillis() ?: 0L) > System.currentTimeMillis()
                val nextStatus = if (stillActive) {
                    if (existingSub?.parsedPlanType == SubscriptionPlanType.FREE_TRIAL) {
                        SubscriptionStatus.TRIAL_ACTIVE.name
                    } else {
                        SubscriptionStatus.ACTIVE.name
                    }
                } else {
                    SubscriptionStatus.REJECTED.name
                }
                batch.update(
                    subRef,
                    mapOf(
                        "status" to nextStatus,
                        "adminNote" to reason,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val notifRef = db.collection("users").document(payment.ownerId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Subscription Payment Rejected",
                    "message" to "Your subscription payment was rejected: $reason",
                    "category" to "SYSTEM",
                    "read" to false,
                    "relatedEntityId" to payment.id,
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

    suspend fun adminActivateOwnerPlanManually(
        ownerId: String,
        ownerName: String,
        libraryId: String,
        libraryName: String,
        planType: SubscriptionPlanType,
        note: String,
        customPlan: SoftwarePlan? = null
    ): Result<Unit> {
        val path = "ownerSubscriptions/$ownerId"
        return try {
            requireUid()
            val now = Date()
            val durationDays = customPlan?.durationDays?.coerceAtLeast(1L) ?: planType.durationDays
            val priceInr = customPlan?.priceInr?.coerceAtLeast(0L) ?: planType.priceInr
            val planName = customPlan?.planName?.trim()?.ifBlank { planType.label } ?: planType.label
            val planId = customPlan?.id?.ifBlank { planType.name } ?: planType.name
            val resolvedType = if (customPlan != null) {
                SubscriptionPlanType.fromRaw(customPlan.legacyPlanType).let {
                    if (it == SubscriptionPlanType.FREE_TRIAL) SubscriptionPlanType.CUSTOM else it
                }
            } else planType

            val end = Date(now.time + TimeUnit.DAYS.toMillis(durationDays))
            val subRef = db.collection("ownerSubscriptions").document(ownerId)
            val snap = subRef.get().await()
            val status = if (resolvedType == SubscriptionPlanType.FREE_TRIAL) {
                SubscriptionStatus.TRIAL_ACTIVE.name
            } else {
                SubscriptionStatus.ACTIVE.name
            }
            val map = mutableMapOf<String, Any>(
                "ownerId" to ownerId,
                "ownerName" to ownerName.trim().ifBlank { "Library Owner" }.take(100),
                "libraryId" to libraryId,
                "libraryName" to libraryName.trim().take(120),
                "planType" to resolvedType.name,
                "activePlanId" to planId.take(128),
                "activePlanName" to planName.take(80),
                "activeDurationDays" to durationDays,
                "status" to status,
                "lastPaymentId" to "admin_manual",
                "lastAmountPaid" to priceInr,
                "adminNote" to note.trim().ifBlank { "Activated by Admin" }.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resolvedType == SubscriptionPlanType.FREE_TRIAL) {
                map["trialStartDate"] = Timestamp(now)
                map["trialEndDate"] = Timestamp(end)
            } else {
                map["subscriptionStartDate"] = Timestamp(now)
                map["subscriptionEndDate"] = Timestamp(end)
                if (priceInr > 0L) {
                    map["lockedPlanId"] = planId.take(128)
                    map["lockedPlanName"] = planName.take(80)
                    map["lockedPriceInr"] = priceInr
                    map["lockedDurationDays"] = durationDays
                }
            }
            if (snap.exists()) {
                subRef.update(map).await()
            } else {
                map["createdAt"] = FieldValue.serverTimestamp()
                subRef.set(map).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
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
}

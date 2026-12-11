package com.example.data.remote

import com.example.data.model.ApprovalStatus
import com.example.data.model.BankVerificationStatus
import com.example.data.model.Library
import com.example.data.model.LibraryPlan
import com.example.data.model.LibraryReview
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.OwnerBankDetails
import com.example.domain.AccountingEngine
import com.example.domain.TextFormatHelper
import com.google.firebase.Firebase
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

class LibraryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Please sign in with Google first.")

    /**
     * Student Discovery query: strictly matches firestore.rules allow list predicate
     * (approvalStatus == APPROVED && active == true).
     */
    fun observeApprovedLibraries(): Flow<List<Library>> = flow {
        val uid = requireUserId()
        val path = "libraries"
        emitAll(
            db.collection(path)
                .whereEqualTo("approvalStatus", ApprovalStatus.APPROVED.name)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Library::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeOwnerLibraries(ownerId: String): Flow<List<Library>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "libraries"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Library::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    fun observeAllLibrariesForAdmin(): Flow<List<Library>> = flow {
        val uid = requireUserId()
        val path = "libraries"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Library::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAvailablePlans(libraryId: String): Flow<List<LibraryPlan>> = flow {
        if (libraryId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        val path = "libraries/$libraryId/plans"
        emitAll(
            db.collection("libraries").document(libraryId).collection("plans")
                .whereEqualTo("available", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.finalPrice }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeOwnerPlans(libraryId: String, ownerId: String): Flow<List<LibraryPlan>> = flow {
        if (libraryId.isBlank() || ownerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "libraries/$libraryId/plans"
        emitAll(
            db.collection("libraries").document(libraryId).collection("plans")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.durationDays }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, ownerId) }
        )
    }

    suspend fun updateLibraryProfile(
        libraryId: String,
        libraryName: String,
        description: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        completeAddress: String,
        contactNumber: String,
        openingTime: String,
        closingTime: String,
        totalSeats: Long,
        availableSeats: Long,
        facilities: List<String>,
        monthlyFee: Long,
        hourlyFee: Long,
        coverPhotoBase64: String,
        galleryPhotosBase64: List<String>,
        active: Boolean
    ): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireUserId()
            require(libraryId.isNotBlank()) { "Library ID missing." }
            val cleanName = libraryName.trim().replace(Regex("\\s+"), " ")
            val cleanState = TextFormatHelper.toProperTitleCase(state)
            val cleanDistrict = TextFormatHelper.toProperTitleCase(district)
            val cleanCity = TextFormatHelper.toProperTitleCase(city)
            val cleanAddress = TextFormatHelper.toProperTitleCase(completeAddress)
            val cleanContact = contactNumber.trim().filter { it.isDigit() }
            val cleanPin = pincode.trim().filter { it.isDigit() }
            val safeTotal = totalSeats.coerceIn(0L, 5000L)
            val safeAvailable = availableSeats.coerceIn(0L, safeTotal)

            TextFormatHelper.validateLibraryBrandName(cleanName)?.let { err ->
                throw IllegalArgumentException(err)
            }
            require(cleanAddress.length in 4..300) { "Please enter complete library address." }
            require(cleanContact.length in 10..15) { "Contact number must be 10–15 digits." }
            require(cleanPin.length in 4..10) { "Pincode must be 4–10 digits." }

            db.collection("libraries").document(libraryId).update(
                mapOf(
                    "libraryName" to cleanName,
                    "description" to description.trim().take(1000),
                    "state" to cleanState,
                    "district" to cleanDistrict,
                    "city" to cleanCity,
                    "pincode" to cleanPin,
                    "completeAddress" to cleanAddress,
                    "contactNumber" to cleanContact,
                    "openingTime" to openingTime.trim().ifBlank { "06:00 AM" },
                    "closingTime" to closingTime.trim().ifBlank { "11:00 PM" },
                    "totalSeats" to safeTotal,
                    "availableSeats" to safeAvailable,
                    "facilities" to facilities.take(20),
                    "monthlyFee" to monthlyFee.coerceIn(0L, 1_000_000L),
                    "hourlyFee" to hourlyFee.coerceIn(0L, 100_000L),
                    "coverPhotoBase64" to coverPhotoBase64.take(245_000),
                    "galleryPhotosBase64" to galleryPhotosBase64.take(3).map { it.take(160_000) },
                    "active" to active,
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

    suspend fun updateLibraryPhotos(
        libraryId: String,
        coverPhotoBase64: String,
        galleryPhotosBase64: List<String>
    ): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireUserId()
            require(libraryId.isNotBlank()) { "Library ID missing." }
            require(coverPhotoBase64.length <= 248_000) { "Cover photo is too large. Please try another photo." }
            val safeGallery = galleryPhotosBase64.take(3)
            require(safeGallery.all { it.length <= 160_000 }) { "Gallery photo is too large. Please try another photo." }

            db.collection("libraries").document(libraryId).update(
                mapOf(
                    "coverPhotoBase64" to coverPhotoBase64,
                    "galleryPhotosBase64" to safeGallery,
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
     * Updates a library's verified on-site exact GPS location (captured via live high-accuracy GPS
     * while the Owner is physically present at the library).
     */
    suspend fun updateLibraryExactGpsLocation(
        libraryId: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        state: String = "",
        district: String = "",
        city: String = "",
        pincode: String = ""
    ): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireUserId()
            require(libraryId.isNotBlank()) { "Library ID missing." }
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
                "Invalid GPS coordinates."
            }
            require(kotlin.math.abs(latitude) > 0.0001 || kotlin.math.abs(longitude) > 0.0001) {
                "Please wait for a live GPS fix at your library."
            }
            val updates = mutableMapOf<String, Any>(
                "latitude" to latitude,
                "longitude" to longitude,
                "locationAccuracyMeters" to accuracyMeters.coerceIn(0.0, 10000.0),
                "locationVerifiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanState = TextFormatHelper.toProperTitleCase(state)
            val cleanDistrict = TextFormatHelper.toProperTitleCase(district)
            val cleanCity = TextFormatHelper.toProperTitleCase(city)
            val cleanPin = pincode.trim().filter { it.isDigit() }
            if (cleanState.isNotBlank()) updates["state"] = cleanState
            if (cleanDistrict.isNotBlank()) updates["district"] = cleanDistrict
            if (cleanCity.isNotBlank()) updates["city"] = cleanCity
            if (cleanPin.length in 4..10) updates["pincode"] = cleanPin

            db.collection("libraries").document(libraryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLibraryAvailableSeats(
        libraryId: String,
        totalSeats: Long,
        availableSeats: Long
    ): Result<Unit> {
        if (libraryId.isBlank() || totalSeats <= 0L) return Result.success(Unit)
        val safeAvailable = availableSeats.coerceIn(0L, totalSeats)
        val path = "libraries/$libraryId"
        return try {
            requireUserId()
            db.collection("libraries").document(libraryId).update(
                mapOf(
                    "availableSeats" to safeAvailable,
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
     * Updates the Library Owner's own Student Referral Program settings (enable/disable, reward offer text, reward amount).
     */
    suspend fun updateLibraryReferralProgram(
        libraryId: String,
        enabled: Boolean,
        rewardOffer: String,
        rewardAmountInr: Long
    ): Result<Unit> {
        val path = "libraries/$libraryId"
        return try {
            requireUserId()
            require(libraryId.isNotBlank()) { "Library ID missing." }
            val cleanOffer = rewardOffer.trim().take(200)
            if (enabled) {
                require(cleanOffer.length >= 3 || rewardAmountInr > 0L) {
                    "Please enter what reward students receive when they refer a friend."
                }
            }
            db.collection("libraries").document(libraryId).update(
                mapOf(
                    "referralProgramEnabled" to enabled,
                    "referralRewardOffer" to cleanOffer,
                    "referralRewardAmountInr" to rewardAmountInr.coerceIn(0L, 100_000L),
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
     * Observes privacy-safe live seat occupancy (`seatNumber` + `gender` only — zero student PII)
     * for the Bus/Flight-style visual seat map.
     */
    fun observeLibrarySeatSlots(libraryId: String): Flow<List<LibrarySeatSlot>> = flow {
        if (libraryId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        val path = "libraries/$libraryId/seatSlots"
        emitAll(
            db.collection("libraries").document(libraryId).collection("seatSlots")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibrarySeatSlot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatNumber }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    /**
     * Synchronizes a library's `seatSlots` subcollection with active admissions so expired,
     * rejected, or removed students automatically free their seats back to Green.
     */
    suspend fun syncLibrarySeatSlots(
        libraryId: String,
        existingSlots: List<LibrarySeatSlot>,
        desiredSlots: Map<String, LibrarySeatSlot>
    ) {
        if (libraryId.isBlank()) return
        try {
            requireUserId()
            val existingById = existingSlots.associateBy { it.id.ifBlank { "seat_${it.seatNumber}" } }
            val toDelete = existingById.keys - desiredSlots.keys
            val toUpsert = desiredSlots.filter { (docId, desired) ->
                val cur = existingById[docId]
                cur == null ||
                    cur.seatNumber != desired.seatNumber ||
                    cur.gender != desired.gender ||
                    cur.admissionId != desired.admissionId ||
                    cur.studentId != desired.studentId
            }
            if (toDelete.isEmpty() && toUpsert.isEmpty()) return

            val slotsCol = db.collection("libraries").document(libraryId).collection("seatSlots")
            val ops = mutableListOf<Pair<String, LibrarySeatSlot?>>()
            toDelete.forEach { ops.add(it to null) }
            toUpsert.forEach { (id, slot) -> ops.add(id to slot) }

            ops.chunked(250).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (docId, slot) ->
                    val ref = slotsCol.document(docId)
                    if (slot == null) {
                        batch.delete(ref)
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "libraryId" to slot.libraryId,
                                "ownerId" to slot.ownerId,
                                "seatNumber" to slot.seatNumber,
                                "gender" to slot.gender,
                                "studentId" to slot.studentId,
                                "admissionId" to slot.admissionId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-fatal background sync
        }
    }

    suspend fun savePlan(
        libraryId: String,
        ownerId: String,
        existingPlanId: String?,
        planName: String,
        durationType: String,
        durationDays: Long,
        originalPrice: Long,
        discountAmount: Long,
        description: String,
        available: Boolean
    ): Result<Unit> {
        val path = "libraries/$libraryId/plans"
        return try {
            requireUserId()
            val cleanName = planName.trim()
            require(cleanName.length in 2..80) { "Plan name must be 2–80 characters." }
            require(originalPrice in 1..1_000_000) { "Original price must be at least ₹1." }
            val safeDiscount = discountAmount.coerceIn(0L, originalPrice)
            val finalPrice = AccountingEngine.calculatePlanFinalPrice(originalPrice, safeDiscount)

            val plansCol = db.collection("libraries").document(libraryId).collection("plans")
            if (existingPlanId.isNullOrBlank()) {
                val docRef = plansCol.document()
                val payload = mapOf(
                    "libraryId" to libraryId,
                    "ownerId" to ownerId,
                    "planName" to cleanName,
                    "durationType" to durationType,
                    "durationDays" to durationDays.coerceIn(0L, 3660L),
                    "originalPrice" to originalPrice,
                    "discountAmount" to safeDiscount,
                    "finalPrice" to finalPrice,
                    "description" to description.trim().take(500),
                    "available" to available,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                plansCol.document(existingPlanId).update(
                    mapOf(
                        "planName" to cleanName,
                        "durationType" to durationType,
                        "durationDays" to durationDays.coerceIn(0L, 3660L),
                        "originalPrice" to originalPrice,
                        "discountAmount" to safeDiscount,
                        "finalPrice" to finalPrice,
                        "description" to description.trim().take(500),
                        "available" to available,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlan(libraryId: String, planId: String): Result<Unit> {
        val path = "libraries/$libraryId/plans/$planId"
        return try {
            requireUserId()
            db.collection("libraries").document(libraryId)
                .collection("plans").document(planId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeOwnerBankDetails(ownerId: String): Flow<OwnerBankDetails?> = flow {
        if (ownerId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "ownerBankDetails/$ownerId"
        emitAll(
            db.collection("ownerBankDetails").document(ownerId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OwnerBankDetails::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logAndRethrow(error, OperationType.GET, path, ownerId) }
        )
    }

    suspend fun saveOwnerBankDetails(
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        upiId: String
    ): Result<Unit> {
        var path = "ownerBankDetails"
        return try {
            val ownerId = requireUserId()
            path = "ownerBankDetails/$ownerId"
            val holder = TextFormatHelper.toProperTitleCase(accountHolderName)
            val upi = upiId.trim().lowercase()
            val rawBank = TextFormatHelper.toProperTitleCase(bankName)
            val rawAcct = accountNumber.trim().filter { it.isLetterOrDigit() }
            val rawIfsc = ifscCode.trim().uppercase()

            require(holder.length in 2..100) { "Enter Payee / Owner Name." }
            require(upi.length in 3..100 && upi.contains("@")) {
                "Enter a valid UPI ID (e.g. yourname@upi)."
            }
            if (rawBank.isNotEmpty()) {
                require(rawBank.length in 2..100) { "Bank Name must be 2–100 characters." }
            }
            if (rawAcct.isNotEmpty()) {
                require(rawAcct.length in 6..30) { "Account Number must be 6–30 characters." }
            }
            if (rawIfsc.isNotEmpty()) {
                require(rawIfsc.length in 4..20) { "IFSC Code must be 4–20 characters." }
            }

            // Use clean sentinels when optional bank fields are skipped so Firestore rules remain satisfied
            val bank = rawBank.ifBlank { "UPI Only" }
            val acct = rawAcct.ifBlank { "000000" }
            val ifsc = rawIfsc.ifBlank { "UPI0000" }

            val docRef = db.collection("ownerBankDetails").document(ownerId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "accountHolderName" to holder,
                        "bankName" to bank,
                        "accountNumber" to acct,
                        "ifscCode" to ifsc,
                        "upiId" to upi,
                        "verificationStatus" to BankVerificationStatus.PENDING.name,
                        "adminNote" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to ownerId,
                        "accountHolderName" to holder,
                        "bankName" to bank,
                        "accountNumber" to acct,
                        "ifscCode" to ifsc,
                        "upiId" to upi,
                        "verificationStatus" to BankVerificationStatus.PENDING.name,
                        "adminNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeLibraryReviews(libraryId: String): Flow<List<LibraryReview>> = flow {
        if (libraryId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        val path = "libraries/$libraryId/reviews"
        emitAll(
            db.collection("libraries").document(libraryId).collection("reviews")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LibraryReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    /**
     * Submits or updates a student's 1–5 star rating for a library and recalculates the
     * library's averageRating and reviewCount cleanly.
     */
    suspend fun submitLibraryReview(
        libraryId: String,
        studentName: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val path = "libraries/$libraryId/reviews"
        return try {
            val uid = requireUserId()
            require(libraryId.isNotBlank()) { "Library ID missing." }
            val safeRating = rating.coerceIn(1, 5).toLong()
            val cleanStudentName = TextFormatHelper.toProperTitleCase(studentName).ifBlank { "Student" }.take(100)
            val cleanComment = comment.trim().take(400)

            val libRef = db.collection("libraries").document(libraryId)
            val reviewRef = libRef.collection("reviews").document(uid)
            val existingReview = reviewRef.get().await()

            if (existingReview.exists()) {
                reviewRef.update(
                    mapOf(
                        "studentName" to cleanStudentName,
                        "rating" to safeRating,
                        "comment" to cleanComment,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                reviewRef.set(
                    mapOf(
                        "libraryId" to libraryId,
                        "studentId" to uid,
                        "studentName" to cleanStudentName,
                        "rating" to safeRating,
                        "comment" to cleanComment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Recompute exact average rating and review count from subcollection
            val allReviews = libRef.collection("reviews").get().await().documents
            val count = allReviews.size.toLong()
            val sum = allReviews.sumOf { (it.getLong("rating") ?: 5L).coerceIn(1L, 5L) }
            val avg = if (count > 0L) {
                kotlin.math.round((sum.toDouble() / count.toDouble()) * 10.0) / 10.0
            } else 0.0

            libRef.update(
                mapOf(
                    "averageRating" to avg,
                    "reviewCount" to count,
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

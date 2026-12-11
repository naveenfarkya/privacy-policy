package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.BirthdayHelper
import com.example.domain.ReferralCodeGenerator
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

data class StudentRegistrationInput(
    val fullName: String,
    val mobileNumber: String,
    val email: String,
    val dateOfBirth: String = "",
    val gender: String = "",
    val state: String,
    val district: String,
    val city: String,
    val pincode: String,
    val referredByLibraryId: String = ""
)

data class OwnerRegistrationInput(
    val ownerFullName: String,
    val mobileNumber: String,
    val email: String,
    val libraryName: String,
    val state: String,
    val district: String,
    val city: String,
    val pincode: String,
    val completeAddress: String,
    val description: String,
    val contactNumber: String,
    val openingTime: String,
    val closingTime: String,
    val totalSeats: Long,
    val monthlyFee: Long,
    val hourlyFee: Long,
    val facilities: List<String>,
    val coverPhotoBase64: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAccuracyMeters: Double = 0.0,
    val locationVerified: Boolean = false
)

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkAdminAccess(uid: String): Boolean {
        val currentUser = auth.currentUser ?: return false
        if (StudySpaceAuthHelper.isBootstrappedAdmin(currentUser)) return true
        return try {
            val doc = db.collection("admins").document(uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    suspend fun bootstrapAdminIfNeeded(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            val configDoc = db.collection("platformConfig").document("settings").get().await()
            val adminDoc = db.collection("admins").document(uid).get().await()

            val batch = db.batch()
            var hasWrites = false

            if (!adminDoc.exists()) {
                val adminPayload = mapOf(
                    "uid" to uid,
                    "email" to (user.email ?: StudySpaceAuthHelper.BOOTSTRAPPED_ADMIN_EMAIL),
                    "fullName" to (user.displayName?.takeIf { it.length >= 2 } ?: "StudySpace Admin"),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(db.collection("admins").document(uid), adminPayload)
                hasWrites = true
            }

            if (!userDoc.exists()) {
                val profilePayload = mapOf(
                    "uid" to uid,
                    "role" to UserRole.ADMIN.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "fullName" to (user.displayName?.takeIf { it.length >= 2 } ?: "StudySpace Admin"),
                    "mobileNumber" to "9999999999",
                    "email" to (user.email ?: StudySpaceAuthHelper.BOOTSTRAPPED_ADMIN_EMAIL),
                    "state" to "Delhi",
                    "district" to "New Delhi",
                    "city" to "New Delhi",
                    "pincode" to "110001",
                    "referralCode" to "",
                    "usedReferralCode" to "",
                    "firstEligiblePaymentCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(db.collection("users").document(uid), profilePayload)
                hasWrites = true
            }

            if (!configDoc.exists()) {
                val configPayload = mapOf(
                    "manualPaymentsEnabled" to true,
                    "upiId" to "",
                    "payeeName" to "StudySpace",
                    "paymentInstructions" to "Scan the QR code or pay using the UPI ID above. Save your payment screenshot and enter your UTR / Transaction ID for Admin verification.",
                    "qrCodeBase64" to "",
                    "commissionPercent" to 10L,
                    "referralSystemEnabled" to true,
                    "referralDiscountAmount" to 100L,
                    "referralCashbackAmount" to 100L,
                    "supportWhatsAppNumber" to "",
                    "supportEmail" to "nitinfarkya0248@gmail.com",
                    "privacyPolicyText" to "",
                    "termsText" to "",
                    "privacyPolicyUrl" to "",
                    "termsUrl" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(db.collection("platformConfig").document("settings"), configPayload)
                hasWrites = true
            }

            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Direct login for Library Owner-added students: if a user signs in with Google for the first time
     * and their verified Google email matches an Owner-created claimable admission, automatically
     * create their Student profile and link their admission(s) so they enter StudentPanelScreen directly.
     */
    suspend fun autoLoginClaimableStudentIfPresent(): Boolean {
        val currentUser = auth.currentUser ?: return false
        val uid = currentUser.uid
        val cleanEmail = TextFormatHelper.normalizeEmail(currentUser.email.orEmpty())
        if (cleanEmail.isBlank()) return false

        return try {
            val existingUser = db.collection("users").document(uid).get().await()
            if (existingUser.exists()) return false

            val claimableSnap = db.collection("admissions")
                .whereEqualTo("claimableByStudent", true)
                .whereEqualTo("studentEmail", cleanEmail)
                .get().await()
            if (claimableSnap.isEmpty) return false

            val docs = claimableSnap.documents
            val primaryDoc = docs.firstOrNull {
                it.getString("status").equals("ACTIVE", ignoreCase = true)
            } ?: docs.first()

            val rawName = primaryDoc.getString("studentName")
                ?.takeIf { it.trim().length >= 2 }
                ?: currentUser.displayName?.takeIf { it.trim().length >= 2 }
                ?: "Student"
            val fullName = TextFormatHelper.toProperTitleCase(rawName).take(100)
            val rawMobile = primaryDoc.getString("studentMobile").orEmpty().filter { it.isDigit() }
            val mobile = if (rawMobile.length in 10..15) rawMobile else "9999999999"
            val dob = BirthdayHelper.normalizeDob(primaryDoc.getString("studentDob").orEmpty())
            val gender = com.example.data.model.StudentGender.fromRawOrNull(
                primaryDoc.getString("studentGender")
            )?.name.orEmpty()
            val libraryId = primaryDoc.getString("libraryId").orEmpty()
            val libraryName = primaryDoc.getString("libraryName").orEmpty()

            var state = "Madhya Pradesh"
            var district = "Indore"
            var city = "Indore"
            var pincode = "452001"
            if (libraryId.isNotBlank()) {
                runCatching {
                    val libDoc = db.collection("libraries").document(libraryId).get().await()
                    if (libDoc.exists()) {
                        libDoc.getString("state")?.takeIf { it.isNotBlank() }?.let { state = TextFormatHelper.toProperTitleCase(it) }
                        libDoc.getString("district")?.takeIf { it.isNotBlank() }?.let { district = TextFormatHelper.toProperTitleCase(it) }
                        libDoc.getString("city")?.takeIf { it.isNotBlank() }?.let { city = TextFormatHelper.toProperTitleCase(it) }
                        libDoc.getString("pincode")?.filter { it.isDigit() }?.takeIf { it.length in 4..10 }?.let { pincode = it }
                    }
                }
            }

            var generatedCode = ReferralCodeGenerator.generateCode(fullName)
            repeat(5) {
                val existingCode = db.collection("referralCodes").document(generatedCode).get().await()
                if (!existingCode.exists()) return@repeat
                generatedCode = ReferralCodeGenerator.generateCode(fullName)
            }

            val userPayload = mapOf(
                "uid" to uid,
                "role" to UserRole.STUDENT.name,
                "accountStatus" to AccountStatus.ACTIVE.name,
                "fullName" to fullName,
                "mobileNumber" to mobile,
                "email" to cleanEmail,
                "dateOfBirth" to dob,
                "gender" to gender,
                "state" to state,
                "district" to district,
                "city" to city,
                "pincode" to pincode,
                "referralCode" to generatedCode,
                "usedReferralCode" to "",
                "firstEligiblePaymentCompleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val codePayload = mapOf(
                "code" to generatedCode,
                "ownerUserId" to uid,
                "ownerName" to fullName,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val notifRef = db.collection("users").document(uid)
                .collection("notifications").document()
            val notifPayload = mapOf(
                "title" to "Welcome to StudySpace!",
                "message" to "Your seat at ${libraryName.ifBlank { "your library" }} is already linked to your account. Check your plan & practice Exam Prep!",
                "category" to "SYSTEM",
                "read" to false,
                "relatedEntityId" to primaryDoc.id,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), userPayload)
            batch.set(db.collection("referralCodes").document(generatedCode), codePayload)
            batch.set(notifRef, notifPayload)
            docs.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "studentId" to uid,
                        "claimableByStudent" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            false
        }
    }

    suspend fun registerStudent(input: StudentRegistrationInput): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val fullName = TextFormatHelper.toProperTitleCase(input.fullName)
            val mobile = input.mobileNumber.trim().filter { it.isDigit() }
            val email = TextFormatHelper.normalizeEmail(input.email)
            val state = TextFormatHelper.toProperTitleCase(input.state)
            val district = TextFormatHelper.toProperTitleCase(input.district)
            val city = TextFormatHelper.toProperTitleCase(input.city)
            val pincode = input.pincode.trim().filter { it.isDigit() }

            require(fullName.length in 2..100) { "Please enter your full name (at least 2 characters)." }
            require(mobile.length in 10..15) { "Please enter a valid 10-digit mobile number." }
            require(state.isNotBlank() && district.isNotBlank() && city.isNotBlank()) {
                "Please select your State, District, and City."
            }
            require(pincode.length in 4..10) { "Please enter a valid 6-digit pincode." }

            // Find an unused unique referral code
            var generatedCode = ReferralCodeGenerator.generateCode(fullName)
            repeat(5) {
                val existingCode = db.collection("referralCodes").document(generatedCode).get().await()
                if (!existingCode.exists()) return@repeat
                generatedCode = ReferralCodeGenerator.generateCode(fullName)
            }

            val cleanDob = com.example.domain.BirthdayHelper.normalizeDob(input.dateOfBirth)
            require(com.example.domain.BirthdayHelper.isValidDobOrBlank(cleanDob)) {
                "Please enter Date of Birth as DD-MM-YYYY (or leave blank)."
            }
            val cleanGender = com.example.data.model.StudentGender.fromRawOrNull(input.gender)?.name
                ?: throw IllegalArgumentException("Please select your Gender (Male / Female / Other).")

            val userPayload = mapOf(
                "uid" to uid,
                "role" to UserRole.STUDENT.name,
                "accountStatus" to AccountStatus.ACTIVE.name,
                "fullName" to fullName,
                "mobileNumber" to mobile,
                "email" to email,
                "dateOfBirth" to cleanDob,
                "gender" to cleanGender,
                "state" to state,
                "district" to district,
                "city" to city,
                "pincode" to pincode,
                "referralCode" to generatedCode,
                "usedReferralCode" to "",
                "referredByLibraryId" to input.referredByLibraryId.trim().take(80),
                "firstEligiblePaymentCompleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val codePayload = mapOf(
                "code" to generatedCode,
                "ownerUserId" to uid,
                "ownerName" to fullName,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val welcomeNotifRef = db.collection("users").document(uid)
                .collection("notifications").document()
            val welcomePayload = mapOf(
                "title" to "Welcome to StudySpace!",
                "message" to "Explore verified study libraries near you and share your referral code $generatedCode to earn cashback.",
                "category" to "SYSTEM",
                "read" to false,
                "relatedEntityId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), userPayload)
            batch.set(db.collection("referralCodes").document(generatedCode), codePayload)
            batch.set(welcomeNotifRef, welcomePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun registerOwnerWithLibrary(input: OwnerRegistrationInput): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val ownerName = TextFormatHelper.toProperTitleCase(input.ownerFullName)
            val mobile = input.mobileNumber.trim().filter { it.isDigit() }
            val email = TextFormatHelper.normalizeEmail(input.email)
            val libraryName = input.libraryName.trim().replace(Regex("\\s+"), " ")
            val state = TextFormatHelper.toProperTitleCase(input.state)
            val district = TextFormatHelper.toProperTitleCase(input.district)
            val city = TextFormatHelper.toProperTitleCase(input.city)
            val pincode = input.pincode.trim().filter { it.isDigit() }
            val address = TextFormatHelper.toProperTitleCase(input.completeAddress)
            val contact = input.contactNumber.trim().filter { it.isDigit() }.ifEmpty { mobile }

            require(ownerName.length in 2..100) { "Please enter owner full name." }
            require(mobile.length in 10..15) { "Please enter a valid 10-digit mobile number." }
            TextFormatHelper.validateLibraryBrandName(libraryName)?.let { err ->
                throw IllegalArgumentException(err)
            }
            require(state.isNotBlank() && district.isNotBlank() && city.isNotBlank()) {
                "Please enter State, District, and City."
            }
            require(pincode.length in 4..10) { "Please enter a valid pincode." }
            require(address.length in 4..300) { "Please enter the complete library address." }
            require(input.totalSeats in 0..5000) { "Total seats must be between 0 and 5000." }

            val userPayload = mapOf(
                "uid" to uid,
                "role" to UserRole.OWNER.name,
                "accountStatus" to AccountStatus.PENDING_APPROVAL.name,
                "fullName" to ownerName,
                "mobileNumber" to mobile,
                "email" to email,
                "state" to state,
                "district" to district,
                "city" to city,
                "pincode" to pincode,
                "referralCode" to "",
                "usedReferralCode" to "",
                "firstEligiblePaymentCompleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val libRef = db.collection("libraries").document()
            val libraryPayload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "ownerName" to ownerName,
                "libraryName" to libraryName,
                "description" to input.description.trim().take(1000),
                "state" to state,
                "district" to district,
                "city" to city,
                "pincode" to pincode,
                "completeAddress" to address,
                "contactNumber" to contact,
                "openingTime" to input.openingTime.trim().ifBlank { "06:00 AM" },
                "closingTime" to input.closingTime.trim().ifBlank { "11:00 PM" },
                "totalSeats" to input.totalSeats,
                "availableSeats" to input.totalSeats,
                "facilities" to input.facilities.take(20),
                "monthlyFee" to input.monthlyFee.coerceAtLeast(0L),
                "hourlyFee" to input.hourlyFee.coerceAtLeast(0L),
                "coverPhotoBase64" to input.coverPhotoBase64.take(245_000),
                "galleryPhotosBase64" to emptyList<String>(),
                "approvalStatus" to ApprovalStatus.PENDING_APPROVAL.name,
                "active" to false,
                "averageRating" to 0.0,
                "reviewCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (input.locationVerified &&
                input.latitude in -90.0..90.0 &&
                input.longitude in -180.0..180.0 &&
                (kotlin.math.abs(input.latitude) > 0.0001 || kotlin.math.abs(input.longitude) > 0.0001)
            ) {
                libraryPayload["latitude"] = input.latitude
                libraryPayload["longitude"] = input.longitude
                libraryPayload["locationAccuracyMeters"] = input.locationAccuracyMeters.coerceIn(0.0, 10000.0)
                libraryPayload["locationVerifiedAt"] = FieldValue.serverTimestamp()
            }

            val alertRef = db.collection("adminAlerts").document()
            val alertPayload = mapOf(
                "senderUserId" to uid,
                "title" to "New Library Owner Registration",
                "message" to "$ownerName registered \"$libraryName\" in $city ($pincode) for approval.",
                "category" to "NEW_OWNER_REGISTRATION",
                "relatedEntityId" to libRef.id,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), userPayload)
            batch.set(libRef, libraryPayload)
            batch.set(alertRef, alertPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        mobileNumber: String,
        email: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        dateOfBirth: String = "",
        gender: String = ""
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = TextFormatHelper.toProperTitleCase(fullName)
            val cleanMobile = mobileNumber.trim().filter { it.isDigit() }
            val cleanEmail = TextFormatHelper.normalizeEmail(email)
            val cleanState = TextFormatHelper.toProperTitleCase(state)
            val cleanDistrict = TextFormatHelper.toProperTitleCase(district)
            val cleanCity = TextFormatHelper.toProperTitleCase(city)
            val cleanPin = pincode.trim().filter { it.isDigit() }
            val cleanDob = BirthdayHelper.normalizeDob(dateOfBirth)
            val cleanGender = com.example.data.model.StudentGender.fromRawOrNull(gender)?.name.orEmpty()
            require(cleanName.length in 2..100) { "Full name must be 2–100 characters." }
            require(cleanMobile.length in 10..15) { "Mobile number must be 10–15 digits." }
            require(cleanPin.length in 4..10) { "Pincode must be 4–10 digits." }
            require(BirthdayHelper.isValidDobOrBlank(cleanDob)) {
                "Enter Date of Birth as DD-MM-YYYY (or leave blank)."
            }

            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "mobileNumber" to cleanMobile,
                "email" to cleanEmail,
                "dateOfBirth" to cleanDob,
                "state" to cleanState,
                "district" to cleanDistrict,
                "city" to cleanCity,
                "pincode" to cleanPin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanGender.isNotBlank()) {
                updates["gender"] = cleanGender
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun linkReferredLibraryIdIfNeeded(libraryId: String): Result<Unit> {
        val cleanLibId = libraryId.trim().take(80)
        if (cleanLibId.isBlank()) return Result.success(Unit)
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "referredByLibraryId" to cleanLibId,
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
     * Switches the Student out of their previous library after plan expiry.
     * Resets the Student's Referral Wallet to 0 points and clears previous library links
     * so they start fresh at their newly chosen library.
     */
    suspend fun switchStudentLibrary(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "walletPoints" to 0L,
                    "walletLibraryId" to "",
                    "walletLibraryName" to "",
                    "referredByLibraryId" to "",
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
}

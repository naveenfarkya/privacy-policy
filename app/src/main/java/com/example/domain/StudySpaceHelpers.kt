package com.example.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Calendar
import java.util.Date

/**
 * Parses and evaluates student birth dates formatted as DD-MM-YYYY, DD/MM/YYYY, or YYYY-MM-DD.
 */
object BirthdayHelper {

    fun normalizeDob(raw: String): String {
        val trimmed = raw.trim().replace('/', '-')
        if (trimmed.isBlank()) return ""
        val parts = trimmed.split('-').filter { it.isNotBlank() }
        if (parts.size != 3) return trimmed.take(20)
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 3) return trimmed.take(20)
        val (day, month, year) = if (parts[0].length == 4) {
            Triple(nums[2], nums[1], nums[0])
        } else {
            Triple(nums[0], nums[1], nums[2])
        }
        if (day !in 1..31 || month !in 1..12 || year !in 1950..2035) return trimmed.take(20)
        return "%02d-%02d-%04d".format(day, month, year)
    }

    fun isValidDobOrBlank(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return true
        val cleaned = trimmed.replace('/', '-')
        val parts = cleaned.split('-')
        if (parts.size != 3) return false
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 3) return false
        val (day, month, year) = if (parts[0].length == 4) {
            Triple(nums[2], nums[1], nums[0])
        } else {
            Triple(nums[0], nums[1], nums[2])
        }
        return day in 1..31 && month in 1..12 && year in 1950..2035
    }

    fun isBirthdayToday(dob: String, now: Date = Date()): Boolean {
        val cleaned = dob.trim().replace('/', '-')
        if (cleaned.isBlank()) return false
        val parts = cleaned.split('-')
        if (parts.size != 3) return false
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 3) return false
        val (day, month) = if (parts[0].length == 4) {
            nums[2] to nums[1]
        } else {
            nums[0] to nums[1]
        }
        if (day !in 1..31 || month !in 1..12) return false
        val cal = Calendar.getInstance().apply { time = now }
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val todayMonth = cal.get(Calendar.MONTH) + 1
        return day == todayDay && month == todayMonth
    }
}

/**
 * Parses NPCI UPI deep-link callback extras returned by GPay, PhonePe, Paytm, BHIM, etc.
 * Automatically extracts ApprovalRefNo / UTR / txnRef / txnId when supplied by the UPI app.
 */
data class UpiPaymentResult(
    val status: String,
    val utr: String,
    val isSuccess: Boolean,
    val isSubmitted: Boolean,
    val rawMessage: String
)

object UpiResponseParser {

    /**
     * Builds a clean NPCI-compliant UPI URI.
     * IMPORTANT: Intentionally omits `tr` (merchant transaction reference) because sending `tr`
     * without a registered NPCI merchant code (`mc`) and cryptographic `sign` causes GPay,
     * PhonePe, and Paytm to reject payments with a "Risk / Security Policy" error.
     */
    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountInr: Long,
        note: String,
        @Suppress("UNUSED_PARAMETER") txnRef: String = ""
    ): Uri {
        val cleanUpi = upiId.trim()
        val cleanPayee = payeeName.trim()
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "StudySpace" }
            .take(50)
        val cleanNote = note.trim()
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "StudySpace Plan" }
            .take(50)
        val formattedAmount = java.lang.String.format(java.util.Locale.US, "%.2f", amountInr.coerceAtLeast(1L).toDouble())

        return Uri.parse("upi://pay").buildUpon()
            .appendQueryParameter("pa", cleanUpi)
            .appendQueryParameter("pn", cleanPayee)
            .appendQueryParameter("am", formattedAmount)
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", cleanNote)
            .build()
    }

    /**
     * Generates a clean UPI QR string (without `tr`) so Library Owners can scan or save
     * the QR to Gallery and pay inside GPay, PhonePe, Paytm, or BHIM with zero Risk blocks.
     */
    fun buildUpiQrString(
        upiId: String,
        payeeName: String,
        amountInr: Long? = null,
        note: String = "StudySpace Subscription"
    ): String {
        val cleanUpi = upiId.trim()
        if (cleanUpi.isBlank()) return ""
        val cleanPayee = payeeName.trim()
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "StudySpace" }
            .take(50)
        val cleanNote = note.trim()
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "StudySpace Plan" }
            .take(50)

        val builder = StringBuilder("upi://pay?pa=")
            .append(java.net.URLEncoder.encode(cleanUpi, "UTF-8"))
            .append("&pn=").append(java.net.URLEncoder.encode(cleanPayee, "UTF-8"))
            .append("&cu=INR")
        if (amountInr != null && amountInr > 0L) {
            val formattedAmount = java.lang.String.format(java.util.Locale.US, "%.2f", amountInr.toDouble())
            builder.append("&am=").append(formattedAmount)
        }
        builder.append("&tn=").append(java.net.URLEncoder.encode(cleanNote, "UTF-8"))
        return builder.toString()
    }

    fun parseUpiIntentResult(intent: Intent?, expectedTxnRef: String = ""): UpiPaymentResult {
        if (intent == null) {
            return UpiPaymentResult(
                status = "UNKNOWN",
                utr = "",
                isSuccess = false,
                isSubmitted = false,
                rawMessage = "Returned from UPI app. If payment succeeded, enter your 12-digit UTR below."
            )
        }
        val responseStr = intent.getStringExtra("response").orEmpty()
        val parsed = parseUpiResponseString(responseStr, expectedTxnRef)
        if (parsed.utr.isNotBlank() || parsed.status != "UNKNOWN") {
            return parsed
        }
        // Fallback: some UPI apps return individual extras instead of a combined `response` string
        val fallbackMap = linkedMapOf<String, String>()
        listOf("Status", "status", "ApprovalRefNo", "approvalRefNo", "txnRef", "txnId", "responseCode").forEach { key ->
            val v = intent.getStringExtra(key)?.trim().orEmpty()
            if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) {
                fallbackMap[key.lowercase()] = v
            }
        }
        if (fallbackMap.isEmpty()) {
            return parsed
        }
        return evaluateFields(fallbackMap, expectedTxnRef)
    }

    fun parseUpiResponseString(response: String, expectedTxnRef: String = ""): UpiPaymentResult {
        val trimmed = response.trim()
        if (trimmed.isBlank()) {
            return UpiPaymentResult(
                status = "UNKNOWN",
                utr = "",
                isSuccess = false,
                isSubmitted = false,
                rawMessage = "Returned from UPI app. Please check or enter your 12-digit UTR below."
            )
        }
        val fields = linkedMapOf<String, String>()
        trimmed.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = pair.substring(0, idx).trim().lowercase()
                val rawVal = pair.substring(idx + 1).trim()
                val value = runCatching {
                    java.net.URLDecoder.decode(rawVal, "UTF-8")
                }.getOrDefault(rawVal)
                if (value.isNotBlank() && !value.equals("null", ignoreCase = true) && !value.equals("undefined", ignoreCase = true)) {
                    fields[key] = value
                }
            }
        }
        return evaluateFields(fields, expectedTxnRef)
    }

    private fun evaluateFields(fields: Map<String, String>, expectedTxnRef: String): UpiPaymentResult {
        val statusRaw = fields["status"].orEmpty().uppercase()
        val approvalRef = fields["approvalrefno"].orEmpty()
        val txnRef = fields["txnref"].orEmpty()
        val txnId = fields["txnid"].orEmpty()

        // Prefer 12-digit NPCI ApprovalRefNo (UTR), then bank-issued txnRef (ignoring our own outgoing tr), then txnId
        val candidateUtr = listOf(
            approvalRef,
            txnRef.takeUnless { it.equals(expectedTxnRef, ignoreCase = true) }.orEmpty(),
            txnId,
            txnRef
        ).firstOrNull { it.length >= 4 } ?: ""

        val isSuccess = statusRaw == "SUCCESS"
        val isSubmitted = statusRaw == "SUBMITTED" || statusRaw == "PENDING"
        val isFailed = statusRaw == "FAILURE" || statusRaw == "FAILED" || statusRaw == "CANCELLED"

        val msg = when {
            isSuccess && candidateUtr.isNotBlank() ->
                "Payment successful! UTR ($candidateUtr) auto-filled."
            isSuccess ->
                "Payment successful! Please verify/enter your 12-digit UTR below."
            isSubmitted && candidateUtr.isNotBlank() ->
                "Payment submitted! Reference ($candidateUtr) auto-filled."
            isFailed ->
                "UPI app reported payment was cancelled or failed."
            candidateUtr.isNotBlank() ->
                "Transaction reference ($candidateUtr) captured. Verify and submit."
            else ->
                "Returned from UPI app. Enter your 12-digit UTR manually below."
        }
        return UpiPaymentResult(
            status = statusRaw.ifBlank { "UNKNOWN" },
            utr = candidateUtr.take(64),
            isSuccess = isSuccess,
            isSubmitted = isSubmitted,
            rawMessage = msg
        )
    }
}

/**
 * Computes 7-day advance expiry windows and builds ready-to-send WhatsApp reminder messages
 * for both Library Owners (reminding Students) and Admin (reminding Library Owners).
 */
object ExpiryReminderHelper {
    const val REMINDER_WINDOW_DAYS = 7L
    private const val DAY_MS = 86_400_000L

    fun daysUntilExpiry(expiryDate: Date?, now: Date = Date()): Long? {
        val exp = expiryDate ?: return null
        val diffMs = exp.time - now.time
        return if (diffMs >= 0L) {
            (diffMs + DAY_MS - 1L) / DAY_MS
        } else {
            -(((-diffMs) + DAY_MS - 1L) / DAY_MS)
        }
    }

    fun isExpiringWithinWindowOrExpired(
        expiryDate: Date?,
        windowDays: Long = REMINDER_WINDOW_DAYS,
        now: Date = Date()
    ): Boolean {
        val days = daysUntilExpiry(expiryDate, now) ?: return false
        return days <= windowDays
    }

    fun normalizeWhatsAppPhone(rawMobile: String): String {
        val digits = rawMobile.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun isValidEmail(raw: String): Boolean {
        val trimmed = raw.trim()
        val at = trimmed.indexOf('@')
        val dot = trimmed.lastIndexOf('.')
        return trimmed.length in 5..120 &&
            at > 0 &&
            dot > at + 1 &&
            dot < trimmed.length - 1 &&
            !trimmed.contains(' ')
    }

    fun buildStudentExpiryMessage(
        studentName: String,
        libraryName: String,
        planName: String,
        feeAmountInr: Long,
        expiryDateLabel: String,
        daysLeft: Long?
    ): String {
        val name = studentName.ifBlank { "Student" }
        val lib = libraryName.ifBlank { "Library" }
        val plan = planName.ifBlank { "Library Plan" }
        return when {
            daysLeft != null && daysLeft < 0L ->
                "Namaste $name,\n\nAapka $lib ka $plan ($expiryDateLabel) expire ho chuka hai.\nRenewal Fee: ₹$feeAmountInr (Cash at library counter).\n\nKripya jaldi renew karein taki aapki seat active rahe.\n— $lib (StudySpace)"
            daysLeft == 0L ->
                "Namaste $name,\n\nReminder: Aapka $lib ka $plan AAJ ($expiryDateLabel) expire ho raha hai.\nRenewal Fee: ₹$feeAmountInr (Cash at library counter).\n\nKripya aaj fee deposit karein.\n— $lib (StudySpace)"
            daysLeft != null && daysLeft > 0L ->
                "Namaste $name,\n\nAdvance Reminder: Aapka $lib ka $plan $daysLeft din me ($expiryDateLabel) expire hone wala hai.\nRenewal Fee: ₹$feeAmountInr (Cash at library counter).\n\nTime par renew kar lein taki seat continue rahe.\n— $lib (StudySpace)"
            else ->
                "Namaste $name,\n\nReminder: Aapka $lib ka $plan fee (₹$feeAmountInr) due hai.\nKripya library counter par cash deposit karke apni seat active karein.\n— $lib (StudySpace)"
        }
    }

    fun buildOwnerPlanExpiryMessage(
        ownerName: String,
        libraryName: String,
        planLabel: String,
        expiryDateLabel: String,
        daysLeft: Long?
    ): String {
        val owner = ownerName.ifBlank { "Library Owner" }
        val lib = libraryName.ifBlank { "Your Library" }
        val plan = planLabel.ifBlank { "StudySpace Plan" }
        return when {
            daysLeft != null && daysLeft < 0L ->
                "Namaste $owner,\n\nAapki library \"$lib\" ka StudySpace $plan ($expiryDateLabel) expire ho chuka hai.\n\nPanel ko wapas LIVE karne ke liye StudySpace app me Monthly (₹499/mo) ya Yearly (₹299/mo = ₹3,588/yr) plan UPI se renew karein.\n— StudySpace Admin"
            daysLeft == 0L ->
                "Namaste $owner,\n\nReminder: Aapki library \"$lib\" ka StudySpace $plan AAJ ($expiryDateLabel) expire ho raha hai.\n\nBina kisi rukawat ke library manage karne ke liye StudySpace app me UPI se renew karein (Monthly ₹499 ya Yearly ₹299/mo).\n— StudySpace Admin"
            daysLeft != null && daysLeft > 0L ->
                "Namaste $owner,\n\nAdvance Reminder: Aapki library \"$lib\" ka StudySpace $plan $daysLeft din me ($expiryDateLabel) expire hone wala hai.\n\nTime par StudySpace app me UPI payment karke plan renew kar lein (Monthly ₹499/mo ya Yearly ₹299/mo = ₹3,588/yr).\n— StudySpace Admin"
            else ->
                "Namaste $owner,\n\nAapki library \"$lib\" ke liye StudySpace management plan activate / renew karne ke liye app me Monthly (₹499/mo) ya Yearly (₹299/mo) plan select karke UPI payment karein.\n— StudySpace Admin"
        }
    }
}

/**
 * Formats user-entered names, addresses, cities, and library names into clean Proper Title Case
 * (e.g., "naveen farkya" or "NAVEEN FARKYA" -> "Naveen Farkya") while keeping emails strictly lowercase.
 */
object TextFormatHelper {

    /**
     * Live-typing safe Title Case formatter: preserves spaces/punctuation as the user types
     * while capitalizing the first letter after any space or separator and lowercasing the rest.
     */
    fun toLiveTitleCase(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var capitalizeNext = true
        for (ch in raw) {
            when {
                ch.isLetter() -> {
                    sb.append(if (capitalizeNext) ch.uppercaseChar() else ch.lowercaseChar())
                    capitalizeNext = false
                }
                ch.isWhitespace() || ch == '-' || ch == '/' || ch == ',' || ch == '.' || ch == '(' -> {
                    sb.append(ch)
                    capitalizeNext = true
                }
                else -> {
                    sb.append(ch)
                    capitalizeNext = false
                }
            }
        }
        return sb.toString()
    }

    /**
     * Final clean Title Case formatter for saving to Firestore: trims outer whitespace and
     * collapses repeated internal spaces into single spaces.
     */
    fun toProperTitleCase(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        return toLiveTitleCase(collapsed)
    }

    /**
     * Always formats email addresses cleanly in lowercase with no spaces.
     */
    fun normalizeEmail(raw: String): String {
        return raw.replace(" ", "").trim().lowercase()
    }

    /**
     * Validates mixed-case brand library names such as "StudySpace", "NaveenPay", or "eLibrary".
     * Allows CamelCase and leading lowercase brand prefixes (e.g. eLibrary), while blocking
     * ALL-lowercase ("studyspace") or ALL-UPPERCASE ("STUDYSPACE") names and words.
     * Returns null if valid, or a user-facing validation error string.
     */
    fun validateLibraryBrandName(raw: String): String? {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        if (trimmed.length < 2) {
            return "Enter a library name (min 2 characters, e.g. StudySpace, NaveenPay, eLibrary)."
        }
        if (trimmed.length > 120) {
            return "Library name must be 120 characters or fewer."
        }
        val letters = trimmed.filter { it.isLetter() }
        if (letters.isEmpty()) {
            return "Library name must include letters (e.g. StudySpace, eLibrary)."
        }
        val hasUpper = letters.any { it.isUpperCase() }
        val hasLower = letters.any { it.isLowerCase() }
        if (!hasUpper) {
            return "Do not enter all small letters. Use mixed style like StudySpace, NaveenPay, or eLibrary."
        }
        if (!hasLower) {
            return "Do not enter ALL CAPITAL letters. Use mixed style like StudySpace, NaveenPay, or eLibrary."
        }

        val words = trimmed.split(" ").filter { it.isNotBlank() }
        val allowedShortLowerConnectors = setOf("of", "in", "at", "by", "to", "on", "e", "i")
        for (word in words) {
            val wordLetters = word.filter { it.isLetter() }
            if (wordLetters.length >= 3) {
                if (wordLetters.all { it.isUpperCase() }) {
                    return "Avoid ALL CAPITAL word \"$word\". Use mixed style like StudySpace or NaveenPay."
                }
                if (wordLetters.all { it.isLowerCase() }) {
                    return "Avoid all small word \"$word\". Capitalize properly like StudySpace or eLibrary."
                }
            } else if (wordLetters.length == 2 && words.size == 1) {
                if (wordLetters.all { it.isUpperCase() } || wordLetters.all { it.isLowerCase() }) {
                    return "Use mixed Small+Capital letters like StudySpace or eLibrary."
                }
            } else if (wordLetters.length in 1..2 && wordLetters.all { it.isLowerCase() }) {
                if (wordLetters.lowercase() !in allowedShortLowerConnectors) {
                    return "Capitalize \"$word\" properly (e.g. StudySpace, NaveenPay, eLibrary)."
                }
            }
        }
        return null
    }

    /**
     * Preserves valid intentional brand casing (StudySpace, NaveenPay, eLibrary) while
     * auto-fixing all-lowercase or ALL-UPPERCASE text into clean Title Case.
     */
    fun autoFixLibraryBrandName(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        if (collapsed.isBlank()) return ""
        return if (validateLibraryBrandName(collapsed) == null) {
            collapsed
        } else {
            toProperTitleCase(collapsed)
        }
    }
}

/**
 * Launches Google Maps turn-by-turn directions directly to a library's pinned on-site GPS location
 * (with automatic address fallback for legacy libraries without a GPS pin).
 */
object LibraryMapsHelper {

    fun buildDirectionsUrl(library: com.example.data.model.Library): String {
        return if (library.hasExactGpsLocation()) {
            "https://www.google.com/maps/dir/?api=1&destination=${library.latitude},${library.longitude}&travelmode=driving"
        } else {
            val addressQuery = listOf(
                library.libraryName,
                library.completeAddress,
                library.city,
                library.district,
                library.state,
                library.pincode
            ).filter { it.isNotBlank() }.joinToString(", ")
            val encodedQuery = java.net.URLEncoder.encode(addressQuery, "UTF-8")
            "https://www.google.com/maps/dir/?api=1&destination=$encodedQuery&travelmode=driving"
        }
    }

    fun openLibraryDirections(context: Context, library: com.example.data.model.Library): Boolean {
        if (library.hasExactGpsLocation()) {
            // 1. Direct Google Maps turn-by-turn navigation to exact on-site GPS coordinates
            val navIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("google.navigation:q=${library.latitude},${library.longitude}")
            ).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val startedNav = runCatching { context.startActivity(navIntent); true }.getOrDefault(false)
            if (startedNav) return true

            // 2. Generic geo: URI for any installed map app
            val geoUri = Uri.parse(
                "geo:${library.latitude},${library.longitude}?q=${library.latitude},${library.longitude}(${Uri.encode(library.libraryName)})"
            )
            val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val startedGeo = runCatching { context.startActivity(geoIntent); true }.getOrDefault(false)
            if (startedGeo) return true
        }

        // 3. Universal HTTPS Google Maps directions fallback (works in browser & Maps app)
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildDirectionsUrl(library))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent); true }.getOrDefault(false)
    }

    fun openExactCoordinatesPreview(context: Context, latitude: Double, longitude: Double, label: String): Boolean {
        val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label.ifBlank { "Library Location" })})")
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedGeo = runCatching { context.startActivity(geoIntent); true }.getOrDefault(false)
        if (startedGeo) return true

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(webIntent); true }.getOrDefault(false)
    }
}

sealed interface PlanApplyEligibility {
    data object CanApply : PlanApplyEligibility
    data class UpgradeAvailable(val currentActiveAdmission: com.example.data.model.Admission) : PlanApplyEligibility
    data class AlreadyActive(val activeAdmission: com.example.data.model.Admission) : PlanApplyEligibility
    data class AlreadyPending(val pendingAdmission: com.example.data.model.Admission) : PlanApplyEligibility
}

/**
 * Prevents students from re-applying to the exact same library plan while it is still active
 * (unexpired) or pending, while still allowing them to upgrade to a different plan.
 */
object StudentPlanEligibilityHelper {

    fun isAdmissionActiveAndUnexpired(
        admission: com.example.data.model.Admission,
        now: Date = Date()
    ): Boolean {
        if (admission.parsedStatus != com.example.data.model.AdmissionStatus.ACTIVE) return false
        val expiry = admission.expiryDate ?: return true
        return expiry.toDate().after(now)
    }

    fun matchesPlan(
        admission: com.example.data.model.Admission,
        libraryId: String,
        plan: com.example.data.model.LibraryPlan
    ): Boolean {
        if (admission.libraryId != libraryId) return false
        if (admission.planId.isNotBlank() && plan.id.isNotBlank()) {
            return admission.planId == plan.id
        }
        return admission.planName.trim().equals(plan.planName.trim(), ignoreCase = true) &&
            admission.planDurationDays == plan.durationDays
    }

    fun evaluatePlanEligibility(
        admissions: List<com.example.data.model.Admission>,
        libraryId: String,
        plan: com.example.data.model.LibraryPlan,
        now: Date = Date()
    ): PlanApplyEligibility {
        val activeSamePlan = admissions.firstOrNull { adm ->
            isAdmissionActiveAndUnexpired(adm, now) && matchesPlan(adm, libraryId, plan)
        }
        if (activeSamePlan != null) {
            return PlanApplyEligibility.AlreadyActive(activeSamePlan)
        }

        val pendingSamePlan = admissions.firstOrNull { adm ->
            (adm.parsedStatus == com.example.data.model.AdmissionStatus.PENDING_PAYMENT ||
                adm.parsedStatus == com.example.data.model.AdmissionStatus.PENDING_VERIFICATION) &&
                matchesPlan(adm, libraryId, plan)
        }
        if (pendingSamePlan != null) {
            return PlanApplyEligibility.AlreadyPending(pendingSamePlan)
        }

        val activeOtherPlan = admissions.firstOrNull { adm ->
            isAdmissionActiveAndUnexpired(adm, now) && !matchesPlan(adm, libraryId, plan)
        }
        if (activeOtherPlan != null) {
            return PlanApplyEligibility.UpgradeAvailable(activeOtherPlan)
        }

        return PlanApplyEligibility.CanApply
    }

    data class StackedPlanDates(
        val startDate: Date,
        val expiryDate: Date,
        val stackedAfterExistingExpiry: Boolean
    )

    fun belongsToSameStudent(
        a: com.example.data.model.Admission,
        b: com.example.data.model.Admission
    ): Boolean {
        if (a.studentId.isNotBlank() && b.studentId.isNotBlank() &&
            !a.studentId.startsWith("walkin_") && !b.studentId.startsWith("walkin_") &&
            a.studentId == b.studentId
        ) {
            return true
        }
        val emailA = TextFormatHelper.normalizeEmail(a.studentEmail)
        val emailB = TextFormatHelper.normalizeEmail(b.studentEmail)
        if (emailA.isNotBlank() && emailA == emailB) return true

        val mobileA = a.studentMobile.filter { it.isDigit() }
        val mobileB = b.studentMobile.filter { it.isDigit() }
        return mobileA.length >= 10 && mobileA == mobileB
    }

    /**
     * Computes exact Start & Expiry dates when activating or upgrading a student's library plan.
     * If the student already has an active unexpired plan at the same library (e.g., 1-Month plan
     * upgrading to a 3-Month plan), the new plan's timing starts immediately AFTER the existing
     * plan's expiry date so no paid days are ever lost.
     */
    fun calculateStackedActivationDates(
        existingLibraryAdmissions: List<com.example.data.model.Admission>,
        targetAdmission: com.example.data.model.Admission,
        now: Date = Date()
    ): StackedPlanDates {
        val days = targetAdmission.planDurationDays.coerceAtLeast(1L)
        val durationMs = days * 86_400_000L

        val otherActiveLatestExpiryMs = existingLibraryAdmissions
            .filter { adm ->
                adm.id != targetAdmission.id &&
                    adm.libraryId == targetAdmission.libraryId &&
                    belongsToSameStudent(adm, targetAdmission) &&
                    isAdmissionActiveAndUnexpired(adm, now)
            }
            .mapNotNull { it.expiryDate?.toDate()?.time }
            .maxOrNull() ?: 0L

        val ownExpiryMs = targetAdmission.expiryDate?.toDate()?.time ?: 0L
        val latestActiveExpiryMs = maxOf(otherActiveLatestExpiryMs, ownExpiryMs)

        return if (latestActiveExpiryMs > now.time) {
            val stackedStart = Date(latestActiveExpiryMs)
            val stackedExpiry = Date(latestActiveExpiryMs + durationMs)
            StackedPlanDates(
                startDate = stackedStart,
                expiryDate = stackedExpiry,
                stackedAfterExistingExpiry = true
            )
        } else {
            StackedPlanDates(
                startDate = now,
                expiryDate = Date(now.time + durationMs),
                stackedAfterExistingExpiry = false
            )
        }
    }
}


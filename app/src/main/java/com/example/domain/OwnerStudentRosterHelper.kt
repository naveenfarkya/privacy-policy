package com.example.domain

import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Aggregated single-row representation of one unique student inside a Library Owner's roster,
 * combining all of their active, stacked/upcoming, pending, and expired plans so each student
 * appears ONCE in the list with smart Due/Expired evaluation.
 */
data class StudentRosterEntry(
    val key: String,
    val studentName: String,
    val studentMobile: String,
    val studentEmail: String,
    val studentDob: String,
    val isLinkedAccount: Boolean,
    val libraryId: String,
    val libraryName: String,
    val seatNote: String,
    val allAdmissions: List<Admission>,
    val activeUnexpiredAdmissions: List<Admission>,
    val pendingCashAdmissions: List<Admission>,
    val expiredAdmissions: List<Admission>,
    val primaryAdmission: Admission,
    val latestActiveExpiryDate: Date?,
    val latestKnownExpiryDate: Date?,
    val daysUntilLatestExpiry: Long?,
    val totalCashPaidInr: Long,
    val totalPendingCashInr: Long
) {
    val hasActiveUnexpiredPlan: Boolean get() = activeUnexpiredAdmissions.isNotEmpty()
    val hasPendingCash: Boolean get() = pendingCashAdmissions.isNotEmpty()

    /**
     * A student is considered Expired ONLY when they have NO active unexpired plan left
     * (and no pending request), and at least one prior active/expired plan has ended.
     * If a Basic plan ended but they already have a stacked/upgraded plan active, they are NOT expired or due.
     */
    val isAllPlansExpired: Boolean
        get() = !hasActiveUnexpiredPlan && !hasPendingCash && expiredAdmissions.isNotEmpty()

    /**
     * Cash Due = either an unpaid pending cash request exists OR all of the student's plans have expired.
     */
    val isCashDue: Boolean get() = hasPendingCash || isAllPlansExpired

    /**
     * Active Paid = student has at least one active unexpired plan and no pending unpaid cash request.
     */
    val isActivePaid: Boolean get() = hasActiveUnexpiredPlan && !hasPendingCash

    /**
     * Expiring Soon = student currently has an active unexpired plan whose latest overall expiry
     * is within the next 7 days (0..7 days left).
     */
    val isExpiringSoon: Boolean
        get() = hasActiveUnexpiredPlan &&
            daysUntilLatestExpiry != null &&
            daysUntilLatestExpiry in 0L..ExpiryReminderHelper.REMINDER_WINDOW_DAYS

    val distinctPlanNames: Set<String>
        get() = allAdmissions.map { it.planName.trim() }.filter { it.isNotBlank() }.toSet()

    val statusLabel: String
        get() = when {
            hasPendingCash -> "Cash Due"
            isAllPlansExpired -> "Expired"
            isExpiringSoon && daysUntilLatestExpiry == 0L -> "Expires Today"
            isExpiringSoon -> "Expiring ${daysUntilLatestExpiry}d"
            hasActiveUnexpiredPlan -> "Active Paid"
            else -> primaryAdmission.parsedStatus.label
        }

    fun matchesSearch(query: String): Boolean {
        val q = query.trim()
        if (q.isBlank()) return true
        return studentName.contains(q, ignoreCase = true) ||
            studentMobile.contains(q, ignoreCase = true) ||
            studentEmail.contains(q, ignoreCase = true) ||
            seatNote.contains(q, ignoreCase = true)
    }

    fun matchesPlanFilter(planNameFilter: String): Boolean {
        val target = planNameFilter.trim()
        if (target.isBlank()) return true
        return allAdmissions.any { it.planName.trim().equals(target, ignoreCase = true) }
    }
}

object OwnerStudentRosterHelper {

    /**
     * Groups admissions belonging to the same student (by linked UID, normalized email, or 10-digit mobile)
     * into one deduplicated [StudentRosterEntry] per student.
     */
    fun buildRoster(
        admissions: List<Admission>,
        now: Date = Date()
    ): List<StudentRosterEntry> {
        if (admissions.isEmpty()) return emptyList()

        // Connected-components grouping using belongsToSameStudent so walk-in + linked records always merge cleanly
        val groups = mutableListOf<MutableList<Admission>>()
        admissions.forEach { adm ->
            val matchingGroupIndices = groups.indices.filter { idx ->
                groups[idx].any { existing ->
                    existing.libraryId == adm.libraryId &&
                        StudentPlanEligibilityHelper.belongsToSameStudent(existing, adm)
                }
            }
            when {
                matchingGroupIndices.isEmpty() -> groups.add(mutableListOf(adm))
                matchingGroupIndices.size == 1 -> groups[matchingGroupIndices.first()].add(adm)
                else -> {
                    val primaryIdx = matchingGroupIndices.first()
                    groups[primaryIdx].add(adm)
                    matchingGroupIndices.drop(1).sortedDescending().forEach { mergeIdx ->
                        groups[primaryIdx].addAll(groups.removeAt(mergeIdx))
                    }
                }
            }
        }

        return groups.map { rawList ->
            val sortedPlans = rawList.sortedWith(
                compareByDescending<Admission> { it.expiryDate?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            val activeUnexpired = sortedPlans.filter { adm ->
                StudentPlanEligibilityHelper.isAdmissionActiveAndUnexpired(adm, now)
            }
            val pendingCash = sortedPlans.filter { adm ->
                adm.parsedStatus == AdmissionStatus.PENDING_PAYMENT ||
                    adm.parsedStatus == AdmissionStatus.PENDING_VERIFICATION
            }
            val expired = sortedPlans.filter { adm ->
                adm.parsedStatus == AdmissionStatus.EXPIRED ||
                    (adm.parsedStatus == AdmissionStatus.ACTIVE &&
                        !StudentPlanEligibilityHelper.isAdmissionActiveAndUnexpired(adm, now))
            }

            // Pick the best representative admission for summary display & quick actions
            val primary = pendingCash.firstOrNull()
                ?: activeUnexpired.maxByOrNull { it.expiryDate?.seconds ?: 0L }
                ?: expired.firstOrNull()
                ?: sortedPlans.first()

            val bestLinked = sortedPlans.firstOrNull { !it.studentId.startsWith("walkin_") && it.studentId.isNotBlank() }
            val latestActiveExpiry = activeUnexpired
                .mapNotNull { (it.nextFeeDueDate ?: it.expiryDate)?.toDate() }
                .maxByOrNull { it.time }
            val latestKnownExpiry = latestActiveExpiry
                ?: sortedPlans.mapNotNull { (it.nextFeeDueDate ?: it.expiryDate)?.toDate() }.maxByOrNull { it.time }

            val daysUntilLatest = ExpiryReminderHelper.daysUntilExpiry(latestActiveExpiry ?: latestKnownExpiry, now)

            val bestName = sortedPlans.firstNotNullOfOrNull { it.studentName.trim().takeIf { n -> n.isNotBlank() } } ?: "Student"
            val bestMobile = sortedPlans.firstNotNullOfOrNull { it.studentMobile.trim().takeIf { m -> m.isNotBlank() } } ?: ""
            val bestEmail = sortedPlans.firstNotNullOfOrNull { it.studentEmail.trim().takeIf { e -> e.isNotBlank() } } ?: ""
            val bestDob = sortedPlans.firstNotNullOfOrNull { it.studentDob.trim().takeIf { d -> d.isNotBlank() } } ?: ""
            val bestNote = sortedPlans.firstNotNullOfOrNull {
                val n = it.adminNote.trim()
                n.takeIf { s ->
                    s.isNotBlank() &&
                        !s.equals("Added by Owner • Cash Paid", ignoreCase = true) &&
                        !s.equals("Added by Owner • Cash Due", ignoreCase = true) &&
                        !s.equals("Cash collected at library counter", ignoreCase = true)
                }
            } ?: ""

            val stableKey = bestLinked?.studentId?.takeIf { it.isNotBlank() }
                ?: TextFormatHelper.normalizeEmail(bestEmail).takeIf { it.isNotBlank() }
                ?: bestMobile.filter { it.isDigit() }.takeIf { it.length >= 10 }
                ?: primary.id

            StudentRosterEntry(
                key = "${primary.libraryId}_$stableKey",
                studentName = bestName,
                studentMobile = bestMobile,
                studentEmail = bestEmail,
                studentDob = bestDob,
                isLinkedAccount = bestLinked != null,
                libraryId = primary.libraryId,
                libraryName = primary.libraryName,
                seatNote = bestNote,
                allAdmissions = sortedPlans,
                activeUnexpiredAdmissions = activeUnexpired,
                pendingCashAdmissions = pendingCash,
                expiredAdmissions = expired,
                primaryAdmission = primary,
                latestActiveExpiryDate = latestActiveExpiry,
                latestKnownExpiryDate = latestKnownExpiry,
                daysUntilLatestExpiry = daysUntilLatest,
                totalCashPaidInr = sortedPlans.filter { it.paymentProcessed }.sumOf { it.finalPayableAmount },
                totalPendingCashInr = pendingCash.sumOf { it.finalPayableAmount }
            )
        }.sortedWith(
            compareByDescending<StudentRosterEntry> { it.hasPendingCash }
                .thenByDescending { it.isAllPlansExpired }
                .thenByDescending { it.isExpiringSoon }
                .thenBy { it.studentName.lowercase(Locale.getDefault()) }
        )
    }

    /**
     * Counts unique students currently occupying an active unexpired seat at [libraryId].
     */
    fun countUniqueActiveStudents(
        admissions: List<Admission>,
        libraryId: String = "",
        now: Date = Date()
    ): Long {
        val scoped = if (libraryId.isBlank()) admissions else admissions.filter { it.libraryId == libraryId }
        return buildRoster(scoped, now).count { it.hasActiveUnexpiredPlan }.toLong()
    }

    fun calculateRemainingSeats(
        totalSeats: Long,
        admissions: List<Admission>,
        libraryId: String = "",
        now: Date = Date()
    ): Long {
        if (totalSeats <= 0L) return 0L
        val occupied = countUniqueActiveStudents(admissions, libraryId, now)
        return (totalSeats - occupied).coerceAtLeast(0L)
    }

    /**
     * Checks whether a student (by email or mobile) already holds an active seat in this library,
     * so renewals/upgrades are allowed even when seats are at 100% capacity.
     */
    fun isAlreadyActiveStudent(
        admissions: List<Admission>,
        libraryId: String,
        studentEmail: String,
        studentMobile: String,
        now: Date = Date()
    ): Boolean {
        val probe = Admission(
            id = "__probe__",
            libraryId = libraryId,
            studentEmail = studentEmail,
            studentMobile = studentMobile
        )
        return admissions.any { adm ->
            adm.libraryId == libraryId &&
                StudentPlanEligibilityHelper.belongsToSameStudent(adm, probe) &&
                StudentPlanEligibilityHelper.isAdmissionActiveAndUnexpired(adm, now)
        }
    }

    /**
     * Returns true when remaining seats are low (1..5 seats or <= 15% of total seats) to show
     * a "Hurry Up!" urgency badge for students exploring libraries.
     */
    fun isLowSeatUrgency(totalSeats: Long, availableSeats: Long): Boolean {
        if (totalSeats <= 0L || availableSeats <= 0L) return false
        val pctThreshold = ((totalSeats * 15L) / 100L).coerceAtLeast(5L)
        return availableSeats <= pctThreshold
    }

    /**
     * Builds an Excel / Google Sheets compatible CSV export of all students along with their plans.
     */
    fun generateStudentsCsv(
        entries: List<StudentRosterEntry>,
        libraryName: String
    ): String {
        val fmt = SimpleDateFormat("dd-MMM-yyyy", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine(
            listOf(
                "Library",
                "Student Name",
                "Mobile",
                "Email",
                "Date of Birth",
                "App Linked",
                "Current Status",
                "Current / Latest Plan",
                "Active Until",
                "Total Plans Count",
                "All Plans History",
                "Total Cash Paid (INR)",
                "Pending Cash (INR)",
                "Seat / Note"
            ).joinToString(",") { escapeCsv(it) }
        )

        entries.forEach { entry ->
            val currentPlan = entry.activeUnexpiredAdmissions.firstOrNull()?.planName
                ?: entry.primaryAdmission.planName
            val validUntil = entry.latestKnownExpiryDate?.let { fmt.format(it) } ?: "N/A"
            val plansHistory = entry.allAdmissions.joinToString(" | ") { adm ->
                val start = adm.startDate?.toDate()?.let { fmt.format(it) } ?: "-"
                val end = adm.expiryDate?.toDate()?.let { fmt.format(it) } ?: "-"
                "${adm.planName} (${adm.parsedStatus.label}, ₹${adm.finalPayableAmount}, $start to $end)"
            }
            sb.appendLine(
                listOf(
                    libraryName.ifBlank { entry.libraryName },
                    entry.studentName,
                    entry.studentMobile,
                    entry.studentEmail,
                    entry.studentDob,
                    if (entry.isLinkedAccount) "Yes" else "No",
                    entry.statusLabel,
                    currentPlan,
                    validUntil,
                    entry.allAdmissions.size.toString(),
                    plansHistory,
                    entry.totalCashPaidInr.toString(),
                    entry.totalPendingCashInr.toString(),
                    entry.seatNote
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}

package com.example.domain

import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.Library
import com.example.data.model.OwnerSubscription
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified Admin Student row that merges BOTH registered app STUDENT accounts
 * AND Library-Owner-added walk-in students (who may not have signed in yet),
 * deduplicated cleanly so Admin's Total Students count, per-library counts,
 * Library Filter, and CSV exports are 100% accurate.
 */
data class AdminUnifiedStudentRow(
    val key: String,
    val fullName: String,
    val mobileNumber: String,
    val email: String,
    val dateOfBirth: String,
    val cityState: String,
    val accountStatusLabel: String,
    val registeredUser: UserProfile?,
    val admissions: List<Admission>,
    val libraryIds: Set<String>,
    val libraryNames: List<String>,
    val activePlansCount: Int,
    val latestPlanName: String,
    val latestExpiryDate: Date?,
    val isWalkInOnly: Boolean
)

object AdminDirectoryHelper {

    fun buildUnifiedStudents(
        users: List<UserProfile>,
        admissions: List<Admission>,
        nowMs: Long = System.currentTimeMillis()
    ): List<AdminUnifiedStudentRow> {
        val registeredStudents = users.filter { it.parsedRole == UserRole.STUDENT }
        val admsByStudentId = admissions.groupBy { it.studentId }
        val matchedAdmissionIds = mutableSetOf<String>()
        val result = mutableListOf<AdminUnifiedStudentRow>()

        // 1. Registered STUDENT users + all their admissions (matched by UID, email, or mobile)
        registeredStudents.forEach { user ->
            val cleanEmail = user.email.trim().lowercase(Locale.ROOT)
            val cleanPhone = user.mobileNumber.filter { it.isDigit() }.takeLast(10)
            val linked = admissions.filter { adm ->
                adm.studentId == user.uid ||
                    (cleanEmail.isNotBlank() && adm.studentEmail.trim().lowercase(Locale.ROOT) == cleanEmail) ||
                    (cleanPhone.length == 10 && adm.studentMobile.filter { it.isDigit() }.takeLast(10) == cleanPhone)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            linked.forEach { matchedAdmissionIds.add(it.id) }

            val activeCount = linked.count { isAdmissionCurrentlyActive(it, nowMs) }
            val latestAdm = linked.firstOrNull()
            val libIds = linked.mapNotNull { it.libraryId.takeIf { id -> id.isNotBlank() } }.toSet()
            val libNames = linked.mapNotNull { it.libraryName.takeIf { n -> n.isNotBlank() } }.distinct()

            result.add(
                AdminUnifiedStudentRow(
                    key = "user_${user.uid}",
                    fullName = user.fullName.ifBlank { latestAdm?.studentName ?: "Student" },
                    mobileNumber = user.mobileNumber.ifBlank { latestAdm?.studentMobile ?: "" },
                    email = user.email.ifBlank { latestAdm?.studentEmail ?: "" },
                    dateOfBirth = user.dateOfBirth.ifBlank { latestAdm?.studentDob ?: "" },
                    cityState = listOf(user.city, user.district, user.state).filter { it.isNotBlank() }.joinToString(", "),
                    accountStatusLabel = user.parsedStatus.label,
                    registeredUser = user,
                    admissions = linked,
                    libraryIds = libIds,
                    libraryNames = libNames,
                    activePlansCount = activeCount,
                    latestPlanName = latestAdm?.planName ?: "",
                    latestExpiryDate = linked.mapNotNull { it.expiryDate?.toDate() }.maxOrNull(),
                    isWalkInOnly = false
                )
            )
        }

        // 2. Remaining unmatched admissions (walk-in students added by Library Owners before app login)
        val remaining = admissions.filter { it.id !in matchedAdmissionIds }
        val groupedWalkIns = remaining.groupBy { adm ->
            val phone = adm.studentMobile.filter { it.isDigit() }.takeLast(10)
            val email = adm.studentEmail.trim().lowercase(Locale.ROOT)
            when {
                phone.length == 10 -> "p:$phone"
                email.isNotBlank() -> "e:$email"
                adm.studentId.isNotBlank() -> "id:${adm.studentId}"
                else -> "a:${adm.id}"
            }
        }

        groupedWalkIns.forEach { (groupKey, groupAdms) ->
            val sorted = groupAdms.sortedByDescending { it.createdAt?.seconds ?: 0L }
            val latest = sorted.first()
            val activeCount = sorted.count { isAdmissionCurrentlyActive(it, nowMs) }
            val libIds = sorted.mapNotNull { it.libraryId.takeIf { id -> id.isNotBlank() } }.toSet()
            val libNames = sorted.mapNotNull { it.libraryName.takeIf { n -> n.isNotBlank() } }.distinct()
            result.add(
                AdminUnifiedStudentRow(
                    key = "walkin_$groupKey",
                    fullName = latest.studentName.ifBlank { "Student" },
                    mobileNumber = latest.studentMobile,
                    email = latest.studentEmail,
                    dateOfBirth = latest.studentDob,
                    cityState = "",
                    accountStatusLabel = if (activeCount > 0) "Active (Walk-In)" else latest.parsedStatus.label,
                    registeredUser = null,
                    admissions = sorted,
                    libraryIds = libIds,
                    libraryNames = libNames,
                    activePlansCount = activeCount,
                    latestPlanName = latest.planName,
                    latestExpiryDate = sorted.mapNotNull { it.expiryDate?.toDate() }.maxOrNull(),
                    isWalkInOnly = true
                )
            )
        }

        return result.sortedWith(
            compareByDescending<AdminUnifiedStudentRow> { it.activePlansCount > 0 }
                .thenBy { it.fullName.lowercase(Locale.ROOT) }
        )
    }

    /**
     * Returns map of libraryId -> unique student count across registered + walk-in students.
     */
    fun countStudentsByLibrary(unifiedStudents: List<AdminUnifiedStudentRow>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        unifiedStudents.forEach { row ->
            row.libraryIds.forEach { libId ->
                counts[libId] = (counts[libId] ?: 0) + 1
            }
        }
        return counts
    }

    fun generateAdminLibrariesCsv(
        libraries: List<Library>,
        unifiedStudents: List<AdminUnifiedStudentRow>,
        subscriptions: List<OwnerSubscription>,
        users: List<UserProfile>
    ): String {
        val countsByLib = countStudentsByLibrary(unifiedStudents)
        val subsByOwner = subscriptions.associateBy { it.ownerId }
        val usersByUid = users.associateBy { it.uid }
        val fmt = SimpleDateFormat("dd-MMM-yyyy", Locale.ENGLISH)

        val sb = StringBuilder()
        sb.appendLine(
            "Library Name,Owner Name,Owner Mobile,Owner Email,City,District,State,Pincode,Status,Total Seats,Available Seats,Enrolled Students,Software Plan,Plan Status,Plan Valid Until"
        )
        libraries.sortedBy { it.libraryName.lowercase(Locale.ROOT) }.forEach { lib ->
            val sub = subsByOwner[lib.ownerId]
            val ownerUser = usersByUid[lib.ownerId]
            val validUntil = (sub?.subscriptionEndDate ?: sub?.trialEndDate)?.toDate()?.let { fmt.format(it) } ?: "-"
            val planStatus = when {
                sub == null -> "Not Started"
                sub.isPanelUnlocked() -> "LIVE (${sub.daysRemaining()}d left)"
                else -> "EXPIRED / LOCKED"
            }
            val row = listOf(
                lib.libraryName,
                lib.ownerName,
                lib.contactNumber.ifBlank { ownerUser?.mobileNumber.orEmpty() },
                ownerUser?.email.orEmpty(),
                lib.city,
                lib.district,
                lib.state,
                lib.pincode,
                lib.parsedApprovalStatus.label,
                lib.totalSeats.toString(),
                lib.availableSeats.toString(),
                (countsByLib[lib.id] ?: 0).toString(),
                sub?.displayPlanName() ?: "Not Started",
                planStatus,
                validUntil
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun generateAdminStudentsCsv(
        unifiedStudents: List<AdminUnifiedStudentRow>
    ): String {
        val fmt = SimpleDateFormat("dd-MMM-yyyy", Locale.ENGLISH)
        val sb = StringBuilder()
        sb.appendLine(
            "Student Name,Mobile,Email,DOB,Account Type,Status,Libraries Joined,Latest Plan,Active Plans Count,Valid Until,Total Admissions"
        )
        unifiedStudents.forEach { student ->
            val expiry = student.latestExpiryDate?.let { fmt.format(it) } ?: "-"
            val row = listOf(
                student.fullName,
                student.mobileNumber,
                student.email,
                student.dateOfBirth,
                if (student.isWalkInOnly) "Walk-In (Owner Added)" else "App Registered",
                student.accountStatusLabel,
                student.libraryNames.joinToString(" | ").ifBlank { "Not Enrolled Yet" },
                student.latestPlanName.ifBlank { "-" },
                student.activePlansCount.toString(),
                expiry,
                student.admissions.size.toString()
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun isAdmissionCurrentlyActive(adm: Admission, nowMs: Long): Boolean {
        if (adm.parsedStatus != AdmissionStatus.ACTIVE && adm.parsedStatus != AdmissionStatus.APPROVED) return false
        val exp = adm.expiryDate?.toDate()?.time
        return exp == null || exp > nowMs
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}

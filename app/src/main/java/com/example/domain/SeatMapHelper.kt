package com.example.domain

import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.StudentGender
import com.google.firebase.Timestamp
import java.util.Date

enum class SeatOccupancyStatus {
    AVAILABLE,
    OCCUPIED_MALE,
    OCCUPIED_FEMALE,
    OCCUPIED_OTHER
}

data class SeatCellState(
    val seatNumber: Int,
    val status: SeatOccupancyStatus,
    val occupantAdmissionId: String = "",
    val occupantStudentId: String = ""
) {
    val isAvailable: Boolean get() = status == SeatOccupancyStatus.AVAILABLE
    val label: String get() = "S$seatNumber"
}

data class SeatMapSummary(
    val totalSeats: Int,
    val availableCount: Int,
    val maleCount: Int,
    val femaleCount: Int,
    val otherCount: Int,
    val seats: List<SeatCellState>
) {
    val occupiedCount: Int get() = maleCount + femaleCount + otherCount
    fun firstAvailableSeatNumber(): Int? = seats.firstOrNull { it.isAvailable }?.seatNumber
}

/**
 * Pure domain helper for StudySpace's Bus/Flight-style Visual Seat Map.
 * Merges privacy-safe Firestore `seatSlots` (for Students & Owners) and live active admissions
 * (for Owner auto-syncing so expired/rejected students immediately release their seats back to Green).
 */
object SeatMapHelper {

    fun seatDocId(seatNumber: Int): String = "seat_$seatNumber"

    /**
     * Determines whether an admission currently holds a physical seat in the library.
     */
    fun isAdmissionHoldingSeat(admission: Admission, now: Date = Date()): Boolean {
        val status = admission.parsedStatus
        if (status == AdmissionStatus.REJECTED || status == AdmissionStatus.CANCELLED || status == AdmissionStatus.EXPIRED) {
            return false
        }
        val expiry = admission.expiryDate?.toDate()
        if (expiry != null && expiry.before(now)) {
            return false
        }
        return status == AdmissionStatus.ACTIVE ||
            status == AdmissionStatus.APPROVED ||
            status == AdmissionStatus.PENDING_VERIFICATION ||
            (status == AdmissionStatus.PENDING_PAYMENT && admission.seatNumber > 0L)
    }

    /**
     * Builds the full numbered seat map (`S1..S{totalSeats}`).
     * - When `ownerAdmissions` is empty (Student browsing view), relies on `seatSlots`.
     * - When `ownerAdmissions` is provided (Owner view), merges `seatSlots` + active admissions,
     *   auto-placing legacy active admissions that had `seatNumber == 0` into free seats deterministically.
     */
    fun buildSeatMap(
        totalSeats: Long,
        seatSlots: List<LibrarySeatSlot>,
        ownerAdmissions: List<Admission> = emptyList(),
        libraryId: String = "",
        now: Date = Date()
    ): SeatMapSummary {
        val maxSeatFromSlots = seatSlots.maxOfOrNull { it.seatNumber.toInt() } ?: 0
        val maxSeatFromAdmissions = ownerAdmissions.maxOfOrNull { it.seatNumber.toInt() } ?: 0
        val resolvedTotal = maxOf(totalSeats.toInt(), maxSeatFromSlots, maxSeatFromAdmissions).coerceIn(0, 5000)
        if (resolvedTotal <= 0) {
            return SeatMapSummary(0, 0, 0, 0, 0, emptyList())
        }

        val occupiedBySeat = mutableMapOf<Int, SeatCellState>()

        // 1. Place explicit seatSlots first (works for Student Explore & Checkout)
        seatSlots.forEach { slot ->
            val seatNo = slot.seatNumber.toInt()
            if (seatNo in 1..resolvedTotal) {
                occupiedBySeat[seatNo] = SeatCellState(
                    seatNumber = seatNo,
                    status = genderToStatus(slot.parsedGender),
                    occupantAdmissionId = slot.admissionId,
                    occupantStudentId = slot.studentId
                )
            }
        }

        // 2. If Owner's admissions are supplied, overlay active admissions so Owner sees exact live occupancy
        if (ownerAdmissions.isNotEmpty()) {
            val activeAdmissions = ownerAdmissions.filter { adm ->
                (libraryId.isBlank() || adm.libraryId == libraryId) && isAdmissionHoldingSeat(adm, now)
            }.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }

            // Explicit seatNumber admissions first
            val alreadySeatedStudents = mutableSetOf<String>()
            activeAdmissions.filter { it.seatNumber in 1L..resolvedTotal.toLong() }.forEach { adm ->
                val seatNo = adm.seatNumber.toInt()
                val studentKey = adm.studentId.ifBlank { adm.studentMobile.ifBlank { adm.id } }
                alreadySeatedStudents.add(studentKey)
                occupiedBySeat[seatNo] = SeatCellState(
                    seatNumber = seatNo,
                    status = genderToStatus(adm.parsedGender ?: StudentGender.MALE),
                    occupantAdmissionId = adm.id,
                    occupantStudentId = adm.studentId
                )
            }

            // Legacy active admissions without explicit seatNumber get next available seat
            var cursor = 1
            activeAdmissions.filter { it.seatNumber <= 0L }.forEach { adm ->
                val studentKey = adm.studentId.ifBlank { adm.studentMobile.ifBlank { adm.id } }
                if (alreadySeatedStudents.contains(studentKey)) return@forEach
                while (cursor <= resolvedTotal && occupiedBySeat.containsKey(cursor)) {
                    cursor++
                }
                if (cursor <= resolvedTotal) {
                    alreadySeatedStudents.add(studentKey)
                    occupiedBySeat[cursor] = SeatCellState(
                        seatNumber = cursor,
                        status = genderToStatus(adm.parsedGender ?: StudentGender.MALE),
                        occupantAdmissionId = adm.id,
                        occupantStudentId = adm.studentId
                    )
                    cursor++
                }
            }
        }

        val cells = (1..resolvedTotal).map { seatNo ->
            occupiedBySeat[seatNo] ?: SeatCellState(
                seatNumber = seatNo,
                status = SeatOccupancyStatus.AVAILABLE
            )
        }

        return SeatMapSummary(
            totalSeats = resolvedTotal,
            availableCount = cells.count { it.status == SeatOccupancyStatus.AVAILABLE },
            maleCount = cells.count { it.status == SeatOccupancyStatus.OCCUPIED_MALE },
            femaleCount = cells.count { it.status == SeatOccupancyStatus.OCCUPIED_FEMALE },
            otherCount = cells.count { it.status == SeatOccupancyStatus.OCCUPIED_OTHER },
            seats = cells
        )
    }

    /**
     * Computes the exact desired `seatSlots` map for a Library Owner so Firestore stays cleanly synced:
     * active admissions occupy their seats (with gender), and expired/rejected/deleted admissions are freed.
     */
    fun computeDesiredSeatSlots(
        totalSeats: Long,
        admissions: List<Admission>,
        libraryId: String,
        ownerId: String,
        now: Date = Date()
    ): Map<String, LibrarySeatSlot> {
        if (libraryId.isBlank() || ownerId.isBlank() || totalSeats <= 0L) return emptyMap()
        val summary = buildSeatMap(
            totalSeats = totalSeats,
            seatSlots = emptyList(),
            ownerAdmissions = admissions,
            libraryId = libraryId,
            now = now
        )
        val result = linkedMapOf<String, LibrarySeatSlot>()
        summary.seats.filter { !it.isAvailable && it.occupantAdmissionId.isNotBlank() }.forEach { cell ->
            val gender = when (cell.status) {
                SeatOccupancyStatus.OCCUPIED_FEMALE -> StudentGender.FEMALE.name
                SeatOccupancyStatus.OCCUPIED_OTHER -> StudentGender.OTHER.name
                else -> StudentGender.MALE.name
            }
            val docId = seatDocId(cell.seatNumber)
            result[docId] = LibrarySeatSlot(
                id = docId,
                libraryId = libraryId,
                ownerId = ownerId,
                seatNumber = cell.seatNumber.toLong(),
                gender = gender,
                studentId = cell.occupantStudentId.ifBlank { "walkin_${cell.occupantAdmissionId}" },
                admissionId = cell.occupantAdmissionId,
                updatedAt = Timestamp.now()
            )
        }
        return result
    }

    private fun genderToStatus(gender: StudentGender): SeatOccupancyStatus = when (gender) {
        StudentGender.FEMALE -> SeatOccupancyStatus.OCCUPIED_FEMALE
        StudentGender.OTHER -> SeatOccupancyStatus.OCCUPIED_OTHER
        StudentGender.MALE -> SeatOccupancyStatus.OCCUPIED_MALE
    }
}

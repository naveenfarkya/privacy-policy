package com.example.ui.owner

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.Library
import com.example.data.model.LibraryPlan
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlanDurationType
import com.example.data.model.StudentGender
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.BirthdayHelper
import com.example.domain.ExpiryReminderHelper
import com.example.domain.OwnerStudentRosterHelper
import com.example.domain.SeatMapHelper
import com.example.domain.StudentPlanEligibilityHelper
import com.example.domain.StudentRosterEntry
import com.example.domain.TextFormatHelper
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DobDatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GenderSelectionRow
import com.example.ui.components.KeyValueRow
import com.example.ui.components.LibrarySeatMapGrid
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PendingWhatsAppMessage
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableDropdownField
import com.example.ui.components.StateAndDistrictPicker
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.WhatsAppConfirmDialog
import com.example.ui.components.WhatsAppRemindButton
import com.example.ui.components.formatDateShort
import com.example.ui.i18n.LanguageSettingCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OwnerStudentFilter { ALL, CASH_DUE, PAID_ACTIVE, EXPIRING_SOON, EXPIRED, REFERRALS }

@Composable
fun OwnerAdmissionsTab(
    library: Library?,
    plans: List<LibraryPlan>,
    admissions: List<Admission>,
    seatSlots: List<LibrarySeatSlot> = emptyList(),
    busy: Boolean,
    onAddWalkInStudent: (
        studentName: String,
        studentMobile: String,
        studentEmail: String,
        studentGender: String,
        studentDob: String,
        seatNumber: Long,
        planName: String,
        planId: String,
        durationType: String,
        durationDays: Long,
        feeAmount: Long,
        cashPaidNow: Boolean,
        note: String,
        onDone: () -> Unit
    ) -> Unit,
    onCollectCashAndActivate: (Admission) -> Unit,
    onRejectRequest: (Admission, String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onMarkReferralRewardGiven: (Admission, String) -> Unit = { _, _ -> },
    onSendFeeReminder: (Admission) -> Unit = {},
    onSendBirthdayWish: (Admission) -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var filter by remember { mutableStateOf(OwnerStudentFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlanFilter by remember { mutableStateOf("") }
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showSeatMapDialog by remember { mutableStateOf(false) }
    var viewingStudentKey by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    var pendingWhatsApp by remember { mutableStateOf<PendingWhatsAppMessage?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )
    WhatsAppConfirmDialog(
        pending = pendingWhatsApp,
        onDismiss = { pendingWhatsApp = null }
    )

    // Deduplicated roster: one entry per unique student regardless of how many plans they purchased
    val roster = remember(admissions) {
        OwnerStudentRosterHelper.buildRoster(admissions)
    }

    val totalSeats = (library?.totalSeats ?: 0L).coerceAtLeast(0L)
    val activeUniqueSeats = remember(roster) { roster.count { it.hasActiveUnexpiredPlan }.toLong() }
    val remainingSeats = remember(totalSeats, activeUniqueSeats) {
        if (totalSeats > 0L) (totalSeats - activeUniqueSeats).coerceAtLeast(0L) else -1L
    }

    // Distinct plans available for Plan-Wise filtering
    val planFilterNames = remember(plans, roster) {
        (plans.map { it.planName.trim() } + roster.flatMap { it.distinctPlanNames })
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.getDefault()) }
            .sorted()
    }

    // Status bucket lists (with Smart Due/Expired logic: a student with an active stacked plan is NEVER due/expired!)
    val dueRoster = remember(roster) { roster.filter { it.isCashDue } }
    val activePaidRoster = remember(roster) { roster.filter { it.isActivePaid } }
    val expiringSoonRoster = remember(roster) { roster.filter { it.isExpiringSoon } }
    val expiredRoster = remember(roster) { roster.filter { it.isAllPlansExpired } }
    val referredAdmissions = remember(admissions) { admissions.filter { it.isReferredByStudent } }

    val statusFiltered = when (filter) {
        OwnerStudentFilter.ALL -> roster
        OwnerStudentFilter.CASH_DUE -> dueRoster
        OwnerStudentFilter.PAID_ACTIVE -> activePaidRoster
        OwnerStudentFilter.EXPIRING_SOON -> expiringSoonRoster
        OwnerStudentFilter.EXPIRED -> expiredRoster
        OwnerStudentFilter.REFERRALS -> roster.filter { entry -> entry.allAdmissions.any { it.isReferredByStudent } }
    }

    val visibleRoster = remember(statusFiltered, searchQuery, selectedPlanFilter) {
        statusFiltered.filter { entry ->
            entry.matchesSearch(searchQuery) && entry.matchesPlanFilter(selectedPlanFilter)
        }
    }

    // Zero-permission SAF CSV export launcher (Play Policy compliant)
    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csvData = OwnerStudentRosterHelper.generateStudentsCsv(
                    entries = visibleRoster.ifEmpty { roster },
                    libraryName = library?.libraryName.orEmpty()
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csvData.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(
                    context,
                    "Student data (${(visibleRoster.ifEmpty { roster }).size} students) downloaded as CSV!",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure {
                Toast.makeText(context, "Could not save CSV file. Please try again.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Full Student Details Dialog (live-updated from roster by student key)
    val selectedStudentEntry = remember(viewingStudentKey, roster) {
        viewingStudentKey?.let { key -> roster.firstOrNull { it.key == key } }
    }
    if (selectedStudentEntry != null) {
        OwnerStudentDetailDialog(
            entry = selectedStudentEntry,
            busy = busy,
            onDismiss = { viewingStudentKey = null },
            onCollectCashAndActivate = { adm ->
                pendingConfirm = PendingConfirmation(
                    title = "Collect Cash & Activate?",
                    message = "Confirm you received ${AccountingEngine.formatInr(adm.finalPayableAmount)} cash from ${selectedStudentEntry.studentName} and activate ${adm.planName}?",
                    onConfirm = { onCollectCashAndActivate(adm) }
                )
            },
            onRenewPlan = { adm ->
                pendingConfirm = PendingConfirmation(
                    title = "Renew Student Plan?",
                    message = "Confirm cash receipt of ${AccountingEngine.formatInr(adm.finalPayableAmount)} from ${selectedStudentEntry.studentName} and extend ${adm.planName} by ${adm.planDurationDays} days?",
                    onConfirm = { onCollectCashAndActivate(adm) }
                )
            },
            onDeclinePlan = { adm ->
                pendingConfirm = PendingConfirmation(
                    title = "Decline Plan Request?",
                    message = "Decline ${selectedStudentEntry.studentName}'s ${adm.planName} request?",
                    isDestructive = true,
                    onConfirm = { onRejectRequest(adm, "Declined by Library Owner") }
                )
            },
            onDeletePlan = { adm ->
                pendingConfirm = PendingConfirmation(
                    title = "Remove Plan Record?",
                    message = "Permanently remove ${adm.planName} record for ${selectedStudentEntry.studentName}?",
                    isDestructive = true,
                    onConfirm = {
                        onDeleteRecord(adm.id)
                        if (selectedStudentEntry.allAdmissions.size <= 1) {
                            viewingStudentKey = null
                        }
                    }
                )
            },
            onWhatsAppRemind = { adm ->
                val expTs = adm.nextFeeDueDate ?: adm.expiryDate
                val daysLeft = ExpiryReminderHelper.daysUntilExpiry(expTs?.toDate())
                val expiryLabel = formatDateShort(expTs)
                pendingWhatsApp = PendingWhatsAppMessage(
                    recipientName = selectedStudentEntry.studentName,
                    phoneNumber = selectedStudentEntry.studentMobile,
                    title = "Send WhatsApp Plan Reminder?",
                    message = ExpiryReminderHelper.buildStudentExpiryMessage(
                        studentName = selectedStudentEntry.studentName,
                        libraryName = selectedStudentEntry.libraryName,
                        planName = adm.planName,
                        feeAmountInr = adm.finalPayableAmount,
                        expiryDateLabel = expiryLabel,
                        daysLeft = if (adm.parsedStatus == AdmissionStatus.PENDING_PAYMENT) null else daysLeft
                    ),
                    onAlsoNotifyInApp = { onSendFeeReminder(adm) }
                )
            },
            onWhatsAppLoginInvite = {
                val adm = selectedStudentEntry.primaryAdmission
                val shareText = com.example.domain.LibraryReferralManager.buildStudentLoginInviteMessage(
                    studentName = selectedStudentEntry.studentName,
                    libraryName = selectedStudentEntry.libraryName,
                    libraryId = adm.libraryId.ifBlank { library?.id.orEmpty() },
                    planName = adm.planName,
                    studentEmail = selectedStudentEntry.studentEmail
                )
                pendingWhatsApp = PendingWhatsAppMessage(
                    recipientName = selectedStudentEntry.studentName,
                    phoneNumber = selectedStudentEntry.studentMobile,
                    title = "Send Login Invite on WhatsApp?",
                    message = shareText
                )
            },
            onWhatsAppBirthday = {
                val adm = selectedStudentEntry.primaryAdmission
                val wish = "Happy Birthday ${selectedStudentEntry.studentName}! Wishing you great focus and exam success from ${selectedStudentEntry.libraryName} (via StudySpace)!"
                pendingWhatsApp = PendingWhatsAppMessage(
                    recipientName = selectedStudentEntry.studentName,
                    phoneNumber = selectedStudentEntry.studentMobile,
                    title = "Send Birthday Wish on WhatsApp?",
                    message = wish,
                    onAlsoNotifyInApp = { onSendBirthdayWish(adm) }
                )
            }
        )
    }

    if (showSeatMapDialog && library != null) {
        val ownerSeatSummary = remember(library.totalSeats, seatSlots, admissions, library.id) {
            SeatMapHelper.buildSeatMap(
                totalSeats = library.totalSeats,
                seatSlots = seatSlots,
                ownerAdmissions = admissions,
                libraryId = library.id
            )
        }
        AlertDialog(
            onDismissRequest = { showSeatMapDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EventSeat, contentDescription = null, tint = IndigoPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Live Library Seat Map", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                ) {
                    item {
                        LibrarySeatMapGrid(
                            summary = ownerSeatSummary,
                            selectable = false,
                            initialVisibleSeats = 32
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSeatMapDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAddStudentDialog && library != null) {
        AddWalkInStudentDialog(
            library = library,
            plans = plans,
            existingAdmissions = admissions,
            seatSlots = seatSlots,
            remainingSeats = remainingSeats,
            busy = busy,
            onDismiss = { showAddStudentDialog = false },
            onSave = { name, mobile, email, gender, dob, seatNumber, planName, planId, durType, durDays, fee, paidNow, note ->
                onAddWalkInStudent(name, mobile, email, gender, dob, seatNumber, planName, planId, durType, durDays, fee, paidNow, note) {
                    showAddStudentDialog = false
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Add Student + Download CSV
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader(
                            title = "${strings.studentsTitle} (${roster.size})",
                            subtitle = "One clean entry per student • Tap ${strings.viewButton} for full details & plans"
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showAddStudentDialog = true },
                        enabled = library != null && !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("owner_add_student_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = strings.addStudent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.addStudent)
                    }
                }

                // Live Remaining Seats + Export CSV Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (totalSeats > 0L) {
                        val isFull = remainingSeats <= 0L
                        val isLow = OwnerStudentRosterHelper.isLowSeatUrgency(totalSeats, remainingSeats)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isFull -> StatusError.copy(alpha = 0.12f)
                                isLow -> StatusWarning.copy(alpha = 0.14f)
                                else -> StatusSuccess.copy(alpha = 0.12f)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Chair,
                                    contentDescription = "Remaining seats",
                                    tint = when {
                                        isFull -> StatusError
                                        isLow -> StatusWarning
                                        else -> StatusSuccess
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isFull) {
                                        "Full (0/$totalSeats seats left)"
                                    } else {
                                        "$remainingSeats of $totalSeats seats left"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isFull -> StatusError
                                        isLow -> StatusWarning
                                        else -> StatusSuccess
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (totalSeats > 0L) {
                        OutlinedButton(
                            onClick = { showSeatMapDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("owner_open_seat_map_button")
                        ) {
                            Icon(Icons.Rounded.EventSeat, contentDescription = "Seat Map", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Seats", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (roster.isEmpty()) {
                                Toast.makeText(context, "No student data to download yet.", Toast.LENGTH_SHORT).show()
                            } else {
                                val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                val safeLib = (library?.libraryName ?: "StudySpace")
                                    .replace(Regex("[^A-Za-z0-9]+"), "_")
                                    .take(24)
                                csvExportLauncher.launch("${safeLib}_Students_$dateStamp.csv")
                            }
                        },
                        enabled = roster.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("owner_export_students_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = strings.downloadCsv, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.downloadCsv, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Search by Student Name / Mobile / Email
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchStudentByName) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search student") },
                trailingIcon = if (searchQuery.isNotBlank()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_student_search_input")
            )
        }

        // Status Filters: All, Cash Due, Active Paid, Expiring Soon, Expired
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.ALL,
                        onClick = { filter = OwnerStudentFilter.ALL },
                        label = { Text("${strings.filterAll} (${roster.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.CASH_DUE,
                        onClick = { filter = OwnerStudentFilter.CASH_DUE },
                        label = { Text("${strings.filterCashDue} (${dueRoster.size})") },
                        modifier = Modifier.testTag("owner_students_due_filter_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.PAID_ACTIVE,
                        onClick = { filter = OwnerStudentFilter.PAID_ACTIVE },
                        label = { Text("${strings.filterActivePaid} (${activePaidRoster.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.EXPIRING_SOON,
                        onClick = { filter = OwnerStudentFilter.EXPIRING_SOON },
                        label = { Text("${strings.filterExpiringSoon} (${expiringSoonRoster.size})") },
                        modifier = Modifier.testTag("owner_students_expiring_filter_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.EXPIRED,
                        onClick = { filter = OwnerStudentFilter.EXPIRED },
                        label = { Text("${strings.filterExpired} (${expiredRoster.size})") },
                        modifier = Modifier.testTag("owner_students_expired_filter_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == OwnerStudentFilter.REFERRALS,
                        onClick = { filter = OwnerStudentFilter.REFERRALS },
                        label = { Text("Referrals (${referredAdmissions.size})") },
                        modifier = Modifier.testTag("owner_students_referrals_filter_chip")
                    )
                }
            }
        }

        // Plan-Wise Filter Strip
        if (planFilterNames.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.planWiseFilterTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedPlanFilter.isBlank(),
                                onClick = { selectedPlanFilter = "" },
                                label = { Text(strings.allPlans) }
                            )
                        }
                        items(planFilterNames) { planLabel ->
                            val countForPlan = statusFiltered.count { it.matchesPlanFilter(planLabel) }
                            FilterChip(
                                selected = selectedPlanFilter.equals(planLabel, ignoreCase = true),
                                onClick = {
                                    selectedPlanFilter = if (selectedPlanFilter.equals(planLabel, ignoreCase = true)) {
                                        ""
                                    } else planLabel
                                },
                                label = { Text("$planLabel ($countForPlan)") }
                            )
                        }
                    }
                }
            }
        }

        if (filter == OwnerStudentFilter.REFERRALS) {
            if (referredAdmissions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CardGiftcard,
                        title = "No Student Referrals Yet",
                        message = "Configure your Student Referral Offer in My Library. When students share their code and friends join, they appear here."
                    )
                }
            } else {
                items(referredAdmissions, key = { "ref_${it.id}" }) { adm ->
                    val rewardOfferLabel = library?.activeReferralOfferSummary()?.ifBlank { "Owner Referral Reward" }
                        ?: "Owner Referral Reward"
                    StudySpaceCard(modifier = Modifier.testTag("owner_referral_card_${adm.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = "Referral",
                                    tint = PurpleAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${adm.referredByStudentName.ifBlank { "Student" }} referred ${adm.studentName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            StatusPill(
                                text = if (adm.isOwnerReferralRewarded) "Reward Given" else "Pending",
                                tone = if (adm.isOwnerReferralRewarded) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        KeyValueRow("New Student", "${adm.studentName}${adm.parsedGender?.let { " (${it.label})" }.orEmpty()}")
                        if (adm.seatNumber > 0L) {
                            KeyValueRow("Seat", "Seat S${adm.seatNumber}")
                        }
                        KeyValueRow("Joined Plan", "${adm.planName} • ${AccountingEngine.formatInr(adm.finalPayableAmount)}")
                        KeyValueRow("Referral Code", adm.referralCodeApplied.ifBlank { "—" })
                        KeyValueRow("Library Reward Offer", rewardOfferLabel, valueColor = PurpleAccent, boldValue = true)
                        if (!adm.isOwnerReferralRewarded) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Mark Referral Reward Given?",
                                        message = "Confirm you gave \"$rewardOfferLabel\" to ${adm.referredByStudentName.ifBlank { "the referring student" }} for referring ${adm.studentName}?",
                                        onConfirm = { onMarkReferralRewardGiven(adm, rewardOfferLabel) }
                                    )
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_mark_referral_reward_${adm.id}")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mark Reward Given")
                            }
                        }
                    }
                }
            }
        } else if (visibleRoster.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.School,
                    title = when {
                        searchQuery.isNotBlank() || selectedPlanFilter.isNotBlank() -> "No Matching Students"
                        filter == OwnerStudentFilter.CASH_DUE -> "No Cash Due!"
                        filter == OwnerStudentFilter.EXPIRING_SOON -> "No Plans Expiring Soon"
                        filter == OwnerStudentFilter.EXPIRED -> "No Expired Students"
                        else -> "No Students Yet"
                    },
                    message = when {
                        searchQuery.isNotBlank() || selectedPlanFilter.isNotBlank() ->
                            "Try clearing your search or plan filter to see all students."
                        filter == OwnerStudentFilter.CASH_DUE ->
                            "All students in your library are paid up!"
                        else ->
                            "Tap '+ Add' above to enroll a student, or share your Library Referral QR so students join directly."
                    }
                )
            }
        } else {
            items(visibleRoster, key = { it.key }) { entry ->
                CompactOwnerStudentCard(
                    entry = entry,
                    busy = busy,
                    onViewDetails = { viewingStudentKey = entry.key },
                    onQuickCollectCash = { pendingAdm ->
                        pendingConfirm = PendingConfirmation(
                            title = "Collect Cash & Activate?",
                            message = "Confirm you received ${AccountingEngine.formatInr(pendingAdm.finalPayableAmount)} cash from ${entry.studentName} for ${pendingAdm.planName}?",
                            onConfirm = { onCollectCashAndActivate(pendingAdm) }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CompactOwnerStudentCard(
    entry: StudentRosterEntry,
    busy: Boolean,
    onViewDetails: () -> Unit,
    onQuickCollectCash: (Admission) -> Unit
) {
    val isBirthdayToday = BirthdayHelper.isBirthdayToday(entry.studentDob)
    val latestExpiryLabel = entry.latestKnownExpiryDate?.let { formatDateShort(Timestamp(it)) } ?: "Pending"
    val currentPlanName = entry.activeUnexpiredAdmissions.firstOrNull()?.planName
        ?: entry.primaryAdmission.planName

    val pillTone = when {
        entry.hasPendingCash || entry.isAllPlansExpired -> StatusTone.ERROR
        entry.isExpiringSoon -> StatusTone.WARNING
        entry.hasActiveUnexpiredPlan -> StatusTone.SUCCESS
        else -> StatusTone.INFO
    }

    StudySpaceCard(
        modifier = Modifier
            .clickable(onClick = onViewDetails)
            .testTag("owner_student_card_${entry.key}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.studentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isBirthdayToday) {
                        Icon(
                            Icons.Rounded.Cake,
                            contentDescription = "Birthday today",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(currentPlanName)
                        val seatNo = entry.primaryAdmission.seatNumber
                        if (seatNo > 0L) {
                            append(" • Seat S$seatNo")
                        }
                        entry.primaryAdmission.parsedGender?.let { g ->
                            append(" • ${g.label}")
                        }
                        if (entry.allAdmissions.size > 1) {
                            append(" • ${entry.allAdmissions.size} Plans")
                        }
                        if (entry.seatNote.isNotBlank()) {
                            append(" • ${entry.seatNote}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = entry.statusLabel, tone = pillTone)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (entry.hasPendingCash) {
                        "Cash Due: ${AccountingEngine.formatInr(entry.totalPendingCashInr)}"
                    } else if (entry.isAllPlansExpired) {
                        "Expired on $latestExpiryLabel"
                    } else {
                        "Valid until $latestExpiryLabel"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        entry.hasPendingCash || entry.isAllPlansExpired -> StatusError
                        entry.isExpiringSoon -> StatusWarning
                        else -> StatusSuccess
                    }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val firstPending = entry.pendingCashAdmissions.firstOrNull()
                if (firstPending != null) {
                    Button(
                        onClick = { onQuickCollectCash(firstPending) },
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("owner_collect_cash_${firstPending.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Collect", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onViewDetails,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("owner_view_student_${entry.key}")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = "View details", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun OwnerStudentDetailDialog(
    entry: StudentRosterEntry,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCollectCashAndActivate: (Admission) -> Unit,
    onRenewPlan: (Admission) -> Unit,
    onDeclinePlan: (Admission) -> Unit,
    onDeletePlan: (Admission) -> Unit,
    onWhatsAppRemind: (Admission) -> Unit,
    onWhatsAppLoginInvite: () -> Unit,
    onWhatsAppBirthday: () -> Unit
) {
    val isBirthdayToday = BirthdayHelper.isBirthdayToday(entry.studentDob)
    val latestExpiryLabel = entry.latestKnownExpiryDate?.let { formatDateShort(Timestamp(it)) } ?: "Not Active Yet"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.studentName, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (entry.isLinkedAccount) "Student App Linked ✓" else "Added by Owner • Ready to Login",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isLinkedAccount) StatusSuccess else IndigoPrimary
                    )
                }
                StatusPill(
                    text = entry.statusLabel,
                    tone = when {
                        entry.hasPendingCash || entry.isAllPlansExpired -> StatusTone.ERROR
                        entry.isExpiringSoon -> StatusTone.WARNING
                        else -> StatusTone.SUCCESS
                    }
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Basic Student Details
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Basic Details",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = IndigoPrimary
                            )
                            KeyValueRow("Mobile", entry.studentMobile.ifBlank { "—" })
                            entry.primaryAdmission.parsedGender?.let { g ->
                                KeyValueRow("Gender", g.label)
                            }
                            if (entry.primaryAdmission.seatNumber > 0L) {
                                KeyValueRow("Seat Number", "Seat S${entry.primaryAdmission.seatNumber}", valueColor = IndigoPrimary, boldValue = true)
                            }
                            if (entry.primaryAdmission.referredByStudentName.isNotBlank()) {
                                KeyValueRow("Referred By", "${entry.primaryAdmission.referredByStudentName} (${entry.primaryAdmission.referralCodeApplied})", valueColor = PurpleAccent, boldValue = true)
                            }
                            if (entry.studentEmail.isNotBlank()) {
                                KeyValueRow("Email", entry.studentEmail)
                            }
                            if (entry.studentDob.isNotBlank()) {
                                KeyValueRow(
                                    label = "Birthday",
                                    value = if (isBirthdayToday) "${entry.studentDob} (Today!)" else entry.studentDob,
                                    valueColor = if (isBirthdayToday) IndigoPrimary else MaterialTheme.colorScheme.onSurface,
                                    boldValue = isBirthdayToday
                                )
                            }
                            if (entry.seatNote.isNotBlank()) {
                                KeyValueRow("Seat / Note", entry.seatNote)
                            }
                            KeyValueRow(
                                label = "Overall Valid Until",
                                value = latestExpiryLabel,
                                valueColor = if (entry.isAllPlansExpired) StatusError else StatusSuccess,
                                boldValue = true
                            )
                            KeyValueRow(
                                label = "Total Cash Paid",
                                value = AccountingEngine.formatInr(entry.totalCashPaidInr),
                                valueColor = IndigoPrimary,
                                boldValue = true
                            )
                        }
                    }
                }

                // Quick WhatsApp & Engagement Actions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WhatsAppRemindButton(
                            text = "WhatsApp Remind",
                            modifier = Modifier.weight(1f),
                            onClick = { onWhatsAppRemind(entry.primaryAdmission) }
                        )
                        if (!entry.isLinkedAccount) {
                            OutlinedButton(
                                onClick = onWhatsAppLoginInvite,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Login Invite", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (isBirthdayToday) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onWhatsAppBirthday,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Cake, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wish Happy Birthday on WhatsApp")
                        }
                    }
                }

                item {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "All Plans (${entry.allAdmissions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Every Plan belonging to this student (Active, Stacked, Pending, Expired)
                items(entry.allAdmissions, key = { it.id }) { adm ->
                    val now = Date()
                    val isPlanActiveNow = StudentPlanEligibilityHelper.isAdmissionActiveAndUnexpired(adm, now)
                    val isUpcomingStacked = isPlanActiveNow && adm.startDate != null && adm.startDate.toDate().after(now)
                    val isPending = adm.parsedStatus == AdmissionStatus.PENDING_PAYMENT ||
                        adm.parsedStatus == AdmissionStatus.PENDING_VERIFICATION
                    val isPlanExpired = adm.parsedStatus == AdmissionStatus.EXPIRED ||
                        (adm.parsedStatus == AdmissionStatus.ACTIVE && !isPlanActiveNow)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPending -> StatusError.copy(alpha = 0.5f)
                                isPlanActiveNow -> StatusSuccess.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${adm.planName} (${adm.planDurationDays}d)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    text = when {
                                        isPending -> "Cash Due"
                                        isUpcomingStacked -> "Stacked Active"
                                        isPlanActiveNow -> "Active"
                                        isPlanExpired -> "Ended"
                                        else -> adm.parsedStatus.label
                                    },
                                    tone = when {
                                        isPending -> StatusTone.ERROR
                                        isUpcomingStacked -> StatusTone.PURPLE
                                        isPlanActiveNow -> StatusTone.SUCCESS
                                        else -> StatusTone.WARNING
                                    }
                                )
                            }
                            KeyValueRow("Fee", AccountingEngine.formatInr(adm.finalPayableAmount), boldValue = true)
                            KeyValueRow("Start Date", formatDateShort(adm.startDate ?: adm.createdAt))
                            KeyValueRow("Valid Until", formatDateShort(adm.expiryDate ?: adm.nextFeeDueDate))

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isPending || (isPlanExpired && !entry.hasActiveUnexpiredPlan)) {
                                    Button(
                                        onClick = { onCollectCashAndActivate(adm) },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (isPending) "Collect Cash" else "Renew Cash",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    if (isPending && !adm.studentId.startsWith("walkin_")) {
                                        OutlinedButton(
                                            onClick = { onDeclinePlan(adm) },
                                            enabled = !busy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Decline", tint = StatusError, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                } else if (isPlanActiveNow) {
                                    OutlinedButton(
                                        onClick = { onRenewPlan(adm) },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Extend (+${adm.planDurationDays}d)", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                IconButton(
                                    onClick = { onDeletePlan(adm) },
                                    enabled = !busy
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove plan", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun AddWalkInStudentDialog(
    library: Library,
    plans: List<LibraryPlan>,
    existingAdmissions: List<Admission>,
    seatSlots: List<LibrarySeatSlot> = emptyList(),
    remainingSeats: Long,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Long, String, String, String, Long, Long, Boolean, String) -> Unit
) {
    var studentName by remember { mutableStateOf("") }
    var studentMobile by remember { mutableStateOf("") }
    var studentEmail by remember { mutableStateOf("") }
    var studentGender by remember { mutableStateOf<StudentGender?>(StudentGender.MALE) }
    var studentDob by remember { mutableStateOf("") }
    val seatMapSummary = remember(library.totalSeats, seatSlots, existingAdmissions, library.id) {
        SeatMapHelper.buildSeatMap(
            totalSeats = library.totalSeats,
            seatSlots = seatSlots,
            ownerAdmissions = existingAdmissions,
            libraryId = library.id
        )
    }
    var selectedSeatNumber by remember(library.id) {
        mutableStateOf(seatMapSummary.firstAvailableSeatNumber())
    }
    val firstPlan = plans.firstOrNull { it.available }
    var selectedPlanId by remember { mutableStateOf(firstPlan?.id ?: "custom") }
    var planName by remember { mutableStateOf(firstPlan?.planName ?: "Monthly Seat") }
    var durationType by remember { mutableStateOf(firstPlan?.durationType ?: PlanDurationType.MONTHLY.name) }
    var durationDays by remember { mutableStateOf((firstPlan?.durationDays ?: 30L).toString()) }
    var feeAmount by remember {
        mutableStateOf(
            (firstPlan?.finalPrice ?: library.monthlyFee.takeIf { it > 0 } ?: 500L).toString()
        )
    }
    var cashPaidNow by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    val isAlreadyOccupyingSeat = remember(existingAdmissions, library.id, studentEmail, studentMobile) {
        if (studentEmail.isBlank() && studentMobile.length < 10) false
        else OwnerStudentRosterHelper.isAlreadyActiveStudent(
            admissions = existingAdmissions,
            libraryId = library.id,
            studentEmail = studentEmail,
            studentMobile = studentMobile
        )
    }
    val seatsFullBlocked = library.totalSeats > 0L && remainingSeats <= 0L && !isAlreadyOccupyingSeat

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val planOptions = remember(plans) {
        plans.filter { it.available }.map { "${it.planName} (₹${it.finalPrice})" } + "Custom Fee Plan"
    }
    var selectedPlanLabel by remember {
        mutableStateOf(
            if (firstPlan != null) "${firstPlan.planName} (₹${firstPlan.finalPrice})" else "Custom Fee Plan"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = IndigoPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Student to Library", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live Remaining Seats Availability Indicator
                if (library.totalSeats > 0L) {
                    item {
                        val isFull = remainingSeats <= 0L
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                seatsFullBlocked -> StatusError.copy(alpha = 0.12f)
                                isFull && isAlreadyOccupyingSeat -> IndigoPrimary.copy(alpha = 0.10f)
                                OwnerStudentRosterHelper.isLowSeatUrgency(library.totalSeats, remainingSeats) ->
                                    StatusWarning.copy(alpha = 0.14f)
                                else -> StatusSuccess.copy(alpha = 0.12f)
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    seatsFullBlocked -> StatusError
                                    isFull && isAlreadyOccupyingSeat -> IndigoPrimary
                                    else -> StatusSuccess.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_add_student_seats_banner")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Chair,
                                        contentDescription = null,
                                        tint = if (seatsFullBlocked) StatusError else if (isFull) IndigoPrimary else StatusSuccess,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            seatsFullBlocked -> "Library Seats Full (0 of ${library.totalSeats} left)"
                                            isFull && isAlreadyOccupyingSeat -> "Existing Active Student (Upgrade / Renewal)"
                                            else -> "Seats Available: $remainingSeats of ${library.totalSeats} left"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (seatsFullBlocked) StatusError else if (isFull) IndigoPrimary else StatusSuccess
                                    )
                                }
                                if (seatsFullBlocked) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "New student enrollment is paused because all seats are occupied. Increase Total Seats in Library Profile or enter an already-active student's email to renew/upgrade them.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusError
                                    )
                                }
                            }
                        }
                    }
                }

                if (error != null) {
                    item { ErrorBanner(message = error!!) }
                }
                item {
                    Text(
                        text = "Enter the student's Google Email so their seat & fee dates link automatically when they log into StudySpace!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    OutlinedTextField(
                        value = studentName,
                        onValueChange = { studentName = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("Student Full Name *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_add_student_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = studentMobile,
                        onValueChange = { studentMobile = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Mobile Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_add_student_mobile_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = studentEmail,
                        onValueChange = { studentEmail = TextFormatHelper.normalizeEmail(it).take(120) },
                        label = { Text("Student Email Address *") },
                        placeholder = { Text("student@gmail.com (Mandatory)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_add_student_email_input")
                    )
                }
                item {
                    GenderSelectionRow(
                        selectedGender = studentGender,
                        onSelectGender = { studentGender = it },
                        testTagPrefix = "owner_add_student_gender"
                    )
                }
                if (library.totalSeats > 0L) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Assign Seat (Tap Green Seat)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (selectedSeatNumber != null) {
                                    StatusPill(text = "Seat S$selectedSeatNumber", tone = StatusTone.INFO)
                                }
                            }
                            LibrarySeatMapGrid(
                                summary = seatMapSummary,
                                selectedSeatNumber = selectedSeatNumber,
                                selectable = true,
                                initialVisibleSeats = 16,
                                onSeatSelected = { seatNo -> selectedSeatNumber = seatNo }
                            )
                        }
                    }
                }
                item {
                    DobDatePickerField(
                        value = studentDob,
                        onDateSelected = { studentDob = it },
                        label = "Date of Birth (Optional)",
                        supportingText = "Tap calendar to select birth date for Birthday Wishes",
                        testTagName = "owner_add_student_dob_input"
                    )
                }
                if (plans.isNotEmpty()) {
                    item {
                        SelectableDropdownField(
                            label = "Select Fee Plan",
                            value = selectedPlanLabel,
                            options = planOptions,
                            onOptionSelected = { picked ->
                                selectedPlanLabel = picked
                                val matched = plans.firstOrNull { "${it.planName} (₹${it.finalPrice})" == picked }
                                if (matched != null) {
                                    selectedPlanId = matched.id
                                    planName = matched.planName
                                    durationType = matched.durationType
                                    durationDays = matched.durationDays.toString()
                                    feeAmount = matched.finalPrice.toString()
                                } else {
                                    selectedPlanId = "custom"
                                    planName = "Monthly Seat"
                                    durationType = PlanDurationType.MONTHLY.name
                                    durationDays = "30"
                                }
                            }
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = feeAmount,
                            onValueChange = { feeAmount = it.filter { c -> c.isDigit() } },
                            label = { Text("Fee (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_add_student_fee_input")
                        )
                        OutlinedTextField(
                            value = durationDays,
                            onValueChange = { durationDays = it.filter { c -> c.isDigit() } },
                            label = { Text("Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (cashPaidNow) "Cash Paid on Counter" else "Cash Fee Due (Unpaid)",
                                fontWeight = FontWeight.SemiBold,
                                color = if (cashPaidNow) StatusSuccess else StatusError
                            )
                            Text(
                                text = if (cashPaidNow) "Seat activates immediately" else "Shows red Due alert until paid",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = cashPaidNow, onCheckedChange = { cashPaidNow = it })
                    }
                }
                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Seat No. / Note (Optional)") },
                        placeholder = { Text("e.g., Seat #14 Morning Shift") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fee = feeAmount.toLongOrNull() ?: 0L
                    val days = durationDays.toLongOrNull() ?: 30L
                    when {
                        seatsFullBlocked -> error = "Library seats are full (0/${library.totalSeats} seats left)."
                        studentName.trim().length < 2 -> error = "Enter student full name."
                        studentMobile.length < 10 -> error = "Enter 10-digit mobile number."
                        !ExpiryReminderHelper.isValidEmail(studentEmail) ->
                            error = "Enter student's valid Email address (mandatory)."
                        studentGender == null -> error = "Please select Student Gender."
                        !BirthdayHelper.isValidDobOrBlank(studentDob) ->
                            error = "Enter DOB as DD-MM-YYYY (or leave blank)."
                        fee < 1L -> error = "Enter a valid fee amount."
                        else -> {
                            error = null
                            val seatLabel = selectedSeatNumber?.let { " • Seat S$it" } ?: ""
                            pendingConfirm = PendingConfirmation(
                                title = "Add Student to Library?",
                                message = "Add ${studentName.trim()} (${studentGender!!.label}$seatLabel, ${studentEmail.trim()}) with $planName for ${AccountingEngine.formatInr(fee)} (${if (cashPaidNow) "Cash Paid" else "Cash Due"})?",
                                onConfirm = {
                                    onSave(
                                        studentName, studentMobile, studentEmail, studentGender!!.name, studentDob,
                                        selectedSeatNumber?.toLong() ?: 0L,
                                        planName, selectedPlanId, durationType, days, fee, cashPaidNow, note
                                    )
                                }
                            )
                        }
                    }
                },
                enabled = !busy && !seatsFullBlocked,
                modifier = Modifier.testTag("owner_add_student_confirm_button")
            ) {
                Text(
                    when {
                        seatsFullBlocked -> "Seats Full"
                        busy -> "Saving..."
                        else -> "Add Student"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OwnerProfileTab(
    profile: UserProfile,
    subscription: OwnerSubscription?,
    platformConfig: com.example.data.model.PlatformConfig = com.example.data.model.PlatformConfig(),
    savingProfile: Boolean,
    onSaveProfile: (String, String, String, String, String, String, String) -> Unit,
    onOpenPlan: () -> Unit,
    onOpenGuide: () -> Unit = {},
    onOpenLanguagePicker: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var mobile by remember(profile.mobileNumber) { mutableStateOf(profile.mobileNumber) }
    var email by remember(profile.email) { mutableStateOf(profile.email) }
    var state by remember(profile.state) { mutableStateOf(profile.state) }
    var district by remember(profile.district) { mutableStateOf(profile.district) }
    var city by remember(profile.city) { mutableStateOf(profile.city) }
    var pincode by remember(profile.pincode) { mutableStateOf(profile.pincode) }

    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = savingProfile,
        onDismiss = { pendingConfirm = null }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LanguageSettingCard(
                currentLanguage = currentLanguage,
                onChangeClick = onOpenLanguagePicker
            )
        }

        item {
            StudySpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = IndigoPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = subscription?.parsedPlanType?.label ?: "1st Month Free Trial",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPill(
                        text = "${subscription?.daysRemaining() ?: 0}d left",
                        tone = if ((subscription?.daysRemaining() ?: 0) > 5) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Monthly ₹499/mo or Yearly ₹299/mo (₹3,588/yr). Renew early to avoid interruption.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenPlan,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.viewRenewSoftwarePlan)
                }
            }
        }

        item {
            StudySpaceCard {
                SectionHeader(title = "Owner Profile")
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = TextFormatHelper.toLiveTitleCase(it) },
                    label = { Text("Full Name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { c -> c.isDigit() }.take(15) },
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = TextFormatHelper.normalizeEmail(it).take(120) },
                    label = { Text("Email Address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                StateAndDistrictPicker(
                    state = state,
                    district = district,
                    onStateChanged = {
                        state = it
                        district = ""
                    },
                    onDistrictChanged = { district = it },
                    onLocationAutoFilled = { detected ->
                        if (detected.state.isNotBlank()) state = detected.state
                        if (detected.district.isNotBlank()) district = detected.district
                        if (detected.city.isNotBlank()) city = detected.city
                        if (detected.pincode.isNotBlank()) pincode = detected.pincode
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("City") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pincode,
                        onValueChange = { pincode = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Pincode") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                PrimaryActionButton(
                    text = strings.saveOwnerProfile,
                    loading = savingProfile,
                    testTagName = "owner_save_profile_button",
                    onClick = {
                        pendingConfirm = PendingConfirmation(
                            title = "Save Owner Profile?",
                            message = "Save your updated Library Owner profile details?",
                            onConfirm = { onSaveProfile(fullName, mobile, email, state, district, city, pincode) }
                        )
                    }
                )
            }
        }

        item(key = "owner_about_support_card") {
            com.example.ui.auth.AboutLegalAndWhatsAppSupportCard(
                contactTitle = "Contact StudySpace Admin on WhatsApp",
                contactSubtitle = currentLanguage.pick(
                    "Need help with your library approval, subscription, or panel? Chat directly with StudySpace Admin on WhatsApp.",
                    "लाइब्रेरी अप्रूवल, सब्सक्रिप्शन या पैनल सहायता के लिए सीधे StudySpace Admin से WhatsApp पर बात करें।",
                    "Library approval, subscription ya panel help ke liye direct StudySpace Admin se WhatsApp par chat karein."
                ),
                whatsappButtonLabel = currentLanguage.pick(
                    "WhatsApp StudySpace Admin",
                    "StudySpace Admin को WhatsApp करें",
                    "WhatsApp StudySpace Admin"
                ),
                targetWhatsAppNumber = platformConfig.supportWhatsAppNumber,
                prefilledMessage = "Hello StudySpace Admin, I am Library Owner ${profile.fullName.ifBlank { "" }} (${profile.email}) and need assistance with my library panel.",
                missingPhoneToast = "Admin support WhatsApp number is being updated. Please check back shortly.",
                platformConfig = platformConfig
            )
        }

        item {
            OutlinedButton(
                onClick = onOpenGuide,
                modifier = Modifier.fillMaxWidth().testTag("owner_open_guide_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = strings.viewOwnerGuide, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.viewOwnerGuide)
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    pendingConfirm = PendingConfirmation(
                        title = "Sign Out?",
                        message = "Are you sure you want to sign out of your Library Owner account?",
                        onConfirm = onSignOut
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("owner_sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = strings.signOut, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }
}

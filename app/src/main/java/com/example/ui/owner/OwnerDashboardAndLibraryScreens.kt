package com.example.ui.owner

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.AppNotification
import com.example.data.model.IndiaLocations
import com.example.data.model.Library
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryPlan
import com.example.data.model.OwnerMonthlyLedger
import com.example.data.model.OwnerPayout
import com.example.data.model.PlanDurationType
import com.example.data.model.UserProfile
import com.example.data.remote.FirestoreCompressedImageStore
import com.example.domain.AccountingEngine
import com.example.domain.ExpiryReminderHelper
import com.example.domain.OwnerFinanceCalculator
import com.example.domain.TextFormatHelper
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NotificationItemCard
import com.example.ui.components.OnSiteLibraryGpsCard
import com.example.ui.components.PaymentDueAlertCard
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PendingWhatsAppMessage
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.WhatsAppConfirmDialog
import com.example.ui.components.WhatsAppRemindButton
import com.example.ui.components.approvalStatusTone
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.components.formatDateShort
import com.example.ui.components.rememberReliableImagePicker
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TealTertiary

@Composable
fun OwnerDashboardTab(
    profile: UserProfile,
    library: Library?,
    admissions: List<Admission>,
    expenses: List<LibraryExpense> = emptyList(),
    subscription: com.example.data.model.OwnerSubscription?,
    notifications: List<AppNotification>,
    openQueriesCount: Int = 0,
    unreadChatsCount: Int = 0,
    onGoToLibrary: () -> Unit,
    onGoToPlan: () -> Unit,
    onGoToStudents: () -> Unit,
    onOpenProfitAndGrowth: (initialTab: Int) -> Unit = {},
    onOpenSendCustomUpdate: () -> Unit = {},
    onOpenStudentChats: () -> Unit = {},
    onQuickRenewStudent: (Admission) -> Unit = {},
    onSendFeeReminder: (Admission) -> Unit = {},
    onWishStudentBirthday: (Admission) -> Unit = {},
    onMarkNotificationRead: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    var pendingWhatsApp by remember { mutableStateOf<PendingWhatsAppMessage?>(null) }
    var showAllExpiring by remember { mutableStateOf(false) }
    var showReferralQrDetails by remember { mutableStateOf(false) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        onDismiss = { pendingConfirm = null }
    )
    WhatsAppConfirmDialog(
        pending = pendingWhatsApp,
        onDismiss = { pendingWhatsApp = null }
    )

    val roster = remember(admissions) {
        com.example.domain.OwnerStudentRosterHelper.buildRoster(admissions)
    }
    val activeStudents = remember(roster) { roster.count { it.hasActiveUnexpiredPlan } }
    val dueStudentsCount = remember(roster) { roster.count { it.isCashDue } }
    val totalCashCollected = remember(admissions) {
        admissions.filter { it.paymentProcessed }.sumOf { it.finalPayableAmount }
    }
    val birthdayStudents = remember(roster) {
        roster.filter { com.example.domain.BirthdayHelper.isBirthdayToday(it.studentDob) }
            .map { it.primaryAdmission }
    }
    val expiringSoonStudents = remember(roster) {
        roster.filter { it.isExpiringSoon || it.isAllPlansExpired }
            .sortedBy { it.latestKnownExpiryDate?.time ?: Long.MAX_VALUE }
            .map { it.primaryAdmission }
    }
    val daysRemaining = subscription?.daysRemaining() ?: 0L
    val totalSeats = (library?.totalSeats ?: 0L).coerceAtLeast(0L)
    val occupancyFraction = if (totalSeats > 0L) {
        (activeStudents.toFloat() / totalSeats.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Plan Expiry Warning Banner starting 7 days before expiry
        if (subscription != null && daysRemaining in 0L..7L) {
            item(key = "owner_plan_expiring_banner") {
                PaymentDueAlertCard(
                    title = if (daysRemaining == 0L) {
                        lang.pick("Your Library Plan Expires Today!", "आपका लाइब्रेरी प्लान आज समाप्त हो रहा है!", "Your Library Plan Expires Today!")
                    } else {
                        lang.pick("Your Library Plan Expires in $daysRemaining Day(s)!", "आपका लाइब्रेरी प्लान $daysRemaining दिन में समाप्त होगा!", "Your Library Plan Expires in $daysRemaining Day(s)!")
                    },
                    message = lang.pick(
                        "Renew safely via Official QR Code — remaining days are added automatically.",
                        "आधिकारिक QR कोड से सुरक्षित रिन्यू करें — बचे हुए दिन अपने आप जुड़ जाएंगे।",
                        "Official QR Code se safely renew karein — bache hue din auto add ho jayenge."
                    ),
                    isError = daysRemaining <= 2L,
                    actionLabel = lang.pick("Renew via QR", "QR से रिन्यू करें", "Renew via QR"),
                    onActionClick = onGoToPlan,
                    modifier = Modifier.testTag("owner_plan_expiring_banner")
                )
            }
        }

        if (dueStudentsCount > 0) {
            item(key = "owner_due_students_alert") {
                PaymentDueAlertCard(
                    title = "$dueStudentsCount Student(s) Have Cash Fee Due",
                    message = "Collect Cash on Counter from pending online requests or overdue students to activate their seats.",
                    isError = true,
                    actionLabel = "Collect Cash Now",
                    onActionClick = onGoToStudents,
                    modifier = Modifier.testTag("owner_due_students_alert")
                )
            }
        }

        item {
            GradientBannerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = library?.libraryName?.ifBlank { "Your Library" } ?: "Library Manager",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${subscription?.parsedPlanType?.label ?: "Free Trial"} • $daysRemaining day(s) left",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                    }
                    StatusPill(
                        text = if (daysRemaining > 0) "LIVE" else "RENEW",
                        tone = if (daysRemaining > 5) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onGoToStudents,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+ Add / Manage Students", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onGoToPlan,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("My Plan", color = Color.White)
                    }
                }
            }
        }

        // MONTHLY NET PROFIT & LIBRARY GROWTH CARD
        item(key = "owner_monthly_profit_growth_card") {
            val currentMonth = remember { OwnerFinanceCalculator.currentMonthKey() }
            val monthSummary = remember(currentMonth, admissions, expenses, activeStudents) {
                OwnerFinanceCalculator.calculateMonthlySummary(
                    monthKey = currentMonth,
                    admissions = admissions,
                    expenses = expenses,
                    activeStudentsCount = activeStudents.toLong()
                )
            }
            val profitColor = if (monthSummary.isProfit) StatusSuccess else StatusError
            val netLabel = if (monthSummary.netProfitInr < 0L) {
                "-${AccountingEngine.formatInr(-monthSummary.netProfitInr)}"
            } else {
                AccountingEngine.formatInr(monthSummary.netProfitInr)
            }

            StudySpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lang.pick(
                                "Monthly Net Profit (${monthSummary.monthLabel})",
                                "मासिक शुद्ध लाभ (${monthSummary.monthLabel})",
                                "Monthly Net Profit (${monthSummary.monthLabel})"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        Text(
                            text = lang.pick(
                                "Received ${AccountingEngine.formatInr(monthSummary.receivedInr)} − Expenses ${AccountingEngine.formatInr(monthSummary.totalExpensesInr)}",
                                "प्राप्त ${AccountingEngine.formatInr(monthSummary.receivedInr)} − खर्च ${AccountingEngine.formatInr(monthSummary.totalExpensesInr)}",
                                "Received ${AccountingEngine.formatInr(monthSummary.receivedInr)} − Kharche ${AccountingEngine.formatInr(monthSummary.totalExpensesInr)}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = netLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = profitColor
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenProfitAndGrowth(0) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_home_net_profit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = "Profit & Expenses",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lang.pick("Profit & Expenses", "लाभ और खर्च", "Profit & Expenses"),
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenProfitAndGrowth(1) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PurpleAccent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_home_grow_library_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = "Promote & Grow Library",
                            tint = PurpleAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lang.pick("Grow Library", "लाइब्रेरी बढ़ाएं", "Grow Library"),
                            color = PurpleAccent,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // COMPACT QUICK ACTIONS BAR (Send Custom Update + Student Queries)
        item(key = "owner_student_comm_card") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenSendCustomUpdate,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_home_send_custom_update_button"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = "Send Custom Update",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Update", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenStudentChats,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_home_student_queries_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (unreadChatsCount > 0) StatusWarning else IndigoPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = "Student Queries",
                        tint = if (unreadChatsCount > 0) StatusWarning else IndigoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (openQueriesCount > 0) "Queries ($openQueriesCount)" else "Student Chat",
                        maxLines = 1,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // TODAY'S STUDENT BIRTHDAYS CARD (Habit-forming engagement!)
        if (birthdayStudents.isNotEmpty()) {
            item(key = "owner_birthdays_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PurpleAccent.copy(alpha = 0.11f),
                    border = BorderStroke(1.2.dp, PurpleAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_birthdays_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Cake,
                                contentDescription = "Student Birthdays",
                                tint = PurpleAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Student Birthday Today (${birthdayStudents.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IndigoPrimary
                            )
                        }
                        birthdayStudents.forEach { stu ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stu.studentName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${stu.planName} • ${stu.studentMobile}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        val wish = "Happy Birthday ${stu.studentName}! Wishing you great success and happiness from ${stu.libraryName} (via StudySpace)!"
                                        pendingWhatsApp = PendingWhatsAppMessage(
                                            recipientName = stu.studentName,
                                            phoneNumber = stu.studentMobile,
                                            title = "Send Birthday Wish on WhatsApp?",
                                            message = wish,
                                            onAlsoNotifyInApp = { onWishStudentBirthday(stu) }
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Wish Now")
                                }
                            }
                        }
                    }
                }
            }
        }

        // SEAT OCCUPANCY METER (Daily pulse for Library Owners)
        if (totalSeats > 0L) {
            item(key = "owner_seat_occupancy") {
                val pct = (occupancyFraction * 100).toInt()
                val emptySeats = (totalSeats - activeStudents).coerceAtLeast(0L)
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Seat Occupancy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = "$pct% Full",
                            tone = if (pct >= 80) StatusTone.SUCCESS else StatusTone.INFO
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { occupancyFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = if (pct >= 80) StatusSuccess else IndigoPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$activeStudents Occupied • $emptySeats Empty • $totalSeats Total Seats",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Quick Overview",
                subtitle = "Students pay Cash on Counter directly to you — 100% yours"
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Active Students",
                        value = activeStudents.toString(),
                        icon = Icons.Rounded.Groups,
                        accentColor = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Total Students",
                        value = roster.size.toString(),
                        icon = Icons.Rounded.School,
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Cash Collected",
                        value = AccountingEngine.formatInr(totalCashCollected),
                        icon = Icons.Rounded.MonetizationOn,
                        accentColor = TealTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Cash Fees Due",
                        value = dueStudentsCount.toString(),
                        icon = Icons.Rounded.Payments,
                        accentColor = if (dueStudentsCount > 0) StatusError else StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 7-DAY ADVANCE EXPIRY REMINDERS — COMPACT TOP 2 WITH EXPANDABLE "VIEW ALL"
        if (expiringSoonStudents.isNotEmpty()) {
            val visibleExpiring = if (showAllExpiring) expiringSoonStudents.take(12) else expiringSoonStudents.take(2)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Plan Expiry Reminders (${expiringSoonStudents.size})",
                        subtitle = "Expiring within 7 days or due"
                    )
                    if (expiringSoonStudents.size > 2) {
                        TextButton(onClick = { showAllExpiring = !showAllExpiring }) {
                            Text(if (showAllExpiring) "Show Less" else "View All (${expiringSoonStudents.size})")
                        }
                    }
                }
            }
            items(visibleExpiring, key = { "exp_${it.id}" }) { stu ->
                val expTs = stu.nextFeeDueDate ?: stu.expiryDate
                val daysLeftStu = ExpiryReminderHelper.daysUntilExpiry(expTs?.toDate())
                val expiryLabel = formatDateShort(expTs)
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${stu.planName} • ${AccountingEngine.formatInr(stu.finalPayableAmount)} • $expiryLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = when {
                                daysLeftStu != null && daysLeftStu < 0L -> "Expired ${-daysLeftStu}d"
                                daysLeftStu == 0L -> "Due Today"
                                else -> "${daysLeftStu ?: 0}d left"
                            },
                            tone = if (daysLeftStu != null && daysLeftStu <= 0L) StatusTone.ERROR else StatusTone.WARNING
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Renew Student Plan?",
                                    message = "Confirm ${AccountingEngine.formatInr(stu.finalPayableAmount)} cash received from ${stu.studentName} and extend ${stu.planName}?",
                                    onConfirm = { onQuickRenewStudent(stu) }
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Renew Cash", maxLines = 1)
                        }
                        WhatsAppRemindButton(
                            text = "WhatsApp",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("owner_home_wa_remind_${stu.id}"),
                            onClick = {
                                pendingWhatsApp = PendingWhatsAppMessage(
                                    recipientName = stu.studentName,
                                    phoneNumber = stu.studentMobile,
                                    title = "Send WhatsApp Expiry Reminder?",
                                    message = ExpiryReminderHelper.buildStudentExpiryMessage(
                                        studentName = stu.studentName,
                                        libraryName = stu.libraryName,
                                        planName = stu.planName,
                                        feeAmountInr = stu.finalPayableAmount,
                                        expiryDateLabel = expiryLabel,
                                        daysLeft = daysLeftStu
                                    ),
                                    onAlsoNotifyInApp = { onSendFeeReminder(stu) }
                                )
                            }
                        )
                    }
                }
            }
        }

        if (library != null) {
            item(key = "owner_dashboard_referral_qr") {
                if (showReferralQrDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OwnerLibraryReferralCard(library = library)
                        TextButton(
                            onClick = { showReferralQrDetails = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Hide Invite QR & Link")
                        }
                    }
                } else {
                    StudySpaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Library Invite QR & App Link", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Share your library's Play Store link or print counter QR standee.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showReferralQrDetails = true },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Open QR")
                            }
                        }
                    }
                }
            }
        }

        item {
            StudySpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Library Profile & Photos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Update seats, photos, timings & fee plans visible to students.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = onGoToLibrary, shape = RoundedCornerShape(10.dp)) {
                        Text("Edit")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent Notifications",
                subtitle = "Auto-deleted after 15 days"
            )
        }

        if (notifications.isEmpty()) {
            item {
                StudySpaceCard {
                    Text(
                        text = "Subscription reminders, student birthdays, and library updates appear here and in your phone notification bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(notifications.take(10), key = { it.id }) { notification ->
                NotificationItemCard(
                    title = notification.title,
                    message = notification.message,
                    timestamp = notification.createdAt,
                    read = notification.read,
                    onClick = { if (!notification.read) onMarkNotificationRead(notification.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerMyLibraryTab(
    library: Library?,
    plans: List<LibraryPlan>,
    busy: Boolean,
    onSaveLibrary: (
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
    ) -> Unit,
    onSaveExactGpsLocation: (
        libraryId: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        state: String,
        district: String,
        city: String,
        pincode: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onSaveLibraryPhotos: (libraryId: String, coverPhotoBase64: String, galleryPhotosBase64: List<String>, message: String) -> Unit,
    onSavePlan: (
        libraryId: String,
        existingPlanId: String?,
        planName: String,
        durationType: String,
        durationDays: Long,
        originalPrice: Long,
        discountAmount: Long,
        description: String,
        available: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeletePlan: (String, String) -> Unit,
    onUpdateReferralProgram: (
        libraryId: String,
        enabled: Boolean,
        rewardOffer: String,
        rewardAmountInr: Long
    ) -> Unit = { _, _, _, _ -> }
) {
    if (library == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Rounded.School,
                title = "No Library Linked",
                message = "Your library profile is loading or not yet created. Contact Admin if this persists."
            )
        }
        return
    }

    var libraryName by remember(library.id, library.libraryName) { mutableStateOf(library.libraryName) }
    var description by remember(library.id, library.description) { mutableStateOf(library.description) }
    var state by remember(library.id, library.state) { mutableStateOf(library.state) }
    var district by remember(library.id, library.district) { mutableStateOf(library.district) }
    var city by remember(library.id, library.city) { mutableStateOf(library.city) }
    var pincode by remember(library.id, library.pincode) { mutableStateOf(library.pincode) }
    var address by remember(library.id, library.completeAddress) { mutableStateOf(library.completeAddress) }
    var contact by remember(library.id, library.contactNumber) { mutableStateOf(library.contactNumber) }
    var openingTime by remember(library.id, library.openingTime) { mutableStateOf(library.openingTime) }
    var closingTime by remember(library.id, library.closingTime) { mutableStateOf(library.closingTime) }
    var totalSeats by remember(library.id, library.totalSeats) { mutableStateOf(library.totalSeats.toString()) }
    var availableSeats by remember(library.id, library.availableSeats) { mutableStateOf(library.availableSeats.toString()) }
    var monthlyFee by remember(library.id, library.monthlyFee) { mutableStateOf(library.monthlyFee.toString()) }
    var hourlyFee by remember(library.id, library.hourlyFee) { mutableStateOf(library.hourlyFee.toString()) }
    var selectedFacilities by remember(library.id, library.facilities) { mutableStateOf(library.facilities.toSet()) }
    var coverPhotoBase64 by remember(library.id, library.coverPhotoBase64) { mutableStateOf(library.coverPhotoBase64) }
    var galleryPhotos by remember(library.id, library.galleryPhotosBase64) { mutableStateOf(library.galleryPhotosBase64) }
    var active by remember(library.id, library.active) { mutableStateOf(library.active) }
    var referralEnabled by remember(library.id, library.referralProgramEnabled) {
        mutableStateOf(library.referralProgramEnabled)
    }
    var referralRewardOffer by remember(library.id, library.referralRewardOffer) {
        mutableStateOf(library.referralRewardOffer)
    }
    var referralRewardAmountText by remember(library.id, library.referralRewardAmountInr) {
        mutableStateOf(
            if (library.referralRewardAmountInr > 0L) library.referralRewardAmountInr.toString() else ""
        )
    }
    var photoBusy by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var detailsValidationError by remember { mutableStateOf<String?>(null) }

    var editingPlan by remember { mutableStateOf<LibraryPlan?>(null) }
    var showAddPlanDialog by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy || photoBusy,
        onDismiss = { pendingConfirm = null }
    )

    val districts = remember(state) { IndiaLocations.districtsFor(state) }

    val coverPicker = rememberReliableImagePicker(
        maxDimensionPx = 720,
        maxBytes = 140_000,
        onLoadingChanged = { photoBusy = it },
        onSuccess = { encoded ->
            photoError = null
            coverPhotoBase64 = encoded
            onSaveLibraryPhotos(library.id, encoded, galleryPhotos, "Cover photo uploaded & saved!")
        },
        onError = { photoError = it }
    )

    val galleryPicker = rememberReliableImagePicker(
        maxDimensionPx = 640,
        maxBytes = 85_000,
        onLoadingChanged = { photoBusy = it },
        onSuccess = { encoded ->
            photoError = null
            if (galleryPhotos.size < 3) {
                val updated = galleryPhotos + encoded
                galleryPhotos = updated
                onSaveLibraryPhotos(library.id, coverPhotoBase64, updated, "Gallery photo uploaded & saved!")
            }
        },
        onError = { photoError = it }
    )

    if (showAddPlanDialog || editingPlan != null) {
        OwnerPlanEditorDialog(
            existing = editingPlan,
            busy = busy,
            onDismiss = {
                showAddPlanDialog = false
                editingPlan = null
            },
            onSave = { name, durationType, durationDays, origPrice, discount, desc, avail ->
                onSavePlan(
                    library.id,
                    editingPlan?.id,
                    name,
                    durationType,
                    durationDays,
                    origPrice,
                    discount,
                    desc,
                    avail
                ) {
                    showAddPlanDialog = false
                    editingPlan = null
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. PLAY STORE REFERRAL LINK & QR CODE
        item(key = "owner_library_tab_referral_qr") {
            OwnerLibraryReferralCard(library = library)
        }

        // 0B. OWNER-CONTROLLED STUDENT REFERRAL PROGRAM
        item(key = "owner_student_referral_program_card") {
            val rewardPresets = remember {
                listOf(
                    "₹100 Off Next Month Fee" to 100L,
                    "7 Days Free Extension" to 0L,
                    "₹150 Cashback" to 150L,
                    "₹50 Off Seat Fee" to 50L
                )
            }
            StudySpaceCard(modifier = Modifier.testTag("owner_student_referral_program_card")) {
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
                            contentDescription = "Student Referral Offer",
                            tint = PurpleAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Student Referral Wallet Offer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "1 Point = ₹1 • Points auto-credit on activation; students redeem 1 FREE month when points reach monthly fee",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = referralEnabled,
                        onCheckedChange = { referralEnabled = it },
                        modifier = Modifier.testTag("owner_referral_program_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick Reward Ideas (Tap to fill)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rewardPresets.forEach { (presetLabel, presetAmt) ->
                        FilterChip(
                            selected = referralRewardOffer.equals(presetLabel, ignoreCase = true),
                            onClick = {
                                referralEnabled = true
                                referralRewardOffer = presetLabel
                                referralRewardAmountText = if (presetAmt > 0L) presetAmt.toString() else ""
                            },
                            label = { Text(presetLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = referralRewardOffer,
                    onValueChange = { referralRewardOffer = it.take(140) },
                    label = { Text("Reward for Referring Student *") },
                    placeholder = { Text("e.g., ₹100 Wallet Points per Referral") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_referral_reward_offer_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = referralRewardAmountText,
                    onValueChange = { referralRewardAmountText = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("Wallet Points per Referral (₹1 = 1 Point)") },
                    placeholder = { Text("e.g., 100") },
                    supportingText = {
                        Text("Example: If monthly fee is ₹1000 & reward is ₹100, 10 referrals = 1000 Points -> Auto 1 Free Month!")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_referral_reward_amount_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryActionButton(
                    text = "Save Student Referral Offer",
                    loading = busy,
                    testTagName = "owner_save_referral_offer_button",
                    onClick = {
                        val amt = referralRewardAmountText.toLongOrNull() ?: 0L
                        val offerClean = referralRewardOffer.trim()
                        pendingConfirm = PendingConfirmation(
                            title = "Save Referral Offer?",
                            message = if (referralEnabled) {
                                "Show \"${offerClean.ifBlank { if (amt > 0L) "₹$amt Reward" else "Referral Program Active" }}\" to all your students on StudySpace?"
                            } else {
                                "Turn OFF the Student Referral Offer for your library?"
                            },
                            onConfirm = {
                                onUpdateReferralProgram(library.id, referralEnabled, offerClean, amt)
                            }
                        )
                    }
                )
            }
        }

        // 1. LIBRARY PHOTOS SECTION (Cover + Gallery)
        item {
            StudySpaceCard {
                SectionHeader(
                    title = "Library Photos",
                    subtitle = "Upload a cover photo and up to 3 interior photos so students can inspect your study environment"
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (!photoError.isNullOrBlank()) {
                    ErrorBanner(message = photoError!!)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Base64OrDefaultImage(
                        base64 = coverPhotoBase64,
                        defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                        contentDescription = "Library cover photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { coverPicker.launchCamera() },
                        enabled = !photoBusy && !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_camera_cover_photo_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = "Take live cover photo", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (photoBusy) "..." else "Camera", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { coverPicker.launchGallery() },
                        enabled = !photoBusy && !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_pick_cover_photo_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Upload cover", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { coverPicker.launchFiles() },
                        enabled = !photoBusy && !busy,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text("Files", maxLines = 1)
                    }
                }
                if (coverPhotoBase64.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Remove Cover Photo?",
                                    message = "Remove the current cover photo of your library?",
                                    isDestructive = true,
                                    onConfirm = {
                                        coverPhotoBase64 = ""
                                        onSaveLibraryPhotos(library.id, "", galleryPhotos, "Cover photo removed.")
                                    }
                                )
                            },
                            enabled = !photoBusy && !busy
                        ) {
                            Text("Remove Cover Photo", color = StatusError)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gallery Photos (${galleryPhotos.size}/3)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (galleryPhotos.size < 3) {
                        Row {
                            TextButton(
                                onClick = { galleryPicker.launchCamera() },
                                enabled = !photoBusy && !busy,
                                modifier = Modifier.testTag("owner_camera_gallery_photo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = "Take live gallery photo", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Camera")
                            }
                            TextButton(
                                onClick = { galleryPicker.launchGallery() },
                                enabled = !photoBusy && !busy,
                                modifier = Modifier.testTag("owner_add_gallery_photo_button")
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Add gallery photo", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Gallery")
                            }
                            TextButton(
                                onClick = { galleryPicker.launchFiles() },
                                enabled = !photoBusy && !busy
                            ) {
                                Text("Files")
                            }
                        }
                    }
                }
                if (galleryPhotos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(galleryPhotos) { index, photo ->
                            Box(
                                modifier = Modifier
                                    .size(width = 128.dp, height = 92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Base64OrDefaultImage(
                                    base64 = photo,
                                    defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                                    contentDescription = "Gallery photo ${index + 1}",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(26.dp),
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    onClick = {
                                        pendingConfirm = PendingConfirmation(
                                            title = "Remove Gallery Photo?",
                                            message = "Delete gallery photo #${index + 1}?",
                                            isDestructive = true,
                                            onConfirm = {
                                                val updated = galleryPhotos.filterIndexed { i, _ -> i != index }
                                                galleryPhotos = updated
                                                onSaveLibraryPhotos(library.id, coverPhotoBase64, updated, "Gallery photo removed.")
                                            }
                                        )
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove gallery photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Photos upload and save automatically as soon as you select them.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess
                )
            }
        }

        // 1B. EXACT ON-SITE LIBRARY GPS PIN (ON-SITE ONLY — NO MANUAL TYPING)
        item(key = "owner_library_onsite_gps") {
            OnSiteLibraryGpsCard(
                currentLatitude = library.latitude,
                currentLongitude = library.longitude,
                currentAccuracyMeters = library.locationAccuracyMeters,
                libraryName = libraryName.ifBlank { library.libraryName },
                busy = busy,
                onGpsConfirmed = { result ->
                    val det = result.detectedAddress
                    if (det != null) {
                        if (state.isBlank() && det.state.isNotBlank()) state = det.state
                        if (district.isBlank() && det.district.isNotBlank()) district = det.district
                        if (city.isBlank() && det.city.isNotBlank()) city = det.city
                        if (pincode.isBlank() && det.pincode.isNotBlank()) pincode = det.pincode
                    }
                    onSaveExactGpsLocation(
                        library.id,
                        result.latitude,
                        result.longitude,
                        result.accuracyMeters,
                        det?.state.orEmpty(),
                        det?.district.orEmpty(),
                        det?.city.orEmpty(),
                        det?.pincode.orEmpty()
                    )
                }
            )
        }

        // 2. LIBRARY DETAILS & FACILITIES EDITOR
        item {
            StudySpaceCard {
                SectionHeader(title = "Library Details & Facilities")
                Spacer(modifier = Modifier.height(12.dp))

                if (!detailsValidationError.isNullOrBlank()) {
                    ErrorBanner(message = detailsValidationError!!)
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val liveBrandNameError = remember(libraryName) {
                    if (libraryName.isBlank()) null else TextFormatHelper.validateLibraryBrandName(libraryName)
                }
                OutlinedTextField(
                    value = libraryName,
                    onValueChange = {
                        libraryName = it
                        detailsValidationError = null
                    },
                    label = { Text("Library Name *") },
                    isError = liveBrandNameError != null,
                    supportingText = {
                        Text(
                            liveBrandNameError
                                ?: "Use mixed style like StudySpace, NaveenPay, eLibrary (no all small or ALL CAPS)"
                        )
                    },
                    trailingIcon = if (liveBrandNameError != null) {
                        {
                            TextButton(
                                onClick = {
                                    libraryName = TextFormatHelper.autoFixLibraryBrandName(libraryName)
                                    detailsValidationError = null
                                },
                                modifier = Modifier.testTag("owner_autofix_library_name")
                            ) {
                                Text("Fix")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("owner_library_name_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))
                com.example.ui.components.StateAndDistrictPicker(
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
                Spacer(modifier = Modifier.height(10.dp))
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
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = TextFormatHelper.toLiveTitleCase(it) },
                    label = { Text("Complete Address") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it.filter { c -> c.isDigit() }.take(15) },
                    label = { Text("Contact Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = openingTime,
                        onValueChange = { openingTime = it },
                        label = { Text("Opening Time") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = closingTime,
                        onValueChange = { closingTime = it },
                        label = { Text("Closing Time") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = totalSeats,
                        onValueChange = { totalSeats = it.filter { c -> c.isDigit() } },
                        label = { Text("Total Seats") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = availableSeats,
                        onValueChange = { availableSeats = it.filter { c -> c.isDigit() } },
                        label = { Text("Available Seats") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFee,
                        onValueChange = { monthlyFee = it.filter { c -> c.isDigit() } },
                        label = { Text("Monthly Fee (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = hourlyFee,
                        onValueChange = { hourlyFee = it.filter { c -> c.isDigit() } },
                        label = { Text("Per-Hour Fee (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Facilities",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IndiaLocations.standardFacilities.forEach { facility ->
                        val isSelected = selectedFacilities.contains(facility)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedFacilities = if (isSelected) {
                                    selectedFacilities - facility
                                } else {
                                    selectedFacilities + facility
                                }
                            },
                            label = { Text(facility) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Visible to Students", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Show this library in Student Explore search",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = active, onCheckedChange = { active = it })
                }

                Spacer(modifier = Modifier.height(16.dp))
                PrimaryActionButton(
                    text = "Save Library Changes",
                    loading = busy || photoBusy,
                    testTagName = "owner_save_library_button",
                    onClick = {
                        val brandErr = TextFormatHelper.validateLibraryBrandName(libraryName)
                        if (brandErr != null) {
                            detailsValidationError = brandErr
                            return@PrimaryActionButton
                        }
                        detailsValidationError = null
                        pendingConfirm = PendingConfirmation(
                            title = "Save Library Changes?",
                            message = "Update your library details, seat count, fees, and facilities?",
                            onConfirm = {
                                onSaveLibrary(
                                    library.id,
                                    libraryName,
                                    description,
                                    state,
                                    district,
                                    city,
                                    pincode,
                                    address,
                                    contact,
                                    openingTime,
                                    closingTime,
                                    totalSeats.toLongOrNull() ?: 0L,
                                    availableSeats.toLongOrNull() ?: 0L,
                                    selectedFacilities.toList(),
                                    monthlyFee.toLongOrNull() ?: 0L,
                                    hourlyFee.toLongOrNull() ?: 0L,
                                    coverPhotoBase64,
                                    galleryPhotos,
                                    active
                                )
                            }
                        )
                    }
                )
            }
        }

        // 3. MANAGE FEES & PLANS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionHeader(
                        title = "Fee Plans (${plans.size})",
                        subtitle = "Price changes apply only to new admissions and renewals"
                    )
                }
                Button(
                    onClick = { showAddPlanDialog = true },
                    modifier = Modifier.testTag("owner_add_plan_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Plan", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Plan")
                }
            }
        }

        if (plans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.MonetizationOn,
                    title = "No Fee Plans Yet",
                    message = "Add Per Hour, Daily, Monthly, 3-Month, 6-Month, or 12-Month plans so students can apply."
                )
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.planName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${plan.parsedDurationType.label} • ${plan.durationDays} days",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (plan.available) "Active" else "Hidden",
                                tone = if (plan.available) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Final: ${AccountingEngine.formatInr(plan.finalPrice)}  (Original: ${AccountingEngine.formatInr(plan.originalPrice)}, Discount: ${AccountingEngine.formatInr(plan.discountAmount)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = IndigoPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (plan.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(plan.description, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = { editingPlan = plan }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit plan", tint = IndigoPrimary)
                            }
                            IconButton(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Delete Fee Plan?",
                                        message = "Permanently delete \"${plan.planName}\" (${AccountingEngine.formatInr(plan.finalPrice)})?",
                                        isDestructive = true,
                                        onConfirm = { onDeletePlan(library.id, plan.id) }
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete plan", tint = StatusError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerPlanEditorDialog(
    existing: LibraryPlan?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Long, Long, String, Boolean) -> Unit
) {
    var planName by remember { mutableStateOf(existing?.planName ?: "") }
    var durationType by remember { mutableStateOf(existing?.parsedDurationType ?: PlanDurationType.MONTHLY) }
    var durationDays by remember { mutableStateOf((existing?.durationDays ?: 30L).toString()) }
    var originalPrice by remember { mutableStateOf((existing?.originalPrice ?: 0L).let { if (it == 0L) "" else it.toString() }) }
    var discountAmount by remember { mutableStateOf((existing?.discountAmount ?: 0L).toString()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val computedFinal = AccountingEngine.calculatePlanFinalPrice(
        originalPrice.toLongOrNull() ?: 0L,
        discountAmount.toLongOrNull() ?: 0L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Fee Plan" else "Edit Fee Plan") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (error != null) {
                    item { ErrorBanner(message = error!!) }
                }
                item {
                    OutlinedTextField(
                        value = planName,
                        onValueChange = { planName = it },
                        label = { Text("Plan Name *") },
                        placeholder = { Text("e.g., Full-Time Monthly AC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    SelectableDropdownField(
                        label = "Duration Type",
                        value = durationType.label,
                        options = PlanDurationType.entries.map { it.label },
                        onOptionSelected = { label ->
                            val picked = PlanDurationType.entries.first { it.label == label }
                            durationType = picked
                            durationDays = picked.defaultDays.toString()
                        }
                    )
                }
                item {
                    OutlinedTextField(
                        value = durationDays,
                        onValueChange = { durationDays = it.filter { c -> c.isDigit() } },
                        label = { Text("Duration (Days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = originalPrice,
                            onValueChange = { originalPrice = it.filter { c -> c.isDigit() } },
                            label = { Text("Original (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = discountAmount,
                            onValueChange = { discountAmount = it.filter { c -> c.isDigit() } },
                            label = { Text("Discount (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Text(
                        text = "Final Student Price: ${AccountingEngine.formatInr(computedFinal)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = IndigoPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Plan Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Available for new admissions")
                        Switch(checked = available, onCheckedChange = { available = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val priceVal = originalPrice.toLongOrNull() ?: 0L
                    val discVal = discountAmount.toLongOrNull() ?: 0L
                    val daysVal = durationDays.toLongOrNull() ?: durationType.defaultDays.toLong()
                    when {
                        planName.trim().length < 2 -> error = "Enter a valid plan name."
                        priceVal <= 0L -> error = "Original price must be greater than ₹0."
                        discVal > priceVal -> error = "Discount cannot exceed original price."
                        else -> {
                            error = null
                            pendingConfirm = PendingConfirmation(
                                title = if (existing == null) "Create Fee Plan?" else "Save Fee Plan Changes?",
                                message = "Save \"${planName.trim()}\" at ${AccountingEngine.formatInr(computedFinal)} for ${daysVal.coerceAtLeast(1L)} day(s)?",
                                onConfirm = {
                                    onSave(
                                        planName.trim(),
                                        durationType.name,
                                        daysVal.coerceAtLeast(1L),
                                        priceVal,
                                        discVal,
                                        description.trim(),
                                        available
                                    )
                                }
                            )
                        }
                    }
                }
            ) {
                Text("Save Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

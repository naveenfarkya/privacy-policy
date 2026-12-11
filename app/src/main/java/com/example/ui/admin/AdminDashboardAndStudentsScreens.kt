package com.example.ui.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAlert
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.Library
import com.example.data.model.OwnerSubscription
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.AdminDirectoryHelper
import com.example.domain.AdminUnifiedStudentRow
import com.example.domain.ExpiryReminderHelper
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PaymentDueAlertCard
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PendingWhatsAppMessage
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.WhatsAppConfirmDialog
import com.example.ui.components.WhatsAppRemindButton
import com.example.ui.components.accountStatusTone
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.components.formatDateShort
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TealTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardTab(
    users: List<UserProfile>,
    libraries: List<Library>,
    admissions: List<Admission>,
    ownerSubscriptions: List<OwnerSubscription>,
    subscriptionPayments: List<SubscriptionPayment>,
    alerts: List<AdminAlert>,
    nonAdminRecordsCount: Int,
    busy: Boolean,
    onJumpToAllLibraries: () -> Unit,
    onJumpToPendingLibraries: () -> Unit,
    onJumpToSubscriptions: () -> Unit,
    onJumpToStudents: (String?) -> Unit,
    onJumpToSettings: () -> Unit,
    onOpenBroadcastDialog: () -> Unit = {},
    onFreshResetApp: () -> Unit,
    onMarkAlertRead: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingWhatsApp by remember { mutableStateOf<PendingWhatsAppMessage?>(null) }
    var showExpiringDialog by remember { mutableStateOf(false) }
    var showRevenueBreakdownDialog by remember { mutableStateOf(false) }
    var showAllLibrariesDialog by remember { mutableStateOf(false) }
    var inspectAlert by remember { mutableStateOf<AdminAlert?>(null) }

    val unifiedStudents = remember(users, admissions) {
        AdminDirectoryHelper.buildUnifiedStudents(users, admissions)
    }
    val studentCountsByLib = remember(unifiedStudents) {
        AdminDirectoryHelper.countStudentsByLibrary(unifiedStudents)
    }

    val librariesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = AdminDirectoryHelper.generateAdminLibrariesCsv(
                    libraries = libraries,
                    unifiedStudents = unifiedStudents,
                    subscriptions = ownerSubscriptions,
                    users = users
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Libraries CSV saved (${libraries.size} libraries)!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not save CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val studentsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = AdminDirectoryHelper.generateAdminStudentsCsv(unifiedStudents)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Students CSV saved (${unifiedStudents.size} students)!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not save CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    WhatsAppConfirmDialog(
        pending = pendingWhatsApp,
        onDismiss = { pendingWhatsApp = null }
    )

    val approvedLibraries = libraries.count { it.parsedApprovalStatus == ApprovalStatus.APPROVED }
    val pendingLibraries = libraries.count { it.parsedApprovalStatus == ApprovalStatus.PENDING_APPROVAL }
    val pendingSubPayments = subscriptionPayments.count {
        it.parsedStatus == SubscriptionPaymentStatus.PENDING_VERIFICATION
    }
    val totalSubRevenue = subscriptionPayments
        .filter { it.parsedStatus == SubscriptionPaymentStatus.APPROVED }
        .sumOf { it.amount }
    val activeTrialCount = ownerSubscriptions.count {
        it.parsedPlanType == SubscriptionPlanType.FREE_TRIAL && it.isPanelUnlocked()
    }
    val activePaidCount = ownerSubscriptions.count {
        it.parsedPlanType != SubscriptionPlanType.FREE_TRIAL && it.isPanelUnlocked()
    }
    val unreadAlertsCount = alerts.count { !it.read }

    val usersByUid = remember(users) { users.associateBy { it.uid } }
    val subsByOwner = remember(ownerSubscriptions) { ownerSubscriptions.associateBy { it.ownerId } }
    val expiringOwnerPlans = remember(libraries, subsByOwner, usersByUid) {
        libraries.mapNotNull { lib ->
            val sub = subsByOwner[lib.ownerId] ?: return@mapNotNull null
            val endTs = sub.subscriptionEndDate ?: sub.trialEndDate ?: return@mapNotNull null
            val endDate = endTs.toDate()
            if (!ExpiryReminderHelper.isExpiringWithinWindowOrExpired(endDate)) return@mapNotNull null
            val daysLeft = ExpiryReminderHelper.daysUntilExpiry(endDate) ?: 0L
            val ownerPhone = lib.contactNumber.ifBlank { usersByUid[lib.ownerId]?.mobileNumber.orEmpty() }
            Triple(lib, sub, Pair(daysLeft, ownerPhone))
        }.sortedBy { it.third.first }
    }

    val sortedLibraries = remember(libraries, studentCountsByLib) {
        libraries.sortedByDescending { studentCountsByLib[it.id] ?: 0 }
    }
    val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date()) }

    if (showRevenueBreakdownDialog) {
        AlertDialog(
            onDismissRequest = { showRevenueBreakdownDialog = false },
            title = { Text("Platform Summary", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow("Total Libraries", libraries.size.toString(), boldValue = true)
                    KeyValueRow("Live / Approved", approvedLibraries.toString())
                    KeyValueRow("Pending Approval", pendingLibraries.toString())
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow("Paid Active Plans", activePaidCount.toString(), boldValue = true)
                    KeyValueRow("Free Trial Libraries", activeTrialCount.toString())
                    KeyValueRow("Pending UPI UTRs", pendingSubPayments.toString())
                    KeyValueRow("Total Revenue", AccountingEngine.formatInr(totalSubRevenue), valueColor = StatusSuccess, boldValue = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow("Total Students", unifiedStudents.size.toString(), boldValue = true)
                    KeyValueRow("Unread Alerts", unreadAlertsCount.toString())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevenueBreakdownDialog = false
                        onJumpToSubscriptions()
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Open Plans")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevenueBreakdownDialog = false }) { Text("Close") }
            }
        )
    }

    if (showExpiringDialog) {
        AlertDialog(
            onDismissRequest = { showExpiringDialog = false },
            title = {
                Text(
                    text = "Expiring Plans (${expiringOwnerPlans.size})",
                    fontWeight = FontWeight.Bold,
                    color = StatusError
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(expiringOwnerPlans, key = { it.first.id }) { (lib, sub, meta) ->
                        val daysLeft = meta.first
                        val ownerPhone = meta.second
                        val expiryLabel = formatDateShort(sub.subscriptionEndDate ?: sub.trialEndDate)
                        val badgeLabel = when {
                            daysLeft < 0L -> "Expired ${-daysLeft}d ago"
                            daysLeft == 0L -> "Expires Today"
                            else -> "Expires in ${daysLeft}d"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lib.libraryName.ifBlank { lib.ownerName },
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StatusPill(
                                        text = badgeLabel,
                                        tone = if (daysLeft <= 0L) StatusTone.ERROR else StatusTone.WARNING
                                    )
                                }
                                Text(
                                    text = "${lib.ownerName} • ${sub.displayPlanName()} • Valid till $expiryLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                WhatsAppRemindButton(
                                    text = "Send WhatsApp Reminder",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_home_wa_remind_${lib.id}"),
                                    onClick = {
                                        pendingWhatsApp = PendingWhatsAppMessage(
                                            recipientName = "${lib.ownerName} (${lib.libraryName})",
                                            phoneNumber = ownerPhone,
                                            title = "Send Plan Expiry Reminder?",
                                            message = ExpiryReminderHelper.buildOwnerPlanExpiryMessage(
                                                ownerName = lib.ownerName,
                                                libraryName = lib.libraryName,
                                                planLabel = sub.displayPlanName(),
                                                expiryDateLabel = expiryLabel,
                                                daysLeft = daysLeft
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExpiringDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAllLibrariesDialog) {
        AlertDialog(
            onDismissRequest = { showAllLibrariesDialog = false },
            title = { Text("Students by Library (${libraries.size})", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sortedLibraries, key = { it.id }) { lib ->
                        val count = studentCountsByLib[lib.id] ?: 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showAllLibrariesDialog = false
                                    onJumpToStudents(lib.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lib.libraryName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${lib.city.ifBlank { lib.district }} • ${lib.parsedApprovalStatus.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = "$count",
                                    tone = if (count > 0) StatusTone.SUCCESS else StatusTone.INFO
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllLibrariesDialog = false }) { Text("Close") }
            }
        )
    }

    if (inspectAlert != null) {
        val alert = inspectAlert!!
        AlertDialog(
            onDismissRequest = { inspectAlert = null },
            title = { Text(alert.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(alert.message, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = formatDateShort(alert.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectAlert = null }) { Text("Close") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Hero Card (Essential summary + 2 actions only)
        item {
            GradientBannerCard {
                Text(
                    text = "StudySpace Admin",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${libraries.size} Libraries • ${unifiedStudents.size} Students • ${AccountingEngine.formatInr(totalSubRevenue)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onJumpToSubscriptions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_quick_payment_approvals_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = IndigoPrimary
                        )
                    ) {
                        Text(
                            text = if (pendingSubPayments > 0) "Verify UPI ($pendingSubPayments)" else "Plans & Offers",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onOpenBroadcastDialog,
                        enabled = !busy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_home_send_notification_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "Send Notification",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notify Users", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }

        // 2. Clean 2x2 Core KPI Grid (All Tappable)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = if (pendingLibraries > 0) "Libraries ($pendingLibraries pending)" else "Libraries",
                        value = libraries.size.toString(),
                        icon = Icons.Rounded.LocalLibrary,
                        accentColor = TealTertiary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (pendingLibraries > 0) onJumpToPendingLibraries() else onJumpToAllLibraries()
                            }
                            .testTag("admin_quick_library_approvals_button")
                    )
                    KpiMetricCard(
                        title = "Total Students",
                        value = unifiedStudents.size.toString(),
                        icon = Icons.Rounded.Groups,
                        accentColor = PurpleAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onJumpToStudents(null) }
                            .testTag("admin_quick_students_by_library_button")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Pending UPI",
                        value = pendingSubPayments.toString(),
                        icon = Icons.Rounded.Verified,
                        accentColor = if (pendingSubPayments > 0) StatusWarning else StatusSuccess,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onJumpToSubscriptions() }
                    )
                    KpiMetricCard(
                        title = "Revenue (Tap info)",
                        value = AccountingEngine.formatInr(totalSubRevenue),
                        icon = Icons.Rounded.MonetizationOn,
                        accentColor = StatusSuccess,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showRevenueBreakdownDialog = true }
                            .testTag("admin_kpi_revenue_summary")
                    )
                }
            }
        }

        // 3. Compact Attention Strip for Expiring Plans (Tap to open list)
        if (expiringOwnerPlans.isNotEmpty()) {
            item {
                Surface(
                    onClick = { showExpiringDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    color = StatusError.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_expiring_plans_whatsapp_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Expiring plans",
                                tint = StatusError,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${expiringOwnerPlans.size} Owner Plan${if (expiringOwnerPlans.size == 1) "" else "s"} Expiring Soon",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusError
                                )
                                Text(
                                    text = "Tap to view details & send WhatsApp reminder",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open expiring plans",
                            tint = StatusError
                        )
                    }
                }
            }
        }

        // 4. Compact Exports Card (Single sleek row)
        item {
            StudySpaceCard(modifier = Modifier.testTag("admin_download_csv_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Export CSV",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Excel Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            librariesCsvLauncher.launch("StudySpace_Libraries_$dateTag.csv")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_download_libraries_csv_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download Libraries CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Libraries (${libraries.size})", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            studentsCsvLauncher.launch("StudySpace_Students_$dateTag.csv")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_download_students_csv_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download Students CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Students (${unifiedStudents.size})", maxLines = 1)
                    }
                }
            }
        }

        // 5. Compact Top Libraries Preview (Shows top 3 only; tap for all or filter)
        if (sortedLibraries.isNotEmpty()) {
            item {
                StudySpaceCard(modifier = Modifier.testTag("admin_home_library_student_counts_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Libraries (${libraries.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                if (sortedLibraries.size > 3) {
                                    showAllLibrariesDialog = true
                                } else {
                                    onJumpToAllLibraries()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(if (sortedLibraries.size > 3) "See All (${libraries.size})" else "Manage")
                        }
                    }
                    sortedLibraries.take(3).forEachIndexed { index, lib ->
                        val count = studentCountsByLib[lib.id] ?: 0
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        } else {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpToStudents(lib.id) }
                                .padding(vertical = 2.dp)
                                .testTag("admin_home_lib_count_${lib.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lib.libraryName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = lib.city.ifBlank { lib.district }.ifBlank { lib.parsedApprovalStatus.label },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = "$count Student${if (count == 1) "" else "s"}",
                                    tone = if (count > 0) StatusTone.SUCCESS else StatusTone.INFO
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Filter library students",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Compact Recent Alerts (Max 2 items; tap item for details)
        if (alerts.isNotEmpty()) {
            item {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recent Alerts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (unreadAlertsCount > 0) {
                            StatusPill("$unreadAlertsCount Unread", StatusTone.WARNING)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    alerts.take(2).forEachIndexed { idx, alert ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!alert.read) onMarkAlertRead(alert.id)
                                    inspectAlert = alert
                                }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (!alert.read) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = alert.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "View alert",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class AdminStudentPayFilter { ALL, PAID, DUE_OR_UNPAID, PENDING_VERIFY }

private data class LibraryStudentSafeRow(
    val libraryId: String,
    val libraryName: String,
    val city: String,
    val totalStudents: Int,
    val paidStudents: Int,
    val dueStudents: Int
)

private const val FILTER_NOT_ENROLLED = "__NOT_ENROLLED__"

@Composable
fun AdminStudentsListContent(
    users: List<UserProfile>,
    libraries: List<Library>,
    admissions: List<Admission>,
    busy: Boolean,
    initialLibraryFilterId: String? = null,
    onUpdateUserStatus: (String, AccountStatus) -> Unit,
    onDeleteStudent: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var payFilter by remember { mutableStateOf(AdminStudentPayFilter.ALL) }
    var selectedLibraryFilter by remember(initialLibraryFilterId) { mutableStateOf(initialLibraryFilterId) }
    var showLibraryPickerDialog by remember { mutableStateOf(false) }
    var selectedStudentKey by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    LaunchedEffect(initialLibraryFilterId) {
        if (initialLibraryFilterId != null) {
            selectedLibraryFilter = initialLibraryFilterId
        }
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val unifiedStudents = remember(users, admissions) {
        AdminDirectoryHelper.buildUnifiedStudents(users, admissions)
    }

    val enrichedRows = remember(unifiedStudents) {
        unifiedStudents.map { row ->
            val activeAdm = row.admissions.firstOrNull { it.parsedStatus == AdmissionStatus.ACTIVE }
            val primaryAdm = activeAdm ?: row.admissions.firstOrNull()
            val dueInfo = primaryAdm?.let { evaluateAdmissionPaymentDue(it) }
            val hasPaid = row.admissions.any {
                it.paymentProcessed || it.parsedStatus == AdmissionStatus.ACTIVE || it.parsedStatus == AdmissionStatus.APPROVED
            }
            val totalPaid = row.admissions
                .filter { it.paymentProcessed || it.parsedStatus == AdmissionStatus.ACTIVE || it.parsedStatus == AdmissionStatus.APPROVED }
                .sumOf { it.finalPayableAmount }
            Triple(row, primaryAdm, Triple(dueInfo, hasPaid, totalPaid))
        }
    }

    val librarySafeList = remember(libraries, enrichedRows) {
        val knownIds = libraries.map { it.id }.toSet()
        val libraryEntries = libraries.map { lib ->
            val rows = enrichedRows.filter { lib.id in it.first.libraryIds }
            val paid = rows.count { it.third.first?.isDue == false && it.second?.parsedStatus == AdmissionStatus.ACTIVE }
            val due = rows.count { it.third.first?.isDue == true || it.second?.parsedStatus == AdmissionStatus.PENDING_VERIFICATION }
            LibraryStudentSafeRow(
                libraryId = lib.id,
                libraryName = lib.libraryName,
                city = lib.city,
                totalStudents = rows.size,
                paidStudents = paid,
                dueStudents = due
            )
        }
        val extraLibIds = enrichedRows.flatMap { it.first.libraryIds }.toSet() - knownIds
        val extraEntries = extraLibIds.map { libId ->
            val rows = enrichedRows.filter { libId in it.first.libraryIds }
            val name = rows.firstOrNull()?.first?.admissions?.firstOrNull { it.libraryId == libId }?.libraryName?.ifBlank { "Library" } ?: "Library"
            val paid = rows.count { it.third.first?.isDue == false && it.second?.parsedStatus == AdmissionStatus.ACTIVE }
            val due = rows.count { it.third.first?.isDue == true || it.second?.parsedStatus == AdmissionStatus.PENDING_VERIFICATION }
            LibraryStudentSafeRow(
                libraryId = libId,
                libraryName = name,
                city = "",
                totalStudents = rows.size,
                paidStudents = paid,
                dueStudents = due
            )
        }
        (libraryEntries + extraEntries).sortedWith(
            compareByDescending<LibraryStudentSafeRow> { it.totalStudents }.thenBy { it.libraryName }
        )
    }

    val notEnrolledCount = remember(enrichedRows) {
        enrichedRows.count { it.first.libraryIds.isEmpty() }
    }

    val selectedLibraryLabel = remember(selectedLibraryFilter, librarySafeList) {
        when (selectedLibraryFilter) {
            null -> null
            FILTER_NOT_ENROLLED -> "Not Enrolled"
            else -> librarySafeList.firstOrNull { it.libraryId == selectedLibraryFilter }?.libraryName ?: "Library"
        }
    }

    val filteredRows = remember(enrichedRows, search, payFilter, selectedLibraryFilter) {
        enrichedRows.filter { (row, primaryAdm, meta) ->
            val dueInfo = meta.first
            val matchesLibrary = when (selectedLibraryFilter) {
                null -> true
                FILTER_NOT_ENROLLED -> row.libraryIds.isEmpty()
                else -> selectedLibraryFilter in row.libraryIds
            }
            val matchesSearch = search.isBlank() ||
                row.fullName.contains(search.trim(), ignoreCase = true) ||
                row.mobileNumber.contains(search.trim(), ignoreCase = true) ||
                row.cityState.contains(search.trim(), ignoreCase = true) ||
                row.email.contains(search.trim(), ignoreCase = true) ||
                row.libraryNames.any { it.contains(search.trim(), ignoreCase = true) }

            val matchesFilter = when (payFilter) {
                AdminStudentPayFilter.ALL -> true
                AdminStudentPayFilter.PAID -> primaryAdm != null && dueInfo?.isDue == false && primaryAdm.parsedStatus == AdmissionStatus.ACTIVE
                AdminStudentPayFilter.DUE_OR_UNPAID -> primaryAdm == null || dueInfo?.isDue == true
                AdminStudentPayFilter.PENDING_VERIFY -> primaryAdm?.parsedStatus == AdmissionStatus.PENDING_VERIFICATION
            }
            matchesLibrary && matchesSearch && matchesFilter
        }
    }

    val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date()) }
    val exportFilteredStudentsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val rowsToExport = filteredRows.map { it.first }
                val csv = AdminDirectoryHelper.generateAdminStudentsCsv(rowsToExport)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Students CSV saved (${rowsToExport.size} students)!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not save CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Library Filter Picker Dialog (Replaces bulky inline vertical table)
    if (showLibraryPickerDialog) {
        AlertDialog(
            onDismissRequest = { showLibraryPickerDialog = false },
            title = { Text("Filter by Library", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        val allSelected = selectedLibraryFilter == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (allSelected) IndigoContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = if (allSelected) BorderStroke(1.dp, IndigoPrimary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedLibraryFilter = null
                                    showLibraryPickerDialog = false
                                }
                                .testTag("safe_list_all_libraries")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "All Libraries (${libraries.size})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (allSelected) IndigoPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                StatusPill("${unifiedStudents.size}", StatusTone.INFO)
                            }
                        }
                    }
                    items(librarySafeList, key = { it.libraryId }) { row ->
                        val isSelected = selectedLibraryFilter == row.libraryId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) IndigoContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) IndigoPrimary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedLibraryFilter = row.libraryId
                                    showLibraryPickerDialog = false
                                }
                                .testTag("safe_list_library_${row.libraryId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.libraryName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isSelected) IndigoPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${row.paidStudents} Paid • ${row.dueStudents} Due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.dueStudents > 0) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = "${row.totalStudents}",
                                    tone = if (row.totalStudents > 0) StatusTone.SUCCESS else StatusTone.INFO
                                )
                            }
                        }
                    }
                    if (notEnrolledCount > 0) {
                        item {
                            val isSelected = selectedLibraryFilter == FILTER_NOT_ENROLLED
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) IndigoContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (isSelected) IndigoPrimary else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedLibraryFilter = FILTER_NOT_ENROLLED
                                        showLibraryPickerDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Not Enrolled Yet", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    StatusPill("$notEnrolledCount", StatusTone.WARNING)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLibraryPickerDialog = false }) { Text("Close") }
            }
        )
    }

    // Full Student Details Dialog (Opens when Admin taps any student row)
    val selectedEntry = remember(selectedStudentKey, enrichedRows) {
        selectedStudentKey?.let { key ->
            enrichedRows.firstOrNull { (it.first.registeredUser?.uid ?: it.first.mobileNumber.ifBlank { it.first.fullName }) == key }
        }
    }
    if (selectedEntry != null) {
        val (row, primaryAdm, meta) = selectedEntry
        val dueInfo = meta.first
        val hasPaid = meta.second
        val totalPaid = meta.third
        val studentUser = row.registeredUser
        val paymentBadgeLabel = when {
            primaryAdm == null -> "Unpaid"
            dueInfo != null -> dueInfo.badgeLabel
            hasPaid -> "Paid"
            else -> "Unpaid"
        }
        val paymentBadgeTone = when {
            primaryAdm == null -> StatusTone.ERROR
            dueInfo != null -> dueInfo.badgeTone
            hasPaid -> StatusTone.SUCCESS
            else -> StatusTone.ERROR
        }

        AlertDialog(
            onDismissRequest = { selectedStudentKey = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.fullName.ifBlank { "Student" },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = if (row.isWalkInOnly) "Walk-In" else (studentUser?.parsedStatus?.label ?: row.accountStatusLabel),
                        tone = if (row.isWalkInOnly) StatusTone.INFO else accountStatusTone(studentUser?.parsedStatus ?: AccountStatus.ACTIVE)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (row.mobileNumber.isNotBlank()) KeyValueRow("Mobile", row.mobileNumber, boldValue = true)
                    if (row.email.isNotBlank()) KeyValueRow("Email", row.email)
                    if (row.cityState.isNotBlank()) KeyValueRow("Location", row.cityState)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow(
                        label = "Library",
                        value = row.libraryNames.joinToString(", ").ifBlank { "Not Enrolled" },
                        valueColor = if (row.libraryNames.isNotEmpty()) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        boldValue = true
                    )
                    if (primaryAdm != null) KeyValueRow("Active Plan", primaryAdm.planName)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Payment Status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        StatusPill(paymentBadgeLabel, paymentBadgeTone)
                    }
                    KeyValueRow(
                        label = "Total Paid",
                        value = AccountingEngine.formatInr(totalPaid),
                        valueColor = if (totalPaid > 0) StatusSuccess else StatusError,
                        boldValue = true
                    )
                    if (primaryAdm?.expiryDate != null) {
                        KeyValueRow("Next Fee Due", formatDateShort(primaryAdm.nextFeeDueDate ?: primaryAdm.expiryDate))
                    }

                    if (dueInfo?.isDue == true) {
                        Spacer(modifier = Modifier.height(4.dp))
                        PaymentDueAlertCard(
                            title = dueInfo.alertTitle,
                            message = dueInfo.alertMessage,
                            isError = true
                        )
                    }

                    if (row.admissions.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Text(
                            text = "Admissions History (${row.admissions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        row.admissions.forEach { adm ->
                            val d = evaluateAdmissionPaymentDue(adm)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = adm.libraryName,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(d.badgeLabel, d.badgeTone)
                                    }
                                    Text(
                                        text = "${adm.planName} • ${AccountingEngine.formatInr(adm.finalPayableAmount)} • ${formatDateShort(adm.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (studentUser != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (studentUser.parsedStatus == AccountStatus.ACTIVE) {
                                OutlinedButton(
                                    onClick = {
                                        pendingConfirm = PendingConfirmation(
                                            title = "Suspend Student?",
                                            message = "Are you sure you want to suspend ${studentUser.fullName.ifBlank { "this student" }}'s account?",
                                            isDestructive = true,
                                            onConfirm = {
                                                onUpdateUserStatus(studentUser.uid, AccountStatus.SUSPENDED)
                                                selectedStudentKey = null
                                            }
                                        )
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, StatusWarning),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Suspend", color = StatusWarning)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        pendingConfirm = PendingConfirmation(
                                            title = "Activate Student?",
                                            message = "Activate ${studentUser.fullName.ifBlank { "this student" }}'s account?",
                                            onConfirm = {
                                                onUpdateUserStatus(studentUser.uid, AccountStatus.ACTIVE)
                                                selectedStudentKey = null
                                            }
                                        )
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Activate")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Delete Student?",
                                        message = "Permanently remove ${studentUser.fullName.ifBlank { "this student" }} and all their library admissions?",
                                        isDestructive = true,
                                        onConfirm = {
                                            onDeleteStudent(studentUser)
                                            selectedStudentKey = null
                                        }
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, StatusError),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Delete", color = StatusError)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStudentKey = null }) { Text("Close") }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Compact Header + CSV button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Students (${filteredRows.size}/${unifiedStudents.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = {
                    exportFilteredStudentsCsvLauncher.launch("StudySpace_Students_$dateTag.csv")
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("admin_students_tab_download_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = "Download Students CSV", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSV (${filteredRows.size})")
            }
        }

        // Clean Search Field
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search name, mobile, or library") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search students") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_students_search_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        // Compact Library Dropdown Chip + Payment Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedLibraryFilter != null,
                    onClick = { showLibraryPickerDialog = true },
                    label = { Text(selectedLibraryLabel ?: "All Libraries") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose library filter",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("admin_library_wise_safe_list_card")
                )
            }
            item {
                FilterChip(
                    selected = payFilter == AdminStudentPayFilter.ALL,
                    onClick = { payFilter = AdminStudentPayFilter.ALL },
                    label = { Text("All") }
                )
            }
            item {
                FilterChip(
                    selected = payFilter == AdminStudentPayFilter.PAID,
                    onClick = { payFilter = AdminStudentPayFilter.PAID },
                    label = { Text("Paid") }
                )
            }
            item {
                FilterChip(
                    selected = payFilter == AdminStudentPayFilter.DUE_OR_UNPAID,
                    onClick = { payFilter = AdminStudentPayFilter.DUE_OR_UNPAID },
                    label = { Text("Due") },
                    modifier = Modifier.testTag("admin_students_filter_due")
                )
            }
            item {
                FilterChip(
                    selected = payFilter == AdminStudentPayFilter.PENDING_VERIFY,
                    onClick = { payFilter = AdminStudentPayFilter.PENDING_VERIFY },
                    label = { Text("Pending") }
                )
            }
        }

        if (filteredRows.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Groups,
                title = "No Students Found",
                message = "Try changing the library filter, payment status, or search term."
            )
        } else {
            filteredRows.forEach { (row, primaryAdm, meta) ->
                val dueInfo = meta.first
                val hasPaid = meta.second
                val rowKey = row.registeredUser?.uid ?: row.mobileNumber.ifBlank { row.fullName }

                val paymentBadgeLabel = when {
                    primaryAdm == null -> "Unpaid"
                    dueInfo != null -> dueInfo.badgeLabel
                    hasPaid -> "Paid"
                    else -> "Unpaid"
                }
                val paymentBadgeTone = when {
                    primaryAdm == null -> StatusTone.ERROR
                    dueInfo != null -> dueInfo.badgeTone
                    hasPaid -> StatusTone.SUCCESS
                    else -> StatusTone.ERROR
                }
                val subtitle = buildString {
                    append(row.libraryNames.firstOrNull() ?: "Not Enrolled")
                    if (row.libraryNames.size > 1) append(" +${row.libraryNames.size - 1}")
                    if (row.mobileNumber.isNotBlank()) append(" • ${row.mobileNumber}")
                }

                // Minimalist 2-line Card — Tap for Full Details & Actions
                Surface(
                    onClick = { selectedStudentKey = rowKey },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_student_row_$rowKey")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.fullName.ifBlank { "Student" },
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(text = paymentBadgeLabel, tone = paymentBadgeTone)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "View student details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

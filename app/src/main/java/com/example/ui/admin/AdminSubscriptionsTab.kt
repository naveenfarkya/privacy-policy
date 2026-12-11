package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Library
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.ExpiryReminderHelper
import com.example.domain.SoftwarePlanPricingEngine
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PendingWhatsAppMessage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.WhatsAppConfirmDialog
import com.example.ui.components.WhatsAppRemindButton
import com.example.ui.components.formatDateShort
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private enum class AdminSubSection { PENDING_UPI, ALL_PLANS, MANAGE_PLANS, HISTORY }

@Composable
fun AdminSubscriptionsTab(
    users: List<UserProfile>,
    libraries: List<Library>,
    subscriptions: List<OwnerSubscription>,
    payments: List<SubscriptionPayment>,
    softwarePlans: List<SoftwarePlan>,
    platformConfig: PlatformConfig,
    busy: Boolean,
    onApprovePayment: (SubscriptionPayment, String) -> Unit,
    onRejectPayment: (SubscriptionPayment, String) -> Unit,
    onActivatePlanManually: (String, String, String, String, SubscriptionPlanType, SoftwarePlan?) -> Unit,
    onRemovePlan: (String, String) -> Unit,
    onSaveSoftwarePlan: (SoftwarePlan, () -> Unit) -> Unit,
    onDeleteSoftwarePlan: (SoftwarePlan) -> Unit,
    onSavePlatformConfig: (PlatformConfig) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var section by remember { mutableStateOf(AdminSubSection.PENDING_UPI) }
    var rejectTarget by remember { mutableStateOf<SubscriptionPayment?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var copiedUtrId by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    var pendingWhatsApp by remember { mutableStateOf<PendingWhatsAppMessage?>(null) }
    var showPlanEditor by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<SoftwarePlan?>(null) }
    var showFestivalOfferDialog by remember { mutableStateOf(false) }
    var showLoyaltyInfoDialog by remember { mutableStateOf(false) }
    var inspectPendingPay by remember { mutableStateOf<SubscriptionPayment?>(null) }
    var inspectLibraryId by remember { mutableStateOf<String?>(null) }
    var inspectHistoryPay by remember { mutableStateOf<SubscriptionPayment?>(null) }

    val catalogPlans = remember(softwarePlans) {
        SoftwarePlanPricingEngine.effectiveCatalog(softwarePlans)
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )
    WhatsAppConfirmDialog(
        pending = pendingWhatsApp,
        onDismiss = { pendingWhatsApp = null }
    )

    if (showLoyaltyInfoDialog) {
        AlertDialog(
            onDismissRequest = { showLoyaltyInfoDialog = false },
            title = { Text("Loyalty Price Lock", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "When you update plan prices (e.g., ₹299 → ₹399), only new Library Owners see the updated price. Owners who already bought an earlier subscription permanently keep their originally purchased plan & rate on renewals.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showLoyaltyInfoDialog = false }) { Text("Got it") }
            }
        )
    }

    if (showFestivalOfferDialog) {
        FestivalOfferEditorDialog(
            config = platformConfig,
            busy = busy,
            onDismiss = { showFestivalOfferDialog = false },
            onRequestSave = { updatedConfig ->
                pendingConfirm = PendingConfirmation(
                    title = if (updatedConfig.festivalOfferEnabled) "Activate Festival Offer?" else "Save Festival Offer Settings?",
                    message = if (updatedConfig.festivalOfferEnabled) {
                        "Launch \"${updatedConfig.festivalOfferTitle.ifBlank { "Festival Special Offer" }}\" (${updatedConfig.festivalDiscountPercent}% + ₹${updatedConfig.festivalFlatDiscountInr} off) live for Library Owners?"
                    } else {
                        "Save and turn off the Festival Offer banner & discount?"
                    },
                    onConfirm = {
                        onSavePlatformConfig(updatedConfig)
                        showFestivalOfferDialog = false
                    }
                )
            }
        )
    }

    if (showPlanEditor) {
        SoftwarePlanEditorDialog(
            initialPlan = editingPlan,
            canDelete = editingPlan != null && catalogPlans.size > 1,
            nextSortOrder = (catalogPlans.maxOfOrNull { it.sortOrder } ?: 0L) + 1L,
            busy = busy,
            onDismiss = {
                showPlanEditor = false
                editingPlan = null
            },
            onSave = { updated ->
                onSaveSoftwarePlan(updated) {
                    showPlanEditor = false
                    editingPlan = null
                }
            },
            onRequestDelete = { planToDelete ->
                pendingConfirm = PendingConfirmation(
                    title = "Delete Plan \"${planToDelete.planName}\"?",
                    message = "Remove \"${planToDelete.planName}\" from new Library Owners? Existing owners who already bought it will still keep their locked rate.",
                    isDestructive = true,
                    onConfirm = {
                        onDeleteSoftwarePlan(planToDelete)
                        showPlanEditor = false
                        editingPlan = null
                    }
                )
            }
        )
    }

    val pendingPayments = remember(payments) {
        payments.filter { it.parsedStatus == SubscriptionPaymentStatus.PENDING_VERIFICATION }
    }
    val historyPayments = remember(payments) {
        payments.filter { it.parsedStatus != SubscriptionPaymentStatus.PENDING_VERIFICATION }
    }
    val subsByOwner = remember(subscriptions) { subscriptions.associateBy { it.ownerId } }
    val usersByUid = remember(users) { users.associateBy { it.uid } }

    // Pending UPI Verification Detail Dialog (Opens on Tap)
    if (inspectPendingPay != null) {
        val pay = pendingPayments.firstOrNull { it.id == inspectPendingPay!!.id }
        if (pay == null) {
            inspectPendingPay = null
        } else {
            AlertDialog(
                onDismissRequest = { inspectPendingPay = null },
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pay.libraryName.ifBlank { pay.ownerName },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(AccountingEngine.formatInr(pay.amount), StatusTone.INFO)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KeyValueRow("Owner", pay.ownerName)
                        KeyValueRow("Plan", "${pay.displayPlanName()} (${pay.durationDays} days)", boldValue = true)
                        if (pay.originalAmount > pay.amount) {
                            KeyValueRow(
                                "Festival Offer",
                                "${AccountingEngine.formatInr(pay.originalAmount)} → ${AccountingEngine.formatInr(pay.amount)}"
                            )
                        }
                        KeyValueRow("Submitted", formatDateShort(pay.createdAt))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IndigoPrimary.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "UPI UTR / Transaction ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = pay.utrNumber,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary
                                    )
                                    if (copiedUtrId == pay.id) {
                                        Text("UTR copied!", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(pay.utrNumber))
                                        copiedUtrId = pay.id
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UTR", tint = IndigoPrimary)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Approve UPI Payment?",
                                        message = "Confirm UTR ${pay.utrNumber} (${AccountingEngine.formatInr(pay.amount)}) for \"${pay.libraryName.ifBlank { pay.ownerName }}\" and unlock their panel?",
                                        onConfirm = {
                                            onApprovePayment(pay, "UPI UTR verified & subscription activated")
                                            inspectPendingPay = null
                                        }
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_approve_sub_${pay.id}"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Approve")
                            }
                            OutlinedButton(
                                onClick = {
                                    rejectTarget = pay
                                    inspectPendingPay = null
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Reject", tint = StatusError, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reject", color = StatusError)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { inspectPendingPay = null }) { Text("Close") }
                }
            )
        }
    }

    // Library Subscription Detail & Actions Dialog (Opens on Tap in Libraries list)
    val inspectedLibrary = remember(inspectLibraryId, libraries) {
        inspectLibraryId?.let { id -> libraries.firstOrNull { it.id == id } }
    }
    if (inspectedLibrary != null) {
        val lib = inspectedLibrary
        val sub = subsByOwner[lib.ownerId]
        val unlocked = sub?.isPanelUnlocked() == true
        val endTs = sub?.subscriptionEndDate ?: sub?.trialEndDate
        val exactDaysLeft = ExpiryReminderHelper.daysUntilExpiry(endTs?.toDate())
        val isExpiringWithin7Days = ExpiryReminderHelper.isExpiringWithinWindowOrExpired(endTs?.toDate())
        val daysLeft = sub?.daysRemaining() ?: 0L
        val ownerPhone = lib.contactNumber.ifBlank { usersByUid[lib.ownerId]?.mobileNumber.orEmpty() }
        val expiryLabel = formatDateShort(endTs)
        val quickPlans = catalogPlans.filter { it.active }.take(2)

        AlertDialog(
            onDismissRequest = { inspectLibraryId = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lib.libraryName,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = when {
                            !unlocked -> "LOCKED"
                            isExpiringWithin7Days -> "${daysLeft}d left"
                            else -> "LIVE (${daysLeft}d)"
                        },
                        tone = when {
                            !unlocked -> StatusTone.ERROR
                            isExpiringWithin7Days -> StatusTone.WARNING
                            else -> StatusTone.SUCCESS
                        }
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyValueRow("Owner", "${lib.ownerName} • ${lib.city}")
                    if (ownerPhone.isNotBlank()) KeyValueRow("Mobile", ownerPhone)
                    KeyValueRow("Current Plan", sub?.displayPlanName() ?: "Not Started", boldValue = true)
                    KeyValueRow("Valid Until", expiryLabel)
                    if (sub?.hasGrandfatheredPriceLock() == true) {
                        KeyValueRow(
                            "Locked Rate",
                            "${sub.lockedPlanName.ifBlank { sub.displayPlanName() }} • ${AccountingEngine.formatInr(sub.lockedPriceInr)} (${sub.lockedDurationDays}d)",
                            valueColor = IndigoPrimary,
                            boldValue = true
                        )
                    }
                    if (isExpiringWithin7Days) {
                        Text(
                            text = if (exactDaysLeft != null && exactDaysLeft <= 0L) {
                                "Plan expired — send renewal reminder on WhatsApp."
                            } else {
                                "Expires in ${exactDaysLeft ?: daysLeft} day(s)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (exactDaysLeft != null && exactDaysLeft <= 0L) StatusError else StatusWarning
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    WhatsAppRemindButton(
                        text = if (isExpiringWithin7Days) "WhatsApp Expiry Reminder" else "Send WhatsApp Message",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_sub_whatsapp_${lib.id}"),
                        onClick = {
                            pendingWhatsApp = PendingWhatsAppMessage(
                                recipientName = "${lib.ownerName} (${lib.libraryName})",
                                phoneNumber = ownerPhone,
                                title = "Send WhatsApp Plan Reminder?",
                                message = ExpiryReminderHelper.buildOwnerPlanExpiryMessage(
                                    ownerName = lib.ownerName,
                                    libraryName = lib.libraryName,
                                    planLabel = sub?.displayPlanName() ?: "StudySpace Plan",
                                    expiryDateLabel = expiryLabel,
                                    daysLeft = exactDaysLeft
                                )
                            )
                        }
                    )
                    if (quickPlans.isNotEmpty()) {
                        Text(
                            text = "Manual Activation",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            quickPlans.forEach { qp ->
                                OutlinedButton(
                                    onClick = {
                                        pendingConfirm = PendingConfirmation(
                                            title = "Activate ${qp.planName}?",
                                            message = "Manually activate ${qp.planName} (${AccountingEngine.formatInr(qp.priceInr)} • ${qp.durationDays} days) for \"${lib.libraryName}\"?",
                                            onConfirm = {
                                                onActivatePlanManually(
                                                    lib.ownerId,
                                                    lib.ownerName,
                                                    lib.id,
                                                    lib.libraryName,
                                                    SubscriptionPlanType.fromRaw(qp.legacyPlanType),
                                                    qp
                                                )
                                                inspectLibraryId = null
                                            }
                                        )
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text("${AccountingEngine.formatInr(qp.priceInr)} (${qp.durationDays}d)", maxLines = 1)
                                }
                            }
                        }
                    }
                    if (sub != null) {
                        TextButton(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Remove Active Plan?",
                                    message = "Remove the active StudySpace plan for \"${lib.libraryName.ifBlank { lib.ownerName }}\"? Their panel will lock until renewal.",
                                    isDestructive = true,
                                    onConfirm = {
                                        onRemovePlan(lib.ownerId, lib.libraryName.ifBlank { lib.ownerName })
                                        inspectLibraryId = null
                                    }
                                )
                            },
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_remove_plan_${lib.ownerId}")
                        ) {
                            Text("Remove Active Plan", color = StatusError, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectLibraryId = null }) { Text("Close") }
            }
        )
    }

    // History Payment Receipt Dialog
    if (inspectHistoryPay != null) {
        val pay = inspectHistoryPay!!
        AlertDialog(
            onDismissRequest = { inspectHistoryPay = null },
            title = { Text("Payment Details", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow("Library", pay.libraryName.ifBlank { pay.ownerName }, boldValue = true)
                    KeyValueRow("Amount", AccountingEngine.formatInr(pay.amount), valueColor = StatusSuccess, boldValue = true)
                    KeyValueRow("Plan", "${pay.displayPlanName()} (${pay.durationDays}d)")
                    KeyValueRow("Status", pay.parsedStatus.label)
                    KeyValueRow("UTR", pay.utrNumber, boldValue = true)
                    KeyValueRow("Date", formatDateShort(pay.createdAt))
                    if (pay.festivalOfferTitle.isNotBlank()) KeyValueRow("Offer", pay.festivalOfferTitle)
                    if (pay.adminNote.isNotBlank()) KeyValueRow("Note", pay.adminNote)
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectHistoryPay = null }) { Text("Close") }
            }
        )
    }

    if (rejectTarget != null) {
        val target = rejectTarget!!
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Subscription Payment?", fontWeight = FontWeight.Bold, color = StatusError) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Reject ${target.libraryName.ifBlank { target.ownerName }}'s UTR ${target.utrNumber}?",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Reason for Owner") },
                        placeholder = { Text("e.g., UTR not matched in bank statement") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectPayment(target, rejectReason)
                        rejectTarget = null
                        rejectReason = ""
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Yes, Reject")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { rejectTarget = null },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("No")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(title = "Plans & Payments")
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = section == AdminSubSection.PENDING_UPI,
                    onClick = { section = AdminSubSection.PENDING_UPI },
                    label = { Text("Verify UTR (${pendingPayments.size})") },
                    modifier = Modifier.testTag("admin_sub_pending_chip")
                )
                FilterChip(
                    selected = section == AdminSubSection.ALL_PLANS,
                    onClick = { section = AdminSubSection.ALL_PLANS },
                    label = { Text("Libraries (${libraries.size})") },
                    modifier = Modifier.testTag("admin_sub_all_chip")
                )
                FilterChip(
                    selected = section == AdminSubSection.MANAGE_PLANS,
                    onClick = { section = AdminSubSection.MANAGE_PLANS },
                    label = {
                        Text(if (platformConfig.festivalOfferEnabled) "Plans • Offer LIVE" else "Manage Plans")
                    },
                    modifier = Modifier.testTag("admin_sub_manage_plans_chip")
                )
                FilterChip(
                    selected = section == AdminSubSection.HISTORY,
                    onClick = { section = AdminSubSection.HISTORY },
                    label = { Text("History (${historyPayments.size})") }
                )
            }
        }

        when (section) {
            AdminSubSection.PENDING_UPI -> {
                if (pendingPayments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Verified,
                            title = "No Pending UPI UTRs",
                            message = "Owner subscription UTRs awaiting verification will appear here."
                        )
                    }
                } else {
                    items(pendingPayments, key = { it.id }) { pay ->
                        Surface(
                            onClick = { inspectPendingPay = pay },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = pay.libraryName.ifBlank { pay.ownerName },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pay.displayPlanName()} • UTR: ${pay.utrNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(AccountingEngine.formatInr(pay.amount), StatusTone.INFO)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Verify payment",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.ALL_PLANS -> {
                if (libraries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.WorkspacePremium,
                            title = "No Libraries Yet",
                            message = "Approved libraries automatically start on a 30-day Free Trial."
                        )
                    }
                } else {
                    items(libraries, key = { it.id }) { lib ->
                        val sub = subsByOwner[lib.ownerId]
                        val unlocked = sub?.isPanelUnlocked() == true
                        val endTs = sub?.subscriptionEndDate ?: sub?.trialEndDate
                        val isExpiringWithin7Days = ExpiryReminderHelper.isExpiringWithinWindowOrExpired(endTs?.toDate())
                        val daysLeft = sub?.daysRemaining() ?: 0L
                        val expiryLabel = formatDateShort(endTs)

                        Surface(
                            onClick = { inspectLibraryId = lib.id },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = lib.libraryName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${sub?.displayPlanName() ?: "Not Started"} • Till $expiryLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = when {
                                            !unlocked -> "LOCKED"
                                            isExpiringWithin7Days -> "${daysLeft}d left"
                                            else -> "LIVE (${daysLeft}d)"
                                        },
                                        tone = when {
                                            !unlocked -> StatusTone.ERROR
                                            isExpiringWithin7Days -> StatusTone.WARNING
                                            else -> StatusTone.SUCCESS
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Manage library subscription",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminSubSection.MANAGE_PLANS -> {
                // Compact Tappable Loyalty Info Strip
                item {
                    Surface(
                        onClick = { showLoyaltyInfoDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = StatusInfo.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Loyalty Price Lock active for existing owners",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusInfo,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "More info", tint = StatusInfo, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Compact Festival Offer Summary Row (Tap to Configure)
                item {
                    Surface(
                        onClick = { showFestivalOfferDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (platformConfig.festivalOfferEnabled) StatusWarning else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_festival_offer_switch")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Festival Offer",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (platformConfig.festivalOfferEnabled) {
                                            "${platformConfig.festivalOfferTitle.ifBlank { "Special Offer" }} • ${platformConfig.festivalDiscountPercent}% + ₹${platformConfig.festivalFlatDiscountInr} off"
                                        } else {
                                            "Tap to set Diwali / Holi / Special discount"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (platformConfig.festivalOfferEnabled) "LIVE" else "OFF",
                                    tone = if (platformConfig.festivalOfferEnabled) StatusTone.SUCCESS else StatusTone.WARNING
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Edit festival offer", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Plans Header + Add Plan
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Subscription Plans (${catalogPlans.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                editingPlan = null
                                showPlanEditor = true
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_add_software_plan_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add new plan", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Plan")
                        }
                    }
                }

                // Compact Plan Rows (Tap to Edit / Delete)
                items(catalogPlans, key = { it.id }) { plan ->
                    val (discountedPrice, savedAmt) = SoftwarePlanPricingEngine.applyFestivalDiscount(plan.priceInr, platformConfig)
                    Surface(
                        onClick = {
                            editingPlan = plan
                            showPlanEditor = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_edit_plan_${plan.id}")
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
                                    text = plan.planName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("${AccountingEngine.formatInr(plan.priceInr)} • ${plan.durationDays} days")
                                        if (savedAmt > 0L) append(" (Offer: ${AccountingEngine.formatInr(discountedPrice)})")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (savedAmt > 0L) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (plan.active) "LIVE" else "HIDDEN",
                                    tone = if (plan.active) StatusTone.SUCCESS else StatusTone.WARNING
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Edit plan", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            AdminSubSection.HISTORY -> {
                if (historyPayments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Verified,
                            title = "No Payment History Yet",
                            message = "Approved and rejected library subscription payments will appear here."
                        )
                    }
                } else {
                    items(historyPayments, key = { it.id }) { pay ->
                        Surface(
                            onClick = { inspectHistoryPay = pay },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = "${pay.libraryName.ifBlank { pay.ownerName }} • ${AccountingEngine.formatInr(pay.amount)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pay.displayPlanName()} • ${formatDateShort(pay.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = pay.parsedStatus.label,
                                        tone = if (pay.parsedStatus == SubscriptionPaymentStatus.APPROVED) StatusTone.SUCCESS else StatusTone.ERROR
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "View receipt", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FestivalOfferEditorDialog(
    config: PlatformConfig,
    busy: Boolean,
    onDismiss: () -> Unit,
    onRequestSave: (PlatformConfig) -> Unit
) {
    var enabled by remember(config.festivalOfferEnabled) { mutableStateOf(config.festivalOfferEnabled) }
    var title by remember(config.festivalOfferTitle) {
        mutableStateOf(config.festivalOfferTitle.ifBlank { "Diwali / Festival Dhamaka Offer" })
    }
    var description by remember(config.festivalOfferDescription) {
        mutableStateOf(config.festivalOfferDescription.ifBlank { "Limited-time festival discount on all StudySpace Library Management plans!" })
    }
    var discountPercent by remember(config.festivalDiscountPercent) {
        mutableStateOf(if (config.festivalDiscountPercent > 0L) config.festivalDiscountPercent.toString() else "")
    }
    var flatDiscount by remember(config.festivalFlatDiscountInr) {
        mutableStateOf(if (config.festivalFlatDiscountInr > 0L) config.festivalFlatDiscountInr.toString() else "")
    }
    var validUntil by remember(config.festivalValidUntilLabel) {
        mutableStateOf(config.festivalValidUntilLabel)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Festival Offer Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (enabled) "Offer Status: LIVE" else "Offer Status: OFF",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Offer Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_festival_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Offer Message") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = discountPercent,
                        onValueChange = { discountPercent = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Discount %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_festival_percent_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = flatDiscount,
                        onValueChange = { flatDiscount = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Flat ₹ Off") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_festival_flat_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                OutlinedTextField(
                    value = validUntil,
                    onValueChange = { validUntil = it.take(80) },
                    label = { Text("Validity (Optional)") },
                    placeholder = { Text("e.g., Valid till 31 Oct") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pct = (discountPercent.toLongOrNull() ?: 0L).coerceIn(0L, 90L)
                    val flat = (flatDiscount.toLongOrNull() ?: 0L).coerceIn(0L, 50_000L)
                    onRequestSave(
                        config.copy(
                            festivalOfferEnabled = enabled,
                            festivalOfferTitle = title.trim().ifBlank { "Festival Special Offer" },
                            festivalOfferDescription = description.trim(),
                            festivalDiscountPercent = pct,
                            festivalFlatDiscountInr = flat,
                            festivalValidUntilLabel = validUntil.trim()
                        )
                    )
                },
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("admin_save_festival_offer_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Offer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SoftwarePlanEditorDialog(
    initialPlan: SoftwarePlan?,
    canDelete: Boolean,
    nextSortOrder: Long,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (SoftwarePlan) -> Unit,
    onRequestDelete: (SoftwarePlan) -> Unit
) {
    var planName by remember(initialPlan?.id) { mutableStateOf(initialPlan?.planName ?: "") }
    var priceText by remember(initialPlan?.id) {
        mutableStateOf(if (initialPlan != null && initialPlan.priceInr > 0L) initialPlan.priceInr.toString() else "")
    }
    var durationText by remember(initialPlan?.id) {
        mutableStateOf(if (initialPlan != null && initialPlan.durationDays > 0L) initialPlan.durationDays.toString() else "30")
    }
    var badge by remember(initialPlan?.id) { mutableStateOf(initialPlan?.badge ?: "") }
    var description by remember(initialPlan?.id) { mutableStateOf(initialPlan?.description ?: "") }
    var active by remember(initialPlan?.id) { mutableStateOf(initialPlan?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialPlan == null) "Add Software Plan" else "Edit \"${initialPlan.planName}\"",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!error.isNullOrBlank()) {
                    ErrorBanner(message = error!!)
                }
                OutlinedTextField(
                    value = planName,
                    onValueChange = { planName = it.take(80) },
                    label = { Text("Plan Name *") },
                    placeholder = { Text("e.g., Monthly Plan, Yearly Plan") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_editor_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Total Price (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("plan_editor_price_input")
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Days *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("plan_editor_days_input")
                    )
                }
                val previewPrice = priceText.toLongOrNull() ?: 0L
                val previewDays = durationText.toLongOrNull() ?: 0L
                if (previewPrice > 0L && previewDays > 0L) {
                    val monthlyEq = kotlin.math.round(previewPrice / (previewDays / 30.0).coerceAtLeast(1.0)).toLong()
                    Text(
                        text = "Effective rate: ~₹$monthlyEq / month for $previewDays days",
                        style = MaterialTheme.typography.labelMedium,
                        color = IndigoPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedTextField(
                    value = badge,
                    onValueChange = { badge = it.take(60) },
                    label = { Text("Highlight Badge (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Description (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible to New Owners", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (canDelete && initialPlan != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    TextButton(
                        onClick = { onRequestDelete(initialPlan) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Plan", color = StatusError, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    val days = durationText.toLongOrNull() ?: 0L
                    when {
                        planName.trim().length < 2 -> error = "Enter a valid plan name."
                        price !in 1L..100_000L -> error = "Enter a price between ₹1 and ₹1,00,000."
                        days !in 1L..3660L -> error = "Enter duration between 1 and 3660 days."
                        else -> {
                            error = null
                            onSave(
                                SoftwarePlan(
                                    id = initialPlan?.id ?: "",
                                    planName = planName.trim(),
                                    durationDays = days,
                                    priceInr = price,
                                    badge = badge.trim(),
                                    description = description.trim(),
                                    active = active,
                                    sortOrder = initialPlan?.sortOrder ?: nextSortOrder,
                                    legacyPlanType = initialPlan?.legacyPlanType ?: SubscriptionPlanType.CUSTOM.name,
                                    createdAt = initialPlan?.createdAt
                                )
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("plan_editor_save_button")
            ) {
                Text("Save Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

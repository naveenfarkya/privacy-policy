package com.example.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.CashbackStatus
import com.example.data.model.OwnerBankDetails
import com.example.data.model.OwnerMonthlyLedger
import com.example.data.model.OwnerPayout
import com.example.data.model.PaymentRecord
import com.example.data.model.ReferralRecord
import com.example.domain.AccountingEngine
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FullScreenBase64ImageDialog
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SelectableDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.admissionStatusTone
import com.example.ui.components.bankStatusTone
import com.example.ui.components.cashbackStatusTone
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatDateTimeShort
import com.example.ui.components.settlementStatusTone
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private enum class AdminPaymentFilter { PENDING, ALL_ADMISSIONS, VERIFIED_RECEIPTS }
private enum class AdminLedgerFilter { MONTHLY_LEDGERS, PAYOUT_HISTORY, REFERRAL_CASHBACK }

@Composable
fun AdminPaymentsTab(
    admissions: List<Admission>,
    payments: List<PaymentRecord>,
    busy: Boolean,
    onApprovePayment: (Admission, String) -> Unit,
    onRejectPayment: (Admission, String) -> Unit
) {
    var filter by remember { mutableStateOf(AdminPaymentFilter.PENDING) }
    var fullScreenScreenshot by remember { mutableStateOf<Pair<String, String>?>(null) }

    val pendingList = remember(admissions) {
        admissions.filter { it.parsedStatus == AdmissionStatus.PENDING_VERIFICATION }
    }

    if (fullScreenScreenshot != null) {
        FullScreenBase64ImageDialog(
            title = fullScreenScreenshot!!.first,
            base64 = fullScreenScreenshot!!.second,
            onDismiss = { fullScreenScreenshot = null }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Payment Verification & Admissions",
                subtitle = "Manually verify UTR & payment screenshot before activating any admission"
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == AdminPaymentFilter.PENDING,
                        onClick = { filter = AdminPaymentFilter.PENDING },
                        label = { Text("Pending Verification (${pendingList.size})") },
                        modifier = Modifier.testTag("admin_payments_filter_pending")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminPaymentFilter.ALL_ADMISSIONS,
                        onClick = { filter = AdminPaymentFilter.ALL_ADMISSIONS },
                        label = { Text("All Admissions (${admissions.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminPaymentFilter.VERIFIED_RECEIPTS,
                        onClick = { filter = AdminPaymentFilter.VERIFIED_RECEIPTS },
                        label = { Text("Verified Payments (${payments.size})") }
                    )
                }
            }
        }

        when (filter) {
            AdminPaymentFilter.PENDING -> {
                if (pendingList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Verified,
                            title = "No Pending Payments",
                            message = "When students pay via your QR code and submit UTR + screenshot, requests appear here for manual approval."
                        )
                    }
                } else {
                    items(pendingList, key = { it.id }) { admission ->
                        AdminPaymentVerificationCard(
                            admission = admission,
                            busy = busy,
                            onZoomScreenshot = {
                                if (admission.paymentScreenshotBase64.isNotBlank()) {
                                    fullScreenScreenshot =
                                        "UTR: ${admission.utrNumber}" to admission.paymentScreenshotBase64
                                }
                            },
                            onApprove = { note -> onApprovePayment(admission, note) },
                            onReject = { note -> onRejectPayment(admission, note) }
                        )
                    }
                }
            }

            AdminPaymentFilter.ALL_ADMISSIONS -> {
                if (admissions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No Admissions Yet",
                            message = "All student admission records across libraries will appear here."
                        )
                    }
                } else {
                    items(admissions, key = { it.id }) { adm ->
                        StudySpaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(adm.studentName, fontWeight = FontWeight.Bold)
                                    Text("${adm.libraryName} • ${adm.planName}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(adm.parsedStatus.label, admissionStatusTone(adm.parsedStatus))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            KeyValueRow("Final Paid", AccountingEngine.formatInr(adm.finalPayableAmount), valueColor = IndigoPrimary, boldValue = true)
                            if (adm.utrNumber.isNotBlank()) KeyValueRow("UTR", adm.utrNumber)
                            KeyValueRow("Date", formatDateTimeShort(adm.createdAt))
                        }
                    }
                }
            }

            AdminPaymentFilter.VERIFIED_RECEIPTS -> {
                if (payments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Payments,
                            title = "No Verified Payments Yet",
                            message = "Approved payment receipts with commission breakdowns appear here."
                        )
                    }
                } else {
                    items(payments, key = { it.id }) { p ->
                        StudySpaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p.studentName, fontWeight = FontWeight.Bold)
                                Text(
                                    AccountingEngine.formatInr(p.actualCollected),
                                    fontWeight = FontWeight.Bold,
                                    color = StatusSuccess
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            KeyValueRow("Library", "${p.libraryName} (${p.planName})")
                            KeyValueRow("UTR", p.utrNumber)
                            KeyValueRow("Platform Commission (${p.commissionPercent}%)", AccountingEngine.formatInr(p.platformCommission), valueColor = StatusSuccess, boldValue = true)
                            KeyValueRow("Owner Payable", AccountingEngine.formatInr(p.ownerPayable), valueColor = IndigoPrimary, boldValue = true)
                            KeyValueRow("Month", p.accountingMonth)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPaymentVerificationCard(
    admission: Admission,
    busy: Boolean,
    onZoomScreenshot: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit
) {
    var note by remember(admission.id) { mutableStateOf("") }

    StudySpaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(admission.studentName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${admission.studentMobile} • ${admission.libraryName}", style = MaterialTheme.typography.bodySmall)
            }
            StatusPill(admission.parsedStatus.label, admissionStatusTone(admission.parsedStatus))
        }
        Spacer(modifier = Modifier.height(8.dp))
        KeyValueRow("Plan", "${admission.planName} (${admission.planDurationDays} days)")
        KeyValueRow("Original Fee", AccountingEngine.formatInr(admission.originalFee))
        if (admission.planDiscount > 0) {
            KeyValueRow("Plan Discount", "- ${AccountingEngine.formatInr(admission.planDiscount)}")
        }
        if (admission.referralDiscount > 0) {
            KeyValueRow("Referral (${admission.referralCodeApplied})", "- ${AccountingEngine.formatInr(admission.referralDiscount)}", valueColor = StatusSuccess)
        }
        KeyValueRow("Final Paid Amount", AccountingEngine.formatInr(admission.finalPayableAmount), valueColor = IndigoPrimary, boldValue = true)
        KeyValueRow("UTR / Transaction ID", admission.utrNumber, boldValue = true)
        KeyValueRow("Submitted At", formatDateTimeShort(admission.paymentDate ?: admission.createdAt))

        if (admission.paymentScreenshotBase64.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onZoomScreenshot)
            ) {
                Base64OrDefaultImage(
                    base64 = admission.paymentScreenshotBase64,
                    defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                    contentDescription = "Student payment screenshot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap screenshot to zoom full screen",
                style = MaterialTheme.typography.labelSmall,
                color = IndigoPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Internal / Student Note (Optional)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onApprove(note.trim()) },
                enabled = !busy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_approve_payment_${admission.id}"),
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Approve", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Approve Payment", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { onReject(note.trim()) },
                enabled = !busy,
                modifier = Modifier.testTag("admin_reject_payment_${admission.id}"),
                border = BorderStroke(1.dp, StatusError),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Reject", color = StatusError)
            }
        }
    }
}

@Composable
fun AdminSettlementsTab(
    ledgers: List<OwnerMonthlyLedger>,
    payouts: List<OwnerPayout>,
    referrals: List<ReferralRecord>,
    bankDetails: List<OwnerBankDetails>,
    busy: Boolean,
    onRecordPayout: (OwnerMonthlyLedger, Long, String, String, () -> Unit) -> Unit,
    onUpdateReferralStatus: (ReferralRecord, CashbackStatus, String, String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(AdminLedgerFilter.MONTHLY_LEDGERS) }
    var selectedMonth by remember { mutableStateOf("All Months") }
    var payoutTargetLedger by remember { mutableStateOf<OwnerMonthlyLedger?>(null) }
    var payReferralTarget by remember { mutableStateOf<ReferralRecord?>(null) }

    val bankByOwner = remember(bankDetails) {
        bankDetails.associateBy { it.ownerId }
    }
    val months = remember(ledgers) {
        (listOf("All Months") + ledgers.map { it.accountingMonth }).distinct()
    }
    val filteredLedgers = remember(ledgers, selectedMonth) {
        if (selectedMonth == "All Months") ledgers else ledgers.filter { it.accountingMonth == selectedMonth }
    }

    if (payoutTargetLedger != null) {
        val targetBank = bankByOwner[payoutTargetLedger!!.ownerId]
        RecordPayoutDialog(
            ledger = payoutTargetLedger!!,
            ownerUpiId = targetBank?.upiId?.trim().orEmpty(),
            busy = busy,
            onDismiss = { payoutTargetLedger = null },
            onConfirm = { amount, txnId, note ->
                onRecordPayout(payoutTargetLedger!!, amount, txnId, note) {
                    payoutTargetLedger = null
                }
            }
        )
    }

    if (payReferralTarget != null) {
        PayReferralCashbackDialog(
            referral = payReferralTarget!!,
            busy = busy,
            onDismiss = { payReferralTarget = null },
            onConfirm = { txnId, note ->
                onUpdateReferralStatus(payReferralTarget!!, CashbackStatus.PAID, txnId, note) {
                    payReferralTarget = null
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Monthly Settlements & Cashback",
                subtitle = "Separate monthly owner ledgers, payout settlements, and referral cashback"
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == AdminLedgerFilter.MONTHLY_LEDGERS,
                        onClick = { filter = AdminLedgerFilter.MONTHLY_LEDGERS },
                        label = { Text("Owner Ledgers (${ledgers.size})") },
                        modifier = Modifier.testTag("admin_settlements_ledgers_chip")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminLedgerFilter.PAYOUT_HISTORY,
                        onClick = { filter = AdminLedgerFilter.PAYOUT_HISTORY },
                        label = { Text("Payout History (${payouts.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminLedgerFilter.REFERRAL_CASHBACK,
                        onClick = { filter = AdminLedgerFilter.REFERRAL_CASHBACK },
                        label = { Text("Referral Cashback (${referrals.size})") },
                        modifier = Modifier.testTag("admin_settlements_referrals_chip")
                    )
                }
            }
        }

        when (filter) {
            AdminLedgerFilter.MONTHLY_LEDGERS -> {
                item {
                    SelectableDropdownField(
                        label = "Filter by Month",
                        value = selectedMonth,
                        options = months,
                        onOptionSelected = { selectedMonth = it }
                    )
                }
                if (filteredLedgers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No Owner Ledgers Yet",
                            message = "Monthly owner ledgers are created automatically when student payments are approved."
                        )
                    }
                } else {
                    items(filteredLedgers, key = { it.id }) { ledger ->
                        val ownerBank = bankByOwner[ledger.ownerId]
                        val ownerUpi = ownerBank?.upiId?.trim().orEmpty()
                        val ownerPayeeName = ownerBank?.accountHolderName?.ifBlank { ledger.libraryName } ?: ledger.libraryName

                        StudySpaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ledger.libraryName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text("Month: ${ledger.accountingMonth} • ${ledger.totalAdmissions} admissions", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(ledger.parsedSettlementStatus.label, settlementStatusTone(ledger.parsedSettlementStatus))
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            // Direct Owner UPI ID Box — visible immediately without searching
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = IndigoContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ledger_upi_box_${ledger.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "Owner Payout UPI ID",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (ownerBank != null) {
                                                StatusPill(
                                                    text = ownerBank.parsedVerificationStatus.label,
                                                    tone = bankStatusTone(ownerBank.parsedVerificationStatus)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = ownerUpi.ifBlank { "UPI ID not added by owner yet" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ownerUpi.isNotBlank()) IndigoPrimary else StatusWarning
                                        )
                                    }
                                    if (ownerUpi.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Owner UPI ID", ownerUpi))
                                                Toast.makeText(context, "UPI ID copied: $ownerUpi", Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = IndigoPrimary)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            KeyValueRow("Gross Fees", AccountingEngine.formatInr(ledger.grossFees))
                            KeyValueRow("Platform Commission", AccountingEngine.formatInr(ledger.platformCommission), valueColor = StatusSuccess)
                            KeyValueRow("Net Owner Earnings", AccountingEngine.formatInr(ledger.netOwnerEarnings), valueColor = IndigoPrimary, boldValue = true)
                            if (ledger.carryForwardIn > 0) {
                                KeyValueRow("Carry Forward In", AccountingEngine.formatInr(ledger.carryForwardIn))
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            KeyValueRow("Already Paid", AccountingEngine.formatInr(ledger.alreadyPaidAmount), valueColor = StatusSuccess, boldValue = true)
                            KeyValueRow(
                                label = "Remaining Payout",
                                value = AccountingEngine.formatInr(ledger.remainingPayout),
                                valueColor = if (ledger.remainingPayout > 0) StatusError else StatusSuccess,
                                boldValue = true
                            )
                            if (ledger.remainingPayout > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (ownerUpi.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val upiUri = Uri.parse(
                                                    "upi://pay?pa=${Uri.encode(ownerUpi)}" +
                                                        "&pn=${Uri.encode(ownerPayeeName)}" +
                                                        "&am=${ledger.remainingPayout}" +
                                                        "&cu=INR" +
                                                        "&tn=${Uri.encode("StudySpace Payout ${ledger.accountingMonth}")}"
                                                )
                                                val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                                try {
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Owner UPI ID", ownerUpi))
                                                    Toast.makeText(
                                                        context,
                                                        "No UPI app found. UPI ID copied: $ownerUpi",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("admin_pay_upi_${ledger.id}"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Rounded.Payments, contentDescription = "Pay via UPI", modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Pay UPI")
                                        }
                                    }
                                    Button(
                                        onClick = { payoutTargetLedger = ledger },
                                        enabled = !busy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_mark_paid_${ledger.id}"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(if (ownerUpi.isNotBlank()) "Mark Paid" else "Record Payout")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminLedgerFilter.PAYOUT_HISTORY -> {
                if (payouts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Payments,
                            title = "No Payout History Yet",
                            message = "All owner payouts recorded by Admin are stored permanently here."
                        )
                    }
                } else {
                    items(payouts, key = { it.id }) { payout ->
                        StudySpaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(payout.libraryName, fontWeight = FontWeight.Bold)
                                    Text("Month: ${payout.accountingMonth}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    AccountingEngine.formatInr(payout.payoutAmount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusSuccess
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            KeyValueRow("Transaction ID", payout.transactionId, boldValue = true)
                            KeyValueRow("Date", formatDateShort(payout.payoutDate ?: payout.createdAt))
                            if (payout.internalNote.isNotBlank()) KeyValueRow("Note", payout.internalNote)
                        }
                    }
                }
            }

            AdminLedgerFilter.REFERRAL_CASHBACK -> {
                if (referrals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CardGiftcard,
                            title = "No Referral Cashback Requests",
                            message = "Referral cashback entries appear here after referred student payments are verified."
                        )
                    }
                } else {
                    items(referrals, key = { it.id }) { ref ->
                        StudySpaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Referrer: ${ref.referrerName}", fontWeight = FontWeight.Bold)
                                    Text("Referred: ${ref.referredUserName} (${ref.referralCode})", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusPill(ref.parsedCashbackStatus.label, cashbackStatusTone(ref.parsedCashbackStatus))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            KeyValueRow("Cashback Due", AccountingEngine.formatInr(ref.cashbackAmount), valueColor = IndigoPrimary, boldValue = true)
                            if (ref.payoutTransactionId.isNotBlank()) KeyValueRow("Payout Ref", ref.payoutTransactionId)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (ref.parsedCashbackStatus == CashbackStatus.PENDING_APPROVAL) {
                                    Button(
                                        onClick = { onUpdateReferralStatus(ref, CashbackStatus.APPROVED, "", "Approved by Admin") {} },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateReferralStatus(ref, CashbackStatus.REJECTED, "", "Rejected by Admin") {} },
                                        enabled = !busy,
                                        border = BorderStroke(1.dp, StatusError),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Reject", color = StatusError)
                                    }
                                }
                                if (ref.parsedCashbackStatus == CashbackStatus.APPROVED || ref.parsedCashbackStatus == CashbackStatus.PENDING_APPROVAL) {
                                    Button(
                                        onClick = { payReferralTarget = ref },
                                        enabled = !busy,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Mark Paid")
                                    }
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
private fun RecordPayoutDialog(
    ledger: OwnerMonthlyLedger,
    ownerUpiId: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String) -> Unit
) {
    val context = LocalContext.current
    var amount by remember { mutableStateOf(ledger.remainingPayout.toString()) }
    var txnId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Owner Payout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${ledger.libraryName} • ${ledger.accountingMonth}", fontWeight = FontWeight.SemiBold)
                if (ownerUpiId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IndigoContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Owner UPI ID", style = MaterialTheme.typography.labelSmall)
                                Text(ownerUpiId, fontWeight = FontWeight.Bold, color = IndigoPrimary)
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Owner UPI ID", ownerUpiId))
                                    Toast.makeText(context, "UPI ID copied!", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = IndigoPrimary)
                            }
                        }
                    }
                }
                Text(
                    "Remaining payable: ${AccountingEngine.formatInr(ledger.remainingPayout)} (partial payouts supported)",
                    style = MaterialTheme.typography.bodySmall
                )
                if (error != null) ErrorBanner(message = error!!)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("Payout Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = txnId,
                    onValueChange = { txnId = it },
                    label = { Text("UPI / Payment Transaction ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Internal Note (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val amt = amount.toLongOrNull() ?: 0L
                    when {
                        amt <= 0L -> error = "Enter a valid payout amount."
                        txnId.trim().length < 3 -> error = "Enter bank/UPI transaction reference ID."
                        else -> onConfirm(amt, txnId.trim(), note.trim())
                    }
                }
            ) {
                Text("Confirm Paid")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PayReferralCashbackDialog(
    referral: ReferralRecord,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var txnId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark Cashback as Paid") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pay ${AccountingEngine.formatInr(referral.cashbackAmount)} to ${referral.referrerName}")
                if (error != null) ErrorBanner(message = error!!)
                OutlinedTextField(
                    value = txnId,
                    onValueChange = { txnId = it },
                    label = { Text("UPI / Payout Reference ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    if (txnId.trim().length < 3) error = "Enter payout reference ID."
                    else onConfirm(txnId.trim(), note.trim())
                }
            ) {
                Text("Mark Paid")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

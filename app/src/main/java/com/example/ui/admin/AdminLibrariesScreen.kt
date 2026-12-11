package com.example.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankVerificationStatus
import com.example.data.model.Library
import com.example.data.model.OwnerBankDetails
import com.example.data.model.OwnerSubscription
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.AdminDirectoryHelper
import com.example.domain.TextFormatHelper
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.SectionHeader
import com.example.ui.components.StateAndDistrictPicker
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.approvalStatusTone
import com.example.ui.components.bankStatusTone
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.components.rememberReliableImagePicker
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdminDirectoryFilter {
    PENDING_LIBRARIES, ALL_LIBRARIES, BANK_VERIFICATION, STUDENTS
}

@Composable
fun AdminLibrariesAndDirectoryTab(
    initialFilter: AdminDirectoryFilter,
    initialLibraryFilterId: String? = null,
    users: List<UserProfile>,
    libraries: List<Library>,
    bankDetails: List<OwnerBankDetails>,
    admissions: List<Admission>,
    ownerSubscriptions: List<OwnerSubscription> = emptyList(),
    busy: Boolean,
    onApproveLibrary: (Library) -> Unit,
    onUpdateLibraryStatus: (Library, ApprovalStatus, Boolean, AccountStatus?) -> Unit,
    onDeleteLibrary: (Library) -> Unit,
    onCreateLibraryManually: (
        ownerName: String,
        ownerMobile: String,
        ownerEmail: String,
        libraryName: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        completeAddress: String,
        description: String,
        openingTime: String,
        closingTime: String,
        totalSeats: Long,
        monthlyFee: Long,
        hourlyFee: Long,
        facilities: List<String>,
        coverPhotoBase64: String,
        onDone: () -> Unit
    ) -> Unit,
    onVerifyBankDetails: (String, BankVerificationStatus, String) -> Unit,
    onDeleteBankDetails: (OwnerBankDetails) -> Unit,
    onUpdateUserStatus: (String, AccountStatus) -> Unit,
    onDeleteStudent: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var librarySearch by remember { mutableStateOf("") }
    var showAddLibraryDialog by remember { mutableStateOf(false) }

    val unifiedStudents = remember(users, admissions) {
        AdminDirectoryHelper.buildUnifiedStudents(users, admissions)
    }
    val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date()) }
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

    val pendingLibraries = remember(libraries) {
        libraries.filter { it.parsedApprovalStatus == ApprovalStatus.PENDING_APPROVAL }
    }
    val pendingBanks = remember(bankDetails) {
        bankDetails.count { it.parsedVerificationStatus == BankVerificationStatus.PENDING }
    }
    val bankByOwner = remember(bankDetails) {
        bankDetails.associateBy { it.ownerId }
    }
    val studentCountsByLibrary = remember(unifiedStudents, libraries) {
        libraries.associate { lib ->
            val rows = unifiedStudents.filter { lib.id in it.libraryIds }
            val paid = rows.count { row ->
                val adm = row.admissions.firstOrNull { it.libraryId == lib.id && it.parsedStatus == AdmissionStatus.ACTIVE }
                adm != null && !evaluateAdmissionPaymentDue(adm).isDue
            }
            val due = rows.count { row ->
                val adm = row.admissions.firstOrNull { it.libraryId == lib.id }
                adm != null && (evaluateAdmissionPaymentDue(adm).isDue || adm.parsedStatus == AdmissionStatus.PENDING_VERIFICATION)
            }
            lib.id to Triple(rows.size, paid, due)
        }
    }

    if (showAddLibraryDialog) {
        AdminAddLibraryDialog(
            busy = busy,
            onDismiss = { showAddLibraryDialog = false },
            onCreate = { oName, oMobile, oEmail, lName, st, dist, cty, pin, addr, desc, openT, closeT, seats, mFee, hFee, facs, cover ->
                onCreateLibraryManually(
                    oName, oMobile, oEmail, lName, st, dist, cty, pin, addr, desc,
                    openT, closeT, seats, mFee, hFee, facs, cover
                ) {
                    showAddLibraryDialog = false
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Directory",
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            librariesCsvLauncher.launch("StudySpace_Libraries_$dateTag.csv")
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("admin_libraries_tab_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download Libraries CSV", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("CSV", maxLines = 1)
                    }
                    Button(
                        onClick = { showAddLibraryDialog = true },
                        modifier = Modifier.testTag("admin_add_library_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add library", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", maxLines = 1)
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == AdminDirectoryFilter.ALL_LIBRARIES,
                        onClick = { filter = AdminDirectoryFilter.ALL_LIBRARIES },
                        label = { Text("Libraries (${libraries.size})") },
                        modifier = Modifier.testTag("admin_filter_all_libraries")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminDirectoryFilter.PENDING_LIBRARIES,
                        onClick = { filter = AdminDirectoryFilter.PENDING_LIBRARIES },
                        label = { Text("Pending (${pendingLibraries.size})") },
                        modifier = Modifier.testTag("admin_filter_pending_libraries")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminDirectoryFilter.STUDENTS,
                        onClick = { filter = AdminDirectoryFilter.STUDENTS },
                        label = { Text("Students (${unifiedStudents.size})") },
                        modifier = Modifier.testTag("admin_filter_students")
                    )
                }
                item {
                    FilterChip(
                        selected = filter == AdminDirectoryFilter.BANK_VERIFICATION,
                        onClick = { filter = AdminDirectoryFilter.BANK_VERIFICATION },
                        label = { Text("Owner UPI ($pendingBanks)") },
                        modifier = Modifier.testTag("admin_filter_bank_verification")
                    )
                }
            }
        }

        when (filter) {
            AdminDirectoryFilter.PENDING_LIBRARIES, AdminDirectoryFilter.ALL_LIBRARIES -> {
                val baseList = if (filter == AdminDirectoryFilter.PENDING_LIBRARIES) pendingLibraries else libraries
                val filteredList = if (librarySearch.isBlank()) {
                    baseList
                } else {
                    val q = librarySearch.trim()
                    baseList.filter {
                        it.libraryName.contains(q, ignoreCase = true) ||
                            it.ownerName.contains(q, ignoreCase = true) ||
                            it.city.contains(q, ignoreCase = true) ||
                            it.district.contains(q, ignoreCase = true)
                    }
                }

                if (baseList.size > 2) {
                    item {
                        OutlinedTextField(
                            value = librarySearch,
                            onValueChange = { librarySearch = it },
                            placeholder = { Text("Search library, owner, or city") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search libraries") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                }

                if (filteredList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.LocalLibrary,
                            title = if (filter == AdminDirectoryFilter.PENDING_LIBRARIES) {
                                "No Pending Approvals"
                            } else {
                                "No Libraries Found"
                            },
                            message = if (filter == AdminDirectoryFilter.PENDING_LIBRARIES) {
                                "All submitted libraries have been reviewed."
                            } else {
                                "Try a different search or tap Add to register a library."
                            }
                        )
                    }
                } else {
                    items(filteredList, key = { it.id }) { library ->
                        val counts = studentCountsByLibrary[library.id] ?: Triple(0, 0, 0)
                        val ownerUpi = bankByOwner[library.ownerId]?.upiId
                        AdminLibraryCompactCard(
                            library = library,
                            studentCount = counts.first,
                            paidStudentCount = counts.second,
                            dueStudentCount = counts.third,
                            ownerUpiId = ownerUpi,
                            busy = busy,
                            onApprove = { onApproveLibrary(library) },
                            onReject = {
                                onUpdateLibraryStatus(
                                    library,
                                    ApprovalStatus.REJECTED,
                                    false,
                                    AccountStatus.REJECTED
                                )
                            },
                            onSuspend = {
                                onUpdateLibraryStatus(
                                    library,
                                    ApprovalStatus.SUSPENDED,
                                    false,
                                    AccountStatus.SUSPENDED
                                )
                            },
                            onToggleActive = {
                                onUpdateLibraryStatus(
                                    library,
                                    library.parsedApprovalStatus,
                                    !library.active,
                                    null
                                )
                            },
                            onRemove = { onDeleteLibrary(library) }
                        )
                    }
                }
            }

            AdminDirectoryFilter.BANK_VERIFICATION -> {
                if (bankDetails.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Payments,
                            title = "No Owner UPI IDs Added Yet",
                            message = "Library owners add their Payout UPI ID from their UPI & Me tab."
                        )
                    }
                } else {
                    items(bankDetails, key = { it.id }) { bank ->
                        AdminBankCompactCard(
                            bank = bank,
                            busy = busy,
                            onVerify = { note ->
                                onVerifyBankDetails(bank.ownerId, BankVerificationStatus.VERIFIED, note)
                            },
                            onReject = { note ->
                                onVerifyBankDetails(bank.ownerId, BankVerificationStatus.REJECTED, note)
                            },
                            onDelete = { onDeleteBankDetails(bank) }
                        )
                    }
                }
            }

            AdminDirectoryFilter.STUDENTS -> {
                item {
                    AdminStudentsListContent(
                        users = users,
                        libraries = libraries,
                        admissions = admissions,
                        busy = busy,
                        initialLibraryFilterId = initialLibraryFilterId,
                        onUpdateUserStatus = onUpdateUserStatus,
                        onDeleteStudent = onDeleteStudent
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminLibraryCompactCard(
    library: Library,
    studentCount: Int,
    paidStudentCount: Int,
    dueStudentCount: Int,
    ownerUpiId: String?,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onSuspend: () -> Unit,
    onToggleActive: () -> Unit,
    onRemove: () -> Unit
) {
    var showDetailDialog by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    // Full Library Details & Actions Dialog (Shown on Tap)
    if (showDetailDialog) {
        AlertDialog(
            onDismissRequest = { showDetailDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = library.libraryName,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        text = library.parsedApprovalStatus.label,
                        tone = approvalStatusTone(library.parsedApprovalStatus)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(125.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Base64OrDefaultImage(
                            base64 = library.coverPhotoBase64,
                            defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                            contentDescription = "${library.libraryName} cover",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    KeyValueRow("Owner", library.ownerName.ifBlank { "Library Owner" }, boldValue = true)
                    if (library.contactNumber.isNotBlank()) KeyValueRow("Contact", library.contactNumber)
                    KeyValueRow(
                        label = "Students",
                        value = "$studentCount ($paidStudentCount Paid • $dueStudentCount Due)",
                        valueColor = if (dueStudentCount > 0) StatusError else IndigoPrimary,
                        boldValue = true
                    )
                    KeyValueRow(
                        label = "Owner UPI",
                        value = ownerUpiId?.takeIf { it.isNotBlank() } ?: "Not added",
                        valueColor = if (!ownerUpiId.isNullOrBlank()) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow("Location", "${library.city}, ${library.district}, ${library.state} - ${library.pincode}")
                    KeyValueRow("Address", library.completeAddress)
                    if (library.hasExactGpsLocation()) {
                        KeyValueRow("Exact GPS", "Verified On-Site", valueColor = StatusSuccess, boldValue = true)
                    }
                    KeyValueRow(
                        "Fees",
                        "Monthly ${AccountingEngine.formatInr(library.monthlyFee)} • Hourly ${AccountingEngine.formatInr(library.hourlyFee)}"
                    )
                    KeyValueRow("Seats", "${library.availableSeats}/${library.totalSeats} • ${library.openingTime} - ${library.closingTime}")
                    if (library.reviewCount > 0L) {
                        KeyValueRow("Rating", "★ ${"%.1f".format(library.averageRating)} (${library.reviewCount})")
                    }
                    KeyValueRow("Visibility", if (library.active) "Live in Explore" else "Hidden")

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    if (library.parsedApprovalStatus != ApprovalStatus.APPROVED) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Approve Library?",
                                        message = "Approve \"${library.libraryName}\" and start its 30-day Free Trial so it goes live?",
                                        onConfirm = {
                                            onApprove()
                                            showDetailDialog = false
                                        }
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_approve_library_${library.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Approve")
                            }
                            if (library.parsedApprovalStatus != ApprovalStatus.REJECTED) {
                                OutlinedButton(
                                    onClick = {
                                        pendingConfirm = PendingConfirmation(
                                            title = "Reject Library?",
                                            message = "Are you sure you want to reject \"${library.libraryName}\"?",
                                            isDestructive = true,
                                            onConfirm = {
                                                onReject()
                                                showDetailDialog = false
                                            }
                                        )
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.testTag("admin_reject_library_${library.id}"),
                                    border = BorderStroke(1.dp, StatusError),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Reject", color = StatusError)
                                }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = if (library.active) "Deactivate Library?" else "Activate Library?",
                                        message = if (library.active) {
                                            "Hide \"${library.libraryName}\" from Student Explore?"
                                        } else {
                                            "Make \"${library.libraryName}\" live in Student Explore again?"
                                        },
                                        isDestructive = library.active,
                                        onConfirm = {
                                            onToggleActive()
                                            showDetailDialog = false
                                        }
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (library.active) "Hide" else "Show Live")
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Suspend Library?",
                                        message = "Suspend \"${library.libraryName}\" and its owner account?",
                                        isDestructive = true,
                                        onConfirm = {
                                            onSuspend()
                                            showDetailDialog = false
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
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Remove Library?",
                                    message = "Permanently remove \"${library.libraryName}\" from StudySpace?",
                                    isDestructive = true,
                                    onConfirm = {
                                        onRemove()
                                        showDetailDialog = false
                                    }
                                )
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove Library Permanently", color = StatusError)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetailDialog = false }) { Text("Close") }
            }
        )
    }

    val badgeText = when {
        library.parsedApprovalStatus == ApprovalStatus.APPROVED && !library.active -> "Hidden"
        library.parsedApprovalStatus == ApprovalStatus.APPROVED -> "Live"
        else -> library.parsedApprovalStatus.label
    }
    val badgeTone = when {
        library.parsedApprovalStatus == ApprovalStatus.APPROVED && !library.active -> StatusTone.WARNING
        else -> approvalStatusTone(library.parsedApprovalStatus)
    }

    // Minimalist Compact Row Card — Tap for Full Details & Actions
    Surface(
        onClick = { showDetailDialog = true },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_library_card_${library.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                Base64OrDefaultImage(
                    base64 = library.coverPhotoBase64,
                    defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                    contentDescription = "${library.libraryName} thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = library.libraryName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${library.ownerName.ifBlank { "Owner" }} • ${library.city.ifBlank { library.district }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("$studentCount Student${if (studentCount == 1) "" else "s"}")
                        if (dueStudentCount > 0) append(" ($dueStudentCount due)")
                        if (library.reviewCount > 0L) append(" • ★ ${"%.1f".format(library.averageRating)}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dueStudentCount > 0) StatusError else IndigoPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(text = badgeText, tone = badgeTone)
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open library details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminBankCompactCard(
    bank: OwnerBankDetails,
    busy: Boolean,
    onVerify: (String) -> Unit,
    onReject: (String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showDetailDialog by remember { mutableStateOf(false) }
    var note by remember(bank.id) { mutableStateOf(bank.adminNote) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    val hasBankAccount = bank.bankName.isNotBlank() && bank.bankName != "UPI Only" && bank.accountNumber != "000000"

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    if (showDetailDialog) {
        AlertDialog(
            onDismissRequest = { showDetailDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bank.accountHolderName,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(bank.parsedVerificationStatus.label, bankStatusTone(bank.parsedVerificationStatus))
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IndigoContainer,
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "Owner Payout UPI ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = bank.upiId.ifBlank { "Not added yet" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = IndigoPrimary
                                )
                            }
                            if (bank.upiId.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Owner UPI ID", bank.upiId))
                                        Toast.makeText(context, "UPI ID copied: ${bank.upiId}", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = IndigoPrimary)
                                }
                            }
                        }
                    }

                    if (hasBankAccount) {
                        KeyValueRow("Bank Name", bank.bankName)
                        KeyValueRow("Account Number", bank.accountNumber, boldValue = true)
                        KeyValueRow("IFSC Code", bank.ifscCode, boldValue = true)
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Verification Note (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Verify Owner UPI?",
                                    message = "Mark ${bank.accountHolderName}'s UPI ID (${bank.upiId.ifBlank { "N/A" }}) as Verified?",
                                    onConfirm = {
                                        onVerify(note.trim())
                                        showDetailDialog = false
                                    }
                                )
                            },
                            enabled = !busy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_verify_bank_${bank.ownerId}"),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Verify")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingConfirm = PendingConfirmation(
                                    title = "Reject Owner UPI?",
                                    message = "Reject ${bank.accountHolderName}'s UPI / bank details?",
                                    isDestructive = true,
                                    onConfirm = {
                                        onReject(note.trim())
                                        showDetailDialog = false
                                    }
                                )
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, StatusError),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Reject", color = StatusError)
                        }
                    }
                    TextButton(
                        onClick = {
                            pendingConfirm = PendingConfirmation(
                                title = "Delete Bank / UPI Details?",
                                message = "Permanently delete ${bank.accountHolderName}'s bank account and UPI details?",
                                isDestructive = true,
                                onConfirm = {
                                    onDelete()
                                    showDetailDialog = false
                                }
                            )
                        },
                        enabled = !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_delete_bank_${bank.ownerId}")
                    ) {
                        Text("Delete Details", color = StatusError, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetailDialog = false }) { Text("Close") }
            }
        )
    }

    Surface(
        onClick = { showDetailDialog = true },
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
                    text = bank.accountHolderName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bank.upiId.ifBlank { if (hasBankAccount) bank.bankName else "UPI not set" },
                    style = MaterialTheme.typography.bodySmall,
                    color = IndigoPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(bank.parsedVerificationStatus.label, bankStatusTone(bank.parsedVerificationStatus))
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open bank details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminAddLibraryDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        String, String, String, String, String, String, String, String, String,
        String, String, String, Long, Long, Long, List<String>, String
    ) -> Unit
) {
    var ownerName by remember { mutableStateOf("") }
    var ownerMobile by remember { mutableStateOf("") }
    var ownerEmail by remember { mutableStateOf("") }
    var libraryName by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("Madhya Pradesh") }
    var district by remember { mutableStateOf("Indore") }
    var city by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var openingTime by remember { mutableStateOf("06:00 AM") }
    var closingTime by remember { mutableStateOf("11:00 PM") }
    var seats by remember { mutableStateOf("60") }
    var monthlyFee by remember { mutableStateOf("1000") }
    var hourlyFee by remember { mutableStateOf("30") }
    var coverBase64 by remember { mutableStateOf("") }
    var photoLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val picker = rememberReliableImagePicker(
        maxDimensionPx = 720,
        maxBytes = 140_000,
        onLoadingChanged = { photoLoading = it },
        onSuccess = {
            error = null
            coverBase64 = it
        },
        onError = { error = it }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Library Manually") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) item { ErrorBanner(message = error!!) }
                item {
                    val libNameErr = remember(libraryName) {
                        if (libraryName.isBlank()) null else TextFormatHelper.validateLibraryBrandName(libraryName)
                    }
                    OutlinedTextField(
                        value = libraryName,
                        onValueChange = {
                            libraryName = it
                            error = null
                        },
                        label = { Text("Library Name *") },
                        isError = libNameErr != null,
                        supportingText = {
                            Text(libNameErr ?: "Mixed style like StudySpace, NaveenPay, eLibrary")
                        },
                        trailingIcon = if (libNameErr != null) {
                            {
                                TextButton(onClick = { libraryName = TextFormatHelper.autoFixLibraryBrandName(libraryName) }) {
                                    Text("Fix")
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("Owner Name *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = ownerMobile,
                        onValueChange = { ownerMobile = it.filter { c -> c.isDigit() }.take(15) },
                        label = { Text("Owner Mobile *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = ownerEmail,
                        onValueChange = { ownerEmail = TextFormatHelper.normalizeEmail(it) },
                        label = { Text("Owner Email (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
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
                        },
                        stateLabel = "State *",
                        districtLabel = "District * (Select or Type)"
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = TextFormatHelper.toLiveTitleCase(it) },
                            label = { Text("City *") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pincode,
                            onValueChange = { pincode = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text("Pincode *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("Complete Address *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = monthlyFee,
                            onValueChange = { monthlyFee = it.filter { c -> c.isDigit() } },
                            label = { Text("Monthly ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hourlyFee,
                            onValueChange = { hourlyFee = it.filter { c -> c.isDigit() } },
                            label = { Text("Hourly ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = seats,
                            onValueChange = { seats = it.filter { c -> c.isDigit() } },
                            label = { Text("Seats") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { picker.launchCamera() },
                            enabled = !photoLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_add_library_camera_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Take live photo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (photoLoading) "..." else "Camera", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { picker.launchGallery() },
                            enabled = !photoLoading,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(if (coverBase64.isBlank()) "Gallery" else "Selected ✓", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { picker.launchFiles() },
                            enabled = !photoLoading,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text("Files", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val brandNameErr = TextFormatHelper.validateLibraryBrandName(libraryName)
                    when {
                        brandNameErr != null -> error = brandNameErr
                        ownerName.trim().length < 2 -> error = "Enter owner name."
                        ownerMobile.trim().length < 8 -> error = "Enter valid mobile number."
                        city.trim().isBlank() -> error = "Enter city."
                        pincode.trim().length < 6 -> error = "Enter 6-digit pincode."
                        address.trim().length < 5 -> error = "Enter complete address."
                        else -> {
                            error = null
                            pendingConfirm = PendingConfirmation(
                                title = "Create & Approve Library?",
                                message = "Add \"${libraryName.trim()}\" for owner ${ownerName.trim()} and publish it live?",
                                onConfirm = {
                                    onCreate(
                                        ownerName.trim(),
                                        ownerMobile.trim(),
                                        ownerEmail.trim(),
                                        libraryName.trim(),
                                        state.trim(),
                                        district.trim(),
                                        city.trim(),
                                        pincode.trim(),
                                        address.trim(),
                                        description.trim(),
                                        openingTime.trim(),
                                        closingTime.trim(),
                                        seats.toLongOrNull() ?: 50L,
                                        monthlyFee.toLongOrNull() ?: 1000L,
                                        hourlyFee.toLongOrNull() ?: 30L,
                                        listOf("AC", "High-Speed Wi-Fi", "RO Drinking Water", "Charging Socket"),
                                        coverBase64
                                    )
                                }
                            )
                        }
                    }
                }
            ) {
                Text("Create & Approve")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

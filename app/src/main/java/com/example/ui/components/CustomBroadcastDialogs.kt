package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.Library
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.AdminBroadcastAudience
import com.example.domain.TextFormatHelper

/**
 * Library Owner Custom Update Composer.
 * Enforces First-Letter-Capital (Title Case) automatically as the owner types so every custom
 * update looks clean and consistent (e.g. "Kal Library 7 Baje Khulegi").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerCustomUpdateDialog(
    libraryName: String,
    admissions: List<Admission>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSendUpdate: (targetAdmissionId: String?, title: String, message: String) -> Unit
) {
    val linkedStudents = remember(admissions) {
        admissions
            .filter { adm ->
                adm.studentId.isNotBlank() &&
                    !adm.studentId.startsWith("walkin_") &&
                    adm.parsedStatus != AdmissionStatus.REJECTED &&
                    adm.parsedStatus != AdmissionStatus.CANCELLED
            }
            .groupBy { it.studentId }
            .values
            .map { group -> group.firstOrNull { it.parsedStatus == AdmissionStatus.ACTIVE } ?: group.first() }
            .sortedBy { it.studentName.lowercase() }
    }

    var sendToAll by remember { mutableStateOf(true) }
    var selectedStudent by remember { mutableStateOf<Admission?>(linkedStudents.firstOrNull()) }
    var showStudentPicker by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    if (showStudentPicker) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(linkedStudents, query) {
            val q = query.trim()
            if (q.isBlank()) linkedStudents
            else linkedStudents.filter {
                it.studentName.contains(q, ignoreCase = true) ||
                    it.studentMobile.contains(q, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showStudentPicker = false },
            title = { Text("Select Student", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search student name...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.id }) { adm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedStudent = adm
                                        showStudentPicker = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(adm.studentName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${adm.studentMobile} • ${adm.planName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStudentPicker = false }) { Text("Close") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Send Custom Update To Students", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Every Word's First Letter Automatically Capitalizes (Title Case Style).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = sendToAll,
                        onClick = { sendToAll = true },
                        label = { Text("All Students (${linkedStudents.size})") }
                    )
                    FilterChip(
                        selected = !sendToAll,
                        onClick = { sendToAll = false },
                        enabled = linkedStudents.isNotEmpty(),
                        label = { Text("Specific Student") }
                    )
                }

                if (!sendToAll) {
                    OutlinedButton(
                        onClick = { showStudentPicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(selectedStudent?.studentName ?: "Choose Student")
                    }
                }

                if (linkedStudents.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "No students have linked their StudySpace app yet. Once students sign in, they will receive your live updates with sound!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Update Title (First Letter Capital)") },
                    placeholder = { Text("Holiday Notice Or Timing Update") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_custom_update_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Custom Message (First Letter Capital)") },
                    placeholder = { Text("Kal Library Subah 7 Baje Khulegi Sabhi Time Se Aaye") },
                    minLines = 3,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_custom_update_message_input")
                )

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = TextFormatHelper.toProperTitleCase(title)
                    val cleanMsg = TextFormatHelper.toProperTitleCase(message)
                    when {
                        linkedStudents.isEmpty() -> validationError = "No linked app students available yet."
                        !sendToAll && selectedStudent == null -> validationError = "Please select a student."
                        cleanTitle.length < 2 -> validationError = "Please enter an update title."
                        cleanMsg.length < 2 -> validationError = "Please enter your custom message."
                        else -> {
                            val targetLabel = if (sendToAll) {
                                "all ${linkedStudents.size} linked student(s) of $libraryName"
                            } else {
                                selectedStudent!!.studentName
                            }
                            pendingConfirm = PendingConfirmation(
                                title = "Send Custom Update?",
                                message = "Send \"$cleanTitle\" to $targetLabel with a notification tone?\n\nMessage: $cleanMsg",
                                onConfirm = {
                                    onSendUpdate(
                                        if (sendToAll) null else selectedStudent?.id,
                                        cleanTitle,
                                        cleanMsg
                                    )
                                }
                            )
                        }
                    }
                },
                enabled = !busy && linkedStudents.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("owner_send_custom_update_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}

/**
 * Admin Custom Broadcast Notification Dialog.
 * Lets Admin notify All Users, All Library Owners, All Students, or a Specific Library Owner
 * with automatic Title Case formatting and smooth notification tone delivery.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminBroadcastNotificationDialog(
    users: List<UserProfile>,
    libraries: List<Library>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSendBroadcast: (audience: AdminBroadcastAudience, specificOwnerId: String?, title: String, message: String) -> Unit
) {
    val nonAdminUsers = remember(users) {
        users.filter { it.parsedRole != UserRole.ADMIN && it.parsedStatus != AccountStatus.REMOVED }
    }
    val owners = remember(nonAdminUsers) {
        nonAdminUsers.filter { it.parsedRole == UserRole.OWNER }.sortedBy { it.fullName.lowercase() }
    }
    val studentsCount = remember(nonAdminUsers) {
        nonAdminUsers.count { it.parsedRole == UserRole.STUDENT }
    }
    val libraryByOwnerId = remember(libraries) {
        libraries.associateBy { it.ownerId }
    }

    var audience by remember { mutableStateOf(AdminBroadcastAudience.ALL_OWNERS) }
    var selectedOwner by remember { mutableStateOf<UserProfile?>(owners.firstOrNull()) }
    var showOwnerPicker by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    val recipientCount = when (audience) {
        AdminBroadcastAudience.ALL_USERS -> nonAdminUsers.size
        AdminBroadcastAudience.ALL_OWNERS -> owners.size
        AdminBroadcastAudience.ALL_STUDENTS -> studentsCount
        AdminBroadcastAudience.SPECIFIC_OWNER -> if (selectedOwner != null) 1 else 0
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    if (showOwnerPicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(owners, search) {
            val q = search.trim()
            if (q.isBlank()) owners
            else owners.filter { owner ->
                val libName = libraryByOwnerId[owner.uid]?.libraryName.orEmpty()
                owner.fullName.contains(q, ignoreCase = true) ||
                    libName.contains(q, ignoreCase = true) ||
                    owner.city.contains(q, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showOwnerPicker = false },
            title = { Text("Select Library Owner", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search owner or library...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.uid }) { owner ->
                            val libName = libraryByOwnerId[owner.uid]?.libraryName ?: "No Library Listed"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedOwner = owner
                                        showOwnerPicker = false
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            ) {
                                Text(owner.fullName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "$libName • ${owner.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOwnerPicker = false }) { Text("Close") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Admin Custom Notification", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Send an instant in-app + phone notification with smooth tone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminBroadcastAudience.entries.forEach { option ->
                        FilterChip(
                            selected = audience == option,
                            onClick = {
                                audience = option
                                validationError = null
                            },
                            label = {
                                val labelSuffix = when (option) {
                                    AdminBroadcastAudience.ALL_USERS -> " (${nonAdminUsers.size})"
                                    AdminBroadcastAudience.ALL_OWNERS -> " (${owners.size})"
                                    AdminBroadcastAudience.ALL_STUDENTS -> " ($studentsCount)"
                                    AdminBroadcastAudience.SPECIFIC_OWNER -> ""
                                }
                                Text("${option.label}$labelSuffix")
                            }
                        )
                    }
                }

                if (audience == AdminBroadcastAudience.SPECIFIC_OWNER) {
                    OutlinedButton(
                        onClick = { showOwnerPicker = true },
                        enabled = owners.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val libName = selectedOwner?.let { libraryByOwnerId[it.uid]?.libraryName }
                        Text(
                            text = selectedOwner?.let {
                                if (!libName.isNullOrBlank()) "${it.fullName} ($libName)" else it.fullName
                            } ?: "Choose Library Owner"
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Notification Title") },
                    placeholder = { Text("Important Update From StudySpace") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_broadcast_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Notification Message") },
                    placeholder = { Text("Festival Offer Live Now Renew Your Subscription At Special Discount") },
                    minLines = 3,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_broadcast_message_input")
                )

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = TextFormatHelper.toProperTitleCase(title)
                    val cleanMsg = TextFormatHelper.toProperTitleCase(message)
                    when {
                        recipientCount == 0 -> validationError = "No recipients available for ${audience.label}."
                        audience == AdminBroadcastAudience.SPECIFIC_OWNER && selectedOwner == null ->
                            validationError = "Please select a Library Owner."
                        cleanTitle.length < 2 -> validationError = "Please enter a notification title."
                        cleanMsg.length < 2 -> validationError = "Please enter a notification message."
                        else -> {
                            val targetDesc = if (audience == AdminBroadcastAudience.SPECIFIC_OWNER) {
                                selectedOwner!!.fullName
                            } else {
                                "$recipientCount user(s) in ${audience.label}"
                            }
                            pendingConfirm = PendingConfirmation(
                                title = "Send Admin Notification?",
                                message = "Deliver \"$cleanTitle\" to $targetDesc now?\n\nMessage: $cleanMsg",
                                onConfirm = {
                                    onSendBroadcast(
                                        audience,
                                        if (audience == AdminBroadcastAudience.SPECIFIC_OWNER) selectedOwner?.uid else null,
                                        cleanTitle,
                                        cleanMsg
                                    )
                                }
                            )
                        }
                    }
                },
                enabled = !busy && recipientCount > 0,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("admin_send_broadcast_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send ($recipientCount)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}

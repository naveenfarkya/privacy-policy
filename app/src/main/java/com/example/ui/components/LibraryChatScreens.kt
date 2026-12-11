package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatThreadStatus
import com.example.data.model.ChatTopicType
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.UserRole
import com.example.domain.TextFormatHelper
import com.example.ui.theme.StatusSuccess

private enum class ChatInboxFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    RESOLVED("Resolved")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryChatInboxScreen(
    isOwnerView: Boolean,
    threads: List<LibraryChatThread>,
    onOpenThread: (LibraryChatThread) -> Unit,
    onBack: () -> Unit,
    onStartNewChat: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    var filter by remember { mutableStateOf(ChatInboxFilter.ALL) }
    val filteredThreads = remember(threads, filter) {
        when (filter) {
            ChatInboxFilter.ALL -> threads
            ChatInboxFilter.OPEN -> threads.filter { !it.isResolved }
            ChatInboxFilter.RESOLVED -> threads.filter { it.isResolved }
        }
    }
    val openCount = remember(threads) { threads.count { !it.isResolved } }
    val resolvedCount = remember(threads) { threads.count { it.isResolved } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isOwnerView) "Student Queries & Complaints" else "Library Chat & Support",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$openCount Open • $resolvedCount Resolved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_inbox_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (onStartNewChat != null) {
                        IconButton(
                            onClick = onStartNewChat,
                            modifier = Modifier.testTag("chat_inbox_new_query_button")
                        ) {
                            Icon(Icons.Rounded.AddComment, contentDescription = "New Query")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                ChatInboxFilter.entries.forEach { item ->
                    val count = when (item) {
                        ChatInboxFilter.ALL -> threads.size
                        ChatInboxFilter.OPEN -> openCount
                        ChatInboxFilter.RESOLVED -> resolvedCount
                    }
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text("${item.label} ($count)") }
                    )
                }
            }

            if (filteredThreads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Text(
                            text = if (isOwnerView) {
                                "No student queries or complaints here yet."
                            } else {
                                "No library conversations yet. Open any library profile to ask a question or submit a complaint."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (onStartNewChat != null) {
                            Button(onClick = onStartNewChat, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ask A Library")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredThreads, key = { it.id }) { thread ->
                        val isUnread = if (isOwnerView) thread.unreadByOwner else thread.unreadByStudent
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUnread) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenThread(thread) }
                                .testTag("chat_thread_card_${thread.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = thread.parsedTopicType.label,
                                            tone = when (thread.parsedTopicType) {
                                                ChatTopicType.COMPLAINT -> StatusTone.ERROR
                                                ChatTopicType.QUERY -> StatusTone.INFO
                                                ChatTopicType.INFO -> StatusTone.PURPLE
                                            }
                                        )
                                        StatusPill(
                                            text = if (thread.isResolved) "Resolved" else "Open",
                                            tone = if (thread.isResolved) StatusTone.SUCCESS else StatusTone.WARNING
                                        )
                                        if (isUnread) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatDateTimeShort(thread.updatedAt ?: thread.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = thread.subject.ifBlank { thread.parsedTopicType.label },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = if (isOwnerView) {
                                        "Student: ${thread.studentName}" +
                                            if (thread.studentMobile.isNotBlank()) " (${thread.studentMobile})" else ""
                                    } else {
                                        "Library: ${thread.libraryName}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = thread.lastMessageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryChatConversationScreen(
    thread: LibraryChatThread,
    messages: List<LibraryChatMessage>,
    isOwnerView: Boolean,
    busy: Boolean,
    onSendMessage: (String, () -> Unit) -> Unit,
    onToggleResolved: ((ChatThreadStatus) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = thread.subject.ifBlank { thread.parsedTopicType.label },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isOwnerView) {
                                "${thread.studentName} • ${thread.parsedTopicType.label}"
                            } else {
                                "${thread.libraryName} • ${thread.parsedTopicType.label}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_conversation_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    StatusPill(
                        text = if (thread.isResolved) "Resolved" else "Open",
                        tone = if (thread.isResolved) StatusTone.SUCCESS else StatusTone.WARNING,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = TextFormatHelper.toLiveTitleCase(it) },
                        placeholder = {
                            Text(
                                if (isOwnerView) "Write Reply To Student..." else "Write Your Message..."
                            )
                        },
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_composer_input")
                    )
                    Button(
                        onClick = {
                            val clean = TextFormatHelper.toProperTitleCase(draft)
                            if (clean.isNotBlank()) {
                                onSendMessage(clean) { draft = "" }
                            }
                        },
                        enabled = !busy && draft.trim().isNotEmpty(),
                        shape = CircleShape,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.testTag("chat_send_message_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Owner Resolve / Reopen Control Bar OR Student Resolved Banner
            if (isOwnerView && onToggleResolved != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (thread.isResolved) {
                            StatusSuccess.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (thread.isResolved) "Marked As Resolved" else "Active Student ${thread.parsedTopicType.label}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (thread.isResolved) StatusSuccess else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (thread.isResolved) {
                                    "Student sees the Resolved label on this chat."
                                } else {
                                    "Reply below and mark as resolved once fixed."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (!thread.isResolved) {
                            Button(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Mark As Resolved?",
                                        message = "Mark ${thread.studentName}'s ${thread.parsedTopicType.label} (\"${thread.subject}\") as Resolved? The student will be notified with a Resolved badge.",
                                        onConfirm = { onToggleResolved(ChatThreadStatus.RESOLVED) }
                                    )
                                },
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("owner_mark_resolved_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mark Resolved", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Reopen Conversation?",
                                        message = "Change status back to Open for ${thread.studentName}?",
                                        onConfirm = { onToggleResolved(ChatThreadStatus.OPEN) }
                                    )
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("owner_reopen_chat_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reopen", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            } else if (thread.isResolved) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = StatusSuccess.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Text(
                            text = "Resolved by ${thread.libraryName}. You can still send a message if you need more help.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = if (isOwnerView) {
                        msg.senderRole.equals(UserRole.OWNER.name, ignoreCase = true)
                    } else {
                        msg.senderRole.equals(UserRole.STUDENT.name, ignoreCase = true)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isMine) 16.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 16.dp
                            ),
                            color = if (isMine) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = if (isMine) "You" else msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMine) {
                                        Color.White.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatDateTimeShort(msg.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) {
                                        Color.White.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewLibraryQueryDialog(
    library: Library,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmitQuery: (topicType: ChatTopicType, subject: String, firstMessage: String) -> Unit
) {
    var topicType by remember { mutableStateOf(ChatTopicType.QUERY) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Rounded.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Chat With ${library.libraryName}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ask for library details, seat timing, or submit a complaint directly to the Library Owner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChatTopicType.entries.forEach { type ->
                        FilterChip(
                            selected = topicType == type,
                            onClick = { topicType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = {
                        subject = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Subject") },
                    placeholder = {
                        Text(
                            when (topicType) {
                                ChatTopicType.COMPLAINT -> "WiFi Speed Or AC Issue"
                                ChatTopicType.QUERY -> "Seat Timing Or Shift Query"
                                ChatTopicType.INFO -> "Fee Plan Information"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_query_subject_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = TextFormatHelper.toLiveTitleCase(it)
                        validationError = null
                    },
                    label = { Text("Your Message") },
                    placeholder = { Text("Hello Sir Mujhe Morning Shift Ki Timing Janni Hai") },
                    minLines = 3,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_query_message_input")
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
                    val cleanSub = TextFormatHelper.toProperTitleCase(subject)
                    val cleanMsg = TextFormatHelper.toProperTitleCase(message)
                    when {
                        cleanSub.length < 2 -> validationError = "Please enter a short subject."
                        cleanMsg.length < 2 -> validationError = "Please write your message."
                        else -> {
                            pendingConfirm = PendingConfirmation(
                                title = "Send ${topicType.label}?",
                                message = "Send your ${topicType.label.lowercase()} \"$cleanSub\" to ${library.libraryName}?",
                                onConfirm = { onSubmitQuery(topicType, cleanSub, cleanMsg) }
                            )
                        }
                    }
                },
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("submit_new_query_button")
            ) {
                Text("Send ${topicType.label}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}

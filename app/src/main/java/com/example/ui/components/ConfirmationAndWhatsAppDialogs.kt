package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ExpiryReminderHelper
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError

val WhatsAppGreen = Color(0xFF1B8A4B)

data class PendingConfirmation(
    val title: String,
    val message: String,
    val isDestructive: Boolean = false,
    val onConfirm: () -> Unit
)

/**
 * Standardized Yes / No confirmation dialog shown before performing any mutating action.
 */
@Composable
fun ConfirmActionDialog(
    pending: PendingConfirmation?,
    busy: Boolean = false,
    onDismiss: () -> Unit
) {
    if (pending == null) return
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = pending.title,
                fontWeight = FontWeight.Bold,
                color = if (pending.isDestructive) StatusError else IndigoPrimary
            )
        },
        text = {
            Text(
                text = pending.message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val action = pending.onConfirm
                    onDismiss()
                    action()
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (pending.isDestructive) StatusError else IndigoPrimary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("confirm_dialog_yes_button")
            ) {
                Text(strings.yes, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("confirm_dialog_no_button")
            ) {
                Text(strings.no)
            }
        }
    )
}

data class PendingWhatsAppMessage(
    val recipientName: String,
    val phoneNumber: String,
    val title: String,
    val message: String,
    val onAlsoNotifyInApp: (() -> Unit)? = null
)

/**
 * Opens WhatsApp directly to the recipient's number with a pre-filled reminder message,
 * falling back cleanly to WhatsApp Business, browser wa.me link, or system share sheet.
 */
fun openWhatsAppMessage(context: Context, phoneNumber: String, message: String) {
    val cleanPhone = ExpiryReminderHelper.normalizeWhatsAppPhone(phoneNumber)
    val encodedText = Uri.encode(message)
    val waUrl = if (cleanPhone.length >= 10) {
        "https://wa.me/$cleanPhone?text=$encodedText"
    } else {
        "https://wa.me/?text=$encodedText"
    }
    val waUri = Uri.parse(waUrl)

    // 1. Try official WhatsApp directly
    val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(waIntent)
        return
    } catch (_: Exception) {
    }

    // 2. Try WhatsApp Business directly
    val waBizIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
        setPackage("com.whatsapp.w4b")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(waBizIntent)
        return
    } catch (_: Exception) {
    }

    // 3. Fallback to generic VIEW (handles wa.me via browser or installed WhatsApp clones)
    val genericView = Intent(Intent.ACTION_VIEW, waUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(genericView)
        return
    } catch (_: Exception) {
    }

    // 4. Final fallback: Android Share sheet
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    try {
        context.startActivity(Intent.createChooser(shareIntent, "Send Reminder Message"))
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open WhatsApp on this device.", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Yes / No preview confirmation dialog for auto-generated WhatsApp plan-expiry reminders.
 * Lets Admin or Owner inspect/edit the auto-generated message before opening WhatsApp.
 */
@Composable
fun WhatsAppConfirmDialog(
    pending: PendingWhatsAppMessage?,
    onDismiss: () -> Unit
) {
    if (pending == null) return
    val context = LocalContext.current
    var editableMessage by remember(pending.recipientName, pending.message) {
        mutableStateOf(pending.message)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = pending.title,
                fontWeight = FontWeight.Bold,
                color = WhatsAppGreen
            )
        },
        text = {
            Column {
                Text(
                    text = "To: ${pending.recipientName}" +
                        if (pending.phoneNumber.isNotBlank()) " (${pending.phoneNumber})" else "",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = editableMessage,
                    onValueChange = { editableMessage = it },
                    label = { Text("Auto-Generated WhatsApp Message") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 4,
                    maxLines = 8
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalMsg = editableMessage.trim().ifBlank { pending.message }
                    pending.onAlsoNotifyInApp?.invoke()
                    onDismiss()
                    openWhatsAppMessage(context, pending.phoneNumber, finalMsg)
                },
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("whatsapp_confirm_yes_button")
            ) {
                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Yes, Send WhatsApp", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("whatsapp_confirm_no_button")
            ) {
                Text("No")
            }
        }
    )
}

@Composable
fun WhatsAppRemindButton(
    text: String = "WhatsApp",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = WhatsAppGreen,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Chat,
            contentDescription = "WhatsApp",
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text, maxLines = 1, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
    }
}

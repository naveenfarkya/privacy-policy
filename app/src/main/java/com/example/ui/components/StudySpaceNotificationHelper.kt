package com.example.ui.components

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AdminAlert
import com.example.data.model.AppNotification
import com.example.domain.AccountingEngine

/**
 * Posts Android system status-bar / heads-up notifications at the top of the phone for newly
 * arrived unread StudySpace alerts (reminders, birthdays, approvals, subscription alerts).
 * Deduplicates by notification ID in SharedPreferences so alerts don't repeat on app relaunch.
 */
object StudySpaceNotificationHelper {
    private const val LEGACY_CHANNEL_ID = "studyspace_alerts_high"
    private const val CHANNEL_ID = "studyspace_alerts_smooth_v2"
    private const val CHANNEL_NAME = "StudySpace Alerts & Reminders"
    private const val PREFS_NAME = "studyspace_shown_notifications"
    private const val MAX_STORED_IDS = 120

    fun smoothToneUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.studyspace_smooth_tone}")

    fun playSmoothTonePreview(context: Context) {
        runCatching {
            val ringtone = RingtoneManager.getRingtone(context, smoothToneUri(context))
            ringtone?.play()
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            // Clean up legacy channel so Android uses our custom smooth tone channel cleanly
            if (mgr.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
                mgr.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            }
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Fee reminders, plan expiry alerts, birthday wishes, and approval updates"
                    enableVibration(true)
                    setSound(smoothToneUri(context), audioAttrs)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postUnreadUserNotifications(
        context: Context,
        userId: String,
        notifications: List<AppNotification>
    ): List<AppNotification> {
        if (userId.isBlank() || notifications.isEmpty()) return emptyList()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefKey = "shown_user_$userId"
        val shown = prefs.getStringSet(prefKey, emptySet())?.toMutableSet() ?: mutableSetOf()

        val unseen = notifications.filter { !it.read && it.id.isNotBlank() && it.id !in shown }.take(4)
        if (unseen.isEmpty()) return emptyList()

        val canPostSystem = hasNotificationPermission(context)
        var postedSystem = false
        if (canPostSystem) {
            ensureChannel(context)
            unseen.forEach { notif ->
                val ok = postSystemNotification(
                    context = context,
                    notificationId = notif.id.hashCode(),
                    title = notif.title.ifBlank { "StudySpace" },
                    body = notif.message
                )
                if (ok) postedSystem = true
            }
        }
        if (!postedSystem) {
            // Play smooth chime in-app so Owner/Student never misses a live plan alert even without system permission
            playSmoothTonePreview(context)
        }
        unseen.forEach { shown.add(it.id) }
        val trimmed = if (shown.size > MAX_STORED_IDS) shown.toList().takeLast(MAX_STORED_IDS).toSet() else shown
        prefs.edit().putStringSet(prefKey, trimmed).apply()
        return unseen
    }

    fun postUnreadAdminAlerts(
        context: Context,
        adminId: String,
        alerts: List<AdminAlert>
    ): List<AdminAlert> {
        if (adminId.isBlank() || alerts.isEmpty()) return emptyList()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefKey = "shown_admin_$adminId"
        val shown = prefs.getStringSet(prefKey, emptySet())?.toMutableSet() ?: mutableSetOf()

        val unseen = alerts.filter { !it.read && it.id.isNotBlank() && it.id !in shown }.take(4)
        if (unseen.isEmpty()) return emptyList()

        val canPostSystem = hasNotificationPermission(context)
        var postedSystem = false
        if (canPostSystem) {
            ensureChannel(context)
            unseen.forEach { alert ->
                val ok = postSystemNotification(
                    context = context,
                    notificationId = alert.id.hashCode(),
                    title = alert.title.ifBlank { "StudySpace Admin" },
                    body = alert.message
                )
                if (ok) postedSystem = true
            }
        }
        if (!postedSystem) {
            // Play smooth chime in-app so Admin always hears new library plan purchases/renewals
            playSmoothTonePreview(context)
        }
        unseen.forEach { shown.add(it.id) }
        val trimmed = if (shown.size > MAX_STORED_IDS) shown.toList().takeLast(MAX_STORED_IDS).toSet() else shown
        prefs.edit().putStringSet(prefKey, trimmed).apply()
        return unseen
    }

    private fun postSystemNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        return try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val pendingIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(smoothToneUri(context))
                .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; fall back to in-app tone
            false
        }
    }
}

/**
 * Requests Android 13+ POST_NOTIFICATIONS runtime permission once cleanly when user enters the app.
 */
@Composable
fun NotificationPermissionRequester() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Graceful handling whether granted or denied */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !StudySpaceNotificationHelper.hasNotificationPermission(context)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
fun TopNotificationBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag("top_notification_bell_button")
    ) {
        BadgedBox(
            badge = {
                if (unreadCount > 0) {
                    Badge {
                        Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                    }
                }
            }
        ) {
            Icon(
                imageVector = if (unreadCount > 0) Icons.Default.NotificationsActive else Icons.Outlined.NotificationsNone,
                contentDescription = "Notifications"
            )
        }
    }
}

@Composable
fun NotificationTrayDialog(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
        title = { Text("Notifications", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Phone alerts & reminders • Auto-deleted after 15 days",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (notifications.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "You're all caught up! New reminders, birthday wishes, and plan updates appear here and in your phone notification bar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            val isBirthday = notif.category.equals("BIRTHDAY_WISH", ignoreCase = true)
                            val container = when {
                                isBirthday -> MaterialTheme.colorScheme.tertiaryContainer
                                !notif.read -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = container),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (!notif.read) onMarkRead(notif.id) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isBirthday) {
                                            Icon(
                                                Icons.Default.Cake,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = notif.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!notif.read) {
                                            StatusPill(text = "New", tone = StatusTone.INFO)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = notif.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = formatDateTimeShort(notif.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            val ctx = LocalContext.current
            TextButton(onClick = { StudySpaceNotificationHelper.playSmoothTonePreview(ctx) }) {
                Text("Play Tone")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

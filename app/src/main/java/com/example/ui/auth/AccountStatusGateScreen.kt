package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.UserProfile
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning

@Composable
fun AccountStatusGateScreen(
    profile: UserProfile,
    onSignOut: () -> Unit
) {
    val isPending = profile.parsedStatus == AccountStatus.PENDING_APPROVAL
    val accent = if (isPending) StatusWarning else StatusError
    val icon = if (isPending) Icons.Rounded.HourglassTop else Icons.Rounded.Block
    val title = when (profile.parsedStatus) {
        AccountStatus.PENDING_APPROVAL -> "Library Approval Pending"
        AccountStatus.REJECTED -> "Application Not Approved"
        AccountStatus.SUSPENDED -> "Account Suspended"
        AccountStatus.REMOVED -> "Account Removed"
        AccountStatus.ACTIVE -> "Account Active"
    }
    val subtitle = when (profile.parsedStatus) {
        AccountStatus.PENDING_APPROVAL ->
            "Thank you, ${profile.fullName}. Your Library Owner registration has been sent to StudySpace Admin. Your library will appear in student search as soon as Admin approves your account. This screen updates automatically in real time."
        AccountStatus.REJECTED ->
            "Your Library Owner registration was not approved by StudySpace Admin. Please contact support for clarification."
        AccountStatus.SUSPENDED ->
            "Your StudySpace account is currently suspended by Admin. Access to platform features is temporarily restricted."
        AccountStatus.REMOVED ->
            "This StudySpace account has been removed by Admin."
        AccountStatus.ACTIVE -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        StudySpaceCard(modifier = Modifier.widthIn(max = 480.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                StatusPill(
                    text = profile.parsedStatus.label,
                    tone = if (isPending) StatusTone.WARNING else StatusTone.ERROR
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_gate_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}

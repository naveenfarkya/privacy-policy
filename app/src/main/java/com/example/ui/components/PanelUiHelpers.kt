package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankVerificationStatus
import com.example.data.model.CashbackStatus
import com.example.data.model.SettlementStatus
import com.example.data.remote.FirestoreCompressedImageStore
import com.example.domain.AccountingEngine
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

fun formatDateShort(ts: Timestamp?): String {
    if (ts == null) return "—"
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(ts.toDate())
}

fun formatDateTimeShort(ts: Timestamp?): String {
    if (ts == null) return "Just now"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(ts.toDate())
}

fun admissionStatusTone(status: AdmissionStatus): StatusTone = when (status) {
    AdmissionStatus.ACTIVE, AdmissionStatus.APPROVED -> StatusTone.SUCCESS
    AdmissionStatus.PENDING_VERIFICATION, AdmissionStatus.PENDING_PAYMENT -> StatusTone.WARNING
    AdmissionStatus.REJECTED, AdmissionStatus.CANCELLED -> StatusTone.ERROR
    AdmissionStatus.EXPIRED -> StatusTone.INFO
}

fun approvalStatusTone(status: ApprovalStatus): StatusTone = when (status) {
    ApprovalStatus.APPROVED -> StatusTone.SUCCESS
    ApprovalStatus.PENDING_APPROVAL -> StatusTone.WARNING
    ApprovalStatus.REJECTED, ApprovalStatus.SUSPENDED, ApprovalStatus.REMOVED -> StatusTone.ERROR
}

fun accountStatusTone(status: AccountStatus): StatusTone = when (status) {
    AccountStatus.ACTIVE -> StatusTone.SUCCESS
    AccountStatus.PENDING_APPROVAL -> StatusTone.WARNING
    AccountStatus.REJECTED, AccountStatus.SUSPENDED, AccountStatus.REMOVED -> StatusTone.ERROR
}

fun bankStatusTone(status: BankVerificationStatus): StatusTone = when (status) {
    BankVerificationStatus.VERIFIED -> StatusTone.SUCCESS
    BankVerificationStatus.PENDING -> StatusTone.WARNING
    BankVerificationStatus.REJECTED -> StatusTone.ERROR
}

fun settlementStatusTone(status: SettlementStatus): StatusTone = when (status) {
    SettlementStatus.PAID -> StatusTone.SUCCESS
    SettlementStatus.PARTIALLY_PAID -> StatusTone.WARNING
    SettlementStatus.OPEN -> StatusTone.INFO
}

fun cashbackStatusTone(status: CashbackStatus): StatusTone = when (status) {
    CashbackStatus.PAID -> StatusTone.SUCCESS
    CashbackStatus.APPROVED -> StatusTone.PURPLE
    CashbackStatus.PENDING_APPROVAL -> StatusTone.WARNING
    CashbackStatus.REJECTED -> StatusTone.ERROR
}

enum class PaymentDueSeverity { NONE, WARNING, ERROR }

data class PaymentDueInfo(
    val isDue: Boolean,
    val severity: PaymentDueSeverity,
    val badgeLabel: String,
    val badgeTone: StatusTone,
    val alertTitle: String,
    val alertMessage: String,
    val dueAmount: Long = 0L
)

/**
 * Evaluates whether a single admission has a pending, rejected, overdue, or soon-due payment.
 * Shared across Student Panel, Library Owner Panel, and Admin Panel.
 */
fun evaluateAdmissionPaymentDue(admission: Admission, nowMs: Long = System.currentTimeMillis()): PaymentDueInfo {
    val feeLabel = AccountingEngine.formatInr(admission.finalPayableAmount)
    return when (admission.parsedStatus) {
        AdmissionStatus.PENDING_PAYMENT -> PaymentDueInfo(
            isDue = true,
            severity = PaymentDueSeverity.ERROR,
            badgeLabel = "Cash Due",
            badgeTone = StatusTone.ERROR,
            alertTitle = "Library Fee Due ($feeLabel)",
            alertMessage = "Fee of $feeLabel for ${admission.libraryName} (${admission.planName}) is due. Please pay cash at the library counter so the Library Owner can activate your seat.",
            dueAmount = admission.finalPayableAmount
        )

        AdmissionStatus.PENDING_VERIFICATION -> PaymentDueInfo(
            isDue = false,
            severity = PaymentDueSeverity.WARNING,
            badgeLabel = "Pending Verification",
            badgeTone = StatusTone.WARNING,
            alertTitle = "Verification Pending ($feeLabel)",
            alertMessage = "Payment proof (UTR: ${admission.utrNumber}) for ${admission.libraryName} is waiting for Admin verification.",
            dueAmount = 0L
        )

        AdmissionStatus.REJECTED -> PaymentDueInfo(
            isDue = true,
            severity = PaymentDueSeverity.ERROR,
            badgeLabel = "Rejected • Due",
            badgeTone = StatusTone.ERROR,
            alertTitle = "Payment Rejected — Action Required",
            alertMessage = "Payment for ${admission.libraryName} was rejected${if (admission.adminNote.isNotBlank()) " (${admission.adminNote})" else ""}. Please repay $feeLabel or apply again.",
            dueAmount = admission.finalPayableAmount
        )

        AdmissionStatus.EXPIRED -> PaymentDueInfo(
            isDue = true,
            severity = PaymentDueSeverity.ERROR,
            badgeLabel = "Expired • Due",
            badgeTone = StatusTone.ERROR,
            alertTitle = "Fee Overdue — Plan Expired",
            alertMessage = "Your ${admission.planName} at ${admission.libraryName} expired on ${formatDateShort(admission.expiryDate)}. Renew now to continue your seat.",
            dueAmount = admission.finalPayableAmount
        )

        AdmissionStatus.ACTIVE, AdmissionStatus.APPROVED -> {
            val expiryMs = admission.expiryDate?.toDate()?.time
            if (expiryMs != null) {
                val diffDays = TimeUnit.MILLISECONDS.toDays(expiryMs - nowMs)
                when {
                    expiryMs <= nowMs -> PaymentDueInfo(
                        isDue = true,
                        severity = PaymentDueSeverity.ERROR,
                        badgeLabel = "Payment Overdue",
                        badgeTone = StatusTone.ERROR,
                        alertTitle = "Payment Overdue!",
                        alertMessage = "${admission.planName} at ${admission.libraryName} expired on ${formatDateShort(admission.expiryDate)}. Please pay renewal fee immediately.",
                        dueAmount = admission.finalPayableAmount
                    )

                    diffDays <= 5L -> PaymentDueInfo(
                        isDue = true,
                        severity = PaymentDueSeverity.ERROR,
                        badgeLabel = if (diffDays == 0L) "Due Today" else "Due in ${diffDays}d",
                        badgeTone = StatusTone.WARNING,
                        alertTitle = if (diffDays == 0L) "Library Fee Due Today!" else "Fee Due in $diffDays Day(s)",
                        alertMessage = "Next fee for ${admission.libraryName} (${admission.planName}) is due on ${formatDateShort(admission.nextFeeDueDate ?: admission.expiryDate)}.",
                        dueAmount = admission.finalPayableAmount
                    )

                    else -> PaymentDueInfo(
                        isDue = false,
                        severity = PaymentDueSeverity.NONE,
                        badgeLabel = "Paid • Active",
                        badgeTone = StatusTone.SUCCESS,
                        alertTitle = "Paid",
                        alertMessage = "Valid until ${formatDateShort(admission.expiryDate)}."
                    )
                }
            } else {
                PaymentDueInfo(
                    isDue = false,
                    severity = PaymentDueSeverity.NONE,
                    badgeLabel = "Paid • Active",
                    badgeTone = StatusTone.SUCCESS,
                    alertTitle = "Paid",
                    alertMessage = "Active admission."
                )
            }
        }

        AdmissionStatus.CANCELLED -> PaymentDueInfo(
            isDue = false,
            severity = PaymentDueSeverity.NONE,
            badgeLabel = "Cancelled",
            badgeTone = StatusTone.INFO,
            alertTitle = "Cancelled",
            alertMessage = "Admission cancelled."
        )
    }
}

class ReliableImagePickerState(
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit,
    val launchFiles: () -> Unit
)

/**
 * Reliable image picker combining Live Camera capture (runtime CAMERA permission + FileProvider),
 * zero-permission Android Photo Picker (PickVisualMedia), and Storage Access Framework (OpenDocument)
 * so uploads work seamlessly across physical devices and emulators.
 */
@Composable
fun rememberReliableImagePicker(
    maxDimensionPx: Int = 720,
    maxBytes: Int = 140_000,
    onLoadingChanged: (Boolean) -> Unit = {},
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
): ReliableImagePickerState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageStore = remember { FirestoreCompressedImageStore() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val handleUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                onLoadingChanged(true)
                val result = imageStore.encodeImageFromUri(
                    context = context,
                    uri = uri,
                    maxDimensionPx = maxDimensionPx,
                    maxBytes = maxBytes
                )
                onLoadingChanged(false)
                result.onSuccess(onSuccess)
                    .onFailure { onError(it.localizedMessage ?: "Unable to upload selected photo.") }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handleUri(uri) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handleUri(uri) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            handleUri(capturedUri)
        }
    }

    fun startCameraCapture() {
        try {
            val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (_: Exception) {
            pendingCameraUri = null
            onError("Camera is unavailable on this device. Please use Gallery or Files.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCameraCapture()
        } else {
            onError("Camera permission is needed to take a live photo. You can also choose from Gallery or Files.")
        }
    }

    return remember(photoPickerLauncher, openDocumentLauncher, takePictureLauncher, cameraPermissionLauncher) {
        ReliableImagePickerState(
            launchCamera = {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    startCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            launchGallery = {
                try {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: Exception) {
                    try {
                        openDocumentLauncher.launch(arrayOf("image/*"))
                    } catch (_: Exception) {
                        onError("No photo picker found on this device.")
                    }
                }
            },
            launchFiles = {
                try {
                    openDocumentLauncher.launch(arrayOf("image/*"))
                } catch (_: Exception) {
                    onError("Unable to open file browser on this device.")
                }
            }
        )
    }
}

@Composable
fun PaymentDueAlertCard(
    title: String,
    message: String,
    isError: Boolean = true,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bg = if (isError) StatusErrorBg else StatusWarningBg
    val fg = if (isError) StatusError else StatusWarning
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.2.dp, fg.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Payment due alert",
                    tint = fg,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.92f)
                    )
                }
            }
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onActionClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = fg,
                        contentColor = Color.White
                    )
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(IndigoPrimary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = IndigoPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(14.dp))
                action()
            }
        }
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
fun NotificationItemCard(
    title: String,
    message: String,
    timestamp: Timestamp?,
    read: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(
            1.dp,
            if (read) MaterialTheme.colorScheme.outlineVariant else IndigoPrimary.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsNone,
                contentDescription = "Notification",
                tint = if (read) MaterialTheme.colorScheme.onSurfaceVariant else IndigoPrimary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (read) FontWeight.Medium else FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!read) {
                        StatusPill(text = "New", tone = StatusTone.INFO)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formatDateTimeShort(timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FullScreenBase64ImageDialog(
    title: String,
    base64: String,
    onDismiss: () -> Unit
) {
    val store = remember { FirestoreCompressedImageStore() }
    val bitmap = remember(base64) { store.decodeBase64ToImageBitmap(base64) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0E1222)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close preview",
                            tint = Color.White
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Text(
                            text = "Image unavailable",
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

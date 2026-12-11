package com.example.ui.owner

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.Library
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.LibraryReferralManager
import com.example.domain.ReferralWalletHelper
import com.example.domain.ResolvedOwnerPlan
import com.example.domain.SoftwarePlanPricingEngine
import com.example.domain.UpiQrImageHelper
import com.example.domain.UpiResponseParser
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.formatDateShort
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

/**
 * Library Owner Software Subscription screen.
 * Supports:
 * - Dynamic Admin-configured plans
 * - Grandfathered Loyalty Price Lock (existing subscribers permanently keep their original plan & price)
 * - Live Festival Offers with discount banner & savings breakdown
 * - Direct UPI App launch (GPay / PhonePe / Paytm / BHIM) with automatic UTR capture
 */
@Composable
fun OwnerSubscriptionScreen(
    profile: UserProfile,
    library: Library?,
    subscription: OwnerSubscription?,
    payments: List<SubscriptionPayment>,
    softwarePlans: List<SoftwarePlan>,
    platformConfig: PlatformConfig,
    isLockedMode: Boolean,
    busy: Boolean,
    initialSelectedPlanId: String? = null,
    initialAutoFilledUtr: String = "",
    onConsumeInitialAutoUtr: () -> Unit = {},
    onUpdateAutoRenewPrefs: (SubscriptionPlanType, Boolean) -> Unit = { _, _ -> },
    onSubmitPayment: (ResolvedOwnerPlan, String, () -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val resolvedPlans = remember(softwarePlans, subscription, platformConfig) {
        SoftwarePlanPricingEngine.resolvePlansForOwner(
            remoteCatalog = softwarePlans,
            subscription = subscription,
            config = platformConfig
        )
    }

    var selectedPlanId by remember(resolvedPlans, initialSelectedPlanId) {
        val initial = initialSelectedPlanId?.let { id -> resolvedPlans.firstOrNull { it.id == id } }
            ?: resolvedPlans.firstOrNull { it.isLockedLoyaltyPlan }
            ?: resolvedPlans.firstOrNull()
        mutableStateOf(initial?.id ?: "")
    }
    val selectedPlan = resolvedPlans.firstOrNull { it.id == selectedPlanId } ?: resolvedPlans.firstOrNull()

    val lang = LocalAppLanguage.current
    var autoRenewReminder by remember(subscription?.autoRenewReminderEnabled) {
        mutableStateOf(subscription?.autoRenewReminderEnabled ?: true)
    }
    var utrNumber by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }
    var qrSavedNotice by remember { mutableStateOf<String?>(null) }
    var showFullQrDialog by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    LaunchedEffect(initialAutoFilledUtr) {
        if (initialAutoFilledUtr.isNotBlank()) {
            utrNumber = initialAutoFilledUtr
            onConsumeInitialAutoUtr()
        }
    }

    val hasPendingPayment = payments.any { it.parsedStatus == SubscriptionPaymentStatus.PENDING_VERIFICATION }
    val daysLeft = subscription?.daysRemaining() ?: 0L
    val isUnlocked = subscription?.isPanelUnlocked() == true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. STATUS BANNER
        item {
            if (isLockedMode) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (hasPendingPayment) StatusInfo.copy(alpha = 0.12f) else StatusError.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.5.dp,
                        if (hasPendingPayment) StatusInfo else StatusError
                    )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (hasPendingPayment) Icons.Rounded.Schedule else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (hasPendingPayment) StatusInfo else StatusError,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    hasPendingPayment -> "Payment Under Admin Verification"
                                    subscription?.parsedStatus == SubscriptionStatus.REJECTED -> "Subscription Payment Rejected"
                                    else -> "Free Trial / Plan Expired — Panel Locked"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (hasPendingPayment) StatusInfo else StatusError
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                hasPendingPayment ->
                                    "Your UPI UTR has been sent to StudySpace Admin. As soon as Admin approves, your Library Panel will automatically unlock and go live!"
                                subscription?.parsedStatus == SubscriptionStatus.REJECTED ->
                                    "Reason: ${subscription.adminNote.ifBlank { "Please verify your UPI UTR number." }}\nPay via UPI App below and submit your UTR to reactivate."
                                else ->
                                    "Your Free Trial or previous plan has ended. Choose a subscription plan below, pay via QR Code, and once Admin verifies your UTR your panel continues right where you left off."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusSuccess.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_data_safe_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Your data is safe",
                                    tint = StatusSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "100% Data Safe: Your library profile, student records, and financial history are NEVER deleted on plan expiry. Panel access simply pauses and resumes immediately after renewal.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (platformConfig.supportWhatsAppNumber.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val intent = ReferralWalletHelper.buildWhatsAppChatIntent(
                                        phoneNumber = platformConfig.supportWhatsAppNumber,
                                        prefilledMessage = "Hello StudySpace Admin, my library (${library?.libraryName ?: profile.fullName}) plan needs renewal assistance."
                                    )
                                    if (intent != null) {
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF16A34A),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_locked_whatsapp_admin_button")
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("WhatsApp StudySpace Admin", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                GradientBannerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = subscription?.displayPlanName() ?: "1st Month Free Trial",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isUnlocked) "$daysLeft day(s) remaining • Panel Live" else "Renew to keep panel live",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        StatusPill(
                            text = if (isUnlocked) "LIVE" else "EXPIRED",
                            tone = if (isUnlocked) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Valid until: ${formatDateShort(subscription?.subscriptionEndDate ?: subscription?.trialEndDate)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // 1B. FESTIVAL OFFER BANNER (WHEN ENABLED BY ADMIN)
        if (platformConfig.festivalOfferEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StatusWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, StatusWarning),
                    modifier = Modifier.fillMaxWidth().testTag("owner_festival_offer_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = "Festival Offer",
                            tint = StatusWarning,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = platformConfig.festivalOfferTitle.ifBlank { "Festival Special Offer" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                val badge = buildString {
                                    if (platformConfig.festivalDiscountPercent > 0L) append("${platformConfig.festivalDiscountPercent}% OFF")
                                    if (platformConfig.festivalDiscountPercent > 0L && platformConfig.festivalFlatDiscountInr > 0L) append(" + ")
                                    if (platformConfig.festivalFlatDiscountInr > 0L) append("₹${platformConfig.festivalFlatDiscountInr} OFF")
                                }.ifBlank { "SPECIAL OFFER" }
                                StatusPill(text = badge, tone = StatusTone.WARNING)
                            }
                            if (platformConfig.festivalOfferDescription.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = platformConfig.festivalOfferDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (platformConfig.festivalValidUntilLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Validity: ${platformConfig.festivalValidUntilLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusWarning
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. DYNAMIC PLAN SELECTION (WITH LOYALTY PRICE LOCK & FESTIVAL DISCOUNTS)
        item {
            SectionHeader(
                title = "Choose Management Plan",
                subtitle = if (resolvedPlans.any { it.isLockedLoyaltyPlan }) {
                    "Your originally purchased plan & rate is locked permanently for you!"
                } else {
                    "1st Month is FREE for new libraries. Pay directly via UPI App."
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                resolvedPlans.forEach { plan ->
                    DynamicSubscriptionPlanCard(
                        plan = plan,
                        selected = selectedPlan?.id == plan.id,
                        onClick = { selectedPlanId = plan.id },
                        testTagName = "owner_plan_card_${plan.id}"
                    )
                }
            }
        }

        // 3. AUTO-RENEW POPUP & REMINDER PREFERENCE
        if (subscription != null && selectedPlan != null) {
            item {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Smart Auto-Renew Popup",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Auto-popup with 1-tap UPI Pay before plan expires (${selectedPlan.planName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = autoRenewReminder,
                            onCheckedChange = { checked ->
                                pendingConfirm = PendingConfirmation(
                                    title = if (checked) "Enable Smart Auto-Renew Popup?" else "Disable Smart Auto-Renew Popup?",
                                    message = if (checked) {
                                        "Show a 1-tap UPI renewal popup automatically 7 days before your plan expires?"
                                    } else {
                                        "Turn off automatic plan expiry renewal popups?"
                                    },
                                    onConfirm = {
                                        autoRenewReminder = checked
                                        onUpdateAutoRenewPrefs(selectedPlan.legacyPlanType, checked)
                                    }
                                )
                            },
                            modifier = Modifier.testTag("owner_auto_renew_switch")
                        )
                    }
                }
            }
        }

        // 4. ZERO-RISK UPI PAYMENT (SCAN / SAVE QR, COPY UPI ID, OR DIRECT UPI APP)
        if (selectedPlan != null) {
            item {
                val upiId = platformConfig.upiId.trim()
                val payeeName = platformConfig.payeeName.ifBlank { "StudySpace" }
                val uploadedAdminQr = remember(platformConfig.qrCodeBase64) {
                    UpiQrImageHelper.decodeBase64Bitmap(platformConfig.qrCodeBase64)
                }
                val generatedUpiQr = remember(upiId, payeeName, selectedPlan.finalPriceInr, selectedPlan.planName, uploadedAdminQr) {
                    if (uploadedAdminQr != null || upiId.isBlank()) null
                    else {
                        val qrContent = UpiResponseParser.buildUpiQrString(
                            upiId = upiId,
                            payeeName = payeeName,
                            amountInr = selectedPlan.finalPriceInr,
                            note = "StudySpace ${selectedPlan.planName}"
                        )
                        LibraryReferralManager.generateQrBitmap(qrContent, sizePx = 560)
                    }
                }
                val activeQrBitmap = uploadedAdminQr ?: generatedUpiQr

                if (showFullQrDialog && activeQrBitmap != null) {
                    AlertDialog(
                        onDismissRequest = { showFullQrDialog = false },
                        title = {
                            Text(
                                text = "Scan to Pay ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}",
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        text = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Image(
                                        bitmap = activeQrBitmap.asImageBitmap(),
                                        contentDescription = "Admin UPI Payment QR Code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(250.dp)
                                            .padding(10.dp)
                                    )
                                }
                                Text(
                                    text = "$payeeName${if (upiId.isNotBlank()) "\n$upiId" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Scan from another phone OR save to Gallery & open GPay/PhonePe/Paytm -> Scan from Gallery (No Risk error!).",
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    UpiQrImageHelper.saveQrBitmapToGallery(context, activeQrBitmap)
                                        .onSuccess { msg ->
                                            qrSavedNotice = msg
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            localError = err.localizedMessage ?: "Could not save QR."
                                        }
                                }
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save QR")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showFullQrDialog = false }) { Text("Close") }
                        }
                    )
                }

                StudySpaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = IndigoPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lang.pick(
                                "Pay ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} via QR Code",
                                "QR कोड से ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} भुगतान करें",
                                "QR Code se ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} Pay Karein"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = lang.pick(
                            "Scan or save the official QR code below (auto-updated from Admin's UPI ID) and submit your 12-digit UTR.",
                            "नीचे दिए गए आधिकारिक QR कोड को स्कैन या सेव करें और 12 अंकों का UTR सबमिट करें।",
                            "Neeche diye QR code ko scan ya save karke payment karein aur apna 12-digit UTR submit karein."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // AUTO-UPDATED SCANNABLE & SAVE-TO-GALLERY QR CODE (QR-ONLY, ZERO RISK ERROR)
                    if (activeQrBitmap != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
                            border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = null,
                                        tint = IndigoPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = lang.pick("Official UPI Payment QR", "आधिकारिक UPI भुगतान QR", "Official UPI Payment QR"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary
                                    )
                                    StatusPill(
                                        text = lang.pick("Safe QR Pay", "सुरक्षित QR", "Safe QR Pay"),
                                        tone = StatusTone.SUCCESS
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.clickable { showFullQrDialog = true }
                                ) {
                                    Image(
                                        bitmap = activeQrBitmap.asImageBitmap(),
                                        contentDescription = "Tap to enlarge Admin UPI QR Code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(205.dp)
                                            .padding(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = lang.pick(
                                        "Tap QR to zoom • Amount: ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}",
                                        "बड़ा देखने के लिए QR टैप करें • राशि: ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}",
                                        "Zoom ke liye QR tap karein • Amount: ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            UpiQrImageHelper.saveQrBitmapToGallery(context, activeQrBitmap)
                                                .onSuccess { msg ->
                                                    qrSavedNotice = lang.pick(
                                                        "QR saved! Open GPay, PhonePe or Paytm -> Scan from Gallery.",
                                                        "QR सेव हो गया! GPay/PhonePe/Paytm खोलें -> Scan from Gallery चुनें।",
                                                        "QR save ho gaya! GPay/PhonePe/Paytm kholein -> Scan from Gallery karein."
                                                    )
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                                .onFailure { err ->
                                                    localError = err.localizedMessage ?: "Could not save QR."
                                                }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("owner_save_admin_qr_button")
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            lang.pick("Save QR", "QR सेव करें", "Save QR"),
                                            maxLines = 1
                                        )
                                    }
                                    if (upiId.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(upiId))
                                                copiedNotice = true
                                                Toast.makeText(context, "UPI ID copied!", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("owner_copy_upi_quick_button")
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(lang.pick("Copy UPI", "UPI कॉपी", "Copy UPI"))
                                        }
                                    }
                                }
                                if (!qrSavedNotice.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = qrSavedNotice!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StatusSuccess,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // SHORT 3-STEP PAYMENT & UTR GUIDE
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StatusInfo.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_qr_payment_steps_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = lang.pick(
                                    "How to Pay (3 Easy Steps)",
                                    "भुगतान कैसे करें (3 आसान स्टेप)",
                                    "Payment Kaise Karein (3 Easy Steps)"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = IndigoPrimary
                            )
                            Text(
                                text = lang.pick(
                                    "1. Tap \"Save QR\" (or scan with another phone), open GPay / PhonePe / Paytm -> Scan from Gallery & pay ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}.",
                                    "1. \"QR सेव करें\" दबाएं (या दूसरे फोन से स्कैन करें), GPay / PhonePe / Paytm में Scan from Gallery से ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} भुगतान करें।",
                                    "1. \"Save QR\" dabayein (ya dusre phone se scan karein), GPay / PhonePe / Paytm me Scan from Gallery se ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} pay karein."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lang.pick(
                                    "2. Open your payment receipt in the UPI app and copy the 12-digit UTR / UPI Ref ID.",
                                    "2. भुगतान रसीद खोलें और 12 अंकों का UTR / UPI Ref ID कॉपी करें।",
                                    "2. Payment receipt kholein aur 12-digit UTR / UPI Ref ID copy karein."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lang.pick(
                                    "3. Paste the UTR ID in the box below and tap \"Submit UTR\" for quick Admin activation.",
                                    "3. नीचे दिए बॉक्स में UTR ID पेस्ट करें और \"UTR सबमिट करें\" दबाएं।",
                                    "3. Neeche box me UTR ID paste karein aur \"Submit UTR\" dabayein."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                    text = "Payee: $payeeName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = upiId.ifBlank { "Ask Admin to add UPI ID in Settings" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (upiId.isNotBlank()) IndigoPrimary else StatusError
                                )
                            }
                            if (upiId.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(upiId))
                                        copiedNotice = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = IndigoPrimary)
                                }
                            }
                        }
                    }
                    if (copiedNotice) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = lang.pick(
                                "UPI ID copied! Open your UPI app, pay ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}, and paste the UTR below.",
                                "UPI ID कॉपी हो गया! अपने UPI ऐप से ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} भुगतान करें और नीचे UTR डालें।",
                                "UPI ID copy ho gaya! Apne UPI app se ${AccountingEngine.formatInr(selectedPlan.finalPriceInr)} pay karein aur neeche UTR dalein."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusSuccess
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (!localError.isNullOrBlank()) {
                        ErrorBanner(message = localError!!)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = utrNumber,
                        onValueChange = {
                            utrNumber = it.trim().take(64)
                        },
                        label = {
                            Text(
                                lang.pick(
                                    "Enter 12-Digit UTR / Transaction ID *",
                                    "12 अंकों का UTR / ट्रांजेक्शन ID डालें *",
                                    "12-Digit UTR / Transaction ID Dalein *"
                                )
                            )
                        },
                        placeholder = { Text("e.g., 412345678901") },
                        supportingText = {
                            Text(
                                lang.pick(
                                    "Paste your 12-digit UTR / Ref ID from your UPI payment receipt",
                                    "UPI रसीद से 12 अंकों का UTR / Ref ID यहाँ डालें",
                                    "UPI payment receipt se 12-digit UTR / Ref ID yaha dalein"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_sub_utr_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    PrimaryActionButton(
                        text = lang.pick(
                            "Submit UTR for Approval",
                            "अप्रूवल के लिए UTR सबमिट करें",
                            "Approval Ke Liye UTR Submit Karein"
                        ),
                        loading = busy,
                        testTagName = "owner_submit_subscription_button",
                        onClick = {
                            if (utrNumber.trim().length < 4) {
                                localError = "Please enter your UPI Transaction ID / UTR (at least 4 characters)."
                            } else {
                                localError = null
                                pendingConfirm = PendingConfirmation(
                                    title = "Submit UTR for Approval?",
                                    message = "Submit UTR \"${utrNumber.trim()}\" for ${selectedPlan.planName} (${AccountingEngine.formatInr(selectedPlan.finalPriceInr)}) to StudySpace Admin?",
                                    onConfirm = {
                                        onSubmitPayment(selectedPlan, utrNumber) {
                                            utrNumber = ""
                                        }
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }

        // 5. PAYMENT HISTORY
        if (payments.isNotEmpty()) {
            item {
                SectionHeader(title = "My Subscription Payments (${payments.size})")
            }
            items(payments, key = { it.id }) { pay ->
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pay.displayPlanName()} • ${AccountingEngine.formatInr(pay.amount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = pay.parsedStatus.label,
                            tone = when (pay.parsedStatus) {
                                SubscriptionPaymentStatus.APPROVED -> StatusTone.SUCCESS
                                SubscriptionPaymentStatus.REJECTED -> StatusTone.ERROR
                                SubscriptionPaymentStatus.PENDING_VERIFICATION -> StatusTone.INFO
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    KeyValueRow("UTR / Ref ID", pay.utrNumber, boldValue = true)
                    KeyValueRow("Submitted", formatDateShort(pay.createdAt))
                    if (pay.festivalOfferTitle.isNotBlank()) {
                        KeyValueRow("Offer Applied", pay.festivalOfferTitle)
                    }
                    if (pay.adminNote.isNotBlank()) {
                        KeyValueRow("Admin Note", pay.adminNote)
                    }
                }
            }
        }

        if (isLockedMode) {
            item {
                OutlinedButton(
                    onClick = {
                        pendingConfirm = PendingConfirmation(
                            title = "Sign Out?",
                            message = "Are you sure you want to sign out of ${profile.fullName}'s account?",
                            onConfirm = onSignOut
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_locked_sign_out_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out (${profile.fullName})")
                }
            }
        }
    }
}

@Composable
private fun DynamicSubscriptionPlanCard(
    plan: ResolvedOwnerPlan,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val borderColor = when {
        selected -> IndigoPrimary
        plan.isLockedLoyaltyPlan -> StatusSuccess
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                selected -> IndigoPrimary.copy(alpha = 0.08f)
                plan.isLockedLoyaltyPlan -> StatusSuccess.copy(alpha = 0.05f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected || plan.isLockedLoyaltyPlan) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = if (plan.isLockedLoyaltyPlan) "YOUR LOCKED LOYALTY PLAN" else plan.badge,
                        tone = if (plan.isLockedLoyaltyPlan) StatusTone.SUCCESS else StatusTone.INFO
                    )
                    if (plan.discountSavedInr > 0L) {
                        StatusPill(
                            text = "SAVE ${AccountingEngine.formatInr(plan.discountSavedInr)}",
                            tone = StatusTone.WARNING
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = IndigoPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${plan.planName} • ${plan.durationDays} Days",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AccountingEngine.formatInr(plan.finalPriceInr),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = IndigoPrimary
                )
                if (plan.discountSavedInr > 0L) {
                    Text(
                        text = AccountingEngine.formatInr(plan.basePriceInr),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough
                    )
                }
                Text(
                    text = "(~₹${plan.monthlyEquivalentInr}/mo)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = plan.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

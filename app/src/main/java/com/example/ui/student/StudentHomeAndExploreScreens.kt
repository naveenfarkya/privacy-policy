package com.example.ui.student

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.AppNotification
import com.example.data.model.IndiaLocations
import com.example.data.model.Library
import com.example.data.model.StudentStudyGoal
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.LibraryMapsHelper
import com.example.domain.OwnerStudentRosterHelper
import com.example.domain.ReferralWalletHelper
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.NotificationItemCard
import com.example.ui.components.PaymentDueAlertCard
import com.example.ui.components.PaymentDueSeverity
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.SectionHeader
import com.example.ui.components.StateAndDistrictPicker
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.admissionStatusTone
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.components.formatDateShort
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.LibraryFilterState

@Composable
fun StudentHomeTab(
    profile: UserProfile,
    admissions: List<Admission>,
    notifications: List<AppNotification>,
    studyGoal: StudentStudyGoal,
    hasActivePlan: Boolean,
    referredLibrary: Library? = null,
    joinedLibrary: Library? = null,
    referredFriends: List<Admission> = emptyList(),
    openChatsCount: Int = 0,
    unreadChatsCount: Int = 0,
    busy: Boolean = false,
    onOpenLibrary: (Library) -> Unit = {},
    onFindLibraries: () -> Unit,
    onOpenExamPrep: () -> Unit,
    onOpenAiHelper: () -> Unit,
    onOpenChats: () -> Unit = {},
    onRedeemWallet: (Library) -> Unit = {},
    onViewAdmissions: () -> Unit,
    onMarkNotificationRead: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lang = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val activeAdmission = admissions
        .filter { it.parsedStatus == AdmissionStatus.ACTIVE }
        .maxByOrNull { it.expiryDate?.seconds ?: 0L }
    val evaluatedAdmissions = remember(admissions) {
        admissions.map { it to evaluateAdmissionPaymentDue(it) }
    }
    val dueErrorItems = evaluatedAdmissions.filter { it.second.isDue }
    val isStudentBirthday = remember(profile.dateOfBirth) {
        com.example.domain.BirthdayHelper.isBirthdayToday(profile.dateOfBirth)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isStudentBirthday) {
            item(key = "student_birthday_banner") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PurpleAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, PurpleAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_birthday_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cake,
                            contentDescription = "Happy Birthday",
                            tint = PurpleAccent,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Happy Birthday, ${profile.fullName.substringBefore(" ").ifBlank { "Student" }}!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = IndigoPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Team StudySpace & your library wish you a joyful birthday and top rank success in your exams!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (dueErrorItems.isNotEmpty()) {
            items(dueErrorItems, key = { "due_${it.first.id}" }) { (admission, dueInfo) ->
                PaymentDueAlertCard(
                    title = dueInfo.alertTitle,
                    message = dueInfo.alertMessage,
                    isError = true,
                    actionLabel = "View Cash Fee Due",
                    onActionClick = onViewAdmissions,
                    modifier = Modifier.testTag("student_payment_due_alert_${admission.id}")
                )
            }
        }

        item {
            GradientBannerCard {
                Text(
                    text = "Welcome, ${profile.fullName.substringBefore(" ").ifBlank { "Student" }}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (hasActivePlan) {
                        "Practice ${studyGoal.targetExam} daily quizzes and track your library study streak."
                    } else if (profile.city.isNotBlank()) {
                        "Find quiet libraries near ${profile.city} and activate a library seat to unlock Exam Prep."
                    } else {
                        "Discover nearby study libraries and activate a seat to unlock daily competitive exam quizzes."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onFindLibraries,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_home_find_libraries_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = IndigoPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Find libraries",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.findLibrary, fontWeight = FontWeight.SemiBold)
                    }
                    if (hasActivePlan) {
                        Button(
                            onClick = onOpenExamPrep,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_home_exam_prep_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.22f),
                                contentColor = Color.White
                            )
                        ) {
                            Text(strings.examQuiz, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (referredLibrary != null) {
            item(key = "mapped_referred_library") {
                val isFull = referredLibrary.totalSeats > 0 && referredLibrary.availableSeats <= 0L
                val isLow = OwnerStudentRosterHelper.isLowSeatUrgency(
                    referredLibrary.totalSeats,
                    referredLibrary.availableSeats
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = IndigoPrimary.copy(alpha = 0.08f),
                    border = BorderStroke(1.5.dp, IndigoPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_mapped_library_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalLibrary,
                                    contentDescription = "Your Mapped Library",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = strings.yourInvitedLibrary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IndigoPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = referredLibrary.libraryName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Button(
                                onClick = { onOpenLibrary(referredLibrary) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(strings.openLibrary)
                            }
                        }
                        if (referredLibrary.totalSeats > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when {
                                    isFull -> strings.seatsFull
                                    isLow -> "${strings.hurryUpSeatPrefix} ${referredLibrary.availableSeats}/${referredLibrary.totalSeats} seats left!"
                                    else -> "${referredLibrary.availableSeats} of ${referredLibrary.totalSeats} seats available • ${referredLibrary.city}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isLow || isFull) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isFull -> StatusError
                                    isLow -> StatusWarning
                                    else -> StatusSuccess
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasActivePlan) {
                    KpiMetricCard(
                        title = strings.studiedToday,
                        value = formatMinutesLabel(studyGoal.todayStudiedMinutes),
                        icon = Icons.Rounded.AccessTime,
                        accentColor = IndigoPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                KpiMetricCard(
                    title = strings.activeSeat,
                    value = if (hasActivePlan) "Active" else "None",
                    icon = Icons.Rounded.EventAvailable,
                    accentColor = if (hasActivePlan) StatusSuccess else StatusWarning,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = strings.cashDue,
                    value = dueErrorItems.size.toString(),
                    icon = Icons.Rounded.PendingActions,
                    accentColor = if (dueErrorItems.isNotEmpty()) StatusError else StatusWarning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (hasActivePlan) {
            item {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exam Prep: ${studyGoal.targetExam}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Goal: ${formatMinutesLabel(studyGoal.todayStudiedMinutes)} / ${formatMinutesLabel(studyGoal.dailyGoalMinutes)} • ${studyGoal.todayQuizzesCompleted}/${studyGoal.dailyQuizTarget} Quiz Qs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenExamPrep,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Practice")
                        }
                    }
                }
            }
        }

        if (!hasActivePlan) {
            item(key = "student_locked_services_notice") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_locked_services_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked until admission",
                            tint = StatusWarning,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lang.pick(
                                    "Activate Admission to Unlock Services",
                                    "सेवाएं अनलॉक करने के लिए एडमिशन एक्टिवेट कराएं",
                                    "Admission Activate Karake Services Unlock Karein"
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lang.pick(
                                    "Exam Prep, Competitive Quizzes, StudySpace AI, and Library Chat unlock as soon as your Library Owner collects cash and activates your seat.",
                                    "Exam Prep, क्विज़, StudySpace AI और लाइब्रेरी चैट तभी अनलॉक होंगे जब लाइब्रेरी ओनर कैश लेकर आपकी सीट एक्टिवेट कर दें।",
                                    "Jab tak Library Owner cash lekar seat activate nahi karte, Exam Prep, Quiz, AI aur Chat locked rahenge."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Highlighted 2-Column Quick Services Grid (AI Helper + Library Chat) — clean & uncluttered
        item(key = "student_home_quick_services_grid") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onOpenAiHelper,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_home_ask_ai_button")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = (if (hasActivePlan) IndigoPrimary else StatusWarning).copy(alpha = 0.12f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (hasActivePlan) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                                        contentDescription = "StudySpace AI",
                                        tint = if (hasActivePlan) IndigoPrimary else StatusWarning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            StatusPill(
                                text = if (hasActivePlan) "Free" else "Locked",
                                tone = if (hasActivePlan) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                        }
                        Text(
                            text = "StudySpace AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = if (hasActivePlan) "Instant exam doubts & notes" else "Activate seat to unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = onOpenChats,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_home_open_chats_button")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = (if (hasActivePlan) PurpleAccent else StatusWarning).copy(alpha = 0.12f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (hasActivePlan) Icons.Rounded.Forum else Icons.Rounded.Lock,
                                        contentDescription = "Library Chat",
                                        tint = if (hasActivePlan) PurpleAccent else StatusWarning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            StatusPill(
                                text = when {
                                    !hasActivePlan -> "Locked"
                                    unreadChatsCount > 0 -> "$unreadChatsCount New"
                                    openChatsCount > 0 -> "$openChatsCount Open"
                                    else -> "Chat"
                                },
                                tone = when {
                                    !hasActivePlan -> StatusTone.WARNING
                                    unreadChatsCount > 0 -> StatusTone.INFO
                                    else -> StatusTone.PURPLE
                                }
                            )
                        }
                        Text(
                            text = "Library Chat",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = if (hasActivePlan) "Queries & seat complaints" else "Activate seat to unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // MODERN FINTECH STUDENT WALLET (Always visible to EVERY student)
        // Refer Code & Share appear ONLY when the student's Library Owner has Refer Offer LIVE!
        item(key = "student_home_referral_card") {
            val targetLib = joinedLibrary ?: referredLibrary
            val isOwnerReferralLive = targetLib?.referralProgramEnabled == true
            val activeOfferText = if (isOwnerReferralLive) targetLib?.activeReferralOfferSummary().orEmpty() else ""
            val walletStatus = remember(profile.walletPoints, targetLib?.id, targetLib?.monthlyFee, admissions) {
                ReferralWalletHelper.evaluateWalletStatus(
                    profile = profile,
                    library = targetLib,
                    admissions = admissions
                )
            }
            var showWalletDetails by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_home_referral_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sleek Modern Gradient Wallet Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF170E36),
                                    Color(0xFF2F1E62),
                                    Color(0xFF533AA2)
                                )
                            )
                        )
                        .testTag("student_wallet_balance_box")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Wallet Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = "StudySpace Wallet",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = lang.pick("StudySpace Wallet", "स्टडीस्पेस वॉलेट", "StudySpace Wallet"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    if (!targetLib?.libraryName.isNullOrBlank()) {
                                        Text(
                                            text = targetLib!!.libraryName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = "1 Pt = ₹1",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6EE7B7),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Hero Balance & 1-Month Target
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = lang.pick("AVAILABLE BALANCE", "उपलब्ध बैलेंस", "AVAILABLE BALANCE"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "₹${walletStatus.balancePoints}",
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${walletStatus.balancePoints} Points",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFC4B5FD),
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                            }
                            if (walletStatus.requiredPoints > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = lang.pick("1-Month Goal", "1-माह लक्ष्य", "1-Month Goal"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.7f)
                                        )
                                        Text(
                                            text = "${walletStatus.requiredPoints} Pts",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Glowing Progress Meter
                        if (walletStatus.requiredPoints > 0L) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { walletStatus.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (walletStatus.canRedeem) Color(0xFF34D399) else Color(0xFFA78BFA),
                                    trackColor = Color.White.copy(alpha = 0.18f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (walletStatus.canRedeem) {
                                            lang.pick("Ready for 1 FREE Month!", "1 महीना फ्री के लिए तैयार!", "Ready for 1 FREE Month!")
                                        } else {
                                            lang.pick(
                                                "${walletStatus.pointsRemaining} more pts to unlock 1 Free Month",
                                                "1 महीना फ्री के लिए ${walletStatus.pointsRemaining} और पॉइंट",
                                                "${walletStatus.pointsRemaining} more pts for 1 Free Month"
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (walletStatus.canRedeem) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.8f),
                                        fontWeight = if (walletStatus.canRedeem) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "${(walletStatus.progressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Prominent Redeem Action Button (Visible to ALL students)
                        Button(
                            onClick = {
                                if (targetLib != null && walletStatus.canRedeem) {
                                    pendingConfirm = PendingConfirmation(
                                        title = "Redeem 1 Free Month?",
                                        message = "Use ${walletStatus.requiredPoints} Points (₹${walletStatus.requiredPoints}) from your Wallet to automatically extend your ${targetLib.libraryName} plan by 30 days?",
                                        onConfirm = { onRedeemWallet(targetLib) }
                                    )
                                }
                            },
                            enabled = targetLib != null && walletStatus.canRedeem && !busy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color.White,
                                disabledContainerColor = Color.White.copy(alpha = 0.16f),
                                disabledContentColor = Color.White.copy(alpha = 0.78f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("student_redeem_wallet_month_button")
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    targetLib == null || walletStatus.requiredPoints <= 0L ->
                                        "Join Library to Redeem 1 Free Month"
                                    walletStatus.canRedeem ->
                                        "Redeem ${walletStatus.requiredPoints} Pts • +1 Month FREE"
                                    else ->
                                        "Redeem Unlocks at ${walletStatus.requiredPoints} Pts"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Subtle expandable details footer (keeps wallet ultra-clean!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showWalletDetails = !showWalletDetails },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (referredFriends.isNotEmpty()) {
                                    "Wallet Rules & Referred Friends (${referredFriends.size})"
                                } else {
                                    "Wallet Details"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = if (showWalletDetails) "Hide ▲" else "View ▼",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                // Expandable Wallet Rules & Referred Friends List
                if (showWalletDetails) {
                    StudySpaceCard {
                        Text(
                            text = lang.pick(
                                "1 Wallet Point = ₹1. Points belong to your current library and automatically extend your plan by 30 days on redemption. Switching to another library resets wallet points to 0.",
                                "1 वॉलेट पॉइंट = ₹1। पॉइंट आपकी वर्तमान लाइब्रेरी से जुड़े होते हैं और रिडीम करने पर 30 दिन प्लान बढ़ता है। लाइब्रेरी बदलने पर वॉलेट 0 हो जाता है।",
                                "1 Wallet Point = ₹1. Points current library se jude hote hain aur redeem par 30 days plan auto badhta hai. Library switch karne par wallet 0 ho jata hai."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (referredFriends.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Friends Joined (${referredFriends.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                referredFriends.take(5).forEach { friendAdm ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = friendAdm.studentName.ifBlank { "Student" },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = friendAdm.planName.ifBlank { friendAdm.libraryName },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = when {
                                                    friendAdm.referralPointsCredited && friendAdm.referralPointsAwarded > 0L ->
                                                        "+${friendAdm.referralPointsAwarded} Pts"
                                                    friendAdm.isOwnerReferralRewarded -> "Rewarded"
                                                    else -> "Pending"
                                                },
                                                tone = if (friendAdm.referralPointsCredited || friendAdm.isOwnerReferralRewarded) {
                                                    StatusTone.SUCCESS
                                                } else StatusTone.WARNING
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // REFER CODE & SHARE STRIP — SHOWN ONLY WHEN LIBRARY OWNER HAS REFER OFFER LIVE!
                if (isOwnerReferralLive && profile.referralCode.isNotBlank()) {
                    StudySpaceCard(modifier = Modifier.testTag("student_live_referral_share_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = lang.pick("Refer & Earn Live", "रेफर और कमाएं लाइव", "Refer & Earn Live"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusSuccess
                                    )
                                    if (activeOfferText.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        StatusPill(text = activeOfferText, tone = StatusTone.PURPLE)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = profile.referralCode,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IndigoPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(profile.referralCode))
                                        Toast.makeText(context, "Referral code ${profile.referralCode} copied!", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("student_copy_referral_code_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code", modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = {
                                        val libLabel = targetLib?.libraryName?.ifBlank { "StudySpace" } ?: "StudySpace"
                                        val playLink = com.example.domain.LibraryReferralManager.buildPlayStoreReferralUrl(targetLib?.id.orEmpty())
                                        val offerLine = if (activeOfferText.isNotBlank()) "\nLibrary Referral Offer: $activeOfferText" else ""
                                        val shareBody = "Join $libLabel on StudySpace! Use my Referral Code: ${profile.referralCode} while applying for your study seat.$offerLine\n\nDownload StudySpace:\n$playLink"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareBody)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Referral Code"))
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("student_share_referral_code_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share code", modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            var expandAdmissionDetails by remember { mutableStateOf(false) }
            SectionHeader(title = strings.activeAdmissionTitle)
            Spacer(modifier = Modifier.height(8.dp))
            if (activeAdmission != null) {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeAdmission.libraryName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${activeAdmission.planName} • Due ${formatDateShort(activeAdmission.nextFeeDueDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = IndigoPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        StatusPill(
                            text = activeAdmission.parsedStatus.label,
                            tone = admissionStatusTone(activeAdmission.parsedStatus)
                        )
                    }
                    if (expandAdmissionDetails) {
                        Spacer(modifier = Modifier.height(10.dp))
                        KeyValueRow("Seat", if (activeAdmission.seatNumber > 0L) "Seat #${activeAdmission.seatNumber}" else "Assigned")
                        KeyValueRow("Start Date", formatDateShort(activeAdmission.startDate))
                        KeyValueRow("Expiry Date", formatDateShort(activeAdmission.expiryDate))
                        KeyValueRow(
                            label = "Next Fee Due Date",
                            value = formatDateShort(activeAdmission.nextFeeDueDate),
                            valueColor = IndigoPrimary,
                            boldValue = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { expandAdmissionDetails = !expandAdmissionDetails },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (expandAdmissionDetails) "Hide Details" else "View Details")
                        }
                        OutlinedButton(
                            onClick = onViewAdmissions,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_view_all_admissions_button")
                        ) {
                            Text("All Admissions")
                        }
                    }
                }
            } else {
                EmptyStateCard(
                    icon = Icons.Rounded.MenuBook,
                    title = "No Active Admission Yet",
                    message = "Search libraries by your state, district, city, or pincode and apply for a study plan.",
                    action = {
                        Button(
                            onClick = onFindLibraries,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Explore Libraries")
                        }
                    }
                )
            }
        }

        item {
            SectionHeader(
                title = "Notifications & Fee Reminders",
                subtitle = "Phone alerts auto-delete after 15 days • Tap to mark read"
            )
        }

        if (notifications.isEmpty()) {
            item {
                StudySpaceCard {
                    Text(
                        text = "You're all caught up. Admission approvals, reminders, and cashback updates will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(notifications.take(10), key = { it.id }) { notification ->
                NotificationItemCard(
                    title = notification.title,
                    message = notification.message,
                    timestamp = notification.createdAt,
                    read = notification.read,
                    onClick = {
                        if (!notification.read) onMarkNotificationRead(notification.id)
                    }
                )
            }
        }
    }
}

@Composable
fun StudentExploreTab(
    filter: LibraryFilterState,
    libraries: List<Library>,
    onUpdateFilter: ((LibraryFilterState) -> LibraryFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onOpenLibrary: (Library) -> Unit
) {
    val strings = LocalAppStrings.current
    var showLocationFilters by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudySpaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.findNearbyLibraries,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { showLocationFilters = !showLocationFilters },
                        modifier = Modifier.testTag("student_toggle_filters_button")
                    ) {
                        Text(if (showLocationFilters) strings.hideFilters else strings.showFilters)
                    }
                }

                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    label = { Text("Search library name or area") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_search_query_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                if (showLocationFilters) {
                    Spacer(modifier = Modifier.height(10.dp))
                    StateAndDistrictPicker(
                        state = filter.state,
                        district = filter.district,
                        onStateChanged = { selected ->
                            onUpdateFilter { it.copy(state = selected, district = "") }
                        },
                        onDistrictChanged = { selected ->
                            onUpdateFilter { it.copy(district = selected) }
                        },
                        onLocationAutoFilled = { detected ->
                            onUpdateFilter { current ->
                                current.copy(
                                    state = detected.state.ifBlank { current.state },
                                    district = detected.district.ifBlank { current.district },
                                    city = detected.city.ifBlank { current.city },
                                    pincode = detected.pincode.ifBlank { current.pincode }
                                )
                            }
                        },
                        stateLabel = "State",
                        districtLabel = "District (Select or Type)"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.city,
                            onValueChange = { c -> onUpdateFilter { it.copy(city = c) } },
                            label = { Text("City") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_filter_city_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = filter.pincode,
                            onValueChange = { p ->
                                val digits = p.filter { it.isDigit() }.take(6)
                                onUpdateFilter { it.copy(pincode = digits) }
                            },
                            label = { Text("Pincode") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("student_filter_pincode_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${libraries.size} libraries available",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = onResetFilters,
                            modifier = Modifier.testTag("student_reset_filters_button")
                        ) {
                            Text(strings.clearFilters)
                        }
                    }
                }
            }
        }

        if (libraries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.LocationOn,
                    title = "No Libraries Found",
                    message = "Try clearing your filters or searching a nearby district or city.",
                    action = {
                        OutlinedButton(onClick = onResetFilters) {
                            Text("Show All Approved Libraries")
                        }
                    }
                )
            }
        } else {
            items(libraries, key = { it.id }) { library ->
                StudentLibraryCard(
                    library = library,
                    onClick = { onOpenLibrary(library) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentLibraryCard(
    library: Library,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val isSeatsFull = library.totalSeats > 0 && library.availableSeats <= 0L
    val isLowSeats = OwnerStudentRosterHelper.isLowSeatUrgency(library.totalSeats, library.availableSeats)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_card_${library.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = if (isLowSeats) 1.5.dp else 1.dp,
            color = if (isLowSeats) StatusWarning else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                Base64OrDefaultImage(
                    base64 = library.coverPhotoBase64,
                    defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                    contentDescription = "${library.libraryName} cover photo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                if (isLowSeats || isSeatsFull) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(50),
                        color = if (isSeatsFull) StatusError else Color(0xFFEA580C)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Seat Alert",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSeatsFull) {
                                    strings.seatsFull
                                } else {
                                    "${strings.hurryUpSeatPrefix} ${library.availableSeats} left"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.94f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Rating",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (library.reviewCount > 0) {
                                "${"%.1f".format(library.averageRating)} (${library.reviewCount})"
                            } else {
                                "New"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF111827)
                        )
                    }
                }
                if (library.hasExactGpsLocation()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(50),
                        color = StatusSuccess.copy(alpha = 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = "Exact GPS Verified",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Exact GPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = library.libraryName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = "Address",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${library.completeAddress}, ${library.city}, ${library.district} - ${library.pincode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = "Timings",
                            tint = PurpleAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${library.openingTime} – ${library.closingTime}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (library.totalSeats > 0) {
                        val seatTint = when {
                            isSeatsFull -> StatusError
                            isLowSeats -> Color(0xFFEA580C)
                            else -> StatusSuccess
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Chair,
                                contentDescription = "Seats",
                                tint = seatTint,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isSeatsFull -> "0/${library.totalSeats} seats (Full)"
                                    isLowSeats -> "Hurry! ${library.availableSeats}/${library.totalSeats} left"
                                    else -> "${library.availableSeats}/${library.totalSeats} seats left"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = seatTint,
                                fontWeight = if (isLowSeats || isSeatsFull) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (library.facilities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        library.facilities.take(5).forEach { facility ->
                            StatusPill(text = facility, tone = StatusTone.PURPLE)
                        }
                        if (library.facilities.size > 5) {
                            StatusPill(text = "+${library.facilities.size - 5} more", tone = StatusTone.INFO)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (library.monthlyFee > 0) {
                                "${AccountingEngine.formatInr(library.monthlyFee)}/month"
                            } else {
                                "View Plans"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        if (library.hourlyFee > 0) {
                            Text(
                                text = "Per hour: ${AccountingEngine.formatInr(library.hourlyFee)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { LibraryMapsHelper.openLibraryDirections(context, library) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("library_card_directions_${library.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Directions,
                                contentDescription = "Directions",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Directions", maxLines = 1)
                        }
                        Button(
                            onClick = onClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(strings.viewDetails, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

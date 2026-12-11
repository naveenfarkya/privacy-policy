package com.example.ui.owner

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.OwnerSubscription
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.domain.AccountingEngine
import com.example.domain.ResolvedOwnerPlan
import com.example.domain.SoftwarePlanPricingEngine
import com.example.domain.UpiResponseParser
import com.example.ui.components.FirstTimeGuidePreferences
import com.example.ui.components.FirstTimeUserGuideDialog
import com.example.ui.components.LibraryChatConversationScreen
import com.example.ui.components.LibraryChatInboxScreen
import com.example.ui.components.NotificationTrayDialog
import com.example.ui.components.OwnerCustomUpdateDialog
import com.example.ui.components.StudySpaceBrandBadge
import com.example.ui.components.StudySpaceNotificationHelper
import com.example.ui.components.TopNotificationBellButton
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LanguageSwitcherDialog
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.TopLanguageButton
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.StatusSuccess
import com.example.ui.viewmodel.OwnerViewModel

private enum class OwnerTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Rounded.Dashboard),
    ADMISSIONS("Students", Icons.Rounded.School),
    LIBRARY("Library", Icons.Rounded.LocalLibrary),
    PLAN("Plan", Icons.Rounded.WorkspacePremium),
    PROFILE("Profile", Icons.Rounded.Person);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.navOwnerHome
        ADMISSIONS -> strings.navOwnerStudents
        LIBRARY -> strings.navOwnerLibrary
        PLAN -> strings.navOwnerPlan
        PROFILE -> strings.navOwnerProfile
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerPanelScreen(
    profile: UserProfile,
    viewModel: OwnerViewModel,
    profileSaving: Boolean,
    sessionMessage: String?,
    sessionError: String?,
    onClearSessionFeedback: () -> Unit,
    onUpdateProfile: (String, String, String, String, String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var activeTab by rememberSaveable { mutableStateOf(OwnerTab.DASHBOARD) }
    var showNotificationsTray by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showCustomUpdateDialog by remember { mutableStateOf(false) }
    var showChatInbox by rememberSaveable { mutableStateOf(false) }
    var activeChatThreadId by rememberSaveable { mutableStateOf<String?>(null) }
    var profitGrowthInitialTab by rememberSaveable { mutableStateOf<Int?>(null) }
    var showGuideDialog by remember(profile.uid) {
        mutableStateOf(FirstTimeGuidePreferences.shouldShowGuide(context, UserRole.OWNER, profile.uid))
    }
    var expiryPopupDismissed by rememberSaveable { mutableStateOf(false) }
    var popupAutoFilledUtr by remember { mutableStateOf("") }
    var popupSelectedPlanId by remember { mutableStateOf<String?>(null) }
    var lastPopupTxnRef by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }

    val primaryLibrary by viewModel.primaryLibrary.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val admissions by viewModel.admissions.collectAsStateWithLifecycle()
    val seatSlots by viewModel.seatSlots.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val growthAiMessages by viewModel.growthAiMessages.collectAsStateWithLifecycle()
    val growthAiStreaming by viewModel.growthAiStreaming.collectAsStateWithLifecycle()
    val growthAiLoading by viewModel.growthAiLoading.collectAsStateWithLifecycle()
    val growthAiError by viewModel.growthAiError.collectAsStateWithLifecycle()
    val subscription by viewModel.subscription.collectAsStateWithLifecycle()
    val subscriptionLoaded by viewModel.subscriptionLoaded.collectAsStateWithLifecycle()
    val subscriptionPayments by viewModel.subscriptionPayments.collectAsStateWithLifecycle()
    val softwarePlans by viewModel.softwarePlans.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val chatThreads by viewModel.chatThreads.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val openQueriesCount = remember(chatThreads) { chatThreads.count { !it.isResolved } }
    val unreadChatsCount = remember(chatThreads) { chatThreads.count { it.unreadByOwner } }

    val resolvedOwnerPlans = remember(softwarePlans, subscription, platformConfig) {
        SoftwarePlanPricingEngine.resolvePlansForOwner(
            remoteCatalog = softwarePlans,
            subscription = subscription,
            config = platformConfig
        )
    }

    // Direct UPI launcher used by the 1-tap Plan Expiry Popup
    val popupUpiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parsed = UpiResponseParser.parseUpiIntentResult(result.data, lastPopupTxnRef)
        if (parsed.utr.isNotBlank()) {
            popupAutoFilledUtr = parsed.utr
        }
        activeTab = OwnerTab.PLAN
    }

    // Auto-start 1st Month Free Trial (30 days) if an approved owner doesn't have a subscription record yet
    LaunchedEffect(subscriptionLoaded, subscription, primaryLibrary) {
        if (subscriptionLoaded && subscription == null) {
            viewModel.ensureFreeTrial(profile.fullName, primaryLibrary)
        }
    }

    // Post native phone status-bar notifications (with smooth tone) + live in-app banner for new student plan purchases & reminders
    LaunchedEffect(notifications) {
        val newlyArrived = StudySpaceNotificationHelper.postUnreadUserNotifications(context, profile.uid, notifications)
        val latest = newlyArrived.firstOrNull()
        if (latest != null) {
            snackbarHostState.showSnackbar("${latest.title}: ${latest.message}")
        }
    }

    LaunchedEffect(feedback, error) {
        val msg = feedback ?: error
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(sessionMessage, sessionError) {
        val msg = sessionMessage ?: sessionError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearSessionFeedback()
        }
    }

    // Loading subscription check
    if (!subscriptionLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentSub = subscription
    val hasPendingSubPayment = subscriptionPayments.any {
        it.parsedStatus == SubscriptionPaymentStatus.PENDING_VERIFICATION
    }
    val shouldShowExpiryPopup = currentSub != null &&
        !expiryPopupDismissed &&
        !hasPendingSubPayment &&
        currentSub.parsedStatus != SubscriptionStatus.PENDING_APPROVAL &&
        (!currentSub.isPanelUnlocked() || (currentSub.autoRenewReminderEnabled && currentSub.daysRemaining() <= 7L))

    if (shouldShowExpiryPopup && currentSub != null && resolvedOwnerPlans.isNotEmpty()) {
        OwnerPlanExpiryPopupDialog(
            subscription = currentSub,
            availablePlans = resolvedOwnerPlans,
            adminUpiId = platformConfig.upiId.trim(),
            payeeName = platformConfig.payeeName.ifBlank { "StudySpace" },
            onPayNowViaUpi = { chosenPlan ->
                expiryPopupDismissed = true
                popupSelectedPlanId = chosenPlan.id
                activeTab = OwnerTab.PLAN
            },
            onOpenPlanScreen = { chosenPlan ->
                expiryPopupDismissed = true
                popupSelectedPlanId = chosenPlan.id
                activeTab = OwnerTab.PLAN
            },
            onDismiss = { expiryPopupDismissed = true }
        )
    }

    // STRICT LOCK GATE: If 1st-Month Free Trial or paid plan has expired, block the Owner Panel
    // until Owner selects a plan, pays via Direct UPI App, and Admin approves!
    if (currentSub != null && !currentSub.isPanelUnlocked()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { StudySpaceBrandBadge(subtitle = "Subscription Required") },
                    actions = {
                        TopLanguageButton(
                            currentLanguage = currentLanguage,
                            onClick = { showLanguageDialog = true }
                        )
                        TopNotificationBellButton(
                            unreadCount = notifications.count { !it.read },
                            onClick = { showNotificationsTray = true }
                        )
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OwnerSubscriptionScreen(
                    profile = profile,
                    library = primaryLibrary,
                    subscription = currentSub,
                    payments = subscriptionPayments,
                    softwarePlans = softwarePlans,
                    platformConfig = platformConfig,
                    isLockedMode = true,
                    busy = busy,
                    initialSelectedPlanId = popupSelectedPlanId,
                    initialAutoFilledUtr = popupAutoFilledUtr,
                    onConsumeInitialAutoUtr = { popupAutoFilledUtr = "" },
                    onUpdateAutoRenewPrefs = viewModel::updateAutoRenewPreferences,
                    onSubmitPayment = { resolvedPlan, utr, onDone ->
                        viewModel.submitSubscriptionPayment(
                            ownerName = profile.fullName,
                            library = primaryLibrary,
                            resolvedPlan = resolvedPlan,
                            utrNumber = utr,
                            onDone = onDone
                        )
                    },
                    onSignOut = onSignOut
                )
            }
        }
        if (showNotificationsTray) {
            NotificationTrayDialog(
                notifications = notifications,
                onMarkRead = viewModel::markNotificationRead,
                onDismiss = { showNotificationsTray = false }
            )
        }
        if (showLanguageDialog) {
            LanguageSwitcherDialog(
                currentLanguage = currentLanguage,
                onSelectLanguage = { chosen ->
                    AppLanguageManager.selectLanguage(context, chosen, markInitialSelected = true)
                },
                onDismiss = { showLanguageDialog = false }
            )
        }
        return
    }

    val activeChatThread = remember(chatThreads, activeChatThreadId) {
        activeChatThreadId?.let { id -> chatThreads.firstOrNull { it.id == id } }
    }
    LaunchedEffect(activeChatThreadId) {
        val id = activeChatThreadId
        if (!id.isNullOrBlank()) {
            viewModel.observeChatMessages(id)
        }
    }
    LaunchedEffect(activeChatThread?.id, activeChatThread?.unreadByOwner) {
        if (activeChatThread != null && activeChatThread.unreadByOwner) {
            viewModel.markChatThreadRead(activeChatThread)
        }
    }

    if (activeChatThread != null) {
        LibraryChatConversationScreen(
            thread = activeChatThread,
            messages = activeChatMessages,
            isOwnerView = true,
            busy = busy,
            onSendMessage = { text, clearDraft ->
                viewModel.sendOwnerChatReply(
                    thread = activeChatThread,
                    ownerName = primaryLibrary?.libraryName?.ifBlank { profile.fullName } ?: profile.fullName,
                    text = text,
                    onSent = clearDraft
                )
            },
            onToggleResolved = { newStatus ->
                viewModel.updateChatThreadStatus(activeChatThread, newStatus)
            },
            onBack = { activeChatThreadId = null }
        )
        return
    }

    if (showChatInbox) {
        LibraryChatInboxScreen(
            isOwnerView = true,
            threads = chatThreads,
            onOpenThread = { thread -> activeChatThreadId = thread.id },
            onBack = { showChatInbox = false }
        )
        return
    }

    val openProfitGrowthTab = profitGrowthInitialTab
    if (openProfitGrowthTab != null) {
        OwnerProfitAndGrowthScreen(
            initialTab = openProfitGrowthTab,
            library = primaryLibrary,
            admissions = admissions,
            expenses = expenses,
            busy = busy,
            growthAiMessages = growthAiMessages,
            growthAiStreaming = growthAiStreaming,
            growthAiLoading = growthAiLoading,
            growthAiError = growthAiError,
            onSaveExpense = { existingId, monthKey, category, title, amount, note, recurring, onDone ->
                viewModel.saveExpense(
                    libraryId = primaryLibrary?.id ?: "",
                    existingExpenseId = existingId,
                    expenseMonth = monthKey,
                    category = category,
                    title = title,
                    amount = amount,
                    note = note,
                    recurring = recurring,
                    onDone = onDone
                )
            },
            onDeleteExpense = viewModel::deleteExpense,
            onCopyRecurringExpenses = { sourceMonth, targetMonth ->
                viewModel.copyRecurringExpensesFromMonth(
                    libraryId = primaryLibrary?.id ?: "",
                    sourceMonth = sourceMonth,
                    targetMonth = targetMonth
                )
            },
            onAskGrowthAi = { question, activeStudents, summary ->
                viewModel.askGrowthAdvisor(
                    question = question,
                    library = primaryLibrary,
                    activeStudents = activeStudents,
                    monthlySummary = summary
                )
            },
            onClearGrowthAi = viewModel::clearGrowthAiChat,
            onDismissGrowthAiError = viewModel::dismissGrowthAiError,
            onBack = { profitGrowthInitialTab = null }
        )
        return
    }

    if (activeTab != OwnerTab.DASHBOARD) {
        BackHandler { activeTab = OwnerTab.DASHBOARD }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Box(modifier = contentMod.fillMaxSize()) {
                when (activeTab) {
                    OwnerTab.DASHBOARD -> OwnerDashboardTab(
                        profile = profile,
                        library = primaryLibrary,
                        admissions = admissions,
                        expenses = expenses,
                        subscription = currentSub,
                        notifications = notifications,
                        openQueriesCount = openQueriesCount,
                        unreadChatsCount = unreadChatsCount,
                        onGoToLibrary = { activeTab = OwnerTab.LIBRARY },
                        onGoToPlan = { activeTab = OwnerTab.PLAN },
                        onGoToStudents = { activeTab = OwnerTab.ADMISSIONS },
                        onOpenProfitAndGrowth = { tabIndex -> profitGrowthInitialTab = tabIndex },
                        onOpenSendCustomUpdate = { showCustomUpdateDialog = true },
                        onOpenStudentChats = { showChatInbox = true },
                        onQuickRenewStudent = viewModel::collectCashAndActivateStudent,
                        onSendFeeReminder = viewModel::sendFeeReminderToStudent,
                        onWishStudentBirthday = viewModel::sendBirthdayWishToStudent,
                        onMarkNotificationRead = viewModel::markNotificationRead
                    )
                    OwnerTab.ADMISSIONS -> OwnerAdmissionsTab(
                        library = primaryLibrary,
                        plans = plans,
                        admissions = admissions,
                        seatSlots = seatSlots,
                        busy = busy,
                        onAddWalkInStudent = { name, mobile, email, gender, dob, seatNumber, planName, planId, durType, durDays, fee, paidNow, note, onDone ->
                            primaryLibrary?.let { lib ->
                                viewModel.addWalkInStudent(
                                    library = lib,
                                    studentName = name,
                                    studentMobile = mobile,
                                    studentEmail = email,
                                    studentGender = gender,
                                    studentDob = dob,
                                    seatNumber = seatNumber,
                                    planName = planName,
                                    planId = planId,
                                    durationType = durType,
                                    durationDays = durDays,
                                    feeAmount = fee,
                                    cashPaidNow = paidNow,
                                    note = note,
                                    onDone = onDone
                                )
                            }
                        },
                        onCollectCashAndActivate = viewModel::collectCashAndActivateStudent,
                        onRejectRequest = viewModel::rejectStudentAdmission,
                        onDeleteRecord = viewModel::deleteStudentAdmission,
                        onMarkReferralRewardGiven = viewModel::markReferralRewardGiven,
                        onSendFeeReminder = viewModel::sendFeeReminderToStudent,
                        onSendBirthdayWish = viewModel::sendBirthdayWishToStudent
                    )
                    OwnerTab.LIBRARY -> OwnerMyLibraryTab(
                        library = primaryLibrary,
                        plans = plans,
                        busy = busy,
                        onSaveLibrary = viewModel::updateLibrary,
                        onSaveExactGpsLocation = { libId, lat, lng, acc, st, dist, cty, pin ->
                            viewModel.updateLibraryExactGpsLocation(
                                libraryId = libId,
                                latitude = lat,
                                longitude = lng,
                                accuracyMeters = acc,
                                state = st,
                                district = dist,
                                city = cty,
                                pincode = pin
                            )
                        },
                        onSaveLibraryPhotos = viewModel::updateLibraryPhotos,
                        onSavePlan = viewModel::savePlan,
                        onDeletePlan = viewModel::deletePlan,
                        onUpdateReferralProgram = viewModel::updateLibraryReferralProgram
                    )
                    OwnerTab.PLAN -> OwnerSubscriptionScreen(
                        profile = profile,
                        library = primaryLibrary,
                        subscription = currentSub,
                        payments = subscriptionPayments,
                        softwarePlans = softwarePlans,
                        platformConfig = platformConfig,
                        isLockedMode = false,
                        busy = busy,
                        initialSelectedPlanId = popupSelectedPlanId,
                        initialAutoFilledUtr = popupAutoFilledUtr,
                        onConsumeInitialAutoUtr = { popupAutoFilledUtr = "" },
                        onUpdateAutoRenewPrefs = viewModel::updateAutoRenewPreferences,
                        onSubmitPayment = { resolvedPlan, utr, onDone ->
                            viewModel.submitSubscriptionPayment(
                                ownerName = profile.fullName,
                                library = primaryLibrary,
                                resolvedPlan = resolvedPlan,
                                utrNumber = utr,
                                onDone = onDone
                            )
                        },
                        onSignOut = onSignOut
                    )
                    OwnerTab.PROFILE -> OwnerProfileTab(
                        profile = profile,
                        subscription = currentSub,
                        platformConfig = platformConfig,
                        savingProfile = profileSaving,
                        onSaveProfile = onUpdateProfile,
                        onOpenPlan = { activeTab = OwnerTab.PLAN },
                        onOpenGuide = { showGuideDialog = true },
                        onOpenLanguagePicker = { showLanguageDialog = true },
                        onSignOut = onSignOut
                    )
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { StudySpaceBrandBadge(subtitle = "${strings.roleOwner} • ${activeTab.localizedLabel(strings)}") },
                    actions = {
                        TopLanguageButton(
                            currentLanguage = currentLanguage,
                            onClick = { showLanguageDialog = true }
                        )
                        IconButton(
                            onClick = { showChatInbox = true },
                            modifier = Modifier.testTag("owner_top_chat_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadChatsCount > 0) {
                                        Badge { Text(unreadChatsCount.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = "Student Queries & Complaints"
                                )
                            }
                        }
                        TopNotificationBellButton(
                            unreadCount = notifications.count { !it.read },
                            onClick = { showNotificationsTray = true }
                        )
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        OwnerTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.localizedLabel(strings)) },
                                label = { Text(tab.localizedLabel(strings)) },
                                modifier = Modifier.testTag("owner_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail {
                        OwnerTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.localizedLabel(strings)) },
                                label = { Text(tab.localizedLabel(strings)) },
                                modifier = Modifier.testTag("owner_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                    mainContent(Modifier.weight(1f))
                }
            } else {
                mainContent(Modifier.padding(innerPadding))
            }
        }
    }

    if (showNotificationsTray) {
        NotificationTrayDialog(
            notifications = notifications,
            onMarkRead = viewModel::markNotificationRead,
            onDismiss = { showNotificationsTray = false }
        )
    }

    if (showLanguageDialog) {
        LanguageSwitcherDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { chosen ->
                AppLanguageManager.selectLanguage(context, chosen, markInitialSelected = true)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showCustomUpdateDialog && primaryLibrary != null) {
        OwnerCustomUpdateDialog(
            libraryName = primaryLibrary!!.libraryName.ifBlank { "Your Library" },
            admissions = admissions,
            busy = busy,
            onDismiss = { showCustomUpdateDialog = false },
            onSendUpdate = { targetAdmissionId, title, msg ->
                viewModel.sendCustomUpdateToStudents(
                    libraryName = primaryLibrary!!.libraryName.ifBlank { "Your Library" },
                    targetStudentAdmissionId = targetAdmissionId,
                    title = title,
                    message = msg,
                    onDone = { showCustomUpdateDialog = false }
                )
            }
        )
    }

    if (showGuideDialog && !shouldShowExpiryPopup) {
        FirstTimeUserGuideDialog(
            role = UserRole.OWNER,
            onDismissOrSkip = {
                FirstTimeGuidePreferences.markGuideSeen(context, UserRole.OWNER, profile.uid)
                showGuideDialog = false
            }
        )
    }
}

@Composable
private fun OwnerPlanExpiryPopupDialog(
    subscription: OwnerSubscription,
    availablePlans: List<ResolvedOwnerPlan>,
    adminUpiId: String,
    payeeName: String,
    onPayNowViaUpi: (ResolvedOwnerPlan) -> Unit,
    onOpenPlanScreen: (ResolvedOwnerPlan) -> Unit,
    onDismiss: () -> Unit
) {
    val displayedPlans = remember(availablePlans) { availablePlans.take(2) }
    var chosenPlanId by remember(displayedPlans) {
        mutableStateOf(displayedPlans.firstOrNull()?.id ?: "")
    }
    val chosenPlan = displayedPlans.firstOrNull { it.id == chosenPlanId } ?: displayedPlans.first()
    val daysLeft = subscription.daysRemaining()
    val isExpired = !subscription.isPanelUnlocked()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = IndigoPrimary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (isExpired) "Library Plan Expired!" else "Plan Expiring in $daysLeft Day(s)!",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isExpired) {
                        "Your ${subscription.displayPlanName()} has ended. Scan or save the official QR Code to renew and bring your Library Panel live again."
                    } else {
                        "Renew early via QR Code so your student list, cash reminders & birthday alerts stay active without interruption. Remaining days are added automatically!"
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    displayedPlans.forEach { plan ->
                        FilterChip(
                            selected = chosenPlan.id == plan.id,
                            onClick = { chosenPlanId = plan.id },
                            label = {
                                Text(
                                    "${plan.planName} ${AccountingEngine.formatInr(plan.finalPriceInr)}",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = "Payable: ${AccountingEngine.formatInr(chosenPlan.finalPriceInr)} to $payeeName" +
                        (if (adminUpiId.isNotBlank()) " ($adminUpiId)" else ""),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = IndigoPrimary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenPlanScreen(chosenPlan) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                modifier = Modifier.testTag("owner_expiry_popup_pay_now_button")
            ) {
                Text("Pay ${AccountingEngine.formatInr(chosenPlan.finalPriceInr)} via QR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Later") }
        }
    )
}

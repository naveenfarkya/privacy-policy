package com.example.ui.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.Library
import com.example.data.model.LibraryPlan
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import kotlinx.coroutines.launch
import com.example.domain.LibraryReferralManager
import com.example.ui.components.FirstTimeGuidePreferences
import com.example.ui.components.FirstTimeUserGuideDialog
import com.example.ui.components.LibraryChatConversationScreen
import com.example.ui.components.LibraryChatInboxScreen
import com.example.ui.components.NewLibraryQueryDialog
import com.example.ui.components.NotificationTrayDialog
import com.example.ui.components.StudySpaceBrandBadge
import com.example.ui.components.StudySpaceNotificationHelper
import com.example.ui.components.TopNotificationBellButton
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LanguageSwitcherDialog
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.TopLanguageButton
import com.example.ui.theme.IndigoPrimary
import com.example.ui.viewmodel.StudentViewModel

private enum class StudentTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    EXPLORE("Explore", Icons.Rounded.Explore),
    EXAM_PREP("Exam Prep", Icons.Rounded.Quiz),
    ADMISSIONS("Admissions", Icons.Rounded.ReceiptLong),
    PROFILE("Profile", Icons.Rounded.Person);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        HOME -> strings.navHome
        EXPLORE -> strings.navExplore
        EXAM_PREP -> strings.navExamPrep
        ADMISSIONS -> strings.navAdmissions
        PROFILE -> strings.navProfile
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPanelScreen(
    profile: UserProfile,
    viewModel: StudentViewModel,
    profileSaving: Boolean,
    sessionMessage: String?,
    sessionError: String?,
    onClearSessionFeedback: () -> Unit,
    onUpdateProfile: (String, String, String, String, String, String, String, String, String) -> Unit,
    onLinkReferredLibrary: (String) -> Unit = {},
    onSwitchLibrary: (List<Admission>, () -> Unit) -> Unit = { _, _ -> },
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var activeTab by rememberSaveable { mutableStateOf(StudentTab.HOME) }
    var selectedLibrary by remember { mutableStateOf<Library?>(null) }
    var preselectedSeatNumber by remember(selectedLibrary?.id) { mutableStateOf<Int?>(null) }
    var checkoutPlan by remember { mutableStateOf<LibraryPlan?>(null) }
    var showNotificationsTray by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAiAssistant by rememberSaveable { mutableStateOf(false) }
    var showChatInbox by rememberSaveable { mutableStateOf(false) }
    var activeChatThreadId by rememberSaveable { mutableStateOf<String?>(null) }
    var queryDialogLibrary by remember { mutableStateOf<Library?>(null) }
    var showGuideDialog by remember(profile.uid) {
        mutableStateOf(FirstTimeGuidePreferences.shouldShowGuide(context, UserRole.STUDENT, profile.uid))
    }
    var autoOpenedReferredLib by rememberSaveable { mutableStateOf(false) }
    val pendingReferredLibraryId = remember { LibraryReferralManager.getPendingReferredLibraryId(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val allLibraries by viewModel.allApprovedLibraries.collectAsStateWithLifecycle()
    val libraries by viewModel.filteredLibraries.collectAsStateWithLifecycle()
    val plans by viewModel.selectedLibraryPlans.collectAsStateWithLifecycle()
    val reviews by viewModel.selectedLibraryReviews.collectAsStateWithLifecycle()
    val seatSlots by viewModel.selectedLibrarySeatSlots.collectAsStateWithLifecycle()
    val admissions by viewModel.admissions.collectAsStateWithLifecycle()
    val referredFriends by viewModel.referredFriendsAdmissions.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val chatThreads by viewModel.chatThreads.collectAsStateWithLifecycle()
    val activeChatMessages by viewModel.activeChatMessages.collectAsStateWithLifecycle()
    val studyGoal by viewModel.studyGoal.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreamingReply by viewModel.aiStreamingReply.collectAsStateWithLifecycle()
    val aiLoading by viewModel.aiLoading.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val openChatsCount = remember(chatThreads) { chatThreads.count { !it.isResolved } }
    val unreadChatsCount = remember(chatThreads) { chatThreads.count { it.unreadByStudent } }

    val hasActivePlan = remember(admissions) {
        admissions.any { it.parsedStatus == AdmissionStatus.ACTIVE && !evaluateAdmissionPaymentDue(it).isDue }
    }
    val visibleTabs = remember(hasActivePlan) {
        if (hasActivePlan) {
            StudentTab.entries
        } else {
            StudentTab.entries.filter { it != StudentTab.EXAM_PREP }
        }
    }

    val showLockedServicesMessage: () -> Unit = {
        scope.launch {
            snackbarHostState.showSnackbar(
                "Pay cash at your library counter to activate your seat and unlock Exam Prep, Quiz, StudySpace AI & Library Chat."
            )
        }
    }

    LaunchedEffect(hasActivePlan, activeTab) {
        if (!hasActivePlan) {
            if (activeTab == StudentTab.EXAM_PREP) activeTab = StudentTab.HOME
            if (showAiAssistant) showAiAssistant = false
            if (showChatInbox) showChatInbox = false
            if (activeChatThreadId != null) activeChatThreadId = null
        }
    }

    val effectiveReferredLibraryId = profile.referredByLibraryId.ifBlank { pendingReferredLibraryId }
    val referredLibrary = remember(allLibraries, effectiveReferredLibraryId) {
        if (effectiveReferredLibraryId.isBlank()) null
        else allLibraries.firstOrNull { it.id == effectiveReferredLibraryId }
    }
    val joinedLibrary = remember(allLibraries, admissions, referredLibrary) {
        val activeLibId = admissions
            .firstOrNull { it.parsedStatus == AdmissionStatus.ACTIVE }
            ?.libraryId
            ?: admissions.firstOrNull()?.libraryId.orEmpty()
        allLibraries.firstOrNull { it.id == activeLibId } ?: referredLibrary
    }

    LaunchedEffect(pendingReferredLibraryId, profile.referredByLibraryId) {
        if (pendingReferredLibraryId.isNotBlank() && profile.referredByLibraryId.isBlank()) {
            onLinkReferredLibrary(pendingReferredLibraryId)
        }
    }

    LaunchedEffect(referredLibrary, pendingReferredLibraryId, autoOpenedReferredLib) {
        if (!autoOpenedReferredLib && pendingReferredLibraryId.isNotBlank() && referredLibrary != null) {
            autoOpenedReferredLib = true
            selectedLibrary = referredLibrary
            viewModel.observePlansForLibrary(referredLibrary.id)
            LibraryReferralManager.clearPendingReferredLibraryId(context)
        }
    }

    LaunchedEffect(profile.uid, profile.mobileNumber, profile.email, profile.dateOfBirth) {
        viewModel.syncStudentSession(profile)
    }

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

    val activeChatThread = remember(chatThreads, activeChatThreadId) {
        activeChatThreadId?.let { id -> chatThreads.firstOrNull { it.id == id } }
    }
    LaunchedEffect(activeChatThreadId) {
        val id = activeChatThreadId
        if (!id.isNullOrBlank()) {
            viewModel.observeChatMessages(id)
        }
    }
    LaunchedEffect(activeChatThread?.id, activeChatThread?.unreadByStudent) {
        if (activeChatThread != null && activeChatThread.unreadByStudent) {
            viewModel.markChatThreadRead(activeChatThread)
        }
    }

    queryDialogLibrary?.let { targetLib ->
        NewLibraryQueryDialog(
            library = targetLib,
            busy = busy,
            onDismiss = { queryDialogLibrary = null },
            onSubmitQuery = { topicType, subject, firstMessage ->
                viewModel.createLibraryChatThread(
                    student = profile,
                    library = targetLib,
                    topicType = topicType,
                    subject = subject,
                    firstMessage = firstMessage,
                    onCreated = { threadId ->
                        queryDialogLibrary = null
                        activeChatThreadId = threadId
                    }
                )
            }
        )
    }

    if (activeChatThread != null) {
        LibraryChatConversationScreen(
            thread = activeChatThread,
            messages = activeChatMessages,
            isOwnerView = false,
            busy = busy,
            onSendMessage = { text, clearDraft ->
                viewModel.sendStudentChatMessage(
                    thread = activeChatThread,
                    studentName = profile.fullName.ifBlank { "Student" },
                    text = text,
                    onSent = clearDraft
                )
            },
            onToggleResolved = null,
            onBack = { activeChatThreadId = null }
        )
        return
    }

    if (showChatInbox) {
        LibraryChatInboxScreen(
            isOwnerView = false,
            threads = chatThreads,
            onOpenThread = { thread -> activeChatThreadId = thread.id },
            onBack = { showChatInbox = false },
            onStartNewChat = {
                showChatInbox = false
                activeTab = StudentTab.EXPLORE
            }
        )
        return
    }

    // Keep selected library live-synced when ratings/seats update
    val liveSelectedLibrary = selectedLibrary?.let { picked ->
        allLibraries.firstOrNull { it.id == picked.id } ?: picked
    }
    val activePlan = checkoutPlan
    if (liveSelectedLibrary != null && activePlan != null) {
        AdmissionCheckoutScreen(
            student = profile,
            library = liveSelectedLibrary,
            plan = activePlan,
            seatSlots = seatSlots,
            initialSelectedSeat = preselectedSeatNumber,
            studentAdmissions = admissions,
            busy = busy,
            errorMessage = error,
            onLookupReferralCode = { code, onResult ->
                viewModel.lookupStudentReferralCode(code, onResult)
            },
            onSubmitCashAdmission = { chosenSeatNumber, validatedReferral ->
                viewModel.submitCashOnCounterAdmission(
                    student = profile,
                    library = liveSelectedLibrary,
                    plan = activePlan,
                    selectedSeatNumber = chosenSeatNumber,
                    validatedReferral = validatedReferral,
                    onSubmitted = {
                        checkoutPlan = null
                        selectedLibrary = null
                        preselectedSeatNumber = null
                        activeTab = StudentTab.ADMISSIONS
                    }
                )
            },
            onBack = { checkoutPlan = null }
        )
        return
    }

    // Sub-screen 1: Library Profile + Live Seat Map + Ratings & Reviews
    if (liveSelectedLibrary != null) {
        LibraryProfileScreen(
            library = liveSelectedLibrary,
            plans = plans,
            seatSlots = seatSlots,
            selectedSeatNumber = preselectedSeatNumber,
            onSeatSelected = { seatNo -> preselectedSeatNumber = seatNo },
            studentAdmissions = admissions,
            reviews = reviews,
            currentStudentUid = profile.uid,
            busy = busy,
            onSubmitReview = { rating, comment, onDone ->
                viewModel.submitLibraryReview(
                    libraryId = liveSelectedLibrary.id,
                    studentName = profile.fullName,
                    rating = rating,
                    comment = comment,
                    onDone = onDone
                )
            },
            canUseLibraryChat = hasActivePlan,
            onStartLibraryChat = {
                if (hasActivePlan) queryDialogLibrary = liveSelectedLibrary
                else showLockedServicesMessage()
            },
            onBack = {
                selectedLibrary = null
                preselectedSeatNumber = null
            },
            onSelectPlanForAdmission = { plan -> checkoutPlan = plan }
        )
        return
    }

    if (showAiAssistant && hasActivePlan) {
        StudentAiAssistantScreen(
            messages = aiMessages,
            streamingReply = aiStreamingReply,
            isLoading = aiLoading,
            errorMessage = aiError,
            targetExam = studyGoal.targetExam,
            onSendQuestion = viewModel::askStudyAi,
            onClearChat = viewModel::clearStudyAiChat,
            onDismissError = viewModel::dismissStudyAiError,
            onBack = { showAiAssistant = false }
        )
        return
    }

    if (activeTab != StudentTab.HOME) {
        BackHandler { activeTab = StudentTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Box(modifier = contentMod.fillMaxSize()) {
                when (activeTab) {
                    StudentTab.HOME -> StudentHomeTab(
                        profile = profile,
                        admissions = admissions,
                        notifications = notifications,
                        studyGoal = studyGoal,
                        hasActivePlan = hasActivePlan,
                        referredLibrary = referredLibrary,
                        joinedLibrary = joinedLibrary,
                        referredFriends = referredFriends,
                        openChatsCount = openChatsCount,
                        unreadChatsCount = unreadChatsCount,
                        busy = busy,
                        onOpenLibrary = { lib ->
                            selectedLibrary = lib
                            viewModel.observePlansForLibrary(lib.id)
                        },
                        onFindLibraries = { activeTab = StudentTab.EXPLORE },
                        onOpenExamPrep = {
                            if (hasActivePlan) activeTab = StudentTab.EXAM_PREP
                            else showLockedServicesMessage()
                        },
                        onOpenAiHelper = {
                            if (hasActivePlan) showAiAssistant = true
                            else showLockedServicesMessage()
                        },
                        onOpenChats = {
                            if (hasActivePlan) showChatInbox = true
                            else showLockedServicesMessage()
                        },
                        onRedeemWallet = { targetLib ->
                            viewModel.redeemWalletForOneMonth(profile, targetLib)
                        },
                        onViewAdmissions = { activeTab = StudentTab.ADMISSIONS },
                        onMarkNotificationRead = viewModel::markNotificationRead
                    )
                    StudentTab.EXPLORE -> StudentExploreTab(
                        filter = filter,
                        libraries = libraries,
                        onUpdateFilter = viewModel::updateFilter,
                        onResetFilters = viewModel::resetFilters,
                        onOpenLibrary = { lib ->
                            selectedLibrary = lib
                            viewModel.observePlansForLibrary(lib.id)
                        }
                    )
                    StudentTab.EXAM_PREP -> if (hasActivePlan) {
                        StudentExamPrepScreen(
                            studyGoal = studyGoal,
                            quizState = quizState,
                            onSaveGoalConfig = viewModel::updateStudyGoalConfig,
                            onLogStudyMinutes = viewModel::logStudyMinutes,
                            onStartQuiz = viewModel::startExamQuiz,
                            onRecordQuizResult = viewModel::recordQuizCompletion,
                            onClearQuiz = viewModel::clearQuiz
                        )
                    } else {
                        StudentHomeTab(
                            profile = profile,
                            admissions = admissions,
                            notifications = notifications,
                            studyGoal = studyGoal,
                            hasActivePlan = false,
                            referredLibrary = referredLibrary,
                            joinedLibrary = joinedLibrary,
                            referredFriends = referredFriends,
                            openChatsCount = openChatsCount,
                            unreadChatsCount = unreadChatsCount,
                            busy = busy,
                            onOpenLibrary = { lib ->
                                selectedLibrary = lib
                                viewModel.observePlansForLibrary(lib.id)
                            },
                            onFindLibraries = { activeTab = StudentTab.EXPLORE },
                            onOpenExamPrep = showLockedServicesMessage,
                            onOpenAiHelper = showLockedServicesMessage,
                            onOpenChats = showLockedServicesMessage,
                            onRedeemWallet = { targetLib ->
                                viewModel.redeemWalletForOneMonth(profile, targetLib)
                            },
                            onViewAdmissions = { activeTab = StudentTab.ADMISSIONS },
                            onMarkNotificationRead = viewModel::markNotificationRead
                        )
                    }
                    StudentTab.ADMISSIONS -> StudentAdmissionsTab(
                        admissions = admissions,
                        busy = busy,
                        onRateLibrary = { libraryId, rating, comment, onDone ->
                            viewModel.submitLibraryReview(
                                libraryId = libraryId,
                                studentName = profile.fullName,
                                rating = rating,
                                comment = comment,
                                onDone = onDone
                            )
                        },
                        onExploreLibraries = { activeTab = StudentTab.EXPLORE }
                    )
                    StudentTab.PROFILE -> StudentProfileTab(
                        profile = profile,
                        admissions = admissions,
                        joinedLibrary = joinedLibrary,
                        platformConfig = platformConfig,
                        isProfileLocked = hasActivePlan,
                        saving = profileSaving,
                        onSaveProfile = onUpdateProfile,
                        onSwitchLibrary = {
                            onSwitchLibrary(admissions) {
                                activeTab = StudentTab.EXPLORE
                            }
                        },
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
                    title = { StudySpaceBrandBadge(subtitle = activeTab.localizedLabel(strings)) },
                    actions = {
                        TopLanguageButton(
                            currentLanguage = currentLanguage,
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Surface(
                            onClick = {
                                if (hasActivePlan) showAiAssistant = true
                                else showLockedServicesMessage()
                            },
                            shape = RoundedCornerShape(50),
                            color = if (hasActivePlan) IndigoPrimary else IndigoPrimary.copy(alpha = 0.45f),
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .testTag("student_top_ask_ai_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = strings.askAiShort,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.askAiShort,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (hasActivePlan) showChatInbox = true
                                else showLockedServicesMessage()
                            },
                            modifier = Modifier.testTag("student_top_chat_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (hasActivePlan && unreadChatsCount > 0) {
                                        Badge { Text(unreadChatsCount.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forum,
                                    contentDescription = "Library Chat & Complaints",
                                    tint = if (hasActivePlan) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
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
                        visibleTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.localizedLabel(strings)) },
                                label = { Text(tab.localizedLabel(strings), maxLines = 1) },
                                modifier = Modifier.testTag("student_nav_${tab.name.lowercase()}")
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
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.localizedLabel(strings)) },
                                label = { Text(tab.localizedLabel(strings), maxLines = 1) },
                                modifier = Modifier.testTag("student_nav_${tab.name.lowercase()}")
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

    if (showGuideDialog) {
        FirstTimeUserGuideDialog(
            role = UserRole.STUDENT,
            onDismissOrSkip = {
                FirstTimeGuidePreferences.markGuideSeen(context, UserRole.STUDENT, profile.uid)
                showGuideDialog = false
            }
        )
    }
}

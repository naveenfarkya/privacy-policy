package com.example.ui.demo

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
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.ChatThreadStatus
import com.example.data.model.ExamQuizQuestion
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryPlan
import com.example.data.model.LibraryReview
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.remote.StudyAiMessage
import com.example.data.remote.ValidatedReferralResult
import com.example.domain.OwnerFinanceCalculator
import com.example.domain.ReferralWalletHelper
import com.example.ui.components.FirstTimeUserGuideDialog
import com.example.ui.components.LibraryChatConversationScreen
import com.example.ui.components.LibraryChatInboxScreen
import com.example.ui.components.NewLibraryQueryDialog
import com.example.ui.components.NotificationTrayDialog
import com.example.ui.components.OwnerCustomUpdateDialog
import com.example.ui.components.StudySpaceBrandBadge
import com.example.ui.components.TopNotificationBellButton
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LanguageSwitcherDialog
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.TopLanguageButton
import com.example.ui.owner.OwnerAdmissionsTab
import com.example.ui.owner.OwnerDashboardTab
import com.example.ui.owner.OwnerMyLibraryTab
import com.example.ui.owner.OwnerProfileTab
import com.example.ui.owner.OwnerProfitAndGrowthScreen
import com.example.ui.owner.OwnerSubscriptionScreen
import com.example.ui.student.AdmissionCheckoutScreen
import com.example.ui.student.LibraryProfileScreen
import com.example.ui.student.StudentAdmissionsTab
import com.example.ui.student.StudentAiAssistantScreen
import com.example.ui.student.StudentExamPrepScreen
import com.example.ui.student.StudentExploreTab
import com.example.ui.student.StudentHomeTab
import com.example.ui.student.StudentProfileTab
import com.example.ui.theme.IndigoPrimary
import com.example.ui.viewmodel.LibraryFilterState
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Date

private enum class DemoStudentTab(val icon: ImageVector) {
    HOME(Icons.Rounded.Home),
    EXPLORE(Icons.Rounded.Explore),
    EXAM_PREP(Icons.Rounded.Quiz),
    ADMISSIONS(Icons.Rounded.ReceiptLong),
    PROFILE(Icons.Rounded.Person);

    fun label(s: AppStrings): String = when (this) {
        HOME -> s.navHome
        EXPLORE -> s.navExplore
        EXAM_PREP -> s.navExamPrep
        ADMISSIONS -> s.navAdmissions
        PROFILE -> s.navProfile
    }
}

private enum class DemoOwnerTab(val icon: ImageVector) {
    DASHBOARD(Icons.Rounded.Dashboard),
    ADMISSIONS(Icons.Rounded.School),
    LIBRARY(Icons.Rounded.LocalLibrary),
    PLAN(Icons.Rounded.WorkspacePremium),
    PROFILE(Icons.Rounded.Person);

    fun label(s: AppStrings): String = when (this) {
        DASHBOARD -> s.navOwnerHome
        ADMISSIONS -> s.navOwnerStudents
        LIBRARY -> s.navOwnerLibrary
        PLAN -> s.navOwnerPlan
        PROFILE -> s.navOwnerProfile
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayConsoleDemoStudentScreen(
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(DemoStudentTab.HOME) }
    var profile by remember { mutableStateOf(PlayConsoleDemoSeed.demoStudentProfile()) }
    val allLibraries = remember { PlayConsoleDemoSeed.demoLibraries() }
    var filter by remember { mutableStateOf(LibraryFilterState()) }
    var admissions by remember { mutableStateOf(PlayConsoleDemoSeed.demoStudentAdmissions()) }
    val referredFriends = remember { PlayConsoleDemoSeed.demoReferredFriends() }
    var notifications by remember { mutableStateOf(PlayConsoleDemoSeed.demoNotifications(isOwner = false)) }
    var reviews by remember { mutableStateOf(PlayConsoleDemoSeed.demoReviews()) }
    var chatThreads by remember { mutableStateOf(PlayConsoleDemoSeed.demoChatThreads()) }
    var chatMessages by remember { mutableStateOf(PlayConsoleDemoSeed.demoChatMessages()) }
    var studyGoal by remember { mutableStateOf(PlayConsoleDemoSeed.demoStudyGoal()) }
    var quizState by remember { mutableStateOf<UiState<List<ExamQuizQuestion>>?>(null) }
    var aiMessages by remember {
        mutableStateOf(
            listOf(
                StudyAiMessage(
                    id = "welcome_demo",
                    isUser = false,
                    text = "Welcome Aarav! Ask me any UPSC, MPPSC, SSC, or exam doubt in English or Hindi."
                )
            )
        )
    }
    val platformConfig = remember { PlayConsoleDemoSeed.demoPlatformConfig() }

    var selectedLibrary by remember { mutableStateOf<Library?>(null) }
    var preselectedSeatNumber by remember(selectedLibrary?.id) { mutableStateOf<Int?>(null) }
    var checkoutPlan by remember { mutableStateOf<LibraryPlan?>(null) }
    var showNotificationsTray by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showAiAssistant by rememberSaveable { mutableStateOf(false) }
    var showChatInbox by rememberSaveable { mutableStateOf(false) }
    var activeChatThreadId by rememberSaveable { mutableStateOf<String?>(null) }
    var queryDialogLibrary by remember { mutableStateOf<Library?>(null) }

    val filteredLibraries = remember(allLibraries, filter) {
        allLibraries.filter { lib ->
            (filter.state.isBlank() || lib.state.equals(filter.state.trim(), ignoreCase = true)) &&
                (filter.city.isBlank() || lib.city.contains(filter.city.trim(), ignoreCase = true)) &&
                (filter.query.isBlank() || lib.libraryName.contains(filter.query.trim(), ignoreCase = true))
        }
    }
    val hasActivePlan = remember(admissions) {
        admissions.any { it.parsedStatus == AdmissionStatus.ACTIVE && !evaluateAdmissionPaymentDue(it).isDue }
    }
    val joinedLibrary = remember(allLibraries, admissions) {
        val activeId = admissions.firstOrNull { it.parsedStatus == AdmissionStatus.ACTIVE }?.libraryId
        allLibraries.firstOrNull { it.id == activeId } ?: allLibraries.firstOrNull()
    }
    val openChatsCount = chatThreads.count { !it.isResolved }
    val unreadChatsCount = chatThreads.count { it.unreadByStudent }

    fun toast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    queryDialogLibrary?.let { targetLib ->
        NewLibraryQueryDialog(
            library = targetLib,
            busy = false,
            onDismiss = { queryDialogLibrary = null },
            onSubmitQuery = { topicType, subject, firstMessage ->
                val newId = "demo_thread_${System.currentTimeMillis()}"
                val now = Timestamp.now()
                chatThreads = listOf(
                    LibraryChatThread(
                        id = newId,
                        libraryId = targetLib.id,
                        libraryName = targetLib.libraryName,
                        ownerId = targetLib.ownerId,
                        ownerName = targetLib.ownerName,
                        studentId = profile.uid,
                        studentName = profile.fullName,
                        studentMobile = profile.mobileNumber,
                        topicType = topicType.name,
                        subject = subject,
                        status = ChatThreadStatus.OPEN.name,
                        lastMessageText = firstMessage,
                        lastSenderRole = UserRole.STUDENT.name,
                        unreadByOwner = true,
                        unreadByStudent = false,
                        createdAt = now,
                        updatedAt = now
                    )
                ) + chatThreads
                chatMessages = chatMessages + LibraryChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    threadId = newId,
                    libraryId = targetLib.id,
                    ownerId = targetLib.ownerId,
                    studentId = profile.uid,
                    senderId = profile.uid,
                    senderName = profile.fullName,
                    senderRole = UserRole.STUDENT.name,
                    text = firstMessage,
                    createdAt = now
                )
                queryDialogLibrary = null
                activeChatThreadId = newId
            }
        )
    }

    val activeChatThread = activeChatThreadId?.let { id -> chatThreads.firstOrNull { it.id == id } }
    if (activeChatThread != null) {
        LibraryChatConversationScreen(
            thread = activeChatThread,
            messages = chatMessages.filter { it.threadId == activeChatThread.id },
            isOwnerView = false,
            busy = false,
            onSendMessage = { text, clearDraft ->
                val now = Timestamp.now()
                chatMessages = chatMessages + LibraryChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    threadId = activeChatThread.id,
                    libraryId = activeChatThread.libraryId,
                    ownerId = activeChatThread.ownerId,
                    studentId = profile.uid,
                    senderId = profile.uid,
                    senderName = profile.fullName,
                    senderRole = UserRole.STUDENT.name,
                    text = text,
                    createdAt = now
                )
                chatThreads = chatThreads.map {
                    if (it.id == activeChatThread.id) it.copy(lastMessageText = text, unreadByStudent = false, updatedAt = now) else it
                }
                clearDraft()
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
            onOpenThread = { activeChatThreadId = it.id },
            onBack = { showChatInbox = false },
            onStartNewChat = {
                showChatInbox = false
                activeTab = DemoStudentTab.EXPLORE
            }
        )
        return
    }

    val pickedLib = selectedLibrary
    val pickedPlan = checkoutPlan
    if (pickedLib != null && pickedPlan != null) {
        AdmissionCheckoutScreen(
            student = profile,
            library = pickedLib,
            plan = pickedPlan,
            seatSlots = PlayConsoleDemoSeed.demoSeatSlots(pickedLib.id),
            initialSelectedSeat = preselectedSeatNumber,
            studentAdmissions = admissions,
            busy = false,
            errorMessage = null,
            onLookupReferralCode = { code, onResult ->
                onResult(
                    Result.success(
                        ValidatedReferralResult(
                            code = code.uppercase(),
                            referrerUserId = "demo_ref_user",
                            referrerName = "Rohan Patidar",
                            discountAmount = 100L
                        )
                    )
                )
            },
            onSubmitCashAdmission = { seatNo, _ ->
                admissions = listOf(
                    Admission(
                        id = "adm_${System.currentTimeMillis()}",
                        studentId = profile.uid,
                        studentName = profile.fullName,
                        studentMobile = profile.mobileNumber,
                        studentEmail = profile.email,
                        studentGender = profile.gender,
                        seatNumber = seatNo.toLong(),
                        libraryId = pickedLib.id,
                        libraryName = pickedLib.libraryName,
                        ownerId = pickedLib.ownerId,
                        planId = pickedPlan.id,
                        planName = pickedPlan.planName,
                        planDurationType = pickedPlan.durationType,
                        planDurationDays = pickedPlan.durationDays,
                        originalFee = pickedPlan.originalPrice,
                        planDiscount = pickedPlan.discountAmount,
                        finalPayableAmount = pickedPlan.finalPrice,
                        status = AdmissionStatus.PENDING_PAYMENT.name,
                        accountingMonth = OwnerFinanceCalculator.currentMonthKey(),
                        createdAt = Timestamp.now()
                    )
                ) + admissions
                checkoutPlan = null
                selectedLibrary = null
                activeTab = DemoStudentTab.ADMISSIONS
                toast("Admission request submitted for Seat #$seatNo (Cash on Counter).")
            },
            onBack = { checkoutPlan = null }
        )
        return
    }

    if (pickedLib != null) {
        LibraryProfileScreen(
            library = pickedLib,
            plans = PlayConsoleDemoSeed.demoPlans(pickedLib.id),
            seatSlots = PlayConsoleDemoSeed.demoSeatSlots(pickedLib.id),
            selectedSeatNumber = preselectedSeatNumber,
            onSeatSelected = { preselectedSeatNumber = it },
            studentAdmissions = admissions,
            reviews = reviews.filter { it.libraryId == pickedLib.id },
            currentStudentUid = profile.uid,
            busy = false,
            onSubmitReview = { rating, comment, onDone ->
                reviews = listOf(
                    LibraryReview(
                        id = "rev_${System.currentTimeMillis()}",
                        libraryId = pickedLib.id,
                        studentId = profile.uid,
                        studentName = profile.fullName,
                        rating = rating.toLong(),
                        comment = comment,
                        createdAt = Timestamp.now()
                    )
                ) + reviews
                onDone()
                toast("Thank you for rating ${pickedLib.libraryName}!")
            },
            canUseLibraryChat = hasActivePlan,
            onStartLibraryChat = { queryDialogLibrary = pickedLib },
            onBack = {
                selectedLibrary = null
                preselectedSeatNumber = null
            },
            onSelectPlanForAdmission = { checkoutPlan = it }
        )
        return
    }

    if (showAiAssistant) {
        StudentAiAssistantScreen(
            messages = aiMessages,
            streamingReply = null,
            isLoading = false,
            errorMessage = null,
            targetExam = studyGoal.targetExam,
            onSendQuestion = { q ->
                val answer = "Key points for \"$q\" (${studyGoal.targetExam}):\n" +
                    "1. Focus on NCERT fundamentals and previous 10-year exam questions.\n" +
                    "2. Revise daily for 25 minutes using active recall and mock MCQ tests in Exam Prep.\n" +
                    "3. Break long topics into crisp 1-page revision notes."
                aiMessages = aiMessages + StudyAiMessage("u_${System.currentTimeMillis()}", true, q) +
                    StudyAiMessage("a_${System.currentTimeMillis() + 1}", false, answer)
            },
            onClearChat = { aiMessages = emptyList() },
            onDismissError = {},
            onBack = { showAiAssistant = false }
        )
        return
    }

    if (activeTab != DemoStudentTab.HOME) {
        BackHandler { activeTab = DemoStudentTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val content: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod.fillMaxSize()) {
                when (activeTab) {
                    DemoStudentTab.HOME -> StudentHomeTab(
                        profile = profile,
                        admissions = admissions,
                        notifications = notifications,
                        studyGoal = studyGoal,
                        hasActivePlan = hasActivePlan,
                        referredLibrary = allLibraries.firstOrNull(),
                        joinedLibrary = joinedLibrary,
                        referredFriends = referredFriends,
                        openChatsCount = openChatsCount,
                        unreadChatsCount = unreadChatsCount,
                        busy = false,
                        onOpenLibrary = { selectedLibrary = it },
                        onFindLibraries = { activeTab = DemoStudentTab.EXPLORE },
                        onOpenExamPrep = { activeTab = DemoStudentTab.EXAM_PREP },
                        onOpenAiHelper = { showAiAssistant = true },
                        onOpenChats = { showChatInbox = true },
                        onRedeemWallet = { targetLib ->
                            val req = ReferralWalletHelper.requiredPointsForFreeMonth(targetLib, admissions)
                            if (req > 0L && profile.walletPoints >= req) {
                                profile = profile.copy(walletPoints = (profile.walletPoints - req).coerceAtLeast(0L))
                                admissions = admissions.mapIndexed { idx, adm ->
                                    if (idx == 0) {
                                        val base = adm.expiryDate?.toDate()?.time ?: System.currentTimeMillis()
                                        val nextExp = Timestamp(Date(base + 30L * 86_400_000L))
                                        adm.copy(expiryDate = nextExp, nextFeeDueDate = nextExp)
                                    } else adm
                                }
                                toast("Redeemed $req Points! Your ${targetLib.libraryName} plan is extended by +30 FREE days!")
                            }
                        },
                        onViewAdmissions = { activeTab = DemoStudentTab.ADMISSIONS },
                        onMarkNotificationRead = { nid ->
                            notifications = notifications.map { if (it.id == nid) it.copy(read = true) else it }
                        }
                    )
                    DemoStudentTab.EXPLORE -> StudentExploreTab(
                        filter = filter,
                        libraries = filteredLibraries,
                        onUpdateFilter = { reducer -> filter = reducer(filter) },
                        onResetFilters = { filter = LibraryFilterState() },
                        onOpenLibrary = { selectedLibrary = it }
                    )
                    DemoStudentTab.EXAM_PREP -> StudentExamPrepScreen(
                        studyGoal = studyGoal,
                        quizState = quizState,
                        onSaveGoalConfig = { exam, subject, lang, mins, quizTarget ->
                            studyGoal = studyGoal.copy(
                                targetExam = exam,
                                selectedSubject = subject,
                                language = lang,
                                dailyGoalMinutes = mins,
                                dailyQuizTarget = quizTarget
                            )
                            toast("Study goal updated for $exam!")
                        },
                        onLogStudyMinutes = { mins ->
                            studyGoal = studyGoal.copy(todayStudiedMinutes = studyGoal.todayStudiedMinutes + mins)
                            toast("Logged +$mins minutes!")
                        },
                        onStartQuiz = { exam, subject, _ ->
                            quizState = UiState.Success(PlayConsoleDemoSeed.demoFallbackQuizQuestions(exam, subject))
                        },
                        onRecordQuizResult = { total, correct ->
                            studyGoal = studyGoal.copy(
                                todayQuizzesCompleted = studyGoal.todayQuizzesCompleted + total,
                                todayCorrectAnswers = studyGoal.todayCorrectAnswers + correct,
                                totalQuizzesAttempted = studyGoal.totalQuizzesAttempted + total,
                                totalCorrectAnswers = studyGoal.totalCorrectAnswers + correct
                            )
                            toast("Quiz saved: $correct / $total correct!")
                        },
                        onClearQuiz = { quizState = null }
                    )
                    DemoStudentTab.ADMISSIONS -> StudentAdmissionsTab(
                        admissions = admissions,
                        busy = false,
                        onRateLibrary = { libId, rating, comment, onDone ->
                            reviews = listOf(
                                LibraryReview(
                                    id = "rev_${System.currentTimeMillis()}",
                                    libraryId = libId,
                                    studentId = profile.uid,
                                    studentName = profile.fullName,
                                    rating = rating.toLong(),
                                    comment = comment,
                                    createdAt = Timestamp.now()
                                )
                            ) + reviews
                            onDone()
                            toast("Rating submitted!")
                        },
                        onExploreLibraries = { activeTab = DemoStudentTab.EXPLORE }
                    )
                    DemoStudentTab.PROFILE -> StudentProfileTab(
                        profile = profile,
                        admissions = admissions,
                        joinedLibrary = joinedLibrary,
                        platformConfig = platformConfig,
                        isProfileLocked = hasActivePlan,
                        saving = false,
                        onSaveProfile = { name, mobile, email, st, dist, city, pin, dob, gender ->
                            profile = profile.copy(
                                fullName = name,
                                mobileNumber = mobile,
                                email = email,
                                state = st,
                                district = dist,
                                city = city,
                                pincode = pin,
                                dateOfBirth = dob,
                                gender = gender
                            )
                            toast("Profile updated!")
                        },
                        onSwitchLibrary = {
                            profile = profile.copy(walletPoints = 0L, referredByLibraryId = "", walletLibraryId = "", walletLibraryName = "")
                            activeTab = DemoStudentTab.EXPLORE
                            toast("Library unlinked & wallet reset to 0.")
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
                    title = { StudySpaceBrandBadge(subtitle = "${activeTab.label(strings)} • Demo") },
                    actions = {
                        TopLanguageButton(
                            currentLanguage = currentLanguage,
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Surface(
                            onClick = { showAiAssistant = true },
                            shape = RoundedCornerShape(50),
                            color = IndigoPrimary,
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = strings.askAiShort, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.askAiShort, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                        IconButton(onClick = { showChatInbox = true }) {
                            BadgedBox(badge = { if (unreadChatsCount > 0) Badge { Text("$unreadChatsCount") } }) {
                                Icon(Icons.Rounded.Forum, contentDescription = "Library Chat")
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
                        DemoStudentTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label(strings)) },
                                label = { Text(tab.label(strings), maxLines = 1) },
                                modifier = Modifier.testTag("demo_student_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavigationRail {
                        DemoStudentTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label(strings)) },
                                label = { Text(tab.label(strings), maxLines = 1) }
                            )
                        }
                    }
                    content(Modifier.weight(1f))
                }
            } else {
                content(Modifier.padding(innerPadding))
            }
        }
    }

    if (showNotificationsTray) {
        NotificationTrayDialog(
            notifications = notifications,
            onMarkRead = { nid -> notifications = notifications.map { if (it.id == nid) it.copy(read = true) else it } },
            onDismiss = { showNotificationsTray = false }
        )
    }
    if (showLanguageDialog) {
        LanguageSwitcherDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { AppLanguageManager.selectLanguage(context, it, markInitialSelected = true) },
            onDismiss = { showLanguageDialog = false }
        )
    }
    if (showGuideDialog) {
        FirstTimeUserGuideDialog(role = UserRole.STUDENT, onDismissOrSkip = { showGuideDialog = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayConsoleDemoOwnerScreen(
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(DemoOwnerTab.DASHBOARD) }
    var profile by remember { mutableStateOf(PlayConsoleDemoSeed.demoOwnerProfile()) }
    var library by remember { mutableStateOf(PlayConsoleDemoSeed.demoLibraries().first()) }
    var plans by remember { mutableStateOf(PlayConsoleDemoSeed.demoPlans()) }
    var admissions by remember { mutableStateOf(PlayConsoleDemoSeed.demoOwnerAdmissions()) }
    val seatSlots = remember { PlayConsoleDemoSeed.demoSeatSlots() }
    var expenses by remember { mutableStateOf(PlayConsoleDemoSeed.demoExpenses()) }
    var subscription by remember { mutableStateOf(PlayConsoleDemoSeed.demoOwnerSubscription()) }
    var subscriptionPayments by remember { mutableStateOf(PlayConsoleDemoSeed.demoSubscriptionPayments()) }
    val softwarePlans = remember { PlayConsoleDemoSeed.demoSoftwarePlans() }
    val platformConfig = remember { PlayConsoleDemoSeed.demoPlatformConfig() }
    var notifications by remember { mutableStateOf(PlayConsoleDemoSeed.demoNotifications(isOwner = true)) }
    var chatThreads by remember { mutableStateOf(PlayConsoleDemoSeed.demoChatThreads()) }
    var chatMessages by remember { mutableStateOf(PlayConsoleDemoSeed.demoChatMessages()) }
    var growthAiMessages by remember {
        mutableStateOf(
            listOf(
                StudyAiMessage(
                    id = "growth_welcome",
                    isUser = false,
                    text = "Welcome Rajesh! Ask me how to fill your remaining 14 seats and increase monthly net profit."
                )
            )
        )
    }

    var showNotificationsTray by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showCustomUpdateDialog by remember { mutableStateOf(false) }
    var showChatInbox by rememberSaveable { mutableStateOf(false) }
    var activeChatThreadId by rememberSaveable { mutableStateOf<String?>(null) }
    var profitGrowthTab by rememberSaveable { mutableStateOf<Int?>(null) }

    fun toast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val activeChatThread = activeChatThreadId?.let { id -> chatThreads.firstOrNull { it.id == id } }
    if (activeChatThread != null) {
        LibraryChatConversationScreen(
            thread = activeChatThread,
            messages = chatMessages.filter { it.threadId == activeChatThread.id },
            isOwnerView = true,
            busy = false,
            onSendMessage = { text, clearDraft ->
                val now = Timestamp.now()
                chatMessages = chatMessages + LibraryChatMessage(
                    id = "om_${System.currentTimeMillis()}",
                    threadId = activeChatThread.id,
                    libraryId = library.id,
                    ownerId = profile.uid,
                    studentId = activeChatThread.studentId,
                    senderId = profile.uid,
                    senderName = library.libraryName,
                    senderRole = UserRole.OWNER.name,
                    text = text,
                    createdAt = now
                )
                chatThreads = chatThreads.map {
                    if (it.id == activeChatThread.id) it.copy(lastMessageText = text, unreadByOwner = false, updatedAt = now) else it
                }
                clearDraft()
            },
            onToggleResolved = { status ->
                chatThreads = chatThreads.map {
                    if (it.id == activeChatThread.id) it.copy(status = status.name) else it
                }
                toast("Query marked as ${status.label}")
            },
            onBack = { activeChatThreadId = null }
        )
        return
    }

    if (showChatInbox) {
        LibraryChatInboxScreen(
            isOwnerView = true,
            threads = chatThreads,
            onOpenThread = { activeChatThreadId = it.id },
            onBack = { showChatInbox = false }
        )
        return
    }

    val pgTab = profitGrowthTab
    if (pgTab != null) {
        OwnerProfitAndGrowthScreen(
            initialTab = pgTab,
            library = library,
            admissions = admissions,
            expenses = expenses,
            busy = false,
            growthAiMessages = growthAiMessages,
            growthAiStreaming = null,
            growthAiLoading = false,
            growthAiError = null,
            onSaveExpense = { existingId, monthKey, category, title, amount, note, recurring, onDone ->
                val newExp = LibraryExpense(
                    id = existingId ?: "exp_${System.currentTimeMillis()}",
                    ownerId = profile.uid,
                    libraryId = library.id,
                    expenseMonth = monthKey,
                    category = category.name,
                    title = title,
                    amount = amount,
                    note = note,
                    recurring = recurring
                )
                expenses = if (existingId != null) {
                    expenses.map { if (it.id == existingId) newExp else it }
                } else {
                    listOf(newExp) + expenses
                }
                onDone()
                toast("Expense saved!")
            },
            onDeleteExpense = { expId ->
                expenses = expenses.filterNot { it.id == expId }
                toast("Expense deleted.")
            },
            onCopyRecurringExpenses = { _, _ -> toast("Recurring expenses copied!") },
            onAskGrowthAi = { question, _, _ ->
                val tip = "Growth Ideas for ${library.libraryName}:\n" +
                    "1. Share your StudySpace Play Store QR standee near nearby coaching centers.\n" +
                    "2. Keep your ₹100 Referral Wallet active so existing students bring friends.\n" +
                    "3. Offer a 3-month exam saver discount during UPSC/SSC notification months."
                growthAiMessages = growthAiMessages + StudyAiMessage("gu_${System.currentTimeMillis()}", true, question) +
                    StudyAiMessage("ga_${System.currentTimeMillis() + 1}", false, tip)
            },
            onClearGrowthAi = { growthAiMessages = emptyList() },
            onDismissGrowthAiError = {},
            onBack = { profitGrowthTab = null }
        )
        return
    }

    if (activeTab != DemoOwnerTab.DASHBOARD) {
        BackHandler { activeTab = DemoOwnerTab.DASHBOARD }
    }

    val openQueriesCount = chatThreads.count { !it.isResolved }
    val unreadChatsCount = chatThreads.count { it.unreadByOwner }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val content: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod.fillMaxSize()) {
                when (activeTab) {
                    DemoOwnerTab.DASHBOARD -> OwnerDashboardTab(
                        profile = profile,
                        library = library,
                        admissions = admissions,
                        expenses = expenses,
                        subscription = subscription,
                        notifications = notifications,
                        openQueriesCount = openQueriesCount,
                        unreadChatsCount = unreadChatsCount,
                        onGoToLibrary = { activeTab = DemoOwnerTab.LIBRARY },
                        onGoToPlan = { activeTab = DemoOwnerTab.PLAN },
                        onGoToStudents = { activeTab = DemoOwnerTab.ADMISSIONS },
                        onOpenProfitAndGrowth = { profitGrowthTab = it },
                        onOpenSendCustomUpdate = { showCustomUpdateDialog = true },
                        onOpenStudentChats = { showChatInbox = true },
                        onQuickRenewStudent = { adm ->
                            val nextExp = Timestamp(Date(System.currentTimeMillis() + adm.planDurationDays * 86_400_000L))
                            admissions = admissions.map {
                                if (it.id == adm.id) it.copy(status = AdmissionStatus.ACTIVE.name, paymentProcessed = true, expiryDate = nextExp, nextFeeDueDate = nextExp) else it
                            }
                            toast("Cash collected & ${adm.studentName} activated!")
                        },
                        onSendFeeReminder = { toast("Fee reminder sent to ${it.studentName}!") },
                        onWishStudentBirthday = { toast("Birthday wish sent to ${it.studentName}!") },
                        onMarkNotificationRead = { nid ->
                            notifications = notifications.map { if (it.id == nid) it.copy(read = true) else it }
                        }
                    )
                    DemoOwnerTab.ADMISSIONS -> OwnerAdmissionsTab(
                        library = library,
                        plans = plans,
                        admissions = admissions,
                        seatSlots = seatSlots,
                        busy = false,
                        onAddWalkInStudent = { name, mobile, email, gender, dob, seatNo, planName, planId, durType, durDays, fee, paidNow, note, onDone ->
                            val now = Timestamp.now()
                            val exp = Timestamp(Date(System.currentTimeMillis() + durDays * 86_400_000L))
                            admissions = listOf(
                                Admission(
                                    id = "walkin_${System.currentTimeMillis()}",
                                    studentId = "walkin_${System.currentTimeMillis()}",
                                    studentName = name,
                                    studentMobile = mobile,
                                    studentEmail = email,
                                    studentDob = dob,
                                    studentGender = gender,
                                    seatNumber = seatNo.toLong(),
                                    libraryId = library.id,
                                    libraryName = library.libraryName,
                                    ownerId = profile.uid,
                                    planId = planId,
                                    planName = planName,
                                    planDurationType = durType,
                                    planDurationDays = durDays,
                                    originalFee = fee,
                                    finalPayableAmount = fee,
                                    status = if (paidNow) AdmissionStatus.ACTIVE.name else AdmissionStatus.PENDING_PAYMENT.name,
                                    startDate = if (paidNow) now else null,
                                    expiryDate = if (paidNow) exp else null,
                                    nextFeeDueDate = if (paidNow) exp else null,
                                    paymentProcessed = paidNow,
                                    adminNote = note,
                                    accountingMonth = OwnerFinanceCalculator.currentMonthKey(),
                                    createdAt = now
                                )
                            ) + admissions
                            onDone()
                            toast("$name added to ${library.libraryName}!")
                        },
                        onCollectCashAndActivate = { adm ->
                            val nextExp = Timestamp(Date(System.currentTimeMillis() + adm.planDurationDays * 86_400_000L))
                            admissions = admissions.map {
                                if (it.id == adm.id) it.copy(status = AdmissionStatus.ACTIVE.name, paymentProcessed = true, expiryDate = nextExp, nextFeeDueDate = nextExp) else it
                            }
                            toast("Cash collected & ${adm.studentName} activated!")
                        },
                        onRejectRequest = { adm, _ ->
                            admissions = admissions.map { if (it.id == adm.id) it.copy(status = AdmissionStatus.REJECTED.name) else it }
                            toast("Request rejected.")
                        },
                        onDeleteRecord = { admId ->
                            admissions = admissions.filterNot { it.id == admId }
                            toast("Record removed.")
                        },
                        onMarkReferralRewardGiven = { _, _ -> toast("Referral reward marked as credited!") },
                        onSendFeeReminder = { toast("Fee reminder sent to ${it.studentName}!") },
                        onSendBirthdayWish = { toast("Birthday wish sent to ${it.studentName}!") }
                    )
                    DemoOwnerTab.LIBRARY -> OwnerMyLibraryTab(
                        library = library,
                        plans = plans,
                        busy = false,
                        onSaveLibrary = { _, libName, desc, st, dist, cty, pin, addr, contact, openT, closeT, seats, availSeats, facs, mFee, hFee, cover, gallery, isActive ->
                            library = library.copy(
                                libraryName = libName,
                                description = desc,
                                state = st,
                                district = dist,
                                city = cty,
                                pincode = pin,
                                completeAddress = addr,
                                contactNumber = contact,
                                openingTime = openT,
                                closingTime = closeT,
                                totalSeats = seats,
                                availableSeats = availSeats,
                                facilities = facs,
                                monthlyFee = mFee,
                                hourlyFee = hFee,
                                coverPhotoBase64 = cover,
                                galleryPhotosBase64 = gallery,
                                active = isActive
                            )
                            toast("Library profile saved!")
                        },
                        onSaveExactGpsLocation = { _, lat, lng, acc, st, dist, cty, pin ->
                            library = library.copy(
                                latitude = lat,
                                longitude = lng,
                                locationAccuracyMeters = acc,
                                state = st,
                                district = dist,
                                city = cty,
                                pincode = pin
                            )
                            toast("Exact library GPS saved!")
                        },
                        onSaveLibraryPhotos = { _, cover, gallery, _ ->
                            library = library.copy(coverPhotoBase64 = cover, galleryPhotosBase64 = gallery)
                            toast("Library photos updated!")
                        },
                        onSavePlan = { libId, existingId, planName, durType, durDays, origPrice, discAmt, desc, avail, onDone ->
                            val finalPrice = (origPrice - discAmt).coerceAtLeast(0L)
                            val saved = LibraryPlan(
                                id = existingId?.takeIf { it.isNotBlank() } ?: "p_${System.currentTimeMillis()}",
                                libraryId = libId,
                                ownerId = profile.uid,
                                planName = planName,
                                durationType = durType,
                                durationDays = durDays,
                                originalPrice = origPrice,
                                discountAmount = discAmt,
                                finalPrice = finalPrice,
                                description = desc,
                                available = avail,
                                createdAt = Timestamp.now()
                            )
                            plans = if (plans.any { it.id == saved.id }) plans.map { if (it.id == saved.id) saved else it } else plans + saved
                            onDone()
                            toast("Fee plan saved!")
                        },
                        onDeletePlan = { _, planId ->
                            plans = plans.filterNot { it.id == planId }
                            toast("Fee plan deleted.")
                        },
                        onUpdateReferralProgram = { _, enabled, offer, amount ->
                            library = library.copy(
                                referralProgramEnabled = enabled,
                                referralRewardOffer = offer,
                                referralRewardAmountInr = amount
                            )
                            toast(if (enabled) "Referral Offer is now LIVE!" else "Referral Offer paused.")
                        }
                    )
                    DemoOwnerTab.PLAN -> OwnerSubscriptionScreen(
                        profile = profile,
                        library = library,
                        subscription = subscription,
                        payments = subscriptionPayments,
                        softwarePlans = softwarePlans,
                        platformConfig = platformConfig,
                        isLockedMode = false,
                        busy = false,
                        onUpdateAutoRenewPrefs = { _, enabled ->
                            subscription = subscription.copy(autoRenewReminderEnabled = enabled)
                            toast("Auto-renew reminder updated.")
                        },
                        onSubmitPayment = { resolvedPlan, utr, onDone ->
                            subscriptionPayments = listOf(
                                SubscriptionPayment(
                                    id = "sp_${System.currentTimeMillis()}",
                                    ownerId = profile.uid,
                                    ownerName = profile.fullName,
                                    libraryId = library.id,
                                    libraryName = library.libraryName,
                                    planName = resolvedPlan.planName,
                                    amount = resolvedPlan.finalPriceInr,
                                    durationDays = resolvedPlan.durationDays,
                                    utrNumber = utr,
                                    status = SubscriptionPaymentStatus.PENDING_VERIFICATION.name,
                                    createdAt = Timestamp.now()
                                )
                            ) + subscriptionPayments
                            onDone()
                            toast("UTR $utr submitted for verification!")
                        },
                        onSignOut = onSignOut
                    )
                    DemoOwnerTab.PROFILE -> OwnerProfileTab(
                        profile = profile,
                        subscription = subscription,
                        platformConfig = platformConfig,
                        savingProfile = false,
                        onSaveProfile = { name, mobile, email, st, dist, city, pin ->
                            profile = profile.copy(fullName = name, mobileNumber = mobile, email = email, state = st, district = dist, city = city, pincode = pin)
                            toast("Owner profile saved!")
                        },
                        onOpenPlan = { activeTab = DemoOwnerTab.PLAN },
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
                    title = { StudySpaceBrandBadge(subtitle = "${strings.roleOwner} • ${activeTab.label(strings)} • Demo") },
                    actions = {
                        TopLanguageButton(currentLanguage = currentLanguage, onClick = { showLanguageDialog = true })
                        IconButton(onClick = { showChatInbox = true }) {
                            BadgedBox(badge = { if (unreadChatsCount > 0) Badge { Text("$unreadChatsCount") } }) {
                                Icon(Icons.Rounded.Forum, contentDescription = "Student Queries")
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
                        DemoOwnerTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label(strings)) },
                                label = { Text(tab.label(strings)) },
                                modifier = Modifier.testTag("demo_owner_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavigationRail {
                        DemoOwnerTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label(strings)) },
                                label = { Text(tab.label(strings)) }
                            )
                        }
                    }
                    content(Modifier.weight(1f))
                }
            } else {
                content(Modifier.padding(innerPadding))
            }
        }
    }

    if (showNotificationsTray) {
        NotificationTrayDialog(
            notifications = notifications,
            onMarkRead = { nid -> notifications = notifications.map { if (it.id == nid) it.copy(read = true) else it } },
            onDismiss = { showNotificationsTray = false }
        )
    }
    if (showLanguageDialog) {
        LanguageSwitcherDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { AppLanguageManager.selectLanguage(context, it, markInitialSelected = true) },
            onDismiss = { showLanguageDialog = false }
        )
    }
    if (showCustomUpdateDialog) {
        OwnerCustomUpdateDialog(
            libraryName = library.libraryName,
            admissions = admissions,
            busy = false,
            onDismiss = { showCustomUpdateDialog = false },
            onSendUpdate = { _, title, _ ->
                showCustomUpdateDialog = false
                toast("Custom update \"$title\" sent to students!")
            }
        )
    }
    if (showGuideDialog) {
        FirstTimeUserGuideDialog(role = UserRole.OWNER, onDismissOrSkip = { showGuideDialog = false })
    }
}

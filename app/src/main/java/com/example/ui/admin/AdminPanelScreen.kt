package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppNotification
import com.example.data.model.ApprovalStatus
import com.example.data.model.SubscriptionPaymentStatus
import com.example.data.model.UserRole
import com.example.ui.components.AdminBroadcastNotificationDialog
import com.example.ui.components.NotificationTrayDialog
import com.example.ui.components.StudySpaceBrandBadge
import com.example.ui.components.StudySpaceNotificationHelper
import com.example.ui.components.TopNotificationBellButton
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LanguageSwitcherDialog
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.TopLanguageButton
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", Icons.Rounded.Dashboard),
    LIBRARIES("Libraries", Icons.Rounded.LocalLibrary),
    SUBSCRIPTIONS("Plans", Icons.Rounded.WorkspacePremium),
    SETTINGS("UPI & Me", Icons.Rounded.Settings);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.navAdminHome
        LIBRARIES -> strings.navAdminLibraries
        SUBSCRIPTIONS -> strings.navAdminPlans
        SETTINGS -> strings.navAdminSettings
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    viewModel: AdminViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var activeTab by rememberSaveable { mutableStateOf(AdminTab.DASHBOARD) }
    var directoryFilter by rememberSaveable { mutableStateOf(AdminDirectoryFilter.ALL_LIBRARIES) }
    var selectedLibraryFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNotificationsTray by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val users by viewModel.users.collectAsStateWithLifecycle()
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val bankDetails by viewModel.bankDetails.collectAsStateWithLifecycle()
    val admissions by viewModel.admissions.collectAsStateWithLifecycle()
    val ownerSubscriptions by viewModel.ownerSubscriptions.collectAsStateWithLifecycle()
    val subscriptionPayments by viewModel.subscriptionPayments.collectAsStateWithLifecycle()
    val softwarePlans by viewModel.softwarePlans.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    val pendingLibraryCount = remember(libraries) {
        libraries.count { it.parsedApprovalStatus == ApprovalStatus.PENDING_APPROVAL }
    }
    val pendingSubPaymentCount = remember(subscriptionPayments) {
        subscriptionPayments.count { it.parsedStatus == SubscriptionPaymentStatus.PENDING_VERIFICATION }
    }
    val nonAdminRecordsCount = remember(users, libraries, bankDetails, admissions, ownerSubscriptions, subscriptionPayments) {
        users.count { it.parsedRole != UserRole.ADMIN } +
            libraries.size +
            bankDetails.size +
            admissions.size +
            ownerSubscriptions.size +
            subscriptionPayments.size
    }

    LaunchedEffect(alerts) {
        val newlyArrived = StudySpaceNotificationHelper.postUnreadAdminAlerts(context, "admin", alerts)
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

    if (activeTab != AdminTab.DASHBOARD) {
        BackHandler { activeTab = AdminTab.DASHBOARD }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val tabIcon: @Composable (AdminTab) -> Unit = { tab ->
            val badgeCount = when (tab) {
                AdminTab.LIBRARIES -> pendingLibraryCount
                AdminTab.SUBSCRIPTIONS -> pendingSubPaymentCount
                else -> 0
            }
            if (badgeCount > 0) {
                BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                    Icon(tab.icon, contentDescription = tab.label)
                }
            } else {
                Icon(tab.icon, contentDescription = tab.label)
            }
        }

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Box(modifier = contentMod.fillMaxSize()) {
                when (activeTab) {
                    AdminTab.DASHBOARD -> AdminDashboardTab(
                        users = users,
                        libraries = libraries,
                        admissions = admissions,
                        ownerSubscriptions = ownerSubscriptions,
                        subscriptionPayments = subscriptionPayments,
                        alerts = alerts,
                        nonAdminRecordsCount = nonAdminRecordsCount,
                        busy = busy,
                        onJumpToAllLibraries = {
                            directoryFilter = AdminDirectoryFilter.ALL_LIBRARIES
                            activeTab = AdminTab.LIBRARIES
                        },
                        onJumpToPendingLibraries = {
                            directoryFilter = AdminDirectoryFilter.PENDING_LIBRARIES
                            activeTab = AdminTab.LIBRARIES
                        },
                        onJumpToSubscriptions = { activeTab = AdminTab.SUBSCRIPTIONS },
                        onJumpToStudents = { libraryId ->
                            selectedLibraryFilterId = libraryId
                            directoryFilter = AdminDirectoryFilter.STUDENTS
                            activeTab = AdminTab.LIBRARIES
                        },
                        onJumpToSettings = { activeTab = AdminTab.SETTINGS },
                        onOpenBroadcastDialog = { showBroadcastDialog = true },
                        onFreshResetApp = { viewModel.freshResetAllNonAdminData() },
                        onMarkAlertRead = viewModel::markAlertRead
                    )
                    AdminTab.LIBRARIES -> AdminLibrariesAndDirectoryTab(
                        initialFilter = directoryFilter,
                        initialLibraryFilterId = selectedLibraryFilterId,
                        users = users,
                        libraries = libraries,
                        bankDetails = bankDetails,
                        admissions = admissions,
                        ownerSubscriptions = ownerSubscriptions,
                        busy = busy,
                        onApproveLibrary = viewModel::approveLibrary,
                        onUpdateLibraryStatus = viewModel::updateLibraryStatus,
                        onDeleteLibrary = viewModel::deleteLibrary,
                        onCreateLibraryManually = viewModel::createLibraryManually,
                        onVerifyBankDetails = viewModel::verifyBankDetails,
                        onDeleteBankDetails = viewModel::deleteOwnerBankDetails,
                        onUpdateUserStatus = viewModel::updateUserStatus,
                        onDeleteStudent = viewModel::deleteStudentCompletely
                    )
                    AdminTab.SUBSCRIPTIONS -> AdminSubscriptionsTab(
                        users = users,
                        libraries = libraries,
                        subscriptions = ownerSubscriptions,
                        payments = subscriptionPayments,
                        softwarePlans = softwarePlans,
                        platformConfig = platformConfig,
                        busy = busy,
                        onApprovePayment = viewModel::approveSubscriptionPayment,
                        onRejectPayment = viewModel::rejectSubscriptionPayment,
                        onActivatePlanManually = viewModel::activateOwnerPlanManually,
                        onRemovePlan = viewModel::deleteOwnerSubscription,
                        onSaveSoftwarePlan = viewModel::saveSoftwarePlan,
                        onDeleteSoftwarePlan = viewModel::deleteSoftwarePlan,
                        onSavePlatformConfig = viewModel::savePlatformConfig
                    )
                    AdminTab.SETTINGS -> AdminSettingsTab(
                        config = platformConfig,
                        nonAdminRecordsCount = nonAdminRecordsCount,
                        busy = busy,
                        onSaveConfig = viewModel::savePlatformConfig,
                        onFreshResetApp = { viewModel.freshResetAllNonAdminData() },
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
                    title = { StudySpaceBrandBadge(subtitle = "Admin • ${activeTab.localizedLabel(strings)}") },
                    actions = {
                        TopLanguageButton(
                            currentLanguage = currentLanguage,
                            onClick = { showLanguageDialog = true }
                        )
                        IconButton(
                            onClick = { showBroadcastDialog = true },
                            modifier = Modifier.testTag("admin_top_broadcast_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = "Send Custom Notification"
                            )
                        }
                        TopNotificationBellButton(
                            unreadCount = alerts.count { !it.read },
                            onClick = { showNotificationsTray = true }
                        )
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AdminTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { tabIcon(tab) },
                                label = { Text(tab.localizedLabel(strings)) },
                                modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}")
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
                        AdminTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = { tabIcon(tab) },
                                label = { Text(tab.localizedLabel(strings)) },
                                modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}")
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

    if (showLanguageDialog) {
        LanguageSwitcherDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { chosen ->
                AppLanguageManager.selectLanguage(context, chosen, markInitialSelected = true)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showNotificationsTray) {
        val mapped = remember(alerts) {
            alerts.map { a ->
                AppNotification(
                    id = a.id,
                    title = a.title,
                    message = a.message,
                    category = a.category,
                    read = a.read,
                    relatedEntityId = a.relatedEntityId,
                    createdAt = a.createdAt
                )
            }
        }
        NotificationTrayDialog(
            notifications = mapped,
            onMarkRead = viewModel::markAlertRead,
            onDismiss = { showNotificationsTray = false }
        )
    }

    if (showBroadcastDialog) {
        AdminBroadcastNotificationDialog(
            users = users,
            libraries = libraries,
            busy = busy,
            onDismiss = { showBroadcastDialog = false },
            onSendBroadcast = { audience, specificOwnerId, title, message ->
                viewModel.sendCustomBroadcastNotification(
                    audience = audience,
                    specificOwnerId = specificOwnerId,
                    title = title,
                    message = message,
                    onDone = { showBroadcastDialog = false }
                )
            }
        )
    }
}

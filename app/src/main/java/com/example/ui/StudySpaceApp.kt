package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.UserRole
import com.example.data.remote.AdminRepository
import com.example.data.remote.AdmissionFinanceRepository
import com.example.data.remote.LibraryChatRepository
import com.example.data.remote.LibraryRepository
import com.example.data.remote.OwnerExpenseRepository
import com.example.data.remote.StudyPrepAiRepository
import com.example.data.remote.StudySpaceAuthHelper
import com.example.data.remote.StudySpaceAuthHelper.authStateFlow
import com.example.data.remote.SubscriptionRepository
import com.example.data.remote.UserRepository
import com.example.ui.admin.AdminPanelScreen
import com.example.ui.auth.AccountStatusGateScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.LegalConsentDialog
import com.example.ui.auth.LegalConsentPreferences
import com.example.ui.auth.RoleOnboardingScreen
import com.example.ui.auth.SplashScreen
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NotificationPermissionRequester
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.InitialLanguageSelectionScreen
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.demo.PlayConsoleDemoOwnerScreen
import com.example.ui.demo.PlayConsoleDemoStudentScreen
import com.example.ui.demo.PlayDemoRole
import com.example.ui.owner.OwnerPanelScreen
import com.example.ui.student.StudentPanelScreen
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.OwnerViewModel
import com.example.ui.viewmodel.StudentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun StudySpaceApp() {
    val context = LocalContext.current
    remember(context) {
        AppLanguageManager.init(context)
        true
    }
    val currentLanguage by AppLanguageManager.currentLanguage.collectAsStateWithLifecycle()
    val hasSelectedInitialLanguage by AppLanguageManager.hasSelectedInitialLanguage.collectAsStateWithLifecycle()
    val appStrings = remember(currentLanguage) { AppStrings.forLanguage(currentLanguage) }

    var showSplash by remember { mutableStateOf(true) }
    var legalAccepted by remember { mutableStateOf(LegalConsentPreferences.hasAccepted(context)) }

    CompositionLocalProvider(
        LocalAppLanguage provides currentLanguage,
        LocalAppStrings provides appStrings
    ) {
        if (showSplash) {
            SplashScreen(onFinished = { showSplash = false })
            return@CompositionLocalProvider
        }

        if (!hasSelectedInitialLanguage) {
            InitialLanguageSelectionScreen(
                initialLanguage = currentLanguage,
                onContinue = { chosen ->
                    AppLanguageManager.selectLanguage(
                        context = context,
                        language = chosen,
                        markInitialSelected = true
                    )
                }
            )
            return@CompositionLocalProvider
        }

        val auth = Firebase.auth
        val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
        var activeDemoRoleName by rememberSaveable { mutableStateOf<String?>(null) }

        val user = currentUser
        if (user == null && activeDemoRoleName != null) {
            when (activeDemoRoleName) {
                PlayDemoRole.OWNER.name -> PlayConsoleDemoOwnerScreen(
                    onSignOut = { activeDemoRoleName = null }
                )
                else -> PlayConsoleDemoStudentScreen(
                    onSignOut = { activeDemoRoleName = null }
                )
            }
        } else if (user == null) {
            AuthScreen(
                onAuthSuccess = {
                    legalAccepted = LegalConsentPreferences.hasAccepted(context)
                },
                onDemoLogin = { role ->
                    legalAccepted = true
                    activeDemoRoleName = role.name
                }
            )
        } else if (!legalAccepted) {
            // Already signed-in user who hasn't accepted Privacy Policy & Terms yet
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center
            ) {
                LegalConsentDialog(
                    dismissible = false,
                    onDismiss = {},
                    onAccepted = {
                        LegalConsentPreferences.markAccepted(context)
                        legalAccepted = true
                    }
                )
            }
        } else {
            key(user.uid) {
                AuthenticatedStudySpaceSession(user = user)
            }
        }
    }
}

@Composable
private fun AuthenticatedStudySpaceSession(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SessionViewModel(
                    userRepository = UserRepository(db),
                    currentUserId = user.uid
                )
            }
        }
    )

    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val actionInProgress by sessionViewModel.actionInProgress.collectAsStateWithLifecycle()
    val actionMessage by sessionViewModel.actionMessage.collectAsStateWithLifecycle()
    val actionError by sessionViewModel.actionError.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        StudySpaceAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    NotificationPermissionRequester()

    when (val state = sessionState) {
        SessionUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = LocalAppStrings.current.loadingApp,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        SessionUiState.NeedsOnboarding -> {
            RoleOnboardingScreen(
                prefillName = user.displayName.orEmpty(),
                prefillEmail = user.email.orEmpty(),
                isSubmitting = actionInProgress,
                errorMessage = actionError,
                onRegisterStudent = sessionViewModel::registerStudent,
                onRegisterOwner = sessionViewModel::registerOwner,
                onSignOut = performSignOut
            )
        }

        is SessionUiState.PendingOwnerApproval -> {
            AccountStatusGateScreen(
                profile = state.profile,
                onSignOut = performSignOut
            )
        }

        is SessionUiState.Restricted -> {
            AccountStatusGateScreen(
                profile = state.profile,
                onSignOut = performSignOut
            )
        }

        is SessionUiState.Active -> {
            val profile = state.profile
            when (profile.parsedRole) {
                UserRole.STUDENT -> {
                    val studentViewModel: StudentViewModel = viewModel(
                        key = "student_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                StudentViewModel(
                                    libraryRepository = LibraryRepository(db),
                                    financeRepository = AdmissionFinanceRepository(db),
                                    studyPrepAiRepository = StudyPrepAiRepository(db),
                                    chatRepository = LibraryChatRepository(db),
                                    studentUid = user.uid
                                )
                            }
                        }
                    )
                    StudentPanelScreen(
                        profile = profile,
                        viewModel = studentViewModel,
                        profileSaving = actionInProgress,
                        sessionMessage = actionMessage,
                        sessionError = actionError,
                        onClearSessionFeedback = sessionViewModel::clearFeedback,
                        onUpdateProfile = { name, mobile, email, stateName, dist, city, pin, dob, gender ->
                            sessionViewModel.updateProfile(name, mobile, email, stateName, dist, city, pin, dob, gender)
                        },
                        onLinkReferredLibrary = sessionViewModel::linkReferredLibraryIfNeeded,
                        onSwitchLibrary = sessionViewModel::switchStudentLibrary,
                        onSignOut = performSignOut
                    )
                }

                UserRole.OWNER -> {
                    val ownerViewModel: OwnerViewModel = viewModel(
                        key = "owner_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                OwnerViewModel(
                                    libraryRepository = LibraryRepository(db),
                                    financeRepository = AdmissionFinanceRepository(db),
                                    subscriptionRepository = SubscriptionRepository(db),
                                    chatRepository = LibraryChatRepository(db),
                                    expenseRepository = OwnerExpenseRepository(db),
                                    studyPrepAiRepository = StudyPrepAiRepository(db),
                                    ownerUid = user.uid
                                )
                            }
                        }
                    )
                    OwnerPanelScreen(
                        profile = profile,
                        viewModel = ownerViewModel,
                        profileSaving = actionInProgress,
                        sessionMessage = actionMessage,
                        sessionError = actionError,
                        onClearSessionFeedback = sessionViewModel::clearFeedback,
                        onUpdateProfile = { name, mobile, email, stateName, dist, city, pin ->
                            sessionViewModel.updateProfile(name, mobile, email, stateName, dist, city, pin, profile.dateOfBirth)
                        },
                        onSignOut = performSignOut
                    )
                }

                UserRole.ADMIN -> {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "admin_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                AdminViewModel(
                                    adminRepository = AdminRepository(db),
                                    libraryRepository = LibraryRepository(db),
                                    financeRepository = AdmissionFinanceRepository(db),
                                    subscriptionRepository = SubscriptionRepository(db)
                                )
                            }
                        }
                    )
                    AdminPanelScreen(
                        viewModel = adminViewModel,
                        onSignOut = performSignOut
                    )
                }
            }
        }

        is SessionUiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ErrorBanner(message = state.message)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Check your internet connection or sign out and sign in again.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = performSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

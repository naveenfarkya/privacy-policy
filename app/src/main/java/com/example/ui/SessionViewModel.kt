package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountStatus
import com.example.data.model.Admission
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.OwnerRegistrationInput
import com.example.data.remote.StudentRegistrationInput
import com.example.data.remote.UserRepository
import com.example.domain.ReferralWalletHelper
import com.example.data.remote.unwrapFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface SessionUiState {
    data object Loading : SessionUiState
    data object NeedsOnboarding : SessionUiState
    data class Active(val profile: UserProfile) : SessionUiState
    data class PendingOwnerApproval(val profile: UserProfile) : SessionUiState
    data class Restricted(val profile: UserProfile) : SessionUiState
    data class Error(val message: String) : SessionUiState
}

class SessionViewModel(
    private val userRepository: UserRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _sessionState = MutableStateFlow<SessionUiState>(SessionUiState.Loading)
    val sessionState: StateFlow<SessionUiState> = _sessionState.asStateFlow()

    private val _actionInProgress = MutableStateFlow(false)
    val actionInProgress: StateFlow<Boolean> = _actionInProgress.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    init {
        initializeSession()
    }

    private fun initializeSession() {
        viewModelScope.launch {
            _sessionState.value = SessionUiState.Loading
            val isAdmin = userRepository.checkAdminAccess(currentUserId)
            if (isAdmin) {
                val bootstrapResult = userRepository.bootstrapAdminIfNeeded()
                if (bootstrapResult.isFailure) {
                    _sessionState.value = SessionUiState.Error(
                        bootstrapResult.exceptionOrNull()?.localizedMessage
                            ?: "Unable to initialize Admin workspace."
                    )
                    return@launch
                }
            } else {
                // If a Library Owner already registered this student by Email, auto-create & link account directly
                val autoLinked = userRepository.autoLoginClaimableStudentIfPresent()
                if (autoLinked) {
                    _actionMessage.value = "Welcome! Your Library Owner already added your seat — logged in directly."
                }
            }

            userRepository.observeUserProfile(currentUserId)
                .catch { error ->
                    val root = error.unwrapFirestoreError()
                    if (root === error && error is CancellationException) throw error
                    Log.w("SessionVM", "Error observing user profile", root)
                    _sessionState.value = SessionUiState.Error(
                        root.message ?: "Failed to load your StudySpace profile."
                    )
                }
                .collect { profile ->
                    _sessionState.value = when {
                        profile == null -> SessionUiState.NeedsOnboarding
                        profile.parsedRole == UserRole.ADMIN -> SessionUiState.Active(profile)
                        profile.parsedStatus == AccountStatus.ACTIVE -> SessionUiState.Active(profile)
                        profile.parsedRole == UserRole.OWNER &&
                            profile.parsedStatus == AccountStatus.PENDING_APPROVAL ->
                            SessionUiState.PendingOwnerApproval(profile)
                        else -> SessionUiState.Restricted(profile)
                    }
                }
        }
    }

    fun registerStudent(input: StudentRegistrationInput) {
        viewModelScope.launch {
            _actionInProgress.value = true
            _actionError.value = null
            val result = userRepository.registerStudent(input)
            _actionInProgress.value = false
            result.onFailure {
                _actionError.value = it.localizedMessage ?: "Registration failed. Please check your details."
            }.onSuccess {
                _actionMessage.value = "Welcome to StudySpace! Your Student account is ready."
            }
        }
    }

    fun registerOwner(input: OwnerRegistrationInput) {
        viewModelScope.launch {
            _actionInProgress.value = true
            _actionError.value = null
            val result = userRepository.registerOwnerWithLibrary(input)
            _actionInProgress.value = false
            result.onFailure {
                _actionError.value = it.localizedMessage ?: "Owner registration failed. Please check your details."
            }.onSuccess {
                _actionMessage.value = "Library submitted for Admin approval!"
            }
        }
    }

    fun updateProfile(
        fullName: String,
        mobileNumber: String,
        email: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        dateOfBirth: String = "",
        gender: String = ""
    ) {
        viewModelScope.launch {
            _actionInProgress.value = true
            _actionError.value = null
            val result = userRepository.updateProfile(
                fullName, mobileNumber, email, state, district, city, pincode, dateOfBirth, gender
            )
            _actionInProgress.value = false
            result.onFailure {
                _actionError.value = it.localizedMessage ?: "Could not update profile."
            }.onSuccess {
                _actionMessage.value = "Profile updated successfully."
            }
        }
    }

    fun linkReferredLibraryIfNeeded(libraryId: String) {
        if (libraryId.isBlank()) return
        viewModelScope.launch {
            userRepository.linkReferredLibraryIdIfNeeded(libraryId)
        }
    }

    fun switchStudentLibrary(
        admissions: List<Admission>,
        onSwitched: () -> Unit = {}
    ) {
        val eligibility = ReferralWalletHelper.evaluateLibrarySwitchEligibility(admissions)
        if (!eligibility.canSwitch) {
            _actionError.value = "You cannot switch libraries while your plan at ${eligibility.activeLibraryName} is active. Wait until your current plan expires."
            return
        }
        viewModelScope.launch {
            _actionInProgress.value = true
            _actionError.value = null
            val result = userRepository.switchStudentLibrary()
            _actionInProgress.value = false
            result.onSuccess {
                _actionMessage.value = "Library switched! Your Referral Wallet has been reset to 0 Points. Choose a new library and pay cash at the counter to activate."
                onSwitched()
            }.onFailure {
                _actionError.value = it.localizedMessage ?: "Could not switch library right now."
            }
        }
    }

    fun clearFeedback() {
        _actionMessage.value = null
        _actionError.value = null
    }
}

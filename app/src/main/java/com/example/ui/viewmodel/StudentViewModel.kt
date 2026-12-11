package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Admission
import com.example.data.model.AppNotification
import com.example.data.model.ChatTopicType
import com.example.data.model.ExamQuizQuestion
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.LibraryPlan
import com.example.data.model.LibraryReview
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformConfig
import com.example.data.model.StudentStudyGoal
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.AdmissionFinanceRepository
import com.example.data.remote.LibraryChatRepository
import com.example.data.remote.LibraryRepository
import com.example.data.remote.StudyAiMessage
import com.example.data.remote.StudyPrepAiRepository
import com.example.data.remote.ValidatedReferralResult
import com.example.data.remote.unwrapFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryFilterState(
    val state: String = "",
    val district: String = "",
    val city: String = "",
    val pincode: String = "",
    val query: String = ""
)

class StudentViewModel(
    private val libraryRepository: LibraryRepository,
    private val financeRepository: AdmissionFinanceRepository,
    private val studyPrepAiRepository: StudyPrepAiRepository,
    private val chatRepository: LibraryChatRepository,
    private val studentUid: String
) : ViewModel() {

    private val _filter = MutableStateFlow(LibraryFilterState())
    val filter: StateFlow<LibraryFilterState> = _filter.asStateFlow()

    val allApprovedLibraries: StateFlow<List<Library>> = libraryRepository.observeApprovedLibraries()
        .catch { handleFlowError("libraries", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredLibraries: StateFlow<List<Library>> = combine(allApprovedLibraries, _filter) { libs, f ->
        libs.filter { lib ->
            (f.state.isBlank() || lib.state.equals(f.state.trim(), ignoreCase = true)) &&
                (f.district.isBlank() || lib.district.contains(f.district.trim(), ignoreCase = true)) &&
                (f.city.isBlank() || lib.city.contains(f.city.trim(), ignoreCase = true)) &&
                (f.pincode.isBlank() || lib.pincode.startsWith(f.pincode.trim())) &&
                (f.query.isBlank() ||
                    lib.libraryName.contains(f.query.trim(), ignoreCase = true) ||
                    lib.completeAddress.contains(f.query.trim(), ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val admissions: StateFlow<List<Admission>> = financeRepository.observeStudentAdmissions(studentUid)
        .catch { handleFlowError("admissions", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val referredFriendsAdmissions: StateFlow<List<Admission>> =
        financeRepository.observeReferredAdmissionsByStudent(studentUid)
            .catch { handleFlowError("referredFriends", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = financeRepository.observeStudentPayments(studentUid)
        .catch { handleFlowError("payments", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = financeRepository.observeNotifications(studentUid)
        .catch { handleFlowError("notifications", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformConfig: StateFlow<PlatformConfig> = financeRepository.observePlatformConfig()
        .catch { handleFlowError("platformConfig", it); emit(PlatformConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val chatThreads: StateFlow<List<LibraryChatThread>> = chatRepository.observeStudentThreads(studentUid)
        .catch { handleFlowError("chatThreads", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeChatMessages = MutableStateFlow<List<LibraryChatMessage>>(emptyList())
    val activeChatMessages: StateFlow<List<LibraryChatMessage>> = _activeChatMessages.asStateFlow()
    private var chatMessagesJob: Job? = null

    val studyGoal: StateFlow<StudentStudyGoal> = studyPrepAiRepository.observeStudyGoal(studentUid)
        .catch {
            handleFlowError("studyGoal", it)
            emit(StudentStudyGoal(userId = studentUid, todayDateKey = studyPrepAiRepository.todayKey()))
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            StudentStudyGoal(userId = studentUid, todayDateKey = studyPrepAiRepository.todayKey())
        )

    private val _selectedLibraryPlans = MutableStateFlow<List<LibraryPlan>>(emptyList())
    val selectedLibraryPlans: StateFlow<List<LibraryPlan>> = _selectedLibraryPlans.asStateFlow()
    private var plansJob: Job? = null

    private val _selectedLibraryReviews = MutableStateFlow<List<LibraryReview>>(emptyList())
    val selectedLibraryReviews: StateFlow<List<LibraryReview>> = _selectedLibraryReviews.asStateFlow()
    private var reviewsJob: Job? = null

    private val _selectedLibrarySeatSlots = MutableStateFlow<List<LibrarySeatSlot>>(emptyList())
    val selectedLibrarySeatSlots: StateFlow<List<LibrarySeatSlot>> = _selectedLibrarySeatSlots.asStateFlow()
    private var seatSlotsJob: Job? = null

    private val _quizState = MutableStateFlow<UiState<List<ExamQuizQuestion>>?>(null)
    val quizState: StateFlow<UiState<List<ExamQuizQuestion>>?> = _quizState.asStateFlow()
    private var quizJob: Job? = null

    private val _aiMessages = MutableStateFlow<List<StudyAiMessage>>(emptyList())
    val aiMessages: StateFlow<List<StudyAiMessage>> = _aiMessages.asStateFlow()

    private val _aiStreamingReply = MutableStateFlow<String?>(null)
    val aiStreamingReply: StateFlow<String?> = _aiStreamingReply.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()
    private var aiChatJob: Job? = null

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var lastSyncedProfileKey: String = ""

    init {
        viewModelScope.launch {
            financeRepository.pruneExpiredNotifications(studentUid)
        }
        viewModelScope.launch {
            admissions.collect { list ->
                if (list.isNotEmpty()) {
                    financeRepository.syncStudentFeeReminders(studentUid, list)
                }
            }
        }
    }

    fun syncStudentSession(profile: UserProfile) {
        val key = "${profile.uid}|${profile.mobileNumber}|${profile.email}|${profile.dateOfBirth}"
        if (key == lastSyncedProfileKey) return
        lastSyncedProfileKey = key
        viewModelScope.launch {
            val claimed = financeRepository.claimWalkInAdmissionsForStudent(profile)
            if (claimed > 0) {
                _feedback.value = "Your library seat added by your Library Owner is now linked to your account!"
            }
            financeRepository.syncStudentBirthdayNotification(profile)
        }
    }

    fun updateFilter(transform: (LibraryFilterState) -> LibraryFilterState) {
        _filter.value = transform(_filter.value)
    }

    fun resetFilters() {
        _filter.value = LibraryFilterState()
    }

    fun observePlansForLibrary(libraryId: String) {
        plansJob?.cancel()
        reviewsJob?.cancel()
        seatSlotsJob?.cancel()
        _selectedLibraryPlans.value = emptyList()
        _selectedLibraryReviews.value = emptyList()
        _selectedLibrarySeatSlots.value = emptyList()
        if (libraryId.isBlank()) return
        plansJob = viewModelScope.launch {
            libraryRepository.observeAvailablePlans(libraryId)
                .catch { handleFlowError("plans", it); emit(emptyList()) }
                .collect { _selectedLibraryPlans.value = it }
        }
        reviewsJob = viewModelScope.launch {
            libraryRepository.observeLibraryReviews(libraryId)
                .catch { handleFlowError("reviews", it); emit(emptyList()) }
                .collect { _selectedLibraryReviews.value = it }
        }
        seatSlotsJob = viewModelScope.launch {
            libraryRepository.observeLibrarySeatSlots(libraryId)
                .catch { handleFlowError("seatSlots", it); emit(emptyList()) }
                .collect { _selectedLibrarySeatSlots.value = it }
        }
    }

    fun lookupStudentReferralCode(
        rawCode: String,
        onResult: (Result<ValidatedReferralResult>) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = financeRepository.lookupStudentReferralCode(rawCode, studentUid)
            _busy.value = false
            onResult(res)
        }
    }

    fun submitLibraryReview(
        libraryId: String,
        studentName: String,
        rating: Int,
        comment: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.submitLibraryReview(
                libraryId = libraryId,
                studentName = studentName,
                rating = rating,
                comment = comment
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Thank you! Your $rating★ library rating has been saved."
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not save your rating."
            }
        }
    }

    fun submitCashOnCounterAdmission(
        student: UserProfile,
        library: Library,
        plan: LibraryPlan,
        selectedSeatNumber: Long = 0L,
        validatedReferral: ValidatedReferralResult? = null,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.submitCashOnCounterAdmission(
                student = student,
                library = library,
                plan = plan,
                selectedSeatNumber = selectedSeatNumber,
                validatedReferral = validatedReferral
            )
            _busy.value = false
            res.onSuccess {
                val seatNote = if (selectedSeatNumber > 0L) " (Seat S$selectedSeatNumber)" else ""
                _feedback.value = "Admission request sent$seatNote! Pay cash at ${library.libraryName} counter to activate your seat."
                onSubmitted()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not submit admission request."
            }
        }
    }

    fun redeemWalletForOneMonth(
        student: UserProfile,
        library: Library,
        onRedeemed: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.redeemWalletPointsForOneMonth(
                student = student,
                library = library,
                existingAdmissions = admissions.value
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "1 Month Free Plan activated using your Referral Wallet Points at ${library.libraryName}!"
                onRedeemed()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not redeem Referral Wallet points."
            }
        }
    }

    fun updateStudyGoalConfig(
        targetExam: String,
        selectedSubject: String,
        language: String,
        dailyGoalMinutes: Long,
        dailyQuizTarget: Long
    ) {
        viewModelScope.launch {
            val current = studyGoal.value
            val updated = current.copy(
                userId = studentUid,
                targetExam = targetExam.trim().ifBlank { current.targetExam },
                selectedSubject = selectedSubject.trim().ifBlank { current.selectedSubject },
                language = if (language == "Hindi") "Hindi" else "English",
                dailyGoalMinutes = dailyGoalMinutes.coerceIn(15L, 1440L),
                dailyQuizTarget = dailyQuizTarget.coerceIn(5L, 500L),
                todayDateKey = studyPrepAiRepository.todayKey()
            )
            studyPrepAiRepository.saveStudyGoal(updated)
                .onSuccess { _feedback.value = "Daily study goal saved!" }
                .onFailure { _error.value = it.localizedMessage ?: "Could not save study goal." }
        }
    }

    fun logStudyMinutes(minutesToAdd: Long) {
        if (minutesToAdd <= 0L) return
        viewModelScope.launch {
            val current = studyGoal.value
            val today = studyPrepAiRepository.todayKey()
            val baseMinutes = if (current.todayDateKey == today) current.todayStudiedMinutes else 0L
            val updated = current.copy(
                userId = studentUid,
                todayDateKey = today,
                todayStudiedMinutes = (baseMinutes + minutesToAdd).coerceAtMost(1440L)
            )
            studyPrepAiRepository.saveStudyGoal(updated)
                .onSuccess { _feedback.value = "Added $minutesToAdd min to today's study progress!" }
                .onFailure { _error.value = it.localizedMessage ?: "Could not log study time." }
        }
    }

    fun startExamQuiz(
        targetExam: String,
        subject: String,
        language: String
    ) {
        quizJob?.cancel()
        val cleanExam = targetExam.trim().ifBlank { "MP Police" }
        val cleanSubject = subject.trim().ifBlank { "General Knowledge" }
        val cleanLang = if (language == "Hindi") "Hindi" else "English"

        quizJob = viewModelScope.launch {
            _quizState.value = UiState.Loading
            // Persist exam/subject/language selection in the background so Firestore never delays quiz loading
            val current = studyGoal.value
            if (current.targetExam != cleanExam ||
                current.selectedSubject != cleanSubject ||
                current.language != cleanLang
            ) {
                viewModelScope.launch {
                    studyPrepAiRepository.saveStudyGoal(
                        current.copy(
                            userId = studentUid,
                            targetExam = cleanExam,
                            selectedSubject = cleanSubject,
                            language = cleanLang,
                            todayDateKey = studyPrepAiRepository.todayKey()
                        )
                    )
                }
            }

            val result = studyPrepAiRepository.generateExamQuiz(
                targetExam = cleanExam,
                subject = cleanSubject,
                language = cleanLang,
                questionCount = 5
            )
            result.onSuccess { questions ->
                _quizState.value = UiState.Success(questions)
            }.onFailure { err ->
                _quizState.value = UiState.Error(
                    err.localizedMessage ?: "Could not load quiz questions. Please check internet and retry."
                )
            }
        }
    }

    fun recordQuizCompletion(questionsCount: Int, correctCount: Int) {
        if (questionsCount <= 0) return
        viewModelScope.launch {
            val current = studyGoal.value
            val today = studyPrepAiRepository.todayKey()
            val baseTodayQ = if (current.todayDateKey == today) current.todayQuizzesCompleted else 0L
            val baseTodayCorrect = if (current.todayDateKey == today) current.todayCorrectAnswers else 0L
            val safeCorrect = correctCount.coerceIn(0, questionsCount).toLong()
            val updated = current.copy(
                userId = studentUid,
                todayDateKey = today,
                todayQuizzesCompleted = baseTodayQ + questionsCount.toLong(),
                todayCorrectAnswers = baseTodayCorrect + safeCorrect,
                totalQuizzesAttempted = current.totalQuizzesAttempted + questionsCount.toLong(),
                totalCorrectAnswers = current.totalCorrectAnswers + safeCorrect
            )
            studyPrepAiRepository.saveStudyGoal(updated)
                .onSuccess { _feedback.value = "Quiz score ($correctCount/$questionsCount) saved to your daily progress!" }
                .onFailure { _error.value = it.localizedMessage ?: "Could not save quiz score." }
        }
    }

    fun clearQuiz() {
        quizJob?.cancel()
        _quizState.value = null
    }

    fun askStudyAi(question: String) {
        val clean = question.trim()
        if (clean.isBlank() || _aiLoading.value) return

        val previousHistory = _aiMessages.value
        val userMsg = StudyAiMessage(
            id = "u_${System.currentTimeMillis()}_${previousHistory.size}",
            isUser = true,
            text = clean
        )
        _aiMessages.value = previousHistory + userMsg
        _aiError.value = null
        _aiStreamingReply.value = null
        _aiLoading.value = true

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            val result = studyPrepAiRepository.askStudyAssistant(
                history = previousHistory,
                question = clean,
                targetExamHint = studyGoal.value.targetExam,
                onPartialUpdate = { streamedText ->
                    _aiStreamingReply.value = streamedText
                }
            )
            _aiLoading.value = false
            _aiStreamingReply.value = null
            result.onSuccess { reply ->
                val aiMsg = StudyAiMessage(
                    id = "a_${System.currentTimeMillis()}_${_aiMessages.value.size}",
                    isUser = false,
                    text = reply
                )
                _aiMessages.value = _aiMessages.value + aiMsg
            }.onFailure { err ->
                _aiError.value = err.localizedMessage ?: "Could not fetch AI answer. Please try again."
            }
        }
    }

    fun clearStudyAiChat() {
        aiChatJob?.cancel()
        _aiLoading.value = false
        _aiStreamingReply.value = null
        _aiError.value = null
        _aiMessages.value = emptyList()
    }

    fun dismissStudyAiError() {
        _aiError.value = null
    }

    fun observeChatMessages(threadId: String) {
        chatMessagesJob?.cancel()
        _activeChatMessages.value = emptyList()
        if (threadId.isBlank()) return
        chatMessagesJob = viewModelScope.launch {
            chatRepository.observeMessages(threadId)
                .catch { handleFlowError("chatMessages", it); emit(emptyList()) }
                .collect { _activeChatMessages.value = it }
        }
    }

    fun markChatThreadRead(thread: LibraryChatThread) {
        viewModelScope.launch { chatRepository.markThreadRead(thread, isOwner = false) }
    }

    fun createLibraryChatThread(
        student: UserProfile,
        library: Library,
        topicType: ChatTopicType,
        subject: String,
        firstMessage: String,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = chatRepository.createThreadAndFirstMessage(
                student = student,
                library = library,
                topicType = topicType,
                subject = subject,
                firstMessage = firstMessage
            )
            _busy.value = false
            res.onSuccess { threadId ->
                _feedback.value = "${topicType.label} sent to ${library.libraryName}!"
                onCreated(threadId)
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not start chat with library."
            }
        }
    }

    fun sendStudentChatMessage(
        thread: LibraryChatThread,
        studentName: String,
        text: String,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = chatRepository.sendMessage(
                thread = thread,
                senderName = studentName,
                senderRole = UserRole.STUDENT,
                rawText = text
            )
            _busy.value = false
            res.onSuccess { onSent() }
                .onFailure { _error.value = it.localizedMessage ?: "Could not send message." }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            financeRepository.markNotificationRead(studentUid, notificationId)
        }
    }

    fun clearFeedback() {
        _feedback.value = null
        _error.value = null
    }

    private fun handleFlowError(tag: String, error: Throwable) {
        val root = error.unwrapFirestoreError()
        if (root === error && error is CancellationException) throw error
        Log.w("StudentVM", "Stream error ($tag)", root)
    }
}

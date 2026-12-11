package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Admission
import com.example.data.model.AppNotification
import com.example.data.model.ChatThreadStatus
import com.example.data.model.Library
import com.example.data.model.LibraryChatMessage
import com.example.data.model.LibraryChatThread
import com.example.data.model.LibraryExpense
import com.example.data.model.LibraryExpenseCategory
import com.example.data.model.LibraryPlan
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.OwnerSubscription
import com.example.data.model.PlatformConfig
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.UserRole
import com.example.data.remote.AdmissionFinanceRepository
import com.example.data.remote.LibraryChatRepository
import com.example.data.remote.LibraryRepository
import com.example.data.remote.OwnerExpenseRepository
import com.example.data.remote.StudyAiMessage
import com.example.data.remote.StudyPrepAiRepository
import com.example.data.remote.SubscriptionRepository
import com.example.data.remote.unwrapFirestoreError
import com.example.domain.MonthlyProfitSummary
import com.example.domain.OwnerFinanceCalculator
import com.example.domain.ResolvedOwnerPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerViewModel(
    private val libraryRepository: LibraryRepository,
    private val financeRepository: AdmissionFinanceRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val chatRepository: LibraryChatRepository,
    private val expenseRepository: OwnerExpenseRepository,
    private val studyPrepAiRepository: StudyPrepAiRepository,
    private val ownerUid: String
) : ViewModel() {

    private val _subscriptionLoaded = MutableStateFlow(false)
    val subscriptionLoaded: StateFlow<Boolean> = _subscriptionLoaded.asStateFlow()

    val libraries: StateFlow<List<Library>> = libraryRepository.observeOwnerLibraries(ownerUid)
        .catch { handleFlowError("libraries", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val primaryLibrary: StateFlow<Library?> = libraries
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val plans: StateFlow<List<LibraryPlan>> = primaryLibrary
        .flatMapLatest { lib ->
            if (lib == null) flowOf(emptyList())
            else libraryRepository.observeOwnerPlans(lib.id, ownerUid)
                .catch { handleFlowError("plans", it); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val seatSlots: StateFlow<List<LibrarySeatSlot>> = primaryLibrary
        .flatMapLatest { lib ->
            if (lib == null) flowOf(emptyList())
            else libraryRepository.observeLibrarySeatSlots(lib.id)
                .catch { handleFlowError("seatSlots", it); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val admissions: StateFlow<List<Admission>> = financeRepository.observeOwnerAdmissions(ownerUid)
        .catch { handleFlowError("admissions", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscription: StateFlow<OwnerSubscription?> = subscriptionRepository.observeOwnerSubscription(ownerUid)
        .onEach { _subscriptionLoaded.value = true }
        .catch { handleFlowError("subscription", it); _subscriptionLoaded.value = true; emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val subscriptionPayments: StateFlow<List<SubscriptionPayment>> =
        subscriptionRepository.observeOwnerSubscriptionPayments(ownerUid)
            .catch { handleFlowError("subscriptionPayments", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformConfig: StateFlow<PlatformConfig> = financeRepository.observePlatformConfig()
        .catch { handleFlowError("platformConfig", it); emit(PlatformConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val softwarePlans: StateFlow<List<SoftwarePlan>> = subscriptionRepository.observeSoftwarePlans()
        .catch { handleFlowError("softwarePlans", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = financeRepository.observeNotifications(ownerUid)
        .catch { handleFlowError("notifications", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatThreads: StateFlow<List<LibraryChatThread>> = chatRepository.observeOwnerThreads(ownerUid)
        .catch { handleFlowError("chatThreads", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val expenses: StateFlow<List<LibraryExpense>> = expenseRepository.observeOwnerExpenses(ownerUid)
        .catch { handleFlowError("expenses", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _growthAiMessages = MutableStateFlow<List<StudyAiMessage>>(emptyList())
    val growthAiMessages: StateFlow<List<StudyAiMessage>> = _growthAiMessages.asStateFlow()

    private val _growthAiStreaming = MutableStateFlow<String?>(null)
    val growthAiStreaming: StateFlow<String?> = _growthAiStreaming.asStateFlow()

    private val _growthAiLoading = MutableStateFlow(false)
    val growthAiLoading: StateFlow<Boolean> = _growthAiLoading.asStateFlow()

    private val _growthAiError = MutableStateFlow<String?>(null)
    val growthAiError: StateFlow<String?> = _growthAiError.asStateFlow()

    private var growthAiJob: Job? = null

    private val _activeChatMessages = MutableStateFlow<List<LibraryChatMessage>>(emptyList())
    val activeChatMessages: StateFlow<List<LibraryChatMessage>> = _activeChatMessages.asStateFlow()
    private var chatMessagesJob: Job? = null

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var trialInitAttempted = false

    init {
        viewModelScope.launch {
            financeRepository.pruneExpiredNotifications(ownerUid)
        }
        viewModelScope.launch {
            subscription.collect { sub ->
                if (sub != null) {
                    subscriptionRepository.syncOwnerSubscriptionReminders(ownerUid, sub)
                }
            }
        }
        viewModelScope.launch {
            admissions.collect { list ->
                if (list.isNotEmpty()) {
                    financeRepository.syncOwnerStudentBirthdayNotifications(ownerUid, list)
                }
            }
        }
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(primaryLibrary, admissions, seatSlots) { lib, list, slots ->
                Triple(lib, list, slots)
            }.collect { (lib, list, slots) ->
                if (lib != null && lib.totalSeats > 0L) {
                    val computedRemaining = com.example.domain.OwnerStudentRosterHelper.calculateRemainingSeats(
                        totalSeats = lib.totalSeats,
                        admissions = list,
                        libraryId = lib.id
                    )
                    if (computedRemaining != lib.availableSeats) {
                        libraryRepository.syncLibraryAvailableSeats(
                            libraryId = lib.id,
                            totalSeats = lib.totalSeats,
                            availableSeats = computedRemaining
                        )
                    }
                    val desiredSlots = com.example.domain.SeatMapHelper.computeDesiredSeatSlots(
                        totalSeats = lib.totalSeats,
                        admissions = list,
                        libraryId = lib.id,
                        ownerId = ownerUid
                    )
                    libraryRepository.syncLibrarySeatSlots(
                        libraryId = lib.id,
                        existingSlots = slots,
                        desiredSlots = desiredSlots
                    )
                }
            }
        }
    }

    fun ensureFreeTrial(ownerName: String, library: Library?) {
        if (trialInitAttempted) return
        trialInitAttempted = true
        viewModelScope.launch {
            subscriptionRepository.ensureFreeTrialInitialized(
                ownerId = ownerUid,
                ownerName = ownerName,
                libraryId = library?.id ?: "",
                libraryName = library?.libraryName ?: ""
            )
        }
    }

    fun submitSubscriptionPayment(
        ownerName: String,
        library: Library?,
        resolvedPlan: ResolvedOwnerPlan,
        utrNumber: String,
        screenshotBase64: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = subscriptionRepository.submitOwnerSubscriptionPayment(
                ownerId = ownerUid,
                ownerName = ownerName,
                libraryId = library?.id ?: "",
                libraryName = library?.libraryName ?: "",
                resolvedPlan = resolvedPlan,
                utrNumber = utrNumber,
                screenshotBase64 = screenshotBase64
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "UTR submitted to Admin! Your panel will go live as soon as Admin approves."
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to submit subscription payment."
            }
        }
    }

    fun submitSubscriptionPayment(
        ownerName: String,
        library: Library?,
        planType: SubscriptionPlanType,
        utrNumber: String,
        screenshotBase64: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = subscriptionRepository.submitOwnerSubscriptionPayment(
                ownerId = ownerUid,
                ownerName = ownerName,
                libraryId = library?.id ?: "",
                libraryName = library?.libraryName ?: "",
                planType = planType,
                utrNumber = utrNumber,
                screenshotBase64 = screenshotBase64
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "UTR submitted to Admin! Your panel will go live as soon as Admin approves."
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to submit subscription payment."
            }
        }
    }

    fun updateAutoRenewPreferences(
        preferredPlanType: SubscriptionPlanType,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            val res = subscriptionRepository.updateAutoRenewPreferences(
                ownerId = ownerUid,
                preferredPlanType = preferredPlanType,
                enabled = enabled
            )
            res.onSuccess {
                _feedback.value = if (enabled) {
                    "Auto-Renew Reminder ON (${preferredPlanType.label}). Popup will remind you before expiry."
                } else {
                    "Auto-Renew Reminder paused."
                }
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not save renewal preference."
            }
        }
    }

    fun addWalkInStudent(
        library: Library,
        studentName: String,
        studentMobile: String,
        studentEmail: String = "",
        studentDob: String = "",
        studentGender: String = com.example.data.model.StudentGender.MALE.name,
        seatNumber: Long = 0L,
        planName: String,
        planId: String,
        durationType: String,
        durationDays: Long,
        feeAmount: Long,
        cashPaidNow: Boolean,
        note: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.ownerAddWalkInStudent(
                library = library,
                studentName = studentName,
                studentMobile = studentMobile,
                studentEmail = studentEmail,
                studentDob = studentDob,
                studentGender = studentGender,
                seatNumber = seatNumber,
                planName = planName,
                planId = planId,
                durationType = durationType,
                durationDays = durationDays,
                feeAmount = feeAmount,
                cashPaidNow = cashPaidNow,
                note = note
            )
            _busy.value = false
            res.onSuccess {
                val seatNote = if (seatNumber > 0L) " (Seat S$seatNumber)" else ""
                _feedback.value = if (cashPaidNow) {
                    "$studentName added$seatNote & seat activated!"
                } else {
                    "$studentName added$seatNote with Cash Due."
                }
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not add student."
            }
        }
    }

    fun updateLibraryReferralProgram(
        libraryId: String,
        enabled: Boolean,
        rewardOffer: String,
        rewardAmountInr: Long
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.updateLibraryReferralProgram(
                libraryId = libraryId,
                enabled = enabled,
                rewardOffer = rewardOffer,
                rewardAmountInr = rewardAmountInr
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = if (enabled) {
                    "Student Referral Offer saved & live for all your students!"
                } else {
                    "Student Referral Program paused."
                }
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not save referral settings."
            }
        }
    }

    fun markReferralRewardGiven(admission: Admission, rewardOfferSummary: String = "") {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.ownerMarkReferralRewardGiven(
                admission = admission,
                rewardOfferSummary = rewardOfferSummary
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Referral reward marked as given to ${admission.referredByStudentName.ifBlank { "referring student" }}!"
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not update referral reward status."
            }
        }
    }

    fun sendBirthdayWishToStudent(admission: Admission) {
        viewModelScope.launch {
            val firstName = admission.studentName.trim().substringBefore(" ").ifBlank { "Student" }
            val res = financeRepository.sendOwnerNotificationToStudent(
                admission = admission,
                title = "Happy Birthday, $firstName!",
                message = "Warm birthday wishes from ${admission.libraryName}! Wishing you great focus and success in your exams.",
                category = "BIRTHDAY_WISH"
            )
            res.onSuccess {
                _feedback.value = if (admission.studentId.startsWith("walkin_")) {
                    "Opening share to wish ${admission.studentName} Happy Birthday!"
                } else {
                    "Birthday wish sent to ${admission.studentName}'s StudySpace app!"
                }
            }
        }
    }

    fun sendFeeReminderToStudent(admission: Admission) {
        viewModelScope.launch {
            val res = financeRepository.sendOwnerNotificationToStudent(
                admission = admission,
                title = "Library Fee Renewal Reminder",
                message = "Hi ${admission.studentName}, please renew your ${admission.planName} (${com.example.domain.AccountingEngine.formatInr(admission.finalPayableAmount)}) at ${admission.libraryName} counter.",
                category = "FEE_REMINDER"
            )
            res.onSuccess {
                _feedback.value = if (admission.studentId.startsWith("walkin_")) {
                    "Opening share to send fee reminder to ${admission.studentName}!"
                } else {
                    "Fee reminder notification sent to ${admission.studentName}!"
                }
            }
        }
    }

    fun collectCashAndActivateStudent(admission: Admission) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.ownerMarkCashPaidAndActivate(admission)
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Cash collected! ${admission.studentName}'s seat is now ACTIVE."
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to activate student."
            }
        }
    }

    fun rejectStudentAdmission(admission: Admission, reason: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.ownerRejectAdmission(admission, reason)
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Request from ${admission.studentName} declined."
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to decline request."
            }
        }
    }

    fun deleteStudentAdmission(admissionId: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.ownerDeleteAdmission(admissionId)
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Student record removed."
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not remove record."
            }
        }
    }

    fun updateLibrary(
        libraryId: String,
        libraryName: String,
        description: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        completeAddress: String,
        contactNumber: String,
        openingTime: String,
        closingTime: String,
        totalSeats: Long,
        availableSeats: Long,
        facilities: List<String>,
        monthlyFee: Long,
        hourlyFee: Long,
        coverPhotoBase64: String,
        galleryPhotosBase64: List<String>,
        active: Boolean
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.updateLibraryProfile(
                libraryId, libraryName, description, state, district, city, pincode,
                completeAddress, contactNumber, openingTime, closingTime, totalSeats,
                availableSeats, facilities, monthlyFee, hourlyFee, coverPhotoBase64,
                galleryPhotosBase64, active
            )
            _busy.value = false
            res.onSuccess { _feedback.value = "Library details & photos updated!" }
                .onFailure { _error.value = it.localizedMessage ?: "Failed to update library." }
        }
    }

    fun updateLibraryPhotos(
        libraryId: String,
        coverPhotoBase64: String,
        galleryPhotosBase64: List<String>,
        successMessage: String = "Library photo uploaded!"
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.updateLibraryPhotos(libraryId, coverPhotoBase64, galleryPhotosBase64)
            _busy.value = false
            res.onSuccess { _feedback.value = successMessage }
                .onFailure { _error.value = it.localizedMessage ?: "Failed to upload photo." }
        }
    }

    fun savePlan(
        libraryId: String,
        existingPlanId: String?,
        planName: String,
        durationType: String,
        durationDays: Long,
        originalPrice: Long,
        discountAmount: Long,
        description: String,
        available: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.savePlan(
                libraryId = libraryId,
                ownerId = ownerUid,
                existingPlanId = existingPlanId,
                planName = planName,
                durationType = durationType,
                durationDays = durationDays,
                originalPrice = originalPrice,
                discountAmount = discountAmount,
                description = description,
                available = available
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = if (existingPlanId == null) "Fee plan added!" else "Fee plan updated!"
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to save plan."
            }
        }
    }

    fun deletePlan(libraryId: String, planId: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = libraryRepository.deletePlan(libraryId, planId)
            _busy.value = false
            res.onSuccess { _feedback.value = "Plan deleted." }
                .onFailure { _error.value = it.localizedMessage ?: "Failed to delete plan." }
        }
    }

    fun sendCustomUpdateToStudents(
        libraryName: String,
        targetStudentAdmissionId: String?,
        title: String,
        message: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = financeRepository.sendOwnerCustomUpdateToStudents(
                libraryName = libraryName,
                admissions = admissions.value,
                targetStudentAdmissionId = targetStudentAdmissionId,
                title = title,
                message = message
            )
            _busy.value = false
            res.onSuccess { count ->
                _feedback.value = "Update sent with notification tone to $count student${if (count == 1) "" else "s"}!"
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not send custom update."
            }
        }
    }

    fun updateLibraryExactGpsLocation(
        libraryId: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        state: String = "",
        district: String = "",
        city: String = "",
        pincode: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = libraryRepository.updateLibraryExactGpsLocation(
                libraryId = libraryId,
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                state = state,
                district = district,
                city = city,
                pincode = pincode
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Exact on-site library GPS location saved! Students can now get turn-by-turn Directions."
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to save library GPS location."
            }
        }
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
        viewModelScope.launch { chatRepository.markThreadRead(thread, isOwner = true) }
    }

    fun sendOwnerChatReply(
        thread: LibraryChatThread,
        ownerName: String,
        text: String,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = chatRepository.sendMessage(
                thread = thread,
                senderName = ownerName,
                senderRole = UserRole.OWNER,
                rawText = text
            )
            _busy.value = false
            res.onSuccess { onSent() }
                .onFailure { _error.value = it.localizedMessage ?: "Could not send reply." }
        }
    }

    fun updateChatThreadStatus(
        thread: LibraryChatThread,
        newStatus: ChatThreadStatus
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = chatRepository.updateThreadStatus(thread, newStatus)
            _busy.value = false
            res.onSuccess {
                _feedback.value = if (newStatus == ChatThreadStatus.RESOLVED) {
                    "Marked as Resolved! Student has been notified."
                } else {
                    "Conversation reopened."
                }
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not update status."
            }
        }
    }

    fun saveExpense(
        libraryId: String,
        existingExpenseId: String?,
        expenseMonth: String,
        category: LibraryExpenseCategory,
        title: String,
        amount: Long,
        note: String,
        recurring: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = expenseRepository.saveExpense(
                ownerId = ownerUid,
                libraryId = libraryId,
                existingExpenseId = existingExpenseId,
                expenseMonth = expenseMonth,
                category = category,
                title = title,
                amount = amount,
                note = note,
                recurring = recurring
            )
            _busy.value = false
            res.onSuccess {
                _feedback.value = if (existingExpenseId == null) "Expense added to monthly ledger!" else "Expense updated!"
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to save expense."
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = expenseRepository.deleteExpense(ownerUid, expenseId)
            _busy.value = false
            res.onSuccess { _feedback.value = "Expense removed." }
                .onFailure { _error.value = it.localizedMessage ?: "Could not delete expense." }
        }
    }

    fun copyRecurringExpensesFromMonth(
        libraryId: String,
        sourceMonth: String,
        targetMonth: String
    ) {
        viewModelScope.launch {
            val all = expenses.value
            val source = all.filter { it.expenseMonth == sourceMonth && it.recurring }
            if (source.isEmpty()) {
                _error.value = "No fixed monthly expenses found in ${OwnerFinanceCalculator.formatMonthLabel(sourceMonth)}."
                return@launch
            }
            val existingTarget = all.filter { it.expenseMonth == targetMonth }
            _busy.value = true
            _error.value = null
            val res = expenseRepository.copyRecurringExpensesToMonth(
                ownerId = ownerUid,
                libraryId = libraryId,
                sourceExpenses = source,
                existingTargetExpenses = existingTarget,
                targetMonth = targetMonth
            )
            _busy.value = false
            res.onSuccess { count ->
                _feedback.value = if (count > 0) {
                    "Copied $count fixed expense${if (count == 1) "" else "s"} to ${OwnerFinanceCalculator.formatMonthLabel(targetMonth)}!"
                } else {
                    "All fixed expenses from ${OwnerFinanceCalculator.formatMonthLabel(sourceMonth)} are already added."
                }
            }.onFailure {
                _error.value = it.localizedMessage ?: "Could not copy previous month expenses."
            }
        }
    }

    fun askGrowthAdvisor(
        question: String,
        library: Library?,
        activeStudents: Long,
        monthlySummary: MonthlyProfitSummary
    ) {
        val clean = question.trim()
        if (clean.isBlank() || _growthAiLoading.value) return
        val priorHistory = _growthAiMessages.value
        val userMsg = StudyAiMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        _growthAiMessages.value = priorHistory + userMsg
        _growthAiStreaming.value = ""
        _growthAiError.value = null
        _growthAiLoading.value = true

        val contextSummary = OwnerFinanceCalculator.buildAiGrowthContext(
            library = library,
            activeStudents = activeStudents,
            monthlySummary = monthlySummary
        )

        growthAiJob?.cancel()
        growthAiJob = viewModelScope.launch {
            val res = studyPrepAiRepository.askLibraryGrowthAdvisor(
                history = priorHistory,
                question = clean,
                libraryContextSummary = contextSummary,
                onPartialUpdate = { partial ->
                    _growthAiStreaming.value = partial
                }
            )
            _growthAiLoading.value = false
            _growthAiStreaming.value = null
            res.onSuccess { reply ->
                val aiMsg = StudyAiMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
                _growthAiMessages.value = _growthAiMessages.value + aiMsg
            }.onFailure { err ->
                _growthAiError.value = err.localizedMessage ?: "Could not get AI growth ideas. Please retry."
            }
        }
    }

    fun clearGrowthAiChat() {
        growthAiJob?.cancel()
        _growthAiMessages.value = emptyList()
        _growthAiStreaming.value = null
        _growthAiLoading.value = false
        _growthAiError.value = null
    }

    fun dismissGrowthAiError() {
        _growthAiError.value = null
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { financeRepository.markNotificationRead(ownerUid, id) }
    }

    fun clearFeedback() {
        _feedback.value = null
        _error.value = null
    }

    private fun handleFlowError(tag: String, error: Throwable) {
        val root = error.unwrapFirestoreError()
        if (root === error && error is CancellationException) throw error
        Log.w("OwnerVM", "Stream error ($tag)", root)
    }
}

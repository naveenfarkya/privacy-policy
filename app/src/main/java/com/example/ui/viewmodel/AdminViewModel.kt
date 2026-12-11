package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountStatus
import com.example.data.model.AdminAlert
import com.example.data.model.Admission
import com.example.data.model.ApprovalStatus
import com.example.data.model.BankVerificationStatus
import com.example.data.model.CashbackStatus
import com.example.data.model.Library
import com.example.data.model.OwnerBankDetails
import com.example.data.model.OwnerMonthlyLedger
import com.example.data.model.OwnerPayout
import com.example.data.model.OwnerSubscription
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformConfig
import com.example.data.model.ReferralRecord
import com.example.data.model.SoftwarePlan
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SubscriptionPlanType
import com.example.data.model.UserProfile
import com.example.data.remote.AdminBroadcastAudience
import com.example.data.remote.AdminRepository
import com.example.data.remote.AdmissionFinanceRepository
import com.example.data.remote.LibraryRepository
import com.example.data.remote.SubscriptionRepository
import com.example.data.remote.unwrapFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val libraryRepository: LibraryRepository,
    private val financeRepository: AdmissionFinanceRepository,
    private val subscriptionRepository: SubscriptionRepository
) : ViewModel() {

    val users: StateFlow<List<UserProfile>> = adminRepository.observeAllUsers()
        .catch { handleFlowError("users", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val libraries: StateFlow<List<Library>> = libraryRepository.observeAllLibrariesForAdmin()
        .catch { handleFlowError("libraries", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bankDetails: StateFlow<List<OwnerBankDetails>> = adminRepository.observeAllBankDetails()
        .catch { handleFlowError("bankDetails", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val admissions: StateFlow<List<Admission>> = adminRepository.observeAllAdmissions()
        .catch { handleFlowError("admissions", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ownerSubscriptions: StateFlow<List<OwnerSubscription>> =
        subscriptionRepository.observeAllOwnerSubscriptions()
            .catch { handleFlowError("ownerSubscriptions", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptionPayments: StateFlow<List<SubscriptionPayment>> =
        subscriptionRepository.observeAllSubscriptionPayments()
            .catch { handleFlowError("subscriptionPayments", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val softwarePlans: StateFlow<List<SoftwarePlan>> =
        subscriptionRepository.observeSoftwarePlans()
            .catch { handleFlowError("softwarePlans", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = adminRepository.observeAllPayments()
        .catch { handleFlowError("payments", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ledgers: StateFlow<List<OwnerMonthlyLedger>> = adminRepository.observeAllLedgers()
        .catch { handleFlowError("ledgers", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payouts: StateFlow<List<OwnerPayout>> = adminRepository.observeAllPayouts()
        .catch { handleFlowError("payouts", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val referrals: StateFlow<List<ReferralRecord>> = adminRepository.observeAllReferrals()
        .catch { handleFlowError("referrals", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformConfig: StateFlow<PlatformConfig> = financeRepository.observePlatformConfig()
        .catch { handleFlowError("config", it); emit(PlatformConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val alerts: StateFlow<List<AdminAlert>> = financeRepository.observeAdminAlerts()
        .catch { handleFlowError("alerts", it); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            financeRepository.pruneExpiredAdminAlerts()
        }
    }

    fun approveSubscriptionPayment(payment: SubscriptionPayment, note: String) {
        runAction("Approved! ${payment.libraryName.ifBlank { payment.ownerName }} panel is now LIVE.") {
            subscriptionRepository.approveSubscriptionPayment(payment, note)
        }
    }

    fun rejectSubscriptionPayment(payment: SubscriptionPayment, note: String) {
        runAction("Subscription payment rejected & owner notified.") {
            subscriptionRepository.rejectSubscriptionPayment(payment, note)
        }
    }

    fun activateOwnerPlanManually(
        ownerId: String,
        ownerName: String,
        libraryId: String,
        libraryName: String,
        planType: SubscriptionPlanType,
        customPlan: SoftwarePlan? = null
    ) {
        val label = customPlan?.planName?.ifBlank { planType.label } ?: planType.label
        runAction("$label activated for ${libraryName.ifBlank { ownerName }}!") {
            subscriptionRepository.adminActivateOwnerPlanManually(
                ownerId, ownerName, libraryId, libraryName, planType, "Activated manually by Admin", customPlan
            )
        }
    }

    fun saveSoftwarePlan(plan: SoftwarePlan, onDone: () -> Unit = {}) {
        runAction(
            successMessage = "Subscription plan \"${plan.planName.trim()}\" saved! New users will see the updated price; existing paid subscribers keep their locked rate.",
            onSuccess = onDone
        ) {
            subscriptionRepository.saveSoftwarePlan(plan, softwarePlans.value)
        }
    }

    fun deleteSoftwarePlan(plan: SoftwarePlan) {
        runAction("Plan \"${plan.planName}\" removed from new user catalog (existing subscribers keep their locked plan).") {
            subscriptionRepository.deleteSoftwarePlan(plan.id, softwarePlans.value)
        }
    }

    fun updateUserStatus(userId: String, status: AccountStatus) {
        runAction("Account marked ${status.label}.") {
            adminRepository.updateUserAccountStatus(userId, status)
        }
    }

    fun approveLibrary(library: Library) {
        runAction("${library.libraryName} approved & live in Student Explore!") {
            adminRepository.approveLibraryAndOwner(library.id, library.ownerId, library.libraryName)
        }
    }

    fun updateLibraryStatus(
        library: Library,
        approvalStatus: ApprovalStatus,
        active: Boolean,
        syncOwnerStatus: AccountStatus? = null
    ) {
        runAction("${library.libraryName} updated to ${approvalStatus.label}.") {
            adminRepository.updateLibraryStatus(library.id, library.ownerId, approvalStatus, active, syncOwnerStatus)
        }
    }

    fun deleteLibrary(library: Library) {
        runAction("${library.libraryName} removed.") {
            adminRepository.deleteLibrary(library.id)
        }
    }

    fun createLibraryManually(
        ownerName: String,
        ownerMobile: String,
        ownerEmail: String,
        libraryName: String,
        state: String,
        district: String,
        city: String,
        pincode: String,
        completeAddress: String,
        description: String,
        openingTime: String,
        closingTime: String,
        totalSeats: Long,
        monthlyFee: Long,
        hourlyFee: Long,
        facilities: List<String>,
        coverPhotoBase64: String,
        onDone: () -> Unit
    ) {
        runAction("Library & Owner created and published!", onSuccess = onDone) {
            adminRepository.adminCreateLibraryAndOwner(
                ownerName, ownerMobile, ownerEmail, libraryName, state, district, city,
                pincode, completeAddress, description, openingTime, closingTime, totalSeats,
                monthlyFee, hourlyFee, facilities, coverPhotoBase64
            )
        }
    }

    fun verifyBankDetails(ownerId: String, status: BankVerificationStatus, note: String) {
        runAction("Bank details marked ${status.label}.") {
            adminRepository.verifyOwnerBankDetails(ownerId, status, note)
        }
    }

    fun approvePayment(admission: Admission, adminNote: String) {
        runAction("Payment approved! Admission activated & commission recorded.") {
            adminRepository.approveAdmissionPayment(admission, platformConfig.value, adminNote)
        }
    }

    fun rejectPayment(admission: Admission, adminNote: String) {
        runAction("Payment rejected & student notified.") {
            adminRepository.rejectAdmissionPayment(admission, adminNote)
        }
    }

    fun recordPayout(
        ledger: OwnerMonthlyLedger,
        amount: Long,
        txnId: String,
        note: String,
        onDone: () -> Unit
    ) {
        runAction("Payout recorded & owner notified!", onSuccess = onDone) {
            adminRepository.recordOwnerPayout(ledger, amount, txnId, note)
        }
    }

    fun updateReferralStatus(
        referral: ReferralRecord,
        status: CashbackStatus,
        txnId: String,
        note: String,
        onDone: () -> Unit = {}
    ) {
        runAction("Referral cashback marked ${status.label}.", onSuccess = onDone) {
            adminRepository.updateReferralCashbackStatus(referral, status, txnId, note)
        }
    }

    fun savePlatformConfig(config: PlatformConfig) {
        runAction("Platform payment & commission settings saved!") {
            adminRepository.savePlatformConfig(config)
        }
    }

    fun deleteStudentCompletely(student: UserProfile) {
        runAction("${student.fullName.ifBlank { "Student" }} and all admissions permanently deleted.") {
            adminRepository.deleteStudentCompletely(student.uid)
        }
    }

    fun deleteOwnerBankDetails(bank: OwnerBankDetails) {
        runAction("${bank.accountHolderName}'s bank/UPI details deleted.") {
            adminRepository.deleteOwnerBankDetails(bank.ownerId)
        }
    }

    fun deleteOwnerSubscription(ownerId: String, label: String) {
        runAction("Active plan removed for $label.") {
            adminRepository.deleteOwnerSubscription(ownerId)
        }
    }

    fun freshResetAllNonAdminData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = adminRepository.freshResetAllNonAdminData()
            _busy.value = false
            res.onSuccess { count ->
                _feedback.value = "App reset fresh! Deleted $count record(s). Only Admin remains."
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Reset failed. Please try again."
            }
        }
    }

    fun sendCustomBroadcastNotification(
        audience: AdminBroadcastAudience,
        specificOwnerId: String?,
        title: String,
        message: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = adminRepository.sendAdminCustomNotification(
                audience = audience,
                specificOwnerId = specificOwnerId,
                allUsers = users.value,
                title = title,
                message = message
            )
            _busy.value = false
            res.onSuccess { count ->
                _feedback.value = "Notification sent with tone to $count recipient${if (count == 1) "" else "s"} (${audience.label})!"
                onDone()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Failed to send notification."
            }
        }
    }

    fun markAlertRead(alertId: String) {
        viewModelScope.launch { adminRepository.markAdminAlertRead(alertId) }
    }

    fun clearFeedback() {
        _feedback.value = null
        _error.value = null
    }

    private fun runAction(
        successMessage: String,
        onSuccess: () -> Unit = {},
        block: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            val res = block()
            _busy.value = false
            res.onSuccess {
                _feedback.value = successMessage
                onSuccess()
            }.onFailure {
                _error.value = it.localizedMessage ?: "Action failed. Please try again."
            }
        }
    }

    private fun handleFlowError(tag: String, error: Throwable) {
        val root = error.unwrapFirestoreError()
        if (root === error && error is CancellationException) throw error
        Log.w("AdminVM", "Stream error ($tag)", root)
    }
}

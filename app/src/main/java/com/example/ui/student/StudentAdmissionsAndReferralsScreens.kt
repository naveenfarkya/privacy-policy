package com.example.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Admission
import com.example.data.model.AdmissionStatus
import com.example.data.model.IndiaLocations
import com.example.data.model.Library
import com.example.data.model.PlatformConfig
import com.example.data.model.StudentGender
import com.example.data.model.UserProfile
import com.example.domain.AccountingEngine
import com.example.domain.ExpiryReminderHelper
import com.example.domain.ReferralWalletHelper
import com.example.domain.TextFormatHelper
import com.example.ui.auth.AboutLegalAndWhatsAppSupportCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DobDatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GenderSelectionRow
import com.example.ui.components.KeyValueRow
import com.example.ui.components.PaymentDueAlertCard
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StateAndDistrictPicker
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LanguageSettingCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.evaluateAdmissionPaymentDue
import com.example.ui.components.formatDateShort
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary

@Composable
fun StudentAdmissionsTab(
    admissions: List<Admission>,
    busy: Boolean = false,
    onRateLibrary: (libraryId: String, rating: Int, comment: String, onDone: () -> Unit) -> Unit = { _, _, _, _ -> },
    onExploreLibraries: () -> Unit
) {
    var ratingTargetAdmission by remember { mutableStateOf<Admission?>(null) }

    ratingTargetAdmission?.let { adm ->
        RateLibraryDialog(
            libraryName = adm.libraryName,
            busy = busy,
            onDismiss = { ratingTargetAdmission = null },
            onSubmit = { stars, comment ->
                onRateLibrary(adm.libraryId, stars, comment) {
                    ratingTargetAdmission = null
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "My Library Admissions (${admissions.size})",
                subtitle = "Pay cash directly at the library counter — the Library Owner activates your seat."
            )
        }

        if (admissions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.School,
                    title = "No Admissions Yet",
                    message = "Explore approved nearby libraries and apply online for a seat.",
                    action = {
                        Button(onClick = onExploreLibraries) {
                            Text("Find Nearby Libraries")
                        }
                    }
                )
            }
        } else {
            items(admissions, key = { it.id }) { admission ->
                val dueInfo = remember(admission) { evaluateAdmissionPaymentDue(admission) }
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = admission.libraryName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            text = dueInfo.badgeLabel,
                            tone = dueInfo.badgeTone
                        )
                    }
                    if (dueInfo.isDue) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PaymentDueAlertCard(
                            title = dueInfo.alertTitle,
                            message = dueInfo.alertMessage,
                            isError = true
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Plan", admission.planName)
                    if (admission.seatNumber > 0L) {
                        KeyValueRow(
                            "Booked Seat",
                            "Seat S${admission.seatNumber}",
                            valueColor = IndigoPrimary,
                            boldValue = true
                        )
                    }
                    KeyValueRow(
                        "Fee Amount",
                        AccountingEngine.formatInr(admission.finalPayableAmount),
                        valueColor = IndigoPrimary,
                        boldValue = true
                    )
                    KeyValueRow("Payment Mode", "Cash at Library Counter")
                    if (admission.referredByStudentName.isNotBlank()) {
                        KeyValueRow("Referred By", "${admission.referredByStudentName} (${admission.referralCodeApplied})")
                    }
                    if (admission.startDate != null) {
                        KeyValueRow("Start Date", formatDateShort(admission.startDate))
                    }
                    if (admission.expiryDate != null) {
                        KeyValueRow("Valid Until", formatDateShort(admission.expiryDate))
                    }
                    if (admission.adminNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Library Note: ${admission.adminNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (admission.parsedStatus == AdmissionStatus.PENDING_PAYMENT) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Payments,
                                    contentDescription = "Cash on counter",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Visit ${admission.libraryName} counter and pay ${AccountingEngine.formatInr(admission.finalPayableAmount)} cash to activate your seat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    if (admission.libraryId.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { ratingTargetAdmission = admission },
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admission_rate_library_${admission.id}"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Rate Library",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rate ${admission.libraryName}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentProfileTab(
    profile: UserProfile,
    admissions: List<Admission> = emptyList(),
    joinedLibrary: Library? = null,
    platformConfig: PlatformConfig = PlatformConfig(),
    isProfileLocked: Boolean,
    saving: Boolean,
    onSaveProfile: (String, String, String, String, String, String, String, String, String) -> Unit,
    onSwitchLibrary: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenLanguagePicker: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var mobile by remember(profile.mobileNumber) { mutableStateOf(profile.mobileNumber) }
    var email by remember(profile.email) { mutableStateOf(profile.email) }
    var selectedGender by remember(profile.gender) {
        mutableStateOf<StudentGender?>(StudentGender.fromRawOrNull(profile.gender))
    }
    var dateOfBirth by remember(profile.dateOfBirth) { mutableStateOf(profile.dateOfBirth) }
    var state by remember(profile.state) { mutableStateOf(profile.state) }
    var district by remember(profile.district) { mutableStateOf(profile.district) }
    var city by remember(profile.city) { mutableStateOf(profile.city) }
    var pincode by remember(profile.pincode) { mutableStateOf(profile.pincode) }

    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    val switchEligibility = remember(admissions) {
        ReferralWalletHelper.evaluateLibrarySwitchEligibility(admissions)
    }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = saving,
        onDismiss = { pendingConfirm = null }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LanguageSettingCard(
                currentLanguage = currentLanguage,
                onChangeClick = onOpenLanguagePicker
            )
        }

        if (isProfileLocked) {
            item {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            title = "My Profile",
                            subtitle = "Verified Student Record",
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(text = "Locked", tone = StatusTone.INFO)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IndigoContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_profile_locked_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Profile locked",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Profile editing is disabled while your library plan is active. Contact your Library Owner if any detail needs correction.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow("Full Name", profile.fullName.ifBlank { "-" }, boldValue = true)
                    profile.parsedGender?.let { g ->
                        KeyValueRow("Gender", g.label)
                    }
                    KeyValueRow("Mobile Number", profile.mobileNumber.ifBlank { "-" })
                    KeyValueRow("Email Address", profile.email.ifBlank { "-" })
                    if (profile.dateOfBirth.isNotBlank()) {
                        KeyValueRow("Date of Birth", profile.dateOfBirth)
                    }
                    KeyValueRow("State", profile.state.ifBlank { "-" })
                    KeyValueRow("District", profile.district.ifBlank { "-" })
                    KeyValueRow("City", profile.city.ifBlank { "-" })
                    KeyValueRow("Pincode", profile.pincode.ifBlank { "-" })
                }
            }
        } else {
            item {
                StudySpaceCard {
                    SectionHeader(
                        title = "My Profile",
                        subtitle = "Keep your contact and location details updated"
                    )
                    if (!validationError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ErrorBanner(message = validationError!!)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("Full Name *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("student_profile_name_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(15) },
                        label = { Text("Mobile Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = TextFormatHelper.normalizeEmail(it).take(120) },
                        label = { Text("Email Address *") },
                        placeholder = { Text("student@gmail.com (Mandatory)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("student_profile_email_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GenderSelectionRow(
                        selectedGender = selectedGender,
                        onSelectGender = { selectedGender = it },
                        testTagPrefix = "student_profile_gender"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DobDatePickerField(
                        value = dateOfBirth,
                        onDateSelected = { dateOfBirth = it },
                        label = "Date of Birth (Optional)",
                        supportingText = "Tap calendar to pick your birth date",
                        testTagName = "student_profile_dob_input"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    StateAndDistrictPicker(
                        state = state,
                        district = district,
                        onStateChanged = {
                            state = it
                            district = ""
                        },
                        onDistrictChanged = { district = it },
                        onLocationAutoFilled = { detected ->
                            if (detected.state.isNotBlank()) state = detected.state
                            if (detected.district.isNotBlank()) district = detected.district
                            if (detected.city.isNotBlank()) city = detected.city
                            if (detected.pincode.isNotBlank()) pincode = detected.pincode
                        },
                        stateLabel = "State",
                        districtLabel = "District (Select or Type)"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = TextFormatHelper.toLiveTitleCase(it) },
                            label = { Text("City") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = pincode,
                            onValueChange = { pincode = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Pincode") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    PrimaryActionButton(
                        text = strings.saveProfile,
                        loading = saving,
                        testTagName = "student_save_profile_button",
                        onClick = {
                            when {
                                fullName.trim().length < 2 -> validationError = "Enter your full name."
                                mobile.trim().length < 10 -> validationError = "Enter a valid 10-digit mobile number."
                                !ExpiryReminderHelper.isValidEmail(email) ->
                                    validationError = "Enter a valid Email address (mandatory)."
                                else -> {
                                    validationError = null
                                    pendingConfirm = PendingConfirmation(
                                        title = "Save Profile Changes?",
                                        message = "Save your updated student profile details?",
                                        onConfirm = {
                                            onSaveProfile(
                                                fullName,
                                                mobile,
                                                email,
                                                state,
                                                district,
                                                city,
                                                pincode,
                                                dateOfBirth,
                                                selectedGender?.name ?: profile.gender
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        // Switch Library Card (Only after current plan expires; resets Referral Wallet to 0)
        item(key = "student_switch_library_card") {
            StudySpaceCard(modifier = Modifier.testTag("student_switch_library_card")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch Library",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = currentLanguage.pick("Switch Library", "लाइब्रेरी बदलें", "Switch Library"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = joinedLibrary?.libraryName?.ifBlank { "No library selected" }
                                    ?: "No library linked currently",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        text = if (switchEligibility.canSwitch) "Available" else "Plan Active",
                        tone = if (switchEligibility.canSwitch) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (!switchEligibility.canSwitch) {
                        val activeName = switchEligibility.activeLibraryName.ifBlank { "your current library" }
                        val expiryLabel = formatDateShort(switchEligibility.lockedUntilDate?.let { com.google.firebase.Timestamp(it) })
                        currentLanguage.pick(
                            "Your plan at $activeName is active until $expiryLabel. You can switch to another library once your plan expires.",
                            "$activeName का प्लान $expiryLabel तक सक्रिय है। प्लान खत्म होने के बाद आप दूसरी लाइब्रेरी में स्विच कर सकते हैं।",
                            "$activeName ka plan $expiryLabel tak active hai. Plan expire hone ke baad hi aap dusri library switch kar sakte hain."
                        )
                    } else {
                        currentLanguage.pick(
                            "Switching resets your Referral Wallet (${profile.walletPoints} Pts) to 0. Exam Prep, Quizzes, AI & Chat stay locked until your new Library Owner confirms cash admission.",
                            "लाइब्रेरी बदलने पर आपका रेफरल वॉलेट (${profile.walletPoints} पॉइंट) 0 हो जाएगा। नई लाइब्रेरी में कैश एडमिशन के बाद ही क्विज़ और चैट चलेंगे।",
                            "Library switch karne par Referral Wallet (${profile.walletPoints} Pts) 0 ho jayega. Nayi library me cash admission ke baad hi Quiz, Exam Prep & Chat chalenge."
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        pendingConfirm = PendingConfirmation(
                            title = "Switch to Another Library?",
                            message = "Your Referral Wallet (${profile.walletPoints} Points = ₹${profile.walletPoints}) will be reset to 0 and your current library link will be cleared. Exam Prep, Quiz, AI & Chat will remain locked until your new Library Owner activates your cash admission. Continue?",
                            isDestructive = profile.walletPoints > 0L,
                            onConfirm = onSwitchLibrary
                        )
                    },
                    enabled = switchEligibility.canSwitch && !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_switch_library_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (switchEligibility.canSwitch) {
                            currentLanguage.pick("Switch Library Now", "अभी लाइब्रेरी बदलें", "Switch Library Now")
                        } else {
                            currentLanguage.pick("Locked Until Plan Expires", "प्लान खत्म होने तक लॉक", "Locked Until Plan Expires")
                        }
                    )
                }
            }
        }

        // Contact Library Owner on WhatsApp + About StudySpace + Live Privacy Policy & T&C
        item(key = "student_about_support_card") {
            val libName = joinedLibrary?.libraryName?.ifBlank { "your Library" } ?: "your Library"
            AboutLegalAndWhatsAppSupportCard(
                contactTitle = "Contact Library Owner on WhatsApp",
                contactSubtitle = currentLanguage.pick(
                    "Need help with your seat, timing, or cash admission? Chat directly with $libName on WhatsApp.",
                    "सीट, टाइमिंग या एडमिशन में मदद चाहिए? सीधे $libName के ओनर से WhatsApp पर बात करें।",
                    "Seat, timing ya admission ke liye direct $libName ke owner se WhatsApp par chat karein."
                ),
                whatsappButtonLabel = currentLanguage.pick(
                    "WhatsApp Library Owner",
                    "लाइब्रेरी ओनर को WhatsApp करें",
                    "WhatsApp Library Owner"
                ),
                targetWhatsAppNumber = joinedLibrary?.contactNumber.orEmpty(),
                prefilledMessage = "Hello ${joinedLibrary?.ownerName?.ifBlank { libName } ?: libName}, I am ${profile.fullName.ifBlank { "a student" }} on StudySpace and need assistance regarding $libName.",
                missingPhoneToast = "Join a library with a contact number first to chat with the Library Owner on WhatsApp.",
                platformConfig = platformConfig
            )
        }

        item {
            OutlinedButton(
                onClick = onOpenGuide,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_open_guide_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.HelpOutline, contentDescription = strings.viewStudentGuide, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.viewStudentGuide)
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    pendingConfirm = PendingConfirmation(
                        title = "Sign Out?",
                        message = "Are you sure you want to sign out of your Student account?",
                        onConfirm = onSignOut
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = strings.signOut, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }
}

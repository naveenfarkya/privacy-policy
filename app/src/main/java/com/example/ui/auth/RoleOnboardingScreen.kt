package com.example.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.IndiaLocations
import com.example.data.model.StudentGender
import com.example.data.model.UserRole
import com.example.data.remote.FirestoreCompressedImageStore
import com.example.data.remote.OwnerRegistrationInput
import com.example.data.remote.StudentRegistrationInput
import com.example.domain.LibraryReferralManager
import com.example.domain.TextFormatHelper
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DobDatePickerField
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GenderSelectionRow
import com.example.ui.components.OnSiteLibraryGpsCard
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.StateAndDistrictPicker
import com.example.ui.components.StudySpaceBrandBadge
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.rememberReliableImagePicker
import com.example.ui.i18n.AppLanguageManager
import com.example.ui.i18n.LanguageSwitcherDialog
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.TopLanguageButton
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleOnboardingScreen(
    prefillName: String,
    prefillEmail: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onRegisterStudent: (StudentRegistrationInput) -> Unit,
    onRegisterOwner: (OwnerRegistrationInput) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.STUDENT) }

    var fullName by remember { mutableStateOf(TextFormatHelper.toProperTitleCase(prefillName)) }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(TextFormatHelper.normalizeEmail(prefillEmail)) }
    var selectedGender by remember { mutableStateOf<StudentGender?>(null) }
    var dateOfBirth by remember { mutableStateOf("") }
    var selectedState by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("") }

    var libraryName by remember { mutableStateOf("") }
    var completeAddress by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }
    var openingTime by remember { mutableStateOf("06:00 AM") }
    var closingTime by remember { mutableStateOf("11:00 PM") }
    var totalSeatsText by remember { mutableStateOf("60") }
    var monthlyFeeText by remember { mutableStateOf("1000") }
    var hourlyFeeText by remember { mutableStateOf("25") }
    var coverPhotoBase64 by remember { mutableStateOf("") }
    var photoLoading by remember { mutableStateOf(false) }
    var pinnedLat by remember { mutableDoubleStateOf(0.0) }
    var pinnedLng by remember { mutableDoubleStateOf(0.0) }
    var pinnedAccuracyMeters by remember { mutableDoubleStateOf(0.0) }
    var gpsVerifiedOnSite by remember { mutableStateOf(false) }
    val selectedFacilities = remember {
        mutableStateListOf("AC", "High-Speed Wi-Fi", "Power Backup", "RO Drinking Water")
    }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberReliableImagePicker(
        maxDimensionPx = 720,
        maxBytes = 140_000,
        onLoadingChanged = { photoLoading = it },
        onSuccess = {
            localValidationError = null
            coverPhotoBase64 = it
        },
        onError = { localValidationError = it }
    )

    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = isSubmitting,
        onDismiss = { pendingConfirm = null }
    )

    if (showLanguageDialog) {
        LanguageSwitcherDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { chosen ->
                AppLanguageManager.selectLanguage(context, chosen, markInitialSelected = true)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudySpaceBrandBadge(subtitle = strings.createAccount)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TopLanguageButton(
                        currentLanguage = currentLanguage,
                        onClick = { showLanguageDialog = true }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            pendingConfirm = PendingConfirmation(
                                title = "Sign Out?",
                                message = "Are you sure you want to sign out from your account?",
                                onConfirm = onSignOut
                            )
                        },
                        modifier = Modifier.testTag("onboarding_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = strings.signOut
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoleSelectionCard(
                    title = strings.roleStudent,
                    subtitle = strings.roleStudentSubtitle,
                    icon = Icons.Rounded.School,
                    selected = selectedRole == UserRole.STUDENT,
                    accent = IndigoPrimary,
                    onClick = { selectedRole = UserRole.STUDENT; localValidationError = null },
                    modifier = Modifier.weight(1f).testTag("role_card_student")
                )
                RoleSelectionCard(
                    title = strings.roleOwner,
                    subtitle = strings.roleOwnerSubtitle,
                    icon = Icons.Rounded.Business,
                    selected = selectedRole == UserRole.OWNER,
                    accent = PurpleAccent,
                    onClick = { selectedRole = UserRole.OWNER; localValidationError = null },
                    modifier = Modifier.weight(1f).testTag("role_card_owner")
                )
            }

            val displayError = localValidationError ?: errorMessage
            if (!displayError.isNullOrBlank()) {
                ErrorBanner(message = displayError)
            }

            StudySpaceCard {
                Text(
                    text = if (selectedRole == UserRole.STUDENT) "Your Details" else "Owner Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = TextFormatHelper.toLiveTitleCase(it) },
                    label = { Text("Full Name *") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_full_name"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(15) },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_mobile"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = TextFormatHelper.normalizeEmail(it) },
                    label = { Text("Email Address *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_email"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                if (selectedRole == UserRole.STUDENT) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GenderSelectionRow(
                        selectedGender = selectedGender,
                        onSelectGender = {
                            selectedGender = it
                            if (localValidationError != null) localValidationError = null
                        },
                        testTagPrefix = "onboarding_gender"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DobDatePickerField(
                        value = dateOfBirth,
                        onDateSelected = { dateOfBirth = it },
                        label = "Date of Birth (Optional)",
                        supportingText = "Tap calendar to select birth date for birthday wishes",
                        testTagName = "onboarding_dob"
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                StateAndDistrictPicker(
                    state = selectedState,
                    district = district,
                    onStateChanged = {
                        selectedState = it
                        district = ""
                    },
                    onDistrictChanged = { district = it },
                    onLocationAutoFilled = { detected ->
                        if (detected.state.isNotBlank()) selectedState = detected.state
                        if (detected.district.isNotBlank()) district = detected.district
                        if (detected.city.isNotBlank()) city = detected.city
                        if (detected.pincode.isNotBlank()) pincode = detected.pincode
                    },
                    stateLabel = "State *",
                    districtLabel = "District * (Select or Type)"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("City *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1.3f).testTag("onboarding_city"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pincode,
                        onValueChange = { pincode = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Pincode *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("onboarding_pincode"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
            }

            if (selectedRole == UserRole.OWNER) {
                StudySpaceCard {
                    Text(
                        text = "Library Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Base64OrDefaultImage(
                        base64 = coverPhotoBase64,
                        defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                        contentDescription = "Library Cover Photo",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { coverPicker.launchCamera() },
                            enabled = !photoLoading,
                            modifier = Modifier.weight(1f).testTag("onboarding_camera_library_photo"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Take live photo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (photoLoading) "..." else "Camera", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { coverPicker.launchGallery() },
                            enabled = !photoLoading,
                            modifier = Modifier.weight(1f).testTag("onboarding_pick_library_photo"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Upload photo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (coverPhotoBase64.isBlank()) "Gallery" else "Change", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { coverPicker.launchFiles() },
                            enabled = !photoLoading,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text("Files", maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val libraryNameError = remember(libraryName) {
                        if (libraryName.isBlank()) null else TextFormatHelper.validateLibraryBrandName(libraryName)
                    }
                    OutlinedTextField(
                        value = libraryName,
                        onValueChange = {
                            libraryName = it
                            if (localValidationError != null) localValidationError = null
                        },
                        label = { Text("Library Name *") },
                        isError = libraryNameError != null,
                        supportingText = {
                            Text(
                                libraryNameError
                                    ?: "Use mixed style like StudySpace, NaveenPay, eLibrary (no all small or ALL CAPS)"
                            )
                        },
                        trailingIcon = if (libraryNameError != null) {
                            {
                                TextButton(
                                    onClick = { libraryName = TextFormatHelper.autoFixLibraryBrandName(libraryName) },
                                    modifier = Modifier.testTag("onboarding_autofix_library_name")
                                ) {
                                    Text("Fix")
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_library_name"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = completeAddress,
                        onValueChange = { completeAddress = TextFormatHelper.toLiveTitleCase(it) },
                        label = { Text("Complete Address *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_address"),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OnSiteLibraryGpsCard(
                        currentLatitude = pinnedLat,
                        currentLongitude = pinnedLng,
                        currentAccuracyMeters = pinnedAccuracyMeters,
                        libraryName = libraryName,
                        busy = isSubmitting,
                        onGpsConfirmed = { result ->
                            pinnedLat = result.latitude
                            pinnedLng = result.longitude
                            pinnedAccuracyMeters = result.accuracyMeters
                            gpsVerifiedOnSite = true
                            result.detectedAddress?.let { det ->
                                if (selectedState.isBlank() && det.state.isNotBlank()) selectedState = det.state
                                if (district.isBlank() && det.district.isNotBlank()) district = det.district
                                if (city.isBlank() && det.city.isNotBlank()) city = det.city
                                if (pincode.isBlank() && det.pincode.isNotBlank()) pincode = det.pincode
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Library Description") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = contactNumber,
                        onValueChange = { contactNumber = it.filter { ch -> ch.isDigit() }.take(15) },
                        label = { Text("Library Contact Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = openingTime,
                            onValueChange = { openingTime = it },
                            label = { Text("Opens At") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = closingTime,
                            onValueChange = { closingTime = it },
                            label = { Text("Closes At") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = totalSeatsText,
                            onValueChange = { totalSeatsText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Seats") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = monthlyFeeText,
                            onValueChange = { monthlyFeeText = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Monthly ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = hourlyFeeText,
                            onValueChange = { hourlyFeeText = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text("Hourly ₹") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Facilities", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IndiaLocations.standardFacilities.forEach { facility ->
                            val selected = facility in selectedFacilities
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) selectedFacilities.remove(facility)
                                    else selectedFacilities.add(facility)
                                },
                                label = { Text(facility, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            PrimaryActionButton(
                text = if (selectedRole == UserRole.STUDENT) strings.continueAsStudent else strings.submitLibraryForApproval,
                loading = isSubmitting,
                testTagName = "onboarding_submit_button",
                onClick = {
                    localValidationError = null
                    if (fullName.trim().length < 2) {
                        localValidationError = "Please enter your full name."
                        return@PrimaryActionButton
                    }
                    if (mobile.length < 10) {
                        localValidationError = "Please enter a valid 10-digit mobile number."
                        return@PrimaryActionButton
                    }
                    if (!com.example.domain.ExpiryReminderHelper.isValidEmail(email)) {
                        localValidationError = "Please enter a valid Email address (mandatory)."
                        return@PrimaryActionButton
                    }
                    if (selectedState.isBlank() || district.isBlank() || city.isBlank() || pincode.length < 4) {
                        localValidationError = "Please fill in State, District, City, and Pincode."
                        return@PrimaryActionButton
                    }
                    if (selectedRole == UserRole.STUDENT) {
                        val chosenGender = selectedGender
                        if (chosenGender == null) {
                            localValidationError = "Please select your Gender (Male / Female / Other)."
                            return@PrimaryActionButton
                        }
                        if (!com.example.domain.BirthdayHelper.isValidDobOrBlank(dateOfBirth)) {
                            localValidationError = "Enter Date of Birth as DD-MM-YYYY (e.g., 15-08-2002) or leave blank."
                            return@PrimaryActionButton
                        }
                        pendingConfirm = PendingConfirmation(
                            title = "Create Student Account?",
                            message = "Continue creating Student profile for $fullName (${chosenGender.label}, $email)?",
                            onConfirm = {
                                onRegisterStudent(
                                    StudentRegistrationInput(
                                        fullName = fullName,
                                        mobileNumber = mobile,
                                        email = email,
                                        gender = chosenGender.name,
                                        dateOfBirth = dateOfBirth,
                                        state = selectedState,
                                        district = district,
                                        city = city,
                                        pincode = pincode,
                                        referredByLibraryId = LibraryReferralManager.getPendingReferredLibraryId(context)
                                    )
                                )
                            }
                        )
                    } else {
                        val brandNameErr = TextFormatHelper.validateLibraryBrandName(libraryName)
                        if (brandNameErr != null) {
                            localValidationError = brandNameErr
                            return@PrimaryActionButton
                        }
                        if (completeAddress.trim().length < 4) {
                            localValidationError = "Please enter Complete Address."
                            return@PrimaryActionButton
                        }
                        pendingConfirm = PendingConfirmation(
                            title = "Submit Library Registration?",
                            message = buildString {
                                append("Submit \"${libraryName.trim()}\" for Admin approval?")
                                if (!gpsVerifiedOnSite) {
                                    append("\n\nTip: You can also pin your Exact On-Site GPS from Library Profile once you are physically at your library.")
                                }
                            },
                            onConfirm = {
                                onRegisterOwner(
                                    OwnerRegistrationInput(
                                        ownerFullName = fullName,
                                        mobileNumber = mobile,
                                        email = email,
                                        libraryName = libraryName,
                                        state = selectedState,
                                        district = district,
                                        city = city,
                                        pincode = pincode,
                                        completeAddress = completeAddress,
                                        description = description,
                                        contactNumber = contactNumber,
                                        openingTime = openingTime,
                                        closingTime = closingTime,
                                        totalSeats = totalSeatsText.toLongOrNull() ?: 0L,
                                        monthlyFee = monthlyFeeText.toLongOrNull() ?: 0L,
                                        hourlyFee = hourlyFeeText.toLongOrNull() ?: 0L,
                                        facilities = selectedFacilities.toList(),
                                        coverPhotoBase64 = coverPhotoBase64,
                                        latitude = pinnedLat,
                                        longitude = pinnedLng,
                                        locationAccuracyMeters = pinnedAccuracyMeters,
                                        locationVerified = gpsVerifiedOnSite
                                    )
                                )
                            }
                        )
                    }
                }
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

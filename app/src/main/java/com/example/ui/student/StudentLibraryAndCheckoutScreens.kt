package com.example.ui.student

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Admission
import com.example.data.model.Library
import com.example.data.model.LibraryPlan
import com.example.data.model.LibraryReview
import com.example.data.model.LibrarySeatSlot
import com.example.data.model.PlatformConfig
import com.example.data.model.UserProfile
import com.example.data.remote.FirestoreCompressedImageStore
import com.example.data.remote.ValidatedReferralResult
import com.example.domain.AccountingEngine
import com.example.domain.LibraryMapsHelper
import com.example.domain.OwnerStudentRosterHelper
import com.example.domain.PlanApplyEligibility
import com.example.domain.SeatMapHelper
import com.example.domain.StudentPlanEligibilityHelper
import com.example.ui.components.Base64OrDefaultImage
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FullScreenBase64ImageDialog
import com.example.ui.components.KeyValueRow
import com.example.ui.components.LibrarySeatMapGrid
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.components.formatDateShort
import com.example.ui.components.rememberReliableImagePicker
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryProfileScreen(
    library: Library,
    plans: List<LibraryPlan>,
    seatSlots: List<LibrarySeatSlot> = emptyList(),
    selectedSeatNumber: Int? = null,
    onSeatSelected: (Int) -> Unit = {},
    studentAdmissions: List<Admission> = emptyList(),
    reviews: List<LibraryReview> = emptyList(),
    currentStudentUid: String = "",
    busy: Boolean = false,
    onSubmitReview: (rating: Int, comment: String, onDone: () -> Unit) -> Unit = { _, _, _ -> },
    canUseLibraryChat: Boolean = true,
    onStartLibraryChat: () -> Unit = {},
    onBack: () -> Unit,
    onSelectPlanForAdmission: (LibraryPlan) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val seatMapSummary = remember(library.totalSeats, seatSlots) {
        SeatMapHelper.buildSeatMap(
            totalSeats = library.totalSeats,
            seatSlots = seatSlots
        )
    }
    var previewPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }
    val myExistingReview = remember(reviews, currentStudentUid) {
        reviews.firstOrNull { it.studentId == currentStudentUid }
    }

    if (showRateDialog) {
        RateLibraryDialog(
            libraryName = library.libraryName,
            initialRating = myExistingReview?.rating?.toInt() ?: 5,
            initialComment = myExistingReview?.comment.orEmpty(),
            busy = busy,
            onDismiss = { showRateDialog = false },
            onSubmit = { stars, comment ->
                onSubmitReview(stars, comment) {
                    showRateDialog = false
                }
            }
        )
    }

    val allPhotos = remember(library.coverPhotoBase64, library.galleryPhotosBase64) {
        buildList {
            if (library.coverPhotoBase64.isNotBlank()) add(library.coverPhotoBase64)
            addAll(library.galleryPhotosBase64.filter { it.isNotBlank() })
        }
    }

    if (previewPhotoBase64 != null) {
        FullScreenBase64ImageDialog(
            title = library.libraryName,
            base64 = previewPhotoBase64!!,
            onDismiss = { previewPhotoBase64 = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(library.libraryName, maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("library_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = library.coverPhotoBase64.isNotBlank()) {
                            previewPhotoBase64 = library.coverPhotoBase64
                        }
                ) {
                    Base64OrDefaultImage(
                        base64 = library.coverPhotoBase64,
                        defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                        contentDescription = "${library.libraryName} photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (allPhotos.size > 1) {
                item {
                    SectionHeader(title = "Library Photos")
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(allPhotos) { photo ->
                            Box(
                                modifier = Modifier
                                    .size(width = 136.dp, height = 94.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { previewPhotoBase64 = photo }
                            ) {
                                Base64OrDefaultImage(
                                    base64 = photo,
                                    defaultDrawableRes = R.drawable.img_library_default_1796798891707,
                                    contentDescription = "Library gallery photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }

            item {
                StudySpaceCard {
                    Text(
                        text = library.libraryName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (library.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = library.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Location",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${library.completeAddress}, ${library.city}, ${library.district}, ${library.state} - ${library.pincode}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = "Hours",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open: ${library.openingTime} to ${library.closingTime}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (library.contactNumber.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Contact",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = library.contactNumber,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (library.totalSeats > 0) {
                        val isFull = library.availableSeats <= 0L
                        val isLow = OwnerStudentRosterHelper.isLowSeatUrgency(
                            library.totalSeats,
                            library.availableSeats
                        )
                        val bannerBg = when {
                            isFull -> StatusErrorBg
                            isLow -> StatusWarningBg
                            else -> StatusSuccessBg
                        }
                        val bannerAccent = when {
                            isFull -> StatusError
                            isLow -> Color(0xFFEA580C)
                            else -> StatusSuccess
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bannerBg,
                            border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_profile_seats_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isLow || isFull) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Chair,
                                    contentDescription = "Seats",
                                    tint = bannerAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = when {
                                            isFull -> "Seats Full (0 of ${library.totalSeats} left)"
                                            isLow -> "Hurry Up! Only ${library.availableSeats} of ${library.totalSeats} seats left!"
                                            else -> "${library.availableSeats} seats left out of ${library.totalSeats}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = bannerAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isLow) {
                                        Text(
                                            text = "Seats are filling fast — book your plan now before seats run out.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else if (isFull) {
                                        Text(
                                            text = "All seats are currently occupied. Contact the library owner for waitlist.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (library.hasExactGpsLocation()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = "Verified GPS",
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Exact On-Site GPS Pinned by Library Owner",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusSuccess
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { LibraryMapsHelper.openLibraryDirections(context, library) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_profile_directions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Directions,
                                contentDescription = "Get Directions",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Directions", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (canUseLibraryChat) {
                                    onStartLibraryChat()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Pay cash at the library counter to activate your seat and unlock Library Chat.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_profile_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = "Chat or Complaint",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (canUseLibraryChat) "Chat / Query" else "Chat (Locked)", maxLines = 1)
                        }
                    }
                }
            }

            if (library.facilities.isNotEmpty()) {
                item {
                    StudySpaceCard {
                        SectionHeader(title = "Available Facilities")
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            library.facilities.forEach { facility ->
                                StatusPill(text = facility, tone = StatusTone.PURPLE)
                            }
                        }
                    }
                }
            }

            if (library.referralProgramEnabled && library.activeReferralOfferSummary().isNotBlank()) {
                item(key = "library_profile_referral_offer") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PurpleAccent.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_profile_referral_offer_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Referral Offer",
                                tint = PurpleAccent,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.pick(
                                        "Friend Referral Reward Offer",
                                        "रेफरल रिवॉर्ड ऑफर",
                                        "Friend Referral Reward Offer"
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PurpleAccent
                                )
                                Text(
                                    text = library.activeReferralOfferSummary(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lang.pick(
                                        "Enter your friend's Referral Code during admission checkout!",
                                        "एडमिशन के समय अपने दोस्त का रेफरल कोड डालें!",
                                        "Admission ke time apne dost ka Referral Code enter karein!"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (library.totalSeats > 0L) {
                item(key = "library_profile_seat_map") {
                    StudySpaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EventSeat,
                                    contentDescription = "Seat Map",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = lang.pick(
                                            "Live Seat Availability Map",
                                            "लाइव सीट उपलब्धता मैप",
                                            "Live Seat Availability Map"
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = lang.pick(
                                            "Check Green free seats & Male/Female seats before booking",
                                            "बुक करने से पहले खाली (हरी) और पुरुष/महिला सीटें देखें",
                                            "Book karne se pehle Green free seats aur Male/Female seats dekhein"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (selectedSeatNumber != null) {
                                StatusPill(
                                    text = "Seat S$selectedSeatNumber",
                                    tone = StatusTone.INFO
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LibrarySeatMapGrid(
                            summary = seatMapSummary,
                            selectedSeatNumber = selectedSeatNumber,
                            selectable = true,
                            onSeatSelected = onSeatSelected
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Fee Plans",
                    subtitle = "Choose a plan to calculate your final payable fee and apply for admission"
                )
            }

            if (plans.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No Plans Listed Yet",
                        message = "This library hasn't published seat plans yet. Please check back shortly."
                    )
                }
            } else {
                items(plans, key = { it.id }) { plan ->
                    val eligibility = remember(studentAdmissions, library.id, plan.id, plan.planName, plan.durationDays) {
                        StudentPlanEligibilityHelper.evaluatePlanEligibility(
                            admissions = studentAdmissions,
                            libraryId = library.id,
                            plan = plan
                        )
                    }
                    val cardBorderColor = when (eligibility) {
                        is PlanApplyEligibility.AlreadyActive -> StatusSuccess
                        is PlanApplyEligibility.AlreadyPending -> StatusWarning
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (eligibility is PlanApplyEligibility.AlreadyActive) 1.5.dp else 1.dp,
                            color = cardBorderColor
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = plan.planName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${plan.parsedDurationType.label} (${plan.durationDays} days)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (plan.discountAmount > 0) {
                                        Text(
                                            text = AccountingEngine.formatInr(plan.originalPrice),
                                            style = MaterialTheme.typography.labelSmall,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = AccountingEngine.formatInr(plan.finalPrice),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = IndigoPrimary
                                    )
                                }
                            }
                            if (plan.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = plan.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (plan.discountAmount > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                StatusPill(
                                    text = "Save ${AccountingEngine.formatInr(plan.discountAmount)}",
                                    tone = StatusTone.SUCCESS
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            when (eligibility) {
                                is PlanApplyEligibility.AlreadyActive -> {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("plan_active_badge_${plan.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = StatusSuccessBg,
                                        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Active plan",
                                                    tint = StatusSuccess,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Current Active Plan (Valid till ${formatDateShort(eligibility.activeAdmission.expiryDate)})",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = StatusSuccess
                                                )
                                            }
                                            Text(
                                                text = "You cannot re-apply for the same plan until it expires. You can upgrade to any other plan.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                is PlanApplyEligibility.AlreadyPending -> {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("plan_pending_badge_${plan.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = StatusWarningBg,
                                        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "Application Already Pending",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = StatusWarning
                                            )
                                            Text(
                                                text = "Your request for this plan is awaiting cash payment at the library counter.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                is PlanApplyEligibility.UpgradeAvailable -> {
                                    StatusPill(
                                        text = "Upgrade Option (Current: ${eligibility.currentActiveAdmission.planName})",
                                        tone = StatusTone.PURPLE
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    PrimaryActionButton(
                                        text = "Upgrade to This Plan • ${AccountingEngine.formatInr(plan.finalPrice)}",
                                        onClick = { onSelectPlanForAdmission(plan) },
                                        testTagName = "upgrade_plan_${plan.id}"
                                    )
                                }

                                PlanApplyEligibility.CanApply -> {
                                    PrimaryActionButton(
                                        text = "Apply for Admission • ${AccountingEngine.formatInr(plan.finalPrice)}",
                                        onClick = { onSelectPlanForAdmission(plan) },
                                        testTagName = "apply_plan_${plan.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RATINGS & REVIEWS SECTION
            item {
                StudySpaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ratings & Reviews",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Rating",
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (library.reviewCount > 0L) {
                                        "${"%.1f".format(library.averageRating)} / 5.0 (${library.reviewCount} reviews)"
                                    } else {
                                        "No ratings yet — be the first!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showRateDialog = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("rate_library_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (myExistingReview != null) "Edit Rating" else "Rate Library")
                        }
                    }

                    if (reviews.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            reviews.take(6).forEach { review ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = review.studentName.ifBlank { "Student" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            repeat(5) { idx ->
                                                Icon(
                                                    imageVector = if (idx < review.rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                                    contentDescription = null,
                                                    tint = Color(0xFFF59E0B),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            if (review.updatedAt != null || review.createdAt != null) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = formatDateShort(review.updatedAt ?: review.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (review.comment.isNotBlank()) {
                                        Text(
                                            text = review.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive 1–5 Star Rating Dialog with optional review comment and Yes/No confirmation.
 */
@Composable
fun RateLibraryDialog(
    libraryName: String,
    initialRating: Int = 5,
    initialComment: String = "",
    busy: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String) -> Unit
) {
    var selectedRating by remember(initialRating) { mutableIntStateOf(initialRating.coerceIn(1, 5)) }
    var comment by remember(initialComment) { mutableStateOf(initialComment) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Rate Library", fontWeight = FontWeight.Bold)
                Text(
                    text = libraryName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tap stars to rate this study library:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        IconButton(
                            onClick = { selectedRating = star },
                            modifier = Modifier.testTag("rate_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= selectedRating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "$star star",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when (selectedRating) {
                        5 -> "5 / 5 • Excellent Study Environment"
                        4 -> "4 / 5 • Very Good Library"
                        3 -> "3 / 5 • Good"
                        2 -> "2 / 5 • Needs Improvement"
                        else -> "1 / 5 • Poor Experience"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = IndigoPrimary
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(400) },
                    label = { Text("Write a short review (Optional)") },
                    placeholder = { Text("e.g., Peaceful environment, good AC & Wi-Fi") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rate_library_comment_input"),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    pendingConfirm = PendingConfirmation(
                        title = "Submit $selectedRating★ Rating?",
                        message = "Submit your $selectedRating-star rating for \"$libraryName\"?",
                        onConfirm = { onSubmit(selectedRating, comment.trim()) }
                    )
                },
                enabled = !busy,
                modifier = Modifier.testTag("rate_library_submit_button")
            ) {
                Text(if (busy) "Saving..." else "Submit Rating")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdmissionCheckoutScreen(
    student: UserProfile,
    library: Library,
    plan: LibraryPlan,
    seatSlots: List<LibrarySeatSlot> = emptyList(),
    initialSelectedSeat: Int? = null,
    studentAdmissions: List<Admission> = emptyList(),
    busy: Boolean,
    errorMessage: String?,
    onLookupReferralCode: (String, (Result<ValidatedReferralResult>) -> Unit) -> Unit = { _, _ -> },
    onSubmitCashAdmission: (selectedSeatNumber: Long, validatedReferral: ValidatedReferralResult?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    val seatMapSummary = remember(library.totalSeats, seatSlots) {
        SeatMapHelper.buildSeatMap(
            totalSeats = library.totalSeats,
            seatSlots = seatSlots
        )
    }
    var selectedSeatNumber by remember(library.id, initialSelectedSeat) {
        mutableStateOf(
            initialSelectedSeat?.takeIf { seatNo ->
                seatMapSummary.seats.firstOrNull { it.seatNumber == seatNo }?.isAvailable == true
            } ?: seatMapSummary.firstAvailableSeatNumber()
        )
    }
    var referralCodeInput by remember { mutableStateOf("") }
    var checkingReferral by remember { mutableStateOf(false) }
    var appliedReferral by remember { mutableStateOf<ValidatedReferralResult?>(null) }
    var referralFeedback by remember { mutableStateOf<String?>(null) }
    var referralError by remember { mutableStateOf<String?>(null) }

    val eligibility = remember(studentAdmissions, library.id, plan.id, plan.planName, plan.durationDays) {
        StudentPlanEligibilityHelper.evaluatePlanEligibility(
            admissions = studentAdmissions,
            libraryId = library.id,
            plan = plan
        )
    }
    val isUpgrade = eligibility is PlanApplyEligibility.UpgradeAvailable
    val isBlockedSamePlan = eligibility is PlanApplyEligibility.AlreadyActive ||
        eligibility is PlanApplyEligibility.AlreadyPending

    ConfirmActionDialog(
        pending = pendingConfirm,
        busy = busy,
        onDismiss = { pendingConfirm = null }
    )

    val breakdown = remember(plan) {
        AccountingEngine.calculateAdmissionFee(
            originalFee = plan.originalPrice,
            planDiscount = plan.discountAmount,
            referralDiscount = 0L
        )
    }

    val previewDates = remember(studentAdmissions, library.id, plan.id, plan.durationDays) {
        StudentPlanEligibilityHelper.calculateStackedActivationDates(
            existingLibraryAdmissions = studentAdmissions,
            targetAdmission = Admission(
                studentId = student.uid,
                studentEmail = student.email,
                studentMobile = student.mobileNumber,
                libraryId = library.id,
                planDurationDays = plan.durationDays
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isUpgrade) "Confirm Plan Upgrade" else "Confirm Admission") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("checkout_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                item { ErrorBanner(message = errorMessage) }
            }

            if (eligibility is PlanApplyEligibility.UpgradeAvailable) {
                item {
                    StudySpaceCard {
                        StatusPill(text = "Plan Upgrade", tone = StatusTone.PURPLE)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (previewDates.stackedAfterExistingExpiry) {
                                "Upgrading from ${eligibility.currentActiveAdmission.planName} to ${plan.planName}. Your upgraded plan will automatically start AFTER your current plan expires so you don't lose any remaining days!"
                            } else {
                                "Upgrading from ${eligibility.currentActiveAdmission.planName} to ${plan.planName}. Pay cash at ${library.libraryName} counter to activate your upgraded plan."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (previewDates.stackedAfterExistingExpiry) {
                            Spacer(modifier = Modifier.height(8.dp))
                            KeyValueRow(
                                label = "Upgrade Starts On",
                                value = formatDateShort(com.google.firebase.Timestamp(previewDates.startDate)),
                                valueColor = IndigoPrimary,
                                boldValue = true
                            )
                            KeyValueRow(
                                label = "Valid Until",
                                value = formatDateShort(com.google.firebase.Timestamp(previewDates.expiryDate)),
                                valueColor = StatusSuccess,
                                boldValue = true
                            )
                        }
                    }
                }
            }

            item {
                StudySpaceCard {
                    SectionHeader(title = "Selected Library & Plan")
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Library", library.libraryName, boldValue = true)
                    KeyValueRow("Address", "${library.city}, ${library.district} - ${library.pincode}")
                    if (library.contactNumber.isNotBlank()) {
                        KeyValueRow("Library Phone", library.contactNumber)
                    }
                    KeyValueRow("Plan", "${plan.planName} (${plan.parsedDurationType.label})")
                    KeyValueRow("Validity", "${plan.durationDays} days")
                    KeyValueRow("Student", "${student.fullName.ifBlank { "Student" }}${student.parsedGender?.let { " (${it.label})" }.orEmpty()}")
                    if (selectedSeatNumber != null) {
                        KeyValueRow(
                            label = "Chosen Seat",
                            value = "Seat S$selectedSeatNumber",
                            valueColor = IndigoPrimary,
                            boldValue = true
                        )
                    }
                }
            }

            if (library.totalSeats > 0L && !isBlockedSamePlan) {
                item(key = "checkout_seat_picker") {
                    StudySpaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.pick(
                                        "Choose Your Seat",
                                        "अपनी सीट चुनें",
                                        "Apni Seat Chunein"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = lang.pick(
                                        "Tap any Green available seat. Red icons show Male/Female occupied seats.",
                                        "किसी भी हरी खाली सीट पर टैप करें। लाल आइकन पुरुष/महिला भरी सीटें दिखाते हैं।",
                                        "Kisi bhi Green free seat par tap karein. Red icons Male/Female booked seats dikhate hain."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectedSeatNumber != null) {
                                StatusPill(text = "Seat S$selectedSeatNumber", tone = StatusTone.INFO)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LibrarySeatMapGrid(
                            summary = seatMapSummary,
                            selectedSeatNumber = selectedSeatNumber,
                            selectable = true,
                            onSeatSelected = { seatNo -> selectedSeatNumber = seatNo }
                        )
                    }
                }
            }

            if (!isBlockedSamePlan) {
                item(key = "checkout_referral_code_card") {
                    StudySpaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Friend Referral Code",
                                tint = PurpleAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.pick(
                                        "Friend's Referral Code (Optional)",
                                        "दोस्त का रेफरल कोड (वैकल्पिक)",
                                        "Friend's Referral Code (Optional)"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (library.referralProgramEnabled && library.activeReferralOfferSummary().isNotBlank()) {
                                        "Library Offer: ${library.activeReferralOfferSummary()}"
                                    } else {
                                        "Did a friend refer you to ${library.libraryName}? Enter their StudySpace code."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (library.referralProgramEnabled) PurpleAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = referralCodeInput,
                                onValueChange = {
                                    referralCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(16)
                                    appliedReferral = null
                                    referralFeedback = null
                                    referralError = null
                                },
                                label = { Text("Enter Referral Code") },
                                placeholder = { Text("e.g., STU4821") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("checkout_referral_code_input")
                            )
                            Button(
                                onClick = {
                                    if (referralCodeInput.isBlank()) {
                                        referralError = "Please enter a friend's referral code."
                                        return@Button
                                    }
                                    checkingReferral = true
                                    referralError = null
                                    referralFeedback = null
                                    onLookupReferralCode(referralCodeInput) { res ->
                                        checkingReferral = false
                                        res.onSuccess { validated ->
                                            appliedReferral = validated
                                            referralFeedback = "Applied! Referred by ${validated.referrerName} (${validated.code})"
                                        }.onFailure { err ->
                                            appliedReferral = null
                                            referralError = err.message ?: "Invalid referral code."
                                        }
                                    }
                                },
                                enabled = !checkingReferral && !busy && referralCodeInput.length >= 4,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("checkout_apply_referral_button")
                            ) {
                                Text(if (checkingReferral) "..." else "Apply")
                            }
                        }
                        if (!referralFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPill(text = referralFeedback!!, tone = StatusTone.SUCCESS)
                        }
                        if (!referralError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = referralError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusError
                            )
                        }
                    }
                }
            }

            item {
                StudySpaceCard {
                    SectionHeader(title = "Fee Summary")
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Plan Fee", AccountingEngine.formatInr(breakdown.grossFee))
                    if (breakdown.planDiscount > 0) {
                        KeyValueRow(
                            "Library Discount",
                            "- ${AccountingEngine.formatInr(breakdown.planDiscount)}",
                            valueColor = StatusSuccess
                        )
                    }
                    if (appliedReferral != null) {
                        KeyValueRow(
                            "Referred By",
                            "${appliedReferral!!.referrerName} (${appliedReferral!!.code})",
                            valueColor = PurpleAccent,
                            boldValue = true
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    KeyValueRow(
                        label = "Payable Cash at Counter",
                        value = AccountingEngine.formatInr(breakdown.finalPayableAmount),
                        valueColor = IndigoPrimary,
                        boldValue = true
                    )
                }
            }

            item {
                StudySpaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Cash on counter",
                            tint = StatusSuccess,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pay Cash at Library Counter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isBlockedSamePlan) {
                            "You already have this plan active or pending. You can re-apply for the same plan after it expires, or go back and choose another plan to upgrade."
                        } else {
                            "No online payment is required here. Tap below to send your ${if (isUpgrade) "plan upgrade" else "admission"} request directly to ${library.libraryName}. Visit the library counter and pay ${AccountingEngine.formatInr(breakdown.finalPayableAmount)} in cash so the Library Owner can activate your seat."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isBlockedSamePlan) {
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryActionButton(
                            text = if (isUpgrade) {
                                "Confirm Plan Upgrade (Pay Cash at Counter)"
                            } else {
                                "Apply for Admission (Pay Cash at Counter)"
                            },
                            loading = busy,
                            testTagName = "checkout_submit_admission_button",
                            onClick = {
                                val seatNote = selectedSeatNumber?.let { " • Seat S$it" } ?: ""
                                val refNote = appliedReferral?.let { "\nReferred by: ${it.referrerName} (${it.code})" } ?: ""
                                pendingConfirm = PendingConfirmation(
                                    title = if (isUpgrade) "Confirm Plan Upgrade?" else "Confirm Admission Application?",
                                    message = "${if (isUpgrade) "Upgrade to" else "Apply for"} ${plan.planName}$seatNote at \"${library.libraryName}\" for ${AccountingEngine.formatInr(breakdown.finalPayableAmount)} (Cash on Counter)?$refNote",
                                    onConfirm = {
                                        onSubmitCashAdmission(
                                            selectedSeatNumber?.toLong() ?: 0L,
                                            appliedReferral
                                        )
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}


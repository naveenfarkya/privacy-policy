package com.example.ui.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.PlatformConfig
import com.example.domain.ReferralWalletHelper
import com.example.ui.components.StudySpaceCard
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusSuccess

enum class LegalDocumentTab(val title: String) {
    PRIVACY_POLICY("Privacy Policy"),
    TERMS("Terms & Conditions")
}

object LegalConsentPreferences {
    private const val PREFS_NAME = "studyspace_legal_prefs"
    private const val KEY_ACCEPTED_V1 = "legal_accepted_v1"

    fun hasAccepted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ACCEPTED_V1, false)
    }

    fun markAccepted(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ACCEPTED_V1, true).apply()
    }
}

data class LegalSection(val heading: String, val body: String)

object StudySpaceLegalContent {
    const val EFFECTIVE_DATE = "Effective Date: December 2026"
    const val SUPPORT_EMAIL = "nitinfarkya0248@gmail.com"
    const val DEFAULT_PRIVACY_POLICY_URL = "https://gen-lang-client-0162444314.web.app/privacy-policy.html"
    const val DEFAULT_TERMS_URL = "https://gen-lang-client-0162444314.web.app/terms.html"

    fun privacyPolicySections(supportEmail: String = SUPPORT_EMAIL): List<LegalSection> {
        val email = supportEmail.trim().ifBlank { SUPPORT_EMAIL }
        return listOf(
            LegalSection(
                heading = "1. Introduction",
                body = "StudySpace ('we', 'our', or 'the App') is a study library management and student discovery platform for India. This Privacy Policy explains how we collect, use, store, and protect your personal information in compliance with Google Play Developer Program Policies and applicable Indian data protection laws."
            ),
            LegalSection(
                heading = "2. Information We Collect",
                body = "• Account & Identity: When you sign in with Google (via Firebase Authentication & Android Credential Manager), we receive your Google UID, display name, and email address.\n" +
                    "• Profile Details: Full name, gender (used for visual library seat map icons), mobile number, email address, optional date of birth (used solely for birthday wishes), and location (State, District, City, Pincode).\n" +
                    "• Library Owner Information: Library name, address, exact GPS location pinned inside the library, timings, seat count, facilities, fee plans, uploaded library photos (selected securely through the zero-permission Android Photo Picker), monthly operating expenses, and subscription UTR / transaction reference IDs.\n" +
                    "• Student Activity: Library admission requests, cash-on-counter fee status, Referral Wallet points (1 Point = ₹1), study goals, exam quiz progress, in-app library queries, and library star ratings/reviews."
            ),
            LegalSection(
                heading = "3. How We Use Your Information",
                body = "• To authenticate users securely and automatically link walk-in students registered by their Library Owner using their verified email address.\n" +
                    "• To display approved study libraries, directions, and live seat availability to students and process cash-on-counter admission requests.\n" +
                    "• To track student Referral Wallet points (1 Point = ₹1) for automatic 1-month plan redemption at the student's current library.\n" +
                    "• To send helpful fee due alerts, 7-day advance plan expiry reminders, admission updates, and birthday wishes.\n" +
                    "• To manage Library Owner software subscriptions and verify UPI UTR references. Expired owner accounts keep all library and student data safely preserved until renewed."
            ),
            LegalSection(
                heading = "4. AI Exam Prep & Study Helper",
                body = "StudySpace provides free educational AI features powered by Firebase AI Logic: competitive exam quizzes and an AI Study Helper (available exclusively while a student holds an active, verified library admission). Only your study question, selected exam category, subject, and preferred language (English/Hindi) are sent to generate answers. We never send your name, email, phone number, or personal profile data to AI models."
            ),
            LegalSection(
                heading = "5. Payments & Financial Data",
                body = "• Student Fees: StudySpace does not collect, process, or hold student library fees. Students pay their library fee directly in cash at the library counter.\n" +
                    "• Library Owner Subscription: Management plan payments are paid via the official QR code in your UPI app and verified using the 12-digit UTR reference you submit. StudySpace never collects or stores your UPI PIN, bank passwords, or card numbers."
            ),
            LegalSection(
                heading = "6. Permissions & Third-Party Intents",
                body = "• Storage & Photos: StudySpace requests ZERO broad storage permissions; photos are selected strictly via the system Android Photo Picker.\n" +
                    "• Camera (Optional): Requested only when you tap 'Camera' to capture a live photo of your study library.\n" +
                    "• Location (Optional): Used only when a Library Owner pins their on-site library GPS location or when you tap 'Auto-Fill Location'.\n" +
                    "• Notifications: Optional notification permission is used to deliver study, expiry, and birthday alerts. In-app notifications are automatically deleted after 15 days.\n" +
                    "• WhatsApp Support & Reminders: Opening WhatsApp chat occurs strictly when you tap a WhatsApp button."
            ),
            LegalSection(
                heading = "7. Data Storage, Security & Deletion",
                body = "All app data is stored securely in Google Cloud Firebase Firestore protected by strict role-based security rules and encrypted in transit (HTTPS/TLS). We do not sell, rent, or trade your personal data to third-party advertisers. You may request permanent deletion of your account and associated data at any time by contacting us at $email."
            ),
            LegalSection(
                heading = "8. Children's Privacy & Contact",
                body = "StudySpace is intended for students aged 13 and above preparing for academic or competitive exams, and for adult Library Owners. If you believe a child under 13 has registered without parental consent, contact $email and we will promptly remove the account."
            )
        )
    }

    fun termsSections(supportEmail: String = SUPPORT_EMAIL): List<LegalSection> {
        val email = supportEmail.trim().ifBlank { SUPPORT_EMAIL }
        return listOf(
            LegalSection(
                heading = "1. Acceptance of Terms",
                body = "By tapping 'Accept & Continue' and using StudySpace, you agree to be bound by these Terms & Conditions and our Privacy Policy. If you do not agree, please discontinue use of the application."
            ),
            LegalSection(
                heading = "2. User Roles & Account Responsibility",
                body = "• Students: You agree to provide accurate name, gender, mobile number, and email details. If your Library Owner adds you using your email address, signing in with that Google email automatically links your library seat. To keep library records accurate, Student profile editing is locked while a library plan is active—contact your Library Owner for corrections.\n" +
                    "• Library Owners: You confirm you are authorized to list and manage your study library, keep seat counts, exact location, timings, and photos genuine, and collect student cash fees transparently at your counter."
            ),
            LegalSection(
                heading = "3. Library Owner Software Subscription & Data Safety",
                body = "• Every newly approved Library Owner receives a 30-day (1st Month) Free Trial.\n" +
                    "• After the Free Trial ends, continued access to the Library Owner management panel requires an active paid plan shown in the Plan tab (including any active festival offers). Existing paid subscribers keep their purchased plan price locked on renewals.\n" +
                    "• If a Free Trial or paid plan expires, your library profile, student records, and financial data are NEVER deleted — panel access is simply paused and resumes automatically as soon as your renewal payment is approved.\n" +
                    "• Subscription fees paid for verified active periods are non-refundable except in cases of verified duplicate payment."
            ),
            LegalSection(
                heading = "4. Student Admissions, Referral Wallet & Library Switching",
                body = "• Student seat admissions are agreements directly between the Student and the Library Owner. All student fees are paid Cash on Counter at the library.\n" +
                    "• Referral Wallet (1 Point = ₹1): When your referred friend's admission is activated, points set by your Library Owner are credited to your wallet. Once your wallet reaches your library's monthly fee, you can redeem 1 free month directly in the app.\n" +
                    "• Switching Libraries: You may switch to another library only after your current library plan has expired. Switching resets your Referral Wallet to 0 points. Exam Prep, Competitive Quizzes, StudySpace AI, and Library Chat remain locked until the new Library Owner collects cash and activates your seat."
            ),
            LegalSection(
                heading = "5. Library Ratings & Acceptable Conduct",
                body = "Students may submit honest 1-to-5 star ratings and short reviews for libraries. Abusive, defamatory, fake, or spam content is strictly prohibited and may be removed by StudySpace Admin along with suspension of the offending account."
            ),
            LegalSection(
                heading = "6. Account Suspension & Termination",
                body = "StudySpace Admin may suspend, restrict, or remove accounts or library listings that violate these Terms, submit fraudulent UTR references, impersonate others, or misuse the platform."
            ),
            LegalSection(
                heading = "7. Limitation of Liability & Updates",
                body = "StudySpace is provided on an 'as-is' and 'as-available' basis. AI quiz questions are generated for educational practice only and should be cross-checked with official exam syllabi. We may update these Terms or the Privacy Policy live inside the app; continued use constitutes acceptance. For legal or account inquiries, contact $email."
            )
        )
    }

    val privacyPolicySections: List<LegalSection>
        get() = privacyPolicySections(SUPPORT_EMAIL)

    val termsSections: List<LegalSection>
        get() = termsSections(SUPPORT_EMAIL)
}

/**
 * Mandatory pre-entry Privacy Policy & Terms & Conditions acceptance gate shown before entering the app.
 */
@Composable
fun LegalConsentScreen(
    platformConfig: PlatformConfig = PlatformConfig(),
    onAccepted: () -> Unit
) {
    var activeTab by remember { mutableStateOf(LegalDocumentTab.PRIVACY_POLICY) }
    var acceptedCheckbox by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_studyspace_brand),
                    contentDescription = "StudySpace Logo",
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .height(48.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = IndigoPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Privacy Policy & Terms of Use",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = IndigoDark
                    )
                }
                Text(
                    text = "Please review and accept before entering StudySpace",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = activeTab == LegalDocumentTab.PRIVACY_POLICY,
                    onClick = { activeTab = LegalDocumentTab.PRIVACY_POLICY },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Privacy Policy") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("legal_tab_privacy")
                )
                FilterChip(
                    selected = activeTab == LegalDocumentTab.TERMS,
                    onClick = { activeTab = LegalDocumentTab.TERMS },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Terms & Conditions") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("legal_tab_terms")
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = IndigoContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.18f))
            ) {
                LegalDocumentBodyContent(
                    activeTab = activeTab,
                    platformConfig = platformConfig,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (acceptedCheckbox) IndigoPrimary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { acceptedCheckbox = !acceptedCheckbox }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = acceptedCheckbox,
                        onCheckedChange = { acceptedCheckbox = it },
                        colors = CheckboxDefaults.colors(checkedColor = IndigoPrimary),
                        modifier = Modifier.testTag("legal_accept_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "I have read and agree to the StudySpace Privacy Policy and Terms & Conditions.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Button(
                onClick = onAccepted,
                enabled = acceptedCheckbox,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("legal_accept_continue_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoPrimary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Accept & Continue",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LegalDocumentBodyContent(
    activeTab: LegalDocumentTab,
    platformConfig: PlatformConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val liveEmail = platformConfig.supportEmail.trim().ifBlank { StudySpaceLegalContent.SUPPORT_EMAIL }
    val customText = if (activeTab == LegalDocumentTab.PRIVACY_POLICY) {
        platformConfig.privacyPolicyText.trim()
    } else {
        platformConfig.termsText.trim()
    }
    val customUrl = if (activeTab == LegalDocumentTab.PRIVACY_POLICY) {
        platformConfig.privacyPolicyUrl.trim().ifBlank { StudySpaceLegalContent.DEFAULT_PRIVACY_POLICY_URL }
    } else {
        platformConfig.termsUrl.trim().ifBlank { StudySpaceLegalContent.DEFAULT_TERMS_URL }
    }
    val sections = remember(activeTab, liveEmail) {
        if (activeTab == LegalDocumentTab.PRIVACY_POLICY) {
            StudySpaceLegalContent.privacyPolicySections(liveEmail)
        } else {
            StudySpaceLegalContent.termsSections(liveEmail)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "${activeTab.title} — StudySpace",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = IndigoDark
        )
        Text(
            text = "${StudySpaceLegalContent.EFFECTIVE_DATE} • Contact: $liveEmail",
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
        if (customUrl.startsWith("https://") || customUrl.startsWith("http://")) {
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(customUrl)))
                    }.onFailure {
                        Toast.makeText(context, "Could not open web link.", Toast.LENGTH_SHORT).show()
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Online ${activeTab.title}")
            }
        }
        if (customText.isNotBlank()) {
            Text(
                text = customText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            sections.forEach { section ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = section.heading,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = IndigoPrimary
                    )
                    Text(
                        text = section.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Reusable modal viewer so users can review live Admin-updated Privacy Policy or Terms & Conditions anytime.
 */
@Composable
fun LegalDocumentsDialog(
    initialTab: LegalDocumentTab = LegalDocumentTab.PRIVACY_POLICY,
    platformConfig: PlatformConfig = PlatformConfig(),
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = activeTab.title,
                    fontWeight = FontWeight.Bold,
                    color = IndigoDark
                )
                Text(
                    text = StudySpaceLegalContent.EFFECTIVE_DATE,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == LegalDocumentTab.PRIVACY_POLICY,
                        onClick = { activeTab = LegalDocumentTab.PRIVACY_POLICY },
                        label = { Text("Privacy Policy") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTab == LegalDocumentTab.TERMS,
                        onClick = { activeTab = LegalDocumentTab.TERMS },
                        label = { Text("Terms") },
                        modifier = Modifier.weight(1f)
                    )
                }
                LegalDocumentBodyContent(
                    activeTab = activeTab,
                    platformConfig = platformConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Clean About StudySpace dialog showing version, overview, Play-policy compliance notes, and legal quick links.
 */
@Composable
fun AboutStudySpaceDialog(
    platformConfig: PlatformConfig = PlatformConfig(),
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    onDismiss: () -> Unit
) {
    val liveEmail = platformConfig.supportEmail.trim().ifBlank { StudySpaceLegalContent.SUPPORT_EMAIL }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Image(
                painter = painterResource(id = R.drawable.logo_studyspace_brand),
                contentDescription = "StudySpace Logo",
                modifier = Modifier
                    .widthIn(max = 170.dp)
                    .height(38.dp),
                contentScale = ContentScale.Fit
            )
        },
        title = {
            Text(
                text = "About StudySpace",
                fontWeight = FontWeight.Bold,
                color = IndigoDark
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IndigoContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = IndigoPrimary
                        )
                        Text(
                            text = "India's smart Study Library discovery, seat management, Referral Wallet, and competitive Exam Prep app for Students and Library Owners.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = "• Zero-permission photo selection (Android Photo Picker)\n" +
                        "• Cash-on-counter transparent library admissions\n" +
                        "• Live visual seat map with Gender & availability icons\n" +
                        "• Student Referral Wallet (1 Point = ₹1) with automatic 1-month plan redemption\n" +
                        "• Cloud-synced data protected by Firebase role-based security rules\n" +
                        "• Legal & Data Safety Contact: $liveEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onOpenPrivacyPolicy, modifier = Modifier.weight(1f)) {
                        Text("Privacy Policy")
                    }
                    TextButton(onClick = onOpenTerms, modifier = Modifier.weight(1f)) {
                        Text("Terms & Conditions")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Reusable Help, WhatsApp Contact Us, About App, Privacy Policy & Terms Card
 * used in both Student Profile and Owner Profile.
 * Contact Us uses WhatsApp Chat ONLY (no email intent).
 * - Student -> WhatsApp chat with their Library Owner.
 * - Library Owner -> WhatsApp chat with StudySpace Admin (live-updated from Admin Panel).
 */
@Composable
fun AboutLegalAndWhatsAppSupportCard(
    contactTitle: String,
    contactSubtitle: String,
    whatsappButtonLabel: String,
    targetWhatsAppNumber: String,
    prefilledMessage: String,
    missingPhoneToast: String,
    platformConfig: PlatformConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var openLegalTab by remember { mutableStateOf<LegalDocumentTab?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }

    openLegalTab?.let { tab ->
        LegalDocumentsDialog(
            initialTab = tab,
            platformConfig = platformConfig,
            onDismiss = { openLegalTab = null }
        )
    }

    if (showAboutDialog) {
        AboutStudySpaceDialog(
            platformConfig = platformConfig,
            onOpenPrivacyPolicy = {
                showAboutDialog = false
                openLegalTab = LegalDocumentTab.PRIVACY_POLICY
            },
            onOpenTerms = {
                showAboutDialog = false
                openLegalTab = LegalDocumentTab.TERMS
            },
            onDismiss = { showAboutDialog = false }
        )
    }

    StudySpaceCard(modifier = modifier.testTag("about_legal_support_card")) {
        Text(
            text = lang.pick("Support & App Info", "सपोर्ट और ऐप जानकारी", "Support & App Info"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = contactSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Direct WhatsApp Chat Button (NO email button)
        Button(
            onClick = {
                val intent = ReferralWalletHelper.buildWhatsAppChatIntent(
                    phoneNumber = targetWhatsAppNumber,
                    prefilledMessage = prefilledMessage
                )
                if (intent == null) {
                    Toast.makeText(context, missingPhoneToast, Toast.LENGTH_LONG).show()
                } else {
                    runCatching {
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(context, "Unable to open WhatsApp on this device.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF16A34A),
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("contact_us_whatsapp_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Chat,
                contentDescription = contactTitle,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = whatsappButtonLabel,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider()

        SupportInfoRow(
            icon = Icons.Rounded.Info,
            title = lang.pick("About StudySpace", "StudySpace के बारे में", "About StudySpace"),
            subtitle = "Version ${BuildConfig.VERSION_NAME}",
            onClick = { showAboutDialog = true },
            testTagName = "profile_about_app_row"
        )
        HorizontalDivider()
        SupportInfoRow(
            icon = Icons.Rounded.PrivacyTip,
            title = lang.pick("Privacy Policy", "गोपनीयता नीति (Privacy Policy)", "Privacy Policy"),
            subtitle = lang.pick("View live data & privacy terms", "लाइव प्राइवेसी पॉलिसी पढ़ें", "Live Privacy Policy dekhein"),
            onClick = { openLegalTab = LegalDocumentTab.PRIVACY_POLICY },
            testTagName = "profile_privacy_policy_row"
        )
        HorizontalDivider()
        SupportInfoRow(
            icon = Icons.Rounded.Gavel,
            title = lang.pick("Terms & Conditions", "नियम और शर्तें (T&C)", "Terms & Conditions"),
            subtitle = lang.pick("View live terms of service", "लाइव नियम और शर्तें पढ़ें", "Live Terms & Conditions dekhein"),
            onClick = { openLegalTab = LegalDocumentTab.TERMS },
            testTagName = "profile_terms_row"
        )
    }
}

@Composable
private fun SupportInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = IndigoPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Compact modal dialog for mandatory Privacy Policy & Terms acceptance
 * triggered cleanly on first sign-in without altering the Login Page.
 */
@Composable
fun LegalConsentDialog(
    dismissible: Boolean = true,
    platformConfig: PlatformConfig = PlatformConfig(),
    onDismiss: () -> Unit,
    onAccepted: () -> Unit
) {
    var activeTab by remember { mutableStateOf(LegalDocumentTab.PRIVACY_POLICY) }
    var acceptedCheckbox by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = "Privacy & Terms",
                tint = IndigoPrimary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Privacy Policy & Terms",
                    fontWeight = FontWeight.Bold,
                    color = IndigoDark
                )
                Text(
                    text = "Please review and accept to continue",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == LegalDocumentTab.PRIVACY_POLICY,
                        onClick = { activeTab = LegalDocumentTab.PRIVACY_POLICY },
                        label = { Text("Privacy Policy") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legal_dialog_tab_privacy")
                    )
                    FilterChip(
                        selected = activeTab == LegalDocumentTab.TERMS,
                        onClick = { activeTab = LegalDocumentTab.TERMS },
                        label = { Text("Terms") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("legal_dialog_tab_terms")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = IndigoContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    LegalDocumentBodyContent(
                        activeTab = activeTab,
                        platformConfig = platformConfig,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (acceptedCheckbox) IndigoPrimary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedCheckbox = !acceptedCheckbox }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = acceptedCheckbox,
                            onCheckedChange = { acceptedCheckbox = it },
                            colors = CheckboxDefaults.colors(checkedColor = IndigoPrimary),
                            modifier = Modifier.testTag("legal_accept_checkbox")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "I accept the StudySpace Privacy Policy and Terms & Conditions.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccepted,
                enabled = acceptedCheckbox,
                modifier = Modifier.testTag("legal_accept_continue_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoPrimary,
                    contentColor = Color.White
                )
            ) {
                Text("Accept & Continue")
            }
        },
        dismissButton = if (dismissible) {
            {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        } else {
            null
        }
    )
}

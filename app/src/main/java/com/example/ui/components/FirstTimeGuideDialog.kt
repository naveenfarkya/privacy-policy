package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserRole
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TealTertiary
import kotlinx.coroutines.delay

object FirstTimeGuidePreferences {
    private const val PREFS_NAME = "studyspace_first_time_guide_v1"

    fun shouldShowGuide(context: Context, role: UserRole, uid: String): Boolean {
        if (uid.isBlank() || role == UserRole.ADMIN) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(key(role, uid), false)
    }

    fun markGuideSeen(context: Context, role: UserRole, uid: String) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(key(role, uid), true).apply()
    }

    private fun key(role: UserRole, uid: String): String = "guide_seen_${role.name}_$uid"
}

private enum class WalkthroughScene {
    OWNER_LIBRARY_GPS,
    OWNER_STUDENTS_SEATMAP,
    OWNER_PROFIT_GROWTH,
    OWNER_REFERRAL_CHAT,
    OWNER_QR_SUBSCRIPTION,
    STUDENT_EXPLORE_DIRECTIONS,
    STUDENT_SEATMAP_GENDER,
    STUDENT_PLAN_REFERRAL,
    STUDENT_STUDY_QUIZ,
    STUDENT_AI_CHAT
}

private data class MiniNavItem(
    val label: String,
    val icon: ImageVector
)

private data class GuideStep(
    val title: String,
    val subtitle: String,
    val description: String,
    val tapHereLabel: String,
    val accent: Color,
    val scene: WalkthroughScene,
    val activeNavIndex: Int
)

private const val SCENE_DURATION_MS = 6500L
private const val TICK_MS = 50L

/**
 * Premium Animated App Walkthrough Dialog that mirrors the EXACT StudySpace bottom navigation
 * icons and action buttons so first-time Owners and Students immediately recognize where to tap.
 */
@Composable
fun FirstTimeUserGuideDialog(
    role: UserRole,
    onDismissOrSkip: () -> Unit
) {
    val language = LocalAppLanguage.current
    val steps = remember(role, language) {
        if (role == UserRole.OWNER) ownerGuideSteps(language) else studentGuideSteps(language)
    }
    val navItems = remember(role, language) {
        if (role == UserRole.OWNER) {
            listOf(
                MiniNavItem(language.pick("Home", "होम", "Home"), Icons.Rounded.Dashboard),
                MiniNavItem(language.pick("Library", "लाइब्रेरी", "Library"), Icons.Rounded.LocalLibrary),
                MiniNavItem(language.pick("Students", "छात्र", "Students"), Icons.Rounded.School),
                MiniNavItem(language.pick("Plan", "प्लान", "Plan"), Icons.Rounded.WorkspacePremium)
            )
        } else {
            listOf(
                MiniNavItem(language.pick("Home", "होम", "Home"), Icons.Rounded.Home),
                MiniNavItem(language.pick("Explore", "खोजें", "Explore"), Icons.Rounded.Explore),
                MiniNavItem(language.pick("Prep", "तैयारी", "Prep"), Icons.Rounded.Quiz),
                MiniNavItem(language.pick("Seats", "सीटें", "Seats"), Icons.Rounded.ReceiptLong),
                MiniNavItem(language.pick("Profile", "प्रोफ़ाइल", "Profile"), Icons.Rounded.Person)
            )
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var sceneProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(currentIndex, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        val totalTicks = (SCENE_DURATION_MS / TICK_MS).toInt()
        var currentTick = (sceneProgress * totalTicks).toInt()
        while (isPlaying && currentTick < totalTicks) {
            delay(TICK_MS)
            currentTick++
            sceneProgress = (currentTick.toFloat() / totalTicks.toFloat()).coerceIn(0f, 1f)
        }
        if (isPlaying && currentTick >= totalTicks) {
            if (currentIndex < steps.lastIndex) {
                currentIndex++
                sceneProgress = 0f
            } else {
                isPlaying = false
            }
        }
    }

    val currentStep = steps[currentIndex]

    Dialog(
        onDismissRequest = onDismissOrSkip,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 500.dp)
                .testTag("first_time_guide_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Story-Style Segmented Timeline
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    steps.indices.forEach { idx ->
                        val barProgress = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> sceneProgress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { barProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = currentStep.accent,
                            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                }

                // 2. Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = currentStep.accent.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = currentStep.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = language.pick(
                                    "Interactive Guide • ${currentIndex + 1}/${steps.size}",
                                    "इंटरैक्टिव गाइड • ${currentIndex + 1}/${steps.size}",
                                    "Interactive Guide • ${currentIndex + 1}/${steps.size}"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = currentStep.accent
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (!isPlaying && currentIndex == steps.lastIndex && sceneProgress >= 0.99f) {
                                    currentIndex = 0
                                    sceneProgress = 0f
                                    isPlaying = true
                                } else {
                                    isPlaying = !isPlaying
                                }
                            },
                            modifier = Modifier.testTag("guide_play_pause_button")
                        ) {
                            Icon(
                                imageVector = when {
                                    isPlaying -> Icons.Rounded.Pause
                                    currentIndex == steps.lastIndex && sceneProgress >= 0.99f -> Icons.Rounded.Replay
                                    else -> Icons.Rounded.PlayArrow
                                },
                                contentDescription = if (isPlaying) "Pause guide" else "Play guide",
                                tint = currentStep.accent
                            )
                        }
                        TextButton(
                            onClick = onDismissOrSkip,
                            modifier = Modifier.testTag("guide_skip_button")
                        ) {
                            Text(language.pick("Skip", "छोड़ें", "Skip"))
                        }
                    }
                }

                // 3. Realistic Miniature StudySpace Phone Preview + Real Icons
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        (fadeIn(tween(280)) + slideInHorizontally { it / 6 }) togetherWith
                            (fadeOut(tween(200)) + slideOutHorizontally { -it / 6 })
                    },
                    label = "guide_step_transition"
                ) { step ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        RealisticMiniPhoneStage(
                            step = step,
                            navItems = navItems,
                            isPlaying = isPlaying,
                            language = language
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = step.subtitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = step.accent,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 4. Bottom Navigation Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentIndex > 0) {
                        OutlinedButton(
                            onClick = {
                                currentIndex--
                                sceneProgress = 0f
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Text(language.pick("Back", "पीछे", "Back"))
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                currentIndex = 0
                                sceneProgress = 0f
                                isPlaying = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(language.pick("Replay", "फिर देखें", "Replay"))
                        }
                    }

                    Button(
                        onClick = {
                            if (currentIndex < steps.lastIndex) {
                                currentIndex++
                                sceneProgress = 0f
                            } else {
                                onDismissOrSkip()
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("guide_next_or_done_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = currentStep.accent),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        Text(
                            text = if (currentIndex < steps.lastIndex) {
                                language.pick("Next", "आगे बढ़ें", "Next")
                            } else {
                                language.pick("Get Started", "शुरू करें", "Get Started")
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RealisticMiniPhoneStage(
    step: GuideStep,
    navItems: List<MiniNavItem>,
    isPlaying: Boolean,
    language: AppLanguage
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mini_phone_anim")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    val effectiveScale = if (isPlaying) pulseScale else 1f
    val effectiveGlow = if (isPlaying) glowAlpha else 0.75f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        step.accent.copy(alpha = 0.16f),
                        step.accent.copy(alpha = 0.06f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                )
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Miniature Phone Bezel mirroring actual StudySpace screen layout
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 310.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, step.accent.copy(alpha = 0.55f)),
            shadowElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Mini StudySpace Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(step.accent.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(step.accent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "StudySpace",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = step.accent
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = step.accent.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = step.accent,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = step.tapHereLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = step.accent,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Mini In-App Scene Body (using exact real Material Icons)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (step.scene) {
                        WalkthroughScene.OWNER_LIBRARY_GPS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.PhotoCamera,
                                    label = language.pick("Camera", "कैमरा", "Camera"),
                                    sub = language.pick("Live Photo", "लाइव फोटो", "Live Photo"),
                                    accent = IndigoPrimary,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.MyLocation,
                                    label = language.pick("On-Site GPS", "ऑन-साइट GPS", "On-Site GPS"),
                                    sub = language.pick("Pin Library", "लोकेशन पिन", "Pin Library"),
                                    accent = StatusSuccess,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.OWNER_STUDENTS_SEATMAP -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MiniSeatPreviewRow(
                                    accent = step.accent,
                                    scale = effectiveScale,
                                    highlightSeatIndex = 2
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusSuccess.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, StatusSuccess.copy(alpha = effectiveGlow))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = null,
                                            tint = StatusSuccess,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = language.pick("+ Add Student • Gender & Seat", "+ छात्र जोड़ें • जेंडर व सीट", "+ Add Student • Gender & Seat"),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusSuccess
                                        )
                                    }
                                }
                            }
                        }

                        WalkthroughScene.OWNER_PROFIT_GROWTH -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    label = language.pick("Profit & Expenses", "लाभ और खर्च", "Profit & Expenses"),
                                    sub = "₹ Net Income",
                                    accent = StatusSuccess,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.TrendingUp,
                                    label = language.pick("Grow Library", "लाइब्रेरी बढ़ाएं", "Grow Library"),
                                    sub = language.pick("Promo Ideas", "प्रमोशन टिप्स", "Promo Ideas"),
                                    accent = PurpleAccent,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.OWNER_REFERRAL_CHAT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.CardGiftcard,
                                    label = language.pick("Referrals", "रेफरल", "Referrals"),
                                    sub = language.pick("Set Offer", "ऑफ़र सेट", "Set Offer"),
                                    accent = PurpleAccent,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Campaign,
                                    label = language.pick("Update", "अपडेट", "Update"),
                                    sub = language.pick("Broadcast", "सूचना", "Broadcast"),
                                    accent = IndigoPrimary,
                                    scale = 1f,
                                    glow = 0.45f,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Forum,
                                    label = language.pick("Chat", "चैट", "Chat"),
                                    sub = language.pick("Resolve", "समाधान", "Resolve"),
                                    accent = TealTertiary,
                                    scale = 1f,
                                    glow = 0.45f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.OWNER_QR_SUBSCRIPTION -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .scale(effectiveScale),
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusWarning.copy(alpha = 0.14f),
                                    border = BorderStroke(1.5.dp, StatusWarning.copy(alpha = effectiveGlow))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = null,
                                            tint = StatusWarning,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    MiniStepChip(
                                        icon = Icons.Rounded.Download,
                                        text = language.pick("1. Save / Scan QR", "1. QR सेव/स्कैन करें", "1. Save / Scan QR"),
                                        color = IndigoPrimary
                                    )
                                    MiniStepChip(
                                        icon = Icons.Rounded.CheckCircle,
                                        text = language.pick("2. Paste 12-Digit UTR", "2. 12-अंक UTR डालें", "2. 12-Digit UTR Dalein"),
                                        color = StatusSuccess
                                    )
                                }
                            }
                        }

                        WalkthroughScene.STUDENT_EXPLORE_DIRECTIONS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Search,
                                    label = language.pick("Explore", "खोजें", "Explore"),
                                    sub = language.pick("Live Seats", "खाली सीटें", "Live Seats"),
                                    accent = IndigoPrimary,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Directions,
                                    label = language.pick("Directions", "दिशा देखें", "Directions"),
                                    sub = language.pick("Exact Map", "सटीक मैप", "Exact Map"),
                                    accent = TealTertiary,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.STUDENT_SEATMAP_GENDER -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MiniSeatPreviewRow(
                                    accent = StatusSuccess,
                                    scale = effectiveScale,
                                    highlightSeatIndex = 2
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MiniLegendDot(color = StatusSuccess, label = language.pick("Available", "खाली", "Available"))
                                    MiniLegendDot(color = Color(0xFFDC2626), label = language.pick("Male", "पुरुष", "Male"))
                                    MiniLegendDot(color = Color(0xFFE11D48), label = language.pick("Female", "महिला", "Female"))
                                }
                            }
                        }

                        WalkthroughScene.STUDENT_PLAN_REFERRAL -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.CardGiftcard,
                                    label = language.pick("Refer & Earn", "रेफर और कमाएं", "Refer & Earn"),
                                    sub = language.pick("Library Offer", "लाइब्रेरी ऑफ़र", "Library Offer"),
                                    accent = PurpleAccent,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Share,
                                    label = language.pick("Share Code", "कोड शेयर", "Share Code"),
                                    sub = language.pick("Invite Friends", "दोस्तों को भेजें", "Invite Friends"),
                                    accent = StatusSuccess,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.STUDENT_STUDY_QUIZ -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.AccessTime,
                                    label = language.pick("Study Timer", "स्टडी टाइमर", "Study Timer"),
                                    sub = language.pick("Daily Goal", "दैनिक लक्ष्य", "Daily Goal"),
                                    accent = TealTertiary,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Quiz,
                                    label = language.pick("Exam Prep", "परीक्षा क्विज़", "Exam Prep"),
                                    sub = "UPSC • SSC • NEET",
                                    accent = IndigoPrimary,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        WalkthroughScene.STUDENT_AI_CHAT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.AutoAwesome,
                                    label = language.pick("StudySpace AI", "StudySpace AI", "StudySpace AI"),
                                    sub = language.pick("Ask Doubts", "सवाल पूछें", "Ask Doubts"),
                                    accent = PurpleAccent,
                                    scale = effectiveScale,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                                HighlightedMiniActionTile(
                                    icon = Icons.Rounded.Forum,
                                    label = language.pick("Library Chat", "लाइब्रेरी चैट", "Library Chat"),
                                    sub = language.pick("Ask Owner", "ओनर से बात", "Ask Owner"),
                                    accent = StatusInfo,
                                    scale = 1f,
                                    glow = effectiveGlow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Mini Actual StudySpace Bottom Navigation Bar with pulsing active tab!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEachIndexed { idx, navItem ->
                        val isActive = idx == step.activeNavIndex
                        val pillModifier = if (isActive) {
                            Modifier
                                .scale(effectiveScale)
                                .clip(RoundedCornerShape(10.dp))
                                .background(step.accent.copy(alpha = 0.18f))
                                .border(1.dp, step.accent.copy(alpha = effectiveGlow), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        } else {
                            Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        }
                        Column(
                            modifier = pillModifier,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = navItem.icon,
                                contentDescription = navItem.label,
                                tint = if (isActive) step.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = navItem.label,
                                fontSize = 8.5.sp,
                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isActive) step.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightedMiniActionTile(
    icon: ImageVector,
    label: String,
    sub: String,
    accent: Color,
    scale: Float,
    glow: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.scale(scale),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = glow))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                fontSize = 9.sp,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniSeatPreviewRow(
    accent: Color,
    scale: Float,
    highlightSeatIndex: Int
) {
    val seatStates = listOf("MALE", "FEMALE", "FREE", "MALE", "FREE")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        seatStates.forEachIndexed { idx, state ->
            val seatLabel = "S${idx + 1}"
            val isHighlighted = idx == highlightSeatIndex
            val (bgColor, fgColor, icon) = when (state) {
                "MALE" -> Triple(Color(0xFFDC2626).copy(alpha = 0.16f), Color(0xFFDC2626), Icons.Rounded.Man)
                "FEMALE" -> Triple(Color(0xFFE11D48).copy(alpha = 0.16f), Color(0xFFE11D48), Icons.Rounded.Woman)
                else -> Triple(StatusSuccess.copy(alpha = 0.16f), StatusSuccess, Icons.Rounded.CheckCircle)
            }
            Surface(
                modifier = Modifier
                    .size(width = 44.dp, height = 52.dp)
                    .scale(if (isHighlighted) scale else 1f),
                shape = RoundedCornerShape(10.dp),
                color = if (isHighlighted) accent.copy(alpha = 0.22f) else bgColor,
                border = BorderStroke(
                    width = if (isHighlighted) 1.8.dp else 1.dp,
                    color = if (isHighlighted) accent else fgColor.copy(alpha = 0.6f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isHighlighted) accent else fgColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = seatLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isHighlighted) accent else fgColor
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MiniStepChip(icon: ImageVector, text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun ownerGuideSteps(language: AppLanguage): List<GuideStep> = listOf(
    GuideStep(
        title = language.pick(
            "1. Setup Library Photos & On-Site GPS",
            "1. लाइब्रेरी फोटो व ऑन-साइट GPS सेटअप",
            "1. Library Photo & On-Site GPS Setup"
        ),
        subtitle = language.pick(
            "Open the Library tab at the bottom",
            "नीचे दिए Library टैब को खोलें",
            "Neeche Library tab open karein"
        ),
        description = language.pick(
            "Tap the Camera icon to take live photos of your library, tap On-Site GPS while standing inside your hall to pin your exact map location, and add your fee plans.",
            "लाइब्रेरी की लाइव फोटो लेने के लिए Camera आइकन दबाएं, लाइब्रेरी के अंदर से On-Site GPS पिन करें और अपने फीस प्लान जोड़ें।",
            "Camera icon se library ki live photo lein, library ke andar se On-Site GPS pin karein aur apne fee plans add karein."
        ),
        tapHereLabel = language.pick("Library Tab", "लाइब्रेरी टैब", "Library Tab"),
        accent = IndigoPrimary,
        scene = WalkthroughScene.OWNER_LIBRARY_GPS,
        activeNavIndex = 1
    ),
    GuideStep(
        title = language.pick(
            "2. Add Students with Gender & Visual Seat Map",
            "2. जेंडर व सीट मैप के साथ छात्र जोड़ें",
            "2. Gender & Seat Map ke sath Student Add Karein"
        ),
        subtitle = language.pick(
            "Open the Students tab at the bottom",
            "नीचे दिए Students टैब को खोलें",
            "Neeche Students tab open karein"
        ),
        description = language.pick(
            "Tap '+ Add Student' to select Gender and assign an exact Green seat on the live Seat Map. Occupied seats automatically show Male & Female icons.",
            "'+ Add Student' दबाकर छात्र का जेंडर चुनें और लाइव सीट मैप पर हरी (खाली) सीट आवंटित करें। बुक सीटों पर Male/Female आइकन दिखेंगे।",
            "'+ Add Student' dabakar Gender aur Green available seat select karein. Book seats par Male aur Female icon automatic dikhenge."
        ),
        tapHereLabel = language.pick("Students Tab", "छात्र टैब", "Students Tab"),
        accent = StatusSuccess,
        scene = WalkthroughScene.OWNER_STUDENTS_SEATMAP,
        activeNavIndex = 2
    ),
    GuideStep(
        title = language.pick(
            "3. Track Net Profit & Grow Your Library",
            "3. शुद्ध लाभ ट्रैक करें और लाइब्रेरी बढ़ाएं",
            "3. Net Profit Track Karein & Library Grow Karein"
        ),
        subtitle = language.pick(
            "Available right on your Home tab",
            "सीधे आपके Home टैब पर उपलब्ध",
            "Seedhe aapke Home tab par available"
        ),
        description = language.pick(
            "Tap 'Profit & Expenses' to record rent, electricity, water, and cleaning costs and see your exact monthly Net Profit. Tap 'Grow Library' for ready-to-share promo ideas.",
            "'लाभ और खर्च' पर टैप करके किराया, बिजली, पानी व सफाई खर्च जोड़ें और शुद्ध मासिक आय देखें। 'लाइब्रेरी बढ़ाएं' से प्रमोशन आइडिया पाएं।",
            "'Profit & Expenses' me rent, bijli, pani aur safai kharch dalein aur exact monthly net profit dekhein. 'Grow Library' se promo ideas payein."
        ),
        tapHereLabel = language.pick("Home Tab", "होम टैब", "Home Tab"),
        accent = TealTertiary,
        scene = WalkthroughScene.OWNER_PROFIT_GROWTH,
        activeNavIndex = 0
    ),
    GuideStep(
        title = language.pick(
            "4. Student Referral Offer, Broadcasts & Chat",
            "4. छात्र रेफरल ऑफ़र, अपडेट और चैट",
            "4. Student Referral Offer, Broadcast & Chat"
        ),
        subtitle = language.pick(
            "Reward students who bring friends & reply to queries",
            "दोस्त लाने वाले छात्रों को इनाम दें व चैट का जवाब दें",
            "Friend refer karne par reward dein aur chat reply karein"
        ),
        description = language.pick(
            "Set your Student Referral reward in ₹ inside Library tab — points (1 Point = ₹1) auto-credit to students when friends activate, and students can redeem 1 FREE month automatically. Use Broadcast & Chat on Home.",
            "Library टैब में ₹ रेफरल इनाम सेट करें — दोस्त जुड़ने पर 1 पॉइंट = ₹1 वॉलेट में जुड़ता है और छात्र 1 महीना फ्री रिडीम कर सकते हैं। Home से अपडेट व चैट मैनेज करें।",
            "Library tab me ₹ referral reward set karein — friend activate hone par 1 Point = ₹1 student wallet me add hota hai aur full monthly fee hone par 1 Month FREE redeem hota hai."
        ),
        tapHereLabel = language.pick("Library & Home", "लाइब्रेरी और होम", "Library & Home"),
        accent = PurpleAccent,
        scene = WalkthroughScene.OWNER_REFERRAL_CHAT,
        activeNavIndex = 1
    ),
    GuideStep(
        title = language.pick(
            "5. Safe QR Renewal & WhatsApp Support",
            "5. सुरक्षित QR रिन्यूअल व WhatsApp सपोर्ट",
            "5. Safe QR Renewal & WhatsApp Support"
        ),
        subtitle = language.pick(
            "Your data is NEVER deleted on expiry",
            "प्लान खत्म होने पर डेटा कभी डिलीट नहीं होता",
            "Plan expire hone par aapka data kabhi delete nahi hota"
        ),
        description = language.pick(
            "Scan or Save the Official QR Code and submit your 12-digit UTR to renew. If your trial/plan expires, your library & student data stay 100% safe and resume right after payment. Need help? Use WhatsApp Admin in Profile.",
            "आधिकारिक QR कोड सेव/स्कैन करके 12-अंक UTR सबमिट करें। प्लान खत्म होने पर भी आपका सारा डेटा सुरक्षित रहता है और पेमेंट के बाद तुरंत शुरू होता है। मदद के लिए Profile में WhatsApp Admin उपयोग करें।",
            "Official QR save/scan karke 12-digit UTR submit karein. Plan expire hone par data 100% safe rehta hai, bas panel pause hota hai aur payment ke baad fir se chalu ho jata hai."
        ),
        tapHereLabel = language.pick("Plan & Profile", "प्लान व प्रोफ़ाइल", "Plan & Profile"),
        accent = StatusWarning,
        scene = WalkthroughScene.OWNER_QR_SUBSCRIPTION,
        activeNavIndex = 3
    )
)

private fun studentGuideSteps(language: AppLanguage): List<GuideStep> = listOf(
    GuideStep(
        title = language.pick(
            "1. Explore Libraries & Get Directions",
            "1. लाइब्रेरी खोजें और सटीक रास्ता पाएं",
            "1. Libraries Explore Karein & Directions Payein"
        ),
        subtitle = language.pick(
            "Open the Explore tab at the bottom",
            "नीचे दिए Explore टैब को खोलें",
            "Neeche Explore tab open karein"
        ),
        description = language.pick(
            "Search nearby verified study libraries, check live vacant seats, and tap the Directions icon to navigate directly to the library's exact GPS location.",
            "पास की वेरिफाइड लाइब्रेरी खोजें, लाइव खाली सीटें देखें और Directions आइकन दबाकर सीधे लाइब्रेरी की सटीक लोकेशन पर पहुंचें।",
            "Nearby verified libraries search karein, live khali seats dekhein aur Directions icon dabakar exact location par pahunchein."
        ),
        tapHereLabel = language.pick("Explore Tab", "खोजें टैब", "Explore Tab"),
        accent = IndigoPrimary,
        scene = WalkthroughScene.STUDENT_EXPLORE_DIRECTIONS,
        activeNavIndex = 1
    ),
    GuideStep(
        title = language.pick(
            "2. Check Visual Seat Map Before Booking",
            "2. बुकिंग से पहले लाइव सीट मैप देखें",
            "2. Booking se Pehle Live Seat Map Dekhein"
        ),
        subtitle = language.pick(
            "Green = Available • Red = Booked (Male / Female)",
            "हरा = खाली • लाल = बुक (पुरुष / महिला आइकन)",
            "Green = Available • Red = Booked (Male / Female)"
        ),
        description = language.pick(
            "Just like bus or flight booking, view which seats are vacant (Green) and which seats are occupied by Male or Female students before choosing your exact seat.",
            "बस या फ्लाइट बुकिंग की तरह सीट चुनने से पहले ही देखें कौन सी सीट खाली (हरी) है और किस सीट पर पुरुष या महिला छात्र बैठे हैं।",
            "Bus ya flight booking ki tarah seat select karne se pehle dekhein kaunsi seat Green (available) hai aur kis par Male ya Female student baithe hain."
        ),
        tapHereLabel = language.pick("Pick Your Seat", "अपनी सीट चुनें", "Pick Your Seat"),
        accent = StatusSuccess,
        scene = WalkthroughScene.STUDENT_SEATMAP_GENDER,
        activeNavIndex = 1
    ),
    GuideStep(
        title = language.pick(
            "3. Referral Wallet (1 Point = ₹1 -> Free Month)",
            "3. रेफरल वॉलेट (1 पॉइंट = ₹1 -> 1 महीना फ्री)",
            "3. Referral Wallet (1 Point = ₹1 -> Free Month)"
        ),
        subtitle = language.pick(
            "Refer friends & auto-redeem 1 FREE month!",
            "दोस्तों को रेफर करें और 1 महीना फ्री पाएं!",
            "Friends refer karein & 1 Month FREE redeem karein!"
        ),
        description = language.pick(
            "Share your Referral Code on Home! Every ₹1 reward adds 1 Point to your Wallet. Once points reach your library's monthly fee, tap Redeem to auto-extend 1 FREE month. Switching library after plan expiry resets wallet to 0.",
            "Home पर अपना रेफरल कोड शेयर करें! हर ₹1 इनाम पर 1 पॉइंट वॉलेट में जुड़ेगा। 1 महीने की फीस के बराबर पॉइंट होने पर 1 महीना फ्री रिडीम करें। प्लान खत्म होने के बाद Profile से लाइब्रेरी बदल सकते हैं (वॉलेट 0 होगा)।",
            "Home par apna Referral Code share karein! 1 Point = ₹1 wallet me add hoga. Monthly fee jitne points hone par Redeem karke 1 Month FREE badhayein. Plan expire hone ke baad Profile se Switch Library kar sakte hain."
        ),
        tapHereLabel = language.pick("Wallet & Home", "वॉलेट और होम", "Wallet & Home"),
        accent = PurpleAccent,
        scene = WalkthroughScene.STUDENT_PLAN_REFERRAL,
        activeNavIndex = 0
    ),
    GuideStep(
        title = language.pick(
            "4. Daily Study Goal & Exam Prep Quizzes",
            "4. दैनिक स्टडी गोल और परीक्षा क्विज़",
            "4. Daily Study Goal & Exam Prep Quiz"
        ),
        subtitle = language.pick(
            "Unlocks right after cash admission is activated",
            "कैश एडमिशन एक्टिवेट होते ही अनलॉक होता है",
            "Cash admission activate hote hi unlock hota hai"
        ),
        description = language.pick(
            "Once your Library Owner confirms cash admission, open Prep to practice free daily quizzes for UPSC, SSC, Banking, MP Police & NEET and track your daily study hours.",
            "लाइब्रेरी ओनर द्वारा कैश एडमिशन एक्टिवेट होने के बाद, Prep टैब में UPSC, SSC, Banking, MP Police व NEET के फ्री डेली क्विज़ हल करें।",
            "Library Owner cash admission activate karte hi Prep tab unlock ho jata hai — UPSC, SSC, Banking, MP Police & NEET ke free daily quiz solve karein."
        ),
        tapHereLabel = language.pick("Prep Tab", "तैयारी टैब", "Prep Tab"),
        accent = TealTertiary,
        scene = WalkthroughScene.STUDENT_STUDY_QUIZ,
        activeNavIndex = 2
    ),
    GuideStep(
        title = language.pick(
            "5. StudySpace AI, Library Chat & WhatsApp Help",
            "5. StudySpace AI, लाइब्रेरी चैट व WhatsApp सपोर्ट",
            "5. StudySpace AI, Library Chat & WhatsApp Support"
        ),
        subtitle = language.pick(
            "AI & Chat unlock with active seat • WhatsApp Owner in Profile",
            "एक्टिव सीट पर AI व चैट • Profile में WhatsApp सपोर्ट",
            "Active seat par AI & Chat • Profile me WhatsApp Owner"
        ),
        description = language.pick(
            "Tap Ask AI for instant exam doubts, use Library Chat for queries/complaints once your seat is active, or tap WhatsApp Library Owner in Profile anytime for quick support.",
            "सक्रिय सीट के साथ पढ़ाई के सवालों के लिए Ask AI और शिकायत के लिए Library Chat उपयोग करें, या Profile में WhatsApp Library Owner से तुरंत संपर्क करें।",
            "Active seat ke sath Ask AI aur Library Chat use karein, ya Profile me WhatsApp Library Owner button se direct baat karein."
        ),
        tapHereLabel = language.pick("Home & Profile", "होम व प्रोफ़ाइल", "Home & Profile"),
        accent = StatusInfo,
        scene = WalkthroughScene.STUDENT_AI_CHAT,
        activeNavIndex = 4
    )
)

package com.example.ui.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamCatalog
import com.example.data.model.ExamQuizQuestion
import com.example.data.model.StudentStudyGoal
import com.example.data.model.UiState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.PendingConfirmation
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.StudySpaceCard
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentExamPrepScreen(
    studyGoal: StudentStudyGoal,
    quizState: UiState<List<ExamQuizQuestion>>?,
    onSaveGoalConfig: (
        targetExam: String,
        selectedSubject: String,
        language: String,
        dailyGoalMinutes: Long,
        dailyQuizTarget: Long
    ) -> Unit,
    onLogStudyMinutes: (Long) -> Unit,
    onStartQuiz: (exam: String, subject: String, language: String) -> Unit,
    onRecordQuizResult: (questionsCount: Int, correctCount: Int) -> Unit,
    onClearQuiz: () -> Unit
) {
    var initializedFromGoal by rememberSaveable { mutableStateOf(false) }
    var selectedExamChip by rememberSaveable { mutableStateOf("MP Police") }
    var customExamName by rememberSaveable { mutableStateOf("") }
    var selectedSubject by rememberSaveable { mutableStateOf("MP GK & Current Affairs") }
    var customTopic by rememberSaveable { mutableStateOf("") }
    var selectedLanguage by rememberSaveable { mutableStateOf("English") }

    LaunchedEffect(studyGoal.userId, studyGoal.targetExam, studyGoal.selectedSubject, studyGoal.language) {
        if (!initializedFromGoal && studyGoal.userId.isNotBlank()) {
            val standard = ExamCatalog.exams.any {
                it != "Other" && it.equals(studyGoal.targetExam, ignoreCase = true)
            }
            val matchedExam = if (standard) {
                ExamCatalog.exams.first { it.equals(studyGoal.targetExam, ignoreCase = true) }
            } else {
                "Other"
            }
            selectedExamChip = matchedExam
            customExamName = if (standard) "" else studyGoal.targetExam
            val subjects = ExamCatalog.subjectsForExam(matchedExam)
            selectedSubject = if (subjects.contains(studyGoal.selectedSubject)) {
                studyGoal.selectedSubject
            } else {
                subjects.first()
            }
            selectedLanguage = if (studyGoal.language == "Hindi") "Hindi" else "English"
            initializedFromGoal = true
        }
    }

    val effectiveExam = if (selectedExamChip == "Other") {
        customExamName.trim().ifBlank { "Competitive Exam" }
    } else {
        selectedExamChip
    }

    val subjectsForSelected = remember(selectedExamChip) {
        ExamCatalog.subjectsForExam(selectedExamChip)
    }

    // Live study timer state
    var timerRunning by rememberSaveable { mutableStateOf(false) }
    var elapsedSeconds by rememberSaveable { mutableLongStateOf(0L) }
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        onDismiss = { pendingConfirm = null }
    )

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1000L)
            elapsedSeconds += 1L
        }
    }

    if (showEditGoalDialog) {
        EditDailyStudyGoalDialog(
            currentGoalMinutes = studyGoal.dailyGoalMinutes,
            currentQuizTarget = studyGoal.dailyQuizTarget,
            onDismiss = { showEditGoalDialog = false },
            onSave = { goalMins, quizTarget ->
                onSaveGoalConfig(
                    effectiveExam,
                    customTopic.trim().ifBlank { selectedSubject },
                    selectedLanguage,
                    goalMins,
                    quizTarget
                )
                showEditGoalDialog = false
            }
        )
    }

    val effectiveSubject = customTopic.trim().ifBlank { selectedSubject }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Daily Study Goal & Live Study Timer
        item {
            DailyStudyGoalAndTimerCard(
                studyGoal = studyGoal,
                timerRunning = timerRunning,
                elapsedSeconds = elapsedSeconds,
                onToggleTimer = { timerRunning = !timerRunning },
                onSaveTimerSession = {
                    val mins = ((elapsedSeconds + 30L) / 60L).coerceAtLeast(1L)
                    pendingConfirm = PendingConfirmation(
                        title = "Save Study Session?",
                        message = "Log $mins minute(s) to today's study progress and reset the stopwatch?",
                        onConfirm = {
                            timerRunning = false
                            elapsedSeconds = 0L
                            onLogStudyMinutes(mins)
                        }
                    )
                },
                onResetTimer = {
                    pendingConfirm = PendingConfirmation(
                        title = "Reset Study Timer?",
                        message = "Discard the current stopwatch time without saving?",
                        isDestructive = true,
                        onConfirm = {
                            timerRunning = false
                            elapsedSeconds = 0L
                        }
                    )
                },
                onQuickAddMinutes = { mins ->
                    pendingConfirm = PendingConfirmation(
                        title = "Add Study Time?",
                        message = "Add $mins minute(s) to today's study progress?",
                        onConfirm = { onLogStudyMinutes(mins) }
                    )
                },
                onEditGoal = { showEditGoalDialog = true }
            )
        }

        // 2. Active Quiz Session OR Exam & Subject Selector
        when (quizState) {
            null -> {
                item {
                    StudySpaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(
                                title = "Competitive Exam Quiz",
                                subtitle = "Pick your exam & subject to practice fresh MCQs",
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(text = "AI Coach", tone = StatusTone.PURPLE)
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "1. Which exam are you preparing for?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExamCatalog.exams.forEach { exam ->
                                FilterChip(
                                    selected = selectedExamChip == exam,
                                    onClick = {
                                        selectedExamChip = exam
                                        val nextSubjects = ExamCatalog.subjectsForExam(exam)
                                        selectedSubject = nextSubjects.first()
                                    },
                                    label = { Text(exam) },
                                    modifier = Modifier.testTag("exam_chip_${exam.lowercase().replace(" ", "_")}")
                                )
                            }
                        }

                        if (selectedExamChip == "Other") {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customExamName,
                                onValueChange = { customExamName = it.take(60) },
                                label = { Text("Enter Your Exam Name") },
                                placeholder = { Text("e.g. MP Patwari, MP SI, NDA, CTET, GATE") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_exam_input"),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "2. Choose Subject",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subjectsForSelected.forEach { subj ->
                                FilterChip(
                                    selected = selectedSubject == subj && customTopic.isBlank(),
                                    onClick = {
                                        selectedSubject = subj
                                        customTopic = ""
                                    },
                                    label = { Text(subj) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = customTopic,
                            onValueChange = { customTopic = it.take(60) },
                            label = { Text("Or enter specific topic (optional)") },
                            placeholder = { Text("e.g. Indian Constitution, Percentage, MP Rivers") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "3. Quiz Language",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("English", "Hindi").forEach { lang ->
                                FilterChip(
                                    selected = selectedLanguage == lang,
                                    onClick = { selectedLanguage = lang },
                                    label = { Text(if (lang == "Hindi") "हिंदी (Hindi)" else "English") },
                                    modifier = Modifier.testTag("quiz_lang_${lang.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        PrimaryActionButton(
                            text = "Start 5-Question Quiz ($effectiveExam)",
                            testTagName = "student_start_quiz_button",
                            onClick = {
                                onStartQuiz(effectiveExam, effectiveSubject, selectedLanguage)
                            }
                        )
                    }
                }
            }

            is UiState.Loading -> {
                item {
                    StudySpaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = IndigoPrimary)
                            Text(
                                text = "Generating $effectiveExam Quiz...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Preparing 5 exam-level questions on $effectiveSubject ($selectedLanguage)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = onClearQuiz) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }

            is UiState.Error -> {
                item {
                    StudySpaceCard {
                        ErrorBanner(message = quizState.message)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onClearQuiz,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Change Topic")
                            }
                            Button(
                                onClick = {
                                    onStartQuiz(effectiveExam, effectiveSubject, selectedLanguage)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_retry_quiz_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry Quiz")
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                item {
                    InteractiveQuizPlayerCard(
                        examName = effectiveExam,
                        subjectName = effectiveSubject,
                        questions = quizState.data,
                        onQuizCompleted = onRecordQuizResult,
                        onPlayAnotherQuiz = {
                            onStartQuiz(effectiveExam, effectiveSubject, selectedLanguage)
                        },
                        onChangeTopic = {
                            pendingConfirm = PendingConfirmation(
                                title = "Exit Current Quiz?",
                                message = "Leave this quiz and return to Exam & Subject selection?",
                                onConfirm = onClearQuiz
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyStudyGoalAndTimerCard(
    studyGoal: StudentStudyGoal,
    timerRunning: Boolean,
    elapsedSeconds: Long,
    onToggleTimer: () -> Unit,
    onSaveTimerSession: () -> Unit,
    onResetTimer: () -> Unit,
    onQuickAddMinutes: (Long) -> Unit,
    onEditGoal: () -> Unit
) {
    val studyProgress = (studyGoal.todayStudiedMinutes.toFloat() / studyGoal.dailyGoalMinutes.coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)
    val quizProgress = (studyGoal.todayQuizzesCompleted.toFloat() / studyGoal.dailyQuizTarget.coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)
    val accuracyPct = if (studyGoal.totalQuizzesAttempted > 0L) {
        ((studyGoal.totalCorrectAnswers * 100L) / studyGoal.totalQuizzesAttempted).toInt()
    } else 0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GradientBannerCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's Study Goal",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Target: ${studyGoal.targetExam} • Accuracy $accuracyPct%",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                OutlinedButton(
                    onClick = onEditGoal,
                    modifier = Modifier.testTag("student_edit_goal_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Set goal", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Set Goal", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Study Time Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Study Time",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    text = "${formatMinutesLabel(studyGoal.todayStudiedMinutes)} / ${formatMinutesLabel(studyGoal.dailyGoalMinutes)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { studyProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quiz Question Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Daily Quiz Target",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    text = "${studyGoal.todayQuizzesCompleted} / ${studyGoal.dailyQuizTarget} Qs (${studyGoal.todayCorrectAnswers} correct)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { quizProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = Color(0xFFA7F3D0),
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }

        // Live Study Timer Card
        StudySpaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Study timer",
                        tint = IndigoPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Study Timer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (timerRunning) "Focus session running..." else "Track self-study or add quick time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = formatStopwatch(elapsedSeconds),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (timerRunning) StatusSuccess else IndigoPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onToggleTimer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("student_timer_toggle_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (timerRunning) "Pause" else "Start",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (timerRunning) "Pause" else if (elapsedSeconds > 0) "Resume" else "Start")
                }

                if (elapsedSeconds > 0L) {
                    Button(
                        onClick = onSaveTimerSession,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("student_timer_save_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Time")
                    }
                    OutlinedButton(
                        onClick = onResetTimer,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Reset", modifier = Modifier.size(18.dp))
                    }
                } else {
                    OutlinedButton(
                        onClick = { onQuickAddMinutes(15L) },
                        modifier = Modifier.testTag("student_quick_add_15m"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+15m")
                    }
                    OutlinedButton(
                        onClick = { onQuickAddMinutes(30L) },
                        modifier = Modifier.testTag("student_quick_add_30m"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("+30m")
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveQuizPlayerCard(
    examName: String,
    subjectName: String,
    questions: List<ExamQuizQuestion>,
    onQuizCompleted: (Int, Int) -> Unit,
    onPlayAnotherQuiz: () -> Unit,
    onChangeTopic: () -> Unit
) {
    var currentIndex by remember(questions) { mutableIntStateOf(0) }
    var selectedOption by remember(questions, currentIndex) { mutableStateOf<Int?>(null) }
    var correctCount by remember(questions) { mutableIntStateOf(0) }
    var finished by remember(questions) { mutableStateOf(false) }

    if (questions.isEmpty()) {
        StudySpaceCard {
            ErrorBanner(message = "No questions loaded. Please try again.")
            Spacer(modifier = Modifier.height(10.dp))
            Button(onClick = onPlayAnotherQuiz, modifier = Modifier.fillMaxWidth()) {
                Text("Generate Quiz Again")
            }
        }
        return
    }

    if (finished) {
        val accuracy = ((correctCount * 100) / questions.size).coerceIn(0, 100)
        StudySpaceCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "Quiz complete",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quiz Completed!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$examName • $subjectName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "$correctCount / ${questions.size}",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = IndigoPrimary
                )
                Text(
                    text = "Accuracy: $accuracy% • Added to Today's Goal",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusSuccess,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(18.dp))
                PrimaryActionButton(
                    text = "Play Next 5 Questions",
                    testTagName = "student_quiz_play_again_button",
                    onClick = onPlayAnotherQuiz
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onChangeTopic,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Change Exam or Subject")
                }
            }
        }
        return
    }

    val currentQ = questions[currentIndex]
    val optionLabels = listOf("A", "B", "C", "D")

    StudySpaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$examName • $subjectName",
                    style = MaterialTheme.typography.labelMedium,
                    color = PurpleAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Question ${currentIndex + 1} of ${questions.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(
                text = "Score: $correctCount",
                tone = StatusTone.SUCCESS
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = IndigoPrimary
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = currentQ.question,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            currentQ.options.forEachIndexed { idx, optionText ->
                val isAnswered = selectedOption != null
                val isSelected = selectedOption == idx
                val isCorrect = idx == currentQ.correctIndex

                val containerColor = when {
                    !isAnswered -> MaterialTheme.colorScheme.surface
                    isCorrect -> StatusSuccessBg
                    isSelected -> StatusErrorBg
                    else -> MaterialTheme.colorScheme.surface
                }
                val borderColor = when {
                    !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                    isCorrect -> StatusSuccess
                    isSelected -> StatusError
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val textColor = when {
                    !isAnswered -> MaterialTheme.colorScheme.onSurface
                    isCorrect -> StatusSuccess
                    isSelected -> StatusError
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Surface(
                    onClick = {
                        if (!isAnswered) {
                            selectedOption = idx
                            if (idx == currentQ.correctIndex) {
                                correctCount += 1
                            }
                        }
                    },
                    enabled = !isAnswered,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_option_$idx"),
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = BorderStroke(if (isAnswered && (isCorrect || isSelected)) 1.5.dp else 1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAnswered && isCorrect) StatusSuccess
                            else if (isAnswered && isSelected) StatusError
                            else IndigoPrimary.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = optionLabels.getOrElse(idx) { "${idx + 1}" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAnswered && (isCorrect || isSelected)) Color.White else IndigoPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected || (isAnswered && isCorrect)) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAnswered && isCorrect) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Correct",
                                tint = StatusSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedOption != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Explanation",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedOption == currentQ.correctIndex) "Correct Answer!" else "Explanation",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedOption == currentQ.correctIndex) StatusSuccess else IndigoPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentQ.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            val isLast = currentIndex == questions.lastIndex
            PrimaryActionButton(
                text = if (isLast) "Finish & Save Score" else "Next Question",
                testTagName = "student_quiz_next_button",
                onClick = {
                    if (isLast) {
                        finished = true
                        onQuizCompleted(questions.size, correctCount)
                    } else {
                        currentIndex += 1
                        selectedOption = null
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = onChangeTopic,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Exit Quiz")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditDailyStudyGoalDialog(
    currentGoalMinutes: Long,
    currentQuizTarget: Long,
    onDismiss: () -> Unit,
    onSave: (goalMinutes: Long, quizTarget: Long) -> Unit
) {
    var selectedHours by remember { mutableStateOf((currentGoalMinutes / 60L).coerceIn(1L, 12L)) }
    var selectedQuizTarget by remember { mutableStateOf(currentQuizTarget.coerceIn(5L, 100L)) }
    var pendingConfirm by remember { mutableStateOf<PendingConfirmation?>(null) }

    ConfirmActionDialog(
        pending = pendingConfirm,
        onDismiss = { pendingConfirm = null }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Quiz, contentDescription = "Daily goal", tint = IndigoPrimary) },
        title = { Text("Set Daily Study Goal", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Daily Self-Study Hours",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1L, 2L, 3L, 4L, 6L, 8L, 10L).forEach { hrs ->
                        FilterChip(
                            selected = selectedHours == hrs,
                            onClick = { selectedHours = hrs },
                            label = { Text("${hrs}h") }
                        )
                    }
                }

                Text(
                    text = "Daily Quiz Questions Target",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(5L, 10L, 15L, 20L, 30L, 50L).forEach { count ->
                        FilterChip(
                            selected = selectedQuizTarget == count,
                            onClick = { selectedQuizTarget = count },
                            label = { Text("$count Qs") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    pendingConfirm = PendingConfirmation(
                        title = "Save Daily Study Goal?",
                        message = "Set your daily target to ${selectedHours}h study time and $selectedQuizTarget quiz questions?",
                        onConfirm = { onSave(selectedHours * 60L, selectedQuizTarget) }
                    )
                },
                modifier = Modifier.testTag("save_daily_goal_dialog_button")
            ) {
                Text("Save Goal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun formatMinutesLabel(totalMinutes: Long): String {
    val safe = totalMinutes.coerceAtLeast(0L)
    val hrs = safe / 60L
    val mins = safe % 60L
    return when {
        hrs == 0L -> "${mins}m"
        mins == 0L -> "${hrs}h"
        else -> "${hrs}h ${mins}m"
    }
}

private fun formatStopwatch(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

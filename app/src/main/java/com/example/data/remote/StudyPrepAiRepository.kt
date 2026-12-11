package com.example.data.remote

import android.util.Log
import com.example.data.model.ExamQuizQuestion
import com.example.data.model.StudentStudyGoal
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudyAiMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class StudyPrepAiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val quizSchema = Schema.obj(
        mapOf(
            "questions" to Schema.array(
                Schema.obj(
                    mapOf(
                        "question" to Schema.string("Clear competitive exam MCQ question text."),
                        "options" to Schema.array(
                            Schema.string("An answer option"),
                            description = "Exactly 4 distinct answer choices."
                        ),
                        "correctIndex" to Schema.integer("Zero-based index (0, 1, 2, or 3) of the correct option."),
                        "explanation" to Schema.string("Concise 1-2 sentence explanation for the correct answer.")
                    )
                ),
                description = "Exactly 5 competitive exam multiple-choice questions."
            )
        )
    )

    private val studyHelperSystemInstruction = content {
        text(
            "You are StudySpace AI, an expert, friendly, and highly accurate study tutor for Indian students " +
                "preparing for school, college, and competitive exams (MP Police, UPSC, MPPSC, SSC, Banking, " +
                "Railways, State PSC, NEET, JEE, etc.). " +
                "Always reply in the exact language the student uses (Hindi, Hinglish, or English). " +
                "Give direct, accurate, complete, exam-focused answers with clear steps, formulas, or examples. " +
                "FORMATTING RULES (STRICT): Never output raw markdown dividers like '***' or '---', never use '###' hashes, " +
                "never use markdown tables, and never wrap text in triple asterisks '***'. " +
                "Instead, write clean short section titles followed by a colon, numbered steps (1., 2., 3.), " +
                "and clean bullet points using '• '."
        )
    }

    private val libraryGrowthSystemInstruction = content {
        text(
            "You are StudySpace Growth Advisor, a practical business and student-marketing coach for Indian " +
                "self-study library and reading room owners. " +
                "Reply in the same language the owner uses (Hindi, Hinglish, or English). " +
                "Give realistic, low-cost, high-impact strategies tailored to Indian towns and cities: " +
                "WhatsApp marketing, ready-to-send promotional messages, student referral schemes, coaching institute tie-ups, " +
                "morning/afternoon/night shift pricing, free 1-day trial passes, exam-season batches, and improving net profit. " +
                "FORMATTING RULES (STRICT): Never output '***', '---', '###', backticks, or markdown tables. " +
                "Use clear short headings with a colon, numbered action steps (1., 2., 3.), and clean '• ' bullet points."
        )
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fallbackPlainQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val primaryStudyChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = studyHelperSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackStudyChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = studyHelperSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val primaryGrowthAdvisorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = libraryGrowthSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackGrowthAdvisorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = libraryGrowthSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isHardAuthOrPolicyError(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase(Locale.US)
        return "app check" in msg ||
            Regex("\\b(?:401|403)\\b").containsMatchIn(msg) ||
            "api key" in msg
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isHardAuthOrPolicyError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        val className = e::class.java.simpleName
        if (className.contains("ResponseStopped") ||
            className.contains("Serialization") ||
            className.contains("InvalidState")
        ) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if (NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(25_000L) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w("StudyPrepAI", "Primary model timed out after 25s; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w("StudyPrepAI", "Primary model hit recoverable error (${e.message}); falling back", e)
        }
        return withTimeout(35_000L) { block(fallback) }
    }

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun observeStudyGoal(userId: String): Flow<StudentStudyGoal> = flow {
        if (userId.isBlank()) {
            emit(StudentStudyGoal(todayDateKey = todayKey()))
            return@flow
        }
        val path = "users/$userId/studyGoals/current"
        emitAll(
            db.collection("users").document(userId)
                .collection("studyGoals").document("current")
                .snapshots()
                .map { snap ->
                    val raw = if (snap.exists()) {
                        snap.toObject(StudentStudyGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: StudentStudyGoal(userId = userId)
                    } else {
                        StudentStudyGoal(userId = userId)
                    }
                    val today = todayKey()
                    if (raw.todayDateKey != today) {
                        raw.copy(
                            todayDateKey = today,
                            todayStudiedMinutes = 0L,
                            todayQuizzesCompleted = 0L,
                            todayCorrectAnswers = 0L
                        )
                    } else raw
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStudyGoal(goal: StudentStudyGoal): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in first."))
        val path = "users/$uid/studyGoals/current"
        return try {
            val today = todayKey()
            val normalizedTodayStudied = if (goal.todayDateKey == today) goal.todayStudiedMinutes else 0L
            val normalizedTodayQuizzes = if (goal.todayDateKey == today) goal.todayQuizzesCompleted else 0L
            val normalizedTodayCorrect = if (goal.todayDateKey == today) {
                goal.todayCorrectAnswers.coerceIn(0L, normalizedTodayQuizzes)
            } else 0L
            val totalAttempted = goal.totalQuizzesAttempted.coerceAtLeast(normalizedTodayQuizzes)
            val totalCorrect = goal.totalCorrectAnswers.coerceIn(0L, totalAttempted)

            val cleanExam = goal.targetExam.trim().ifBlank { "MP Police" }.take(80)
            val cleanSubject = goal.selectedSubject.trim().ifBlank { "General Knowledge" }.take(80)
            val cleanLang = if (goal.language == "Hindi") "Hindi" else "English"

            db.collection("users").document(uid)
                .collection("studyGoals").document("current")
                .set(
                    mapOf(
                        "userId" to uid,
                        "targetExam" to cleanExam,
                        "selectedSubject" to cleanSubject,
                        "language" to cleanLang,
                        "dailyGoalMinutes" to goal.dailyGoalMinutes.coerceIn(15L, 1440L),
                        "dailyQuizTarget" to goal.dailyQuizTarget.coerceIn(5L, 500L),
                        "todayDateKey" to today,
                        "todayStudiedMinutes" to normalizedTodayStudied.coerceIn(0L, 1440L),
                        "todayQuizzesCompleted" to normalizedTodayQuizzes.coerceIn(0L, 2000L),
                        "todayCorrectAnswers" to normalizedTodayCorrect,
                        "totalQuizzesAttempted" to totalAttempted,
                        "totalCorrectAnswers" to totalCorrect,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Generates authentic competitive exam MCQs using Firebase AI Logic (Gemini).
     * Automatically cascades across gemini-4-hydrogen (structured schema) ->
     * gemini-3.5-flash-lite (structured schema) -> gemini-3.5-flash-lite (plain JSON)
     * so timeouts, token stops, or schema hiccups never break student quizzes.
     */
    suspend fun generateExamQuiz(
        targetExam: String,
        subject: String,
        language: String,
        questionCount: Int = 5
    ): Result<List<ExamQuizQuestion>> {
        val cleanExam = targetExam.trim().ifBlank { "MP Police" }
        val cleanSubject = subject.trim().ifBlank { "General Knowledge" }
        val cleanLang = if (language.equals("Hindi", ignoreCase = true)) "Hindi (Devanagari script)" else "English"

        val structuredPrompt = """
            You are an expert Indian competitive exam coach preparing questions for "$cleanExam".
            Generate exactly $questionCount high-quality, exam-level multiple-choice questions on the subject: "$cleanSubject".
            Language: Write all questions, options, and explanations in $cleanLang.
            Rules:
            - Match the exact syllabus and difficulty pattern of $cleanExam.
            - Provide exactly 4 clear, distinct options per question.
            - Ensure factually accurate answers and a brief 1-2 sentence explanation for each answer.
            - Avoid repeating trivial questions; cover varied important topics from $cleanSubject.
        """.trimIndent()

        val plainJsonPrompt = """
            $structuredPrompt
            Return ONLY valid JSON with this exact structure and nothing else:
            {"questions":[{"question":"...","options":["...","...","...","..."],"correctIndex":0,"explanation":"..."}]}
            Make sure correctIndex is an integer 0, 1, 2, or 3 matching the correct option.
        """.trimIndent()

        val attempts: List<Triple<String, GenerativeModel, Pair<Long, String>>> = listOf(
            Triple("primary-schema", primaryQuizModel, 25_000L to structuredPrompt),
            Triple("fallback-schema", fallbackQuizModel, 30_000L to structuredPrompt),
            Triple("fallback-plain", fallbackPlainQuizModel, 30_000L to plainJsonPrompt)
        )

        var lastError: Exception? = null
        var sawTimeout = false

        for ((label, model, configPair) in attempts) {
            val (timeoutMs, prompt) = configPair
            try {
                val rawJson = withTimeout(timeoutMs) {
                    val sb = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                    sb.toString()
                }
                val parsed = parseQuestionsJson(rawJson)
                if (parsed.isNotEmpty()) {
                    return Result.success(parsed)
                }
                Log.w("StudyPrepAI", "Quiz attempt '$label' returned unparseable/empty JSON (${rawJson.take(180)}); trying next fallback")
                lastError = IllegalStateException("Could not parse quiz questions. Please tap Retry.")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                sawTimeout = true
                lastError = e
                Log.w("StudyPrepAI", "Quiz attempt '$label' timed out after ${timeoutMs}ms; trying next fallback", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("StudyPrepAI", "Quiz attempt '$label' failed: ${e.message}", e)
                lastError = e
                if (isHardAuthOrPolicyError(e)) {
                    break
                }
            }
        }

        val err = lastError
        return if (sawTimeout && err is TimeoutCancellationException) {
            Result.failure(IllegalStateException("Quiz generation timed out. Check your internet and tap Retry."))
        } else {
            Result.failure(
                IllegalStateException(
                    err?.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Unable to generate quiz right now. Please check internet and retry."
                )
            )
        }
    }

    /**
     * Multi-turn streaming AI Study Helper for students to ask exam, syllabus,
     * concept, or general study questions (free-tier Firebase AI Logic).
     */
    suspend fun askStudyAssistant(
        history: List<StudyAiMessage>,
        question: String,
        targetExamHint: String = "",
        onPartialUpdate: (String) -> Unit
    ): Result<String> {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) {
            return Result.failure(IllegalArgumentException("Please type a study question."))
        }

        val chatHistory = history.takeLast(12).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val promptToSend = if (chatHistory.isEmpty() && targetExamHint.isNotBlank()) {
            "[Student target exam context: $targetExamHint]\n$cleanQuestion"
        } else {
            cleanQuestion
        }

        return try {
            val finalReply = runWithFallback(primaryStudyChatModel, fallbackStudyChatModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(promptToSend).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialUpdate(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }

            if (finalReply.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty reply. Please ask again."))
            } else {
                Result.success(finalReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e("StudyPrepAI", "Study AI chat timed out after fallback", e)
            Result.failure(IllegalStateException("AI response timed out. Please check your internet and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("StudyPrepAI", "Study AI chat failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to get AI answer right now. Please retry."))
        }
    }

    /**
     * Multi-turn streaming AI Library Growth Advisor for Library Owners to get actionable
     * student-acquisition, marketing, WhatsApp promotion, and profit-improvement ideas.
     */
    suspend fun askLibraryGrowthAdvisor(
        history: List<StudyAiMessage>,
        question: String,
        libraryContextSummary: String,
        onPartialUpdate: (String) -> Unit
    ): Result<String> {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter your question."))
        }

        val chatHistory = history.takeLast(10).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val promptToSend = if (chatHistory.isEmpty() && libraryContextSummary.isNotBlank()) {
            "[Owner Library Context:\n$libraryContextSummary]\n\nOwner Question: $cleanQuestion"
        } else {
            cleanQuestion
        }

        return try {
            val finalReply = runWithFallback(primaryGrowthAdvisorModel, fallbackGrowthAdvisorModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(promptToSend).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialUpdate(accumulated.toString())
                    }
                }
                accumulated.toString().trim()
            }

            if (finalReply.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty reply. Please try again."))
            } else {
                Result.success(finalReply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e("StudyPrepAI", "Growth Advisor AI timed out after fallback", e)
            Result.failure(IllegalStateException("AI response timed out. Please check your internet and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("StudyPrepAI", "Growth Advisor AI failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to get growth advice right now. Please retry."))
        }
    }

    private fun parseQuestionsJson(raw: String): List<ExamQuizQuestion> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) return emptyList()

        return try {
            val array: JSONArray = when {
                cleaned.startsWith("[") -> {
                    val end = cleaned.lastIndexOf(']')
                    if (end <= 0) return emptyList()
                    JSONArray(cleaned.substring(0, end + 1))
                }
                else -> {
                    val start = cleaned.indexOf('{')
                    val end = cleaned.lastIndexOf('}')
                    if (start < 0 || end <= start) return emptyList()
                    val root = JSONObject(cleaned.substring(start, end + 1))
                    root.optJSONArray("questions") ?: return emptyList()
                }
            }

            val out = mutableListOf<ExamQuizQuestion>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val qText = item.optString("question").trim()
                val optsJson = item.optJSONArray("options") ?: continue
                val options = mutableListOf<String>()
                for (j in 0 until optsJson.length()) {
                    val opt = optsJson.optString(j).trim()
                    if (opt.isNotBlank()) options.add(opt)
                }
                val rawIdx = item.opt("correctIndex")
                val correctIdx = when (rawIdx) {
                    is Number -> rawIdx.toInt()
                    is String -> when (rawIdx.trim().uppercase(Locale.US)) {
                        "A", "0" -> 0
                        "B", "1" -> 1
                        "C", "2" -> 2
                        "D", "3" -> 3
                        else -> rawIdx.trim().toIntOrNull() ?: 0
                    }
                    else -> 0
                }
                val explanation = item.optString("explanation").trim()
                if (qText.isNotBlank() && options.size == 4 && correctIdx in 0..3) {
                    out.add(
                        ExamQuizQuestion(
                            question = qText,
                            options = options,
                            correctIndex = correctIdx,
                            explanation = explanation.ifBlank { "Correct answer is ${options[correctIdx]}." }
                        )
                    )
                }
            }
            out
        } catch (e: Exception) {
            Log.w("StudyPrepAI", "Failed to parse quiz JSON: ${e.message}")
            emptyList()
        }
    }
}

package com.example.ui.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Supported display languages in StudySpace.
 * - ENGLISH: Standard English UI
 * - HINDI: Full Devanagari Hindi UI (हिंदी)
 * - HINGLISH: Conversational Hindi in English script (popular across India)
 */
enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val shortChipLabel: String,
    val scriptBadge: String,
    val description: String,
    val continueButtonLabel: String
) {
    ENGLISH(
        code = "en",
        nativeName = "English",
        englishName = "English",
        shortChipLabel = "EN",
        scriptBadge = "Aa",
        description = "Clean, simple English across all panels",
        continueButtonLabel = "Continue in English"
    ),
    HINDI(
        code = "hi",
        nativeName = "हिंदी",
        englishName = "Hindi",
        shortChipLabel = "हिंदी",
        scriptBadge = "अ",
        description = "पूरा ऐप आसान हिंदी में चलाएं",
        continueButtonLabel = "हिंदी में आगे बढ़ें"
    ),
    HINGLISH(
        code = "hinglish",
        nativeName = "Hinglish",
        englishName = "Hinglish",
        shortChipLabel = "Hi",
        scriptBadge = "Hi",
        description = "Aasaan Hindi — English letters mein",
        continueButtonLabel = "Hinglish Me Aage Badhein"
    );

    fun pick(en: String, hi: String, hinglish: String): String = when (this) {
        ENGLISH -> en
        HINDI -> hi
        HINGLISH -> hinglish
    }

    companion object {
        fun fromCode(raw: String?): AppLanguage {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.code == normalized } ?: ENGLISH
        }
    }
}

/**
 * Persists preferred app language locally in SharedPreferences and exposes reactive StateFlows
 * so changing language updates every open screen immediately without losing navigation or auth state.
 */
object AppLanguageManager {
    private const val PREFS_NAME = "studyspace_language_prefs"
    private const val KEY_LANGUAGE_CODE = "selected_language_code_v1"
    private const val KEY_INITIAL_SELECTED = "initial_language_selected_v1"

    private val _currentLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _hasSelectedInitialLanguage = MutableStateFlow(false)
    val hasSelectedInitialLanguage: StateFlow<Boolean> = _hasSelectedInitialLanguage.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedCode = prefs.getString(KEY_LANGUAGE_CODE, null)
        val initialSelected = prefs.getBoolean(KEY_INITIAL_SELECTED, false)
        _currentLanguage.value = AppLanguage.fromCode(savedCode)
        _hasSelectedInitialLanguage.value = initialSelected
        initialized = true
    }

    fun selectLanguage(
        context: Context,
        language: AppLanguage,
        markInitialSelected: Boolean = true
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_LANGUAGE_CODE, language.code)
            if (markInitialSelected) {
                putBoolean(KEY_INITIAL_SELECTED, true)
            }
        }.apply()
        _currentLanguage.value = language
        if (markInitialSelected) {
            _hasSelectedInitialLanguage.value = true
        }
        initialized = true
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.ENGLISH }
val LocalAppStrings = compositionLocalOf { AppStrings.forLanguage(AppLanguage.ENGLISH) }

@Composable
fun tr(en: String, hi: String, hinglish: String): String =
    LocalAppLanguage.current.pick(en, hi, hinglish)

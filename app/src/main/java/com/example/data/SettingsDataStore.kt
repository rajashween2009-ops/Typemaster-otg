package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppSettings
import com.example.domain.DraftSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "typemaster_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val STOP_ON_ERROR = booleanPreferencesKey("stop_on_error")
        val ALLOW_BACKSPACE = booleanPreferencesKey("allow_backspace")
        val SHOW_KEYBOARD_GUIDE = booleanPreferencesKey("show_keyboard_guide")
        val SHOW_FINGER_HINTS = booleanPreferencesKey("show_finger_hints")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val LANGUAGE = stringPreferencesKey("language")
        val DRAFT_SESSION = stringPreferencesKey("draft_session_json")
        val UNLOCKED_THROUGH_LESSON = intPreferencesKey("unlocked_through_lesson")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
            typingFontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 22,
            typingFontFamily = prefs[Keys.FONT_FAMILY] ?: "jetbrains_mono",
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            stopOnError = prefs[Keys.STOP_ON_ERROR] ?: false,
            allowBackspace = prefs[Keys.ALLOW_BACKSPACE] ?: true,
            showKeyboardGuide = prefs[Keys.SHOW_KEYBOARD_GUIDE] ?: true,
            showFingerHints = prefs[Keys.SHOW_FINGER_HINTS] ?: true,
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 15,
            language = prefs[Keys.LANGUAGE] ?: "en",
        )
    }

    val unlockedThroughLessonFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.UNLOCKED_THROUGH_LESSON] ?: 1
    }

    val draftSessionFlow: Flow<DraftSession?> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.DRAFT_SESSION] ?: return@map null
        runCatching {
            val obj = JSONObject(raw)
            DraftSession(
                mode = obj.getString("mode"),
                sourceId = obj.getString("sourceId"),
                title = obj.getString("title"),
                pageIndex = obj.getInt("pageIndex"),
                text = obj.getString("text"),
                typedText = obj.getString("typedText"),
                elapsedSeconds = obj.getInt("elapsedSeconds"),
                errorCount = obj.getInt("errorCount"),
            )
        }.getOrNull()
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = settingsFlow.first()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = updated.themeMode
            prefs[Keys.FONT_SIZE_SP] = updated.typingFontSizeSp.coerceIn(14, 34)
            prefs[Keys.FONT_FAMILY] = updated.typingFontFamily
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.STOP_ON_ERROR] = updated.stopOnError
            prefs[Keys.ALLOW_BACKSPACE] = updated.allowBackspace
            prefs[Keys.SHOW_KEYBOARD_GUIDE] = updated.showKeyboardGuide
            prefs[Keys.SHOW_FINGER_HINTS] = updated.showFingerHints
            prefs[Keys.DAILY_GOAL_MINUTES] = updated.dailyGoalMinutes.coerceIn(5, 120)
            prefs[Keys.LANGUAGE] = updated.language
        }
    }

    suspend fun setUnlockedThroughLesson(lessonId: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.UNLOCKED_THROUGH_LESSON] ?: 1
            if (lessonId > current) {
                prefs[Keys.UNLOCKED_THROUGH_LESSON] = lessonId.coerceIn(1, 42)
            }
        }
    }

    suspend fun resetUnlockedLesson() {
        context.dataStore.edit { prefs ->
            prefs[Keys.UNLOCKED_THROUGH_LESSON] = 1
        }
    }

    suspend fun saveDraft(draft: DraftSession) {
        val obj = JSONObject().apply {
            put("mode", draft.mode)
            put("sourceId", draft.sourceId)
            put("title", draft.title)
            put("pageIndex", draft.pageIndex)
            put("text", draft.text)
            put("typedText", draft.typedText)
            put("elapsedSeconds", draft.elapsedSeconds)
            put("errorCount", draft.errorCount)
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.DRAFT_SESSION] = obj.toString()
        }
    }

    suspend fun clearDraft() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.DRAFT_SESSION)
        }
    }
}

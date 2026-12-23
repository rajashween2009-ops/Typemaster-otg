package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AchievementEntity
import com.example.data.ContentRepository
import com.example.data.LessonProgressEntity
import com.example.data.SessionEntity
import com.example.data.SettingsDataStore
import com.example.data.TypeMasterDatabase
import com.example.data.TypingRepository
import com.example.domain.ActiveSessionConfig
import com.example.domain.AppSettings
import com.example.domain.Curriculum
import com.example.domain.DashboardStats
import com.example.domain.DraftSession
import com.example.domain.KeyErrorStat
import com.example.domain.ParagraphItem
import com.example.domain.SessionMode
import com.example.domain.SessionResult
import com.example.domain.StoryItem
import com.example.domain.TypingMetrics
import com.example.utils.HardwareKeyboardMonitor
import com.example.utils.KeyboardConnectionState
import com.example.utils.SoundFeedback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Main : AppScreen
    data object Settings : AppScreen
    data class Typing(val config: ActiveSessionConfig, val resumeDraft: DraftSession? = null) : AppScreen
    data class Result(val result: SessionResult, val lastConfig: ActiveSessionConfig) : AppScreen
}

class TypeMasterViewModel(application: Application) : AndroidViewModel(application) {
    private val db = TypeMasterDatabase.getInstance(application)
    private val settingsStore = SettingsDataStore(application)
    val contentRepository = ContentRepository(application, db.seenContentDao())
    val typingRepository = TypingRepository(db, settingsStore)
    val soundFeedback = SoundFeedback(application)
    val keyboardMonitor = HardwareKeyboardMonitor(application)

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Main)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _selectedTab = MutableStateFlow(0) // 0=Home, 1=Lessons, 2=Practice, 3=Reports
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _paragraphs = MutableStateFlow<List<ParagraphItem>>(emptyList())
    val paragraphs: StateFlow<List<ParagraphItem>> = _paragraphs.asStateFlow()

    private val _stories = MutableStateFlow<List<StoryItem>>(emptyList())
    val stories: StateFlow<List<StoryItem>> = _stories.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val unlockedThroughLesson: StateFlow<Int> = settingsStore.unlockedThroughLessonFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

    val draftSession: StateFlow<DraftSession?> = settingsStore.draftSessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sessions: StateFlow<List<SessionEntity>> = typingRepository.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lessonProgress: StateFlow<List<LessonProgressEntity>> = typingRepository.lessonProgressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val keyStats: StateFlow<List<KeyErrorStat>> = typingRepository.keyStatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val achievements: StateFlow<List<AchievementEntity>> = typingRepository.achievementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val keyboardState: StateFlow<KeyboardConnectionState> = keyboardMonitor.state

    val dashboardStats: StateFlow<DashboardStats> = combine(
        sessions,
        lessonProgress,
        settings,
    ) { sList, pList, cfg ->
        typingRepository.computeDashboardStats(sList, pList, cfg.dailyGoalMinutes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    init {
        keyboardMonitor.start()
        viewModelScope.launch {
            _paragraphs.value = contentRepository.getAllParagraphs()
            _stories.value = contentRepository.getAllStories()
        }
    }

    override fun onCleared() {
        keyboardMonitor.stop()
        soundFeedback.release()
        super.onCleared()
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
        if (_currentScreen.value !is AppScreen.Main) {
            _currentScreen.value = AppScreen.Main
        }
    }

    fun openSettings() {
        _currentScreen.value = AppScreen.Settings
    }

    fun navigateBackToMain() {
        _currentScreen.value = AppScreen.Main
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun refreshKeyboardDetection() {
        keyboardMonitor.refresh()
    }

    fun startLesson(lessonId: Int) {
        val lesson = Curriculum.lessonById(lessonId) ?: return
        val config = ActiveSessionConfig(
            mode = SessionMode.LESSON,
            sourceId = "lesson-${lesson.id}",
            title = "Lesson ${lesson.id}: ${lesson.title}",
            subtitle = "Focus: ${lesson.focusKeys}  •  Goal: ${lesson.minWpm} WPM / ${lesson.minAccuracy}%",
            pages = listOf(lesson.text),
            targetAccuracy = lesson.minAccuracy,
            targetWpm = lesson.minWpm,
            lessonId = lesson.id,
            forceDisableBackspace = lesson.allowBackspaceOverride == false,
        )
        _currentScreen.value = AppScreen.Typing(config)
    }

    fun startParagraph(item: ParagraphItem) {
        viewModelScope.launch {
            contentRepository.markSeen(item.id, "paragraph")
            val targetWpm = when (item.difficulty) {
                "easy" -> 20
                "medium" -> 30
                else -> 38
            }
            val config = ActiveSessionConfig(
                mode = SessionMode.PARAGRAPH,
                sourceId = item.id,
                title = "${item.topic.replaceFirstChar { it.uppercase() }} (${item.difficulty.replaceFirstChar { it.uppercase() }})",
                subtitle = "${item.wordCount} words  •  ${item.id.uppercase()}",
                pages = listOf(item.text),
                targetAccuracy = 95,
                targetWpm = targetWpm,
            )
            _currentScreen.value = AppScreen.Typing(config)
        }
    }

    fun startRandomParagraph(difficulty: String? = null) {
        viewModelScope.launch {
            val item = contentRepository.pickRandomParagraph(difficulty)
            startParagraph(item)
        }
    }

    fun startStory(story: StoryItem) {
        viewModelScope.launch {
            contentRepository.markSeen(story.id, "story")
            val targetWpm = when (story.difficulty) {
                "easy" -> 22
                "medium" -> 30
                else -> 36
            }
            val config = ActiveSessionConfig(
                mode = SessionMode.STORY,
                sourceId = story.id,
                title = story.title,
                subtitle = "${story.category.replaceFirstChar { it.uppercase() }}  •  ${story.pages.size} pages  •  ${story.wordCount} words",
                pages = story.pages,
                targetAccuracy = 95,
                targetWpm = targetWpm,
            )
            _currentScreen.value = AppScreen.Typing(config)
        }
    }

    fun startRandomStory() {
        viewModelScope.launch {
            val story = contentRepository.pickRandomStory()
            startStory(story)
        }
    }

    fun startTimedTest(minutes: Int) {
        viewModelScope.launch {
            val pool = contentRepository.getAllParagraphs().shuffled()
            val combined = pool.take(if (minutes >= 5) 8 else if (minutes >= 2) 4 else 2)
                .joinToString(" ") { it.text }
            val mode = when (minutes) {
                1 -> SessionMode.TIMED_1
                2 -> SessionMode.TIMED_2
                else -> SessionMode.TIMED_5
            }
            val config = ActiveSessionConfig(
                mode = mode,
                sourceId = "timed-${minutes}m",
                title = "$minutes-Minute Speed Test",
                subtitle = "Type smoothly until the timer reaches 0:00",
                pages = listOf(combined),
                timeLimitSeconds = minutes * 60,
                targetAccuracy = 95,
                targetWpm = 30,
            )
            _currentScreen.value = AppScreen.Typing(config)
        }
    }

    fun startCustomText(title: String, rawText: String) {
        val cleaned = rawText.trim().replace(Regex("\\s+"), " ")
        if (cleaned.length < 5) {
            showMessage("Please enter at least 5 characters to practice.")
            return
        }
        val config = ActiveSessionConfig(
            mode = SessionMode.CUSTOM,
            sourceId = "custom-${cleaned.hashCode()}",
            title = title.trim().ifBlank { "Custom Practice" },
            subtitle = "${cleaned.split(" ").size} words",
            pages = listOf(cleaned),
            targetAccuracy = 94,
            targetWpm = 20,
        )
        _currentScreen.value = AppScreen.Typing(config)
    }

    fun startErrorDrill() {
        viewModelScope.launch {
            val weak = typingRepository.getWeakestKeys(5)
            val drillText = TypingMetrics.generateErrorDrillText(weak, 24)
            val label = if (weak.isEmpty()) "Home row warm-up" else "Weak keys: ${weak.joinToString(", ") { it.uppercase() }}"
            val config = ActiveSessionConfig(
                mode = SessionMode.ERROR_DRILL,
                sourceId = "error-drill",
                title = "Adaptive Error Drill",
                subtitle = label,
                pages = listOf(drillText),
                targetAccuracy = 96,
                targetWpm = 20,
            )
            _currentScreen.value = AppScreen.Typing(config)
        }
    }

    fun startPlacementTest() {
        val config = ActiveSessionConfig(
            mode = SessionMode.PLACEMENT,
            sourceId = "placement-test",
            title = "Placement Test",
            subtitle = "Skip ahead by proving your accuracy and speed",
            pages = listOf(Curriculum.placementTestText),
            targetAccuracy = 90,
            targetWpm = 22,
        )
        _currentScreen.value = AppScreen.Typing(config)
    }

    fun resumeDraftSession() {
        val draft = draftSession.value ?: return
        val mode = runCatching { SessionMode.valueOf(draft.mode) }.getOrDefault(SessionMode.PARAGRAPH)
        val restoredPages = when (mode) {
            SessionMode.STORY -> stories.value.firstOrNull { it.id == draft.sourceId }?.pages ?: listOf(draft.text)
            else -> listOf(draft.text)
        }
        val config = ActiveSessionConfig(
            mode = mode,
            sourceId = draft.sourceId,
            title = draft.title,
            subtitle = "Resumed session",
            pages = restoredPages,
            targetAccuracy = 95,
            targetWpm = 20,
        )
        _currentScreen.value = AppScreen.Typing(config, resumeDraft = draft)
    }

    fun saveDraft(draft: DraftSession) {
        viewModelScope.launch {
            settingsStore.saveDraft(draft)
        }
    }

    fun discardDraft() {
        viewModelScope.launch {
            settingsStore.clearDraft()
        }
    }

    fun completeSession(
        config: ActiveSessionConfig,
        wpm: Int,
        rawWpm: Int,
        accuracy: Double,
        errorCount: Int,
        charCount: Int,
        durationSeconds: Int,
        keyAttempts: Map<Char, Int>,
        keyErrors: Map<Char, MutableMap<Char, Int>>,
    ) {
        viewModelScope.launch {
            val result = typingRepository.recordSession(
                config = config,
                wpm = wpm,
                rawWpm = rawWpm,
                accuracy = accuracy,
                errorCount = errorCount,
                charCount = charCount,
                durationSeconds = durationSeconds,
                keyAttempts = keyAttempts,
                keyErrors = keyErrors,
            )
            _currentScreen.value = AppScreen.Result(result, config)
        }
    }

    fun retrySession(config: ActiveSessionConfig) {
        _currentScreen.value = AppScreen.Typing(config)
    }

    fun startNextFromResult(result: SessionResult) {
        when (result.mode) {
            SessionMode.LESSON -> {
                val nextId = (result.lessonId ?: 0) + 1
                if (nextId <= Curriculum.lessons.size) {
                    startLesson(nextId)
                } else {
                    navigateBackToMain()
                }
            }
            SessionMode.PARAGRAPH -> startRandomParagraph()
            SessionMode.STORY -> startRandomStory()
            SessionMode.TIMED_1 -> startTimedTest(1)
            SessionMode.TIMED_2 -> startTimedTest(2)
            SessionMode.TIMED_5 -> startTimedTest(5)
            SessionMode.ERROR_DRILL -> startErrorDrill()
            else -> {
                _selectedTab.value = 1
                _currentScreen.value = AppScreen.Main
            }
        }
    }

    suspend fun exportJson(): String = typingRepository.exportJsonBackup()
    suspend fun exportCsv(): String = typingRepository.exportCsv()

    fun importJson(raw: String) {
        viewModelScope.launch {
            typingRepository.importJsonBackup(raw)
                .onSuccess { count -> showMessage("Restored backup ($count sessions imported).") }
                .onFailure { showMessage("Import failed: invalid backup file.") }
        }
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            typingRepository.clearAllProgress()
            showMessage("All progress cleared.")
        }
    }
}

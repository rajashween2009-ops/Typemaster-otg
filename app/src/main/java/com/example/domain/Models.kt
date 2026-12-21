package com.example.domain

enum class SessionMode(val label: String) {
    LESSON("Lesson"),
    PARAGRAPH("Paragraph"),
    STORY("Story"),
    TIMED_1("1 Min Test"),
    TIMED_2("2 Min Test"),
    TIMED_5("5 Min Test"),
    CUSTOM("Custom Text"),
    ERROR_DRILL("Error Drill"),
    PLACEMENT("Placement Test"),
}

enum class FingerZone(val label: String, val shortLabel: String) {
    LEFT_PINKY("Left Pinky", "LP"),
    LEFT_RING("Left Ring", "LR"),
    LEFT_MIDDLE("Left Middle", "LM"),
    LEFT_INDEX("Left Index", "LI"),
    RIGHT_INDEX("Right Index", "RI"),
    RIGHT_MIDDLE("Right Middle", "RM"),
    RIGHT_RING("Right Ring", "RR"),
    RIGHT_PINKY("Right Pinky", "RP"),
    THUMB("Thumb (Space)", "TH"),
}

enum class CharState {
    PENDING,
    CORRECT,
    INCORRECT,
    CURRENT,
}

data class ParagraphItem(
    val id: String,
    val difficulty: String,
    val topic: String,
    val text: String,
    val wordCount: Int,
)

data class StoryItem(
    val id: String,
    val title: String,
    val category: String,
    val difficulty: String,
    val pages: List<String>,
    val wordCount: Int,
)

data class LessonDefinition(
    val id: Int,
    val stage: Int,
    val stageTitle: String,
    val title: String,
    val focusKeys: String,
    val text: String,
    val minAccuracy: Int,
    val minWpm: Int,
    val allowBackspaceOverride: Boolean? = null,
)

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
)

data class KeyMistakeDetail(
    val expected: String,
    val typed: String,
    val count: Int,
)

data class KeyErrorStat(
    val key: String,
    val attempts: Int,
    val errors: Int,
    val confusedWith: Map<String, Int>,
) {
    val errorRate: Float
        get() = if (attempts <= 0) 0f else (errors.toFloat() / attempts.toFloat()).coerceIn(0f, 1f)
}

data class AppSettings(
    val themeMode: String = "system", // system | light | dark
    val typingFontSizeSp: Int = 22,
    val typingFontFamily: String = "jetbrains_mono", // jetbrains_mono | inter | lexend
    val soundEnabled: Boolean = true,
    val stopOnError: Boolean = false,
    val allowBackspace: Boolean = true,
    val showKeyboardGuide: Boolean = true,
    val showFingerHints: Boolean = true,
    val dailyGoalMinutes: Int = 15,
    val language: String = "en",
)

data class ActiveSessionConfig(
    val mode: SessionMode,
    val sourceId: String,
    val title: String,
    val subtitle: String = "",
    val pages: List<String>,
    val timeLimitSeconds: Int = 0, // 0 = untimed
    val targetAccuracy: Int = 90,
    val targetWpm: Int = 15,
    val lessonId: Int? = null,
    val forceDisableBackspace: Boolean = false,
)

data class SessionResult(
    val sessionId: Long,
    val mode: SessionMode,
    val sourceId: String,
    val title: String,
    val wpm: Int,
    val rawWpm: Int,
    val accuracy: Double,
    val errorCount: Int,
    val charCount: Int,
    val durationSeconds: Int,
    val stars: Int,
    val previousBestWpm: Int?,
    val isNewBest: Boolean,
    val passedGoal: Boolean,
    val targetWpm: Int,
    val targetAccuracy: Int,
    val mistakes: List<KeyMistakeDetail>,
    val newlyUnlockedAchievements: List<AchievementDefinition>,
    val placementUnlockedLesson: Int? = null,
    val lessonId: Int? = null,
)

data class DraftSession(
    val mode: String,
    val sourceId: String,
    val title: String,
    val pageIndex: Int,
    val text: String,
    val typedText: String,
    val elapsedSeconds: Int,
    val errorCount: Int,
)

data class DashboardStats(
    val todaySeconds: Int = 0,
    val dailyGoalMinutes: Int = 15,
    val streakDays: Int = 0,
    val bestWpm: Int = 0,
    val averageAccuracy: Double = 0.0,
    val lessonsCompleted: Int = 0,
    val totalLessons: Int = 42,
    val totalSessions: Int = 0,
    val totalCharsTyped: Int = 0,
)

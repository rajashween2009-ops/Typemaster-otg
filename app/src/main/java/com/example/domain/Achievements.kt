package com.example.domain

object Achievements {
    val all: List<AchievementDefinition> = listOf(
        AchievementDefinition("first_session", "First Keystrokes", "Complete your very first practice session.", "Milestone"),
        AchievementDefinition("first_lesson", "Row Starter", "Pass your first structured lesson.", "Curriculum"),
        AchievementDefinition("stage_one", "Home Row Pro", "Complete all 6 Home Row lessons.", "Curriculum"),
        AchievementDefinition("speed_20", "Warming Up", "Reach 20+ net WPM in any session.", "Speed"),
        AchievementDefinition("speed_30", "Cruising Speed", "Reach 30+ net WPM in any session.", "Speed"),
        AchievementDefinition("speed_45", "Swift Fingers", "Reach 45+ net WPM in any session.", "Speed"),
        AchievementDefinition("speed_60", "Keyboard Ace", "Reach 60+ net WPM in any session.", "Speed"),
        AchievementDefinition("acc_95", "Sharp Eye", "Finish a session with 95%+ accuracy.", "Accuracy"),
        AchievementDefinition("acc_99", "Zero-Slip Flow", "Finish a session with 99%+ accuracy (50+ chars).", "Accuracy"),
        AchievementDefinition("streak_3", "3-Day Habit", "Practice 3 consecutive days.", "Consistency"),
        AchievementDefinition("streak_7", "Weekly Rhythm", "Build a 7-day typing streak.", "Consistency"),
        AchievementDefinition("story_reader", "Story Typist", "Complete a multi-page story session.", "Explore"),
    )

    fun evaluateNewUnlocks(
        alreadyUnlockedIds: Set<String>,
        sessionWpm: Int,
        sessionAccuracy: Double,
        sessionChars: Int,
        sessionMode: SessionMode,
        completedLessonIds: Set<Int>,
        streakDays: Int,
        totalSessions: Int,
    ): List<AchievementDefinition> {
        val newly = mutableListOf<AchievementDefinition>()
        fun check(id: String, condition: Boolean) {
            if (condition && id !in alreadyUnlockedIds) {
                all.firstOrNull { it.id == id }?.let { newly.add(it) }
            }
        }
        check("first_session", totalSessions >= 1)
        check("first_lesson", completedLessonIds.isNotEmpty())
        check("stage_one", (1..6).all { it in completedLessonIds })
        check("speed_20", sessionWpm >= 20)
        check("speed_30", sessionWpm >= 30)
        check("speed_45", sessionWpm >= 45)
        check("speed_60", sessionWpm >= 60)
        check("acc_95", sessionAccuracy >= 95.0 && sessionChars >= 30)
        check("acc_99", sessionAccuracy >= 99.0 && sessionChars >= 50)
        check("streak_3", streakDays >= 3)
        check("streak_7", streakDays >= 7)
        check("story_reader", sessionMode == SessionMode.STORY)
        return newly
    }
}

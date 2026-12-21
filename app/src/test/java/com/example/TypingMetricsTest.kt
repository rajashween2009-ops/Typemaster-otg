package com.example

import com.example.domain.Achievements
import com.example.domain.Curriculum
import com.example.domain.FingerZone
import com.example.domain.KeyboardLayout
import com.example.domain.SessionMode
import com.example.domain.TypingMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingMetricsTest {

    @Test
    fun rawWpmUsesFiveCharsPerWord() {
        // 150 chars = 30 words in 60 seconds = 30 WPM
        assertEquals(30, TypingMetrics.calculateRawWpm(150, 60.0))
        // 100 chars = 20 words in 30 seconds = 40 WPM
        assertEquals(40, TypingMetrics.calculateRawWpm(100, 30.0))
        assertEquals(0, TypingMetrics.calculateRawWpm(0, 30.0))
        assertEquals(0, TypingMetrics.calculateRawWpm(50, 0.0))
    }

    @Test
    fun netWpmSubtractsUncorrectedErrorsAndClampsAtZero() {
        assertEquals(28, TypingMetrics.calculateNetWpm(correctChars = 145, uncorrectedErrors = 5, elapsedSeconds = 60.0))
        assertEquals(0, TypingMetrics.calculateNetWpm(correctChars = 2, uncorrectedErrors = 10, elapsedSeconds = 30.0))
    }

    @Test
    fun accuracyComputesPercentageWithOneDecimal() {
        assertEquals(100.0, TypingMetrics.calculateAccuracy(0, 0), 0.01)
        assertEquals(95.0, TypingMetrics.calculateAccuracy(95, 100), 0.01)
        assertEquals(66.7, TypingMetrics.calculateAccuracy(2, 3), 0.01)
    }

    @Test
    fun starsAwardedAccordingToGoals() {
        assertEquals(0, TypingMetrics.calculateStars(wpm = 14, accuracy = 98.0, targetWpm = 15, targetAccuracy = 95))
        assertEquals(0, TypingMetrics.calculateStars(wpm = 35, accuracy = 90.0, targetWpm = 15, targetAccuracy = 95))
        assertEquals(1, TypingMetrics.calculateStars(wpm = 16, accuracy = 95.0, targetWpm = 15, targetAccuracy = 95))
        assertEquals(2, TypingMetrics.calculateStars(wpm = 22, accuracy = 96.5, targetWpm = 15, targetAccuracy = 95))
        assertEquals(3, TypingMetrics.calculateStars(wpm = 32, accuracy = 99.0, targetWpm = 15, targetAccuracy = 95))
    }

    @Test
    fun placementUnlockScalesWithSkill() {
        assertEquals(1, TypingMetrics.evaluatePlacementUnlock(40, 80.0))
        assertEquals(7, TypingMetrics.evaluatePlacementUnlock(16, 90.0))
        assertEquals(13, TypingMetrics.evaluatePlacementUnlock(25, 92.0))
        assertEquals(19, TypingMetrics.evaluatePlacementUnlock(35, 93.0))
        assertEquals(25, TypingMetrics.evaluatePlacementUnlock(48, 95.0))
        assertEquals(31, TypingMetrics.evaluatePlacementUnlock(65, 97.0))
    }

    @Test
    fun curriculumHas42OrderedLessons() {
        assertEquals(42, Curriculum.lessons.size)
        assertEquals((1..42).toList(), Curriculum.lessons.map { it.id })
        assertTrue(Curriculum.lessons.all { it.text.isNotBlank() && it.minWpm > 0 && it.minAccuracy >= 90 })
    }

    @Test
    fun keyboardLayoutProvidesShiftAndFingerHints() {
        val fHint = KeyboardLayout.hintForChar('f')
        assertNotNull(fHint)
        assertFalse(fHint!!.needsShift)
        assertEquals(FingerZone.LEFT_INDEX, fHint.finger)

        val capAHint = KeyboardLayout.hintForChar('A')
        assertNotNull(capAHint)
        assertTrue(capAHint!!.needsShift)
        assertEquals("RSHIFT", capAHint.shiftKeyId)
        assertEquals(FingerZone.LEFT_PINKY, capAHint.finger)

        val qMarkHint = KeyboardLayout.hintForChar('?')
        assertNotNull(qMarkHint)
        assertTrue(qMarkHint!!.needsShift)
        assertEquals("LSHIFT", qMarkHint.shiftKeyId)

        val spaceHint = KeyboardLayout.hintForChar(' ')
        assertNotNull(spaceHint)
        assertEquals(FingerZone.THUMB, spaceHint!!.finger)
    }

    @Test
    fun errorDrillTargetsWeakKeysAndGeneratesWords() {
        val drill = TypingMetrics.generateErrorDrillText(listOf("q", "z"), lengthWords = 20)
        val words = drill.split(" ")
        assertEquals(20, words.size)
        assertTrue(words.any { it.contains("q") || it.contains("z") })
    }

    @Test
    fun achievementsUnlockExpectedBadgesWithoutDuplicates() {
        val unlocked = Achievements.evaluateNewUnlocks(
            alreadyUnlockedIds = setOf("first_session"),
            sessionWpm = 35,
            sessionAccuracy = 96.0,
            sessionChars = 120,
            sessionMode = SessionMode.STORY,
            completedLessonIds = setOf(1),
            streakDays = 3,
            totalSessions = 2,
        ).map { it.id }.toSet()

        assertFalse("first_session" in unlocked)
        assertTrue("first_lesson" in unlocked)
        assertTrue("speed_20" in unlocked)
        assertTrue("speed_30" in unlocked)
        assertTrue("acc_95" in unlocked)
        assertTrue("streak_3" in unlocked)
        assertTrue("story_reader" in unlocked)
    }
}

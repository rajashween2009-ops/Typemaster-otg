package com.example.domain

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Kotlin typing metrics calculator (standard 5 characters = 1 word).
 */
object TypingMetrics {

    fun calculateRawWpm(totalKeystrokes: Int, elapsedSeconds: Double): Int {
        if (totalKeystrokes <= 0 || elapsedSeconds <= 0.0) return 0
        val minutes = max(elapsedSeconds, 1.0) / 60.0
        val raw = (totalKeystrokes / 5.0) / minutes
        return raw.roundToInt().coerceIn(0, 350)
    }

    fun calculateNetWpm(
        correctChars: Int,
        uncorrectedErrors: Int,
        elapsedSeconds: Double,
    ): Int {
        if (elapsedSeconds <= 0.0) return 0
        val minutes = max(elapsedSeconds, 1.0) / 60.0
        val netChars = max(0, correctChars - uncorrectedErrors)
        val wpm = (netChars / 5.0) / minutes
        return wpm.roundToInt().coerceIn(0, 350)
    }

    fun calculateAccuracy(correctKeystrokes: Int, totalKeystrokes: Int): Double {
        if (totalKeystrokes <= 0) return 100.0
        val pct = (correctKeystrokes.toDouble() / totalKeystrokes.toDouble()) * 100.0
        return ((pct * 10.0).roundToInt() / 10.0).coerceIn(0.0, 100.0)
    }

    fun calculateStars(
        wpm: Int,
        accuracy: Double,
        targetWpm: Int,
        targetAccuracy: Int,
    ): Int {
        if (accuracy < targetAccuracy || wpm < targetWpm) {
            return 0
        }
        return when {
            wpm >= targetWpm + 15 && accuracy >= max(98.0, targetAccuracy.toDouble()) -> 3
            wpm >= targetWpm + 6 && accuracy >= max(96.0, targetAccuracy.toDouble()) -> 2
            else -> 1
        }
    }

    fun evaluatePlacementUnlock(wpm: Int, accuracy: Double): Int {
        if (accuracy < 88.0) return 1
        return when {
            wpm >= 60 && accuracy >= 96.0 -> 31
            wpm >= 45 && accuracy >= 94.0 -> 25
            wpm >= 32 && accuracy >= 92.0 -> 19
            wpm >= 22 && accuracy >= 90.0 -> 13
            wpm >= 14 && accuracy >= 88.0 -> 7
            else -> 1
        }
    }

    fun formatDuration(seconds: Int): String {
        val safe = max(0, seconds)
        val mins = safe / 60
        val secs = safe % 60
        return "%d:%02d".format(mins, secs)
    }

    fun formatShortDuration(seconds: Int): String {
        val safe = max(0, seconds)
        val mins = safe / 60
        val secs = safe % 60
        return when {
            mins >= 60 -> "${mins / 60}h ${mins % 60}m"
            mins > 0 -> "${mins}m ${secs}s"
            else -> "${secs}s"
        }
    }

    fun normalizeKeyLabel(ch: Char): String = when (ch) {
        ' ' -> "Space"
        '\n' -> "Enter"
        '\t' -> "Tab"
        else -> ch.toString()
    }

    fun generateErrorDrillText(weakKeys: List<String>, lengthWords: Int = 24): String {
        val sanitized = weakKeys
            .map { it.lowercase() }
            .filter { it.length == 1 && it[0] in 'a'..'z' || it in listOf(";", ".", ",", "'", "/", "-") }
            .distinct()
            .take(5)

        val focus = sanitized.ifEmpty { listOf("a", "s", "d", "f", "j", "k", "l") }
        val poolWords = listOf(
            "ask", "dad", "fall", "glad", "half", "jazz", "keep", "lamp", "mint", "note",
            "open", "park", "quiet", "rain", "soft", "type", "unit", "vast", "warm", "xray",
            "yard", "zero", "quick", "brown", "jumps", "over", "lazy", "crisp", "bright", "stone",
            "cloud", "river", "glass", "spark", "trail", "brush", "clock", "dream", "flame", "guide",
            "heart", "ivory", "jewel", "knock", "lemon", "maple", "north", "ocean", "plant", "quest",
            "ridge", "scale", "trend", "urban", "vivid", "wheel", "yield", "zesty", "focus", "craft",
            "build", "reach", "blend", "shift", "space", "press", "frame", "write", "clean", "sharp",
            "swift", "stead", "trust", "voice", "watch", "young", "amber", "breeze", "cedar", "delta",
            "ember", "frost", "grain", "honor", "index", "joint", "karma", "light", "motor", "novel",
        )

        val matching = poolWords.filter { word -> focus.any { key -> word.contains(key) } }
        val drillWords = mutableListOf<String>()

        // Mix pure pattern groups with real words containing weak keys
        focus.forEachIndexed { idx, key ->
            val partner = focus[(idx + 1) % focus.size]
            if (key[0].isLetter() && partner[0].isLetter()) {
                drillWords.add("$key$key$partner")
                drillWords.add("$partner$key$key")
            }
        }

        val source = matching.ifEmpty { poolWords }
        var pointer = 0
        while (drillWords.size < lengthWords) {
            drillWords.add(source[pointer % source.size])
            pointer++
        }
        return drillWords.take(lengthWords).joinToString(" ")
    }
}

package com.example.data

import com.example.domain.Achievements
import com.example.domain.ActiveSessionConfig
import com.example.domain.Curriculum
import com.example.domain.DashboardStats
import com.example.domain.KeyErrorStat
import com.example.domain.KeyMistakeDetail
import com.example.domain.SessionMode
import com.example.domain.SessionResult
import com.example.domain.TypingMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

class TypingRepository(
    private val db: TypeMasterDatabase,
    private val settingsStore: SettingsDataStore,
) {
    val sessionsFlow: Flow<List<SessionEntity>> = db.sessionDao().observeAll()
    val lessonProgressFlow: Flow<List<LessonProgressEntity>> = db.lessonProgressDao().observeAll()
    val keyStatsFlow: Flow<List<KeyErrorStat>> = db.keyStatDao().observeAll().map { list ->
        list.map { entity ->
            val map = parseIntMap(entity.confusedWithJson)
            KeyErrorStat(
                key = entity.keyChar,
                attempts = entity.totalAttempts,
                errors = entity.errorCount,
                confusedWith = map,
            )
        }
    }
    val achievementsFlow: Flow<List<AchievementEntity>> = db.achievementDao().observeAll()

    suspend fun recordSession(
        config: ActiveSessionConfig,
        wpm: Int,
        rawWpm: Int,
        accuracy: Double,
        errorCount: Int,
        charCount: Int,
        durationSeconds: Int,
        keyAttempts: Map<Char, Int>,
        keyErrors: Map<Char, MutableMap<Char, Int>>,
    ): SessionResult {
        val now = System.currentTimeMillis()
        val prevBest = db.sessionDao().getBestWpmForSource(config.sourceId, config.mode.name)
        val isNewBest = prevBest == null || wpm > prevBest

        val stars = if (config.mode == SessionMode.LESSON) {
            TypingMetrics.calculateStars(wpm, accuracy, config.targetWpm, config.targetAccuracy)
        } else {
            TypingMetrics.calculateStars(wpm, accuracy, config.targetWpm, config.targetAccuracy)
        }
        val passedGoal = wpm >= config.targetWpm && accuracy >= config.targetAccuracy

        val mistakesList = buildMistakesList(keyErrors)
        val mistakesJson = serializeMistakes(mistakesList)

        val sessionId = db.sessionDao().insert(
            SessionEntity(
                mode = config.mode.name,
                sourceId = config.sourceId,
                title = config.title,
                wpm = wpm,
                rawWpm = rawWpm,
                accuracy = accuracy,
                errorCount = errorCount,
                charCount = charCount,
                durationSeconds = durationSeconds,
                stars = stars,
                timestamp = now,
                mistakesJson = mistakesJson,
            )
        )

        // Update lesson progress & unlock next
        var placementUnlocked: Int? = null
        if (config.mode == SessionMode.LESSON && config.lessonId != null) {
            val existing = db.lessonProgressDao().getById(config.lessonId)
            val completedNow = (existing?.completed == true) || passedGoal
            db.lessonProgressDao().upsert(
                LessonProgressEntity(
                    lessonId = config.lessonId,
                    bestWpm = maxOf(existing?.bestWpm ?: 0, wpm),
                    bestAccuracy = maxOf(existing?.bestAccuracy ?: 0.0, accuracy),
                    stars = maxOf(existing?.stars ?: 0, stars),
                    attempts = (existing?.attempts ?: 0) + 1,
                    completed = completedNow,
                    updatedAt = now,
                )
            )
            if (passedGoal && config.lessonId < Curriculum.lessons.size) {
                settingsStore.setUnlockedThroughLesson(config.lessonId + 1)
            }
        } else if (config.mode == SessionMode.PLACEMENT) {
            val unlockTo = TypingMetrics.evaluatePlacementUnlock(wpm, accuracy)
            placementUnlocked = unlockTo
            if (unlockTo > 1) {
                settingsStore.setUnlockedThroughLesson(unlockTo)
                val toUpsert = (1 until unlockTo).map { lid ->
                    val existing = db.lessonProgressDao().getById(lid)
                    existing ?: LessonProgressEntity(
                        lessonId = lid,
                        bestWpm = wpm,
                        bestAccuracy = accuracy,
                        stars = 1,
                        attempts = 0,
                        completed = true,
                        updatedAt = now,
                    )
                }
                db.lessonProgressDao().upsertAll(toUpsert)
            }
        }

        // Update per-key stats
        val existingKeys = db.keyStatDao().getAll().associateBy { it.keyChar }.toMutableMap()
        val updatedEntities = mutableListOf<KeyStatEntity>()
        val touchedKeys = (keyAttempts.keys + keyErrors.keys).map { it.lowercaseChar().toString() }.toSet()
        touchedKeys.forEach { keyStr ->
            val ch = keyStr[0]
            val upper = ch.uppercaseChar()
            val addedAttempts = (keyAttempts[ch] ?: 0) + if (upper != ch) (keyAttempts[upper] ?: 0) else 0
            val errMap = mutableMapOf<Char, Int>()
            keyErrors[ch]?.forEach { (t, c) -> errMap[t] = (errMap[t] ?: 0) + c }
            if (upper != ch) keyErrors[upper]?.forEach { (t, c) -> errMap[t] = (errMap[t] ?: 0) + c }
            val addedErrors = errMap.values.sum()

            val prev = existingKeys[keyStr]
            val confused = parseIntMap(prev?.confusedWithJson ?: "{}").toMutableMap()
            errMap.forEach { (typed, cnt) ->
                val label = TypingMetrics.normalizeKeyLabel(typed)
                confused[label] = (confused[label] ?: 0) + cnt
            }
            updatedEntities.add(
                KeyStatEntity(
                    keyChar = keyStr,
                    totalAttempts = (prev?.totalAttempts ?: 0) + addedAttempts,
                    errorCount = (prev?.errorCount ?: 0) + addedErrors,
                    confusedWithJson = serializeIntMap(confused),
                )
            )
        }
        if (updatedEntities.isNotEmpty()) {
            db.keyStatDao().upsertAll(updatedEntities)
        }

        // Clear any saved draft
        settingsStore.clearDraft()

        // Evaluate achievements
        val allSessions = db.sessionDao().getAll()
        val completedLessonIds = db.lessonProgressDao().getAll().filter { it.completed }.map { it.lessonId }.toSet()
        val streak = computeStreakDays(allSessions)
        val alreadyUnlocked = db.achievementDao().getAll().map { it.id }.toSet()
        val newlyUnlocked = Achievements.evaluateNewUnlocks(
            alreadyUnlockedIds = alreadyUnlocked,
            sessionWpm = wpm,
            sessionAccuracy = accuracy,
            sessionChars = charCount,
            sessionMode = config.mode,
            completedLessonIds = completedLessonIds,
            streakDays = streak,
            totalSessions = allSessions.size,
        )
        if (newlyUnlocked.isNotEmpty()) {
            db.achievementDao().insertAll(newlyUnlocked.map { AchievementEntity(it.id, now) })
        }

        return SessionResult(
            sessionId = sessionId,
            mode = config.mode,
            sourceId = config.sourceId,
            title = config.title,
            wpm = wpm,
            rawWpm = rawWpm,
            accuracy = accuracy,
            errorCount = errorCount,
            charCount = charCount,
            durationSeconds = durationSeconds,
            stars = stars,
            previousBestWpm = prevBest,
            isNewBest = isNewBest,
            passedGoal = passedGoal,
            targetWpm = config.targetWpm,
            targetAccuracy = config.targetAccuracy,
            mistakes = mistakesList,
            newlyUnlockedAchievements = newlyUnlocked,
            placementUnlockedLesson = placementUnlocked,
            lessonId = config.lessonId,
        )
    }

    fun computeDashboardStats(
        sessions: List<SessionEntity>,
        progress: List<LessonProgressEntity>,
        dailyGoalMinutes: Int,
    ): DashboardStats {
        val todayStart = startOfDayMillis(System.currentTimeMillis())
        val todaySecs = sessions.filter { it.timestamp >= todayStart }.sumOf { it.durationSeconds }
        val streak = computeStreakDays(sessions)
        val bestWpm = sessions.maxOfOrNull { it.wpm } ?: 0
        val avgAcc = if (sessions.isEmpty()) 0.0 else sessions.map { it.accuracy }.average()
        val completed = progress.count { it.completed }
        val totalChars = sessions.sumOf { it.charCount }
        return DashboardStats(
            todaySeconds = todaySecs,
            dailyGoalMinutes = dailyGoalMinutes,
            streakDays = streak,
            bestWpm = bestWpm,
            averageAccuracy = avgAcc,
            lessonsCompleted = completed,
            totalLessons = Curriculum.lessons.size,
            totalSessions = sessions.size,
            totalCharsTyped = totalChars,
        )
    }

    fun computeStreakDays(sessions: List<SessionEntity>): Int {
        if (sessions.isEmpty()) return 0
        val dayKeys = sessions.map { dayKey(it.timestamp) }.toSortedSet(compareByDescending { it })
        val today = dayKey(System.currentTimeMillis())
        val yesterday = dayKey(System.currentTimeMillis() - 86_400_000L)
        if (!dayKeys.contains(today) && !dayKeys.contains(yesterday)) return 0

        var streak = 0
        val cal = Calendar.getInstance()
        if (!dayKeys.contains(today)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (true) {
            val k = dayKey(cal.timeInMillis)
            if (dayKeys.contains(k)) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    suspend fun getWeakestKeys(limit: Int = 5): List<String> {
        return db.keyStatDao().getAll()
            .filter { it.totalAttempts >= 3 && it.errorCount > 0 }
            .sortedByDescending { it.errorCount.toFloat() / it.totalAttempts.toFloat() }
            .take(limit)
            .map { it.keyChar }
    }

    suspend fun exportJsonBackup(): String {
        val sessions = db.sessionDao().getAll()
        val progress = db.lessonProgressDao().getAll()
        val keys = db.keyStatDao().getAll()
        val achievements = db.achievementDao().getAll()

        val root = JSONObject().apply {
            put("app", "TypeMaster OTG")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("sessions", JSONArray().apply {
                sessions.forEach { s ->
                    put(JSONObject().apply {
                        put("mode", s.mode)
                        put("sourceId", s.sourceId)
                        put("title", s.title)
                        put("wpm", s.wpm)
                        put("rawWpm", s.rawWpm)
                        put("accuracy", s.accuracy)
                        put("errorCount", s.errorCount)
                        put("charCount", s.charCount)
                        put("durationSeconds", s.durationSeconds)
                        put("stars", s.stars)
                        put("timestamp", s.timestamp)
                        put("mistakesJson", s.mistakesJson)
                    })
                }
            })
            put("lessonProgress", JSONArray().apply {
                progress.forEach { p ->
                    put(JSONObject().apply {
                        put("lessonId", p.lessonId)
                        put("bestWpm", p.bestWpm)
                        put("bestAccuracy", p.bestAccuracy)
                        put("stars", p.stars)
                        put("attempts", p.attempts)
                        put("completed", p.completed)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })
            put("keyStats", JSONArray().apply {
                keys.forEach { k ->
                    put(JSONObject().apply {
                        put("keyChar", k.keyChar)
                        put("totalAttempts", k.totalAttempts)
                        put("errorCount", k.errorCount)
                        put("confusedWithJson", k.confusedWithJson)
                    })
                }
            })
            put("achievements", JSONArray().apply {
                achievements.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("unlockedAt", a.unlockedAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun exportCsv(): String {
        val sessions = db.sessionDao().getAll()
        val sb = StringBuilder()
        sb.appendLine("timestamp,mode,title,wpm,raw_wpm,accuracy,errors,chars,duration_sec,stars")
        sessions.forEach { s ->
            val escapedTitle = "\"" + s.title.replace("\"", "\"\"") + "\""
            sb.appendLine(
                "${s.timestamp},${s.mode},$escapedTitle,${s.wpm},${s.rawWpm},${s.accuracy}," +
                    "${s.errorCount},${s.charCount},${s.durationSeconds},${s.stars}"
            )
        }
        return sb.toString()
    }

    suspend fun importJsonBackup(jsonString: String): Result<Int> = runCatching {
        val root = JSONObject(jsonString)
        val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
        val progressArr = root.optJSONArray("lessonProgress") ?: JSONArray()
        val keyArr = root.optJSONArray("keyStats") ?: JSONArray()
        val achArr = root.optJSONArray("achievements") ?: JSONArray()

        val importedSessions = mutableListOf<SessionEntity>()
        for (i in 0 until sessionsArr.length()) {
            val o = sessionsArr.getJSONObject(i)
            importedSessions.add(
                SessionEntity(
                    mode = o.getString("mode"),
                    sourceId = o.getString("sourceId"),
                    title = o.getString("title"),
                    wpm = o.getInt("wpm"),
                    rawWpm = o.getInt("rawWpm"),
                    accuracy = o.getDouble("accuracy"),
                    errorCount = o.getInt("errorCount"),
                    charCount = o.getInt("charCount"),
                    durationSeconds = o.getInt("durationSeconds"),
                    stars = o.getInt("stars"),
                    timestamp = o.getLong("timestamp"),
                    mistakesJson = o.optString("mistakesJson", "[]"),
                )
            )
        }
        importedSessions.forEach { db.sessionDao().insert(it) }

        val importedProgress = mutableListOf<LessonProgressEntity>()
        var maxUnlocked = 1
        for (i in 0 until progressArr.length()) {
            val o = progressArr.getJSONObject(i)
            val entity = LessonProgressEntity(
                lessonId = o.getInt("lessonId"),
                bestWpm = o.getInt("bestWpm"),
                bestAccuracy = o.getDouble("bestAccuracy"),
                stars = o.getInt("stars"),
                attempts = o.getInt("attempts"),
                completed = o.getBoolean("completed"),
                updatedAt = o.getLong("updatedAt"),
            )
            importedProgress.add(entity)
            if (entity.completed && entity.lessonId >= maxUnlocked) {
                maxUnlocked = (entity.lessonId + 1).coerceAtMost(Curriculum.lessons.size)
            }
        }
        if (importedProgress.isNotEmpty()) {
            db.lessonProgressDao().upsertAll(importedProgress)
            settingsStore.setUnlockedThroughLesson(maxUnlocked)
        }

        val importedKeys = mutableListOf<KeyStatEntity>()
        for (i in 0 until keyArr.length()) {
            val o = keyArr.getJSONObject(i)
            importedKeys.add(
                KeyStatEntity(
                    keyChar = o.getString("keyChar"),
                    totalAttempts = o.getInt("totalAttempts"),
                    errorCount = o.getInt("errorCount"),
                    confusedWithJson = o.optString("confusedWithJson", "{}"),
                )
            )
        }
        if (importedKeys.isNotEmpty()) {
            db.keyStatDao().upsertAll(importedKeys)
        }

        val importedAch = mutableListOf<AchievementEntity>()
        for (i in 0 until achArr.length()) {
            val o = achArr.getJSONObject(i)
            importedAch.add(AchievementEntity(o.getString("id"), o.getLong("unlockedAt")))
        }
        if (importedAch.isNotEmpty()) {
            db.achievementDao().insertAll(importedAch)
        }
        importedSessions.size
    }

    suspend fun clearAllProgress() {
        db.sessionDao().clearAll()
        db.lessonProgressDao().clearAll()
        db.keyStatDao().clearAll()
        db.seenContentDao().clearAll()
        db.achievementDao().clearAll()
        settingsStore.clearDraft()
        settingsStore.resetUnlockedLesson()
    }

    private fun buildMistakesList(keyErrors: Map<Char, Map<Char, Int>>): List<KeyMistakeDetail> {
        val list = mutableListOf<KeyMistakeDetail>()
        keyErrors.forEach { (expected, typedMap) ->
            typedMap.forEach { (typed, cnt) ->
                list.add(
                    KeyMistakeDetail(
                        expected = TypingMetrics.normalizeKeyLabel(expected),
                        typed = TypingMetrics.normalizeKeyLabel(typed),
                        count = cnt,
                    )
                )
            }
        }
        return list.sortedByDescending { it.count }.take(12)
    }

    private fun serializeMistakes(list: List<KeyMistakeDetail>): String {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("expected", m.expected)
                put("typed", m.typed)
                put("count", m.count)
            })
        }
        return arr.toString()
    }

    private fun parseIntMap(json: String): Map<String, Int> {
        return runCatching {
            val obj = JSONObject(json)
            val result = mutableMapOf<String, Int>()
            obj.keys().forEach { k -> result[k] = obj.optInt(k, 0) }
            result
        }.getOrDefault(emptyMap())
    }

    private fun serializeIntMap(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun startOfDayMillis(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun dayKey(ts: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
}

package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val sourceId: String,
    val title: String,
    val wpm: Int,
    val rawWpm: Int,
    val accuracy: Double,
    val errorCount: Int,
    val charCount: Int,
    val durationSeconds: Int,
    val stars: Int,
    val timestamp: Long,
    val mistakesJson: String,
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: Int,
    val bestWpm: Int,
    val bestAccuracy: Double,
    val stars: Int,
    val attempts: Int,
    val completed: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "key_stats")
data class KeyStatEntity(
    @PrimaryKey val keyChar: String,
    val totalAttempts: Int,
    val errorCount: Int,
    val confusedWithJson: String,
)

@Entity(tableName = "seen_content")
data class SeenContentEntity(
    @PrimaryKey val contentId: String,
    val contentType: String, // paragraph | story
    val seenAt: Long,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlockedAt: Long,
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY timestamp DESC")
    suspend fun getAll(): List<SessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionEntity): Long

    @Query("SELECT MAX(wpm) FROM sessions WHERE sourceId = :sourceId AND mode = :mode")
    suspend fun getBestWpmForSource(sourceId: String, mode: String): Int?

    @Query("DELETE FROM sessions")
    suspend fun clearAll()
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress ORDER BY lessonId ASC")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress ORDER BY lessonId ASC")
    suspend fun getAll(): List<LessonProgressEntity>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun getById(lessonId: Int): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LessonProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LessonProgressEntity>)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearAll()
}

@Dao
interface KeyStatDao {
    @Query("SELECT * FROM key_stats ORDER BY errorCount DESC")
    fun observeAll(): Flow<List<KeyStatEntity>>

    @Query("SELECT * FROM key_stats")
    suspend fun getAll(): List<KeyStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<KeyStatEntity>)

    @Query("DELETE FROM key_stats")
    suspend fun clearAll()
}

@Dao
interface SeenContentDao {
    @Query("SELECT contentId FROM seen_content WHERE contentType = :type")
    suspend fun getSeenIds(type: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markSeen(item: SeenContentEntity)

    @Query("DELETE FROM seen_content WHERE contentType = :type")
    suspend fun clearType(type: String)

    @Query("DELETE FROM seen_content")
    suspend fun clearAll()
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAll(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<AchievementEntity>)

    @Query("DELETE FROM achievements")
    suspend fun clearAll()
}

@Database(
    entities = [
        SessionEntity::class,
        LessonProgressEntity::class,
        KeyStatEntity::class,
        SeenContentEntity::class,
        AchievementEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class TypeMasterDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun lessonProgressDao(): LessonProgressDao
    abstract fun keyStatDao(): KeyStatDao
    abstract fun seenContentDao(): SeenContentDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        @Volatile
        private var instance: TypeMasterDatabase? = null

        fun getInstance(context: Context): TypeMasterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TypeMasterDatabase::class.java,
                    "typemaster_otg.db",
                ).build().also { instance = it }
            }
        }
    }
}

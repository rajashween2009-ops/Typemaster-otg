package com.example.data

import android.content.Context
import com.example.domain.ParagraphItem
import com.example.domain.StoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Offline content loader indexing all JSON batches under assets/content/.
 * Supports non-repeating random selection backed by Room SeenContentDao.
 */
class ContentRepository(
    private val context: Context,
    private val seenContentDao: SeenContentDao,
) {
    private val paragraphFiles = listOf(
        "content/paragraphs-001.json",
        "content/paragraphs-002.json",
    )

    private val storyFiles = listOf(
        "content/stories-001.json",
        "content/stories-002.json",
    )

    @Volatile
    private var cachedParagraphs: List<ParagraphItem>? = null

    @Volatile
    private var cachedStories: List<StoryItem>? = null

    suspend fun getAllParagraphs(): List<ParagraphItem> = withContext(Dispatchers.IO) {
        cachedParagraphs ?: buildList {
            paragraphFiles.forEach { assetPath ->
                val raw = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ParagraphItem(
                            id = obj.getString("id"),
                            difficulty = obj.getString("difficulty"),
                            topic = obj.getString("topic"),
                            text = obj.getString("text"),
                            wordCount = obj.getInt("wordCount"),
                        )
                    )
                }
            }
        }.also { cachedParagraphs = it }
    }

    suspend fun getAllStories(): List<StoryItem> = withContext(Dispatchers.IO) {
        cachedStories ?: buildList {
            storyFiles.forEach { assetPath ->
                val raw = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val pagesArr = obj.getJSONArray("pages")
                    val pages = buildList {
                        for (p in 0 until pagesArr.length()) {
                            add(pagesArr.getString(p))
                        }
                    }
                    add(
                        StoryItem(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            category = obj.getString("category"),
                            difficulty = obj.getString("difficulty"),
                            pages = pages,
                            wordCount = obj.getInt("wordCount"),
                        )
                    )
                }
            }
        }.also { cachedStories = it }
    }

    suspend fun pickRandomParagraph(difficulty: String? = null, topic: String? = null): ParagraphItem {
        val all = getAllParagraphs().filter {
            (difficulty == null || it.difficulty.equals(difficulty, ignoreCase = true)) &&
                (topic == null || it.topic.equals(topic, ignoreCase = true))
        }.ifEmpty { getAllParagraphs() }

        val seen = seenContentDao.getSeenIds("paragraph").toSet()
        val unseen = all.filter { it.id !in seen }
        val pool = if (unseen.isNotEmpty()) {
            unseen
        } else {
            seenContentDao.clearType("paragraph")
            all
        }
        val picked = pool.random()
        seenContentDao.markSeen(SeenContentEntity(picked.id, "paragraph", System.currentTimeMillis()))
        return picked
    }

    suspend fun pickRandomStory(category: String? = null): StoryItem {
        val all = getAllStories().filter {
            category == null || it.category.equals(category, ignoreCase = true)
        }.ifEmpty { getAllStories() }

        val seen = seenContentDao.getSeenIds("story").toSet()
        val unseen = all.filter { it.id !in seen }
        val pool = if (unseen.isNotEmpty()) {
            unseen
        } else {
            seenContentDao.clearType("story")
            all
        }
        val picked = pool.random()
        seenContentDao.markSeen(SeenContentEntity(picked.id, "story", System.currentTimeMillis()))
        return picked
    }

    suspend fun markSeen(id: String, type: String) {
        seenContentDao.markSeen(SeenContentEntity(id, type, System.currentTimeMillis()))
    }
}

package com.xos20.launcher.jarvis

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "jarvis_threads")
data class JarvisThreadEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val engineId: String = JarvisEngine.AUTO.id,
    val perConversationModelId: String? = null,
    val rollingSummary: String? = null
)

@Entity(
    tableName = "jarvis_messages",
    foreignKeys = [
        ForeignKey(
            entity = JarvisThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class JarvisMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val threadId: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val engineLabel: String = "Jarvis Auto",
    val attachmentUri: String? = null,
    val generatedImageUri: String? = null,
    val toolExecutionsJson: String? = null,
    val isError: Boolean = false
)

@Entity(tableName = "jarvis_memories")
data class JarvisMemoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val factKey: String,
    val factValue: String,
    val category: String = "general",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "jarvis_logs")
data class JarvisLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val threadId: String = "",
    val toolName: String,
    val argsSummary: String,
    val riskLevel: String,
    val approved: Boolean = true,
    val success: Boolean = true,
    val resultSummary: String
)

@Entity(tableName = "jarvis_routines")
data class JarvisRoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val stepsJson: String,
    val triggerType: String = "manual", // "manual", "daily_time", "battery_low"
    val scheduleHour: Int = -1,
    val scheduleMinute: Int = -1,
    val enabled: Boolean = true,
    val lastRunAt: Long = 0L
)

@Entity(
    tableName = "wallpaper_library",
    indices = [Index("contentHash"), Index("lastUsed")]
)
data class WallpaperEntryEntity(
    @PrimaryKey val id: String,
    val contentHash: String,
    val dHash: Long,
    val path: String,
    val cutoutPath: String,
    val maskPath: String = "",
    val bgCleanPath: String = "",
    val thumbnailPath: String = "",
    val width: Int,
    val height: Int,
    val qualityScore: Float = 1f,
    val qualityLabel: String = "Good",
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsed: Long = System.currentTimeMillis()
)

@Dao
interface JarvisDao {
    @Query(
        """
        SELECT * FROM jarvis_threads
        WHERE (:query = '' OR title LIKE '%' || :query || '%' OR id IN (
            SELECT DISTINCT threadId FROM jarvis_messages WHERE content LIKE '%' || :query || '%'
        ))
        ORDER BY updatedAt DESC
        """
    )
    fun observeThreads(query: String): Flow<List<JarvisThreadEntity>>

    @Query("SELECT * FROM jarvis_threads ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestThread(): JarvisThreadEntity?

    @Query("SELECT * FROM jarvis_threads WHERE id = :threadId LIMIT 1")
    suspend fun getThreadById(threadId: String): JarvisThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: JarvisThreadEntity)

    @Query("UPDATE jarvis_threads SET title = :title, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun renameThread(threadId: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE jarvis_threads SET updatedAt = :updatedAt, engineId = :engineId WHERE id = :threadId")
    suspend fun touchThread(threadId: String, engineId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE jarvis_threads SET perConversationModelId = :modelId, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun setThreadModelOverride(threadId: String, modelId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE jarvis_threads SET rollingSummary = :summary WHERE id = :threadId")
    suspend fun updateThreadRollingSummary(threadId: String, summary: String?)

    @Query("DELETE FROM jarvis_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: String)

    @Query("SELECT * FROM jarvis_messages WHERE threadId = :threadId ORDER BY timestamp ASC")
    fun observeMessages(threadId: String): Flow<List<JarvisMessageEntity>>

    @Query("SELECT * FROM jarvis_messages WHERE threadId = :threadId ORDER BY timestamp ASC")
    suspend fun getMessagesOnce(threadId: String): List<JarvisMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: JarvisMessageEntity)

    @Query(
        """
        UPDATE jarvis_messages
        SET content = :content,
            engineLabel = :engineLabel,
            generatedImageUri = :generatedImageUri,
            toolExecutionsJson = :toolExecutionsJson,
            isError = :isError
        WHERE id = :messageId
        """
    )
    suspend fun updateMessage(
        messageId: String,
        content: String,
        engineLabel: String,
        generatedImageUri: String?,
        toolExecutionsJson: String?,
        isError: Boolean
    )

    @Query("DELETE FROM jarvis_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    // Memories
    @Query("SELECT * FROM jarvis_memories ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<JarvisMemoryEntity>>

    @Query("SELECT * FROM jarvis_memories ORDER BY updatedAt DESC")
    suspend fun getMemoriesOnce(): List<JarvisMemoryEntity>

    @Query("SELECT * FROM jarvis_memories WHERE factKey LIKE '%' || :query || '%' OR factValue LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    suspend fun searchMemories(query: String): List<JarvisMemoryEntity>

    @Query("SELECT * FROM jarvis_memories WHERE LOWER(factKey) = LOWER(:key) LIMIT 1")
    suspend fun findMemoryByKey(key: String): JarvisMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: JarvisMemoryEntity)

    @Query("DELETE FROM jarvis_memories WHERE id = :id")
    suspend fun deleteMemory(id: String)

    // Action Logs
    @Query("SELECT * FROM jarvis_logs ORDER BY timestamp DESC LIMIT 120")
    fun observeLogs(): Flow<List<JarvisLogEntity>>

    @Query("SELECT * FROM jarvis_logs ORDER BY timestamp DESC LIMIT 120")
    suspend fun getLogsOnce(): List<JarvisLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: JarvisLogEntity)

    @Query("DELETE FROM jarvis_logs")
    suspend fun clearLogs()

    // Routines
    @Query("SELECT * FROM jarvis_routines ORDER BY name ASC")
    fun observeRoutines(): Flow<List<JarvisRoutineEntity>>

    @Query("SELECT * FROM jarvis_routines ORDER BY name ASC")
    suspend fun getRoutinesOnce(): List<JarvisRoutineEntity>

    @Query("SELECT * FROM jarvis_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: String): JarvisRoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: JarvisRoutineEntity)

    @Query("DELETE FROM jarvis_routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)
}

@Dao
interface WallpaperLibraryDao {
    @Query("SELECT * FROM wallpaper_library ORDER BY lastUsed DESC")
    fun observeAll(): Flow<List<WallpaperEntryEntity>>

    @Query("SELECT * FROM wallpaper_library ORDER BY lastUsed DESC")
    suspend fun getAllOnce(): List<WallpaperEntryEntity>

    @Query("SELECT * FROM wallpaper_library WHERE contentHash = :contentHash LIMIT 1")
    suspend fun findByContentHash(contentHash: String): WallpaperEntryEntity?

    @Query("SELECT * FROM wallpaper_library WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): WallpaperEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WallpaperEntryEntity)

    @Query("UPDATE wallpaper_library SET lastUsed = :lastUsed WHERE id = :id")
    suspend fun touchLastUsed(id: String, lastUsed: Long = System.currentTimeMillis())

    @Query("DELETE FROM wallpaper_library WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        JarvisThreadEntity::class,
        JarvisMessageEntity::class,
        JarvisMemoryEntity::class,
        JarvisLogEntity::class,
        JarvisRoutineEntity::class,
        WallpaperEntryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun jarvisDao(): JarvisDao
    abstract fun wallpaperLibraryDao(): WallpaperLibraryDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE jarvis_threads ADD COLUMN perConversationModelId TEXT")
                db.execSQL("ALTER TABLE jarvis_threads ADD COLUMN rollingSummary TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jarvis_memories (
                        id TEXT NOT NULL PRIMARY KEY,
                        factKey TEXT NOT NULL,
                        factValue TEXT NOT NULL,
                        category TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jarvis_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        timestamp INTEGER NOT NULL,
                        threadId TEXT NOT NULL,
                        toolName TEXT NOT NULL,
                        argsSummary TEXT NOT NULL,
                        riskLevel TEXT NOT NULL,
                        approved INTEGER NOT NULL,
                        success INTEGER NOT NULL,
                        resultSummary TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS jarvis_routines (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        stepsJson TEXT NOT NULL,
                        triggerType TEXT NOT NULL,
                        scheduleHour INTEGER NOT NULL,
                        scheduleMinute INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        lastRunAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wallpaper_library (
                        id TEXT NOT NULL PRIMARY KEY,
                        contentHash TEXT NOT NULL,
                        dHash INTEGER NOT NULL,
                        path TEXT NOT NULL,
                        cutoutPath TEXT NOT NULL,
                        maskPath TEXT NOT NULL,
                        bgCleanPath TEXT NOT NULL,
                        thumbnailPath TEXT NOT NULL,
                        width INTEGER NOT NULL,
                        height INTEGER NOT NULL,
                        qualityScore REAL NOT NULL,
                        qualityLabel TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        lastUsed INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wallpaper_library_contentHash ON wallpaper_library(contentHash)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wallpaper_library_lastUsed ON wallpaper_library(lastUsed)")
            }
        }

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_assistant.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class JarvisRepository(private val dao: JarvisDao) {

    fun observeThreads(searchQuery: String): Flow<List<JarvisThreadEntity>> =
        dao.observeThreads(searchQuery.trim())

    fun observeMessages(threadId: String): Flow<List<JarvisMessageEntity>> =
        dao.observeMessages(threadId)

    suspend fun getMessagesOnce(threadId: String): List<JarvisMessageEntity> =
        dao.getMessagesOnce(threadId)

    suspend fun getThreadById(threadId: String): JarvisThreadEntity? =
        dao.getThreadById(threadId)

    suspend fun ensureActiveThread(engineId: String): JarvisThreadEntity {
        val latest = dao.getLatestThread()
        if (latest != null) return latest
        return createThread(title = "New Chat", engineId = engineId)
    }

    suspend fun createThread(title: String = "New Chat", engineId: String = JarvisEngine.AUTO.id): JarvisThreadEntity {
        val now = System.currentTimeMillis()
        val thread = JarvisThreadEntity(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "New Chat" },
            createdAt = now,
            updatedAt = now,
            engineId = engineId
        )
        dao.upsertThread(thread)
        return thread
    }

    suspend fun renameThread(threadId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            dao.renameThread(threadId, clean)
        }
    }

    suspend fun setThreadModelOverride(threadId: String, modelId: String?) {
        dao.setThreadModelOverride(threadId, modelId?.takeIf { it.isNotBlank() })
    }

    suspend fun updateRollingSummary(threadId: String, summary: String?) {
        dao.updateThreadRollingSummary(threadId, summary)
    }

    suspend fun deleteThread(threadId: String) = dao.deleteThread(threadId)

    suspend fun addUserMessage(
        threadId: String,
        content: String,
        engineLabel: String,
        attachmentUri: String? = null
    ): JarvisMessageEntity {
        val existing = dao.getMessagesOnce(threadId)
        val msg = JarvisMessageEntity(
            threadId = threadId,
            role = "user",
            content = content,
            engineLabel = engineLabel,
            attachmentUri = attachmentUri
        )
        dao.upsertMessage(msg)
        val thread = dao.getThreadById(threadId)
        if (existing.isEmpty() && (thread == null || thread.title == "New Chat")) {
            val smartTitle = content
                .replace("\n", " ")
                .trim()
                .take(36)
                .ifBlank { "Voice Inquiry" }
            dao.renameThread(threadId, smartTitle)
        } else {
            dao.touchThread(threadId, thread?.engineId ?: JarvisEngine.AUTO.id)
        }
        return msg
    }

    suspend fun upsertAssistantMessage(message: JarvisMessageEntity) {
        dao.upsertMessage(message)
        dao.touchThread(message.threadId, JarvisEngine.AUTO.id)
    }

    suspend fun finalizeAssistantMessage(
        messageId: String,
        content: String,
        engineLabel: String,
        generatedImageUri: String?,
        executions: List<JarvisToolExecution>,
        isError: Boolean
    ) {
        dao.updateMessage(
            messageId = messageId,
            content = content,
            engineLabel = engineLabel,
            generatedImageUri = generatedImageUri,
            toolExecutionsJson = encodeExecutions(executions),
            isError = isError
        )
    }

    suspend fun deleteMessage(messageId: String) = dao.deleteMessageById(messageId)

    // --- Memories ---
    fun observeMemories(): Flow<List<JarvisMemoryEntity>> = dao.observeMemories()
    suspend fun getMemoriesOnce(): List<JarvisMemoryEntity> = dao.getMemoriesOnce()
    suspend fun searchMemories(query: String): List<JarvisMemoryEntity> = dao.searchMemories(query)

    suspend fun rememberFact(key: String, value: String, category: String = "user"): JarvisMemoryEntity {
        val cleanKey = key.trim().ifBlank { "note" }
        val existing = dao.findMemoryByKey(cleanKey)
        val now = System.currentTimeMillis()
        val entity = if (existing != null) {
            existing.copy(factValue = value.trim(), category = category, updatedAt = now)
        } else {
            JarvisMemoryEntity(factKey = cleanKey, factValue = value.trim(), category = category, createdAt = now, updatedAt = now)
        }
        dao.upsertMemory(entity)
        return entity
    }

    suspend fun deleteMemory(id: String) = dao.deleteMemory(id)

    // --- Tool Action Logs ---
    fun observeLogs(): Flow<List<JarvisLogEntity>> = dao.observeLogs()
    suspend fun getLogsOnce(): List<JarvisLogEntity> = dao.getLogsOnce()
    suspend fun appendLog(log: JarvisLogEntity) = dao.insertLog(log)
    suspend fun clearLogs() = dao.clearLogs()

    // --- Routines / Protocols ---
    fun observeRoutines(): Flow<List<JarvisRoutineEntity>> = dao.observeRoutines()
    suspend fun getRoutinesOnce(): List<JarvisRoutineEntity> = dao.getRoutinesOnce()
    suspend fun getRoutineById(id: String): JarvisRoutineEntity? = dao.getRoutineById(id)
    suspend fun upsertRoutine(routine: JarvisRoutineEntity) = dao.upsertRoutine(routine)
    suspend fun deleteRoutine(id: String) = dao.deleteRoutine(id)

    suspend fun seedDefaultRoutines() {
        val current = dao.getRoutinesOnce()
        if (current.isNotEmpty()) return
        defaultProtocols().forEach { dao.upsertRoutine(it) }
    }

    companion object {
        fun defaultProtocols(): List<JarvisRoutineEntity> = listOf(
            JarvisRoutineEntity(
                id = "protocol_goodnight",
                name = "Goodnight",
                description = "Silence notifications via DND, dim screen brightness to 12%, turn off Wi-Fi/Bluetooth optional, and set morning alarm summary.",
                stepsJson = JSONArray()
                    .put(JSONObject().put("tool", "toggle_dnd").put("args", JSONObject().put("enabled", true)))
                    .put(JSONObject().put("tool", "set_brightness").put("args", JSONObject().put("percent", 12)))
                    .put(JSONObject().put("tool", "set_volume").put("args", JSONObject().put("stream", "media").put("percent", 10)))
                    .toString(),
                triggerType = "daily_time",
                scheduleHour = 23,
                scheduleMinute = 0,
                enabled = false
            ),
            JarvisRoutineEntity(
                id = "protocol_morning_brief",
                name = "Morning Brief",
                description = "Disable DND, restore comfortable 65% brightness, check weather & device status.",
                stepsJson = JSONArray()
                    .put(JSONObject().put("tool", "toggle_dnd").put("args", JSONObject().put("enabled", false)))
                    .put(JSONObject().put("tool", "set_brightness").put("args", JSONObject().put("percent", 65)))
                    .put(JSONObject().put("tool", "device_status").put("args", JSONObject()))
                    .put(JSONObject().put("tool", "get_weather").put("args", JSONObject().put("city", "auto")))
                    .toString(),
                triggerType = "daily_time",
                scheduleHour = 7,
                scheduleMinute = 30,
                enabled = false
            ),
            JarvisRoutineEntity(
                id = "protocol_focus",
                name = "Focus",
                description = "Activate DND, apply Frosted Minimal Liquid Glass preset, and lower ring volume.",
                stepsJson = JSONArray()
                    .put(JSONObject().put("tool", "toggle_dnd").put("args", JSONObject().put("enabled", true)))
                    .put(JSONObject().put("tool", "set_glass").put("args", JSONObject().put("preset", "Frosted Minimal")))
                    .put(JSONObject().put("tool", "set_volume").put("args", JSONObject().put("stream", "ring").put("percent", 0)))
                    .toString(),
                triggerType = "manual",
                enabled = true
            ),
            JarvisRoutineEntity(
                id = "protocol_gaming",
                name = "Gaming",
                description = "Boost screen brightness to 85%, set media volume 75%, DND on, and check performance report.",
                stepsJson = JSONArray()
                    .put(JSONObject().put("tool", "toggle_dnd").put("args", JSONObject().put("enabled", true)))
                    .put(JSONObject().put("tool", "set_brightness").put("args", JSONObject().put("percent", 85)))
                    .put(JSONObject().put("tool", "set_volume").put("args", JSONObject().put("stream", "media").put("percent", 75)))
                    .put(JSONObject().put("tool", "performance_report").put("args", JSONObject()))
                    .toString(),
                triggerType = "manual",
                enabled = true
            )
        )

        fun encodeExecutions(list: List<JarvisToolExecution>): String? {
            if (list.isEmpty()) return null
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(
                    JSONObject()
                        .put("tool", e.tool)
                        .put("summary", e.summary)
                        .put("details", e.details)
                        .put("success", e.success)
                        .put("outputUri", e.outputUri ?: "")
                        .put("undoLabel", e.undoLabel ?: "")
                )
            }
            return arr.toString()
        }

        fun decodeExecutions(json: String?): List<JarvisToolExecution> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            JarvisToolExecution(
                                tool = obj.optString("tool"),
                                summary = obj.optString("summary"),
                                details = obj.optString("details"),
                                success = obj.optBoolean("success", true),
                                outputUri = obj.optString("outputUri").ifBlank { null },
                                undoLabel = obj.optString("undoLabel").ifBlank { null }
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

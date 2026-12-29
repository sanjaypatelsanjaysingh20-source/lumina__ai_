package com.example.data.local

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
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "chat_sessions",
    indices = [Index(value = ["updatedAt"])]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val personaId: String,
    val preview: String,
    val messageCount: Int,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId", "createdAt"])
    ]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val isUser: Boolean,
    val text: String,
    val imagePath: String?,
    val audioPath: String? = null,
    val audioDurationSec: Int = 0,
    val videoPath: String? = null,
    val videoMimeType: String? = null,
    val sourcesJson: String? = null,
    val feedback: Int = 0,
    val followUpsJson: String? = null,
    val createdAt: Long
)

@Entity(
    tableName = "memory_items",
    indices = [Index(value = ["ownerUid"])]
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val category: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "knowledge_docs",
    indices = [Index(value = ["ownerUid"])]
)
data class KnowledgeDocEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val localPath: String?,
    val addedAt: Long
)

@Entity(
    tableName = "generated_images",
    indices = [Index(value = ["ownerUid"])]
)
data class GeneratedImageEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val prompt: String,
    val style: String,
    val aspectRatio: String,
    val localPath: String,
    val createdAt: Long
)

@Entity(
    tableName = "assistant_tasks",
    indices = [Index(value = ["ownerUid", "completed"])]
)
data class AssistantTaskEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val notes: String,
    val dueLabel: String,
    val priority: String,
    val completed: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "custom_personas",
    indices = [Index(value = ["ownerUid"])]
)
data class CustomPersonaEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val tagline: String,
    val systemPrompt: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class MediaPathsTuple(
    val imagePath: String?,
    val audioPath: String?,
    val videoPath: String?
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC")
    suspend fun getAllSessionsOnce(): List<SessionEntity>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeMessages(sessionId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(sessionId: String): List<MessageEntity>

    @Query(
        "SELECT * FROM (" +
            "SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt DESC LIMIT :limit" +
            ") ORDER BY createdAt ASC"
    )
    suspend fun getRecentMessagesOnce(sessionId: String, limit: Int): List<MessageEntity>

    @Query("SELECT DISTINCT sessionId FROM chat_messages WHERE text LIKE '%' || :query || '%'")
    suspend fun searchSessionIdsByMessageText(query: String): List<String>

    @Query("SELECT imagePath, audioPath, videoPath FROM chat_messages WHERE imagePath IS NOT NULL OR audioPath IS NOT NULL OR videoPath IS NOT NULL")
    suspend fun getAllMediaPaths(): List<MediaPathsTuple>

    @Query("SELECT * FROM chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageEntity?

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionOnce(sessionId: String): SessionEntity?

    @Upsert
    suspend fun upsertSession(session: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE chat_messages SET feedback = :feedback WHERE id = :messageId")
    suspend fun updateMessageFeedback(messageId: String, feedback: Int)

    @Query("UPDATE chat_messages SET followUpsJson = :followUpsJson WHERE id = :messageId")
    suspend fun updateMessageFollowUps(messageId: String, followUpsJson: String?)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Query("DELETE FROM chat_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface WorkspaceDao {
    // AI Memory Manager
    @Query("SELECT * FROM memory_items WHERE ownerUid = :ownerUid ORDER BY updatedAt DESC")
    fun observeMemories(ownerUid: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memory_items WHERE ownerUid = :ownerUid ORDER BY updatedAt DESC")
    suspend fun getMemoriesOnce(ownerUid: String): List<MemoryEntity>

    @Upsert
    suspend fun upsertMemory(item: MemoryEntity)

    @Query("DELETE FROM memory_items WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteMemory(id: String, ownerUid: String)

    @Query("DELETE FROM memory_items WHERE ownerUid = :ownerUid")
    suspend fun clearMemories(ownerUid: String)

    // AI Knowledge Base
    @Query("SELECT * FROM knowledge_docs WHERE ownerUid = :ownerUid ORDER BY addedAt DESC")
    fun observeKnowledgeDocs(ownerUid: String): Flow<List<KnowledgeDocEntity>>

    @Query("SELECT * FROM knowledge_docs WHERE ownerUid = :ownerUid ORDER BY addedAt DESC")
    suspend fun getKnowledgeDocsOnce(ownerUid: String): List<KnowledgeDocEntity>

    @Query(
        "SELECT * FROM knowledge_docs WHERE ownerUid = :ownerUid AND " +
            "(title LIKE '%' || :query || '%' OR extractedText LIKE '%' || :query || '%') " +
            "ORDER BY addedAt DESC"
    )
    suspend fun searchKnowledgeDocs(ownerUid: String, query: String): List<KnowledgeDocEntity>

    @Query("SELECT * FROM knowledge_docs WHERE id = :id AND ownerUid = :ownerUid LIMIT 1")
    suspend fun getKnowledgeDocById(id: String, ownerUid: String): KnowledgeDocEntity?

    @Upsert
    suspend fun upsertKnowledgeDoc(doc: KnowledgeDocEntity)

    @Query("DELETE FROM knowledge_docs WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteKnowledgeDoc(id: String, ownerUid: String)

    @Query("DELETE FROM knowledge_docs WHERE ownerUid = :ownerUid")
    suspend fun clearKnowledgeDocs(ownerUid: String)

    // Image Studio Gallery History
    @Query("SELECT * FROM generated_images WHERE ownerUid = :ownerUid ORDER BY createdAt DESC LIMIT 50")
    fun observeGeneratedImages(ownerUid: String): Flow<List<GeneratedImageEntity>>

    @Query("SELECT * FROM generated_images WHERE id = :id AND ownerUid = :ownerUid LIMIT 1")
    suspend fun getGeneratedImageById(id: String, ownerUid: String): GeneratedImageEntity?

    @Query("SELECT * FROM generated_images WHERE ownerUid = :ownerUid")
    suspend fun getAllGeneratedImagesOnce(ownerUid: String): List<GeneratedImageEntity>

    @Upsert
    suspend fun upsertGeneratedImage(record: GeneratedImageEntity)

    @Query("DELETE FROM generated_images WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteGeneratedImage(id: String, ownerUid: String)

    @Query("DELETE FROM generated_images WHERE ownerUid = :ownerUid")
    suspend fun clearGeneratedImages(ownerUid: String)

    // Personal Assistant Tasks & Reminders
    @Query("SELECT * FROM assistant_tasks WHERE ownerUid = :ownerUid ORDER BY completed ASC, createdAt DESC")
    fun observeAssistantTasks(ownerUid: String): Flow<List<AssistantTaskEntity>>

    @Upsert
    suspend fun upsertAssistantTask(task: AssistantTaskEntity)

    @Query("UPDATE assistant_tasks SET completed = :completed WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun setAssistantTaskCompleted(id: String, ownerUid: String, completed: Boolean)

    @Query("DELETE FROM assistant_tasks WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteAssistantTask(id: String, ownerUid: String)

    @Query("DELETE FROM assistant_tasks WHERE ownerUid = :ownerUid AND completed = 1")
    suspend fun clearCompletedAssistantTasks(ownerUid: String)

    // Custom AI Personalities
    @Query("SELECT * FROM custom_personas WHERE ownerUid = :ownerUid ORDER BY updatedAt DESC")
    fun observeCustomPersonas(ownerUid: String): Flow<List<CustomPersonaEntity>>

    @Upsert
    suspend fun upsertCustomPersona(persona: CustomPersonaEntity)

    @Query("DELETE FROM custom_personas WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteCustomPersona(id: String, ownerUid: String)
}

@Database(
    entities = [
        SessionEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        KnowledgeDocEntity::class,
        GeneratedImageEntity::class,
        AssistantTaskEntity::class,
        CustomPersonaEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun workspaceDao(): WorkspaceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN audioPath TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN audioDurationSec INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN sourcesJson TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_sessions_updatedAt ON chat_sessions(updatedAt)")
                db.execSQL("DROP INDEX IF EXISTS index_chat_messages_sessionId")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_sessionId_createdAt ON chat_messages(sessionId, createdAt)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN videoPath TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN videoMimeType TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN feedback INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN followUpsJson TEXT")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS memory_items (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "ownerUid TEXT NOT NULL, " +
                        "category TEXT NOT NULL, " +
                        "content TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "updatedAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_memory_items_ownerUid ON memory_items(ownerUid)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS knowledge_docs (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "ownerUid TEXT NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "mimeType TEXT NOT NULL, " +
                        "sizeBytes INTEGER NOT NULL, " +
                        "extractedText TEXT NOT NULL, " +
                        "localPath TEXT, " +
                        "addedAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_knowledge_docs_ownerUid ON knowledge_docs(ownerUid)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS generated_images (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "ownerUid TEXT NOT NULL, " +
                        "prompt TEXT NOT NULL, " +
                        "style TEXT NOT NULL, " +
                        "aspectRatio TEXT NOT NULL, " +
                        "localPath TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_generated_images_ownerUid ON generated_images(ownerUid)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS assistant_tasks (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "ownerUid TEXT NOT NULL, " +
                        "title TEXT NOT NULL, " +
                        "notes TEXT NOT NULL, " +
                        "dueLabel TEXT NOT NULL, " +
                        "priority TEXT NOT NULL, " +
                        "completed INTEGER NOT NULL DEFAULT 0, " +
                        "createdAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_assistant_tasks_ownerUid_completed ON assistant_tasks(ownerUid, completed)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS custom_personas (" +
                        "id TEXT NOT NULL PRIMARY KEY, " +
                        "ownerUid TEXT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "tagline TEXT NOT NULL, " +
                        "systemPrompt TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "updatedAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_custom_personas_ownerUid ON custom_personas(ownerUid)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lumina_local.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

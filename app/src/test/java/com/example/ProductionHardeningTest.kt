package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiErrorHandler
import com.example.audio.VoiceNavAction
import com.example.audio.VoiceNavigationParser
import com.example.data.ChatRepository
import com.example.data.ConversationExporter
import com.example.data.ExportFormat
import com.example.data.OfficeFileGenerator
import com.example.data.WorkspaceRepository
import com.example.data.local.AppDatabase
import com.example.data.remote.FirestoreSyncRepository
import com.example.model.AiPersona
import com.example.model.AppTab
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.GeneratedDocContent
import com.example.model.GeneratedFileFormat
import com.example.model.GeneratedSlide
import com.example.model.StudioTool
import com.example.model.TaskPriority
import com.example.model.VoiceSpeed
import com.example.model.WebSource
import com.example.model.WorldSection
import com.example.viewmodel.MediaFileHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionHardeningTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: ChatRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ChatRepository(database.chatDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `error handler classifies transient and non-transient failures accurately`() {
        assertTrue(AiErrorHandler.isTransient(SocketTimeoutException("timeout")))
        assertTrue(AiErrorHandler.isTransient(UnknownHostException("offline")))
        assertTrue(AiErrorHandler.isTransient(IOException("reset")))
        assertTrue(AiErrorHandler.isTransient(RuntimeException("503 Service Unavailable")))
        assertTrue(AiErrorHandler.isTransient(RuntimeException("429 quota exceeded")))
        assertFalse(AiErrorHandler.isTransient(RuntimeException("403 forbidden")))
        assertFalse(AiErrorHandler.isTransient(RuntimeException("400 invalid argument")))
        assertFalse(AiErrorHandler.isTransient(RuntimeException("App Check token invalid")))

        val offline = AiErrorHandler.toFriendlyError(UnknownHostException("no host"))
        assertTrue(offline.isRetryable)
        assertTrue(offline.userMessage.contains("offline", ignoreCase = true))

        val appCheck = AiErrorHandler.toFriendlyError(RuntimeException("App Check token rejected"))
        assertFalse(appCheck.isRetryable)
        assertTrue(appCheck.userMessage.contains("App Check"))

        val imageBilling = AiErrorHandler.toFriendlyError(
            RuntimeException("403 billing plan required"),
            isImageGeneration = true
        )
        assertFalse(imageBilling.isRetryable)
        assertTrue(imageBilling.userMessage.contains("Blaze"))

        val badRequest = AiErrorHandler.toFriendlyError(RuntimeException("400 invalid prompt"))
        assertFalse(badRequest.isRetryable)
    }

    @Test
    fun `conversation exporter writes valid markdown plain text and json with sources`() {
        val session = ChatSession(
            id = "s-1",
            title = "Kotlin \"Coroutines\" Guide",
            personaId = "coder",
            preview = "Use structured concurrency",
            messageCount = 2,
            updatedAt = 1_700_000_000_000L
        )
        val messages = listOf(
            ChatMessage(
                id = "m-1",
                sessionId = "s-1",
                isUser = true,
                text = "Explain Flow vs StateFlow",
                imagePath = "/tmp/photo.jpg",
                createdAt = 1_700_000_000_000L
            ),
            ChatMessage(
                id = "m-2",
                sessionId = "s-1",
                isUser = false,
                text = "StateFlow holds a current value and replays it.",
                sources = listOf(WebSource("Android Docs", "https://developer.android.com/kotlin/flow")),
                createdAt = 1_700_000_005_000L
            )
        )

        val md = ConversationExporter.formatSingleSession(session, messages, ExportFormat.MARKDOWN)
        assertTrue(md.contains("# Lumina AI Conversation Export"))
        assertTrue(md.contains("**You**"))
        assertTrue(md.contains("[Android Docs](https://developer.android.com/kotlin/flow)"))
        assertTrue(md.contains("Photo attached locally"))

        val txt = ConversationExporter.formatSingleSession(session, messages, ExportFormat.TEXT)
        assertTrue(txt.contains("Conversation: Kotlin \"Coroutines\" Guide"))
        assertTrue(txt.contains("[Lumina AI"))
        assertTrue(txt.contains("https://developer.android.com/kotlin/flow"))

        val jsonStr = ConversationExporter.formatSingleSession(session, messages, ExportFormat.JSON)
        val root = JSONObject(jsonStr)
        assertEquals("Lumina AI", root.getString("app"))
        assertEquals(1, root.getInt("conversationCount"))
        val convo = root.getJSONArray("conversations").getJSONObject(0)
        assertEquals("Kotlin \"Coroutines\" Guide", convo.getString("title"))
        val exportedMsgs = convo.getJSONArray("messages")
        assertEquals(2, exportedMsgs.length())
        assertTrue(exportedMsgs.getJSONObject(0).getBoolean("hasImage"))
        assertEquals("assistant", exportedMsgs.getJSONObject(1).getString("role"))
        assertEquals(1, exportedMsgs.getJSONObject(1).getJSONArray("sources").length())
    }

    @Test
    fun `repository recent limit keeps latest messages in chronological order`() = runTest {
        val sessionId = "recent-test"
        for (i in 1..6) {
            repository.saveMessageAndUpdateSession(
                sessionId = sessionId,
                persona = AiPersona.ASSISTANT,
                isUser = i % 2 == 1,
                text = "Message $i"
            )
            Thread.sleep(2)
        }

        val recent = repository.getRecentMessagesOnce(sessionId, limit = 3)
        assertEquals(3, recent.size)
        assertEquals(listOf("Message 4", "Message 5", "Message 6"), recent.map { it.text })
    }

    @Test
    fun `repository delete message and clear all remove attached media files`() = runTest {
        val attachDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val imgFile = File(attachDir, "test_img.jpg").apply { writeText("img") }
        val audioFile = File(attachDir, "test_audio.m4a").apply { writeText("audio") }
        val orphanFile = File(attachDir, "orphan.jpg").apply { writeText("stray") }

        val sessionId = "media-test"
        val (_, msg1) = repository.saveMessageAndUpdateSession(
            sessionId = sessionId,
            persona = AiPersona.ASSISTANT,
            isUser = true,
            text = "First",
            imagePath = imgFile.absolutePath
        )
        val (_, msg2) = repository.saveMessageAndUpdateSession(
            sessionId = sessionId,
            persona = AiPersona.ASSISTANT,
            isUser = false,
            text = "Second",
            audioPath = audioFile.absolutePath,
            audioDurationSec = 4
        )

        // Delete single message removes its image file and updates count
        repository.deleteMessage(sessionId, msg1.id)
        assertFalse(imgFile.exists())
        assertTrue(audioFile.exists())
        val updatedSession = repository.getSessionOnce(sessionId)
        assertNotNull(updatedSession)
        assertEquals(1, updatedSession?.messageCount)
        assertEquals("Second", updatedSession?.preview)

        // Clear all deletes audio file + orphan file + session row
        repository.clearAllSessions(context)
        assertFalse(audioFile.exists())
        assertFalse(orphanFile.exists())
        assertNull(repository.getSessionOnce(sessionId))
        assertNull(database.chatDao().getMessageById(msg2.id))
    }

    @Test
    fun `migration 3 to 4 adds updatedAt and composite session message indices`() {
        val dbName = "migration_v3_v4_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS chat_sessions (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "title TEXT NOT NULL, " +
                            "personaId TEXT NOT NULL, " +
                            "preview TEXT NOT NULL, " +
                            "messageCount INTEGER NOT NULL, " +
                            "updatedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS chat_messages (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "sessionId TEXT NOT NULL, " +
                            "isUser INTEGER NOT NULL, " +
                            "text TEXT NOT NULL, " +
                            "imagePath TEXT, " +
                            "audioPath TEXT, " +
                            "audioDurationSec INTEGER NOT NULL DEFAULT 0, " +
                            "sourcesJson TEXT, " +
                            "createdAt INTEGER NOT NULL, " +
                            "FOREIGN KEY(sessionId) REFERENCES chat_sessions(id) ON DELETE CASCADE)"
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_sessionId ON chat_messages(sessionId)")
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(db)

        val sessionIndices = mutableListOf<String>()
        db.query(SimpleSQLiteQuery("PRAGMA index_list('chat_sessions')")).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) sessionIndices.add(c.getString(nameIdx))
        }
        val msgIndices = mutableListOf<String>()
        db.query(SimpleSQLiteQuery("PRAGMA index_list('chat_messages')")).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) msgIndices.add(c.getString(nameIdx))
        }

        helper.close()
        context.deleteDatabase(dbName)

        assertTrue(sessionIndices.contains("index_chat_sessions_updatedAt"))
        assertTrue(msgIndices.contains("index_chat_messages_sessionId_createdAt"))
        assertFalse(msgIndices.contains("index_chat_messages_sessionId"))
    }

    @Test
    fun `migration 4 to 5 preserves chat rows and adds multimodal workspace schema`() {
        val dbName = "migration_v4_v5_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS chat_sessions (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "title TEXT NOT NULL, " +
                            "personaId TEXT NOT NULL, " +
                            "preview TEXT NOT NULL, " +
                            "messageCount INTEGER NOT NULL, " +
                            "updatedAt INTEGER NOT NULL)"
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_sessions_updatedAt ON chat_sessions(updatedAt)")
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS chat_messages (" +
                            "id TEXT NOT NULL PRIMARY KEY, " +
                            "sessionId TEXT NOT NULL, " +
                            "isUser INTEGER NOT NULL, " +
                            "text TEXT NOT NULL, " +
                            "imagePath TEXT, " +
                            "audioPath TEXT, " +
                            "audioDurationSec INTEGER NOT NULL DEFAULT 0, " +
                            "sourcesJson TEXT, " +
                            "createdAt INTEGER NOT NULL, " +
                            "FOREIGN KEY(sessionId) REFERENCES chat_sessions(id) ON DELETE CASCADE)"
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS index_chat_messages_sessionId_createdAt " +
                            "ON chat_messages(sessionId, createdAt)"
                    )
                    db.execSQL(
                        "INSERT INTO chat_sessions (id, title, personaId, preview, messageCount, updatedAt) " +
                            "VALUES ('s-legacy', 'Legacy Chat', 'assistant', 'Saved message', 1, 1700000000000)"
                    )
                    db.execSQL(
                        "INSERT INTO chat_messages (id, sessionId, isUser, text, imagePath, audioPath, audioDurationSec, sourcesJson, createdAt) " +
                            "VALUES ('m-legacy', 's-legacy', 0, 'Saved message', NULL, NULL, 0, NULL, 1700000000000)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_4_5.migrate(db)

        val msgColumns = mutableSetOf<String>()
        db.query(SimpleSQLiteQuery("PRAGMA table_info('chat_messages')")).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) msgColumns.add(c.getString(nameIdx))
        }
        val tables = mutableSetOf<String>()
        db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type='table'")).use { c ->
            while (c.moveToNext()) tables.add(c.getString(0))
        }
        var legacyText: String? = null
        var legacyFeedback = -99
        db.query(SimpleSQLiteQuery("SELECT text, feedback FROM chat_messages WHERE id='m-legacy'")).use { c ->
            if (c.moveToFirst()) {
                legacyText = c.getString(0)
                legacyFeedback = c.getInt(1)
            }
        }
        helper.close()
        context.deleteDatabase(dbName)

        assertTrue(msgColumns.containsAll(listOf("videoPath", "videoMimeType", "feedback", "followUpsJson")))
        assertTrue(tables.containsAll(listOf("memory_items", "knowledge_docs", "generated_images")))
        assertEquals("Saved message", legacyText)
        assertEquals(0, legacyFeedback)
    }

    @Test
    fun `workspace repository isolates memories per owner and supports CRUD`() = runTest {
        val workspaceRepo = WorkspaceRepository(database.workspaceDao())
        val m1 = workspaceRepo.saveMemory("user-a", "Language", "Prefer Hinglish explanations")
        workspaceRepo.saveMemory("user-b", "Style", "Short bullet points")

        val userAMemories = workspaceRepo.getMemoriesOnce("user-a")
        val userBMemories = workspaceRepo.getMemoriesOnce("user-b")
        assertEquals(1, userAMemories.size)
        assertEquals("Prefer Hinglish explanations", userAMemories.first().content)
        assertEquals(1, userBMemories.size)
        assertEquals("Short bullet points", userBMemories.first().content)

        val updated = workspaceRepo.saveMemory(
            ownerUid = "user-a",
            category = "Language",
            content = "Prefer concise Hindi and English",
            existingId = m1.id,
            existingCreatedAt = m1.createdAt
        )
        assertEquals(m1.id, updated.id)
        assertEquals("Prefer concise Hindi and English", workspaceRepo.getMemoriesOnce("user-a").first().content)

        // Deleting with wrong ownerUid must not delete user-a's memory
        workspaceRepo.deleteMemory("user-b", m1.id)
        assertEquals(1, workspaceRepo.getMemoriesOnce("user-a").size)

        workspaceRepo.deleteMemory("user-a", m1.id)
        assertTrue(workspaceRepo.getMemoriesOnce("user-a").isEmpty())
        assertEquals(1, workspaceRepo.getMemoriesOnce("user-b").size)
    }

    @Test
    fun `workspace repository knowledge base searches and cleans up local files`() = runTest {
        val workspaceRepo = WorkspaceRepository(database.workspaceDao())
        val kbDir = File(context.filesDir, "kb").apply { mkdirs() }
        val docFile = File(kbDir, "notes.txt").apply { writeText("Jetpack Compose state hoisting guide") }

        val doc = workspaceRepo.addKnowledgeDoc(
            ownerUid = "user-a",
            title = "Compose Notes",
            mimeType = "text/plain",
            sizeBytes = docFile.length(),
            extractedText = "Jetpack Compose state hoisting guide",
            localPath = docFile.absolutePath
        )

        assertEquals(1, workspaceRepo.searchKnowledgeDocs("user-a", "hoisting").size)
        assertTrue(workspaceRepo.searchKnowledgeDocs("user-b", "hoisting").isEmpty())
        assertTrue(workspaceRepo.searchKnowledgeDocs("user-a", "nonexistent").isEmpty())

        workspaceRepo.deleteKnowledgeDoc("user-a", doc.id)
        assertFalse(docFile.exists())
        assertTrue(workspaceRepo.getKnowledgeDocsOnce("user-a").isEmpty())
    }

    @Test
    fun `workspace repository image history persists and cleans up files`() = runTest {
        val workspaceRepo = WorkspaceRepository(database.workspaceDao())
        val imgDir = File(context.filesDir, "generated_images").apply { mkdirs() }
        val imgFile = File(imgDir, "studio_gen.png").apply { writeText("png-bytes") }

        val record = workspaceRepo.saveGeneratedImageRecord(
            ownerUid = "user-a",
            prompt = "Neon cyberpunk library",
            style = "Cinematic",
            aspectRatio = "16:9",
            localPath = imgFile.absolutePath
        )

        workspaceRepo.deleteGeneratedImage("user-b", record.id)
        assertTrue(imgFile.exists())

        workspaceRepo.deleteGeneratedImage("user-a", record.id)
        assertFalse(imgFile.exists())
    }

    @Test
    fun `chat repository persists video feedback followups and searches message text`() = runTest {
        val videoFile = File(File(context.filesDir, "videos").apply { mkdirs() }, "clip.mp4").apply {
            writeText("mp4")
        }
        val (_, userMsg) = repository.saveMessageAndUpdateSession(
            sessionId = "multimodal-s1",
            persona = AiPersona.ASSISTANT,
            isUser = true,
            text = "What happens in this quantum optics clip?",
            videoPath = videoFile.absolutePath,
            videoMimeType = "video/mp4"
        )
        val (_, assistantMsg) = repository.saveMessageAndUpdateSession(
            sessionId = "multimodal-s1",
            persona = AiPersona.ASSISTANT,
            isUser = false,
            text = "It demonstrates double-slit photon interference.",
            followUps = listOf("Explain wave-particle duality", "Show the math formula")
        )
        repository.updateMessageFeedback(assistantMsg.id, 1)

        val fetched = repository.getMessagesOnce("multimodal-s1")
        assertEquals(videoFile.absolutePath, fetched[0].videoPath)
        assertEquals("video/mp4", fetched[0].videoMimeType)
        assertEquals(1, fetched[1].feedback)
        assertEquals(listOf("Explain wave-particle duality", "Show the math formula"), fetched[1].followUps)

        val matches = repository.searchSessionIdsByMessageContent("double-slit")
        assertTrue(matches.contains("multimodal-s1"))
        assertFalse(matches.contains("other-session"))

        // Deleting session cleans up the attached video file too
        repository.deleteSession("multimodal-s1")
        assertFalse(videoFile.exists())
    }

    @Test
    fun `conversation exporter renders escaped HTML with video and feedback metadata`() {
        val session = ChatSession(
            id = "html-1",
            title = "Security <Test> & Notes",
            personaId = "assistant",
            preview = "Escaped safely",
            messageCount = 2,
            updatedAt = 1_700_000_000_000L
        )
        val messages = listOf(
            ChatMessage(
                id = "h-1",
                sessionId = "html-1",
                isUser = true,
                text = "<script>alert('xss')</script>",
                videoPath = "/tmp/demo.mp4",
                videoMimeType = "video/mp4",
                createdAt = 1_700_000_000_000L
            ),
            ChatMessage(
                id = "h-2",
                sessionId = "html-1",
                isUser = false,
                text = "All safe & escaped.",
                feedback = 1,
                createdAt = 1_700_000_005_000L
            )
        )
        val html = ConversationExporter.formatSingleSession(session, messages, ExportFormat.HTML)
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertFalse(html.contains("<script>alert"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("Security &lt;Test&gt; &amp; Notes"))
        assertTrue(html.contains("Video attached"))
        assertTrue(html.contains("Helpful"))
    }

    @Test
    fun `chat repository renames session cleanly and ignores blank titles`() = runTest {
        val (created, _) = repository.saveMessageAndUpdateSession(
            sessionId = "rename-1",
            persona = AiPersona.ASSISTANT,
            isUser = true,
            text = "Initial question"
        )
        assertEquals("Initial question", created.title)

        val ignored = repository.renameSession("rename-1", "   ")
        assertNull(ignored)

        val renamed = repository.renameSession("rename-1", "Quantum Computing Roadmap")
        assertNotNull(renamed)
        assertEquals("Quantum Computing Roadmap", repository.getSessionOnce("rename-1")?.title)
    }

    @Test
    fun `media helper extracts readable text from DOCX and XLSX archives`() {
        val docxBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("word/document.xml"))
                zos.write(
                    """<?xml version="1.0" encoding="UTF-8"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:body>
                        <w:p><w:r><w:t>Lumina Architecture Brief</w:t></w:r></w:p>
                        <w:p><w:r><w:t>Offline-first Room with Gemini AI.</w:t></w:r></w:p>
                      </w:body>
                    </w:document>""".trimIndent().toByteArray()
                )
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val docxText = MediaFileHelper.extractReadableText(
            bytes = docxBytes,
            mimeType = MediaFileHelper.guessDocumentMime("brief.docx"),
            fileName = "brief.docx"
        )
        assertTrue(docxText.contains("Lumina Architecture Brief"))
        assertTrue(docxText.contains("Offline-first Room with Gemini AI."))

        val xlsxBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
                zos.write(
                    """<?xml version="1.0" encoding="UTF-8"?>
                    <sst><si><t>Quarter</t></si><si><t>Revenue</t></si></sst>""".trimIndent().toByteArray()
                )
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zos.write(
                    """<?xml version="1.0" encoding="UTF-8"?>
                    <worksheet><sheetData>
                      <row><c t="s"><v>0</v></c><c t="s"><v>1</v></c></row>
                      <row><c><v>2026</v></c><c><v>4200</v></c></row>
                    </sheetData></worksheet>""".trimIndent().toByteArray()
                )
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val xlsxText = MediaFileHelper.extractReadableText(
            bytes = xlsxBytes,
            mimeType = MediaFileHelper.guessDocumentMime("report.xlsx"),
            fileName = "report.xlsx"
        )
        assertTrue(xlsxText.contains("Quarter | Revenue"))
        assertTrue(xlsxText.contains("2026 | 4200"))
    }

    @Test
    fun `migration 5 to 6 preserves existing data and adds assistant tasks and custom personas`() {
        val dbName = "migration_v5_v6_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS memory_items (" +
                            "id TEXT NOT NULL PRIMARY KEY, ownerUid TEXT NOT NULL, category TEXT NOT NULL, " +
                            "content TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
                    )
                    db.execSQL(
                        "INSERT INTO memory_items (id, ownerUid, category, content, createdAt, updatedAt) " +
                            "VALUES ('mem-v5', 'u1', 'Tone', 'Be concise', 100, 100)"
                    )
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_5_6.migrate(db)

        val tables = mutableSetOf<String>()
        db.query(SimpleSQLiteQuery("SELECT name FROM sqlite_master WHERE type='table'")).use { c ->
            while (c.moveToNext()) tables.add(c.getString(0))
        }
        var preservedContent: String? = null
        db.query(SimpleSQLiteQuery("SELECT content FROM memory_items WHERE id='mem-v5'")).use { c ->
            if (c.moveToFirst()) preservedContent = c.getString(0)
        }
        helper.close()
        context.deleteDatabase(dbName)

        assertTrue(tables.contains("assistant_tasks"))
        assertTrue(tables.contains("custom_personas"))
        assertEquals("Be concise", preservedContent)
    }

    @Test
    fun `office file generator builds valid pdf docx pptx and xlsx files`() = runTest {
        val sample = GeneratedDocContent(
            title = "Q3 Product Launch",
            subtitle = "Executive Launch Summary",
            sections = listOf(
                WorldSection("Overview", "Lumina adds multimodal tools and offline export."),
                WorldSection("Timeline", "Beta in August, GA in September.")
            ),
            tableHeaders = listOf("Milestone", "Owner", "Status"),
            tableRows = listOf(
                listOf("Agent Mode", "AI Core", "Complete"),
                listOf("File Creator", "Storage", "Complete")
            ),
            slides = listOf(
                GeneratedSlide("Launch Overview", listOf("15 new capabilities", "Live Camera & Canvas"), "Keep brief"),
                GeneratedSlide("Next Steps", listOf("Rollout", "Feedback"), "Collect telemetry")
            )
        )

        val pdfArtifact = OfficeFileGenerator.generateFile(context, sample, GeneratedFileFormat.PDF)
        val pdfFile = File(pdfArtifact.filePath)
        assertTrue(pdfFile.exists() && pdfFile.length() > 100L)
        assertTrue(pdfFile.readText(Charsets.ISO_8859_1).startsWith("%PDF-"))

        val docxArtifact = OfficeFileGenerator.generateFile(context, sample, GeneratedFileFormat.DOCX)
        val docxBytes = File(docxArtifact.filePath).readBytes()
        assertTrue(MediaFileHelper.extractReadableText(docxBytes, docxArtifact.format.mimeType, docxArtifact.fileName).contains("Q3 Product Launch"))

        val pptxArtifact = OfficeFileGenerator.generateFile(context, sample, GeneratedFileFormat.PPTX)
        ZipFile(File(pptxArtifact.filePath)).use { zip ->
            assertNotNull(zip.getEntry("ppt/presentation.xml"))
            assertNotNull(zip.getEntry("ppt/slides/slide1.xml"))
            assertNotNull(zip.getEntry("ppt/slides/slide2.xml"))
        }

        val xlsxArtifact = OfficeFileGenerator.generateFile(context, sample, GeneratedFileFormat.XLSX)
        val xlsxBytes = File(xlsxArtifact.filePath).readBytes()
        val xlsxReadable = MediaFileHelper.extractReadableText(xlsxBytes, xlsxArtifact.format.mimeType, xlsxArtifact.fileName)
        assertTrue(xlsxReadable.contains("Milestone | Owner | Status"))
        assertTrue(xlsxReadable.contains("Agent Mode | AI Core | Complete"))
    }

    @Test
    fun `workspace repository manages assistant tasks and custom personas with owner isolation`() = runTest {
        val workspaceRepo = WorkspaceRepository(database.workspaceDao())
        val task = workspaceRepo.saveAssistantTask("u-1", "Renew Passport", "Bring ID", "Friday", TaskPriority.HIGH)
        workspaceRepo.saveAssistantTask("u-2", "Other Task", "", "Today", TaskPriority.LOW)

        assertEquals(1, workspaceRepo.observeAssistantTasks("u-1").first().size)
        workspaceRepo.setAssistantTaskCompleted("u-1", task.id, true)
        assertTrue(workspaceRepo.observeAssistantTasks("u-1").first().first().completed)
        workspaceRepo.clearCompletedAssistantTasks("u-1")
        assertTrue(workspaceRepo.observeAssistantTasks("u-1").first().isEmpty())
        assertEquals(1, workspaceRepo.observeAssistantTasks("u-2").first().size)

        val persona = workspaceRepo.saveCustomPersona(
            ownerUid = "u-1",
            name = "Coach",
            tagline = "Concise & motivating",
            systemPrompt = "Always end with an action step."
        )
        assertEquals(1, workspaceRepo.observeCustomPersonas("u-1").first().size)
        workspaceRepo.deleteCustomPersona("u-2", persona.id)
        assertEquals(1, workspaceRepo.observeCustomPersonas("u-1").first().size)
        workspaceRepo.deleteCustomPersona("u-1", persona.id)
        assertTrue(workspaceRepo.observeCustomPersonas("u-1").first().isEmpty())
    }

    @Test
    fun `voice navigation parser voice speed and share link token helpers work reliably`() {
        assertEquals(VoiceNavAction.NewChat, VoiceNavigationParser.parse("Start a new chat"))
        assertEquals(VoiceNavAction.OpenSettings, VoiceNavigationParser.parse("open settings"))
        assertEquals(VoiceNavAction.SetTheme(true), VoiceNavigationParser.parse("enable dark mode"))
        val studioNav = VoiceNavigationParser.parse("open studio") as VoiceNavAction.OpenTab
        assertEquals(AppTab.STUDIO, studioNav.tab)
        val agentNav = VoiceNavigationParser.parse("open agent") as VoiceNavAction.OpenStudioTool
        assertEquals(StudioTool.AGENT, agentNav.tool)
        // Normal long questions must not be hijacked as navigation
        assertNull(VoiceNavigationParser.parse("Can you explain how dark mode works in Jetpack Compose?"))

        assertEquals(VoiceSpeed.SLOW, VoiceSpeed.fromRate(0.75f))
        assertEquals(VoiceSpeed.FAST, VoiceSpeed.fromRate(1.4f))

        val token = "123e4567-e89b-12d3-a456-426614174000"
        val formatted = FirestoreSyncRepository.formatShareLink(token)
        assertEquals(token, FirestoreSyncRepository.extractShareToken(formatted))
        assertTrue(FirestoreSyncRepository.isValidTokenFormat(token))
        assertFalse(FirestoreSyncRepository.isValidTokenFormat("short"))
        assertFalse(FirestoreSyncRepository.isValidTokenFormat("../../bad_token"))
    }
}

package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.data.DeepLinkParser
import com.example.data.LEGACY_SHARED_PREFS_NAME
import com.example.data.LuminaDeepLink
import com.example.data.LuminaPreferencesStore
import com.example.data.remote.CloudMediaStorageRepository
import com.example.model.AiModelMode
import com.example.model.AssistantTask
import com.example.model.KnowledgeDoc
import com.example.model.TaskPriority
import com.example.model.VoiceSpeed
import com.example.notifications.ReminderScheduler
import com.example.notifications.ReminderWorker
import com.example.viewmodel.KnowledgeSearchEngine
import com.example.viewmodel.MediaFileHelper
import com.example.viewmodel.PdfIntelligenceExtractor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PhaseUpgradesTest {

    private lateinit var context: Context
    private val validToken = "a1b2c3d4-e5f6-4789-abcd-ef0123456789"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val wmConfig = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, wmConfig)
    }

    // --- PHASE 1: App Links & Deep Linking ---

    @Test
    fun `DeepLinkParser accepts valid https and custom lumina shared links`() {
        val httpsLink = DeepLinkParser.parseUri(Uri.parse("https://lumina.ai/shared/$validToken"))
        assertEquals(LuminaDeepLink.SharedChat(validToken), httpsLink)

        val customLink = DeepLinkParser.parseUri(Uri.parse("lumina://shared/$validToken?utm=share"))
        assertEquals(LuminaDeepLink.SharedChat(validToken), customLink)

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.lumina.ai/shared/$validToken"))
        assertEquals(LuminaDeepLink.SharedChat(validToken), DeepLinkParser.parseIntent(intent))
    }

    @Test
    fun `DeepLinkParser handles assistant notification deep links and rejects untrusted hosts`() {
        val assistantIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(DeepLinkParser.EXTRA_OPEN_ASSISTANT_TASK_ID, "task-42")
        }
        assertEquals(LuminaDeepLink.AssistantReminder("task-42"), DeepLinkParser.parseIntent(assistantIntent))

        assertEquals(
            LuminaDeepLink.AssistantReminder(null),
            DeepLinkParser.parseUri(Uri.parse("lumina://assistant"))
        )

        // Reject spoofing hosts, short tokens, or non-UUID characters
        assertNull(DeepLinkParser.parseUri(Uri.parse("https://evil.example.com/shared/$validToken")))
        assertNull(DeepLinkParser.parseUri(Uri.parse("https://lumina.ai/shared/too_short")))
        assertNull(DeepLinkParser.parseUri(Uri.parse("https://lumina.ai/other/$validToken")))
    }

    // --- PHASE 2: Smart Notifications (WorkManager) ---

    @Test
    fun `ReminderScheduler parses natural due labels accurately`() {
        val now = 1_750_000_000_000L
        assertEquals(15L * 60_000L, ReminderScheduler.computeDelayMillis("In 15 min", nowMillis = now))
        assertEquals(2L * 3_600_000L, ReminderScheduler.computeDelayMillis("in 2 hours", nowMillis = now))
        val tomorrowDelay = ReminderScheduler.computeDelayMillis("Tomorrow 9 AM", nowMillis = now)
        assertNotNull(tomorrowDelay)
        assertTrue(tomorrowDelay!! in 3_600_000L..(48L * 3_600_000L))
        assertNull(ReminderScheduler.computeDelayMillis("", nowMillis = now))
    }

    @Test
    fun `ReminderScheduler enqueues and cancels unique WorkManager reminders`() {
        val task = AssistantTask(
            id = "task-101",
            ownerUid = "user-1",
            title = "Review quarterly PDF brief",
            notes = "Check page 2 summary",
            dueLabel = "In 15 min",
            priority = TaskPriority.HIGH,
            completed = false,
            createdAt = System.currentTimeMillis()
        )
        val scheduled = ReminderScheduler.scheduleReminder(context, task)
        assertTrue(scheduled)

        val workManager = WorkManager.getInstance(context)
        val enqueued = workManager.getWorkInfosForUniqueWork(ReminderScheduler.uniqueWorkName(task.id)).get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued.first().state)

        ReminderScheduler.cancelReminder(context, task.id)
        val afterCancel = workManager.getWorkInfosForUniqueWork(ReminderScheduler.uniqueWorkName(task.id)).get()
        assertEquals(WorkInfo.State.CANCELLED, afterCancel.first().state)
    }

    @Test
    fun `ReminderWorker succeeds with valid task input and fails gracefully on missing title`() {
        val worker = TestWorkerBuilder<ReminderWorker>(
            context = context,
            executor = SynchronousExecutor(),
            inputData = workDataOf(
                ReminderWorker.KEY_TASK_ID to "task-202",
                ReminderWorker.KEY_TITLE to "Submit tax receipts",
                ReminderWorker.KEY_NOTES to "Include Q4 invoices",
                ReminderWorker.KEY_PRIORITY to "High"
            )
        ).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())

        val emptyWorker = TestWorkerBuilder<ReminderWorker>(
            context = context,
            executor = SynchronousExecutor(),
            inputData = workDataOf()
        ).build()
        assertEquals(ListenableWorker.Result.failure(), emptyWorker.doWork())
    }

    // --- PHASE 3: Advanced PDF Intelligence (Multi-PDF & Search) ---

    private fun buildTestPdfBytes(vararg pageLines: String): ByteArray {
        val sb = StringBuilder()
        val offsets = mutableListOf(0) // object 0 unused
        fun appendObj(id: Int, body: String) {
            offsets += sb.length
            sb.append("$id 0 obj\n$body\nendobj\n")
        }

        sb.append("%PDF-1.4\n")
        val pageCount = pageLines.size.coerceAtLeast(1)
        val pagesObjId = 2
        val fontObjId = 3
        val pageObjIds = (0 until pageCount).map { 4 + it * 2 }
        val contentObjIds = (0 until pageCount).map { 5 + it * 2 }

        appendObj(1, "<< /Type /Catalog /Pages $pagesObjId 0 R >>")
        appendObj(
            pagesObjId,
            "<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count $pageCount >>"
        )
        appendObj(fontObjId, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")

        for (i in 0 until pageCount) {
            val rawText = pageLines.getOrElse(i) { "" }
            val escaped = rawText
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)")
            val streamData = if (escaped.isNotBlank()) {
                "BT /F1 12 Tf 50 700 Td ($escaped) Tj ET"
            } else {
                ""
            }
            appendObj(
                pageObjIds[i],
                "<< /Type /Page /Parent $pagesObjId 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 $fontObjId 0 R >> >> /Contents ${contentObjIds[i]} 0 R >>"
            )
            appendObj(
                contentObjIds[i],
                "<< /Length ${streamData.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$streamData\nendstream"
            )
        }

        val xrefOffset = sb.length
        val totalObjs = offsets.size
        sb.append("xref\n0 $totalObjs\n")
        sb.append("0000000000 65535 f \n")
        for (idx in 1 until totalObjs) {
            sb.append(String.format("%010d 00000 n \n", offsets[idx]))
        }
        sb.append("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    @Test
    fun `PdfIntelligenceExtractor extracts multi-page PDF text and handles blank PDFs safely`() = runTest {
        val pdfBytes = buildTestPdfBytes(
            "Quarterly Revenue Report grew by 28 percent in Q4.",
            "Engineering velocity improved using Jetpack Compose and WorkManager."
        )
        val result = PdfIntelligenceExtractor.extractEmbeddedTextOnly(context, pdfBytes, "q4_report.pdf")
        assertEquals(2, result.pageCount)
        assertFalse(result.usedOcr)
        assertTrue(result.text.contains("Page 1"))
        assertTrue(result.text.contains("Quarterly Revenue Report"))
        assertTrue(result.text.contains("Page 2"))
        assertTrue(result.text.contains("Jetpack Compose"))

        // Verify MediaFileHelper sync bridge also extracts PDFs
        val helperText = MediaFileHelper.extractReadableText(pdfBytes, "application/pdf", "q4_report.pdf", context)
        assertTrue(helperText.contains("WorkManager"))

        // Verify sparse/blank PDF does not crash when OCR fallback path is invoked
        val blankPdf = buildTestPdfBytes("")
        val fallbackResult = PdfIntelligenceExtractor.extractTextWithOcrFallback(context, blankPdf, "blank.pdf")
        assertEquals(1, fallbackResult.pageCount)
    }

    @Test
    fun `KnowledgeSearchEngine ranks multi-PDF results and preserves context across documents`() {
        val doc1 = KnowledgeDoc(
            id = "pdf-1",
            ownerUid = "u1",
            title = "architecture_guide.pdf",
            mimeType = "application/pdf",
            sizeBytes = 2048L,
            extractedText = "Lumina uses MVVM with Jetpack Compose and WorkManager for reliable background tasks.",
            localPath = null,
            addedAt = 1L
        )
        val doc2 = KnowledgeDoc(
            id = "pdf-2",
            ownerUid = "u1",
            title = "budget_summary.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1024L,
            extractedText = "Marketing spend totaled 12000 USD across social campaigns.",
            localPath = null,
            addedAt = 2L
        )
        val doc3 = KnowledgeDoc(
            id = "pdf-3",
            ownerUid = "u1",
            title = "security_notes.pdf",
            mimeType = "application/pdf",
            sizeBytes = 1500L,
            extractedText = "WorkManager tasks cancel cleanly when deleted and App Links enforce host validation.",
            localPath = null,
            addedAt = 3L
        )

        val hits = KnowledgeSearchEngine.searchDocuments(listOf(doc1, doc2, doc3), "WorkManager App Links")
        assertEquals(2, hits.size)
        assertEquals("pdf-3", hits.first().doc.id)
        assertTrue(hits.first().snippet.contains("WorkManager", ignoreCase = true))

        val contextBundle = KnowledgeSearchEngine.buildMultiDocContext(listOf(doc1, doc2, doc3), "WorkManager budget")
        assertEquals(3, contextBundle.size)
        assertTrue(contextBundle.any { it.first.id == "pdf-2" && it.second.contains("12000 USD") })
    }

    // --- PHASE 4: DataStore Migration & Cloud Media Storage Paths ---

    @Test
    fun `LuminaPreferencesStore migrates existing SharedPreferences values losslessly`() = runTest {
        val legacyPrefs = context.getSharedPreferences(LEGACY_SHARED_PREFS_NAME, Context.MODE_PRIVATE)
        legacyPrefs.edit()
            .putBoolean("is_dark_theme", false)
            .putBoolean("save_history_enabled", true)
            .putBoolean("cloud_sync_enabled", false)
            .putString("user_name", "Migrated User")
            .putString("user_bio", "Android Architect")
            .putString("model_mode", AiModelMode.DEEP.id)
            .putBoolean("web_search_enabled", true)
            .putBoolean("ai_memory_enabled", false)
            .putFloat("voice_speed", VoiceSpeed.FAST.rate)
            .commit()

        val store = LuminaPreferencesStore.getInstance(context)
        val snapshot = store.readSnapshot()
        assertFalse(snapshot.isDarkTheme)
        assertTrue(snapshot.saveHistoryEnabled)
        assertFalse(snapshot.cloudSyncEnabled)
        assertEquals("Migrated User", snapshot.userName)
        assertEquals("Android Architect", snapshot.userBio)
        assertEquals(AiModelMode.DEEP, snapshot.modelMode)
        assertTrue(snapshot.webSearchEnabled)
        assertFalse(snapshot.memoryEnabled)
        assertEquals(VoiceSpeed.FAST, snapshot.voiceSpeed)

        // Verify subsequent updates persist in DataStore
        store.setDarkTheme(true)
        assertTrue(store.readSnapshot().isDarkTheme)
    }

    @Test
    fun `CloudMediaStorageRepository builds strictly owner-scoped paths for image, audio, and video`() {
        val uid = "user_abc_123"
        val imgPath = CloudMediaStorageRepository.buildStoragePath(
            uid = uid,
            sessionId = "sess/1",
            messageId = "msg-1",
            mediaKind = "image",
            originalFileName = "photo.png",
            mimeType = "image/png"
        )
        assertEquals("users/user_abc_123/media/sess_1/msg-1.png", imgPath)
        assertTrue(CloudMediaStorageRepository.isOwnedMediaPath(uid, imgPath))

        val videoPath = CloudMediaStorageRepository.buildStoragePath(
            uid = uid,
            sessionId = "sess-2",
            messageId = "msg-2",
            mediaKind = "video",
            originalFileName = "clip.mp4",
            mimeType = "video/mp4"
        )
        assertEquals("users/user_abc_123/media/sess-2/msg-2.mp4", videoPath)

        // Cross-user or traversal paths must be rejected
        assertFalse(CloudMediaStorageRepository.isOwnedMediaPath(uid, "users/other_user/media/sess-2/msg-2.mp4"))
        assertFalse(CloudMediaStorageRepository.isOwnedMediaPath(uid, "users/user_abc_123/media/../other/msg.jpg"))
    }
}

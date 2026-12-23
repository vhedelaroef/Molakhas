package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiChatSessionEntity
import com.example.data.local.BackupValidationException
import com.example.data.local.HighlightNoteEntity
import com.example.data.local.LocalBackupManager
import com.example.data.local.MulakhisDatabase
import com.example.data.local.SummaryEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalBackupManagerTest {

    private lateinit var db: MulakhisDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            MulakhisDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun export_and_import_round_trip_preserves_summaries_chats_and_highlights() = runBlocking {
        val summaries = listOf(
            SummaryEntity(
                documentTitle = "ملخص الذكاء الاصطناعي",
                formatLabel = "PDF",
                scopeLabel = "الفصول 1-3",
                styleName = "NARRATIVE",
                lengthName = "LONG",
                customInstructions = "ركز على الأمثلة",
                providerLabel = "Gemini",
                modelName = "gemini-3.5-flash-lite",
                markdownContent = "# عنوان\nمحتوى محفوظ.",
                sourceWords = 1500,
                chunksProcessed = 3,
                usedMapReduce = true,
                createdAtMillis = 1_700_000_000_000L,
                sourceContext = "نص المصدر",
                isFavorite = true,
                folder = "أبحاث",
                tags = "AI,Research",
                notes = "ملاحظة مهمة"
            )
        )
        val chats = listOf(
            AiChatSessionEntity(
                title = "جلسة نقاش علمية",
                messagesJson = """[{"id":"u1","isUser":true,"text":"مرحبا","ts":1700000000000}]""",
                messageCount = 1,
                webSearchEnabled = true,
                verifiedOnly = true,
                createdAtMillis = 1_700_000_001_000L,
                updatedAtMillis = 1_700_000_002_000L,
                isPinned = true
            )
        )
        val highlights = listOf(
            HighlightNoteEntity(
                summaryKey = "ملخص الذكاء الاصطناعي|1700000000000",
                excerpt = "التركيز على التحقق العلمي",
                note = "مقارنة مع ورقة 2025",
                colorIndex = 2,
                createdAtMillis = 1_700_000_003_000L
            )
        )

        val out = ByteArrayOutputStream()
        LocalBackupManager.exportToStream(out, summaries, chats, highlights)

        val report = LocalBackupManager.importFromStream(ByteArrayInputStream(out.toByteArray()), db)
        assertEquals(1, report.summariesImported)
        assertEquals(1, report.chatsImported)
        assertEquals(1, report.highlightsImported)

        val restoredSum = db.summaryDao().getAllOnce().single()
        assertEquals("ملخص الذكاء الاصطناعي", restoredSum.documentTitle)
        assertEquals("أبحاث", restoredSum.folder)
        assertEquals("AI,Research", restoredSum.tags)
        assertTrue(restoredSum.isFavorite)

        val restoredChat = db.aiChatSessionDao().getAllOnce().single()
        assertEquals("جلسة نقاش علمية", restoredChat.title)
        assertTrue(restoredChat.isPinned)
        assertTrue(restoredChat.verifiedOnly)

        val restoredHl = db.highlightNoteDao().getAllOnce().single()
        assertEquals("التركيز على التحقق العلمي", restoredHl.excerpt)
    }

    @Test
    fun intra_file_duplicates_and_existing_records_are_deduplicated() = runBlocking {
        val dupSummary = JSONObject()
            .put("documentTitle", "Repeated Note")
            .put("createdAtMillis", 1_700_000_500_000L)
            .put("markdownContent", "Body")
        val dupChat = JSONObject()
            .put("title", "Repeated Chat")
            .put("createdAtMillis", 1_700_000_500_000L)
            .put("messagesJson", "[]")
        val dupHighlight = JSONObject()
            .put("summaryKey", "k1")
            .put("excerpt", "Same Quote")

        val payload = JSONObject()
            .put("app", LocalBackupManager.EXPECTED_APP_ID)
            .put("version", LocalBackupManager.BACKUP_FORMAT_VERSION)
            .put("summaries", JSONArray().put(dupSummary).put(JSONObject(dupSummary.toString())))
            .put("aiChats", JSONArray().put(dupChat).put(JSONObject(dupChat.toString())))
            .put("highlights", JSONArray().put(dupHighlight).put(JSONObject(dupHighlight.toString())))
            .toString()

        val first = LocalBackupManager.importFromStream(ByteArrayInputStream(payload.toByteArray()), db)
        assertEquals(1, first.summariesImported)
        assertEquals(1, first.chatsImported)
        assertEquals(1, first.highlightsImported)

        val second = LocalBackupManager.importFromStream(ByteArrayInputStream(payload.toByteArray()), db)
        assertEquals(0, second.summariesImported)
        assertEquals(0, second.chatsImported)
        assertEquals(0, second.highlightsImported)
    }

    @Test
    fun rejects_corrupt_unsupported_version_oversized_and_rolls_back_atomically() = runBlocking {
        val badPayloads = listOf(
            "{not-valid-json",
            JSONObject().put("app", "WrongApp").put("version", 1).put("summaries", JSONArray()).toString(),
            JSONObject().put("app", LocalBackupManager.EXPECTED_APP_ID).put("version", 99).put("summaries", JSONArray()).toString(),
            JSONObject().put("app", LocalBackupManager.EXPECTED_APP_ID).put("version", 1).toString()
        )

        badPayloads.forEach { bad ->
            var thrown = false
            try {
                LocalBackupManager.importFromStream(ByteArrayInputStream(bad.toByteArray()), db)
            } catch (_: BackupValidationException) {
                thrown = true
            }
            assertTrue("Expected BackupValidationException for payload: $bad", thrown)
        }

        // Valid summary followed by invalid chat messagesJson in same backup -> transaction must roll back EVERYTHING
        val partialPoisonPayload = JSONObject()
            .put("app", LocalBackupManager.EXPECTED_APP_ID)
            .put("version", 1)
            .put(
                "summaries",
                JSONArray().put(
                    JSONObject()
                        .put("documentTitle", "Should Rollback")
                        .put("createdAtMillis", 123456L)
                        .put("markdownContent", "Text")
                )
            )
            .put(
                "aiChats",
                JSONArray().put(
                    JSONObject()
                        .put("title", "Broken Chat")
                        .put("messagesJson", "not-a-json-array")
                )
            )
            .toString()

        var poisonFailed = false
        try {
            LocalBackupManager.importFromStream(ByteArrayInputStream(partialPoisonPayload.toByteArray()), db)
        } catch (_: BackupValidationException) {
            poisonFailed = true
        }
        assertTrue(poisonFailed)
        assertEquals(0, db.summaryDao().getAllOnce().size)

        // Size cap enforcement
        val validSmall = JSONObject()
            .put("app", LocalBackupManager.EXPECTED_APP_ID)
            .put("version", 1)
            .put("summaries", JSONArray())
            .toString()
        var sizeRejected = false
        try {
            LocalBackupManager.importFromStream(
                ByteArrayInputStream(validSmall.toByteArray()),
                db,
                maxBackupBytes = 10
            )
        } catch (_: BackupValidationException) {
            sizeRejected = true
        }
        assertTrue(sizeRejected)
    }
}

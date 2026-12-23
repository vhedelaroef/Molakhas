package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudSummary
import com.example.data.cloud.CloudSummaryRepository
import com.example.data.local.SummaryEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncAndUtf8Test {

    @Test
    fun truncateUtf8Bytes_respects_exact_byte_budget_for_arabic_and_emoji_surrogates() {
        val arabic = "م".repeat(200) // 400 UTF-8 bytes
        val truncatedArabic = CloudSummary.truncateUtf8Bytes(arabic, 290)
        assertTrue(truncatedArabic.toByteArray(Charsets.UTF_8).size <= 290)
        assertEquals(145, truncatedArabic.length)

        // 4-byte supplementary plane emoji must never leave a dangling UTF-16 high surrogate
        val emojis = "🚀".repeat(20) // 80 UTF-8 bytes, 40 UTF-16 chars
        val truncatedEmoji = CloudSummary.truncateUtf8Bytes(emojis, 10)
        assertEquals(8, truncatedEmoji.toByteArray(Charsets.UTF_8).size)
        assertEquals(2, truncatedEmoji.codePointCount(0, truncatedEmoji.length))
        assertEquals("🚀🚀", truncatedEmoji)
    }

    @Test
    fun cloud_maps_bound_multibyte_fields_to_firestore_rules_and_1mib_doc_ceiling() {
        val entity = SummaryEntity(
            documentTitle = "تقرير ".repeat(100),
            formatLabel = "PDF_" + "ع".repeat(40),
            scopeLabel = "الفصل ".repeat(40),
            styleName = "BULLET_POINTS",
            lengthName = "LONG",
            customInstructions = "تعليمات ".repeat(1000),
            providerLabel = "م".repeat(100),
            modelName = "نموذج ".repeat(50),
            markdownContent = "ن".repeat(200_000), // 400,000 UTF-8 bytes
            sourceWords = 5000,
            chunksProcessed = 10,
            usedMapReduce = true,
            createdAtMillis = 1_700_000_000_000L,
            sourceContext = "م".repeat(40_000),
            isFavorite = true
        )

        val createMap = CloudSummary.toCreateMap(entity)
        assertTrue((createMap["documentTitle"] as String).toByteArray(Charsets.UTF_8).size <= 300)
        assertTrue((createMap["formatLabel"] as String).toByteArray(Charsets.UTF_8).size <= 60)
        assertTrue((createMap["scopeLabel"] as String).toByteArray(Charsets.UTF_8).size <= 160)
        assertTrue((createMap["customInstructions"] as String).toByteArray(Charsets.UTF_8).size <= 4000)
        assertTrue((createMap["providerLabel"] as String).toByteArray(Charsets.UTF_8).size <= 120)
        assertTrue((createMap["modelName"] as String).toByteArray(Charsets.UTF_8).size <= 120)
        assertTrue((createMap["markdownContent"] as String).toByteArray(Charsets.UTF_8).size <= 350_000)
        assertTrue((createMap["sourceContext"] as String).toByteArray(Charsets.UTF_8).size <= 65_000)
        assertTrue(CloudSummary.estimateDocumentUtf8Bytes(createMap) <= CloudSummary.MAX_SAFE_DOCUMENT_BYTES)
    }

    @Test
    fun observeCloudSummaries_rejects_unauthenticated_access_before_attaching_listener() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val app = FirebaseApp.getApps(ctx).firstOrNull() ?: FirebaseApp.initializeApp(
            ctx,
            FirebaseOptions.Builder()
                .setApplicationId("1:123456789:android:abcdef123456")
                .setApiKey("AIzaSyTestDummyApiKey000000000000000")
                .setProjectId("demo-no-project")
                .build()
        )
        val firestore = FirebaseFirestore.getInstance(app)
        val auth = FirebaseAuth.getInstance(app)
        auth.signOut()

        val repo = CloudSummaryRepository(db = firestore, auth = auth)
        var rejected = false
        try {
            repo.observeCloudSummaries("alice_uid").first()
        } catch (e: IllegalStateException) {
            rejected = e.message?.contains("signed in", ignoreCase = true) == true
        }
        assertTrue("observeCloudSummaries must fail closed when signed out", rejected)
    }
}

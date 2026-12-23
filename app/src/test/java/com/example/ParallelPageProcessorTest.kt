package com.example

import com.example.data.parser.PageExtractionConfig
import com.example.data.parser.PageProcessingError
import com.example.data.parser.ParallelPageProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ParallelPageProcessorTest {

    @Test
    fun benchmark_10_50_100_pages_sequential_vs_parallel_vs_batch() = runBlocking {
        val pageSizes = listOf(10, 50, 100)
        val singlePageLatencyMs = 20L
        val batch2LatencyMs = 26L

        for (count in pageSizes) {
            val pages = (0 until count).toList()

            val seqStart = System.nanoTime()
            val seqResult = ParallelPageProcessor.processPagesInParallel(
                targetPageIndices = pages,
                config = PageExtractionConfig(maxConcurrency = 1, maxRetries = 1, batchSize = 1),
                extractSinglePage = { idx ->
                    delay(singlePageLatencyMs)
                    "Page ${idx + 1} text"
                }
            )
            val seqMs = (System.nanoTime() - seqStart) / 1_000_000L

            val maxInFlight = AtomicInteger(0)
            val currentInFlight = AtomicInteger(0)
            val parStart = System.nanoTime()
            val parResult = ParallelPageProcessor.processPagesInParallel(
                targetPageIndices = pages,
                config = PageExtractionConfig(maxConcurrency = 4, maxRetries = 1, batchSize = 1),
                extractSinglePage = { idx ->
                    val active = currentInFlight.incrementAndGet()
                    maxInFlight.updateAndGet { prev -> maxOf(prev, active) }
                    try {
                        delay(singlePageLatencyMs)
                        "Page ${idx + 1} text"
                    } finally {
                        currentInFlight.decrementAndGet()
                    }
                }
            )
            val parMs = (System.nanoTime() - parStart) / 1_000_000L

            val batchCallCount = AtomicInteger(0)
            val batchStart = System.nanoTime()
            val batchResult = ParallelPageProcessor.processPagesInParallel(
                targetPageIndices = pages,
                config = PageExtractionConfig(maxConcurrency = 4, maxRetries = 1, batchSize = 2),
                extractBatch = { batch ->
                    batchCallCount.incrementAndGet()
                    delay(batch2LatencyMs)
                    batch.associateWith { idx -> "Page ${idx + 1} text" }
                },
                extractSinglePage = { idx ->
                    delay(singlePageLatencyMs)
                    "Page ${idx + 1} text"
                }
            )
            val batchMs = (System.nanoTime() - batchStart) / 1_000_000L

            assertEquals(count, seqResult.extractedCount)
            assertEquals(count, parResult.extractedCount)
            assertEquals(count, batchResult.extractedCount)
            assertEquals(pages, parResult.pageTextsByIndex.keys.toList())
            assertEquals(pages, batchResult.pageTextsByIndex.keys.toList())
            assertTrue("Expected bounded concurrency <= 4, got ${maxInFlight.get()}", maxInFlight.get() <= 4)
            assertTrue("Expected concurrent execution > 1, got ${maxInFlight.get()}", maxInFlight.get() > 1)
            assertEquals((count + 1) / 2, batchCallCount.get())

            val parSpeedup = if (parMs > 0) seqMs.toDouble() / parMs.toDouble() else 0.0
            val batchSpeedup = if (batchMs > 0) seqMs.toDouble() / batchMs.toDouble() else 0.0
            println(
                "BENCHMARK [$count pages]: sequential=${seqMs}ms | parallel(4)=${parMs}ms (${"%.2f".format(parSpeedup)}x) | parallel(4)+batch(2)=${batchMs}ms (${"%.2f".format(batchSpeedup)}x) | maxInFlight=${maxInFlight.get()}"
            )
        }
    }

    @Test
    fun preserves_exact_page_order_with_out_of_order_completion() = runBlocking {
        val pages = (0 until 12).toList()
        val outcome = ParallelPageProcessor.processPagesInParallel(
            targetPageIndices = pages,
            config = PageExtractionConfig(maxConcurrency = 4, maxRetries = 0, batchSize = 1),
            extractSinglePage = { idx ->
                delay(((12 - idx) * 4L))
                "Content-$idx"
            }
        )
        assertEquals(pages, outcome.pageTextsByIndex.keys.toList())
        pages.forEach { idx ->
            assertEquals("Content-$idx", outcome.pageTextsByIndex[idx])
        }
    }

    @Test
    fun retries_rate_limits_and_falls_back_when_batch_omits_marker() = runBlocking {
        val attemptsByPage = mutableMapOf<Int, Int>()
        val outcome = ParallelPageProcessor.processPagesInParallel(
            targetPageIndices = listOf(0, 1, 2, 3),
            config = PageExtractionConfig(maxConcurrency = 2, maxRetries = 2, initialBackoffMs = 10L, maxBackoffMs = 50L, batchSize = 2),
            extractBatch = { batch ->
                // Omit marker for page 1 in first batch to verify automatic single-page fallback!
                if (batch == listOf(0, 1)) {
                    mapOf(0 to "Batch page 1")
                } else {
                    batch.associateWith { "Batch page ${it + 1}" }
                }
            },
            extractSinglePage = { idx ->
                val count = (attemptsByPage[idx] ?: 0) + 1
                attemptsByPage[idx] = count
                if (idx == 1 && count == 1) {
                    throw PageProcessingError("HTTP 429 rate limit", isRateLimit = true)
                }
                "Recovered page ${idx + 1}"
            }
        )
        assertEquals(4, outcome.extractedCount)
        assertTrue(outcome.failedIndices.isEmpty())
        assertEquals("Batch page 1", outcome.pageTextsByIndex[0])
        assertEquals("Recovered page 2", outcome.pageTextsByIndex[1])
        assertEquals("Batch page 3", outcome.pageTextsByIndex[2])
        assertEquals("Batch page 4", outcome.pageTextsByIndex[3])
    }

    @Test
    fun parseBatchedPageOutput_splits_strict_markers() {
        val raw = """
            ===PAGE_1===
            أول صفحة عربية كاملة.
            ===PAGE_2===
            الصفحة الثانية بالترتيب الصحيح.
        """.trimIndent()
        val parsed = ParallelPageProcessor.parseBatchedPageOutput(raw, listOf(0, 1))
        assertEquals(2, parsed.size)
        assertEquals("أول صفحة عربية كاملة.", parsed[0])
        assertEquals("الصفحة الثانية بالترتيب الصحيح.", parsed[1])
    }

    @Test
    fun supports_cooperative_cancellation() = runBlocking {
        var sawCancellation = false
        val job = launch {
            try {
                ParallelPageProcessor.processPagesInParallel(
                    targetPageIndices = (0 until 50).toList(),
                    config = PageExtractionConfig(maxConcurrency = 4),
                    extractSinglePage = {
                        delay(500L)
                        "text"
                    }
                )
            } catch (_: CancellationException) {
                sawCancellation = true
            }
        }
        delay(60L)
        job.cancel()
        job.join()
        assertTrue("CancellationException should propagate cleanly", sawCancellation)
    }
}

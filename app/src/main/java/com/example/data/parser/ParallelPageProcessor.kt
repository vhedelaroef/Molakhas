package com.example.data.parser

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min
import kotlin.random.Random

/**
 * Configuration for bounded parallel page OCR / extraction.
 */
data class PageExtractionConfig(
    val maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY,
    val maxRetries: Int = 3,
    val initialBackoffMs: Long = 700L,
    val maxBackoffMs: Long = 10_000L,
    val batchSize: Int = 1
) {
    companion object {
        const val DEFAULT_MAX_CONCURRENCY = 4
    }
}

/**
 * Real-time progress snapshot emitted while pages are extracted in parallel.
 */
data class PageProgressSnapshot(
    val total: Int,
    val extracted: Int,
    val processing: Int,
    val remaining: Int,
    val failed: Int,
    val fraction: Float
)

/**
 * Final outcome preserving strict original page index mapping.
 */
data class PageExtractionOutcome(
    val pageTextsByIndex: Map<Int, String>,
    val extractedCount: Int,
    val failedIndices: List<Int>,
    val lastError: String?,
    val abortedForAuth: Boolean
)

/**
 * Classification wrapper so retry/backoff logic can remain independent of Android/network libraries.
 */
class PageProcessingError(
    override val message: String,
    val isRateLimit: Boolean = false,
    val isAuthOrFatal: Boolean = false,
    override val cause: Throwable? = null
) : Exception(message, cause)

/**
 * Orchestrates bounded parallel processing of pages with:
 * - Configurable Semaphore concurrency (default 4)
 * - Optional batch grouping with safe per-page fallback if a batch misses pages
 * - Exponential backoff + jitter for rate limits (429) and transient errors
 * - Original page-index keyed storage (order preserved regardless of completion order)
 * - Cooperative cancellation and accurate real-time progress snapshots
 */
object ParallelPageProcessor {

    suspend fun processPagesInParallel(
        targetPageIndices: List<Int>,
        config: PageExtractionConfig = PageExtractionConfig(),
        extractBatch: (suspend (List<Int>) -> Map<Int, String>)? = null,
        extractSinglePage: suspend (Int) -> String,
        onProgress: (PageProgressSnapshot) -> Unit = {}
    ): PageExtractionOutcome {
        val uniqueTargets = targetPageIndices.distinct().sorted()
        val total = uniqueTargets.size
        if (total == 0) {
            return PageExtractionOutcome(emptyMap(), 0, emptyList(), null, false)
        }

        val permits = config.maxConcurrency.coerceIn(1, 8)
        val batchSize = if (extractBatch != null) config.batchSize.coerceIn(1, 4) else 1
        val semaphore = Semaphore(permits = permits)

        val results = ConcurrentHashMap<Int, String>(total)
        val extractedCounter = AtomicInteger(0)
        val processingCounter = AtomicInteger(0)
        val failedCounter = AtomicInteger(0)
        val failedSet = ConcurrentHashMap.newKeySet<Int>()
        val lastErrorRef = AtomicReference<String?>(null)
        val abortAuth = AtomicBoolean(false)

        fun emitProgress() {
            val done = extractedCounter.get()
            val proc = processingCounter.get()
            val fail = failedCounter.get()
            val rem = (total - done - proc - fail).coerceAtLeast(0)
            val frac = ((done + fail).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            onProgress(
                PageProgressSnapshot(
                    total = total,
                    extracted = done,
                    processing = proc,
                    remaining = rem,
                    failed = fail,
                    fraction = frac
                )
            )
        }

        emitProgress()

        val batches = uniqueTargets.chunked(batchSize)

        coroutineScope {
            batches.map { batch ->
                async {
                    semaphore.withPermit {
                        currentCoroutineContext().ensureActive()
                        if (abortAuth.get()) {
                            batch.forEach { idx ->
                                if (failedSet.add(idx)) failedCounter.incrementAndGet()
                            }
                            emitProgress()
                            return@withPermit
                        }

                        var activeInBatch = batch.size
                        processingCounter.addAndGet(activeInBatch)
                        emitProgress()

                        val pendingInBatch = mutableListOf<Int>()
                        try {
                            if (batch.size > 1 && extractBatch != null) {
                                val batchResult = runCatching {
                                    executeWithBackoff(config) {
                                        extractBatch(batch)
                                    }
                                }
                                if (batchResult.isSuccess) {
                                    val mapped = batchResult.getOrThrow()
                                    for (idx in batch) {
                                        val txt = mapped[idx]?.trim().orEmpty()
                                        if (txt.isNotEmpty()) {
                                            results[idx] = txt
                                            extractedCounter.incrementAndGet()
                                            processingCounter.decrementAndGet()
                                            activeInBatch--
                                        } else {
                                            pendingInBatch.add(idx)
                                        }
                                    }
                                    emitProgress()
                                } else {
                                    val err = batchResult.exceptionOrNull()
                                    if (err is CancellationException) throw err
                                    if (err is PageProcessingError && err.isAuthOrFatal) {
                                        lastErrorRef.set(err.message)
                                        abortAuth.set(true)
                                        batch.forEach { idx ->
                                            if (failedSet.add(idx)) failedCounter.incrementAndGet()
                                        }
                                    } else {
                                        // Fall back to individual page extraction so nothing is lost.
                                        pendingInBatch.addAll(batch)
                                    }
                                }
                            } else {
                                pendingInBatch.addAll(batch)
                            }

                            for (pageIdx in pendingInBatch) {
                                currentCoroutineContext().ensureActive()
                                if (abortAuth.get()) {
                                    if (failedSet.add(pageIdx)) failedCounter.incrementAndGet()
                                    processingCounter.decrementAndGet()
                                    activeInBatch--
                                    continue
                                }
                                try {
                                    val text = executeWithBackoff(config) {
                                        extractSinglePage(pageIdx)
                                    }.trim()
                                    if (text.isNotEmpty()) {
                                        results[pageIdx] = text
                                        extractedCounter.incrementAndGet()
                                    } else {
                                        if (failedSet.add(pageIdx)) failedCounter.incrementAndGet()
                                        lastErrorRef.compareAndSet(null, "لم يُعثر على نص واضح في الصفحة ${pageIdx + 1}.")
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: PageProcessingError) {
                                    if (failedSet.add(pageIdx)) failedCounter.incrementAndGet()
                                    lastErrorRef.set(e.message)
                                    if (e.isAuthOrFatal) abortAuth.set(true)
                                } catch (e: Exception) {
                                    if (failedSet.add(pageIdx)) failedCounter.incrementAndGet()
                                    lastErrorRef.set(e.localizedMessage ?: "خطأ غير متوقع في الصفحة ${pageIdx + 1}.")
                                } finally {
                                    processingCounter.decrementAndGet()
                                    activeInBatch--
                                    emitProgress()
                                }
                            }
                        } finally {
                            if (activeInBatch > 0) {
                                processingCounter.addAndGet(-activeInBatch)
                            }
                            emitProgress()
                        }
                    }
                }
            }.awaitAll()
        }

        // Preserve strict ascending page order in the returned map.
        val ordered = LinkedHashMap<Int, String>(results.size)
        for (idx in uniqueTargets) {
            val txt = results[idx]
            if (txt != null) ordered[idx] = txt
        }

        return PageExtractionOutcome(
            pageTextsByIndex = ordered,
            extractedCount = ordered.size,
            failedIndices = failedSet.toList().sorted(),
            lastError = lastErrorRef.get(),
            abortedForAuth = abortAuth.get()
        )
    }

    /**
     * Parses batch OCR output delimited by `===PAGE_<1-based>===` markers back to 0-based page indices.
     */
    fun parseBatchedPageOutput(raw: String, requestedZeroBasedIndices: List<Int>): Map<Int, String> {
        if (raw.isBlank() || requestedZeroBasedIndices.isEmpty()) return emptyMap()
        val markerRegex = Regex("(?im)^\\s*===\\s*PAGE[_\\s]*(\\d+)\\s*===\\s*$")
        val matches = markerRegex.findAll(raw).toList()
        if (matches.isEmpty()) {
            return if (requestedZeroBasedIndices.size == 1) {
                mapOf(requestedZeroBasedIndices.first() to raw.trim())
            } else {
                emptyMap()
            }
        }
        val requestedSet = requestedZeroBasedIndices.toSet()
        val parsed = LinkedHashMap<Int, String>()
        for (i in matches.indices) {
            val oneBased = matches[i].groupValues[1].toIntOrNull() ?: continue
            val zeroBased = oneBased - 1
            if (zeroBased !in requestedSet) continue
            val start = matches[i].range.last + 1
            val end = if (i < matches.lastIndex) matches[i + 1].range.first else raw.length
            val body = raw.substring(start, end).trim()
            if (body.isNotEmpty()) {
                parsed[zeroBased] = body
            }
        }
        return parsed
    }

    private suspend fun <T> executeWithBackoff(
        config: PageExtractionConfig,
        block: suspend () -> T
    ): T {
        var attempt = 0
        var lastError: Throwable? = null
        val maxAttempts = (config.maxRetries.coerceIn(0, 5)) + 1
        while (attempt < maxAttempts) {
            currentCoroutineContext().ensureActive()
            try {
                return block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: PageProcessingError) {
                lastError = e
                if (e.isAuthOrFatal || attempt >= maxAttempts - 1) throw e
                val multiplier = if (e.isRateLimit) 2.0 else 1.5
                val rawDelay = (config.initialBackoffMs * Math.pow(multiplier, attempt.toDouble())).toLong()
                val jitter = Random.nextLong(0L, (config.initialBackoffMs / 3L).coerceAtLeast(1L))
                delay(min(rawDelay + jitter, config.maxBackoffMs))
                attempt++
            } catch (e: Exception) {
                lastError = e
                if (attempt >= maxAttempts - 1) throw e
                val rawDelay = (config.initialBackoffMs * Math.pow(1.6, attempt.toDouble())).toLong()
                val jitter = Random.nextLong(0L, (config.initialBackoffMs / 3L).coerceAtLeast(1L))
                delay(min(rawDelay + jitter, config.maxBackoffMs))
                attempt++
            }
        }
        throw lastError ?: PageProcessingError("فشلت المحاولات المتكررة لاستخراج الصفحة.")
    }
}

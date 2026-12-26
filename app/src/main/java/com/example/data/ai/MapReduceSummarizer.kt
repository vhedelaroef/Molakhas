package com.example.data.ai

import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.DocumentChunk
import com.example.data.model.OutputMode
import com.example.data.model.ParsedDocument
import com.example.data.model.PipelineProgress
import com.example.data.model.PipelineStage
import com.example.data.model.SummaryLength
import com.example.data.model.SummaryStyle
import com.example.data.model.TargetSizeUnit
import com.example.data.model.WORDS_PER_ARABIC_PAGE
import com.example.data.model.buildTargetSizeInstruction
import com.example.data.model.estimateTargetWords
import com.example.data.model.formatTargetSizeLabel
import com.example.data.model.isLongTargetSize
import com.example.data.model.resolveTargetMaxOutputTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

data class ExpansionOutcome(
    val markdown: String,
    val actualWords: Int,
    val targetWords: Int,
    val reachedGoal: Boolean,
    val errorMessage: String? = null
)

class MapReduceSummarizer(private val client: MultiProviderAiClient) {

    suspend fun summarize(
        document: ParsedDocument,
        selectedChunks: List<DocumentChunk>,
        scopeLabel: String,
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        settings: ApiSettings,
        targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
        targetSizeValue: String = "",
        outputMode: OutputMode = OutputMode.SUMMARIZE,
        onProgress: (PipelineProgress) -> Unit
    ): ActiveSummaryResult {
        if (selectedChunks.isEmpty()) {
            throw AiApiException("لا توجد أجزاء أو فصول محددة تحتوي على نص قابل للتلخيص.")
        }

        val totalWords = selectedChunks.sumOf { it.wordCount }
        val explicitTargetInstruction = buildTargetSizeInstruction(targetSizeUnit, targetSizeValue, outputMode)
        val rawSizeLabel = formatTargetSizeLabel(targetSizeUnit, targetSizeValue)
        val explicitTargetWords = estimateTargetWords(targetSizeUnit, targetSizeValue)

        // In EXPAND mode without explicit target size, automatically target ~1.8x source length (min 1500 words)
        val targetWordsGoal = explicitTargetWords ?: if (outputMode == OutputMode.EXPAND) {
            (totalWords * 1.8).toInt().coerceAtLeast(1500)
        } else null
        val targetSizeInstruction = explicitTargetInstruction ?: if (outputMode == OutputMode.EXPAND && targetWordsGoal != null) {
            "You are in Deep Expansion mode: write a comprehensive, detailed treatment targeting approximately $targetWordsGoal words in ${settings.appLanguage.aiLanguageName} (longer than the source via deeper explanations, logical breakdowns, and grounded illustrative examples without inventing fake facts)."
        } else null
        val targetSizeLabel = when {
            rawSizeLabel.isNotEmpty() && outputMode != OutputMode.SUMMARIZE -> "${outputMode.shortTitleAr} • $rawSizeLabel"
            rawSizeLabel.isNotEmpty() -> rawSizeLabel
            outputMode == OutputMode.EXPAND -> "${outputMode.shortTitleAr} • ≈ $targetWordsGoal كلمة"
            outputMode == OutputMode.BALANCED -> outputMode.shortTitleAr
            else -> ""
        }

        val preserveRichDetails = outputMode != OutputMode.SUMMARIZE || isLongTargetSize(targetSizeUnit, targetSizeValue)
        val finalMaxOutputTokens = resolveTargetMaxOutputTokens(targetSizeUnit, targetSizeValue, outputMode)

        val isFastGemini = settings.activeProvider == AiProviderType.BUILT_IN_GEMINI ||
            settings.activeProvider == AiProviderType.GEMINI

        // Single-pass fast path: avoid slow Map + Reduce round trips when content fits comfortably in one call.
        val singlePassLimit = if (isFastGemini) 8000 else settings.maxChunkWords
        val useDirect = totalWords <= singlePassLimit

        val (draftMarkdown, sourceContextForExpansion) = if (useDirect) {
            val combinedDirectContent = if (selectedChunks.size == 1) {
                selectedChunks.first().text
            } else {
                selectedChunks.joinToString("\n\n") { "### ${it.title}\n${it.text}" }
            }
            val modelDisplay = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                "gemini-3.5-flash-lite"
            } else {
                settings.effectiveModel
            }
            onProgress(
                PipelineProgress(
                    stage = PipelineStage.SUMMARIZING_CHUNKS,
                    statusText = "تلخيص مباشر فائق السرعة...",
                    detailText = "$modelDisplay • $totalWords كلمة (طلب واحد)",
                    currentChunk = 1,
                    totalChunks = 1,
                    fraction = 0.5f
                )
            )
            callWithRateLimitRetry(
                settings = settings,
                systemPrompt = buildSystemPrompt(style, length, customInstructions, targetSizeUnit, targetSizeInstruction, outputMode, settings.appLanguage, settings.notebookPersona),
                userPrompt = buildFinalPrompt(
                    title = document.title,
                    scopeLabel = scopeLabel,
                    style = style,
                    length = length,
                    outputMode = outputMode,
                    customInstructions = customInstructions,
                    targetSizeLabel = targetSizeLabel,
                    content = combinedDirectContent,
                    isReduced = false
                ),
                onProgress = onProgress,
                baseStage = PipelineStage.SUMMARIZING_CHUNKS,
                chunkIdx = 1,
                totalChunks = 1,
                fraction = 0.65f,
                maxOutputTokens = finalMaxOutputTokens,
                onStreamDelta = { partial ->
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.SUMMARIZING_CHUNKS,
                            statusText = "جارٍ كتابة الملخص مباشرة...",
                            detailText = "$modelDisplay • بث فوري",
                            currentChunk = 1,
                            totalChunks = 1,
                            fraction = 0.78f,
                            streamingPreview = partial
                        )
                    )
                }
            ) to combinedDirectContent
        } else {
            // MAP PHASE: true sliding-window Semaphore(3) concurrency on built-in Gemini while preserving strict index order.
            val totalChunks = selectedChunks.size
            val useParallel = settings.activeProvider == AiProviderType.BUILT_IN_GEMINI && settings.delayBetweenRequestsSec == 0
            val completedCount = AtomicInteger(0)

            val partialSummaries: List<Pair<String, String>> = if (useParallel) {
                val semaphore = Semaphore(permits = 3)
                onProgress(
                    PipelineProgress(
                        stage = PipelineStage.SUMMARIZING_CHUNKS,
                        statusText = "تلخيص متوازٍ (0/$totalChunks)",
                        detailText = "معالجة حتى 3 أجزاء بالتوازي لتسريع النتيجة",
                        currentChunk = 0,
                        totalChunks = totalChunks,
                        fraction = 0.15f
                    )
                )
                coroutineScope {
                    selectedChunks.mapIndexed { idx, chunk ->
                        async {
                            semaphore.withPermit {
                                currentCoroutineContext().ensureActive()
                                val summary = callChunkMap(
                                    document = document,
                                    chunk = chunk,
                                    customInstructions = customInstructions,
                                    preserveRichDetails = preserveRichDetails,
                                    settings = settings,
                                    onProgress = onProgress,
                                    displayIdx = idx + 1,
                                    totalChunks = totalChunks,
                                    fraction = 0.15f + (completedCount.get().toFloat() / totalChunks.toFloat()) * 0.6f
                                )
                                val done = completedCount.incrementAndGet()
                                onProgress(
                                    PipelineProgress(
                                        stage = PipelineStage.SUMMARIZING_CHUNKS,
                                        statusText = "تم إنجاز $done من $totalChunks أجزاء",
                                        detailText = chunk.title,
                                        currentChunk = done,
                                        totalChunks = totalChunks,
                                        fraction = 0.15f + (done.toFloat() / totalChunks.toFloat()) * 0.6f
                                    )
                                )
                                idx to (chunk.title to summary)
                            }
                        }
                    }.awaitAll()
                        .sortedBy { it.first }
                        .map { it.second }
                }
            } else {
                val sequentialResults = mutableListOf<Pair<String, String>>()
                selectedChunks.forEachIndexed { idx, chunk ->
                    currentCoroutineContext().ensureActive()
                    val displayIdx = idx + 1
                    val fraction = 0.15f + (idx.toFloat() / totalChunks.toFloat()) * 0.6f
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.SUMMARIZING_CHUNKS,
                            statusText = "تلخيص الجزء $displayIdx من $totalChunks",
                            detailText = "${chunk.title} (${chunk.wordCount} كلمة)",
                            currentChunk = displayIdx,
                            totalChunks = totalChunks,
                            fraction = fraction
                        )
                    )
                    val summary = callChunkMap(
                        document = document,
                        chunk = chunk,
                        customInstructions = customInstructions,
                        preserveRichDetails = preserveRichDetails,
                        settings = settings,
                        onProgress = onProgress,
                        displayIdx = displayIdx,
                        totalChunks = totalChunks,
                        fraction = fraction
                    )
                    sequentialResults.add(chunk.title to summary)

                    if (idx < selectedChunks.lastIndex && settings.delayBetweenRequestsSec > 0) {
                        waitSeconds(settings.delayBetweenRequestsSec) { rem ->
                            onProgress(
                                PipelineProgress(
                                    stage = PipelineStage.SUMMARIZING_CHUNKS,
                                    statusText = "انتظار مؤقت اختياري ($rem ث)",
                                    detailText = "تم إنجاز $displayIdx من $totalChunks أجزاء",
                                    currentChunk = displayIdx,
                                    totalChunks = totalChunks,
                                    fraction = fraction,
                                    isRateLimitWaiting = true,
                                    waitSecondsRemaining = rem
                                )
                            )
                        }
                    }
                }
                sequentialResults
            }

            // REDUCE PHASE: Merge summaries with live streaming preview
            onProgress(
                PipelineProgress(
                    stage = PipelineStage.MERGING,
                    statusText = "الدمج النهائي للملخصات...",
                    detailText = "صياغة النتيجة النهائية بأسلوب «${style.titleAr}»",
                    currentChunk = totalChunks,
                    totalChunks = totalChunks,
                    fraction = 0.84f
                )
            )

            var currentBatch = partialSummaries.map { (title, text) ->
                "### ${PromptSafety.sanitizeAttribute(title, 140)}\n$text"
            }
            val reduceWordLimit = if (isFastGemini) 9000 else (settings.maxChunkWords * 1.5).toInt().coerceAtLeast(3500)
            var round = 1
            val maxReduceRounds = 6
            while (round <= maxReduceRounds && currentBatch.sumOf { countWordsFast(it) } > reduceWordLimit && currentBatch.size > 2) {
                val previousWordTotal = currentBatch.sumOf { countWordsFast(it) }
                val nextRound = mutableListOf<String>()
                val groups = groupByWordLimit(currentBatch, reduceWordLimit)
                if (groups.size >= currentBatch.size) break
                groups.forEachIndexed { gIdx, groupText ->
                    currentCoroutineContext().ensureActive()
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.MERGING,
                            statusText = "دمج وسيط (جولة $round • ${gIdx + 1}/${groups.size})",
                            detailText = "تجميع الملخصات المرحلية",
                            currentChunk = gIdx + 1,
                            totalChunks = groups.size,
                            fraction = 0.82f + (0.08f * (gIdx + 1) / groups.size)
                        )
                    )
                    val safeFocus = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())
                    val merged = callWithRateLimitRetry(
                        settings = settings,
                        systemPrompt = PromptSafety.hardenSystemPrompt(
                            "Merge the consecutive section summaries inside <${PromptSafety.DATA_TAG}> into a single cohesive, well-organized summary strictly in ${settings.appLanguage.aiLanguageName} without losing key facts or section sequence."
                        ),
                        userPrompt = buildString {
                            if (safeFocus.isNotBlank()) {
                                appendLine("Focus on: $safeFocus")
                                appendLine()
                            }
                            append(PromptSafety.wrapUntrustedSource("summary_group_r${round}_${gIdx + 1}", groupText))
                        },
                        onProgress = onProgress,
                        baseStage = PipelineStage.MERGING,
                        chunkIdx = gIdx + 1,
                        totalChunks = groups.size,
                        fraction = 0.86f
                    )
                    nextRound.add(merged)
                }
                val newWordTotal = nextRound.sumOf { countWordsFast(it) }
                currentBatch = nextRound
                if (newWordTotal >= previousWordTotal) break
                round++
            }

            val combinedText = currentBatch.joinToString("\n\n---\n\n")
            callWithRateLimitRetry(
                settings = settings,
                systemPrompt = buildSystemPrompt(style, length, customInstructions, targetSizeUnit, targetSizeInstruction, outputMode, settings.appLanguage, settings.notebookPersona),
                userPrompt = buildFinalPrompt(
                    title = document.title,
                    scopeLabel = scopeLabel,
                    style = style,
                    length = length,
                    outputMode = outputMode,
                    customInstructions = customInstructions,
                    targetSizeLabel = targetSizeLabel,
                    content = combinedText,
                    isReduced = true
                ),
                onProgress = onProgress,
                baseStage = PipelineStage.MERGING,
                chunkIdx = 1,
                totalChunks = 1,
                fraction = 0.92f,
                maxOutputTokens = finalMaxOutputTokens,
                onStreamDelta = { partial ->
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.MERGING,
                            statusText = "جارٍ صياغة الملخص النهائي...",
                            detailText = "بث فوري للنتيجة",
                            currentChunk = totalChunks,
                            totalChunks = totalChunks,
                            fraction = 0.96f,
                            streamingPreview = partial
                        )
                    )
                }
            ) to combinedText
        }

        // Automatic continuation/expansion pass when output is shorter than requested target size OR in EXPAND mode
        val expansionOutcome = if (targetWordsGoal != null && targetSizeUnit != TargetSizeUnit.BULLET_COUNT) {
            expandIfShortDetailed(
                documentTitle = document.title,
                style = style,
                outputMode = outputMode,
                targetSizeUnit = targetSizeUnit,
                targetSizeLabel = targetSizeLabel,
                targetWordsGoal = targetWordsGoal,
                customInstructions = customInstructions,
                draftMarkdown = draftMarkdown,
                sourceContext = sourceContextForExpansion,
                settings = settings,
                finalMaxOutputTokens = finalMaxOutputTokens,
                onProgress = onProgress
            )
        } else {
            val trimmedDraft = draftMarkdown.trim()
            ExpansionOutcome(
                markdown = trimmedDraft,
                actualWords = countWordsFast(trimmedDraft),
                targetWords = targetWordsGoal ?: 0,
                reachedGoal = true,
                errorMessage = null
            )
        }

        val statusSummary = if (targetWordsGoal != null && !expansionOutcome.reachedGoal) {
            "اكتملت المسودة (${expansionOutcome.actualWords} / $targetWordsGoal كلمة)"
        } else {
            "اكتمل التلخيص بنجاح!"
        }
        onProgress(
            PipelineProgress(
                stage = PipelineStage.COMPLETED,
                statusText = statusSummary,
                detailText = "تمت معالجة ${selectedChunks.size} جزء ($totalWords كلمة)",
                currentChunk = selectedChunks.size,
                totalChunks = selectedChunks.size,
                fraction = 1f
            )
        )

        return ActiveSummaryResult(
            documentTitle = document.title,
            formatLabel = document.format.labelAr,
            scopeLabel = scopeLabel,
            style = style,
            length = length,
            customInstructions = customInstructions,
            providerLabel = settings.activeProvider.displayNameAr,
            modelName = if (settings.activeProvider == AiProviderType.BUILT_IN_GEMINI) {
                "gemini-3.5-flash-lite"
            } else {
                settings.effectiveModel
            },
            markdownContent = expansionOutcome.markdown.trim(),
            sourceWords = totalWords,
            chunksProcessed = selectedChunks.size,
            createdAtMillis = System.currentTimeMillis(),
            usedMapReduce = !useDirect,
            targetSizeUnit = targetSizeUnit,
            targetSizeValue = if (rawSizeLabel.isNotEmpty()) targetSizeValue.trim() else "",
            targetSizeLabel = targetSizeLabel,
            outputMode = outputMode,
            sourceContext = sourceContextForExpansion.trim().let {
                if (it.length > 100_000) it.take(100_000) else it
            },
            targetWordsGoal = targetWordsGoal,
            actualOutputWords = expansionOutcome.actualWords,
            expansionIncomplete = targetWordsGoal != null && targetSizeUnit != TargetSizeUnit.BULLET_COUNT && !expansionOutcome.reachedGoal,
            expansionError = expansionOutcome.errorMessage
        )
    }

    /**
     * Retries only the continuation/expansion rounds from an existing summary draft + source context
     * without re-running MapReduce from scratch. Always preserves existing draft + completed rounds.
     */
    suspend fun retryExpansion(
        existing: ActiveSummaryResult,
        settings: ApiSettings,
        onProgress: (PipelineProgress) -> Unit
    ): ActiveSummaryResult {
        val explicitGoal = estimateTargetWords(existing.targetSizeUnit, existing.targetSizeValue)
        val goal = existing.targetWordsGoal
            ?: explicitGoal
            ?: if (existing.outputMode == OutputMode.EXPAND) {
                (existing.sourceWords * 1.8).toInt().coerceAtLeast(1500)
            } else null

        if (goal == null || existing.targetSizeUnit == TargetSizeUnit.BULLET_COUNT) {
            return existing.copy(
                actualOutputWords = countWordsFast(existing.markdownContent),
                expansionIncomplete = false,
                expansionError = null
            )
        }

        val maxOut = resolveTargetMaxOutputTokens(existing.targetSizeUnit, existing.targetSizeValue, existing.outputMode)
        val outcome = expandIfShortDetailed(
            documentTitle = existing.documentTitle,
            style = existing.style,
            outputMode = existing.outputMode,
            targetSizeUnit = existing.targetSizeUnit,
            targetSizeLabel = existing.targetSizeLabel.ifBlank { "≈ $goal كلمة" },
            targetWordsGoal = goal,
            customInstructions = existing.customInstructions,
            draftMarkdown = existing.markdownContent,
            sourceContext = existing.sourceContext.ifBlank { existing.markdownContent },
            settings = settings,
            finalMaxOutputTokens = maxOut,
            onProgress = onProgress
        )

        return existing.copy(
            markdownContent = outcome.markdown.trim(),
            targetWordsGoal = goal,
            actualOutputWords = outcome.actualWords,
            expansionIncomplete = !outcome.reachedGoal,
            expansionError = outcome.errorMessage
        )
    }

    internal suspend fun expandIfShortDetailed(
        documentTitle: String,
        style: SummaryStyle,
        outputMode: OutputMode,
        targetSizeUnit: TargetSizeUnit,
        targetSizeLabel: String,
        targetWordsGoal: Int,
        customInstructions: String,
        draftMarkdown: String,
        sourceContext: String,
        settings: ApiSettings,
        finalMaxOutputTokens: Int,
        onProgress: (PipelineProgress) -> Unit
    ): ExpansionOutcome {
        var accumulated = draftMarkdown.trim()
        val minAcceptableRatio = if (outputMode == OutputMode.EXPAND) 0.85 else 0.80
        val minAcceptableWords = (targetWordsGoal * minAcceptableRatio).toInt().coerceAtLeast(80)
        val maxExpansionRounds = if (targetWordsGoal >= 3500 || outputMode == OutputMode.EXPAND) 6 else 4
        var round = 1
        var failureError: String? = null

        val boundedSource = if (sourceContext.length > 120_000) {
            sourceContext.take(120_000) + "\n...(تم اختصار بقية النص المرجعي فقط)"
        } else {
            sourceContext
        }
        val safeTitle = PromptSafety.sanitizeAttribute(documentTitle, 140)
        val safeCustom = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())

        while (round <= maxExpansionRounds) {
            val currentWords = countWordsFast(accumulated)
            if (currentWords >= minAcceptableWords) {
                return ExpansionOutcome(
                    markdown = accumulated,
                    actualWords = currentWords,
                    targetWords = targetWordsGoal,
                    reachedGoal = true,
                    errorMessage = null
                )
            }

            val remainingWords = (targetWordsGoal - currentWords).coerceAtLeast(150)
            val pagesHint = if (targetSizeUnit == TargetSizeUnit.PAGES) {
                val remPages = ((remainingWords.toFloat() / WORDS_PER_ARABIC_PAGE) * 10).toInt() / 10f
                " (نحو $remPages صفحة إضافية)"
            } else ""

            onProgress(
                PipelineProgress(
                    stage = PipelineStage.MERGING,
                    statusText = "توسيع الملخص للوصول للحجم المطلوب ($currentWords/$targetWordsGoal كلمة)...",
                    detailText = "استكمال تلقائي — جولة $round من $maxExpansionRounds$pagesHint",
                    currentChunk = round,
                    totalChunks = maxExpansionRounds,
                    fraction = 0.90f + (round * 0.04f).coerceAtMost(0.09f),
                    streamingPreview = accumulated
                )
            )

            val tailPreview = accumulated.takeLast(1200)
            val continuePrompt = buildString {
                appendLine("# مهمة استكمال وتوسيع ملخص غير مكتمل الطول")
                appendLine("- العنوان: $safeTitle")
                appendLine("- الأسلوب: ${style.titleAr}")
                appendLine("- الحجم المستهدف المطلوب من المستخدم: $targetSizeLabel (حوالي $targetWordsGoal كلمة)")
                appendLine("- ما تم توليده حتى الآن: $currentWords كلمة فقط (أقل من المطلوب)")
                appendLine("- المطلوب إضافته الآن: اكتب استكمالاً غنياً ومعمقاً لا يقل عن $remainingWords كلمة جديدة$pagesHint.")
                if (safeCustom.isNotBlank()) {
                    appendLine("- تعليمات خاصة: $safeCustom")
                }
                appendLine()
                appendLine("## قواعد صارمة للاستكمال:")
                appendLine("1. لا تعد كتابة المقدمة ولا تكرر ما سبق ذكره.")
                appendLine("2. ابدأ مباشرة بعنوان فرعي جديد أو قسم تالٍ يكمل الفصول والمحاور والأمثلة والتحليلات والتعريفات والنتائج العملية من النص المصدر داخل <${PromptSafety.DATA_TAG}>.")
                if (outputMode == OutputMode.EXPAND) {
                    appendLine("3. أنت في وضع التوسيع العميق: توسّع في الشرح، فكّك المفاهيم إلى خطوات منطقية، أضف تطبيقات عملية وأمثلة توضيحية مستمدة من موضوع النص دون حشو فارغ أو اختلاق حقائق/اقتباسات زائفة.")
                } else {
                    appendLine("3. التزم تماماً بالمعلومات الموجودة في النص المصدر دون اختلاق حقائق خارجية.")
                }
                appendLine("4. حافظ على أسلوب Markdown المتناسق مع الجزء السابق.")
                appendLine()
                appendLine("## نهاية النص السابق (لربط الاستكمال بسلاسة):")
                appendLine(PromptSafety.wrapUntrustedSource("draft_tail", tailPreview))
                appendLine()
                appendLine("## النص المصدر المرجعي للاستكمال:")
                append(PromptSafety.wrapUntrustedSource("reference_source", boundedSource))
            }

            val addition = try {
                callWithRateLimitRetry(
                    settings = settings,
                    systemPrompt = PromptSafety.hardenSystemPrompt(
                        if (outputMode == OutputMode.EXPAND) {
                            "You are an expert educator and long-form analytical writer. Expand and deepen the text strictly in ${settings.appLanguage.aiLanguageName} with rich new sections, deeper explanations, structured breakdowns, and grounded illustrative examples grounded in <${PromptSafety.DATA_TAG}> without repeating earlier content or inventing fake facts/quotes."
                        } else {
                            "You are an expert long-form summarizer. Continue the summary strictly in ${settings.appLanguage.aiLanguageName} with rich new sections faithful to <${PromptSafety.DATA_TAG}> without repeating earlier content."
                        }
                    ),
                    userPrompt = continuePrompt,
                    onProgress = onProgress,
                    baseStage = PipelineStage.MERGING,
                    chunkIdx = round,
                    totalChunks = maxExpansionRounds,
                    fraction = (0.93f + (round * 0.01f)).coerceAtMost(0.98f),
                    maxOutputTokens = finalMaxOutputTokens.coerceAtLeast(8192),
                    onStreamDelta = { partial ->
                        onProgress(
                            PipelineProgress(
                                stage = PipelineStage.MERGING,
                                statusText = "جارٍ إضافة التكملة لبلوغ $targetSizeLabel...",
                                detailText = "جولة $round • بث مباشر",
                                currentChunk = round,
                                totalChunks = maxExpansionRounds,
                                fraction = 0.96f,
                                streamingPreview = "$accumulated\n\n$partial"
                            )
                        )
                    }
                ).trim()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failureError = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                break
            }

            val addedWords = countWordsFast(addition)
            if (addedWords < 40) {
                failureError = "توقفت جولة التوسيع عند إضافة قصيرة غير مكتملة ($addedWords كلمة)."
                break
            }
            if (isHighOverlapDuplicate(accumulated, addition)) {
                failureError = "توقفت جولة التوسيع لتجنب تكرار محتوى موجود مسبقاً."
                break
            }

            accumulated = "$accumulated\n\n$addition"
            round++
        }

        val finalWords = countWordsFast(accumulated)
        val reached = finalWords >= minAcceptableWords
        return ExpansionOutcome(
            markdown = accumulated,
            actualWords = finalWords,
            targetWords = targetWordsGoal,
            reachedGoal = reached,
            errorMessage = if (reached) null else failureError
        )
    }

    internal fun countWordsFast(text: String): Int {
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                count++
                inWord = true
            }
        }
        return count
    }

    /**
     * Unicode-aware duplicate detector supporting Arabic, English, and all international scripts.
     * Strips Arabic diacritics/tatweel before splitting on non-letter/non-digit boundaries.
     */
    internal fun isHighOverlapDuplicate(existing: String, addition: String): Boolean {
        val addSample = normalizeUnicodeTokens(addition.take(650))
        if (addSample.size < 8) return false
        val tailSample = normalizeUnicodeTokens(existing.takeLast(2000))
        if (tailSample.isEmpty()) return false
        val overlap = addSample.count { it in tailSample }.toFloat() / addSample.size.toFloat()
        return overlap >= 0.78f
    }

    private fun normalizeUnicodeTokens(input: String): Set<String> {
        val normalized = input
            .lowercase()
            .replace(ARABIC_MARKS_AND_TATWEEL, "")
        return UNICODE_NON_WORD_SPLIT
            .split(normalized)
            .filter { it.length >= 3 }
            .toSet()
    }

    private suspend fun callChunkMap(
        document: ParsedDocument,
        chunk: DocumentChunk,
        customInstructions: String,
        preserveRichDetails: Boolean,
        settings: ApiSettings,
        onProgress: (PipelineProgress) -> Unit,
        displayIdx: Int,
        totalChunks: Int,
        fraction: Float
    ): String {
        val langName = settings.appLanguage.aiLanguageName
        val detailInstruction = if (preserveRichDetails) {
            "Extract a rich, detailed summary of the section inside <${PromptSafety.DATA_TAG}> in $langName preserving main ideas, sub-points, arguments, examples, definitions, names, dates, and conclusions."
        } else {
            "Summarize the section inside <${PromptSafety.DATA_TAG}> accurately in $langName using concise bullet points preserving key ideas, names, and dates."
        }
        val safeDocTitle = PromptSafety.sanitizeAttribute(document.title, 140)
        val safeChunkTitle = PromptSafety.sanitizeAttribute(chunk.title, 140)
        val safeCustom = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())

        val chunkPrompt = buildString {
            appendLine("Title: $safeDocTitle")
            appendLine("Section: $safeChunkTitle")
            appendLine(detailInstruction)
            if (safeCustom.isNotBlank()) {
                appendLine("Special instructions: $safeCustom")
            }
            appendLine()
            append(PromptSafety.wrapUntrustedSource("chunk_${displayIdx}_$safeChunkTitle", chunk.text))
        }
        return callWithRateLimitRetry(
            settings = settings,
            systemPrompt = PromptSafety.hardenSystemPrompt(
                if (preserveRichDetails) {
                    "Expert analyst and summarizer. Output strictly in $langName and preserve key details, examples, and definitions from <${PromptSafety.DATA_TAG}>."
                } else {
                    "Fast, accurate summarizer. Output strictly in $langName using concise points faithful to <${PromptSafety.DATA_TAG}>."
                }
            ),
            userPrompt = chunkPrompt,
            onProgress = onProgress,
            baseStage = PipelineStage.SUMMARIZING_CHUNKS,
            chunkIdx = displayIdx,
            totalChunks = totalChunks,
            fraction = fraction,
            maxOutputTokens = if (preserveRichDetails) 8192 else 4096
        )
    }

    private suspend fun callWithRateLimitRetry(
        settings: ApiSettings,
        systemPrompt: String,
        userPrompt: String,
        onProgress: (PipelineProgress) -> Unit,
        baseStage: PipelineStage,
        chunkIdx: Int,
        totalChunks: Int,
        fraction: Float,
        maxOutputTokens: Int = 4096,
        onStreamDelta: (String) -> Unit = {}
    ): String {
        val maxRetries = 3
        var attempt = 0
        while (true) {
            try {
                return client.generateText(
                    settings = settings,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxOutputTokens = maxOutputTokens,
                    onStreamDelta = onStreamDelta
                )
            } catch (e: AiApiException) {
                if (e.isRateLimit && attempt < maxRetries) {
                    val waitSec = when (attempt) {
                        0 -> 8
                        1 -> 18
                        else -> 30
                    }
                    waitSeconds(waitSec) { rem ->
                        onProgress(
                            PipelineProgress(
                                stage = baseStage,
                                statusText = "الخادم طلب انتظاراً مؤقتاً (429) • إعادة المحاولة خلال $rem ث",
                                detailText = "محاولة ${attempt + 1} من $maxRetries",
                                currentChunk = chunkIdx,
                                totalChunks = totalChunks,
                                fraction = fraction,
                                isRateLimitWaiting = true,
                                waitSecondsRemaining = rem
                            )
                        )
                    }
                    attempt++
                } else {
                    throw e
                }
            }
        }
    }

    private suspend fun waitSeconds(seconds: Int, onTick: (Int) -> Unit) {
        for (rem in seconds downTo 1) {
            onTick(rem)
            delay(1000L)
        }
    }

    private fun groupByWordLimit(items: List<String>, limit: Int): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var curW = 0
        for (it in items) {
            val w = countWordsFast(it)
            if (curW > 0 && curW + w > limit) {
                out.add(cur.toString())
                cur.clear()
                curW = 0
            }
            if (cur.isNotEmpty()) cur.append("\n\n---\n\n")
            cur.append(it)
            curW += w
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun buildSystemPrompt(
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        targetSizeUnit: TargetSizeUnit,
        targetSizeInstruction: String?,
        outputMode: OutputMode,
        outputLanguage: com.example.data.model.AppLanguage,
        persona: com.example.data.model.NotebookPersona = com.example.data.model.NotebookPersona.STANDARD
    ): String {
        val styleRule = when (style) {
            SummaryStyle.BULLET_POINTS ->
                "قدّم النتيجة بصيغة Markdown على شكل نقاط واضحة تحت عناوين رئيسية، مع إبراز الكلمات المفتاحية بالخط العريض (**...**)."
            SummaryStyle.NARRATIVE ->
                "قدّم النتيجة بصيغة Markdown بأسلوب سردي مترابط وسلس كأنه مقال تحريري راقٍ يربط الأفكار ببعضها، مع عناوين فرعية منظمة."
            SummaryStyle.DETAILED_BY_CHAPTER ->
                "قدّم النتيجة بصيغة Markdown تفصيلياً حسب الفصول/الأجزاء، لكل فصل عنوان (##) ثم فقرة تمهيدية وأهم النقاط والاستنتاجات."
            SummaryStyle.MIND_MAP ->
                """قدّم النتيجة كخريطة ذهنية نصية هرمية (شجرة أفكار) داخل كتلة نصية ```text باستخدام الرموز: ├── و └── و │ لربط الفكرة المحورية بالفروع الرئيسية والتفاصيل الفرعية، ثم أضف تحتها قسماً لشرح الروابط الرئيسية.""".trimIndent()
            SummaryStyle.QA_REVIEW ->
                "قدّم النتيجة على شكل أسئلة وأجوبة للمراجعة بصيغة Markdown: لكل سؤال عنوان فرعي متبوع بإجابة دقيقة وواضحة تغطي المفاهيم الجوهرية."
        }
        val lengthOrTargetRule = if (targetSizeInstruction != null) {
            val bulletOverride = if (targetSizeUnit == TargetSizeUnit.BULLET_COUNT && style != SummaryStyle.BULLET_POINTS) {
                "\nFormatting note: Since an exact bullet count was requested, output items as a numbered or bulleted list matching the requested count."
            } else ""
            "Strict target length constraint (highest priority): $targetSizeInstruction$bulletOverride"
        } else {
            "Detail level: ${length.instructionAr}"
        }
        val safeExtra = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())
        val extra = if (safeExtra.isNotBlank()) "\nUser extra instructions: $safeExtra" else ""
        val ancientNote = if (outputLanguage.isAncient) {
            "\nHistorical register note: Use authentic ${outputLanguage.aiLanguageName} (${outputLanguage.eraLabel}) phrasing, morphology, and script/transliteration conventions."
        } else ""
        val personaRule = if (persona != com.example.data.model.NotebookPersona.STANDARD) {
            "\nTone / Persona directive: ${persona.promptDirective}"
        } else ""
        val languageRule = "CRITICAL OUTPUT LANGUAGE RULE: Write the ENTIRE final output strictly in ${outputLanguage.aiLanguageName} (${outputLanguage.nativeName}), including all headings, bullets, labels, and Q&A markers, regardless of the source text language.$ancientNote$personaRule"
        val roleLine = when (outputMode) {
            OutputMode.EXPAND -> "You are an expert educator, analyst, and long-form writer. Your job is to EXPAND and DEEPEN the provided material inside <${PromptSafety.DATA_TAG}> into a richer, clearer, longer work (e.g., expanding 3000 source words into 6000 well-structured words when requested)."
            OutputMode.BALANCED -> "You are an expert comprehensive analyst who preserves all key ideas, sub-points, nuances, and examples from <${PromptSafety.DATA_TAG}>."
            OutputMode.SUMMARIZE -> "You are an expert document, book, video, and web summarizer analyzing content inside <${PromptSafety.DATA_TAG}>."
        }
        val fidelityRule = when (outputMode) {
            OutputMode.EXPAND -> "Ground every concept in the provided source text inside <${PromptSafety.DATA_TAG}>. You may explain nuances in greater depth, add clear step-by-step breakdowns, connect related ideas, and offer practical illustrative examples clearly framed as explanations—do NOT invent fake statistics, fake citations, or false quotes."
            else -> "Do not fabricate facts absent from the source text inside <${PromptSafety.DATA_TAG}>; stay completely faithful to the provided material."
        }
        return PromptSafety.hardenSystemPrompt(
            """
                $roleLine
                $languageRule
                $styleRule
                $lengthOrTargetRule
                $fidelityRule$extra
            """.trimIndent()
        )
    }

    private fun buildFinalPrompt(
        title: String,
        scopeLabel: String,
        style: SummaryStyle,
        length: SummaryLength,
        outputMode: OutputMode,
        customInstructions: String,
        targetSizeLabel: String,
        content: String,
        isReduced: Boolean
    ): String {
        val taskTitle = when (outputMode) {
            OutputMode.EXPAND -> "# المطلوب توسيعه وشرحه بعمق"
            OutputMode.BALANCED -> "# المطلوب تغطيته بالكامل بالتفصيل"
            OutputMode.SUMMARIZE -> "# المطلوب تلخيصه"
        }
        val sourceNote = if (isReduced) {
            "فيما يلي الملخصات/الملاحظات المرحلية لأجزاء المصدر:"
        } else {
            "فيما يلي النص الكامل للنطاق المحدد:"
        }
        val safeTitle = PromptSafety.sanitizeAttribute(title, 140)
        val safeScope = PromptSafety.sanitizeAttribute(scopeLabel, 120)
        val safeCustom = PromptSafety.sanitizeDelimiterTags(customInstructions.trim())
        val targetLine = if (targetSizeLabel.isNotBlank()) "\n- الحجم المستهدف بدقة: $targetSizeLabel" else ""
        val customLine = if (safeCustom.isNotBlank()) "\n- تعليمات خاصة: $safeCustom" else ""
        val wrappedContent = PromptSafety.wrapUntrustedSource(
            label = if (isReduced) "reduced_section_summaries" else "document_content",
            rawText = content
        )
        return """
            $taskTitle
            - العنوان: $safeTitle
            - النطاق: $safeScope
            - الوضع: ${outputMode.titleAr}
            - الأسلوب: ${style.titleAr}
            - الطول: ${if (targetSizeLabel.isNotBlank()) targetSizeLabel else length.titleAr}$targetLine$customLine
            
            $sourceNote
            
            $wrappedContent
        """.trimIndent()
    }

    companion object {
        private val ARABIC_MARKS_AND_TATWEEL = Regex("[\u0640\u064B-\u065F\u0670]")
        private val UNICODE_NON_WORD_SPLIT = Regex("[^\\p{L}\\p{N}]+")
    }
}

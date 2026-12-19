package com.example.data.ai

import com.example.data.model.ActiveSummaryResult
import com.example.data.model.AiProviderType
import com.example.data.model.ApiSettings
import com.example.data.model.DocumentChunk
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger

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
        onProgress: (PipelineProgress) -> Unit
    ): ActiveSummaryResult {
        if (selectedChunks.isEmpty()) {
            throw AiApiException("لا توجد أجزاء أو فصول محددة تحتوي على نص قابل للتلخيص.")
        }

        val targetSizeInstruction = buildTargetSizeInstruction(targetSizeUnit, targetSizeValue)
        val targetSizeLabel = formatTargetSizeLabel(targetSizeUnit, targetSizeValue)
        val targetWordsGoal = estimateTargetWords(targetSizeUnit, targetSizeValue)
        val preserveRichDetails = isLongTargetSize(targetSizeUnit, targetSizeValue)
        val finalMaxOutputTokens = resolveTargetMaxOutputTokens(targetSizeUnit, targetSizeValue)

        val totalWords = selectedChunks.sumOf { it.wordCount }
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
                systemPrompt = buildSystemPrompt(style, length, customInstructions, targetSizeUnit, targetSizeInstruction),
                userPrompt = buildFinalPrompt(
                    title = document.title,
                    scopeLabel = scopeLabel,
                    style = style,
                    length = length,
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
            // MAP PHASE: run parallel batches of 3 on built-in Gemini (3x faster!) or sequential when user sets delay.
            val totalChunks = selectedChunks.size
            val useParallel = settings.activeProvider == AiProviderType.BUILT_IN_GEMINI && settings.delayBetweenRequestsSec == 0
            val batchSize = if (useParallel) 3 else 1
            val completedCount = AtomicInteger(0)
            val orderedSummaries = MutableList<Pair<String, String>?>(totalChunks) { null }

            val chunkBatches = selectedChunks.withIndex().chunked(batchSize)
            chunkBatches.forEachIndexed { batchIdx, batch ->
                if (useParallel) {
                    onProgress(
                        PipelineProgress(
                            stage = PipelineStage.SUMMARIZING_CHUNKS,
                            statusText = "تلخيص متوازٍ (${batch.first().index + 1}–${batch.last().index + 1} من $totalChunks)",
                            detailText = "معالجة ${batch.size} أجزاء معاً لتسريع النتيجة",
                            currentChunk = completedCount.get(),
                            totalChunks = totalChunks,
                            fraction = 0.15f + (completedCount.get().toFloat() / totalChunks.toFloat()) * 0.6f
                        )
                    )
                    coroutineScope {
                        batch.map { (idx, chunk) ->
                            async {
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
                                orderedSummaries[idx] = chunk.title to summary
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
                            }
                        }.awaitAll()
                    }
                } else {
                    val (idx, chunk) = batch.first()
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
                    orderedSummaries[idx] = chunk.title to summary

                    if (batchIdx < chunkBatches.lastIndex && settings.delayBetweenRequestsSec > 0) {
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
            }

            val partialSummaries = orderedSummaries.filterNotNull()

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
                "### $title\n$text"
            }
            val reduceWordLimit = if (isFastGemini) 9000 else (settings.maxChunkWords * 1.5).toInt().coerceAtLeast(3500)
            var round = 1
            while (currentBatch.joinToString("\n\n").split(Regex("\\s+")).size > reduceWordLimit && currentBatch.size > 2) {
                val nextRound = mutableListOf<String>()
                val groups = groupByWordLimit(currentBatch, reduceWordLimit)
                groups.forEachIndexed { gIdx, groupText ->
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
                    val merged = callWithRateLimitRetry(
                        settings = settings,
                        systemPrompt = "ادمج هذه الملخصات الجزئية المتتالية في ملخص عربي واحد متماسك ومنظم دون فقدان الأفكار الجوهرية.",
                        userPrompt = "${if (customInstructions.isNotBlank()) "ركّز على: $customInstructions\n\n" else ""}$groupText",
                        onProgress = onProgress,
                        baseStage = PipelineStage.MERGING,
                        chunkIdx = gIdx + 1,
                        totalChunks = groups.size,
                        fraction = 0.86f
                    )
                    nextRound.add(merged)
                }
                currentBatch = nextRound
                round++
            }

            val combinedText = currentBatch.joinToString("\n\n---\n\n")
            callWithRateLimitRetry(
                settings = settings,
                systemPrompt = buildSystemPrompt(style, length, customInstructions, targetSizeUnit, targetSizeInstruction),
                userPrompt = buildFinalPrompt(
                    title = document.title,
                    scopeLabel = scopeLabel,
                    style = style,
                    length = length,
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

        // Automatic continuation/expansion pass when output is significantly shorter than requested target size
        val finalMarkdown = if (targetWordsGoal != null && targetSizeUnit != TargetSizeUnit.BULLET_COUNT) {
            expandIfShort(
                documentTitle = document.title,
                style = style,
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
            draftMarkdown
        }

        onProgress(
            PipelineProgress(
                stage = PipelineStage.COMPLETED,
                statusText = "اكتمل التلخيص بنجاح!",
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
            markdownContent = finalMarkdown.trim(),
            sourceWords = totalWords,
            chunksProcessed = selectedChunks.size,
            createdAtMillis = System.currentTimeMillis(),
            usedMapReduce = !useDirect,
            targetSizeUnit = targetSizeUnit,
            targetSizeValue = if (targetSizeLabel.isNotEmpty()) targetSizeValue.trim() else "",
            targetSizeLabel = targetSizeLabel
        )
    }

    private suspend fun expandIfShort(
        documentTitle: String,
        style: SummaryStyle,
        targetSizeUnit: TargetSizeUnit,
        targetSizeLabel: String,
        targetWordsGoal: Int,
        customInstructions: String,
        draftMarkdown: String,
        sourceContext: String,
        settings: ApiSettings,
        finalMaxOutputTokens: Int,
        onProgress: (PipelineProgress) -> Unit
    ): String {
        var accumulated = draftMarkdown.trim()
        val minAcceptableWords = (targetWordsGoal * 0.80).toInt().coerceAtLeast(80)
        val maxExpansionRounds = 4
        var round = 1

        // Generous source context window for accurate continuation passes
        val boundedSource = if (sourceContext.length > 120_000) {
            sourceContext.take(120_000) + "\n...(تم اختصار بقية النص المرجعي فقط)"
        } else {
            sourceContext
        }

        while (round <= maxExpansionRounds) {
            val currentWords = countWordsFast(accumulated)
            if (currentWords >= minAcceptableWords) break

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
                    fraction = 0.90f + (round * 0.04f),
                    streamingPreview = accumulated
                )
            )

            val tailPreview = accumulated.takeLast(1200)
            val continuePrompt = """
                # مهمة استكمال وتوسيع ملخص غير مكتمل الطول
                - العنوان: $documentTitle
                - الأسلوب: ${style.titleAr}
                - الحجم المستهدف المطلوب من المستخدم: $targetSizeLabel (حوالي $targetWordsGoal كلمة عربية)
                - ما تم توليده حتى الآن: $currentWords كلمة فقط (أقل بكثير من المطلوب!)
                - المطلوب إضافته الآن: اكتب استكمالاً غنياً ومعمقاً لا يقل عن $remainingWords كلمة عربية جديدة$pagesHint.
                ${if (customInstructions.isNotBlank()) "- تعليمات خاصة: $customInstructions" else ""}

                ## قواعد صارمة للاستكمال:
                1. لا تعد كتابة المقدمة ولا تكرر ما سبق ذكره.
                2. ابدأ مباشرة بعنوان فرعي جديد أو قسم تالٍ يكمل الفصول والمحاور والأمثلة والتحليلات والتعريفات والنتائج العملية من النص المصدر.
                3. التزم تماماً بالمعلومات الموجودة في النص المصدر دون اختلاق حقائق خارجية.
                4. حافظ على أسلوب Markdown المتناسق مع الجزء السابق.

                ## نهاية النص السابق (لربط الاستكمال بسلاسة):
                $tailPreview

                ## النص المصدر المرجعي للاستكمال:
                $boundedSource
            """.trimIndent()

            val addition = try {
                callWithRateLimitRetry(
                    settings = settings,
                    systemPrompt = "أنت خبير إعداد ملخصات عربية شاملة ومفصلة. مهمتك الوحيدة الآن هي استكمال الملخص بأقسام إضافية غنية ووافية ملتزمة بالنص المصدر دون تكرار أو اختصار مخل.",
                    userPrompt = continuePrompt,
                    onProgress = onProgress,
                    baseStage = PipelineStage.MERGING,
                    chunkIdx = round,
                    totalChunks = maxExpansionRounds,
                    fraction = 0.93f + (round * 0.03f),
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
            } catch (_: Exception) {
                break
            }

            val addedWords = countWordsFast(addition)
            if (addedWords < 40) break

            accumulated = "$accumulated\n\n$addition"
            round++
        }

        return accumulated
    }

    private fun countWordsFast(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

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
        val detailInstruction = if (preserveRichDetails) {
            "استخلص ملخصاً تفصيلياً غنياً لهذا الجزء باللغة العربية يحفظ الأفكار الرئيسية والفرعية والحجج والأمثلة والتعريفات والأسماء والتواريخ والاستنتاجات دون اختصار مخل."
        } else {
            "لخّص هذا الجزء بدقة باللغة العربية في نقاط موجزة ومركزة مع حفظ الأفكار الرئيسية والأسماء والتواريخ المهمة فقط (دون حشو)."
        }
        val chunkPrompt = """
            العنوان: ${document.title}
            الجزء: ${chunk.title}
            $detailInstruction
            ${if (customInstructions.isNotBlank()) "تعليمات خاصة: $customInstructions" else ""}
            
            ${chunk.text}
        """.trimIndent()
        return callWithRateLimitRetry(
            settings = settings,
            systemPrompt = if (preserveRichDetails) {
                "محلل ومُلخِّص كتب متعمق. حافظ على التفاصيل المهمة والأمثلة والتعريفات والسياق الكامل لكل فصل."
            } else {
                "مُلخِّص كتب دقيق وسريع. التزم بالنص فقط واكتب نقاطاً عربية مركزة ومباشرة."
            },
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
            val w = it.split(Regex("\\s+")).size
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
        targetSizeInstruction: String?
    ): String {
        val styleRule = when (style) {
            SummaryStyle.BULLET_POINTS ->
                "قدّم الملخص بصيغة Markdown على شكل نقاط مركزة (Bullet Points) تحت عناوين رئيسية واضحة، مع إبراز الكلمات المفتاحية بالخط العريض (**...**)."
            SummaryStyle.NARRATIVE ->
                "قدّم الملخص بصيغة Markdown بأسلوب سردي مترابط وسلس كأنه مقال تحريري راقٍ يربط الأفكار ببعضها، مع عناوين فرعية موجزة."
            SummaryStyle.DETAILED_BY_CHAPTER ->
                "قدّم الملخص بصيغة Markdown تفصيلياً حسب الفصول/الأجزاء، لكل فصل عنوان (##) ثم فقرة تمهيدية وأهم النقاط والاستنتاجات."
            SummaryStyle.MIND_MAP ->
                """قدّم الملخص كخريطة ذهنية نصية هرمية (شجرة أفكار) داخل كتلة نصية ```text باستخدام الرموز: ├── و └── و │ لربط الفكرة المحورية بالفروع الرئيسية والتفاصيل الفرعية، ثم أضف تحتها قسماً موجزاً «خلاصة الروابط الرئيسية».""".trimIndent()
            SummaryStyle.QA_REVIEW ->
                "قدّم الملخص على شكل أسئلة وأجوبة للمراجعة بصيغة Markdown: لكل سؤال عنوان فرعي يبدأ بـ **س:** متبوعاً بإجابة دقيقة وواضحة تبدأ بـ **ج:** تغطي المفاهيم الجوهرية للامتحان أو المذاكرة."
        }
        val lengthOrTargetRule = if (targetSizeInstruction != null) {
            val bulletOverride = if (targetSizeUnit == TargetSizeUnit.BULLET_COUNT && style != SummaryStyle.BULLET_POINTS) {
                "\nملاحظة تنسيقية: نظراً لتحديد عدد نقاط مخصص، قدّم الأفكار في صورة قائمة نقاط مرقمة أو نقطية (- ) مطابقة للعدد المطلوب."
            } else ""
            "قيد الحجم الدقيق المطلوب (أولوية قصوى): $targetSizeInstruction$bulletOverride"
        } else {
            "مستوى التفصيل المطلوب: ${length.instructionAr}"
        }
        val extra = if (customInstructions.isNotBlank()) "\nتعليمات المستخدم الإضافية (أولوية قصوى): $customInstructions" else ""
        val roleLine = if (targetSizeUnit == TargetSizeUnit.PAGES && targetSizeInstruction != null) {
            "أنت خبير إعداد مراجعات وتقارير عربية شاملة ومعمّقة وطويلة النفس (تكتب شرحاً وافياً متماسكاً لا مختصرات مقتضبة)."
        } else {
            "أنت خبير تلخيص كتب ومستندات باللغة العربية الفصحى الواضحة والسلسة."
        }
        return """
            $roleLine
            $styleRule
            $lengthOrTargetRule
            لا تختلق حقائق غير موجودة في النص المصدر، والتزم بالدقة التامة والأمانة العلمية.$extra
        """.trimIndent()
    }

    private fun buildFinalPrompt(
        title: String,
        scopeLabel: String,
        style: SummaryStyle,
        length: SummaryLength,
        customInstructions: String,
        targetSizeLabel: String,
        content: String,
        isReduced: Boolean
    ): String {
        val sourceNote = if (isReduced) {
            "فيما يلي الملخصات المرحلية لأجزاء الكتاب/الملف:"
        } else {
            "فيما يلي النص الكامل للنطاق المحدد:"
        }
        val targetLine = if (targetSizeLabel.isNotBlank()) "\n- الحجم المستهدف بدقة: $targetSizeLabel" else ""
        val customLine = if (customInstructions.isNotBlank()) "\n- تعليمات خاصة: $customInstructions" else ""
        return """
            # المطلوب تلخيصه
            - العنوان: $title
            - النطاق: $scopeLabel
            - أسلوب الملخص: ${style.titleAr}
            - الطول: ${if (targetSizeLabel.isNotBlank()) targetSizeLabel else length.titleAr}$targetLine$customLine
            
            $sourceNote
            
            $content
        """.trimIndent()
    }
}

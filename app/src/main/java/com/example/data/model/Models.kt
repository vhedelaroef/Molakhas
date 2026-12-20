package com.example.data.model

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val aiLanguageName: String,
    val isRtl: Boolean
) {
    AR("ar", "العربية", "Arabic", true),
    EN("en", "English", "English", false),
    FR("fr", "Français", "French", false),
    DE("de", "Deutsch", "German", false),
    IT("it", "Italiano", "Italian", false),
    ES("es", "Español", "Spanish", false),
    NL("nl", "Nederlands", "Dutch", false)
}

enum class AppTab(val labelAr: String) {
    SUMMARIZE("تلخيص"),
    VIDEOS("فيديو"),
    WEB("مواقع"),
    LIBRARY("المكتبة"),
    SETTINGS("الإعدادات")
}

enum class AiProviderType(
    val displayNameAr: String,
    val subtitleAr: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val supportsVision: Boolean,
    val requiresApiKey: Boolean,
    val freeHintAr: String,
    val presetModels: List<Pair<String, String>>
) {
    BUILT_IN_GEMINI(
        displayNameAr = "Gemini المدمج (بدون مفتاح API)",
        subtitleAr = "فائق السرعة • يعمل عبر Firebase App Check",
        defaultBaseUrl = "",
        defaultModel = "gemini-3.5-flash-lite",
        supportsVision = true,
        requiresApiKey = false,
        freeHintAr = "يعمل عبر gemini-3.5-flash-lite مع تبديل تلقائي إلى gemini-4-hydrogen. في نسخ APK المثبتة خارج AI Studio، لو رفض Firebase التحقق (App Check/403) استخدم مفتاحك الشخصي من «Gemini API» بالأسفل لتفادي ذلك نهائياً.",
        presetModels = emptyList()
    ),
    GEMINI(
        displayNameAr = "Gemini API (مفتاح خاص)",
        subtitleAr = "مباشر بدون Firebase — الأنسب للاستخدام الشخصي على الهاتف",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-3.5-flash-lite",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "أكثر خيار موثوق على الهاتف لأنه يتجاوز Firebase App Check بالكامل. احصل على مفتاح من aistudio.google.com/apikey.",
        presetModels = listOf(
            "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (أسرع)",
            "gemini-3.8-flash" to "Gemini 3.8 Flash (الأقوى)",
            "gemini-flash-latest" to "Gemini Flash Latest (تلقائي)",
            "gemini-4-hydrogen" to "Gemini 4 Hydrogen"
        )
    ),
    OPENROUTER(
        displayNameAr = "OpenRouter API",
        subtitleAr = "موديلات مجانية متعددة عبر مفتاح واحد",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemma-3-27b-it:free",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "اختر موديل ينتهي بـ :free أو اكتب اسم أي موديل مجاني يدوياً",
        presetModels = listOf(
            "google/gemma-3-27b-it:free" to "Gemma 3 27B (مجاني • دقة ممتازة)",
            "meta-llama/llama-3.3-70b-instruct:free" to "Llama 3.3 70B (مجاني)",
            "deepseek/deepseek-chat-v3-0324:free" to "DeepSeek V3 (مجاني)",
            "qwen/qwen-2.5-72b-instruct:free" to "Qwen 2.5 72B (مجاني • عربي جيد)",
            "mistralai/mistral-small-3.1-24b-instruct:free" to "Mistral Small 3.1 (مجاني)"
        )
    ),
    DEEPSEEK(
        displayNameAr = "DeepSeek API",
        subtitleAr = "مباشر من منصة DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "سريع وقوي في التلخيص العربي • قد يتطلب رصيداً منخفض التكلفة",
        presetModels = listOf(
            "deepseek-chat" to "DeepSeek Chat (V3 - سريع)",
            "deepseek-reasoner" to "DeepSeek Reasoner (R1 - تحليلي)"
        )
    ),
    CUSTOM(
        displayNameAr = "مزود مخصص (OpenAI-Compatible)",
        subtitleAr = "Groq, Mistral, Together, Ollama أو أي بوابة مجانية",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "أدخل Base URL والمفتاح واسم الموديل لأي خدمة متوافقة مع OpenAI",
        presetModels = listOf(
            "llama-3.3-70b-versatile" to "Groq Llama 3.3 70B (مجاني سريع)",
            "meta-llama/llama-4-scout-17b-16e-instruct" to "Groq Llama 4 Scout",
            "mistral-small-latest" to "Mistral Small"
        )
    )
}

data class ProviderConfig(
    val apiKey: String = "",
    val modelName: String = "",
    val baseUrl: String = ""
)

data class ApiSettings(
    val activeProvider: AiProviderType = AiProviderType.BUILT_IN_GEMINI,
    val configs: Map<AiProviderType, ProviderConfig> = AiProviderType.entries.associateWith {
        ProviderConfig(
            apiKey = "",
            modelName = it.defaultModel,
            baseUrl = it.defaultBaseUrl
        )
    },
    val maxChunkWords: Int = 2200,
    val delayBetweenRequestsSec: Int = 0,
    val summaryFontSizeSp: Float = 15.5f,
    val appLanguage: AppLanguage = AppLanguage.AR
) {
    val currentConfig: ProviderConfig
        get() = configs[activeProvider] ?: ProviderConfig(
            modelName = activeProvider.defaultModel,
            baseUrl = activeProvider.defaultBaseUrl
        )

    val effectiveApiKey: String
        get() = currentConfig.apiKey.trim()

    val effectiveModel: String
        get() = currentConfig.modelName.trim().ifEmpty { activeProvider.defaultModel }

    val effectiveBaseUrl: String
        get() = currentConfig.baseUrl.trim().trimEnd('/').ifEmpty { activeProvider.defaultBaseUrl }

    val hasValidKeyOrLocal: Boolean
        get() = !activeProvider.requiresApiKey ||
            effectiveApiKey.isNotEmpty() ||
            (activeProvider == AiProviderType.CUSTOM &&
                (effectiveBaseUrl.contains("localhost") || effectiveBaseUrl.contains("127.0.0.1") || effectiveBaseUrl.contains("10.0.2.2")))
}

enum class SummaryStyle(
    val titleAr: String,
    val shortTitleAr: String,
    val descriptionAr: String
) {
    BULLET_POINTS(
        titleAr = "نقاط مركزة",
        shortTitleAr = "نقاط مركزة",
        descriptionAr = "خلاصة حادة في نقاط واضحة ومباشرة تلتقط أهم الأفكار"
    ),
    NARRATIVE(
        titleAr = "سردي مترابط",
        shortTitleAr = "سردي",
        descriptionAr = "ملخص مقروء بسلاسة كأنه مقال متماسك يربط الأفكار ببعضها"
    ),
    DETAILED_BY_CHAPTER(
        titleAr = "تفصيلي حسب الفصول",
        shortTitleAr = "حسب الفصول",
        descriptionAr = "تلخيص شامل ومتدرج يعرض خلاصة كل فصل أو جزء على حدة"
    ),
    MIND_MAP(
        titleAr = "خريطة ذهنية نصية",
        shortTitleAr = "خريطة ذهنية",
        descriptionAr = "شجرة أفكار هرمية تربط الفكرة الرئيسية بالفروع والتفاصيل"
    ),
    QA_REVIEW(
        titleAr = "أسئلة وأجوبة للمراجعة",
        shortTitleAr = "سؤال وجواب",
        descriptionAr = "بطاقات أسئلة وأجوبة مركزة لاختبار الفهم والمذاكرة السريعة"
    )
}

enum class SummaryLength(val titleAr: String, val instructionAr: String) {
    SHORT("مختصر", "اجعل الملخص موجزاً جداً ومركزاً على الجوهر فقط (أهم الأفكار)."),
    MEDIUM("متوسط", "اجعل الملخص متوازناً يجمع بين الإيجاز وتغطية التفاصيل الجوهرية."),
    DETAILED("مفصل", "اجعل الملخص غنياً ومفصلاً مع الاحتفاظ بالأمثلة والتعريفات والتسلسل المنطقي.")
}

enum class OutputMode(
    val titleAr: String,
    val shortTitleAr: String,
    val descAr: String
) {
    SUMMARIZE(
        titleAr = "تلخيص واختصار",
        shortTitleAr = "تلخيص",
        descAr = "استخلاص أهم الأفكار بإيجاز ووضوح"
    ),
    BALANCED(
        titleAr = "تغطية شاملة",
        shortTitleAr = "شامل",
        descAr = "الحفاظ على جميع التفاصيل والأمثلة والنتائج"
    ),
    EXPAND(
        titleAr = "توسيع وتفصيل",
        shortTitleAr = "توسيع",
        descAr = "شرح أعمق وتوسيع النص (مثلاً من 3000 إلى 6000 كلمة) بالاعتماد على المحتوى الأصلي"
    )
}

enum class TargetSizeUnit(
    val labelAr: String,
    val hintAr: String,
    val presets: List<String>
) {
    AUTO("تلقائي", "", emptyList()),
    WORDS("كلمات", "مثال: 6000", listOf("300", "1000", "3000", "6000")),
    CHARACTERS("حروف", "مثال: 10000", listOf("1000", "3000", "8000", "20000")),
    PAGES("صفحات", "مثال: 5", listOf("1", "3", "5", "10")),
    BULLET_COUNT("عدد نقاط", "مثال: 10", listOf("5", "10", "15", "25"));

    val defaultValue: String
        get() = presets.getOrNull(1).orEmpty()
}

fun formatTargetSizeLabel(unit: TargetSizeUnit, rawValue: String): String {
    val n = rawValue.trim().toIntOrNull() ?: return ""
    if (unit == TargetSizeUnit.AUTO || n <= 0) return ""
    return when (unit) {
        TargetSizeUnit.AUTO -> ""
        TargetSizeUnit.WORDS -> "≈ $n كلمة"
        TargetSizeUnit.CHARACTERS -> "≈ $n حرف"
        TargetSizeUnit.PAGES -> when {
            n == 1 -> "≈ صفحة واحدة"
            n == 2 -> "≈ صفحتين"
            n in 3..10 -> "≈ $n صفحات"
            else -> "≈ $n صفحة"
        }
        TargetSizeUnit.BULLET_COUNT -> when {
            n == 1 -> "نقطة واحدة"
            n == 2 -> "نقطتان"
            n in 3..10 -> "$n نقاط"
            else -> "$n نقطة"
        }
    }
}

const val WORDS_PER_ARABIC_PAGE = 450

fun estimateTargetWords(unit: TargetSizeUnit, rawValue: String): Int? {
    val n = rawValue.trim().toIntOrNull() ?: return null
    if (unit == TargetSizeUnit.AUTO || n <= 0) return null
    return when (unit) {
        TargetSizeUnit.AUTO -> null
        TargetSizeUnit.WORDS -> n
        TargetSizeUnit.PAGES -> n * WORDS_PER_ARABIC_PAGE
        TargetSizeUnit.CHARACTERS -> (n / 5.5).toInt().coerceAtLeast(30)
        TargetSizeUnit.BULLET_COUNT -> null
    }
}

fun isLongTargetSize(unit: TargetSizeUnit, rawValue: String): Boolean {
    val targetWords = estimateTargetWords(unit, rawValue) ?: return false
    return targetWords >= 750
}

fun resolveTargetMaxOutputTokens(
    unit: TargetSizeUnit,
    rawValue: String,
    outputMode: OutputMode = OutputMode.SUMMARIZE
): Int {
    if (outputMode == OutputMode.EXPAND && unit == TargetSizeUnit.AUTO) return 16384
    val n = rawValue.trim().toIntOrNull() ?: return 4096
    if (n <= 0) return if (outputMode == OutputMode.EXPAND) 16384 else 4096
    return when (unit) {
        TargetSizeUnit.PAGES -> when {
            n >= 4 -> 16384
            n >= 2 -> 8192
            else -> 4096
        }
        TargetSizeUnit.WORDS -> when {
            n >= 1500 -> 16384
            n >= 650 -> 8192
            else -> 4096
        }
        TargetSizeUnit.CHARACTERS -> when {
            n >= 8000 -> 16384
            n >= 3000 -> 8192
            else -> 4096
        }
        TargetSizeUnit.BULLET_COUNT -> when {
            n >= 45 -> 16384
            n >= 20 -> 8192
            else -> 4096
        }
        TargetSizeUnit.AUTO -> if (outputMode == OutputMode.EXPAND) 16384 else 4096
    }
}

fun buildTargetSizeInstruction(
    unit: TargetSizeUnit,
    rawValue: String,
    outputMode: OutputMode = OutputMode.SUMMARIZE
): String? {
    val n = rawValue.trim().toIntOrNull() ?: return null
    if (unit == TargetSizeUnit.AUTO || n <= 0) return null
    val modeHint = when (outputMode) {
        OutputMode.EXPAND -> "أنت في وضع التوسيع والتفصيل العميق: يُسمح بل ويُطلب منك أن يكون الناتج أطول بكثير من النص الأصلي (مثلاً ضعفه أو أكثر) عبر شرح معمّق، تفكيك الأفكار، توضيح الروابط المنطقية، أمثلة تطبيقية وتوضيحية مرتبطة مباشرة بمحتوى النص، واستخلاص الدروس العملية دون اختلاق حقائق أو اقتباسات مزيفة."
        OutputMode.BALANCED -> "حافظ على تغطية شاملة لكل الأفكار الرئيسية والفرعية والأمثلة الواردة في النص."
        OutputMode.SUMMARIZE -> "تجنب الحشو الفارغ وركز على الجوهر والأفكار الداعمة بوضوح."
    }
    return when (unit) {
        TargetSizeUnit.AUTO -> null
        TargetSizeUnit.WORDS -> {
            val minWords = (n * 0.90).toInt().coerceAtLeast(20)
            "التزم بأن يكون طول النص النهائي قريباً جداً من $n كلمة (بحد أدنى صارم لا يقل عن $minWords كلمة). $modeHint لا تتوقف مبكراً أبداً. هذا القيد يتجاوز مستوى الطول العام."
        }
        TargetSizeUnit.CHARACTERS -> {
            val approxWords = (n / 5.5).toInt().coerceAtLeast(30)
            "التزم بأن يكون طول النص النهائي حوالي $n حرف (بما في ذلك المسافات، أي قرابة $approxWords كلمة تقريباً). $modeHint لا تقصّر النص عن المطلوب. هذا القيد يتجاوز مستوى الطول العام."
        }
        TargetSizeUnit.PAGES -> {
            val targetWords = n * WORDS_PER_ARABIC_PAGE
            val maxWords = n * 540
            val sectionPlan = if (n >= 2) {
                "قسّم المخرج إلى $n أقسام رئيسية مرقمة واضحة (يمثل كل قسم صفحة كاملة ≈ $WORDS_PER_ARABIC_PAGE كلمة لكل قسم، مستخدماً عناوين ##) مع فقرات سردية غنية وتحليل وأمثلة وتعريفات مستمدة من النص في كل قسم."
            } else {
                "قدّم صفحة كاملة غنية ومفصلة (فقرات متماسكة + أهم النقاط والأمثلة، وليس مجرد أسطر مقتضبة)."
            }
            "الهدف الحجمي الصارم: ${formatTargetSizeLabel(unit, rawValue).removePrefix("≈ ")} كاملة، أي ما لا يقل عن $targetWords كلمة (النطاق المثالي $targetWords إلى $maxWords كلمة). $modeHint يُمنع التوقف قبل بلوغ هذا الطول. $sectionPlan هذا القيد يتجاوز مستوى الطول العام."
        }
        TargetSizeUnit.BULLET_COUNT ->
            "التزم بإخراج النتيجة في هيئة $n نقطة رئيسية بالضبط (لا أكثر ولا أقل)، واجعل كل نقطة واضحة وتغطي جانباً مستقلاً دون تكرار. $modeHint هذا القيد يتجاوز مستوى الطول العام."
    }
}

enum class ScopeMode(val titleAr: String) {
    FULL("الكل"),
    CHAPTERS("فصول محددة"),
    RANGE("نطاق مخصص")
}

enum class DocumentFormat(val labelAr: String, val extension: String) {
    PDF("PDF", "pdf"),
    EPUB("EPUB", "epub"),
    DOCX("DOCX", "docx"),
    TXT("TXT", "txt"),
    MD("Markdown", "md"),
    IMAGE("صورة", "img"),
    TEXT_INPUT("نص مباشر", "txt"),
    VIDEO("فيديو", "vid"),
    WEB("موقع ويب", "html")
}

data class DocumentChunk(
    val index: Int, // 1-based display index
    val title: String,
    val text: String,
    val wordCount: Int,
    val estimatedTokens: Int,
    val startPage: Int? = null,
    val endPage: Int? = null,
    val isScannedFallback: Boolean = false
)

data class ParsedDocument(
    val id: String,
    val title: String,
    val fileName: String,
    val format: DocumentFormat,
    val fileSizeBytes: Long,
    val totalPages: Int = 0,
    val totalWords: Int = 0,
    val totalEstimatedTokens: Int = 0,
    val chunks: List<DocumentChunk> = emptyList(),
    val pageTexts: List<String> = emptyList(), // 0-indexed page texts for PDF precise page range slicing
    val hasTocFromFile: Boolean = false,
    val scannedPageIndices: List<Int> = emptyList(), // 0-based page indices lacking text layer
    val warnings: List<String> = emptyList(),
    val ocrAttempted: Boolean = false,
    val ocrFailedCount: Int = 0,
    val ocrTotalAttempted: Int = 0,
    val sourceUriString: String? = null,
    val sourceUriStrings: List<String> = emptyList()
) {
    val allSourceUris: List<String>
        get() = if (sourceUriStrings.isNotEmpty()) sourceUriStrings else listOfNotNull(sourceUriString)

    val scannedRatioPercent: Int
        get() = if (totalPages > 0) ((scannedPageIndices.size * 100f) / totalPages).toInt() else 0

    val ocrFailurePercent: Int
        get() = if (ocrTotalAttempted > 0) ((ocrFailedCount * 100f) / ocrTotalAttempted).toInt() else 0

    val isMostlyScanned: Boolean
        get() = format == DocumentFormat.PDF && totalPages > 0 && scannedPageIndices.size * 2 >= totalPages
}

enum class PipelineStage(val stepIndex: Int, val labelAr: String) {
    IDLE(0, ""),
    EXTRACTING(1, "استخراج النص"),
    CHUNKING(2, "تقسيم الفصول"),
    OCR_PROCESSING(2, "قراءة الصفحات المصورة (OCR)"),
    SUMMARIZING_CHUNKS(3, "تلخيص الأجزاء"),
    MERGING(4, "الدمج النهائي"),
    COMPLETED(4, "اكتمل التلخيص"),
    ERROR(0, "تعذر الإكمال")
}

data class PipelineProgress(
    val stage: PipelineStage = PipelineStage.IDLE,
    val statusText: String = "",
    val detailText: String = "",
    val currentChunk: Int = 0,
    val totalChunks: Int = 0,
    val fraction: Float = 0f,
    val isRateLimitWaiting: Boolean = false,
    val waitSecondsRemaining: Int = 0,
    val streamingPreview: String = ""
)

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val message: String, val latencyMs: Long) : ConnectionTestState
    data class Error(val message: String, val isRateLimitOrQuota: Boolean = false) : ConnectionTestState
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

data class ActiveSummaryResult(
    val localId: Long? = null,
    val documentTitle: String,
    val formatLabel: String,
    val scopeLabel: String,
    val style: SummaryStyle,
    val length: SummaryLength,
    val customInstructions: String,
    val providerLabel: String,
    val modelName: String,
    val markdownContent: String,
    val sourceWords: Int,
    val chunksProcessed: Int,
    val createdAtMillis: Long,
    val usedMapReduce: Boolean,
    val targetSizeUnit: TargetSizeUnit = TargetSizeUnit.AUTO,
    val targetSizeValue: String = "",
    val targetSizeLabel: String = "",
    val outputMode: OutputMode = OutputMode.SUMMARIZE,
    val sourceContext: String = ""
)

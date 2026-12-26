package com.example.data.model

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val aiLanguageName: String,
    val isRtl: Boolean,
    val isAncient: Boolean = false,
    val eraLabel: String = ""
) {
    // ── Core & Major Modern Languages ───────────────────────────────────────
    AR("ar", "العربية", "Arabic", true),
    EN("en", "English", "English", false),
    FR("fr", "Français", "French", false),
    DE("de", "Deutsch", "German", false),
    IT("it", "Italiano", "Italian", false),
    ES("es", "Español", "Spanish", false),
    NL("nl", "Nederlands", "Dutch", false),
    COP("cop", "Ⲙⲉⲧⲣⲉⲙⲛ̀ⲭⲏⲙⲓ", "Coptic (using authentic Coptic script, Sahidic/Bohairic)", false, isAncient = true, eraLabel = "2nd–17th c. CE"),
    TR("tr", "Türkçe", "Turkish", false),
    PT("pt", "Português", "Portuguese", false),
    RU("ru", "Русский", "Russian", false),
    ID("id", "Bahasa Indonesia", "Indonesian", false),
    ZH("zh", "中文 (简体)", "Simplified Chinese", false),
    JA("ja", "日本語", "Japanese", false),
    HI("hi", "हिन्दी", "Hindi", false),
    UR("ur", "اردو", "Urdu", true),
    FA("fa", "فارسی", "Persian (Farsi)", true),
    HE("he", "עברית", "Hebrew", true),
    KO("ko", "한국어", "Korean", false),
    VI("vi", "Tiếng Việt", "Vietnamese", false),
    TH("th", "ไทย", "Thai", false),
    PL("pl", "Polski", "Polish", false),
    UK("uk", "Українська", "Ukrainian", false),
    EL("el", "Ελληνικά", "Greek", false),
    SV("sv", "Svenska", "Swedish", false),
    DA("da", "Dansk", "Danish", false),
    NO("nb", "Norsk", "Norwegian", false),
    FI("fi", "Suomi", "Finnish", false),
    CS("cs", "Čeština", "Czech", false),
    RO("ro", "Română", "Romanian", false),
    HU("hu", "Magyar", "Hungarian", false),
    BG("bg", "Български", "Bulgarian", false),
    SR("sr", "Српски", "Serbian", false),
    HR("hr", "Hrvatski", "Croatian", false),
    MS("ms", "Bahasa Melayu", "Malay", false),
    TL("tl", "Tagalog", "Filipino (Tagalog)", false),
    BN("bn", "বাংলা", "Bengali", false),
    SW("sw", "Kiswahili", "Swahili", false),
    AZ("az", "Azərbaycan", "Azerbaijani", false),
    KK("kk", "Қазақша", "Kazakh", false),
    UZ("uz", "Oʻzbekcha", "Uzbek", false),
    KA("ka", "ქართული", "Georgian", false),
    HY("hy", "Հայերեն", "Armenian", false),
    SQ("sq", "Shqip", "Albanian", false),
    MK("mk", "Македонски", "Macedonian", false),
    SL("sl", "Slovenščina", "Slovenian", false),
    SK("sk", "Slovenčina", "Slovak", false),
    ET("et", "Eesti", "Estonian", false),
    LV("lv", "Latviešu", "Latvian", false),
    LT("lt", "Lietuvių", "Lithuanian", false),
    IS("is", "Íslenska", "Icelandic", false),
    CA("ca", "Català", "Catalan", false),
    GL("gl", "Galego", "Galician", false),
    EU("eu", "Euskara", "Basque", false),
    TA("ta", "தமிழ்", "Tamil", false),
    TE("te", "తెలుగు", "Telugu", false),
    ML("ml", "മലയാളം", "Malayalam", false),
    AM("am", "አማርኛ", "Amharic", false),

    // ── Extended Modern Languages (130+ total modern) ───────────────────────
    AR_EGY("arz", "مصري (العامية المصرية)", "Egyptian Arabic (Masri dialect)", true),
    AR_MAG("ary", "الدارجة المغربية", "Moroccan Arabic (Darija)", true),
    AR_LEV("apc", "الشامية", "Levantine Arabic", true),
    AR_GULF("afb", "الخليجية", "Gulf Arabic (Khaleeji)", true),
    ZH_HANT("zh-Hant", "繁體中文", "Traditional Chinese", false),
    YUE("yue", "廣東話", "Cantonese", false),
    AF("af", "Afrikaans", "Afrikaans", false),
    AK("ak", "Twi / Akan", "Akan (Twi)", false),
    AS("as", "অসমীয়া", "Assamese", false),
    AY("ay", "Aymar aru", "Aymara", false),
    BM("bm", "Bamanankan", "Bambara", false),
    BE("be", "Беларуская", "Belarusian", false),
    BHO("bho", "भोजपुरी", "Bhojpuri", false),
    BS("bs", "Bosanski", "Bosnian", false),
    BR("br", "Brezhoneg", "Breton", false),
    MY("my", "မြန်မာဘာသာ", "Burmese (Myanmar)", false),
    CEB("ceb", "Cebuano", "Cebuano", false),
    NY("ny", "Chichewa", "Chichewa (Nyanja)", false),
    CO("co", "Corsu", "Corsican", false),
    DV("dv", "ދިވެހި", "Dhivehi (Maldivian)", true),
    DOI("doi", "डोगरी", "Dogri", false),
    EO("eo", "Esperanto", "Esperanto", false),
    EE("ee", "Eʋegbe", "Ewe", false),
    FO("fo", "Føroyskt", "Faroese", false),
    FJ("fj", "Vosa Vakaviti", "Fijian", false),
    FY("fy", "Frysk", "West Frisian", false),
    FF("ff", "Fulfulde", "Fulah (Pulaar)", false),
    GN("gn", "Avañe'ẽ", "Guarani", false),
    GU("gu", "ગુજરાતી", "Gujarati", false),
    HT("ht", "Kreyòl Ayisyen", "Haitian Creole", false),
    HA("ha", "Hausa", "Hausa", false),
    HAW("haw", "ʻŌlelo Hawaiʻi", "Hawaiian", false),
    HMN("hmn", "Hmoob", "Hmong", false),
    IG("ig", "Igbo", "Igbo", false),
    ILO("ilo", "Ilokano", "Ilocano", false),
    GA("ga", "Gaeilge", "Irish", false),
    JV("jv", "Basa Jawa", "Javanese", false),
    KN("kn", "ಕನ್ನಡ", "Kannada", false),
    KS("ks", "کٲشُر", "Kashmiri", true),
    KM("km", "ខ្មែរ", "Khmer", false),
    RW("rw", "Ikinyarwanda", "Kinyarwanda", false),
    KOK("kok", "कोंकणी", "Konkani", false),
    KU("ku", "Kurmancî", "Kurdish (Kurmanji)", false),
    CKB("ckb", "کوردیی ناوەندی", "Kurdish (Sorani)", true),
    KY("ky", "Кыргызча", "Kyrgyz", false),
    LO("lo", "ລາວ", "Lao", false),
    LN("ln", "Lingála", "Lingala", false),
    LG("lg", "Luganda", "Luganda", false),
    LB("lb", "Lëtzebuergesch", "Luxembourgish", false),
    MAI("mai", "मैथिली", "Maithili", false),
    MG("mg", "Malagasy", "Malagasy", false),
    MT("mt", "Malti", "Maltese", false),
    MI("mi", "Te Reo Māori", "Māori", false),
    MR("mr", "मराठी", "Marathi", false),
    MN("mn", "Монгол", "Mongolian", false),
    NE("ne", "नेपाली", "Nepali", false),
    NSO("nso", "Sepedi", "Northern Sotho (Sepedi)", false),
    OC("oc", "Occitan", "Occitan", false),
    OR_LANG("or", "ଓଡ଼ିଆ", "Odia (Oriya)", false),
    OM("om", "Afaan Oromoo", "Oromo", false),
    PS("ps", "پښتو", "Pashto", true),
    PA("pa", "ਪੰਜਾਬੀ", "Punjabi", false),
    QU("qu", "Runasimi", "Quechua", false),
    SM("sm", "Gagana Sāmoa", "Samoan", false),
    GD("gd", "Gàidhlig", "Scottish Gaelic", false),
    SN("sn", "chiShona", "Shona", false),
    SD("sd", "سنڌي", "Sindhi", true),
    SI("si", "සිංහල", "Sinhala", false),
    SO("so", "Soomaali", "Somali", false),
    SU("su", "Basa Sunda", "Sundanese", false),
    TG("tg", "Тоҷикӣ", "Tajik", false),
    TT("tt", "Татарча", "Tatar", false),
    TI("ti", "ትግርኛ", "Tigrinya", false),
    TS("ts", "Xitsonga", "Tsonga", false),
    TK("tk", "Türkmençe", "Turkmen", false),
    UG("ug", "ئۇيغۇرچە", "Uyghur", true),
    CY("cy", "Cymraeg", "Welsh", false),
    WO("wo", "Wolof", "Wolof", false),
    XH("xh", "isiXhosa", "Xhosa", false),
    YI("yi", "ייִדיש", "Yiddish", true),
    YO("yo", "Yorùbá", "Yoruba", false),
    ZU("zu", "isiZulu", "Zulu", false),
    ST("st", "Sesotho", "Southern Sotho", false),
    TN("tn", "Setswana", "Tswana", false),
    BO("bo", "བོད་སྐད་", "Tibetan", false),
    DZ("dz", "རྫོང་ཁ", "Dzongkha", false),
    MNI("mni", "ꯃꯩꯇꯩꯂꯣꯟ", "Meiteilon (Manipuri)", false),

    // ── Ancient, Classical & Historical Languages (34 total incl. Coptic) ───
    LA_CLASSICAL("la", "Lingua Latina Classica", "Classical Latin (authentic Golden Age Latin prose & vocabulary, 1st c. BCE–2nd c. CE)", false, isAncient = true, eraLabel = "1st c. BCE–2nd c. CE"),
    LA_MEDIEVAL("la-med", "Latinitas Mediaevalis", "Medieval / Ecclesiastical Latin (authentic Church and Scholastic Latin)", false, isAncient = true, eraLabel = "4th–15th c. CE"),
    ENM("enm", "Middle English (Englisch)", "Middle English (authentic Chaucerian vocabulary, spelling, and syntax from 1150–1500 CE)", false, isAncient = true, eraLabel = "1150–1500 CE"),
    ANG("ang", "Ænglisc (Old English)", "Old English / Anglo-Saxon (authentic West Saxon style with thorn þ, eth ð, ash æ)", false, isAncient = true, eraLabel = "450–1150 CE"),
    EN_EMOD("en-emod", "Early Modern English", "Early Modern English (authentic Shakespearean / Elizabethan prose, 1500–1700 CE)", false, isAncient = true, eraLabel = "1500–1700 CE"),
    GRC("grc", "Ἀρχαία Ἑλληνική", "Ancient Attic / Classical Greek (authentic polytonic Greek script)", false, isAncient = true, eraLabel = "5th–4th c. BCE"),
    GRC_KOINE("grc-koi", "Κοινὴ Ἑλληνική", "Koine / Hellenistic Greek (authentic polytonic Greek script)", false, isAncient = true, eraLabel = "300 BCE–300 CE"),
    AR_CLA("ar-cla", "العربية الفصحى التراثية", "Classical Literary Arabic (authentic Turath / Pre-Islamic & Abbasid Fus'ha style)", true, isAncient = true, eraLabel = "6th–13th c. CE"),
    HBO("hbo", "עברית מקראית", "Biblical Hebrew (authentic Classical Hebrew script and syntax)", true, isAncient = true, eraLabel = "10th–2nd c. BCE"),
    ARC("arc", "ארמית (Aramaic)", "Imperial / Classical Aramaic (authentic Aramaic script with optional transliteration)", true, isAncient = true, eraLabel = "6th c. BCE–7th c. CE"),
    SYC("syc", "ܠܫܢܐ ܣܘܪܝܝܐ", "Classical Syriac (authentic Syriac script with brief gloss where helpful)", true, isAncient = true, eraLabel = "2nd–13th c. CE"),
    SA("sa", "संस्कृतम् (Sanskrit)", "Classical Sanskrit (authentic Devanagari script)", false, isAncient = true, eraLabel = "5th c. BCE–12th c. CE"),
    PI("pi", "पालि (Pali)", "Pali (classical Theravada canonical language in Devanagari or Latin script)", false, isAncient = true, eraLabel = "3rd c. BCE–5th c. CE"),
    NON("non", "Norrœnt (Old Norse)", "Old Norse (authentic Viking Age Icelandic/Norse orthography)", false, isAncient = true, eraLabel = "800–1350 CE"),
    GOT("got", "𐌲𐌿𐍄𐌹𐍃𐌺 (Gothic)", "Gothic (authentic Gothic script or standard transliteration with brief notes)", false, isAncient = true, eraLabel = "4th c. CE"),
    CU("cu", "Словѣньскъ (Old Church Slavonic)", "Old Church Slavonic (authentic early Cyrillic orthography)", false, isAncient = true, eraLabel = "9th–11th c. CE"),
    LZH("lzh", "文言文 (Classical Chinese)", "Classical / Literary Chinese (authentic concise Wenyan style)", false, isAncient = true, eraLabel = "5th c. BCE–1919"),
    EGY("egy", "r n kmt (Middle Egyptian)", "Ancient Middle Egyptian (academic Egyptological transliteration with key Unicode hieroglyphs and gloss)", false, isAncient = true, eraLabel = "2000–1300 BCE"),
    EGX_DEM("egx-dem", "Demotic Egyptian", "Ancient Demotic Egyptian (academic transliteration with concise modern gloss)", false, isAncient = true, eraLabel = "7th c. BCE–5th c. CE"),
    AKK("akk", "Akkadû (Akkadian)", "Akkadian / Babylonian-Assyrian (academic Assyriological transliteration with key cuneiform signs and gloss)", false, isAncient = true, eraLabel = "2500 BCE–1st c. CE"),
    SUX("sux", "eme-gir (Sumerian)", "Sumerian (academic transliteration with key cuneiform signs and concise gloss)", false, isAncient = true, eraLabel = "3100–2000 BCE"),
    PEO("peo", "Old Persian", "Old Persian (Achaemenid transliteration with key cuneiform signs and gloss)", false, isAncient = true, eraLabel = "525–330 BCE"),
    PAL("pal", "Pārsīg (Middle Persian)", "Middle Persian / Pahlavi (academic transliteration with gloss)", false, isAncient = true, eraLabel = "224–651 CE"),
    AE("ae", "Avestan", "Avestan (academic transliteration with gloss)", false, isAncient = true, eraLabel = "1st mill. BCE"),
    HIT("hit", "Nešili (Hittite)", "Hittite (academic transliteration with gloss)", false, isAncient = true, eraLabel = "1600–1180 BCE"),
    PHN("phn", "𐤃𐤁𐤓𐤉𐤌 𐤊𐤍𐤏𐤍𐤉𐤌 (Phoenician)", "Phoenician / Punic (Phoenician transliteration with script samples and gloss)", true, isAncient = true, eraLabel = "11th–2nd c. BCE"),
    GEZ("gez", "ግዕዝ (Ge'ez)", "Ge'ez / Classical Ethiopic (authentic Ge'ez script)", false, isAncient = true, eraLabel = "4th–19th c. CE"),
    FRO("fro", "Ancien françois", "Old French (authentic medieval Gallo-Romance vocabulary and spelling)", false, isAncient = true, eraLabel = "8th–14th c. CE"),
    SGA("sga", "Goídelc (Old Irish)", "Old Irish (authentic medieval Goídelc orthography)", false, isAncient = true, eraLabel = "6th–10th c. CE"),
    XCL("xcl", "Գրաբար (Classical Armenian)", "Classical Armenian / Grabar (authentic Armenian script)", false, isAncient = true, eraLabel = "5th–11th c. CE"),
    OTA("ota", "لسان عثمانى (Ottoman Turkish)", "Ottoman Turkish (authentic Ottoman Arabic script)", true, isAncient = true, eraLabel = "14th–20th c. CE"),
    GOH("goh", "Althochdeutsch", "Old High German (authentic early medieval German orthography)", false, isAncient = true, eraLabel = "750–1050 CE"),
    GMH("gmh", "Mittelhochdeutsch", "Middle High German (authentic medieval German courtly orthography)", false, isAncient = true, eraLabel = "1050–1350 CE");

    val usesArabicUi: Boolean
        get() = this == AR || this == AR_EGY || this == AR_MAG || this == AR_LEV || this == AR_GULF || this == AR_CLA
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
        subtitleAr = "جاهز تلقائياً فور التثبيت عبر Firebase AI Logic",
        defaultBaseUrl = "",
        defaultModel = "gemini-3.5-flash-lite",
        supportsVision = true,
        requiresApiKey = false,
        freeHintAr = "يعمل مباشرة عبر مشروع التطبيق في Firebase باستخدام gemini-3.5-flash-lite وgemini-4-hydrogen دون الحاجة لمفتاح API أو تسجيل دخول.",
        presetModels = emptyList()
    ),
    GEMINI(
        displayNameAr = "Gemini API (مفتاح خاص)",
        subtitleAr = "مباشر عبر Google AI Studio باستخدام مفتاحك الشخصي",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-3.5-flash-lite",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "خيار مستقل تماماً يعتمد على مفتاحك الشخصي من aistudio.google.com/apikey ولا يرتبط بإعدادات Gemini المدمج.",
        presetModels = listOf(
            "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (أسرع)",
            "gemini-3.8-flash" to "Gemini 3.8 Flash (الأقوى)",
            "gemini-flash-latest" to "Gemini Flash Latest (تلقائي)",
            "gemini-4-hydrogen" to "Gemini 4 Hydrogen"
        )
    ),
    GROQ(
        displayNameAr = "Groq Cloud (فائق السرعة)",
        subtitleAr = "استجابة فورية مع حصة مجانية سخية عبر Llama & Qwen",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "مفتاح مجاني من console.groq.com — من أسرع المزوّدين في التلخيص والدردشة العربية.",
        presetModels = listOf(
            "llama-3.3-70b-versatile" to "Llama 3.3 70B (متوازن وسريع)",
            "qwen/qwen3-32b" to "Qwen 3 32B (قوي بالعربية)",
            "meta-llama/llama-4-scout-17b-16e-instruct" to "Llama 4 Scout 17B",
            "llama-3.1-8b-instant" to "Llama 3.1 8B (أسرع ما يمكن)"
        )
    ),
    OPENAI(
        displayNameAr = "OpenAI API (GPT)",
        subtitleAr = "موديلات GPT-4.1 وGPT-4o وo4-mini مباشرة",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4.1-mini",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "أضف مفتاحك من platform.openai.com — يدعم قراءة الصور (OCR) والدردشة الذكية.",
        presetModels = listOf(
            "gpt-4.1-mini" to "GPT-4.1 Mini (متوازن واقتصادي)",
            "gpt-4.1" to "GPT-4.1 (دقة عالية)",
            "gpt-4o-mini" to "GPT-4o Mini (سريع جداً)",
            "o4-mini" to "o4-mini (تفكير وتحليل)"
        )
    ),
    CLAUDE(
        displayNameAr = "Anthropic Claude",
        subtitleAr = "ممتاز في الصياغة الراقية والتحليل العميق والملخصات الطويلة",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-20250514",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "مفتاحك من console.anthropic.com — يعمل مباشرة عبر Messages API الرسمية ويدعم الصور.",
        presetModels = listOf(
            "claude-sonnet-4-20250514" to "Claude Sonnet 4 (متوازن وقوي)",
            "claude-3-5-haiku-latest" to "Claude 3.5 Haiku (سريع واقتصادي)",
            "claude-3-7-sonnet-latest" to "Claude 3.7 Sonnet (تحليلي)"
        )
    ),
    PERPLEXITY(
        displayNameAr = "Perplexity Sonar (بحث حي)",
        subtitleAr = "إجابات موثّقة مباشرة ببحث ويب حي من Perplexity",
        defaultBaseUrl = "https://api.perplexity.ai",
        defaultModel = "sonar",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "مفتاحك من perplexity.ai/settings/api — رائع للأسئلة الحية والأخبار والمراجع الحديثة.",
        presetModels = listOf(
            "sonar" to "Sonar (بحث سريع)",
            "sonar-pro" to "Sonar Pro (بحث عميق بمصادر أكثر)",
            "sonar-reasoning-pro" to "Sonar Reasoning Pro (تحليلي)"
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
    MISTRAL(
        displayNameAr = "Mistral AI",
        subtitleAr = "موديلات أوروبية سريعة ومتميزة متعددة اللغات",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-small-latest",
        supportsVision = true,
        requiresApiKey = true,
        freeHintAr = "مفتاح من console.mistral.ai — يدعم اللغات المتعددة وقراءة الصور.",
        presetModels = listOf(
            "mistral-small-latest" to "Mistral Small (سريع واقتصادي)",
            "mistral-medium-latest" to "Mistral Medium (متوازن)",
            "mistral-large-latest" to "Mistral Large (الأقوى)"
        )
    ),
    XAI(
        displayNameAr = "xAI Grok",
        subtitleAr = "موديلات Grok السريعة والذكية مباشرة من xAI",
        defaultBaseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-3-mini",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "مفتاح من console.x.ai — قوي في الشرح المختصر والتحليل.",
        presetModels = listOf(
            "grok-3-mini" to "Grok 3 Mini (سريع)",
            "grok-3" to "Grok 3 (متقدم)"
        )
    ),
    OLLAMA(
        displayNameAr = "Ollama / LM Studio (محلي)",
        subtitleAr = "خصوصية تامة وبدون مفتاح API على جهازك أو شبكتك",
        defaultBaseUrl = "http://127.0.0.1:11434/v1",
        defaultModel = "qwen2.5:7b",
        supportsVision = false,
        requiresApiKey = false,
        freeHintAr = "شغّل Ollama على الكمبيوتر وضع عنوان IP الخاص به (أو 10.0.2.2:11434/v1 للمحاكي).",
        presetModels = listOf(
            "qwen2.5:7b" to "Qwen 2.5 7B (عربي ممتاز)",
            "llama3.2:latest" to "Llama 3.2 (خفيف وسريع)",
            "gemma3:4b" to "Gemma 3 4B (متوازن)",
            "deepseek-r1:7b" to "DeepSeek R1 7B (تحليلي)"
        )
    ),
    CUSTOM(
        displayNameAr = "مزود مخصص (OpenAI-Compatible)",
        subtitleAr = "Together, Cerebras, Fireworks أو أي بوابة متوافقة",
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        supportsVision = false,
        requiresApiKey = true,
        freeHintAr = "أدخل Base URL والمفتاح واسم الموديل لأي خدمة متوافقة مع OpenAI",
        presetModels = listOf(
            "meta-llama/Llama-3.3-70B-Instruct-Turbo" to "Together Llama 3.3 70B",
            "llama-3.3-70b" to "Cerebras Llama 3.3 70B",
            "mistral-small-latest" to "Mistral Small"
        )
    )
}

data class ProviderConfig(
    val apiKey: String = "",
    val modelName: String = "",
    val baseUrl: String = ""
)

enum class ReadingTheme(val isLight: Boolean) {
    DARK(isLight = false),
    AMOLED(isLight = false),
    SEPIA(isLight = true),
    LIGHT(isLight = true)
}

enum class SummaryFontFamily {
    SANS,
    SERIF,
    MONO
}

enum class FontScriptGroup {
    ARABIC,
    LATIN,
    COPTIC
}

enum class AppFontOption(
    val displayName: String,
    val scriptGroup: FontScriptGroup,
    val sampleText: String,
    val legacyFamily: SummaryFontFamily
) {
    // Arabic + Latin (8 diverse bundled fonts)
    IBM_PLEX_ARABIC("IBM Plex Arabic", FontScriptGroup.ARABIC, "أبجد هوز • Abc 123", SummaryFontFamily.SANS),
    CAIRO("Cairo", FontScriptGroup.ARABIC, "أبجد هوز • Abc 123", SummaryFontFamily.SANS),
    AMIRI("Amiri", FontScriptGroup.ARABIC, "أبجد هوز • نص أدبي", SummaryFontFamily.SERIF),
    TAJAWAL("Tajawal", FontScriptGroup.ARABIC, "أبجد هوز • خط عصري", SummaryFontFamily.SANS),
    ALMARAI("Almarai", FontScriptGroup.ARABIC, "أبجد هوز • وضوح عالٍ", SummaryFontFamily.SANS),
    NOTO_KUFI_ARABIC("Noto Kufi", FontScriptGroup.ARABIC, "أبجد هوز • كوفي هندسي", SummaryFontFamily.SANS),
    READEX_PRO("Readex Pro", FontScriptGroup.ARABIC, "أبجد هوز • قراءة مريحة", SummaryFontFamily.SANS),
    CHANGA("Changa", FontScriptGroup.ARABIC, "أبجد هوز • طابع تحريري", SummaryFontFamily.SANS),

    // Latin Display, Serif, Geometric & Mono (6 diverse bundled fonts)
    PLAYFAIR_DISPLAY("Playfair Display", FontScriptGroup.LATIN, "Editorial Serif Aa", SummaryFontFamily.SERIF),
    MERRIWEATHER("Merriweather", FontScriptGroup.LATIN, "Book Reading Serif Aa", SummaryFontFamily.SERIF),
    NOTO_SERIF("Noto Serif", FontScriptGroup.LATIN, "Classic Crisp Serif Aa", SummaryFontFamily.SERIF),
    OUTFIT("Outfit", FontScriptGroup.LATIN, "Modern Clean Sans Aa", SummaryFontFamily.SANS),
    SPACE_GROTESK("Space Grotesk", FontScriptGroup.LATIN, "Tech Geometric Aa", SummaryFontFamily.SANS),
    JETBRAINS_MONO("JetBrains Mono", FontScriptGroup.LATIN, "Mono Code() 0123", SummaryFontFamily.MONO),

    // Coptic (1 authentic bundled Google Font)
    NOTO_SANS_COPTIC("Noto Sans Coptic", FontScriptGroup.COPTIC, "ⲀⲂⲄⲆ • Ⲙⲉⲧⲣⲉⲙⲛ̀ⲭⲏⲙⲓ", SummaryFontFamily.SANS)
}

enum class SummaryTextAlign {
    START,
    JUSTIFY,
    CENTER
}

data class SummaryFormatConfig(
    val readingTheme: ReadingTheme = ReadingTheme.DARK,
    val fontFamily: SummaryFontFamily = SummaryFontFamily.SANS,
    val fontOption: AppFontOption = AppFontOption.IBM_PLEX_ARABIC,
    val appFontScale: Float = 1.0f,
    val lineSpacingMultiplier: Float = 1.68f,
    val paragraphSpacingDp: Int = 10,
    val textAlignment: SummaryTextAlign = SummaryTextAlign.START,
    val contentPaddingDp: Int = 18,
    val showSectionDividers: Boolean = false,
    val nightDimLevel: Float = 0f
)

enum class TtsEngine {
    GEMINI_AI,
    DEVICE_TTS
}

enum class GeminiVoice(val voiceName: String, val isFemale: Boolean) {
    KORE("Kore", true),
    CHARON("Charon", false),
    ZEPHYR("Zephyr", true),
    PUCK("Puck", false),
    AOEDE("Aoede", true),
    ORUS("Orus", false)
}

data class TtsSettings(
    val engine: TtsEngine = TtsEngine.GEMINI_AI,
    val voice: GeminiVoice = GeminiVoice.KORE,
    val speed: Float = 1.0f
)

enum class PodcastDuration(
    val labelAr: String,
    val labelEn: String,
    val minutesAr: String,
    val minutesEn: String,
    val turnRange: String,
    val maxTokens: Int
) {
    SHORT("قصير", "Short", "1–2 د", "1–2 min", "6–8", 1800),
    MEDIUM("متوسط", "Medium", "3–4 د", "3–4 min", "10–14", 3200),
    LONG("عميق", "Deep Dive", "6–8 د", "6–8 min", "18–24", 5200)
}

enum class PodcastGenderMode(
    val labelAr: String,
    val labelEn: String,
    val hostAIsFemale: Boolean,
    val hostBIsFemale: Boolean
) {
    MALE_FEMALE("ذكر + أنثى", "Male + Female", false, true),
    FEMALE_MALE("أنثى + ذكر", "Female + Male", true, false),
    TWO_MALES("ذكر + ذكر", "Two Males", false, false),
    TWO_FEMALES("أنثى + أنثى", "Two Females", true, true)
}

data class PodcastConfig(
    val duration: PodcastDuration = PodcastDuration.MEDIUM,
    val genderMode: PodcastGenderMode = PodcastGenderMode.MALE_FEMALE,
    val hostAVoice: GeminiVoice = GeminiVoice.PUCK,
    val hostBVoice: GeminiVoice = GeminiVoice.KORE
) {
    fun hostNames(isArabic: Boolean): Pair<String, String> {
        val maleAr = listOf("طارق", "كريم", "عمر")
        val femaleAr = listOf("سلمى", "ليلى", "نور")
        val maleEn = listOf("Alex", "Jordan", "Sam")
        val femaleEn = listOf("Maya", "Zoe", "Chloe")

        fun pickName(voice: GeminiVoice, isFemale: Boolean, exclude: String?): String {
            val pool = when {
                isArabic && isFemale -> femaleAr
                isArabic -> maleAr
                isFemale -> femaleEn
                else -> maleEn
            }
            val preferred = when (voice) {
                GeminiVoice.PUCK, GeminiVoice.KORE -> pool[0]
                GeminiVoice.CHARON, GeminiVoice.ZEPHYR -> pool[1]
                GeminiVoice.ORUS, GeminiVoice.AOEDE -> pool[2]
            }
            return if (preferred != exclude) preferred else pool.first { it != exclude }
        }

        val nameA = pickName(hostAVoice, genderMode.hostAIsFemale, null)
        val nameB = pickName(hostBVoice, genderMode.hostBIsFemale, nameA)
        return nameA to nameB
    }

    fun hostPitches(): Pair<Float, Float> = when (genderMode) {
        PodcastGenderMode.MALE_FEMALE -> 0.90f to 1.14f
        PodcastGenderMode.FEMALE_MALE -> 1.14f to 0.90f
        PodcastGenderMode.TWO_MALES -> 0.85f to 0.99f
        PodcastGenderMode.TWO_FEMALES -> 1.06f to 1.20f
    }

    fun withGenderMode(mode: PodcastGenderMode): PodcastConfig {
        val maleVoices = listOf(GeminiVoice.PUCK, GeminiVoice.CHARON, GeminiVoice.ORUS)
        val femaleVoices = listOf(GeminiVoice.KORE, GeminiVoice.ZEPHYR, GeminiVoice.AOEDE)
        val newA = if (mode.hostAIsFemale) {
            if (hostAVoice.isFemale) hostAVoice else femaleVoices[0]
        } else {
            if (!hostAVoice.isFemale) hostAVoice else maleVoices[0]
        }
        val poolB = if (mode.hostBIsFemale) femaleVoices else maleVoices
        val newB = if (hostBVoice in poolB && hostBVoice != newA) {
            hostBVoice
        } else {
            poolB.first { it != newA }
        }
        return copy(genderMode = mode, hostAVoice = newA, hostBVoice = newB)
    }
}

data class PodcastTurn(
    val speakerName: String,
    val text: String,
    val voice: GeminiVoice,
    val isHostB: Boolean,
    val devicePitch: Float = if (isHostB) 1.14f else 0.90f
)

data class TtsUiState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val activeTitle: String = "",
    val activeSourceText: String = "",
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val currentChunkPreview: String = "",
    val chunkProgress: Float = 0f,
    val engine: TtsEngine = TtsEngine.GEMINI_AI,
    val voice: GeminiVoice = GeminiVoice.KORE,
    val speed: Float = 1.0f,
    val isPodcastMode: Boolean = false,
    val activeSpeakerName: String = "",
    val activeSpeakerIsHostB: Boolean = false,
    val errorMessage: String? = null
)

enum class SearchSpeedMode {
    FAST,
    THOROUGH
}

enum class SearchApiProvider(
    val displayNameAr: String,
    val displayNameEn: String,
    val hintAr: String,
    val hintEn: String
) {
    AUTO_FREE(
        displayNameAr = "بحث مجاني متعدد المحركات (بدون مفتاح)",
        displayNameEn = "Free Multi-Engine Search (No Key)",
        hintAr = "يبحث بالتوازي في DuckDuckGo وBing وYahoo وBrave وOpenAlex بدون تكلفة.",
        hintEn = "Queries DuckDuckGo, Bing, Yahoo, Brave & OpenAlex in parallel with no API key."
    ),
    SERPER(
        displayNameAr = "Serper (Google Search API)",
        displayNameEn = "Serper (Google Search API)",
        hintAr = "أفضل دقة لنتائج Google وInstagram وTikTok (خطة مجانية 2,500 بحث من serper.dev).",
        hintEn = "Best Google, Instagram & TikTok accuracy (2,500 free queries at serper.dev)."
    ),
    BRAVE(
        displayNameAr = "Brave Search API",
        displayNameEn = "Brave Search API",
        hintAr = "سريع ومستقل مع باقة مجانية شهرية من api.search.brave.com.",
        hintEn = "Fast independent web index with monthly free tier at api.search.brave.com."
    ),
    TAVILY(
        displayNameAr = "Tavily AI Search",
        displayNameEn = "Tavily AI Search",
        hintAr = "مصمم للـ AI Chat ويعيد مقاطع نصية نظيفة وجاهزة (خطة مجانية من tavily.com).",
        hintEn = "Built for AI chat with crisp extracted content (free tier at tavily.com)."
    )
}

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
    val appLanguage: AppLanguage = AppLanguage.AR,
    val formatConfig: SummaryFormatConfig = SummaryFormatConfig(),
    val ttsSettings: TtsSettings = TtsSettings(),
    val searchSpeedMode: SearchSpeedMode = SearchSpeedMode.FAST,
    val biometricLockEnabled: Boolean = false,
    val autoFallbackEnabled: Boolean = false,
    val searchApiProvider: SearchApiProvider = SearchApiProvider.AUTO_FREE,
    val searchApiKey: String = "",
    val notebookPersona: NotebookPersona = NotebookPersona.STANDARD,
    val chatSpeedMode: ChatSpeedMode = ChatSpeedMode.AUTO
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
    val extractedPages: Int = 0,
    val processingPages: Int = 0,
    val remainingPages: Int = 0,
    val failedPages: Int = 0,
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
    val sourceContext: String = "",
    val isFavorite: Boolean = false,
    val targetWordsGoal: Int? = null,
    val actualOutputWords: Int = 0,
    val expansionIncomplete: Boolean = false,
    val expansionError: String? = null
)

enum class ResearchDepth(val sourceLimit: Int, val queryCount: Int) {
    QUICK(sourceLimit = 6, queryCount = 3),
    STANDARD(sourceLimit = 10, queryCount = 4),
    DEEP(sourceLimit = 15, queryCount = 6)
}

enum class SourceTrustTier(val authorityBonus: Int, val isVerified: Boolean) {
    VERIFIED_ACADEMIC(110, true),
    VERIFIED_OFFICIAL(95, true),
    TRUSTED_ENCYCLOPEDIA(75, true),
    ACADEMIC_PREPRINT(65, false),
    REPUTABLE_MEDIA(45, true),
    GENERAL_WEB(0, false)
}

data class AiChatSourceRef(
    val index: Int,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String = "",
    val trustTier: SourceTrustTier = SourceTrustTier.GENERAL_WEB
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val usedWebSearch: Boolean = false,
    val sources: List<AiChatSourceRef> = emptyList(),
    val responseTimeMs: Long = 0L,
    val modeTag: String = ""
)

enum class ChatSpeedMode(val labelAr: String, val labelEn: String) {
    FAST("سريع", "Fast"),
    AUTO("ذكي", "Auto"),
    DEEP("عميق", "Deep")
}

enum class NotebookPersona(
    val labelAr: String,
    val labelEn: String,
    val promptDirective: String
) {
    STANDARD(
        labelAr = "متوازن",
        labelEn = "Balanced",
        promptDirective = "Provide clear, accurate, well-structured answers."
    ),
    SOCRATIC_TUTOR(
        labelAr = "مدرّب سقراطي",
        labelEn = "Socratic Tutor",
        promptDirective = "Teach step-by-step like a Socratic tutor: explain clearly, highlight key reasoning, and finish with 1 thought-provoking question to deepen mastery."
    ),
    ELI5(
        labelAr = "تبسيط فائق",
        labelEn = "Explain Simply",
        promptDirective = "Explain effortlessly for a beginner using everyday analogies, short sentences, and zero jargon."
    ),
    ACADEMIC_CRITIC(
        labelAr = "ناقد أكاديمي",
        labelEn = "Academic Critic",
        promptDirective = "Use rigorous scholarly framing, distinguish strong evidence from weak claims, note caveats, and present counterarguments."
    ),
    EXECUTIVE_BRIEF(
        labelAr = "موجز تنفيذي",
        labelEn = "Executive Brief",
        promptDirective = "Lead with the bottom-line answer first, then concise bulleted key takeaways, risks, and actionable recommendations."
    ),
    EXAM_PREP(
        labelAr = "تحضير للامتحان",
        labelEn = "Exam Prep",
        promptDirective = "Focus on high-yield examinable concepts, memory hooks, definitions, and common pitfalls or exam traps."
    ),
    DEBATE_HOST(
        labelAr = "نقاش متعدد الآراء",
        labelEn = "Debate View",
        promptDirective = "Present balanced perspectives (for vs against, pros vs cons, trade-offs) before giving a synthesized conclusion."
    )
}

data class ChatAttachment(
    val name: String,
    val isImage: Boolean,
    val extractedText: String = "",
    val imageBytes: ByteArray? = null
)

// ---------------------------------------------------------------------------
// Full-text transcript (النص الكامل / Transcript) of a book, video or web source.
// The original extracted text is persisted separately from summaries (files
// under filesDir/transcripts) so the Library list stays light even for huge books.
// ---------------------------------------------------------------------------

data class TranscriptChunk(
    val title: String,
    val text: String
)

data class TranscriptChunkMeta(
    val title: String,
    val wordCount: Int,
    val charCount: Int
)

data class TranscriptMeta(
    val id: String,
    val title: String,
    val sourceLabel: String = "",
    val createdAtMillis: Long = 0L,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val chunks: List<TranscriptChunkMeta> = emptyList(),
    val linkedSummaryId: Long? = null,
    /** True when synthesized from a legacy bounded `sourceContext` (may be truncated / reduced). */
    val isLegacyLimited: Boolean = false
) {
    val chunkCount: Int get() = chunks.size
}

data class LoadedTranscript(
    val meta: TranscriptMeta,
    val chunks: List<TranscriptChunk>
)

enum class TranscriptExportFormat(
    val extension: String,
    val mimeType: String,
    val labelAr: String,
    val labelEn: String
) {
    TXT("txt", "text/plain", "نص عادي (TXT)", "Plain Text (TXT)"),
    MARKDOWN("md", "text/markdown", "ماركداون (MD)", "Markdown (MD)"),
    HTML("html", "text/html", "صفحة ويب (HTML)", "Web Page (HTML)"),
    DOCX(
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "مستند وورد (DOCX)",
        "Word Document (DOCX)"
    ),
    PDF("pdf", "application/pdf", "PDF", "PDF");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class FlashcardItem(
    val front: String,
    val back: String
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String = ""
)

data class MindMapNode(
    val title: String,
    val children: List<MindMapNode> = emptyList()
)

enum class ReadingLevel {
    SIMPLE,
    STANDARD,
    ACADEMIC
}

data class GlossaryEntry(
    val term: String,
    val definition: String,
    val category: String = "Concept"
)

enum class BibliographyStyle(val label: String) {
    APA("APA"),
    MLA("MLA"),
    IEEE("IEEE")
}

data class StudyStatsSnapshot(
    val totalSummaries: Int = 0,
    val totalWordsSummarized: Long = 0L,
    val totalQuizzesTaken: Int = 0,
    val averageQuizPercent: Int = 0,
    val totalFlashcardsReviewed: Int = 0,
    val dueFlashcardsCount: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0
)


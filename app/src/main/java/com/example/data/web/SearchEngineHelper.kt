package com.example.data.web

import com.example.data.model.SourceTrustTier
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

data class RawSearchResult(
    val url: String,
    val title: String,
    val snippet: String,
    val sourceEngine: String = "",
    val trustTier: SourceTrustTier = SourceTrustTier.GENERAL_WEB
)

/**
 * Concurrent multi-engine web search parser, strict relevance scorer, and redirect-URL unwrapper.
 * Queries DuckDuckGo HTML, DuckDuckGo Lite, Bing Web, Yahoo Search, Mojeek, Wikipedia API,
 * Google News RSS, and Bing News RSS in parallel and ranks results with Arabic/English
 * word-boundary + stem coverage scoring.
 */
object SearchEngineHelper {

    const val RESULTS_PER_PAGE = 10

    private const val WIKI_UA = "MulakhisApp/3.9 (Android Summarizer; contact@mulakhis.app)"

    private val FULL_URL_REGEX = Regex("""^https?://[^\s]+$""", RegexOption.IGNORE_CASE)
    private val BARE_DOMAIN_REGEX = Regex("""^(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s]*)?$""", RegexOption.IGNORE_CASE)
    private val SITE_OP_REGEX = Regex("""site:([^\s]+)""", RegexOption.IGNORE_CASE)
    private val ARABIC_CHAR_REGEX = Regex("""[\u0600-\u06FF]""")
    private val ARABIC_DIACRITICS_REGEX = Regex("""[\u064B-\u065F\u0670\u0640]""")
    private val TOKEN_SPLIT_REGEX = Regex("""[^\p{L}\p{N}]+""")

    private val STOP_WORDS = setOf(
        // English
        "the", "and", "for", "with", "from", "this", "that", "what", "when", "where", "which",
        "how", "why", "who", "whom", "whose", "are", "was", "were", "has", "have", "had", "not",
        "but", "can", "could", "would", "should", "will", "into", "onto", "about", "over", "under",
        "more", "most", "some", "any", "all", "such", "than", "then", "there", "their", "them",
        "they", "you", "your", "our", "its", "out", "use", "using", "best", "top", "guide",
        "com", "www", "http", "https", "org", "net",
        // Arabic
        "في", "من", "على", "إلى", "الى", "عن", "مع", "هذا", "هذه", "ذلك", "تلك", "هؤلاء",
        "التي", "الذي", "الذين", "اللذين", "اللواتي", "هو", "هي", "هم", "هن", "نحن", "انا", "أنت",
        "كان", "كانت", "يكون", "تكون", "أن", "ان", "إن", "إنما", "لا", "ما", "لم", "لن", "قد",
        "كل", "بعض", "بين", "حول", "عند", "منذ", "حتى", "إذا", "اذا", "او", "أو", "ثم", "كما",
        "لكن", "بل", "اي", "أي", "كيف", "لماذا", "أين", "اين", "متى", "ماذا", "هل", "غير", "فقط"
    )

    private val NEWS_INTENT_WORDS = setOf(
        "news", "latest", "today", "breaking", "update", "updates", "report", "2025", "2026",
        "اخبار", "أخبار", "خبر", "عاجل", "اليوم", "احدث", "أحدث", "الان", "الآن", "تطورات", "مباراه", "سعر"
    )

    private val BLOCKED_BOT_TITLES = listOf(
        "just a moment",
        "attention required",
        "access denied",
        "403 forbidden",
        "404 not found",
        "enable javascript",
        "verify you are human",
        "are you a robot",
        "robot check",
        "please verify",
        "cf-browser-verification",
        "ddos-guard"
    )

    // DuckDuckGo HTML/Lite regexes (attributes in any order)
    private val DDG_HTML_A_REGEX = Regex(
        """<a\b(?=(?:[^>]*\bclass=["'][^"']*\bresult__a\b[^"']*["']))(?=(?:[^>]*\bhref=["']([^"']+)["']))[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_LITE_A_REGEX = Regex(
        """<a\b(?=(?:[^>]*\bclass=["'][^"']*\bresult-link\b[^"']*["']))(?=(?:[^>]*\bhref=["']([^"']+)["']))[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_SNIPPET_REGEX = Regex(
        """<(?:a|td|div|span)\b[^>]*\bclass=["'][^"']*result[-_]{1,2}snippet[^"']*["'][^>]*>(.*?)</(?:a|td|div|span)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Bing HTML regexes (split at li.b_algo boundaries so nested <li> sitelinks don't break parsing)
    private val BING_ALGO_SPLIT_REGEX = Regex(
        """(?=<li\b[^>]*\bclass=["'][^"']*\bb_algo\b[^"']*["'])""",
        RegexOption.IGNORE_CASE
    )
    private val BING_H2_LINK_REGEX = Regex(
        """<h2[^>]*>.*?<a\b[^>]*\bhref=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BING_CAPTION_P_REGEX = Regex(
        """<div[^>]*\bclass=["'][^"']*\bb_caption\b[^"']*["'][^>]*>.*?<p\b[^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BING_SNIPPET_P_REGEX = Regex(
        """<p\b[^>]*\bclass=["'][^"']*\bb_lineclamp\b[^"']*["'][^>]*>(.*?)</p>|<p[^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Yahoo Search HTML regexes
    private val YAHOO_ALGO_SPLIT_REGEX = Regex(
        """(?=<div\b[^>]*\bclass=["'][^"']*\b(?:algo|dd algo)\b[^"']*["'])""",
        RegexOption.IGNORE_CASE
    )
    private val YAHOO_TITLE_LINK_REGEX = Regex(
        """<(?:h3|a)\b[^>]*\bclass=["'][^"']*\b(?:title|ac-algo)\b[^"']*["'][^>]*>.*?<a\b[^>]*\bhref=["']([^"']+)["'][^>]*>(.*?)</a>|<a\b(?=(?:[^>]*\bclass=["'][^"']*\bac-algo\b[^"']*["']))(?=(?:[^>]*\bhref=["']([^"']+)["']))[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val YAHOO_SNIPPET_REGEX = Regex(
        """<div\b[^>]*\bclass=["'][^"']*\bcompText\b[^"']*["'][^>]*>.*?<p\b[^>]*>(.*?)</p>|<p\b[^>]*\bclass=["'][^"']*\bfz-ms\b[^"']*["'][^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Mojeek HTML regexes
    private val MOJEEK_RESULT_REGEX = Regex(
        """<li[^>]*>(?=.*?<a\b[^>]*\bclass=["'][^"']*\btitle\b[^"']*["'][^>]*>)(.*?)</li>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val MOJEEK_LINK_REGEX = Regex(
        """<a\b(?=(?:[^>]*\bclass=["'][^"']*\btitle\b[^"']*["']))(?=(?:[^>]*\bhref=["']([^"']+)["']))[^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val MOJEEK_SNIPPET_REGEX = Regex(
        """<p\b[^>]*\bclass=["'][^"']*\bs\b[^"']*["'][^>]*>(.*?)</p>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // RSS regexes (Google News RSS & Bing News RSS)
    private val RSS_ITEM_REGEX = Regex(
        """<item>(.*?)</item>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RSS_TITLE_REGEX = Regex(
        """<title[^>]*>(?:<!\[CDATA\[(.*?)]]>|(.*?))</title>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RSS_LINK_REGEX = Regex(
        """<link[^>]*>(?:<!\[CDATA\[(.*?)]]>|(.*?))</link>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RSS_DESC_REGEX = Regex(
        """<description[^>]*>(?:<!\[CDATA\[(.*?)]]>|(.*?))</description>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RSS_SOURCE_REGEX = Regex(
        """<source[^>]*url=["']([^"']*)["'][^>]*>(?:<!\[CDATA\[(.*?)]]>|(.*?))</source>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RSS_PUBDATE_REGEX = Regex(
        """<pubDate[^>]*>(.*?)</pubDate>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Brave Search HTML regexes
    private val BRAVE_BLOCK_SPLIT_REGEX = Regex(
        """(?=<div\b[^>]*\bclass=["'][^"']*\bsnippet\b[^"']*["'])""",
        RegexOption.IGNORE_CASE
    )
    private val BRAVE_LINK_REGEX = Regex(
        """<a\b[^>]*\bhref=["'](https?://[^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BRAVE_DESC_REGEX = Regex(
        """<(?:div|p)\b[^>]*\bclass=["'][^"']*\bsnippet-description\b[^"']*["'][^>]*>(.*?)</(?:div|p)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // arXiv Atom XML regexes
    private val ARXIV_ENTRY_REGEX = Regex(
        """<entry>(.*?)</entry>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ARXIV_ID_REGEX = Regex(
        """<id[^>]*>(.*?)</id>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val ARXIV_SUMMARY_REGEX = Regex(
        """<summary[^>]*>(.*?)</summary>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private enum class EngineKind(
        val weightBonus: Int,
        val isNewsRss: Boolean,
        val displayName: String
    ) {
        OPENALEX(36, false, "OpenAlex"),
        ARXIV(32, false, "arXiv"),
        CROSSREF(28, false, "Crossref"),
        DDG_HTML(35, false, "DuckDuckGo"),
        BRAVE_WEB(34, false, "Brave"),
        BING_WEB(32, false, "Bing"),
        YAHOO_WEB(26, false, "Yahoo"),
        MOJEEK_WEB(24, false, "Mojeek"),
        DDG_LITE(22, false, "DuckDuckGo Lite"),
        WIKIPEDIA(24, false, "Wikipedia"),
        BING_NEWS(6, true, "Bing News"),
        GOOGLE_NEWS(2, true, "Google News")
    }

    private data class QueryProfile(
        val requiredHost: String?,
        val normalizedPhrase: String,
        val keywords: List<String>,
        val isArabic: Boolean,
        val isNewsIntent: Boolean
    )

    fun detectDirectUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return null
        val candidate = when {
            FULL_URL_REGEX.matches(trimmed) -> trimmed
            BARE_DOMAIN_REGEX.matches(trimmed) -> "https://$trimmed"
            else -> return null
        }
        return if (isSafePublicUrl(candidate)) candidate else null
    }

    fun isSafePublicUrl(url: String): Boolean = runCatching {
        val uri = URI(url.trim())
        val scheme = uri.scheme?.lowercase()
        val rawHost = uri.host?.trim()?.trimEnd('.')?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return@runCatching false
        if (!uri.userInfo.isNullOrEmpty() || rawHost.isBlank()) return@runCatching false
        val host = rawHost.removeSurrounding("[", "]")
        if (host == "localhost" || host == "0.0.0.0" || host == "::1" || host == "::") return@runCatching false
        if (host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return@runCatching false
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) {
            return@runCatching false
        }
        val octets = host.split('.')
        if (octets.size == 4) {
            val first = octets[0].toIntOrNull()
            val second = octets[1].toIntOrNull()
            if (first == 172 && second != null && second in 16..31) return@runCatching false
            if (first == 100 && second != null && second in 64..127) return@runCatching false
        }
        if (host.startsWith("fe80:") || host.startsWith("::ffff:") ||
            (host.contains(':') && (host.startsWith("fc") || host.startsWith("fd")))
        ) {
            return@runCatching false
        }
        true
    }.getOrDefault(false)

    /**
     * Pure Kotlin Base64 decoder (works identically on Android API 24+ and JVM unit tests).
     */
    private fun decodeBase64Utf8(input: String): String? = runCatching {
        val clean = input.replace('-', '+').replace('_', '/').filter { !it.isWhitespace() }
        val table = IntArray(256) { -1 }.apply {
            for (i in 0..25) this['A'.code + i] = i
            for (i in 0..25) this['a'.code + i] = 26 + i
            for (i in 0..9) this['0'.code + i] = 52 + i
            this['+'.code] = 62
            this['/'.code] = 63
        }
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            if (ch == '=') break
            val code = ch.code
            val val6 = if (code in 0..255) table[code] else -1
            if (val6 < 0) continue
            buffer = (buffer shl 6) or val6
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        out.toString(Charsets.UTF_8.name())
    }.getOrNull()

    /**
     * Unwraps redirect wrappers from Bing (ck/a?u=a1<base64url>), Bing News (url=),
     * DuckDuckGo (uddg=), and Yahoo (/RU=<url>/RK=).
     */
    fun unwrapRedirectUrl(rawHref: String): String {
        val href = decodeHtmlEntities(rawHref).trim()
        if (href.isBlank()) return ""

        // 1) DuckDuckGo redirect: ?uddg=<url-encoded>
        Regex("""[?&]uddg=([^&]+)""").find(href)?.groupValues?.get(1)?.let { encoded ->
            val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
            if (!decoded.isNullOrBlank() && decoded.startsWith("http", ignoreCase = true)) {
                return decoded
            }
        }

        // 2) Bing News RSS redirect: http://www.bing.com/news/apiclick.aspx?...&url=<encoded>
        if (href.contains("bing.com/news/apiclick", ignoreCase = true)) {
            Regex("""[?&]url=([^&]+)""").find(href)?.groupValues?.get(1)?.let { encoded ->
                val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
                if (!decoded.isNullOrBlank() && decoded.startsWith("http", ignoreCase = true)) {
                    return decoded
                }
            }
        }

        // 3) Bing ck/a redirect: https://www.bing.com/ck/a?!&&p=...&u=a1<base64url>&ntb=1
        if (href.contains("bing.com/ck/a", ignoreCase = true)) {
            Regex("""[?&]u=([^&]+)""").find(href)?.groupValues?.get(1)?.let { uParam ->
                val rawToken = if (uParam.startsWith("a1")) uParam.substring(2) else uParam
                val decoded = decodeBase64Utf8(rawToken)
                if (!decoded.isNullOrBlank() && decoded.startsWith("http", ignoreCase = true)) {
                    return decoded
                }
                val urlDecoded = runCatching { URLDecoder.decode(uParam, "UTF-8") }.getOrNull()
                if (!urlDecoded.isNullOrBlank() && urlDecoded.startsWith("http", ignoreCase = true)) {
                    return urlDecoded
                }
            }
        }

        // 4) Yahoo redirect: https://r.search.yahoo.com/.../RU=<encoded>/RK=...
        if (href.contains("search.yahoo.com", ignoreCase = true) || href.contains("/RU=", ignoreCase = true)) {
            Regex("""/RU=([^/]+)""").find(href)?.groupValues?.get(1)?.let { ru ->
                val decoded = runCatching { URLDecoder.decode(ru, "UTF-8") }.getOrNull()
                if (!decoded.isNullOrBlank() && decoded.startsWith("http", ignoreCase = true)) {
                    return decoded
                }
            }
        }

        return if (href.startsWith("//")) "https:$href" else href
    }

    /**
     * Queries multiple engines concurrently for the given 1-based page and applies
     * strict word-boundary + stem relevance scoring, anti-spam filtering, and domain diversity.
     */
    fun searchPage(
        query: String,
        page: Int,
        acceptLang: String = "ar,en-US;q=0.9,en;q=0.8",
        desiredCount: Int = 14,
        preferredLangCode: String = "ar",
        strictVerifiedOnly: Boolean = false,
        fastMode: Boolean = false,
        fetcher: (url: String, headers: Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val safePage = page.coerceAtLeast(1)
        val profile = analyzeQuery(query)
        val wikiLang = resolveWikiLang(profile.isArabic, preferredLangCode)
        val commonHeaders = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to if (profile.isArabic) "ar,en-US;q=0.85,en;q=0.7" else acceptLang
        )

        val tasks = mutableListOf<Pair<EngineKind, () -> List<RawSearchResult>>>()
        val ddgHeaders = commonHeaders + ("Referer" to "https://duckduckgo.com/")
        tasks.add(EngineKind.BING_WEB to { searchBing(query, safePage, profile.isArabic, commonHeaders, fetcher) })
        tasks.add(EngineKind.DDG_HTML to { searchDuckDuckGoHtml(query, safePage, ddgHeaders, fetcher) })
        if (!fastMode) {
            tasks.add(EngineKind.BRAVE_WEB to { searchBraveHtml(query, safePage, commonHeaders, fetcher) })
            tasks.add(EngineKind.YAHOO_WEB to { searchYahoo(query, safePage, commonHeaders, fetcher) })
            tasks.add(EngineKind.DDG_LITE to { searchDuckDuckGoLite(query, safePage, ddgHeaders, fetcher) })
            tasks.add(EngineKind.MOJEEK_WEB to { searchMojeek(query, safePage, commonHeaders, fetcher) })
        }

        if (profile.requiredHost == null) {
            val wikiQuery = profile.keywords.joinToString(" ").ifBlank { query }
            tasks.add(EngineKind.WIKIPEDIA to {
                val primary = searchWikipediaApi(wikiQuery, safePage, wikiLang, fetcher).take(3)
                if (!fastMode && wikiLang != "en" && safePage == 1 && !profile.isArabic) {
                    (primary + searchWikipediaApi(wikiQuery, safePage, "en", fetcher).take(2)).distinctBy { it.url }
                } else {
                    primary
                }
            })
            val academicQuery = buildAcademicQuery(query, profile)
            if (academicQuery.isNotBlank()) {
                tasks.add(EngineKind.OPENALEX to { searchOpenAlex(academicQuery, safePage, fetcher) })
                if (!fastMode) {
                    tasks.add(EngineKind.CROSSREF to { searchCrossref(academicQuery, safePage, fetcher) })
                    if (!profile.isArabic) {
                        tasks.add(EngineKind.ARXIV to { searchArxiv(academicQuery, safePage, fetcher) })
                    }
                }
            }
            if (!fastMode) {
                tasks.add(EngineKind.BING_NEWS to { searchBingNewsRss(query, safePage, profile.isArabic, commonHeaders, fetcher) })
            }
        }
        if (!strictVerifiedOnly || profile.isNewsIntent) {
            tasks.add(EngineKind.GOOGLE_NEWS to { searchGoogleNewsRss(query, safePage, profile.isArabic, commonHeaders, fetcher) })
        }

        val poolSize = if (fastMode) minOf(6, tasks.size.coerceAtLeast(1)) else minOf(8, tasks.size.coerceAtLeast(1))
        val executor = Executors.newFixedThreadPool(poolSize)
        val engineResults: List<Pair<EngineKind, List<RawSearchResult>>> = try {
            val completion = ExecutorCompletionService<Pair<EngineKind, List<RawSearchResult>>>(executor)
            val futures = tasks.map { (kind, task) ->
                completion.submit(Callable { kind to runCatching { task() }.getOrDefault(emptyList()) })
            }
            val collected = mutableListOf<Pair<EngineKind, List<RawSearchResult>>>()
            var totalRaw = 0
            val startNs = System.nanoTime()
            val maxWaitSec = if (fastMode) 3_500L else 12_000L
            val deadlineNs = startNs + TimeUnit.MILLISECONDS.toNanos(maxWaitSec)
            var received = 0
            while (received < futures.size) {
                val remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime())
                if (remainingMs <= 0L) break
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                // Early exit in fastMode as soon as enough results arrive from fast engines.
                if (fastMode && received >= 2 && totalRaw >= 6 && elapsedMs >= 1_200L) break
                if (fastMode && received >= 1 && totalRaw >= 8 && elapsedMs >= 1_800L) break
                val done = runCatching {
                    completion.poll(remainingMs, TimeUnit.MILLISECONDS)
                }.getOrNull() ?: break
                received++
                val pair = runCatching { done.get() }.getOrNull()
                if (pair != null) {
                    collected.add(pair)
                    totalRaw += pair.second.size
                }
            }
            futures.forEach { if (!it.isDone) it.cancel(true) }
            collected
        } finally {
            executor.shutdownNow()
        }

        val scored = linkedMapOf<String, ScoredEntry>()

        for ((kind, items) in engineResults) {
            items.forEachIndexed { idx, item ->
                val normUrl = cleanResultUrl(item.url)
                if (!isSafePublicUrl(normUrl) || isSearchEngineHost(normUrl) || isSpamOrAdUrl(normUrl)) return@forEachIndexed
                if (profile.requiredHost != null && !matchesRequiredHost(normUrl, profile.requiredHost)) {
                    return@forEachIndexed
                }
                if (isBlockedBotOrErrorPage(item.title, item.snippet)) return@forEachIndexed

                val engineName = item.sourceEngine.ifBlank { kind.displayName }
                val tier = SourceTrustClassifier.classify(normUrl, engineName)
                if (strictVerifiedOnly && !tier.isVerified) return@forEachIndexed

                val cleanedItem = item.copy(
                    url = normUrl,
                    title = stripTags(item.title),
                    snippet = stripTags(item.snippet),
                    sourceEngine = engineName,
                    trustTier = tier
                )
                if (cleanedItem.title.isBlank()) return@forEachIndexed

                val relevance = scoreRelevance(profile, cleanedItem)
                val isAuthoritativeDirect = kind == EngineKind.OPENALEX || kind == EngineKind.ARXIV || kind == EngineKind.CROSSREF
                if (profile.keywords.isNotEmpty() && relevance <= 0 && !isAuthoritativeDirect) {
                    return@forEachIndexed
                }
                val effectiveRelevance = if (relevance <= 0 && isAuthoritativeDirect) 1 else relevance

                // Organic direct-URL + authoritative trust tier weighting
                val isWrapperRss = kind == EngineKind.GOOGLE_NEWS && normUrl.contains("news.google.com/rss/articles", true)
                val engineAdj = when {
                    isWrapperRss && !profile.isNewsIntent -> -35
                    kind.isNewsRss && profile.isNewsIntent -> 22
                    else -> kind.weightBonus
                }
                val positionAdj = -(idx.coerceAtMost(12) * 3)
                val totalScore = effectiveRelevance * 120 + tier.authorityBonus + engineAdj + positionAdj

                val key = canonicalUrlKey(normUrl)
                val existing = scored[key]
                if (existing == null) {
                    scored[key] = ScoredEntry(cleanedItem, totalScore, enginesMatched = 1)
                } else {
                    val mergedSnippet = if (cleanedItem.snippet.length > existing.item.snippet.length) {
                        cleanedItem.snippet
                    } else {
                        existing.item.snippet
                    }
                    val mergedTitle = if (existing.item.title.length >= cleanedItem.title.length) {
                        existing.item.title
                    } else {
                        cleanedItem.title
                    }
                    val betterTier = if (tier.authorityBonus > existing.item.trustTier.authorityBonus) tier else existing.item.trustTier
                    val boosted = maxOf(existing.score, totalScore) + 38
                    scored[key] = ScoredEntry(
                        item = existing.item.copy(
                            title = mergedTitle,
                            snippet = mergedSnippet,
                            trustTier = betterTier
                        ),
                        score = boosted,
                        enginesMatched = existing.enginesMatched + 1
                    )
                }
            }
        }

        val sorted = scored.values.sortedByDescending { it.score }
        if (profile.requiredHost != null) {
            return sorted.take(maxOf(desiredCount, RESULTS_PER_PAGE)).map { it.item }
        }

        // Enforce domain diversity (max 2 per host) first, then backfill if fewer than desiredCount
        val diversified = mutableListOf<RawSearchResult>()
        val overflow = mutableListOf<RawSearchResult>()
        val domainCounts = mutableMapOf<String, Int>()
        for (entry in sorted) {
            val host = extractNormalizedHost(entry.item.url)
            val count = domainCounts[host] ?: 0
            if (count < 2) {
                diversified.add(entry.item)
                domainCounts[host] = count + 1
            } else {
                overflow.add(entry.item)
            }
        }
        val targetTotal = maxOf(desiredCount, RESULTS_PER_PAGE)
        for (extra in overflow) {
            if (diversified.size >= targetTotal) break
            diversified.add(extra)
        }
        return diversified.take(targetTotal)
    }

    private fun resolveWikiLang(isArabic: Boolean, preferredLangCode: String): String {
        if (isArabic) return "ar"
        return when (preferredLangCode.lowercase()) {
            "ar", "en", "fr", "de", "it", "es", "nl", "tr", "pt", "ru", "id", "zh", "ja", "hi", "ur" -> preferredLangCode.lowercase()
            else -> "en"
        }
    }

    private fun buildAcademicQuery(rawQuery: String, profile: QueryProfile): String {
        val cleaned = SITE_OP_REGEX.replace(rawQuery, " ")
            .replace("\"", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length < 3) return ""
        return cleaned.take(120)
    }

    private data class ScoredEntry(
        val item: RawSearchResult,
        val score: Int,
        val enginesMatched: Int
    )

    private fun analyzeQuery(rawQuery: String): QueryProfile {
        val siteMatch = SITE_OP_REGEX.find(rawQuery)
        val requiredHost = siteMatch?.groupValues?.get(1)
            ?.substringBefore('/')
            ?.lowercase()
            ?.removePrefix("www.")
            ?.takeIf { it.contains('.') }

        val withoutOps = SITE_OP_REGEX.replace(rawQuery, " ")
            .replace("\"", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val isArabic = ARABIC_CHAR_REGEX.containsMatchIn(withoutOps)

        val normalizedTokens = TOKEN_SPLIT_REGEX.split(withoutOps)
            .map { normalizeToken(it) }
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .distinct()

        val keywords = if (normalizedTokens.isNotEmpty()) {
            normalizedTokens
        } else {
            TOKEN_SPLIT_REGEX.split(withoutOps)
                .map { normalizeToken(it) }
                .filter { it.length >= 2 }
                .distinct()
        }

        val normPhrase = if (keywords.size >= 2) {
            normalizeTextForMatch(withoutOps).replace(Regex("\\s+"), " ").trim()
        } else ""

        val newsIntent = TOKEN_SPLIT_REGEX.split(withoutOps)
            .any { normalizeTextForMatch(it) in NEWS_INTENT_WORDS }

        return QueryProfile(
            requiredHost = requiredHost,
            normalizedPhrase = normPhrase,
            keywords = keywords,
            isArabic = isArabic,
            isNewsIntent = newsIntent
        )
    }

    private fun normalizeToken(raw: String): String {
        var clean = normalizeTextForMatch(raw).trim()
        if (clean.isEmpty()) return ""
        // Strip Arabic proclitic + definite article prefixes progressively
        if (clean.length >= 5 && (clean.startsWith("وال") || clean.startsWith("فال") ||
                clean.startsWith("بال") || clean.startsWith("كال"))
        ) {
            clean = clean.substring(3)
        } else if (clean.length >= 5 && clean.startsWith("لل")) {
            clean = clean.substring(2)
        } else if (clean.length >= 4 && clean.startsWith("ال")) {
            clean = clean.substring(2)
        } else if (clean.length >= 4 && (clean[0] == 'و' || clean[0] == 'ف' || clean[0] == 'ب' || clean[0] == 'ل' || clean[0] == 'ك') &&
            ARABIC_CHAR_REGEX.containsMatchIn(clean)
        ) {
            // Keep both possibilities via tokenVariants when matching text; here only strip if length >= 5
            if (clean.length >= 5) {
                clean = clean.substring(1)
            }
        }
        return clean
    }

    private fun normalizeTextForMatch(raw: String): String = raw.lowercase()
        .replace(ARABIC_DIACRITICS_REGEX, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')
        .replace('ؤ', 'و')
        .replace('ئ', 'ي')

    /**
     * Generates normalized surface + Arabic stem variants of a word token from a title/snippet
     * so morphological prefixes (ال، وال، لل، بال، كال، فال، و، ب، ل) match cleanly without false substrings.
     */
    private fun extractWordTokens(normalizedText: String): List<String> {
        if (normalizedText.isBlank()) return emptyList()
        val variants = mutableListOf<String>()
        TOKEN_SPLIT_REGEX.split(normalizedText).forEach { raw ->
            if (raw.length < 2) return@forEach
            variants.add(raw)
            if (ARABIC_CHAR_REGEX.containsMatchIn(raw)) {
                if (raw.length >= 4 && raw.startsWith("ال")) {
                    variants.add(raw.substring(2))
                }
                if (raw.length >= 5 && (raw.startsWith("وال") || raw.startsWith("فال") || raw.startsWith("بال") || raw.startsWith("كال"))) {
                    variants.add(raw.substring(3))
                }
                if (raw.length >= 4 && raw.startsWith("لل")) {
                    variants.add(raw.substring(2))
                }
                if (raw.length >= 4 && (raw[0] == 'و' || raw[0] == 'ف' || raw[0] == 'ب' || raw[0] == 'ل' || raw[0] == 'ك')) {
                    variants.add(raw.substring(1))
                }
            } else {
                // Lightweight English plural / -ing / -ed stem alignment when len >= 5
                if (raw.length >= 5 && raw.endsWith("s") && !raw.endsWith("ss")) {
                    variants.add(raw.dropLast(1))
                }
                if (raw.length >= 6 && raw.endsWith("es")) {
                    variants.add(raw.dropLast(2))
                }
                if (raw.length >= 6 && raw.endsWith("ing")) {
                    variants.add(raw.dropLast(3))
                }
            }
        }
        return variants
    }

    private fun tokenListContainsKeyword(tokens: List<String>, kw: String): Boolean {
        if (tokens.isEmpty() || kw.isEmpty()) return false
        for (tok in tokens) {
            if (tok == kw) return true
            if (kw.length >= 4 && tok.length >= 4) {
                if (tok.startsWith(kw) || kw.startsWith(tok)) return true
            }
        }
        return false
    }

    private fun scoreRelevance(profile: QueryProfile, item: RawSearchResult): Int {
        if (profile.keywords.isEmpty()) return 1
        val titleNorm = normalizeTextForMatch(item.title)
        val snippetNorm = normalizeTextForMatch(item.snippet)
        val urlNorm = normalizeTextForMatch(item.url)

        val titleTokens = extractWordTokens(titleNorm)
        val snippetTokens = extractWordTokens(snippetNorm)
        val urlTokens = extractWordTokens(urlNorm)

        var score = 0
        var matchedKeywords = 0
        var titleKeywordHits = 0
        var contentKeywordHits = 0

        for (kw in profile.keywords) {
            val inTitle = tokenListContainsKeyword(titleTokens, kw)
            val inSnippet = tokenListContainsKeyword(snippetTokens, kw)
            val inUrl = tokenListContainsKeyword(urlTokens, kw)

            if (inTitle) {
                score += 6
                titleKeywordHits++
            }
            if (inSnippet) {
                score += 3
            }
            if (inUrl) {
                score += 1
            }
            if (inTitle || inSnippet) {
                contentKeywordHits++
            }
            if (inTitle || inSnippet || inUrl) {
                matchedKeywords++
            }
        }

        val hasTitlePhrase = profile.normalizedPhrase.length >= 5 && titleNorm.contains(profile.normalizedPhrase)
        val hasSnippetPhrase = profile.normalizedPhrase.length >= 5 && snippetNorm.contains(profile.normalizedPhrase)
        if (hasTitlePhrase) score += 18
        if (hasSnippetPhrase) score += 9

        // For standard web search, reject matches that only match in URL or miss too many query terms
        if (profile.requiredHost == null) {
            if (contentKeywordHits == 0 && !hasTitlePhrase && !hasSnippetPhrase) return 0
            val kwCount = profile.keywords.size
            if (kwCount == 2 && !hasTitlePhrase && !hasSnippetPhrase) {
                if (matchedKeywords < 2 && titleKeywordHits == 0) return 0
            } else if (kwCount >= 3 && !hasTitlePhrase && !hasSnippetPhrase) {
                val minRequired = maxOf(2, (kwCount + 1) / 2)
                if (matchedKeywords < minRequired) return 0
            }
        } else {
            // Social site: search still requires at least 1 meaningful keyword hit
            if (matchedKeywords == 0) return 0
        }

        // Strong coverage bonus when all query keywords appear
        if (matchedKeywords == profile.keywords.size && profile.keywords.size > 1) {
            score += 8
        }
        // Slight quality bonus for results that have an informative snippet
        if (item.snippet.length >= 40) {
            score += 2
        }
        return score
    }

    private fun isBlockedBotOrErrorPage(title: String, snippet: String): Boolean {
        val t = title.lowercase()
        val s = snippet.lowercase()
        if (BLOCKED_BOT_TITLES.any { t.contains(it) }) return true
        if (s.contains("please enable cookies") || s.contains("enable javascript and cookies to continue")) return true
        return false
    }

    private fun isSpamOrAdUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("bing.com/aclick") ||
            lower.contains("duckduckgo.com/y.js") ||
            lower.contains("tiktok.com/shop") ||
            lower.contains("doubleclick.net") ||
            lower.contains("googleadservices.com")
    }

    private fun cleanResultUrl(rawUrl: String): String {
        val noHash = rawUrl.substringBefore('#').trim()
        // Strip common tracking params while keeping content query params intact
        return runCatching {
            val uri = URI(noHash)
            val query = uri.rawQuery ?: return noHash
            val kept = query.split('&').filterNot { param ->
                val key = param.substringBefore('=').lowercase()
                key.startsWith("utm_") || key == "fbclid" || key == "gclid" || key == "msclkid" || key == "mc_cid" || key == "mc_eid"
            }
            if (kept.size == query.split('&').size) {
                noHash
            } else {
                val newQuery = kept.joinToString("&").takeIf { it.isNotBlank() }
                buildString {
                    append(uri.scheme)
                    append("://")
                    append(uri.rawAuthority ?: return noHash)
                    append(uri.rawPath ?: "")
                    if (newQuery != null) {
                        append('?')
                        append(newQuery)
                    }
                }
            }
        }.getOrDefault(noHash)
    }

    private fun canonicalUrlKey(url: String): String {
        val host = extractNormalizedHost(url)
        val afterHost = runCatching {
            val u = URI(url)
            val p = (u.rawPath ?: "").trimEnd('/')
            val q = u.rawQuery?.let { "?$it" }.orEmpty()
            "$p$q"
        }.getOrDefault(url)
        return "$host$afterHost".lowercase()
    }

    private fun extractNormalizedHost(url: String): String =
        runCatching { URI(url).host?.lowercase().orEmpty().removePrefix("www.") }.getOrDefault("")

    private fun matchesRequiredHost(url: String, requiredHost: String): Boolean {
        val host = extractNormalizedHost(url)
        if (host.isBlank()) return false
        if (host == requiredHost || host.endsWith(".$requiredHost")) return true
        if ((requiredHost == "x.com" || requiredHost == "twitter.com") &&
            (host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com"))
        ) {
            return true
        }
        if (requiredHost == "facebook.com" && (host == "fb.watch" || host == "m.facebook.com")) {
            return true
        }
        return false
    }

    // --- Engine Parsers (public/internal friendly for unit tests) ---

    internal fun parseDuckDuckGoHtml(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        if (html.contains("anomaly-modal", true) || html.contains("Unfortunately, bots use DuckDuckGo", true)) {
            return emptyList()
        }
        val matches = DDG_HTML_A_REGEX.findAll(html).toList()
        if (matches.isEmpty()) return emptyList()

        val out = mutableListOf<RawSearchResult>()
        matches.forEachIndexed { idx, m ->
            val rawHref = m.groupValues[1]
            val rawTitle = m.groupValues[2]
            val targetUrl = unwrapRedirectUrl(rawHref)
            val title = stripTags(rawTitle)
            if (!targetUrl.startsWith("http", true) || title.isBlank()) return@forEachIndexed

            val windowStart = m.range.last + 1
            val nextStart = matches.getOrNull(idx + 1)?.range?.first ?: html.length
            val windowEnd = minOf(nextStart, windowStart + 2200)
            val window = if (windowStart < windowEnd) html.substring(windowStart, windowEnd) else ""
            val snippet = DDG_SNIPPET_REGEX.find(window)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            out.add(RawSearchResult(targetUrl, title, snippet))
        }
        return out
    }

    internal fun parseDuckDuckGoLite(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        if (html.contains("anomaly-modal", true) || html.contains("Unfortunately, bots use DuckDuckGo", true)) {
            return emptyList()
        }
        val matches = DDG_LITE_A_REGEX.findAll(html).toList()
        if (matches.isEmpty()) return emptyList()

        val out = mutableListOf<RawSearchResult>()
        matches.forEachIndexed { idx, m ->
            val targetUrl = unwrapRedirectUrl(m.groupValues[1])
            val title = stripTags(m.groupValues[2])
            if (!targetUrl.startsWith("http", true) || title.isBlank()) return@forEachIndexed

            val windowStart = m.range.last + 1
            val nextStart = matches.getOrNull(idx + 1)?.range?.first ?: html.length
            val windowEnd = minOf(nextStart, windowStart + 1800)
            val window = if (windowStart < windowEnd) html.substring(windowStart, windowEnd) else ""
            val snippet = DDG_SNIPPET_REGEX.find(window)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            out.add(RawSearchResult(targetUrl, title, snippet))
        }
        return out
    }

    internal fun parseBingHtml(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        val blocks = BING_ALGO_SPLIT_REGEX.split(html)
        val out = mutableListOf<RawSearchResult>()
        for (block in blocks) {
            if (!block.contains("b_algo", ignoreCase = true)) continue
            val chunk = block.take(9000)
            val linkMatch = BING_H2_LINK_REGEX.find(chunk) ?: continue
            val rawHref = linkMatch.groupValues[1]
            if (rawHref.contains("bing.com/aclick", ignoreCase = true)) continue
            val targetUrl = unwrapRedirectUrl(rawHref)
            val title = stripTags(linkMatch.groupValues[2])
            val snippetMatch = BING_CAPTION_P_REGEX.find(chunk) ?: BING_SNIPPET_P_REGEX.find(chunk)
            val snippet = snippetMatch?.let { m ->
                stripTags(m.groupValues.drop(1).firstOrNull { it.isNotBlank() }.orEmpty())
            }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank()) {
                out.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        return out
    }

    internal fun parseYahooHtml(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        val blocks = YAHOO_ALGO_SPLIT_REGEX.split(html)
        val out = mutableListOf<RawSearchResult>()
        for (block in blocks) {
            if (!block.contains("algo", ignoreCase = true)) continue
            val chunk = block.take(8000)
            val linkMatch = YAHOO_TITLE_LINK_REGEX.find(chunk) ?: continue
            val rawHref = linkMatch.groupValues[1].ifBlank { linkMatch.groupValues[3] }
            val rawTitle = linkMatch.groupValues[2].ifBlank { linkMatch.groupValues[4] }
            val targetUrl = unwrapRedirectUrl(rawHref)
            val title = stripTags(rawTitle)
            val snippet = YAHOO_SNIPPET_REGEX.find(chunk)?.let { m ->
                stripTags(m.groupValues[1].ifBlank { m.groupValues[2] })
            }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank()) {
                out.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        return out
    }

    internal fun parseMojeekHtml(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        val out = mutableListOf<RawSearchResult>()
        MOJEEK_RESULT_REGEX.findAll(html).forEach { m ->
            val block = m.groupValues[1]
            val linkMatch = MOJEEK_LINK_REGEX.find(block) ?: return@forEach
            val targetUrl = unwrapRedirectUrl(linkMatch.groupValues[1])
            val title = stripTags(linkMatch.groupValues[2])
            val snippet = MOJEEK_SNIPPET_REGEX.find(block)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank()) {
                out.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        return out
    }

    // --- Engine Fetchers ---

    private fun searchBing(
        query: String,
        page: Int,
        isArabic: Boolean,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val first = (page - 1) * RESULTS_PER_PAGE + 1
        val langParams = if (isArabic) "&mkt=ar-XA&setlang=ar" else "&mkt=en-US&setlang=en"
        val url = "https://www.bing.com/search?q=${URLEncoder.encode(query, "UTF-8")}&first=$first&count=15$langParams"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseBingHtml(html)
    }

    private fun searchDuckDuckGoHtml(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val offset = (page - 1) * RESULTS_PER_PAGE
        val offsetParams = if (page > 1) "&s=$offset&dc=${offset + 1}" else ""
        val url = "https://html.duckduckgo.com/html/?q=${URLEncoder.encode(query, "UTF-8")}$offsetParams"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseDuckDuckGoHtml(html)
    }

    private fun searchDuckDuckGoLite(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val offset = (page - 1) * RESULTS_PER_PAGE
        val offsetParams = if (page > 1) "&s=$offset" else ""
        val url = "https://lite.duckduckgo.com/lite/?q=${URLEncoder.encode(query, "UTF-8")}$offsetParams"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseDuckDuckGoLite(html)
    }

    private fun searchYahoo(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val b = (page - 1) * RESULTS_PER_PAGE + 1
        val url = "https://search.yahoo.com/search?p=${URLEncoder.encode(query, "UTF-8")}&b=$b&pz=10&ei=UTF-8"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseYahooHtml(html)
    }

    private fun searchMojeek(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val s = (page - 1) * RESULTS_PER_PAGE + 1
        val sParam = if (page > 1) "&s=$s" else ""
        val url = "https://www.mojeek.com/search?q=${URLEncoder.encode(query, "UTF-8")}$sParam"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseMojeekHtml(html)
    }

    private fun searchGoogleNewsRss(
        query: String,
        page: Int,
        isArabic: Boolean,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val localeParams = if (isArabic) "hl=ar&gl=EG&ceid=EG:ar" else "hl=en&gl=US&ceid=US:en"
        val url = "https://news.google.com/rss/search?q=${URLEncoder.encode(query, "UTF-8")}&$localeParams"
        val xml = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        val items = parseRssItems(xml)
        val start = (page - 1) * RESULTS_PER_PAGE
        return if (start < items.size) items.subList(start, minOf(items.size, start + 15)) else emptyList()
    }

    private fun searchBingNewsRss(
        query: String,
        page: Int,
        isArabic: Boolean,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val first = (page - 1) * RESULTS_PER_PAGE + 1
        val setLang = if (isArabic) "&setlang=ar&mkt=ar-XA" else "&setlang=en"
        val url = "https://www.bing.com/news/search?q=${URLEncoder.encode(query, "UTF-8")}&format=rss&first=$first$setLang"
        val xml = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseRssItems(xml)
    }

    internal fun parseRssItems(xml: String): List<RawSearchResult> {
        val out = mutableListOf<RawSearchResult>()
        RSS_ITEM_REGEX.findAll(xml).forEach { m ->
            val block = m.groupValues[1]
            val titleRaw = RSS_TITLE_REGEX.find(block)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }.orEmpty()
            val linkRaw = RSS_LINK_REGEX.find(block)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }.orEmpty()
            val descRaw = RSS_DESC_REGEX.find(block)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }.orEmpty()
            val sourceMatch = RSS_SOURCE_REGEX.find(block)
            val sourceName = sourceMatch?.let { it.groupValues[2].ifBlank { it.groupValues[3] } }.orEmpty()
            val sourceUrl = sourceMatch?.groupValues?.get(1).orEmpty()
            val pubDate = RSS_PUBDATE_REGEX.find(block)?.groupValues?.get(1).orEmpty().take(16)

            val unwrappedLink = unwrapRedirectUrl(linkRaw)
            val title = stripTags(titleRaw)
            if (unwrappedLink.startsWith("http", true) && title.isNotBlank()) {
                val cleanedDesc = stripTags(descRaw)
                val snippet = buildString {
                    if (cleanedDesc.isNotBlank() && !cleanedDesc.equals(title, ignoreCase = true)) {
                        append(cleanedDesc)
                    } else if (sourceName.isNotBlank()) {
                        append(sourceName)
                    }
                    if (pubDate.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(pubDate)
                    }
                    if (sourceUrl.startsWith("http", true) && isEmpty()) {
                        append(sourceUrl)
                    }
                }
                out.add(RawSearchResult(unwrappedLink, title, snippet))
            }
        }
        return out
    }

    private fun searchWikipediaApi(
        query: String,
        page: Int,
        lang: String,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val cleanQ = query.trim()
        if (cleanQ.isBlank()) return emptyList()
        val offset = (page - 1) * RESULTS_PER_PAGE
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search" +
            "&srsearch=${URLEncoder.encode(cleanQ, "UTF-8")}&sroffset=$offset&srlimit=6&format=json&utf8=1"
        val jsonStr = runCatching { fetcher(url, mapOf("User-Agent" to WIKI_UA, "Accept" to "application/json")) }
            .getOrNull() ?: return emptyList()
        return parseWikipediaJson(jsonStr, lang)
    }

    internal fun parseWikipediaJson(jsonStr: String, lang: String): List<RawSearchResult> = runCatching {
        val arr = org.json.JSONObject(jsonStr)
            .optJSONObject("query")
            ?.optJSONArray("search") ?: return emptyList()
        val out = mutableListOf<RawSearchResult>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
            val wikiUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(' ', '_'), "UTF-8")}"
            val snippet = stripTags(obj.optString("snippet"))
            out.add(RawSearchResult(wikiUrl, "$title — Wikipedia", snippet, sourceEngine = "Wikipedia"))
        }
        out
    }.getOrDefault(emptyList())

    private fun searchBraveHtml(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val offset = (page - 1).coerceAtLeast(0)
        val offsetParam = if (offset > 0) "&offset=$offset" else ""
        val url = "https://search.brave.com/search?q=${URLEncoder.encode(query, "UTF-8")}$offsetParam&source=web"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        return parseBraveHtml(html)
    }

    internal fun parseBraveHtml(html: String): List<RawSearchResult> {
        if (html.isBlank()) return emptyList()
        val blocks = BRAVE_BLOCK_SPLIT_REGEX.split(html)
        val out = mutableListOf<RawSearchResult>()
        for (block in blocks) {
            if (!block.contains("snippet", ignoreCase = true)) continue
            val chunk = block.take(6500)
            val linkMatch = BRAVE_LINK_REGEX.find(chunk) ?: continue
            val targetUrl = unwrapRedirectUrl(linkMatch.groupValues[1])
            if (isSearchEngineHost(targetUrl)) continue
            val title = stripTags(linkMatch.groupValues[2])
            val snippet = BRAVE_DESC_REGEX.find(chunk)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.length >= 3) {
                out.add(RawSearchResult(targetUrl, title, snippet, sourceEngine = "Brave"))
            }
        }
        return out
    }

    private fun searchOpenAlex(
        query: String,
        page: Int,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val url = "https://api.openalex.org/works?search=${URLEncoder.encode(query, "UTF-8")}" +
            "&page=$page&per-page=7&select=id,title,doi,primary_location,publication_year,abstract_inverted_index,cited_by_count"
        val jsonStr = runCatching {
            fetcher(url, mapOf("User-Agent" to WIKI_UA, "Accept" to "application/json"))
        }.getOrNull() ?: return emptyList()
        return parseOpenAlexJson(jsonStr)
    }

    internal fun parseOpenAlexJson(jsonStr: String): List<RawSearchResult> = runCatching {
        val results = org.json.JSONObject(jsonStr).optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<RawSearchResult>()
        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val title = stripTags(obj.optString("title"))
            if (title.isBlank()) continue
            val primaryLoc = obj.optJSONObject("primary_location")
            val landingUrl = primaryLoc?.optString("landing_page_url").orEmpty().trim()
            val pdfUrl = primaryLoc?.optString("pdf_url").orEmpty().trim()
            val doiUrl = obj.optString("doi").trim()
            val targetUrl = listOf(landingUrl, pdfUrl, doiUrl)
                .firstOrNull { it.startsWith("http", ignoreCase = true) } ?: continue
            val year = obj.optInt("publication_year", 0)
            val cites = obj.optInt("cited_by_count", 0)
            val sourceName = primaryLoc?.optJSONObject("source")?.optString("display_name").orEmpty().trim()
            val abstractText = reconstructOpenAlexAbstract(obj.optJSONObject("abstract_inverted_index"))
            val snippet = buildString {
                if (sourceName.isNotBlank()) append(sourceName)
                if (year > 0) {
                    if (isNotEmpty()) append(" • ")
                    append(year)
                }
                if (cites > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("$cites citations")
                }
                if (abstractText.isNotBlank()) {
                    if (isNotEmpty()) append(" — ")
                    append(abstractText.take(220))
                }
            }
            out.add(RawSearchResult(targetUrl, title, snippet, sourceEngine = "OpenAlex"))
        }
        out
    }.getOrDefault(emptyList())

    private fun reconstructOpenAlexAbstract(inv: org.json.JSONObject?): String {
        if (inv == null) return ""
        val maxSlots = 70
        val positioned = mutableListOf<Pair<Int, String>>()
        val keys = inv.keys()
        while (keys.hasNext()) {
            val word = keys.next()
            val positions = inv.optJSONArray(word) ?: continue
            for (j in 0 until positions.length()) {
                val pos = positions.optInt(j, -1)
                if (pos in 0 until maxSlots) {
                    positioned.add(pos to word)
                }
            }
        }
        if (positioned.isEmpty()) return ""
        return positioned.sortedBy { it.first }.joinToString(" ") { it.second }
    }

    private fun searchCrossref(
        query: String,
        page: Int,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val offset = (page - 1) * 6
        val url = "https://api.crossref.org/works?query=${URLEncoder.encode(query, "UTF-8")}" +
            "&rows=6&offset=$offset&select=DOI,title,URL,container-title,abstract"
        val jsonStr = runCatching {
            fetcher(url, mapOf("User-Agent" to WIKI_UA, "Accept" to "application/json"))
        }.getOrNull() ?: return emptyList()
        return parseCrossrefJson(jsonStr)
    }

    internal fun parseCrossrefJson(jsonStr: String): List<RawSearchResult> = runCatching {
        val items = org.json.JSONObject(jsonStr)
            .optJSONObject("message")
            ?.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<RawSearchResult>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val titleArr = obj.optJSONArray("title")
            val title = stripTags(titleArr?.optString(0).orEmpty())
            if (title.isBlank()) continue
            val url = obj.optString("URL").trim().ifBlank {
                obj.optString("DOI").trim().takeIf { it.isNotBlank() }?.let { "https://doi.org/$it" }.orEmpty()
            }
            if (!url.startsWith("http", ignoreCase = true)) continue
            val journal = stripTags(obj.optJSONArray("container-title")?.optString(0).orEmpty())
            val rawAbs = stripTags(obj.optString("abstract"))
            val snippet = buildString {
                if (journal.isNotBlank()) append(journal)
                if (rawAbs.isNotBlank()) {
                    if (isNotEmpty()) append(" — ")
                    append(rawAbs.take(220))
                }
            }.ifBlank { "DOI Peer-Reviewed Publication" }
            out.add(RawSearchResult(url, title, snippet, sourceEngine = "Crossref"))
        }
        out
    }.getOrDefault(emptyList())

    private fun searchArxiv(
        query: String,
        page: Int,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val start = (page - 1) * 6
        val url = "https://export.arxiv.org/api/query?search_query=all:${URLEncoder.encode(query, "UTF-8")}&start=$start&max_results=6"
        val xml = runCatching {
            fetcher(url, mapOf("User-Agent" to WIKI_UA, "Accept" to "application/atom+xml"))
        }.getOrNull() ?: return emptyList()
        return parseArxivXml(xml)
    }

    internal fun parseArxivXml(xml: String): List<RawSearchResult> {
        if (xml.isBlank()) return emptyList()
        val out = mutableListOf<RawSearchResult>()
        ARXIV_ENTRY_REGEX.findAll(xml).forEach { m ->
            val block = m.groupValues[1]
            val title = stripTags(RSS_TITLE_REGEX.find(block)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }.orEmpty())
            val entryUrl = stripTags(ARXIV_ID_REGEX.find(block)?.groupValues?.get(1).orEmpty())
            val summary = stripTags(ARXIV_SUMMARY_REGEX.find(block)?.groupValues?.get(1).orEmpty()).take(240)
            if (entryUrl.startsWith("http", true) && title.isNotBlank()) {
                out.add(RawSearchResult(entryUrl, title, summary.ifBlank { "arXiv Research Preprint" }, sourceEngine = "arXiv"))
            }
        }
        return out
    }

    private fun isSearchEngineHost(url: String): Boolean {
        val host = extractNormalizedHost(url)
        if (host.isBlank()) return true
        return host == "duckduckgo.com" || host.endsWith(".duckduckgo.com") ||
            host == "bing.com" || host.endsWith(".bing.com") ||
            host == "r.search.yahoo.com" || host == "search.yahoo.com" ||
            host == "search.brave.com" || host == "mojeek.com" ||
            host == "go.microsoft.com"
    }

    fun stripTags(raw: String): String = decodeHtmlEntities(
        raw.replace(Regex("<[^>]+>"), " ")
    ).replace(Regex("\\s+"), " ").trim()

    fun decodeHtmlEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&hellip;", "…")
        .replace("&raquo;", "»")
        .replace("&laquo;", "«")
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }
        .replace(Regex("&#(\\d+);")) { m ->
            val cp = m.groupValues[1].toIntOrNull()
            if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }
}

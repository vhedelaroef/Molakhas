package com.example.data.web

import android.util.Base64
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

data class RawSearchResult(
    val url: String,
    val title: String,
    val snippet: String
)

/**
 * Shared multi-engine search parser, relevance scorer, and redirect-URL unwrapper.
 * Combines DuckDuckGo HTML/Lite, Bing Web (with strict relevance/site filtering),
 * Google News RSS, Bing News RSS, and Wikipedia Search API with Google-style pagination.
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
        "the", "and", "for", "with", "from", "this", "that", "what", "how", "why", "who",
        "are", "was", "were", "has", "have", "had", "not", "but", "can", "will", "into",
        "about", "over", "under", "more", "most", "some", "any", "all", "new", "video",
        "reel", "reels", "status", "post", "posts", "tiktok", "instagram", "facebook",
        "twitter", "youtube", "com", "www",
        // Arabic
        "في", "من", "على", "إلى", "الى", "عن", "مع", "هذا", "هذه", "ذلك", "تلك",
        "التي", "الذي", "الذين", "اللذين", "هو", "هي", "هم", "هن", "كان", "كانت",
        "أن", "ان", "إن", "لا", "ما", "لم", "لن", "قد", "كل", "بعض", "بين", "حول",
        "فيديو", "ريلز", "بوست", "منشور", "او", "أو", "ثم", "حتى", "إذا", "اذا"
    )

    // DuckDuckGo HTML/Lite regexes
    private val DDG_HTML_BLOCK_REGEX = Regex(
        """<div[^>]*class=["'][^"']*result__body[^"']*["'][^>]*>(.*?)</div>\s*</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_RESULT_LINK_REGEX = Regex(
        """<a[^>]*class=["'][^"']*result__a[^"']*["'][^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_RESULT_LINK_REV_REGEX = Regex(
        """<a[^>]*href=["']([^"']+)["'][^>]*class=["'][^"']*result__a[^"']*["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_LITE_LINK_REGEX = Regex(
        """<a[^>]*class=["'][^"']*result-link[^"']*["'][^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_LITE_LINK_REV_REGEX = Regex(
        """<a[^>]*href=["']([^"']+)["'][^>]*class=["'][^"']*result-link[^"']*["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val DDG_SNIPPET_REGEX = Regex(
        """<(?:a|td|div)[^>]*class=["'][^"']*result[-_]snippet[^"']*["'][^>]*>(.*?)</(?:a|td|div)>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Bing HTML regexes
    private val BING_ALGO_REGEX = Regex(
        """<li[^>]*class=["'][^"']*b_algo[^"']*["'][^>]*>(.*?)</li>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BING_H2_LINK_REGEX = Regex(
        """<h2[^>]*>.*?<a[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BING_SNIPPET_REGEX = Regex(
        """<p[^>]*>(.*?)</p>""",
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

    // Wikipedia API JSON regex-free light parser via org.json
    private data class QueryProfile(
        val requiredHost: String?,
        val keywords: List<String>,
        val isArabic: Boolean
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
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase().orEmpty()
        (scheme == "http" || scheme == "https") &&
            host.isNotBlank() &&
            host != "localhost" &&
            !host.startsWith("127.") &&
            !host.startsWith("10.") &&
            !host.startsWith("192.168.") &&
            !host.startsWith("169.254.")
    }.getOrDefault(false)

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
                val padded = buildString {
                    append(rawToken.replace('-', '+').replace('_', '/'))
                    val rem = length % 4
                    if (rem != 0) repeat(4 - rem) { append('=') }
                }
                val decoded = runCatching {
                    String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
                }.getOrNull()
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
     * Queries multiple resilient engines for the given 1-based page and keeps ONLY
     * results that actually match the user's query (and `site:` host when requested).
     */
    fun searchPage(
        query: String,
        page: Int,
        acceptLang: String = "ar,en-US;q=0.9,en;q=0.8",
        desiredCount: Int = 14,
        fetcher: (url: String, headers: Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val safePage = page.coerceAtLeast(1)
        val profile = analyzeQuery(query)
        val commonHeaders = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to if (profile.isArabic) "ar,en-US;q=0.8,en;q=0.6" else acceptLang
        )

        val scored = linkedMapOf<String, Pair<RawSearchResult, Int>>()
        var rankIndex = 0

        fun appendRelevant(items: List<RawSearchResult>, allowNonMatchingSiteHost: Boolean = false) {
            for (item in items) {
                val normUrl = item.url.substringBefore('#').trim()
                if (!isSafePublicUrl(normUrl)) continue
                if (isSearchEngineHost(normUrl)) continue
                if (!allowNonMatchingSiteHost && profile.requiredHost != null && !matchesRequiredHost(normUrl, profile.requiredHost)) {
                    continue
                }
                val relevance = scoreRelevance(profile, item.copy(url = normUrl))
                // Drop completely off-topic spam (e.g., poisoned Bing bank/comic/TikTok Shop results)
                if (profile.keywords.isNotEmpty() && relevance <= 0) continue

                val key = normUrl.lowercase()
                val existing = scored[key]
                // Slight tie-breaker bonus for earlier engine hits
                val totalScore = relevance * 100 - (rankIndex++).coerceAtMost(80)
                if (existing == null || totalScore > existing.second) {
                    scored[key] = item.copy(url = normUrl) to totalScore
                }
            }
        }

        // 1) DuckDuckGo HTML — cleanest organic web + social `site:` results globally
        val ddgHeaders = commonHeaders + ("Referer" to "https://duckduckgo.com/")
        appendRelevant(searchDuckDuckGoHtml(query, safePage, ddgHeaders, fetcher))

        // 2) Bing Web HTML — accurate outside regional poisoning; strictly filtered here
        if (scored.size < desiredCount) {
            appendRelevant(searchBing(query, safePage, profile.isArabic, commonHeaders, fetcher))
        }

        // 3) Google News RSS — fast, reliable, zero-captcha Arabic & English results (and FB/X indexing)
        if (scored.size < desiredCount) {
            appendRelevant(searchGoogleNewsRss(query, safePage, profile.isArabic, commonHeaders, fetcher), allowNonMatchingSiteHost = false)
        }

        // 4) Wikipedia Search API — clean encyclopedic results for non-site: web queries
        if (profile.requiredHost == null && scored.size < desiredCount) {
            val wikiLang = if (profile.isArabic) "ar" else "en"
            appendRelevant(searchWikipediaApi(profile.keywords.joinToString(" ").ifBlank { query }, safePage, wikiLang, fetcher))
        }

        // 5) Bing News RSS — fresh relevant articles in Arabic & English
        if (profile.requiredHost == null && scored.size < desiredCount) {
            appendRelevant(searchBingNewsRss(query, safePage, profile.isArabic, commonHeaders, fetcher))
        }

        // 6) DuckDuckGo Lite fallback if still sparse
        if (scored.size < 4) {
            appendRelevant(searchDuckDuckGoLite(query, safePage, commonHeaders, fetcher))
        }

        return scored.values
            .sortedByDescending { it.second }
            .map { it.first }
    }

    private fun analyzeQuery(rawQuery: String): QueryProfile {
        val siteMatch = SITE_OP_REGEX.find(rawQuery)
        val requiredHost = siteMatch?.groupValues?.get(1)
            ?.substringBefore('/')
            ?.lowercase()
            ?.removePrefix("www.")
            ?.takeIf { it.contains('.') }

        val withoutOps = SITE_OP_REGEX.replace(rawQuery, " ")
        val isArabic = ARABIC_CHAR_REGEX.containsMatchIn(withoutOps)

        val rawTokens = TOKEN_SPLIT_REGEX.split(withoutOps)
            .map { normalizeToken(it) }
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .distinct()

        // If every token was a stop word, fall back to any non-empty token >= 2 chars
        val keywords = if (rawTokens.isNotEmpty()) {
            rawTokens
        } else {
            TOKEN_SPLIT_REGEX.split(withoutOps)
                .map { normalizeToken(it) }
                .filter { it.length >= 2 }
                .distinct()
        }
        return QueryProfile(requiredHost = requiredHost, keywords = keywords, isArabic = isArabic)
    }

    private fun normalizeToken(raw: String): String {
        val clean = raw.lowercase()
            .replace(ARABIC_DIACRITICS_REGEX, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .trim()
        // Strip Arabic definite article "ال" when matching roots
        return if (clean.length > 4 && clean.startsWith("ال")) clean.substring(2) else clean
    }

    private fun normalizeTextForMatch(raw: String): String {
        return raw.lowercase()
            .replace(ARABIC_DIACRITICS_REGEX, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
    }

    private fun scoreRelevance(profile: QueryProfile, item: RawSearchResult): Int {
        if (profile.keywords.isEmpty()) return 1
        val titleNorm = normalizeTextForMatch(item.title)
        val snippetNorm = normalizeTextForMatch(item.snippet)
        val urlNorm = normalizeTextForMatch(item.url)

        var score = 0
        var matchedCount = 0
        for (kw in profile.keywords) {
            var hit = false
            if (titleNorm.contains(kw)) {
                score += 4
                hit = true
            }
            if (snippetNorm.contains(kw)) {
                score += 2
                hit = true
            }
            if (urlNorm.contains(kw)) {
                score += 1
                hit = true
            }
            if (hit) matchedCount++
        }
        // Bonus when ALL query keywords match
        if (matchedCount == profile.keywords.size && profile.keywords.size > 1) {
            score += 6
        }
        // Slight penalty for bare spam domains unless explicitly searched
        if (score > 0 && item.url.contains("tiktok.com/shop", ignoreCase = true) && !profile.keywords.any { it.contains("shop") || it.contains("tiktok") }) {
            return 0
        }
        return score
    }

    private fun matchesRequiredHost(url: String, requiredHost: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("").removePrefix("www.")
        if (host.isBlank()) return false
        if (host == requiredHost || host.endsWith(".$requiredHost")) return true
        // Treat x.com and twitter.com as interchangeable, and fb.watch as facebook.com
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

    private fun searchBing(
        query: String,
        page: Int,
        isArabic: Boolean,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val first = (page - 1) * RESULTS_PER_PAGE + 1
        val langParams = if (isArabic) "&mkt=ar-XA&setlang=ar" else ""
        val url = "https://www.bing.com/search?q=${URLEncoder.encode(query, "UTF-8")}&first=$first&count=15$langParams"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RawSearchResult>()
        BING_ALGO_REGEX.findAll(html).forEach { block ->
            val inner = block.groupValues[1]
            val linkMatch = BING_H2_LINK_REGEX.find(inner) ?: return@forEach
            val targetUrl = unwrapRedirectUrl(linkMatch.groupValues[1])
            val title = stripTags(linkMatch.groupValues[2])
            val snippet = BING_SNIPPET_REGEX.find(inner)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank()) {
                out.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        return out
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

        val blockResults = mutableListOf<RawSearchResult>()
        DDG_HTML_BLOCK_REGEX.findAll(html).forEach { m ->
            val body = m.groupValues[1]
            val link = DDG_RESULT_LINK_REGEX.find(body) ?: DDG_RESULT_LINK_REV_REGEX.find(body) ?: return@forEach
            val targetUrl = unwrapRedirectUrl(link.groupValues[1])
            val title = stripTags(link.groupValues[2])
            val snippet = DDG_SNIPPET_REGEX.find(body)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank()) {
                blockResults.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        if (blockResults.isNotEmpty()) return blockResults

        val links = DDG_RESULT_LINK_REGEX.findAll(html).toList().ifEmpty {
            DDG_RESULT_LINK_REV_REGEX.findAll(html).toList()
        }
        val snippets = DDG_SNIPPET_REGEX.findAll(html).map { stripTags(it.groupValues[1]) }.toList()
        return links.mapIndexedNotNull { idx, m ->
            val targetUrl = unwrapRedirectUrl(m.groupValues[1])
            val title = stripTags(m.groupValues[2])
            if (!targetUrl.startsWith("http", true) || title.isBlank()) null
            else RawSearchResult(targetUrl, title, snippets.getOrNull(idx).orEmpty())
        }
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
        val links = DDG_LITE_LINK_REGEX.findAll(html).toList().ifEmpty {
            DDG_LITE_LINK_REV_REGEX.findAll(html).toList()
        }
        val snippets = DDG_SNIPPET_REGEX.findAll(html).map { stripTags(it.groupValues[1]) }.toList()
        return links.mapIndexedNotNull { idx, m ->
            val targetUrl = unwrapRedirectUrl(m.groupValues[1])
            val title = stripTags(m.groupValues[2])
            if (!targetUrl.startsWith("http", true) || title.isBlank()) null
            else RawSearchResult(targetUrl, title, snippets.getOrNull(idx).orEmpty())
        }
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

    private fun parseRssItems(xml: String): List<RawSearchResult> {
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
            "&srsearch=${URLEncoder.encode(cleanQ, "UTF-8")}&sroffset=$offset&srlimit=10&format=json&utf8=1"
        val jsonStr = runCatching { fetcher(url, mapOf("User-Agent" to WIKI_UA, "Accept" to "application/json")) }
            .getOrNull() ?: return emptyList()
        return runCatching {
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
                out.add(RawSearchResult(wikiUrl, "$title — Wikipedia", snippet))
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun isSearchEngineHost(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isBlank()) return true
        return host == "duckduckgo.com" || host.endsWith(".duckduckgo.com") ||
            host == "bing.com" || host.endsWith(".bing.com") ||
            host == "r.search.yahoo.com" || host == "search.yahoo.com" ||
            host == "search.brave.com" ||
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
        .replace(Regex("&#(\\d+);")) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
}

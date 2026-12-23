package com.example.data.web

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.model.SearchApiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Real-network multi-engine web search (Bing, DuckDuckGo, Yahoo, Brave) with Google-style pagination
 * and article text extraction for single or batch URLs.
 * Prefers semantic HTML extraction directly; falls back to public Jina Reader for JS-heavy pages.
 */
data class WebSearchPage(
    val results: List<WebPageItem>,
    val page: Int,
    val hasNextPage: Boolean
)

object WebService {

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private const val MAX_HTML_BYTES = 2_500_000
    private const val MAX_ARTICLE_CHARS = 120_000

    private val client = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val http1FallbackClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(3, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val searchClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    // Dedicated ultra-fast client for interactive AI chat search grounding
    private val fastSearchClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(3200, TimeUnit.MILLISECONDS)
        .callTimeout(3600, TimeUnit.MILLISECONDS)
        .build()

    private val chatPageClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(1800, TimeUnit.MILLISECONDS)
        .readTimeout(2400, TimeUnit.MILLISECONDS)
        .callTimeout(2800, TimeUnit.MILLISECONDS)
        .build()

    private data class CachedSearch(val page: WebSearchPage, val savedAtMs: Long)
    private val searchCacheLock = Any()
    private val searchCache = object : LinkedHashMap<String, CachedSearch>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedSearch>?): Boolean {
            return size > 40
        }
    }
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private const val SEARCH_CACHE_TTL_MS = 300_000L

    private val faviconCache = object : LruCache<String, Bitmap>(2 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val FULL_URL_REGEX = Regex("""https?://[^\s,;"'<>]+""", RegexOption.IGNORE_CASE)
    private val BARE_DOMAIN_REGEX = Regex("""^(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s]*)?$""", RegexOption.IGNORE_CASE)

    suspend fun search(
        query: String,
        page: Int = 1,
        preferredLangCode: String = "ar",
        strictVerifiedOnly: Boolean = false,
        fastMode: Boolean = false,
        searchApiProvider: SearchApiProvider = SearchApiProvider.AUTO_FREE,
        searchApiKey: String = ""
    ): WebSearchPage = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val safePage = page.coerceAtLeast(1)
        if (trimmed.isEmpty()) return@withContext WebSearchPage(emptyList(), safePage, false)

        val effectiveApiProvider = if (searchApiKey.isNotBlank()) searchApiProvider else SearchApiProvider.AUTO_FREE
        val cacheKey = "${trimmed.lowercase()}|$safePage|$preferredLangCode|$strictVerifiedOnly|$fastMode|${effectiveApiProvider.name}"
        val nowMs = System.currentTimeMillis()
        synchronized(searchCacheLock) {
            searchCache[cacheKey]?.let { hit ->
                if (nowMs - hit.savedAtMs < SEARCH_CACHE_TTL_MS && hit.page.results.isNotEmpty()) {
                    return@withContext hit.page
                }
            }
        }

        val out = mutableListOf<WebPageItem>()
        val seen = mutableSetOf<String>()

        fun addItem(item: WebPageItem) {
            val clean = item.url.substringBefore('#').trim()
            if (seen.add(clean.lowercase())) {
                out.add(item.copy(url = clean))
            }
        }

        // Prepend direct URL match on page 1 so pasting a site/article in search always works.
        if (safePage == 1) {
            SearchEngineHelper.detectDirectUrl(trimmed)?.let { directUrl ->
                val domain = extractDomain(directUrl)
                addItem(
                    WebPageItem(
                        id = directUrl.hashCode().toUInt().toString(16),
                        title = domain.ifBlank { directUrl },
                        url = directUrl,
                        domain = domain,
                        snippet = directUrl,
                        faviconUrl = if (domain.isNotBlank()) "https://www.google.com/s2/favicons?sz=64&domain=$domain" else "",
                        trustTier = SourceTrustClassifier.classify(directUrl, "Direct"),
                        sourceEngine = "Direct"
                    )
                )
            }
        }

        val apiResults = if (effectiveApiProvider != SearchApiProvider.AUTO_FREE) {
            searchViaExternalApi(
                provider = effectiveApiProvider,
                apiKey = searchApiKey.trim(),
                query = trimmed,
                page = safePage,
                langCode = preferredLangCode,
                count = if (fastMode) 8 else 12
            )
        } else {
            emptyList()
        }

        val raw = if (apiResults.isNotEmpty()) {
            val filtered = if (strictVerifiedOnly) apiResults.filter { it.trustTier.isVerified } else apiResults
            filtered.ifEmpty { apiResults }
        } else {
            SearchEngineHelper.searchPage(
                query = trimmed,
                page = safePage,
                desiredCount = if (fastMode) 8 else 14,
                preferredLangCode = preferredLangCode,
                strictVerifiedOnly = strictVerifiedOnly,
                fastMode = fastMode,
                fetcher = { url, headers ->
                    runCatching { fetchSearchText(url, headers, fastMode = fastMode) }.getOrNull()
                }
            )
        }

        raw.forEach { res ->
            val domain = extractDomain(res.url)
            addItem(
                WebPageItem(
                    id = res.url.hashCode().toUInt().toString(16),
                    title = res.title.ifBlank { domain },
                    url = res.url,
                    domain = domain,
                    snippet = res.snippet,
                    faviconUrl = if (domain.isNotBlank()) "https://www.google.com/s2/favicons?sz=64&domain=$domain" else "",
                    trustTier = res.trustTier,
                    sourceEngine = res.sourceEngine
                )
            )
        }

        val pageItems = out.take(SearchEngineHelper.RESULTS_PER_PAGE)
        val hasNext = out.size > SearchEngineHelper.RESULTS_PER_PAGE || raw.size >= 7
        val resultPage = WebSearchPage(
            results = pageItems,
            page = safePage,
            hasNextPage = hasNext
        )
        if (resultPage.results.isNotEmpty()) {
            synchronized(searchCacheLock) {
                searchCache[cacheKey] = CachedSearch(resultPage, System.currentTimeMillis())
            }
        }
        resultPage
    }

    fun extractUrlsFromText(rawText: String): List<WebPageItem> {
        val urls = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        // Grab explicit http/https URLs first
        FULL_URL_REGEX.findAll(rawText).forEach { m ->
            val u = m.value.trimEnd('.', ')', ']', '،', ';')
            if (isSafePublicUrl(u) && seen.add(u)) {
                urls.add(u)
            }
        }

        // Also handle bare domains like "wikipedia.org/wiki/AI" on their own line/token
        rawText.split(Regex("""[\s,]+""")).forEach { token ->
            val cleaned = token.trim().trimEnd('.', ')', ']', '،')
            if (!cleaned.startsWith("http", true) && BARE_DOMAIN_REGEX.matches(cleaned)) {
                val u = "https://$cleaned"
                if (isSafePublicUrl(u) && seen.add(u)) {
                    urls.add(u)
                }
            }
        }

        return urls.map { u ->
            val domain = extractDomain(u)
            WebPageItem(
                id = u.hashCode().toUInt().toString(16),
                title = domain.ifBlank { u.take(45) },
                url = u,
                domain = domain,
                faviconUrl = if (domain.isNotBlank()) "https://www.google.com/s2/favicons?sz=64&domain=$domain" else "",
                trustTier = SourceTrustClassifier.classify(u)
            )
        }
    }

    suspend fun fetchWebPageContent(
        item: WebPageItem,
        allowReaderFallback: Boolean = true,
        fastMode: Boolean = false
    ): FetchedWebPageContent = withContext(Dispatchers.IO) {
        if (!isSafePublicUrl(item.url)) {
            return@withContext FetchedWebPageContent(item, "", 0, note = "Unsupported URL scheme.")
        }

        var pageTitle = item.title
        var description = ""
        var bodyText = ""
        var usedReaderFallback = false

        val (finalUrl, html) = runCatching { fetchTextAndFinalUrl(item.url, fastMode = fastMode) }
            .getOrDefault(item.url to null)

        if (!html.isNullOrBlank()) {
            val ogTitle = extractMetaTag(html, "og:title").orEmpty()
            val htmlTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)?.let { decodeHtmlEntities(it.replace(Regex("<[^>]+>"), "")).trim() }.orEmpty()
            pageTitle = ogTitle.ifBlank { htmlTitle }.ifBlank { pageTitle }
            description = extractMetaTag(html, "og:description").orEmpty()
                .ifBlank { extractMetaTag(html, "description").orEmpty() }
            bodyText = extractReadableText(html)
        }

        val directWords = countWords(bodyText)

        // Fallback to Jina public markdown reader for JS-heavy SPAs or blocked HTML (< 80 words)
        if (allowReaderFallback && directWords < 80 && isSafePublicUrl(finalUrl)) {
            val readerText = runCatching {
                fetchText(
                    "https://r.jina.ai/$finalUrl",
                    mapOf("Accept" to "text/plain", "X-Return-Format" to "text")
                )
            }.getOrNull()
            if (!readerText.isNullOrBlank() && countWords(readerText) > directWords) {
                bodyText = readerText.trim().take(MAX_ARTICLE_CHARS)
                usedReaderFallback = true
                // Extract title if Jina included "Title: ..."
                val jinaTitle = Regex("""^Title:\s*(.+)$""", RegexOption.MULTILINE).find(bodyText)?.groupValues?.get(1)?.trim()
                if (!jinaTitle.isNullOrBlank() && (pageTitle == item.domain || pageTitle.isBlank())) {
                    pageTitle = jinaTitle
                }
            }
        }

        val finalDomain = extractDomain(finalUrl).ifBlank { item.domain }
        val updatedItem = item.copy(
            title = pageTitle.take(120),
            url = finalUrl,
            domain = finalDomain,
            snippet = item.snippet.ifBlank { description.take(220) }
        )

        val sb = StringBuilder()
        sb.appendLine("Source Website: $finalDomain")
        sb.appendLine("Title: ${updatedItem.title}")
        sb.appendLine("URL: $finalUrl")
        if (description.isNotBlank()) {
            sb.appendLine("Summary Meta: $description")
        }
        if (bodyText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(bodyText.take(MAX_ARTICLE_CHARS))
        }

        val finalText = if (bodyText.isNotBlank() || description.isNotBlank()) sb.toString().trim() else ""
        val wc = countWords(finalText)
        FetchedWebPageContent(
            item = updatedItem,
            extractedText = finalText,
            wordCount = wc,
            usedReaderFallback = usedReaderFallback,
            note = if (finalText.isBlank()) "Page returned no readable text (login/paywall/bot protection)." else ""
        )
    }

    suspend fun loadFavicon(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank() || !url.startsWith("http")) return@withContext null
        faviconCache.get(url)?.let { return@withContext it }
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", DESKTOP_UA).build()
            executeWithFallback(req) { resp ->
                if (!resp.isSuccessful) return@executeWithFallback null
                val bytes = resp.body?.bytes() ?: return@executeWithFallback null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) faviconCache.put(url, bmp)
                bmp
            }
        }.getOrNull()
    }

    private fun extractReadableText(rawHtml: String): String {
        // Prefer <article> or <main> container if substantial
        val articleMatch = Regex("""<article\b[^>]*>(.*?)</article>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawHtml)?.groupValues?.get(1)
        val mainMatch = Regex("""<main\b[^>]*>(.*?)</main>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawHtml)?.groupValues?.get(1)

        val primaryRegion = when {
            articleMatch != null && articleMatch.length > 600 -> articleMatch
            mainMatch != null && mainMatch.length > 600 -> mainMatch
            else -> rawHtml
        }

        var cleaned = primaryRegion
            .replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("""<(script|style|noscript|svg|canvas|iframe|nav|footer|aside|form|button)\b[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "\n")
            .replace(Regex("""<head\b[^>]*>.*?</head>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")

        // Insert line breaks around block tags for readability
        cleaned = cleaned
            .replace(Regex("""</?(?:p|div|section|br|hr|li|ul|ol|tr|h[1-6]|blockquote|pre)\b[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), " ")

        val decoded = decodeHtmlEntities(cleaned)
        val seenLines = HashSet<String>()
        val resultLines = mutableListOf<String>()

        decoded.lineSequence().forEach { line ->
            val trimmed = line.replace(Regex("""[ \t\u00A0]+"""), " ").trim()
            if (trimmed.length >= 25 || (trimmed.length >= 6 && trimmed.endsWith(":"))) {
                // Avoid repeating identical nav/cookie boilerplate
                val norm = trimmed.lowercase()
                if (seenLines.add(norm)) {
                    resultLines.add(trimmed)
                }
            }
        }
        return resultLines.joinToString("\n").take(MAX_ARTICLE_CHARS)
    }

    private fun extractMetaTag(html: String, name: String): String? {
        val escaped = Regex.escape(name)
        val r1 = Regex("""<meta[^>]+(?:property|name)=["']$escaped["'][^>]+content=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        val r2 = Regex("""<meta[^>]+content=["']([^"']*)["'][^>]+(?:property|name)=["']$escaped["']""", RegexOption.IGNORE_CASE)
        val raw = r1.find(html)?.groupValues?.get(1) ?: r2.find(html)?.groupValues?.get(1) ?: return null
        return decodeHtmlEntities(raw).trim()
    }

    private fun extractDomain(url: String): String = runCatching {
        URI(url).host.orEmpty().removePrefix("www.")
    }.getOrDefault("")

    private fun isSafePublicUrl(url: String): Boolean = SearchEngineHelper.isSafePublicUrl(url)

    private fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    private fun decodeHtmlEntities(s: String): String = s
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

    private fun fetchText(url: String, extraHeaders: Map<String, String> = emptyMap()): String? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        return executeWithFallback(builder.build()) { resp ->
            if (!resp.isSuccessful) return@executeWithFallback null
            val bytes = readLimited(resp, MAX_HTML_BYTES)
            bytes.toString(Charsets.UTF_8)
        }
    }

    private fun fetchSearchText(
        url: String,
        extraHeaders: Map<String, String> = emptyMap(),
        fastMode: Boolean = false
    ): String? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Upgrade-Insecure-Requests", "1")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        val req = builder.build()
        val chosenClient = if (fastMode) fastSearchClient else searchClient
        return try {
            chosenClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val limit = if (fastMode) 500_000 else MAX_HTML_BYTES
                readLimited(resp, limit).toString(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            // Never stall fast AI chat searches on a 30s HTTP/1.1 retry
            if (!fastMode && (e is SSLException || e is ProtocolException || e is EOFException)) {
                runCatching {
                    searchClient.newBuilder()
                        .protocols(listOf(Protocol.HTTP_1_1))
                        .build()
                        .newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use null
                            readLimited(resp, MAX_HTML_BYTES).toString(Charsets.UTF_8)
                        }
                }.getOrNull()
            } else {
                null
            }
        }
    }

    private fun fetchTextAndFinalUrl(url: String, fastMode: Boolean = false): Pair<String, String?> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .build()
        if (fastMode) {
            return runCatching {
                chatPageClient.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    if (!resp.isSuccessful) {
                        finalUrl to null
                    } else {
                        val bytes = readLimited(resp, 450_000)
                        finalUrl to bytes.toString(Charsets.UTF_8)
                    }
                }
            }.getOrDefault(url to null)
        }
        return executeWithFallback(req) { resp ->
            val finalUrl = resp.request.url.toString()
            if (!resp.isSuccessful) {
                finalUrl to null
            } else {
                val bytes = readLimited(resp, MAX_HTML_BYTES)
                finalUrl to bytes.toString(Charsets.UTF_8)
            }
        }
    }

    private fun readLimited(resp: okhttp3.Response, maxBytes: Int): ByteArray {
        val stream = resp.body?.byteStream() ?: return ByteArray(0)
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val n = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    /**
     * Queries a user-configured Search API (Serper/Brave/Tavily) for fast, high-accuracy web and social URLs.
     * Falls back silently to emptyList() so callers seamlessly degrade to parallel multi-engine search.
     */
    internal fun searchViaExternalApi(
        provider: SearchApiProvider,
        apiKey: String,
        query: String,
        page: Int,
        langCode: String,
        count: Int = 10
    ): List<RawSearchResult> {
        if (apiKey.isBlank() || provider == SearchApiProvider.AUTO_FREE) return emptyList()
        return runCatching {
            when (provider) {
                SearchApiProvider.AUTO_FREE -> emptyList()
                SearchApiProvider.SERPER -> {
                    val bodyJson = JSONObject()
                        .put("q", query)
                        .put("num", count.coerceIn(5, 20))
                        .put("page", page.coerceAtLeast(1))
                        .apply {
                            if (langCode.length == 2) put("hl", langCode)
                        }
                    val req = Request.Builder()
                        .url("https://google.serper.dev/search")
                        .addHeader("X-API-KEY", apiKey)
                        .addHeader("Content-Type", "application/json")
                        .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                        .build()
                    searchClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching emptyList()
                        val root = JSONObject(resp.body?.string().orEmpty())
                        val organic = root.optJSONArray("organic") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until organic.length()) {
                                val obj = organic.optJSONObject(i) ?: continue
                                val link = obj.optString("link").trim()
                                if (!isSafePublicUrl(link)) continue
                                add(
                                    RawSearchResult(
                                        url = link,
                                        title = obj.optString("title").trim(),
                                        snippet = obj.optString("snippet").trim(),
                                        sourceEngine = "Serper",
                                        trustTier = SourceTrustClassifier.classify(link, "Serper")
                                    )
                                )
                            }
                        }
                    }
                }
                SearchApiProvider.BRAVE -> {
                    val pageOffset = (page - 1).coerceIn(0, 9)
                    val encodedQ = URLEncoder.encode(query, "UTF-8")
                    val req = Request.Builder()
                        .url("https://api.search.brave.com/res/v1/web/search?q=$encodedQ&count=${count.coerceIn(5, 20)}&offset=$pageOffset")
                        .addHeader("X-Subscription-Token", apiKey)
                        .addHeader("Accept", "application/json")
                        .build()
                    searchClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching emptyList()
                        val root = JSONObject(resp.body?.string().orEmpty())
                        val results = root.optJSONObject("web")?.optJSONArray("results") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until results.length()) {
                                val obj = results.optJSONObject(i) ?: continue
                                val link = obj.optString("url").trim()
                                if (!isSafePublicUrl(link)) continue
                                add(
                                    RawSearchResult(
                                        url = link,
                                        title = obj.optString("title").trim(),
                                        snippet = obj.optString("description").trim(),
                                        sourceEngine = "Brave API",
                                        trustTier = SourceTrustClassifier.classify(link, "Brave API")
                                    )
                                )
                            }
                        }
                    }
                }
                SearchApiProvider.TAVILY -> {
                    val bodyJson = JSONObject()
                        .put("api_key", apiKey)
                        .put("query", query)
                        .put("search_depth", "basic")
                        .put("max_results", count.coerceIn(5, 15))
                        .put("include_answer", false)
                    val req = Request.Builder()
                        .url("https://api.tavily.com/search")
                        .addHeader("Content-Type", "application/json")
                        .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
                        .build()
                    searchClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching emptyList()
                        val root = JSONObject(resp.body?.string().orEmpty())
                        val results = root.optJSONArray("results") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until results.length()) {
                                val obj = results.optJSONObject(i) ?: continue
                                val link = obj.optString("url").trim()
                                if (!isSafePublicUrl(link)) continue
                                add(
                                    RawSearchResult(
                                        url = link,
                                        title = obj.optString("title").trim(),
                                        snippet = obj.optString("content").trim().take(1200),
                                        sourceEngine = "Tavily",
                                        trustTier = SourceTrustClassifier.classify(link, "Tavily")
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun <T> executeWithFallback(req: Request, block: (okhttp3.Response) -> T): T {
        return try {
            client.newCall(req).execute().use(block)
        } catch (e: Exception) {
            if (e is SSLException || e is ProtocolException || e is SocketTimeoutException || e is EOFException) {
                http1FallbackClient.newCall(req).execute().use(block)
            } else {
                throw e
            }
        }
    }
}

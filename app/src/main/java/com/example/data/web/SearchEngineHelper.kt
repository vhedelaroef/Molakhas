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
 * Shared multi-engine HTML search parser and redirect-URL unwrapper.
 * Supports DuckDuckGo HTML/Lite, Bing (including ck/a base64 redirects), Yahoo (/RU= redirects),
 * and Brave Search HTML with pagination offsets.
 */
object SearchEngineHelper {

    const val RESULTS_PER_PAGE = 10

    private val FULL_URL_REGEX = Regex("""^https?://[^\s]+$""", RegexOption.IGNORE_CASE)
    private val BARE_DOMAIN_REGEX = Regex("""^(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s]*)?$""", RegexOption.IGNORE_CASE)

    // Flexible anchor parsers accepting single/double quotes and varied attribute ordering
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

    private val YAHOO_BLOCK_REGEX = Regex(
        """<div[^>]*class=["'][^"']*dd\s+algo[^"']*["'][^>]*>(.*?)</div>\s*</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val YAHOO_LINK_REGEX = Regex(
        """<a[^>]*href=["'](https?://[^"']*(?:r\.search\.yahoo\.com/[^"']*|[^"']*))["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val YAHOO_TITLE_LINK_REGEX = Regex(
        """<h3[^>]*class=["'][^"']*title[^"']*["'][^>]*>.*?<a[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val YAHOO_SNIPPET_REGEX = Regex(
        """<div[^>]*class=["'][^"']*compText[^"']*["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val BRAVE_LINK_REGEX = Regex(
        """<div[^>]*class=["'][^"']*snippet[^"']*["'][^>]*>.*?<a[^>]*href=["'](https?://[^"']+)["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val BRAVE_DESC_REGEX = Regex(
        """<div[^>]*class=["'][^"']*snippet-description[^"']*["'][^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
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
     * Unwraps redirect wrappers from Bing (ck/a?u=a1<base64url>), DuckDuckGo (uddg=),
     * and Yahoo (/RU=<url>/RK=).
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

        // 2) Bing ck/a redirect: https://www.bing.com/ck/a?!&&p=...&u=a1<base64url>&ntb=1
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

        // 3) Yahoo redirect: https://r.search.yahoo.com/.../RU=<encoded>/RK=...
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
     * Queries multiple search engines with resilient fallbacks for the given 1-based page.
     * Stops adding more engines once enough deduplicated results are collected for speed.
     */
    fun searchPage(
        query: String,
        page: Int,
        acceptLang: String = "ar,en-US;q=0.9,en;q=0.8",
        desiredCount: Int = 14,
        fetcher: (url: String, headers: Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val safePage = page.coerceAtLeast(1)
        val collected = mutableListOf<RawSearchResult>()
        val seen = mutableSetOf<String>()
        val commonHeaders = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to acceptLang
        )

        fun append(items: List<RawSearchResult>) {
            for (item in items) {
                val normUrl = item.url.substringBefore('#').trim()
                if (!isSafePublicUrl(normUrl)) continue
                if (isSearchEngineHost(normUrl)) continue
                if (seen.add(normUrl.lowercase())) {
                    collected.add(item.copy(url = normUrl))
                }
            }
        }

        // 1) Bing HTML (supports clean pagination & avoids DDG rate limits)
        if (collected.size < desiredCount) {
            append(searchBing(query, safePage, commonHeaders, fetcher))
        }

        // 2) DuckDuckGo HTML
        if (collected.size < desiredCount) {
            val ddgHeaders = commonHeaders + ("Referer" to "https://duckduckgo.com/")
            append(searchDuckDuckGoHtml(query, safePage, ddgHeaders, fetcher))
        }

        // 3) Yahoo Search HTML (great Arabic & social indexing, supports b= offset pagination)
        if (collected.size < desiredCount) {
            append(searchYahoo(query, safePage, commonHeaders, fetcher))
        }

        // 4) DuckDuckGo Lite fallback
        if (collected.size < 6) {
            append(searchDuckDuckGoLite(query, safePage, commonHeaders, fetcher))
        }

        // 5) Brave Search HTML fallback
        if (collected.size < 5) {
            append(searchBrave(query, safePage, commonHeaders, fetcher))
        }

        return collected
    }

    private fun searchBing(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val first = (page - 1) * RESULTS_PER_PAGE + 1
        val url = "https://www.bing.com/search?q=${URLEncoder.encode(query, "UTF-8")}&first=$first&count=15&setlang=en"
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

        val links = (DDG_RESULT_LINK_REGEX.findAll(html).toList().ifEmpty {
            DDG_RESULT_LINK_REV_REGEX.findAll(html).toList()
        })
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

    private fun searchYahoo(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val b = (page - 1) * RESULTS_PER_PAGE + 1
        val url = "https://search.yahoo.com/search?p=${URLEncoder.encode(query, "UTF-8")}&b=$b"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<RawSearchResult>()

        YAHOO_TITLE_LINK_REGEX.findAll(html).forEach { m ->
            val targetUrl = unwrapRedirectUrl(m.groupValues[1])
            val title = stripTags(m.groupValues[2])
            if (targetUrl.startsWith("http", true) && title.isNotBlank() && !isSearchEngineHost(targetUrl)) {
                out.add(RawSearchResult(targetUrl, title, ""))
            }
        }
        if (out.isNotEmpty()) {
            val snippets = YAHOO_SNIPPET_REGEX.findAll(html).map { stripTags(it.groupValues[1]) }.toList()
            return out.mapIndexed { idx, item ->
                item.copy(snippet = snippets.getOrNull(idx).orEmpty())
            }
        }

        YAHOO_BLOCK_REGEX.findAll(html).forEach { m ->
            val body = m.groupValues[1]
            val link = YAHOO_LINK_REGEX.find(body) ?: return@forEach
            val targetUrl = unwrapRedirectUrl(link.groupValues[1])
            val title = stripTags(link.groupValues[2])
            val snippet = YAHOO_SNIPPET_REGEX.find(body)?.groupValues?.get(1)?.let { stripTags(it) }.orEmpty()
            if (targetUrl.startsWith("http", true) && title.isNotBlank() && !isSearchEngineHost(targetUrl)) {
                out.add(RawSearchResult(targetUrl, title, snippet))
            }
        }
        return out
    }

    private fun searchBrave(
        query: String,
        page: Int,
        headers: Map<String, String>,
        fetcher: (String, Map<String, String>) -> String?
    ): List<RawSearchResult> {
        val offset = (page - 1).coerceAtLeast(0)
        val url = "https://search.brave.com/search?q=${URLEncoder.encode(query, "UTF-8")}&offset=$offset&source=web"
        val html = runCatching { fetcher(url, headers) }.getOrNull() ?: return emptyList()
        val links = BRAVE_LINK_REGEX.findAll(html).toList()
        val descs = BRAVE_DESC_REGEX.findAll(html).map { stripTags(it.groupValues[1]) }.toList()
        return links.mapIndexedNotNull { idx, m ->
            val targetUrl = unwrapRedirectUrl(m.groupValues[1])
            val title = stripTags(m.groupValues[2])
            if (!targetUrl.startsWith("http", true) || title.isBlank() || isSearchEngineHost(targetUrl)) null
            else RawSearchResult(targetUrl, title, descs.getOrNull(idx).orEmpty())
        }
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

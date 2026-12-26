package com.example.data.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.model.SearchApiProvider
import com.example.data.web.RawSearchResult
import com.example.data.web.SearchEngineHelper
import com.example.data.web.WebService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * Paginated search response for video and social platforms.
 */
data class VideoSearchPage(
    val results: List<VideoItem>,
    val page: Int,
    val hasNextPage: Boolean
)

/**
 * Real-network video search, caption extraction, audio stream extraction, and AI transcription
 * orchestrator for YouTube, TikTok, Instagram, Facebook, and X.
 */
object VideoService {

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private const val ANDROID_YT_UA =
        "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip"
    private const val MAX_AUDIO_BYTES = 64 * 1024 * 1024 // Safer in-memory cap for Gemini Files API (2+ hours at 64kbps)

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    private val http1FallbackClient = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(3, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    private val searchClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .build()

    private val thumbnailCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private data class CachedVideoSearch(val page: VideoSearchPage, val savedAtMs: Long)
    private val videoSearchCacheLock = Any()
    private val videoSearchCache = object : LinkedHashMap<String, CachedVideoSearch>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedVideoSearch>?): Boolean {
            return size > 40
        }
    }
    private const val VIDEO_SEARCH_CACHE_TTL_MS = 300_000L

    private val URL_REGEX = Regex("""https?://[^\s,;"'<>]+""", RegexOption.IGNORE_CASE)
    private val YT_ID_PATTERNS = listOf(
        Regex("""(?:youtube\.com/watch\?.*?v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([A-Za-z0-9_-]{11})"""),
        Regex("""[?&]v=([A-Za-z0-9_-]{11})""")
    )
    private val IG_CODE_REGEX = Regex("""instagram\.com/(?:reel|reels|p|tv|share/reel|share/p|share)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val TIKTOK_VIDEO_REGEX = Regex("""tiktok\.com/@[^/]+/video/(\d+)""", RegexOption.IGNORE_CASE)
    private val FB_ID_REGEX = Regex("""(?:facebook\.com/(?:reel|reels|watch/?\?v=|videos/|[^/]+/videos/|share/v/|share/r/|share/p/|[^/]+/posts/|permalink\.php\?story_fbid=)|fb\.watch/)([A-Za-z0-9_.-]+)""", RegexOption.IGNORE_CASE)
    private val X_STATUS_REGEX = Regex("""(?:x\.com|twitter\.com)/([^/\s?]+)/status/(\d+)""", RegexOption.IGNORE_CASE)
    private val XML_TEXT_REGEX = Regex("""<text\s+start="([^"]+)"[^>]*>(.*?)</text>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val OG_META_TEMPLATE = """<meta[^>]+(?:property|name)=["']%s["'][^>]+content=["']([^"']*)["']"""
    private val OG_META_REV_TEMPLATE = """<meta[^>]+content=["']([^"']*)["'][^>]+(?:property|name)=["']%s["']"""

    suspend fun search(
        platform: VideoPlatform,
        query: String,
        languageCode: String = "en",
        page: Int = 1,
        searchApiProvider: SearchApiProvider = SearchApiProvider.AUTO_FREE,
        searchApiKey: String = ""
    ): VideoSearchPage = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val safePage = page.coerceAtLeast(1)
        if (trimmed.isEmpty()) return@withContext VideoSearchPage(emptyList(), safePage, false)

        val effectiveApiProvider = if (searchApiKey.isNotBlank()) searchApiProvider else SearchApiProvider.AUTO_FREE
        val cacheKey = "${platform.name}|${trimmed.lowercase()}|$languageCode|$safePage|${effectiveApiProvider.name}"
        val nowMs = System.currentTimeMillis()
        synchronized(videoSearchCacheLock) {
            videoSearchCache[cacheKey]?.let { hit ->
                if (nowMs - hit.savedAtMs < VIDEO_SEARCH_CACHE_TTL_MS && hit.page.results.isNotEmpty()) {
                    return@withContext hit.page
                }
            }
        }

        val directItem = if (safePage == 1) {
            SearchEngineHelper.detectDirectUrl(trimmed)?.let { directUrl ->
                val detected = detectPlatform(directUrl)
                if (detected == platform || detected == null) {
                    extractUrlsFromText(directUrl, platform).firstOrNull()
                } else {
                    extractUrlsFromText(directUrl, detected).firstOrNull()
                }
            }
        } else null

        val rawPage = when (platform) {
            VideoPlatform.YOUTUBE -> {
                val all = searchYouTube(trimmed, languageCode)
                val startIdx = (safePage - 1) * SearchEngineHelper.RESULTS_PER_PAGE
                val sliced = if (startIdx < all.size) {
                    all.subList(startIdx, minOf(all.size, startIdx + SearchEngineHelper.RESULTS_PER_PAGE)).toList()
                } else {
                    emptyList()
                }
                val hasNext = all.size > safePage * SearchEngineHelper.RESULTS_PER_PAGE
                VideoSearchPage(results = sliced, page = safePage, hasNextPage = hasNext)
            }
            VideoPlatform.TIKTOK -> searchWithFallbackQueries(
                platform = VideoPlatform.TIKTOK,
                queries = listOf(
                    "site:tiktok.com/@ $trimmed",
                    "site:tiktok.com $trimmed",
                    "tiktok video $trimmed"
                ),
                filter = { url ->
                    url.contains("tiktok.com/", ignoreCase = true) &&
                        (url.contains("/video/") || url.contains("vm.tiktok.com") || url.contains("vt.tiktok.com"))
                },
                fallbackFilter = { url ->
                    val lower = url.lowercase()
                    lower.contains("tiktok.com/") &&
                        !lower.contains("/login") &&
                        !lower.contains("/legal/") &&
                        !lower.contains("/about")
                },
                page = safePage,
                languageCode = languageCode,
                searchApiProvider = effectiveApiProvider,
                searchApiKey = searchApiKey
            )
            VideoPlatform.INSTAGRAM -> searchWithFallbackQueries(
                platform = VideoPlatform.INSTAGRAM,
                queries = listOf(
                    "site:instagram.com/reel $trimmed",
                    "site:instagram.com/p $trimmed",
                    "site:instagram.com $trimmed",
                    "instagram reel $trimmed"
                ),
                filter = { url ->
                    isValidInstagramPublicUrl(url) && IG_CODE_REGEX.containsMatchIn(url)
                },
                fallbackFilter = { url ->
                    isValidInstagramPublicUrl(url)
                },
                page = safePage,
                languageCode = languageCode,
                searchApiProvider = effectiveApiProvider,
                searchApiKey = searchApiKey
            )
            VideoPlatform.FACEBOOK -> searchWithFallbackQueries(
                platform = VideoPlatform.FACEBOOK,
                queries = listOf(
                    "site:facebook.com/reel $trimmed",
                    "site:facebook.com/watch $trimmed",
                    "site:facebook.com/videos $trimmed",
                    "facebook video $trimmed"
                ),
                filter = { url -> isValidFacebookContentUrl(url) },
                fallbackFilter = { url ->
                    val lower = url.lowercase()
                    (lower.contains("facebook.com/") || lower.contains("fb.watch/")) &&
                        !lower.contains("/login") &&
                        !lower.contains("/help/") &&
                        !lower.contains("/policies") &&
                        !lower.contains("/privacy") &&
                        !lower.contains("/terms")
                },
                page = safePage,
                languageCode = languageCode,
                searchApiProvider = effectiveApiProvider,
                searchApiKey = searchApiKey
            )
            VideoPlatform.X -> searchWithFallbackQueries(
                platform = VideoPlatform.X,
                queries = listOf(
                    "site:x.com $trimmed status",
                    "site:twitter.com $trimmed status",
                    "site:x.com $trimmed"
                ),
                filter = { url -> X_STATUS_REGEX.containsMatchIn(url) },
                fallbackFilter = { url ->
                    val lower = url.lowercase()
                    (lower.contains("x.com/") || lower.contains("twitter.com/")) &&
                        !lower.contains("/login") &&
                        !lower.contains("/tos") &&
                        !lower.contains("/privacy") &&
                        !lower.contains("help.twitter.com") &&
                        !lower.contains("help.x.com")
                },
                page = safePage,
                languageCode = languageCode,
                searchApiProvider = effectiveApiProvider,
                searchApiKey = searchApiKey
            )
        }

        val finalPage = if (directItem != null) {
            val merged = buildList {
                add(directItem)
                rawPage.results.forEach { if (it.id != directItem.id || it.platform != directItem.platform) add(it) }
            }
            rawPage.copy(results = merged.take(SearchEngineHelper.RESULTS_PER_PAGE))
        } else {
            rawPage
        }
        if (finalPage.results.isNotEmpty()) {
            synchronized(videoSearchCacheLock) {
                videoSearchCache[cacheKey] = CachedVideoSearch(finalPage, System.currentTimeMillis())
            }
        }
        finalPage
    }

    private fun isValidInstagramPublicUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.contains("instagram.com/")) return false
        val blocked = listOf("/login", "/accounts/", "/legal/", "/about/", "/explore/", "/privacy", "/terms", "/help.")
        return blocked.none { lower.contains(it) }
    }

    private fun isValidFacebookContentUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.contains("fb.watch/")) return true
        if (!lower.contains("facebook.com/")) return false
        val blocked = listOf("/login", "/help/", "/policies", "/privacy", "/terms", "/sharer", "/plugins/", "/marketplace", "/events/", "/gaming/", "/settings")
        if (blocked.any { lower.contains(it) }) return false
        return lower.contains("/reel/") ||
            lower.contains("/reels/") ||
            lower.contains("/watch") ||
            lower.contains("/videos/") ||
            lower.contains("/share/") ||
            lower.contains("/posts/") ||
            lower.contains("story_fbid=") ||
            FB_ID_REGEX.containsMatchIn(url)
    }

    fun extractUrlsFromText(
        rawText: String,
        defaultPlatform: VideoPlatform
    ): List<VideoItem> {
        val found = URL_REGEX.findAll(rawText).map { it.value.trimEnd('.', ')', ']', '،') }.toList()
        val items = mutableListOf<VideoItem>()
        val seen = mutableSetOf<String>()

        found.forEach { rawUrl ->
            val platform = detectPlatform(rawUrl) ?: defaultPlatform
            val cleanUrl = normalizeVideoUrl(platform, rawUrl.trim())
            if (!SearchEngineHelper.isSafePublicUrl(cleanUrl)) return@forEach
            val id = buildStableId(platform, cleanUrl)
            if (seen.add("${platform.name}:$id")) {
                val thumb = if (platform == VideoPlatform.YOUTUBE) {
                    extractYouTubeId(cleanUrl)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }.orEmpty()
                } else ""
                val author = extractAuthorFromUrl(platform, cleanUrl)
                items.add(
                    VideoItem(
                        id = id,
                        platform = platform,
                        title = defaultTitleForUrl(platform, id, cleanUrl),
                        url = cleanUrl,
                        author = author,
                        thumbnailUrl = thumb
                    )
                )
            }
        }
        return items
    }

    /**
     * Lightweight real extraction (captions / public post text / metadata) without calling AI speech-to-text,
     * used to inspect extracted word counts before or alongside summarizing.
     */
    suspend fun previewWordCount(
        item: VideoItem,
        preferredLangCode: String = "en",
        startMinute: Int? = null,
        endMinute: Int? = null
    ): FetchedVideoContent = fetchVideoContent(
        item = item,
        preferredLangCode = preferredLangCode,
        startMinute = startMinute,
        endMinute = endMinute,
        audioTranscriber = null,
        youtubeUrlTranscriber = null,
        onStatus = {}
    )

    /**
     * Fetches real video/post content:
     * 1) Public captions/transcript or official public post API (X oEmbed / FxTwitter)
     * 2) Automatic real audio/video stream extraction + AI Speech-to-Text transcription
     * 3) For YouTube, direct Gemini URL transcription fallback if audio stream cannot be downloaded
     * 4) Honest metadata/description/reader fallback only if all transcript routes fail
     */
    suspend fun fetchVideoContent(
        item: VideoItem,
        preferredLangCode: String = "en",
        startMinute: Int? = null,
        endMinute: Int? = null,
        maxAudioBytes: Int = MAX_AUDIO_BYTES,
        audioTranscriber: (suspend (audioBytes: ByteArray, mimeType: String) -> String)? = null,
        youtubeUrlTranscriber: (suspend (youtubeUrl: String) -> String)? = null,
        onStatus: (String) -> Unit = {}
    ): FetchedVideoContent = withContext(Dispatchers.IO) {
        val startSec = startMinute?.coerceAtLeast(0)?.toLong()?.times(60L)
        val rawEndSec = endMinute?.coerceAtLeast(0)?.toLong()?.times(60L)
        val endSec = if (rawEndSec != null && startSec != null && rawEndSec <= startSec) null else rawEndSec
        val safeMaxAudioBytes = maxAudioBytes.coerceIn(1024 * 1024, MAX_AUDIO_BYTES)
        when (item.platform) {
            VideoPlatform.YOUTUBE -> fetchYouTubeContent(
                item = item,
                preferredLangCode = preferredLangCode,
                startSec = startSec,
                endSec = endSec,
                maxAudioBytes = safeMaxAudioBytes,
                audioTranscriber = audioTranscriber,
                youtubeUrlTranscriber = youtubeUrlTranscriber,
                onStatus = onStatus
            )
            VideoPlatform.TIKTOK -> fetchTikTokContent(
                item = item,
                startSec = startSec,
                endSec = endSec,
                maxAudioBytes = safeMaxAudioBytes,
                audioTranscriber = audioTranscriber,
                onStatus = onStatus
            )
            VideoPlatform.INSTAGRAM -> fetchInstagramContent(
                item = item,
                maxAudioBytes = safeMaxAudioBytes,
                audioTranscriber = audioTranscriber,
                onStatus = onStatus
            )
            VideoPlatform.FACEBOOK -> fetchFacebookContent(
                item = item,
                maxAudioBytes = safeMaxAudioBytes,
                audioTranscriber = audioTranscriber,
                onStatus = onStatus
            )
            VideoPlatform.X -> fetchXContent(
                item = item,
                maxAudioBytes = safeMaxAudioBytes,
                audioTranscriber = audioTranscriber,
                onStatus = onStatus
            )
        }
    }

    suspend fun loadThumbnail(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank() || !url.startsWith("http")) return@withContext null
        thumbnailCache.get(url)?.let { return@withContext it }
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .build()
            executeWithFallback(req) { resp ->
                if (!resp.isSuccessful) return@executeWithFallback null
                val bytes = resp.body?.bytes() ?: return@executeWithFallback null
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                var sample = 1
                while (opts.outWidth / sample > 640 || opts.outHeight / sample > 480) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                if (bmp != null) thumbnailCache.put(url, bmp)
                bmp
            }
        }.getOrNull()
    }

    // --- YouTube ---

    private fun searchYouTube(query: String, languageCode: String): List<VideoItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.youtube.com/results?search_query=$encoded"
        val acceptLang = if (languageCode == "ar") "ar,en;q=0.8" else "$languageCode,en;q=0.8"
        val html = fetchText(url, mapOf("Accept-Language" to acceptLang))
            ?: throw IOException("Unable to reach YouTube search.")
        val jsonStr = extractJsonAssignment(html, "var ytInitialData = ")
            ?: extractJsonAssignment(html, "window[\"ytInitialData\"] = ")
            ?: return emptyList()

        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<VideoItem>()
        val seenIds = mutableSetOf<String>()
        collectVideoRenderers(root, results, seenIds, limit = 40)
        return results
    }

    private fun collectVideoRenderers(
        node: Any?,
        out: MutableList<VideoItem>,
        seen: MutableSet<String>,
        limit: Int
    ) {
        if (out.size >= limit || node == null) return
        when (node) {
            is JSONObject -> {
                val vr = node.optJSONObject("videoRenderer")
                if (vr != null) {
                    val videoId = vr.optString("videoId").trim()
                    if (videoId.length == 11 && seen.add(videoId)) {
                        val title = readRunsOrSimple(vr.optJSONObject("title"))
                        val author = readRunsOrSimple(vr.optJSONObject("ownerText"))
                            .ifBlank { readRunsOrSimple(vr.optJSONObject("longBylineText")) }
                        val duration = readRunsOrSimple(vr.optJSONObject("lengthText"))
                        val views = readRunsOrSimple(vr.optJSONObject("shortViewCountText"))
                            .ifBlank { readRunsOrSimple(vr.optJSONObject("viewCountText")) }
                        val published = readRunsOrSimple(vr.optJSONObject("publishedTimeText"))
                        val snippet = vr.optJSONArray("detailedMetadataSnippets")
                            ?.optJSONObject(0)
                            ?.optJSONObject("snippetText")
                            ?.let { readRunsOrSimple(it) }
                            .orEmpty()
                        val thumbs = vr.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val thumbUrl = thumbs?.let { arr ->
                            if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url").orEmpty() else ""
                        }.orEmpty().ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

                        if (title.isNotBlank()) {
                            out.add(
                                VideoItem(
                                    id = videoId,
                                    platform = VideoPlatform.YOUTUBE,
                                    title = title,
                                    url = "https://www.youtube.com/watch?v=$videoId",
                                    author = author,
                                    duration = duration,
                                    viewCount = views,
                                    publishedTime = published,
                                    snippet = snippet,
                                    thumbnailUrl = thumbUrl
                                )
                            )
                        }
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    collectVideoRenderers(node.opt(keys.next()), out, seen, limit)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= limit) break
                    collectVideoRenderers(node.opt(i), out, seen, limit)
                }
            }
        }
    }

    private suspend fun fetchYouTubeContent(
        item: VideoItem,
        preferredLangCode: String,
        startSec: Long?,
        endSec: Long?,
        maxAudioBytes: Int,
        audioTranscriber: (suspend (ByteArray, String) -> String)?,
        youtubeUrlTranscriber: (suspend (String) -> String)?,
        onStatus: (String) -> Unit
    ): FetchedVideoContent {
        val videoId = extractYouTubeId(item.url) ?: item.id.takeIf { it.length == 11 }
        val watchUrl = if (videoId != null) "https://www.youtube.com/watch?v=$videoId" else item.url

        var title = item.title
        var author = item.author
        var description = ""
        var durationSec = 0L
        var transcriptText = ""
        var transcriptSource = ""
        var webPlayerJson: JSONObject? = null
        var aiNote = ""

        val html = runCatching {
            fetchText(watchUrl, mapOf("Accept-Language" to "$preferredLangCode,ar,en;q=0.8"))
        }.getOrNull()

        if (!html.isNullOrBlank()) {
            val playerJsonStr = extractJsonAssignment(html, "var ytInitialPlayerResponse = ")
                ?: extractJsonAssignment(html, "ytInitialPlayerResponse = ")
            webPlayerJson = playerJsonStr?.let { runCatching { JSONObject(it) }.getOrNull() }

            if (webPlayerJson != null) {
                val vd = webPlayerJson.optJSONObject("videoDetails")
                if (vd != null) {
                    title = vd.optString("title").ifBlank { title }
                    author = vd.optString("author").ifBlank { author }
                    description = vd.optString("shortDescription").trim()
                    durationSec = vd.optString("lengthSeconds").toLongOrNull() ?: 0L
                }

                val tracks = webPlayerJson
                    .optJSONObject("captions")
                    ?.optJSONObject("playerCaptionsTracklistRenderer")
                    ?.optJSONArray("captionTracks")

                if (tracks != null && tracks.length() > 0) {
                    val chosenTrackUrl = pickBestCaptionTrack(tracks, preferredLangCode)
                    if (!chosenTrackUrl.isNullOrBlank()) {
                        transcriptText = fetchYouTubeCaptions(chosenTrackUrl, startSec, endSec)
                        if (transcriptText.isNotBlank()) transcriptSource = "Captions"
                    }
                }
            }

            if (description.isBlank()) {
                description = extractMetaTag(html, "og:description").orEmpty()
            }
        }

        // oEmbed fallback for title/author
        if (title.startsWith("YouTube Video") || author.isBlank()) {
            val oembed = fetchJson("https://www.youtube.com/oembed?format=json&url=${URLEncoder.encode(watchUrl, "UTF-8")}")
            if (oembed != null) {
                title = oembed.optCleanString("title").ifBlank { title }
                author = oembed.optCleanString("author_name").ifBlank { author }
            }
        }

        // Step 2: If no captions exist, automatically extract audio stream or use Gemini native YouTube transcription!
        if (transcriptText.isBlank() && videoId != null) {
            var androidPlayerJson: JSONObject? = null
            if (audioTranscriber != null) {
                onStatus("لا توجد ترجمة جاهزة — جارٍ استخراج الصوت وتفريغه بالذكاء الاصطناعي...")
                val audioStream = extractYouTubeAudioStream(webPlayerJson, maxAudioBytes)
                    ?: run {
                        androidPlayerJson = fetchYouTubeInnerTubePlayer(videoId)
                        extractYouTubeAudioStream(androidPlayerJson, maxAudioBytes)
                    }

                // Also check if InnerTube Android client exposed captions!
                if (transcriptText.isBlank() && androidPlayerJson != null) {
                    val androidTracks = androidPlayerJson
                        .optJSONObject("captions")
                        ?.optJSONObject("playerCaptionsTracklistRenderer")
                        ?.optJSONArray("captionTracks")
                    if (androidTracks != null && androidTracks.length() > 0) {
                        val url = pickBestCaptionTrack(androidTracks, preferredLangCode)
                        if (!url.isNullOrBlank()) {
                            transcriptText = fetchYouTubeCaptions(url, startSec, endSec)
                            if (transcriptText.isNotBlank()) transcriptSource = "Captions (Android)"
                        }
                    }
                }

                if (transcriptText.isBlank() && audioStream != null) {
                    val (audioUrl, audioMime) = audioStream
                    val audioBytes = runCatching {
                        downloadMediaBytes(
                            url = audioUrl,
                            headers = mapOf("User-Agent" to ANDROID_YT_UA),
                            maxBytes = maxAudioBytes
                        )
                    }.getOrNull()

                    if (audioBytes != null && audioBytes.size > 1024) {
                        val sizeLabel = if (audioBytes.size >= 1024 * 1024) {
                            "${audioBytes.size / (1024 * 1024)} MB"
                        } else {
                            "${audioBytes.size / 1024} KB"
                        }
                        onStatus("جارٍ تفريغ الصوت ($sizeLabel) إلى نص عبر الذكاء الاصطناعي...")
                        val aiTranscript = try {
                            audioTranscriber(audioBytes, audioMime)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            aiNote = e.localizedMessage.orEmpty()
                            null
                        }
                        if (!aiTranscript.isNullOrBlank()) {
                            transcriptText = aiTranscript
                            transcriptSource = "AI Speech-to-Text"
                        }
                    }
                }
            }

            // Step 3: Native Gemini YouTube URL transcription fallback if audio stream was unavailable or too large
            if (transcriptText.isBlank() && youtubeUrlTranscriber != null) {
                onStatus("جارٍ استخراج التفريغ مباشرة من رابط YouTube عبر Gemini...")
                val urlTranscript = try {
                    youtubeUrlTranscriber(watchUrl)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    if (aiNote.isBlank()) aiNote = e.localizedMessage.orEmpty()
                    null
                }
                if (!urlTranscript.isNullOrBlank()) {
                    transcriptText = urlTranscript
                    transcriptSource = "AI Video Transcription"
                }
            }
        }

        val updatedItem = item.copy(
            title = title,
            author = author,
            duration = if (item.duration.isNotBlank()) item.duration else formatDuration(durationSec),
            thumbnailUrl = item.thumbnailUrl.ifBlank {
                videoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }.orEmpty()
            }
        )

        val sb = StringBuilder()
        sb.appendLine("Platform: YouTube")
        sb.appendLine("Title: $title")
        if (author.isNotBlank()) sb.appendLine("Channel: $author")
        if (updatedItem.duration.isNotBlank()) sb.appendLine("Duration: ${updatedItem.duration}")
        sb.appendLine("URL: $watchUrl")
        if (description.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Description:")
            sb.appendLine(description.take(3000))
        }

        return if (transcriptText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Transcript ($transcriptSource):")
            sb.appendLine(transcriptText)
            val fullText = sb.toString().trim()
            val realWords = countWords(transcriptText)
            FetchedVideoContent(
                item = updatedItem,
                extractedText = fullText,
                hasRealTranscript = true,
                wordCount = realWords,
                transcriptSource = transcriptSource,
                note = "Source: $transcriptSource"
            )
        } else {
            sb.appendLine()
            sb.appendLine("[NOTE: Neither public captions nor AI audio transcription succeeded (${aiNote.ifBlank { "unavailable" }}). Content above uses real metadata and description only.]")
            val hasUsefulInfo = description.isNotBlank() || !title.startsWith("YouTube Video")
            val fullText = if (hasUsefulInfo) sb.toString().trim() else ""
            FetchedVideoContent(
                item = updatedItem,
                extractedText = fullText,
                hasRealTranscript = false,
                wordCount = countWords(description),
                transcriptSource = if (description.isNotBlank()) "Metadata / Description" else "",
                note = aiNote.ifBlank { "Captions/audio unavailable; summarized from metadata/description." }
            )
        }
    }

    private fun fetchYouTubeInnerTubePlayer(videoId: String): JSONObject? {
        return runCatching {
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put(
                    "context",
                    JSONObject().put(
                        "client",
                        JSONObject()
                            .put("clientName", "ANDROID")
                            .put("clientVersion", "19.29.37")
                            .put("androidSdkVersion", 34)
                            .put("hl", "en")
                    )
                )
            }
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .header("User-Agent", ANDROID_YT_UA)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            executeWithFallback(req) { resp ->
                if (!resp.isSuccessful) null
                else resp.body?.string()?.let { JSONObject(it) }
            }
        }.getOrNull()
    }

    private fun extractYouTubeAudioStream(
        playerJson: JSONObject?,
        maxAudioBytes: Int
    ): Pair<String, String>? {
        val formats = playerJson?.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return null
        var bestUrl: String? = null
        var bestMime = "audio/mp4"
        var bestSize = Long.MAX_VALUE

        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val rawMime = f.optString("mimeType").lowercase()
            if (!rawMime.startsWith("audio/")) continue
            val url = f.optString("url").trim()
            if (!url.startsWith("http")) continue
            val contentLength = f.optString("contentLength").toLongOrNull() ?: ((f.optLong("bitrate", 128000L) / 8L) * 60L)
            if (contentLength in 1L..maxAudioBytes.toLong() && contentLength < bestSize) {
                bestSize = contentLength
                bestUrl = url
                bestMime = rawMime.substringBefore(';').trim().let {
                    if (it.contains("webm")) "audio/webm" else "audio/mp4"
                }
            }
        }
        return bestUrl?.let { it to bestMime }
    }

    private fun pickBestCaptionTrack(tracks: JSONArray, preferredLangCode: String): String? {
        val candidates = mutableListOf<Pair<String, String>>()
        for (i in 0 until tracks.length()) {
            val obj = tracks.optJSONObject(i) ?: continue
            val baseUrl = obj.optString("baseUrl").trim()
            val lang = obj.optString("languageCode").trim().lowercase()
            if (baseUrl.isNotBlank()) candidates.add(lang to baseUrl)
        }
        if (candidates.isEmpty()) return null
        val pref = preferredLangCode.lowercase()
        return candidates.firstOrNull { it.first == pref || it.first.startsWith("$pref-") }?.second
            ?: candidates.firstOrNull { it.first == "ar" || it.first.startsWith("ar-") }?.second
            ?: candidates.firstOrNull { it.first == "en" || it.first.startsWith("en-") }?.second
            ?: candidates.first().second
    }

    private fun fetchYouTubeCaptions(baseUrl: String, startSec: Long?, endSec: Long?): String {
        val json3Url = when {
            baseUrl.contains("fmt=") -> baseUrl
            baseUrl.contains("?") -> "$baseUrl&fmt=json3"
            else -> "$baseUrl?fmt=json3"
        }
        val jsonBody = runCatching { fetchText(json3Url) }.getOrNull()
        if (!jsonBody.isNullOrBlank() && jsonBody.trimStart().startsWith("{")) {
            val parsed = parseJson3Captions(jsonBody, startSec, endSec)
            if (parsed.isNotBlank()) return parsed
        }
        val xmlBody = runCatching { fetchText(baseUrl) }.getOrNull()
        if (!xmlBody.isNullOrBlank()) {
            return parseXmlCaptions(xmlBody, startSec, endSec)
        }
        return ""
    }

    private fun parseJson3Captions(jsonStr: String, startSec: Long?, endSec: Long?): String {
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return ""
        val events = root.optJSONArray("events") ?: return ""
        val lines = mutableListOf<String>()
        var lastBucketSec = -30L

        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val segs = ev.optJSONArray("segs") ?: continue
            val sec = ev.optLong("tStartMs", 0L) / 1000L
            if (startSec != null && sec < startSec) continue
            if (endSec != null && endSec > 0L && sec > endSec) continue
            val text = buildString {
                for (j in 0 until segs.length()) {
                    append(segs.optJSONObject(j)?.optString("utf8").orEmpty())
                }
            }.replace('\n', ' ').trim()
            if (text.isBlank()) continue
            if (sec - lastBucketSec >= 30L) {
                lines.add("[${formatTimestamp(sec)}] $text")
                lastBucketSec = sec
            } else {
                lines.add(text)
            }
        }
        return lines.joinToString(" ").replace(Regex("\\s+"), " ").trim()
    }

    private fun parseXmlCaptions(xml: String, startSec: Long?, endSec: Long?): String {
        val sb = StringBuilder()
        var lastBucketSec = -30L
        XML_TEXT_REGEX.findAll(xml).forEach { m ->
            val sec = m.groupValues[1].toDoubleOrNull()?.toLong() ?: 0L
            if (startSec != null && sec < startSec) return@forEach
            if (endSec != null && endSec > 0L && sec > endSec) return@forEach
            val text = decodeHtmlEntities(m.groupValues[2]).replace(Regex("<[^>]+>"), "").replace('\n', ' ').trim()
            if (text.isNotBlank()) {
                if (sec - lastBucketSec >= 30L) {
                    sb.append('[').append(formatTimestamp(sec)).append("] ")
                    lastBucketSec = sec
                }
                sb.append(text).append(' ')
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    // --- TikTok ---

    private suspend fun fetchTikTokContent(
        item: VideoItem,
        startSec: Long?,
        endSec: Long?,
        maxAudioBytes: Int,
        audioTranscriber: (suspend (ByteArray, String) -> String)?,
        onStatus: (String) -> Unit
    ): FetchedVideoContent {
        var resolvedUrl = item.url
        var title = item.title
        var author = item.author
        var description = ""
        var transcriptText = ""
        var transcriptSource = ""
        var thumbUrl = item.thumbnailUrl
        var mediaUrl = ""
        var mediaMime = "video/mp4"
        var musicFallbackUrl = ""
        var cookieHeader = ""
        var aiNote = ""

        // Resolve redirects (vm.tiktok.com / vt.tiktok.com) and capture cookies for direct media download
        val pageRes = runCatching { fetchTextFinalUrlAndCookies(item.url) }.getOrNull()
        val html = pageRes?.second
        if (pageRes != null) {
            resolvedUrl = pageRes.first
            cookieHeader = pageRes.third
        }

        // Official TikTok oEmbed endpoint
        val oembed = fetchJson("https://www.tiktok.com/oembed?url=${URLEncoder.encode(resolvedUrl, "UTF-8")}")
        if (oembed != null) {
            title = oembed.optString("title").ifBlank { title }
            author = oembed.optString("author_name").ifBlank { author }
            thumbUrl = oembed.optString("thumbnail_url").ifBlank { thumbUrl }
        }

        // Parse HTML rehydration JSON for caption, subtitleInfos WebVTT, and direct playAddr
        if (!html.isNullOrBlank()) {
            val rehydrationMatch = Regex(
                """<script[^>]*id="__UNIVERSAL_DATA_FOR_REHYDRATION__"[^>]*>(.*?)</script>""",
                RegexOption.DOT_MATCHES_ALL
            ).find(html)
            val jsonRaw = rehydrationMatch?.groupValues?.get(1)
            if (!jsonRaw.isNullOrBlank()) {
                runCatching {
                    val root = JSONObject(jsonRaw)
                    val itemStruct = root.optJSONObject("__DEFAULT_SCOPE__")
                        ?.optJSONObject("webapp.video-detail")
                        ?.optJSONObject("itemInfo")
                        ?.optJSONObject("itemStruct")
                    if (itemStruct != null) {
                        val desc = itemStruct.optString("desc").trim()
                        if (desc.isNotBlank()) description = desc
                        val nick = itemStruct.optJSONObject("author")?.optString("nickname").orEmpty()
                        if (nick.isNotBlank()) author = nick

                        val videoObj = itemStruct.optJSONObject("video")
                        if (videoObj != null) {
                            mediaUrl = videoObj.optString("playAddr").ifBlank { videoObj.optString("downloadAddr") }
                            val subtitleInfos = videoObj.optJSONArray("subtitleInfos")
                            if (subtitleInfos != null && subtitleInfos.length() > 0) {
                                val vttUrl = subtitleInfos.optJSONObject(0)?.optString("Url").orEmpty()
                                if (vttUrl.startsWith("http")) {
                                    val vtt = runCatching { fetchText(vttUrl) }.getOrNull()
                                    if (!vtt.isNullOrBlank()) {
                                        transcriptText = parseWebVtt(vtt, startSec, endSec)
                                        if (transcriptText.isNotBlank()) transcriptSource = "TikTok Captions"
                                    }
                                }
                            }
                        }
                        musicFallbackUrl = itemStruct.optJSONObject("music")?.optString("playUrl").orEmpty()
                    }
                }
            }
            if (description.isBlank()) {
                description = extractMetaTag(html, "og:description").orEmpty()
            }
        }

        // Public no-key tikwm fallback for clean video/audio URL + metadata when TikTok hides playAddr
        if (transcriptText.isBlank() && mediaUrl.isBlank()) {
            val tikwm = fetchJson("https://www.tikwm.com/api/?url=${URLEncoder.encode(resolvedUrl, "UTF-8")}")
            val data = tikwm?.optJSONObject("data")
            if (data != null) {
                if (description.isBlank()) description = data.optCleanString("title")
                if (title.startsWith("TikTok Video") && description.isNotBlank()) title = description.take(90)
                if (author.isBlank()) author = data.optJSONObject("author")?.optCleanString("nickname").orEmpty()
                if (thumbUrl.isBlank()) thumbUrl = data.optCleanString("cover")
                val play = data.optCleanString("play")
                if (play.startsWith("http")) {
                    mediaUrl = play
                    mediaMime = "video/mp4"
                }
                val music = data.optCleanString("music")
                if (music.startsWith("http") && musicFallbackUrl.isBlank()) {
                    musicFallbackUrl = music
                }
            }
        }

        // If no TikTok captions exist, download real video/audio and transcribe with AI!
        if (transcriptText.isBlank() && audioTranscriber != null) {
            val candidates = buildList {
                if (mediaUrl.startsWith("http")) add(mediaUrl to mediaMime)
                if (musicFallbackUrl.startsWith("http") && musicFallbackUrl != mediaUrl) add(musicFallbackUrl to "audio/mpeg")
            }

            if (candidates.isNotEmpty()) {
                onStatus("لا توجد ترجمة — جارٍ تحميل صوت TikTok وتفريغه بالذكاء الاصطناعي...")
                for ((candUrl, candMime) in candidates) {
                    val host = runCatching { java.net.URI(candUrl).host?.lowercase().orEmpty() }.getOrDefault("")
                    val isTikTokHost = host == "tiktok.com" || host.endsWith(".tiktok.com")
                    val headers = buildMap {
                        put("User-Agent", DESKTOP_UA)
                        put("Referer", "https://www.tiktok.com/")
                        if (isTikTokHost && cookieHeader.isNotBlank()) put("Cookie", cookieHeader)
                    }
                    val bytes = runCatching {
                        downloadMediaBytes(candUrl, headers, maxAudioBytes)
                    }.getOrNull()
                    if (bytes != null && bytes.size > 2048) {
                        onStatus("جارٍ تفريغ كلام فيديو TikTok (${bytes.size / 1024} KB) عبر الذكاء الاصطناعي...")
                        val aiText = try {
                            audioTranscriber(bytes, candMime)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            aiNote = e.localizedMessage.orEmpty()
                            null
                        }
                        if (!aiText.isNullOrBlank()) {
                            transcriptText = aiText
                            transcriptSource = "AI Speech-to-Text"
                            break
                        }
                    }
                }
            }
        }

        val updatedItem = item.copy(
            title = title,
            url = resolvedUrl,
            author = author,
            thumbnailUrl = thumbUrl
        )

        val sb = StringBuilder()
        sb.appendLine("Platform: TikTok")
        if (author.isNotBlank()) sb.appendLine("Creator: $author")
        sb.appendLine("Title / Caption: $title")
        sb.appendLine("URL: $resolvedUrl")
        if (description.isNotBlank() && description != title) {
            sb.appendLine()
            sb.appendLine("Description:")
            sb.appendLine(description.take(2500))
        }

        return if (transcriptText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Transcript ($transcriptSource):")
            sb.appendLine(transcriptText)
            val fullText = sb.toString().trim()
            FetchedVideoContent(
                item = updatedItem,
                extractedText = fullText,
                hasRealTranscript = true,
                wordCount = countWords(transcriptText),
                transcriptSource = transcriptSource,
                note = "Source: $transcriptSource"
            )
        } else {
            sb.appendLine()
            sb.appendLine("[NOTE: TikTok captions and AI audio transcription were unavailable (${aiNote.ifBlank { "media restricted" }}). Content above contains real public metadata and caption only.]")
            val hasUseful = description.isNotBlank() || !title.startsWith("TikTok Video")
            val fullText = if (hasUseful) sb.toString().trim() else ""
            FetchedVideoContent(
                item = updatedItem,
                extractedText = fullText,
                hasRealTranscript = false,
                wordCount = countWords(description.ifBlank { if (!title.startsWith("TikTok Video")) title else "" }),
                transcriptSource = if (hasUseful) "Caption / Metadata" else "",
                note = aiNote.ifBlank { "No captions/media exposed; used caption/metadata." }
            )
        }
    }

    // --- Instagram ---

    private suspend fun fetchInstagramContent(
        item: VideoItem,
        maxAudioBytes: Int,
        audioTranscriber: (suspend (ByteArray, String) -> String)?,
        onStatus: (String) -> Unit
    ): FetchedVideoContent {
        val code = IG_CODE_REGEX.find(item.url)?.groupValues?.get(1)
        var title = item.title
        var author = item.author
        var caption = ""
        var thumbUrl = item.thumbnailUrl
        var videoUrl = ""
        var transcriptText = ""
        var aiNote = ""

        if (!code.isNullOrBlank()) {
            val embedUrl = "https://www.instagram.com/reel/$code/embed/captioned/"
            val embedHtml = runCatching { fetchText(embedUrl) }.getOrNull()
            if (!embedHtml.isNullOrBlank()) {
                val capMatch = Regex("""class="Caption"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .find(embedHtml)
                if (capMatch != null) {
                    val cleaned = decodeHtmlEntities(
                        capMatch.groupValues[1]
                            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                            .replace(Regex("<[^>]+>"), " ")
                    ).replace(Regex("[ \\t]+"), " ").trim()
                    if (cleaned.isNotBlank()) caption = cleaned
                }
                val userMatch = Regex("""class="UsernameText"[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .find(embedHtml)
                if (userMatch != null) {
                    author = decodeHtmlEntities(userMatch.groupValues[1].replace(Regex("<[^>]+>"), "")).trim()
                }
                val imgMatch = Regex("""class="EmbeddedMediaImage"[^>]*src="([^"]+)"""", RegexOption.IGNORE_CASE)
                    .find(embedHtml)
                if (imgMatch != null) {
                    thumbUrl = decodeHtmlEntities(imgMatch.groupValues[1])
                }
                val vidMatch = Regex("""<video[^>]+src="([^"]+)"""", RegexOption.IGNORE_CASE).find(embedHtml)
                    ?: Regex(""""video_url"\s*:\s*"([^"]+)"""").find(embedHtml)
                if (vidMatch != null) {
                    videoUrl = decodeHtmlEntities(vidMatch.groupValues[1].replace("\\u0026", "&").replace("\\/", "/"))
                }
            }
        }

        if (caption.isBlank() || videoUrl.isBlank()) {
            val pageHtml = runCatching { fetchText(item.url) }.getOrNull()
            if (!pageHtml.isNullOrBlank()) {
                val ogTitle = extractMetaTag(pageHtml, "og:title").orEmpty()
                val ogDesc = extractMetaTag(pageHtml, "og:description").orEmpty()
                if (ogTitle.isNotBlank() && title.startsWith("Instagram")) title = ogTitle
                if (caption.isBlank() && ogDesc.isNotBlank()) caption = ogDesc
                if (thumbUrl.isBlank()) thumbUrl = extractMetaTag(pageHtml, "og:image").orEmpty()
                if (videoUrl.isBlank()) videoUrl = extractMetaTag(pageHtml, "og:video").orEmpty()
            }
        }

        // If public video URL was exposed, download and transcribe with AI!
        if (videoUrl.startsWith("http") && audioTranscriber != null) {
            onStatus("جارٍ تحميل فيديو Instagram وتفريغه بالذكاء الاصطناعي...")
            val bytes = runCatching {
                downloadMediaBytes(videoUrl, mapOf("User-Agent" to DESKTOP_UA), maxAudioBytes)
            }.getOrNull()
            if (bytes != null && bytes.size > 2048) {
                val aiText = try {
                    audioTranscriber(bytes, "video/mp4")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    aiNote = e.localizedMessage.orEmpty()
                    null
                }
                if (!aiText.isNullOrBlank()) {
                    transcriptText = aiText
                }
            }
        }

        val updatedItem = item.copy(
            title = if (caption.isNotBlank() && title.startsWith("Instagram")) caption.take(70) else title,
            author = author,
            thumbnailUrl = thumbUrl
        )

        val sb = StringBuilder()
        sb.appendLine("Platform: Instagram")
        if (author.isNotBlank()) sb.appendLine("Account: @$author")
        sb.appendLine("Title: ${updatedItem.title}")
        sb.appendLine("URL: ${item.url}")
        if (caption.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Caption / Post Text:")
            sb.appendLine(caption.take(3000))
        }

        return if (transcriptText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Transcript (AI Speech-to-Text):")
            sb.appendLine(transcriptText)
            FetchedVideoContent(
                item = updatedItem,
                extractedText = sb.toString().trim(),
                hasRealTranscript = true,
                wordCount = countWords(transcriptText),
                transcriptSource = "AI Speech-to-Text",
                note = "Source: AI Speech-to-Text"
            )
        } else {
            sb.appendLine()
            sb.appendLine("[NOTE: Logged-out Instagram did not expose audio/transcript (${aiNote.ifBlank { "login required by Instagram" }}). Content above uses real public caption and metadata only.]")
            val hasUseful = caption.isNotBlank() || author.isNotBlank()
            FetchedVideoContent(
                item = updatedItem,
                extractedText = if (hasUseful) sb.toString().trim() else "",
                hasRealTranscript = false,
                wordCount = countWords(caption),
                transcriptSource = if (caption.isNotBlank()) "Caption / Metadata" else "",
                note = aiNote.ifBlank { "Instagram audio unavailable publicly; used caption/metadata." }
            )
        }
    }

    // --- Facebook ---

    private suspend fun fetchFacebookContent(
        item: VideoItem,
        maxAudioBytes: Int,
        audioTranscriber: (suspend (ByteArray, String) -> String)?,
        onStatus: (String) -> Unit
    ): FetchedVideoContent {
        var resolvedUrl = item.url
        var title = item.title
        var author = item.author
        var description = ""
        var thumbUrl = item.thumbnailUrl
        var videoUrl = ""
        var transcriptText = ""
        var transcriptSource = ""
        var aiNote = ""

        onStatus("جارٍ جلب بيانات ومنشور Facebook...")
        val (finalUrl, html, _) = runCatching { fetchTextFinalUrlAndCookies(item.url) }
            .getOrDefault(Triple(item.url, null, ""))
        if (finalUrl.startsWith("http")) resolvedUrl = finalUrl

        if (!html.isNullOrBlank()) {
            val ogTitle = extractMetaTag(html, "og:title").orEmpty()
            val ogDesc = extractMetaTag(html, "og:description").orEmpty()
            if (ogTitle.isNotBlank() && title.startsWith("Facebook")) title = ogTitle
            if (ogDesc.isNotBlank()) description = ogDesc
            if (thumbUrl.isBlank()) thumbUrl = extractMetaTag(html, "og:image").orEmpty()
            if (videoUrl.isBlank()) {
                videoUrl = extractMetaTag(html, "og:video:secure_url")
                    ?: extractMetaTag(html, "og:video")
                    ?: Regex(""""browser_native_(?:hd|sd)_url"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.get(1)
                        ?.replace("\\u0026", "&")?.replace("\\/", "/")
                    ?: ""
            }
            if (author.isBlank()) {
                author = extractMetaTag(html, "article:author").orEmpty()
            }
        }

        // Mobile HTML fallback if desktop returned sparse login wall
        if (description.length < 40) {
            val mobileUrl = resolvedUrl
                .replace("://www.facebook.com", "://m.facebook.com", ignoreCase = true)
                .replace("://web.facebook.com", "://m.facebook.com", ignoreCase = true)
            val mHtml = runCatching {
                fetchText(mobileUrl, mapOf("Accept-Language" to "ar,en;q=0.9"))
            }.getOrNull()
            if (!mHtml.isNullOrBlank()) {
                val ogDesc = extractMetaTag(mHtml, "og:description").orEmpty()
                val ogTitle = extractMetaTag(mHtml, "og:title").orEmpty()
                if (ogDesc.length > description.length) description = ogDesc
                if (ogTitle.isNotBlank() && title.startsWith("Facebook")) title = ogTitle
                if (videoUrl.isBlank()) {
                    videoUrl = extractMetaTag(mHtml, "og:video:secure_url")
                        ?: extractMetaTag(mHtml, "og:video")
                        ?: ""
                }
            }
        }

        // Reader fallback (r.jina.ai) if Facebook post text is still sparse
        if (countWords(description) < 20 && SearchEngineHelper.isSafePublicUrl(resolvedUrl)) {
            val readerText = runCatching {
                fetchText("https://r.jina.ai/$resolvedUrl", mapOf("Accept" to "text/plain"))
            }.getOrNull()?.trim().orEmpty()
            val cleanedReader = cleanJinaReaderOutput(readerText)
            if (countWords(cleanedReader) > countWords(description)) {
                description = cleanedReader.take(12_000)
                transcriptSource = "Reader Fallback"
            }
        }

        if (videoUrl.startsWith("http") && audioTranscriber != null) {
            onStatus("جارٍ تحميل فيديو Facebook وتفريغه بالذكاء الاصطناعي...")
            val bytes = runCatching {
                downloadMediaBytes(videoUrl, mapOf("User-Agent" to DESKTOP_UA), maxAudioBytes)
            }.getOrNull()
            if (bytes != null && bytes.size > 2048) {
                val aiText = try {
                    audioTranscriber(bytes, "video/mp4")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    aiNote = e.localizedMessage.orEmpty()
                    null
                }
                if (!aiText.isNullOrBlank()) {
                    transcriptText = aiText
                    transcriptSource = "AI Speech-to-Text"
                }
            }
        }

        val updatedItem = item.copy(
            title = if (description.isNotBlank() && title.startsWith("Facebook")) description.lineSequence().firstOrNull()?.take(75).orEmpty().ifBlank { title } else title,
            url = resolvedUrl,
            author = author,
            thumbnailUrl = thumbUrl
        )

        val sb = StringBuilder()
        sb.appendLine("Platform: Facebook")
        if (author.isNotBlank()) sb.appendLine("Author / Page: $author")
        sb.appendLine("Title: ${updatedItem.title}")
        sb.appendLine("URL: $resolvedUrl")
        if (description.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Post / Description Text:")
            sb.appendLine(description.take(12_000))
        }

        return if (transcriptText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Transcript (AI Speech-to-Text):")
            sb.appendLine(transcriptText)
            FetchedVideoContent(
                item = updatedItem,
                extractedText = sb.toString().trim(),
                hasRealTranscript = true,
                wordCount = countWords(transcriptText),
                transcriptSource = "AI Speech-to-Text",
                note = "Source: AI Speech-to-Text"
            )
        } else {
            val bodyWords = countWords(description)
            val hasUseful = description.isNotBlank() || !updatedItem.title.startsWith("Facebook")
            sb.appendLine()
            sb.appendLine("[NOTE: Facebook public audio stream was not exposed (${aiNote.ifBlank { "login required or no public video track" }}). Content above uses real public post text/metadata.]")
            FetchedVideoContent(
                item = updatedItem,
                extractedText = if (hasUseful) sb.toString().trim() else "",
                hasRealTranscript = false,
                wordCount = bodyWords,
                transcriptSource = transcriptSource.ifBlank { if (bodyWords > 0) "Post / Metadata" else "" },
                note = aiNote.ifBlank { "Facebook audio unavailable publicly; used post text/metadata." }
            )
        }
    }

    // --- X (Twitter) ---

    private suspend fun fetchXContent(
        item: VideoItem,
        maxAudioBytes: Int,
        audioTranscriber: (suspend (ByteArray, String) -> String)?,
        onStatus: (String) -> Unit
    ): FetchedVideoContent {
        val statusMatch = X_STATUS_REGEX.find(item.url)
        val userHandle = statusMatch?.groupValues?.get(1).orEmpty()
        val statusId = statusMatch?.groupValues?.get(2).orEmpty()
        val canonicalUrl = if (userHandle.isNotBlank() && statusId.isNotBlank()) {
            "https://x.com/$userHandle/status/$statusId"
        } else {
            item.url
        }

        var title = item.title
        var author = item.author.ifBlank { if (userHandle.isNotBlank()) "@$userHandle" else "" }
        var postText = ""
        var statsLine = ""
        var thumbUrl = item.thumbnailUrl
        var videoUrl = ""
        var transcriptText = ""
        var sourceLabel = ""
        var aiNote = ""

        onStatus("جارٍ جلب محتوى منشور X...")

        // 1) Public FxTwitter JSON API (returns full post text, X Articles, media URLs, stats)
        if (userHandle.isNotBlank() && statusId.isNotBlank()) {
            val fxJson = fetchJson("https://api.fxtwitter.com/$userHandle/status/$statusId")
            val tweet = fxJson?.optJSONObject("tweet")
            if (tweet != null) {
                val txt = tweet.optString("text").trim()
                val articleTitle = tweet.optJSONObject("article")?.optString("title").orEmpty().trim()
                if (articleTitle.isNotBlank()) title = articleTitle
                if (txt.isNotBlank()) {
                    postText = txt
                    sourceLabel = "X Post (Public API)"
                }
                val authorObj = tweet.optJSONObject("author")
                if (authorObj != null) {
                    val name = authorObj.optString("name").trim()
                    val screen = authorObj.optString("screen_name").trim()
                    author = listOfNotNull(
                        name.takeIf { it.isNotBlank() },
                        screen.takeIf { it.isNotBlank() }?.let { "(@$it)" }
                    ).joinToString(" ").ifBlank { author }
                }
                val likes = tweet.optInt("likes", 0)
                val replies = tweet.optInt("replies", 0)
                val retweets = tweet.optInt("retweets", 0)
                if (likes > 0 || replies > 0 || retweets > 0) {
                    statsLine = "Likes: $likes | Reposts: $retweets | Replies: $replies"
                }
                val videos = tweet.optJSONObject("media")?.optJSONArray("videos")
                if (videos != null && videos.length() > 0) {
                    val firstVid = videos.optJSONObject(0)
                    videoUrl = firstVid?.optString("url").orEmpty()
                    if (thumbUrl.isBlank()) thumbUrl = firstVid?.optString("thumbnail_url").orEmpty()
                }
                if (thumbUrl.isBlank()) {
                    thumbUrl = tweet.optJSONObject("media")?.optJSONArray("photos")
                        ?.optJSONObject(0)?.optString("url").orEmpty()
                }
            }
        }

        // 2) Official public oEmbed fallback
        if (postText.isBlank()) {
            val encoded = URLEncoder.encode(canonicalUrl, "UTF-8")
            val oembed = fetchJson("https://publish.twitter.com/oembed?omit_script=true&url=$encoded")
            if (oembed != null) {
                val authorName = oembed.optString("author_name").trim()
                if (authorName.isNotBlank()) author = authorName
                val rawHtml = oembed.optString("html")
                val cleaned = decodeHtmlEntities(
                    rawHtml
                        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                        .replace(Regex("<[^>]+>"), " ")
                ).replace(Regex("[ \\t]+"), " ").trim()
                if (cleaned.isNotBlank()) {
                    postText = cleaned
                    sourceLabel = "X Post (oEmbed)"
                }
            }
        }

        // 3) Reader fallback (r.jina.ai) if still empty
        if (postText.isBlank() && SearchEngineHelper.isSafePublicUrl(canonicalUrl)) {
            val readerText = runCatching {
                fetchText("https://r.jina.ai/$canonicalUrl", mapOf("Accept" to "text/plain"))
            }.getOrNull()?.trim().orEmpty()
            val cleanedReader = cleanJinaReaderOutput(readerText)
            if (cleanedReader.isNotBlank()) {
                postText = cleanedReader.take(12_000)
                sourceLabel = "Reader Fallback"
            }
        }

        // 4) If public video URL exists, download & transcribe with AI
        if (videoUrl.startsWith("http") && audioTranscriber != null) {
            onStatus("جارٍ تحميل فيديو X وتفريغه بالذكاء الاصطناعي...")
            val bytes = runCatching {
                downloadMediaBytes(videoUrl, mapOf("User-Agent" to DESKTOP_UA), maxAudioBytes)
            }.getOrNull()
            if (bytes != null && bytes.size > 2048) {
                val aiText = try {
                    audioTranscriber(bytes, "video/mp4")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    aiNote = e.localizedMessage.orEmpty()
                    null
                }
                if (!aiText.isNullOrBlank()) {
                    transcriptText = aiText
                    sourceLabel = if (postText.isNotBlank()) "X Post + AI Speech-to-Text" else "AI Speech-to-Text"
                }
            }
        }

        val updatedItem = item.copy(
            title = if (postText.isNotBlank() && title.startsWith("X Post")) postText.lineSequence().firstOrNull()?.take(75).orEmpty().ifBlank { title } else title,
            url = canonicalUrl,
            author = author,
            thumbnailUrl = thumbUrl
        )

        val sb = StringBuilder()
        sb.appendLine("Platform: X (Twitter)")
        if (author.isNotBlank()) sb.appendLine("Author: $author")
        if (statsLine.isNotBlank()) sb.appendLine(statsLine)
        sb.appendLine("URL: $canonicalUrl")
        if (postText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Post Text:")
            sb.appendLine(postText.take(12_000))
        }

        return if (transcriptText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Video Transcript (AI Speech-to-Text):")
            sb.appendLine(transcriptText)
            val combinedWords = countWords(postText) + countWords(transcriptText)
            FetchedVideoContent(
                item = updatedItem,
                extractedText = sb.toString().trim(),
                hasRealTranscript = true,
                wordCount = combinedWords,
                transcriptSource = sourceLabel,
                note = "Source: $sourceLabel"
            )
        } else {
            val postWords = countWords(postText)
            val hasUseful = postWords > 0
            if (!hasUseful) {
                sb.appendLine()
                sb.appendLine("[NOTE: Could not extract public post text from X (${aiNote.ifBlank { "restricted or unavailable" }}).]")
            }
            FetchedVideoContent(
                item = updatedItem,
                extractedText = if (hasUseful) sb.toString().trim() else "",
                hasRealTranscript = postWords >= 8,
                wordCount = postWords,
                transcriptSource = sourceLabel.ifBlank { if (hasUseful) "X Post" else "" },
                note = if (sourceLabel.isNotBlank()) "Source: $sourceLabel" else aiNote.ifBlank { "X post text unavailable publicly." }
            )
        }
    }

    // --- Resilient Multi-Query / Multi-Engine Search (via SearchEngineHelper) ---

    private suspend fun searchWithFallbackQueries(
        platform: VideoPlatform,
        queries: List<String>,
        filter: (String) -> Boolean,
        fallbackFilter: ((String) -> Boolean)? = null,
        page: Int = 1,
        languageCode: String = "en",
        searchApiProvider: SearchApiProvider = SearchApiProvider.AUTO_FREE,
        searchApiKey: String = ""
    ): VideoSearchPage = coroutineScope {
        val safePage = page.coerceAtLeast(1)
        val acceptLang = if (languageCode == "ar") "ar,en-US;q=0.9,en;q=0.8" else "$languageCode,en-US;q=0.9,en;q=0.8"
        val collected = mutableListOf<VideoItem>()
        val fallbackCollected = mutableListOf<VideoItem>()
        val seenIds = mutableSetOf<String>()
        val seenFallbackIds = mutableSetOf<String>()
        var hadFullRawPage = false

        fun addItems(target: MutableList<VideoItem>, seen: MutableSet<String>, items: List<VideoItem>) {
            for (item in items) {
                if (seen.add(item.id)) {
                    target.add(item)
                    if (target.size >= 16) return
                }
            }
        }

        // Launch all fallback queries in parallel (fastMode = true) so TikTok/IG/FB/X respond in ~3-6s instead of 36-60s!
        val useExternalApi = searchApiProvider != SearchApiProvider.AUTO_FREE && searchApiKey.isNotBlank()
        val parallelResults: List<List<RawSearchResult>> = queries.map { q ->
            async(Dispatchers.IO) {
                withTimeoutOrNull(if (useExternalApi) 6_000L else 5_200L) {
                    val apiHits = if (useExternalApi) {
                        WebService.searchViaExternalApi(
                            provider = searchApiProvider,
                            apiKey = searchApiKey.trim(),
                            query = q,
                            page = safePage,
                            langCode = languageCode,
                            count = 12
                        )
                    } else {
                        emptyList()
                    }
                    if (apiHits.isNotEmpty()) {
                        apiHits
                    } else {
                        SearchEngineHelper.searchPage(
                            query = q,
                            page = safePage,
                            acceptLang = acceptLang,
                            desiredCount = 12,
                            fastMode = true,
                            fetcher = { url, headers -> runCatching { fetchSearchText(url, headers) }.getOrNull() }
                        )
                    }
                }.orEmpty()
            }
        }.awaitAll()

        parallelResults.forEach { raw ->
            if (raw.size >= 8) hadFullRawPage = true
            addItems(collected, seenIds, buildSearchItems(platform, raw, filter))
            if (fallbackFilter != null && collected.size < 4 && fallbackCollected.size < SearchEngineHelper.RESULTS_PER_PAGE) {
                addItems(fallbackCollected, seenFallbackIds, buildSearchItems(platform, raw, fallbackFilter))
            }
        }

        val finalList = if (collected.isNotEmpty()) collected else fallbackCollected
        val pageItems = finalList.take(SearchEngineHelper.RESULTS_PER_PAGE)
        val hasNext = finalList.size > SearchEngineHelper.RESULTS_PER_PAGE ||
            (pageItems.isNotEmpty() && (hadFullRawPage || pageItems.size >= 7))
        VideoSearchPage(
            results = pageItems,
            page = safePage,
            hasNextPage = hasNext
        )
    }

    private fun buildSearchItems(
        platform: VideoPlatform,
        candidates: List<RawSearchResult>,
        filter: (String) -> Boolean
    ): List<VideoItem> {
        val out = mutableListOf<VideoItem>()
        val seen = mutableSetOf<String>()

        for (res in candidates) {
            val rawTarget = res.url
            if (!filter(rawTarget)) continue
            val targetUrl = normalizeVideoUrl(platform, rawTarget)
            val id = buildStableId(platform, targetUrl)
            if (!seen.add(id)) continue
            val title = SearchEngineHelper.stripTags(res.title)
            val snippet = SearchEngineHelper.stripTags(res.snippet)
            val author = extractAuthorFromUrl(platform, targetUrl)
                .ifBlank { extractAuthorFromSnippet(platform, title, snippet) }
            out.add(
                VideoItem(
                    id = id,
                    platform = platform,
                    title = title.ifBlank { defaultTitleForUrl(platform, id, targetUrl) },
                    url = targetUrl,
                    author = author,
                    snippet = snippet
                )
            )
            if (out.size >= 16) break
        }
        return out
    }

    // --- Helpers ---

    internal fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    private fun cleanJinaReaderOutput(raw: String): String {
        if (raw.isBlank()) return ""
        return raw.lines()
            .dropWhile {
                it.startsWith("Title:", ignoreCase = true) ||
                    it.startsWith("URL Source:", ignoreCase = true) ||
                    it.startsWith("Markdown Content:", ignoreCase = true) ||
                    it.startsWith("Published Time:", ignoreCase = true) ||
                    it.isBlank()
            }
            .joinToString("\n")
            .trim()
    }

    internal fun detectPlatform(url: String): VideoPlatform? = when {
        url.contains("youtube.com", true) || url.contains("youtu.be", true) -> VideoPlatform.YOUTUBE
        url.contains("tiktok.com", true) -> VideoPlatform.TIKTOK
        url.contains("instagram.com", true) -> VideoPlatform.INSTAGRAM
        url.contains("facebook.com", true) || url.contains("fb.watch", true) || url.contains("fb.com", true) -> VideoPlatform.FACEBOOK
        url.contains("x.com", true) || url.contains("twitter.com", true) || url.contains("fxtwitter.com", true) || url.contains("vxtwitter.com", true) -> VideoPlatform.X
        else -> null
    }

    internal fun normalizeVideoUrl(platform: VideoPlatform, url: String): String {
        val trimmed = url.trim()
        return when (platform) {
            VideoPlatform.TIKTOK -> {
                if (trimmed.contains("/video/")) trimmed.substringBefore('?') else trimmed
            }
            VideoPlatform.INSTAGRAM -> {
                val base = trimmed.substringBefore('?')
                val code = IG_CODE_REGEX.find(base)?.groupValues?.get(1)
                if (!code.isNullOrBlank() && base.contains("/share/")) {
                    "https://www.instagram.com/reel/$code/"
                } else {
                    base
                }
            }
            VideoPlatform.X -> {
                val m = X_STATUS_REGEX.find(trimmed)
                if (m != null) "https://x.com/${m.groupValues[1]}/status/${m.groupValues[2]}" else trimmed.substringBefore('?')
            }
            VideoPlatform.FACEBOOK -> {
                if (trimmed.contains("watch", true) && trimmed.contains("v=")) trimmed else trimmed.substringBefore('?')
            }
            else -> trimmed
        }
    }

    private fun extractAuthorFromUrl(platform: VideoPlatform, url: String): String = when (platform) {
        VideoPlatform.TIKTOK -> Regex("""tiktok\.com/(@[^/?]+)""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1).orEmpty()
        VideoPlatform.X -> X_STATUS_REGEX.find(url)?.groupValues?.get(1)?.takeIf { it.isNotBlank() && !it.equals("i", true) }?.let { "@$it" }.orEmpty()
        VideoPlatform.FACEBOOK -> Regex("""facebook\.com/([^/?]+)/videos/""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.get(1)?.takeIf { !it.equals("watch", true) && !it.equals("share", true) }.orEmpty()
        else -> ""
    }

    private fun extractAuthorFromSnippet(platform: VideoPlatform, title: String, snippet: String): String {
        if (platform == VideoPlatform.INSTAGRAM) {
            val fromTitle = Regex("""\(@([A-Za-z0-9_.]+)\)""").find(title)?.groupValues?.get(1)
                ?: Regex("""^([A-Za-z0-9_.]+)\s+on Instagram""", RegexOption.IGNORE_CASE).find(title)?.groupValues?.get(1)
                ?: Regex("""@([A-Za-z0-9_.]+)""").find(snippet)?.groupValues?.get(1)
            if (!fromTitle.isNullOrBlank()) return "@$fromTitle"
        }
        return ""
    }

    private fun extractYouTubeId(url: String): String? {
        for (regex in YT_ID_PATTERNS) {
            val match = regex.find(url)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    internal fun buildStableId(platform: VideoPlatform, url: String): String = when (platform) {
        VideoPlatform.YOUTUBE -> extractYouTubeId(url) ?: url.hashCode().toUInt().toString(16)
        VideoPlatform.TIKTOK -> TIKTOK_VIDEO_REGEX.find(url)?.groupValues?.get(1) ?: url.hashCode().toUInt().toString(16)
        VideoPlatform.INSTAGRAM -> IG_CODE_REGEX.find(url)?.groupValues?.get(1) ?: url.hashCode().toUInt().toString(16)
        VideoPlatform.FACEBOOK -> FB_ID_REGEX.find(url)?.groupValues?.get(1) ?: url.hashCode().toUInt().toString(16)
        VideoPlatform.X -> X_STATUS_REGEX.find(url)?.groupValues?.get(2) ?: url.hashCode().toUInt().toString(16)
    }

    private fun defaultTitleForUrl(platform: VideoPlatform, id: String, url: String): String = when (platform) {
        VideoPlatform.YOUTUBE -> "YouTube Video ($id)"
        VideoPlatform.TIKTOK -> "TikTok Video ($id)"
        VideoPlatform.INSTAGRAM -> "Instagram Reel ($id)"
        VideoPlatform.FACEBOOK -> "Facebook Post ($id)"
        VideoPlatform.X -> "X Post ($id)"
    }

    private fun readRunsOrSimple(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.trim()
    }

    private fun extractJsonAssignment(html: String, marker: String): String? {
        val markerIdx = html.indexOf(marker)
        if (markerIdx < 0) return null
        val start = html.indexOf('{', markerIdx + marker.length)
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until html.length) {
            val ch = html[i]
            if (inString) {
                if (escaped) escaped = false
                else if (ch == '\\') escaped = true
                else if (ch == '"') inString = false
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return html.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun extractMetaTag(html: String, name: String): String? {
        val escaped = Regex.escape(name)
        val r1 = Regex(OG_META_TEMPLATE.format(escaped), RegexOption.IGNORE_CASE)
        val r2 = Regex(OG_META_REV_TEMPLATE.format(escaped), RegexOption.IGNORE_CASE)
        val raw = r1.find(html)?.groupValues?.get(1) ?: r2.find(html)?.groupValues?.get(1) ?: return null
        return decodeHtmlEntities(raw).trim()
    }

    private fun parseWebVtt(vtt: String, startSec: Long? = null, endSec: Long? = null): String {
        val useFilter = (startSec != null && startSec > 0L) || (endSec != null && endSec > 0L)
        if (!useFilter) {
            return vtt.lines()
                .map { it.trim() }
                .filter {
                    it.isNotBlank() &&
                        !it.startsWith("WEBVTT", true) &&
                        !it.contains("-->") &&
                        !it.matches(Regex("^\\d+$"))
                }
                .distinct()
                .joinToString(" ")
                .replace(Regex("<[^>]+>"), "")
                .trim()
        }

        val collected = mutableListOf<String>()
        var currentInRange = true
        for (rawLine in vtt.lines()) {
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith("WEBVTT", true) || line.matches(Regex("^\\d+$"))) continue
            if (line.contains("-->")) {
                val cueStart = parseVttSeconds(line.substringBefore("-->").trim())
                currentInRange = (startSec == null || cueStart >= startSec) &&
                    (endSec == null || endSec <= 0L || cueStart <= endSec)
                continue
            }
            if (currentInRange) {
                val cleaned = line.replace(Regex("<[^>]+>"), "").trim()
                if (cleaned.isNotBlank() && (collected.isEmpty() || collected.last() != cleaned)) {
                    collected.add(cleaned)
                }
            }
        }
        return collected.joinToString(" ").trim()
    }

    private fun parseVttSeconds(ts: String): Long {
        val clean = ts.substringBefore(' ').substringBefore('.').substringBefore(',')
        val parts = clean.split(':').mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            2 -> parts[0] * 60L + parts[1]
            1 -> parts[0]
            else -> 0L
        }
    }

    private fun JSONObject.optCleanString(key: String): String =
        if (isNull(key)) "" else optString(key, "").trim()

    private fun decodeHtmlEntities(s: String): String = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }
        .replace(Regex("&#(\\d+);")) { m ->
            val cp = m.groupValues[1].toIntOrNull()
            if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
        }

    private fun formatDuration(totalSec: Long): String {
        if (totalSec <= 0L) return ""
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.US, h, m, s) else "%d:%02d".format(Locale.US, m, s)
    }

    private fun formatTimestamp(totalSec: Long): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return "%02d:%02d".format(Locale.US, m, s)
    }

    private fun fetchJson(url: String): JSONObject? {
        val body = runCatching { fetchText(url) }.getOrNull() ?: return null
        return runCatching { JSONObject(body) }.getOrNull()
    }

    private fun fetchText(url: String, extraHeaders: Map<String, String> = emptyMap()): String? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        return executeWithFallback(builder.build()) { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    private fun fetchSearchText(url: String, extraHeaders: Map<String, String> = emptyMap()): String? {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Upgrade-Insecure-Requests", "1")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        val req = builder.build()
        return try {
            searchClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        } catch (e: Exception) {
            if (e is SSLException || e is ProtocolException || e is SocketTimeoutException || e is java.io.EOFException) {
                http1FallbackClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            } else {
                null
            }
        }
    }

    private fun fetchTextFinalUrlAndCookies(url: String): Triple<String, String?, String> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .build()
        return executeWithFallback(req) { resp ->
            val cookies = resp.headers("Set-Cookie")
                .map { it.substringBefore(';').trim() }
                .filter { it.isNotBlank() }
                .joinToString("; ")
            Triple(
                resp.request.url.toString(),
                if (resp.isSuccessful) resp.body?.string() else null,
                cookies
            )
        }
    }

    private fun downloadMediaBytes(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int
    ): ByteArray? {
        if (!SearchEngineHelper.isSafePublicUrl(url)) return null
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return executeWithFallback(builder.build()) { resp ->
            if (!resp.isSuccessful) return@executeWithFallback null
            val contentLength = resp.body?.contentLength() ?: -1L
            if (contentLength > maxBytes) return@executeWithFallback null
            val input = resp.body?.byteStream() ?: return@executeWithFallback null
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (total <= maxBytes) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return@executeWithFallback null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }

    private fun <T> executeWithFallback(req: Request, block: (okhttp3.Response) -> T): T {
        return try {
            client.newCall(req).execute().use(block)
        } catch (e: Exception) {
            if (e is SSLException || e is ProtocolException || e is SocketTimeoutException || e is java.io.EOFException) {
                http1FallbackClient.newCall(req).execute().use(block)
            } else {
                throw e
            }
        }
    }
}

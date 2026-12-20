package com.example

import com.example.data.ai.DeepResearchEngine
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.ResearchSource
import com.example.data.web.SearchEngineHelper
import com.example.data.web.WebPageItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQualityTest {

    @Test
    fun ddg_html_parser_handles_nested_extras_and_rejects_captcha() {
        val validHtml = """
            <div class="result results_links">
              <div class="result__body">
                <h2 class="result__title">
                  <a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fkotlin-coroutines&rut=123">Kotlin Coroutines Guide</a>
                </h2>
                <div class="result__extras"><div class="result__extras__url">example.org</div></div>
                <a class="result__snippet" href="#">Structured concurrency and Semaphore patterns in Kotlin.</a>
              </div>
            </div>
            <div class="result results_links">
              <div class="result__body">
                <a href="https://docs.python.org/3/" class="result__a">Python Docs</a>
                <div class="result__snippet">Official Python documentation and tutorials.</div>
              </div>
            </div>
        """.trimIndent()

        val parsed = SearchEngineHelper.parseDuckDuckGoHtml(validHtml)
        assertEquals(2, parsed.size)
        assertEquals("https://example.org/kotlin-coroutines", parsed[0].url)
        assertEquals("Kotlin Coroutines Guide", parsed[0].title)
        assertTrue(parsed[0].snippet.contains("Structured concurrency"))
        assertEquals("https://docs.python.org/3/", parsed[1].url)
        assertEquals("Python Docs", parsed[1].title)

        val captchaHtml = """<div class="anomaly-modal">Unfortunately, bots use DuckDuckGo</div>"""
        assertTrue(SearchEngineHelper.parseDuckDuckGoHtml(captchaHtml).isEmpty())
    }

    @Test
    fun bing_yahoo_and_mojeek_parsers_extract_clean_links_and_unwrap_redirects() {
        val bingHtml = """
            <ol id="b_results">
              <li class="b_algo">
                <h2><a href="https://www.bing.com/ck/a?!&&u=a1aHR0cHM6Ly9kZXZlbG9wZXIuYW5kcm9pZC5jb20vY29tcG9zZQ&ntb=1">Jetpack Compose Overview</a></h2>
                <div class="b_caption"><ul><li>Nested sitelink</li></ul><p>Modern declarative UI toolkit for Android.</p></div>
              </li>
              <li class="b_algo">
                <h2><a href="https://www.bing.com/aclick?ld=ad">Sponsored Ad</a></h2>
                <p>Ad description</p>
              </li>
            </ol>
        """.trimIndent()
        val bingParsed = SearchEngineHelper.parseBingHtml(bingHtml)
        assertEquals(1, bingParsed.size)
        assertEquals("https://developer.android.com/compose", bingParsed[0].url)
        assertEquals("Jetpack Compose Overview", bingParsed[0].title)
        assertTrue(bingParsed[0].snippet.contains("declarative UI"))

        val yahooHtml = """
            <div class="dd algo algo-sr">
              <div class="compTitle"><h3 class="title"><a href="https://r.search.yahoo.com/_ylt=abc/RU=https%3a%2f%2fkotlinlang.org%2fdocs%2f/RK=2">Kotlin Documentation</a></h3></div>
              <div class="compText"><p>Official reference for the Kotlin programming language.</p></div>
            </div>
        """.trimIndent()
        val yahooParsed = SearchEngineHelper.parseYahooHtml(yahooHtml)
        assertEquals(1, yahooParsed.size)
        assertEquals("https://kotlinlang.org/docs/", yahooParsed[0].url)
        assertEquals("Kotlin Documentation", yahooParsed[0].title)

        val mojeekHtml = """
            <ul class="results-standard">
              <li>
                <a class="title" href="https://rust-lang.org/">Rust Programming Language</a>
                <p class="s">A language empowering everyone to build reliable software.</p>
              </li>
            </ul>
        """.trimIndent()
        val mojeekParsed = SearchEngineHelper.parseMojeekHtml(mojeekHtml)
        assertEquals(1, mojeekParsed.size)
        assertEquals("https://rust-lang.org/", mojeekParsed[0].url)
    }

    @Test
    fun word_boundary_blocks_short_token_substrings_and_requires_multi_keyword_coverage() {
        val fakeResultsHtml = """
            <ul class="results-standard">
              <li>
                <a class="title" href="https://email-waiting.example.com/login">Just a moment...</a>
                <p class="s">Please enable cookies.</p>
              </li>
              <li>
                <a class="title" href="https://example.org/waitlist-email">Join the email waitlist today</a>
                <p class="s">Sign up for daily email tips and updates.</p>
              </li>
              <li>
                <a class="title" href="https://example.org/daily-news">Daily newsletter about cooking recipes</a>
                <p class="s">Cooking tips in your inbox.</p>
              </li>
              <li>
                <a class="title" href="https://ai-research.example.org/agents">Modern AI Agents Architecture</a>
                <p class="s">How autonomous AI agents plan and verify multi-step tasks.</p>
              </li>
            </ul>
        """.trimIndent()

        val results = SearchEngineHelper.searchPage(
            query = "AI agents",
            page = 1,
            fetcher = { url, _ ->
                if (url.contains("mojeek.com")) fakeResultsHtml else ""
            }
        )

        assertEquals(1, results.size)
        assertEquals("https://ai-research.example.org/agents", results[0].url)
        assertFalse(results.any { it.url.contains("waitlist-email") })
        assertFalse(results.any { it.url.contains("daily-news") })
    }

    @Test
    fun arabic_stem_normalization_matches_proclitics_and_definite_article() {
        val arabicHtml = """
            <ul class="results-standard">
              <li>
                <a class="title" href="https://ar-science.example.org/ai-med">تطبيقات الذكاء الاصطناعي في الطب الحديث</a>
                <p class="s">دراسة شاملة حول استخدام الخوارزميات الطبية في تشخيص الأمراض بدقة عالية.</p>
              </li>
              <li>
                <a class="title" href="https://random.example.org/sports">نتائج مباريات كرة القدم اليوم</a>
                <p class="s">ملخص الأهداف والبطولات المحلية والعالمية.</p>
              </li>
            </ul>
        """.trimIndent()

        val results = SearchEngineHelper.searchPage(
            query = "والذكاء الاصطناعي في الطب",
            page = 1,
            fetcher = { url, _ ->
                if (url.contains("mojeek.com")) arabicHtml else ""
            }
        )

        assertEquals(1, results.size)
        assertEquals("https://ar-science.example.org/ai-med", results[0].url)
    }

    @Test
    fun deep_research_helpers_parse_queries_diversify_domains_and_guarantee_references() {
        val engine = DeepResearchEngine(MultiProviderAiClient())

        val jsonQueries = """
            ```json
            [
              "solid state battery energy density 2025",
              "Toyota QuantumScape solid state commercialization",
              "solid state battery challenges manufacturing cost"
            ]
            ```
        """.trimIndent()
        val planned = engine.parsePlannedQueries(jsonQueries, "solid state batteries", limit = 4)
        assertEquals(4, planned.size)
        assertEquals("solid state batteries", planned[0])
        assertTrue(planned.contains("solid state battery energy density 2025"))

        val q1 = listOf(
            WebPageItem("1", "A1", "https://domain-a.com/1", "domain-a.com", "Rich detailed snippet over fifty characters long here"),
            WebPageItem("2", "A2", "https://domain-a.com/2", "domain-a.com", "Rich detailed snippet over fifty characters long here"),
            WebPageItem("3", "A3", "https://domain-a.com/3", "domain-a.com", "Rich detailed snippet over fifty characters long here"),
            WebPageItem("4", "B1", "https://domain-b.com/1", "domain-b.com", "Second independent domain overview")
        )
        val q2 = listOf(
            WebPageItem("4b", "B1", "https://domain-b.com/1#top", "domain-b.com", "Duplicate hash stripped"),
            WebPageItem("5", "C1", "https://domain-c.com/1", "domain-c.com", "Third independent domain overview")
        )
        val selected = engine.selectTopResearchCandidates(null, listOf(q1, q2), maxSources = 4)
        assertEquals(4, selected.size)
        assertTrue(selected.count { it.domain == "domain-a.com" } <= 2)
        assertTrue(selected.any { it.domain == "domain-b.com" })
        assertTrue(selected.any { it.domain == "domain-c.com" })

        val reportWithoutUrls = "# Summary\nSolid-state batteries boost density [1]."
        val sources = listOf(
            ResearchSource(1, "Nature Energy Review", "https://nature.com/articles/123", "nature.com", "sn", "body", 100)
        )
        val withRefs = engine.ensureReferencesSection(reportWithoutUrls, sources, "References")
        assertTrue(withRefs.contains("## References"))
        assertTrue(withRefs.contains("[Nature Energy Review](https://nature.com/articles/123)"))
    }
}

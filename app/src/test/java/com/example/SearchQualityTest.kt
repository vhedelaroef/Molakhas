package com.example

import com.example.data.ai.DeepResearchEngine
import com.example.data.ai.MultiProviderAiClient
import com.example.data.ai.ResearchSource
import com.example.data.model.SourceTrustTier
import com.example.data.web.SearchEngineHelper
import com.example.data.web.SourceTrustClassifier
import com.example.data.web.WebPageItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
            ResearchSource(
                index = 1,
                title = "Nature Energy Review",
                url = "https://nature.com/articles/123",
                domain = "nature.com",
                snippet = "sn",
                extractedText = "body",
                wordCount = 100,
                trustTier = SourceTrustTier.VERIFIED_ACADEMIC,
                sourceEngine = "OpenAlex"
            )
        )
        val withRefs = engine.ensureReferencesSection(reportWithoutUrls, sources, "References")
        assertTrue(withRefs.contains("## References"))
        assertTrue(withRefs.contains("[Nature Energy Review](https://nature.com/articles/123)"))
        assertTrue(withRefs.contains("[Peer-Reviewed / Academic]"))
    }

    @Test
    fun openalex_crossref_arxiv_and_brave_parsers_extract_scholarly_and_web_results() {
        val openAlexJson = """
            {
              "results": [
                {
                  "id": "https://openalex.org/W123",
                  "title": "Large Language Models in Clinical Diagnosis",
                  "doi": "https://doi.org/10.1038/s41591-025-0001",
                  "publication_year": 2025,
                  "cited_by_count": 42,
                  "primary_location": {
                    "landing_page_url": "https://nature.com/articles/llm-clinical",
                    "source": { "display_name": "Nature Medicine" }
                  },
                  "abstract_inverted_index": {
                    "Clinical": [0],
                    "evaluations": [1],
                    "confirm": [2],
                    "diagnostic": [3],
                    "accuracy": [4]
                  }
                }
              ]
            }
        """.trimIndent()
        val openAlex = SearchEngineHelper.parseOpenAlexJson(openAlexJson)
        assertEquals(1, openAlex.size)
        assertEquals("https://nature.com/articles/llm-clinical", openAlex[0].url)
        assertEquals("OpenAlex", openAlex[0].sourceEngine)
        assertTrue(openAlex[0].snippet.contains("Nature Medicine"))
        assertTrue(openAlex[0].snippet.contains("Clinical evaluations confirm diagnostic accuracy"))

        val crossrefJson = """
            {
              "message": {
                "items": [
                  {
                    "DOI": "10.1109/TPAMI.2025.100",
                    "URL": "https://ieeexplore.ieee.org/document/100",
                    "title": ["Efficient Sparse Transformers"],
                    "container-title": ["IEEE TPAMI"],
                    "abstract": "<jats:p>We propose linear complexity attention layers.</jats:p>"
                  }
                ]
              }
            }
        """.trimIndent()
        val crossref = SearchEngineHelper.parseCrossrefJson(crossrefJson)
        assertEquals(1, crossref.size)
        assertEquals("https://ieeexplore.ieee.org/document/100", crossref[0].url)
        assertEquals("Crossref", crossref[0].sourceEngine)
        assertTrue(crossref[0].snippet.contains("IEEE TPAMI"))
        assertTrue(crossref[0].snippet.contains("linear complexity attention"))

        val arxivXml = """
            <feed>
              <entry>
                <id>http://arxiv.org/abs/2501.01234v1</id>
                <title>Reasoning in Multimodal Models</title>
                <summary>A systematic evaluation of multimodal reasoning chains.</summary>
              </entry>
            </feed>
        """.trimIndent()
        val arxiv = SearchEngineHelper.parseArxivXml(arxivXml)
        assertEquals(1, arxiv.size)
        assertEquals("http://arxiv.org/abs/2501.01234v1", arxiv[0].url)
        assertEquals("arXiv", arxiv[0].sourceEngine)

        val braveHtml = """
            <div class="snippet" data-pos="0">
              <a href="https://stanford.edu/ai-report">Annual AI Index Report</a>
              <div class="snippet-description">Comprehensive empirical tracking of AI capabilities.</div>
            </div>
        """.trimIndent()
        val brave = SearchEngineHelper.parseBraveHtml(braveHtml)
        assertEquals(1, brave.size)
        assertEquals("https://stanford.edu/ai-report", brave[0].url)
        assertEquals("Brave", brave[0].sourceEngine)
    }

    @Test
    fun source_trust_classifier_assigns_expected_verified_tiers() {
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, SourceTrustClassifier.classify("https://cs.stanford.edu/papers/1"))
        assertEquals(SourceTrustTier.ACADEMIC_PREPRINT, SourceTrustClassifier.classify("https://arxiv.org/abs/2401.0001"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://example.org/p", "OpenAlex"))
        assertEquals(SourceTrustTier.VERIFIED_OFFICIAL, SourceTrustClassifier.classify("https://www.nih.gov/research"))
        assertEquals(SourceTrustTier.VERIFIED_OFFICIAL, SourceTrustClassifier.classify("https://www.who.int/news-room"))
        assertEquals(SourceTrustTier.TRUSTED_ENCYCLOPEDIA, SourceTrustClassifier.classify("https://en.wikipedia.org/wiki/Kotlin"))
        assertEquals(SourceTrustTier.REPUTABLE_MEDIA, SourceTrustClassifier.classify("https://www.reuters.com/technology/ai"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://random-blog.example.com/post"))
    }

    @Test
    fun strict_verified_only_filters_unverified_domains_while_keeping_verified_sources() {
        val html = """
            <ul class="results-standard">
              <li>
                <a class="title" href="https://random-blog.example.com/quantum-tips">Quantum Computing Notes</a>
                <p class="s">Casual quantum computing overview on a personal blog.</p>
              </li>
              <li>
                <a class="title" href="https://mit.edu/quantum-computing-overview">Quantum Computing Research Overview</a>
                <p class="s">Peer-reviewed quantum computing foundations and fault tolerance.</p>
              </li>
              <li>
                <a class="title" href="https://www.reuters.com/science/quantum-computing-2025">Quantum Computing Breakthroughs</a>
                <p class="s">Verified reporting on quantum computing hardware advances.</p>
              </li>
            </ul>
        """.trimIndent()

        val verified = SearchEngineHelper.searchPage(
            query = "quantum computing",
            page = 1,
            strictVerifiedOnly = true,
            fetcher = { url, _ ->
                if (url.contains("mojeek.com")) html else ""
            }
        )

        assertEquals(2, verified.size)
        assertTrue(verified.all { it.trustTier.isVerified })
        assertFalse(verified.any { it.url.contains("random-blog.example.com") })
    }

    @Test
    fun deep_research_ranks_verified_academic_sources_above_generic_web() {
        val engine = DeepResearchEngine(MultiProviderAiClient())
        val mixedResults = listOf(
            WebPageItem(
                id = "generic",
                title = "AI Safety Blog Post",
                url = "https://generic-site.example.com/safety",
                domain = "generic-site.example.com",
                snippet = "Informal discussion about AI safety guidelines and alignment.",
                trustTier = SourceTrustTier.GENERAL_WEB,
                sourceEngine = "Mojeek"
            ),
            WebPageItem(
                id = "academic",
                title = "Formal Verification of AI Systems",
                url = "https://www.nature.com/articles/s41586-025-0001",
                domain = "nature.com",
                snippet = "Formal empirical evaluation of safety constraints in neural models.",
                trustTier = SourceTrustTier.VERIFIED_ACADEMIC,
                sourceEngine = "Nature"
            )
        )

        val selected = engine.selectTopResearchCandidates(null, listOf(mixedResults), maxSources = 2)
        assertEquals(2, selected.size)
        assertEquals("https://www.nature.com/articles/s41586-025-0001", selected[0].url)
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, selected[0].trustTier)
    }

    @Test
    fun deep_research_balanced_dossier_preserves_all_sources_within_budget() {
        val engine = DeepResearchEngine(MultiProviderAiClient())
        val longBody = "Research finding sentence about distributed systems. ".repeat(400)
        val sources = (1..10).map { idx ->
            ResearchSource(
                index = idx,
                title = "Source $idx",
                url = "https://example.org/paper-$idx",
                domain = "example.org",
                snippet = "Snippet $idx",
                extractedText = longBody,
                wordCount = 2400,
                trustTier = SourceTrustTier.VERIFIED_ACADEMIC,
                sourceEngine = "arXiv"
            )
        }

        val dossier = engine.buildBalancedDossier(sources = sources, maxTotalChars = 25_000)

        assertTrue(dossier.length <= 26_000)
        for (idx in 1..10) {
            assertTrue(
                "Expected dossier to include source [$idx]",
                dossier.contains("=== SOURCE [$idx] ===")
            )
        }
    }

    @Test
    fun deep_research_ensure_references_appends_only_missing_urls() {
        val engine = DeepResearchEngine(MultiProviderAiClient())
        val s1 = ResearchSource(
            index = 1,
            title = "First Study",
            url = "https://arxiv.org/abs/2501.00001",
            domain = "arxiv.org",
            snippet = "First snippet",
            extractedText = "First content",
            wordCount = 2,
            trustTier = SourceTrustTier.VERIFIED_ACADEMIC
        )
        val s2 = ResearchSource(
            index = 2,
            title = "Second Report",
            url = "https://www.reuters.com/tech/second-report",
            domain = "reuters.com",
            snippet = "Second snippet",
            extractedText = "Second content",
            wordCount = 2,
            trustTier = SourceTrustTier.REPUTABLE_MEDIA
        )
        val partialMarkdown = """
            # Report
            Key point backed by [1].

            ## References
            - **[1]** [First Study](https://arxiv.org/abs/2501.00001) — *arxiv.org*
        """.trimIndent()

        val completed = engine.ensureReferencesSection(
            markdown = partialMarkdown,
            sources = listOf(s1, s2),
            referencesHeading = "References"
        )

        assertTrue(completed.contains("### References (+)"))
        assertTrue(completed.contains("https://www.reuters.com/tech/second-report"))
        assertEquals(1, Regex("https://arxiv\\.org/abs/2501\\.00001").findAll(completed).count())
    }

    @Test
    fun all_languages_have_unique_codes_rtl_flags_and_valid_strings() {
        val langs = com.example.data.model.AppLanguage.entries
        val modernCount = langs.count { !it.isAncient }
        val ancientCount = langs.count { it.isAncient }
        assertTrue("Expected > 100 modern languages, got $modernCount", modernCount > 100)
        assertTrue("Expected >= 30 ancient languages, got $ancientCount", ancientCount >= 30)
        assertEquals(langs.size, langs.map { it.code }.toSet().size)

        val expectedRtl = setOf(
            com.example.data.model.AppLanguage.AR,
            com.example.data.model.AppLanguage.UR,
            com.example.data.model.AppLanguage.FA,
            com.example.data.model.AppLanguage.HE,
            com.example.data.model.AppLanguage.AR_EGY,
            com.example.data.model.AppLanguage.AR_MAG,
            com.example.data.model.AppLanguage.AR_LEV,
            com.example.data.model.AppLanguage.AR_GULF,
            com.example.data.model.AppLanguage.DV,
            com.example.data.model.AppLanguage.KS,
            com.example.data.model.AppLanguage.CKB,
            com.example.data.model.AppLanguage.PS,
            com.example.data.model.AppLanguage.SD,
            com.example.data.model.AppLanguage.UG,
            com.example.data.model.AppLanguage.YI,
            com.example.data.model.AppLanguage.AR_CLA,
            com.example.data.model.AppLanguage.HBO,
            com.example.data.model.AppLanguage.ARC,
            com.example.data.model.AppLanguage.SYC,
            com.example.data.model.AppLanguage.PHN,
            com.example.data.model.AppLanguage.OTA
        )
        assertEquals(expectedRtl, langs.filter { it.isRtl }.toSet())

        langs.forEach { lang ->
            val s = com.example.ui.i18n.stringsFor(lang)
            assertTrue("Blank tabSummarize for $lang", s.tabSummarize.isNotBlank())
            assertTrue("Blank tabWeb for $lang", s.tabWeb.isNotBlank())
            assertTrue("Blank tierAcademic for $lang", s.research.tierAcademic.isNotBlank())
            assertTrue("Blank tierWeb for $lang", s.research.tierWeb.isNotBlank())
            assertTrue("Blank groupedByTrustHint for $lang", s.research.groupedByTrustHint.isNotBlank())
            assertTrue("Blank aiChat title for $lang", s.aiChat.assistantTitle.isNotBlank())
            assertTrue("Blank savedChatsTitle for $lang", s.aiChat.savedChatsTitle.isNotBlank())
        }
    }

    @Test
    fun ai_chatbot_quick_question_classifier_routes_fast_vs_web() {
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("hi"))
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("ما عاصمة فرنسا؟"))
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("25 * 14 + 3"))
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("Define photosynthesis briefly"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("latest AI news 2026"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("أحدث أسعار الذهب اليوم"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("Summarize this file", attachmentContext = "Some doc"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("compare in depth these frameworks"))
        assertEquals(3, com.example.data.ai.AiChatBotService.suggestFollowUpPrompts("Short reply", isArabic = false).size)
        assertTrue(com.example.data.model.AppLanguage.AR_EGY.usesArabicUi)
        assertTrue(com.example.data.model.AppLanguage.AR_CLA.usesArabicUi)
        assertFalse(com.example.data.model.AppLanguage.FA.usesArabicUi)
        assertFalse(com.example.data.model.AppLanguage.HE.usesArabicUi)
        assertFalse(com.example.data.model.AppLanguage.UR.usesArabicUi)
        assertFalse(com.example.data.model.AppLanguage.EN.usesArabicUi)
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("what do you know about gravity?"))
        assertTrue(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("ما السبب الرئيسي للظاهرة؟"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("who is the OpenAI CEO?"))
        assertFalse(com.example.data.ai.AiChatBotService.isQuickSimpleQuestion("من هو رئيس مصر؟"))
        assertEquals(754, com.example.ui.screens.parseVideoDurationSeconds("12:34"))
        assertEquals(3920, com.example.ui.screens.parseVideoDurationSeconds("1:05:20"))
        assertEquals(null, com.example.ui.screens.parseVideoDurationSeconds(""))
        val arPodcast = com.example.data.ai.StudyToolsService.parsePodcastTurns(
            scriptMarkdown = "**طارق:** أهلاً بكم في حلقة اليوم!\n**سلمى:** اليوم سنتحدث عن الذكاء الاصطناعي ببساطة [music].",
            hostAName = "طارق",
            hostBName = "سلمى"
        )
        assertEquals(2, arPodcast.size)
        assertEquals("طارق", arPodcast[0].speakerName)
        assertFalse(arPodcast[0].isHostB)
        assertEquals(com.example.data.model.GeminiVoice.PUCK, arPodcast[0].voice)
        assertFalse(arPodcast[0].text.contains("**"))
        assertFalse(arPodcast[0].text.contains("طارق"))
        assertEquals("سلمى", arPodcast[1].speakerName)
        assertTrue(arPodcast[1].isHostB)
        assertEquals(com.example.data.model.GeminiVoice.KORE, arPodcast[1].voice)
        assertFalse(arPodcast[1].text.contains("[music]"))
        val twoMalesCfg = com.example.data.model.PodcastConfig().withGenderMode(com.example.data.model.PodcastGenderMode.TWO_MALES)
        assertFalse(twoMalesCfg.hostAVoice.isFemale)
        assertFalse(twoMalesCfg.hostBVoice.isFemale)
        assertTrue(twoMalesCfg.hostAVoice != twoMalesCfg.hostBVoice)
        val (m1, m2) = twoMalesCfg.hostNames(isArabic = true)
        assertTrue(m1 != m2)
        val twoMalesTurns = com.example.data.ai.StudyToolsService.parsePodcastTurns(
            scriptMarkdown = "طارق: أهلاً يا كريم\nكريم: أهلاً بك يا طارق",
            hostAName = m1,
            hostBName = m2,
            hostAVoice = twoMalesCfg.hostAVoice,
            hostBVoice = twoMalesCfg.hostBVoice,
            hostAPitch = twoMalesCfg.hostPitches().first,
            hostBPitch = twoMalesCfg.hostPitches().second
        )
        assertEquals(2, twoMalesTurns.size)
        assertFalse(twoMalesTurns[0].isHostB)
        assertTrue(twoMalesTurns[1].isHostB)
        assertTrue(twoMalesTurns[0].devicePitch != twoMalesTurns[1].devicePitch)
        val twoFemalesCfg = com.example.data.model.PodcastConfig().withGenderMode(com.example.data.model.PodcastGenderMode.TWO_FEMALES)
        assertTrue(twoFemalesCfg.hostAVoice.isFemale)
        assertTrue(twoFemalesCfg.hostBVoice.isFemale)
        assertTrue(twoFemalesCfg.hostAVoice != twoFemalesCfg.hostBVoice)
        assertEquals(3, com.example.data.ai.AiChatBotService.suggestFollowUpPrompts("رد طويل " + "x".repeat(500), isArabic = true).size)
    }

    @Test
    fun ai_chat_serializer_round_trips_messages_and_trust_tiers() {
        val original = listOf(
            com.example.data.model.AiChatMessage(
                id = "u1",
                isUser = true,
                text = "What is quantum error correction?",
                timestampMillis = 1_700_000_000_000L
            ),
            com.example.data.model.AiChatMessage(
                id = "a1",
                isUser = false,
                text = "Surface codes protect logical qubits [1].",
                timestampMillis = 1_700_000_001_500L,
                usedWebSearch = true,
                responseTimeMs = 640L,
                modeTag = "WEB",
                sources = listOf(
                    com.example.data.model.AiChatSourceRef(
                        index = 1,
                        title = "Quantum Error Correction Review",
                        url = "https://arxiv.org/abs/2501.12345",
                        domain = "arxiv.org",
                        snippet = "Peer-reviewed survey on surface codes.",
                        trustTier = com.example.data.model.SourceTrustTier.VERIFIED_ACADEMIC
                    )
                )
            )
        )

        val encoded = com.example.data.local.AiChatSerializer.encode(original)
        val decoded = com.example.data.local.AiChatSerializer.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals(original[0].text, decoded[0].text)
        assertTrue(decoded[0].isUser)
        assertTrue(decoded[1].usedWebSearch)
        assertEquals(640L, decoded[1].responseTimeMs)
        assertEquals("WEB", decoded[1].modeTag)
        assertEquals(1, decoded[1].sources.size)
        assertEquals(
            com.example.data.model.SourceTrustTier.VERIFIED_ACADEMIC,
            decoded[1].sources[0].trustTier
        )
        assertEquals("https://arxiv.org/abs/2501.12345", decoded[1].sources[0].url)
    }

    @Test
    fun study_tools_parsers_extract_flashcards_quiz_and_mind_map() {
        val flashcardsRaw = """
            ```json
            [
              {"front": "What is Coroutines?", "back": "Lightweight concurrency framework in Kotlin."},
              {"front": "", "back": "Should be skipped"},
              {"front": "What is Room?", "back": "SQLite abstraction layer for Android."}
            ]
            ```
        """.trimIndent()
        val cards = com.example.data.ai.StudyToolsService.parseFlashcards(flashcardsRaw)
        assertEquals(2, cards.size)
        assertEquals("What is Coroutines?", cards[0].front)
        assertEquals("SQLite abstraction layer for Android.", cards[1].back)

        val quizRaw = """
            Here is your quiz:
            [
              {
                "question": "Which class stores UI state in MVVM?",
                "options": ["Activity", "ViewModel", "Manifest", "Resource"],
                "correctIndex": 1,
                "explanation": "ViewModel survives configuration changes."
              },
              {
                "question": "Out of bounds index clamps safely",
                "options": ["Yes", "No"],
                "correctIndex": 99,
                "explanation": "Clamped to lastIndex."
              }
            ]
        """.trimIndent()
        val quiz = com.example.data.ai.StudyToolsService.parseQuiz(quizRaw)
        assertEquals(2, quiz.size)
        assertEquals(1, quiz[0].correctIndex)
        assertEquals("ViewModel survives configuration changes.", quiz[0].explanation)
        assertEquals(1, quiz[1].correctIndex)

        val mindMapRaw = """
            ```json
            {
              "title": "Android Architecture",
              "children": [
                {"title": "UI Layer", "children": [{"title": "Jetpack Compose"}]},
                {"title": "Data Layer", "children": [{"title": "Room DB"}]}
              ]
            }
            ```
        """.trimIndent()
        val map = com.example.data.ai.StudyToolsService.parseMindMap(mindMapRaw, "Fallback")
        assertEquals("Android Architecture", map.title)
        assertEquals(2, map.children.size)
        assertEquals("Jetpack Compose", map.children[0].children[0].title)
        assertEquals("Room DB", map.children[1].children[0].title)

        val fallback = com.example.data.ai.StudyToolsService.parseMindMap("not valid json", "Fallback Topic")
        assertEquals("Fallback Topic", fallback.title)
        assertTrue(fallback.children.isEmpty())
    }

    @Test
    fun spaced_repetition_sm2_anki_csv_bibliography_and_glossary_work() {
        // SM-2 progression & reset on "Again"
        val now = 1_700_000_000_000L
        val firstGood = com.example.data.export.SpacedRepetitionMath.computeNext(2.5f, 0, 0, 4, now)
        assertEquals(1, firstGood.intervalDays)
        assertEquals(1, firstGood.repetitions)
        val secondGood = com.example.data.export.SpacedRepetitionMath.computeNext(
            firstGood.easeFactor, firstGood.intervalDays, firstGood.repetitions, 4, now
        )
        assertEquals(6, secondGood.intervalDays)
        assertEquals(2, secondGood.repetitions)
        val resetAgain = com.example.data.export.SpacedRepetitionMath.computeNext(
            secondGood.easeFactor, secondGood.intervalDays, secondGood.repetitions, 1, now
        )
        assertEquals(0, resetAgain.intervalDays)
        assertEquals(0, resetAgain.repetitions)

        // Anki CSV escaping
        val csv = com.example.data.export.AnkiExporter.toCsv(
            listOf(
                com.example.data.model.FlashcardItem("What is \"MVVM\"?", "Model, View, ViewModel")
            ),
            "Android Study"
        )
        assertTrue(csv.contains("#separator:Comma"))
        assertTrue(csv.contains("\"What is \"\"MVVM\"\"?\""))
        assertTrue(csv.contains("\"Model, View, ViewModel\""))
        assertTrue(csv.contains("Android_Study"))

        // Bibliography formatting (APA / MLA / IEEE)
        val src = listOf(
            com.example.data.model.AiChatSourceRef(
                index = 1,
                title = "Deep Residual Learning",
                url = "https://arxiv.org/abs/1512.03385",
                domain = "arxiv.org",
                trustTier = com.example.data.model.SourceTrustTier.VERIFIED_ACADEMIC
            )
        )
        assertTrue(
            com.example.data.export.BibliographyGenerator.format(src, com.example.data.model.BibliographyStyle.APA)
                .contains("arxiv.org. (n.d.). Deep Residual Learning.")
        )
        assertTrue(
            com.example.data.export.BibliographyGenerator.format(src, com.example.data.model.BibliographyStyle.MLA)
                .contains("\"Deep Residual Learning.\" arxiv.org,")
        )
        assertTrue(
            com.example.data.export.BibliographyGenerator.format(src, com.example.data.model.BibliographyStyle.IEEE)
                .contains("[1] \"Deep Residual Learning,\" arxiv.org. [Online].")
        )

        // Glossary JSON parsing
        val glossaryRaw = """
            ```json
            [
              {"term": "Coroutines", "definition": "Structured asynchronous programming in Kotlin.", "category": "Concept"},
              {"term": "1995", "definition": "Java release year.", "category": "Date"},
              {"term": "", "definition": "Empty term ignored"}
            ]
            ```
        """.trimIndent()
        val entries = com.example.data.ai.StudyToolsService.parseGlossary(glossaryRaw)
        assertEquals(2, entries.size)
        assertEquals("Coroutines", entries[0].term)
        assertEquals("Date", entries[1].category)
    }

    // ------------------------------------------------------------------
    // Full-text transcript (النص الكامل): serialize/parse + exporters
    // ------------------------------------------------------------------

    private fun sampleTranscript(): com.example.data.model.LoadedTranscript {
        val chunks = listOf(
            com.example.data.model.TranscriptChunk("الفصل الأول", "هذا هو النص الأول من الكتاب.\n\nفقرة ثانية هنا."),
            com.example.data.model.TranscriptChunk("Chapter 2 <Draft>", "Body with <tags> & \"quotes\" and **markdown**.")
        )
        val metas = chunks.map {
            com.example.data.model.TranscriptChunkMeta(
                title = it.title,
                wordCount = com.example.data.transcript.TranscriptStore.countWords(it.text),
                charCount = it.text.length
            )
        }
        return com.example.data.model.LoadedTranscript(
            meta = com.example.data.model.TranscriptMeta(
                id = "summary_7",
                title = "كتاب الاختبار",
                sourceLabel = "PDF • النطاق الكامل",
                wordCount = metas.sumOf { it.wordCount },
                charCount = metas.sumOf { it.charCount },
                chunks = metas,
                linkedSummaryId = 7L
            ),
            chunks = chunks
        )
    }

    @Test
    fun transcript_serialize_parse_roundtrip_preserves_chunks_and_arabic() {
        val original = listOf(
            com.example.data.model.TranscriptChunk("المقدمة", "نص عربي كامل هنا.\nسطر ثانٍ."),
            com.example.data.model.TranscriptChunk("Chapter 2", "English body text."),
            com.example.data.model.TranscriptChunk("", "بدون عنوان")
        )
        val serialized = com.example.data.transcript.TranscriptStore.serializeChunks(original)
        val parsed = com.example.data.transcript.TranscriptStore.parseSerialized(serialized)
        assertEquals(3, parsed.size)
        assertEquals("المقدمة", parsed[0].title)
        assertTrue(parsed[0].text.contains("نص عربي كامل هنا."))
        assertEquals("Chapter 2", parsed[1].title)
        assertEquals("English body text.", parsed[1].text.trim())
        assertEquals("", parsed[2].title)
        assertEquals(3, com.example.data.transcript.TranscriptStore.countWords("one two  three\nfour"))
        assertEquals(0, com.example.data.transcript.TranscriptStore.countWords("   \n "))
    }

    @Test
    fun transcript_exporters_plain_markdown_html_rtl_and_escaping() {
        val loaded = sampleTranscript()

        val plain = com.example.data.export.TranscriptExporter.buildPlainText(loaded)
        assertTrue(plain.contains("كتاب الاختبار"))
        assertTrue(plain.contains("الفصل الأول"))
        assertTrue(plain.contains("فقرة ثانية هنا"))

        val markdown = com.example.data.export.TranscriptExporter.buildMarkdown(loaded)
        assertTrue(markdown.startsWith("# كتاب الاختبار"))
        assertTrue(markdown.contains("## الفصل الأول"))
        assertTrue(markdown.contains("## Chapter 2 <Draft>"))

        val html = com.example.data.export.TranscriptExporter.buildHtml(loaded)
        assertTrue(html.contains("dir=\"rtl\""))
        assertTrue(html.contains("<h2>الفصل الأول</h2>"))
        // HTML-significant characters from the body must be escaped
        assertTrue(html.contains("&lt;tags&gt;"))
        assertTrue(html.contains("&amp;"))
        assertFalse(html.contains("<tags>"))

        assertTrue(com.example.data.export.TranscriptExporter.detectRtl("هذا نص عربي طويل بالكامل"))
        assertFalse(com.example.data.export.TranscriptExporter.detectRtl("This is a long English text"))
    }

    @Test
    fun transcript_docx_is_valid_zip_with_escaped_document_xml() {
        val loaded = sampleTranscript()
        val out = java.io.ByteArrayOutputStream()
        com.example.data.export.TranscriptExporter.exportDocx(out, loaded)

        val entries = mutableMapOf<String, String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertTrue(entries.containsKey("word/styles.xml"))

        val documentXml = entries.getValue("word/document.xml")
        assertTrue(documentXml.contains("كتاب الاختبار"))
        assertTrue(documentXml.contains("الفصل الأول"))
        // XML-significant characters must be escaped inside the document
        assertTrue(documentXml.contains("&lt;tags&gt;"))
        assertFalse(documentXml.contains("<w:t xml:space=\"preserve\">Body with <tags>"))
        assertTrue(documentXml.contains("Heading1"))
        assertTrue(documentXml.contains("Heading2"))
    }

    @Test
    fun transcript_legacy_from_source_context_is_marked_limited() {
        val legacy = com.example.data.transcript.TranscriptStore.legacyFromSourceContext(
            title = "Old Book",
            sourceLabel = "PDF",
            sourceContext = "نص مرجعي قديم محدود الحجم"
        )
        assertTrue(legacy != null)
        assertTrue(legacy!!.meta.isLegacyLimited)
        assertEquals(1, legacy.chunks.size)
        assertTrue(legacy.meta.wordCount > 0)

        val empty = com.example.data.transcript.TranscriptStore.legacyFromSourceContext(
            title = "Old Book",
            sourceLabel = "PDF",
            sourceContext = "   "
        )
        assertEquals(null, empty)
    }
}


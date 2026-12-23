package com.example

import com.example.data.model.SourceTrustTier
import com.example.data.web.SearchEngineHelper
import com.example.data.web.SourceTrustClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceTrustClassifierTest {

    @Test
    fun blocks_spoofed_subdomains_and_userinfo_tricks_from_verified_tiers() {
        val maliciousUrls = listOf(
            "https://official.gov.attacker.com/news",
            "https://www.nih.gov.evil.org/study",
            "https://stanford.edu.phishing.net/paper",
            "https://edu.myblog.com/article",
            "https://scholar.google.com.fake-domain.io/citations",
            "https://who.int@attacker.com/health",
            "https://mit.edu@127.0.0.1/secret",
            "ftp://mit.edu/archive",
            "javascript:alert(1)"
        )
        maliciousUrls.forEach { url ->
            val tier = SourceTrustClassifier.classify(url)
            assertEquals("Expected GENERAL_WEB for spoofed URL: $url", SourceTrustTier.GENERAL_WEB, tier)
            assertFalse("Spoofed URL must never be marked verified: $url", tier.isVerified)
        }
    }

    @Test
    fun separates_preprints_and_aggregators_from_peer_reviewed_sources() {
        // Preprints get dedicated ACADEMIC_PREPRINT tier and are not marked peer-reviewed (isVerified == false)
        listOf(
            "https://arxiv.org/abs/2501.00001",
            "https://www.biorxiv.org/content/10.1101/2025.01.01",
            "https://www.medrxiv.org/content/10.1101/2025.01.02",
            "https://papers.ssrn.com/sol3/papers.cfm?abstract_id=12345"
        ).forEach { url ->
            val tier = SourceTrustClassifier.classify(url)
            assertEquals("Expected ACADEMIC_PREPRINT for $url", SourceTrustTier.ACADEMIC_PREPRINT, tier)
            assertFalse("Preprint should not claim peer-reviewed isVerified=true: $url", tier.isVerified)
        }

        // Aggregators / self-archived repositories on unknown landing hosts must NOT become VERIFIED_ACADEMIC
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://www.researchgate.net/publication/12345"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://openalex.org/W12345"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://untrusted-site.org/paper", "OpenAlex"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://untrusted-site.org/paper", "Crossref"))
        assertEquals(SourceTrustTier.GENERAL_WEB, SourceTrustClassifier.classify("https://api.crossref.org/works/10.1234"))
    }

    @Test
    fun classifies_legitimate_academic_official_encyclopedia_and_media_domains_accurately() {
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, SourceTrustClassifier.classify("https://www.ox.ac.uk/research"))
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, SourceTrustClassifier.classify("https://cu.edu.eg/ar/Home"))
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, SourceTrustClassifier.classify("https://pubmed.ncbi.nlm.nih.gov/12345/"))
        assertEquals(SourceTrustTier.VERIFIED_ACADEMIC, SourceTrustClassifier.classify("https://scholar.google.com/scholar?q=kotlin"))
        assertEquals(SourceTrustTier.VERIFIED_OFFICIAL, SourceTrustClassifier.classify("https://www.egypt.gov.eg/arabic/home.aspx"))
        assertEquals(SourceTrustTier.VERIFIED_OFFICIAL, SourceTrustClassifier.classify("https://www.cdc.gov/flu/index.htm"))
        assertEquals(SourceTrustTier.TRUSTED_ENCYCLOPEDIA, SourceTrustClassifier.classify("https://ar.wikipedia.org/wiki/الذكاء_الاصطناعي"))
        assertEquals(SourceTrustTier.REPUTABLE_MEDIA, SourceTrustClassifier.classify("https://www.bbc.com/news/technology"))
    }

    @Test
    fun ssrf_url_filter_blocks_internal_loopback_link_local_and_userinfo_urls() {
        listOf(
            "http://127.0.0.1/admin",
            "http://0.0.0.0:8080/",
            "http://localhost/metrics",
            "http://[::1]/",
            "http://[fe80::1]/",
            "http://169.254.169.254/latest/meta-data/",
            "http://10.0.0.1/internal",
            "http://172.16.0.5/private",
            "http://192.168.1.1/router",
            "http://100.64.10.2/cgnat",
            "http://service.internal/api",
            "https://example.com@127.0.0.1/bypass"
        ).forEach { unsafe ->
            assertFalse("Expected isSafePublicUrl=false for $unsafe", SearchEngineHelper.isSafePublicUrl(unsafe))
        }

        assertTrue(SearchEngineHelper.isSafePublicUrl("https://en.wikipedia.org/wiki/Kotlin"))
        assertTrue(SearchEngineHelper.isSafePublicUrl("https://www.nature.com/articles/123"))
    }
}

package com.example.data.web

import com.example.data.model.SourceTrustTier
import java.net.URI

object SourceTrustClassifier {

    private val ACADEMIC_EXACT_OR_SUFFIX = setOf(
        "arxiv.org",
        "openalex.org",
        "crossref.org",
        "doi.org",
        "semanticscholar.org",
        "ncbi.nlm.nih.gov",
        "pubmed.ncbi.nlm.nih.gov",
        "pmc.ncbi.nlm.nih.gov",
        "nature.com",
        "science.org",
        "cell.com",
        "thelancet.com",
        "nejm.org",
        "ieee.org",
        "ieeexplore.ieee.org",
        "acm.org",
        "dl.acm.org",
        "springer.com",
        "link.springer.com",
        "sciencedirect.com",
        "wiley.com",
        "onlinelibrary.wiley.com",
        "tandfonline.com",
        "jstor.org",
        "plos.org",
        "journals.plos.org",
        "frontiersin.org",
        "bmj.com",
        "pnas.org",
        "oup.com",
        "academic.oup.com",
        "cambridge.org",
        "biorxiv.org",
        "medrxiv.org",
        "ssrn.com",
        "mdpi.com",
        "researchgate.net",
        "sagepub.com",
        "aps.org",
        "rsc.org",
        "acs.org"
    )

    private val OFFICIAL_EXACT_OR_SUFFIX = setOf(
        "who.int",
        "un.org",
        "unesco.org",
        "unicef.org",
        "worldbank.org",
        "imf.org",
        "oecd.org",
        "europa.eu",
        "ec.europa.eu",
        "w3.org",
        "ietf.org",
        "iso.org",
        "developer.android.com",
        "kotlinlang.org",
        "developer.mozilla.org",
        "docs.python.org",
        "learn.microsoft.com",
        "cloud.google.com",
        "firebase.google.com",
        "react.dev",
        "rust-lang.org",
        "go.dev",
        "docs.oracle.com",
        "medlineplus.gov"
    )

    private val ENCYCLOPEDIA_HOSTS = setOf(
        "wikipedia.org",
        "britannica.com",
        "plato.stanford.edu",
        "khanacademy.org",
        "merriam-webster.com",
        "mayoclinic.org",
        "clevelandclinic.org",
        "investopedia.com",
        "healthline.com"
    )

    private val REPUTABLE_MEDIA_HOSTS = setOf(
        "reuters.com",
        "apnews.com",
        "bbc.com",
        "bbc.co.uk",
        "theguardian.com",
        "nytimes.com",
        "washingtonpost.com",
        "economist.com",
        "ft.com",
        "bloomberg.com",
        "wsj.com",
        "scientificamerican.com",
        "nationalgeographic.com",
        "technologyreview.com",
        "arstechnica.com",
        "wired.com",
        "aljazeera.net",
        "aljazeera.com",
        "alarabiya.net",
        "dw.com",
        "france24.com",
        "skynewsarabia.com",
        "ahram.org.eg",
        "npr.org",
        "pbs.org"
    )

    fun extractHost(url: String): String =
        runCatching { URI(url).host?.lowercase().orEmpty().removePrefix("www.") }.getOrDefault("")

    private fun hostMatches(host: String, domainSet: Set<String>): Boolean {
        if (host.isBlank()) return false
        return domainSet.any { d -> host == d || host.endsWith(".$d") }
    }

    fun classify(url: String, sourceEngine: String = ""): SourceTrustTier {
        val engineLower = sourceEngine.lowercase()
        if (engineLower.contains("openalex") || engineLower.contains("arxiv") || engineLower.contains("crossref")) {
            return SourceTrustTier.VERIFIED_ACADEMIC
        }
        if (engineLower.contains("wikipedia")) {
            return SourceTrustTier.TRUSTED_ENCYCLOPEDIA
        }

        val host = extractHost(url)
        if (host.isBlank()) return SourceTrustTier.GENERAL_WEB

        // 1) Academic & peer-reviewed domains (.edu, .ac.*, scholar, indexed journals)
        if (host.endsWith(".edu") ||
            host.contains(".edu.") ||
            host.endsWith(".ac.uk") ||
            Regex("""\.ac\.[a-z]{2}$""").containsMatchIn(host) ||
            host.startsWith("scholar.google.") ||
            hostMatches(host, ACADEMIC_EXACT_OR_SUFFIX)
        ) {
            return SourceTrustTier.VERIFIED_ACADEMIC
        }

        // 2) Government, intergovernmental, standards & official technical docs
        if (host.endsWith(".gov") ||
            host.contains(".gov.") ||
            host.contains(".gob.") ||
            host.contains(".gouv.") ||
            host.endsWith(".mil") ||
            hostMatches(host, OFFICIAL_EXACT_OR_SUFFIX)
        ) {
            return SourceTrustTier.VERIFIED_OFFICIAL
        }

        // 3) Curated encyclopedias & medical/educational references
        if (hostMatches(host, ENCYCLOPEDIA_HOSTS)) {
            return SourceTrustTier.TRUSTED_ENCYCLOPEDIA
        }

        // 4) Reputable news & science journalism
        if (hostMatches(host, REPUTABLE_MEDIA_HOSTS)) {
            return SourceTrustTier.REPUTABLE_MEDIA
        }

        return SourceTrustTier.GENERAL_WEB
    }
}

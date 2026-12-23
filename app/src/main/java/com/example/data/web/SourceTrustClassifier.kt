package com.example.data.web

import com.example.data.model.SourceTrustTier
import java.net.IDN
import java.net.URI

object SourceTrustClassifier {

    private val PEER_REVIEWED_OR_UNIVERSITY_HOSTS = setOf(
        "pubmed.ncbi.nlm.nih.gov",
        "pmc.ncbi.nlm.nih.gov",
        "ncbi.nlm.nih.gov",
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
        "sagepub.com",
        "aps.org",
        "rsc.org",
        "acs.org"
    )

    // Preprint servers host non-peer-reviewed preliminary manuscripts and must stay separate
    // from verified peer-reviewed academic publishers and accredited universities.
    private val PREPRINT_HOSTS = setOf(
        "arxiv.org",
        "biorxiv.org",
        "medrxiv.org",
        "ssrn.com"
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

    private val VALID_HOST_REGEX = Regex("""^[a-z0-9-]+(?:\.[a-z0-9-]+)+$""")
    private val ACADEMIC_TLD_REGEX = Regex("""(?:^|\.)(?:edu|edu\.[a-z]{2}|ac\.[a-z]{2})$""")
    private val OFFICIAL_TLD_REGEX = Regex("""(?:^|\.)(?:gov|gob|gouv|mil)(?:\.[a-z]{2})?$""")
    private val GOOGLE_SCHOLAR_REGEX = Regex("""^scholar\.google\.(?:com|[a-z]{2}|com\.[a-z]{2}|co\.[a-z]{2})$""")

    fun extractHost(url: String): String = runCatching {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return@runCatching ""
        val uri = URI(trimmed)
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return@runCatching ""
        if (!uri.userInfo.isNullOrEmpty()) return@runCatching ""
        val rawHost = uri.host?.trim()?.trimEnd('.').orEmpty()
        if (rawHost.isEmpty()) return@runCatching ""
        val asciiHost = IDN.toASCII(rawHost, IDN.ALLOW_UNASSIGNED)
            .lowercase()
            .removePrefix("www.")
        if (VALID_HOST_REGEX.matches(asciiHost)) asciiHost else ""
    }.getOrDefault("")

    private fun hostMatches(host: String, domainSet: Set<String>): Boolean {
        if (host.isBlank()) return false
        return domainSet.any { d -> host == d || host.endsWith(".$d") }
    }

    /**
     * Classifies source trustworthiness strictly by normalized URL host and anchored TLD/SLD
     * suffixes. Never promotes results solely from search engine name (OpenAlex/Crossref/arXiv)
     * or unreviewed platforms such as ResearchGate.
     */
    fun classify(url: String, @Suppress("UNUSED_PARAMETER") sourceEngine: String = ""): SourceTrustTier {
        val host = extractHost(url)
        if (host.isBlank()) return SourceTrustTier.GENERAL_WEB

        // 1) Preprints (arXiv, bioRxiv, medRxiv, SSRN) separated from peer-reviewed venues
        if (hostMatches(host, PREPRINT_HOSTS)) {
            return SourceTrustTier.ACADEMIC_PREPRINT
        }

        // 2) Accredited universities & peer-reviewed scientific publishers
        if (ACADEMIC_TLD_REGEX.containsMatchIn(host) ||
            GOOGLE_SCHOLAR_REGEX.matches(host) ||
            hostMatches(host, PEER_REVIEWED_OR_UNIVERSITY_HOSTS)
        ) {
            return SourceTrustTier.VERIFIED_ACADEMIC
        }

        // 3) Government, intergovernmental, standards & official technical docs
        if (OFFICIAL_TLD_REGEX.containsMatchIn(host) ||
            hostMatches(host, OFFICIAL_EXACT_OR_SUFFIX)
        ) {
            return SourceTrustTier.VERIFIED_OFFICIAL
        }

        // 4) Curated encyclopedias & medical/educational references
        if (hostMatches(host, ENCYCLOPEDIA_HOSTS)) {
            return SourceTrustTier.TRUSTED_ENCYCLOPEDIA
        }

        // 5) Reputable news & science journalism
        if (hostMatches(host, REPUTABLE_MEDIA_HOSTS)) {
            return SourceTrustTier.REPUTABLE_MEDIA
        }

        // Metadata indexers (OpenAlex/Crossref/DOI/SemanticScholar), ResearchGate, and unknown hosts
        return SourceTrustTier.GENERAL_WEB
    }
}

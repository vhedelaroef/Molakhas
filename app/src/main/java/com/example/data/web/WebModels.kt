package com.example.data.web

import com.example.data.model.SourceTrustTier

data class WebPageItem(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String = "",
    val faviconUrl: String = "",
    val trustTier: SourceTrustTier = SourceTrustTier.GENERAL_WEB,
    val sourceEngine: String = ""
)

data class FetchedWebPageContent(
    val item: WebPageItem,
    val extractedText: String,
    val wordCount: Int,
    val usedReaderFallback: Boolean = false,
    val note: String = ""
)

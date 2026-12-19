package com.example.data.web

data class WebPageItem(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String = "",
    val faviconUrl: String = ""
)

data class FetchedWebPageContent(
    val item: WebPageItem,
    val extractedText: String,
    val wordCount: Int,
    val usedReaderFallback: Boolean = false,
    val note: String = ""
)

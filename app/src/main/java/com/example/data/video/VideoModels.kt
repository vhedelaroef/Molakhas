package com.example.data.video

enum class VideoPlatform(
    val displayName: String,
    val badgeColorHex: Long
) {
    YOUTUBE("YouTube", 0xFFFF0033),
    TIKTOK("TikTok", 0xFF25F4EE),
    INSTAGRAM("Instagram", 0xFFE1306C)
}

data class VideoItem(
    val id: String,
    val platform: VideoPlatform,
    val title: String,
    val url: String,
    val author: String = "",
    val duration: String = "",
    val viewCount: String = "",
    val publishedTime: String = "",
    val snippet: String = "",
    val thumbnailUrl: String = ""
)

data class FetchedVideoContent(
    val item: VideoItem,
    val extractedText: String,
    val hasRealTranscript: Boolean,
    val note: String = ""
)

package com.yashlok.ytbyyashlok.innertube.pages

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

sealed interface WebSearchItem {
    val id: String
}

data class SearchVideoItem(
    override val id: String,
    val title: String,
    val channelName: String,
    val channelId: String,
    val thumbnailUrl: String,
    val duration: Int,
    val viewCount: Long,
    val uploadDate: String,
    val channelThumbnailUrls: List<String>,
    val isLive: Boolean,
    val isShort: Boolean = false,
) : WebSearchItem

data class SearchChannelItem(
    override val id: String,
    val name: String,
    val thumbnailUrl: String,
    val subscriberCount: Long,
    val description: String,
    val url: String,
) : WebSearchItem

data class SearchPlaylistItem(
    override val id: String,
    val name: String,
    val thumbnailUrl: String,
    val videoCount: Int,
) : WebSearchItem

data class SearchVideosPage(
    val items: List<WebSearchItem>,
    val continuation: String?,
) {
    val videos: List<SearchVideoItem>
        get() = items.filterIsInstance<SearchVideoItem>()
}

fun JsonObject.toSearchVideosPage(): SearchVideosPage {
    val items = mutableListOf<WebSearchItem>()
    var continuation: String? = null

    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                element["videoRenderer"].objectOrNull()?.toSearchVideoItem()?.let(items::add)
                element["channelRenderer"].objectOrNull()?.toSearchChannelItem()?.let(items::add)
                element["playlistRenderer"].objectOrNull()?.toSearchPlaylistItem()?.let(items::add)
                element["lockupViewModel"]
                    .objectOrNull()
                    ?.toSearchPlaylistLockupItem()
                    ?.let(items::add)
                element["continuationItemRenderer"]
                    .objectOrNull()
                    ?.findFirstString("token")
                    ?.let { continuation = it }
                element.values.forEach(::collect)
            }

            else -> {
                Unit
            }
        }
    }

    collect(this)
    return SearchVideosPage(
        items =
            items.distinctBy { item ->
                when (item) {
                    is SearchVideoItem -> "video:${item.id}"
                    is SearchChannelItem -> "channel:${item.id}"
                    is SearchPlaylistItem -> "playlist:${item.id}"
                }
            },
        continuation = continuation,
    )
}

private fun JsonObject.toSearchVideoItem(): SearchVideoItem? {
    val id = this["videoId"].stringOrNull() ?: return null
    val title = this["title"].youtubeText()?.takeIf(String::isNotBlank) ?: return null
    val owner = this["ownerText"] ?: this["longBylineText"]
    val viewText =
        this["viewCountText"].youtubeText()
            ?: this["shortViewCountText"].youtubeText()
    val channelImages =
        this["channelThumbnailSupportedRenderers"]
            .collectImageUrls()
            .distinct()
            .takeLast(2)

    return SearchVideoItem(
        id = id,
        title = title,
        channelName = owner.youtubeText().orEmpty(),
        channelId = owner.findFirstString("browseId").orEmpty(),
        thumbnailUrl =
            this["thumbnail"].largestThumbnailUrl()
                ?: "https://i.ytimg.com/vi/$id/hq720.jpg",
        duration = parseDuration(this["lengthText"].youtubeText()),
        viewCount = parseYouTubeViewCount(viewText),
        uploadDate = this["publishedTimeText"].youtubeText().orEmpty(),
        channelThumbnailUrls = channelImages,
        isLive =
            viewText?.contains("watching", ignoreCase = true) == true ||
                containsString("style", "LIVE"),
        isShort = isReelRenderer(),
    )
}

/**
 * YouTube's own reel markers on a `videoRenderer`, mirroring what the extractor checks for
 * `isShortFormContent`.
 */
private fun JsonObject.isReelRenderer(): Boolean =
    containsString("webPageType", "WEB_PAGE_TYPE_SHORTS") ||
        containsKey("reelWatchEndpoint") ||
        containsString("style", "SHORTS")

private fun JsonObject.toSearchChannelItem(): SearchChannelItem? {
    val id = this["channelId"].stringOrNull() ?: return null
    val canonicalUrl = findFirstString("canonicalBaseUrl")
    return SearchChannelItem(
        id = id,
        name = this["title"].youtubeText()?.takeIf(String::isNotBlank) ?: return null,
        thumbnailUrl = this["thumbnail"].largestThumbnailUrl().orEmpty(),
        subscriberCount = parseYouTubeViewCount(this["subscriberCountText"].youtubeText()),
        description = this["descriptionSnippet"].youtubeText().orEmpty(),
        url =
            when {
                canonicalUrl.isNullOrBlank() -> "https://www.youtube.com/channel/$id"
                canonicalUrl.startsWith("http") -> canonicalUrl
                else -> "https://www.youtube.com$canonicalUrl"
            },
    )
}

private fun JsonObject.toSearchPlaylistItem(): SearchPlaylistItem? {
    val id = this["playlistId"].stringOrNull() ?: return null
    val count =
        this["videoCount"].youtubeText()
            ?: this["videoCountText"].youtubeText()
    return SearchPlaylistItem(
        id = id,
        name = this["title"].youtubeText()?.takeIf(String::isNotBlank) ?: return null,
        thumbnailUrl = this["thumbnails"].largestThumbnailUrl().orEmpty(),
        videoCount = parseYouTubeViewCount(count).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
    )
}

private fun JsonObject.toSearchPlaylistLockupItem(): SearchPlaylistItem? {
    if (this["contentType"].stringOrNull() != "LOCKUP_CONTENT_TYPE_PLAYLIST") return null
    val id = this["contentId"].stringOrNull() ?: return null
    val metadata =
        this["metadata"]
            .objectOrNull()
            ?.get("lockupMetadataViewModel")
            .objectOrNull()
    val count = findFirstText(Regex("""\b[\d,.]+\s+videos?\b""", RegexOption.IGNORE_CASE))
    return SearchPlaylistItem(
        id = id,
        name = metadata?.get("title").youtubeText()?.takeIf(String::isNotBlank) ?: return null,
        thumbnailUrl = this["contentImage"].largestThumbnailUrl().orEmpty(),
        videoCount = parseYouTubeViewCount(count).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
    )
}

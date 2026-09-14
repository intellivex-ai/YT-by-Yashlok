package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.data.model.Video
import com.yashlok.ytbyyashlok.utils.ThumbnailUrlResolver
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Parsed subscription feed page containing video items from subscribed channels
 * and an optional continuation token for infinite scroll.
 */
data class SubscriptionFeedPage(
    val videos: List<Video>,
    val continuation: String?,
)

/**
 * Extension to parse a YouTube browse [JsonObject] (from FEsubscriptions, LL, WL, or playlists)
 * into a [SubscriptionFeedPage].
 */
fun JsonObject.toSubscriptionFeedPage(): SubscriptionFeedPage {
    val videos = mutableListOf<Video>()
    var continuation: String? = null

    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                // Check all common YouTube video renderer formats
                val videoRenderer = element["videoRenderer"].objectOrNull()
                    ?: element["gridVideoRenderer"].objectOrNull()
                    ?: element["compactVideoRenderer"].objectOrNull()
                    ?: element["playlistVideoRenderer"].objectOrNull()

                if (videoRenderer != null) {
                    videoRenderer.toSubscriptionVideo()?.let(videos::add)
                }

                // Check continuation token
                element["continuationItemRenderer"]
                    .objectOrNull()
                    ?.findFirstString("token")
                    ?.let { continuation = it }

                element.values.forEach(::collect)
            }

            else -> Unit
        }
    }

    collect(this)
    return SubscriptionFeedPage(
        videos = videos.distinctBy { it.id },
        continuation = continuation,
    )
}

private fun JsonObject.toSubscriptionVideo(): Video? {
    val id = this["videoId"].stringOrNull() ?: return null
    val title = this["title"].youtubeText()?.takeIf(String::isNotBlank) ?: return null
    val owner = this["ownerText"] ?: this["shortBylineText"] ?: this["longBylineText"]
    val channelName = owner.youtubeText().orEmpty()
    val channelId = owner.findFirstString("browseId").orEmpty()

    val viewText = this["viewCountText"].youtubeText()
        ?: this["shortViewCountText"].youtubeText()

    val channelImages = this["channelThumbnailSupportedRenderers"]
        .collectImageUrls()
        .distinct()
        .takeLast(2)

    val rawDuration = this["lengthText"].youtubeText()
        ?: this["lengthSeconds"].stringOrNull()?.let { seconds ->
            val s = seconds.toIntOrNull() ?: 0
            val mins = s / 60
            val secs = s % 60
            "$mins:${if (secs < 10) "0$secs" else secs}"
        }

    val isShort = containsString("webPageType", "WEB_PAGE_TYPE_SHORTS") ||
        containsKey("reelWatchEndpoint") ||
        containsString("style", "SHORTS")

    val isLive = viewText?.contains("watching", ignoreCase = true) == true ||
        containsString("style", "LIVE")

    val thumbUrl = this["thumbnail"].largestThumbnailUrl()
        ?: "https://i.ytimg.com/vi/$id/hq720.jpg"

    return Video(
        id = id,
        title = title,
        channelName = channelName,
        channelId = channelId,
        thumbnailUrl = ThumbnailUrlResolver.normalizeVideoThumbnail(id, thumbUrl),
        duration = parseDuration(rawDuration),
        viewCount = parseYouTubeViewCount(viewText),
        uploadDate = this["publishedTimeText"].youtubeText().orEmpty(),
        channelThumbnailUrl = channelImages.firstOrNull().orEmpty(),
        channelThumbnailUrls = channelImages,
        isShort = isShort,
        isLive = isLive,
    )
}

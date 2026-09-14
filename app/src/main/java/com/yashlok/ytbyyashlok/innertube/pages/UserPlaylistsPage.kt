package com.yashlok.ytbyyashlok.innertube.pages

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Summary of a playlist owned or saved by the logged-in user.
 */
data class UserPlaylistSummary(
    val id: String,
    val title: String,
    val thumbnailUrl: String,
    val videoCount: Int,
)

/**
 * Parsed response from YouTube's playlist aggregation or library endpoint.
 */
data class UserPlaylistsPage(
    val playlists: List<UserPlaylistSummary>,
    val continuation: String?,
)

/**
 * Parses a YouTube browse [JsonObject] into [UserPlaylistsPage].
 */
fun JsonObject.toUserPlaylistsPage(): UserPlaylistsPage {
    val playlists = mutableListOf<UserPlaylistSummary>()
    var continuation: String? = null

    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                val renderer = element["gridPlaylistRenderer"].objectOrNull()
                    ?: element["playlistRenderer"].objectOrNull()

                if (renderer != null) {
                    val id = renderer["playlistId"].stringOrNull()
                    val title = renderer["title"].youtubeText()
                    val thumb = renderer["thumbnails"].largestThumbnailUrl()
                        ?: renderer["thumbnail"].largestThumbnailUrl().orEmpty()
                    val countText = renderer["videoCountText"].youtubeText()
                        ?: renderer["videoCount"].youtubeText()
                    val count = parseYouTubeViewCount(countText).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

                    if (!id.isNullOrBlank() && !title.isNullOrBlank()) {
                        playlists.add(
                            UserPlaylistSummary(
                                id = id,
                                title = title,
                                thumbnailUrl = thumb,
                                videoCount = count,
                            ),
                        )
                    }
                }

                // Lockup format for modern YouTube web
                element["lockupViewModel"].objectOrNull()?.let { lockup ->
                    if (lockup["contentType"].stringOrNull() == "LOCKUP_CONTENT_TYPE_PLAYLIST") {
                        val id = lockup["contentId"].stringOrNull()
                        val metadata = lockup["metadata"].objectOrNull()?.get("lockupMetadataViewModel").objectOrNull()
                        val title = metadata?.get("title").youtubeText()
                        val thumb = lockup["contentImage"].largestThumbnailUrl().orEmpty()
                        val countText = lockup.findFirstText(Regex("""\b[\d,.]+\s+videos?\b""", RegexOption.IGNORE_CASE))
                        val count = parseYouTubeViewCount(countText).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

                        if (!id.isNullOrBlank() && !title.isNullOrBlank()) {
                            playlists.add(
                                UserPlaylistSummary(
                                    id = id,
                                    title = title,
                                    thumbnailUrl = thumb,
                                    videoCount = count,
                                ),
                            )
                        }
                    }
                }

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
    return UserPlaylistsPage(
        playlists = playlists.distinctBy { it.id },
        continuation = continuation,
    )
}

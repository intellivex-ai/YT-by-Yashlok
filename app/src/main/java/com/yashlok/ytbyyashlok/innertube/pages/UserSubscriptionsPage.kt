package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.data.local.ChannelSubscription
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Parsed response from YouTube's FEchannels browse endpoint, containing the channels
 * the logged-in user is subscribed to.
 */
data class UserSubscriptionsPage(
    val subscriptions: List<ChannelSubscription>,
    val continuation: String?,
)

/**
 * Parses a YouTube browse [JsonObject] for FEchannels into [UserSubscriptionsPage].
 */
fun JsonObject.toUserSubscriptionsPage(): UserSubscriptionsPage {
    val subscriptions = mutableListOf<ChannelSubscription>()
    var continuation: String? = null

    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                element["channelRenderer"].objectOrNull()?.let { renderer ->
                    val channelId = renderer["channelId"].stringOrNull()
                    val title = renderer["title"].youtubeText()
                    val thumbnail = renderer["thumbnail"].largestThumbnailUrl().orEmpty()

                    if (!channelId.isNullOrBlank() && !title.isNullOrBlank()) {
                        subscriptions.add(
                            ChannelSubscription(
                                channelId = channelId,
                                channelName = title,
                                channelThumbnail = thumbnail,
                                subscribedAt = System.currentTimeMillis(),
                                isNotificationEnabled = true,
                            ),
                        )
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
    return UserSubscriptionsPage(
        subscriptions = subscriptions.distinctBy { it.channelId },
        continuation = continuation,
    )
}

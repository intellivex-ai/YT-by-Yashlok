package com.yashlok.ytbyyashlok.innertube.pages

import com.yashlok.ytbyyashlok.data.local.entity.NotificationEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Parsed user notifications from YouTube's FEnotifications_inbox endpoint.
 */
data class UserNotificationsPage(
    val notifications: List<NotificationEntity>,
    val continuation: String?,
)

/**
 * Parses a YouTube browse [JsonObject] for FEnotifications_inbox into [UserNotificationsPage].
 */
fun JsonObject.toUserNotificationsPage(): UserNotificationsPage {
    val notifications = mutableListOf<NotificationEntity>()
    var continuation: String? = null

    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> {
                element.forEach(::collect)
            }

            is JsonObject -> {
                element["notificationRenderer"].objectOrNull()?.let { renderer ->
                    val videoId = renderer.findFirstString("videoId").orEmpty()
                    val message = renderer["shortMessage"].youtubeText().orEmpty()
                    val thumbnail = renderer["thumbnail"].largestThumbnailUrl()
                    val isRead = renderer["read"].stringOrNull()?.toBoolean() ?: false

                    if (message.isNotBlank()) {
                        notifications.add(
                            NotificationEntity(
                                videoId = videoId,
                                title = message,
                                channelName = "YouTube",
                                thumbnailUrl = thumbnail,
                                timestamp = System.currentTimeMillis(),
                                isRead = isRead,
                                type = "YOUTUBE_NOTIFICATION",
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
    return UserNotificationsPage(
        notifications = notifications.distinctBy { if (it.videoId.isNotBlank()) it.videoId else it.title },
        continuation = continuation,
    )
}

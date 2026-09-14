package com.yashlok.ytbyyashlok.data.auth

import android.content.Context
import android.util.Log
import com.yashlok.ytbyyashlok.data.local.LikedVideoInfo
import com.yashlok.ytbyyashlok.data.local.LikedVideosRepository
import com.yashlok.ytbyyashlok.data.local.NotificationRepository
import com.yashlok.ytbyyashlok.data.local.PlaylistRepository
import com.yashlok.ytbyyashlok.data.local.SubscriptionRepository
import com.yashlok.ytbyyashlok.data.subscriptions.SubscriptionFeedRepository
import com.yashlok.ytbyyashlok.innertube.YouTube
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncStep {
    IDLE,
    SUBSCRIPTIONS,
    LIKED_VIDEOS,
    WATCH_LATER,
    PLAYLISTS,
    NOTIFICATIONS,
    COMPLETED,
    FAILED,
}

data class AccountSyncState(
    val isSyncing: Boolean = false,
    val step: SyncStep = SyncStep.IDLE,
    val subscriptionsCount: Int = 0,
    val likedVideosCount: Int = 0,
    val watchLaterCount: Int = 0,
    val playlistsCount: Int = 0,
    val notificationsCount: Int = 0,
    val errorMessage: String? = null,
)

@Singleton
class AccountSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val subscriptionRepository: SubscriptionRepository,
    private val playlistRepository: PlaylistRepository,
    private val notificationRepository: NotificationRepository,
    private val subscriptionFeedRepository: SubscriptionFeedRepository,
) {
    private val likedVideosRepository = LikedVideosRepository.getInstance(context)

    private val _syncState = MutableStateFlow(AccountSyncState())
    val syncState: StateFlow<AccountSyncState> = _syncState.asStateFlow()

    suspend fun syncAll(): Result<AccountSyncState> = withContext(Dispatchers.IO) {
        if (!YouTube.isLoggedIn) {
            return@withContext Result.failure(IllegalStateException("User is not signed in"))
        }

        _syncState.value = AccountSyncState(isSyncing = true, step = SyncStep.SUBSCRIPTIONS)

        var subCount = 0
        var likedCount = 0
        var wlCount = 0
        var playlistCount = 0
        var notifCount = 0

        try {
            // 1. Subscriptions
            Log.d(TAG, "Starting sync: Subscriptions")
            _syncState.value = _syncState.value.copy(step = SyncStep.SUBSCRIPTIONS)
            val subsResult = YouTube.userSubscriptions()
            subsResult.getOrNull()?.subscriptions?.forEach { sub ->
                subscriptionRepository.subscribe(sub)
                subCount++
            }
            _syncState.value = _syncState.value.copy(subscriptionsCount = subCount)

            // 2. Liked Videos
            Log.d(TAG, "Starting sync: Liked Videos")
            _syncState.value = _syncState.value.copy(step = SyncStep.LIKED_VIDEOS)
            val likedResult = YouTube.likedVideos()
            likedResult.getOrNull()?.videos?.forEach { video ->
                likedVideosRepository.likeVideo(
                    LikedVideoInfo(
                        videoId = video.id,
                        title = video.title,
                        thumbnail = video.thumbnailUrl,
                        channelName = video.channelName,
                        likedAt = System.currentTimeMillis(),
                        isMusic = video.isMusic,
                    ),
                )
                likedCount++
            }
            _syncState.value = _syncState.value.copy(likedVideosCount = likedCount)

            // 3. Watch Later
            Log.d(TAG, "Starting sync: Watch Later")
            _syncState.value = _syncState.value.copy(step = SyncStep.WATCH_LATER)
            val wlResult = YouTube.watchLater()
            wlResult.getOrNull()?.videos?.forEach { video ->
                playlistRepository.addToWatchLater(video)
                wlCount++
            }
            _syncState.value = _syncState.value.copy(watchLaterCount = wlCount)

            // 4. Playlists
            Log.d(TAG, "Starting sync: Playlists")
            _syncState.value = _syncState.value.copy(step = SyncStep.PLAYLISTS)
            val playlistsResult = YouTube.userPlaylists()
            playlistsResult.getOrNull()?.playlists?.forEach { pl ->
                playlistRepository.createPlaylist(
                    playlistId = pl.id,
                    name = pl.title,
                    description = "Imported from YouTube",
                    isPrivate = false,
                )
                val plVideosResult = YouTube.playlistVideos(pl.id)
                plVideosResult.getOrNull()?.videos?.forEach { v ->
                    playlistRepository.addVideoToPlaylist(pl.id, v)
                }
                playlistCount++
            }
            _syncState.value = _syncState.value.copy(playlistsCount = playlistCount)

            // 5. Notifications
            Log.d(TAG, "Starting sync: Notifications")
            _syncState.value = _syncState.value.copy(step = SyncStep.NOTIFICATIONS)
            val notifResult = YouTube.userNotifications()
            notifResult.getOrNull()?.notifications?.forEach { notif ->
                notificationRepository.insertNotification(notif)
                notifCount++
            }
            _syncState.value = _syncState.value.copy(notificationsCount = notifCount)

            val finalState = AccountSyncState(
                isSyncing = false,
                step = SyncStep.COMPLETED,
                subscriptionsCount = subCount,
                likedVideosCount = likedCount,
                watchLaterCount = wlCount,
                playlistsCount = playlistCount,
                notificationsCount = notifCount,
            )
            _syncState.value = finalState
            Log.d(TAG, "Account sync complete: $finalState")
            Result.success(finalState)
        } catch (e: Exception) {
            Log.e(TAG, "Error during account sync", e)
            val errorState = _syncState.value.copy(
                isSyncing = false,
                step = SyncStep.FAILED,
                errorMessage = e.message ?: "Unknown error",
            )
            _syncState.value = errorState
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "AccountSyncManager"
    }
}

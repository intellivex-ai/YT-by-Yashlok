package com.yashlok.ytbyyashlok.di

import android.content.Context
import com.yashlok.ytbyyashlok.data.local.PlayerPreferences
import com.yashlok.ytbyyashlok.data.repository.YouTubeRepository
import com.yashlok.ytbyyashlok.data.shorts.ChannelReelIndex
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun provideYouTubeRepository(
        playerPreferences: PlayerPreferences,
        channelReelIndex: ChannelReelIndex,
    ): YouTubeRepository = YouTubeRepository.getInstance(playerPreferences, channelReelIndex)

    @Provides
    @Singleton
    fun provideSubscriptionRepository(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.local.SubscriptionRepository =
        com.yashlok.ytbyyashlok.data.local.SubscriptionRepository
            .getInstance(context)

    @Provides
    @Singleton
    fun provideLikedVideosRepository(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.local.LikedVideosRepository =
        com.yashlok.ytbyyashlok.data.local.LikedVideosRepository
            .getInstance(context)

    @Provides
    @Singleton
    fun provideViewHistory(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.local.ViewHistory =
        com.yashlok.ytbyyashlok.data.local.ViewHistory
            .getInstance(context)

    @Provides
    @Singleton
    fun provideMusicPlaylistRepository(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.music.PlaylistRepository =
        com.yashlok.ytbyyashlok.data.music
            .PlaylistRepository(context)

    // VideoDownloadManager is now @Singleton @Inject — Hilt provides it automatically
    @Provides
    @Singleton
    fun providePlayerPreferences(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.local.PlayerPreferences =
        com.yashlok.ytbyyashlok.data.local
            .PlayerPreferences(context)

    @Provides
    @Singleton
    fun provideShortsRepository(
        @ApplicationContext context: Context,
    ): com.yashlok.ytbyyashlok.data.shorts.ShortsRepository =
        com.yashlok.ytbyyashlok.data.shorts.ShortsRepository
            .getInstance(context)
}

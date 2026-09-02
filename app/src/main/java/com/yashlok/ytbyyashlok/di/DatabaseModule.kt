package com.yashlok.ytbyyashlok.di

import android.content.Context
import com.yashlok.ytbyyashlok.data.local.AppDatabase
import com.yashlok.ytbyyashlok.data.local.dao.NotificationDao
import com.yashlok.ytbyyashlok.data.local.dao.PlaylistDao
import com.yashlok.ytbyyashlok.data.local.dao.VideoDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase = AppDatabase.getDatabase(context)

    @Provides
    fun provideVideoDao(database: AppDatabase): VideoDao = database.videoDao()

    @Provides
    fun providePlaylistDao(database: AppDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideNotificationDao(database: AppDatabase): NotificationDao = database.notificationDao()

    @Provides
    fun provideCacheDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.CacheDao = database.cacheDao()

    @Provides
    fun provideDownloadDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.DownloadDao = database.downloadDao()

    @Provides
    fun provideRecognitionHistoryDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.RecognitionHistoryDao =
        database.recognitionHistoryDao()

    @Provides
    fun provideSubscriptionGroupDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.SubscriptionGroupDao =
        database.subscriptionGroupDao()

    @Provides
    fun provideWatchHistoryDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.WatchHistoryDao = database.watchHistoryDao()

    @Provides
    fun provideSyncLogDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.SyncLogDao = database.syncLogDao()

    @Provides
    fun provideSyncPeerDao(database: AppDatabase): com.yashlok.ytbyyashlok.data.local.dao.SyncPeerDao = database.syncPeerDao()
}

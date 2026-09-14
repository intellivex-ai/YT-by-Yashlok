package com.yashlok.ytbyyashlok

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.yashlok.ytbyyashlok.data.auth.YouTubeOAuthManager
import com.yashlok.ytbyyashlok.data.local.AccountPreferences
import com.yashlok.ytbyyashlok.data.local.PlayerPreferences
import com.yashlok.ytbyyashlok.data.local.SubscriptionRepository
import com.yashlok.ytbyyashlok.data.repository.NewPipeDownloader
import com.yashlok.ytbyyashlok.data.repository.YouTubeRepository
import com.yashlok.ytbyyashlok.discord.DiscordPresenceRuntime
import com.yashlok.ytbyyashlok.innertube.YouTube
import com.yashlok.ytbyyashlok.innertube.models.YouTubeLocale
import com.yashlok.ytbyyashlok.innertube.models.normalizeYouTubeHostLanguage
import com.yashlok.ytbyyashlok.innertube.pages.NewPipeExtractor
import com.yashlok.ytbyyashlok.network.AppProxyManager
import com.yashlok.ytbyyashlok.notification.NotificationHelper
import com.yashlok.ytbyyashlok.notification.SubscriptionCheckWorker
import com.yashlok.ytbyyashlok.utils.AppLanguageManager
import com.yashlok.ytbyyashlok.utils.FlowCrashHandler
import com.yashlok.ytbyyashlok.utils.PerformanceDispatcher
import com.yashlok.ytbyyashlok.utils.cipher.PipePipeNsigDecoder
import com.yashlok.ytbyyashlok.utils.newPipeContentCountry
import com.yashlok.ytbyyashlok.utils.newPipeLocalization
import com.yashlok.ytbyyashlok.utils.normalizeYouTubeCountry
import com.yashlok.ytbyyashlok.utils.potoken.NewPipePoTokenProvider
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor
import java.security.Security
import java.util.Locale
import javax.inject.Inject

@HiltAndroidApp
class FlowApplication :
    Application(),
    SingletonImageLoader.Factory {
    @Inject
    lateinit var imageLoader: ImageLoader

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var channelReelIndex: com.yashlok.ytbyyashlok.data.shorts.ChannelReelIndex

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader

    companion object {
        private const val TAG = "FlowApplication"
        private const val VISITOR_DATA_KEY = "visitor_data"
        private const val VISITOR_DATA_FETCHED_AT_KEY = "visitor_data_fetched_at"
        private const val VISITOR_DATA_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1_000L
        lateinit var appContext: Context
            private set
    }

    override fun attachBaseContext(base: Context) {
        val selectedLanguage = AppLanguageManager.loadSelectedLanguageTag(base)
        super.attachBaseContext(AppLanguageManager.wrapContext(base, selectedLanguage))
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext

        DiscordPresenceRuntime.initialize(this, okHttpClient)

        val playerPreferences = PlayerPreferences(this)
        val accountPreferences = AccountPreferences(this)

        // Injects modern TLS/SSL certificates so OkHttp and Ktor don't crash
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.N_MR1) {
            Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }

        // Install crash handler for real-time monitoring
        FlowCrashHandler.install(this)

        try {
            // Seeded from the device locale so the very first extraction is already localized; the
            // stored app-language/region preference takes over as soon as it loads below.
            val localization = newPipeLocalization(Locale.getDefault().toLanguageTag())
            NewPipe.init(
                NewPipeDownloader.getInstance(this),
                localization,
                newPipeContentCountry(Locale.getDefault().country),
            )
            YoutubeStreamExtractor.setPoTokenProvider(NewPipePoTokenProvider)
            Log.d(TAG, "NewPipe initialized with ${localization.localizationCode}")
        } catch (e: Exception) {
            // Log error but don't crash the app
            Log.e(TAG, "Failed to initialize NewPipe", e)
        }

        try {
            com.yashlok.ytbyyashlok.utils.cipher.CipherDeobfuscator
                .initialize(this)
            Log.d(TAG, "CipherDeobfuscator initialized")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize CipherDeobfuscator", e)
        }

        PipePipeNsigDecoder.initialize(this)

        // Initialize notification channels
        NotificationHelper.createNotificationChannels(this)
        Log.d(TAG, "Notification channels created")

        /*
        try {
            // Initialize YoutubeDL
            com.yausername.youtubedl_android.YoutubeDL.getInstance().init(this)
            Log.d(TAG, "YoutubeDL initialized")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize YoutubeDL", e)
        }
         */

        // Schedule periodic subscription checks for new videos
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val savedIntervalMinutes = playerPreferences.subscriptionCheckIntervalMinutes.first()
            SubscriptionCheckWorker.schedulePeriodicCheck(
                this@FlowApplication,
                intervalMinutes = savedIntervalMinutes.toLong(),
            )

            // Schedule periodic update checks (every 12 hours) — github flavor only
            if (BuildConfig.UPDATER_ENABLED) {
                com.yashlok.ytbyyashlok.notification.UpdateCheckWorker
                    .schedulePeriodicCheck(this@FlowApplication)
            }
        }

        Log.d(TAG, "Workers scheduled successfully")

        // Restore the persisted OAuth token (or refresh it if it's close to expiry)
        // before any network call is made so authenticated API calls work on first use.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val refreshToken = accountPreferences.refreshToken.first() ?: return@launch
                val expiresAt = accountPreferences.tokenExpiresAt.first()
                val fiveMinutesMs = 5 * 60 * 1_000L
                val nowMs = System.currentTimeMillis()

                val accessToken =
                    if (expiresAt - nowMs < fiveMinutesMs) {
                        // Proactively refresh before the token expires
                        YouTubeOAuthManager
                            .refreshToken(refreshToken)
                            .onSuccess { token ->
                                accountPreferences.updateAccessToken(
                                    accessToken = token.accessToken,
                                    expiresAt = nowMs + token.expiresIn * 1_000L,
                                )
                            }.getOrNull()
                            ?.accessToken
                            ?: accountPreferences.accessToken.first()
                    } else {
                        accountPreferences.accessToken.first()
                    }

                if (accessToken != null) {
                    YouTube.accessToken = accessToken
                    YouTube.dataSyncId = accountPreferences.dataSyncId.first()
                    YouTube.useLoginForBrowse = true
                    Log.d(TAG, "YouTube OAuth token restored from DataStore")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Auth restore failed: ${e.message}")
            }
        }

        // Fetch and cache visitor data for the lifetime of the install.
        // The X-Goog-Visitor-Id header prevents YouTube from returning empty
        // search results on tablets and fresh Android 16 installs (Issue #223).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var nsigWarmed = false
            playerPreferences.proxyConfig.collectLatest { proxyConfig ->
                applyProxyConfig(proxyConfig)
                // Ordered after the first proxy application so the warm-up honours it. Resolving
                // the remote n-decoder player id is a round trip that the first video of a session
                // would otherwise pay on its path to first frame; it is persisted for 24h, so on
                // most launches this is only a disk read.
                if (!nsigWarmed) {
                    nsigWarmed = true
                    PipePipeNsigDecoder.warmUp()
                }
            }
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = getSharedPreferences("flow_prefs", MODE_PRIVATE)
                val cached = prefs.getString(VISITOR_DATA_KEY, null)
                val cachedAt = prefs.getLong(VISITOR_DATA_FETCHED_AT_KEY, 0L)
                val cacheIsFresh =
                    cachedAt > 0L &&
                        System.currentTimeMillis() - cachedAt < VISITOR_DATA_MAX_AGE_MS
                if (!cached.isNullOrEmpty() && cacheIsFresh) {
                    YouTube.visitorData = cached
                    Log.d(TAG, "visitorData restored from prefs")
                } else {
                    YouTube
                        .visitorData()
                        .onSuccess { data ->
                            if (!data.isNullOrEmpty()) {
                                prefs
                                    .edit()
                                    .putString(VISITOR_DATA_KEY, data)
                                    .putLong(VISITOR_DATA_FETCHED_AT_KEY, System.currentTimeMillis())
                                    .apply()
                                YouTube.visitorData = data
                                Log.d(TAG, "visitorData fetched and cached")
                            }
                        }.onFailure { e ->
                            Log.w(TAG, "visitorData fetch failed: ${e.message}")
                        }
                }
            } catch (e: Exception) {
                Log.w(TAG, "visitorData init error: ${e.message}")
            }
            try {
                com.yashlok.ytbyyashlok.utils.potoken.WebPoTokenSession
                    .prewarm()
            } catch (e: Exception) {
                Log.w(TAG, "WebPoTokenSession prewarm failed: ${e.message}")
            }
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            combine(
                playerPreferences.appLanguage,
                playerPreferences.trendingRegion,
            ) { lang, region ->
                val glCode = normalizeYouTubeCountry(region)
                val hlCode = normalizeYouTubeHostLanguage(lang)
                YouTubeLocale(gl = glCode, hl = hlCode)
            }.collectLatest { newLocale ->
                YouTube.locale = newLocale
                NewPipe.setupLocalization(
                    newPipeLocalization(newLocale.hl),
                    ContentCountry(newLocale.gl),
                )
                Log.d(TAG, "Dynamic YouTube Locale updated: gl=${newLocale.gl}, hl=${newLocale.hl}")
            }
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var lastRegion: String? = null
            playerPreferences.trendingRegion.collectLatest { region ->
                if (lastRegion != null && lastRegion != region) {
                    Log.d(TAG, "Trending region changed from $lastRegion to $region. Invalidate visitor data.")
                    val prefs = getSharedPreferences("flow_prefs", MODE_PRIVATE)
                    prefs
                        .edit()
                        .remove(VISITOR_DATA_KEY)
                        .remove(VISITOR_DATA_FETCHED_AT_KEY)
                        .apply()
                    YouTube.visitorData = null

                    YouTube
                        .visitorData()
                        .onSuccess { data ->
                            if (!data.isNullOrEmpty()) {
                                prefs
                                    .edit()
                                    .putString(VISITOR_DATA_KEY, data)
                                    .putLong(VISITOR_DATA_FETCHED_AT_KEY, System.currentTimeMillis())
                                    .apply()
                                YouTube.visitorData = data
                                Log.d(TAG, "Fresh visitorData fetched for region: $region")
                            }
                        }.onFailure { e ->
                            Log.w(TAG, "Failed to fetch fresh visitorData: ${e.message}")
                        }
                }
                lastRegion = region
            }
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = SubscriptionRepository.getInstance(this@FlowApplication)
                val youtubeRepository = YouTubeRepository.getInstance(playerPreferences, channelReelIndex)
                val repaired =
                    repository.repairVideoThumbnailSubscriptions { channelId ->
                        withTimeoutOrNull(6_000L) {
                            youtubeRepository.fetchChannelAvatarById(channelId)
                        }.orEmpty()
                    }
                if (repaired > 0) {
                    Log.i(TAG, "Repaired $repaired subscription thumbnails")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Subscription thumbnail repair failed: ${e.message}")
            }
        }
    }

    private fun applyProxyConfig(config: com.yashlok.ytbyyashlok.network.AppProxyConfig) {
        AppProxyManager.update(config)
        YouTube.proxy = AppProxyManager.currentProxy()
        YouTube.proxyAuth = AppProxyManager.currentHttpProxyAuthorizationHeader()
        NewPipeExtractor.invalidateClient()
    }

    override fun onTerminate() {
        DiscordPresenceRuntime.shutdown()
        super.onTerminate()
        // Clean up performance dispatcher resources
        PerformanceDispatcher.shutdown()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        FlowCrashHandler.recordPhase("memory", "FlowApplication.onLowMemory")
        releaseVolatileMemory()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        FlowCrashHandler.recordPhase("memory", "FlowApplication.onTrimMemory level=$level")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            releaseVolatileMemory()
        }
    }

    private fun releaseVolatileMemory() {
        if (::imageLoader.isInitialized) {
            imageLoader.memoryCache?.clear()
        }
        if (::okHttpClient.isInitialized) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                okHttpClient.connectionPool.evictAll()
            }
        }
    }
}

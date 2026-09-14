package com.yashlok.ytbyyashlok.data.auth

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.http.Parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val TAG = "YouTubeOAuthManager"

/**
 * Manages the YouTube TV Device Code OAuth 2.0 flow (RFC 8628).
 *
 * The YouTube TV client credentials are public — they are embedded in the YouTube TV APK and
 * used by every open-source YouTube alternative (SkyTube, LibreTube, NewPipe extensions, etc.).
 * No Google Cloud project or OAuth consent screen is required; these are Google's own credentials
 * for a first-party client, accepted as-is by the OAuth endpoint.
 */
object YouTubeOAuthManager {
    // YouTube TV app client credentials (public, from YouTube TV APK)
    private const val CLIENT_ID =
        "861556708454-d6dlm3lh05idd8npek18k6be8ba3oc68.apps.googleusercontent.com"
    private const val CLIENT_SECRET = "SboVhoG9s0rNafixCSGGKXAT"
    private const val SCOPE = "https://www.googleapis.com/auth/youtube"
    private const val DEVICE_CODE_URL = "https://oauth2.googleapis.com/device/code"
    private const val TOKEN_URL = "https://oauth2.googleapis.com/token"

    private val httpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                },
            )
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
        }
    }

    // -------------------------------------------------------------------------
    // Public models
    // -------------------------------------------------------------------------

    data class DeviceCodeResult(
        val userCode: String,
        val verificationUrl: String,
        val deviceCode: String,
        /** Poll interval in seconds. Honour this — exceeding it causes Retry-After. */
        val intervalSeconds: Int,
        val expiresInSeconds: Int,
    )

    data class OAuthToken(
        val accessToken: String,
        val refreshToken: String,
        /** Seconds from issue time. Store `System.currentTimeMillis() + expiresIn * 1000`. */
        val expiresIn: Int,
        val tokenType: String,
    )

    sealed class PollResult {
        data class Success(val token: OAuthToken) : PollResult()
        data object Pending : PollResult()
        data object Expired : PollResult()
        data class Denied(val reason: String) : PollResult()
        data class Error(val message: String) : PollResult()
    }

    // -------------------------------------------------------------------------
    // Wire models (private, only used for HTTP de-serialization)
    // -------------------------------------------------------------------------

    @Serializable
    private data class DeviceCodeResponse(
        @SerialName("device_code") val deviceCode: String,
        @SerialName("user_code") val userCode: String,
        @SerialName("verification_url") val verificationUrl: String,
        @SerialName("expires_in") val expiresIn: Int,
        val interval: Int = 5,
    )

    @Serializable
    private data class TokenResponse(
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Int? = null,
        @SerialName("token_type") val tokenType: String? = null,
        val error: String? = null,
        @SerialName("error_description") val errorDescription: String? = null,
    )

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Step 1 — start a device authorization flow.
     *
     * Show [DeviceCodeResult.userCode] and [DeviceCodeResult.verificationUrl] to the user, then
     * call [pollForToken] in a loop.
     */
    suspend fun startDeviceFlow(): Result<DeviceCodeResult> = runCatching {
        val response =
            httpClient
                .submitForm(
                    url = DEVICE_CODE_URL,
                    formParameters =
                        Parameters.build {
                            append("client_id", CLIENT_ID)
                            append("scope", SCOPE)
                        },
                ).body<DeviceCodeResponse>()
        DeviceCodeResult(
            userCode = response.userCode,
            verificationUrl = response.verificationUrl,
            deviceCode = response.deviceCode,
            intervalSeconds = response.interval,
            expiresInSeconds = response.expiresIn,
        )
    }

    /**
     * Step 2 — poll once for a token.
     *
     * Call this on a timer with [DeviceCodeResult.intervalSeconds] spacing. Caller is responsible
     * for the loop and honouring the interval.
     */
    suspend fun pollForToken(deviceCode: String): PollResult {
        return try {
            val response =
                httpClient
                    .submitForm(
                        url = TOKEN_URL,
                        formParameters =
                            Parameters.build {
                                append("client_id", CLIENT_ID)
                                append("client_secret", CLIENT_SECRET)
                                append("device_code", deviceCode)
                                append("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                            },
                    ).body<TokenResponse>()

            when {
                response.accessToken != null && response.refreshToken != null -> {
                    PollResult.Success(
                        OAuthToken(
                            accessToken = response.accessToken,
                            refreshToken = response.refreshToken,
                            expiresIn = response.expiresIn ?: 3600,
                            tokenType = response.tokenType ?: "Bearer",
                        ),
                    )
                }
                response.error == "authorization_pending" -> PollResult.Pending
                response.error == "slow_down" -> {
                    // Server asks us to slow down; caller should add 5 s to interval
                    delay(5_000)
                    PollResult.Pending
                }
                response.error == "expired_token" -> PollResult.Expired
                response.error == "access_denied" -> PollResult.Denied("access_denied")
                else -> PollResult.Error(response.error ?: "unknown_error")
            }
        } catch (e: Exception) {
            Log.w(TAG, "pollForToken failed: ${e.message}")
            PollResult.Error(e.message ?: "network_error")
        }
    }

    /**
     * Exchange a persisted [refreshToken] for a new [OAuthToken].
     *
     * Call this at startup when the stored access token is expired or about to expire
     * (within 5 minutes), before applying it to InnerTube.
     */
    suspend fun refreshToken(refreshToken: String): Result<OAuthToken> = runCatching {
        val response =
            httpClient
                .submitForm(
                    url = TOKEN_URL,
                    formParameters =
                        Parameters.build {
                            append("client_id", CLIENT_ID)
                            append("client_secret", CLIENT_SECRET)
                            append("refresh_token", refreshToken)
                            append("grant_type", "refresh_token")
                        },
                ).body<TokenResponse>()

        if (response.accessToken == null) {
            error("Token refresh failed: ${response.error} — ${response.errorDescription}")
        }

        OAuthToken(
            accessToken = response.accessToken,
            // A refresh response may not return a new refresh token; keep the old one
            refreshToken = refreshToken,
            expiresIn = response.expiresIn ?: 3600,
            tokenType = response.tokenType ?: "Bearer",
        )
    }
}

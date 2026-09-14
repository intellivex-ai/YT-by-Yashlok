package com.yashlok.ytbyyashlok.ui.screens.account

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yashlok.ytbyyashlok.data.auth.AccountSyncManager
import com.yashlok.ytbyyashlok.data.auth.YouTubeOAuthManager
import com.yashlok.ytbyyashlok.data.local.AccountPreferences
import com.yashlok.ytbyyashlok.innertube.YouTube
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "LoginViewModel"

sealed class LoginUiState {
    data object Idle : LoginUiState()
    data object Loading : LoginUiState()
    data class AwaitingUserAction(
        val userCode: String,
        val verificationUrl: String,
    ) : LoginUiState()
    data object Expired : LoginUiState()
    data class Denied(val reason: String) : LoginUiState()
    data class Error(val message: String) : LoginUiState()
    data object Success : LoginUiState()
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accountSyncManager: AccountSyncManager,
) : ViewModel() {
    private val accountPreferences = AccountPreferences(context)

    private val _state = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    private var pollJob: Job? = null

    fun startLogin() {
        pollJob?.cancel()
        _state.value = LoginUiState.Loading
        pollJob = viewModelScope.launch {
            val deviceResult = YouTubeOAuthManager.startDeviceFlow()
            deviceResult.onFailure { e ->
                Log.w(TAG, "startDeviceFlow failed: ${e.message}")
                _state.value = LoginUiState.Error(e.message ?: "network_error")
                return@launch
            }

            val device = deviceResult.getOrThrow()
            _state.value = LoginUiState.AwaitingUserAction(
                userCode = device.userCode,
                verificationUrl = device.verificationUrl,
            )

            val expireAt = System.currentTimeMillis() + device.expiresInSeconds * 1_000L
            var intervalMs = device.intervalSeconds * 1_000L

            while (System.currentTimeMillis() < expireAt) {
                delay(intervalMs)
                when (val poll = YouTubeOAuthManager.pollForToken(device.deviceCode)) {
                    is YouTubeOAuthManager.PollResult.Pending -> {
                        // keep polling
                    }
                    is YouTubeOAuthManager.PollResult.Success -> {
                        val token = poll.token
                        val nowMs = System.currentTimeMillis()
                        accountPreferences.saveTokens(
                            accessToken = token.accessToken,
                            refreshToken = token.refreshToken,
                            expiresAt = nowMs + token.expiresIn * 1_000L,
                        )
                        YouTube.accessToken = token.accessToken
                        YouTube.useLoginForBrowse = true

                        // Fetch and cache the account profile
                        YouTube.accountInfo().onSuccess { info ->
                            viewModelScope.launch {
                                accountPreferences.saveAccountInfo(
                                    dataSyncId = null,
                                    name = info.name,
                                    email = info.email,
                                    handle = info.channelHandle,
                                    avatarUrl = info.thumbnailUrl,
                                )
                            }
                        }.onFailure { e ->
                            Log.w(TAG, "accountInfo fetch failed: ${e.message}")
                        }

                        // Automatically sync subscriptions, liked videos, watch later, playlists, notifications
                        viewModelScope.launch {
                            accountSyncManager.syncAll()
                        }

                        _state.value = LoginUiState.Success
                        return@launch
                    }
                    is YouTubeOAuthManager.PollResult.Expired -> {
                        _state.value = LoginUiState.Expired
                        return@launch
                    }
                    is YouTubeOAuthManager.PollResult.Denied -> {
                        _state.value = LoginUiState.Denied(poll.reason)
                        return@launch
                    }
                    is YouTubeOAuthManager.PollResult.Error -> {
                        // Increase interval on error to avoid hammering the endpoint
                        intervalMs = (intervalMs * 1.5).toLong().coerceAtMost(30_000L)
                    }
                }
            }
            _state.value = LoginUiState.Expired
        }
    }

    fun copyCode(code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("YouTube sign-in code", code))
    }

    fun reset() {
        pollJob?.cancel()
        _state.value = LoginUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
    }
}

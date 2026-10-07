package com.yashlok.ytbyyashlok.data.auth

import android.content.Context
import com.yashlok.ytbyyashlok.innertube.YouTube
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

data class YouTubeSessionState(
    val profile: YouTubeSessionStore.Profile? = null,
    val isRestoring: Boolean = true,
) {
    val isSignedIn: Boolean get() = profile != null
}

/** Owns the one authenticated InnerTube session used by the process. */
@Singleton
class YouTubeSessionManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = YouTubeSessionStore(context)
    private val _state = MutableStateFlow(YouTubeSessionState())
    val state: StateFlow<YouTubeSessionState> = _state.asStateFlow()

    suspend fun restore() {
        val encrypted = store.encryptedCookie.first()
        val cookie = encrypted?.let(YouTubeSessionCipher::decrypt)
        if (cookie == null) {
            if (encrypted != null) store.clear()
            clearInMemory()
            _state.value = YouTubeSessionState(isRestoring = false)
            return
        }
        val profile = store.profile.first()
        if (profile == null) {
            store.clear()
            clearInMemory()
            _state.value = YouTubeSessionState(isRestoring = false)
            return
        }
        apply(cookie)
        _state.value = YouTubeSessionState(profile = profile, isRestoring = false)
    }

    /**
     * Validates a pasted Cookie header through YouTube Music's account menu before persisting it.
     * The original text is never logged or included in thrown errors.
     */
    suspend fun import(cookieHeader: String): Result<YouTubeSessionStore.Profile> = runCatching {
        val cookie = normalize(cookieHeader)
        require(hasSigningCookie(cookie)) { "This Cookie header does not contain a YouTube signing cookie." }
        apply(cookie)
        val account = YouTube.accountInfo().getOrElse { error("YouTube Music could not validate this session.") }
        val profile = YouTubeSessionStore.Profile(
            name = account.name,
            email = account.email,
            handle = account.channelHandle,
            avatarUrl = account.thumbnailUrl,
        )
        store.save(cookie, profile)
        _state.value = YouTubeSessionState(profile = profile, isRestoring = false)
        profile
    }.onFailure {
        clearInMemory()
        _state.value = YouTubeSessionState(isRestoring = false)
    }

    suspend fun signOut() {
        store.clear()
        clearInMemory()
        _state.value = YouTubeSessionState(isRestoring = false)
    }

    private fun apply(cookie: String) {
        YouTube.cookie = cookie
        YouTube.useLoginForBrowse = true
    }

    private fun clearInMemory() {
        YouTube.cookie = null
        YouTube.dataSyncId = null
        YouTube.useLoginForBrowse = false
    }

    private fun normalize(value: String): String = value
        .trim()
        .removePrefix("Cookie:")
        .trim()
        .replace(Regex("[\\r\\n]+"), "; ")
        .takeIf { it.isNotBlank() }
        ?: error("Paste a Cookie header from a signed-in YouTube Music session.")

    private fun hasSigningCookie(cookie: String): Boolean =
        cookie.split(';').any { part ->
            part.substringBefore('=').trim() in signingCookies && part.substringAfter('=', "").trim().isNotEmpty()
        }

    private companion object {
        val signingCookies = setOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")
    }
}

package com.yashlok.ytbyyashlok.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.accountPreferencesDataStore by safePreferencesDataStore(name = "account_preferences")

/**
 * Persists YouTube OAuth tokens and cached account info across app launches.
 *
 * Tokens come from the YouTube TV device-code OAuth flow (see [YouTubeOAuthManager]).
 * The cached account info (name, email, handle, avatar) is fetched once after each login
 * from [YouTube.accountInfo()] and stored here so the UI does not need a network call to
 * show the user's avatar on every cold start.
 */
class AccountPreferences(context: Context) {
    private val dataStore = context.applicationContext.accountPreferencesDataStore

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        /** Epoch milliseconds at which the access token expires. */
        val TOKEN_EXPIRES_AT = longPreferencesKey("token_expires_at")
        val DATA_SYNC_ID = stringPreferencesKey("data_sync_id")
        val ACCOUNT_NAME = stringPreferencesKey("account_name")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_HANDLE = stringPreferencesKey("account_handle")
        val ACCOUNT_AVATAR_URL = stringPreferencesKey("account_avatar_url")
    }

    val accessToken: Flow<String?> = dataStore.data.map { it[Keys.ACCESS_TOKEN] }
    val refreshToken: Flow<String?> = dataStore.data.map { it[Keys.REFRESH_TOKEN] }
    val tokenExpiresAt: Flow<Long> = dataStore.data.map { it[Keys.TOKEN_EXPIRES_AT] ?: 0L }
    val dataSyncId: Flow<String?> = dataStore.data.map { it[Keys.DATA_SYNC_ID] }
    val accountName: Flow<String?> = dataStore.data.map { it[Keys.ACCOUNT_NAME] }
    val accountEmail: Flow<String?> = dataStore.data.map { it[Keys.ACCOUNT_EMAIL] }
    val accountHandle: Flow<String?> = dataStore.data.map { it[Keys.ACCOUNT_HANDLE] }
    val accountAvatarUrl: Flow<String?> = dataStore.data.map { it[Keys.ACCOUNT_AVATAR_URL] }

    /** True when a valid session is stored; does not check token expiry. */
    val isLoggedIn: Flow<Boolean> = dataStore.data.map { it[Keys.ACCESS_TOKEN] != null }

    suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        expiresAt: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.TOKEN_EXPIRES_AT] = expiresAt
        }
    }

    suspend fun updateAccessToken(
        accessToken: String,
        expiresAt: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.TOKEN_EXPIRES_AT] = expiresAt
        }
    }

    suspend fun saveAccountInfo(
        dataSyncId: String?,
        name: String?,
        email: String?,
        handle: String?,
        avatarUrl: String?,
    ) {
        dataStore.edit { prefs ->
            dataSyncId?.let { prefs[Keys.DATA_SYNC_ID] = it }
            name?.let { prefs[Keys.ACCOUNT_NAME] = it }
            email?.let { prefs[Keys.ACCOUNT_EMAIL] = it }
            handle?.let { prefs[Keys.ACCOUNT_HANDLE] = it }
            avatarUrl?.let { prefs[Keys.ACCOUNT_AVATAR_URL] = it }
        }
    }

    /** Clears all auth state — call on sign-out. */
    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}

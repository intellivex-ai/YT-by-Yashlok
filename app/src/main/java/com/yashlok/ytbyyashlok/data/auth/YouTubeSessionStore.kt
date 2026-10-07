package com.yashlok.ytbyyashlok.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.yashlok.ytbyyashlok.data.local.safePreferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

private val Context.youTubeSessionDataStore by safePreferencesDataStore(name = "youtube_session")

/**
 * Persists a user-supplied YouTube web session without ever writing its cookie in plaintext.
 *
 * The encrypted payload is only decryptable by the Android Keystore key generated for this app
 * installation. Clearing app data or signing out makes the session unavailable by design.
 */
class YouTubeSessionStore(context: Context) {
    private val dataStore = context.applicationContext.youTubeSessionDataStore

    private object Keys {
        val CIPHER_TEXT = stringPreferencesKey("encrypted_cookie")
        val NAME = stringPreferencesKey("account_name")
        val EMAIL = stringPreferencesKey("account_email")
        val HANDLE = stringPreferencesKey("account_handle")
        val AVATAR_URL = stringPreferencesKey("account_avatar_url")
    }

    data class Profile(
        val name: String,
        val email: String?,
        val handle: String?,
        val avatarUrl: String?,
    )

    val encryptedCookie: Flow<String?> = dataStore.data.map { it[Keys.CIPHER_TEXT] }
    val profile: Flow<Profile?> = dataStore.data.map { preferences ->
        preferences[Keys.NAME]?.takeIf { it.isNotBlank() }?.let { name ->
            Profile(
                name = name,
                email = preferences[Keys.EMAIL],
                handle = preferences[Keys.HANDLE],
                avatarUrl = preferences[Keys.AVATAR_URL],
            )
        }
    }

    suspend fun save(cookie: String, profile: Profile) {
        val encrypted = YouTubeSessionCipher.encrypt(cookie)
        dataStore.edit { preferences ->
            preferences[Keys.CIPHER_TEXT] = encrypted
            preferences[Keys.NAME] = profile.name
            profile.email?.let { preferences[Keys.EMAIL] = it } ?: preferences.remove(Keys.EMAIL)
            profile.handle?.let { preferences[Keys.HANDLE] = it } ?: preferences.remove(Keys.HANDLE)
            profile.avatarUrl?.let { preferences[Keys.AVATAR_URL] = it } ?: preferences.remove(Keys.AVATAR_URL)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }
}

internal object YouTubeSessionCipher {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "yt_by_yashlok_youtube_session"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(payload: String): String? = runCatching {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes.copyOfRange(0, IV_BYTES)))
        cipher.doFinal(bytes.copyOfRange(IV_BYTES, bytes.size)).toString(Charsets.UTF_8)
    }.getOrNull()

    private fun key(): javax.crypto.SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }
}

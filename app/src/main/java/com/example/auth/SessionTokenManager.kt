package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseUser
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.madarSessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "madar_auth_session")

data class LocalAuthSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val authToken: String,
    val authenticatedAtEpochMs: Long,
    val installSentinelId: String = ""
) {
    val isActive: Boolean
        get() = uid.isNotBlank() && authToken.isNotBlank()
}

interface SessionTokenStore {
    val sessionFlow: Flow<LocalAuthSession?>
    suspend fun readSession(): LocalAuthSession?
    suspend fun writeSession(session: LocalAuthSession)
    suspend fun clearSession()
}

class InMemorySessionTokenStore : SessionTokenStore {
    private val state = MutableStateFlow<LocalAuthSession?>(null)
    override val sessionFlow: Flow<LocalAuthSession?> = state

    override suspend fun readSession(): LocalAuthSession? = state.value

    override suspend fun writeSession(session: LocalAuthSession) {
        state.value = session
    }

    override suspend fun clearSession() {
        state.value = null
    }
}

private object SessionCryptoHelper {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "madar_session_token_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGenerator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGenerator.generateKey()
        }
    }.getOrNull()

    fun encrypt(plainText: String): String {
        val key = getOrCreateKey() ?: return "raw:${Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)}"
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "gcm:$ivB64:$dataB64"
        }.getOrElse {
            "raw:${Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)}"
        }
    }

    fun decrypt(stored: String): String {
        if (stored.isBlank()) return ""
        if (stored.startsWith("raw:")) {
            return runCatching {
                String(Base64.decode(stored.removePrefix("raw:"), Base64.NO_WRAP), StandardCharsets.UTF_8)
            }.getOrDefault("")
        }
        if (stored.startsWith("gcm:")) {
            val parts = stored.split(":")
            if (parts.size == 3) {
                val key = getOrCreateKey() ?: return ""
                return runCatching {
                    val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                    val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH, iv))
                    String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
                }.getOrDefault("")
            }
        }
        return stored
    }
}

class DataStoreSessionTokenStore(private val context: Context) : SessionTokenStore {
    private val appContext = context.applicationContext

    private object Keys {
        val UID = stringPreferencesKey("session_uid")
        val EMAIL = stringPreferencesKey("session_email")
        val DISPLAY_NAME = stringPreferencesKey("session_display_name")
        val TOKEN_ENC = stringPreferencesKey("session_auth_token_enc")
        val AUTH_EPOCH_MS = longPreferencesKey("session_authenticated_at_ms")
        val INSTALL_SENTINEL_ID = stringPreferencesKey("session_install_sentinel_id")
    }

    override val sessionFlow: Flow<LocalAuthSession?> = appContext.madarSessionDataStore.data.map { prefs ->
        val uid = prefs[Keys.UID].orEmpty()
        val encryptedToken = prefs[Keys.TOKEN_ENC].orEmpty()
        val decryptedToken = SessionCryptoHelper.decrypt(encryptedToken)
        if (uid.isBlank() || decryptedToken.isBlank()) {
            null
        } else {
            LocalAuthSession(
                uid = uid,
                email = prefs[Keys.EMAIL].orEmpty(),
                displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
                authToken = decryptedToken,
                authenticatedAtEpochMs = prefs[Keys.AUTH_EPOCH_MS] ?: 0L,
                installSentinelId = prefs[Keys.INSTALL_SENTINEL_ID].orEmpty()
            )
        }
    }

    override suspend fun readSession(): LocalAuthSession? = sessionFlow.first()

    override suspend fun writeSession(session: LocalAuthSession) {
        val encryptedToken = SessionCryptoHelper.encrypt(session.authToken)
        appContext.madarSessionDataStore.edit { prefs ->
            prefs[Keys.UID] = session.uid
            prefs[Keys.EMAIL] = session.email
            prefs[Keys.DISPLAY_NAME] = session.displayName
            prefs[Keys.TOKEN_ENC] = encryptedToken
            prefs[Keys.AUTH_EPOCH_MS] = session.authenticatedAtEpochMs
            prefs[Keys.INSTALL_SENTINEL_ID] = session.installSentinelId
        }
    }

    override suspend fun clearSession() {
        appContext.madarSessionDataStore.edit { prefs ->
            prefs.remove(Keys.UID)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.TOKEN_ENC)
            prefs.remove(Keys.AUTH_EPOCH_MS)
            prefs.remove(Keys.INSTALL_SENTINEL_ID)
        }
    }
}

class SessionTokenManager(
    private val store: SessionTokenStore
) {
    constructor(context: Context) : this(DataStoreSessionTokenStore(context))

    val sessionFlow: Flow<LocalAuthSession?> = store.sessionFlow

    suspend fun readSession(): LocalAuthSession? = store.readSession()

    suspend fun saveSession(
        uid: String,
        email: String,
        displayName: String,
        authToken: String,
        authenticatedAtEpochMs: Long = System.currentTimeMillis(),
        installSentinelId: String = ""
    ) {
        if (uid.isBlank() || authToken.isBlank()) return
        store.writeSession(
            LocalAuthSession(
                uid = uid,
                email = email,
                displayName = displayName,
                authToken = authToken,
                authenticatedAtEpochMs = authenticatedAtEpochMs,
                installSentinelId = installSentinelId
            )
        )
    }

    suspend fun persistFirebaseUser(
        user: FirebaseUser,
        installSentinelId: String = ""
    ): LocalAuthSession? {
        val uid = user.uid
        if (uid.isBlank()) return null
        val token = runCatching { user.getIdToken(false).await()?.token }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: store.readSession()?.takeIf { it.uid == uid }?.authToken
            ?: "firebase_session:$uid"
        val resolvedSentinel = installSentinelId.ifBlank {
            store.readSession()?.installSentinelId.orEmpty()
        }
        val session = LocalAuthSession(
            uid = uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty(),
            authToken = token,
            authenticatedAtEpochMs = System.currentTimeMillis(),
            installSentinelId = resolvedSentinel
        )
        store.writeSession(session)
        return session
    }

    suspend fun clearSession() {
        store.clearSession()
    }
}

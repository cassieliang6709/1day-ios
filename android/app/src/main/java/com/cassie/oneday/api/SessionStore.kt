package com.cassie.oneday.api

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class Session(val token: String, val userId: String, val expiresAtSeconds: Long) {
    val authorId: String get() = Ids.authorId(userId)
}

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("oneday.session", Context.MODE_PRIVATE)
    private val listeners = mutableListOf<(Session?) -> Unit>()

    fun load(): Session? {
        val blob = prefs.getString(KEY, null) ?: return null
        return runCatching {
            val raw = Base64.decode(blob, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
            val plain = cipher.doFinal(raw, 12, raw.size - 12)
            Json.decodeFromString<Session>(String(plain))
        }.getOrNull()
    }

    fun save(session: Session) {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val body = cipher.doFinal(Json.encodeToString(Session.serializer(), session).toByteArray())
        prefs.edit().putString(KEY, Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)).apply()
        listeners.forEach { it(session) }
    }

    fun delete() {
        prefs.edit().remove(KEY).apply()
        listeners.forEach { it(null) }
    }

    fun observe(listener: (Session?) -> Unit) {
        listeners += listener
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val KEY = "session"
        const val ALIAS = "oneday.session.key"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}

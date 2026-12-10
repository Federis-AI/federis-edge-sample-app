package com.federis.edge.sample

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.federis.edge.catalog.HubCredentials
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * User-entered Hugging Face access token, encrypted with a non-exportable Android Keystore AES-GCM key.
 * Never bundled, logged or displayed; only the last four characters are shown. Fails closed: an
 * unreadable token is deleted and treated as absent.
 */
class HubTokenStore(context: Context) : HubCredentials {
    private val prefs = context.applicationContext.getSharedPreferences("hub-token", Context.MODE_PRIVATE)

    override fun token(): String? {
        val stored = prefs.getString(VALUE, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
            String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
        } catch (_: Exception) { clear(); null }
    }

    fun save(token: String) {
        val value = token.trim()
        require(value.length in 8..4096 && value.all { it.code in 33..126 }) { "Invalid token" }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        check(cipher.iv.size == IV_BYTES)
        check(prefs.edit().putString(VALUE, Base64.encodeToString(sealed, Base64.NO_WRAP)).commit())
    }

    fun clear() { prefs.edit().remove(VALUE).commit() }

    /** "…abcd" when a token is stored, else null. */
    fun hint(): String? = token()?.let { "…" + it.takeLast(4) }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }

    private companion object {
        const val ALIAS = "federis-sample-hub-token"; const val VALUE = "sealed"
        const val TRANSFORMATION = "AES/GCM/NoPadding"; const val IV_BYTES = 12
    }
}

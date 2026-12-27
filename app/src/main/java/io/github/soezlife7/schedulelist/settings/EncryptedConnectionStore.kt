package io.github.soezlife7.schedulelist.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 토큰을 Android Keystore 키로 암호화해 앱 전용 저장소에 둔다.
 * 키는 휴대폰 밖으로 나가지 않으므로 파일만 복사해서는 토큰을 읽을 수 없다.
 */
class EncryptedConnectionStore(context: Context, name: String = "notion-connection") : ConnectionStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val keyAlias = name
    private val state = MutableStateFlow(load())

    override val connection: StateFlow<NotionConnection?> = state

    override fun save(connection: NotionConnection) {
        val encrypted = encrypt(connection.token)
        prefs.edit(commit = true) {
            putString(KEY_TOKEN, encrypted)
            putString(KEY_SOURCE_ID, connection.sourceId)
            putString(KEY_SOURCE_TITLE, connection.sourceTitle)
        }
        state.value = connection
    }

    override fun clear() {
        prefs.edit(commit = true) { clear() }
        keyStore().deleteEntry(keyAlias)
        state.value = null
    }

    private fun load(): NotionConnection? {
        val token = prefs.getString(KEY_TOKEN, null)?.let(::decryptOrNull) ?: return null
        val sourceId = prefs.getString(KEY_SOURCE_ID, null) ?: return null
        return NotionConnection(token, sourceId, prefs.getString(KEY_SOURCE_TITLE, null).orEmpty())
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key() ?: createKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    /** 새 휴대폰으로 옮겨 키가 없으면 풀 수 없다. 그때는 연결이 없는 것으로 보고 다시 입력받는다. */
    private fun decryptOrNull(text: String): String? = try {
        val bytes = Base64.decode(text, Base64.NO_WRAP)
        key()?.let { key ->
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
        }
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun keyStore() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun key(): SecretKey? = keyStore().getKey(keyAlias, null) as? SecretKey

    private fun createKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val KEY_TOKEN = "token"
        const val KEY_SOURCE_ID = "source_id"
        const val KEY_SOURCE_TITLE = "source_title"
    }
}

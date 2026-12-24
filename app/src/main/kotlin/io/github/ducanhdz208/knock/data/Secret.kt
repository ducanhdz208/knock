package io.github.ducanhdz208.knock.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One of the person's own API keys, locked with a key that never leaves the phone's secure hardware. */
class Secret(context: Context, name: String) {

    private val file = File(context.noBackupFilesDir, "$name.bin")

    fun exists(): Boolean = file.exists()

    fun read(): String? = try {
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, lock(), GCMParameterSpec(128, bytes, 0, NONCE))
        cipher.doFinal(bytes, NONCE, bytes.size - NONCE).decodeToString()
    } catch (_: IOException) {
        null
    } catch (e: GeneralSecurityException) {
        Log.w("Knock", "The saved API key can no longer be read", e)
        null
    }

    fun write(value: String) {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, lock())
        file.writeBytes(cipher.iv + cipher.doFinal(value.encodeToByteArray()))
    }

    fun forget() {
        file.delete()
    }

    private fun lock(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val purpose = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, purpose)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "api_key"
        const val CIPHER = "AES/GCM/NoPadding"
        const val NONCE = 12
    }
}

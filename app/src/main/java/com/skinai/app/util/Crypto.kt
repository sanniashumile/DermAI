package com.skinai.app.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM encryption with a key kept in the Android Keystore. The key never leaves the
 * phone's secure hardware (where available) and is not included in backups, so encrypted
 * photos and settings can only be read by this app on this phone.
 *
 * Format of encrypted bytes: [12-byte IV][ciphertext + 16-byte tag].
 */
object Crypto {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "dermai_data_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    /** Prefix that marks an encrypted string in settings, so older plain values can be told apart. */
    private const val STRING_PREFIX = "enc1:"

    @Synchronized
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return iv + body
    }

    fun decrypt(data: ByteArray): ByteArray {
        require(data.size > IV_SIZE) { "Encrypted data too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 0, IV_SIZE))
        return cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)
    }

    fun isEncryptedString(value: String) = value.startsWith(STRING_PREFIX)

    fun encryptString(plain: String): String =
        STRING_PREFIX + Base64.encodeToString(encrypt(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)

    /**
     * Returns the plain text. A value saved before encryption was added is returned as it is.
     * Returns null if the value can't be decrypted (for example the Keystore key was lost).
     */
    fun decryptString(value: String): String? {
        if (!isEncryptedString(value)) return value
        return try {
            String(decrypt(Base64.decode(value.removePrefix(STRING_PREFIX), Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }
}

package com.example.taskorganizer

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wraps the portable backup password with a device-only key, separate for each profile. */
internal object AutomaticBackupPassword {
    private const val IV_BYTES = 12
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun seal(profile: String, password: CharArray): String {
        val alias = alias(profile)
        val key = keyStore().getKey(alias, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build()
                )
            }.generateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == IV_BYTES)
        val plain = ByteBuffer.allocate(password.size * Char.SIZE_BYTES)
        return try {
            plain.asCharBuffer().put(password)
            Base64.encodeToString(cipher.iv + cipher.doFinal(plain.array()), Base64.NO_WRAP)
        } finally {
            plain.array().fill(0)
        }
    }

    fun open(profile: String, sealed: String): CharArray {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        require(bytes.size > IV_BYTES)
        val key = checkNotNull(keyStore().getKey(alias(profile), null) as? SecretKey)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_BYTES))
        val plain = cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)
        return try {
            require(plain.size % Char.SIZE_BYTES == 0)
            CharArray(plain.size / Char.SIZE_BYTES).also { ByteBuffer.wrap(plain).asCharBuffer().get(it) }
        } finally {
            plain.fill(0)
        }
    }

    fun remove(profile: String) {
        keyStore().deleteEntry(alias(profile))
    }

    private fun alias(profile: String) = "task_organizer_automatic_backup.$profile"
    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
}

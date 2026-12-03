package com.example.taskorganizer

import java.security.NoSuchAlgorithmException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.bouncycastle.crypto.PBEParametersGenerator
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter

/** Preserve PBKDF2-HMAC-SHA256 and its existing UTF-8 encoding on older Android versions. */
internal fun derivePasswordKey(password: CharArray, salt: ByteArray, iterations: Int, bits: Int): ByteArray {
    val spec = PBEKeySpec(password, salt, iterations, bits)
    try {
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: NoSuchAlgorithmException) {
            derivePasswordKeyFallback(password, salt, iterations, bits)
        }
    } finally {
        spec.clearPassword()
    }
}

internal fun derivePasswordKeyFallback(password: CharArray, salt: ByteArray, iterations: Int, bits: Int): ByteArray {
    val encodedPassword = PBEParametersGenerator.PKCS5PasswordToUTF8Bytes(password)
    try {
        val generator = PKCS5S2ParametersGenerator(SHA256Digest())
        generator.init(encodedPassword, salt, iterations)
        return (generator.generateDerivedParameters(bits) as KeyParameter).key
    } finally {
        encodedPassword.fill(0)
    }
}

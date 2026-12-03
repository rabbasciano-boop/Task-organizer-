package com.example.taskorganizer

import java.io.ByteArrayOutputStream
import javax.crypto.Cipher

/** Processes one authenticated GCM message in bounded input chunks, without changing its format. */
internal fun archiveCipherFinal(cipher: Cipher, input: ByteArray): ByteArray {
    val result = ByteArrayOutputStream()
    for (offset in input.indices step 16_384) {
        cipher.update(input, offset, minOf(16_384, input.size - offset))?.let(result::write)
    }
    // Nothing is returned to the caller until GCM authentication has succeeded.
    result.write(cipher.doFinal())
    return result.toByteArray()
}

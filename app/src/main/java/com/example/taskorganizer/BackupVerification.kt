package com.example.taskorganizer

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest

internal const val MAX_BACKUP_FILE_BYTES = 10 * 1024 * 1024

internal fun readBackupBytes(input: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= MAX_BACKUP_FILE_BYTES) { "Backup too large" }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

/** Checks the exact saved bytes and decodes them without restoring or modifying the archive. */
internal fun verifySavedBackup(input: InputStream, expected: ByteArray, decode: (ByteArray) -> Unit) {
    val saved = readBackupBytes(input)
    require(MessageDigest.isEqual(expected, saved)) { "Backup readback differs from export" }
    decode(saved)
}

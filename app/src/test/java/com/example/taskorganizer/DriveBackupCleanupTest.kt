package com.example.taskorganizer

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DriveBackupCleanupTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun expiredCopiesAreRemovedButRecentCopiesAreKept() {
        val directory = folder.newFolder()
        val old = File(directory, "old.tob").apply { writeText("encrypted"); setLastModified(1_000L) }
        val recent = File(directory, "recent.tob").apply { writeText("encrypted"); setLastModified(8L * 24 * 60 * 60 * 1000) }
        cleanDriveBackupCopies(directory, now = 9L * 24 * 60 * 60 * 1000)
        assertFalse(old.exists())
        assertTrue(recent.exists())
        cleanDriveBackupCopies(directory, all = true)
        assertFalse(recent.exists())
    }
}

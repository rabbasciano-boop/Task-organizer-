package com.example.taskorganizer

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalProfileDataTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun missingOrEmptyProfilesFolderHasNoData() {
        assertFalse(hasLocalProfileData(File(folder.root, "organizer-profiles"), legacyArchiveExists = false))
        val profiles = folder.newFolder("organizer-profiles")
        File(profiles, "guest").mkdirs()
        File(profiles, "account_abc").mkdirs()
        assertFalse(hasLocalProfileData(profiles, legacyArchiveExists = false))
    }

    @Test fun anyFileInAnyProfileCountsAsData() {
        val profiles = folder.newFolder("organizer-profiles")
        File(profiles, "guest").mkdirs()
        File(File(profiles, "account_abc").apply { mkdirs() }, "task-organizer-unreadable-1.enc").writeText("x")
        assertTrue(hasLocalProfileData(profiles, legacyArchiveExists = false))
    }

    @Test fun legacyArchiveCountsAsData() {
        assertTrue(hasLocalProfileData(folder.newFolder("organizer-profiles"), legacyArchiveExists = true))
    }

    @Test fun strayFileNextToProfilesIsIgnored() {
        val profiles = folder.newFolder("organizer-profiles")
        File(profiles, ".DS_Store").writeText("x")
        assertFalse(hasLocalProfileData(profiles, legacyArchiveExists = false))
    }
}

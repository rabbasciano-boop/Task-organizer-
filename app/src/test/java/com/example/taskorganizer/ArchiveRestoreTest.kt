package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveRestoreTest {
    @Test
    fun aRefreshFailureAfterTheWriteIsStillASuccessfulRestore() {
        var written = false
        var refreshed = false
        val result = restoreArchive(write = { written = true }, refresh = {
            refreshed = true
            throw IllegalStateException("Maximum limit of concurrent alarms 500 reached")
        })

        assertTrue(written)
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().refreshFailed)
        assertTrue(refreshed)
    }

    @Test
    fun aFailedWriteKeepsItsErrorAndSkipsTheRefresh() {
        var refreshed = false
        val error = IllegalStateException("disk full")
        val result = restoreArchive(write = { throw error }, refresh = { refreshed = true })

        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
        assertFalse(refreshed)
    }

    @Test
    fun aFullySuccessfulRestoreReportsNoRefreshFailure() {
        val result = restoreArchive(write = {}, refresh = {})

        assertEquals(ArchiveRestoreOutcome(), result.getOrThrow())
    }
}

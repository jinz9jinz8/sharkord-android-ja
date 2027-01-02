package com.sharkord.android.ui.home.components.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CameraCaptureSessionTest {
    @get:Rule val folder = TemporaryFolder()
    private val sent = mutableListOf<File>()
    private fun open() = CameraCaptureSession { _, file -> sent.add(file) }

    @Test
    fun closingAndReopeningDoesNotAcceptOldResults() {
        val old = open()
        val photo = folder.newFile()
        val video = folder.newFile()
        old.cancel()
        val current = open()
        old.deliver("photo.jpg", photo)
        old.deliver("video.mp4", video)
        assertFalse(photo.exists())
        assertFalse(video.exists())
        assertTrue(sent.isEmpty())
        val fresh = folder.newFile()
        current.deliver("fresh.jpg", fresh)
        current.cancel()
        assertEquals(listOf(fresh), sent)
        assertTrue(fresh.exists())
    }

    @Test
    fun cancellationStopsExportAndIgnoresLateSuccessOrFailure() {
        for (success in listOf(true, false)) {
            val session = open()
            val input = folder.newFile()
            val output = folder.newFile()
            var stops = 0
            session.startExport(input, output) { stops++ }
            session.cancel()
            session.cancel()
            assertEquals(1, stops)
            assertFalse(input.exists())
            assertFalse(output.exists())
            session.finishExport("clip.mp4", input, output, success)
            assertTrue(sent.isEmpty())
        }
    }

    @Test
    fun exportOnlyKeepsSmallerSuccessfulOutput() {
        for ((length, success) in listOf(0 to true, 1 to false, 1 to true, 2 to true, 3 to true)) {
            val session = open()
            val input = folder.newFile().apply { writeBytes(ByteArray(2)) }
            val output = folder.newFile().apply { writeBytes(ByteArray(length)) }
            session.startExport(input, output) { error("Already finished") }
            session.finishExport("clip.mp4", input, output, success)
            session.cancel()
            val useCompressed = length == 1 && success
            assertEquals(if (useCompressed) output else input, sent.last())
            assertEquals(!useCompressed, input.exists())
            assertEquals(useCompressed, output.exists())
        }
    }
}

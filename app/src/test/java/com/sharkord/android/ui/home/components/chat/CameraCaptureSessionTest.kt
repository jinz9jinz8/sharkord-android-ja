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
    private fun open(onFinish: (Int) -> Boolean = { true }) =
        CameraCaptureSession(7, onFinish) { _, file -> sent.add(file) }

    @Test
    fun finishChecksOriginalChannelOnceForDeliveryOrCancellation() {
        val finished = mutableListOf<Int>()
        val first = open { finished.add(it) }
        val photo = folder.newFile()
        first.deliver("photo.jpg", photo)
        first.cancel()
        assertEquals(listOf(7), finished)
        assertEquals(listOf(photo), sent)

        val second = open { finished.add(it) }
        second.cancel()
        second.cancel()
        assertEquals(listOf(7, 7), finished)
    }

    @Test
    fun deletionBeforeDialogDisposalDiscardsPhotoAndVideo() {
        for (name in listOf("photo.jpg", "clip.mp4")) {
            val channels = mutableSetOf(7, 8)
            val session = open { it in channels }
            val result = folder.newFile()
            channels.remove(7)
            session.deliver(name, result)
            assertTrue(session.closed)
            assertFalse(result.exists())
            assertTrue(sent.isEmpty())
        }
    }

    @Test
    fun deletionDuringExportDiscardsBothFilesEvenIfCompressionFails() {
        for (success in listOf(true, false)) {
            val channels = mutableSetOf(7, 8)
            val session = open { it in channels }
            val original = folder.newFile().apply { writeBytes(ByteArray(2)) }
            val output = folder.newFile().apply { writeBytes(ByteArray(1)) }
            session.startExport(original, output) { error("Export already completed") }
            channels.remove(7)
            session.finishExport("clip.mp4", original, output, success)
            assertFalse(original.exists())
            assertFalse(output.exists())
            assertTrue(sent.isEmpty())
        }
    }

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

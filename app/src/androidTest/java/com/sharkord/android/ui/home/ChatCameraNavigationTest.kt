package com.sharkord.android.ui.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.sharkord.android.data.model.Channel
import com.sharkord.android.data.model.JoinServerData
import com.sharkord.android.data.network.ConnectionState
import com.sharkord.android.data.network.ServerEvent
import com.sharkord.android.data.network.SharkordClient
import com.sharkord.android.ui.home.components.chat.CameraCaptureSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

class ChatCameraNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var home: HomeViewModel
    private val server = JoinServerData(
        ownUserId = 7,
        serverName = "Camera test",
        channels = listOf(Channel(1, "First"), Channel(2, "Second"), Channel(3, "DM", isDm = true)),
        readStates = mapOf("2" to 4, "3" to 5)
    )

    @Before
    fun startCapture() {
        rule.runOnUiThread {
            SharkordClient.initialize(rule.activity)
            home = ViewModelProvider(rule.activity)[HomeViewModel::class.java]
            home.handleConnectionStateChange(ConnectionState.Connected(server))
            home.openCamera(1)
            assertEquals(1, home.uiState.value.cameraChannelId)
        }
    }

    @Test
    fun navigationCannotMoveCaptureOrMarkAnotherConversationRead() {
        rule.runOnUiThread {
            val original = home.uiState.value
            home.selectChannel(2)
            home.selectChannel(3)
            home.openCamera(2)
            assertEquals(original, home.uiState.value)
            assertFalse(home.finishCamera(2))
            assertTrue(home.finishCamera(1))
            assertNull(home.uiState.value.cameraChannelId)
            assertFalse(home.finishCamera(1))
        }
    }

    @Test
    fun deletionInvalidatesResultBeforeDialogDisposal() {
        rule.runOnUiThread {
            val session = CameraCaptureSession(1, home::finishCamera) { _, _ -> error("Wrong draft") }
            val file = File.createTempFile("capture_", ".jpg", rule.activity.cacheDir)
            try {
                home.applyServerEvent(ServerEvent.ChannelDeleted(1))
                assertEquals(2, home.uiState.value.selectedChannelId)
                assertNull(home.uiState.value.cameraChannelId)
                session.deliver("late.jpg", file)
                assertFalse(file.exists())
                home.openCamera(1)
                assertNull(home.uiState.value.cameraChannelId)
                home.openCamera(2)
                assertTrue(home.finishCamera(2))
            } finally {
                file.delete()
            }
        }
    }

    @Test
    fun unrelatedDeletionKeepsOriginalCapture() {
        rule.runOnUiThread {
            home.applyServerEvent(ServerEvent.ChannelDeleted(2))
            assertEquals(1, home.uiState.value.cameraChannelId)
            assertTrue(home.finishCamera(1))
        }
    }

    @Test
    fun reconnectWithoutOriginalChannelRejectsPendingResult() {
        rule.runOnUiThread {
            val remaining = server.copy(channels = server.channels.drop(1))
            home.handleConnectionStateChange(ConnectionState.Connected(remaining))
            assertEquals(2, home.uiState.value.selectedChannelId)
            assertNull(home.uiState.value.cameraChannelId)
            assertFalse(home.finishCamera(1))
        }
    }

    @Test
    fun reconnectWithOriginalChannelKeepsCaptureEvenAfterReordering() {
        rule.runOnUiThread {
            val reordered = server.copy(channels = server.channels.reversed())
            home.handleConnectionStateChange(ConnectionState.Connected(reordered))
            assertEquals(1, home.uiState.value.selectedChannelId)
            assertTrue(home.finishCamera(1))
        }
    }
}

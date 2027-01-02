package com.sharkord.android.ui.home

import com.sharkord.android.data.model.Channel
import com.sharkord.android.data.model.JoinServerData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class HomeChannelSelectionTest {
    private val text = Channel(1, "General")
    private val dm = Channel(2, "DM", isDm = true)
    private val voice = Channel(3, "Voice", type = "VOICE")
    private val server = JoinServerData(7, "Server", channels = listOf(text, dm, voice))
    private val chat = HomeUiState(
        serverData = server,
        selectedServerChannelId = text.id,
        selectedDmChannelId = dm.id,
        activePanel = HomePanel.SERVER_CHAT,
        selectedMessageId = 42,
        isChatFullScreen = true
    )
    private val dmChat = chat.copy(isDmsListSelected = true, activePanel = HomePanel.DM_CHAT)

    @Test
    fun losingLastTextChannelShowsServerListEvenWithVoiceAndDmAvailable() {
        val remaining = server.copy(channels = listOf(dm, voice))
        val next = chat.withAvailableChannels(remaining, restoredVoiceChannelId = voice.id)
        assertEquals(HomePanel.SERVER_LIST, next.activePanel)
        assertNull(next.selectedChannelId)
        assertNull(next.selectedMessageId)
        assertFalse(next.isChatFullScreen)
        assertEquals(dm.id, next.selectedDmChannelId)
    }

    @Test
    fun losingDmShowsDmListWithoutOpeningAnotherConversation() {
        val remaining = server.copy(channels = listOf(text, dm.copy(id = 4)))
        val next = dmChat.withAvailableChannels(remaining)
        assertEquals(HomePanel.DMS_LIST, next.activePanel)
        assertNull(next.selectedChannelId)
        assertNull(next.selectedMessageId)
        assertFalse(next.isChatFullScreen)
        assertEquals(text.id, next.selectedServerChannelId)
    }

    @Test
    fun losingSelectionOpensFirstRemainingTextChannelWithoutJumpingToOldMessage() {
        val remaining = server.copy(channels = listOf(voice, dm, text.copy(id = 4), text.copy(id = 5)))
        val next = chat.withAvailableChannels(remaining, restoredVoiceChannelId = voice.id)
        assertEquals(HomePanel.SERVER_CHAT, next.activePanel)
        assertEquals(4, next.selectedChannelId)
        assertNull(next.selectedMessageId)
    }

    @Test
    fun losingHiddenSelectionLeavesVisibleChatUnchanged() {
        val noDm = server.copy(channels = listOf(text, voice))
        val noText = server.copy(channels = listOf(dm, voice))
        assertEquals(chat.copy(serverData = noDm, selectedDmChannelId = null), chat.withAvailableChannels(noDm))
        assertEquals(dmChat.copy(serverData = noText, selectedServerChannelId = null), dmChat.withAvailableChannels(noText))
    }

    @Test
    fun updatingSelectionBehindAListKeepsTheListOpen() {
        val list = chat.copy(activePanel = HomePanel.SERVER_LIST)
        val next = list.withAvailableChannels(server.copy(channels = listOf(text.copy(id = 4))))
        assertEquals(HomePanel.SERVER_LIST, next.activePanel)
        assertEquals(4, next.selectedChannelId)
    }

    @Test
    fun losingVoiceChannelAlsoReleasesItsBackHandler() {
        val inVoice = chat.copy(selectedServerChannelId = voice.id, isViewingVoiceChat = true)
        val next = inVoice.withAvailableChannels(server.copy(channels = emptyList()))
        assertEquals(HomePanel.SERVER_LIST, next.activePanel)
        assertFalse(next.isViewingVoiceChat)
    }

    @Test
    fun initialConnectionCanStillRestoreAnExistingVoiceChannel() {
        val next = HomeUiState().withAvailableChannels(server, restoredVoiceChannelId = voice.id)
        assertEquals(voice.id, next.selectedChannelId)
        assertEquals(HomePanel.SERVER_LIST, next.activePanel)
    }
}

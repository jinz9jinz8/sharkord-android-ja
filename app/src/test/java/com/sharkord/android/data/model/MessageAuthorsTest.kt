package com.sharkord.android.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageAuthorsTest {
    private val user = User(id = 7, name = "Alice")
    private val plugin = PluginMetadata("feed", "News", "https://example.org/feed.png")
    private val authors = MessageAuthors(listOf(user), listOf(plugin))
    private val post = Message(id = 1, content = "Post", channelId = 2, userId = null, createdAt = 1L, pluginId = "feed")

    @Test
    fun messageReplyAndSearchUseTheSamePluginOverrides() {
        val gson = Gson()
        val fields = """
            "userId":null,"pluginId":"feed","authorName":"投稿者",
            "authorAvatarUrl":"/media-proxy?url=https%3A%2F%2Fexample.org%2Fa&signature=abc"
        """.trimIndent()
        val message = gson.fromJson(
            """{"id":1,"content":"Post","channelId":2,"createdAt":1,$fields,"replyTo":{"id":2,$fields}}""",
            Message::class.java
        )
        val result = gson.fromJson("""{"id":1,$fields}""", SearchResultMessage::class.java)
        val author = authors.resolve(message)
        assertNull(message.userId)
        assertNull(author.user)
        assertEquals("投稿者", author.name)
        assertEquals("[BOT] 投稿者", author.labeledName)
        assertEquals(author, authors.resolve(requireNotNull(message.replyTo)))
        assertEquals(author, authors.resolve(result))
        assertEquals(
            "https://chat.example.org/media-proxy?url=https%3A%2F%2Fexample.org%2Fa&signature=abc",
            resolvePluginAvatarUrl(author.pluginAvatarUrl, "https://chat.example.org/")
        )
    }

    @Test
    fun legacyPluginPostsUseJoinMetadataWithoutMatchingUserZero() {
        val gson = Gson()
        val server = gson.fromJson(
            """{"ownUserId":7,"users":[{"id":0,"name":"Zero"}],
                "pluginsMetadata":[{"pluginId":"feed","name":"News","avatarUrl":"https://example.org/feed.png"}]}""",
            JoinServerData::class.java
        )
        val legacy = gson.fromJson("""{"userId":null,"pluginId":"feed"}""", Message::class.java)
        val author = MessageAuthors(server.users, server.pluginsMetadata).resolve(legacy)
        assertEquals("News", author.name)
        assertEquals(plugin.avatarUrl, author.pluginAvatarUrl)
        assertNull(author.user)
    }

    @Test
    fun defaultsAreResolvedIndependently() {
        val named = authors.resolve(post.copy(authorName = "Bob"))
        assertEquals("Bob", named.name)
        assertEquals(plugin.avatarUrl, named.pluginAvatarUrl)

        val avatar = "https://example.org/bob.png"
        val pictured = authors.resolve(post.copy(authorAvatarUrl = avatar))
        assertEquals("News", pictured.name)
        assertEquals(avatar, resolvePluginAvatarUrl(pictured.pluginAvatarUrl, null))
        assertEquals("feed", MessageAuthors(emptyList(), null).resolve(post).name)
    }

    @Test
    fun regularUsersIgnoreOverridesAndKeepTheirProfile() {
        val regular = post.copy(userId = user.id, pluginId = null)
        val changed = regular.copy(authorName = "Fake", authorAvatarUrl = "https://example.org/fake")
        val author = authors.resolve(changed)
        assertEquals(user, author.user)
        assertEquals("Alice", author.labeledName)
        assertNull(author.pluginAvatarUrl)
        assertTrue(regular.hasSameAuthorAs(changed))
        assertFalse(regular.hasSameAuthorAs(regular.copy(userId = 8)))
    }

    @Test
    fun compactGroupsEndWhenAnyPluginAuthorFieldChanges() {
        assertTrue(post.hasSameAuthorAs(post.copy(id = 2)))
        assertFalse(post.hasSameAuthorAs(post.copy(pluginId = "other")))
        assertFalse(post.hasSameAuthorAs(post.copy(authorName = "Bob")))
        assertFalse(post.hasSameAuthorAs(post.copy(authorAvatarUrl = "https://example.org/bob.png")))
    }

    @Test
    fun invalidAvatarUrlsFallBackToInitials() {
        for (url in listOf(null, "", "//other.example/a", "file:///tmp/avatar", "https://user:pass@example.org/")) {
            assertNull(resolvePluginAvatarUrl(url, "https://chat.example.org"))
        }
        assertNull(resolvePluginAvatarUrl("/media-proxy?url=test", null))
    }
}

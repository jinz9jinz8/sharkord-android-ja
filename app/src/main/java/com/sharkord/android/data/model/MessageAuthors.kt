package com.sharkord.android.data.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

interface AuthoredMessage {
    val userId: Int?
    val pluginId: String?
    val authorName: String?
    val authorAvatarUrl: String?
}

data class PluginMetadata(
    val pluginId: String,
    val name: String,
    val avatarUrl: String? = null
)

// Compare the original fields, not the fallback label shared by unrelated authors.
fun AuthoredMessage.hasSameAuthorAs(other: AuthoredMessage): Boolean =
    userId == other.userId && pluginId == other.pluginId &&
        (pluginId == null || (authorName == other.authorName && authorAvatarUrl == other.authorAvatarUrl))

data class ResolvedAuthor(
    val name: String?,
    val user: User? = null,
    val pluginId: String? = null,
    val pluginAvatarUrl: String? = null
) {
    val labeledName: String? get() = if (pluginId != null) "[BOT] $name" else name
}

class MessageAuthors(val users: List<User>, private val plugins: List<PluginMetadata>?) {
    fun resolve(message: AuthoredMessage): ResolvedAuthor {
        val pluginId = message.pluginId
        if (pluginId == null) {
            val user = users.find { it.id == message.userId }
            return ResolvedAuthor(name = user?.name, user = user)
        }

        val plugin = plugins?.find { it.pluginId == pluginId }
        return ResolvedAuthor(
            name = message.authorName?.takeIf { it.isNotBlank() }
                ?: plugin?.name?.takeIf { it.isNotBlank() } ?: pluginId,
            pluginId = pluginId,
            pluginAvatarUrl = message.authorAvatarUrl?.takeIf { it.isNotBlank() } ?: plugin?.avatarUrl
        )
    }
}

// The server may return a signed /media-proxy path instead of the external URL.
internal fun resolvePluginAvatarUrl(url: String?, serverUrl: String?): String? {
    if (url.isNullOrBlank()) return null
    val resolved = if (url.startsWith("/") && !url.startsWith("//") && '\\' !in url) {
        val base = serverUrl?.toHttpUrlOrNull() ?: return null
        base.resolve(url)
    } else {
        url.toHttpUrlOrNull()?.takeIf { it.isHttps }
    }
    return resolved?.takeIf { it.username.isEmpty() && it.password.isEmpty() }?.toString()
}

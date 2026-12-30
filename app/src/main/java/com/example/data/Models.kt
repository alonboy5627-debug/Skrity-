package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val location: String = "",
    val website: String = "",
    val accentColorHex: String = "#EC4082",
    val discoverable: Boolean = true,
    val postsCount: Long = 0L,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val themeMode: String = "system",
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String = "",
    val authorAccentHex: String = "#EC4082",
    val content: String = "",
    val mediaDataUrl: String = "",
    val category: String = "thought",
    val tags: List<String> = emptyList(),
    val visibility: String = "public",
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val repostCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val postVisibility: String = "public",
    val postAuthorId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String = "",
    val authorAccentHex: String = "#EC4082",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserRelation(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorHandle: String = "",
    val actorAvatarUrl: String = "",
    val actorAccentHex: String = "#EC4082",
    val type: String = "like",
    val postId: String = "",
    val previewText: String = "",
    val seen: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val participantAccents: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Moment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarUrl: String = "",
    val authorAccentHex: String = "#EC4082",
    val text: String = "",
    val moodEmoji: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun isMomentFresh(moment: Moment, windowHours: Long = 24L): Boolean {
    val ts = moment.updatedAt ?: moment.createdAt ?: return true
    val ageMs = System.currentTimeMillis() - ts.toDate().time
    return ageMs <= windowHours * 3600_000L
}

enum class PostCategory(val key: String, val label: String) {
    THOUGHT("thought", "Thought"),
    PHOTO("photo", "Photo"),
    STORY("story", "Story"),
    TECH("tech", "Tech"),
    ART("art", "Art"),
    LIFE("life", "Life");

    companion object {
        fun fromKey(raw: String): PostCategory =
            entries.firstOrNull { it.key == raw } ?: THOUGHT
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun sanitizeHandle(raw: String): String =
    raw.lowercase()
        .replace("@", "")
        .replace(Regex("[^a-z0-9_.]"), "")
        .trim('.')
        .take(24)

fun suggestHandle(raw: String): String {
    val cleaned = sanitizeHandle(raw)
    return if (cleaned.length >= 3) cleaned else (cleaned + "skr").take(24)
}

fun extractHashtags(content: String): List<String> =
    Regex("#([a-zA-Z0-9_]{1,28})")
        .findAll(content)
        .map { it.groupValues[1].lowercase() }
        .distinct()
        .take(6)
        .toList()

fun formatRelativeTime(timestamp: Timestamp?): String {
    if (timestamp == null) return "now"
    val nowMs = System.currentTimeMillis()
    val diffSec = ((nowMs - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 45 -> "now"
        diffSec < 3600 -> "${diffSec / 60}m"
        diffSec < 86400 -> "${diffSec / 3600}h"
        diffSec < 604800 -> "${diffSec / 86400}d"
        else -> {
            val fmt = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
            fmt.format(timestamp.toDate())
        }
    }
}

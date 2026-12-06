package com.ndregil.inchat.ui.model

import com.ndregil.inchat.data.model.UserStory

enum class FeedSource {
    STORY,
    PUBSUB
}

enum class FeedMediaType {
    TEXT,
    IMAGE,
    VIDEO,
    FILE
}

data class FeedComment(
    val id: String,
    val authorJid: String,
    val authorName: String,
    val text: String,
    val timestamp: Long,
    val mediaUrl: String? = null,
    val mediaType: FeedMediaType = FeedMediaType.TEXT,
    val fileName: String? = null,
    val fileMimeType: String? = null,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val parentCommentId: String? = null,
    val replyToAuthorName: String? = null,
    val senderNickname: String? = null
)

data class FeedPost(
    val id: String,
    val authorJid: String,
    val authorName: String,
    val authorAvatar: ByteArray? = null,
    val text: String,
    val timestamp: Long,
    val mediaUrl: String? = null,
    val mediaType: FeedMediaType = FeedMediaType.TEXT,
    val fileName: String? = null,
    val fileMimeType: String? = null,
    val backgroundColorHex: String? = null,
    val source: FeedSource = FeedSource.STORY,
    val storyRef: UserStory? = null,
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isFollowing: Boolean = false,
    val comments: List<FeedComment> = emptyList(),
    val sharesCount: Int = 0,
    val roomJid: String? = null,
    val idAliases: List<String> = emptyList(),
    val senderNickname: String? = null,
    val authorUid: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as FeedPost
        if (id != other.id) return false
        if (authorJid != other.authorJid) return false
        if (authorName != other.authorName) return false
        if (authorAvatar != null) {
            if (other.authorAvatar == null) return false
            if (!authorAvatar.contentEquals(other.authorAvatar)) return false
        } else if (other.authorAvatar != null) return false
        if (text != other.text) return false
        if (timestamp != other.timestamp) return false
        if (mediaUrl != other.mediaUrl) return false
        if (mediaType != other.mediaType) return false
        if (fileName != other.fileName) return false
        if (fileMimeType != other.fileMimeType) return false
        if (backgroundColorHex != other.backgroundColorHex) return false
        if (source != other.source) return false
        if (storyRef != other.storyRef) return false
        if (likesCount != other.likesCount) return false
        if (isLiked != other.isLiked) return false
        if (isFollowing != other.isFollowing) return false
        if (comments != other.comments) return false
        if (sharesCount != other.sharesCount) return false
        if (roomJid != other.roomJid) return false
        if (idAliases != other.idAliases) return false
        if (senderNickname != other.senderNickname) return false
        if (authorUid != other.authorUid) return false
        return true
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + authorJid.hashCode()
        result = 31 * result + authorName.hashCode()
        result = 31 * result + (authorAvatar?.contentHashCode() ?: 0)
        result = 31 * result + text.hashCode()
        result = 31 * result + timestamp.hashCode()
        result = 31 * result + (mediaUrl?.hashCode() ?: 0)
        result = 31 * result + mediaType.hashCode()
        result = 31 * result + (fileName?.hashCode() ?: 0)
        result = 31 * result + (fileMimeType?.hashCode() ?: 0)
        result = 31 * result + (backgroundColorHex?.hashCode() ?: 0)
        result = 31 * result + source.hashCode()
        result = 31 * result + (storyRef?.hashCode() ?: 0)
        result = 31 * result + likesCount
        result = 31 * result + isLiked.hashCode()
        result = 31 * result + isFollowing.hashCode()
        result = 31 * result + comments.hashCode()
        result = 31 * result + sharesCount
        result = 31 * result + (roomJid?.hashCode() ?: 0)
        result = 31 * result + idAliases.hashCode()
        result = 31 * result + (senderNickname?.hashCode() ?: 0)
        result = 31 * result + (authorUid?.hashCode() ?: 0)
        return result
    }
}

data class JelajahReport(
    val id: String = "",
    val postId: String = "",
    val commentId: String? = null,
    val postAuthorJid: String = "",
    val postAuthorName: String = "",
    val postSnippet: String = "",
    val reporterJid: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val createdAtMs: Long = 0L,
    val resolvedByUid: String? = null
)

data class JelajahBannedUser(
    val jid: String = "",
    val reason: String = "",
    val bannedByUid: String = "",
    val bannedByEmail: String? = null,
    val bannedAtMs: Long = 0L
)

data class GoogleAdminState(
    val isSignedIn: Boolean = false,
    val uid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val isEmailVerified: Boolean = false,
    val isAdmin: Boolean = false,
    val isOwner: Boolean = false,
    val isCheckingAdminRole: Boolean = false
)

data class JelajahAdminEntry(
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedByUid: String = "",
    val addedAtMs: Long = 0L
)


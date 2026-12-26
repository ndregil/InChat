package com.ndregil.inchat.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.UserPresence

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val jid: String,
    val username: String,
    val domain: String,
    val nickname: String,
    val host: String,
    val port: Int,
    val useTls: Boolean,
    val statusMessage: String,
    val password: String = "",
    val isActive: Boolean = true,
    val lastActiveTime: Long = System.currentTimeMillis()
) {
    fun toModel() = com.ndregil.inchat.data.model.XmppAccount(
        jid = jid,
        username = username,
        domain = domain,
        nickname = nickname,
        host = host,
        port = port,
        useTls = useTls,
        statusMessage = statusMessage,
        isActive = isActive,
        lastActiveTime = lastActiveTime,
        hasSavedPassword = password.isNotBlank()
    )
}

@Entity(
    tableName = "rooms",
    primaryKeys = ["accountJid", "jid"],
    indices = [
        Index(value = ["accountJid"]),
        Index(value = ["isJoined"]),
        Index(value = ["lastMessageTime"])
    ]
)
data class RoomEntity(
    val jid: String,
    val name: String,
    val topic: String,
    val myNickname: String,
    val occupantCount: Int,
    val unreadCount: Int,
    val lastMessageText: String,
    val lastMessageTime: Long,
    val isJoined: Boolean,
    val isBookmarked: Boolean,
    val myRole: OccupantRole,
    val myAffiliation: OccupantAffiliation,
    val colorHex: String,
    val password: String? = null,
    val isAutoJoin: Boolean = true,
    val bubbleTheme: String = "dregil-theme",
    val wallpaperStyle: String = "default",
    val isGroupChat: Boolean = true,
    val accountJid: String = ""
)

@Entity(
    tableName = "messages",
    primaryKeys = ["accountJid", "id"],
    indices = [
        Index(value = ["accountJid"]),
        Index(value = ["accountJid", "roomJid"]),
        Index(value = ["roomJid"]),
        Index(value = ["roomJid", "timestamp"]),
        Index(value = ["timestamp"]),
        Index(value = ["serverMsgId"]),
        Index(value = ["roomJid", "serverMsgId"]),
        Index(value = ["id"])
    ]
)
data class MessageEntity(
    val id: String,
    val roomJid: String,
    val senderJid: String,
    val senderNickname: String,
    val body: String,
    val timestamp: Long,
    val isMine: Boolean,
    val messageType: MessageType,
    val status: DeliveryStatus,
    val recipientNickname: String? = null,
    val serverMsgId: String? = null,
    val fileUrl: String? = null,
    val fileMimeType: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val replyToMessageId: String? = null,
    val replyToSender: String? = null,
    val replyToText: String? = null,
    val voiceDurationSeconds: Int? = null,
    val translatedBody: String? = null,
    val translationLanguage: String? = null,
    val isEncrypted: Boolean = false,
    val accountJid: String = "",
    val isEdited: Boolean = false,
    val editedAt: Long? = null
)

typealias ChatMessageEntity = MessageEntity

@Entity(
    tableName = "room_configs",
    primaryKeys = ["accountJid", "roomJid"],
    indices = [
        Index(value = ["accountJid"]),
        Index(value = ["isAutoJoin"]),
        Index(value = ["isBookmarked"])
    ]
)
data class RoomConfigEntity(
    val roomJid: String,
    val roomName: String,
    val nickname: String,
    val password: String? = null,
    val isAutoJoin: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val notificationMode: Int = 0, // 0: All, 1: Mentions, 2: Muted
    val subject: String = "",
    val isBookmarked: Boolean = true,
    val colorHex: String = "#0284C7",
    val createdAt: Long = System.currentTimeMillis(),
    val lastJoinedAt: Long = 0L,
    val bubbleTheme: String = "dregil-theme",
    val wallpaperStyle: String = "default",
    val isGroupChat: Boolean = true,
    val accountJid: String = ""
)

@Entity(
    tableName = "contacts",
    primaryKeys = ["accountJid", "jid"],
    indices = [
        Index(value = ["accountJid"]),
        Index(value = ["subscriptionType"]),
        Index(value = ["isPendingApproval"])
    ]
)
data class ContactEntity(
    val jid: String,
    val name: String,
    val nickname: String? = null,
    val presence: UserPresence = UserPresence.OFFLINE,
    val statusMessage: String = "",
    val groups: String = "",
    val subscriptionType: String = "none",
    val isPendingApproval: Boolean = false,
    val avatar: ByteArray? = null,
    val clientCapsNode: String = "",
    val clientCapsVer: String = "",
    val clientCapsName: String = "",
    val pepActivity: String? = null,
    val pepMood: String? = null,
    val pepTune: String? = null,
    val pepStatus: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val accountJid: String = ""
) {
    fun toModel(): RosterContact {
        val groupList = if (groups.isNotBlank()) groups.split(",").map { it.trim() }.filter { it.isNotBlank() } else emptyList()
        val cached = com.ndregil.inchat.core.ClientRegistryBridge.get()?.getCachedCaps(
            jid = jid,
            ver = clientCapsVer.takeIf { it.isNotBlank() },
            node = clientCapsNode.takeIf { it.isNotBlank() }
        )
        val caps = cached ?: if (clientCapsNode.isNotBlank() || clientCapsName.isNotBlank()) {
            com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                name = "",
                jid = jid,
                node = clientCapsNode,
                ver = clientCapsVer,
                identityName = clientCapsName
            )
        } else {
            com.ndregil.inchat.data.model.ClientCaps()
        }
        return RosterContact(
            jid = jid,
            name = name,
            nickname = nickname,
            presence = presence,
            statusMessage = statusMessage,
            groups = groupList,
            subscriptionType = subscriptionType,
            isPendingApproval = isPendingApproval,
            avatar = avatar,
            clientCaps = caps,
            pepActivity = pepActivity,
            pepMood = pepMood,
            pepTune = pepTune,
            pepStatus = pepStatus,
            accountJid = accountJid
        )
    }

    companion object {
        fun fromModel(contact: RosterContact, accountJid: String = ""): ContactEntity {
            return ContactEntity(
                jid = contact.jid,
                name = contact.name,
                nickname = contact.nickname,
                presence = contact.presence,
                statusMessage = contact.statusMessage,
                groups = contact.groups.joinToString(","),
                subscriptionType = contact.subscriptionType,
                isPendingApproval = contact.isPendingApproval,
                avatar = contact.avatar,
                clientCapsNode = contact.clientCaps.rawNode,
                clientCapsVer = contact.clientCaps.ver,
                clientCapsName = contact.clientCaps.clientName,
                pepActivity = contact.pepActivity,
                pepMood = contact.pepMood,
                pepTune = contact.pepTune,
                pepStatus = contact.pepStatus,
                accountJid = accountJid
            )
        }
    }
}


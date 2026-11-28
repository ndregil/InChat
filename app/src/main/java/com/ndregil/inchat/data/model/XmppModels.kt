package com.ndregil.inchat.data.model

import java.util.UUID

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    AUTHENTICATING,
    CONNECTED,
    ERROR
}

enum class MessageType {
    GROUPCHAT,
    CHAT,
    WHISPER,
    SYSTEM_JOIN,
    SYSTEM_LEAVE,
    SYSTEM_STATUS,
    SYSTEM_TOPIC,
    ACTION,
    FILE,
    VOICE,
    CALL_SIGNALLING,
    MODERATION,
    OMEMO_DECRYPT_FAILED
}

enum class DeliveryStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

enum class OccupantRole {
    OWNER,
    ADMIN,
    MEMBER,
    PARTICIPANT,
    VISITOR,
    NONE
}

enum class OccupantAffiliation {
    OWNER,
    ADMIN,
    MEMBER,
    OUTCAST,
    NONE
}

enum class UserPresence {
    ONLINE,
    CHAT,
    AWAY,
    XA,
    DND,
    OFFLINE
}

enum class StanzaDirection {
    INCOMING,
    OUTGOING
}

data class XmppAccount(
    val jid: String = "",
    val username: String = "",
    val domain: String = "",
    val nickname: String = "",
    val host: String = "",
    val port: Int = 5222,
    val useTls: Boolean = true,
    val statusMessage: String = "Active on InChat"
)

data class XmppRoom(
    val jid: String,
    val name: String,
    val topic: String = "",
    val myNickname: String = "InChatUser",
    val occupantCount: Int = 1,
    val unreadCount: Int = 0,
    val lastMessageText: String = "",
    val lastMessageTime: Long = System.currentTimeMillis(),
    val isJoined: Boolean = true,
    val isBookmarked: Boolean = true,
    val myRole: OccupantRole = OccupantRole.MEMBER,
    val myAffiliation: OccupantAffiliation = OccupantAffiliation.MEMBER,
    val colorHex: String = "#0284C7",
    val isAutoJoin: Boolean = true,
    val bubbleTheme: String = "dregil-theme",
    val wallpaperStyle: String = "default",
    val isGroupChat: Boolean = true,
    val password: String? = null
)

enum class ClientPlatform {
    ANDROID,
    IOS,
    DESKTOP,
    WEB,
    BOT,
    UNKNOWN
}

data class ClientDefinition(
    val patterns: List<String>,
    val clientName: String,
    val canonicalNodeUri: String,
    val platform: ClientPlatform,
    val iconResId: Int,
    val defaultVersion: String = "1.0",
    val defaultOs: String = "Desktop"
)

data class ClientCaps(
    val clientName: String = "",
    val version: String = "",
    val os: String = "",
    val platform: ClientPlatform = ClientPlatform.UNKNOWN,
    val nodeUri: String = "",
    val hash: String = "sha-1",
    val ver: String = "",
    val iconResId: Int? = null,
    val rawNode: String = "",
    val features: List<String> = emptyList()
) {
    fun isIdentified(): Boolean = iconResId != null && iconResId != 0

    val summaryText: String
        get() = "$clientName $version ($os)"

    val readableFeatures: List<Pair<String, String>>
        get() = features.map { feat ->
            val desc = when {
                feat.contains("caps") -> "XEP-0115: Entity Capabilities"
                feat.contains("muc") -> "XEP-0045: Multi-User Chat"
                feat.contains("mam") -> "XEP-0313: Message Archiving (MAM)"
                feat.contains("receipts") -> "XEP-0184: Message Delivery Receipts"
                feat.contains("chat-markers") -> "XEP-0333: Chat Markers"
                feat.contains("ping") -> "XEP-0199: XMPP Ping"
                feat.contains("omemo") || feat.contains("axolotl") -> "XEP-0384: OMEMO Encryption"
                feat.contains("carbons") -> "XEP-0280: Message Carbons"
                feat.contains("http:upload") -> "XEP-0363: HTTP File Upload"
                feat.contains("jingle") -> "XEP-0166: Jingle (Audio/Video)"
                feat.contains("disco") -> "XEP-0030: Service Discovery"
                feat.contains("version") -> "XEP-0092: Software Version"
                feat.contains("push") -> "XEP-0357: Push Notifications"
                feat.contains("roster") -> "RFC 6121: Contact List Roster"
                else -> feat
            }
            Pair(desc, feat)
        }

    companion object {
        val CLIENT_REGISTRY: List<ClientDefinition> = listOf(
            ClientDefinition(
                patterns = listOf("slixmpp.com", "slixmpp"),
                clientName = "Slixmpp",
                canonicalNodeUri = "slixmpp.com",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_slixmpp,
                defaultVersion = "1.0",
                defaultOs = "Python"
            ),
            ClientDefinition(
                patterns = listOf("jtalk.ustyugov.net/caps", "jtalk", "jtalk.ustyugov.net"),
                clientName = "jTalk",
                canonicalNodeUri = "http://jtalk.ustyugov.net/caps",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_jtalk,
                defaultVersion = "1.0",
                defaultOs = "Mobile"
            ),
            ClientDefinition(
                patterns = listOf("http://ndregil.inchat", "ndregil.inchat", "inchat"),
                clientName = "InChat",
                canonicalNodeUri = "http://ndregil.inchat",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_inchat,
                defaultVersion = "1.0.0",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf(
                    "https://dev.narayana.im/narayana/Conversations-Classic",
                    "http://dev.narayana.im/narayana/Conversations-Classic",
                    "dev.narayana.im/narayana/Conversations-Classic",
                    "dev.narayana.im",
                    "narayana.im",
                    "anotherim",
                    "another im"
                ),
                clientName = "Another IM",
                canonicalNodeUri = "https://dev.narayana.im/narayana/Conversations-Classic",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_anotherim,
                defaultVersion = "1.0",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("ndregil.smart-ng", "smartng", "smart-ng", "Smart Next-Gen XMPP Bot", "Smart Next-Gen"),
                clientName = "SmartNG",
                canonicalNodeUri = "http://ndregil.smart-ng",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_smartng,
                defaultVersion = "1.0",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("http://conversations.im", "conversations.im", "conversations"),
                clientName = "Conversations",
                canonicalNodeUri = "http://conversations.im",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_conversations,
                defaultVersion = "2.x",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("bombusmod.net.ru", "bombusmod"),
                clientName = "BombusMod",
                canonicalNodeUri = "http://bombusmod.net.ru/",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_bombusmod,
                defaultVersion = "Mod",
                defaultOs = "Mobile"
            ),
            ClientDefinition(
                patterns = listOf("bombus-im.org", "voffk.org.ru/bombus", "bombus"),
                clientName = "Bombus",
                canonicalNodeUri = "http://bombus-im.org/",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_bombus,
                defaultVersion = "Original",
                defaultOs = "Mobile"
            ),
            ClientDefinition(
                patterns = listOf("bombusmod-qd", "bombus-qd"),
                clientName = "Bombus-QD",
                canonicalNodeUri = "http://bombusmod-qd/",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_bombus_qd,
                defaultVersion = "QD",
                defaultOs = "Mobile"
            ),
            ClientDefinition(
                patterns = listOf("gajim.org", "gajim"),
                clientName = "Gajim",
                canonicalNodeUri = "http://gajim.org",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_gajim,
                defaultVersion = "Desktop",
                defaultOs = "Linux/Windows"
            ),
            ClientDefinition(
                patterns = listOf("google.com", "gmail", "google talk"),
                clientName = "Google",
                canonicalNodeUri = "http://google.com/talk",
                platform = ClientPlatform.WEB,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_google,
                defaultVersion = "Web/App",
                defaultOs = "Cloud"
            ),
            ClientDefinition(
                patterns = listOf("http://jabbrik.ru/caps", "http://jabrvista.net.ru", "jabber-bot", "freq", "bot"),
                clientName = "Jabber Bot",
                canonicalNodeUri = "http://jabbrik.ru/caps",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_jabber_bot,
                defaultVersion = "Service",
                defaultOs = "Server"
            ),
            ClientDefinition(
                patterns = listOf("jimm.net.ru", "jimm"),
                clientName = "Jimm aspro",
                canonicalNodeUri = "http://jimm.net.ru/",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_jimm,
                defaultVersion = "Aspro",
                defaultOs = "Mobile"
            ),
            ClientDefinition(
                patterns = listOf("kopete"),
                clientName = "Kopete",
                canonicalNodeUri = "http://kopete.kde.org/",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_kopete,
                defaultVersion = "Desktop",
                defaultOs = "Linux"
            ),
            ClientDefinition(
                patterns = listOf("miranda-im", "miranda"),
                clientName = "Miranda",
                canonicalNodeUri = "http://miranda-im.org/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_miranda,
                defaultVersion = "Desktop",
                defaultOs = "Windows"
            ),
            ClientDefinition(
                patterns = listOf("pidgin", "gaim."),
                clientName = "Pidgin",
                canonicalNodeUri = "http://pidgin.im/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_pidgin,
                defaultVersion = "Desktop",
                defaultOs = "Linux/Windows"
            ),
            ClientDefinition(
                patterns = listOf("psi-plus", "psi+", "psi-plus.com", "psi-dev.googlecode.com"),
                clientName = "Psi+",
                canonicalNodeUri = "http://psi-plus.com/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_psi_plus,
                defaultVersion = "Desktop",
                defaultOs = "All"
            ),
            ClientDefinition(
                patterns = listOf("psi-im.org", "psi"),
                clientName = "Psi",
                canonicalNodeUri = "http://psi-im.org/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_psi,
                defaultVersion = "Desktop",
                defaultOs = "All"
            ),
            ClientDefinition(
                patterns = listOf("pyicqt.googlecode.com", "pyicq"),
                clientName = "PyICQ-t",
                canonicalNodeUri = "http://pyicqt.googlecode.com/",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_pyicq,
                defaultVersion = "Transport",
                defaultOs = "Server"
            ),
            ClientDefinition(
                patterns = listOf("qip"),
                clientName = "Qip",
                canonicalNodeUri = "http://qip.ru/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_qip,
                defaultVersion = "Desktop",
                defaultOs = "Windows"
            ),
            ClientDefinition(
                patterns = listOf("tkabber.jabber.ru", "tkabber"),
                clientName = "Tkabber",
                canonicalNodeUri = "http://tkabber.jabber.ru/",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_tkabber,
                defaultVersion = "1.1.2",
                defaultOs = "Windows/Linux/Tcl"
            ),
            ClientDefinition(
                patterns = listOf("ajabb", "yandex", "ya.online"),
                clientName = "Ya.Online",
                canonicalNodeUri = "http://online.yandex.ru/",
                platform = ClientPlatform.WEB,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_ya_online,
                defaultVersion = "Service",
                defaultOs = "Cloud"
            ),
            ClientDefinition(
                patterns = listOf("miranda-ng.org", "miranda-ng"),
                clientName = "Miranda NG",
                canonicalNodeUri = "http://miranda-ng.org/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_miranda_ng,
                defaultVersion = "Desktop",
                defaultOs = "Windows"
            ),
            ClientDefinition(
                patterns = listOf("mcabber"),
                clientName = "Mcabber",
                canonicalNodeUri = "http://mcabber.com/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_mcabber,
                defaultVersion = "Console",
                defaultOs = "Linux"
            ),
            ClientDefinition(
                patterns = listOf("twitter"),
                clientName = "Twitter bot",
                canonicalNodeUri = "http://twitter.com/bot",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_twitter,
                defaultVersion = "Service",
                defaultOs = "Cloud"
            ),
            ClientDefinition(
                patterns = listOf("http://isida-bot.com", "isida"),
                clientName = "Isida bot",
                canonicalNodeUri = "http://isida-bot.com/",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_isida_bot,
                defaultVersion = "Service",
                defaultOs = "Server"
            ),
            ClientDefinition(
                patterns = listOf("jabrss", "rss bot"),
                clientName = "RSS Bot",
                canonicalNodeUri = "http://jabrss.ru/caps",
                platform = ClientPlatform.BOT,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_rss_bot,
                defaultVersion = "Service",
                defaultOs = "Server"
            ),
            ClientDefinition(
                patterns = listOf("blabber.im", "blabber"),
                clientName = "Blabber",
                canonicalNodeUri = "http://blabber.im",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_blabber,
                defaultVersion = "Android",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("monocles"),
                clientName = "Monocles",
                canonicalNodeUri = "http://monocles.chat",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_monocles,
                defaultVersion = "Android",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("cheogram"),
                clientName = "Cheogram",
                canonicalNodeUri = "https://cheogram.com/caps",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_cheogram,
                defaultVersion = "Android",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("movim.eu", "movim"),
                clientName = "Movim",
                canonicalNodeUri = "http://movim.eu",
                platform = ClientPlatform.WEB,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_movim,
                defaultVersion = "Web",
                defaultOs = "Cloud"
            ),
            ClientDefinition(
                patterns = listOf("http://monal.im", "monal.im", "monal"),
                clientName = "Monal IM",
                canonicalNodeUri = "http://monal.im",
                platform = ClientPlatform.IOS,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_monal,
                defaultVersion = "iOS",
                defaultOs = "iOS"
            ),
            ClientDefinition(
                patterns = listOf("poezio", "http://poez.io", "poez.io"),
                clientName = "Poezio",
                canonicalNodeUri = "http://poez.io",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_poezio,
                defaultVersion = "Console",
                defaultOs = "Linux"
            ),
            ClientDefinition(
                patterns = listOf("c0nnect.org", "c0nnect"),
                clientName = "c0nnectPRO",
                canonicalNodeUri = "http://c0nnect.org/",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_c0nnect,
                defaultVersion = "IM",
                defaultOs = "All"
            ),
            ClientDefinition(
                patterns = listOf("yaxim.org", "http://yaxim.org", "yaxim"),
                clientName = "Yaxim",
                canonicalNodeUri = "http://yaxim.org",
                platform = ClientPlatform.ANDROID,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_yaxim,
                defaultVersion = "Android",
                defaultOs = "Android"
            ),
            ClientDefinition(
                patterns = listOf("archon-bifrost", "archon.im", "archon"),
                clientName = "Archon",
                canonicalNodeUri = "http://archon.im/caps",
                platform = ClientPlatform.DESKTOP,
                iconResId = com.ndregil.inchat.R.drawable.ic_client_archon,
                defaultVersion = "IM",
                defaultOs = "All"
            )
        )

        fun resolveFor(
            name: String,
            jid: String = "",
            node: String = "",
            ver: String = "kFwX23eY765qL90mN12aBcDeFgH=",
            hash: String = "sha-1",
            version: String = "",
            os: String = ""
        ): ClientCaps {
            val cleanNode = node.trim()
            val cleanName = name.trim()
            val cleanVersion = version.trim()
            val cleanOs = os.trim()

            // 1. Resolve directly against clients.txt definitions first when node or explicit name is provided
            var definition = com.ndregil.inchat.data.network.ClientRegistryManager.resolve(
                name = cleanName,
                jid = jid,
                node = cleanNode
            )

            // 2. Fallback to cache only when node wasn't provided or couldn't resolve directly
            if (definition == null && cleanNode.isBlank()) {
                val cached = com.ndregil.inchat.data.network.ClientRegistryManager.getCachedCaps(jid, ver)
                if (cached != null && cached.iconResId != null) {
                    return cached
                }
            }

            // Client software name: only use matched definition's clientName (e.g. "Another IM", "Jabber Bot").
            // Never overwrite or populate clientName with the user's personal nickname.
            val resolvedName = definition?.clientName ?: ""

            val resolvedVersion = cleanVersion
            val resolvedOs = cleanOs
            val resolvedIcon = definition?.iconResId
            val resolvedPlatform = definition?.platform ?: ClientPlatform.UNKNOWN

            // Ensure nodeUri doesn't take technical session strings (nicks, resources) as node URL
            val isLikelyNode = cleanNode.contains(".") || cleanNode.contains("://") || cleanNode.startsWith("http")
            val resolvedNodeUri = if (isLikelyNode) cleanNode else (definition?.canonicalNodeUri ?: "")

            return ClientCaps(
                clientName = resolvedName,
                version = resolvedVersion,
                os = resolvedOs,
                platform = resolvedPlatform,
                nodeUri = resolvedNodeUri,
                hash = hash,
                ver = ver.ifBlank { "kFwX23eY765qL90mN12aBcDeFgH=" },
                iconResId = resolvedIcon,
                rawNode = cleanNode,
                features = if (definition != null) listOf("http://jabber.org/protocol/caps", "http://jabber.org/protocol/muc") else emptyList()
            )
        }
    }
}

data class XmppMessage(
    val id: String = UUID.randomUUID().toString(),
    val roomJid: String,
    val senderJid: String,
    val senderNickname: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isMine: Boolean = false,
    val messageType: MessageType = MessageType.GROUPCHAT,
    val status: DeliveryStatus = DeliveryStatus.SENT,
    val recipientNickname: String? = null, // For 1-on-1 private whisper in MUC
    val fileUrl: String? = null,
    val fileMimeType: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val avatarKey: String = "",
    val senderClientCaps: ClientCaps = ClientCaps.resolveFor(senderNickname, senderJid),
    val replyToMessageId: String? = null,
    val replyToSender: String? = null,
    val replyToText: String? = null,
    val voiceDurationSeconds: Int? = null,
    val isHistory: Boolean = false,
    val translatedBody: String? = null,
    val translationLanguage: String? = null,
    val isEncrypted: Boolean = false,
    val serverMsgId: String? = null,
    val stanzaId: String? = null
)

data class RoomOccupant(
    val nickname: String,
    val jid: String = "",
    val fullJid: String = "",
    val role: OccupantRole = OccupantRole.MEMBER,
    val affiliation: OccupantAffiliation = OccupantAffiliation.MEMBER,
    val presence: UserPresence = UserPresence.ONLINE,
    val statusText: String = "",
    val isMe: Boolean = false,
    val avatarKey: String = "",
    val clientCaps: ClientCaps = ClientCaps.resolveFor(nickname, jid)
)

data class MucAffiliate(
    val jid: String,
    val nickname: String? = null,
    val affiliation: String = "none",
    val role: String = "none"
)


data class StanzaLog(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val direction: StanzaDirection,
    val rawXml: String,
    val stanzaType: String = "MESSAGE",
    val roomJid: String? = null
)

data class PublicDirectoryRoom(
    val jid: String,
    val name: String,
    val description: String,
    val occupantsCount: Int,
    val category: String = "General",
    val isPasswordProtected: Boolean = false,
    val isMembersOnly: Boolean = false,
    val avatarUrl: String? = null
)

data class DiscoveredItem(
    val jid: String,
    val name: String = "",
    val node: String? = null
)

data class DiscoveredRoom(
    val jid: String,
    val name: String,
    val serviceJid: String = "",
    val description: String = "",
    val occupantsCount: Int = 0,
    val subject: String = "",
    val isPasswordProtected: Boolean = false,
    val isMembersOnly: Boolean = false,
    val isPersistent: Boolean = false,
    val features: List<String> = emptyList(),
    val avatarUrl: String? = null
) {
    fun toPublicDirectoryRoom(): PublicDirectoryRoom {
        return PublicDirectoryRoom(
            jid = jid,
            name = name.ifBlank { jid.substringBefore("@") },
            description = if (description.isNotBlank()) description else subject,
            occupantsCount = occupantsCount,
            category = if (isPasswordProtected) "Private / Password" else if (isMembersOnly) "Members Only" else "General",
            isPasswordProtected = isPasswordProtected,
            isMembersOnly = isMembersOnly,
            avatarUrl = avatarUrl
        )
    }
}

data class ServerDiscoResult(
    val targetJid: String = "",
    val services: List<DiscoveredItem> = emptyList(),
    val rooms: List<DiscoveredRoom> = emptyList(),
    val serverIdentity: String = "",
    val features: List<String> = emptyList(),
    val errorMessage: String? = null
)

enum class StatusIndicatorCategory {
    AVAILABLE, // Online / Chat (Available)
    BUSY,      // DND (Do Not Disturb / Busy)
    AWAY,      // Away / Extended Away
    OFFLINE    // Unavailable / Offline
}

data class RosterContact(
    val jid: String,
    val name: String,
    val presence: UserPresence = UserPresence.OFFLINE,
    val statusMessage: String = "",
    val groups: List<String> = emptyList(),
    val subscriptionType: String = "both",
    val isPendingApproval: Boolean = false,
    val avatar: ByteArray? = null,
    val clientCaps: ClientCaps = ClientCaps.resolveFor(name, jid),
    val pepActivity: String? = null,
    val pepMood: String? = null,
    val pepTune: String? = null,
    val pepStatus: String? = null,
    val nickname: String? = null
) {
    val displayName: String
        get() = nickname?.ifBlank { null } ?: name.ifBlank { jid.substringBefore("@") }

    val statusCategory: StatusIndicatorCategory
        get() = when (presence) {
            UserPresence.ONLINE, UserPresence.CHAT -> StatusIndicatorCategory.AVAILABLE
            UserPresence.DND -> StatusIndicatorCategory.BUSY
            UserPresence.AWAY, UserPresence.XA -> StatusIndicatorCategory.AWAY
            UserPresence.OFFLINE -> StatusIndicatorCategory.OFFLINE
        }

    val statusCategoryLabel: String
        get() = when (statusCategory) {
            StatusIndicatorCategory.AVAILABLE -> "Available"
            StatusIndicatorCategory.BUSY -> "Busy"
            StatusIndicatorCategory.AWAY -> "Away"
            StatusIndicatorCategory.OFFLINE -> "Offline"
        }

    val hasPepEvent: Boolean
        get() = !pepActivity.isNullOrBlank() || !pepMood.isNullOrBlank() || !pepTune.isNullOrBlank() || !pepStatus.isNullOrBlank()
}

data class ThemePreferences(
    val accentColorHex: String = "#0284C7",
    val nicknameColorHex: String = "#0284C7",
    val contactColorHex: String = "#1E293B",
    val presenceOnlineColorHex: String = "#10B981",
    val presenceChatColorHex: String = "#0D9488",
    val presenceAwayColorHex: String = "#F59E0B",
    val presenceXaColorHex: String = "#D97706",
    val presenceDndColorHex: String = "#EF4444",
    val incomingBubbleColorHex: String = "#F1F5F9",
    val outgoingBubbleColorHex: String = "#0284C7",
    val incomingTextColorHex: String = "#0F172A",
    val outgoingTextColorHex: String = "#FFFFFF",
    val customWallpaperUri: String? = null,
    val wallpaperOpacity: Float = 0.5f,
    val isCustomThemeEnabled: Boolean = false,
    val isDarkModeOverride: Boolean? = null,
    val messageFontSizeSp: Float = 14f,
    val appFontSizeSp: Float = 14f,
    val contactFontSizeSp: Float = 14f,
    val fontFamily: String = "default",
    val appLanguage: String = "system",
    val showRoomPresenceMessages: Boolean = false
)

data class TranslationPreferences(
    val isAutoTranslateEnabled: Boolean = false,
    val targetLanguageCode: String = com.ndregil.inchat.data.network.TranslationService.getDefaultSystemLanguageCode(),
    val translateRooms: Boolean = false,
    val translateContacts: Boolean = false,
    val translateOutgoing: Boolean = false
)

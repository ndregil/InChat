package com.ndregil.inchat.data.model

import java.util.UUID

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    AUTHENTICATING,
    CONNECTED,
    ERROR
}

enum class ConnectionErrorType {
    AUTH_FAILED,
    AUTH_TEMPORARY,
    TLS_CERTIFICATE,
    TLS_REQUIRED,
    NETWORK,
    DNS,
    TIMEOUT,
    SERVER,
    CONFLICT,
    UNKNOWN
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
    MODERATOR,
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
    val statusMessage: String = "",
    val isActive: Boolean = false,
    val lastActiveTime: Long = 0L,
    val hasSavedPassword: Boolean = false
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
    val password: String? = null,
    val accountJid: String = ""
)

data class RoomServerConfig(
    val roomJid: String = "",
    val roomName: String = "",
    val description: String = "",
    val subject: String = "",
    val isPersistent: Boolean = true,
    val isPublic: Boolean = true,
    val isMembersOnly: Boolean = false,
    val isModerated: Boolean = false,
    val allowSubjectChange: Boolean = true,
    val isPasswordProtected: Boolean = false,
    val password: String = "",
    val maxUsers: Int = 0,
    val enableLogging: Boolean = true,
    val allowInvites: Boolean = true,
    val whois: String = "anyone",
    val loadedFromServerForm: Boolean = false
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
    val iconResId: Int? = null,
    val defaultVersion: String = "1.0",
    val defaultOs: String = "Desktop"
)

enum class ClientCapsSource {
    PRESENCE,
    VERSION,
    DISCO,
    REGISTRY
}

enum class VersionQueryErrorReason {
    UNSUPPORTED,
    FORBIDDEN,
    OFFLINE,
    REMOTE_TIMEOUT,
    TIMEOUT,
    DISCONNECTED,
    INVALID_JID,
    UNKNOWN
}

class VersionQueryException(
    val reason: VersionQueryErrorReason,
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class ClientCaps(
    /** Nama capability dari registry, untuk badge. Bukan nama software XEP-0092. */
    val clientName: String = "",
    /** Nama software asli dari XEP-0092. Hanya valid bila source == VERSION. JANGAN diisi dari clients.txt. */
    val softwareName: String = "",
    val version: String = "",
    val os: String = "",
    val platform: ClientPlatform = ClientPlatform.UNKNOWN,
    val nodeUri: String = "",
    val hash: String = "sha-1",
    val ver: String = "",
    val iconResId: Int? = null,
    val rawNode: String = "",
    val features: List<String> = emptyList(),
    val source: ClientCapsSource = ClientCapsSource.PRESENCE,
    val fallbackErrorReason: VersionQueryErrorReason? = null,
    val fallbackErrorMessage: String? = null
) {
    fun isIdentified(): Boolean = iconResId != null && iconResId != 0
    fun hasClientInfo(): Boolean {
        val cleanName = clientName.trim()
        val hasRealName = cleanName.isNotBlank() &&
            !cleanName.equals("Unknown", ignoreCase = true) &&
            !cleanName.equals("Tidak diketahui", ignoreCase = true)
        return isIdentified() || hasRealName || platform != ClientPlatform.UNKNOWN
    }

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
                feat.contains("jingle:apps:file-transfer") -> "XEP-0234: Jingle File Transfer"
                feat.contains("jingle:transports:ibb") || feat.contains("protocol/ibb") -> "XEP-0261: Jingle IBB Transport"
                feat.contains("jingle") -> "XEP-0166: Jingle (Audio/Video)"
                feat.contains("disco") -> "XEP-0030: Service Discovery"
                feat.contains("version") -> "XEP-0092: Software Version"
                feat.contains("chatstates") -> "XEP-0085: Chat State Notifications"
                feat.contains("message-correct") -> "XEP-0308: Last Message Correction"
                feat.contains("jabber:x:conference") -> "XEP-0249: Direct MUC Invitations"
                feat.contains("jabber:iq:private") -> "XEP-0049: Private XML Storage"
                feat.contains("pep-vcard-conversion") -> "XEP-0398: User Avatar to vCard Conversion"
                feat.contains("muc#self-ping") -> "XEP-0410: MUC Self-Ping Optimization"
                feat.contains("publish-options") || feat.contains("persist-items") -> "XEP-0223: Persistent PubSub Storage"
                feat.contains("push") -> "XEP-0357: Push Notifications"
                feat.contains("roster") -> "RFC 6121: Contact List Roster"
                else -> feat
            }
            Pair(desc, feat)
        }

    companion object {
        val CLIENT_REGISTRY: List<ClientDefinition>
            get() = com.ndregil.inchat.core.ClientRegistryBridge.get()?.getRegistry() ?: emptyList()

        fun resolveFor(
            name: String = "",
            jid: String = "",
            node: String = "",
            ver: String = "kFwX23eY765qL90mN12aBcDeFgH=",
            hash: String = "sha-1",
            version: String = "",
            os: String = "",
            identityName: String = "",
            versionName: String = "",
            identityCategory: String = "",
            identityType: String = ""
        ): ClientCaps {
            val cleanNode = node.trim()
            val cleanVersion = version.trim()
            val cleanOs = os.trim()
            val cleanIdentityName = identityName.trim()
            val cleanVersionName = versionName.trim()
            val registry = com.ndregil.inchat.core.ClientRegistryBridge.get()

            // 1. Resolve strictly via priority: (1) node, (2) disco#info identity, (3) XEP-0092, (4) exact 1-on-1 resource.
            // User nickname (`name`) is NEVER used for client capability inference.
            val definition = registry?.resolve(
                name = "",
                jid = jid,
                node = cleanNode,
                identityName = cleanIdentityName,
                versionName = cleanVersionName
            )

            // 2. Consult cache (keyed by JID or node#ver#hash) for fallback or to preserve richer DISCO/VERSION metadata
            val cached = registry?.getCachedCaps(
                jid = jid,
                ver = ver,
                node = cleanNode,
                hash = hash
            )?.takeIf { it.hasClientInfo() }

            if (definition == null && cached != null) {
                return if (cleanVersion.isNotBlank() || cleanOs.isNotBlank()) {
                    cached.copy(
                        version = cleanVersion.ifBlank { cached.version },
                        os = cleanOs.ifBlank { cached.os }
                    )
                } else {
                    cached
                }
            }

            val fallbackSoftwareName = cleanIdentityName.ifBlank { cleanVersionName }
            val resolvedName = definition?.clientName ?: fallbackSoftwareName
            val resolvedIcon = definition?.iconResId
                ?: if (fallbackSoftwareName.isNotBlank()) {
                    registry?.resolveExactIconRes(fallbackSoftwareName)
                } else null
                ?: cached?.iconResId
            val resolvedPlatform = definition?.platform
                ?: registry?.inferPlatformFromIdentity(
                    category = identityCategory,
                    type = identityType,
                    softwareName = fallbackSoftwareName
                )?.takeIf { it != ClientPlatform.UNKNOWN }
                ?: cached?.platform
                ?: ClientPlatform.UNKNOWN

            val isLikelyNode = cleanNode.contains(".") ||
                cleanNode.contains("://") ||
                cleanNode.startsWith("http") ||
                (cleanNode.isNotEmpty() && registry?.isKnownNodeOrName(cleanNode) == true)
            val resolvedNodeUri = if (isLikelyNode) cleanNode else (definition?.canonicalNodeUri ?: cached?.nodeUri ?: "")

            val cachedMatchesDef = cached != null && (
                cached.clientName.equals(resolvedName, ignoreCase = true) ||
                    (resolvedIcon != null && cached.iconResId == resolvedIcon)
                )
            val mergedVersion = cleanVersion.ifBlank { if (cachedMatchesDef) cached?.version.orEmpty() else "" }
            val mergedOs = cleanOs.ifBlank { if (cachedMatchesDef) cached?.os.orEmpty() else "" }
            val mergedSoftwareName = if (cachedMatchesDef && cached?.source == ClientCapsSource.VERSION) {
                cached.softwareName
            } else {
                ""
            }
            val mergedFeatures = when {
                cachedMatchesDef && !cached?.features.isNullOrEmpty() -> cached!!.features
                definition != null -> listOf("http://jabber.org/protocol/caps", "http://jabber.org/protocol/muc")
                else -> emptyList()
            }
            val mergedSource = if (cachedMatchesDef && cached?.source == ClientCapsSource.VERSION && mergedVersion.isNotBlank()) {
                ClientCapsSource.VERSION
            } else if (cachedMatchesDef && cached?.source == ClientCapsSource.DISCO) {
                ClientCapsSource.DISCO
            } else {
                ClientCapsSource.PRESENCE
            }

            return ClientCaps(
                clientName = resolvedName,
                softwareName = mergedSoftwareName,
                version = mergedVersion,
                os = mergedOs,
                platform = resolvedPlatform,
                nodeUri = resolvedNodeUri,
                hash = hash,
                ver = ver.ifBlank { "kFwX23eY765qL90mN12aBcDeFgH=" },
                iconResId = resolvedIcon,
                rawNode = cleanNode,
                features = mergedFeatures,
                source = mergedSource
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
    val senderClientCaps: ClientCaps = ClientCaps(),
    val replyToMessageId: String? = null,
    val replyToSender: String? = null,
    val replyToText: String? = null,
    val voiceDurationSeconds: Int? = null,
    val isHistory: Boolean = false,
    val translatedBody: String? = null,
    val translationLanguage: String? = null,
    val isEncrypted: Boolean = false,
    val serverMsgId: String? = null,
    val stanzaId: String? = null,
    val accountJid: String = "",
    val isEdited: Boolean = false,
    val editedAt: Long? = null
)

enum class XmppChatState {
    ACTIVE,
    COMPOSING,
    PAUSED,
    INACTIVE,
    GONE
}

data class DirectMucInvite(
    val id: String = UUID.randomUUID().toString(),
    val fromJid: String,
    val roomJid: String,
    val password: String? = null,
    val reason: String? = null,
    val isContinue: Boolean = false,
    val accountJid: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isMediated: Boolean = false
)

enum class JingleTransferDirection {
    INCOMING,
    OUTGOING
}

enum class JingleTransferState {
    PENDING_APPROVAL,
    NEGOTIATING,
    TRANSFERRING,
    COMPLETED,
    FAILED,
    DECLINED,
    CANCELLED
}

data class JingleFileTransferItem(
    val sid: String,
    val peerJid: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val description: String = "",
    val sha256Hash: String? = null,
    val direction: JingleTransferDirection,
    val state: JingleTransferState,
    val bytesTransferred: Long = 0L,
    val localFileUri: String? = null,
    val errorMessage: String? = null,
    val accountJid: String = "",
    val createdAt: Long = System.currentTimeMillis()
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
    val clientCaps: ClientCaps = ClientCaps()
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
    val roomJid: String? = null,
    val accountJid: String = ""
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
    val node: String? = null,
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
    val clientCaps: ClientCaps = ClientCaps(),
    val pepActivity: String? = null,
    val pepMood: String? = null,
    val pepTune: String? = null,
    val pepStatus: String? = null,
    val nickname: String? = null,
    val accountJid: String = ""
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
    val targetLanguageCode: String = com.ndregil.inchat.data.network.TranslationLanguages.getDefaultSystemLanguageCode(),
    val translateRooms: Boolean = false,
    val translateContacts: Boolean = false,
    val translateOutgoing: Boolean = false,
    val isTargetLanguageExplicit: Boolean = false,
    val outgoingLanguageCode: String? = null
)

data class XmppVCardProfile(
    val jid: String = "",
    val fullName: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val nickname: String = "",
    val organization: String = "",
    val organizationUnit: String = "",
    val title: String = "",
    val role: String = "",
    val emailHome: String = "",
    val emailWork: String = "",
    val phoneHome: String = "",
    val phoneWork: String = "",
    val website: String = "",
    val bio: String = "",
    val city: String = "",
    val country: String = "",
    val birthday: String = "",
    val avatarBytes: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is XmppVCardProfile) return false
        return jid == other.jid &&
            fullName == other.fullName &&
            firstName == other.firstName &&
            middleName == other.middleName &&
            lastName == other.lastName &&
            nickname == other.nickname &&
            organization == other.organization &&
            organizationUnit == other.organizationUnit &&
            title == other.title &&
            role == other.role &&
            emailHome == other.emailHome &&
            emailWork == other.emailWork &&
            phoneHome == other.phoneHome &&
            phoneWork == other.phoneWork &&
            website == other.website &&
            bio == other.bio &&
            city == other.city &&
            country == other.country &&
            birthday == other.birthday &&
            avatarBytes.contentEquals(other.avatarBytes)
    }

    override fun hashCode(): Int {
        var result = jid.hashCode()
        result = 31 * result + fullName.hashCode()
        result = 31 * result + firstName.hashCode()
        result = 31 * result + middleName.hashCode()
        result = 31 * result + lastName.hashCode()
        result = 31 * result + nickname.hashCode()
        result = 31 * result + organization.hashCode()
        result = 31 * result + organizationUnit.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + role.hashCode()
        result = 31 * result + emailHome.hashCode()
        result = 31 * result + emailWork.hashCode()
        result = 31 * result + phoneHome.hashCode()
        result = 31 * result + phoneWork.hashCode()
        result = 31 * result + website.hashCode()
        result = 31 * result + bio.hashCode()
        result = 31 * result + city.hashCode()
        result = 31 * result + country.hashCode()
        result = 31 * result + birthday.hashCode()
        result = 31 * result + (avatarBytes?.contentHashCode() ?: 0)
        return result
    }
}

data class AutoStatusConfig(
    val enabled: Boolean = false,
    val awayMinutes: Int = 5,
    val xaMinutes: Int = 15,
    val dndMinutes: Int = 30
) {
    fun normalized(): AutoStatusConfig {
        val safeAway = awayMinutes.coerceIn(1, 238)
        val safeXa = xaMinutes.coerceIn(safeAway + 1, 239)
        val safeDnd = dndMinutes.coerceIn(safeXa + 1, 240)
        return copy(
            awayMinutes = safeAway,
            xaMinutes = safeXa,
            dndMinutes = safeDnd
        )
    }
}


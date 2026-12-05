package com.ndregil.inchat.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.ndregil.inchat.data.model.DiscoveredItem
import com.ndregil.inchat.ui.i18n.AppStrings

/**
 * Classifies XMPP Service Discovery (XEP-0030) components and provides consistent
 * iconography, MUC capability flag, and localized labels/descriptions.
 */
enum class XmppServiceType(
    val icon: ImageVector,
    val isMuc: Boolean = false
) {
    MUC(icon = Icons.Default.Group, isMuc = true),
    UPLOAD(icon = Icons.Default.CloudUpload),
    PROXY(icon = Icons.Default.Router),
    PUBSUB(icon = Icons.Default.RssFeed),
    SEARCH(icon = Icons.Default.Search),
    OTHER(icon = Icons.Default.Extension);

    fun title(strings: AppStrings): String = when (this) {
        MUC -> strings.serviceTypeMuc
        UPLOAD -> strings.serviceTypeUpload
        PROXY -> strings.serviceTypeProxy
        PUBSUB -> strings.serviceTypePubsub
        SEARCH -> strings.serviceTypeSearch
        OTHER -> strings.serviceTypeOther
    }

    fun description(strings: AppStrings): String = when (this) {
        MUC -> strings.serviceDescMuc
        UPLOAD -> strings.serviceDescUpload
        PROXY -> strings.serviceDescProxy
        PUBSUB -> strings.serviceDescPubsub
        SEARCH -> strings.serviceDescSearch
        OTHER -> strings.serviceDescOther
    }

    fun badgeLabel(strings: AppStrings): String = when (this) {
        MUC -> strings.serviceBadgeMuc
        UPLOAD -> strings.serviceBadgeUpload
        PROXY -> strings.serviceBadgeProxy
        PUBSUB -> strings.serviceBadgePubsub
        SEARCH -> strings.serviceBadgeSearch
        OTHER -> strings.serviceBadgeOther
    }

    companion object {
        fun resolve(item: DiscoveredItem): XmppServiceType {
            val jid = item.jid.lowercase()
            val name = item.name.lowercase()
            return when {
                jid.contains("upload") -> UPLOAD
                jid.contains("proxy") -> PROXY
                jid.contains("pubsub") -> PUBSUB
                jid.contains("search") -> SEARCH
                jid.contains("conference") || jid.contains("muc") || jid.contains("chat") ||
                    name.contains("muc") || name.contains("chat") -> MUC
                else -> OTHER
            }
        }
    }
}

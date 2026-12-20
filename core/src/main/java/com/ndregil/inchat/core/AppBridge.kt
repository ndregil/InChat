package com.ndregil.inchat.core

import android.content.Context
import com.ndregil.inchat.data.model.ClientCaps
import com.ndregil.inchat.data.model.ClientDefinition
import com.ndregil.inchat.data.model.ClientPlatform
import com.ndregil.inchat.data.model.MessageType
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.ConcurrentHashMap

object AppBuildInfo {
    @Volatile
    var isDebug: Boolean = false

    @Volatile
    var versionName: String = ""

    @Volatile
    var launchActivityClass: Class<*>? = null

    fun resolveVersionName(context: Context): String {
        val current = versionName
        if (current.isNotBlank()) return current
        val resolved = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.trim().orEmpty()
        if (resolved.isNotBlank()) {
            versionName = resolved
        }
        return resolved
    }
}

object AppRes {
    private val idCache = ConcurrentHashMap<String, Int>()

    fun stringId(context: Context, name: String): Int {
        val key = "string:$name:${context.packageName}"
        return idCache.getOrPut(key) {
            context.resources.getIdentifier(name, "string", context.packageName)
        }
    }

    fun drawableId(context: Context, name: String): Int {
        val key = "drawable:$name:${context.packageName}"
        return idCache.getOrPut(key) {
            context.resources.getIdentifier(name, "drawable", context.packageName)
        }
    }

    fun str(context: Context, name: String, vararg args: Any): String {
        val id = stringId(context, name)
        if (id == 0) return ""
        return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
    }
}

interface AvatarProvider {
    fun getRoomAvatar(context: Context, key: String): ByteArray?
    fun getCachedAvatarOnly(context: Context, key: String): ByteArray?
    fun isMucDomain(context: Context, jidBare: String): Boolean
    fun avatarUpdates(context: Context): SharedFlow<String>?
}

object AvatarCacheRegistry {
    @Volatile
    var provider: AvatarProvider? = null
}

interface ClientRegistryProvider {
    fun getRegistry(): List<ClientDefinition>
    fun resolve(
        name: String,
        jid: String,
        node: String,
        identityName: String,
        versionName: String = ""
    ): ClientDefinition?
    fun getCachedCaps(
        jid: String,
        ver: String?,
        node: String?,
        hash: String? = null
    ): ClientCaps?
    fun resolveExactIconRes(clientName: String): Int?
    fun inferPlatformFromIdentity(
        category: String = "",
        type: String = "",
        softwareName: String = ""
    ): ClientPlatform
    fun inferPlatformFromResource(jid: String): ClientPlatform = ClientPlatform.UNKNOWN
    fun isKnownNodeOrName(node: String): Boolean = false
}

object ClientRegistryBridge {
    @Volatile
    var provider: ClientRegistryProvider? = null

    fun get(): ClientRegistryProvider? {
        provider?.let { return it }
        try {
            Class.forName("com.ndregil.inchat.data.network.ClientRegistryManager")
        } catch (_: Throwable) {
        }
        return provider
    }
}

object OmemoPlaceholderHelper {
    const val ENCRYPTED_PREVIEW_MARKER = "🔒 [OMEMO]"

    fun isOmemoDecryptFailedOrLegacyPlaceholder(
        messageType: MessageType?,
        body: String
    ): Boolean {
        if (messageType == MessageType.OMEMO_DECRYPT_FAILED) return true
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return false
        return trimmed.equals(ENCRYPTED_PREVIEW_MARKER, ignoreCase = true) ||
            trimmed.startsWith("🔒 [Pesan Terenkripsi", ignoreCase = true) ||
            trimmed.startsWith("🔒 [Encrypted", ignoreCase = true) ||
            trimmed.startsWith("🔒 [OMEMO", ignoreCase = true)
    }
}

package com.ndregil.inchat.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val avatarBitmapLruCache = LruCache<String, ImageBitmap>(96)

/**
 * Decodes avatar ByteArray into a Compose ImageBitmap off the main thread with an in-memory LRU cache.
 */
@Composable
fun rememberAvatarBitmap(avatarBytes: ByteArray?): ImageBitmap? {
    val cacheKey = remember(avatarBytes) {
        if (avatarBytes != null && avatarBytes.isNotEmpty()) {
            "${avatarBytes.size}_${avatarBytes.contentHashCode()}"
        } else null
    }
    val cached = remember(cacheKey) {
        if (cacheKey != null) avatarBitmapLruCache.get(cacheKey) else null
    }
    if (cached != null) return cached

    val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = cacheKey) {
        value = if (avatarBytes != null && avatarBytes.isNotEmpty() && cacheKey != null) {
            withContext(Dispatchers.Default) {
                avatarBitmapLruCache.get(cacheKey) ?: try {
                    BitmapFactory.decodeByteArray(avatarBytes, 0, avatarBytes.size)?.asImageBitmap()?.also { bmp ->
                        avatarBitmapLruCache.put(cacheKey, bmp)
                    }
                } catch (_: Exception) {
                    null
                }
            }
        } else null
    }
    return decoded
}

/**
 * Dynamically listens to avatarUpdates for a given avatarKey and returns the latest ByteArray.
 */
@Composable
fun rememberAvatarBytesByKey(avatarKey: String): ByteArray? {
    val context = LocalContext.current
    val provider = remember { com.ndregil.inchat.core.AvatarCacheRegistry.provider }
    var avatarBytes by remember(avatarKey, provider) {
        mutableStateOf(
            if (avatarKey.isNotBlank()) {
                try {
                    provider?.getRoomAvatar(context, avatarKey)?.takeIf { it.isNotEmpty() }
                } catch (_: Exception) {
                    null
                }
            } else null
        )
    }

    LaunchedEffect(avatarKey, provider) {
        if (avatarKey.isNotBlank() && provider != null) {
            val keyBare = avatarKey.substringBefore("/").lowercase()
            val isMucKey = provider.isMucDomain(context, keyBare)
            try {
                provider.avatarUpdates(context)?.collect { updated ->
                    val matches = updated == "preloaded" ||
                        updated == "connection_ready" ||
                        updated == "cleared" ||
                        updated == "own_avatar_updated" ||
                        updated.equals(avatarKey, ignoreCase = true) ||
                        (!isMucKey && avatarKey.contains("/") && updated.equals(keyBare, ignoreCase = true))
                    if (matches) {
                        val fetched = if (updated == "cleared") {
                            null
                        } else {
                            provider.getCachedAvatarOnly(context, avatarKey)?.takeIf { it.isNotEmpty() }
                        }
                        val isBroadcastRefresh = updated == "preloaded" ||
                            updated == "connection_ready" ||
                            updated == "own_avatar_updated"
                        if (fetched != null || !isBroadcastRefresh) {
                            if (!fetched.contentEquals(avatarBytes)) {
                                avatarBytes = fetched
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    return avatarBytes
}

/**
 * Provides a reactive Coil ImageRequest keyed by both avatarKey and content hash so changed avatars bust Coil's memory cache.
 */
@Composable
fun rememberAvatarImageRequest(avatarKey: String, overrideBytes: ByteArray? = null): ImageRequest? {
    val context = LocalContext.current
    val reactiveBytes = if (overrideBytes == null) rememberAvatarBytesByKey(avatarKey) else null
    val effectiveBytes = overrideBytes ?: reactiveBytes
    val bytesHash = remember(effectiveBytes) {
        if (effectiveBytes != null && effectiveBytes.isNotEmpty()) {
            "${effectiveBytes.size}_${effectiveBytes.contentHashCode()}"
        } else null
    }
    return remember(avatarKey, bytesHash) {
        if (effectiveBytes != null && bytesHash != null) {
            ImageRequest.Builder(context)
                .data(effectiveBytes)
                .memoryCacheKey("avatar_${avatarKey}_$bytesHash")
                .build()
        } else null
    }
}

/**
 * Dynamically listens to avatarUpdates for a given avatarKey and provides the ImageBitmap.
 */
@Composable
fun rememberAvatarBitmapByKey(avatarKey: String): ImageBitmap? {
    return rememberAvatarBitmap(rememberAvatarBytesByKey(avatarKey))
}

package com.ndregil.inchat.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext

/**
 * Decodes avatar ByteArray into a Compose ImageBitmap in memory.
 */
@Composable
fun rememberAvatarBitmap(avatarBytes: ByteArray?): ImageBitmap? {
    return remember(avatarBytes) {
        if (avatarBytes != null && avatarBytes.isNotEmpty()) {
            try {
                BitmapFactory.decodeByteArray(avatarBytes, 0, avatarBytes.size)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }
}

/**
 * Dynamically listens to avatarUpdates for a given avatarKey and provides the ImageBitmap.
 */
@Composable
fun rememberAvatarBitmapByKey(avatarKey: String): ImageBitmap? {
    val context = LocalContext.current
    val repo = remember(context) { com.ndregil.inchat.data.repository.XmppRepository.getInstance(context) }
    var avatarBytes by remember(avatarKey) {
        mutableStateOf(
            if (avatarKey.isNotBlank()) {
                try { repo.getRoomAvatar(avatarKey) } catch (_: Exception) { null }
            } else null
        )
    }

    LaunchedEffect(avatarKey) {
        if (avatarKey.isNotBlank()) {
            val keyBare = avatarKey.substringBefore("/").lowercase()
            val isMucKey = repo.smackAvatarManager.mucDomainResolver?.invoke(keyBare) == true ||
                keyBare.contains("@conference.") || keyBare.contains("@muc.") ||
                keyBare.contains("@chat.") || keyBare.contains("@room.") || keyBare.contains("@group.")
            try {
                repo.smackAvatarManager.avatarUpdates.collect { updated ->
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
                            repo.smackAvatarManager.getCachedAvatarOnly(avatarKey)
                        }
                        avatarBytes = fetched?.takeIf { it.isNotEmpty() }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    return rememberAvatarBitmap(avatarBytes)
}

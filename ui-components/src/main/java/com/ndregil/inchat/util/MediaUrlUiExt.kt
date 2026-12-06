package com.ndregil.inchat.util

import android.content.Context
import androidx.compose.ui.platform.UriHandler

fun MediaUrlUtils.openExternalUrl(
    context: Context,
    uriHandler: UriHandler?,
    rawUrl: String,
    errorToastPrefix: String? = null
): Boolean = openExternalUrl(
    context = context,
    rawUrl = rawUrl,
    errorToastPrefix = errorToastPrefix,
    fallbackOpener = uriHandler?.let { handler -> { url -> handler.openUri(url) } }
)

package com.ndregil.inchat.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.ndregil.inchat.core.AppRes

@Composable
fun appStringResource(name: String, vararg args: Any): String {
    val context = LocalContext.current
    return remember(context, name, *args) {
        AppRes.str(context, name, *args)
    }
}

@Composable
fun appDrawableId(name: String): Int {
    val context = LocalContext.current
    return remember(context, name) {
        AppRes.drawableId(context, name)
    }
}

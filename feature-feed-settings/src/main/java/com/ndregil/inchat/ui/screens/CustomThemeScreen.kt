package com.ndregil.inchat.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.claySurface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val WALLPAPER_DIR_NAME = "custom_wallpapers"

private enum class ColorSettingKey(
    val key: String,
    val label: (AppStrings) -> String,
    val description: (AppStrings) -> String,
    val getColorHex: (ThemePreferences) -> String,
    val updateColorHex: (ThemePreferences, String) -> ThemePreferences
) {
    ACCENT(
        key = "accent",
        label = { it.colorAccentLabel },
        description = { it.colorAccentDesc },
        getColorHex = { it.accentColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(accentColorHex = hex) }
    ),
    NICKNAME(
        key = "nickname",
        label = { it.colorNicknameLabel },
        description = { it.colorNicknameDesc },
        getColorHex = { it.nicknameColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(nicknameColorHex = hex) }
    ),
    CONTACT(
        key = "contact",
        label = { it.colorContactLabel },
        description = { it.colorContactDesc },
        getColorHex = { it.contactColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(contactColorHex = hex) }
    ),
    PRESENCE_ONLINE(
        key = "presence",
        label = { it.colorPresenceOnlineLabel },
        description = { it.colorPresenceOnlineDesc },
        getColorHex = { it.presenceOnlineColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(presenceOnlineColorHex = hex) }
    ),
    PRESENCE_CHAT(
        key = "presence_chat",
        label = { it.colorPresenceChatLabel },
        description = { it.colorPresenceChatDesc },
        getColorHex = { it.presenceChatColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(presenceChatColorHex = hex) }
    ),
    PRESENCE_AWAY(
        key = "presence_away",
        label = { it.colorPresenceAwayLabel },
        description = { it.colorPresenceAwayDesc },
        getColorHex = { it.presenceAwayColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(presenceAwayColorHex = hex) }
    ),
    PRESENCE_XA(
        key = "presence_xa",
        label = { it.colorPresenceXaLabel },
        description = { it.colorPresenceXaDesc },
        getColorHex = { it.presenceXaColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(presenceXaColorHex = hex) }
    ),
    PRESENCE_DND(
        key = "presence_dnd",
        label = { it.colorPresenceDndLabel },
        description = { it.colorPresenceDndDesc },
        getColorHex = { it.presenceDndColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(presenceDndColorHex = hex) }
    ),
    INCOMING_BUBBLE(
        key = "incoming",
        label = { it.colorIncomingBubbleLabel },
        description = { it.colorIncomingBubbleDesc },
        getColorHex = { it.incomingBubbleColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(incomingBubbleColorHex = hex) }
    ),
    OUTGOING_BUBBLE(
        key = "outgoing",
        label = { it.colorOutgoingBubbleLabel },
        description = { it.colorOutgoingBubbleDesc },
        getColorHex = { it.outgoingBubbleColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(outgoingBubbleColorHex = hex) }
    ),
    INCOMING_TEXT(
        key = "incoming_text",
        label = { it.colorIncomingTextLabel },
        description = { it.colorIncomingTextDesc },
        getColorHex = { it.incomingTextColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(incomingTextColorHex = hex) }
    ),
    OUTGOING_TEXT(
        key = "outgoing_text",
        label = { it.colorOutgoingTextLabel },
        description = { it.colorOutgoingTextDesc },
        getColorHex = { it.outgoingTextColorHex },
        updateColorHex = { prefs, hex -> prefs.copy(outgoingTextColorHex = hex) }
    );

    companion object {
        private val byKey: Map<String, ColorSettingKey> = entries.associateBy { it.key }

        fun fromKey(key: String?): ColorSettingKey? = key?.let { byKey[it] }
    }
}

private data class ColorPreset(
    val hex: String,
    val color: Color
)

private val PRESET_COLOR_HEXES = listOf(
    "#0284C7", "#0D9488", "#10B981", "#84CC16",
    "#EAB308", "#F97316", "#EF4444", "#EC4899",
    "#D946EF", "#8B5CF6", "#6366F1", "#3B82F6",
    "#F8FAFC", "#F1F5F9", "#E2E8F0", "#CBD5E1",
    "#94A3B8", "#64748B", "#475569", "#334155",
    "#1E293B", "#0F172A", "#020617", "#000000"
)

private fun parseHexColorOrGray(colorHex: String): Color {
    return runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
        .getOrDefault(Color.Gray)
}

private suspend fun persistWallpaperToInternalStorage(
    context: Context,
    sourceUri: Uri,
    fallbackUri: String?
): String? = withContext(Dispatchers.IO) {
    val wallpaperDir = File(context.filesDir, WALLPAPER_DIR_NAME).apply {
        if (!exists()) mkdirs()
    }
    val targetFile = File(wallpaperDir, "wallpaper_${System.currentTimeMillis()}.img")
    val copied = runCatching {
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
            true
        } ?: false
    }.getOrDefault(false)

    if (copied && targetFile.exists() && targetFile.length() > 0L) {
        deleteInternalWallpaperFiles(wallpaperDir, keepFile = targetFile)
        Uri.fromFile(targetFile).toString()
    } else {
        runCatching { targetFile.delete() }
        // Fallback: request persistable URI permission when the document provider supports it
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                sourceUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val canReadUri = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { true } ?: false
        }.getOrDefault(false)
        if (canReadUri) sourceUri.toString() else fallbackUri
    }
}

private suspend fun clearInternalWallpapers(context: Context) = withContext(Dispatchers.IO) {
    val wallpaperDir = File(context.filesDir, WALLPAPER_DIR_NAME)
    if (wallpaperDir.exists()) {
        deleteInternalWallpaperFiles(wallpaperDir, keepFile = null)
    }
}

private fun deleteInternalWallpaperFiles(wallpaperDir: File, keepFile: File?) {
    wallpaperDir.listFiles()?.forEach { file ->
        if (keepFile == null || file.absolutePath != keepFile.absolutePath) {
            runCatching { file.delete() }
        }
    }
}

private fun resolveReadableWallpaperModel(uriString: String?): String? {
    val raw = uriString?.takeIf { it.isNotBlank() } ?: return null
    val parsed = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
    if (parsed.scheme.equals("file", ignoreCase = true)) {
        val path = parsed.path ?: return null
        val file = File(path)
        return if (file.exists() && file.canRead() && file.length() > 0L) raw else null
    }
    return raw
}

@Composable
fun CustomThemeScreen(
    currentPrefs: ThemePreferences,
    onPrefsChange: (ThemePreferences) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val latestPrefs by rememberUpdatedState(currentPrefs)
    val latestOnPrefsChange by rememberUpdatedState(onPrefsChange)

    var showColorPickerForKey by rememberSaveable { mutableStateOf<String?>(null) }
    var isSavingWallpaper by remember { mutableStateOf(false) }

    val wallpaperModel = remember(currentPrefs.customWallpaperUri) {
        resolveReadableWallpaperModel(currentPrefs.customWallpaperUri)
    }
    var wallpaperLoadFailed by remember(wallpaperModel) { mutableStateOf(false) }

    val wallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isSavingWallpaper = true
            try {
                val persistedUri = persistWallpaperToInternalStorage(
                    context = context,
                    sourceUri = uri,
                    fallbackUri = latestPrefs.customWallpaperUri
                )
                if (persistedUri != null && persistedUri != latestPrefs.customWallpaperUri) {
                    latestOnPrefsChange(latestPrefs.copy(customWallpaperUri = persistedUri))
                }
            } finally {
                isSavingWallpaper = false
            }
        }
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        modifier = Modifier.clayBackdrop(
            isDark = isDarkTheme,
            primary = MaterialTheme.colorScheme.primary,
            secondary = MaterialTheme.colorScheme.secondary,
            tertiary = MaterialTheme.colorScheme.tertiary,
            baseColor = MaterialTheme.colorScheme.background
        ),
        topBar = {
            CompactTopBar(
                title = {
                    Text(
                        text = strings.customThemeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back
                        )
                    }
                },
                shadowElevation = 6.dp
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)
        ) {
            item(key = "section_enable") {
                Text(
                    text = strings.enableCustomThemeSection,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.useCustomColorsTitle, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = strings.useCustomColorsDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = currentPrefs.isCustomThemeEnabled,
                        onCheckedChange = { onPrefsChange(currentPrefs.copy(isCustomThemeEnabled = it)) }
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
            }

            if (currentPrefs.isCustomThemeEnabled) {
                item(key = "section_colors_header") {
                    Text(
                        text = strings.colorSettingsHeader,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                items(
                    items = ColorSettingKey.entries,
                    key = { it.key }
                ) { option ->
                    ColorPreferenceItem(
                        label = option.label(strings),
                        description = option.description(strings),
                        colorHex = option.getColorHex(currentPrefs),
                        onClick = { showColorPickerForKey = option.key }
                    )
                }
            }

            item(key = "section_wallpaper") {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.wallpaperBgHeader,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val isThemeDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .claySurface(
                            shape = RoundedCornerShape(22.dp),
                            isDark = isThemeDark,
                            tintColor = MaterialTheme.colorScheme.surface,
                            elevation = 8.dp,
                            borderWidth = 1.5.dp,
                            cornerRadius = 22.dp,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (wallpaperModel != null && !wallpaperLoadFailed) {
                            AsyncImage(
                                model = wallpaperModel,
                                contentDescription = strings.customWallpaperDesc,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                alpha = currentPrefs.wallpaperOpacity,
                                onSuccess = { wallpaperLoadFailed = false },
                                onError = { wallpaperLoadFailed = true }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.noCustomWallpaperYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        wallpaperLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isSavingWallpaper,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.chooseImageBtn)
                                }

                                if (currentPrefs.customWallpaperUri != null) {
                                    OutlinedButton(
                                        onClick = {
                                            onPrefsChange(currentPrefs.copy(customWallpaperUri = null))
                                            coroutineScope.launch {
                                                clearInternalWallpapers(context)
                                            }
                                        },
                                        enabled = !isSavingWallpaper,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        border = BorderStroke(1.dp, Color.White)
                                    ) {
                                        Text(strings.delete)
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentPrefs.customWallpaperUri != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(strings.wallpaperOpacityLabel, style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = currentPrefs.wallpaperOpacity,
                        onValueChange = { onPrefsChange(currentPrefs.copy(wallpaperOpacity = it)) },
                        valueRange = 0.1f..1.0f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    val selectedColorOption = remember(showColorPickerForKey) {
        ColorSettingKey.fromKey(showColorPickerForKey)
    }
    selectedColorOption?.let { option ->
        SimpleColorPickerDialog(
            initialColorHex = option.getColorHex(currentPrefs),
            onDismiss = { showColorPickerForKey = null },
            onColorSelected = { newHex ->
                onPrefsChange(option.updateColorHex(currentPrefs, newHex))
                showColorPickerForKey = null
            }
        )
    }
}

@Composable
fun ColorPreferenceItem(
    label: String,
    description: String,
    colorHex: String,
    onClick: () -> Unit
) {
    val color = remember(colorHex) { parseHexColorOrGray(colorHex) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = colorHex.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp)
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimpleColorPickerDialog(
    initialColorHex: String,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val presets = remember {
        PRESET_COLOR_HEXES.map { hex -> ColorPreset(hex = hex, color = parseHexColorOrGray(hex)) }
    }
    val isPresetSelected = presets.any { it.hex.equals(initialColorHex, ignoreCase = true) }
    val currentCustomColor = remember(initialColorHex) {
        com.ndregil.inchat.ui.components.parseHexColorOrNull(initialColorHex) ?: parseHexColorOrGray(initialColorHex)
    }
    var showHsvPicker by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.pickColorDialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                Text(
                    text = strings.pickColorDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        val isSelected = initialColorHex.equals(preset.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.RadioButton) {
                                    onColorSelected(preset.hex)
                                }
                                .semantics {
                                    selected = isSelected
                                    contentDescription = preset.hex
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(preset.color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                com.ndregil.inchat.ui.components.ColorPickerOptionCard(
                    isCustomSelected = !isPresetSelected,
                    selectedColor = currentCustomColor,
                    selectedHex = initialColorHex,
                    onClick = { showHsvPicker = true },
                    modifier = Modifier.semantics {
                        contentDescription = strings.colorPickerLabel
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        }
    )

    if (showHsvPicker) {
        com.ndregil.inchat.ui.components.HsvColorPickerDialog(
            initialColor = currentCustomColor,
            onDismiss = { showHsvPicker = false },
            onColorSelected = { hexColor ->
                showHsvPicker = false
                onColorSelected(hexColor)
            }
        )
    }
}

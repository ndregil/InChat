package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.network.GoogleAdminAuthHelper
import com.ndregil.inchat.ui.model.GoogleAdminState
import com.ndregil.inchat.ui.model.JelajahAdminEntry
import com.ndregil.inchat.ui.theme.APP_FONT_OPTIONS
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.resolveAppFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun TranslationSubSettings(
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences,
    onUpdateTranslationPreferences: (com.ndregil.inchat.data.model.TranslationPreferences) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
    val supportedLangs = com.ndregil.inchat.data.network.TranslationService.SUPPORTED_LANGUAGES

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 0.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Main Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.autoTranslateTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    if (translationPreferences.isAutoTranslateEnabled) strings.autoTranslateOnDesc else strings.autoTranslateOffDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = translationPreferences.isAutoTranslateEnabled,
                            onCheckedChange = { enabled ->
                                val needIncomingScope = enabled &&
                                    !translationPreferences.translateRooms &&
                                    !translationPreferences.translateContacts
                                onUpdateTranslationPreferences(
                                    translationPreferences.copy(
                                        isAutoTranslateEnabled = enabled,
                                        translateRooms = if (needIncomingScope) true else translationPreferences.translateRooms,
                                        translateContacts = if (needIncomingScope) true else translationPreferences.translateContacts
                                    )
                                )
                            },
                            modifier = Modifier.testTag("switch_auto_translate")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    // Target Language Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showLanguagePicker = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(strings.targetLanguageTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                val currentLangName = com.ndregil.inchat.data.network.TranslationService.getLanguageName(translationPreferences.targetLanguageCode)
                                Text(
                                    "${strings.translateToPrefix} $currentLangName (${translationPreferences.targetLanguageCode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.translationScopeHeader, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateRoomsTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateRoomsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateRooms,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateRooms = enabled))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateContactsTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateContactsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateContacts,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateContacts = enabled))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.translateOutgoingTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(strings.translateOutgoingDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = translationPreferences.translateOutgoing,
                            onCheckedChange = { enabled ->
                                onUpdateTranslationPreferences(translationPreferences.copy(translateOutgoing = enabled))
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 5.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.translationInfoNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showLanguagePicker) {
        var langQuery by rememberSaveable { mutableStateOf("") }
        val filteredLangs = remember(langQuery, supportedLangs) {
            val q = langQuery.trim()
            if (q.isEmpty()) supportedLangs
            else supportedLangs.filter {
                it.displayName.contains(q, ignoreCase = true) ||
                    it.nativeName.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true)
            }
        }
        val customCodeCandidate = remember(langQuery) {
            val trimmed = langQuery.trim().lowercase()
            if (trimmed.matches(Regex("^[a-z]{2,5}(-[a-z]{2,4})?$")) &&
                supportedLangs.none { it.code.equals(trimmed, ignoreCase = true) }
            ) trimmed else null
        }

        ClayAlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            title = { Text(strings.pickTargetLanguageTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    OutlinedTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        singleLine = true,
                        placeholder = { Text("${strings.searchAction} (id, en, ar, ja...)", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("translation_lang_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredLangs.size) { idx ->
                            val lang = filteredLangs[idx]
                            val isSelected = lang.code.equals(translationPreferences.targetLanguageCode, ignoreCase = true)
                            Surface(
                                onClick = {
                                    onUpdateTranslationPreferences(
                                        translationPreferences.copy(
                                            targetLanguageCode = lang.code,
                                            isTargetLanguageExplicit = true
                                        )
                                    )
                                    showLanguagePicker = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(lang.displayName, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                                        Text("${lang.nativeName} (${lang.code})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (customCodeCandidate != null) {
                            item {
                                Surface(
                                    onClick = {
                                        onUpdateTranslationPreferences(
                                            translationPreferences.copy(
                                                targetLanguageCode = customCodeCandidate,
                                                isTargetLanguageExplicit = true
                                            )
                                        )
                                        showLanguagePicker = false
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ISO: ${customCodeCandidate.uppercase()}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontSettings(
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences,
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit,
    onUnsavedChangesChanged: (Boolean) -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current

    var draftMessageSize by rememberSaveable { mutableFloatStateOf(themePreferences.messageFontSizeSp) }
    var draftAppSize by rememberSaveable { mutableFloatStateOf(themePreferences.appFontSizeSp) }
    var draftContactSize by rememberSaveable { mutableFloatStateOf(themePreferences.contactFontSizeSp) }
    var draftFontFamily by rememberSaveable { mutableStateOf(themePreferences.fontFamily) }
    var justSaved by rememberSaveable { mutableStateOf(false) }

    val hasChanges = draftMessageSize != themePreferences.messageFontSizeSp ||
        draftAppSize != themePreferences.appFontSizeSp ||
        draftContactSize != themePreferences.contactFontSizeSp ||
        draftFontFamily != themePreferences.fontFamily

    LaunchedEffect(hasChanges) {
        onUnsavedChangesChanged(hasChanges)
    }
    DisposableEffect(Unit) {
        onDispose { onUnsavedChangesChanged(false) }
    }

    val previewFamily = remember(draftFontFamily) { resolveAppFontFamily(draftFontFamily) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.settingsFontTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasChanges) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = strings.unsavedBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.fontSettingsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                AnimatedVisibility(visible = justSaved && !hasChanges) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.fontSettingsSavedBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Live Preview Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.livePreviewHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        // Preview Kontak
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "IN",
                                    fontFamily = previewFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column {
                                Text(
                                    text = strings.previewContactName,
                                    fontFamily = previewFamily,
                                    fontSize = draftContactSize.sp,
                                    lineHeight = (draftContactSize * 1.3f).sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.previewAppText,
                                    fontFamily = previewFamily,
                                    fontSize = draftAppSize.sp,
                                    lineHeight = (draftAppSize * 1.3f).sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Preview Bubble Pesan
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.previewMessagePrefix} ${draftMessageSize.toInt()}sp.",
                                fontFamily = previewFamily,
                                fontSize = draftMessageSize.sp,
                                lineHeight = (draftMessageSize * 1.4f).sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Font Family Selection
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.fontFamilyHeader,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            APP_FONT_OPTIONS.forEach { option ->
                                val selected = draftFontFamily == option.key
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        draftFontFamily = option.key
                                        justSaved = false
                                    },
                                    modifier = Modifier.testTag("chip_font_${option.key}"),
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = {
                                        Text(
                                            text = option.label,
                                            fontFamily = option.fontFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Font Size Sliders
            item {
                FontSizeSlider(
                    label = strings.messageFontSizeLabel,
                    description = strings.messageFontSizeDesc,
                    value = draftMessageSize,
                    testTag = "slider_message_font",
                    onValueChange = {
                        draftMessageSize = it
                        justSaved = false
                    }
                )
            }
            item {
                FontSizeSlider(
                    label = strings.appFontSizeLabel,
                    description = strings.appFontSizeDesc,
                    value = draftAppSize,
                    testTag = "slider_app_font",
                    onValueChange = {
                        draftAppSize = it
                        justSaved = false
                    }
                )
            }
            item {
                FontSizeSlider(
                    label = strings.contactFontSizeLabel,
                    description = strings.contactFontSizeDesc,
                    value = draftContactSize,
                    testTag = "slider_contact_font",
                    onValueChange = {
                        draftContactSize = it
                        justSaved = false
                    }
                )
            }
        }

        // Bottom Pinned Save / Reset Bar
        Surface(
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        draftMessageSize = 14f
                        draftAppSize = 14f
                        draftContactSize = 14f
                        draftFontFamily = "default"
                        onUpdateThemePreferences(
                            themePreferences.copy(
                                messageFontSizeSp = 14f,
                                appFontSizeSp = 14f,
                                contactFontSizeSp = 14f,
                                fontFamily = "default"
                            )
                        )
                        justSaved = true
                        Toast.makeText(context, strings.fontResetToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_reset_font")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.resetBtn)
                }

                Button(
                    onClick = {
                        onUpdateThemePreferences(
                            themePreferences.copy(
                                messageFontSizeSp = draftMessageSize,
                                appFontSizeSp = draftAppSize,
                                contactFontSizeSp = draftContactSize,
                                fontFamily = draftFontFamily
                            )
                        )
                        justSaved = true
                        Toast.makeText(context, strings.fontSavedToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_font")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasChanges) strings.save else strings.saveSettingsBtn)
                }
            }
        }
    }
}

@Composable
fun FontSizeSlider(
    label: String,
    description: String = "",
    value: Float,
    testTag: String = "",
    onValueChange: (Float) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${value.toInt()}sp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Slider(
                value = value,
                onValueChange = { raw -> onValueChange(raw.roundToInt().toFloat().coerceIn(10f, 24f)) },
                valueRange = 10f..24f,
                steps = 13,
                modifier = if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("10sp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(strings.fontSizeDefaultLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("24sp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LanguageSubSettings(
    themePreferences: com.ndregil.inchat.data.model.ThemePreferences,
    onUpdateThemePreferences: (com.ndregil.inchat.data.model.ThemePreferences) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val currentCode = themePreferences.appLanguage

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 6.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.selectLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.languageActiveHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = strings.settingsLanguageTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }

        items(com.ndregil.inchat.ui.i18n.SUPPORTED_APP_LANGUAGES.size) { index ->
            val lang = com.ndregil.inchat.ui.i18n.SUPPORTED_APP_LANGUAGES[index]
            val isSelected = currentCode.equals(lang.code, ignoreCase = true)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        elevation = if (isSelected) 7.dp else 4.dp,
                        accentGlow = if (isSelected) MaterialTheme.colorScheme.primary else null,
                        isSelected = isSelected
                    )
                    .clickable {
                        onUpdateThemePreferences(themePreferences.copy(appLanguage = lang.code))
                    }
                    .testTag("language_option_${lang.code}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lang.flagEmoji,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (lang.code == "system") {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = strings.followSystemLanguage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (lang.displayName != lang.nativeName) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = lang.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (lang.code == "system") {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.followSystemLanguageDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = {
                            onUpdateThemePreferences(themePreferences.copy(appLanguage = lang.code))
                        },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun InChatAccountSubSettings(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    googleAdminState: GoogleAdminState,
    openReportCount: Int,
    bannedUserCount: Int,
    jelajahAdmins: List<JelajahAdminEntry> = emptyList(),
    onGoogleAdminSignedIn: () -> Unit,
    onVerifyGoogleAdminSignIn: suspend (String) -> Result<Unit> = { Result.failure(Exception(it)) },
    onGoogleAdminSignOut: () -> Unit,
    onAddJelajahAdmin: suspend (String, String) -> Result<Unit> = { _, _ -> Result.failure(Exception("Unavailable")) },
    onRemoveJelajahAdmin: suspend (String) -> Result<Unit> = { _ -> Result.failure(Exception("Unavailable")) }
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var newAdminEmail by rememberSaveable { mutableStateOf("") }
    var newAdminName by rememberSaveable { mutableStateOf("") }
    var isSubmittingAdmin by remember { mutableStateOf(false) }
    var manageAdminError by remember { mutableStateOf<String?>(null) }
    var manageAdminSuccess by remember { mutableStateOf<String?>(null) }
    var pendingRemoveAdminId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingRemoveAdmin = remember(pendingRemoveAdminId, jelajahAdmins) {
        pendingRemoveAdminId?.let { id -> jelajahAdmins.find { it.id == id } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = MaterialTheme.colorScheme.primaryContainer,
                        elevation = 6.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.inchatAccountHeaderTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.inchatAccountHeaderDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!googleAdminState.isSignedIn || !googleAdminState.isAdmin) {
                        if (googleAdminState.isCheckingAdminRole && !isSigningIn) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = strings.inchatAccountVerifyingAdmin,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val act = activity
                                if (act == null) {
                                    signInError = strings.inchatAccountErrNoActivity
                                    return@Button
                                }
                                isSigningIn = true
                                signInError = null
                                coroutineScope.launch {
                                    GoogleAdminAuthHelper.signInWithGoogle(
                                        activity = act,
                                        onSuccess = {
                                            coroutineScope.launch {
                                                val verifyRes = onVerifyGoogleAdminSignIn(strings.inchatAccountNotAdminWarning)
                                                isSigningIn = false
                                                if (verifyRes.isSuccess) {
                                                    Toast.makeText(
                                                        context,
                                                        strings.inchatAccountSignInSuccessToast,
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    signInError = verifyRes.exceptionOrNull()?.message
                                                        ?: strings.inchatAccountNotAdminWarning
                                                }
                                            }
                                        },
                                        onCancelled = {
                                            isSigningIn = false
                                            signInError = strings.inchatAccountSignInCancelled
                                        },
                                        onError = { err ->
                                            isSigningIn = false
                                            signInError = err
                                        }
                                    )
                                }
                            },
                            enabled = !isSigningIn && !googleAdminState.isCheckingAdminRole,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_google_admin_signin"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(strings.inchatAccountSigningIn)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountSignInBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!googleAdminState.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = googleAdminState.photoUrl,
                                    contentDescription = googleAdminState.displayName ?: strings.inchatAccountPhotoCd,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = (googleAdminState.displayName ?: googleAdminState.email ?: "A")
                                                .take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = googleAdminState.displayName?.takeIf { it.isNotBlank() } ?: strings.inchatAccountGoogleUserFallback,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = googleAdminState.email ?: "-",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = OnlineGreen.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("badge_admin_verified")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = OnlineGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (googleAdminState.isOwner) {
                                            strings.inchatAccountOwnerVerified
                                        } else {
                                            strings.inchatAccountAdminVerified
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = OnlineGreen
                                    )
                                }
                                Text(
                                    text = String.format(
                                        strings.inchatAccountAdminStatsFormat,
                                        openReportCount,
                                        bannedUserCount
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                signInError = null
                                onGoogleAdminSignOut()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_google_admin_signout"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DndRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DndRed)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.inchatAccountSignOutBtn, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (!signInError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_google_admin_error")
                        ) {
                            Text(
                                text = signInError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (googleAdminState.isOwner) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 18.dp,
                            elevation = 6.dp,
                            accentGlow = MaterialTheme.colorScheme.primary
                        )
                        .testTag("card_manage_admins")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SupervisorAccount,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.inchatAccountManageAdminsTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = jelajahAdmins.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = strings.inchatAccountManageAdminsDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = newAdminEmail,
                            onValueChange = {
                                newAdminEmail = it
                                manageAdminError = null
                                manageAdminSuccess = null
                            },
                            label = { Text(strings.inchatAccountAdminEmailLabel) },
                            placeholder = { Text(strings.inchatAccountAdminEmailPlaceholder) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            enabled = !isSubmittingAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_admin_email")
                        )

                        OutlinedTextField(
                            value = newAdminName,
                            onValueChange = {
                                newAdminName = it
                                manageAdminError = null
                            },
                            label = { Text(strings.inchatAccountAdminNameLabel) },
                            placeholder = { Text(strings.inchatAccountAdminNamePlaceholder) },
                            singleLine = true,
                            enabled = !isSubmittingAdmin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_admin_name")
                        )

                        if (!manageAdminError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = manageAdminError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (!manageAdminSuccess.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OnlineGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = manageAdminSuccess ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnlineGreen,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val targetEmail = newAdminEmail.trim().lowercase()
                                val targetName = newAdminName.trim()
                                isSubmittingAdmin = true
                                manageAdminError = null
                                manageAdminSuccess = null
                                coroutineScope.launch {
                                    val res = onAddJelajahAdmin(targetEmail, targetName)
                                    isSubmittingAdmin = false
                                    if (res.isSuccess) {
                                        newAdminEmail = ""
                                        newAdminName = ""
                                        manageAdminSuccess = String.format(
                                            strings.inchatAccountAddAdminSuccessFormat,
                                            targetEmail
                                        )
                                    } else {
                                        manageAdminError = res.exceptionOrNull()?.message
                                            ?: strings.inchatAccountAddAdminFailedDefault
                                    }
                                }
                            },
                            enabled = !isSubmittingAdmin && newAdminEmail.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_admin"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSubmittingAdmin) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountAddingAdmin)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.inchatAccountAddAdminBtn, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Text(
                            text = strings.inchatAccountAdminListTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (jelajahAdmins.isEmpty()) {
                            Text(
                                text = strings.inchatAccountAdminListEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                jelajahAdmins.forEach { adminEntry ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_row_${adminEntry.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(36.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = (adminEntry.displayName.ifBlank { adminEntry.email })
                                                            .take(1)
                                                            .uppercase(),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = adminEntry.displayName.ifBlank { adminEntry.email },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = adminEntry.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingRemoveAdminId = adminEntry.id },
                                                enabled = !isSubmittingAdmin,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("btn_remove_admin_${adminEntry.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = strings.inchatAccountRemoveAdminCd,
                                                    tint = DndRed,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetRemove = pendingRemoveAdmin
    if (targetRemove != null) {
        ClayAlertDialog(
            onDismissRequest = { if (!isSubmittingAdmin) pendingRemoveAdminId = null },
            title = { Text(strings.inchatAccountRemoveAdminConfirmTitle) },
            text = {
                Text(
                    String.format(
                        strings.inchatAccountRemoveAdminConfirmFormat,
                        targetRemove.displayName.ifBlank { targetRemove.email },
                        targetRemove.email
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val removing = targetRemove
                        pendingRemoveAdminId = null
                        isSubmittingAdmin = true
                        manageAdminError = null
                        manageAdminSuccess = null
                        coroutineScope.launch {
                            val res = onRemoveJelajahAdmin(removing.id)
                            isSubmittingAdmin = false
                            if (res.isSuccess) {
                                manageAdminSuccess = String.format(
                                    strings.inchatAccountRemoveAdminSuccessFormat,
                                    removing.email
                                )
                            } else {
                                manageAdminError = res.exceptionOrNull()?.message
                                    ?: strings.inchatAccountRemoveAdminFailedDefault
                            }
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_remove_admin")
                ) {
                    Text(strings.delete, color = DndRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemoveAdminId = null },
                    modifier = Modifier.testTag("btn_cancel_remove_admin")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
fun BlockedContactsSubSettings(
    blockedJids: Set<String>,
    rosterContacts: List<com.ndregil.inchat.data.model.RosterContact>,
    onUnblockContact: (String) -> Unit,
    blockedJidsByAccount: Map<String, Set<String>> = emptyMap(),
    onUnblockContactWithAccount: ((String, String) -> Unit)? = null,
    onUnblockContactWithResult: ((String, String?, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var unblockingKeys by remember { mutableStateOf(emptySet<String>()) }
    val blockedEntries = remember(blockedJids, blockedJidsByAccount) {
        if (blockedJidsByAccount.isNotEmpty()) {
            blockedJidsByAccount.entries
                .flatMap { (acct, jids) -> jids.map { acct to it } }
                .distinctBy { (acct, jid) -> "${acct.lowercase()}|${jid.lowercase()}" }
                .sortedWith(compareBy({ it.second }, { it.first }))
        } else {
            blockedJids.sorted().map { "" to it }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clayCard(
                        cornerRadius = 18.dp,
                        tintColor = DndRed.copy(alpha = 0.10f),
                        elevation = 6.dp,
                        accentGlow = DndRed
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = CircleShape,
                        color = DndRed.copy(alpha = 0.15f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = DndRed,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.blockedContacts} (${blockedEntries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.blockedContactsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (blockedEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = OnlineGreen.copy(alpha = 0.7f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.blockedContactsEmpty,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(blockedEntries, key = { (acct, jid) -> "${acct.lowercase()}|${jid.lowercase()}" }) { (acctJid, blockedJid) ->
                val matchedContact = remember(rosterContacts, blockedJid, acctJid) {
                    rosterContacts.find {
                        it.jid.trim().substringBefore("/").equals(blockedJid, ignoreCase = true) &&
                            (acctJid.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(acctJid, ignoreCase = true))
                    } ?: rosterContacts.find {
                        it.jid.trim().substringBefore("/").equals(blockedJid, ignoreCase = true)
                    }
                }
                val displayName = matchedContact?.displayName?.takeIf { it.isNotBlank() }
                    ?: blockedJid.substringBefore("@").ifBlank { blockedJid }
                val avatarBmp = remember(matchedContact?.avatar) {
                    matchedContact?.avatar?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                    }
                }

                val itemKey = "${acctJid.lowercase()}|${blockedJid.lowercase()}"
                val safeTagSuffix = if (acctJid.isNotBlank()) "${acctJid}_$blockedJid" else blockedJid
                val isUnblocking = itemKey in unblockingKeys

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 5.dp)
                        .testTag("blocked_contact_item_$safeTagSuffix"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBmp != null) {
                                Image(
                                    bitmap = avatarBmp,
                                    contentDescription = displayName,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = displayName.take(2).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 15.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = blockedJid,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (acctJid.isNotBlank()) {
                                Text(
                                    text = java.lang.String.format(strings.viaAccountPrefix, acctJid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            enabled = !isUnblocking,
                            onClick = {
                                if (onUnblockContactWithResult != null) {
                                    unblockingKeys = unblockingKeys + itemKey
                                    onUnblockContactWithResult(blockedJid, acctJid.ifBlank { null }) { result ->
                                        unblockingKeys = unblockingKeys - itemKey
                                        if (result.isSuccess) {
                                            Toast.makeText(context, strings.contactUnblockedToast, Toast.LENGTH_SHORT).show()
                                        } else {
                                            val err = result.exceptionOrNull()?.localizedMessage
                                                ?: result.exceptionOrNull()?.message
                                                ?: ""
                                            val msg = if (err.isNotBlank()) "${strings.contactUnblockFailedPrefix} $err" else strings.contactUnblockFailedPrefix
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else if (acctJid.isNotBlank() && onUnblockContactWithAccount != null) {
                                    onUnblockContactWithAccount(blockedJid, acctJid)
                                } else {
                                    onUnblockContact(blockedJid)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = OnlineGreen
                            ),
                            border = BorderStroke(1.dp, OnlineGreen.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_unblock_$safeTagSuffix")
                        ) {
                            if (isUnblocking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = OnlineGreen
                                )
                            } else {
                                Text(
                                    text = strings.unblockContact,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

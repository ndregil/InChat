package com.ndregil.inchat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.ndregil.inchat.data.model.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

class ThemePreferencesManager(private val context: Context) {

    private object PreferencesKeys {
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val NICKNAME_COLOR = stringPreferencesKey("nickname_color")
        val CONTACT_COLOR = stringPreferencesKey("contact_color")
        val PRESENCE_COLOR = stringPreferencesKey("presence_color")
        val PRESENCE_CHAT_COLOR = stringPreferencesKey("presence_chat_color")
        val PRESENCE_AWAY_COLOR = stringPreferencesKey("presence_away_color")
        val PRESENCE_XA_COLOR = stringPreferencesKey("presence_xa_color")
        val PRESENCE_DND_COLOR = stringPreferencesKey("presence_dnd_color")
        val INCOMING_BUBBLE_COLOR = stringPreferencesKey("incoming_bubble_color")
        val OUTGOING_BUBBLE_COLOR = stringPreferencesKey("outgoing_bubble_color")
        val INCOMING_TEXT_COLOR = stringPreferencesKey("incoming_text_color")
        val OUTGOING_TEXT_COLOR = stringPreferencesKey("outgoing_text_color")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val WALLPAPER_OPACITY = floatPreferencesKey("wallpaper_opacity")
        val IS_CUSTOM_THEME_ENABLED = booleanPreferencesKey("is_custom_theme_enabled")
        val IS_DARK_MODE_MODE = intPreferencesKey("is_dark_mode_mode")
        val MESSAGE_FONT_SIZE = floatPreferencesKey("message_font_size")
        val APP_FONT_SIZE = floatPreferencesKey("app_font_size")
        val CONTACT_FONT_SIZE = floatPreferencesKey("contact_font_size")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SHOW_ROOM_PRESENCE_MESSAGES = booleanPreferencesKey("show_room_presence_messages_v2")
        val LEGACY_SHOW_ROOM_PRESENCE_MESSAGES = booleanPreferencesKey("show_room_presence_messages")
    }

    val themePreferences: Flow<ThemePreferences> = context.dataStore.data
        .map { preferences ->
            val darkModeInt = preferences[PreferencesKeys.IS_DARK_MODE_MODE] ?: 0
            val darkOverride = when (darkModeInt) {
                1 -> true
                2 -> false
                else -> null
            }
            ThemePreferences(
                accentColorHex = preferences[PreferencesKeys.ACCENT_COLOR] ?: "#0284C7",
                nicknameColorHex = preferences[PreferencesKeys.NICKNAME_COLOR] ?: "#0284C7",
                contactColorHex = preferences[PreferencesKeys.CONTACT_COLOR] ?: "#1E293B",
                presenceOnlineColorHex = preferences[PreferencesKeys.PRESENCE_COLOR] ?: "#10B981",
                presenceChatColorHex = preferences[PreferencesKeys.PRESENCE_CHAT_COLOR] ?: "#0D9488",
                presenceAwayColorHex = preferences[PreferencesKeys.PRESENCE_AWAY_COLOR] ?: "#F59E0B",
                presenceXaColorHex = preferences[PreferencesKeys.PRESENCE_XA_COLOR] ?: "#D97706",
                presenceDndColorHex = preferences[PreferencesKeys.PRESENCE_DND_COLOR] ?: "#EF4444",
                incomingBubbleColorHex = preferences[PreferencesKeys.INCOMING_BUBBLE_COLOR] ?: "#F1F5F9",
                outgoingBubbleColorHex = preferences[PreferencesKeys.OUTGOING_BUBBLE_COLOR] ?: "#0284C7",
                incomingTextColorHex = preferences[PreferencesKeys.INCOMING_TEXT_COLOR] ?: "#0F172A",
                outgoingTextColorHex = preferences[PreferencesKeys.OUTGOING_TEXT_COLOR] ?: "#FFFFFF",
                customWallpaperUri = preferences[PreferencesKeys.CUSTOM_WALLPAPER_URI],
                wallpaperOpacity = preferences[PreferencesKeys.WALLPAPER_OPACITY] ?: 0.5f,
                isCustomThemeEnabled = preferences[PreferencesKeys.IS_CUSTOM_THEME_ENABLED] ?: false,
                isDarkModeOverride = darkOverride,
                messageFontSizeSp = preferences[PreferencesKeys.MESSAGE_FONT_SIZE] ?: 14f,
                appFontSizeSp = preferences[PreferencesKeys.APP_FONT_SIZE] ?: 14f,
                contactFontSizeSp = preferences[PreferencesKeys.CONTACT_FONT_SIZE] ?: 14f,
                fontFamily = preferences[PreferencesKeys.FONT_FAMILY] ?: "default",
                appLanguage = preferences[PreferencesKeys.APP_LANGUAGE] ?: "system",
                showRoomPresenceMessages = preferences[PreferencesKeys.SHOW_ROOM_PRESENCE_MESSAGES] ?: false
            )
        }

    suspend fun updateThemePreferences(prefs: ThemePreferences) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ACCENT_COLOR] = prefs.accentColorHex
            preferences[PreferencesKeys.NICKNAME_COLOR] = prefs.nicknameColorHex
            preferences[PreferencesKeys.CONTACT_COLOR] = prefs.contactColorHex
            preferences[PreferencesKeys.PRESENCE_COLOR] = prefs.presenceOnlineColorHex
            preferences[PreferencesKeys.PRESENCE_CHAT_COLOR] = prefs.presenceChatColorHex
            preferences[PreferencesKeys.PRESENCE_AWAY_COLOR] = prefs.presenceAwayColorHex
            preferences[PreferencesKeys.PRESENCE_XA_COLOR] = prefs.presenceXaColorHex
            preferences[PreferencesKeys.PRESENCE_DND_COLOR] = prefs.presenceDndColorHex
            preferences[PreferencesKeys.INCOMING_BUBBLE_COLOR] = prefs.incomingBubbleColorHex
            preferences[PreferencesKeys.OUTGOING_BUBBLE_COLOR] = prefs.outgoingBubbleColorHex
            preferences[PreferencesKeys.INCOMING_TEXT_COLOR] = prefs.incomingTextColorHex
            preferences[PreferencesKeys.OUTGOING_TEXT_COLOR] = prefs.outgoingTextColorHex
            prefs.customWallpaperUri?.let { preferences[PreferencesKeys.CUSTOM_WALLPAPER_URI] = it } ?: preferences.remove(PreferencesKeys.CUSTOM_WALLPAPER_URI)
            preferences[PreferencesKeys.WALLPAPER_OPACITY] = prefs.wallpaperOpacity
            preferences[PreferencesKeys.IS_CUSTOM_THEME_ENABLED] = prefs.isCustomThemeEnabled
            val darkInt = when (prefs.isDarkModeOverride) {
                true -> 1
                false -> 2
                null -> 0
            }
            preferences[PreferencesKeys.IS_DARK_MODE_MODE] = darkInt
            preferences[PreferencesKeys.MESSAGE_FONT_SIZE] = prefs.messageFontSizeSp
            preferences[PreferencesKeys.APP_FONT_SIZE] = prefs.appFontSizeSp
            preferences[PreferencesKeys.CONTACT_FONT_SIZE] = prefs.contactFontSizeSp
            preferences[PreferencesKeys.FONT_FAMILY] = prefs.fontFamily
            preferences[PreferencesKeys.APP_LANGUAGE] = prefs.appLanguage
            preferences[PreferencesKeys.SHOW_ROOM_PRESENCE_MESSAGES] = prefs.showRoomPresenceMessages
            preferences.remove(PreferencesKeys.LEGACY_SHOW_ROOM_PRESENCE_MESSAGES)
        }
    }
}

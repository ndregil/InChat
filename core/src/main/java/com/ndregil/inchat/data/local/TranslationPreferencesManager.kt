package com.ndregil.inchat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.ndregil.inchat.data.model.TranslationPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.translationDataStore: DataStore<Preferences> by preferencesDataStore(name = "translation_prefs")

class TranslationPreferencesManager(private val context: Context) {

    private object PreferencesKeys {
        val IS_AUTO_TRANSLATE_ENABLED = booleanPreferencesKey("is_auto_translate_enabled")
        val TARGET_LANGUAGE_CODE = stringPreferencesKey("target_language_code")
        val IS_TARGET_LANGUAGE_EXPLICIT = booleanPreferencesKey("is_target_language_explicit")
        val TRANSLATE_ROOMS = booleanPreferencesKey("translate_rooms")
        val TRANSLATE_CONTACTS = booleanPreferencesKey("translate_contacts")
        val TRANSLATE_OUTGOING = booleanPreferencesKey("translate_outgoing")
        val OUTGOING_LANGUAGE_CODE = stringPreferencesKey("outgoing_language_code")
    }

    val translationPreferences: Flow<TranslationPreferences> = context.translationDataStore.data
        .map { preferences ->
            val defaultLang = com.ndregil.inchat.data.network.TranslationLanguages.getDefaultSystemLanguageCode()
            val explicit = preferences[PreferencesKeys.IS_TARGET_LANGUAGE_EXPLICIT] ?: false
            TranslationPreferences(
                isAutoTranslateEnabled = preferences[PreferencesKeys.IS_AUTO_TRANSLATE_ENABLED] ?: false,
                targetLanguageCode = preferences[PreferencesKeys.TARGET_LANGUAGE_CODE] ?: defaultLang,
                translateRooms = preferences[PreferencesKeys.TRANSLATE_ROOMS] ?: false,
                translateContacts = preferences[PreferencesKeys.TRANSLATE_CONTACTS] ?: false,
                translateOutgoing = preferences[PreferencesKeys.TRANSLATE_OUTGOING] ?: false,
                isTargetLanguageExplicit = explicit,
                outgoingLanguageCode = preferences[PreferencesKeys.OUTGOING_LANGUAGE_CODE]
            )
        }

    suspend fun updatePreferences(prefs: TranslationPreferences) {
        context.translationDataStore.edit { preferences ->
            preferences[PreferencesKeys.IS_AUTO_TRANSLATE_ENABLED] = prefs.isAutoTranslateEnabled
            preferences[PreferencesKeys.IS_TARGET_LANGUAGE_EXPLICIT] = prefs.isTargetLanguageExplicit
            if (prefs.isTargetLanguageExplicit) {
                preferences[PreferencesKeys.TARGET_LANGUAGE_CODE] = prefs.targetLanguageCode
            }
            val cleanOutgoing = prefs.outgoingLanguageCode?.trim()?.takeIf { it.isNotBlank() }
            if (cleanOutgoing != null) {
                preferences[PreferencesKeys.OUTGOING_LANGUAGE_CODE] = cleanOutgoing
            } else {
                preferences.remove(PreferencesKeys.OUTGOING_LANGUAGE_CODE)
            }
            preferences[PreferencesKeys.TRANSLATE_ROOMS] = prefs.translateRooms
            preferences[PreferencesKeys.TRANSLATE_CONTACTS] = prefs.translateContacts
            preferences[PreferencesKeys.TRANSLATE_OUTGOING] = prefs.translateOutgoing
        }
    }
}

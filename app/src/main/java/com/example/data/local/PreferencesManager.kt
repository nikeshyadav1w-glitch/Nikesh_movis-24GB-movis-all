package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore by preferencesDataStore(name = "vault_24gb_prefs")

class PreferencesManager(private val context: Context) {

    private val languageKey = stringPreferencesKey("preferred_language")
    private val qualityKey = stringPreferencesKey("preferred_quality")

    val languageFlow: Flow<AppLanguage> = context.vaultDataStore.data.map { prefs ->
        when (prefs[languageKey]) {
            AppLanguage.HINDI.code -> AppLanguage.HINDI
            else -> AppLanguage.ENGLISH
        }
    }

    val qualityFlow: Flow<String> = context.vaultDataStore.data.map { prefs ->
        prefs[qualityKey] ?: "1080p"
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.vaultDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setPreferredQuality(quality: String) {
        context.vaultDataStore.edit { prefs ->
            prefs[qualityKey] = quality
        }
    }
}

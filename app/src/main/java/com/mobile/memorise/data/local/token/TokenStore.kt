package com.mobile.memorise.data.local.token

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mobile.memorise.util.CryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_prefs")

@Singleton
class TokenStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager
) {
    companion object {
        private val KEY_TOKEN = stringPreferencesKey("jwt_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val KEY_LAST_DRAFT_DECK_ID = stringPreferencesKey("last_draft_deck_id")
    }

    // Mendapatkan token yang sudah dideskripsi
    val accessToken: Flow<String?> = context.dataStore.data.map { prefs ->
        val encrypted = prefs[KEY_TOKEN]
        if (encrypted.isNullOrBlank()) null else cryptoManager.decrypt(encrypted)
    }

    val refreshToken: Flow<String?> = context.dataStore.data.map { prefs ->
        val encrypted = prefs[KEY_REFRESH_TOKEN]
        if (encrypted.isNullOrBlank()) null else cryptoManager.decrypt(encrypted)
    }

    val lastDraftDeckId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_DRAFT_DECK_ID]
    }

    suspend fun saveToken(token: String) {
        val encrypted = cryptoManager.encrypt(token)
        context.dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = encrypted
        }
    }

    suspend fun saveRefreshToken(refreshToken: String) {
        val encrypted = cryptoManager.encrypt(refreshToken)
        context.dataStore.edit { prefs ->
            prefs[KEY_REFRESH_TOKEN] = encrypted
        }
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String) {
        val encryptedAccess = cryptoManager.encrypt(accessToken)
        val encryptedRefresh = cryptoManager.encrypt(refreshToken)
        context.dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = encryptedAccess
            prefs[KEY_REFRESH_TOKEN] = encryptedRefresh
        }
    }

    suspend fun saveLastDraftDeckId(deckId: String?) {
        context.dataStore.edit { prefs ->
            if (deckId != null) {
                prefs[KEY_LAST_DRAFT_DECK_ID] = deckId
            } else {
                prefs.remove(KEY_LAST_DRAFT_DECK_ID)
            }
        }
    }

    suspend fun clearToken() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_TOKEN)
            prefs.remove(KEY_REFRESH_TOKEN)
            prefs.remove(KEY_LAST_DRAFT_DECK_ID)
        }
    }
}
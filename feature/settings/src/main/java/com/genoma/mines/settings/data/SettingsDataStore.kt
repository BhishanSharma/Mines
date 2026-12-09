package com.genoma.mines.settings.data
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.stringPreferencesKey

private val Context.settingsDataStore by preferencesDataStore(
    name = "settings"
)

class SettingsDataStore(
    private val context: Context
) {

    private companion object {
        const val RATING_PROMPT_DISABLED = -1
        const val GAMES_BEFORE_RATING_REMINDER = 3
        val SOUND_ENABLED =
            booleanPreferencesKey("sound_enabled")

        val HAPTICS_ENABLED =
            booleanPreferencesKey("haptics_enabled")

        val DARK_THEME_ENABLED =
            booleanPreferencesKey("dark_theme_enabled")

        val SELECTED_AVATAR =
            stringPreferencesKey("selected_avatar")
    }

    val soundEnabled: Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[SOUND_ENABLED] ?: true
        }

    val hapticsEnabled: Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[HAPTICS_ENABLED] ?: true
        }


    // Null means "no preference saved yet" — the caller falls back to the
    // system's current dark/light setting in that case.
    val darkThemeEnabled: Flow<Boolean?> =
        context.settingsDataStore.data.map { preferences ->
            preferences[DARK_THEME_ENABLED]
        }

    val selectedAvatarId: Flow<String?> =
        context.settingsDataStore.data.map { preferences ->
            preferences[SELECTED_AVATAR]
        }

    fun ratingPromptDue(owner: String): Flow<Boolean> =
        context.settingsDataStore.data.map { it[ratingPromptKey(owner)] == 0 }

    suspend fun recordGameForRating(owner: String, hasPreviousGames: Boolean) {
        val key = ratingPromptKey(owner)
        context.settingsDataStore.edit { preferences ->
            val gamesUntilPrompt = preferences[key]
            when {
                gamesUntilPrompt == null -> {
                    preferences[key] = if (hasPreviousGames) RATING_PROMPT_DISABLED else 0
                }
                gamesUntilPrompt > 0 -> preferences[key] = gamesUntilPrompt - 1
            }
        }
    }

    suspend fun respondToRatingPrompt(owner: String, remindLater: Boolean) {
        val key = ratingPromptKey(owner)
        context.settingsDataStore.edit { preferences ->
            if (preferences[key] == 0) {
                preferences[key] = if (remindLater) GAMES_BEFORE_RATING_REMINDER else RATING_PROMPT_DISABLED
            }
        }
    }

    private fun ratingPromptKey(owner: String) = intPreferencesKey("rating_prompt_$owner")

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[SOUND_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[HAPTICS_ENABLED] = enabled
        }
    }


    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[DARK_THEME_ENABLED] = enabled
        }
    }


    suspend fun clearDarkThemePreference() {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(DARK_THEME_ENABLED)
        }
    }

    suspend fun setSelectedAvatarId(avatarId: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[SELECTED_AVATAR] = avatarId
        }
    }
}
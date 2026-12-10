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
        const val FIRST_RATING_REMINDER_GAMES = 3
        const val SECOND_RATING_REMINDER_GAMES = 5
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

    suspend fun recordGameForRating(owner: String) {
        val key = ratingPromptKey(owner)
        val reminders = ratingReminderCountKey(owner)
        context.settingsDataStore.edit { preferences ->
            val gamesUntilPrompt = preferences[key]
            when {
                gamesUntilPrompt == null -> preferences[key] = 0
                gamesUntilPrompt > 0 -> {
                    // A countdown from the previous schedule was already a first reminder.
                    if (preferences[reminders] == null) preferences[reminders] = 1
                    preferences[key] = gamesUntilPrompt - 1
                }
            }
        }
    }

    suspend fun respondToRatingPrompt(owner: String, remindLater: Boolean) {
        val key = ratingPromptKey(owner)
        val reminders = ratingReminderCountKey(owner)
        context.settingsDataStore.edit { preferences ->
            if (preferences[key] != 0) return@edit
            val reminderCount = preferences[reminders] ?: 0
            preferences[key] = when {
                !remindLater -> RATING_PROMPT_DISABLED
                reminderCount == 0 -> FIRST_RATING_REMINDER_GAMES
                reminderCount == 1 -> SECOND_RATING_REMINDER_GAMES
                else -> RATING_PROMPT_DISABLED
            }
            if (preferences[key] == RATING_PROMPT_DISABLED) {
                preferences.remove(reminders)
            } else {
                preferences[reminders] = reminderCount + 1
            }
        }
    }

    private fun ratingPromptKey(owner: String) = intPreferencesKey("rating_prompt_$owner")
    private fun ratingReminderCountKey(owner: String) = intPreferencesKey("rating_reminders_$owner")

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
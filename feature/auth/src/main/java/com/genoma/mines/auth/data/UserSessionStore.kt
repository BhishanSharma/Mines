package com.genoma.mines.auth.data
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.genoma.mines.auth.domain.UserProfile

private val Context.userSessionDataStore by preferencesDataStore(name = "user_session")

class UserSessionStore(private val context: Context) {

    private companion object {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_PHOTO = stringPreferencesKey("user_photo")

        // Which account still has guest progress waiting to be uploaded.
        // Deliberately survives clear() so a sign-out can't lose it.
        val MIGRATION_PENDING_UID = stringPreferencesKey("migration_pending_uid")
    }

    val userProfile: Flow<UserProfile?> = context.userSessionDataStore.data.map { prefs ->
        val id = prefs[USER_ID] ?: return@map null
        UserProfile(
            id = id,
            displayName = prefs[USER_NAME],
            email = prefs[USER_EMAIL],
            photoUrl = prefs[USER_PHOTO]
        )
    }

    suspend fun save(profile: UserProfile) {
        context.userSessionDataStore.edit { prefs ->
            prefs[USER_ID] = profile.id
            profile.displayName?.let { prefs[USER_NAME] = it }
            profile.email?.let { prefs[USER_EMAIL] = it }
            profile.photoUrl?.let { prefs[USER_PHOTO] = it }
        }
    }

    /** Remembers that [uid]'s guest progress must still be uploaded. */
    suspend fun markMigrationPending(uid: String) {
        context.userSessionDataStore.edit { it[MIGRATION_PENDING_UID] = uid }
    }

    /** The account whose guest progress is still waiting to upload, if any. */
    suspend fun migrationPendingUid(): String? =
        context.userSessionDataStore.data.first()[MIGRATION_PENDING_UID]

    suspend fun clearMigrationPending() {
        context.userSessionDataStore.edit { it.remove(MIGRATION_PENDING_UID) }
    }

    /** Signs the profile out. An unfinished guest-data upload is kept. */
    suspend fun clear() {
        context.userSessionDataStore.edit { prefs ->
            val pendingMigration = prefs[MIGRATION_PENDING_UID]
            prefs.clear()
            if (pendingMigration != null) prefs[MIGRATION_PENDING_UID] = pendingMigration
        }
    }
}
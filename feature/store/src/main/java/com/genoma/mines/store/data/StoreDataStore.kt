package com.genoma.mines.store.data
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.storeDataStore by preferencesDataStore(name = "store_inventory")

/** Persists owned store items and the currently equipped cosmetic selections, for guest sessions. */
class StoreDataStore(private val context: Context) : StoreRepository {

    companion object {
        private const val TRIAL_PREFIX = "trial_until_"
        private val OWNED_ITEMS = stringPreferencesKey("owned_item_ids")
        private val EQUIPPED_BOARD_THEME = stringPreferencesKey("equipped_board_theme")
        private val EQUIPPED_CELL_SKIN = stringPreferencesKey("equipped_cell_skin")
        private val EQUIPPED_AVATAR = stringPreferencesKey("equipped_avatar")
    }

    override val ownedItemIds: Flow<Set<String>> = context.storeDataStore.data.map { prefs ->
        prefs[OWNED_ITEMS]
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .toSet()
    }

    val trialEndsAtByItem: Flow<Map<String, Long>> = context.storeDataStore.data.map { prefs ->
        prefs.asMap().mapNotNull { (key, value) ->
            (value as? Long)?.takeIf { key.name.startsWith(TRIAL_PREFIX) }
                ?.let { key.name.removePrefix(TRIAL_PREFIX) to it }
        }.toMap()
    }

    suspend fun grantTrial(itemId: String, endsAtMillis: Long) {
        val key = androidx.datastore.preferences.core.longPreferencesKey(TRIAL_PREFIX + itemId)
        context.storeDataStore.edit { prefs ->
            prefs[key] = maxOf(prefs[key] ?: 0L, endsAtMillis)
        }
    }

    override val equippedBoardThemeId: Flow<String?> = context.storeDataStore.data.map { prefs ->
        prefs[EQUIPPED_BOARD_THEME]
    }

    override val equippedCellSkinId: Flow<String?> = context.storeDataStore.data.map { prefs ->
        prefs[EQUIPPED_CELL_SKIN]
    }

    override val equippedAvatarId: Flow<String?> = context.storeDataStore.data.map { prefs ->
        prefs[EQUIPPED_AVATAR]
    }

    override suspend fun equipAvatar(avatarId: String?) {
        context.storeDataStore.edit { prefs ->
            if (avatarId == null) prefs.remove(EQUIPPED_AVATAR)
            else prefs[EQUIPPED_AVATAR] = avatarId
        }
    }

    override suspend fun addOwnedItem(itemId: String) {
        context.storeDataStore.edit { prefs ->
            val owned = prefs[OWNED_ITEMS]
                .orEmpty()
                .split(',')
                .filter { it.isNotBlank() }
                .toMutableSet()
            owned.add(itemId)
            prefs[OWNED_ITEMS] = owned.joinToString(",")
        }
    }

    override suspend fun equipBoardTheme(itemId: String?) {
        context.storeDataStore.edit { prefs ->
            if (itemId == null) prefs.remove(EQUIPPED_BOARD_THEME)
            else prefs[EQUIPPED_BOARD_THEME] = itemId
        }
    }

    override suspend fun equipCellSkin(itemId: String) {
        context.storeDataStore.edit { prefs ->
            prefs[EQUIPPED_CELL_SKIN] = itemId
        }
    }

    override suspend fun unequipCellSkin() {
        context.storeDataStore.edit { prefs ->
            prefs.remove(EQUIPPED_CELL_SKIN)
        }
    }

    override suspend fun isOwned(itemId: String): Boolean =
        ownedItemIds.first().contains(itemId)

    /**
     * Clears everything stored locally. Called after a guest's owned
     * items/equipped selections have been folded into a Firestore account
     * on first sign-in, so this device's DataStore doesn't resurface stale
     * guest state if anything ever falls back to reading it.
     */
    suspend fun clear() {
        context.storeDataStore.edit { prefs ->
            prefs.remove(OWNED_ITEMS)
            prefs.remove(EQUIPPED_BOARD_THEME)
            prefs.remove(EQUIPPED_CELL_SKIN)
            prefs.remove(EQUIPPED_AVATAR)
        }
    }
}

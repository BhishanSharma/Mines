package com.genoma.mines.economy

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.genoma.mines.game.data.GameResult
import com.genoma.mines.game.domain.Difficulty
import com.genoma.mines.game.domain.GameResultType
import kotlinx.coroutines.flow.first

private val Context.pendingGameResultDataStore by preferencesDataStore(name = "pending_game_results")

/** A finished game waiting to be written to the player's account. */
data class PendingGameResult(
    /** Stable id (`game-<gameId>`): makes uploading it again harmless. */
    val id: String,
    val owner: String,
    val result: GameResult
)

/**
 * Durable queue of finished games that haven't reached Firestore yet.
 *
 * Firestore transactions need a connection, so a game finished offline used
 * to lose its history entry and stats while its coins were queued. Results
 * wait here until they upload; each has a stable id, so retrying never
 * counts a game twice.
 */
class PendingGameResultStore(private val context: Context) {

    private companion object {
        val PENDING = stringPreferencesKey("pending")
        const val SEP = '|'
        const val MAX_PENDING = 200
    }

    suspend fun all(): List<PendingGameResult> =
        decode(context.pendingGameResultDataStore.data.first()[PENDING])

    suspend fun add(item: PendingGameResult) {
        context.pendingGameResultDataStore.edit { prefs ->
            val current = decode(prefs[PENDING])
            if (current.any { it.id == item.id }) return@edit
            prefs[PENDING] = encode((current + item).takeLast(MAX_PENDING))
        }
    }

    suspend fun remove(id: String) {
        context.pendingGameResultDataStore.edit { prefs ->
            prefs[PENDING] = encode(decode(prefs[PENDING]).filterNot { it.id == id })
        }
    }

    suspend fun removeOwner(owner: String) {
        context.pendingGameResultDataStore.edit { prefs ->
            prefs[PENDING] = encode(decode(prefs[PENDING]).filterNot { it.owner == owner })
        }
    }

    private fun encode(items: List<PendingGameResult>): String =
        items.joinToString("\n") { item ->
            listOf(
                item.id,
                item.owner,
                item.result.difficulty.name,
                item.result.score,
                item.result.result.name,
                item.result.durationSeconds,
                item.result.createdAt
            ).joinToString(SEP.toString())
        }

    /** Corrupt lines are skipped rather than crashing the app. */
    private fun decode(raw: String?): List<PendingGameResult> {
        if (raw.isNullOrBlank()) return emptyList()

        return raw.lineSequence().mapNotNull { line ->
            runCatching {
                val f = line.split(SEP)
                if (f.size != 7) return@runCatching null

                PendingGameResult(
                    id = f[0],
                    owner = f[1],
                    result = GameResult(
                        difficulty = Difficulty.valueOf(f[2]),
                        score = f[3].toInt(),
                        result = GameResultType.valueOf(f[4]),
                        durationSeconds = f[5].toLong(),
                        createdAt = f[6].toLong()
                    )
                )
            }.getOrNull()
        }.toList()
    }
}

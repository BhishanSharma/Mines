package com.genoma.mines.game.data.remote
import com.genoma.mines.game.data.GameResult
import com.genoma.mines.game.data.local.GuestGame
import com.genoma.mines.game.domain.Difficulty
import com.genoma.mines.game.domain.GameResultType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.Date

class FirestoreGameRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)

    /**
     * Makes sure this user's Firestore document is fully set up, atomically.
     *
     * Runs as a transaction and only ever *adds missing fields* (merge), so
     * it can never overwrite stats, coins or gems that already exist - for
     * example when two devices sign in at once, or when an earlier write
     * created a partial document.
     *
     * @return `true` if the account was just set up now (it has never been
     * used with the app before), `false` if it was already set up.
     */
    suspend fun ensureUserDocument(
        uid: String,
        name: String?,
        email: String?,
        photoUrl: String?
    ): Boolean {
        val ref = userDoc(uid)

        return firestore.runTransaction { transaction ->
            val snapshot = transaction.get(ref)

            // "Set up" means the document carries its creation marker or
            // already has game stats. A bare document created by an earlier
            // merge-write does not count, so it still gets its profile fields.
            val alreadySetUp = snapshot.exists() &&
                    (snapshot.contains("createdAt") || snapshot.contains("totalGames"))
            if (alreadySetUp) {
                return@runTransaction false
            }

            val initial = hashMapOf<String, Any?>(
                "name" to name,
                "email" to email,
                "photoUrl" to photoUrl,
                "totalGames" to 0,
                "totalWins" to 0,
                "totalLosses" to 0,
                "totalScore" to 0,
                "easyGames" to 0,
                "easyWins" to 0,
                "easyScore" to 0,
                "mediumGames" to 0,
                "mediumWins" to 0,
                "mediumScore" to 0,
                "hardGames" to 0,
                "hardWins" to 0,
                "hardScore" to 0,
                "coins" to 0,
                "diamonds" to 0,
                "redeemTimestamps" to emptyList<Long>(),
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Never touch a field that already exists.
            val missing = initial.filterKeys { key -> !snapshot.contains(key) }
            transaction.set(ref, missing, SetOptions.merge())
            true
        }.await()
    }

    suspend fun saveGameResult(
        uid: String,
        gameResult: GameResult,
        createdAtOverride: Any = FieldValue.serverTimestamp(),
        // Pass a stable id for replayed games (guest migration) so a retry
        // can detect "already uploaded" and never double-count.
        gameIdOverride: String? = null
    ) {
        val gameId = gameIdOverride ?: firestore.collection("users")
            .document(uid)
            .collection("games")
            .document()
            .id

        val gameDocRef = userDoc(uid).collection("games").document(gameId)
        val userDocRef = userDoc(uid)

        val (gamesField, winsField, scoreField) = fieldNamesFor(gameResult.difficulty)
        val isWin = gameResult.result == GameResultType.WIN

        firestore.runTransaction { transaction ->
            // Read the current totals first — Firestore transactions
            // require all reads before any writes.
            val snapshot = transaction.get(userDocRef)

            if (gameIdOverride != null && transaction.get(gameDocRef).exists()) {
                // This replayed game was already uploaded by an earlier attempt.
                return@runTransaction Unit
            }

            val currentTotalScore = snapshot.getLong("totalScore") ?: 0L
            val currentDifficultyScore = snapshot.getLong(scoreField) ?: 0L

            // Score is floored at zero as it's written, rather than only
            // when displayed. Otherwise a losing streak leaves a negative
            // balance stored server-side, and the next win has to "pay
            // off" that debt before the total starts climbing again —
            // instead it should just start counting up from zero.
            val newTotalScore = (currentTotalScore + gameResult.score).coerceAtLeast(0L)
            val newDifficultyScore = (currentDifficultyScore + gameResult.score).coerceAtLeast(0L)

            val historyDoc = hashMapOf(
                "difficulty" to gameResult.difficulty.name,
                "score" to gameResult.score,
                "result" to gameResult.result.name,
                "duration" to gameResult.durationSeconds.coerceIn(0L, 86_400L),
                "createdAt" to createdAtOverride
            )
            transaction.set(gameDocRef, historyDoc)

            val updates = mutableMapOf<String, Any>(
                "totalGames" to FieldValue.increment(1),
                "totalScore" to newTotalScore,
                gamesField to FieldValue.increment(1),
                scoreField to newDifficultyScore
            )

            if (isWin) {
                updates["totalWins"] = FieldValue.increment(1)
                updates[winsField] = FieldValue.increment(1)
            } else {
                updates["totalLosses"] = FieldValue.increment(1)
            }

            transaction.set(userDocRef, updates, SetOptions.merge())
            Unit
        }.await()
    }

    suspend fun getStatistics(uid: String): UserStats {
        // Prefer fresh data, but fall back to the on-device copy when offline
        // so the profile and statistics screens still open.
        val snapshot = try {
            userDoc(uid).get(Source.SERVER).await()
        } catch (exception: Exception) {
            userDoc(uid).get(Source.CACHE).await()
        }
        return snapshot.toObject(UserStats::class.java) ?: UserStats()
    }

    suspend fun getGameHistory(uid: String, limit: Long = 100): List<GameHistoryEntry> {
        val snapshot = userDoc(uid)
            .collection("games")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit)
            .get()
            .await()

        return snapshot.documents.mapNotNull { it.toObject(GameHistoryEntry::class.java) }
    }

    /**
     * Permanently deletes everything stored for this user: their `games` and
     * `walletTransactions` subcollections, every feedback message they sent
     * (it contains their name and email), and finally the user document.
     *
     * The Firestore mobile SDKs have no recursive delete, so each collection
     * is fetched and removed in batches - a single batch is capped at 500
     * writes, so large histories are chunked.
     */
    suspend fun deleteAllUserData(uid: String) {
        val collections = listOf(
            userDoc(uid).collection("games"),
            userDoc(uid).collection("walletTransactions")
        )

        for (collection in collections) {
            deleteInBatches(collection.get(Source.SERVER).await().documents)
        }

        // Feedback is a top-level collection keyed by the sender's uid.
        val feedback = firestore.collection("feedback")
            .whereEqualTo("userId", uid)
            .get(Source.SERVER)
            .await()
        deleteInBatches(feedback.documents)

        userDoc(uid).delete().await()
    }

    private suspend fun deleteInBatches(
        documents: List<com.google.firebase.firestore.DocumentSnapshot>
    ) {
        documents.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc -> batch.delete(doc.reference) }
            batch.commit().await()
        }
    }

    /**
     * Uploads games that were played locally as a guest into this
     * (brand new) account, replaying them in the order they were played.
     *
     * Each game goes through the same [saveGameResult] path a live game
     * would — so totals and per-difficulty aggregates end up exactly as
     * if the games had been played while already signed in, with the
     * same zero-floor behaviour on a losing streak — except the history
     * entry keeps the guest game's original timestamp instead of getting
     * a fresh server timestamp, so game history still shows when it was
     * actually played.
     *
     * Safe to retry: each game has a stable id, so games that already
     * uploaded are skipped. Only run it for a brand-new account - merging
     * guest progress into an account that already has its own history
     * isn't handled here.
     */
    suspend fun migrateGuestGames(uid: String, guestGames: List<GuestGame>) {
        val now = System.currentTimeMillis()

        guestGames.sortedBy { it.createdAt }.forEach { game ->
            saveGameResult(
                uid = uid,
                gameResult = GameResult(
                    difficulty = game.difficulty,
                    score = game.score,
                    result = game.result,
                    durationSeconds = game.duration,
                    createdAt = game.createdAt
                ),
                // A device clock set ahead must not produce a future timestamp.
                createdAtOverride = Date(minOf(game.createdAt, now)),
                // Stable id: re-running this migration after a partial
                // failure skips games that already made it up.
                gameIdOverride = "guest-${game.id}-${game.createdAt}"
            )
        }
    }

    private fun fieldNamesFor(difficulty: Difficulty): Triple<String, String, String> {
        return when (difficulty) {
            Difficulty.EASY -> Triple("easyGames", "easyWins", "easyScore")
            Difficulty.MEDIUM -> Triple("mediumGames", "mediumWins", "mediumScore")
            Difficulty.HARD -> Triple("hardGames", "hardWins", "hardScore")
        }
    }
}
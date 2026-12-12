package com.genoma.mines.core.economy

enum class ConversionDirection {
    /** 500 Coins -> 1 Gem. */
    COINS_TO_GEMS,

    /** 1 Gem -> 500 Coins. */
    GEMS_TO_COINS
}

enum class ConversionRejection {
    CONVERSIONS_DISABLED,
    DAILY_LIMIT_REACHED,
    INSUFFICIENT_COINS,
    INSUFFICIENT_GEMS,
    INVALID_QUANTITY,
    BALANCE_LIMIT
}

sealed interface ConversionDecision {

    data class Approved(
        val coinsDelta: Int,
        val gemsDelta: Int,
        val usedTodayAfter: Int
    ) : ConversionDecision

    data class Rejected(val reason: ConversionRejection) : ConversionDecision
}

/**
 * Coins <-> Gems conversion rules (plan §1.2).
 *
 * - 500 Coins = 1 Gem in both directions.
 * - The daily allowance is shared across both directions.
 * - Only successful conversions consume an allowance slot.
 * - The allowance resets at midnight IST.
 */
object ConversionRules {

    const val COINS_PER_GEM = 500
    const val DEFAULT_DAILY_LIMIT = 3
    const val MAX_DAILY_LIMIT = 20

    /** Remote Config may lower or raise the limit within safe bounds; 0 disables conversions. */
    fun sanitizeLimit(limit: Int): Int = limit.coerceIn(0, MAX_DAILY_LIMIT)

    /**
     * Conversions already used on [todayIst].
     *
     * [storedDate]/[storedCount] are the current counter fields. When the
     * counter has never been written ([storedDate] == null), today's entries
     * from the previous rolling-window implementation ([legacyTimestamps])
     * are counted so an upgrade never hands out a fresh allowance.
     */
    fun usedToday(
        storedDate: String?,
        storedCount: Long?,
        legacyTimestamps: List<Long>,
        todayIst: String
    ): Int = when {
        storedDate == todayIst ->
            (storedCount ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        storedDate == null ->
            legacyTimestamps.count { IstCalendar.dateOf(it) == todayIst }

        else -> 0
    }

    fun decide(
        direction: ConversionDirection,
        coins: Long,
        gems: Long,
        usedToday: Int,
        dailyLimit: Int,
        gemUnits: Int = 1
    ): ConversionDecision {
        val limit = sanitizeLimit(dailyLimit)

        if (limit == 0) {
            return ConversionDecision.Rejected(ConversionRejection.CONVERSIONS_DISABLED)
        }

        if (gemUnits <= 0) {
            return ConversionDecision.Rejected(ConversionRejection.INVALID_QUANTITY)
        }
        val used = usedToday.coerceAtLeast(0)
        if (gemUnits > limit - used) {
            return ConversionDecision.Rejected(ConversionRejection.DAILY_LIMIT_REACHED)
        }

        val coinUnits = gemUnits * COINS_PER_GEM
        return when (direction) {
            ConversionDirection.COINS_TO_GEMS -> when {
                coins < coinUnits -> ConversionDecision.Rejected(ConversionRejection.INSUFFICIENT_COINS)
                gems > Int.MAX_VALUE.toLong() - gemUnits -> ConversionDecision.Rejected(ConversionRejection.BALANCE_LIMIT)
                else -> ConversionDecision.Approved(-coinUnits, gemUnits, used + gemUnits)
            }
            ConversionDirection.GEMS_TO_COINS -> when {
                gems < gemUnits -> ConversionDecision.Rejected(ConversionRejection.INSUFFICIENT_GEMS)
                coins > Int.MAX_VALUE.toLong() - coinUnits -> ConversionDecision.Rejected(ConversionRejection.BALANCE_LIMIT)
                else -> ConversionDecision.Approved(coinUnits, -gemUnits, used + gemUnits)
            }
        }
    }

    fun message(
        decision: ConversionDecision,
        direction: ConversionDirection,
        dailyLimit: Int,
        gemUnits: Int = 1
    ): String = when (decision) {
        is ConversionDecision.Approved -> {
            val gems = kotlin.math.abs(decision.gemsDelta)
            val coins = kotlin.math.abs(decision.coinsDelta)
            val gemLabel = if (gems == 1) "1 Gem" else "$gems Gems"
            if (direction == ConversionDirection.COINS_TO_GEMS) "Converted $coins Coins into $gemLabel."
            else "Converted $gemLabel into $coins Coins."
        }

        is ConversionDecision.Rejected -> when (decision.reason) {
            ConversionRejection.CONVERSIONS_DISABLED ->
                "Conversions are unavailable right now."

            ConversionRejection.DAILY_LIMIT_REACHED -> {
                val limit = sanitizeLimit(dailyLimit)
                val noun = if (limit == 1) "conversion" else "conversions"
                "This amount exceeds your remaining daily allowance of $limit $noun. The allowance resets at midnight IST."
            }

            ConversionRejection.INSUFFICIENT_COINS ->
                "You need ${COINS_PER_GEM.toLong() * gemUnits} Coins for this exchange."

            ConversionRejection.INSUFFICIENT_GEMS ->
                "You need $gemUnits Gems for this exchange."

            ConversionRejection.INVALID_QUANTITY -> "Enter a positive exchange amount."
            ConversionRejection.BALANCE_LIMIT -> "This exchange would exceed your wallet balance limit."
        }
    }
}

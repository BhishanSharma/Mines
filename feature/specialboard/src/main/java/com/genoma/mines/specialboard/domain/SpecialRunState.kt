package com.genoma.mines.specialboard.domain

enum class SpecialRunStatus {
    /** The board takes taps. */
    PLAYING,

    /** A mine just went off; taps wait until its Life is charged. */
    LOSING_LIFE,

    /** The last Life is gone: the board is frozen until the player gets one back. */
    OUT_OF_LIVES
}

/** One run on the Special Board. */
data class SpecialRunState(
    val board: EndlessBoardSnapshot = EndlessBoardSnapshot(),
    val status: SpecialRunStatus = SpecialRunStatus.PLAYING,
    /** Milestone Coins paid during this run. */
    val coinsEarned: Int = 0
) {
    val milestoneProgress: Int
        get() = SpecialBoardRules.progressToNextMilestone(board.safeCellsCleared)
}

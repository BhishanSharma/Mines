package com.genoma.mines.specialboard.domain

/** Tuning for the Special Board. */
object SpecialBoardRules {

    /** The view is always this many cells wide and tall, like the classic board. */
    const val BOARD_SIZE = 9

    /** Rows (or columns) in an edge band; clearing one moves the view this far. */
    const val BAND = 3

    /**
     * Share of cells that hold a mine. Classic Easy is about 12% and Medium
     * about 25%; an endless run sits in between so it stays playable for a
     * long time without being trivial.
     */
    const val MINE_DENSITY = 0.17

    /** Every this many safe cells cleared pays [MILESTONE_COINS]. */
    const val MILESTONE_CELLS = 50
    const val MILESTONE_COINS = 5

    /** Most moves one tap can trigger, so a run of cleared bands always ends. */
    const val MAX_SHIFTS_PER_MOVE = 6

    /** Milestones earned once [safeCells] safe cells are cleared. */
    fun milestonesReached(safeCells: Int): Int = safeCells.coerceAtLeast(0) / MILESTONE_CELLS

    /** Safe cells cleared towards the next milestone, 0 until [MILESTONE_CELLS] - 1. */
    fun progressToNextMilestone(safeCells: Int): Int = safeCells.coerceAtLeast(0) % MILESTONE_CELLS
}

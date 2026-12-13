package com.genoma.mines.specialboard.domain

import kotlin.random.Random

/** Which way the 9x9 view moves over the endless world. */
enum class BoardShift(val rowDelta: Int, val columnDelta: Int) {
    /** The top band was cleared: it leaves, and new rows join at the bottom. */
    DOWN(1, 0),

    /** The bottom band was cleared: it leaves, and new rows join at the top. */
    UP(-1, 0),

    /** The left band was cleared: it leaves, and new columns join on the right. */
    RIGHT(0, 1),

    /** The right band was cleared: it leaves, and new columns join on the left. */
    LEFT(0, -1);

    val opposite: BoardShift
        get() = when (this) {
            DOWN -> UP
            UP -> DOWN
            RIGHT -> LEFT
            LEFT -> RIGHT
        }
}

/**
 * The Special Board: a fixed 9x9 view onto an endless Minesweeper world.
 *
 * The player only ever sees 9x9 cells and cannot scroll. Clearing an edge
 * band (the top, bottom, left or right [SpecialBoardRules.BAND] rows or
 * columns: every safe cell in it revealed, flags optional) moves the view:
 * that band disappears and a fresh band of hidden cells joins on the
 * opposite side, so the board stays 9x9.
 *
 * Mines are never stored. Whether a world cell holds one is a pure function
 * of the seed and its coordinates, so the world is consistent: a number
 * counts all 8 neighbours, including those just outside the view, and never
 * changes when the view moves. The 3x3 area around the first reveal is
 * always mine-free.
 *
 * Cells that leave the view are forgotten: if the view ever comes back, they
 * are hidden again (same mines). Coins count each world cell once, so going
 * back and forth earns nothing extra.
 *
 * A mine does not end the run: it stays on the board as a detonated cell and
 * counts as a known mine for chording. Charging a Life is the caller's job.
 *
 * View cells are addressed by `index = row * size + column`, row 0 on top.
 * Not thread-safe: use it from one thread (the main thread in the app).
 */
class EndlessBoard internal constructor(
    private val seed: Long,
    private val mineDensity: Double,
    private val mineOverride: ((row: Int, column: Int) -> Boolean)?
) {
    constructor(
        seed: Long = Random.nextLong(),
        mineDensity: Double = SpecialBoardRules.MINE_DENSITY
    ) : this(seed, mineDensity, null)

    init {
        require(mineDensity in 0.0..0.5) { "mineDensity must be between 0 and 0.5" }
    }

    private enum class CellState { HIDDEN, FLAGGED, REVEALED, DETONATED }

    val size: Int = SpecialBoardRules.BOARD_SIZE
    private val cellCount = size * size
    private val band = SpecialBoardRules.BAND

    /** World coordinates of the view's top-left cell. */
    var originRow: Int = 0
        private set
    var originColumn: Int = 0
        private set

    private var states = Array(cellCount) { CellState.HIDDEN }

    /** Adjacent-mine count of each revealed view cell. */
    private var counts = IntArray(cellCount)

    /** World keys of the mine-free cells around the first reveal; null until then. */
    private var safeStart: Set<Long>? = null

    /** World keys of every safe cell revealed this run, counted once each. */
    private val cleared = HashSet<Long>()

    /** Times the view has moved. */
    var moves: Int = 0
        private set

    var minesHit: Int = 0
        private set

    val safeCellsCleared: Int
        get() = cleared.size

    /**
     * Reveals the view cell at [index]. On a revealed number this chords:
     * when the flags and detonated mines around it match the number, its
     * other hidden neighbours are opened. Opening stops at the first mine.
     *
     * Afterwards every cleared edge band moves the view (see [BoardShift]).
     */
    fun reveal(index: Int): RevealResult {
        if (index !in 0 until cellCount) return RevealResult.NONE

        val targets = when (states[index]) {
            CellState.HIDDEN -> listOf(index)
            CellState.REVEALED -> chordTargets(index)
            CellState.FLAGGED, CellState.DETONATED -> emptyList()
        }
        if (targets.isEmpty()) return RevealResult.NONE

        if (safeStart == null) {
            val row = worldRow(index)
            val column = worldColumn(index)
            safeStart = buildSet {
                for (dRow in -1..1) for (dColumn in -1..1) add(key(row + dRow, column + dColumn))
            }
        }

        val clearedBefore = cleared.size
        val hitMine = open(targets)
        val shifts = settle()

        return RevealResult(
            changed = true,
            newlyCleared = cleared.size - clearedBefore,
            hitMine = hitMine,
            shifts = shifts
        )
    }

    /** Places or removes a flag on a hidden view cell. Returns false when nothing changed. */
    fun toggleFlag(index: Int): Boolean {
        if (index !in 0 until cellCount) return false
        states[index] = when (states[index]) {
            CellState.HIDDEN -> CellState.FLAGGED
            CellState.FLAGGED -> CellState.HIDDEN
            else -> return false
        }
        return true
    }

    fun snapshot(): EndlessBoardSnapshot = EndlessBoardSnapshot(
        size = size,
        cells = List(cellCount) { index ->
            when (states[index]) {
                CellState.HIDDEN -> EndlessCell.Hidden
                CellState.FLAGGED -> EndlessCell.Flagged
                CellState.DETONATED -> EndlessCell.Detonated
                CellState.REVEALED -> EndlessCell.Revealed(counts[index])
            }
        },
        originRow = originRow,
        originColumn = originColumn,
        moves = moves,
        safeCellsCleared = cleared.size,
        minesHit = minesHit
    )

    /** Whether the view cell at [index] holds a mine. Nothing does before the first reveal. */
    internal fun isMineAt(index: Int): Boolean = isMine(worldRow(index), worldColumn(index))

    /** Whether the world cell holds a mine. Nothing does before the first reveal. */
    internal fun isMine(row: Int, column: Int): Boolean {
        val start = safeStart ?: return false
        if (key(row, column) in start) return false
        mineOverride?.let { return it(row, column) }
        return unitHash(key(row, column)) < mineDensity
    }

    private fun adjacentMines(row: Int, column: Int): Int {
        var count = 0
        for (dRow in -1..1) for (dColumn in -1..1) {
            if ((dRow != 0 || dColumn != 0) && isMine(row + dRow, column + dColumn)) count++
        }
        return count
    }

    private fun chordTargets(index: Int): List<Int> {
        val count = counts[index]
        if (count == 0) return emptyList()

        val around = viewNeighbours(index)
        val knownMines = around.count {
            states[it] == CellState.FLAGGED || states[it] == CellState.DETONATED
        }
        if (knownMines != count) return emptyList()

        return around.filter { states[it] == CellState.HIDDEN }
    }

    /** Opens [targets] in order; returns true if one was a mine (opening stops there). */
    private fun open(targets: List<Int>): Boolean {
        for (target in targets) {
            if (states[target] != CellState.HIDDEN) continue

            if (isMineAt(target)) {
                states[target] = CellState.DETONATED
                minesHit++
                return true
            }
            floodFrom(target)
        }
        return false
    }

    /**
     * Opens the safe view cell [start] and, through blank cells, everything
     * connected to it inside the view. Neighbours of a blank are safe.
     */
    private fun floodFrom(start: Int) {
        val queue = ArrayDeque<Int>()
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            if (states[index] != CellState.HIDDEN) continue

            val row = worldRow(index)
            val column = worldColumn(index)
            val count = adjacentMines(row, column)
            states[index] = CellState.REVEALED
            counts[index] = count
            cleared.add(key(row, column))

            if (count == 0) {
                viewNeighbours(index).filterTo(queue) { states[it] == CellState.HIDDEN }
            }
        }
    }

    /**
     * Moves the view once per cleared edge band, until none is left. A move
     * never undoes another made by the same tap, and the count is capped, so
     * this always ends.
     */
    private fun settle(): List<BoardShift> {
        val shifts = mutableListOf<BoardShift>()
        while (shifts.size < SpecialBoardRules.MAX_SHIFTS_PER_MOVE) {
            val next = BoardShift.entries.firstOrNull { shift ->
                shift.opposite !in shifts && isBandCleared(shift)
            } ?: break
            shift(next)
            shifts.add(next)
        }
        return shifts
    }

    /** Whether every safe cell of the band that [shift] would remove is revealed. */
    private fun isBandCleared(shift: BoardShift): Boolean {
        if (safeStart == null) return false
        val rows = when (shift) {
            BoardShift.DOWN -> 0 until band
            BoardShift.UP -> size - band until size
            else -> 0 until size
        }
        val columns = when (shift) {
            BoardShift.RIGHT -> 0 until band
            BoardShift.LEFT -> size - band until size
            else -> 0 until size
        }
        for (row in rows) for (column in columns) {
            val index = row * size + column
            if (states[index] != CellState.REVEALED && !isMineAt(index)) return false
        }
        return true
    }

    private fun shift(direction: BoardShift) {
        val dRow = direction.rowDelta * band
        val dColumn = direction.columnDelta * band
        val newStates = Array(cellCount) { CellState.HIDDEN }
        val newCounts = IntArray(cellCount)

        for (row in 0 until size) for (column in 0 until size) {
            val oldRow = row + dRow
            val oldColumn = column + dColumn
            if (oldRow in 0 until size && oldColumn in 0 until size) {
                val oldIndex = oldRow * size + oldColumn
                newStates[row * size + column] = states[oldIndex]
                newCounts[row * size + column] = counts[oldIndex]
            }
        }

        states = newStates
        counts = newCounts
        originRow += dRow
        originColumn += dColumn
        moves++

        // A revealed blank's neighbours are all safe: open the new ones, so a
        // blank never sits next to hidden cells.
        (0 until cellCount)
            .filter { states[it] == CellState.REVEALED && counts[it] == 0 }
            .forEach { blank ->
                viewNeighbours(blank)
                    .filter { states[it] == CellState.HIDDEN }
                    .forEach(::floodFrom)
            }
    }

    private fun viewNeighbours(index: Int): List<Int> {
        val row = index / size
        val column = index % size
        val result = ArrayList<Int>(8)
        for (dRow in -1..1) for (dColumn in -1..1) {
            if (dRow == 0 && dColumn == 0) continue
            val r = row + dRow
            val c = column + dColumn
            if (r in 0 until size && c in 0 until size) result.add(r * size + c)
        }
        return result
    }

    private fun worldRow(index: Int) = originRow + index / size
    private fun worldColumn(index: Int) = originColumn + index % size

    /** SplitMix64 of (seed, world cell), mapped to [0, 1). Same inputs, same answer. */
    private fun unitHash(cellKey: Long): Double {
        var z = seed + (cellKey + 1) * GOLDEN_GAMMA
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        z = z xor (z ushr 31)
        return (z ushr 11).toDouble() / TWO_POW_53
    }

    private companion object {
        const val GOLDEN_GAMMA = -7046029254386353131L // 0x9E3779B97F4A7C15
        const val MIX_1 = -4658895280553007687L // 0xBF58476D1CE4E5B9
        const val MIX_2 = -7723592293110705685L // 0x94D049BB133111EB
        const val TWO_POW_53 = 9007199254740992.0

        fun key(row: Int, column: Int): Long =
            (row.toLong() shl 32) or (column.toLong() and 0xFFFF_FFFFL)
    }
}

/** What one reveal did. */
data class RevealResult(
    /** False when the tap did nothing (flagged cell, unmatched chord...). */
    val changed: Boolean,
    /** Safe world cells revealed for the first time this run. */
    val newlyCleared: Int,
    /** True when the tap set off a mine. */
    val hitMine: Boolean,
    /** How the view moved afterwards, in order. */
    val shifts: List<BoardShift>
) {
    companion object {
        val NONE = RevealResult(changed = false, newlyCleared = 0, hitMine = false, shifts = emptyList())
    }
}

/** Immutable view of an [EndlessBoard] for the UI. */
data class EndlessBoardSnapshot(
    val size: Int = SpecialBoardRules.BOARD_SIZE,
    /** The 9x9 view, row by row. */
    val cells: List<EndlessCell> = List(size * size) { EndlessCell.Hidden },
    /** World coordinates of the top-left cell: change when the view moves. */
    val originRow: Int = 0,
    val originColumn: Int = 0,
    val moves: Int = 0,
    val safeCellsCleared: Int = 0,
    val minesHit: Int = 0
) {
    fun cellAt(index: Int): EndlessCell = cells.getOrElse(index) { EndlessCell.Hidden }
}

sealed interface EndlessCell {
    data object Hidden : EndlessCell
    data object Flagged : EndlessCell
    data object Detonated : EndlessCell
    data class Revealed(val adjacentMines: Int) : EndlessCell
}

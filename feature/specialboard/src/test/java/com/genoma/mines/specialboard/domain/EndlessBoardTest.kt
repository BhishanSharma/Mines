package com.genoma.mines.specialboard.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndlessBoardTest {

    private val size = SpecialBoardRules.BOARD_SIZE
    private val band = SpecialBoardRules.BAND

    private fun index(row: Int, column: Int) = row * size + column

    /** A board whose only mines are where [mine] says (world coordinates). */
    private fun boardWithMines(mine: (row: Int, column: Int) -> Boolean) =
        EndlessBoard(seed = 0L, mineDensity = 0.17, mineOverride = mine)

    /** Mines on the edge of the square rows/columns 2..6, minus any [gaps]. */
    private fun ring(vararg gaps: Pair<Int, Int>): (Int, Int) -> Boolean = { row, column ->
        row in 2..6 && column in 2..6 &&
                (row == 2 || row == 6 || column == 2 || column == 6) &&
                (row to column) !in gaps
    }

    /** A wall of mines along world row 3. */
    private val mineRowThree: (Int, Int) -> Boolean = { row, _ -> row == 3 }

    @Test
    fun firstRevealIsSafeAndOpensItsArea() {
        repeat(200) { seed ->
            val board = EndlessBoard(seed = seed.toLong())

            val result = board.reveal(index(4, 4))

            assertFalse(result.hitMine)
            // The start and its 8 neighbours are mine-free, so it's a blank and
            // at least those 9 cells open.
            assertTrue(result.newlyCleared >= 9)
        }
    }

    @Test
    fun nothingIsAMineBeforeTheFirstReveal() {
        val board = EndlessBoard(seed = 1L)
        assertTrue((-50..50).none { row -> (-50..50).any { column -> board.isMine(row, column) } })
    }

    @Test
    fun sameSeedAndStartGiveTheSameWorld() {
        val first = EndlessBoard(seed = 7L).apply { reveal(index(4, 4)) }
        val second = EndlessBoard(seed = 7L).apply { reveal(index(4, 4)) }

        for (row in -60..60) for (column in -60..60) {
            assertEquals(first.isMine(row, column), second.isMine(row, column))
        }
    }

    @Test
    fun mineDensityMatchesTheRule() {
        val board = EndlessBoard(seed = 99L).apply { reveal(index(4, 4)) }
        var mines = 0
        var cells = 0
        for (row in 20 until 220) for (column in -100 until 100) {
            cells++
            if (board.isMine(row, column)) mines++
        }

        assertEquals(SpecialBoardRules.MINE_DENSITY, mines.toDouble() / cells, 0.01)
    }

    @Test
    fun numbersCountNeighboursOutsideTheView() {
        repeat(50) { seed ->
            val board = EndlessBoard(seed = seed.toLong())
            board.reveal(index(4, 4))
            val snapshot = board.snapshot()

            snapshot.cells.forEachIndexed { index, cell ->
                if (cell is EndlessCell.Revealed) {
                    val row = snapshot.originRow + index / size
                    val column = snapshot.originColumn + index % size
                    var expected = 0
                    for (dRow in -1..1) for (dColumn in -1..1) {
                        if ((dRow != 0 || dColumn != 0) && board.isMine(row + dRow, column + dColumn)) expected++
                    }
                    assertFalse(board.isMine(row, column))
                    assertEquals(expected, cell.adjacentMines)
                }
            }
        }
    }

    @Test
    fun theFirstTapOnlyOpensWhatTheMinesAllow() {
        val board = boardWithMines(ring())

        val result = board.reveal(index(4, 4))

        // Only the 3x3 inside the ring opens, and no band is cleared.
        assertEquals(9, result.newlyCleared)
        assertTrue(result.shifts.isEmpty())
        assertEquals(EndlessCell.Revealed(5), board.snapshot().cellAt(index(3, 3)))
        assertEquals(EndlessCell.Revealed(3), board.snapshot().cellAt(index(3, 4)))
    }

    @Test
    fun aMineCostsOnceAndTheRunGoesOn() {
        val board = boardWithMines(mineRowThree)
        // Clears the top band, so the view moves down onto the mine row.
        board.reveal(index(1, 4))

        val hit = board.reveal(index(0, 4))

        assertTrue(hit.hitMine)
        assertEquals(1, board.minesHit)
        assertEquals(EndlessCell.Detonated, board.snapshot().cellAt(index(0, 4)))
        // Tapping the same mine again does nothing.
        assertEquals(RevealResult.NONE, board.reveal(index(0, 4)))

        // The board still takes taps after a mine.
        val next = board.reveal(index(1, 4))
        assertTrue(next.changed)
        assertFalse(next.hitMine)
    }

    @Test
    fun flagsBlockRevealsAndCannotGoOnRevealedCells() {
        val board = boardWithMines(ring())
        val flagged = index(8, 8)

        assertTrue(board.toggleFlag(flagged))
        assertEquals(RevealResult.NONE, board.reveal(flagged))
        assertTrue(board.toggleFlag(flagged))
        assertEquals(EndlessCell.Hidden, board.snapshot().cellAt(flagged))

        board.reveal(index(4, 4))
        assertFalse(board.toggleFlag(index(4, 4)))
    }

    @Test
    fun clearingTheTopBandMovesTheViewDown() {
        val board = boardWithMines(mineRowThree)

        // Rows 0-2 open (row 2 reads 3), clearing the top band.
        val result = board.reveal(index(1, 4))

        assertEquals(listOf(BoardShift.DOWN), result.shifts)
        val snapshot = board.snapshot()
        assertEquals(band, snapshot.originRow)
        assertEquals(0, snapshot.originColumn)
        assertEquals(1, snapshot.moves)
        // The cleared rows left; the view now starts at the mine row, all hidden.
        assertTrue(snapshot.cells.all { it == EndlessCell.Hidden })
        assertEquals(27, snapshot.safeCellsCleared)

        // Numbers stay true to the world: the row under the mines reads 3.
        board.reveal(index(1, 4))
        assertEquals(EndlessCell.Revealed(3), board.snapshot().cellAt(index(1, 4)))
    }

    @Test
    fun clearingTheLeftBandMovesTheViewRight() {
        val board = boardWithMines { _, column -> column == 3 }

        val result = board.reveal(index(4, 1))

        assertEquals(listOf(BoardShift.RIGHT), result.shifts)
        assertEquals(band, board.snapshot().originColumn)
        assertEquals(0, board.snapshot().originRow)
    }

    @Test
    fun clearingTheBottomOrRightBandMovesTheOtherWay() {
        val bottom = boardWithMines { row, _ -> row == 5 }
        assertEquals(listOf(BoardShift.UP), bottom.reveal(index(7, 4)).shifts)
        assertEquals(-band, bottom.snapshot().originRow)

        val right = boardWithMines { _, column -> column == 5 }
        assertEquals(listOf(BoardShift.LEFT), right.reveal(index(4, 7)).shifts)
        assertEquals(-band, right.snapshot().originColumn)
    }

    @Test
    fun aWrongFlagHoldsTheBandUntilItIsDug() {
        val board = boardWithMines(mineRowThree)
        board.toggleFlag(index(0, 0)) // a safe cell

        assertTrue(board.reveal(index(1, 4)).shifts.isEmpty())

        board.toggleFlag(index(0, 0))
        assertEquals(listOf(BoardShift.DOWN), board.reveal(index(0, 0)).shifts)
    }

    @Test
    fun minesInABandDoNotNeedFlags() {
        // Two extra mines inside the top band that nobody flags.
        val board = boardWithMines { row, column ->
            row == 3 || (row == 1 && (column == 0 || column == 8))
        }
        board.reveal(index(1, 4))
        // The corner cells are boxed in by numbers; dig them by hand.
        listOf(index(0, 0), index(2, 0), index(0, 8)).forEach { board.reveal(it) }
        assertEquals(0, board.snapshot().originRow)

        board.reveal(index(2, 8))

        assertEquals(band, board.snapshot().originRow)
    }

    @Test
    fun aClearedBoardKeepsMovingTheSameWayAndStops() {
        val board = EndlessBoard(seed = 1L, mineDensity = 0.0)

        val result = board.reveal(index(4, 4))

        assertEquals(SpecialBoardRules.MAX_SHIFTS_PER_MOVE, result.shifts.size)
        assertTrue(result.shifts.all { it == BoardShift.DOWN })
        assertEquals(band * SpecialBoardRules.MAX_SHIFTS_PER_MOVE, board.snapshot().originRow)
    }

    @Test
    fun coinsCountEachWorldCellOnce() {
        val board = boardWithMines(mineRowThree)
        board.reveal(index(1, 4))
        assertEquals(27, board.safeCellsCleared)

        board.reveal(index(4, 4))
        assertTrue(board.safeCellsCleared > 27)
    }

    @Test
    fun chordOpensTheRestWhenFlagsMatch() {
        // A gap in the ring at (2, 4): safe, but boxed in by numbers.
        val board = boardWithMines(ring(2 to 4))
        board.reveal(index(4, 4))
        assertEquals(EndlessCell.Revealed(2), board.snapshot().cellAt(index(3, 4)))
        assertEquals(EndlessCell.Hidden, board.snapshot().cellAt(index(2, 4)))

        board.toggleFlag(index(2, 3))
        board.toggleFlag(index(2, 5))
        val result = board.reveal(index(3, 4))

        assertTrue(result.changed)
        assertFalse(result.hitMine)
        assertEquals(EndlessCell.Revealed(2), board.snapshot().cellAt(index(2, 4)))
    }

    @Test
    fun chordWithAWrongFlagSetsOffTheMine() {
        val board = boardWithMines(ring(2 to 4))
        board.reveal(index(4, 4))

        board.toggleFlag(index(2, 3))
        board.toggleFlag(index(2, 4)) // wrong: this one is safe
        val result = board.reveal(index(3, 4))

        assertTrue(result.hitMine)
        assertEquals(EndlessCell.Detonated, board.snapshot().cellAt(index(2, 5)))
    }

    @Test
    fun aDetonatedMineCountsAsKnownForChording() {
        val board = boardWithMines(ring(2 to 4))
        board.reveal(index(4, 4))
        board.reveal(index(2, 3)) // sets off a mine
        board.toggleFlag(index(2, 5))

        val result = board.reveal(index(3, 4))

        assertFalse(result.hitMine)
        assertEquals(EndlessCell.Revealed(2), board.snapshot().cellAt(index(2, 4)))
    }

    @Test
    fun milestonesPayEveryFiftyCells() {
        assertEquals(0, SpecialBoardRules.milestonesReached(49))
        assertEquals(1, SpecialBoardRules.milestonesReached(50))
        assertEquals(3, SpecialBoardRules.milestonesReached(170))
        assertEquals(20, SpecialBoardRules.progressToNextMilestone(170))
        assertEquals(0, SpecialBoardRules.milestonesReached(-5))
    }
}

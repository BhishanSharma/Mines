package com.genoma.mines.specialboard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.genoma.mines.core.theme.BestTimeGold
import com.genoma.mines.core.theme.MinesTheme
import com.genoma.mines.core.theme.MinesThemeVariant
import com.genoma.mines.core.theme.boardNumberColor
import com.genoma.mines.core.ui.components.BoardExplodedMine
import com.genoma.mines.core.ui.components.BoardFlag
import com.genoma.mines.core.ui.components.ClassicAmbientBackdrop
import com.genoma.mines.core.ui.components.ClassicAmbientStyle
import com.genoma.mines.core.ui.components.SantaChristmasBackdrop
import com.genoma.mines.core.ui.components.rememberReduceMotion
import com.genoma.mines.game.ui.GameSceneBackground
import com.genoma.mines.specialboard.domain.EndlessBoard
import com.genoma.mines.specialboard.domain.EndlessBoardSnapshot
import com.genoma.mines.specialboard.domain.EndlessCell
import com.genoma.mines.specialboard.domain.SpecialBoardRules
import com.genoma.mines.specialboard.domain.SpecialRunState
import com.genoma.mines.specialboard.domain.SpecialRunStatus
import com.genoma.mines.store.domain.BoardThemeStyle
import com.genoma.mines.store.domain.CellSkinStyle
import com.genoma.mines.store.ui.CellSkinDecoration

/** Cell behind a detonated mine; fixed so the burst always reads. */
private val DetonatedCellRed = Color(0xFFE5484D)

private val CellGap = 3.dp

/** How long the board takes to slide when a cleared band moves it. */
private const val SLIDE_MILLIS = 380

/**
 * The Special Board: a fixed 9x9 view onto an endless world. Clearing an
 * edge band (3 rows or columns) slides it away and attaches fresh cells on
 * the opposite side.
 *
 * A mine costs one Life and the run goes on. With no Lives left the board
 * freezes behind [OutOfLivesPanel] until the player gets one back, then
 * [onContinue] resumes the same board.
 */
@Composable
fun SpecialBoardScreen(
    run: SpecialRunState,
    lives: Int,
    maxLives: Int,
    onCellTap: (index: Int) -> Unit,
    onCellLongPress: (index: Int) -> Unit,
    onLeave: () -> Unit,
    onGetLives: () -> Unit,
    onContinue: () -> Unit,
    onHowToPlay: () -> Unit = {},
    boardTheme: BoardThemeStyle? = null,
    cellSkinStyle: CellSkinStyle? = null,
    themeVariant: MinesThemeVariant = MinesThemeVariant.CLASSIC_TEAL
) {
    var isFlagMode by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }

    BackHandler { confirmLeave = true }

    if (confirmLeave) {
        LeaveRunDialog(
            coinsEarned = run.coinsEarned,
            onConfirm = {
                confirmLeave = false
                onLeave()
            },
            onDismiss = { confirmLeave = false }
        )
    }

    val playing = run.status == SpecialRunStatus.PLAYING

    Box(modifier = Modifier.fillMaxSize()) {
        GameSceneBackground(themeVariant = themeVariant, modifier = Modifier.fillMaxSize())

        when (themeVariant) {
            MinesThemeVariant.CLASSIC_TEAL -> ClassicAmbientBackdrop(
                style = ClassicAmbientStyle.FOCUS,
                modifier = Modifier.fillMaxSize()
            )

            MinesThemeVariant.SANTA_CHRISTMAS -> SantaChristmasBackdrop(modifier = Modifier.fillMaxSize())

            else -> Unit
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            SpecialTopBar(
                lives = lives,
                maxLives = maxLives,
                onBack = { confirmLeave = true },
                onHowToPlay = onHowToPlay
            )

            Spacer(modifier = Modifier.height(12.dp))

            SpecialStatusBar(
                moves = run.board.moves,
                cleared = run.board.safeCellsCleared,
                isFlagMode = isFlagMode,
                enabled = playing,
                onToggleFlagMode = { isFlagMode = !isFlagMode }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MilestoneProgress(
                progress = run.milestoneProgress,
                coinsEarned = run.coinsEarned
            )

            Spacer(modifier = Modifier.height(12.dp))

            // The board is square: cap its side at the space available, so
            // short phones shrink it instead of clipping it.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val boardSide = minOf(maxWidth, maxHeight)

                Box(modifier = Modifier.size(boardSide)) {
                    EndlessMineBoard(
                        board = run.board,
                        interactionEnabled = playing,
                        isFlagMode = isFlagMode && playing,
                        onCellTap = { index ->
                            // Flag mode flags hidden cells; a tap on a number
                            // still chords, so flag mode never blocks clearing.
                            val tapFlags = isFlagMode && run.board.cellAt(index) !is EndlessCell.Revealed
                            if (tapFlags) onCellLongPress(index) else onCellTap(index)
                        },
                        onCellLongPress = onCellLongPress,
                        boardTheme = boardTheme,
                        cellSkinStyle = cellSkinStyle,
                        modifier = Modifier.fillMaxSize()
                    )

                    OutOfLivesOverlay(
                        visible = run.status == SpecialRunStatus.OUT_OF_LIVES,
                        hasLives = lives > 0,
                        moves = run.board.moves,
                        cleared = run.board.safeCellsCleared,
                        onGetLives = onGetLives,
                        onContinue = onContinue,
                        onEndRun = { confirmLeave = true },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Clear any ${SpecialBoardRules.BAND} edge rows or columns to move on.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LeaveRunDialog(
    coinsEarned: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "End this run?") },
        text = {
            Text(
                text = if (coinsEarned > 0) {
                    "The board resets next time. The $coinsEarned Coins you earned stay in your wallet."
                } else {
                    "The board resets next time you play."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "End run", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Keep digging")
            }
        }
    )
}

@Composable
private fun SpecialTopBar(
    lives: Int,
    maxLives: Int,
    onBack: () -> Unit,
    onHowToPlay: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "End run and go home",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }

        Icon(
            imageVector = Icons.Filled.AllInclusive,
            contentDescription = null,
            tint = BestTimeGold,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = "Endless Board",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )

        LivesPill(lives = lives, maxLives = maxLives)

        IconButton(onClick = onHowToPlay) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = "How to play the Special Board",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LivesPill(lives: Int, maxLives: Int) {
    val empty = lives <= 0
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (empty) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$lives of $maxLives Lives"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (empty) Icons.Filled.HeartBroken else Icons.Filled.Favorite,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )

        Spacer(modifier = Modifier.width(6.dp))

        // Slides down when a Life is lost, up when one comes back.
        AnimatedContent(
            targetState = lives,
            transitionSpec = {
                if (targetState < initialState) {
                    (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
                } else {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                }
            },
            label = "lives"
        ) { value ->
            Text(
                text = "$value/$maxLives",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (empty) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun SpecialStatusBar(
    moves: Int,
    cleared: Int,
    isFlagMode: Boolean,
    enabled: Boolean,
    onToggleFlagMode: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusReadout(label = "MOVES", value = moves.toString())

        FlagModeSwitch(
            isFlagMode = isFlagMode,
            enabled = enabled,
            onToggle = onToggleFlagMode
        )

        StatusReadout(label = "CLEARED", value = cleared.toString())
    }
}

@Composable
private fun StatusReadout(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Dig / Flag switch, styled like the classic board's. */
@Composable
private fun FlagModeSwitch(
    isFlagMode: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface)
            .padding(3.dp)
            .selectableGroup()
    ) {
        TapModeSegment(
            label = "Dig",
            icon = Icons.Filled.TouchApp,
            selected = !isFlagMode,
            enabled = enabled,
            selectedContainer = MaterialTheme.colorScheme.primaryContainer,
            selectedContent = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = { if (isFlagMode) onToggle() }
        )

        TapModeSegment(
            label = "Flag",
            icon = Icons.Filled.Flag,
            selected = isFlagMode,
            enabled = enabled,
            selectedContainer = MaterialTheme.colorScheme.errorContainer,
            selectedContent = MaterialTheme.colorScheme.onErrorContainer,
            onClick = { if (!isFlagMode) onToggle() }
        )
    }
}

@Composable
private fun TapModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    selectedContainer: Color,
    selectedContent: Color,
    onClick: () -> Unit
) {
    val contentColor = (if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant)
        .copy(alpha = if (enabled) 1f else 0.4f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) selectedContainer else Color.Transparent)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}

/** Progress to the next Coin milestone, plus Coins earned this run. */
@Composable
private fun MilestoneProgress(
    progress: Int,
    coinsEarned: Int
) {
    val cellsLeft = SpecialBoardRules.MILESTONE_CELLS - progress

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$cellsLeft cells to the next " +
                        "${SpecialBoardRules.MILESTONE_COINS} Coins. $coinsEarned Coins earned this run."
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "+${SpecialBoardRules.MILESTONE_COINS} Coins in $cellsLeft cells",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {}
            )

            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = null,
                tint = BestTimeGold,
                modifier = Modifier.size(16.dp)
            )

            Spacer(modifier = Modifier.width(4.dp))

            AnimatedContent(
                targetState = coinsEarned,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                },
                label = "coinsEarned"
            ) { value ->
                Text(
                    text = "+$value",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress.toFloat() / SpecialBoardRules.MILESTONE_CELLS },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = BestTimeGold,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun EndlessMineBoard(
    board: EndlessBoardSnapshot,
    interactionEnabled: Boolean,
    isFlagMode: Boolean,
    onCellTap: (Int) -> Unit,
    onCellLongPress: (Int) -> Unit,
    boardTheme: BoardThemeStyle?,
    cellSkinStyle: CellSkinStyle?,
    modifier: Modifier = Modifier
) {
    val boardColor = boardTheme?.boardColor ?: MaterialTheme.colorScheme.surfaceVariant
    val borderColor by animateColorAsState(
        targetValue = if (isFlagMode) {
            MaterialTheme.colorScheme.error
        } else {
            boardTheme?.borderColor ?: MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "boardBorder"
    )

    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = boardColor),
        border = BorderStroke(if (isFlagMode) 2.dp else 1.dp, borderColor)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
        ) {
            // Distance from one cell to the next, for the slide below.
            val pitchPx = with(density) {
                ((maxWidth - CellGap * (board.size - 1)) / board.size + CellGap).toPx()
            }

            // When a cleared band moves the view, start the new grid where the
            // cells that stayed used to be and slide it home: the cleared band
            // is gone and the fresh cells glide in from the far edge.
            val origin = board.originRow to board.originColumn
            var shownOrigin by remember { mutableStateOf(origin) }
            val slide = remember(origin) {
                Animatable(
                    Offset(
                        x = (origin.second - shownOrigin.second) * pitchPx,
                        y = (origin.first - shownOrigin.first) * pitchPx
                    ),
                    Offset.VectorConverter
                )
            }
            LaunchedEffect(origin) {
                shownOrigin = origin
                if (reduceMotion) {
                    slide.snapTo(Offset.Zero)
                } else {
                    slide.animateTo(
                        Offset.Zero,
                        tween(durationMillis = SLIDE_MILLIS, easing = FastOutSlowInEasing)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = slide.value.x
                        translationY = slide.value.y
                    },
                verticalArrangement = Arrangement.spacedBy(CellGap)
            ) {
                repeat(board.size) { row ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(CellGap)
                    ) {
                        repeat(board.size) { column ->
                            val index = row * board.size + column
                            // Keyed by world cell, so a cell that stays on the
                            // board keeps its state when the view moves.
                            key(board.originRow + row, board.originColumn + column) {
                                EndlessMineCell(
                                    state = board.cellAt(index),
                                    row = row + 1,
                                    column = column + 1,
                                    tapActionLabel = if (isFlagMode) "Toggle flag" else "Reveal",
                                    enabled = interactionEnabled,
                                    onTap = { onCellTap(index) },
                                    onLongPress = { onCellLongPress(index) },
                                    boardTheme = boardTheme,
                                    cellSkinStyle = cellSkinStyle,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EndlessMineCell(
    state: EndlessCell,
    row: Int,
    column: Int,
    tapActionLabel: String,
    enabled: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    boardTheme: BoardThemeStyle?,
    cellSkinStyle: CellSkinStyle?,
    modifier: Modifier = Modifier
) {
    val looksHidden = state == EndlessCell.Hidden || state == EndlessCell.Flagged
    val revealedColor = cellSkinStyle?.revealedColor
        ?: boardTheme?.revealedCellColor
        ?: MaterialTheme.colorScheme.surface
    val targetColor = when {
        state == EndlessCell.Detonated -> DetonatedCellRed
        looksHidden -> cellSkinStyle?.hiddenColor
            ?: boardTheme?.hiddenCellColor
            ?: MaterialTheme.colorScheme.primaryContainer

        else -> revealedColor
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 180),
        label = "cellBackground"
    )
    val onDarkCell = targetColor.luminance() < 0.5f
    val frost = cellSkinStyle == CellSkinStyle.FROST
    val borderColor = when {
        frost -> Color.White.copy(alpha = 0.65f)
        looksHidden -> (boardTheme?.borderColor ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(
                width = if (frost) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(6.dp)
            )
            .combinedClickable(
                enabled = enabled && state != EndlessCell.Detonated,
                onClickLabel = tapActionLabel,
                onClick = onTap,
                onLongClickLabel = "Toggle flag",
                onLongClick = onLongPress
            )
            .semantics {
                contentDescription = "Row $row, column $column, ${describe(state)}"
            },
        contentAlignment = Alignment.Center
    ) {
        if (state == EndlessCell.Hidden && cellSkinStyle?.hiddenColor != null) {
            CellSkinDecoration(style = cellSkinStyle, modifier = Modifier.fillMaxSize())
        }

        when (state) {
            EndlessCell.Flagged -> BoardFlag(
                onDarkCell = onDarkCell,
                modifier = Modifier.size(maxWidth * 0.76f)
            )

            EndlessCell.Detonated -> BoardExplodedMine(modifier = Modifier.size(maxWidth))

            is EndlessCell.Revealed -> if (state.adjacentMines > 0) {
                val fontSize = with(LocalDensity.current) { (maxWidth * 0.55f).toSp() }
                Text(
                    text = state.adjacentMines.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = boardNumberColor(
                        count = state.adjacentMines,
                        onLightCell = targetColor.luminance() > 0.5f
                    ),
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }

            EndlessCell.Hidden -> Unit
        }
    }
}

private fun describe(state: EndlessCell): String = when (state) {
    EndlessCell.Hidden -> "hidden"
    EndlessCell.Flagged -> "flagged"
    EndlessCell.Detonated -> "mine, exploded"
    is EndlessCell.Revealed -> when (state.adjacentMines) {
        0 -> "empty"
        1 -> "1 adjacent mine"
        else -> "${state.adjacentMines} adjacent mines"
    }
}

@Composable
private fun OutOfLivesOverlay(
    visible: Boolean,
    hasLives: Boolean,
    moves: Int,
    cleared: Int,
    onGetLives: () -> Unit,
    onContinue: () -> Unit,
    onEndRun: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        OutOfLivesPanel(
            hasLives = hasLives,
            moves = moves,
            cleared = cleared,
            onGetLives = onGetLives,
            onContinue = onContinue,
            onEndRun = onEndRun
        )
    }
}

@Composable
private fun OutOfLivesPanel(
    hasLives: Boolean,
    moves: Int,
    cleared: Int,
    onGetLives: () -> Unit,
    onContinue: () -> Unit,
    onEndRun: () -> Unit
) {
    Card(
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 360.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (hasLives) Icons.Filled.Favorite else Icons.Filled.HeartBroken,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(40.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (hasLives) "You're back in!" else "Out of Lives",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (hasLives) {
                    "Your board is right where you left it."
                } else {
                    "$moves moves · $cleared cells cleared.\nGet a Life to keep going on this board."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = if (hasLives) onContinue else onGetLives,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (hasLives) Icons.Filled.AllInclusive else Icons.Filled.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = if (hasLives) "Continue" else "Get Lives")
            }

            TextButton(onClick = onEndRun) {
                Text(text = "End run")
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun SpecialBoardScreenPreview() {
    val board = EndlessBoard(seed = 4L).apply { reveal(4 * SpecialBoardRules.BOARD_SIZE + 4) }
    MinesTheme {
        SpecialBoardScreen(
            run = SpecialRunState(board = board.snapshot(), coinsEarned = 10),
            lives = 3,
            maxLives = 5,
            onCellTap = {},
            onCellLongPress = {},
            onLeave = {},
            onGetLives = {},
            onContinue = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun SpecialBoardOutOfLivesPreview() {
    val board = EndlessBoard(seed = 4L).apply { reveal(4 * SpecialBoardRules.BOARD_SIZE + 4) }
    MinesTheme {
        SpecialBoardScreen(
            run = SpecialRunState(board = board.snapshot(), status = SpecialRunStatus.OUT_OF_LIVES),
            lives = 0,
            maxLives = 5,
            onCellTap = {},
            onCellLongPress = {},
            onLeave = {},
            onGetLives = {},
            onContinue = {}
        )
    }
}

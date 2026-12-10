package com.genoma.mines.life.ui
import androidx.compose.ui.semantics.Role
import com.genoma.mines.core.theme.HeartRed
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genoma.mines.core.theme.MinesTheme
import com.genoma.mines.life.domain.LifeCalculator
import com.genoma.mines.life.domain.LifeRules
import com.genoma.mines.life.domain.LifeSnapshot
import com.genoma.mines.life.domain.LifeStatus
import kotlinx.coroutines.delay


/**
 * Live hearts for [snapshot], re-evaluated every second so a regenerated
 * heart and the countdown to the next one appear without any new data.
 */
@Composable
fun rememberLifeStatus(
    snapshot: LifeSnapshot,
    intervalMillis: Long = LifeRules.REGEN_INTERVAL_MILLIS
): LifeStatus {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }

    return LifeCalculator.status(snapshot, nowMillis, intervalMillis)
}

/** "mm:ss" (or "h:mm:ss") until [targetMillis]; never negative. */
fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val totalSeconds = ((targetMillis - nowMillis).coerceAtLeast(0) + 999) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

@Composable
fun HeartRow(
    hearts: Int,
    maxHearts: Int,
    modifier: Modifier = Modifier,
    heartSize: Dp = 16.dp,
    nextHeartAtMillis: Long? = null,
    regenIntervalMillis: Long = LifeRules.REGEN_INTERVAL_MILLIS
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(maxHearts) { index ->
            if (index == hearts && nextHeartAtMillis != null) {
                RegeneratingHeart(nextHeartAtMillis, regenIntervalMillis, heartSize)
                return@repeat
            }
            val filled = index < hearts

            Icon(
                imageVector = if (filled) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = if (filled) HeartRed else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(heartSize)
            )
        }
    }
}

@Composable
private fun RegeneratingHeart(readyAtMillis: Long, intervalMillis: Long, heartSize: Dp) {
    val nowMillis = remember(readyAtMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(readyAtMillis) {
        while (nowMillis.longValue < readyAtMillis) {
            withFrameNanos { nowMillis.longValue = System.currentTimeMillis() }
        }
    }

    Box(modifier = Modifier.size(heartSize)) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = HeartRed,
            modifier = Modifier.matchParentSize().drawWithContent {
                val remainingMillis = (readyAtMillis - nowMillis.longValue).coerceIn(0L, intervalMillis)
                val fill = 1f - remainingMillis.toFloat() / intervalMillis
                if (fill == 0f) return@drawWithContent

                // Favorite has padding inside its vector viewport.
                val level = size.height * (0.885f - 0.76f * fill)
                val amplitude = size.height * 0.055f
                val liquid = Path().apply {
                    moveTo(0f, level)
                    cubicTo(
                        size.width * 0.28f, level - amplitude,
                        size.width * 0.68f, level + amplitude,
                        size.width, level
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                clipPath(liquid) { this@drawWithContent.drawContent() }
            }
        )
        Icon(
            imageVector = Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.matchParentSize()
        )
    }
}

/** Compact hearts pill for the top of the home screen. */
@Composable
fun HeartsIndicator(
    status: LifeStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "${status.hearts} of ${status.maxHearts} hearts"
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeartRow(
            hearts = status.hearts,
            maxHearts = status.maxHearts,
            nextHeartAtMillis = status.nextHeartAtMillis,
            regenIntervalMillis = status.regenIntervalMillis
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HeartsIndicatorPreview() {
    MinesTheme {
        HeartsIndicator(
            status = LifeStatus(
                hearts = 3,
                maxHearts = 5,
                nextHeartAtMillis = System.currentTimeMillis() + 5 * 60_000L
            ),
            onClick = {}
        )
    }
}

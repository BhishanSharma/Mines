package com.genoma.mines.presentation.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.genoma.mines.R
import kotlinx.coroutines.delay

// Bounds in the supplied square logo artwork, expressed as fractions of its size.
private val dotBounds = listOf(
    Rect(0.422f, 0.445f, 0.463f, 0.480f), // Top
    Rect(0.449f, 0.474f, 0.491f, 0.512f), // Right
    Rect(0.415f, 0.503f, 0.456f, 0.541f), // Bottom
    Rect(0.387f, 0.475f, 0.430f, 0.513f)  // Left
)

@Composable
internal fun StartupLoadingScreen(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    val logo = painterResource(R.drawable.company_startup_logo)
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 880, easing = LinearEasing))
        delay(150)
        finish()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White, contentColor = Color(0xFF191B29)) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-44).dp)
            ) {
                Canvas(Modifier.size(260.dp)) {
                    val phase = progress.value
                    val strokeProgress = (phase / 0.69f).coerceIn(0f, 1f)
                    val halfWidth = size.width * (0.022f + 0.78f * strokeProgress)
                    val center = size.width * 0.5f
                    val slant = size.width * 0.22f
                    val reveal = Path().apply {
                        moveTo(center - halfWidth + slant, 0f)
                        lineTo(center + halfWidth + slant, 0f)
                        lineTo(center + halfWidth - slant, size.height)
                        lineTo(center - halfWidth - slant, size.height)
                        close()
                    }
                    clipRect(
                        left = size.width * 0.387f,
                        top = size.height * 0.445f,
                        right = size.width * 0.491f,
                        bottom = size.height * 0.541f,
                        clipOp = ClipOp.Difference
                    ) {
                        clipPath(reveal) {
                            with(logo) { draw(size = size) }
                        }
                    }

                    dotBounds.forEachIndexed { index, bounds ->
                        val alpha = ((phase - 0.70f - index * 0.045f) / 0.14f).coerceIn(0f, 1f)
                        if (alpha > 0f) {
                            clipRect(
                                left = size.width * bounds.left,
                                top = size.height * bounds.top,
                                right = size.width * bounds.right,
                                bottom = size.height * bounds.bottom
                            ) {
                                with(logo) { draw(size = size, alpha = alpha) }
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.startup_company_name),
                    modifier = Modifier.graphicsLayer {
                        alpha = ((progress.value - 0.68f) / 0.26f).coerceIn(0f, 1f)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

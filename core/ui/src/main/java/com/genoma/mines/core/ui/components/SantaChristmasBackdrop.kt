package com.genoma.mines.core.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale

@Composable
fun SantaChristmasBackdrop(
    modifier: Modifier = Modifier,
    animateLights: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val glow = if (animateLights && !rememberReduceMotion()) {
        rememberInfiniteTransition(label = "Christmas lights").animateFloat(
            initialValue = 0.55f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
            label = "Light intensity"
        )
    } else {
        null
    }

    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(colors.primaryContainer, colors.background, colors.background)))
        val wire = Path().apply {
            moveTo(0f, size.height * 0.025f)
            quadraticTo(size.width * 0.5f, size.height * 0.13f, size.width, size.height * 0.025f)
        }
        drawPath(wire, colors.outline.copy(alpha = 0.48f), style = Stroke(1.5f))
        repeat(9) { index ->
            val t = (index + 1) / 10f
            val center = Offset(size.width * t, size.height * (0.025f + 0.21f * t * (1f - t)))
            val radius = size.minDimension * 0.012f
            val light = if (index % 2 == 0) Color(0xFFFFF2DE) else Color(0xFFFF7382)
            val intensity = glow?.value ?: 0.72f
            drawCircle(light.copy(alpha = intensity * 0.24f), radius * 2.2f, center)
            drawCircle(light.copy(alpha = intensity), radius, center)
        }

        val ribbonColor = colors.primary.copy(alpha = 0.09f)
        drawCircle(ribbonColor, size.width * 0.36f, Offset(0f, size.height))
        drawCircle(ribbonColor, size.width * 0.26f, Offset(size.width, size.height * 0.92f))
    }
}

@Composable
fun SantaChristmasArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 240f
        scale(unit, unit, pivot = Offset.Zero) {
            val red = Color(0xFFBD243B)
            val darkRed = Color(0xFF7C192C)
            val cream = Color(0xFFFFF6EB)
            val trim = Color(0xFFECCFC2)
            val skin = Color(0xFFFFC5AA)

            drawCircle(Color(0xFFEAB8B7), 88f, Offset(120f, 119f))
            drawCircle(Color(0xFFFFE8DF), 81f, Offset(120f, 116f))

            drawCircle(skin, 10f, Offset(80f, 110f))
            drawCircle(skin, 10f, Offset(160f, 110f))
            drawRoundRect(skin, Offset(82f, 76f), Size(76f, 78f), CornerRadius(34f))
            drawPath(Path().apply {
                moveTo(74f, 112f)
                cubicTo(81f, 152f, 82f, 173f, 120f, 181f)
                cubicTo(158f, 173f, 159f, 152f, 166f, 112f)
                quadraticTo(120f, 145f, 74f, 112f)
                close()
            }, cream)

            drawCircle(darkRed, 3f, Offset(104f, 107f))
            drawCircle(darkRed, 3f, Offset(136f, 107f))
            drawCircle(Color(0xFFE78078), 7f, Offset(120f, 119f))
            drawOval(trim, Offset(94f, 125f), Size(52f, 14f))
            drawOval(cream, Offset(94f, 122f), Size(52f, 14f))

            drawPath(Path().apply {
                moveTo(73f, 89f)
                cubicTo(81f, 54f, 108f, 29f, 143f, 36f)
                cubicTo(166f, 40f, 181f, 52f, 184f, 75f)
                quadraticTo(166f, 64f, 148f, 67f)
                lineTo(166f, 92f)
                close()
            }, red)
            drawRoundRect(trim, Offset(71f, 83f), Size(98f, 19f), CornerRadius(10f))
            drawRoundRect(cream, Offset(71f, 80f), Size(98f, 19f), CornerRadius(10f))
            drawCircle(cream, 11f, Offset(184f, 76f))

            drawGift(Offset(45f, 161f), 34f, darkRed, cream)
            drawGift(Offset(165f, 167f), 30f, cream, red)
        }
    }
}

private fun DrawScope.drawGift(origin: Offset, width: Float, box: Color, ribbon: Color) {
    drawRoundRect(box, origin, Size(width, width * 0.74f), CornerRadius(4f))
    drawRect(ribbon, origin + Offset(width * 0.42f, 0f), Size(width * 0.16f, width * 0.74f))
    drawRect(ribbon, origin + Offset(0f, width * 0.27f), Size(width, width * 0.14f))
}

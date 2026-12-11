package com.genoma.mines.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SantaChristmasBackdrop(
    modifier: Modifier = Modifier,
    animateLights: Boolean = false,
    showSleigh: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val scene = rememberChristmasPhase(animateLights || showSleigh, if (showSleigh) 11_000 else 18_000)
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
            val intensity = (0.76f + 0.19f * sin((scene?.value ?: 0.25f) * 8f * PI + index)).toFloat()
            drawCircle(light.copy(alpha = intensity * 0.24f), radius * 2.2f, center)
            drawCircle(light.copy(alpha = intensity), radius, center)
        }

        val ribbonColor = colors.primary.copy(alpha = 0.09f)
        drawCircle(ribbonColor, size.width * 0.36f, Offset(0f, size.height))
        drawCircle(ribbonColor, size.width * 0.26f, Offset(size.width, size.height * 0.92f))
        val phase = scene?.value ?: 0.42f
        if (animateLights) drawSnow(phase, colors.primary)
        if (showSleigh) drawChristmasFlight(phase, moving = scene != null)
    }
}


private val evergreen = Color(0xFF176447)
private val pine = Color(0xFF25805B)
private val gold = Color(0xFFFFCC65)
private val cranberry = Color(0xFFBD243B)
private val cream = Color(0xFFFFF6EB)
private val deerBrown = Color(0xFF8E4C35)

@Composable
fun SantaChristmasArtwork(modifier: Modifier = Modifier) {
    val light = rememberChristmasPhase(true, 2400)
    Canvas(modifier) {
        val unit = size.minDimension / 240f
        scale(unit, unit, pivot = Offset.Zero) {
            drawCircle(Color(0xFFFFE6DF), 100f, Offset(120f, 120f))
            drawOval(Color(0xFFE9C0B8), Offset(34f, 188f), Size(172f, 21f))
            drawRoundRect(deerBrown, Offset(109f, 151f), Size(22f, 47f), CornerRadius(4f))
            repeat(3) { tier ->
                val top = 34f + tier * 36f
                val spread = 39f + tier * 15f
                drawPath(Path().apply {
                    moveTo(120f, top)
                    quadraticTo(124f - spread / 2f, top + 44f, 120f - spread, top + 61f)
                    quadraticTo(120f, top + 72f, 120f + spread, top + 61f)
                    quadraticTo(116f + spread / 2f, top + 44f, 120f, top)
                    close()
                }, if (tier == 1) pine else evergreen)
                drawPath(Path().apply {
                    moveTo(118f - spread * 0.57f, top + 48f)
                    quadraticTo(116f, top + 64f, 121f + spread * 0.57f, top + 48f)
                }, gold, style = Stroke(2f))
                repeat(5) { bulb ->
                    val at = Offset(120f + (bulb - 2) * spread * 0.27f, top + 49f + (2 - abs(bulb - 2)) * 3f)
                    val twinkle = (0.75f + 0.25f * sin(((light?.value ?: 0f) * 2f * PI + bulb + tier))).toFloat()
                    val bulbColor = if ((bulb + tier) % 2 == 0) gold else Color(0xFFFF7485)
                    drawCircle(bulbColor.copy(alpha = twinkle * 0.32f), 7f, at)
                    drawCircle(bulbColor.copy(alpha = twinkle), 3.3f, at)
                }
            }
            drawPath(Path().apply {
                repeat(10) { point ->
                    val angle = point * PI / 5 - PI / 2
                    val radius = if (point % 2 == 0) 13f else 6f
                    val x = 120f + cos(angle).toFloat() * radius
                    val y = 34f + sin(angle).toFloat() * radius
                    if (point == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }, gold)
            drawGift(Offset(46f, 172f), 37f, cranberry, cream)
            drawGift(Offset(77f, 189f), 24f, gold, cranberry)
            drawGift(Offset(154f, 177f), 38f, cranberry, gold)
        }
    }
}

@Composable
private fun rememberChristmasPhase(animated: Boolean, duration: Int): State<Float>? {
    if (!animated || rememberReduceMotion()) return null
    return rememberInfiniteTransition(label = "Christmas scene").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing)),
        label = "Scene progress"
    )
}

private fun DrawScope.drawSnow(phase: Float, snow: Color) {
    repeat(38) { index ->
        val depth = (index % 3 + 1) / 3f
        val travel = (phase * (index % 3 + 1) + (index * 29 % 97) / 97f) % 1f
        val drift = sin(travel * 6.28f + index) * 0.023f * depth
        val center = Offset(size.width * ((index * 41 % 101) / 101f + drift), size.height * travel)
        val radius = size.minDimension * (0.0025f + depth * 0.005f)
        if (index % 4 == 0) {
            repeat(3) { arm ->
                val angle = arm * PI / 3
                val ray = Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
                drawLine(snow.copy(alpha = 0.48f), center - ray, center + ray, radius * 0.23f)
            }
        } else {
            drawCircle(snow.copy(alpha = 0.22f + depth * 0.28f), radius, center)
        }
    }
}

private fun DrawScope.drawChristmasFlight(phase: Float, moving: Boolean) {
    val unit = size.minDimension / 410f
    val skyY = size.height * 0.19f
    val travel = size.width + 300f * unit
    val x = if (moving) phase * travel - 282f * unit else size.width * 0.08f
    val y = skyY + sin(phase * 2f * PI).toFloat() * 9f * unit
    if (moving) {
        repeat(7) { index ->
            val releasedAt = 0.37f + index * 0.054f
            val fall = (phase - releasedAt) / 0.19f
            if (fall in 0f..1f) {
                val drift = if (index % 2 == 0) -1f else 1f
                val giftX = releasedAt * travel - 240f * unit + drift * fall * 75f * unit
                val giftY = skyY + (34f + fall * (85f + index * 13f)) * unit
                translate(giftX, giftY) {
                    scale(unit, unit, pivot = Offset.Zero) {
                        rotate(fall * 120f * drift, pivot = Offset.Zero) {
                            drawGift(Offset.Zero, 14f + index % 3 * 3f, cranberry, gold)
                        }
                    }
                }
            }
        }
    }
    translate(x, y) {
        scale(unit, unit, pivot = Offset.Zero) {
            drawPath(Path().apply {
                moveTo(8f, 24f)
                lineTo(76f, 24f)
                quadraticTo(91f, 24f, 94f, 10f)
            }, gold, style = Stroke(3f, cap = StrokeCap.Round))
            drawGift(Offset(8f, -15f), 24f, evergreen, gold)
            drawRoundRect(cranberry, Offset(42f, -18f), Size(25f, 30f), CornerRadius(8f))
            drawCircle(Color(0xFFFFC5AA), 8f, Offset(59f, -23f))
            drawOval(cream, Offset(56f, -24f), Size(13f, 15f))
            drawPath(Path().apply {
                moveTo(49f, -28f)
                lineTo(55f, -43f)
                lineTo(68f, -31f)
                close()
            }, cranberry)
            drawRoundRect(cream, Offset(48f, -32f), Size(20f, 5f), CornerRadius(2f))
            drawCircle(cream, 3f, Offset(55f, -42f))
            drawPath(Path().apply {
                moveTo(3f, -4f)
                quadraticTo(41f, 12f, 79f, 0f)
                lineTo(94f, -7f)
                quadraticTo(87f, 18f, 70f, 18f)
                lineTo(19f, 18f)
                quadraticTo(8f, 17f, 3f, -4f)
                close()
            }, cranberry)
            drawLine(gold, Offset(63f, -10f), Offset(257f, -11f), 1.6f)
            repeat(3) { index ->
                val stride = if (moving) sin(phase * PI * 32 + index).toFloat() else 0.4f
                translate(104f + index * 57f, if (index % 2 == 0) 0f else -5f) {
                    drawReindeer(stride, lead = index == 2)
                }
            }
        }
    }
}

private fun DrawScope.drawReindeer(stride: Float, lead: Boolean) {
    drawOval(deerBrown, Offset(0f, -12f), Size(33f, 16f))
    drawLine(deerBrown, Offset(2f, -6f), Offset(-6f, -12f), 4f, StrokeCap.Round)
    drawLine(deerBrown, Offset(27f, -4f), Offset(35f, -18f), 9f, StrokeCap.Round)
    drawRoundRect(deerBrown, Offset(32f, -23f), Size(15f, 10f), CornerRadius(4f))
    drawCircle(if (lead) Color(0xFFFF304B) else deerBrown, 3f, Offset(47f, -18f))
    drawCircle(cream, 1.5f, Offset(40f, -20f))
    repeat(2) { antler ->
        val x = 34f + antler * 5f
        drawLine(deerBrown, Offset(x, -22f), Offset(x - 3f, -34f), 2f, StrokeCap.Round)
        drawLine(deerBrown, Offset(x - 1f, -28f), Offset(x + 4f, -33f), 2f, StrokeCap.Round)
    }
    repeat(4) { leg ->
        val x = if (leg < 2) 6f + leg * 4f else 20f + leg * 3f
        val kick = if (leg % 2 == 0) stride else -stride
        val knee = Offset(x + kick * 6f, 9f)
        drawLine(deerBrown, Offset(x, 0f), knee, 2.5f, StrokeCap.Round)
        drawLine(deerBrown, knee, Offset(x + kick * 11f + 3f, 14f), 2.2f, StrokeCap.Round)
    }
    drawCircle(gold, 2f, Offset(32f, -9f))
}

private fun DrawScope.drawGift(origin: Offset, width: Float, box: Color, ribbon: Color) {
    drawRoundRect(box, origin, Size(width, width * 0.74f), CornerRadius(width * 0.11f))
    drawRect(ribbon, origin + Offset(width * 0.42f, 0f), Size(width * 0.16f, width * 0.74f))
    drawRect(ribbon, origin + Offset(0f, width * 0.27f), Size(width, width * 0.14f))
    drawOval(ribbon, origin + Offset(width * 0.24f, width * -0.16f), Size(width * 0.26f, width * 0.19f))
    drawOval(ribbon, origin + Offset(width * 0.5f, width * -0.16f), Size(width * 0.26f, width * 0.19f))
}

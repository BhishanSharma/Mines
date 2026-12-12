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
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SantaChristmasBackdrop(
    modifier: Modifier = Modifier,
    animateLights: Boolean = false,
    sleighTopPx: Float? = null
) {
    val colors = MaterialTheme.colorScheme
    val scene = rememberChristmasPhase(animateLights || sleighTopPx != null, if (sleighTopPx != null) 11_000 else 18_000)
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
        if (sleighTopPx != null) drawChristmasFlight(phase, moving = scene != null, topPx = sleighTopPx)
    }
}


private val evergreen = Color(0xFF176447)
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
            // A soft light spill anchors the tree to the same scene as the falling snow.
            drawOval(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFFC786).copy(alpha = 0.23f), Color.Transparent),
                    center = Offset(120f, 213f),
                    radius = 91f
                ),
                topLeft = Offset(23f, 194f),
                size = Size(194f, 39f)
            )
            drawRoundRect(Color(0xFF624233), Offset(110f, 170f), Size(20f, 43f), CornerRadius(4f))

            // Draw lower branches first so the shorter boughs overlap naturally.
            for (tier in 4 downTo 0) {
                val top = 27f + tier * 26f
                val spread = 26f + tier * 13.5f
                val skirt = top + 66f
                val crown = 120f + if (tier % 2 == 0) -2f else 2f
                val branches = Path().apply {
                    moveTo(crown, top)
                    for (side in listOf(-1f, 1f)) {
                        val edge = 120f + spread * side
                        if (side < 0f) {
                            quadraticTo(crown - spread * 0.30f, top + 30f, edge, skirt - 8f)
                            lineTo(edge + 12f, skirt - 7f)
                            lineTo(edge + 8f, skirt)
                            lineTo(edge + 27f, skirt - 3f)
                            lineTo(edge + 22f, skirt + 4f)
                            quadraticTo(120f, skirt + 13f, 240f - edge - 22f, skirt + 4f)
                        } else {
                            lineTo(edge - 27f, skirt - 3f)
                            lineTo(edge - 8f, skirt)
                            lineTo(edge - 12f, skirt - 7f)
                            lineTo(edge, skirt - 8f)
                            quadraticTo(crown + spread * 0.32f, top + 31f, crown, top)
                        }
                    }
                    close()
                }
                drawPath(
                    branches,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF3E976D), evergreen, Color(0xFF0D4032)),
                        start = Offset(crown - spread * 0.54f, top + 31f),
                        end = Offset(crown + spread * 0.62f, skirt)
                    )
                )
            }

            repeat(4) { row ->
                val y = 75f + row * 29f
                val half = 21f + row * 13f
                val sag = 11f + row * 2f
                val garland = Path().apply {
                    moveTo(120f - half, y)
                    quadraticTo(120f, y + sag * 2f, 120f + half, y + 2f)
                }
                drawPath(garland, gold.copy(alpha = 0.68f), style = Stroke(1.65f))
                repeat(5) { bulb ->
                    val t = (bulb + 0.5f) / 5f
                    val at = Offset(120f - half + half * 2f * t, y + 4f * sag * t * (1f - t))
                    val twinkle = (0.78 + 0.22 * sin((light?.value ?: 0f) * 2 * PI + bulb + row)).toFloat()
                    val bulbColor = if ((bulb + row) % 3 == 0) Color(0xFFFF8395) else gold
                    drawCircle(bulbColor.copy(alpha = twinkle * 0.3f), 6f, at)
                    drawCircle(bulbColor.copy(alpha = twinkle), 2.9f, at)
                }
            }

            listOf(Offset(110f, 92f), Offset(136f, 119f), Offset(102f, 150f), Offset(151f, 176f), Offset(89f, 186f)).forEach { ornament ->
                drawCircle(cranberry, 4.8f, ornament)
                drawCircle(cream.copy(alpha = 0.76f), 1.3f, ornament - Offset(1.5f, 1.6f))
            }
            drawPath(Path().apply {
                repeat(10) { point ->
                    val angle = point * PI / 5 - PI / 2
                    val radius = if (point % 2 == 0) 13f else 6f
                    val x = 120f + cos(angle).toFloat() * radius
                    val y = 27f + sin(angle).toFloat() * radius
                    if (point == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }, gold)
            drawGift(Offset(44f, 183f), 37f, cranberry, cream)
            drawGift(Offset(76f, 204f), 24f, gold, cranberry)
            drawGift(Offset(155f, 189f), 38f, cranberry, gold)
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

private fun DrawScope.drawChristmasFlight(phase: Float, moving: Boolean, topPx: Float) {
    val unit = size.minDimension / 410f
    // Clear the controls even at the top of the sleigh's bob.
    val skyY = topPx + 8.dp.toPx() + 55f * unit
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

package com.genoma.mines.store.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.genoma.mines.store.domain.CellSkinStyle

/** Shared decoration for the Store sample and covered board cells. */
@Composable
fun CellSkinDecoration(style: CellSkinStyle, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 100f, size.height / 100f, Offset.Zero) }) {
            when (style) {
                CellSkinStyle.GRASSLAND -> {
                    val grass = Path().apply {
                        moveTo(0f, 100f)
                        quadraticTo(3f, 81f, 0f, 68f)
                        quadraticTo(13f, 73f, 17f, 86f)
                        quadraticTo(17f, 68f, 29f, 59f)
                        quadraticTo(25f, 77f, 29f, 88f)
                        quadraticTo(38f, 73f, 52f, 75f)
                        quadraticTo(41f, 83f, 39f, 100f)
                        close()
                    }
                    drawPath(grass, Color(0xFF85BB58))
                    drawCircle(Color(0xFFD9E88F), 3f, Offset(81f, 24f))
                    drawCircle(Color(0xFF64A254), 2f, Offset(91f, 38f))
                }
                CellSkinStyle.CORAL_REEF -> {
                    val coral = Color(0xFFF398AC)
                    drawLine(coral, Offset(18f, 100f), Offset(24f, 73f), 5f, StrokeCap.Round)
                    drawLine(coral, Offset(21f, 87f), Offset(9f, 76f), 4f, StrokeCap.Round)
                    drawLine(coral, Offset(9f, 76f), Offset(8f, 69f), 4f, StrokeCap.Round)
                    drawLine(coral, Offset(20f, 93f), Offset(35f, 84f), 4f, StrokeCap.Round)
                    drawLine(coral, Offset(35f, 84f), Offset(38f, 76f), 4f, StrokeCap.Round)
                    drawCircle(Color(0xFF9CE4DF), 4f, Offset(82f, 18f), style = Stroke(2f))
                    drawCircle(Color(0xFF9CE4DF), 3f, Offset(91f, 32f), style = Stroke(1.5f))
                }
                CellSkinStyle.LAVA -> {
                    val seam = Path().apply {
                        moveTo(-3f, 72f)
                        lineTo(16f, 77f)
                        lineTo(29f, 92f)
                        lineTo(52f, 85f)
                        lineTo(72f, 103f)
                    }
                    drawPath(seam, Color(0xFFB6412D), style = Stroke(9f))
                    drawPath(seam, Color(0xFFFFAD5B), style = Stroke(2.5f))
                    drawLine(Color(0xFFFF7640), Offset(29f, 92f), Offset(25f, 100f), 2f)
                    drawCircle(Color(0xFFFFAD5B), 2f, Offset(79f, 23f))
                    drawCircle(Color(0xFFD45132), 3f, Offset(89f, 12f))
                }
                CellSkinStyle.FROST -> Unit
            }
        }
    }
}

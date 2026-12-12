package com.genoma.mines.store.domain

import androidx.compose.ui.graphics.Color

enum class CellSkinStyle(
    val hiddenColor: Color? = null,
    val revealedColor: Color? = null
) {
    FROST,
    GRASSLAND(Color(0xFF214E34), Color(0xFFF0F4D8)),
    CORAL_REEF(Color(0xFF12485A), Color(0xFFE3F6F3)),
    LAVA(Color(0xFF45252A), Color(0xFFFFE7CE))
}

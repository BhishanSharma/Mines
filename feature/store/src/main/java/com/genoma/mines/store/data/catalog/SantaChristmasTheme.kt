package com.genoma.mines.store.data.catalog

import androidx.compose.ui.graphics.Color
import com.genoma.mines.core.theme.MinesThemeVariant
import com.genoma.mines.store.domain.BoardThemeItem
import com.genoma.mines.store.domain.BoardThemeStyle

val santaChristmasTheme = BoardThemeItem(
    id = "board_santa_christmas",
    name = "Santa Christmas",
    description = "Santa red tiles, warm white trim, and Christmas lights.",
    price = 10,
    previewColorHex = listOf("#A31F36", "#FFF4ED"),
    style = BoardThemeStyle(
        boardColor = Color(0xFF611728),
        hiddenCellColor = Color(0xFFA31F36),
        revealedCellColor = Color(0xFFFFF4ED),
        borderColor = Color(0xFFF6B9B8),
        flagColor = Color(0xFFFFF4ED),
        mineColor = Color(0xFF361A20),
        themeVariant = MinesThemeVariant.SANTA_CHRISTMAS
    )
)

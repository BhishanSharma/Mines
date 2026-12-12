package com.genoma.mines.store.data.catalog

import com.genoma.mines.store.domain.CellSkinItem
import com.genoma.mines.store.domain.CellSkinStyle

val grasslandCellSkin = CellSkinItem(
    id = "cellskin_grassland",
    name = "Grassland",
    description = "Moss-green tiles with blades of grass.",
    price = 40,
    style = CellSkinStyle.GRASSLAND
)

val coralReefCellSkin = CellSkinItem(
    id = "cellskin_coral_reef",
    name = "Coral Reef",
    description = "Deep teal tiles with pink coral and bubbles.",
    price = 40,
    style = CellSkinStyle.CORAL_REEF
)

val lavaCellSkin = CellSkinItem(
    id = "cellskin_lava",
    name = "Lava",
    description = "Volcanic tiles split by glowing seams.",
    price = 40,
    style = CellSkinStyle.LAVA
)

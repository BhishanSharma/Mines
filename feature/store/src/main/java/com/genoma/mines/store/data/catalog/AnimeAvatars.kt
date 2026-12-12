package com.genoma.mines.store.data.catalog

import com.genoma.mines.core.ui.R as CoreUiR
import com.genoma.mines.store.domain.AvatarStoreItem

val shinobiAvatar = AvatarStoreItem(
    id = "avatar_shinobi",
    name = "Shinobi",
    description = "A watchful shinobi in a forest-green cloak.",
    price = 20,
    femalePreviewDrawableRes = CoreUiR.drawable.avatar_shinobi,
    malePreviewDrawableRes = CoreUiR.drawable.avatar_shinobi_male
)

val demonMageAvatar = AvatarStoreItem(
    id = "avatar_demon_mage",
    name = "Demon Mage",
    description = "A horned mage with glowing copper eyes.",
    price = 20,
    femalePreviewDrawableRes = CoreUiR.drawable.avatar_demon_mage,
    malePreviewDrawableRes = CoreUiR.drawable.avatar_demon_mage_male
)

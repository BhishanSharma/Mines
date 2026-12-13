package com.genoma.mines.store.ui
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.genoma.mines.core.ui.components.ScreenTopBar
import com.genoma.mines.core.theme.MinesPreviews
import com.genoma.mines.core.ui.components.ScreenSurface
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.genoma.mines.core.economy.ConversionRules
import com.genoma.mines.core.economy.StorePriceQuote
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.genoma.mines.store.domain.AvatarStoreItem
import com.genoma.mines.store.domain.BoardThemeItem
import com.genoma.mines.store.domain.CellSkinItem
import com.genoma.mines.store.domain.CellSkinStyle
import com.genoma.mines.store.data.StoreCatalog
import com.genoma.mines.store.domain.StoreCategory
import com.genoma.mines.store.domain.StoreItemStates
import com.genoma.mines.store.domain.StoreItemState
import com.genoma.mines.store.domain.StoreItemAction
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import com.genoma.mines.store.domain.StoreItem
import com.genoma.mines.store.domain.GemPackOffer
import com.genoma.mines.store.domain.GemShopUiState
import com.genoma.mines.core.theme.MinesTheme

private object StoreSpacing {
    val screenHorizontal = 16.dp
    val screenTop = 16.dp
    val screenBottom = 16.dp
    val barToContent = 20.dp
    val sectionGap = 20.dp
    val rowGap = 10.dp
}

@Composable
fun StoreScreen(
    items: List<StoreItem> = StoreCatalog.allItems,
    prices: Map<String, StorePriceQuote> = emptyMap(),
    offerLive: Boolean = false,
    ownedItemIds: Set<String> = emptySet(),
    trialItemIds: Set<String> = emptySet(),
    equippedBoardThemeId: String = "board_classic_teal",
    equippedCellSkinId: String? = null,
    coinBalance: Int = 0,
    diamondBalance: Int = 0,
    canRedeem: Boolean = false,
    canConvertGemToCoins: Boolean = false,
    redemptionsUsedToday: Int = 0,
    maxRedemptionsPerWindow: Int = 3,
    nextUnlockMillis: Long? = null,
    onRedeemClick: (Int) -> Unit = {},
    onConvertGemToCoinsClick: (Int) -> Unit = {},
    onItemClick: (StoreItem, Int) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    // Store item id of the equipped premium avatar, if any.
    equippedAvatarStoreItemId: String? = null,
    // Remote Config featured item (already validated against the catalog).
    featuredItemId: String? = null,
    // True while a purchase or conversion is in flight: buttons are disabled.
    isBusy: Boolean = false,
    onUnequip: (StoreItem) -> Unit = {},
    onResetToDefaults: () -> Unit = {},
    defaultBoardThemeId: String = StoreCatalog.DEFAULT_BOARD_THEME_ID,
    hasBoardThemeOverride: Boolean = equippedBoardThemeId != defaultBoardThemeId,
    // Real-money Gem packs; the tab shows only while they're available.
    gemShop: GemShopUiState = GemShopUiState(),
    onBuyGemPack: (productId: String) -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_ITEMS) }
    // Falls back to Items if Get Gems is turned off while it's open.
    val tab = if (selectedTab == TAB_GEMS && !gemShop.available) TAB_ITEMS else selectedTab
    var categoryFilter by rememberSaveable { mutableStateOf<StoreCategory?>(null) }

    ScreenSurface(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = StoreSpacing.screenHorizontal)
                .padding(bottom = StoreSpacing.screenBottom)
        ) {

            // Both balances up top: coins used to appear only inside the
            // redeem card, so players couldn't see them at a glance.
            ScreenTopBar(
                title = "Store",
                horizontalInset = false
            ) {
                BalancePill(
                    icon = Icons.Filled.MonetizationOn,
                    value = coinBalance,
                    contentDescription = "$coinBalance coins"
                )
                Spacer(modifier = Modifier.width(8.dp))
                BalancePill(
                    icon = Icons.Filled.Diamond,
                    value = diamondBalance,
                    contentDescription = "$diamondBalance Gems"
                )
            }

            Spacer(modifier = Modifier.height(StoreSpacing.barToContent))

            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == TAB_ITEMS,
                    onClick = { selectedTab = TAB_ITEMS },
                    text = { Text("Items") }
                )
                Tab(
                    selected = tab == TAB_EXCHANGE,
                    onClick = { selectedTab = TAB_EXCHANGE },
                    text = { Text("Exchange") }
                )
                if (gemShop.available) {
                    Tab(
                        selected = tab == TAB_GEMS,
                        onClick = { selectedTab = TAB_GEMS },
                        text = { Text("Get Gems") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(StoreSpacing.rowGap))

            if (tab == TAB_GEMS) {
                GemPacksPanel(state = gemShop, onBuy = onBuyGemPack)
                return@Column
            }

            if (tab == TAB_EXCHANGE) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    ExchangeCard(
                        coinBalance = coinBalance,
                        diamondBalance = diamondBalance,
                        canRedeem = canRedeem,
                        canConvertGemToCoins = canConvertGemToCoins,
                        redemptionsUsedToday = redemptionsUsedToday,
                        maxRedemptionsPerWindow = maxRedemptionsPerWindow,
                        nextUnlockMillis = nextUnlockMillis,
                        onRedeemClick = onRedeemClick,
                        onConvertGemToCoinsClick = onConvertGemToCoinsClick,
                        busy = isBusy
                    )
                }
                return@Column
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All") }
                )
                StoreCategory.entries.forEach { category ->
                    val label = when (category) {
                        StoreCategory.BOARD_THEME -> "Themes"
                        StoreCategory.CELL_SKIN -> "Skins"
                        StoreCategory.AVATAR -> "Avatars"
                    }
                    FilterChip(
                        selected = categoryFilter == category,
                        onClick = { categoryFilter = category },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(StoreSpacing.rowGap))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                if (offerLive) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = StoreSpacing.rowGap),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Column {
                                Text("Offer live", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Get discounted prices on select items.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                StoreCategory.entries.filter { categoryFilter == null || it == categoryFilter }.forEach { category ->
                    // The featured item leads its category.
                    val categoryItems = items
                        .filter { it.category == category }
                        .sortedByDescending { it.id == featuredItemId }

                    if (categoryItems.isNotEmpty()) {
                        Text(
                            text = category.displayName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(StoreSpacing.rowGap))

                        Column(verticalArrangement = Arrangement.spacedBy(StoreSpacing.rowGap)) {
                            categoryItems.forEach { item ->
                                val isDefault = item.id == defaultBoardThemeId
                                val quote = prices[item.id] ?: StorePriceQuote(item.price, item.price)
                                val showOffer = !isDefault && item.id !in ownedItemIds && item.price > 0
                                val state = StoreItemStates.resolve(
                                    price = quote.finalPrice,
                                    owned = isDefault || ownedItemIds.contains(item.id),
                                    equipped = when (item) {
                                        is BoardThemeItem -> equippedBoardThemeId == item.id
                                        is CellSkinItem -> equippedCellSkinId == item.id
                                        is AvatarStoreItem -> equippedAvatarStoreItemId == item.id
                                    },
                                    isDefault = isDefault,
                                    canApplyFromStore = true,
                                    gemBalance = diamondBalance
                                )

                                StoreItemRow(
                                    item = item,
                                    state = state,
                                    featured = item.id == featuredItemId,
                                    isTrial = item.id in trialItemIds,
                                    quote = quote,
                                    showOffer = showOffer,
                                    enabled = !isBusy,
                                    onClick = { onItemClick(item, quote.finalPrice) },
                                    onUnequip = { onUnequip(item) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(StoreSpacing.sectionGap))
                    }
                }

                val customised = hasBoardThemeOverride ||
                        equippedCellSkinId != null || equippedAvatarStoreItemId != null

                // Explicit reset (plan §1.6). Owned items stay owned.
                TextButton(
                    onClick = onResetToDefaults,
                    enabled = customised && !isBusy,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Reset to default look")
                }
                Text(
                    text = "Restores the default theme, cells and avatar. You keep everything you own.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = StoreSpacing.sectionGap)
                )
            }
        }
    }
}

private const val TAB_ITEMS = 0
private const val TAB_EXCHANGE = 1
private const val TAB_GEMS = 2

@Composable
private fun GemPacksPanel(
    state: GemShopUiState,
    onBuy: (productId: String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(StoreSpacing.rowGap)
    ) {
        Text(
            text = "Gems unlock themes, cell skins and avatars.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!state.signedIn) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = "Sign in with Google to buy Gems. They're saved to your account, so you keep them on any phone.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Once Google Play has answered, packs it doesn't sell (not created or
        // not active in Play Console) are left out instead of showing forever.
        val playAnswered = !state.loading && state.packs.any { it.price != null }
        val packs = if (playAnswered) state.packs.filter { it.price != null || it.pending } else state.packs

        packs.forEach { pack ->
            GemPackRow(
                pack = pack,
                loading = state.loading,
                enabled = state.signedIn && !state.busy,
                onBuy = { onBuy(pack.productId) }
            )
        }

        val unavailableNote = when {
            state.packs.isEmpty() -> "No Gem packs are on sale right now. Check back soon."
            !state.loading && state.packs.all { it.price == null } ->
                "Gem packs aren't available right now. Check that you're online and signed in to the Play Store."

            else -> null
        }
        if (unavailableNote != null) {
            Text(
                text = unavailableNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = "Payments are handled by Google Play. Gems are added as soon as Google Play confirms the payment.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = StoreSpacing.sectionGap)
        )
    }
}

@Composable
private fun GemPackRow(
    pack: GemPackOffer,
    loading: Boolean,
    enabled: Boolean,
    onBuy: () -> Unit
) {
    val gems = "%,d".format(pack.gems)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Diamond,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$gems Gems",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    pack.badge?.let { badge ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                when {
                    pack.pending -> Text(
                        text = "Payment pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )

                    pack.bonusGems > 0 -> Text(
                        text = "Includes +%,d bonus".format(pack.bonusGems),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val price = pack.price
            Button(
                onClick = onBuy,
                enabled = enabled && price != null && !pack.pending,
                modifier = Modifier.semantics {
                    contentDescription = if (price != null) "Buy $gems Gems for $price" else "$gems Gems unavailable"
                }
            ) {
                Text(text = price ?: if (loading) "…" else "Unavailable")
            }
        }
    }
}

@Composable
private fun BalancePill(
    icon: ImageVector,
    value: Int,
    contentDescription: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ExchangeCard(
    coinBalance: Int,
    diamondBalance: Int,
    canRedeem: Boolean,
    canConvertGemToCoins: Boolean,
    redemptionsUsedToday: Int,
    maxRedemptionsPerWindow: Int,
    nextUnlockMillis: Long?,
    onRedeemClick: (Int) -> Unit,
    onConvertGemToCoinsClick: (Int) -> Unit,
    busy: Boolean
) {
    var coinsToGems by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable(coinsToGems) { mutableStateOf("") }
    val rate = ConversionRules.COINS_PER_GEM
    val remaining = (maxRedemptionsPerWindow - redemptionsUsedToday).coerceAtLeast(0)
    val requested = amount.toIntOrNull() ?: 0
    val inWholeUnits = !coinsToGems || requested % rate == 0
    val units = if (coinsToGems) requested / rate else requested
    val sourceBalance = if (coinsToGems) coinBalance else diamondBalance
    val canExchange = if (coinsToGems) canRedeem else canConvertGemToCoins
    val error = when {
        amount.isEmpty() -> null
        requested <= 0 -> "Enter an amount greater than zero."
        !inWholeUnits -> "Enter Coins in multiples of $rate."
        units > remaining -> "This amount exceeds your remaining daily limit."
        requested > sourceBalance -> "Your balance is too low for this amount."
        else -> null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("$rate Coins = 1 Gem", style = MaterialTheme.typography.titleMedium)
            Text(
                if (maxRedemptionsPerWindow == 0) "Exchange is currently unavailable."
                else "$remaining of $maxRedemptionsPerWindow units remaining today · Resets at midnight IST",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (remaining == 0 && nextUnlockMillis != null && maxRedemptionsPerWindow > 0) {
                Text("Resets in ${formatRemaining(nextUnlockMillis)}.", style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = coinsToGems,
                    onClick = { coinsToGems = true },
                    enabled = !busy,
                    label = { Text("Coins → Gems") }
                )
                FilterChip(
                    selected = !coinsToGems,
                    onClick = { coinsToGems = false },
                    enabled = !busy,
                    label = { Text("Gems → Coins") }
                )
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { value -> if (value.length <= 6 && value.all { it in '0'..'9' }) amount = value },
                label = { Text(if (coinsToGems) "Coins to exchange" else "Gems to exchange") },
                suffix = { Text(if (coinsToGems) "Coins" else "Gems") },
                supportingText = { Text(error ?: "Available: $sourceBalance ${if (coinsToGems) "Coins" else "Gems"}") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && remaining > 0,
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (units > 0 && inWholeUnits) {
                val receive = if (coinsToGems) {
                    if (units == 1) "1 Gem" else "$units Gems"
                } else {
                    "${units * rate} Coins"
                }
                Text("You receive $receive", style = MaterialTheme.typography.titleSmall)
            }
            Button(
                onClick = { if (coinsToGems) onRedeemClick(units) else onConvertGemToCoinsClick(units) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && canExchange && units > 0 && error == null
            ) {
                Text("Exchange")
            }
        }
    }
}

private fun formatRemaining(unlockAtMillis: Long): String {
    val remainingMs = (unlockAtMillis - System.currentTimeMillis()).coerceAtLeast(0)
    val hours = remainingMs / (60 * 60 * 1000)
    val minutes = (remainingMs / (60 * 1000)) % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

@Composable
private fun StoreItemRow(
    item: StoreItem,
    state: StoreItemState,
    featured: Boolean,
    isTrial: Boolean,
    quote: StorePriceQuote,
    showOffer: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onUnequip: () -> Unit
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewModifier = if (item is AvatarStoreItem) {
                Modifier.width(64.dp).height(48.dp)
            } else {
                Modifier.size(48.dp)
            }
            StoreItemPreview(item = item, modifier = previewModifier)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (featured) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "FEATURED",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        item is AvatarStoreItem && isTrial -> "Trial access · Male and female"
                        item is AvatarStoreItem -> "Male and female included"
                        isTrial -> "Trial access · ${item.description}"
                        else -> item.description
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (showOffer && quote.finalPrice < quote.price) {
                    Text(
                        text = "${quote.price} Gems → ${quote.finalPrice} Gems",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (state.canUnequip) {
                    TextButton(
                        onClick = onUnequip,
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                    ) {
                        Text("Unequip", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            PriceBadge(
                state = state,
                price = quote.finalPrice,
                isFreeClaim = showOffer && quote.finalPrice == 0,
                isAvatarPair = item is AvatarStoreItem
            )
        }
    }
}

@Composable
private fun StoreItemPreview(item: StoreItem, modifier: Modifier = Modifier) {
    when (item) {
        is BoardThemeItem -> {
            Row(modifier = modifier.clip(RoundedCornerShape(10.dp))) {
                item.previewColorHex.forEach { hex ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(hex.toComposeColor())
                    )
                }
            }
        }

        // No preview art ships for these yet, so draw one rather than a
        // generic placeholder: players shouldn't buy blind.
        is CellSkinItem -> if (item.previewDrawableRes != null) {
            DrawableOrFallbackIcon(item.previewDrawableRes, Icons.Filled.GridView, modifier)
        } else {
            if (item.style == CellSkinStyle.FROST) {
                FrostCellsPreview(modifier = modifier)
            } else {
                CellSkinDecoration(
                    style = item.style,
                    modifier = modifier.clip(RoundedCornerShape(10.dp))
                        .background(item.style.hiddenColor ?: MaterialTheme.colorScheme.primaryContainer)
                )
            }
        }

        is AvatarStoreItem -> Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(item.femalePreviewDrawableRes, item.malePreviewDrawableRes).forEach { portrait ->
                Image(
                    painter = painterResource(portrait),
                    contentDescription = null,
                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

@Composable
private fun DrawableOrFallbackIcon(
    drawableRes: Int?,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(4.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/** A 2x2 sample of cells wearing the frosted skin: white glassy borders. */
@Composable
private fun FrostCellsPreview(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFDCEFF5))
    ) {
        val gap = size.width * 0.08f
        val cell = (size.width - gap * 3) / 2
        val corner = CornerRadius(cell * 0.22f)
        for (row in 0..1) {
            for (col in 0..1) {
                val topLeft = Offset(gap + col * (cell + gap), gap + row * (cell + gap))
                val revealed = row == 1 && col == 0
                drawRoundRect(
                    color = if (revealed) Color.White else Color(0xFF9BD3E3),
                    topLeft = topLeft,
                    size = Size(cell, cell),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = topLeft,
                    size = Size(cell, cell),
                    cornerRadius = corner,
                    style = Stroke(width = cell * 0.12f)
                )
            }
        }
    }
}

/**
 * What the row's action is, at a glance:
 * - Applied: in use now.
 * - Apply: owned, tap to use it.
 * - Buy + price: affordable, styled as a button.
 * - Price + "Need N more": not affordable yet, muted, so a failed purchase
 *   isn't a surprise after tapping.
 */
@Composable
private fun PriceBadge(
    state: StoreItemState,
    price: Int,
    isFreeClaim: Boolean,
    isAvatarPair: Boolean
) {
    when (state.action) {
        StoreItemAction.APPLIED -> StatusChip(
            text = if (isAvatarPair) "Switch" else "Applied",
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer
        )

        StoreItemAction.APPLY -> StatusChip(
            text = when {
                isAvatarPair -> "Choose"
                isFreeClaim -> "Claim free"
                else -> "Apply"
            },
            container = MaterialTheme.colorScheme.surfaceVariant,
            content = MaterialTheme.colorScheme.primary
        )

        StoreItemAction.OWNED -> StatusChip(
            text = "Owned",
            container = MaterialTheme.colorScheme.surfaceVariant,
            content = MaterialTheme.colorScheme.onSurfaceVariant
        )

        StoreItemAction.BUY -> Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Buy",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.Diamond,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "$price",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }

        StoreItemAction.NEED_MORE_GEMS -> Column(horizontalAlignment = Alignment.End) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Diamond,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "$price",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Need ${state.gemsShort} more",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, container: Color, content: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content
        )
    }
}

private fun String.toComposeColor(): Color = Color(AndroidColor.parseColor(this))

@MinesPreviews
@Composable
private fun GemPacksPanelPreview() {
    MinesTheme {
        GemPacksPanel(
            state = GemShopUiState(
                available = true,
                signedIn = true,
                packs = listOf(
                    GemPackOffer("gems_500", 500, 0, "₹100.00"),
                    GemPackOffer("gems_1300", 1_300, 50, "₹250.00"),
                    GemPackOffer("gems_2750", 2_750, 250, "₹500.00", badge = "Best value"),
                    GemPackOffer("gems_6000", 6_000, 1_000, "₹1,000.00", pending = true)
                )
            ),
            onBuy = {}
        )
    }
}

@MinesPreviews
@Composable
private fun StoreScreenPreview() {
    MinesTheme {
        StoreScreen(
            ownedItemIds = setOf("board_classic_teal"),
            coinBalance = 850,
            diamondBalance = 3,
            canRedeem = true,
            redemptionsUsedToday = 0
        )
    }
}
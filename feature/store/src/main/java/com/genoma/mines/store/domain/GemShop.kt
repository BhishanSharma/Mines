package com.genoma.mines.store.domain

/** One Gem pack as the Store shows it. */
data class GemPackOffer(
    val productId: String,
    val gems: Int,
    val bonusGems: Int,
    /** Google Play's localized price; null until Play has returned it. */
    val price: String?,
    /** A short label from the catalog such as "Best value"; null for none. */
    val badge: String? = null,
    /** Paid with a slow method that Google Play hasn't confirmed yet. */
    val pending: Boolean = false
)

/** The Store's "Get Gems" tab. Packs come from Remote Config (gem_packs_catalog). */
data class GemShopUiState(
    /** Remote Config has gem packs on; hides the tab when false. */
    val available: Boolean = false,
    val signedIn: Boolean = false,
    /** Prices are being loaded from Google Play. */
    val loading: Boolean = false,
    /** A checkout or purchase check is running. */
    val busy: Boolean = false,
    val packs: List<GemPackOffer> = emptyList()
)

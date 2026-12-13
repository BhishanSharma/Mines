package com.genoma.mines.billing

import android.app.Activity
import com.genoma.mines.core.economy.GemPack
import com.genoma.mines.core.economy.GemPacks
import com.genoma.mines.core.economy.PurchaseAccountId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface GemShopEvent {
    data class GemsAdded(val gems: Int) : GemShopEvent
    data class Message(val text: String) : GemShopEvent
}

/**
 * Runs Gem pack purchases from checkout to Gems in the wallet:
 *
 * 1. Google Play takes the payment (GemBillingManager).
 * 2. The server checks it with Google Play and adds the Gems once
 *    (GemPurchaseVerifier).
 * 3. Only then is the purchase consumed, so the pack can be bought again.
 *
 * A purchase interrupted anywhere (app closed, no network, pending payment)
 * stays open in Google Play, and [refresh] finishes it later. Must be used
 * from the main thread.
 *
 * Which packs exist comes from [catalog] (Remote Config); a purchase of a
 * product that isn't a Gem pack is left alone.
 */
class GemShopController(
    private val billing: GemBillingManager,
    private val verifier: GemPurchaseVerifier,
    private val scope: CoroutineScope,
    /** The signed-in player's Firebase uid; null for guests. */
    private val signedInUid: () -> String?,
    /** The Gem pack catalog in force, hidden packs included. */
    private val catalog: () -> List<GemPack>,
    private val onEvent: (GemShopEvent) -> Unit
) {

    val prices: StateFlow<Map<String, String>> = billing.prices

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _pendingProductIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingProductIds: StateFlow<Set<String>> = _pendingProductIds.asStateFlow()

    /** Tokens being checked right now, so one purchase is never sent twice at once. */
    private val checking = mutableSetOf<String>()

    init {
        scope.launch {
            billing.updates.collect { update ->
                when (update) {
                    is GemPurchaseUpdate.Purchases ->
                        update.purchases.filter(::isGemPack).forEach { finish(it, fromCheckout = true) }

                    GemPurchaseUpdate.Cancelled -> Unit
                    GemPurchaseUpdate.AlreadyOwned -> finishOpenPurchases()
                    is GemPurchaseUpdate.Failed -> onEvent(GemShopEvent.Message(update.message))
                }
                _busy.value = false
            }
        }
    }

    /**
     * Loads prices (when [loadPrices]) and finishes purchases left open.
     * Open purchases are finished even with the shop turned off: players
     * who paid always get their Gems.
     */
    fun refresh(loadPrices: Boolean) {
        scope.launch {
            if (loadPrices) {
                _loading.value = true
                try {
                    billing.loadProducts(offeredProductIds())
                } finally {
                    _loading.value = false
                }
            }
            finishOpenPurchases()
        }
    }

    fun buy(activity: Activity, productId: String) {
        val uid = signedInUid()
        if (uid == null) {
            onEvent(GemShopEvent.Message("Sign in to buy Gems. They're saved to your account."))
            return
        }
        if (_busy.value) return
        if (productId !in offeredProductIds()) {
            onEvent(GemShopEvent.Message("This Gem pack isn't available right now."))
            return
        }
        _busy.value = true

        scope.launch {
            if (billing.prices.value[productId] == null) billing.loadProducts(offeredProductIds())

            when (val launch = billing.launchCheckout(activity, productId, PurchaseAccountId.of(uid))) {
                // The sheet is open; its result arrives on billing.updates.
                GemCheckoutLaunch.Started -> return@launch

                GemCheckoutLaunch.AlreadyOwned -> finishOpenPurchases()
                is GemCheckoutLaunch.Failed -> onEvent(GemShopEvent.Message(launch.message))
            }
            _busy.value = false
        }
    }

    private suspend fun finishOpenPurchases() {
        if (signedInUid() == null) return
        val open = billing.openPurchases()?.filter(::isGemPack) ?: return
        _pendingProductIds.value = open.filter { it.pending }.map { it.productId }.toSet()
        open.forEach { finish(it, fromCheckout = false) }
    }

    private fun offeredProductIds(): List<String> = GemPacks.offered(catalog()).map { it.productId }

    private fun isGemPack(purchase: PlayGemPurchase): Boolean =
        GemPacks.find(catalog(), purchase.productId) != null

    private suspend fun finish(purchase: PlayGemPurchase, fromCheckout: Boolean) {
        if (purchase.pending) {
            _pendingProductIds.value += purchase.productId
            if (fromCheckout) {
                onEvent(
                    GemShopEvent.Message(
                        "Payment pending. Your Gems will be added once Google Play confirms it."
                    )
                )
            }
            return
        }

        // Guests can't hold Gems from purchases; it's finished after sign-in.
        val uid = signedInUid() ?: return
        if (purchase.accountId != null && purchase.accountId != PurchaseAccountId.of(uid)) {
            if (fromCheckout) {
                onEvent(
                    GemShopEvent.Message(
                        "This purchase belongs to another account. Sign in with that account to get its Gems."
                    )
                )
            }
            return
        }

        if (!checking.add(purchase.purchaseToken)) return
        try {
            when (val result = verifier.verify(purchase.productId, purchase.purchaseToken)) {
                is GemVerification.Granted -> {
                    _pendingProductIds.value -= purchase.productId
                    if (!result.consumed) billing.consume(purchase.purchaseToken)
                    if (!result.alreadyGranted) onEvent(GemShopEvent.GemsAdded(result.gems))
                }

                GemVerification.Pending -> _pendingProductIds.value += purchase.productId
                is GemVerification.Rejected -> onEvent(GemShopEvent.Message(result.message))
                is GemVerification.Failed -> if (fromCheckout) onEvent(GemShopEvent.Message(result.message))
            }
        } finally {
            checking.remove(purchase.purchaseToken)
        }
    }
}

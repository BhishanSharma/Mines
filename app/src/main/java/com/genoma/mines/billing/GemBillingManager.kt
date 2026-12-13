package com.genoma.mines.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** A one-time purchase as Google Play reports it; GemShopController keeps the Gem packs. */
data class PlayGemPurchase(
    val productId: String,
    val purchaseToken: String,
    /** The obfuscated account id set at checkout; null for purchases made without one. */
    val accountId: String?,
    /** Paid with a slow method (cash, some bank transfers) that isn't confirmed yet. */
    val pending: Boolean
)

/** What came back from the Google Play purchase sheet. */
sealed interface GemPurchaseUpdate {
    data class Purchases(val purchases: List<PlayGemPurchase>) : GemPurchaseUpdate
    data object Cancelled : GemPurchaseUpdate

    /** An earlier purchase of this pack is still open; finish it first. */
    data object AlreadyOwned : GemPurchaseUpdate
    data class Failed(val message: String) : GemPurchaseUpdate
}

sealed interface GemCheckoutLaunch {
    data object Started : GemCheckoutLaunch
    data object AlreadyOwned : GemCheckoutLaunch
    data class Failed(val message: String) : GemCheckoutLaunch
}

/**
 * The app's one connection to Google Play Billing, for the Gem packs.
 *
 * It only talks to Google Play. Gems are never added here: every purchase
 * goes to the server first (GemPurchaseVerifier), and is consumed only
 * after the server has added its Gems.
 */
class GemBillingManager(context: Context) : PurchasesUpdatedListener {

    private companion object {
        const val TAG = "GemBilling"
        const val CONNECT_TIMEOUT_MILLIS = 15_000L
    }

    private val details = ConcurrentHashMap<String, ProductDetails>()
    private val connectLock = Mutex()

    private val _prices = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Play's localized price for each pack it offers, by product id. */
    val prices: StateFlow<Map<String, String>> = _prices.asStateFlow()

    private val _updates = MutableSharedFlow<GemPurchaseUpdate>(extraBufferCapacity = 16)
    val updates: SharedFlow<GemPurchaseUpdate> = _updates.asSharedFlow()

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .enableAutoServiceReconnection()
        .build()

    /** Connects to Google Play if needed. Returns true once billing is ready. */
    suspend fun ensureReady(): Boolean = connectLock.withLock {
        if (client.isReady) return@withLock true

        val connected = withTimeoutOrNull(CONNECT_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (result.responseCode != BillingResponseCode.OK) {
                            Log.w(TAG, "Billing setup failed: ${result.responseCode} ${result.debugMessage}")
                        }
                        if (continuation.isActive) {
                            continuation.resume(result.responseCode == BillingResponseCode.OK)
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        if (continuation.isActive) continuation.resume(false)
                    }
                })
            }
        }
        connected == true
    }

    /**
     * Loads [productIds] and their prices from Google Play. A product Play
     * doesn't sell (not created or not active in Play Console) gets no price.
     */
    suspend fun loadProducts(productIds: List<String>): Boolean {
        if (productIds.isEmpty()) {
            _prices.value = emptyMap()
            return true
        }
        if (!ensureReady()) return false

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map { productId ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()

        val (result, products) = suspendCancellableCoroutine { continuation ->
            client.queryProductDetailsAsync(params) { billingResult, queryResult ->
                if (continuation.isActive) {
                    continuation.resume(billingResult to queryResult.productDetailsList)
                }
            }
        }

        if (result.responseCode != BillingResponseCode.OK) {
            Log.w(TAG, "Gem pack lookup failed: ${result.responseCode} ${result.debugMessage}")
            return false
        }

        details.keys.retainAll(productIds.toSet())
        products.forEach { product -> details[product.productId] = product }
        _prices.value = products.mapNotNull { product ->
            product.oneTimePurchaseOfferDetails?.formattedPrice?.let { price -> product.productId to price }
        }.toMap()
        return true
    }

    /**
     * Opens Google Play's purchase sheet for [productId]. The result arrives
     * on [updates]. [accountId] ties the purchase to the signed-in player.
     */
    fun launchCheckout(activity: Activity, productId: String, accountId: String): GemCheckoutLaunch {
        val product = details[productId]
            ?: return GemCheckoutLaunch.Failed("This Gem pack isn't available right now.")

        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(product)
                        .build()
                )
            )
            .setObfuscatedAccountId(accountId)
            .build()

        val result = client.launchBillingFlow(activity, params)
        return when (result.responseCode) {
            BillingResponseCode.OK -> GemCheckoutLaunch.Started
            BillingResponseCode.ITEM_ALREADY_OWNED -> GemCheckoutLaunch.AlreadyOwned
            else -> {
                Log.w(TAG, "Checkout didn't open: ${result.responseCode} ${result.debugMessage}")
                GemCheckoutLaunch.Failed(messageFor(result.responseCode))
            }
        }
    }

    /**
     * One-time purchases Google Play still holds open: paid but not consumed,
     * or waiting for payment. Null when Google Play can't be reached.
     */
    suspend fun openPurchases(): List<PlayGemPurchase>? {
        if (!ensureReady()) return null

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        val (result, purchases) = suspendCancellableCoroutine { continuation ->
            client.queryPurchasesAsync(params) { billingResult, list ->
                if (continuation.isActive) continuation.resume(billingResult to list)
            }
        }

        if (result.responseCode != BillingResponseCode.OK) {
            Log.w(TAG, "Open purchase lookup failed: ${result.responseCode} ${result.debugMessage}")
            return null
        }
        return purchases.flatMap(::toGemPurchases)
    }

    /** Lets the player buy the same pack again. Call only after the Gems were added. */
    suspend fun consume(purchaseToken: String): Boolean {
        if (!ensureReady()) return false

        val params = ConsumeParams.newBuilder().setPurchaseToken(purchaseToken).build()
        return suspendCancellableCoroutine { continuation ->
            client.consumeAsync(params) { result, _ ->
                // ITEM_NOT_OWNED: the server consumed it already.
                val done = result.responseCode == BillingResponseCode.OK ||
                        result.responseCode == BillingResponseCode.ITEM_NOT_OWNED
                if (!done) Log.w(TAG, "Consume failed: ${result.responseCode} ${result.debugMessage}")
                if (continuation.isActive) continuation.resume(done)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        val update = when (result.responseCode) {
            BillingResponseCode.OK ->
                GemPurchaseUpdate.Purchases(purchases.orEmpty().flatMap(::toGemPurchases))

            BillingResponseCode.USER_CANCELED -> GemPurchaseUpdate.Cancelled
            BillingResponseCode.ITEM_ALREADY_OWNED -> GemPurchaseUpdate.AlreadyOwned
            else -> {
                Log.w(TAG, "Purchase failed: ${result.responseCode} ${result.debugMessage}")
                GemPurchaseUpdate.Failed(messageFor(result.responseCode))
            }
        }
        _updates.tryEmit(update)
    }

    private fun toGemPurchases(purchase: Purchase): List<PlayGemPurchase> {
        val pending = when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> false
            Purchase.PurchaseState.PENDING -> true
            else -> return emptyList()
        }
        return purchase.products
            .map { productId ->
                PlayGemPurchase(
                    productId = productId,
                    purchaseToken = purchase.purchaseToken,
                    accountId = purchase.accountIdentifiers?.obfuscatedAccountId,
                    pending = pending
                )
            }
    }

    private fun messageFor(responseCode: Int): String = when (responseCode) {
        BillingResponseCode.BILLING_UNAVAILABLE ->
            "Google Play purchases aren't available on this device. Check that you're signed in to the Play Store."

        BillingResponseCode.NETWORK_ERROR,
        BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingResponseCode.SERVICE_DISCONNECTED ->
            "Couldn't reach Google Play. Check your connection and try again."

        BillingResponseCode.ITEM_UNAVAILABLE -> "This Gem pack isn't available right now."

        else -> "The purchase couldn't be completed. Please try again later."
    }
}

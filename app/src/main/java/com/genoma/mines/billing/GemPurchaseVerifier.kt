package com.genoma.mines.billing

import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await

sealed interface GemVerification {
    data class Granted(
        val gems: Int,
        /** The Gems were added by an earlier check; don't announce them again. */
        val alreadyGranted: Boolean,
        /** False when the app should consume the purchase itself. */
        val consumed: Boolean
    ) : GemVerification

    /** Google Play is still waiting for the payment. */
    data object Pending : GemVerification

    /** Refused for good, for example someone else's or a refunded purchase. */
    data class Rejected(val message: String) : GemVerification

    /** Couldn't be checked right now; it's retried the next time the Store opens. */
    data class Failed(val message: String) : GemVerification
}

/**
 * Asks the verifyGemPurchase Cloud Function (functions/src/index.ts) to
 * check a purchase with Google Play and add its Gems. The function adds
 * them at most once per purchase, so calling it again is always safe.
 */
class GemPurchaseVerifier(
    private val functions: () -> FirebaseFunctions = { FirebaseFunctions.getInstance(REGION) }
) {

    companion object {
        /** Must match REGION in functions/src/gemPacks.ts. */
        const val REGION = "asia-south1"
        private const val FUNCTION = "verifyGemPurchase"
        private const val TAG = "GemPurchaseVerifier"
        private const val RETRY_LATER =
            "We couldn't confirm your purchase yet. Your Gems will be added the next time you open the Store."
    }

    suspend fun verify(productId: String, purchaseToken: String): GemVerification =
        try {
            val response = functions()
                .getHttpsCallable(FUNCTION)
                .call(mapOf("productId" to productId, "purchaseToken" to purchaseToken))
                .await()
            val data = response.getData() as? Map<*, *>

            when (data?.get("status")) {
                "GRANTED" -> GemVerification.Granted(
                    gems = (data["gems"] as? Number)?.toInt() ?: 0,
                    alreadyGranted = data["alreadyGranted"] == true,
                    consumed = data["consumed"] == true
                )

                "PENDING" -> GemVerification.Pending
                else -> GemVerification.Failed(RETRY_LATER)
            }
        } catch (exception: FirebaseFunctionsException) {
            Log.w(TAG, "Purchase check failed: ${exception.code}", exception)
            when (exception.code) {
                FirebaseFunctionsException.Code.INVALID_ARGUMENT,
                FirebaseFunctionsException.Code.PERMISSION_DENIED,
                FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                    GemVerification.Rejected(exception.message ?: "This purchase couldn't be used.")

                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    GemVerification.Rejected("Sign in to buy Gems.")

                else -> GemVerification.Failed(RETRY_LATER)
            }
        } catch (exception: Exception) {
            Log.w(TAG, "Purchase check failed", exception)
            GemVerification.Failed(RETRY_LATER)
        }
}

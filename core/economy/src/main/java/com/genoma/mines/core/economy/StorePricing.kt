package com.genoma.mines.core.economy

import org.json.JSONObject

data class StorePriceQuote(val price: Int, val finalPrice: Int)

object StorePricing {
    private const val MAX_PRICE = 1_000

    fun quotes(json: String, catalog: Map<String, Int>, discountsEnabled: Boolean): Map<String, StorePriceQuote> {
        val offers = runCatching { JSONObject(json) }.getOrNull()
        return catalog.mapValues { (id, catalogPrice) ->
            val offer = offers?.optJSONObject(id)
            if (offer == null || catalogPrice == 0) {
                StorePriceQuote(catalogPrice, catalogPrice)
            } else {
                val price = offer.wholeNumber("price_gems", 0..MAX_PRICE) ?: catalogPrice
                val discount = offer.wholeNumber("discount_percent", 0..100) ?: 0
                val finalPrice = if (discountsEnabled) {
                    offer.wholeNumber("final_price_gems", 0..price)
                        ?: (price * (100 - discount) + 99) / 100
                } else {
                    price
                }
                StorePriceQuote(price, finalPrice)
            }
        }
    }

    fun quote(json: String, id: String, catalogPrice: Int, discountsEnabled: Boolean): StorePriceQuote =
        quotes(json, mapOf(id to catalogPrice), discountsEnabled).getValue(id)

    private fun JSONObject.wholeNumber(key: String, allowed: IntRange): Int? =
        opt(key)?.toString()?.toIntOrNull()?.takeIf { it in allowed }
}

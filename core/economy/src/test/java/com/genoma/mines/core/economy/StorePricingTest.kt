package com.genoma.mines.core.economy

import org.junit.Assert.assertEquals
import org.junit.Test

class StorePricingTest {
    @Test
    fun configuredDiscountRoundsUpAndExactFinalPriceTakesPrecedence() {
        val offers = """{"theme":{"price_gems":12,"discount_percent":30},"skin":{"final_price_gems":4,"discount_percent":20}}"""
        val quotes = StorePricing.quotes(offers, mapOf("theme" to 10, "skin" to 20), discountsEnabled = true)
        assertEquals(StorePriceQuote(12, 9), quotes["theme"])
        assertEquals(StorePriceQuote(20, 4), quotes["skin"])
    }

    @Test
    fun malformedValuesAndBuiltInFreeThemesKeepCatalogPrice() {
        val offers = """{"theme":{"price_gems":-1,"final_price_gems":30},"classic":{"price_gems":10}}"""
        val quotes = StorePricing.quotes(offers, mapOf("theme" to 10, "classic" to 0), discountsEnabled = true)
        assertEquals(StorePriceQuote(10, 10), quotes["theme"])
        assertEquals(StorePriceQuote(0, 0), quotes["classic"])
        assertEquals(StorePriceQuote(15, 15), StorePricing.quote("{", "avatar", 15, discountsEnabled = true))
    }

    @Test
    fun disabledDiscountsKeepListPriceWhileIgnoringSaleValues() {
        val offers = """{"theme":{"price_gems":12,"discount_percent":100},"skin":{"final_price_gems":4}}"""
        val quotes = StorePricing.quotes(offers, mapOf("theme" to 10, "skin" to 20), discountsEnabled = false)
        assertEquals(StorePriceQuote(12, 12), quotes["theme"])
        assertEquals(StorePriceQuote(20, 20), quotes["skin"])
    }

    @Test
    fun fullDiscountCanGrantOwnershipWithZeroGemDebit() {
        val quote = StorePricing.quote("""{"theme":{"discount_percent":100}}""", "theme", 10, discountsEnabled = true)
        assertEquals(StorePriceQuote(10, 0), quote)
        assertEquals(
            CosmeticPurchaseDecision.Purchase(0),
            CosmeticPurchaseRules.decide(false, quote.finalPrice, 0, grantFreeItem = true)
        )
    }
}

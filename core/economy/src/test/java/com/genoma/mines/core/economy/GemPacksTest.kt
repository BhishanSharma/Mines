package com.genoma.mines.core.economy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * functions/src/test/gemPacks.test.ts checks the same catalogs on the
 * server, so the app shows what the server grants.
 */
class GemPacksTest {

    @Test
    fun builtInPacksFollowThePlanRateWithABonusOnTop() {
        // ₹1 = 5 Gems at ₹100, ₹250 and ₹500.
        val defaults = GemPacks.defaults
        assertEquals(listOf("gems_500", "gems_1300", "gems_2750"), defaults.map { it.productId })
        assertEquals(listOf(500, 1_250, 2_500), defaults.map { it.gems - it.bonusGems })
        assertEquals(listOf(500, 1_300, 2_750), defaults.map { it.gems })
    }

    @Test
    fun noUsableCatalogMeansTheBuiltInPacks() {
        listOf("", "   ", "not json", "{}", """{"gems_500":500}""", "[]", "[1,2]").forEach { json ->
            assertEquals(json, emptyList<GemPack>(), GemPacks.parse(json))
            assertSame(json, GemPacks.defaults, GemPacks.catalog(json))
        }
        val entry = """{"productId":"gems_500","gems":500}"""
        val tooLong = "[" + List(201) { entry }.joinToString(",") + "]"
        assertEquals(emptyList<GemPack>(), GemPacks.parse(tooLong))
    }

    @Test
    fun aRemoteCatalogReplacesTheBuiltInPacksInItsOrder() {
        val json = """
            [
              {"productId":"gems_2750","gems":3000,"bonusGems":500,"badge":"Sale"},
              {"productId":"gems_500","gems":500},
              {"productId":"gems_5000.v2","gems":5500,"hidden":true}
            ]
        """
        val catalog = GemPacks.catalog(json)

        assertEquals(
            listOf(
                GemPack("gems_2750", 3_000, bonusGems = 500, badge = "Sale"),
                GemPack("gems_500", 500),
                GemPack("gems_5000.v2", 5_500, hidden = true)
            ),
            catalog
        )
        // Hidden packs aren't offered, but still count for purchases.
        assertEquals(listOf("gems_2750", "gems_500"), GemPacks.offered(catalog).map { it.productId })
        assertEquals(5_500, GemPacks.find(catalog, "gems_5000.v2")?.gems)
    }

    @Test
    fun invalidEntriesAreSkippedAndTheFirstValidEntryPerProductWins() {
        val json = """
            [
              {"productId":"gems_500","gems":500},
              {"productId":"Gems_Upper","gems":10},
              {"productId":"_gems","gems":10},
              {"productId":"gems_frac","gems":10.5},
              {"productId":"gems_text","gems":"10"},
              {"productId":"gems_zero","gems":0},
              {"productId":"gems_huge","gems":100001},
              {"productId":"gems_500","gems":900},
              "gems_1300",
              [1,2]
            ]
        """
        assertEquals(listOf(GemPack("gems_500", 500)), GemPacks.parse(json))
    }

    @Test
    fun wholeNumbersWrittenAsDecimalsCount() {
        assertEquals(
            listOf(GemPack("gems_1000", 1_000)),
            GemPacks.parse("""[{"productId":"gems_1000","gems":1e3}]""")
        )
    }

    @Test
    fun onlyTheFirstTenEntriesAreRead() {
        val json = "[" + List(11) { index -> """{"productId":"gems_$index","gems":${index + 1}}""" }
            .joinToString(",") + "]"
        val packs = GemPacks.parse(json)

        assertEquals(GemPacks.MAX_PACKS, packs.size)
        assertEquals("gems_9", packs.last().productId)
    }

    @Test
    fun textAfterTheJsonMakesTheCatalogUnusable() {
        assertEquals(
            emptyList<GemPack>(),
            GemPacks.parse("""[{"productId":"gems_500","gems":600}] x""")
        )
    }

    @Test
    fun aBadBonusOrBadgeIsDroppedButThePackStays() {
        val json = """
            [
              {"productId":"gems_a","gems":100,"bonusGems":100,"badge":"   "},
              {"productId":"gems_b","gems":100,"bonusGems":-1,"badge":"Twenty-one characters"},
              {"productId":"gems_c","gems":100,"bonusGems":"5","badge":7,"hidden":"true"}
            ]
        """
        assertEquals(
            listOf(GemPack("gems_a", 100), GemPack("gems_b", 100), GemPack("gems_c", 100)),
            GemPacks.parse(json)
        )
    }

    @Test
    fun aPurchaseIsValuedByTheCatalogThenByTheBuiltInPacks() {
        val catalog = GemPacks.catalog(
            """[{"productId":"gems_500","gems":600},{"productId":"gems_9000","gems":9000}]"""
        )

        assertEquals(600, GemPacks.find(catalog, "gems_500")?.gems)
        assertEquals(9_000, GemPacks.find(catalog, "gems_9000")?.gems)
        // Left the catalog, but a pending payment for it must still add Gems.
        assertEquals(1_300, GemPacks.find(catalog, "gems_1300")?.gems)
        assertNull(GemPacks.find(catalog, "gems_99999"))
    }

    @Test
    fun accountIdMatchesTheServer() {
        // The same value is checked in functions/src/test/purchaseRules.test.ts.
        assertEquals(
            "67bf2fd3025276ee4a549b54189b333a1299c280531352c948966d90bce2742e",
            PurchaseAccountId.of("player-123")
        )
    }

    @Test
    fun accountIdFitsPlayLimits() {
        // Play allows up to 64 characters for an obfuscated account id.
        val id = PurchaseAccountId.of("x".repeat(500))
        assertEquals(64, id.length)
        assertTrue(id.all { it in '0'..'9' || it in 'a'..'f' })
    }
}

package com.genoma.mines.core.remoteconfig

import com.genoma.mines.core.remoteconfig.RemoteConfigParser.Keys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigParserTest {

    private fun parse(vararg values: Pair<String, String?>) =
        RemoteConfigParser.parse { key -> values.toMap()[key] }

    @Test
    fun `nothing fetched gives the agreed safe defaults`() {
        val parsed = parse()

        assertEquals(RemoteConfigSnapshot.DEFAULT, parsed.snapshot)
        assertTrue(parsed.issues.isEmpty())

        with(parsed.snapshot) {
            assertEquals(50, easyWinReward)
            assertEquals(20, lossCoinFee)
            assertEquals(20, minimumStartCoins)
            assertEquals(3, conversionLimitDaily)
            assertEquals(50, rewardedAdBonus)
            assertFalse(maintenanceMode)
            assertFalse(isWinAdBonusAvailable)
            assertFalse(isLuckAdsAvailable)
            assertFalse(lifeRecoveryAdEnabled)
        }
    }

    @Test
    fun `defaults registered with Firebase parse back to the default snapshot`() {
        val parsed = RemoteConfigParser.parse { key -> RemoteConfigParser.DEFAULTS[key]?.toString() }
        assertEquals(RemoteConfigSnapshot.DEFAULT, parsed.snapshot)
        assertTrue(parsed.issues.isEmpty())
    }

    @Test
    fun `valid values are used`() {
        val snapshot = parse(
            Keys.EASY_WIN_REWARD to "60",
            Keys.LOSS_COIN_FEE to "25",
            Keys.CONVERSION_LIMIT_DAILY to "5",
            Keys.REWARDED_AD_BONUS_ENABLED to "true",
            Keys.MAINTENANCE_MODE to "TRUE",
            Keys.MAINTENANCE_MESSAGE to "  Back at 5pm  "
        ).snapshot

        assertEquals(60, snapshot.easyWinReward)
        assertEquals(25, snapshot.lossCoinFee)
        assertEquals(5, snapshot.conversionLimitDaily)
        assertTrue(snapshot.isWinAdBonusAvailable)
        assertTrue(snapshot.maintenanceMode)
        assertEquals("Back at 5pm", snapshot.maintenanceMessage)
    }

    @Test
    fun `delete account visibility defaults on and can be turned off remotely`() {
        assertTrue(parse().snapshot.deleteAccountEnabled)
        assertFalse(parse(Keys.DELETE_ACCOUNT_ENABLED to "false").snapshot.deleteAccountEnabled)
        assertTrue(parse(Keys.DELETE_ACCOUNT_ENABLED to "true").snapshot.deleteAccountEnabled)
    }

    @Test
    fun `gem packs stay off until turned on remotely`() {
        assertFalse(parse().snapshot.gemPacksEnabled)
        assertTrue(parse(Keys.GEM_PACKS_ENABLED to "true").snapshot.gemPacksEnabled)
        assertFalse(parse(Keys.GEM_PACKS_ENABLED to "false").snapshot.gemPacksEnabled)
    }

    @Test
    fun `gem pack catalog passes through and an oversized one falls back to the built-in packs`() {
        val catalog = """[{"productId":"gems_500","gems":600}]"""

        assertEquals("", parse().snapshot.gemPacksCatalogJson)
        assertEquals(catalog, parse(Keys.GEM_PACKS_CATALOG to " $catalog ").snapshot.gemPacksCatalogJson)

        val oversized = parse(Keys.GEM_PACKS_CATALOG to "[" + " ".repeat(5_000) + "]")
        assertEquals("", oversized.snapshot.gemPacksCatalogJson)
        assertTrue(oversized.issues.any { it.key == Keys.GEM_PACKS_CATALOG })
    }

    @Test
    fun `malformed numbers fall back to defaults instead of zero`() {
        val parsed = parse(
            Keys.EASY_WIN_REWARD to "fifty",
            Keys.LOSS_COIN_FEE to "",
            Keys.LUCK_AD_COIN_PROBABILITY to "NaN"
        )

        assertEquals(50, parsed.snapshot.easyWinReward)
        assertEquals(20, parsed.snapshot.lossCoinFee)
        assertEquals(0.0, parsed.snapshot.luckAdCoinProbability, 0.0)
        assertEquals(3, parsed.issues.size)
    }

    @Test
    fun `out of range values are clamped`() {
        val parsed = parse(
            Keys.HARD_WIN_REWARD to "1000000",
            Keys.LOSS_COIN_FEE to "-20",
            Keys.CONVERSION_LIMIT_DAILY to "999",
            Keys.LUCK_AD_GEM_PROBABILITY to "250.5"
        )

        assertEquals(1_000, parsed.snapshot.hardWinReward)
        assertEquals(0, parsed.snapshot.lossCoinFee)
        assertEquals(20, parsed.snapshot.conversionLimitDaily)
        assertEquals(100.0, parsed.snapshot.luckAdGemProbability, 0.0)
        assertEquals(4, parsed.issues.size)
    }

    @Test
    fun `life regeneration interval defaults to ten minutes and is bounded`() {
        val key = Keys.LIFE_REGEN_INTERVAL_MINUTES
        assertEquals(600_000L, parse().snapshot.lifeRegenIntervalMillis)
        assertEquals(900_000L, parse(key to "15").snapshot.lifeRegenIntervalMillis)
        assertEquals(1, parse(key to "0").snapshot.lifeRegenIntervalMinutes)
        assertEquals(1_440, parse(key to "2000").snapshot.lifeRegenIntervalMinutes)
    }

    @Test
    fun `decimal strings for integer parameters are accepted`() {
        assertEquals(40, parse(Keys.MEDIUM_WIN_REWARD to "40.0").snapshot.mediumWinReward)
    }

    @Test
    fun `invalid booleans keep the default`() {
        val parsed = parse(Keys.MAINTENANCE_MODE to "maybe", Keys.LIFE_RECOVERY_AD_ENABLED to "1")
        assertFalse(parsed.snapshot.maintenanceMode)
        assertTrue(parsed.snapshot.lifeRecoveryAdEnabled)
        assertEquals(1, parsed.issues.size)
    }

    @Test
    fun `blank maintenance message keeps the default message`() {
        assertEquals(
            RemoteConfigSnapshot.DEFAULT_MAINTENANCE_MESSAGE,
            parse(Keys.MAINTENANCE_MESSAGE to "   ").snapshot.maintenanceMessage
        )
    }

    @Test
    fun `long banner text is truncated and long item ids are rejected`() {
        val parsed = parse(
            Keys.EVENT_BANNER_TEXT to "x".repeat(500),
            Keys.STORE_FEATURED_ITEM to "y".repeat(500)
        )
        assertEquals(RemoteConfigParser.Ranges.MAX_BANNER_LENGTH, parsed.snapshot.eventBannerText.length)
        assertEquals("", parsed.snapshot.storeFeaturedItem)
    }

    @Test
    fun `default board theme trims ids and rejects long values`() {
        val key = Keys.DEFAULT_BOARD_THEME_ID
        assertEquals("board_santa_christmas", parse(key to " board_santa_christmas ").snapshot.defaultBoardThemeId)
        assertEquals("board_classic_teal", parse(key to " ").snapshot.defaultBoardThemeId)
        assertEquals("board_classic_teal", parse(key to "x".repeat(65)).snapshot.defaultBoardThemeId)
    }

    @Test
    fun `event banner needs both the flag and text`() {
        assertFalse(parse(Keys.EVENT_BANNER_ENABLED to "true").snapshot.isEventBannerVisible)
        assertTrue(
            parse(Keys.EVENT_BANNER_ENABLED to "true", Keys.EVENT_BANNER_TEXT to "Diwali week!")
                .snapshot.isEventBannerVisible
        )
    }

    @Test
    fun `luck ads need both flags`() {
        assertFalse(parse(Keys.LUCK_AD_ENABLED to "true").snapshot.isLuckAdsAvailable)
        assertTrue(
            parse(Keys.LUCK_AD_ENABLED to "true", Keys.LUCK_ADS_FEATURE_ENABLED to "true")
                .snapshot.isLuckAdsAvailable
        )
    }

    @Test
    fun `all-zero luck probabilities are reported`() {
        val parsed = parse(
            Keys.LUCK_AD_ENABLED to "true",
            Keys.LUCK_AD_NO_REWARD_PROBABILITY to "0"
        )
        assertTrue(parsed.issues.any { it.problem.contains("zero") })
    }
}

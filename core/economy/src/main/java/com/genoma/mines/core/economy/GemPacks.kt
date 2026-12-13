package com.genoma.mines.core.economy

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.security.MessageDigest

/** A bundle of Gems sold for real money through Google Play. */
data class GemPack(
    /** The one-time product id in Play Console, which also sets the price. */
    val productId: String,
    /** Every Gem the pack adds, bonus included. */
    val gems: Int,
    /** The part of [gems] that is extra on top of the base rate. */
    val bonusGems: Int = 0,
    /** A short label such as "Best value"; null for none. */
    val badge: String? = null,
    /** No longer offered, but purchases already made still add their Gems. */
    val hidden: Boolean = false
)

/**
 * Real-money Gem packs (plan §1.5): Gems only, ₹100 minimum, ₹1 = 5 Gems,
 * with a bonus on the bigger packs.
 *
 * The catalog comes from Remote Config (`gem_packs_catalog`, a JSON array):
 * ```
 * [
 *   {"productId":"gems_500","gems":500},
 *   {"productId":"gems_1300","gems":1300,"bonusGems":50},
 *   {"productId":"gems_2750","gems":2750,"bonusGems":250,"badge":"Best value"}
 * ]
 * ```
 * The server reads the same parameter with the same rules
 * (functions/src/gemPacks.ts) and alone decides what a purchase adds; the
 * app only shows it. Prices are set on the products in Play Console.
 */
object GemPacks {

    const val MAX_PACKS = 10
    const val MAX_GEMS_PER_PACK = 100_000
    const val MAX_CATALOG_LENGTH = 4_096
    const val MAX_BADGE_LENGTH = 20

    /** Play Console's rule for product ids: lowercase letters, digits, `_` and `.`. */
    private val PRODUCT_ID = Regex("[a-z0-9][a-z0-9_.]{0,99}")

    /**
     * Used whenever Remote Config has no valid catalog. Keep in step with
     * DEFAULT_GEM_PACKS in functions/src/gemPacks.ts.
     */
    val defaults: List<GemPack> = listOf(
        GemPack(productId = "gems_500", gems = 500),
        GemPack(productId = "gems_1300", gems = 1_300, bonusGems = 50),
        GemPack(productId = "gems_2750", gems = 2_750, bonusGems = 250)
    )

    /** The catalog in force: the valid packs in [catalogJson], or [defaults] when there are none. */
    fun catalog(catalogJson: String): List<GemPack> = parse(catalogJson).ifEmpty { defaults }

    /** The packs the Store shows, in catalog order. */
    fun offered(catalog: List<GemPack>): List<GemPack> = catalog.filterNot { it.hidden }

    /**
     * The pack a purchase of [productId] is for. A built-in pack taken out of
     * the catalog still counts, as it does on the server.
     */
    fun find(catalog: List<GemPack>, productId: String): GemPack? =
        catalog.firstOrNull { it.productId == productId }
            ?: defaults.firstOrNull { it.productId == productId }

    /**
     * The valid packs in a catalog JSON value, in order. Only the first
     * [MAX_PACKS] entries are read; an entry needs a valid `productId` and a
     * whole-number `gems` from 1 to [MAX_GEMS_PER_PACK], and the first valid
     * entry for a product id wins. An invalid `bonusGems` or `badge` is
     * dropped rather than the pack. Returns an empty list for anything that
     * isn't a usable array.
     */
    fun parse(json: String): List<GemPack> {
        val text = json.trim()
        if (text.isEmpty() || text.length > MAX_CATALOG_LENGTH) return emptyList()

        val root = try {
            val tokener = JSONTokener(text)
            // Text after the array makes it invalid, as it does on the server.
            tokener.nextValue().takeIf { tokener.nextClean() == END_OF_INPUT }
        } catch (exception: Exception) {
            null
        } as? JSONArray ?: return emptyList()

        val seen = HashSet<String>()
        return buildList {
            for (index in 0 until minOf(root.length(), MAX_PACKS)) {
                val entry = root.opt(index) as? JSONObject ?: continue
                val productId = entry.opt("productId") as? String ?: continue
                val gems = entry.opt("gems").wholeNumber(1..MAX_GEMS_PER_PACK) ?: continue
                if (!PRODUCT_ID.matches(productId) || !seen.add(productId)) continue

                add(
                    GemPack(
                        productId = productId,
                        gems = gems,
                        bonusGems = entry.opt("bonusGems").wholeNumber(0 until gems) ?: 0,
                        badge = (entry.opt("badge") as? String)?.trim()
                            ?.takeIf { it.isNotEmpty() && it.length <= MAX_BADGE_LENGTH },
                        hidden = entry.opt("hidden") == true
                    )
                )
            }
        }
    }

    private const val END_OF_INPUT = '\u0000'

    /** A JSON number with no fraction inside [allowed]; 1e3 counts as 1000. */
    private fun Any?.wholeNumber(allowed: IntRange): Int? {
        val number = (this as? Number)?.toDouble() ?: return null
        if (number % 1.0 != 0.0) return null
        return if (number >= allowed.first && number <= allowed.last) number.toInt() else null
    }
}

/**
 * The obfuscated account id the app hands Google Play with each purchase:
 * SHA-256 of the Firebase uid as 64 lowercase hex characters. The server
 * checks it, so a purchase can only add Gems to the account that made it.
 * Must match accountIdFor in functions/src/purchaseRules.ts.
 */
object PurchaseAccountId {

    fun of(uid: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
}

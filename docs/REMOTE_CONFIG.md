# Mines — Firebase Remote Config reference

Remote Config is the client control panel for the economy, ads and
promotions. Every parameter in the current reference is read by `RemoteConfigManager` and validated
by `RemoteConfigParser` (`core/remoteconfig`). This document lists names, types,
defaults, allowed ranges and when each change takes effect.

## How the app treats Remote Config

- **Safe defaults.** If Remote Config was never fetched, is offline or fails, the
  app uses the in-app defaults below (or the last values it activated). The game
  never waits for Remote Config before it starts.
- **Validation.** A malformed value (for example `"fifty"`) falls back to its
  default. A number outside its range is clamped to the nearest bound. Strings
  are trimmed and length-limited. Every correction is logged as a warning
  (`RemoteConfigManager` tag), and none of them can crash the app.
- **Real-time updates.** The real-time listener activates published changes
  within seconds while the app is open. *Activation* below says when a change
  affects gameplay.
- **Not a security boundary.** Remote Config values live on the device and a
  modified app can ignore them. Use them to tune and switch shipped features, not
  to protect balances. The current app has no server-side campaign claim flow.
- **Play policy.** Only switch features that are already in the released build.
  Never use a flag to hide unfinished or unreviewed functionality from Google Play
  review.

## Current parameters

### Maintenance and messaging

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `tournament_enabled` | Boolean | `false` | — | Immediate | Shows the Tournament icon on Home when enabled. Turning it off also returns players from Tournament to Home. |
| `delete_account_enabled` | Boolean | `true` | — | Immediate | Shows Delete Account in Settings for signed-in players. Turning it off also dismisses an open confirmation. |
| `maintenance_mode` | Boolean | `false` | — | Immediate | Disables **Start Game** and shows a maintenance card on Home. A game already in progress is never interrupted. |
| `maintenance_message` | String | "The game is temporarily unavailable. Please try again soon." | ≤ 300 chars; blank → default | Immediate | Text of the maintenance card and toast. |
| `event_banner_enabled` | Boolean | `false` | — | Immediate | Shows the event banner on Home (only if the text is not blank). |
| `event_banner_text` | String | `""` | ≤ 140 chars (truncated) | Immediate | Event banner text. |

### Gameplay economy (plan §1.3)

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `easy_win_reward` | Number | `50` | 0–1000 | Next game | Coins for a confirmed win on Easy. |
| `medium_win_reward` | Number | `50` | 0–1000 | Next game | Coins for a win on Medium. |
| `hard_win_reward` | Number | `50` | 0–1000 | Next game | Coins for a win on Hard. |
| `loss_coin_fee` | Number | `20` | 0–1000 | Next game | **Entry fee** taken from every finished game, win or loss (never below 0), when the result is settled. Defaults: a win nets +30 (50 − 20); a loss is −20 Coins and −1 Life. (The key keeps its original name.) |
| `minimum_start_coins` | Number | `20` | 0–10000 | Next Start tap | Coins needed to start a game. Nothing is deducted at the start; the entry fee is settled with the result. |

"Next game" means the values are captured when a game starts, so changing them
never alters the payout of a game in progress.

### Coins ↔ Gems conversion (plan §1.2)

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `conversion_limit_daily` | Number | `3` | 0–20 | Next conversion | 500-Coin / 1-Gem units exchanged per IST day, shared by both directions. A batch uses one unit per Gem exchanged. `0` disables conversions. Failed attempts never count. |

The rate is fixed in code at 500 Coins = 1 Gem.

### Post-win rewarded ad bonus (Stage 3C/3E)

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `rewarded_ad_bonus_enabled` | Boolean | `true` | — | Next game | Offers a rewarded ad to double the base coin reward after a win. |
| `rewarded_ad_bonus` | Number | `50` | 0–1000 | Next game | A value of `0` disables the offer. A positive value allows the ad to match the base win reward for the selected difficulty when the enabled flag is on. |

### Life regeneration and recovery ads (Stage 3D)

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `life_regen_interval_minutes` | Number | `10` | 1–1,440 | Immediate | Minutes to regenerate one life. When a new value is activated, elapsed time since the last saved regeneration anchor is recalculated using the new interval. |
| `life_recovery_ad_enabled` | Boolean | `false` | — | Immediate | Shows "Watch ad · Recover 1 Life" in the Hearts dialog while below 5 hearts and in the empty-lives prompt when eligible. Grants exactly 1 Life, never above the maximum. Gem refill remains available. |

### Luck Spin (Stage 3B/3F)

Luck Spin is offered when `feature_luck_ads_enabled` and `luck_ad_enabled`
are both `true` and the ad caps allow a spin. The current app uses 24
alternating pockets. Black gives no reward. A red pocket can award an enabled Store item. Otherwise, the app draws either
Coins or Gems, then draws 5–500 Coins or 1–3 Gems, inclusive. The dialog
discloses possible outcomes before the ad plays.

| Key | Type | Default | Activation | Effect |
|---|---|---|---|---|
| `feature_luck_ads_enabled` | Boolean | `false` | Immediate | Enables the Luck Spin feature in combination with the second switch. |
| `luck_ad_enabled` | Boolean | `false` | Immediate | Second switch, retained for compatibility. |
| `luck_ad_store_item_ids` | String | Empty | Next ad | Comma-separated eligible Store IDs, for example `board_deep_ocean,cellskin_frost,avatar_robo`. Free, hidden and already-owned items are skipped. |
| `luck_ad_store_item_chance_percent` | Number | `0` | Next ad | 0–100 chance that a red pocket gives an eligible item. Uses Coins or Gems if no items qualify. Item prizes grant a 72-hour trial from the completed ad. Deploy the updated Firestore rules before enabling item prizes for signed-in users. Previously granted permanent items and purchases keep ownership. |

The `luck_ad_prizes` JSON and legacy `luck_ad_*_reward` and
`luck_ad_*_probability` parameters affect older app versions. The 24-pocket
wheel uses the ranges above.

### Rewarded-ad caps and cooldowns (Stage 3G)

Counted per device per IST day; only completed (rewarded) ads count.

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `win_bonus_ad_daily_cap` | Number | `10` | 0–100 | Immediate | Max post-win bonus ads per day. `0` disables. |
| `life_recovery_ad_daily_cap` | Number | `3` | 0–100 | Immediate | Max Life recovery ads per day. |
| `life_recovery_ad_cooldown_minutes` | Number | `30` | 0–1440 | Immediate | Wait between Life recovery ads. |
| `luck_ad_daily_cap` | Number | `5` | 0–100 | Immediate | Max Luck Spins per day. |
| `luck_ad_cooldown_minutes` | Number | `60` | 0–1440 | Immediate | Minutes until the next spin after a completed ad. Set to `0` for no cooldown. Daily caps still apply. |
| `rewarded_ads_daily_cap_total` | Number | `15` | 0–100 | Immediate | Shared cap across all three placements. `0` disables all rewarded ads. |

Moving the device clock back never lengthens a cooldown. Reinstalling the app or
moving the clock to a new day resets the local counts.

### Store

| Key | Type | Default | Range | Activation | Effect |
|---|---|---|---|---|---|
| `store_discounts_enabled` | Boolean | `false` | — | Immediate | Applies configured discounts and exact sale prices when enabled. List prices still apply when disabled. |
| `store_item_offers` | String (JSON) | Empty | Up to 8,192 chars | Immediate | Overrides prices and discounts for individual paid cosmetics. See the example below. |
| `store_featured_item` | String | `""` | ≤ 64 chars; must be a catalog id | Immediate | Puts a FEATURED tag on that item and lists it first in its category. Unknown ids are ignored. Ids: `board_classic_teal`, `board_deep_ocean`, `board_santa_christmas`, `cellskin_frost`, `cellskin_grassland`, `cellskin_coral_reef`, `cellskin_lava`, `avatar_robo`, `avatar_shinobi`, `avatar_demon_mage`. |
| `default_board_theme_id` | String | `board_classic_teal` | Shipped board theme ID (≤ 64 chars) | Immediate | Sets the app and board theme for players who follow the default. Use `board_santa_christmas` for Christmas or `board_deep_ocean` for Deep Ocean. Blank or unknown IDs fall back to Classic Teal. |
| `new_theme_enabled` | Boolean | `false` | — | Immediate | Lists Santa Christmas (`board_santa_christmas`) in the Store for 10 Gems. Owners can still see and equip it after the flag is turned off. |
| `gem_packs_enabled` | Boolean | `false` | — | Immediate | Shows the Store's **Get Gems** tab, which sells Gem packs for real money through Google Play. Turn it on only after the `verifyGemPurchase` Cloud Function is deployed and the Play Console products exist (see `docs/GEM_PURCHASES.md`). Turning it off hides the tab, but purchases already paid for are still finished and their Gems added. |
| `gem_packs_catalog` | String (JSON) | Empty (built-in packs) | Up to 4,096 chars, 10 packs | Immediate | Which Gem packs the **Get Gems** tab sells and how many Gems each adds. The `verifyGemPurchase` function reads the same value, so it grants what the app shows. Prices stay in Play Console. Format, rules and examples: `docs/GEM_PURCHASES.md`. Don't add conditions to this parameter: the server only reads its default value. |

Use `store_item_offers` to configure normal prices and save discount values. Set `store_discounts_enabled` to `true` to activate the saved discounts. Turning it off restores the normal prices without clearing the offers.

```json
{
  "board_santa_christmas": {"price_gems": 10, "discount_percent": 30},
  "board_deep_ocean": {"price_gems": 12, "final_price_gems": 8},
  "cellskin_frost": {"discount_percent": 25},
  "avatar_robo": {"price_gems": 18}
}
```

- `price_gems` changes the list price (0–1,000). Omit it to use the catalog price.
- `discount_percent` takes 0–100 off the list price. The final charge is rounded
  up to a whole Gem. `final_price_gems` sets an exact final charge instead and
  takes precedence when it is between zero and the list price.
- A paid cosmetic priced at zero can be claimed permanently during the offer.
  Unknown IDs and invalid values fall back to normal catalog pricing. Purchases
  use the existing client-side Store settlement flow.

The configured default is available for free while active, even if its Store
release flag is off. This does not grant ownership. Explicit saved choices,
including Classic Teal, take precedence. **Reset to default look** clears the
saved theme choice so future changes can apply. Set the key back to
`board_classic_teal` after a seasonal event.

## Product controls to add

The controls in this section are proposals. The client needs code that reads and
applies each control before it can be operated from Firebase. Use one versioned
payload for each campaign so its time window, copy, and destination change
together. Keep persistent player benefits in an account record.

| App area | Remote Config control to add | Where it takes effect |
|---|---|---|
| Home, startup, announcements | `active_event` with an event ID, UTC start and end, title, message, and a destination selected from supported routes. Add a separate dismissible announcement for non-event notices. | Home evaluates the window on launch and foreground. A cached banner disappears when its window ends. Missing or invalid config shows the normal Home screen. |
| Gameplay and How to Play | Add a versioned event ruleset for shipped game modes, difficulty availability, and temporary public reward multipliers. | Capture the ruleset and event ID when the board starts. Show matching rules in How to Play. Keep event scores separate if rules differ from standard play. |
| Wallet and lives | Add visibility switches and explanatory copy for welcome rewards, daily gifts, and free-life events. Consider time-limited fee or refill promotions after the signed-in economy can validate them. | Show offers on Home or in Hearts. The backend supplies actual rewards, effective prices, and expiry. Preserve the existing five-heart limit until the life model and Firestore rules support changes. |
| Store and cosmetics | Add curated featured item IDs, a campaign label, and visibility for shipped cosmetics. | Store uses IDs from its catalog and preserves access for existing owners. Free cosmetics, account discounts, prices, and ownership are validated by the backend. |
| Rewarded ads | Add placement copy or a placement visibility switch as needed. Continue to use the existing ad and cap keys for public tuning. | Post-win offers use the game's captured terms. Life and Luck placement visibility can change while the app is open. Use AdMob and build configuration for ad IDs, and preserve SDK consent and earned-reward checks. |
| Achievements, celebrations, profile | Add an event badge display switch and seasonal celebration copy or artwork selection. | Use shipped assets. Persist earned event badges and milestones as account data so they remain visible after event expiry. |
| Tournament | Use the existing visibility switch for the entry and add a release-ready tournament flow. | The current tournament screen is a placeholder. A backend owns schedule, entry, standings, and prize eligibility before the event can accept players. |
| More Games and feedback | Add a curated list of shipped links and a campaign feedback entry when needed. | Validate allowed destinations and use the existing feedback screen. Keep sender identity and submission permissions in Firebase Auth and Firestore rules. |
| Settings and rating prompt | Add a rating prompt kill switch and a bounded reminder interval if release operators need to tune frequency. | Apply to future prompts. Honor a player's existing dismissal and reminder state. Keep accessibility, sound, haptics, and theme preferences player-controlled. |
| Account and offline guest mode | Add copy for online-only features or an account-service maintenance notice. | Startup still follows Android connectivity and Firebase Auth. Cached offers can be shown as informational. An offline guest cannot claim an account reward or queue a claim as a guest wallet write. |

Keep standard board dimensions, mine placement, scoring, authentication, account
deletion, sync behavior, and Firestore permissions in code or server policy. Give
event rules their own version if they need to vary. A Remote Config switch can
pause new activity while an active game or an in-flight transaction finishes
under its captured terms.

## Targeting events and granting benefits

### Public events and audience offers

Use Firebase conditions for app version, country, rollout percentage, or a
non-sensitive Analytics audience such as returning players. Use these conditions
to show different event cards or messaging. Analytics audiences can lag, and
client Remote Config values are readable by the receiving app instance. Keep
email addresses, UID lists, private support notes, and individual grant details
out of the client template. [Firebase client conditions](https://firebase.google.com/docs/remote-config/parameters/client)

The event payload should include a stable ID, supported client version, and a UTC
start and end. Keep the event disabled by default. Recheck expiry on foreground
and before acting on a displayed offer. The server uses its own clock when a
claim is submitted. Publishing may reach connected devices quickly through the
listener, while offline devices can retain older activated values.

### Free rewards and individual benefits

For a one-time gift to everybody, an audience offer, or a support grant to one
player, publish the presentation in Remote Config and keep the reward definition
and eligibility in server-managed Firestore data. For example, use a campaign
record with reward terms, an expiry, a status, and an eligibility rule, plus
private entitlement records keyed by Firebase UID for individual grants.

1. The signed-in app submits a campaign ID to a callable claiming function. The
   function uses the UID from Firebase Auth, checks App Check, and reads the
   reward terms, window, and eligibility from the server.
2. In one Firestore transaction, update the wallet or owned items, add the wallet
   ledger entry as appropriate, and record a claim keyed by campaign ID and UID.
   Retries and simultaneous claims from two devices return the same result.
3. Show success after the server confirms the claim. If the player reconnects or
   switches accounts, reload offers for the active UID. Preserve previously
   credited rewards when a campaign ends, and keep an audit record of grants.
4. Give event operators control over publishing and pausing campaigns. Restrict
   individual grants and wallet adjustments to authorized support operators.
   Review the current client-write rules before treating balances as
   server-authoritative, including how older app versions write to wallets.

[Firebase callable functions](https://firebase.google.com/docs/functions/callable) · [App Check enforcement](https://firebase.google.com/docs/app-check/cloud-functions) · [Firestore transactions](https://firebase.google.com/docs/firestore/manage-data/transactions)

Examples that fit this model

- **Weekend bonus:** Home shows the event window and CTA. A server-managed
  campaign grants a fixed Coin gift once per eligible UID.
- **New-player welcome gift:** Home shows the claim button. The server checks
  account creation or another server-recorded eligibility milestone and records
  the one-time claim. Guests see a sign-in CTA.
- **Support compensation or early access:** An operator assigns an expiring or
  permanent entitlement to one UID, and the account reads only its own benefit.

## Gaps to address before reward events

| Finding in the repository | Operational implication |
|---|---|
| Both wallet types can start at zero Coins while `minimum_start_coins` defaults to 20. | Verify a fresh account and a fresh guest can start playing before launching a welcome or gameplay event. Choose a zero-cost starting route or a trusted starter grant. |
| Guest and signed-in games use separate data paths. Existing game settlements and history can queue and retry independently. | Keep a campaign claim out of both guest flows. Validate duplicate claims, reconnect, account switching, and rollback before releasing wallet campaigns. |
| The event banner is currently text-only and has no campaign ID or expiry. | Use it for an announcement now. Implement an event window and a supported destination before relying on it for a timed CTA. |

## Recommended production rollout

1. **Public announcements first.** Use the current Home banner and existing
   promotion switches on a supported build. Publish to a test condition, verify
   online and cached behavior, then expand. Keep the prior template version handy.
2. **Timed events next.** Ship the event payload and test start and end, no fetch,
   malformed values, and older builds. Verify updates during a game leave its
   captured terms intact.
3. **Free rewards and account benefits.** Ship the claims backend, account inbox
   or claim UI, and rules together. Test duplicate and concurrent claims,
   offline/reconnect, expiry, exhausted eligibility, and account switches.
4. **Ads and economy changes.** Verify rewarded flows with test ads before
   release. Keep a reviewed prize table, caps, and a rollback value. When rolling
   back, pause new claims or offers while preserving completed grants.

## Owners

| Area | Owner |
|---|---|
| Economy values | TBD |
| Ads (flags, caps, prize table) | TBD |
| Maintenance / banner | TBD |
| Store promotion | TBD |

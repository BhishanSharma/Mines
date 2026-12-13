# Gem packs (real money)

Players buy Gems in the Store's **Get Gems** tab, through Google Play.
The tab stays hidden until the `gem_packs_enabled` Remote Config flag is on.

What's on sale is controlled remotely, without an app update:

| What | Where you change it |
|---|---|
| Price | Play Console, on each product |
| Which packs are sold, Gems per pack, bonus label, badge, order | Remote Config `gem_packs_catalog` ([details](#changing-packs-and-prices)) |
| Shop on or off | Remote Config `gem_packs_enabled` |

Until you set `gem_packs_catalog`, the app and the server use these
built-in packs:

| Play product id | Price to set in Play Console | Gems |
|---|---|---|
| `gems_500` | ₹100 | 500 |
| `gems_1300` | ₹250 | 1,300 (1,250 + 50 bonus) |
| `gems_2750` | ₹500 | 2,750 (2,500 + 250 bonus) |

Rate from plan §1.5: ₹1 = 5 Gems, with a ₹100 minimum.

## How a purchase works

1. The app opens Google Play's purchase sheet. It tags the purchase with
   the player's account id (SHA-256 of their Firebase uid).
2. Google Play takes the payment and gives the app a purchase token.
3. The app sends the token to the `verifyGemPurchase` Cloud Function. The
   function asks Google Play whether the purchase is real, paid, and made
   by this account. It looks up what the pack is worth in
   `gem_packs_catalog`; the app's own number is never trusted. Only then
   does it add the Gems to `users/{uid}.diamonds`
   and write a wallet history entry. A record in `gemPurchases/{tokenHash}`
   makes sure a purchase adds Gems only once.
4. The purchase is then consumed, so the pack can be bought again.

If the app closes, goes offline, or the payment is pending (some cash
and bank methods), the purchase stays open in Google Play. The app
finishes it the next time the player opens the Store or signs in.

Every 6 hours, `reclaimRefundedGems` asks Google Play for refunded,
cancelled and charged-back purchases from the last 30 days. It takes those
Gems back, never below zero, and adds a "Purchase refunded" history entry.

Players must be signed in to buy, because Gems are tied to the account.
The app never adds purchased Gems itself, and the Firestore rules don't
let it.

## Setup checklist (one time)

1. **Firebase Blaze plan.** Cloud Functions need it (Firebase console →
   Usage and billing).
2. **Upload a build with this code** to the Play Console internal testing
   track. Play Console only lets you create products after a build that
   uses billing is uploaded.
3. **Create the three products.** Play Console → Monetize with Play →
   Products → One-time products. Use the ids and prices above and activate
   each product. The ids must match exactly.
4. **Turn on the Google Play Android Developer API** in Google Cloud
   console for project `mines-72a34` (APIs & Services → Library).
5. **Give the functions access to Play.** The functions run as the default
   compute service account, `PROJECT_NUMBER-compute@developer.gserviceaccount.com`
   (find the project number in Firebase project settings). In Play Console →
   Users and permissions, invite that email, give it access to Mines, and
   tick **View financial data** and **Manage orders and subscriptions**.
   Access can take up to a day to start working.

   The same service account reads `gem_packs_catalog`. It usually can
   already (it has the Editor role). If the function logs say
   "Couldn't read the Gem pack catalog", open Google Cloud console → IAM,
   find that account and add the **Firebase Remote Config Viewer** role.
   Until then purchases wait; none are lost.
6. **Deploy the functions:**
   ```sh
   npm install -g firebase-tools
   firebase login
   cd functions && npm install && cd ..
   firebase deploy --only functions
   ```
   This deploys only the functions. The Firestore rules didn't change for
   this feature.
7. **Test with license testers.** Play Console → Settings → License testing:
   add your Google accounts. Install the app from the internal testing link.
   Test purchases aren't charged, and are marked `testPurchase: true` in
   `gemPurchases`.
8. **Optional: create `gem_packs_catalog`** in Remote Config if you want
   to change packs from the console (see below). Without it, the built-in
   packs are sold.
9. **Turn on `gem_packs_enabled`** in Remote Config once a test purchase
   adds Gems.

Before release, add **Purchase history** to the Play Console Data safety
form.

## Changing packs and prices

### Prices: Play Console

Google Play charges the price set on the product in Play Console
(Monetize with Play → Products → One-time products → the product →
Price). An app can't set its own price, so this can't move to Remote
Config. Edit the price there. The Store always shows Google Play's
current price, in the player's currency, so the change reaches the app
by itself, usually within a few hours.

### Packs and Gems: Remote Config `gem_packs_catalog`

Create the parameter once: Remote Config → Add parameter → key
`gem_packs_catalog`, data type **JSON**. That type makes the console reject
invalid JSON. Start from the built-in packs:

```json
[
  {"productId": "gems_500", "gems": 500},
  {"productId": "gems_1300", "gems": 1300, "bonusGems": 50},
  {"productId": "gems_2750", "gems": 2750, "bonusGems": 250}
]
```

| Field | Needed | Meaning |
|---|---|---|
| `productId` | Yes | The product id in Play Console: lowercase letters, digits, `_` and `.` |
| `gems` | Yes | Every Gem the pack adds, bonus included. A whole number from 1 to 100,000 |
| `bonusGems` | No | How much of `gems` the Store shows as "Includes +N bonus". Less than `gems` |
| `badge` | No | A short label next to the pack, such as `"Best value"`. Up to 20 characters |
| `hidden` | No | `true` stops selling the pack. Purchases already paid for still add their Gems |

- Packs show in the listed order. Up to 10 are read.
- An entry with a bad `productId` or `gems` is skipped. A bad `bonusGems`
  or `badge` is ignored and the pack still shows.
- If no entry is valid, or the parameter is empty or missing, the app and
  the server both use the built-in packs.
- A pack whose product doesn't exist or isn't active in Play Console is
  left out of the Store.
- Open apps get the change within seconds. The server gets it within a
  minute.

Keep these rules, so a player never gets fewer Gems than the Store
showed:

- **Raising `gems` is always safe. Never lower it for a pack on sale.**
  To make a pack worth less, create a new product and hide the old one.
- **Hide packs instead of deleting them.** For a payment that's still
  pending (cash or some bank transfers), the server needs the pack to know
  what it's worth. Otherwise no Gems are added and Google Play refunds the
  payment within 3 days. The three built-in packs are always honored.
- **Don't add conditions, A/B tests or personalization** to
  `gem_packs_catalog`. The server can only read the default value, so a
  player could be shown one amount and given another. The server logs a
  warning if it finds conditional values.

Examples:

- **Sale:** create `gems_1300_sale` in Play Console at ₹199, add
  `{"productId": "gems_1300_sale", "gems": 1300, "bonusGems": 50, "badge": "Sale"}`
  first in the list, and add `"hidden": true` to `gems_1300`. To end the
  sale, swap them back.
- **New pack:** create `gems_6000` in Play Console at ₹1,000, then add
  `{"productId": "gems_6000", "gems": 6000, "bonusGems": 1000, "badge": "Best value"}`.

The validation rules are in `GemPacks.kt` (core:economy) and
`functions/src/gemPacks.ts`. If you change one, change the other and its
tests.

## Checking on purchases

- `firebase functions:log` shows each grant, rejection and refund.
- `gemPurchases` in Firestore has one document per purchase: uid,
  orderId, Gems, state (`GRANTED` or `REVOKED`).
- Server tests: `cd functions && npm test`.

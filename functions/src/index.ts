/**
 * Mines backend for real-money Gem packs.
 *
 * verifyGemPurchase  - the app sends a Google Play purchase token; this checks
 *                      it with Google Play and adds the pack's Gems, exactly once.
 * reclaimRefundedGems - every 6 hours, takes back Gems from purchases Google
 *                      Play reports as refunded, cancelled or charged back.
 *
 * Gem pack values come from Remote Config (gem_packs_catalog), read with the
 * Admin SDK and cached for a minute; see gemPacks.ts.
 *
 * Firestore layout (the Admin SDK bypasses the security rules):
 *   gemPurchases/{sha256(token)}            one record per purchase; server only
 *   users/{uid}.diamonds                    the Gem balance the app shows
 *   users/{uid}/walletTransactions/{id}     the player's wallet history
 */
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getRemoteConfig } from "firebase-admin/remote-config";
import { logger } from "firebase-functions";
import { setGlobalOptions } from "firebase-functions/v2";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { androidpublisher, auth } from "@googleapis/androidpublisher";
import {
  CATALOG_PARAMETER,
  GemPack,
  PACKAGE_NAME,
  REGION,
  catalogJsonFrom,
  packIn,
  parseCatalog,
  resolveCatalog,
} from "./gemPacks.js";
import {
  PlayProductPurchase,
  decidePurchase,
  gemsToReclaim,
  parseRequest,
  tokenKey,
} from "./purchaseRules.js";

initializeApp();
setGlobalOptions({ region: REGION, maxInstances: 10 });

const db = getFirestore();

// Runs as the functions' service account, which must be invited in Play
// Console (Users and permissions) with "View financial data" and
// "Manage orders and subscriptions".
const play = androidpublisher({
  version: "v3",
  auth: new auth.GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] }),
});

const PURCHASES = "gemPurchases";
const USERS = "users";
const LEDGER = "walletTransactions";
const VOIDED_LOOKBACK_MILLIS = 30 * 24 * 60 * 60 * 1000; // the most Play allows
const CATALOG_TTL_MILLIS = 60 * 1000;

let cachedCatalog: { packs: readonly GemPack[]; loadedAt: number } | undefined;

/**
 * The Gem pack catalog from Remote Config, reloaded at most once a minute.
 * Reading it needs Remote Config read access, which the default service
 * account usually has (see docs/GEM_PURCHASES.md). If Remote Config can't
 * be reached, the last catalog read is used; with none, the purchase waits
 * rather than risk adding the wrong number of Gems.
 */
const currentCatalog = async (): Promise<readonly GemPack[]> => {
  if (cachedCatalog && Date.now() - cachedCatalog.loadedAt < CATALOG_TTL_MILLIS) return cachedCatalog.packs;

  try {
    const { json, conditional } = catalogJsonFrom(await getRemoteConfig().getTemplate());
    if (conditional) {
      logger.warn(`${CATALOG_PARAMETER} has conditional values; the server only uses its default value`);
    }
    if (json !== null && json.trim() !== "" && parseCatalog(json).length === 0) {
      logger.error(`${CATALOG_PARAMETER} has no valid pack; using the built-in packs`);
    }
    cachedCatalog = { packs: resolveCatalog(json), loadedAt: Date.now() };
    return cachedCatalog.packs;
  } catch (error) {
    if (cachedCatalog) {
      logger.warn("Couldn't refresh the Gem pack catalog; using the last one read", { error: String(error) });
      return cachedCatalog.packs;
    }
    logger.error("Couldn't read the Gem pack catalog from Remote Config", { error: String(error) });
    throw new HttpsError("unavailable", "Couldn't confirm your purchase right now. Your Gems will be added when you try again.");
  }
};

type GrantState = "GRANTED" | "REVOKED";

interface VerifyResponse {
  status: "GRANTED" | "PENDING";
  gems: number;
  alreadyGranted: boolean;
  /** False when the app should consume the purchase itself. */
  consumed: boolean;
}

const ledgerEntry = (gemsDelta: number, type: "REAL_MONEY_PURCHASE" | "PURCHASE_REFUND") => ({
  type,
  coinsDelta: 0,
  gemsDelta,
  livesDelta: 0,
  createdAtMillis: Date.now(),
  createdAt: FieldValue.serverTimestamp(),
  source: "server",
});

const httpStatusOf = (error: unknown): number | undefined => {
  const candidate = error as { status?: unknown; code?: unknown; response?: { status?: unknown } };
  for (const value of [candidate?.response?.status, candidate?.status, candidate?.code]) {
    if (typeof value === "number") return value;
  }
  return undefined;
};

/** Consumes the purchase so the player can buy the same pack again. */
const consume = async (productId: string, purchaseToken: string): Promise<boolean> => {
  try {
    await play.purchases.products.consume({ packageName: PACKAGE_NAME, productId, token: purchaseToken });
    return true;
  } catch (error) {
    // The app consumes it instead; the grant is already recorded.
    logger.warn("Couldn't consume a Gem purchase", { productId, status: httpStatusOf(error) });
    return false;
  }
};

export const verifyGemPurchase = onCall(async (request): Promise<VerifyResponse> => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in to buy Gems.");

  const input = parseRequest(request.data);
  if (!input) throw new HttpsError("invalid-argument", "That purchase couldn't be read.");
  const { productId, purchaseToken } = input;

  const purchaseRef = db.collection(PURCHASES).doc(tokenKey(purchaseToken));

  // A purchase that was already granted needs no call to Google Play.
  const existing = await purchaseRef.get();
  if (existing.exists) {
    if (existing.get("uid") !== uid) {
      throw new HttpsError("permission-denied", "This purchase belongs to a different account.");
    }
    if (existing.get("state") === "REVOKED") {
      throw new HttpsError("failed-precondition", "This purchase was refunded, so its Gems were removed.");
    }
    const consumed = existing.get("consumed") === true || (await consume(productId, purchaseToken));
    if (consumed && existing.get("consumed") !== true) await purchaseRef.update({ consumed: true });
    return { status: "GRANTED", gems: existing.get("gems"), alreadyGranted: true, consumed };
  }

  const pack = packIn(await currentCatalog(), productId);
  if (!pack) {
    // Never acknowledged, so Google Play refunds it within 3 days.
    logger.warn("Purchase of a product that isn't in the Gem pack catalog", { uid, productId });
    throw new HttpsError(
      "invalid-argument",
      "That Gem pack isn't sold anymore, so no Gems were added. Google Play will refund the payment.",
    );
  }

  let purchase: PlayProductPurchase;
  try {
    const response = await play.purchases.products.get({
      packageName: PACKAGE_NAME,
      productId,
      token: purchaseToken,
    });
    purchase = response.data;
  } catch (error) {
    const status = httpStatusOf(error);
    logger.warn("Google Play purchase lookup failed", { uid, productId, status });
    if (status === 400 || status === 404 || status === 410) {
      throw new HttpsError("invalid-argument", "Google Play doesn't recognise this purchase.");
    }
    throw new HttpsError("unavailable", "Couldn't reach Google Play. Your Gems will be added when you try again.");
  }

  const decision = decidePurchase(purchase, uid, pack);
  if (decision.kind === "pending") {
    return { status: "PENDING", gems: 0, alreadyGranted: false, consumed: false };
  }
  if (decision.kind === "reject") {
    logger.warn("Gem purchase rejected", { uid, productId, orderId: purchase.orderId, reason: decision.code });
    throw new HttpsError(decision.code, decision.message);
  }

  const userRef = db.collection(USERS).doc(uid);
  const ledgerRef = userRef.collection(LEDGER).doc(`iap-${purchaseRef.id}`);

  const granted = await db.runTransaction(async (transaction) => {
    const record = await transaction.get(purchaseRef);
    if (record.exists) {
      // Another call granted it between our read and this transaction.
      if (record.get("uid") !== uid) {
        throw new HttpsError("permission-denied", "This purchase belongs to a different account.");
      }
      return { gems: record.get("gems") as number, alreadyGranted: true };
    }

    const user = await transaction.get(userRef);
    if (!user.exists) {
      throw new HttpsError("failed-precondition", "Your account is still being set up. Try again in a moment.");
    }

    transaction.update(userRef, { diamonds: FieldValue.increment(decision.gems) });
    transaction.set(ledgerRef, ledgerEntry(decision.gems, "REAL_MONEY_PURCHASE"));
    transaction.set(purchaseRef, {
      uid,
      productId,
      orderId: purchase.orderId ?? null,
      gems: decision.gems,
      quantity: decision.quantity,
      testPurchase: purchase.purchaseType === 0,
      purchaseTimeMillis: Number(purchase.purchaseTimeMillis ?? 0),
      state: "GRANTED" satisfies GrantState,
      consumed: false,
      grantedAt: FieldValue.serverTimestamp(),
    });
    return { gems: decision.gems, alreadyGranted: false };
  });

  logger.info("Gem purchase granted", {
    uid,
    productId,
    orderId: purchase.orderId,
    gems: granted.gems,
    test: purchase.purchaseType === 0,
  });

  const consumed = purchase.consumptionState === 1 || (await consume(productId, purchaseToken));
  if (consumed) await purchaseRef.update({ consumed: true });

  return { status: "GRANTED", gems: granted.gems, alreadyGranted: granted.alreadyGranted, consumed };
});

/** Takes back the Gems of one voided purchase. Safe to run more than once. */
const reclaim = async (
  purchaseToken: string,
  details: { orderId?: string | null; voidedReason?: number | null; voidedSource?: number | null },
): Promise<void> => {
  const purchaseRef = db.collection(PURCHASES).doc(tokenKey(purchaseToken));

  const taken = await db.runTransaction(async (transaction) => {
    const record = await transaction.get(purchaseRef);
    if (!record.exists || record.get("state") !== "GRANTED") return null;

    const uid = record.get("uid") as string;
    const userRef = db.collection(USERS).doc(uid);
    const user = await transaction.get(userRef);

    let gemsTaken = 0;
    if (user.exists) {
      const balance = Number(user.get("diamonds") ?? 0);
      gemsTaken = gemsToReclaim(Number(record.get("gems") ?? 0), balance);
      if (gemsTaken > 0) {
        transaction.update(userRef, { diamonds: balance - gemsTaken });
        transaction.set(
          userRef.collection(LEDGER).doc(`iap-refund-${purchaseRef.id}`),
          ledgerEntry(-gemsTaken, "PURCHASE_REFUND"),
        );
      }
    }

    transaction.update(purchaseRef, {
      state: "REVOKED" satisfies GrantState,
      gemsReclaimed: gemsTaken,
      voidedReason: details.voidedReason ?? null,
      voidedSource: details.voidedSource ?? null,
      revokedAt: FieldValue.serverTimestamp(),
    });
    return { uid, gemsTaken };
  });

  if (taken) logger.info("Refunded Gem purchase revoked", { ...taken, orderId: details.orderId });
};

export const reclaimRefundedGems = onSchedule(
  { schedule: "every 6 hours", timeZone: "Asia/Kolkata", retryCount: 1 },
  async () => {
    let pageToken: string | undefined;
    let checked = 0;
    do {
      const response = await play.purchases.voidedpurchases.list({
        packageName: PACKAGE_NAME,
        startTime: String(Date.now() - VOIDED_LOOKBACK_MILLIS),
        maxResults: 1000,
        type: 0, // one-time products only
        token: pageToken,
      });
      for (const voided of response.data.voidedPurchases ?? []) {
        if (!voided.purchaseToken) continue;
        checked++;
        await reclaim(voided.purchaseToken, voided);
      }
      pageToken = response.data.tokenPagination?.nextPageToken ?? undefined;
    } while (pageToken);

    logger.info("Voided purchases checked", { checked });
  },
);

import { createHash } from "node:crypto";
import { GemPack } from "./gemPacks.js";

/** The parts of Play's ProductPurchase this backend reads. */
export interface PlayProductPurchase {
  /** 0 purchased, 1 cancelled (includes refunded), 2 pending. */
  purchaseState?: number | null;
  /** 0 not consumed yet, 1 consumed. */
  consumptionState?: number | null;
  obfuscatedExternalAccountId?: string | null;
  quantity?: number | null;
  orderId?: string | null;
  /** 0 test (license tester), 1 promo, 2 rewarded. Absent for real money. */
  purchaseType?: number | null;
  purchaseTimeMillis?: string | null;
}

export type PurchaseDecision =
  | { kind: "grant"; gems: number; quantity: number }
  | { kind: "pending" }
  | { kind: "reject"; code: "invalid-argument" | "permission-denied" | "failed-precondition"; message: string };

const HEX_64 = /^[0-9a-f]{64}$/;

const sha256Hex = (value: string): string =>
  createHash("sha256").update(value, "utf8").digest("hex");

/**
 * The id the app passes to Play as the purchase's obfuscated account id:
 * SHA-256 of the Firebase uid, as 64 lowercase hex characters. It ties each
 * purchase to the account that made it without giving Play the uid.
 * Must match PurchaseAccountId.of in core:economy.
 */
export const accountIdFor = (uid: string): string => sha256Hex(uid);

/**
 * Firestore document id for a purchase token. Tokens are long and may hold
 * characters ids can't, so the record is keyed by their SHA-256.
 */
export const tokenKey = (purchaseToken: string): string => sha256Hex(purchaseToken);

/** Reads and checks the callable's input; returns null when it's malformed. */
export const parseRequest = (
  data: unknown,
): { productId: string; purchaseToken: string } | null => {
  if (typeof data !== "object" || data === null) return null;
  const { productId, purchaseToken } = data as Record<string, unknown>;
  if (typeof productId !== "string" || typeof purchaseToken !== "string") return null;
  if (productId.length === 0 || productId.length > 100) return null;
  if (purchaseToken.length === 0 || purchaseToken.length > 4096) return null;
  return { productId, purchaseToken };
};

/**
 * Decides what a purchase Google Play confirmed is worth to the signed-in
 * player [uid]. Pure, so it can be tested without Play or Firestore.
 */
export const decidePurchase = (
  purchase: PlayProductPurchase,
  uid: string,
  pack: GemPack,
): PurchaseDecision => {
  switch (purchase.purchaseState) {
    case 0:
      break;
    case 2:
      return { kind: "pending" };
    case 1:
      return {
        kind: "reject",
        code: "failed-precondition",
        message: "This purchase was cancelled or refunded, so no Gems were added.",
      };
    default:
      return {
        kind: "reject",
        code: "invalid-argument",
        message: "Google Play didn't confirm this purchase.",
      };
  }

  // Every purchase the app starts carries the buyer's account id, so a token
  // without it, or with someone else's, can't be redeemed here.
  const accountId = purchase.obfuscatedExternalAccountId ?? "";
  if (!HEX_64.test(accountId) || accountId !== accountIdFor(uid)) {
    return {
      kind: "reject",
      code: "permission-denied",
      message: "This purchase belongs to a different account. Sign in with that account to get its Gems.",
    };
  }

  const quantity = Number.isInteger(purchase.quantity) && (purchase.quantity ?? 0) > 0
    ? (purchase.quantity as number)
    : 1;

  return { kind: "grant", gems: pack.gems * quantity, quantity };
};

/**
 * How many Gems a refund takes back: what the purchase granted, but never
 * more than the player has left. A negative balance would make every later
 * wallet write fail the Firestore rules (diamonds >= 0).
 */
export const gemsToReclaim = (granted: number, balance: number): number =>
  Math.max(0, Math.min(granted, Math.floor(balance)));

import { strict as assert } from "node:assert";
import { test } from "node:test";
import { DEFAULT_GEM_PACKS } from "../gemPacks.js";
import {
  accountIdFor,
  decidePurchase,
  gemsToReclaim,
  parseRequest,
  tokenKey,
} from "../purchaseRules.js";

const uid = "player-123";
const pack = DEFAULT_GEM_PACKS[0];
const paid = { purchaseState: 0, obfuscatedExternalAccountId: accountIdFor(uid) };

test("account id is the uid's SHA-256 in lowercase hex", () => {
  // printf 'player-123' | sha256sum. PurchaseAccountIdTest (Kotlin) checks
  // the same value, so the app and the server agree.
  assert.equal(accountIdFor(uid), "67bf2fd3025276ee4a549b54189b333a1299c280531352c948966d90bce2742e");
  assert.notEqual(accountIdFor(uid), accountIdFor("player-124"));
});

test("a paid purchase for this account grants the pack", () => {
  assert.deepEqual(decidePurchase(paid, uid, pack), { kind: "grant", gems: 500, quantity: 1 });
});

test("quantity multiplies the pack", () => {
  assert.deepEqual(decidePurchase({ ...paid, quantity: 3 }, uid, pack), {
    kind: "grant",
    gems: 1_500,
    quantity: 3,
  });
  assert.deepEqual(decidePurchase({ ...paid, quantity: 0 }, uid, pack), {
    kind: "grant",
    gems: 500,
    quantity: 1,
  });
});

test("a pending payment grants nothing yet", () => {
  assert.deepEqual(decidePurchase({ ...paid, purchaseState: 2 }, uid, pack), { kind: "pending" });
});

test("cancelled or unknown states are rejected", () => {
  assert.equal(decidePurchase({ ...paid, purchaseState: 1 }, uid, pack).kind, "reject");
  assert.equal(decidePurchase({ ...paid, purchaseState: null }, uid, pack).kind, "reject");
  assert.equal(decidePurchase({ ...paid, purchaseState: 7 }, uid, pack).kind, "reject");
});

test("someone else's purchase, or one without an account id, is refused", () => {
  const other = decidePurchase({ ...paid, obfuscatedExternalAccountId: accountIdFor("thief") }, uid, pack);
  assert.equal(other.kind, "reject");
  assert.equal(other.kind === "reject" && other.code, "permission-denied");

  assert.equal(decidePurchase({ purchaseState: 0 }, uid, pack).kind, "reject");
  assert.equal(decidePurchase({ ...paid, obfuscatedExternalAccountId: uid }, uid, pack).kind, "reject");
});

test("requests must carry a product id and a token", () => {
  assert.deepEqual(parseRequest({ productId: "gems_500", purchaseToken: "abc" }), {
    productId: "gems_500",
    purchaseToken: "abc",
  });
  assert.equal(parseRequest(null), null);
  assert.equal(parseRequest("gems_500"), null);
  assert.equal(parseRequest({ productId: "gems_500" }), null);
  assert.equal(parseRequest({ productId: "", purchaseToken: "abc" }), null);
  assert.equal(parseRequest({ productId: "gems_500", purchaseToken: "x".repeat(5000) }), null);
  assert.equal(parseRequest({ productId: 5, purchaseToken: "abc" }), null);
});

test("purchase records are keyed by a stable token hash", () => {
  assert.equal(tokenKey("token-a"), tokenKey("token-a"));
  assert.notEqual(tokenKey("token-a"), tokenKey("token-b"));
  assert.match(tokenKey("a/b.c"), /^[0-9a-f]{64}$/);
});

test("a refund takes back what it can without going below zero", () => {
  assert.equal(gemsToReclaim(500, 800), 500);
  assert.equal(gemsToReclaim(500, 120), 120);
  assert.equal(gemsToReclaim(500, 0), 0);
  assert.equal(gemsToReclaim(500, -3), 0);
});

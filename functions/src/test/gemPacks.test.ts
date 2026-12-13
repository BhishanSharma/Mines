import { strict as assert } from "node:assert";
import { test } from "node:test";
import {
  DEFAULT_GEM_PACKS,
  catalogJsonFrom,
  packIn,
  parseCatalog,
  resolveCatalog,
} from "../gemPacks.js";

// GemPacksTest.kt (core:economy) checks the same catalogs, so the app shows
// what the server grants.

test("built-in packs follow the plan rate of ₹1 = 5 Gems, plus bonus", () => {
  assert.deepEqual(
    DEFAULT_GEM_PACKS.map((pack) => [pack.productId, pack.gems]),
    [
      ["gems_500", 500],
      ["gems_1300", 1_300],
      ["gems_2750", 2_750],
    ],
  );
});

test("no usable catalog means the built-in packs", () => {
  for (const json of [null, undefined, "", "   ", "not json", "{}", '{"gems_500":500}', "[]", "[1,2]"]) {
    assert.deepEqual(parseCatalog(json), [], String(json));
    assert.equal(resolveCatalog(json), DEFAULT_GEM_PACKS, String(json));
  }
  const tooLong = `[${'{"productId":"gems_500","gems":500},'.repeat(200)}{"productId":"gems_500","gems":500}]`;
  assert.deepEqual(parseCatalog(tooLong), []);
});

test("a remote catalog replaces the built-in packs, in its order", () => {
  const json = `[
    {"productId":"gems_2750","gems":3000,"bonusGems":500,"badge":"Sale"},
    {"productId":"gems_500","gems":500},
    {"productId":"gems_5000.v2","gems":5500,"hidden":true}
  ]`;
  assert.deepEqual(parseCatalog(json), [
    { productId: "gems_2750", gems: 3_000 },
    { productId: "gems_500", gems: 500 },
    // Hidden packs are still worth their Gems; only the app hides them.
    { productId: "gems_5000.v2", gems: 5_500 },
  ]);
});

test("invalid entries are skipped and the first valid entry per product wins", () => {
  const json = `[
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
  ]`;
  assert.deepEqual(parseCatalog(json), [{ productId: "gems_500", gems: 500 }]);
});

test("whole numbers written as decimals count", () => {
  assert.deepEqual(parseCatalog('[{"productId":"gems_1000","gems":1e3}]'), [
    { productId: "gems_1000", gems: 1_000 },
  ]);
});

test("only the first 10 entries are read", () => {
  const entries = Array.from({ length: 11 }, (_, index) => `{"productId":"gems_${index}","gems":${index + 1}}`);
  const packs = parseCatalog(`[${entries.join(",")}]`);
  assert.equal(packs.length, 10);
  assert.equal(packs.at(-1)?.productId, "gems_9");
});

test("text after the JSON makes the catalog unusable", () => {
  assert.deepEqual(parseCatalog('[{"productId":"gems_500","gems":600}] x'), []);
});

test("a purchase is valued by the catalog, then by the built-in packs", () => {
  const catalog = parseCatalog('[{"productId":"gems_500","gems":600},{"productId":"gems_9000","gems":9000}]');
  assert.equal(packIn(catalog, "gems_500")?.gems, 600);
  assert.equal(packIn(catalog, "gems_9000")?.gems, 9_000);
  // Left the catalog, but a pending payment for it must still add Gems.
  assert.equal(packIn(catalog, "gems_1300")?.gems, 1_300);
  assert.equal(packIn(catalog, "gems_99999"), undefined);
  assert.equal(packIn(catalog, "constructor"), undefined);
  assert.equal(packIn(catalog, "__proto__"), undefined);
});

test("the catalog is read from the template's default value, top level or in a group", () => {
  const value = '[{"productId":"gems_500","gems":600}]';

  assert.deepEqual(
    catalogJsonFrom({ parameters: { gem_packs_catalog: { defaultValue: { value } } } }),
    { json: value, conditional: false },
  );
  assert.deepEqual(
    catalogJsonFrom({
      parameters: {},
      parameterGroups: { Store: { parameters: { gem_packs_catalog: { defaultValue: { value } } } } },
    }),
    { json: value, conditional: false },
  );
  assert.deepEqual(
    catalogJsonFrom({ parameters: { gem_packs_catalog: { defaultValue: { useInAppDefault: true } } } }),
    { json: null, conditional: false },
  );
  assert.deepEqual(catalogJsonFrom({ parameters: {}, parameterGroups: {} }), { json: null, conditional: false });
  assert.deepEqual(
    catalogJsonFrom({
      parameters: {
        gem_packs_catalog: { defaultValue: { value }, conditionalValues: { India: { value: "[]" } } },
      },
    }),
    { json: value, conditional: true },
  );
});

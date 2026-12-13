/**
 * Gem packs sold through Google Play (plan §1.5: Gems only, ₹100 minimum,
 * ₹1 = 5 Gems, with a bonus on the bigger packs).
 *
 * The catalog lives in Remote Config (`gem_packs_catalog`), so packs can be
 * added, hidden or re-valued without an app update. The app shows the same
 * catalog (GemPacks.kt in core:economy, same validation rules), but only this
 * server decides how many Gems a purchase adds: a client can't ask for more.
 * Prices are set on the products in Play Console, never here.
 */
export interface GemPack {
  readonly productId: string;
  readonly gems: number;
}

/** The Remote Config parameter that holds the catalog as a JSON array. */
export const CATALOG_PARAMETER = "gem_packs_catalog";

/** Used whenever Remote Config has no valid catalog. Keep in step with GemPacks.defaults. */
export const DEFAULT_GEM_PACKS: readonly GemPack[] = [
  { productId: "gems_500", gems: 500 }, // ₹100
  { productId: "gems_1300", gems: 1_300 }, // ₹250, 1,250 + 50 bonus
  { productId: "gems_2750", gems: 2_750 }, // ₹500, 2,500 + 250 bonus
];

export const MAX_PACKS = 10;
export const MAX_GEMS_PER_PACK = 100_000;
export const MAX_CATALOG_LENGTH = 4_096;

/** Play Console's rule for product ids: lowercase letters, digits, `_` and `.`. */
const PRODUCT_ID = /^[a-z0-9][a-z0-9_.]{0,99}$/;

/**
 * The valid packs in a catalog JSON value, in order. Only the first
 * [MAX_PACKS] entries are read; an entry needs a valid `productId` and a
 * whole-number `gems` from 1 to [MAX_GEMS_PER_PACK], and the first valid entry
 * for a product id wins. Returns [] for anything that isn't a usable array.
 *
 * `bonusGems`, `badge` and `hidden` only change how the app shows a pack,
 * so the server ignores them: a hidden pack still adds its Gems.
 */
export const parseCatalog = (json: string | null | undefined): GemPack[] => {
  const text = json?.trim() ?? "";
  if (text.length === 0 || text.length > MAX_CATALOG_LENGTH) return [];

  let root: unknown;
  try {
    root = JSON.parse(text);
  } catch {
    return [];
  }
  if (!Array.isArray(root)) return [];

  const packs: GemPack[] = [];
  const seen = new Set<string>();
  for (const entry of root.slice(0, MAX_PACKS)) {
    if (typeof entry !== "object" || entry === null || Array.isArray(entry)) continue;
    const { productId, gems } = entry as Record<string, unknown>;
    if (typeof productId !== "string" || !PRODUCT_ID.test(productId)) continue;
    if (typeof gems !== "number" || !Number.isInteger(gems) || gems < 1 || gems > MAX_GEMS_PER_PACK) continue;
    if (seen.has(productId)) continue;
    seen.add(productId);
    packs.push({ productId, gems });
  }
  return packs;
};

/** The catalog in force: the valid remote packs, or the built-in ones when there are none. */
export const resolveCatalog = (json: string | null | undefined): readonly GemPack[] => {
  const packs = parseCatalog(json);
  return packs.length > 0 ? packs : DEFAULT_GEM_PACKS;
};

/**
 * What a purchase of [productId] is worth. A built-in pack taken out of the
 * catalog still counts, so a payment that was pending when it left is honoured.
 */
export const packIn = (catalog: readonly GemPack[], productId: string): GemPack | undefined =>
  catalog.find((pack) => pack.productId === productId) ??
  DEFAULT_GEM_PACKS.find((pack) => pack.productId === productId);

/** The parts of a Remote Config template the catalog lookup reads. */
interface TemplateParameter {
  defaultValue?: object;
  conditionalValues?: Record<string, unknown>;
}
export interface CatalogTemplate {
  parameters?: Record<string, TemplateParameter>;
  parameterGroups?: Record<string, { parameters?: Record<string, TemplateParameter> }>;
}

/**
 * The catalog's default value in a Remote Config template, wherever the
 * parameter sits (top level or a group). json is null when the parameter is
 * missing or uses the in-app default. conditional is true when it also has
 * conditional values: the server can't evaluate those, so it always uses the
 * default value, and the app could show something else.
 */
export const catalogJsonFrom = (
  template: CatalogTemplate,
): { json: string | null; conditional: boolean } => {
  const parameter =
    template.parameters?.[CATALOG_PARAMETER] ??
    Object.values(template.parameterGroups ?? {})
      .map((group) => group.parameters?.[CATALOG_PARAMETER])
      .find((candidate) => candidate !== undefined);

  const value = (parameter?.defaultValue ?? {}) as { value?: unknown };
  return {
    json: typeof value.value === "string" ? value.value : null,
    conditional: Object.keys(parameter?.conditionalValues ?? {}).length > 0,
  };
};

/** The Play Store package these products belong to. */
export const PACKAGE_NAME = "com.genoma.mines";

/** Where the functions run; the app calls this region (GemPurchaseVerifier.kt). */
export const REGION = "asia-south1";

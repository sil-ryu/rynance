import type { Category } from "./types";

/** Keyword → category. Ordered: first match wins. Tuned for Turkey. */
const RULES: [RegExp, Category][] = [
  [/MAA[SŞ]|SALARY|UCRET|ÜCRET|BORDRO/i, "INCOME"],
  [/YEMEKSEPETI|YEMEK SEPETI|GETIR ?YEMEK|TRENDYOL ?(YEMEK|GO)|MIGROS ?YEMEK/i, "FOOD_DELIVERY"],
  [/GETIR|MIGROS|\bBIM\b|A101|SOK MARKET|CARREFOUR|MACROCENTER|FILE MARKET/i, "GROCERIES"],
  [/TRENDYOL|HEPSIBURADA|AMAZON|\bN11\b|CICEKSEPETI|ZARA|LC ?WAIKIKI|DEFACTO|KOTON|IKEA|TEKNOSA|MEDIAMARKT|VATAN/i, "SHOPPING"],
  [/STARBUCKS|KAHVE|CAFE|KAFE|RESTORAN|RESTAURANT|BURGER|PIZZA|DOMINOS|MCDONALD|\bKFC\b|POPEYES|SIMIT/i, "DINING"],
  [/STEAM|PLAYSTATION|\bPSN\b|XBOX|EPIC ?GAMES|RIOT|VALORANT|PUBG|NINTENDO/i, "GAMING"],
  [/NETFLIX|SPOTIFY|YOUTUBE|DISNEY|EXXEN|BLUTV|APPLE\.COM|ICLOUD|CHATGPT|CLAUDE/i, "SUBSCRIPTIONS"],
  [/SINEMA|CINEMA|CINEMAXIMUM|BILETIX|PASSO|KONSER|TIYATRO/i, "ENTERTAINMENT"],
  [/ISTANBULKART|IETT|METRO|MARMARAY|UBER|BITAKSI|TAKSI|MARTI|OPET|SHELL|PETROL OFISI/i, "TRANSPORT"],
  [/\bTHY\b|TURK HAVA|PEGASUS|AJET|OTEL|HOTEL|BOOKING|AIRBNB|OBILET|ENUYGUN/i, "TRAVEL"],
  [/\bKIRA\b|\bRENT\b/i, "RENT"],
  [/ENERJISA|IGDAS|ISKI|ELEKTRIK|DOGALGAZ|TURKCELL|VODAFONE|TURK TELEKOM|SUPERONLINE|FATURA/i, "BILLS"],
  [/ECZANE|HASTANE|HOSPITAL|KLINIK|DOKTOR|PHARMACY/i, "HEALTH"],
  [/UDEMY|COURSERA|KITAP|KIRTASIYE|UNIVERSITE|OKUL/i, "EDUCATION"],
  [/HAVALE|\bEFT\b|\bFAST\b|TRANSFER/i, "TRANSFER"],
];

export interface Categorized {
  merchant: string;
  category: Category;
}

/** Words that never identify a merchant (domains, legal suffixes, card-terminal prefixes). */
const NOISE = new Set(["COM", "TR", "WWW", "AS", "LTD", "STI", "POS"]);

/**
 * Normalised merchant key used for learned rules: first two meaningful words.
 * Pure numbers (terminal ids, dates) are dropped; brand names like A101 are kept.
 */
export function merchantKey(description: string): string {
  return description
    .toUpperCase()
    .replace(/[*#/\\.,_-]+/g, " ")
    .split(/\s+/)
    .filter((w) => w && !/^\d+$/.test(w) && !NOISE.has(w))
    .slice(0, 2)
    .join(" ");
}

/** Learned rules (from the user recategorising) win over the built-in keyword rules. */
export function categorize(
  description: string,
  amountMinor: number,
  learned: ReadonlyMap<string, Category> = new Map(),
): Categorized {
  const key = merchantKey(description);
  const merchant = titleCase(key) || "Unknown";
  const taught = learned.get(key);
  if (taught) return { merchant, category: taught };
  for (const [re, category] of RULES) {
    if (re.test(description)) return { merchant, category };
  }
  return { merchant, category: amountMinor > 0 ? "INCOME" : "OTHER" };
}

function titleCase(s: string): string {
  return s.toLowerCase().replace(/(^|\s)\S/g, (c) => c.toUpperCase());
}

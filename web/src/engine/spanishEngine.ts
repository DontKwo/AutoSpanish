export interface DictionaryEntry {
  id: number;
  spanish: string;
  lower: string;
  unaccented: string;
  pos: string;
  english: string[];
  gender?: string | null;
  plural?: string | null;
  feminine?: string | null;
  masculine?: string | null;
  invariable?: boolean;
  conjugations?: Record<string, string[]>;
  synonyms?: string[];
  examples?: string[];
}

export interface CoreWord {
  spanish: string;
  english: string[];
  pos: string;
}

export interface FalseFriend {
  spanish: string;
  lookLikeEnglish: string;
  actualMeaning: string;
  note: string;
}

export interface PrepositionPairing {
  verb: string;
  preposition: string;
  meaning: string;
}

export interface RegionalVariant {
  latam: string;
  spain: string;
  note: string;
}

export interface SerEstarEntry {
  word: string;
  ser: string;
  estar: string;
}

export interface IrregularVerbSpec {
  type?: string;
  tenses?: string[];
  present?: string[];
  preterite?: string[];
  imperfect?: string[];
  future?: string[];
  english?: string[];
}

export interface GrammarAssets {
  coreWords: CoreWord[];
  falseFriends: FalseFriend[];
  irregularVerbs: Record<string, IrregularVerbSpec>;
  pairings: PrepositionPairing[];
  regional: RegionalVariant[];
  serEstar: SerEstarEntry[];
}

export interface StudyCard {
  id: string;
  spanish: string;
  english: string[];
  pos: string;
  gender: string | null;
  plural: string | null;
  listId: string;
  conjugations: Record<string, string[]>;
  falseFriend: FalseFriend | null;
  serEstar: SerEstarEntry | null;
  regional: RegionalVariant | null;
  prepositions: PrepositionPairing[];
  examples: string[];
  ease: number;
  intervalDays: number;
  repetitions: number;
  dueAtMs: number;
}

export interface WordList {
  id: string;
  name: string;
}

export type ReviewRating = "again" | "hard" | "good" | "easy";

const NUM_SHARDS = 128;
const PRONOUN_KEYS = ["yo", "tú", "él/ella", "nosotros", "vosotros", "ellos/ellas"];

export function stripAccents(input: string): string {
  return input
    .normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .trim();
}

export function shardIdForToken(token: string): string {
  const bytes = new TextEncoder().encode(stripAccents(token));
  let acc = 0x811c9dc5;
  for (const byte of bytes) {
    acc = Math.imul(acc ^ byte, 0x01000193) >>> 0;
  }
  return (acc % NUM_SHARDS).toString(16).padStart(2, "0");
}

export function inferSpanishGender(spanish: string, explicitGender?: string | null): string | null {
  if (explicitGender === "m" || explicitGender === "f") {
    return explicitGender;
  }
  const clean = spanish.trim().toLowerCase();
  if (!clean) {
    return null;
  }
  if (clean.endsWith("ción") || clean.endsWith("sión") || clean.endsWith("dad") || clean.endsWith("tad") || clean.endsWith("tud") || clean.endsWith("a")) {
    return clean.endsWith("ma") && clean.length > 4 ? "m" : "f";
  }
  if (clean.endsWith("o") || clean.endsWith("aje") || clean.endsWith("or")) {
    return "m";
  }
  return null;
}

export function conjugateSpanishVerb(
  infinitive: string,
  irregularMap: Record<string, IrregularVerbSpec>,
): Record<string, string[]> {
  const base = infinitive.trim().toLowerCase();
  const irreg = irregularMap[base];
  if (irreg) {
    const out: Record<string, string[]> = {};
    if (irreg.present) out.present = irreg.present;
    if (irreg.preterite) out.preterite = irreg.preterite;
    if (irreg.imperfect) out.imperfect = irreg.imperfect;
    if (irreg.future) out.future = irreg.future;
    if (Object.keys(out).length > 0) {
      return out;
    }
  }
  if (base.length < 3) {
    return {};
  }
  const stem = base.slice(0, -2);
  const ending = base.slice(-2);
  if (ending === "ar") {
    return {
      present: [`${stem}o`, `${stem}as`, `${stem}a`, `${stem}amos`, `${stem}áis`, `${stem}an`],
      preterite: [`${stem}é`, `${stem}aste`, `${stem}ó`, `${stem}amos`, `${stem}asteis`, `${stem}aron`],
      imperfect: [`${stem}aba`, `${stem}abas`, `${stem}aba`, `${stem}ábamos`, `${stem}abais`, `${stem}aban`],
      future: [`${base}é`, `${base}ás`, `${base}á`, `${base}emos`, `${base}éis`, `${base}án`],
    };
  }
  if (ending === "er") {
    return {
      present: [`${stem}o`, `${stem}es`, `${stem}e`, `${stem}emos`, `${stem}éis`, `${stem}en`],
      preterite: [`${stem}í`, `${stem}iste`, `${stem}ió`, `${stem}imos`, `${stem}isteis`, `${stem}ieron`],
      imperfect: [`${stem}ía`, `${stem}ías`, `${stem}ía`, `${stem}íamos`, `${stem}íais`, `${stem}ían`],
      future: [`${base}é`, `${base}ás`, `${base}á`, `${base}emos`, `${base}éis`, `${base}án`],
    };
  }
  if (ending === "ir") {
    return {
      present: [`${stem}o`, `${stem}es`, `${stem}e`, `${stem}imos`, `${stem}ís`, `${stem}en`],
      preterite: [`${stem}í`, `${stem}iste`, `${stem}ió`, `${stem}imos`, `${stem}isteis`, `${stem}ieron`],
      imperfect: [`${stem}ía`, `${stem}ías`, `${stem}ía`, `${stem}íamos`, `${stem}íais`, `${stem}ían`],
      future: [`${base}é`, `${base}ás`, `${base}á`, `${base}emos`, `${base}éis`, `${base}án`],
    };
  }
  return {};
}

export function pronounRows(forms: string[]): Array<{ pronoun: string; form: string }> {
  return PRONOUN_KEYS.map((pronoun, idx) => ({ pronoun, form: forms[idx] ?? "" }));
}

export function scheduleNextReview(card: StudyCard, rating: ReviewRating, nowMs: number = Date.now()): StudyCard {
  const grade = rating === "again" ? 1 : rating === "hard" ? 3 : rating === "good" ? 4 : 5;
  let reps = card.repetitions;
  let interval = card.intervalDays;
  let ease = card.ease;

  if (grade < 3) {
    reps = 0;
    interval = 1;
  } else {
    if (reps === 0) interval = 1;
    else if (reps === 1) interval = 6;
    else interval = Math.max(1, Math.round(interval * ease));
    reps += 1;
  }

  ease = Math.max(1.3, ease + (0.1 - (5 - grade) * (0.08 + (5 - grade) * 0.02)));
  const bonusFactor = rating === "easy" ? 1.3 : rating === "hard" ? 0.8 : 1.0;
  const finalDays = Math.max(1, Math.round(interval * bonusFactor));
  return {
    ...card,
    repetitions: reps,
    intervalDays: finalDays,
    ease: Number(ease.toFixed(2)),
    dueAtMs: nowMs + finalDays * 86_400_000,
  };
}

export function checkTypedAnswer(expected: string, typed: string): { exact: boolean; near: boolean } {
  const expClean = expected.trim().toLowerCase();
  const gotClean = typed.trim().toLowerCase();
  if (!gotClean) {
    return { exact: false, near: false };
  }
  if (expClean === gotClean) {
    return { exact: true, near: true };
  }
  return { exact: false, near: stripAccents(expClean) === stripAccents(gotClean) };
}

export function extractUniqueSpanishTokens(paragraph: string): string[] {
  const matches = paragraph.match(/[\p{L}]+/gu) ?? [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const tok of matches) {
    const clean = tok.toLowerCase();
    if (clean.length >= 2 && !seen.has(clean)) {
      seen.add(clean);
      out.push(clean);
    }
  }
  return out;
}

export function buildStudyCard(entry: DictionaryEntry, assets: GrammarAssets, listId: string): StudyCard {
  const cleanLower = stripAccents(entry.spanish);
  const conj = entry.conjugations && Object.keys(entry.conjugations).length > 0
    ? entry.conjugations
    : entry.pos.toUpperCase() === "VERB"
      ? conjugateSpanishVerb(entry.spanish, assets.irregularVerbs)
      : {};
  const gender = entry.pos.toUpperCase() === "NOUN" ? inferSpanishGender(entry.spanish, entry.gender) : null;
  const falseFriend = assets.falseFriends.find((ff) => stripAccents(ff.spanish) === cleanLower) ?? null;
  const serEstar = assets.serEstar.find((se) => stripAccents(se.word) === cleanLower) ?? null;
  const regional = assets.regional.find((rv) => stripAccents(rv.latam) === cleanLower || stripAccents(rv.spain) === cleanLower) ?? null;
  const prepositions = assets.pairings.filter((pp) => stripAccents(pp.verb) === cleanLower);

  return {
    id: `${cleanLower}-${Date.now()}-${Math.random().toString(16).slice(2, 6)}`,
    spanish: entry.spanish,
    english: entry.english,
    pos: entry.pos,
    gender,
    plural: entry.plural ?? null,
    listId,
    conjugations: conj,
    falseFriend,
    serEstar,
    regional,
    prepositions,
    examples: entry.examples ?? [],
    ease: 2.5,
    intervalDays: 0,
    repetitions: 0,
    dueAtMs: Date.now(),
  };
}

export function exportCardsToCsv(cards: StudyCard[]): string {
  const header = "Spanish,English,PartOfSpeech,Gender,Plural";
  const rows = cards.map((card) => {
    const escapeCsvCell = (rawCell: string): string => `"${rawCell.replace(/"/g, '""')}"`;
    return [
      escapeCsvCell(card.spanish),
      escapeCsvCell(card.english.join("; ")),
      escapeCsvCell(card.pos),
      escapeCsvCell(card.gender ?? ""),
      escapeCsvCell(card.plural ?? ""),
    ].join(",");
  });
  return [header, ...rows].join("\n");
}

export function exportCardsToAnkiTsv(cards: StudyCard[]): string {
  return cards
    .map((card) => {
      const genderTag = card.gender === "f" ? " [la]" : card.gender === "m" ? " [el]" : "";
      const back = `${card.english.join("; ")}${card.pos ? ` (${card.pos})` : ""}`;
      return `${card.spanish}${genderTag}\t${back}`;
    })
    .join("\n");
}

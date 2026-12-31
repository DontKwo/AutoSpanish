import initWasm, {
  initSync,
  wasm_apply_review,
  wasm_check_answer,
  wasm_conjugate,
  wasm_enrich_entry,
  wasm_export_anki_tsv,
  wasm_export_csv,
  wasm_export_docx,
  wasm_export_pdf,
  wasm_extract_paragraph,
  wasm_normalize_answer,
  wasm_shard_id,
  wasm_strip_accents,
} from "@autospanish/wasm";
import type { DictionaryEntry, ReviewRating, StudyCard } from "./types";

let wasmReadyPromise: Promise<void> | null = null;
let wasmInitialized = false;

export async function ensureSpanishWasm(wasmBytes?: BufferSource): Promise<void> {
  if (wasmInitialized) {
    return;
  }
  if (!wasmReadyPromise) {
    wasmReadyPromise = (async (): Promise<void> => {
      if (wasmBytes) {
        initSync({ module: wasmBytes });
      } else {
        await initWasm();
      }
      wasmInitialized = true;
    })();
  }
  return wasmReadyPromise;
}

export function stripAccents(input: string): string {
  return wasm_strip_accents(input).toLowerCase().trim();
}

export function shardIdForToken(token: string): string {
  return wasm_shard_id(token);
}

export function conjugateSpanishVerb(infinitive: string): Record<string, string[]> {
  const parsed = JSON.parse(wasm_conjugate(infinitive)) as {
    conjugations?: Record<string, string[]>;
  };
  return parsed.conjugations ?? {};
}

interface EnrichedPayload {
  ok?: boolean;
  spanish?: string;
  english?: string[];
  pos?: string;
  gender?: "m" | "f" | null;
  article?: string | null;
  plural?: string | null;
  counterpartForm?: string | null;
  isReflexive?: boolean;
  irregularityType?: string | null;
  conjugations?: Record<string, string[]>;
  serEstarHint?: string | null;
  falseFriendWarning?: string | null;
  synonyms?: string[];
  regionalNote?: string | null;
  prepositionPairing?: string | null;
  examples?: string[];
}

export function buildStudyCard(
  entry: DictionaryEntry,
  listId: string,
  reverseSynonyms: string[] = [],
): StudyCard {
  const coreInput = {
    spanish: entry.spanish,
    english: entry.english,
    pos: entry.pos,
    profession: false,
    feminineForm: entry.feminine ?? null,
    masculineForm: entry.masculine ?? null,
    invariable: Boolean(entry.invariable),
    gender: entry.gender ?? null,
    pluralForm: entry.plural ?? null,
    conjugationTable: entry.conjugations ?? null,
    exampleSentences: entry.examples ?? null,
    synonyms: entry.synonyms ?? null,
    antonyms: null,
  };
  const enriched = JSON.parse(
    wasm_enrich_entry(JSON.stringify(coreInput), JSON.stringify(reverseSynonyms)),
  ) as EnrichedPayload;

  return {
    id: `${stripAccents(entry.spanish)}-${Date.now()}-${Math.random().toString(16).slice(2, 6)}`,
    spanish: enriched.spanish ?? entry.spanish,
    english: enriched.english ?? entry.english,
    pos: enriched.pos ?? entry.pos,
    gender: enriched.gender ?? null,
    article: enriched.article ?? null,
    plural: enriched.plural ?? entry.plural ?? null,
    counterpartForm: enriched.counterpartForm ?? null,
    isReflexive: Boolean(enriched.isReflexive),
    irregularityType: enriched.irregularityType ?? null,
    listId,
    conjugations: enriched.conjugations ?? {},
    falseFriendWarning: enriched.falseFriendWarning ?? null,
    serEstarHint: enriched.serEstarHint ?? null,
    regionalNote: enriched.regionalNote ?? null,
    prepositionPairing: enriched.prepositionPairing ?? null,
    synonyms: enriched.synonyms ?? [],
    examples: enriched.examples ?? entry.examples ?? [],
    ease: 2.5,
    intervalDays: 0,
    repetitions: 0,
    lapseCount: 0,
    timesTried: 0,
    timesCorrect: 0,
    dueAtMs: Date.now(),
  };
}

export function scheduleNextReview(
  card: StudyCard,
  rating: ReviewRating,
  nowMs: number = Date.now(),
): StudyCard {
  const statePayload = {
    timesTried: card.timesTried,
    timesCorrect: card.timesCorrect,
    nextReviewDate: card.dueAtMs,
    intervalDays: card.intervalDays,
    easeFactor: card.ease,
    repetitions: card.repetitions,
    lapseCount: card.lapseCount,
    lastReviewedDate: null,
  };
  const updated = JSON.parse(
    wasm_apply_review(JSON.stringify(statePayload), rating, nowMs),
  ) as {
    timesTried: number;
    timesCorrect: number;
    nextReviewDate: number;
    intervalDays: number;
    easeFactor: number;
    repetitions: number;
    lapseCount: number;
  };
  return {
    ...card,
    timesTried: updated.timesTried,
    timesCorrect: updated.timesCorrect,
    repetitions: updated.repetitions,
    intervalDays: updated.intervalDays,
    ease: Number(updated.easeFactor.toFixed(2)),
    lapseCount: updated.lapseCount,
    dueAtMs: updated.nextReviewDate,
  };
}

export function isAnswerAccepted(given: string, accepted: string[]): boolean {
  return wasm_check_answer(given, JSON.stringify(accepted));
}

export function normalizeAnswer(text: string): string {
  return wasm_normalize_answer(text);
}

export function extractUniqueSpanishTokens(paragraph: string): string[] {
  return JSON.parse(wasm_extract_paragraph(paragraph)) as string[];
}

function cardsToExportPayload(cards: StudyCard[]): string {
  return JSON.stringify(
    cards.map((card) => ({
      spanish: [card.spanish],
      englishMeanings: card.english,
    })),
  );
}

export function exportCardsToCsv(cards: StudyCard[]): Uint8Array {
  return wasm_export_csv(cardsToExportPayload(cards));
}

export function exportCardsToAnkiTsv(cards: StudyCard[]): Uint8Array {
  return wasm_export_anki_tsv(cardsToExportPayload(cards));
}

export function exportCardsToDocx(title: string, cards: StudyCard[]): Uint8Array {
  return wasm_export_docx(title, cardsToExportPayload(cards));
}

export function exportCardsToPdf(title: string, cards: StudyCard[]): Uint8Array {
  return wasm_export_pdf(title, cardsToExportPayload(cards));
}

import { wasm_resolve_sense } from "@autospanish/wasm";
import { shardIdForToken, stripAccents } from "./spanishEngine";
import type { DictionaryEntry, TauriWindow } from "./types";

interface ShardPayload {
  entries?: DictionaryEntry[];
  inflections?: Record<string, DictionaryEntry[]>;
  english?: Record<string, DictionaryEntry[]>;
  exactByUnaccented?: Map<string, DictionaryEntry[]>;
}

interface CoreWord {
  spanish: string;
  english: string[];
  pos: string;
}

const shardCache = new Map<string, ShardPayload>();
const queryCache = new Map<string, DictionaryEntry[]>();
let coreWordsCache: Promise<CoreWord[]> | null = null;

export function hasTauriDesktop(): boolean {
  return typeof window !== "undefined" && Boolean((window as TauriWindow).__TAURI_INTERNALS__?.invoke);
}

async function callTauri<T>(method: string, params: Record<string, unknown>): Promise<T | null> {
  const tauri = (window as TauriWindow).__TAURI_INTERNALS__;
  if (!tauri?.invoke) {
    return null;
  }
  const raw = await tauri.invoke("spanish_api", {
    method,
    paramsJson: JSON.stringify(params),
  });
  return JSON.parse(raw) as T;
}

async function fetchJson<T>(
  url: string,
  fallback: T,
  onLoading?: (busy: boolean) => void,
): Promise<T> {
  onLoading?.(true);
  try {
    const resp = await fetch(url);
    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status} for ${url}`);
    }
    return (await resp.json()) as T;
  } catch (err: unknown) {
    if (err instanceof Error) {
      return fallback;
    }
    return fallback;
  } finally {
    onLoading?.(false);
  }
}

export async function loadCoreWords(onLoading?: (busy: boolean) => void): Promise<CoreWord[]> {
  if (!coreWordsCache) {
    coreWordsCache = fetchJson<CoreWord[]>("./assets/core_words.json", [], onLoading);
  }
  return coreWordsCache;
}

async function loadShard(token: string, onLoading?: (busy: boolean) => void): Promise<ShardPayload> {
  const sid = shardIdForToken(token);
  const cached = shardCache.get(sid);
  if (cached) {
    return cached;
  }
  const payload = await fetchJson<ShardPayload>(`./dict/${sid}.json`, {}, onLoading);
  const exactMap = new Map<string, DictionaryEntry[]>();
  for (const entry of payload.entries ?? []) {
    const bucket = exactMap.get(entry.unaccented);
    if (bucket) {
      bucket.push(entry);
    } else {
      exactMap.set(entry.unaccented, [entry]);
    }
  }
  payload.exactByUnaccented = exactMap;
  shardCache.set(sid, payload);
  return payload;
}

export async function searchOfflineDictionary(
  query: string,
  onLoading?: (busy: boolean) => void,
): Promise<DictionaryEntry[]> {
  const trimmed = query.trim();
  const token = stripAccents(trimmed);
  if (!token) {
    return [];
  }

  const cachedHits = queryCache.get(token);
  if (cachedHits) {
    return cachedHits;
  }

  if (hasTauriDesktop()) {
    const desktopResp = await callTauri<{
      ok?: boolean;
      entries?: Array<{
        spanish: string;
        english: string[];
        pos: string;
        gender?: string | null;
        pluralForm?: string | null;
        feminineForm?: string | null;
        masculineForm?: string | null;
        invariable?: boolean;
        conjugationTable?: Record<string, string[]>;
        synonyms?: string[];
        exampleSentences?: string[];
      }>;
    }>("search_prefix", { query: trimmed, limit: 25 });
    if (desktopResp?.ok && Array.isArray(desktopResp.entries) && desktopResp.entries.length > 0) {
      const mapped: DictionaryEntry[] = desktopResp.entries.map((entry, idx) => ({
        id: idx + 1,
        spanish: entry.spanish,
        lower: entry.spanish.toLowerCase(),
        unaccented: stripAccents(entry.spanish),
        pos: entry.pos,
        english: entry.english,
        gender: entry.gender ?? null,
        plural: entry.pluralForm ?? null,
        feminine: entry.feminineForm ?? null,
        masculine: entry.masculineForm ?? null,
        invariable: entry.invariable,
        conjugations: entry.conjugationTable,
        synonyms: entry.synonyms,
        examples: entry.exampleSentences,
      }));
      queryCache.set(token, mapped);
      return mapped;
    }
  }

  const hits = new Map<number, DictionaryEntry>();
  const addEntry = (entry: DictionaryEntry): void => {
    if (!hits.has(entry.id)) {
      hits.set(entry.id, entry);
    }
  };

  const shard = await loadShard(token, onLoading);
  for (const entry of shard.exactByUnaccented?.get(token) ?? []) addEntry(entry);
  for (const entry of shard.inflections?.[token] ?? []) addEntry(entry);

  const engCandidates = shard.english?.[token] ?? [];
  if (engCandidates.length > 0) {
    const ranked = JSON.parse(
      wasm_resolve_sense(
        trimmed,
        JSON.stringify(
          engCandidates.map((cand) => ({
            spanish: cand.spanish,
            english: cand.english,
            pos: cand.pos,
            profession: false,
            invariable: Boolean(cand.invariable),
            gender: cand.gender ?? null,
            pluralForm: cand.plural ?? null,
            conjugationTable: cand.conjugations ?? null,
            exampleSentences: cand.examples ?? null,
            synonyms: cand.synonyms ?? null,
            antonyms: null,
          })),
        ),
      ),
    ) as { ok?: boolean; resolution?: { entry: { spanish: string } } };
    const topSpanish = ranked.resolution?.entry.spanish;
    const sorted = [...engCandidates].sort((left, right) => (left.spanish === topSpanish ? -1 : right.spanish === topSpanish ? 1 : 0));
    for (const entry of sorted) addEntry(entry);
  }

  for (const entry of shard.entries ?? []) {
    if (hits.size >= 25) break;
    if (entry.unaccented.startsWith(token)) addEntry(entry);
  }

  let syntheticId = -1;
  for (const core of await loadCoreWords(onLoading)) {
    const cleanSp = stripAccents(core.spanish);
    const enMatch = core.english.some((gloss) => stripAccents(gloss).includes(token));
    if (cleanSp === token || cleanSp.startsWith(token) || enMatch) {
      addEntry({
        id: syntheticId--,
        spanish: core.spanish,
        lower: core.spanish.toLowerCase(),
        unaccented: cleanSp,
        pos: core.pos,
        english: core.english,
      });
    }
  }

  const out = Array.from(hits.values()).slice(0, 25);
  if ((shard.entries?.length ?? 0) > 0 || out.length > 0) {
    queryCache.set(token, out);
  }
  return out;
}

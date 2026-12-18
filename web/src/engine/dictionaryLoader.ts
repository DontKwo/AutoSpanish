import {
  type CoreWord,
  type DictionaryEntry,
  type FalseFriend,
  type GrammarAssets,
  type IrregularVerbSpec,
  type PrepositionPairing,
  type RegionalVariant,
  type SerEstarEntry,
  shardIdForToken,
  stripAccents,
} from "./spanishEngine";

interface ShardPayload {
  entries?: DictionaryEntry[];
  inflections?: Record<string, DictionaryEntry[]>;
  english?: Record<string, DictionaryEntry[]>;
}

const shardCache = new Map<string, ShardPayload>();

async function fetchJson<T>(url: string, fallback: T, setLoading?: (busy: boolean) => void): Promise<T> {
  setLoading?.(true);
  try {
    const resp = await fetch(url);
    if (!resp.ok) {
      return fallback;
    }
    return (await resp.json()) as T;
  } catch {
    return fallback;
  } finally {
    setLoading?.(false);
  }
}

export async function loadGrammarAssets(): Promise<GrammarAssets> {
  const [coreWords, falseFriends, irregularVerbs, pairings, regional, serEstar] = await Promise.all([
    fetchJson<CoreWord[]>("./assets/core_words.json", []),
    fetchJson<FalseFriend[]>("./assets/false_friends.json", []),
    fetchJson<Record<string, IrregularVerbSpec>>("./assets/irregular_verbs.json", {}),
    fetchJson<PrepositionPairing[]>("./assets/preposition_pairings.json", []),
    fetchJson<RegionalVariant[]>("./assets/regional_variants.json", []),
    fetchJson<SerEstarEntry[]>("./assets/ser_estar_adjectives.json", []),
  ]);
  return { coreWords, falseFriends, irregularVerbs, pairings, regional, serEstar };
}

async function loadShard(token: string, setLoading?: (busy: boolean) => void): Promise<ShardPayload> {
  const sid = shardIdForToken(token);
  const cached = shardCache.get(sid);
  if (cached) {
    return cached;
  }
  const payload = await fetchJson<ShardPayload>(`./dict/${sid}.json`, {}, setLoading);
  shardCache.set(sid, payload);
  return payload;
}

export async function searchOfflineDictionary(
  query: string,
  assets: GrammarAssets,
): Promise<DictionaryEntry[]> {
  const token = stripAccents(query);
  if (!token) {
    return [];
  }

  try {
    const desktopResp = await fetch(`./api/lookup?q=${encodeURIComponent(query)}`);
    if (desktopResp.ok) {
      const parsed = (await desktopResp.json()) as { results?: DictionaryEntry[] };
      if (Array.isArray(parsed.results) && parsed.results.length > 0) {
        return parsed.results;
      }
    }
  } catch {
    /* Static web mode uses sharded assets when desktop SQLite API is absent. */
  }

  const hits = new Map<number, DictionaryEntry>();
  const addEntry = (entry: DictionaryEntry): void => {
    if (!hits.has(entry.id)) {
      hits.set(entry.id, entry);
    }
  };

  const shard = await loadShard(token);
  for (const entry of shard.entries ?? []) {
    if (entry.unaccented === token) addEntry(entry);
  }
  for (const entry of shard.inflections?.[token] ?? []) {
    addEntry(entry);
  }
  for (const entry of shard.english?.[token] ?? []) {
    addEntry(entry);
  }
  for (const entry of shard.entries ?? []) {
    if (hits.size >= 25) break;
    if (entry.unaccented.startsWith(token)) addEntry(entry);
  }

  let syntheticId = -1;
  for (const core of assets.coreWords) {
    const cleanSp = stripAccents(core.spanish);
    const enMatch = core.english.some((g) => stripAccents(g).includes(token));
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

  if (hits.size === 0 && assets.irregularVerbs[token]) {
    const irreg = assets.irregularVerbs[token];
    addEntry({
      id: syntheticId,
      spanish: token,
      lower: token,
      unaccented: token,
      pos: "VERB",
      english: irreg.english ?? [token],
      conjugations: {
        present: irreg.present ?? [],
        preterite: irreg.preterite ?? [],
        imperfect: irreg.imperfect ?? [],
        future: irreg.future ?? [],
      },
    });
  }

  return Array.from(hits.values()).slice(0, 25);
}

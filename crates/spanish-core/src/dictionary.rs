use std::collections::{HashMap, HashSet};

use crate::grammar::{
    detect_direction, enrich_grammar, filter_example_sentences, guess_pos, static_assets,
};
use crate::normalize::{normalize_key, strip_accents, strip_reflexive_suffix};
use crate::pack::DictionaryPack;
use crate::sense::resolve_sense;
use crate::types::{
    DictionaryEntry, GeneratedWord, LookupResult, PartOfSpeech, TranslationDirection,
};

/// Fast in-memory offline Spanish-English dictionary backed by `dictionary.pack`.
pub struct OfflineDictionary {
    entries: Vec<DictionaryEntry>,
    spanish_exact: HashMap<String, usize>,
    spanish_unaccented: HashMap<String, Vec<usize>>,
    inflections_exact: HashMap<String, Vec<usize>>,
    inflections_unaccented: HashMap<String, Vec<usize>>,
    english_index: HashMap<String, Vec<usize>>,
}

impl OfflineDictionary {
    /// Builds an in-memory indexed dictionary from compressed `ASPK` bytes.
    pub fn from_pack_bytes(bytes: &[u8]) -> Result<Self, String> {
        let pack = DictionaryPack::from_bytes(bytes)?;
        Ok(Self::from_pack(pack))
    }

    /// Indexes a decoded dictionary pack for sub-millisecond lookups.
    pub fn from_pack(pack: DictionaryPack) -> Self {
        let count = pack.entries.len();
        let mut entries = Vec::with_capacity(count);
        let mut spanish_exact = HashMap::with_capacity(count);
        let mut spanish_unaccented: HashMap<String, Vec<usize>> = HashMap::with_capacity(count);
        let mut inflections_exact: HashMap<String, Vec<usize>> =
            HashMap::with_capacity(pack.inflections.len());
        let mut inflections_unaccented: HashMap<String, Vec<usize>> =
            HashMap::with_capacity(pack.inflections.len());
        let mut english_index: HashMap<String, Vec<usize>> =
            HashMap::with_capacity(pack.english.len());

        for (idx, rec) in pack.entries.into_iter().enumerate() {
            let entry: DictionaryEntry = rec.into();
            let lower = entry.spanish.to_lowercase();
            let unacc = strip_accents(&lower);
            spanish_exact.entry(lower).or_insert(idx);
            spanish_unaccented.entry(unacc).or_default().push(idx);
            entries.push(entry);
        }

        for (form_lower, entry_id) in pack.inflections {
            let idx = entry_id as usize;
            if idx < entries.len() {
                let key = form_lower.to_lowercase();
                let unacc = strip_accents(&key);
                inflections_exact.entry(key).or_default().push(idx);
                inflections_unaccented.entry(unacc).or_default().push(idx);
            }
        }

        for (gloss_key, entry_id) in pack.english {
            let idx = entry_id as usize;
            if idx < entries.len() {
                english_index
                    .entry(gloss_key.to_lowercase())
                    .or_default()
                    .push(idx);
            }
        }

        Self {
            entries,
            spanish_exact,
            spanish_unaccented,
            inflections_exact,
            inflections_unaccented,
            english_index,
        }
    }

    pub fn entry_count(&self) -> usize {
        self.entries.len()
    }

    pub fn has_spanish(&self, raw: &str) -> bool {
        self.spanish_exact.contains_key(&raw.trim().to_lowercase())
    }

    pub fn has_english(&self, raw: &str) -> bool {
        self.english_index.contains_key(&raw.trim().to_lowercase())
    }

    pub fn find_exact_spanish(&self, lower: &str) -> Option<&DictionaryEntry> {
        self.spanish_exact.get(lower).map(|&idx| &self.entries[idx])
    }

    pub fn resolve_spanish(&self, raw: &str) -> Option<&DictionaryEntry> {
        let lower = raw.trim().to_lowercase();
        if lower.is_empty() {
            return None;
        }
        if let Some(entry) = self.find_exact_spanish(&lower) {
            return Some(entry);
        }
        if let Some(idx) = self.inflections_exact.get(&lower).and_then(|v| v.first()) {
            return Some(&self.entries[*idx]);
        }
        if let Some(base) = strip_reflexive_suffix(&lower) {
            if let Some(entry) = self.find_exact_spanish(base) {
                return Some(entry);
            }
        }
        if let Some(singular) = lower.strip_suffix('s') {
            if let Some(entry) = self.find_exact_spanish(singular) {
                return Some(entry);
            }
            if let Some(idx) = self.inflections_exact.get(singular).and_then(|v| v.first()) {
                return Some(&self.entries[*idx]);
            }
        }

        let unacc = strip_accents(&lower);
        if let Some(idx) = self.spanish_unaccented.get(&unacc).and_then(|v| v.first()) {
            return Some(&self.entries[*idx]);
        }
        if let Some(idx) = self
            .inflections_unaccented
            .get(&unacc)
            .and_then(|v| v.first())
        {
            return Some(&self.entries[*idx]);
        }
        if let Some(base) = strip_reflexive_suffix(&unacc) {
            if let Some(idx) = self.spanish_unaccented.get(base).and_then(|v| v.first()) {
                return Some(&self.entries[*idx]);
            }
        }
        if let Some(singular) = unacc.strip_suffix('s') {
            if let Some(idx) = self.spanish_unaccented.get(singular).and_then(|v| v.first()) {
                return Some(&self.entries[*idx]);
            }
            if let Some(idx) = self
                .inflections_unaccented
                .get(singular)
                .and_then(|v| v.first())
            {
                return Some(&self.entries[*idx]);
            }
        }
        None
    }

    pub fn find_by_english(&self, raw: &str) -> Vec<&DictionaryEntry> {
        let lower = raw.trim().to_lowercase();
        let Some(indices) = self.english_index.get(&lower) else {
            return Vec::new();
        };
        let mut seen = HashSet::new();
        let mut out = Vec::with_capacity(indices.len());
        for &idx in indices {
            if seen.insert(idx) {
                out.push(&self.entries[idx]);
            }
        }
        out
    }

    pub fn search_prefix(&self, query: &str, limit: usize) -> Vec<&DictionaryEntry> {
        let q = normalize_key(query);
        if q.is_empty() || limit == 0 {
            return Vec::new();
        }
        let mut out = Vec::new();
        if let Some(exact) = self.resolve_spanish(query) {
            out.push(exact);
        }
        for entry in &self.entries {
            if out.len() >= limit {
                break;
            }
            if out.iter().any(|existing| existing.spanish == entry.spanish) {
                continue;
            }
            let sp = normalize_key(&entry.spanish);
            if sp.starts_with(&q) || entry.english.iter().any(|gloss| normalize_key(gloss).contains(&q)) {
                out.push(entry);
            }
        }
        out
    }

    /// Runs full dictionary resolution, sense selection, grammar enrichment, and fallback synthesis.
    pub fn lookup(&self, raw_query: &str, direction: TranslationDirection) -> Option<LookupResult> {
        let trimmed = raw_query.trim();
        if trimmed.is_empty() {
            return None;
        }
        let lower = trimmed.to_lowercase();
        let resolved_dir = match direction {
            TranslationDirection::Auto => {
                detect_direction(trimmed, self.has_spanish(&lower), self.has_english(&lower))
                    .unwrap_or(TranslationDirection::EnToEs)
            }
            other => other,
        };

        let assets = static_assets();
        if resolved_dir == TranslationDirection::EsToEn {
            if let Some(entry) = self.resolve_spanish(trimmed) {
                let pos = PartOfSpeech::parse_lossy(&entry.pos);
                let rev_syns =
                    self.collect_reverse_synonyms(&entry.spanish, &entry.english, pos);
                let grammar = enrich_grammar(
                    &entry.spanish,
                    &entry.english,
                    pos,
                    Some(entry),
                    &rev_syns,
                );
                return Some(LookupResult {
                    query: trimmed.to_string(),
                    direction: resolved_dir,
                    word: build_generated_word(
                        entry.spanish.clone(),
                        entry.english.clone(),
                        pos,
                        grammar,
                        filter_example_sentences(
                            entry.example_sentences.as_deref().unwrap_or(&[]),
                        ),
                    ),
                    extra_synonyms: Vec::new(),
                    candidate_count: 1,
                });
            }
            if let Some(irr) = assets.irregular_verbs.get(&lower) {
                let meanings = if irr.english.is_empty() {
                    vec![lower.clone()]
                } else {
                    irr.english.clone()
                };
                let grammar =
                    enrich_grammar(&lower, &meanings, PartOfSpeech::Verb, None, &[]);
                return Some(LookupResult {
                    query: trimmed.to_string(),
                    direction: resolved_dir,
                    word: build_generated_word(lower, meanings, PartOfSpeech::Verb, grammar, vec![]),
                    extra_synonyms: Vec::new(),
                    candidate_count: 1,
                });
            }
            return None;
        }

        let candidates: Vec<DictionaryEntry> = self
            .find_by_english(trimmed)
            .into_iter()
            .cloned()
            .collect();
        if !candidates.is_empty() {
            let count = candidates.len();
            if let Some(resolution) = resolve_sense(trimmed, &candidates, &assets.common_words) {
                let entry = &resolution.entry;
                let pos = PartOfSpeech::parse_lossy(&entry.pos);
                let rev_syns = self.collect_reverse_synonyms(
                    &entry.spanish,
                    &[trimmed.to_string()],
                    pos,
                );
                let mut grammar = enrich_grammar(
                    &entry.spanish,
                    &[trimmed.to_string()],
                    pos,
                    Some(entry),
                    &rev_syns,
                );
                for syn in &resolution.extra_synonyms {
                    if !grammar.synonyms.contains(syn) {
                        grammar.synonyms.push(syn.clone());
                    }
                }
                return Some(LookupResult {
                    query: trimmed.to_string(),
                    direction: resolved_dir,
                    word: build_generated_word(
                        entry.spanish.clone(),
                        vec![trimmed.to_string()],
                        pos,
                        grammar,
                        filter_example_sentences(
                            entry.example_sentences.as_deref().unwrap_or(&[]),
                        ),
                    ),
                    extra_synonyms: resolution.extra_synonyms,
                    candidate_count: count,
                });
            }
        }

        // Fall back to irregular verb English glosses if dictionary lacked an entry.
        for (verb, irr) in &assets.irregular_verbs {
            if irr
                .english
                .iter()
                .any(|g| crate::normalize::gloss_variants(g).iter().any(|v| v == &lower))
            {
                let grammar = enrich_grammar(
                    verb,
                    &[trimmed.to_string()],
                    PartOfSpeech::Verb,
                    None,
                    &[],
                );
                return Some(LookupResult {
                    query: trimmed.to_string(),
                    direction: resolved_dir,
                    word: build_generated_word(
                        verb.clone(),
                        irr.english.clone(),
                        PartOfSpeech::Verb,
                        grammar,
                        vec![],
                    ),
                    extra_synonyms: Vec::new(),
                    candidate_count: 1,
                });
            }
        }

        let pos = guess_pos(trimmed, trimmed.contains(' '));
        let _ = pos;
        None
    }

    pub fn collect_reverse_synonyms(
        &self,
        spanish: &str,
        english_meanings: &[String],
        pos: PartOfSpeech,
    ) -> Vec<String> {
        let mut results = Vec::new();
        for meaning in english_meanings {
            for candidate in self.find_by_english(meaning) {
                if candidate.pos == pos.as_str()
                    && !candidate.spanish.eq_ignore_ascii_case(spanish)
                    && candidate.spanish.to_lowercase() != spanish.to_lowercase()
                    && !results.contains(&candidate.spanish)
                {
                    results.push(candidate.spanish.clone());
                    if results.len() >= 5 {
                        return results;
                    }
                }
            }
        }
        results
    }
}

fn build_generated_word(
    spanish: String,
    english_meanings: Vec<String>,
    part_of_speech: PartOfSpeech,
    grammar: crate::types::EnrichedGrammar,
    example_sentences: Vec<String>,
) -> GeneratedWord {
    GeneratedWord {
        spanish,
        english_meanings,
        part_of_speech,
        gender: grammar.gender,
        article: grammar.article,
        plural: grammar.plural,
        counterpart_form: grammar.counterpart_form,
        is_reflexive: grammar.is_reflexive,
        irregularity_type: grammar.irregularity_type,
        conjugations: grammar.conjugations,
        ser_estar_hint: grammar.ser_estar_hint,
        false_friend_warning: grammar.false_friend_warning,
        synonyms: grammar.synonyms,
        regional_note: grammar.regional_note,
        example_sentences,
        preposition_pairing: grammar.preposition_pairing,
    }
}

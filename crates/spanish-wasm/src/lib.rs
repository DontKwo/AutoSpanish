use std::collections::BTreeMap;

use serde_json::{json, Value};
use spanish_core::export::{export_csv, export_docx, export_pdf_bytes, export_quizlet_tsv, parse_csv_rows};
use spanish_core::grammar::{
    conjugate, enrich_grammar, extract_paragraph_words, filter_example_sentences, pluralize,
    resolve_gender, static_assets,
};
use spanish_core::normalize::{shard_id_for_token, strip_accents};
use spanish_core::sense::resolve_sense;
use spanish_core::study::{apply_review, is_answer_correct, normalize_answer};
use spanish_core::types::{DictionaryEntry, PartOfSpeech, ReviewRating, SrsState, WordExportRow};
use wasm_bindgen::prelude::*;

fn err_json(msg: &str) -> String {
    json!({ "ok": false, "error": msg }).to_string()
}

#[wasm_bindgen]
pub fn wasm_strip_accents(text: &str) -> String {
    strip_accents(text)
}

#[wasm_bindgen]
pub fn wasm_shard_id(token: &str) -> String {
    shard_id_for_token(token)
}

#[wasm_bindgen]
pub fn wasm_conjugate(infinitive: &str) -> String {
    let res = conjugate(infinitive, None);
    serde_json::to_string(&res).unwrap_or_else(|err| err_json(&err.to_string()))
}

#[wasm_bindgen]
pub fn wasm_enrich_entry(entry_json: &str, reverse_synonyms_json: &str) -> String {
    let entry: DictionaryEntry = match serde_json::from_str(entry_json) {
        Ok(val) => val,
        Err(err) => return err_json(&err.to_string()),
    };
    let reverse_syns: Vec<String> = serde_json::from_str(reverse_synonyms_json).unwrap_or_default();
    let pos = PartOfSpeech::parse_lossy(&entry.pos);
    let grammar = enrich_grammar(
        &entry.spanish,
        &entry.english,
        pos,
        Some(&entry),
        &reverse_syns,
    );
    let examples = filter_example_sentences(entry.example_sentences.as_deref().unwrap_or(&[]));
    let (resolved_gender, resolved_article) = match grammar.gender {
        spanish_core::types::Gender::None if pos == PartOfSpeech::Noun => resolve_gender(&entry.spanish),
        spanish_core::types::Gender::Masculine => (spanish_core::types::Gender::Masculine, "el"),
        spanish_core::types::Gender::Feminine => (spanish_core::types::Gender::Feminine, "la"),
        _ => (grammar.gender, ""),
    };
    json!({
        "ok": true,
        "spanish": entry.spanish,
        "english": entry.english,
        "pos": pos.as_str(),
        "gender": match resolved_gender {
            spanish_core::types::Gender::Masculine => Some("m"),
            spanish_core::types::Gender::Feminine => Some("f"),
            spanish_core::types::Gender::None => None,
        },
        "article": grammar.article.or_else(|| if resolved_article.is_empty() { None } else { Some(resolved_article.to_string()) }),
        "plural": grammar.plural.or_else(|| if pos == PartOfSpeech::Noun { Some(pluralize(&entry.spanish)) } else { None }),
        "counterpartForm": grammar.counterpart_form,
        "isReflexive": grammar.is_reflexive,
        "irregularityType": grammar.irregularity_type,
        "conjugations": grammar.conjugations,
        "serEstarHint": grammar.ser_estar_hint,
        "falseFriendWarning": grammar.false_friend_warning,
        "synonyms": grammar.synonyms,
        "regionalNote": grammar.regional_note,
        "prepositionPairing": grammar.preposition_pairing,
        "examples": examples,
    })
    .to_string()
}

#[wasm_bindgen]
pub fn wasm_apply_review(state_json: &str, rating_name: &str, now_ms: f64) -> String {
    let state: SrsState = match serde_json::from_str(state_json) {
        Ok(val) => val,
        Err(err) => return err_json(&err.to_string()),
    };
    let Some(rating) = ReviewRating::from_name(rating_name) else {
        return err_json("Unsupported review rating");
    };
    let upd = apply_review(&state, rating, now_ms as i64);
    serde_json::to_string(&upd).unwrap_or_else(|err| err_json(&err.to_string()))
}

#[wasm_bindgen]
pub fn wasm_check_answer(given: &str, accepted_json: &str) -> bool {
    let accepted: Vec<String> = serde_json::from_str(accepted_json).unwrap_or_default();
    is_answer_correct(given, &accepted)
}

#[wasm_bindgen]
pub fn wasm_normalize_answer(text: &str) -> String {
    normalize_answer(text)
}

#[wasm_bindgen]
pub fn wasm_extract_paragraph(paragraph: &str) -> String {
    let tokens = extract_paragraph_words(paragraph);
    serde_json::to_string(&tokens).unwrap_or_else(|_| "[]".to_string())
}

#[wasm_bindgen]
pub fn wasm_resolve_sense(query: &str, candidates_json: &str) -> String {
    let candidates: Vec<DictionaryEntry> = match serde_json::from_str(candidates_json) {
        Ok(val) => val,
        Err(err) => return err_json(&err.to_string()),
    };
    let assets = static_assets();
    match resolve_sense(query, &candidates, &assets.common_words) {
        Some(res) => json!({ "ok": true, "resolution": res }).to_string(),
        None => err_json("No matching sense"),
    }
}

#[wasm_bindgen]
pub fn wasm_export_csv(words_json: &str) -> Vec<u8> {
    let rows: Vec<WordExportRow> = serde_json::from_str(words_json).unwrap_or_default();
    export_csv(&rows)
}

#[wasm_bindgen]
pub fn wasm_parse_csv(raw_bytes: &[u8]) -> String {
    let parsed = parse_csv_rows(raw_bytes);
    serde_json::to_string(&parsed).unwrap_or_else(|_| "[]".to_string())
}

#[wasm_bindgen]
pub fn wasm_export_anki_tsv(words_json: &str) -> Vec<u8> {
    let rows: Vec<WordExportRow> = serde_json::from_str(words_json).unwrap_or_default();
    export_quizlet_tsv(&rows)
}

#[wasm_bindgen]
pub fn wasm_export_docx(title: &str, words_json: &str) -> Vec<u8> {
    let rows: Vec<WordExportRow> = serde_json::from_str(words_json).unwrap_or_default();
    export_docx(title, &rows).unwrap_or_default()
}

#[wasm_bindgen]
pub fn wasm_export_pdf(title: &str, words_json: &str) -> Vec<u8> {
    let rows: Vec<WordExportRow> = serde_json::from_str(words_json).unwrap_or_default();
    export_pdf_bytes(title, &rows)
}

#[wasm_bindgen]
pub fn wasm_static_catalogs() -> String {
    let assets = static_assets();
    let irregulars: &BTreeMap<String, _> = &assets.irregular_verbs;
    let payload: Value = json!({
        "irregularVerbCount": irregulars.len(),
        "falseFriendCount": assets.false_friends.len(),
        "serEstarCount": assets.ser_estar_adjectives.len(),
        "prepositionCount": assets.preposition_pairings.len(),
        "regionalCount": assets.regional_variants.len(),
    });
    payload.to_string()
}

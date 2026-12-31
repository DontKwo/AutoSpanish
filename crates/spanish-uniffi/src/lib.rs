use std::collections::{BTreeMap, HashMap};

use spanish_core::export::{
    export_csv, export_docx, export_pdf_bytes, export_quizlet_tsv, parse_csv_rows,
};
use spanish_core::grammar::{
    conjugate, detect_direction, enrich_grammar, extract_paragraph_words, filter_example_sentences,
    generate_regular, guess_pos, pluralize, resolve_adjective_feminine, resolve_gender,
    static_assets, to_plural_article,
};
use spanish_core::normalize::{gloss_variants, strip_accents};
use spanish_core::sense::resolve_sense;
use spanish_core::study::{apply_review, is_answer_correct, normalize_answer};
use spanish_core::types::{
    DictionaryEntry, Gender, IrregularVerbData, PartOfSpeech, ReviewRating, SrsState,
    TranslationDirection, WordExportRow,
};

uniffi::setup_scaffolding!();

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiGender {
    Masculine,
    Feminine,
    None,
}

impl From<Gender> for FfiGender {
    fn from(value: Gender) -> Self {
        match value {
            Gender::Masculine => Self::Masculine,
            Gender::Feminine => Self::Feminine,
            Gender::None => Self::None,
        }
    }
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiPartOfSpeech {
    Noun,
    Verb,
    Adjective,
    Adverb,
    Other,
}

impl From<FfiPartOfSpeech> for PartOfSpeech {
    fn from(value: FfiPartOfSpeech) -> Self {
        match value {
            FfiPartOfSpeech::Noun => Self::Noun,
            FfiPartOfSpeech::Verb => Self::Verb,
            FfiPartOfSpeech::Adjective => Self::Adjective,
            FfiPartOfSpeech::Adverb => Self::Adverb,
            FfiPartOfSpeech::Other => Self::Other,
        }
    }
}

impl From<PartOfSpeech> for FfiPartOfSpeech {
    fn from(value: PartOfSpeech) -> Self {
        match value {
            PartOfSpeech::Noun => Self::Noun,
            PartOfSpeech::Verb => Self::Verb,
            PartOfSpeech::Adjective => Self::Adjective,
            PartOfSpeech::Adverb => Self::Adverb,
            PartOfSpeech::Other => Self::Other,
        }
    }
}

#[derive(Debug, Clone, uniffi::Enum)]
pub enum FfiReviewRating {
    Again,
    Hard,
    Good,
    Easy,
}

impl From<FfiReviewRating> for ReviewRating {
    fn from(value: FfiReviewRating) -> Self {
        match value {
            FfiReviewRating::Again => Self::Again,
            FfiReviewRating::Hard => Self::Hard,
            FfiReviewRating::Good => Self::Good,
            FfiReviewRating::Easy => Self::Easy,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiDictionaryEntry {
    pub spanish: String,
    pub english: Vec<String>,
    pub pos: String,
    pub profession: bool,
    pub feminine_form: Option<String>,
    pub masculine_form: Option<String>,
    pub invariable: bool,
    pub gender: Option<String>,
    pub plural_form: Option<String>,
    pub conjugation_table: Option<HashMap<String, Vec<String>>>,
    pub example_sentences: Option<Vec<String>>,
    pub synonyms: Option<Vec<String>>,
    pub antonyms: Option<Vec<String>>,
}

impl From<FfiDictionaryEntry> for DictionaryEntry {
    fn from(src: FfiDictionaryEntry) -> Self {
        Self {
            spanish: src.spanish,
            english: src.english,
            pos: src.pos,
            profession: src.profession,
            feminine_form: src.feminine_form,
            masculine_form: src.masculine_form,
            invariable: src.invariable,
            gender: src.gender,
            plural_form: src.plural_form,
            conjugation_table: src
                .conjugation_table
                .map(|m| m.into_iter().collect()),
            example_sentences: src.example_sentences,
            synonyms: src.synonyms,
            antonyms: src.antonyms,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiIrregularVerbData {
    pub kind: String,
    pub tenses: Vec<String>,
    pub present: Vec<String>,
    pub preterite: Option<Vec<String>>,
    pub imperfect: Option<Vec<String>>,
    pub future: Option<Vec<String>>,
    pub english: Vec<String>,
}

impl From<FfiIrregularVerbData> for IrregularVerbData {
    fn from(src: FfiIrregularVerbData) -> Self {
        Self {
            kind: src.kind,
            tenses: src.tenses,
            present: src.present,
            preterite: src.preterite,
            imperfect: src.imperfect,
            future: src.future,
            english: src.english,
        }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiGenderResult {
    pub gender: FfiGender,
    pub article: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiConjugationResult {
    pub is_reflexive: bool,
    pub irregularity_type: Option<String>,
    pub conjugations: HashMap<String, Vec<String>>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiEnrichedGrammar {
    pub gender: FfiGender,
    pub article: Option<String>,
    pub plural: Option<String>,
    pub counterpart_form: Option<String>,
    pub is_reflexive: bool,
    pub irregularity_type: Option<String>,
    pub conjugations: HashMap<String, Vec<String>>,
    pub ser_estar_hint: Option<String>,
    pub false_friend_warning: Option<String>,
    pub synonyms: Vec<String>,
    pub regional_note: Option<String>,
    pub preposition_pairing: Option<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiSrsState {
    pub times_tried: i32,
    pub times_correct: i32,
    pub next_review_date: i64,
    pub interval_days: i32,
    pub ease_factor: f32,
    pub repetitions: i32,
    pub lapse_count: i32,
    pub last_reviewed_date: Option<i64>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiSrsUpdate {
    pub times_tried: i32,
    pub times_correct: i32,
    pub next_review_date: i64,
    pub interval_days: i32,
    pub ease_factor: f32,
    pub repetitions: i32,
    pub lapse_count: i32,
    pub last_reviewed_date: i64,
    pub is_leech: bool,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiExportWord {
    pub spanish: Vec<String>,
    pub english_meanings: Vec<String>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiCsvRow {
    pub col1: String,
    pub col2: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct FfiSenseResolution {
    pub chosen_index: u32,
    pub extra_synonyms: Vec<String>,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiCoreError {
    #[error("{msg}")]
    Failure { msg: String },
}

fn to_export_rows(words: Vec<FfiExportWord>) -> Vec<WordExportRow> {
    words
        .into_iter()
        .map(|word| WordExportRow {
            spanish: word.spanish,
            english_meanings: word.english_meanings,
        })
        .collect()
}

fn btree_to_hash(map: BTreeMap<String, Vec<String>>) -> HashMap<String, Vec<String>> {
    map.into_iter().collect()
}

#[uniffi::export]
pub fn uniffi_strip_accents(text: String) -> String {
    strip_accents(&text)
}

#[uniffi::export]
pub fn uniffi_gloss_variants(gloss: String) -> Vec<String> {
    gloss_variants(&gloss)
}

#[uniffi::export]
pub fn uniffi_resolve_gender(noun_singular: String) -> FfiGenderResult {
    let (gender, article) = resolve_gender(&noun_singular);
    FfiGenderResult {
        gender: gender.into(),
        article: article.to_string(),
    }
}

#[uniffi::export]
pub fn uniffi_pluralize(noun_singular: String) -> String {
    pluralize(&noun_singular)
}

#[uniffi::export]
pub fn uniffi_to_plural_article(article: String) -> String {
    to_plural_article(&article).to_string()
}

#[uniffi::export]
pub fn uniffi_resolve_adjective_feminine(masculine_base: String) -> String {
    resolve_adjective_feminine(&masculine_base)
}

#[uniffi::export]
pub fn uniffi_conjugate(
    infinitive: String,
    irregular_override: Option<HashMap<String, FfiIrregularVerbData>>,
) -> FfiConjugationResult {
    let custom_map: Option<BTreeMap<String, IrregularVerbData>> = irregular_override.map(|entries| {
        entries
            .into_iter()
            .map(|(verb_key, verb_val)| (verb_key.to_lowercase(), verb_val.into()))
            .collect()
    });
    let res = conjugate(&infinitive, custom_map.as_ref());
    FfiConjugationResult {
        is_reflexive: res.is_reflexive,
        irregularity_type: res.irregularity_type,
        conjugations: btree_to_hash(res.conjugations),
    }
}

#[uniffi::export]
pub fn uniffi_generate_regular(infinitive: String) -> HashMap<String, Vec<String>> {
    btree_to_hash(generate_regular(&infinitive))
}

#[uniffi::export]
pub fn uniffi_filter_example_sentences(raw: Vec<String>) -> Vec<String> {
    filter_example_sentences(&raw)
}

#[uniffi::export]
pub fn uniffi_enrich_grammar(
    spanish: String,
    english_meanings: Vec<String>,
    pos: FfiPartOfSpeech,
    dict_entry: Option<FfiDictionaryEntry>,
    reverse_synonyms: Vec<String>,
) -> FfiEnrichedGrammar {
    let mapped_entry: Option<DictionaryEntry> = dict_entry.map(Into::into);
    let grammar = enrich_grammar(
        &spanish,
        &english_meanings,
        pos.into(),
        mapped_entry.as_ref(),
        &reverse_synonyms,
    );
    FfiEnrichedGrammar {
        gender: grammar.gender.into(),
        article: grammar.article,
        plural: grammar.plural,
        counterpart_form: grammar.counterpart_form,
        is_reflexive: grammar.is_reflexive,
        irregularity_type: grammar.irregularity_type,
        conjugations: btree_to_hash(grammar.conjugations),
        ser_estar_hint: grammar.ser_estar_hint,
        false_friend_warning: grammar.false_friend_warning,
        synonyms: grammar.synonyms,
        regional_note: grammar.regional_note,
        preposition_pairing: grammar.preposition_pairing,
    }
}

#[uniffi::export]
pub fn uniffi_apply_review(
    state: FfiSrsState,
    rating: FfiReviewRating,
    now_ms: i64,
) -> FfiSrsUpdate {
    let core_state = SrsState {
        times_tried: state.times_tried,
        times_correct: state.times_correct,
        next_review_date: state.next_review_date,
        interval_days: state.interval_days,
        ease_factor: state.ease_factor,
        repetitions: state.repetitions,
        lapse_count: state.lapse_count,
        last_reviewed_date: state.last_reviewed_date,
    };
    let upd = apply_review(&core_state, rating.into(), now_ms);
    FfiSrsUpdate {
        times_tried: upd.times_tried,
        times_correct: upd.times_correct,
        next_review_date: upd.next_review_date,
        interval_days: upd.interval_days,
        ease_factor: upd.ease_factor,
        repetitions: upd.repetitions,
        lapse_count: upd.lapse_count,
        last_reviewed_date: upd.last_reviewed_date,
        is_leech: upd.is_leech,
    }
}

#[uniffi::export]
pub fn uniffi_normalize_answer(text: String) -> String {
    normalize_answer(&text)
}

#[uniffi::export]
pub fn uniffi_is_answer_correct(given: String, accepted: Vec<String>) -> bool {
    is_answer_correct(&given, &accepted)
}

#[uniffi::export]
pub fn uniffi_resolve_sense(
    raw: String,
    candidates: Vec<FfiDictionaryEntry>,
) -> Option<FfiSenseResolution> {
    let entries: Vec<DictionaryEntry> = candidates.into_iter().map(Into::into).collect();
    let assets = static_assets();
    resolve_sense(&raw, &entries, &assets.common_words).map(|res| {
        let idx = entries
            .iter()
            .position(|e| e.spanish == res.entry.spanish && e.pos == res.entry.pos)
            .unwrap_or(0) as u32;
        FfiSenseResolution {
            chosen_index: idx,
            extra_synonyms: res.extra_synonyms,
        }
    })
}

#[uniffi::export]
pub fn uniffi_export_csv(words: Vec<FfiExportWord>) -> Vec<u8> {
    export_csv(&to_export_rows(words))
}

#[uniffi::export]
pub fn uniffi_parse_csv_rows(raw_bytes: Vec<u8>) -> Vec<FfiCsvRow> {
    parse_csv_rows(&raw_bytes)
        .into_iter()
        .map(|(col1, col2)| FfiCsvRow { col1, col2 })
        .collect()
}

#[uniffi::export]
pub fn uniffi_export_quizlet_tsv(words: Vec<FfiExportWord>) -> Vec<u8> {
    export_quizlet_tsv(&to_export_rows(words))
}

#[uniffi::export]
pub fn uniffi_export_docx(
    title: String,
    words: Vec<FfiExportWord>,
) -> Result<Vec<u8>, FfiCoreError> {
    export_docx(&title, &to_export_rows(words))
        .map_err(|msg| FfiCoreError::Failure { msg })
}

#[uniffi::export]
pub fn uniffi_export_pdf(title: String, words: Vec<FfiExportWord>) -> Vec<u8> {
    export_pdf_bytes(&title, &to_export_rows(words))
}

#[uniffi::export]
pub fn uniffi_extract_paragraph_words(paragraph: String) -> Vec<String> {
    extract_paragraph_words(&paragraph)
}

#[uniffi::export]
pub fn uniffi_common_spanish_words() -> Vec<String> {
    static_assets()
        .common_words
        .iter()
        .map(|word| (*word).to_string())
        .collect()
}

#[uniffi::export]
pub fn uniffi_detect_direction(
    raw_input: String,
    in_spanish: bool,
    in_english: bool,
) -> Option<String> {
    detect_direction(&raw_input, in_spanish, in_english).map(|dir| match dir {
        TranslationDirection::EsToEn => "ES_TO_EN".to_string(),
        TranslationDirection::EnToEs => "EN_TO_ES".to_string(),
        TranslationDirection::Auto => "AUTO".to_string(),
    })
}

#[uniffi::export]
pub fn uniffi_guess_pos(spanish: String, multi_word: bool) -> FfiPartOfSpeech {
    guess_pos(&spanish, multi_word).into()
}

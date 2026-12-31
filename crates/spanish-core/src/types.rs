use std::collections::BTreeMap;

use serde::{Deserialize, Serialize};

/// Grammatical part of speech matching Kotlin `PartOfSpeech`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PartOfSpeech {
    Noun,
    Verb,
    Adjective,
    Adverb,
    #[default]
    Other,
}

impl PartOfSpeech {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::Noun => "NOUN",
            Self::Verb => "VERB",
            Self::Adjective => "ADJECTIVE",
            Self::Adverb => "ADVERB",
            Self::Other => "OTHER",
        }
    }

    pub fn parse_lossy(raw: &str) -> Self {
        match raw.trim().to_ascii_uppercase().as_str() {
            "NOUN" => Self::Noun,
            "VERB" => Self::Verb,
            "ADJECTIVE" => Self::Adjective,
            "ADVERB" => Self::Adverb,
            _ => Self::Other,
        }
    }
}

/// Grammatical gender matching Kotlin `Gender`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Gender {
    Masculine,
    Feminine,
    #[default]
    None,
}

impl Gender {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::Masculine => "MASCULINE",
            Self::Feminine => "FEMININE",
            Self::None => "NONE",
        }
    }
}

/// SM-2 review quality rating matching Kotlin `ReviewRating`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ReviewRating {
    Again,
    Hard,
    Good,
    Easy,
}

impl ReviewRating {
    pub fn quality(self) -> i32 {
        match self {
            Self::Again => 1,
            Self::Hard => 3,
            Self::Good => 4,
            Self::Easy => 5,
        }
    }

    pub fn from_name(raw: &str) -> Option<Self> {
        match raw.trim().to_ascii_lowercase().as_str() {
            "again" | "1" => Some(Self::Again),
            "hard" | "3" => Some(Self::Hard),
            "good" | "4" => Some(Self::Good),
            "easy" | "5" => Some(Self::Easy),
            _ => None,
        }
    }
}

/// Translation direction matching Kotlin `TranslationDirection`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum TranslationDirection {
    EsToEn,
    EnToEs,
    #[default]
    Auto,
}

/// Full offline dictionary entry shared across pack, shards, Android, Web, and Desktop.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DictionaryEntry {
    pub spanish: String,
    pub english: Vec<String>,
    pub pos: String,
    #[serde(default)]
    pub profession: bool,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub feminine_form: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub masculine_form: Option<String>,
    #[serde(default)]
    pub invariable: bool,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub gender: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub plural_form: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub conjugation_table: Option<BTreeMap<String, Vec<String>>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub example_sentences: Option<Vec<String>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub synonyms: Option<Vec<String>>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub antonyms: Option<Vec<String>>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct IrregularVerbData {
    #[serde(rename = "type")]
    pub kind: String,
    pub tenses: Vec<String>,
    pub present: Vec<String>,
    #[serde(default)]
    pub preterite: Option<Vec<String>>,
    #[serde(default)]
    pub imperfect: Option<Vec<String>>,
    #[serde(default)]
    pub future: Option<Vec<String>>,
    #[serde(default)]
    pub english: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SerEstarEntry {
    pub word: String,
    pub ser: String,
    pub estar: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct FalseFriendEntry {
    pub spanish: String,
    pub look_like_english: String,
    pub actual_meaning: String,
    pub note: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct PrepositionPairingEntry {
    pub verb: String,
    pub preposition: String,
    pub meaning: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RegionalVariantEntry {
    pub latam: String,
    pub spain: String,
    pub note: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct ConjugationResult {
    pub is_reflexive: bool,
    pub irregularity_type: Option<String>,
    pub conjugations: BTreeMap<String, Vec<String>>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct EnrichedGrammar {
    pub gender: Gender,
    pub article: Option<String>,
    pub plural: Option<String>,
    pub counterpart_form: Option<String>,
    pub is_reflexive: bool,
    pub irregularity_type: Option<String>,
    pub conjugations: BTreeMap<String, Vec<String>>,
    pub ser_estar_hint: Option<String>,
    pub false_friend_warning: Option<String>,
    pub synonyms: Vec<String>,
    pub regional_note: Option<String>,
    pub preposition_pairing: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct GeneratedWord {
    pub spanish: String,
    pub english_meanings: Vec<String>,
    pub part_of_speech: PartOfSpeech,
    pub gender: Gender,
    pub article: Option<String>,
    pub plural: Option<String>,
    pub counterpart_form: Option<String>,
    pub is_reflexive: bool,
    pub irregularity_type: Option<String>,
    pub conjugations: BTreeMap<String, Vec<String>>,
    pub ser_estar_hint: Option<String>,
    pub false_friend_warning: Option<String>,
    pub synonyms: Vec<String>,
    pub regional_note: Option<String>,
    pub example_sentences: Vec<String>,
    pub preposition_pairing: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SrsState {
    pub times_tried: i32,
    pub times_correct: i32,
    pub next_review_date: i64,
    pub interval_days: i32,
    pub ease_factor: f32,
    pub repetitions: i32,
    pub lapse_count: i32,
    pub last_reviewed_date: Option<i64>,
}

impl Default for SrsState {
    fn default() -> Self {
        Self {
            times_tried: 0,
            times_correct: 0,
            next_review_date: 0,
            interval_days: 0,
            ease_factor: 2.5,
            repetitions: 0,
            lapse_count: 0,
            last_reviewed_date: None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SrsUpdate {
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

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SenseResolution {
    pub entry: DictionaryEntry,
    pub extra_synonyms: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LookupResult {
    pub query: String,
    pub direction: TranslationDirection,
    pub word: GeneratedWord,
    pub extra_synonyms: Vec<String>,
    pub candidate_count: usize,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct WordExportRow {
    pub spanish: Vec<String>,
    pub english_meanings: Vec<String>,
}

//! Unified Spanish linguistic, spaced-repetition, dictionary, and export engine.

pub mod dictionary;
pub mod export;
pub mod grammar;
pub mod normalize;
pub mod pack;
pub mod sense;
pub mod study;
pub mod types;

pub use dictionary::OfflineDictionary;
pub use export::{
    export_csv, export_docx, export_pdf_bytes, export_quizlet_tsv, layout_pdf_lines,
    parse_csv_rows, wrap_pdf_line, PdfDrawLine,
};
pub use grammar::{
    conjugate, detect_direction, enrich_grammar, extract_paragraph_words, filter_example_sentences,
    generate_regular, guess_pos, is_noop_translation, pluralize, resolve_adjective_feminine,
    resolve_gender, static_assets, to_plural_article,
};
pub use normalize::{gloss_variants, strip_accents, strip_reflexive_suffix, strip_to_prefix};
pub use pack::{DictionaryPack, PACK_MAGIC};
pub use sense::resolve_sense;
pub use study::{apply_review, is_answer_correct, normalize_answer};
pub use types::{
    ConjugationResult, DictionaryEntry, EnrichedGrammar, FalseFriendEntry, Gender, GeneratedWord,
    IrregularVerbData, LookupResult, PartOfSpeech, PrepositionPairingEntry, RegionalVariantEntry,
    ReviewRating, SenseResolution, SerEstarEntry, SrsState, SrsUpdate, TranslationDirection,
    WordExportRow,
};

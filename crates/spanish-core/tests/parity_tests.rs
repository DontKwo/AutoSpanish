use std::collections::BTreeMap;
use std::io::{Cursor, Read};

use spanish_core::export::{
    export_csv, export_docx, export_pdf_bytes, export_quizlet_tsv, layout_pdf_lines,
    parse_csv_rows, wrap_pdf_line,
};
use spanish_core::grammar::{
    conjugate, extract_paragraph_words, filter_example_sentences, generate_regular, guess_pos,
    pluralize, resolve_adjective_feminine, resolve_gender, static_assets,
};
use spanish_core::normalize::{gloss_variants, shard_id_for_token, strip_accents};
use spanish_core::pack::{CompactEntryRecord, DictionaryPack};
use spanish_core::sense::resolve_sense;
use spanish_core::study::{apply_review, is_answer_correct, normalize_answer};
use spanish_core::types::{
    DictionaryEntry, Gender, IrregularVerbData, PartOfSpeech, ReviewRating, SrsState,
    TranslationDirection, WordExportRow,
};
use spanish_core::OfflineDictionary;
use zip::ZipArchive;

#[test]
fn regular_conjugation_parity() {
    let hablar = generate_regular("hablar");
    assert_eq!(
        hablar["present"],
        vec!["hablo", "hablas", "habla", "hablamos", "habláis", "hablan"]
    );
    assert_eq!(
        hablar["conditional"],
        vec![
            "hablaría",
            "hablarías",
            "hablaría",
            "hablaríamos",
            "hablaríais",
            "hablarían"
        ]
    );
    assert_eq!(
        hablar["subjunctive_present"],
        vec!["hable", "hables", "hable", "hablemos", "habléis", "hablen"]
    );

    let comer = generate_regular("comer");
    assert_eq!(
        comer["subjunctive_present"],
        vec!["coma", "comas", "coma", "comamos", "comáis", "coman"]
    );
}

#[test]
fn reflexive_irregular_and_regular_conjugation() {
    let mut table = BTreeMap::new();
    table.insert(
        "dormir".to_string(),
        IrregularVerbData {
            kind: "o -> ue stem change".to_string(),
            tenses: vec!["present".to_string()],
            present: vec![
                "duermo".to_string(),
                "duermes".to_string(),
                "duerme".to_string(),
                "dormimos".to_string(),
                "dormís".to_string(),
                "duermen".to_string(),
            ],
            preterite: None,
            imperfect: None,
            future: None,
            english: vec!["sleep".to_string()],
        },
    );

    let dormir = conjugate("dormirse", Some(&table));
    assert!(dormir.is_reflexive);
    assert_eq!(
        dormir.irregularity_type.as_deref(),
        Some("o -> ue stem change")
    );
    assert_eq!(
        dormir.conjugations["present"],
        vec![
            "me duermo",
            "te duermes",
            "se duerme",
            "nos dormimos",
            "os dormís",
            "se duermen"
        ]
    );

    let lavarse = conjugate("lavarse", None);
    assert!(lavarse.is_reflexive);
    assert_eq!(
        lavarse.conjugations["present"],
        vec!["me lavo", "te lavas", "se lava", "nos lavamos", "os laváis", "se lavan"]
    );
}

#[test]
fn normalization_gender_plural_and_adjectives() {
    assert_eq!(strip_accents("canción"), "cancion");
    assert_eq!(strip_accents("niño"), "nino");
    assert_eq!(shard_id_for_token("Canción"), shard_id_for_token("cancion"));
    assert_eq!(
        gloss_variants("to eat / dine?"),
        vec![
            "to eat / dine?",
            "eat / dine?",
            "to eat / dine",
            "to eat",
            "eat",
            "dine?",
            "dine"
        ]
    );
    assert_eq!(resolve_gender("casa"), (Gender::Feminine, "la"));
    assert_eq!(resolve_gender("canción"), (Gender::Feminine, "la"));
    assert_eq!(resolve_gender("libro"), (Gender::Masculine, "el"));
    assert_eq!(pluralize("lápiz"), "lápices");
    assert_eq!(pluralize("sofá"), "sofáes");
    assert_eq!(pluralize("casa"), "casas");
    assert_eq!(resolve_adjective_feminine("alto"), "alta");
    assert_eq!(resolve_adjective_feminine("hablador"), "habladora");
    assert_eq!(resolve_adjective_feminine("alegre"), "alegre");
    assert_eq!(guess_pos("rápidamente", false), PartOfSpeech::Adverb);
    assert_eq!(guess_pos("hablar", false), PartOfSpeech::Verb);
    assert_eq!(guess_pos("hermoso", false), PartOfSpeech::Adjective);
}

#[test]
fn sm2_spaced_repetition_and_answer_checker_parity() {
    let mut state = SrsState::default();
    let mut now = 1_000_000_i64;
    let rev1 = apply_review(&state, ReviewRating::Good, now);
    assert_eq!(rev1.interval_days, 1);
    assert_eq!(rev1.repetitions, 1);
    assert_eq!(rev1.times_correct, 1);

    state = SrsState {
        times_tried: rev1.times_tried,
        times_correct: rev1.times_correct,
        next_review_date: rev1.next_review_date,
        interval_days: rev1.interval_days,
        ease_factor: rev1.ease_factor,
        repetitions: rev1.repetitions,
        lapse_count: rev1.lapse_count,
        last_reviewed_date: Some(rev1.last_reviewed_date),
    };
    now += 86_400_000;
    let rev2 = apply_review(&state, ReviewRating::Good, now);
    assert_eq!(rev2.repetitions, 2);
    assert_eq!(rev2.interval_days, 4);

    let mut easy_state = SrsState::default();
    let mut easy_now = 1_000_000_i64;
    for _ in 0..14 {
        let upd = apply_review(&easy_state, ReviewRating::Easy, easy_now);
        assert!(upd.interval_days <= 365);
        assert!(upd.ease_factor <= 3.0);
        easy_now = upd.next_review_date;
        easy_state = SrsState {
            times_tried: upd.times_tried,
            times_correct: upd.times_correct,
            next_review_date: upd.next_review_date,
            interval_days: upd.interval_days,
            ease_factor: upd.ease_factor,
            repetitions: upd.repetitions,
            lapse_count: upd.lapse_count,
            last_reviewed_date: Some(upd.last_reviewed_date),
        };
    }

    assert_eq!(normalize_answer("to be (permanent)"), "be");
    assert!(is_answer_correct(" House. ", &["house".to_string()]));
    assert!(is_answer_correct(
        "dawn, early morning",
        &["early morning".to_string(), "dawn".to_string()]
    ));
    assert!(!is_answer_correct(
        "house, cat",
        &["house".to_string()]
    ));
}

#[test]
fn exporters_roundtrip_and_pdf_docx_valid() {
    let words = vec![
        WordExportRow {
            spanish: vec!["=SUM(1)".to_string()],
            english_meanings: vec!["formula".to_string()],
        },
        WordExportRow {
            spanish: vec!["a,b".to_string()],
            english_meanings: vec!["test".to_string()],
        },
        WordExportRow {
            spanish: vec!["año".to_string()],
            english_meanings: vec!["year".to_string()],
        },
    ];
    let csv = export_csv(&words);
    assert!(csv.starts_with(&[0xEF, 0xBB, 0xBF]));
    let parsed = parse_csv_rows(&csv);
    assert_eq!(
        parsed,
        vec![
            ("=SUM(1)".to_string(), "formula".to_string()),
            ("a,b".to_string(), "test".to_string()),
            ("año".to_string(), "year".to_string()),
        ]
    );

    let tsv = String::from_utf8(export_quizlet_tsv(&words)).unwrap();
    assert!(tsv.contains("año\tyear\n"));

    let docx = export_docx("Mi Lista", &words).unwrap();
    let mut zip = ZipArchive::new(Cursor::new(docx)).unwrap();
    let mut doc_xml = String::new();
    zip.by_name("word/document.xml")
        .unwrap()
        .read_to_string(&mut doc_xml)
        .unwrap();
    assert!(doc_xml.contains("Mi Lista"));
    assert!(doc_xml.contains("año"));

    let long_words: Vec<WordExportRow> = (0..30)
        .map(|idx| WordExportRow {
            spanish: vec![format!("palabra{idx}")],
            english_meanings: vec!["meaning word ".repeat(18)],
        })
        .collect();
    let lines = layout_pdf_lines(
        "Aerospace List",
        &long_words,
        |title_str| title_str.len() as f32 * 10.0,
        |body_str| body_str.len() as f32 * 7.0,
    );
    assert!(lines.iter().map(|line| line.page_number).max().unwrap_or(1) >= 2);
    assert!(wrap_pdf_line("hello world again", 70.0, &|word_str| word_str.len() as f32 * 7.0).len() >= 2);

    let pdf = export_pdf_bytes("Lista", &words);
    assert!(pdf.starts_with(b"%PDF-1.4"));
    assert!(pdf.ends_with(b"%%EOF\n"));
}

#[test]
fn sense_resolver_and_pack_roundtrip() {
    let assets = static_assets();
    assert!(assets.irregular_verbs.contains_key("ser"));
    assert!(assets.false_friends.contains_key("embarazada"));

    let catedratico = DictionaryEntry {
        spanish: "catedrático".to_string(),
        english: vec!["professor".to_string()],
        pos: "NOUN".to_string(),
        profession: false,
        feminine_form: None,
        masculine_form: None,
        invariable: false,
        gender: None,
        plural_form: None,
        conjugation_table: None,
        example_sentences: None,
        synonyms: Some(vec!["profesor".to_string()]),
        antonyms: None,
    };
    let profesor = DictionaryEntry {
        spanish: "profesor".to_string(),
        english: vec!["professor".to_string()],
        pos: "NOUN".to_string(),
        profession: true,
        feminine_form: Some("profesora".to_string()),
        masculine_form: None,
        invariable: false,
        gender: Some("m".to_string()),
        plural_form: Some("profesores".to_string()),
        conjugation_table: None,
        example_sentences: None,
        synonyms: None,
        antonyms: None,
    };
    let resolved = resolve_sense("professor", &[catedratico, profesor.clone()], &assets.common_words)
        .unwrap();
    assert_eq!(resolved.entry.spanish, "profesor");
    assert!(resolved.extra_synonyms.is_empty());

    let pack = DictionaryPack {
        entries: vec![CompactEntryRecord::from(&profesor)],
        inflections: vec![("profesores".to_string(), 0)],
        english: vec![("professor".to_string(), 0)],
    };
    let packed = pack.to_bytes().unwrap();
    let dict = OfflineDictionary::from_pack_bytes(&packed).unwrap();
    assert_eq!(dict.entry_count(), 1);
    assert_eq!(
        dict.resolve_spanish("profesores").unwrap().spanish,
        "profesor"
    );
    let lookup = dict.lookup("professor", TranslationDirection::Auto).unwrap();
    assert_eq!(lookup.word.spanish, "profesor");
    assert_eq!(lookup.word.counterpart_form.as_deref(), Some("profesora"));
    assert_eq!(
        extract_paragraph_words("¡Hola, amigo! Hablamos español hoy."),
        vec!["hola", "amigo", "hablamos", "español", "hoy"]
    );
    assert_eq!(
        filter_example_sentences(&[
            "Synonyms: perro".to_string(),
            "El perro corre.".to_string()
        ]),
        vec!["El perro corre."]
    );
}

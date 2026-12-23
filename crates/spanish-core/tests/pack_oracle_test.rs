use std::io::Write;
use std::time::Instant;

use spanish_core::types::TranslationDirection;
use spanish_core::OfflineDictionary;

#[test]
fn real_dictionary_pack_loads_and_matches_oracle() {
    let pack_path = concat!(
        env!("CARGO_MANIFEST_DIR"),
        "/../../src-tauri/src/assets/dictionary.pack"
    );
    let bytes = std::fs::read(pack_path).expect("Missing built dictionary.pack");
    assert!(bytes.len() < 6_000_000, "Pack too large: {}", bytes.len());

    let t0 = Instant::now();
    let dict = OfflineDictionary::from_pack_bytes(&bytes).expect("decode pack");
    let load_ms = t0.elapsed().as_secs_f64() * 1000.0;
    assert!(dict.entry_count() >= 78_943);

    assert_eq!(dict.resolve_spanish("ninos").expect("nino").spanish, "niño");
    assert_eq!(
        dict.resolve_spanish("canciones").expect("cancion").spanish,
        "canción"
    );

    let t_lookup = Instant::now();
    let run_res = dict.lookup("run", TranslationDirection::EnToEs).expect("run");
    let lookup_ms = t_lookup.elapsed().as_secs_f64() * 1000.0;
    assert_eq!(run_res.word.spanish, "correr");

    let embarazada = dict
        .lookup("embarazada", TranslationDirection::EsToEn)
        .expect("embarazada");
    assert!(embarazada
        .word
        .false_friend_warning
        .as_deref()
        .is_some_and(|warn| warn.contains("pregnant")));

    let _res = writeln!(
        std::io::stdout(),
        "real_pack_entries={} load_ms={load_ms:.1} lookup_ms={lookup_ms:.3}",
        dict.entry_count()
    );
}

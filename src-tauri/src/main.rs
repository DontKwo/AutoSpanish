#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use std::env;
use std::io::Write;
use std::sync::OnceLock;
use std::time::Instant;

use adt_tauri_host::{acquire_single_instance, attach_parent_console_if_needed, HostCliOptions};
use serde_json::{json, Value};
use spanish_core::export::{
    export_csv, export_docx, export_pdf_bytes, export_quizlet_tsv, parse_csv_rows,
};
use spanish_core::grammar::{
    conjugate, extract_paragraph_words, filter_example_sentences, static_assets,
};
use spanish_core::study::{apply_review, is_answer_correct, normalize_answer};
use spanish_core::types::{ReviewRating, SrsState, TranslationDirection, WordExportRow};
use spanish_core::OfflineDictionary;

static DICTIONARY_PACK_BYTES: &[u8] = include_bytes!("assets/dictionary.pack");
static DICTIONARY: OnceLock<Result<OfflineDictionary, String>> = OnceLock::new();

fn dictionary() -> Result<&'static OfflineDictionary, &'static str> {
    DICTIONARY
        .get_or_init(|| OfflineDictionary::from_pack_bytes(DICTIONARY_PACK_BYTES))
        .as_ref()
        .map_err(|e| e.as_str())
}

fn dispatch_method(method: &str, params: &Value) -> Value {
    match method {
        "ping" => match dictionary() {
            Ok(dict) => json!({ "ok": true, "entries": dict.entry_count() }),
            Err(e) => json!({ "ok": false, "error": e }),
        },
        "lookup" => {
            let query = params["query"].as_str().unwrap_or("");
            let dir = match params["direction"].as_str().unwrap_or("AUTO") {
                "ES_TO_EN" => TranslationDirection::EsToEn,
                "EN_TO_ES" => TranslationDirection::EnToEs,
                _ => TranslationDirection::Auto,
            };
            match dictionary() {
                Ok(dict) => match dict.lookup(query, dir) {
                    Some(res) => json!({ "ok": true, "result": res }),
                    None => json!({ "ok": false, "error": "Word not found in offline dictionary" }),
                },
                Err(e) => json!({ "ok": false, "error": e }),
            }
        }
        "search_prefix" => {
            let query = params["query"].as_str().unwrap_or("");
            let limit = params["limit"].as_u64().unwrap_or(20) as usize;
            match dictionary() {
                Ok(dict) => json!({ "ok": true, "entries": dict.search_prefix(query, limit) }),
                Err(e) => json!({ "ok": false, "error": e }),
            }
        }
        "conjugate" => {
            let inf = params["infinitive"].as_str().unwrap_or("");
            json!({ "ok": true, "result": conjugate(inf, None) })
        }
        "apply_review" => {
            let Ok(state) = serde_json::from_value::<SrsState>(params["state"].clone()) else {
                return json!({ "ok": false, "error": "Invalid SRS state" });
            };
            let Some(rating) = params["rating"].as_str().and_then(ReviewRating::from_name) else {
                return json!({ "ok": false, "error": "Invalid review rating" });
            };
            let now_ms = params["nowMs"].as_i64().unwrap_or(0);
            json!({ "ok": true, "update": apply_review(&state, rating, now_ms) })
        }
        "check_answer" => {
            let given = params["given"].as_str().unwrap_or("");
            let accepted: Vec<String> = serde_json::from_value(params["accepted"].clone()).unwrap_or_default();
            json!({
                "ok": true,
                "correct": is_answer_correct(given, &accepted),
                "normalized": normalize_answer(given),
            })
        }
        "extract_paragraph" => {
            let text = params["text"].as_str().unwrap_or("");
            json!({ "ok": true, "tokens": extract_paragraph_words(text) })
        }
        "export_data" => {
            let format = params["format"].as_str().unwrap_or("csv");
            let title = params["title"].as_str().unwrap_or("AutoSpanish Vocabulary");
            let rows: Vec<WordExportRow> = serde_json::from_value(params["words"].clone()).unwrap_or_default();
            let bytes = match format {
                "anki" | "tsv" => export_quizlet_tsv(&rows),
                "docx" => match export_docx(title, &rows) {
                    Ok(b) => b,
                    Err(e) => return json!({ "ok": false, "error": e }),
                },
                "pdf" => export_pdf_bytes(title, &rows),
                _ => export_csv(&rows),
            };
            json!({ "ok": true, "bytes": bytes })
        }
        "parse_csv" => {
            let raw = params["text"].as_str().unwrap_or("");
            let rows = parse_csv_rows(raw.as_bytes());
            json!({ "ok": true, "rows": rows })
        }
        "static_meta" => {
            let assets = static_assets();
            let _ = filter_example_sentences(&[]);
            json!({
                "ok": true,
                "irregularVerbs": assets.irregular_verbs.len(),
                "falseFriends": assets.false_friends.len(),
                "serEstar": assets.ser_estar_adjectives.len(),
            })
        }
        _ => json!({ "ok": false, "error": format!("Unknown method: {method}") }),
    }
}

#[tauri::command]
fn spanish_api(method: String, params_json: String) -> String {
    let params: Value = match serde_json::from_str(&params_json) {
        Ok(v) => v,
        Err(e) => return json!({ "ok": false, "error": e.to_string() }).to_string(),
    };
    dispatch_method(&method, &params).to_string()
}

fn emit_stdout(text: &str) {
    drop(writeln!(std::io::stdout(), "{text}"));
}

fn emit_stderr(text: &str) {
    drop(writeln!(std::io::stderr(), "{text}"));
}

fn run_self_test() -> i32 {
    let start_ts = Instant::now();
    let ping = dispatch_method("ping", &json!({}));
    let lookup_ts = Instant::now();
    let lookup = dispatch_method("lookup", &json!({ "query": "hablar", "direction": "ES_TO_EN" }));
    let lookup_ms = lookup_ts.elapsed().as_secs_f64() * 1000.0;
    let total_ms = start_ts.elapsed().as_secs_f64() * 1000.0;
    let ok = ping["ok"] == true
        && ping["entries"].as_u64().unwrap_or(0) >= 78_000
        && lookup["ok"] == true
        && lookup["result"]["word"]["spanish"] == "hablar";
    emit_stdout(
        &json!({
            "ok": ok,
            "engine": "spanish-core + tauri-v2",
            "entries": ping["entries"],
            "lookup_ms": (lookup_ms * 100.0).round() / 100.0,
            "startup_ms": (total_ms * 10.0).round() / 10.0,
        })
        .to_string(),
    );
    if ok { 0 } else { 1 }
}

fn main() {
    let args: Vec<String> = env::args().skip(1).collect();
    if args.iter().any(|arg| arg == "--help" || arg == "-h") {
        let mut opts = HostCliOptions::default();
        opts.show_help = true;
        attach_parent_console_if_needed(&opts);
        emit_stdout("AutoSpanish Desktop (Tauri v2 + spanish-core)\nUsage: AutoSpanish [--self-test] [--version] [--help]");
        return;
    }
    if args.iter().any(|arg| arg == "--version" || arg == "-V") {
        let mut opts = HostCliOptions::default();
        opts.show_version = true;
        attach_parent_console_if_needed(&opts);
        emit_stdout(&format!("AutoSpanish {}", env!("CARGO_PKG_VERSION")));
        return;
    }
    if args.iter().any(|arg| arg == "--self-test" || arg == "--selftest") {
        let mut opts = HostCliOptions::default();
        opts.self_test = true;
        attach_parent_console_if_needed(&opts);
        std::process::exit(run_self_test());
    }

    let _instance = match acquire_single_instance("autospanish-desktop") {
        Ok(guard) => guard,
        Err(err) => {
            emit_stderr(&err.to_string());
            std::process::exit(1);
        }
    };

    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![spanish_api])
        .setup(|app| {
            let win = tauri::WebviewWindowBuilder::new(
                app,
                "main",
                tauri::WebviewUrl::App("index.html".into()),
            )
            .title("AutoSpanish")
            .inner_size(1200.0, 780.0)
            .min_inner_size(760.0, 540.0)
            .build()?;
            drop(win.set_focus());
            Ok(())
        })
        .run(tauri::generate_context!())
        .unwrap_or_else(|err| {
            emit_stderr(&format!("Tauri runtime failed: {err}"));
            std::process::exit(1);
        });
}

#[cfg(test)]
mod tests {
    #[test]
    fn desktop_dispatch_offline_pack_and_exporters() {
        let ping = super::dispatch_method("ping", &serde_json::json!({}));
        assert_eq!(ping["ok"], true);
        assert!(ping["entries"].as_u64().unwrap_or(0) >= 78_943);

        let lookup = super::dispatch_method(
            "lookup",
            &serde_json::json!({ "query": "embarazada", "direction": "ES_TO_EN" }),
        );
        assert_eq!(lookup["ok"], true);
        assert!(lookup["result"]["word"]["falseFriendWarning"].as_str().is_some_and(|warn| warn.contains("pregnant")));

        let pdf = super::dispatch_method(
            "export_data",
            &serde_json::json!({
                "format": "pdf",
                "title": "Deck",
                "words": [{ "spanish": ["casa"], "englishMeanings": ["house"] }],
            }),
        );
        assert_eq!(pdf["ok"], true);
        assert!(pdf["bytes"].as_array().is_some_and(|bytes| bytes.starts_with(&[serde_json::json!(37), serde_json::json!(80)])));
    }
}

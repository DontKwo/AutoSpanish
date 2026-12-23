"""Builds AutoSpanish dictionary JSON and SQLite assets from Kaikki.org Wiktionary extracts."""

from __future__ import annotations

import argparse
from datetime import datetime, timezone
import gzip
import json
from pathlib import Path
import re
import sqlite3
import sys
import unicodedata
from typing import Any
import urllib.request
import zlib

KAIKKI_SPANISH_URL = "https://kaikki.org/dictionary/Spanish/kaikki.org-dictionary-Spanish.jsonl"
ALT_SEPARATOR_RE = re.compile(r"\s+/\s+|\s+\bor\b\s+")
LABEL_FRAGMENT_RE = re.compile(
    r"^(?:Near-synonyms?|Coordinate terms?|Synonyms?|Antonyms?|Hyponyms?|Hypernyms?|"
    r"Meronyms?|Holonyms?|Troponyms?|Derived terms?|Related terms?|Translations?|See also)\s*:",
    re.IGNORECASE,
)
POS_MAP: dict[str, str] = {
    "noun": "NOUN",
    "name": "NOUN",
    "verb": "VERB",
    "adj": "ADJECTIVE",
    "adv": "ADVERB",
}


def strip_accents(text: str) -> str:
    """Folds combining diacritics so accented and unaccented lookups match."""
    normalized = unicodedata.normalize("NFD", text)
    return "".join(ch for ch in normalized if unicodedata.category(ch) != "Mn")


def strip_to_prefix(gloss: str) -> str:
    """Drops a leading infinitive 'to ' marker from an English gloss."""
    trimmed = gloss.strip()
    if trimmed.lower().startswith("to "):
        return trimmed[3:]
    return trimmed


def gloss_variants(gloss: str) -> list[str]:
    """Expands one English gloss into ordered unique lowercase index keys."""
    trimmed = gloss.strip()
    parts = [part.strip() for part in ALT_SEPARATOR_RE.split(trimmed) if part.strip()]
    seen: dict[str, None] = {}
    for candidate in [trimmed, *parts]:
        forms = (candidate, strip_to_prefix(candidate), candidate.strip().rstrip("?!.").strip())
        for form in forms:
            key = form.lower()
            if key:
                seen[key] = None
    return list(seen.keys())


def clean_examples(raw_examples: list[str] | None) -> list[str] | None:
    """Drops empty lines and Wiktionary label-prefix fragments from examples."""
    if not raw_examples:
        return None
    cleaned = [item.strip() for item in raw_examples if item.strip() and not LABEL_FRAGMENT_RE.match(item.strip())]
    return cleaned or None


def parse_kaikki_gender(tags: list[str]) -> str | None:
    """Maps Wiktionary form tags to grammatical gender codes when unambiguous."""
    tag_set = set(tags)
    if "masculine" in tag_set and "feminine" not in tag_set:
        return "m"
    if "feminine" in tag_set and "masculine" not in tag_set:
        return "f"
    return None


def extract_kaikki_record(record: dict[str, Any]) -> dict[str, Any] | None:
    """Converts one Kaikki.org JSONL object into AutoSpanish's DictionaryEntry shape."""
    if record.get("lang_code") != "es":
        return None
    word = str(record.get("word", "")).strip()
    if not word or " " in word:
        return None

    glosses: list[str] = []
    examples: list[str] = []
    synonyms: list[str] = []
    antonyms: list[str] = []
    head_tags: list[str] = []
    for sense in record.get("senses", []):
        for gloss in sense.get("glosses", []):
            text = str(gloss).strip()
            if text and text not in glosses:
                glosses.append(text)
        for ex in sense.get("examples", []):
            text = str(ex.get("text", "")).strip()
            trans = str(ex.get("translation", "")).strip()
            combined = f"{text}: {trans}" if text and trans else text
            if combined and combined not in examples:
                examples.append(combined)
        for syn in sense.get("synonyms", []):
            w = str(syn.get("word", "")).strip()
            if w and w not in synonyms:
                synonyms.append(w)
        for ant in sense.get("antonyms", []):
            w = str(ant.get("word", "")).strip()
            if w and w not in antonyms:
                antonyms.append(w)
        head_tags.extend(str(t) for t in sense.get("tags", []))

    if not glosses:
        return None

    forms = record.get("forms", [])
    plural_form: str | None = None
    feminine_form: str | None = None
    masculine_form: str | None = None
    for form_obj in forms:
        form_text = str(form_obj.get("form", "")).strip()
        tags = set(form_obj.get("tags", []))
        if not form_text:
            continue
        if "plural" in tags and "feminine" not in tags and plural_form is None:
            plural_form = form_text
        if "feminine" in tags and "singular" in tags and feminine_form is None:
            feminine_form = form_text
        if "masculine" in tags and "singular" in tags and masculine_form is None:
            masculine_form = form_text

    head_tag_set = set(head_tags + [str(t) for t in record.get("tags", [])])
    entry: dict[str, Any] = {
        "spanish": word,
        "english": glosses[:6],
        "pos": POS_MAP.get(str(record.get("pos", "")).lower(), "OTHER"),
    }
    gender = parse_kaikki_gender(list(head_tag_set))
    if gender is not None:
        entry["gender"] = gender
    if "invariable" in head_tag_set:
        entry["invariable"] = True
    if plural_form is not None:
        entry["pluralForm"] = plural_form
    if feminine_form is not None:
        entry["feminineForm"] = feminine_form
    if masculine_form is not None:
        entry["masculineForm"] = masculine_form
    cleaned_ex = clean_examples(examples[:4])
    if cleaned_ex is not None:
        entry["exampleSentences"] = cleaned_ex
    if synonyms:
        entry["synonyms"] = synonyms[:6]
    if antonyms:
        entry["antonyms"] = antonyms[:6]
    return entry


def parse_kaikki_jsonl(kaikki_path: Path) -> list[dict[str, Any]]:
    """Streams a Kaikki JSONL or JSONL.GZ file and merges senses by lowercase headword."""
    opener = gzip.open if kaikki_path.suffix == ".gz" else open
    merged: dict[str, dict[str, Any]] = {}
    with opener(kaikki_path, "rt", encoding="utf-8") as handle:
        for line in handle:
            line = line.strip()
            if not line:
                continue
            parsed = extract_kaikki_record(json.loads(line))
            if parsed is None:
                continue
            key = parsed["spanish"].lower()
            existing = merged.get(key)
            if existing is None:
                merged[key] = parsed
                continue
            for gloss in parsed["english"]:
                if gloss not in existing["english"] and len(existing["english"]) < 8:
                    existing["english"].append(gloss)
            for field in ("gender", "pluralForm", "feminineForm", "masculineForm"):
                if field not in existing and field in parsed:
                    existing[field] = parsed[field]
    return sorted(merged.values(), key=lambda item: item["spanish"].lower())


def load_merged_entries(json_path: Path, core_path: Path | None) -> list[dict[str, Any]]:
    """Loads base entries and appends non-duplicate core entries with cleaned examples."""
    with json_path.open("r", encoding="utf-8") as handle:
        base: list[dict[str, Any]] = json.load(handle)

    known = {entry["spanish"].lower() for entry in base}
    entries: list[dict[str, Any]] = list(base)
    if core_path is not None and core_path.exists():
        with core_path.open("r", encoding="utf-8") as handle:
            core: list[dict[str, Any]] = json.load(handle)
        for item in core:
            if item["spanish"].lower() not in known:
                entries.append(item)
                known.add(item["spanish"].lower())

    for entry in entries:
        cleaned = clean_examples(entry.get("exampleSentences"))
        if cleaned is not None:
            entry["exampleSentences"] = cleaned
        elif "exampleSentences" in entry:
            entry.pop("exampleSentences")
    return entries


def encode_json(value: Any) -> str | None:
    """Encodes optional structured fields as compact UTF-8 JSON."""
    if value is None:
        return None
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def build_sqlite_db(
    entries: list[dict[str, Any]],
    output_path: Path,
    dump_date: str,
    source_url: str,
) -> int:
    """Writes entries and lookup indexes into a compact read-only SQLite database."""
    output_path.parent.mkdir(parents=True, exist_ok=True)
    temp_path = output_path.with_suffix(".db.tmp")
    if temp_path.exists():
        temp_path.unlink()

    conn = sqlite3.connect(temp_path)
    try:
        conn.execute("PRAGMA journal_mode = OFF")
        conn.execute("PRAGMA synchronous = OFF")
        conn.execute("PRAGMA page_size = 4096")
        conn.executescript(
            """
            CREATE TABLE metadata (
                key TEXT PRIMARY KEY NOT NULL,
                value TEXT NOT NULL
            );
            CREATE TABLE entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                spanish TEXT NOT NULL,
                spanish_lower TEXT NOT NULL UNIQUE,
                unaccented_spanish TEXT NOT NULL,
                pos TEXT NOT NULL,
                english_json TEXT NOT NULL,
                profession INTEGER NOT NULL DEFAULT 0,
                feminine_form TEXT,
                masculine_form TEXT,
                invariable INTEGER NOT NULL DEFAULT 0,
                gender TEXT,
                plural_form TEXT,
                conjugation_json TEXT,
                examples_json TEXT,
                synonyms_json TEXT,
                antonyms_json TEXT
            );
            CREATE TABLE inflections (
                form_lower TEXT NOT NULL,
                unaccented_form TEXT NOT NULL,
                entry_id INTEGER NOT NULL
            );
            CREATE TABLE english_index (
                gloss_key TEXT NOT NULL,
                entry_id INTEGER NOT NULL
            );
            """
        )

        entry_rows: list[tuple[Any, ...]] = []
        inflection_rows: list[tuple[str, str, int]] = []
        english_rows: list[tuple[str, int]] = []
        seen_english_pairs: set[tuple[str, int]] = set()

        for row_id, entry in enumerate(entries, start=1):
            spanish = entry["spanish"]
            spanish_lower = spanish.lower()
            entry_rows.append(
                (
                    row_id,
                    spanish,
                    spanish_lower,
                    strip_accents(spanish_lower),
                    entry["pos"],
                    json.dumps(entry["english"], ensure_ascii=False, separators=(",", ":")),
                    1 if entry.get("profession") else 0,
                    entry.get("feminineForm"),
                    entry.get("masculineForm"),
                    1 if entry.get("invariable") else 0,
                    entry.get("gender"),
                    entry.get("pluralForm"),
                    encode_json(entry.get("conjugationTable")),
                    encode_json(entry.get("exampleSentences")),
                    encode_json(entry.get("synonyms")),
                    encode_json(entry.get("antonyms")),
                )
            )
            for field_name in ("feminineForm", "masculineForm", "pluralForm"):
                form = entry.get(field_name)
                if form:
                    form_lower = form.lower()
                    inflection_rows.append((form_lower, strip_accents(form_lower), row_id))
            for meaning in entry["english"]:
                for gloss_key in gloss_variants(meaning):
                    pair = (gloss_key, row_id)
                    if pair not in seen_english_pairs:
                        seen_english_pairs.add(pair)
                        english_rows.append(pair)

        conn.executemany(
            """
            INSERT INTO entries (
                id, spanish, spanish_lower, unaccented_spanish, pos, english_json,
                profession, feminine_form, masculine_form, invariable, gender, plural_form,
                conjugation_json, examples_json, synonyms_json, antonyms_json
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            entry_rows,
        )
        conn.executemany("INSERT INTO inflections (form_lower, unaccented_form, entry_id) VALUES (?, ?, ?)", inflection_rows)
        conn.executemany("INSERT INTO english_index (gloss_key, entry_id) VALUES (?, ?)", english_rows)
        conn.executescript(
            """
            CREATE INDEX idx_entries_unaccented ON entries(unaccented_spanish);
            CREATE INDEX idx_inflections_form ON inflections(form_lower);
            CREATE INDEX idx_inflections_unaccented ON inflections(unaccented_form);
            CREATE INDEX idx_english_gloss ON english_index(gloss_key);
            """
        )

        meta_rows = [
            ("schema_version", "1"),
            ("entry_count", str(len(entries))),
            ("source_url", source_url),
            ("dump_date", dump_date),
            ("built_at", datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")),
        ]
        conn.executemany("INSERT INTO metadata (key, value) VALUES (?, ?)", meta_rows)
        stamp_seed = f"{len(entries)}:{dump_date}".encode("utf-8")
        db_user_version = (zlib.crc32(stamp_seed) & 0x7FFF_FFFF) or 1
        conn.commit()
        conn.execute("VACUUM")
    finally:
        conn.close()

    # Stamp SQLite header user_version bytes (offset 60, big-endian uint32) cleanly.
    with temp_path.open("r+b") as db_handle:
        db_handle.seek(60)
        db_handle.write(db_user_version.to_bytes(4, "big"))

    if output_path.exists():
        output_path.unlink()
    temp_path.replace(output_path)
    return len(entries)


def build_dictionary_pack(db_path: Path, pack_out: Path) -> int:
    """Packs SQLite entries, inflections, and English gloss indexes into a compressed ASPK blob."""
    conn = sqlite3.connect(db_path)
    entries: list[dict[str, Any]] = []
    inflections: list[list[Any]] = []
    english: list[list[Any]] = []
    try:
        id_map: dict[int, int] = {}
        rows = conn.execute(
            """
            SELECT id, spanish, pos, english_json, profession, feminine_form, masculine_form,
                   invariable, gender, plural_form, conjugation_json, examples_json,
                   synonyms_json, antonyms_json
            FROM entries
            ORDER BY id ASC
            """
        )
        for idx, row in enumerate(rows):
            id_map[int(row[0])] = idx
            rec: dict[str, Any] = {
                "s": row[1],
                "p": row[2],
                "e": json.loads(row[3]),
            }
            if row[4]:
                rec["pr"] = True
            if row[5]:
                rec["ff"] = row[5]
            if row[6]:
                rec["mf"] = row[6]
            if row[7]:
                rec["iv"] = True
            if row[8]:
                rec["g"] = row[8]
            if row[9]:
                rec["pl"] = row[9]
            if row[10]:
                rec["c"] = json.loads(row[10])
            if row[11]:
                rec["ex"] = json.loads(row[11])
            if row[12]:
                rec["sy"] = json.loads(row[12])
            if row[13]:
                rec["an"] = json.loads(row[13])
            entries.append(rec)

        for form_lower, entry_id in conn.execute("SELECT form_lower, entry_id FROM inflections ORDER BY rowid ASC"):
            mapped = id_map.get(int(entry_id))
            if mapped is not None:
                inflections.append([form_lower, mapped])

        for gloss_key, entry_id in conn.execute("SELECT gloss_key, entry_id FROM english_index ORDER BY rowid ASC"):
            mapped = id_map.get(int(entry_id))
            if mapped is not None:
                english.append([gloss_key, mapped])
    finally:
        conn.close()

    payload = json.dumps(
        {"entries": entries, "inflections": inflections, "english": english},
        ensure_ascii=False,
        separators=(",", ":"),
    ).encode("utf-8")
    compressed = zlib.compress(payload, level=9)
    pack_out.parent.mkdir(parents=True, exist_ok=True)
    temp_out = pack_out.with_suffix(".pack.tmp")
    temp_out.write_bytes(b"ASPK\x01\x00" + compressed)
    temp_out.replace(pack_out)
    return len(entries)


def export_sqlite_to_json(db_path: Path, json_out: Path) -> int:
    """Exports rows from an existing dictionary SQLite database back into dictionary JSON."""
    conn = sqlite3.connect(db_path)
    entries: list[dict[str, Any]] = []
    try:
        rows = conn.execute(
            """
            SELECT spanish, english_json, pos, profession, feminine_form, masculine_form,
                   invariable, gender, plural_form, conjugation_json, examples_json,
                   synonyms_json, antonyms_json
            FROM entries
            ORDER BY id ASC
            """
        )
        for row in rows:
            entry: dict[str, Any] = {
                "spanish": row[0],
                "english": json.loads(row[1]),
                "pos": row[2],
            }
            if row[3]:
                entry["profession"] = True
            if row[4]:
                entry["feminineForm"] = row[4]
            if row[5]:
                entry["masculineForm"] = row[5]
            if row[6]:
                entry["invariable"] = True
            if row[7]:
                entry["gender"] = row[7]
            if row[8]:
                entry["pluralForm"] = row[8]
            if row[9]:
                entry["conjugationTable"] = json.loads(row[9])
            if row[10]:
                entry["exampleSentences"] = json.loads(row[10])
            if row[11]:
                entry["synonyms"] = json.loads(row[11])
            if row[12]:
                entry["antonyms"] = json.loads(row[12])
            entries.append(entry)
    finally:
        conn.close()

    json_out.parent.mkdir(parents=True, exist_ok=True)
    with json_out.open("w", encoding="utf-8") as handle:
        json.dump(entries, handle, ensure_ascii=False, separators=(",", ":"))
    return len(entries)


def download_kaikki_dump(dest: Path) -> Path:
    """Downloads the latest Spanish Wiktionary JSONL dump from Kaikki.org."""
    dest.parent.mkdir(parents=True, exist_ok=True)
    urllib.request.urlretrieve(KAIKKI_SPANISH_URL, dest)
    return dest


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    """Parses CLI flags for rebuilding dictionary JSON or SQLite assets."""
    parser = argparse.ArgumentParser(description="Build AutoSpanish dictionary JSON and SQLite assets.")
    parser.add_argument("--kaikki-input", type=Path, help="Path to Kaikki.org Spanish JSONL or JSONL.GZ extract.")
    parser.add_argument("--download", action="store_true", help="Download Kaikki.org Spanish extract before building.")
    parser.add_argument("--from-json", type=Path, help="Existing dictionary JSON to compile into SQLite.")
    parser.add_argument(
        "--core",
        type=Path,
        default=Path("app/src/main/assets/core_words.json"),
        help="Optional core function words JSON merged after base entries.",
    )
    parser.add_argument("--json-out", type=Path, help="Optional path to write regenerated dictionary JSON.")
    parser.add_argument(
        "--export-json-from-db",
        type=Path,
        help="Export dictionary JSON from an existing SQLite asset.",
    )
    parser.add_argument(
        "--pack-out",
        type=Path,
        help="Optional compact ASPK zlib binary pack output path built from SQLite.",
    )
    parser.add_argument(
        "--db-out",
        type=Path,
        default=Path("app/src/main/assets/dictionary.db"),
        help="Output SQLite asset path.",
    )
    parser.add_argument(
        "--dump-date",
        default="2026-11-07",
        help="Wiktionary/Kaikki snapshot date recorded in SQLite metadata.",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    """Executes the requested dictionary build or export step."""
    args = parse_args(argv)

    if args.export_json_from_db is not None:
        json_target = args.json_out or Path("dictionary.json")
        count = export_sqlite_to_json(args.export_json_from_db, json_target)
        print(f"Exported {count} entries to {json_target}")
        return 0

    if args.pack_out is not None and not args.download and args.kaikki_input is None and args.from_json is None:
        count = build_dictionary_pack(args.db_out, args.pack_out)
        size_mb = args.pack_out.stat().st_size / (1024 * 1024)
        print(f"Built compressed dictionary pack {args.pack_out} ({count} entries, {size_mb:.2f} MB)")
        return 0

    entries: list[dict[str, Any]]
    if args.download or args.kaikki_input is not None:
        kaikki_file = args.kaikki_input or Path("build/kaikki-spanish.jsonl")
        if args.download:
            print(f"Downloading {KAIKKI_SPANISH_URL} -> {kaikki_file}")
            download_kaikki_dump(kaikki_file)
        entries = parse_kaikki_jsonl(kaikki_file)
        if args.json_out is not None:
            args.json_out.parent.mkdir(parents=True, exist_ok=True)
            with args.json_out.open("w", encoding="utf-8") as handle:
                json.dump(entries, handle, ensure_ascii=False, separators=(",", ":"))
        known = {e["spanish"].lower() for e in entries}
        if args.core is not None and args.core.exists():
            with args.core.open("r", encoding="utf-8") as handle:
                for item in json.load(handle):
                    if item["spanish"].lower() not in known:
                        entries.append(item)
                        known.add(item["spanish"].lower())
    elif args.from_json is not None:
        entries = load_merged_entries(args.from_json, args.core)
    else:
        print("Specify --from-json, --kaikki-input, --download, or --export-json-from-db.", file=sys.stderr)
        return 2

    count = build_sqlite_db(entries, args.db_out, args.dump_date, KAIKKI_SPANISH_URL)
    size_mb = args.db_out.stat().st_size / (1024 * 1024)
    print(f"Built SQLite dictionary {args.db_out} ({count} entries, {size_mb:.2f} MB)")
    if args.pack_out is not None:
        build_dictionary_pack(args.db_out, args.pack_out)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

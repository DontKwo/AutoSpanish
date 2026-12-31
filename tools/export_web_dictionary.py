"""Export AutoSpanish SQLite dictionary and JSON assets into static web shards."""

from __future__ import annotations

import json
import shutil
import sqlite3
import sys
import unicodedata
from pathlib import Path
from typing import Any

NUM_SHARDS = 128

ASSET_FILES = (
    "core_words.json",
    "false_friends.json",
    "irregular_verbs.json",
    "preposition_pairings.json",
    "regional_variants.json",
    "ser_estar_adjectives.json",
)


def strip_accents(text: str) -> str:
    """Fold diacritics into plain ASCII lowercase text for bucket indexing."""
    decomposed = unicodedata.normalize("NFKD", text)
    return "".join(ch for ch in decomposed if not unicodedata.combining(ch)).lower().strip()


def shard_id_for_token(token: str) -> str:
    """Map an unaccented lookup token deterministically via FNV-1a to a hex shard id."""
    normalized = strip_accents(token)
    acc = 0x811C9DC5
    for byte in normalized.encode("utf-8"):
        acc = ((acc ^ byte) * 0x01000193) & 0xFFFFFFFF
    return f"{(acc % NUM_SHARDS):02x}"


def _decode_json_list(raw: str | None) -> list[str]:
    """Decode a JSON string column into a cleaned list of strings."""
    if not raw:
        return []
    parsed = json.loads(raw)
    if isinstance(parsed, list):
        return [str(item) for item in parsed if str(item).strip()]
    return []


def _decode_conj(raw: str | None) -> dict[str, Any]:
    """Decode an optional JSON conjugation dictionary."""
    if not raw:
        return {}
    parsed = json.loads(raw)
    return parsed if isinstance(parsed, dict) else {}


def export_web_dictionary(assets_dir: Path, out_dir: Path) -> dict[str, int]:
    """Export SQLite dictionary shards and JSON reference tables to out_dir."""
    db_path = assets_dir / "dictionary.db"
    if not db_path.is_file():
        raise FileNotFoundError(f"Missing SQLite dictionary at {db_path}")

    dict_dir = out_dir / "dict"
    static_assets_dir = out_dir / "assets"
    dict_dir.mkdir(parents=True, exist_ok=True)
    static_assets_dir.mkdir(parents=True, exist_ok=True)

    for filename in ASSET_FILES:
        src = assets_dir / filename
        if src.is_file():
            shutil.copy2(src, static_assets_dir / filename)

    buckets: dict[str, dict[str, Any]] = {
        f"{idx:02x}": {"entries": [], "inflections": {}, "english": {}}
        for idx in range(NUM_SHARDS)
    }

    conn = sqlite3.connect(str(db_path))
    try:
        entries_by_id: dict[int, dict[str, Any]] = {}
        cur = conn.execute(
            "SELECT id, spanish, spanish_lower, unaccented_spanish, pos, english_json, "
            "gender, plural_form, feminine_form, masculine_form, invariable, "
            "conjugation_json, synonyms_json, examples_json "
            "FROM entries ORDER BY id"
        )
        for row in cur:
            entry_id = int(row[0])
            rec: dict[str, Any] = {
                "id": entry_id,
                "spanish": row[1],
                "lower": row[2],
                "unaccented": row[3],
                "pos": row[4],
                "english": _decode_json_list(row[5]),
            }
            if row[6]:
                rec["gender"] = row[6]
            if row[7]:
                rec["plural"] = row[7]
            if row[8]:
                rec["feminine"] = row[8]
            if row[9]:
                rec["masculine"] = row[9]
            if row[10]:
                rec["invariable"] = True
            conj = _decode_conj(row[11])
            if conj:
                rec["conjugations"] = conj
            syns = _decode_json_list(row[12])
            if syns:
                rec["synonyms"] = syns
            exs = _decode_json_list(row[13])
            if exs:
                rec["examples"] = exs[:2]

            entries_by_id[entry_id] = rec
            sid = shard_id_for_token(row[3] or row[2])
            buckets[sid]["entries"].append(rec)

        inf_count = 0
        for form_lower, unaccented_form, entry_id in conn.execute(
            "SELECT form_lower, unaccented_form, entry_id FROM inflections"
        ):
            rec = entries_by_id.get(int(entry_id))
            if rec is None:
                continue
            key = strip_accents(unaccented_form or form_lower)
            sid = shard_id_for_token(key)
            inf_map: dict[str, list[dict[str, Any]]] = buckets[sid]["inflections"]
            hit_list = inf_map.setdefault(key, [])
            if len(hit_list) < 6:
                hit_list.append(rec)
                inf_count += 1

        en_count = 0
        for gloss_key, entry_id in conn.execute("SELECT gloss_key, entry_id FROM english_index"):
            rec = entries_by_id.get(int(entry_id))
            if rec is None:
                continue
            key = strip_accents(gloss_key)
            if not key:
                continue
            sid = shard_id_for_token(key)
            en_map: dict[str, list[dict[str, Any]]] = buckets[sid]["english"]
            hit_list = en_map.setdefault(key, [])
            if len(hit_list) < 8:
                hit_list.append(rec)
                en_count += 1
    finally:
        conn.close()

    for sid, payload in buckets.items():
        (dict_dir / f"{sid}.json").write_text(
            json.dumps(payload, ensure_ascii=False, separators=(",", ":")),
            encoding="utf-8",
            newline="\n",
        )

    summary = {
        "entries": len(entries_by_id),
        "inflections": inf_count,
        "english": en_count,
        "shards": NUM_SHARDS,
    }
    (dict_dir / "meta.json").write_text(
        json.dumps(summary, indent=2) + "\n",
        encoding="utf-8",
        newline="\n",
    )
    return summary


def main() -> int:
    """CLI entry point exporting AutoSpanish web dictionary shards."""
    repo_root = Path(__file__).resolve().parent.parent
    assets_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else repo_root / "app" / "src" / "main" / "assets"
    out_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else repo_root / "web" / "public"
    summary = export_web_dictionary(assets_dir, out_dir)
    print(json.dumps(summary))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

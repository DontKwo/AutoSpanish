"""Unit tests for tools/build_dictionary.py."""

from __future__ import annotations

import json
from pathlib import Path
import sqlite3
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parent))

from build_dictionary import (
    build_dictionary_pack,
    build_sqlite_db,
    clean_examples,
    export_sqlite_to_json,
    extract_kaikki_record,
    gloss_variants,
    strip_accents,
)


class BuildDictionaryTest(unittest.TestCase):
    def test_strip_accents_and_gloss_variants(self) -> None:
        self.assertEqual(strip_accents("canción"), "cancion")
        self.assertEqual(strip_accents("niño"), "nino")
        self.assertEqual(gloss_variants("to eat / dine?"), ["to eat / dine?", "eat / dine?", "to eat / dine", "to eat", "eat", "dine?", "dine"])

    def test_clean_examples_drops_editorial_labels(self) -> None:
        cleaned = clean_examples(
            [
                "Near-synonyms: perro, chucho",
                "Coordinate term: gato",
                "El perro corre rápido.: The dog runs fast.",
            ]
        )
        self.assertEqual(cleaned, ["El perro corre rápido.: The dog runs fast."])

    def test_extract_kaikki_record_maps_fields(self) -> None:
        raw = {
            "lang_code": "es",
            "word": "gato",
            "pos": "noun",
            "tags": ["masculine"],
            "forms": [
                {"form": "gatos", "tags": ["plural"]},
                {"form": "gata", "tags": ["feminine", "singular"]},
            ],
            "senses": [
                {
                    "glosses": ["cat"],
                    "examples": [{"text": "El gato duerme.", "translation": "The cat sleeps."}],
                    "synonyms": [{"word": "minino"}],
                }
            ],
        }
        entry = extract_kaikki_record(raw)
        assert entry is not None
        self.assertEqual(entry["spanish"], "gato")
        self.assertEqual(entry["pos"], "NOUN")
        self.assertEqual(entry["gender"], "m")
        self.assertEqual(entry["pluralForm"], "gatos")
        self.assertEqual(entry["feminineForm"], "gata")
        self.assertEqual(entry["synonyms"], ["minino"])

    def test_sqlite_build_and_export_roundtrip(self) -> None:
        entries = [
            {
                "spanish": "niño",
                "english": ["child", "boy"],
                "pos": "NOUN",
                "gender": "m",
                "pluralForm": "niños",
                "feminineForm": "niña",
                "exampleSentences": ["El niño juega."],
            },
            {
                "spanish": "muy",
                "english": ["very"],
                "pos": "ADVERB",
            },
        ]
        with tempfile.TemporaryDirectory() as tmp_root:
            tmp_dir = Path(tmp_root)
            db_path = tmp_dir / "dictionary.db"
            count = build_sqlite_db(entries, db_path, "2026-11-07", "https://example.invalid")
            self.assertEqual(count, 2)

            conn = sqlite3.connect(db_path)
            try:
                user_ver = conn.execute("PRAGMA user_version").fetchone()[0]
                self.assertGreater(user_ver, 0)
                meta = dict(conn.execute("SELECT key, value FROM metadata").fetchall())
                self.assertEqual(meta["dump_date"], "2026-11-07")
                self.assertEqual(meta["entry_count"], "2")
            finally:
                conn.close()

            exported_path = tmp_dir / "out.json"
            self.assertEqual(export_sqlite_to_json(db_path, exported_path), 2)
            exported = json.loads(exported_path.read_text(encoding="utf-8"))
            self.assertEqual(exported[0]["pluralForm"], "niños")
            self.assertEqual(exported[1]["english"], ["very"])

            pack_path = tmp_dir / "dictionary.pack"
            self.assertEqual(build_dictionary_pack(db_path, pack_path), 2)
            raw_pack = pack_path.read_bytes()
            self.assertTrue(raw_pack.startswith(b"ASPK\x01\x00"))
            pack_data = json.loads(zlib.decompress(raw_pack[6:]).decode("utf-8"))
            self.assertEqual(len(pack_data["entries"]), 2)
            self.assertEqual(pack_data["entries"][0]["s"], "niño")
            self.assertIn(["niños", 0], pack_data["inflections"])


if __name__ == "__main__":
    unittest.main()

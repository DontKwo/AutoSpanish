"""Unit tests for static web dictionary exporter."""

from __future__ import annotations

import json
import sqlite3
import tempfile
import unittest
from pathlib import Path

from tools.export_web_dictionary import export_web_dictionary, shard_id_for_token, strip_accents


def _seed_test_db(db_path: Path) -> None:
    """Create a minimal dictionary.db fixture matching Android schema."""
    conn = sqlite3.connect(str(db_path))
    conn.executescript(
        """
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
    conn.execute(
        "INSERT INTO entries (id, spanish, spanish_lower, unaccented_spanish, pos, english_json, gender, plural_form) "
        "VALUES (1, 'canción', 'canción', 'cancion', 'NOUN', '[\"song\"]', 'f', 'canciones')"
    )
    conn.execute("INSERT INTO inflections VALUES ('canciones', 'canciones', 1)")
    conn.execute("INSERT INTO english_index VALUES ('song', 1)")
    conn.commit()
    conn.close()


class ExportWebDictionaryTest(unittest.TestCase):
    """Verify deterministic hashing and shard export across entries and indexes."""

    def test_strip_accents_and_deterministic_shard(self) -> None:
        self.assertEqual(strip_accents("Canción"), "cancion")
        self.assertEqual(shard_id_for_token("Canción"), shard_id_for_token("cancion"))

    def test_export_creates_searchable_shards(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            assets = root / "assets"
            out = root / "public"
            assets.mkdir()
            (assets / "core_words.json").write_text("[]", encoding="utf-8")
            _seed_test_db(assets / "dictionary.db")

            summary = export_web_dictionary(assets, out)
            self.assertEqual(summary["entries"], 1)
            self.assertEqual(summary["inflections"], 1)
            self.assertEqual(summary["english"], 1)
            self.assertTrue((out / "assets" / "core_words.json").is_file())

            sid = shard_id_for_token("cancion")
            shard_data = json.loads((out / "dict" / f"{sid}.json").read_text(encoding="utf-8"))
            self.assertEqual(shard_data["entries"][0]["spanish"], "canción")


if __name__ == "__main__":
    unittest.main()

"""Unit tests for the AutoSpanish desktop HTTP and SQLite host."""

from __future__ import annotations

import json
import sqlite3
import tempfile
import threading
import unittest
import urllib.request
from pathlib import Path

from desktop.autospanish_desktop import create_server, query_dictionary, strip_accents


def _create_fixture(root: Path) -> tuple[Path, Path]:
    """Create temporary web dist and dictionary assets for server tests."""
    web_dir = root / "web_dist"
    assets_dir = root / "assets"
    web_dir.mkdir()
    assets_dir.mkdir()
    (web_dir / "index.html").write_text("<html><body>AutoSpanish</body></html>", encoding="utf-8")
    (assets_dir / "core_words.json").write_text('[{"spanish":"casa","english":["house"]}]', encoding="utf-8")
    conn = sqlite3.connect(str(assets_dir / "dictionary.db"))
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
        CREATE TABLE inflections (form_lower TEXT NOT NULL, unaccented_form TEXT NOT NULL, entry_id INTEGER NOT NULL);
        CREATE TABLE english_index (gloss_key TEXT NOT NULL, entry_id INTEGER NOT NULL);
        """
    )
    conn.execute("INSERT INTO entries (id, spanish, spanish_lower, unaccented_spanish, pos, english_json) VALUES (1, 'hablar', 'hablar', 'hablar', 'VERB', '[\"to speak\"]')")
    conn.execute("INSERT INTO english_index VALUES ('to speak', 1)")
    conn.commit()
    conn.close()
    return web_dir, assets_dir


class DesktopServerTest(unittest.TestCase):
    """Validate SQLite queries and localhost HTTP handlers."""

    def test_strip_accents(self) -> None:
        self.assertEqual(strip_accents("Mañana "), "manana")

    def test_query_and_server_endpoints(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            web_dir, assets_dir = _create_fixture(Path(temp_dir))
            self.assertEqual(query_dictionary(assets_dir / "dictionary.db", "hablar")[0]["spanish"], "hablar")
            srv = create_server(web_dir, assets_dir, port=0)
            thread = threading.Thread(target=srv.serve_forever, daemon=True)
            thread.start()
            try:
                base = f"http://127.0.0.1:{srv.server_address[1]}"
                with urllib.request.urlopen(f"{base}/api/health", timeout=5) as resp:
                    health = json.loads(resp.read().decode("utf-8"))
                self.assertTrue(health["ok"])
                with urllib.request.urlopen(f"{base}/api/lookup?q=hablar", timeout=5) as resp:
                    data = json.loads(resp.read().decode("utf-8"))
                self.assertEqual(data["results"][0]["spanish"], "hablar")
                with urllib.request.urlopen(f"{base}/api/lookup?q=hablar", timeout=5) as resp:
                    cached = json.loads(resp.read().decode("utf-8"))
                self.assertEqual(cached["results"][0]["spanish"], "hablar")
                with urllib.request.urlopen(f"{base}/assets/core_words.json", timeout=5) as resp:
                    core = json.loads(resp.read().decode("utf-8"))
                self.assertEqual(core[0]["spanish"], "casa")
            finally:
                srv.shutdown()
                srv.server_close()


if __name__ == "__main__":
    unittest.main()

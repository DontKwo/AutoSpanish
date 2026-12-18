"""Desktop companion launcher serving AutoSpanish UI and SQLite offline dictionary."""

from __future__ import annotations

import argparse
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import importlib
import json
from pathlib import Path
import sqlite3
import sys
import threading
import unicodedata
import urllib.parse
import webbrowser

HOST = "127.0.0.1"

ALLOWED_ASSETS = {
    "core_words.json",
    "false_friends.json",
    "irregular_verbs.json",
    "preposition_pairings.json",
    "regional_variants.json",
    "ser_estar_adjectives.json",
}


def strip_accents(text: str) -> str:
    """Fold Spanish diacritics into lowercase ASCII for indexed lookup."""
    decomposed = unicodedata.normalize("NFKD", text)
    return "".join(ch for ch in decomposed if not unicodedata.combining(ch)).lower().strip()


def resolve_bundle_paths() -> tuple[Path, Path]:
    """Locate bundled or repository web/dist and assets directories."""
    meipass = getattr(sys, "_MEIPASS", None)
    if isinstance(meipass, str):
        base = Path(meipass)
        return base / "web_dist", base / "assets"
    root = Path(__file__).resolve().parent.parent
    return root / "web" / "dist", root / "app" / "src" / "main" / "assets"


def _row_to_entry(row: tuple[object, ...]) -> dict[str, object]:
    """Format a SQLite dictionary row into a JSON-serializable response."""
    conj = json.loads(str(row[11])) if row[11] else {}
    syns = json.loads(str(row[12])) if row[12] else []
    exs = json.loads(str(row[13])) if row[13] else []
    return {
        "id": int(str(row[0])),
        "spanish": str(row[1]),
        "lower": str(row[2]),
        "unaccented": str(row[3]),
        "pos": str(row[4]),
        "english": json.loads(str(row[5])) if row[5] else [],
        "gender": row[6],
        "plural": row[7],
        "feminine": row[8],
        "masculine": row[9],
        "invariable": bool(row[10]),
        "conjugations": conj if isinstance(conj, dict) else {},
        "synonyms": syns if isinstance(syns, list) else [],
        "examples": exs[:2] if isinstance(exs, list) else [],
    }


def query_dictionary(db_path: Path, raw_query: str, limit: int = 25) -> list[dict[str, object]]:
    """Search Spanish headwords, inflections, and English glosses offline."""
    token = strip_accents(raw_query)
    if not token or not db_path.is_file():
        return []

    conn = sqlite3.connect(str(db_path))
    try:
        seen: set[int] = set()
        out: list[dict[str, object]] = []

        def collect(rows: list[tuple[object, ...]]) -> None:
            for row in rows:
                eid = int(str(row[0]))
                if eid not in seen:
                    seen.add(eid)
                    out.append(_row_to_entry(row))
                    if len(out) >= limit:
                        return

        collect(
            conn.execute(
                "SELECT e.id, e.spanish, e.spanish_lower, e.unaccented_spanish, e.pos, "
                "e.english_json, e.gender, e.plural_form, e.feminine_form, "
                "e.masculine_form, e.invariable, e.conjugation_json, "
                "e.synonyms_json, e.examples_json "
                "FROM entries e WHERE e.unaccented_spanish = ? LIMIT ?",
                (token, limit),
            ).fetchall()
        )
        if len(out) < limit:
            collect(
                conn.execute(
                    "SELECT e.id, e.spanish, e.spanish_lower, e.unaccented_spanish, e.pos, "
                    "e.english_json, e.gender, e.plural_form, e.feminine_form, "
                    "e.masculine_form, e.invariable, e.conjugation_json, "
                    "e.synonyms_json, e.examples_json "
                    "FROM inflections i JOIN entries e ON e.id = i.entry_id "
                    "WHERE i.unaccented_form = ? LIMIT ?",
                    (token, limit),
                ).fetchall()
            )
        if len(out) < limit:
            collect(
                conn.execute(
                    "SELECT e.id, e.spanish, e.spanish_lower, e.unaccented_spanish, e.pos, "
                    "e.english_json, e.gender, e.plural_form, e.feminine_form, "
                    "e.masculine_form, e.invariable, e.conjugation_json, "
                    "e.synonyms_json, e.examples_json "
                    "FROM english_index g JOIN entries e ON e.id = g.entry_id "
                    "WHERE g.gloss_key = ? LIMIT ?",
                    (token, limit),
                ).fetchall()
            )
        if len(out) < limit:
            collect(
                conn.execute(
                    "SELECT e.id, e.spanish, e.spanish_lower, e.unaccented_spanish, e.pos, "
                    "e.english_json, e.gender, e.plural_form, e.feminine_form, "
                    "e.masculine_form, e.invariable, e.conjugation_json, "
                    "e.synonyms_json, e.examples_json "
                    "FROM entries e WHERE e.unaccented_spanish LIKE ? LIMIT ?",
                    (f"{token}%", limit),
                ).fetchall()
            )
        if len(out) < limit:
            collect(
                conn.execute(
                    "SELECT e.id, e.spanish, e.spanish_lower, e.unaccented_spanish, e.pos, "
                    "e.english_json, e.gender, e.plural_form, e.feminine_form, "
                    "e.masculine_form, e.invariable, e.conjugation_json, "
                    "e.synonyms_json, e.examples_json "
                    "FROM english_index g JOIN entries e ON e.id = g.entry_id "
                    "WHERE g.gloss_key LIKE ? LIMIT ?",
                    (f"{token}%", limit),
                ).fetchall()
            )
        return out[:limit]
    finally:
        conn.close()


MIME_TYPES = {
    ".html": "text/html; charset=utf-8",
    ".js": "application/javascript; charset=utf-8",
    ".css": "text/css; charset=utf-8",
    ".json": "application/json; charset=utf-8",
    ".png": "image/png",
    ".svg": "image/svg+xml",
    ".ico": "image/x-icon",
}


def _load_static_blobs(web_dir: Path) -> dict[str, tuple[bytes, str]]:
    """Preload built frontend files and fixed MIME types at server startup."""
    resolved_web = web_dir.resolve()
    blobs: dict[str, tuple[bytes, str]] = {}
    if not resolved_web.is_dir():
        return blobs
    for item in resolved_web.rglob("*"):
        if item.is_file():
            rel = item.relative_to(resolved_web).as_posix()
            mime = MIME_TYPES.get(item.suffix.lower(), "application/octet-stream")
            blobs[rel] = (item.read_bytes(), mime)
    return blobs


def _load_asset_blobs(assets_dir: Path) -> dict[str, bytes]:
    """Preload allowlisted JSON dictionary assets at server startup."""
    resolved_assets = assets_dir.resolve()
    blobs: dict[str, bytes] = {}
    for filename in ALLOWED_ASSETS:
        candidate = resolved_assets / filename
        if candidate.is_file():
            blobs[filename] = candidate.read_bytes()
    return blobs


def create_server(web_dir: Path, assets_dir: Path, port: int = 0) -> ThreadingHTTPServer:
    """Instantiate the localhost HTTP server for UI static assets and SQLite lookup."""
    db_path = assets_dir / "dictionary.db"
    static_blobs = _load_static_blobs(web_dir)
    asset_blobs = _load_asset_blobs(assets_dir)

    class RequestHandler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args: object) -> None:
            return

        def _send_json(self, status: HTTPStatus, payload: object) -> None:
            body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self) -> None:
            parsed = urllib.parse.urlsplit(self.path)
            path = parsed.path

            if path == "/api/health":
                self._send_json(HTTPStatus.OK, {"ok": True, "db": db_path.is_file()})
                return

            if path == "/api/lookup":
                params = urllib.parse.parse_qs(parsed.query)
                query = params.get("q", [""])[0]
                self._send_json(HTTPStatus.OK, {"results": query_dictionary(db_path, query)})
                return

            if path.startswith("/assets/"):
                name = path.removeprefix("/assets/")
                asset_data = asset_blobs.get(name)
                if asset_data is not None:
                    self.send_response(HTTPStatus.OK)
                    self.send_header("Content-Type", "application/json; charset=utf-8")
                    self.send_header("Content-Length", str(len(asset_data)))
                    self.end_headers()
                    self.wfile.write(asset_data)
                    return

            rel = "index.html" if path in ("", "/") else path.lstrip("/")
            entry = static_blobs.get(rel) or static_blobs.get("index.html")
            if entry is None:
                self.send_error(HTTPStatus.NOT_FOUND)
                return

            data, mime_type = entry
            self.send_response(HTTPStatus.OK)
            self.send_header("Content-Type", mime_type)
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

    return ThreadingHTTPServer((HOST, port), RequestHandler)


def run_self_test(web_dir: Path, assets_dir: Path) -> int:
    """Verify bundled web files and SQLite dictionary lookups succeed."""
    index_file = web_dir / "index.html"
    db_file = assets_dir / "dictionary.db"
    if not index_file.is_file():
        print(f"Missing frontend bundle at {index_file}", file=sys.stderr)
        return 1
    if not db_file.is_file():
        print(f"Missing dictionary database at {db_file}", file=sys.stderr)
        return 1
    hits = query_dictionary(db_file, "hablar", limit=5)
    if not hits:
        print("Dictionary lookup self-test returned no results for 'hablar'", file=sys.stderr)
        return 1
    print(f"AutoSpanish self-test passed (entries verified, top={hits[0]['spanish']}).")
    return 0


def main() -> int:
    """Run AutoSpanish desktop UI, headless server, or built-in self-test."""
    parser = argparse.ArgumentParser(description="AutoSpanish Desktop Host")
    parser.add_argument("--self-test", action="store_true", help="Verify assets and exit")
    parser.add_argument("--headless-server", action="store_true", help="Serve API and print READY URL")
    parser.add_argument("--port", type=int, default=0, help="Port override")
    args = parser.parse_args()

    web_dir, assets_dir = resolve_bundle_paths()
    if args.self_test:
        return run_self_test(web_dir, assets_dir)

    server = create_server(web_dir, assets_dir, args.port)
    actual_port = server.server_address[1]
    url = f"http://{HOST}:{actual_port}/"

    if args.headless_server:
        print(f"READY {url}", flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            return 0
        return 0

    try:
        webview = importlib.import_module("webview")
    except ImportError:
        webbrowser.open(url)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            return 0
        return 0

    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        webview.create_window("AutoSpanish", url, width=1240, height=840, min_size=(360, 640))
        webview.start()
    finally:
        server.shutdown()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

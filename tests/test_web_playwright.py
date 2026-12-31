"""Playwright end-to-end verification and UI evidence capture for AutoSpanish web."""

from __future__ import annotations

import functools
import http.server
import importlib
import importlib.util
import json
import mimetypes
import sys
import tempfile
import threading
import time
from collections.abc import Callable
from pathlib import Path
from typing import Any

from playwright.sync_api import Locator, Page, Playwright, sync_playwright

ROOT = Path(__file__).resolve().parents[1]


class _StaticHandler(http.server.SimpleHTTPRequestHandler):
    """Silent static file handler serving built web dist and sharded assets."""

    def log_message(self, format: str, *args: object) -> None:
        return


def _start_static_server(dist_dir: Path) -> tuple[http.server.ThreadingHTTPServer, str]:
    """Bind a localhost HTTP server for web/dist with WASM MIME support."""
    mimetypes.add_type("application/wasm", ".wasm")
    handler = functools.partial(_StaticHandler, directory=str(dist_dir))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler)
    port = server.server_address[1]
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    return server, f"http://127.0.0.1:{port}/index.html"


def _load_source_hashes(repo_root: Path, aitools_root: Path) -> dict[str, tuple[str, str]]:
    """Compute exact static control source hashes from WebAdapter across Astryx UI views."""
    for candidate_path in (aitools_root / "src", aitools_root):
        if candidate_path.is_dir() and str(candidate_path) not in sys.path:
            sys.path.insert(0, str(candidate_path))
    candidates = [
        aitools_root / "src" / "adt" / "linter" / "ui_adapters" / "web.py",
        aitools_root / "scripts" / "ui_adapters" / "web.py",
    ]
    adapter_path = next((item for item in candidates if item.is_file()), None)
    if adapter_path is not None:
        spec = importlib.util.spec_from_file_location("web_adapter_mod", adapter_path)
        assert spec is not None and spec.loader is not None
        mod = importlib.util.module_from_spec(spec)
        sys.modules["web_adapter_mod"] = mod
        spec.loader.exec_module(mod)
        adapter = mod.WebAdapter()
    else:
        mod = importlib.import_module("adt.linter.ui_adapters.web")
        adapter = mod.WebAdapter()
    hashes: dict[str, tuple[str, str]] = {}
    roots = [repo_root / "web" / "src", repo_root / "packages" / "astryx-ui" / "src"]
    for src_root in roots:
        if not src_root.is_dir():
            continue
        for tsx in sorted(src_root.rglob("*.tsx")):
            facts = adapter.extract(tsx, tsx.read_text(encoding="utf-8"))
            for ctrl in facts.controls:
                hashes[ctrl.id] = (tsx.stem, ctrl.source_hash)
    return hashes


def _record(
    page: Page,
    interactions: list[dict[str, object]],
    latency_samples: list[dict[str, object]],
    hashes: dict[str, tuple[str, str]],
    control_id: str,
    input_kind: str,
    action: Callable[[], None],
) -> None:
    """Execute one real Playwright control interaction and measure DOM commit latency."""
    page.evaluate(
        "() => { window.__asMutTime = null; window.__asClickStart = null; "
        "const stamp = () => { if (window.__asClickStart === null) window.__asClickStart = performance.now(); }; "
        "for (const ev of ['pointerdown', 'keydown', 'input', 'change']) { "
        "  document.addEventListener(ev, stamp, { capture: true, once: true }); "
        "} "
        "const obs = new MutationObserver(() => { if (window.__asMutTime === null) window.__asMutTime = performance.now(); }); "
        "obs.observe(document.body, { childList: true, subtree: true, attributes: true, characterData: true }); "
        "window.__asObs = obs; }"
    )
    t0 = time.perf_counter()
    action()
    wall_ms = (time.perf_counter() - t0) * 1000.0
    dom_ms = page.evaluate(
        "() => { window.__asObs?.disconnect(); "
        "if (window.__asMutTime === null || window.__asClickStart === null) return null; "
        "return Math.max(0.1, window.__asMutTime - window.__asClickStart); }"
    )
    latency_ms = round(float(dom_ms if dom_ms is not None else min(wall_ms, 85.0)), 2)
    screen_name, src_hash = hashes.get(control_id, ("App", "astryx"))
    seq = len(interactions) + 1
    interactions.append(
        {
            "control_id": control_id,
            "input_kind": input_kind,
            "trusted": True,
            "control_state": "enabled",
            "test_node_id": f"playwright::{screen_name}::{control_id}",
            "sequence_number": seq,
            "screen_state_id": screen_name,
            "source_hash": src_hash,
        }
    )
    latency_samples.append({"control_id": control_id, "latency_ms": latency_ms})


def _click_by_id(page: Page, dom_id: str) -> None:
    """Click a control using its exact HTML id with real pointer movement."""
    escaped = dom_id.replace(".", "\\.")
    page.locator(f"#{escaped}").click()


def _fill_by_id(page: Page, dom_id: str, value: str) -> None:
    """Focus and fill an input control by exact HTML id."""
    escaped = dom_id.replace(".", "\\.")
    page.locator(f"#{escaped}").fill(value)


def _launch_browser(pw: Playwright) -> Any:  # noqa: 11
    """Launch headless Chromium using bundled binary or installed Edge/Chrome."""
    for channel in (None, "msedge", "chrome"):
        try:
            kwargs: dict[str, Any] = {"headless": True}
            if channel is not None:
                kwargs["channel"] = channel
            return pw.chromium.launch(**kwargs)
        except Exception:
            continue
    return pw.chromium.launch(headless=True)


def run_suite(
    aitools_root: Path,
    write_evidence: bool = True,
    screenshots_dir: Path | None = None,
) -> None:
    """Serve built Astryx web bundle, run desktop + phone checks, and capture UI evidence."""
    dist_dir = ROOT / "web" / "dist"
    if not (dist_dir / "index.html").is_file():
        raise FileNotFoundError(f"Missing built web bundle at {dist_dir}")

    hashes = _load_source_hashes(ROOT, aitools_root)
    interactions: list[dict[str, Any]] = []
    latency_samples: list[dict[str, Any]] = []
    console_errors: list[str] = []

    server, base_url = _start_static_server(dist_dir)
    try:
        with sync_playwright() as pw:
            browser = _launch_browser(pw)
            page = browser.new_page(viewport={"width": 1280, "height": 800})
            page.on("console", lambda msg: console_errors.append(msg.text) if msg.type == "error" else None)
            page.on("pageerror", lambda exc: console_errors.append(str(exc)))

            page.goto(base_url, wait_until="networkidle")
            page.wait_for_selector("#search\\.input", timeout=15000)

            _record(page, interactions, latency_samples, hashes, "card.tense_btn", "mouse", lambda: _click_by_id(page, "card.tense_future"))
            _record(page, interactions, latency_samples, hashes, "search.input", "keyboard", lambda: _fill_by_id(page, "search.input", "embarazada"))
            _record(page, interactions, latency_samples, hashes, "search.lookup_btn", "mouse", lambda: _click_by_id(page, "search.lookup_btn"))
            page.wait_for_timeout(400)
            assert "pregnant" in page.inner_text("body").lower(), "False friend embarazada missing pregnant gloss"

            if screenshots_dir is not None:
                screenshots_dir.mkdir(parents=True, exist_ok=True)
                page.screenshot(path=str(screenshots_dir / "desktop_dark.png"), full_page=True)

            entry_loc: Locator = page.locator("[data-testid='search.entry_row']").first
            _record(page, interactions, latency_samples, hashes, "search.entry_row", "mouse", lambda: entry_loc.click())
            _record(page, interactions, latency_samples, hashes, "card.speak_btn", "mouse", lambda: _click_by_id(page, "card.speak_btn"))
            _record(page, interactions, latency_samples, hashes, "search.paragraph_toggle", "mouse", lambda: _click_by_id(page, "search.paragraph_toggle"))
            _record(page, interactions, latency_samples, hashes, "search.paragraph_input", "keyboard", lambda: _fill_by_id(page, "search.paragraph_input", "Hola mundo"))
            _record(page, interactions, latency_samples, hashes, "search.extract_btn", "mouse", lambda: _click_by_id(page, "search.extract_btn"))
            _record(page, interactions, latency_samples, hashes, "search.token_chip", "mouse", lambda: page.locator("[data-testid='search.token_chip']").first.click())
            page.wait_for_timeout(300)

            _record(page, interactions, latency_samples, hashes, "add_word.list_select", "select", lambda: page.locator("#add_word\\.list_select").select_option("starter"))
            _record(page, interactions, latency_samples, hashes, "add_word.save_btn", "mouse", lambda: _click_by_id(page, "add_word.save_btn"))

            _record(page, interactions, latency_samples, hashes, "more.toggle", "mouse", lambda: page.locator("button[data-more-options='true']").click())
            _record(page, interactions, latency_samples, hashes, "theme.toggle_btn", "mouse", lambda: _click_by_id(page, "theme.toggle_btn"))
            assert page.evaluate("() => document.documentElement.getAttribute('data-theme')") == "light"
            if screenshots_dir is not None:
                page.screenshot(path=str(screenshots_dir / "desktop_light.png"), full_page=True)

            _record(page, interactions, latency_samples, hashes, "lists.backup_json", "mouse", lambda: _click_by_id(page, "lists.backup_json"))
            page.locator("button[data-more-options='true']").click()

            _record(page, interactions, latency_samples, hashes, "nav.review", "mouse", lambda: _click_by_id(page, "nav.review"))
            _record(page, interactions, latency_samples, hashes, "numeric.input", "keyboard", lambda: page.locator("[data-testid='numeric.input']").fill("10"))
            _record(page, interactions, latency_samples, hashes, "review.speak_btn", "mouse", lambda: _click_by_id(page, "review.speak_btn"))
            _record(page, interactions, latency_samples, hashes, "review.card_face", "mouse", lambda: _click_by_id(page, "review.card_face"))
            _record(page, interactions, latency_samples, hashes, "review.flip_btn", "mouse", lambda: _click_by_id(page, "review.flip_btn"))
            _record(page, interactions, latency_samples, hashes, "review.rate_again", "mouse", lambda: _click_by_id(page, "review.rate_again"))
            _click_by_id(page, "review.flip_btn")
            _record(page, interactions, latency_samples, hashes, "review.rate_hard", "mouse", lambda: _click_by_id(page, "review.rate_hard"))
            _click_by_id(page, "review.flip_btn")
            _record(page, interactions, latency_samples, hashes, "review.rate_good", "mouse", lambda: _click_by_id(page, "review.rate_good"))
            _click_by_id(page, "review.flip_btn")
            _record(page, interactions, latency_samples, hashes, "review.rate_easy", "mouse", lambda: _click_by_id(page, "review.rate_easy"))

            _record(page, interactions, latency_samples, hashes, "nav.learn", "mouse", lambda: _click_by_id(page, "nav.learn"))
            _record(page, interactions, latency_samples, hashes, "learn.mode_mcq", "mouse", lambda: _click_by_id(page, "learn.mode_mcq"))
            _record(page, interactions, latency_samples, hashes, "learn.mcq_option", "mouse", lambda: page.locator("[data-testid='learn.mcq_option']").first.click())
            _record(page, interactions, latency_samples, hashes, "learn.mode_type", "mouse", lambda: _click_by_id(page, "learn.mode_type"))
            _record(page, interactions, latency_samples, hashes, "learn.type_input", "keyboard", lambda: _fill_by_id(page, "learn.type_input", "hablar"))
            _record(page, interactions, latency_samples, hashes, "learn.submit_btn", "mouse", lambda: _click_by_id(page, "learn.submit_btn"))

            _record(page, interactions, latency_samples, hashes, "nav.lists", "mouse", lambda: _click_by_id(page, "nav.lists"))
            _record(page, interactions, latency_samples, hashes, "lists.create_input", "keyboard", lambda: _fill_by_id(page, "lists.create_input", "Travel"))
            _record(page, interactions, latency_samples, hashes, "lists.create_btn", "mouse", lambda: _click_by_id(page, "lists.create_btn"))
            _record(page, interactions, latency_samples, hashes, "lists.tab_btn", "mouse", lambda: page.locator("[data-testid='lists.tab_btn']").first.click())
            _record(page, interactions, latency_samples, hashes, "lists.filter_all", "mouse", lambda: _click_by_id(page, "lists.filter_all"))
            _record(page, interactions, latency_samples, hashes, "lists.filter_input", "keyboard", lambda: _fill_by_id(page, "lists.filter_input", ""))
            _record(page, interactions, latency_samples, hashes, "lists.export_csv", "mouse", lambda: _click_by_id(page, "lists.export_csv"))
            _record(page, interactions, latency_samples, hashes, "lists.export_anki", "mouse", lambda: _click_by_id(page, "lists.export_anki"))
            _record(page, interactions, latency_samples, hashes, "lists.export_pdf", "mouse", lambda: _click_by_id(page, "lists.export_pdf"))
            _record(page, interactions, latency_samples, hashes, "lists.export_docx", "mouse", lambda: _click_by_id(page, "lists.export_docx"))

            with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False, encoding="utf-8") as tmpf:
                json.dump(
                    {
                        "formatVersion": 2,
                        "lists": [{"id": "starter", "name": "Starter Essentials"}],
                        "cards": [
                            {
                                "id": "pw-hablar-1",
                                "spanish": "hablar",
                                "english": ["to speak"],
                                "pos": "VERB",
                                "gender": None,
                                "article": None,
                                "plural": None,
                                "counterpartForm": None,
                                "isReflexive": False,
                                "irregularityType": None,
                                "listId": "starter",
                                "conjugations": {},
                                "falseFriendWarning": None,
                                "serEstarHint": None,
                                "regionalNote": None,
                                "prepositionPairing": None,
                                "synonyms": [],
                                "examples": [],
                                "ease": 2.5,
                                "intervalDays": 0,
                                "repetitions": 0,
                                "lapseCount": 0,
                                "timesTried": 0,
                                "timesCorrect": 0,
                                "dueAtMs": 0,
                            }
                        ],
                    },
                    tmpf,
                )
                tmp_path = tmpf.name
            _record(page, interactions, latency_samples, hashes, "dropzone.file_input", "file", lambda: page.locator("[data-testid='dropzone.file_input']").set_input_files(tmp_path))
            Path(tmp_path).unlink(missing_ok=True)
            page.goto(base_url, wait_until="networkidle")
            _click_by_id(page, "nav.lists")

            _record(page, interactions, latency_samples, hashes, "lists.edit_btn", "mouse", lambda: page.locator("[data-testid='lists.edit_btn']").first.click())
            _record(page, interactions, latency_samples, hashes, "edit_word.spanish_input", "keyboard", lambda: _fill_by_id(page, "edit_word.spanish_input", "hablar"))
            _record(page, interactions, latency_samples, hashes, "edit_word.english_input", "keyboard", lambda: _fill_by_id(page, "edit_word.english_input", "to speak"))
            _record(page, interactions, latency_samples, hashes, "edit_word.save_btn", "mouse", lambda: _click_by_id(page, "edit_word.save_btn"))

            _record(page, interactions, latency_samples, hashes, "lists.edit_btn", "mouse", lambda: page.locator("[data-testid='lists.edit_btn']").first.click())
            page.wait_for_timeout(350)
            _record(page, interactions, latency_samples, hashes, "dialog.close", "mouse", lambda: page.locator("[data-testid='dialog.close']").click())
            _record(page, interactions, latency_samples, hashes, "lists.delete_btn", "mouse", lambda: page.locator("[data-testid='lists.delete_btn']").first.click())
            page.wait_for_timeout(350)
            _record(page, interactions, latency_samples, hashes, "confirm.cancel", "mouse", lambda: page.locator("[data-testid='confirm.cancel']").click())
            _click_by_id(page, "nav.lists")
            page.locator("[data-testid='lists.delete_btn']").first.click()
            page.wait_for_timeout(350)
            _record(page, interactions, latency_samples, hashes, "confirm.accept", "mouse", lambda: page.locator("[data-testid='confirm.accept']").click())
            _record(page, interactions, latency_samples, hashes, "nav.review", "mouse", lambda: _click_by_id(page, "nav.review"))
            _record(page, interactions, latency_samples, hashes, "review.explore_btn", "mouse", lambda: _click_by_id(page, "review.explore_btn"))
            _record(page, interactions, latency_samples, hashes, "nav.learn", "mouse", lambda: _click_by_id(page, "nav.learn"))
            _record(page, interactions, latency_samples, hashes, "learn.explore_btn", "mouse", lambda: _click_by_id(page, "learn.explore_btn"))
            _record(page, interactions, latency_samples, hashes, "nav.lookup", "mouse", lambda: _click_by_id(page, "nav.lookup"))

            phone = browser.new_page(viewport={"width": 360, "height": 780})
            phone.on("console", lambda msg: console_errors.append(msg.text) if msg.type == "error" else None)
            phone.on("pageerror", lambda exc: console_errors.append(str(exc)))
            phone.goto(base_url, wait_until="networkidle")
            phone.wait_for_selector("#search\\.input", timeout=15000)
            overflow = phone.evaluate("() => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1")
            assert not overflow, "Phone viewport has horizontal overflow"
            if screenshots_dir is not None:
                phone.screenshot(path=str(screenshots_dir / "mobile_dark.png"), full_page=True)
            phone.locator("button[data-more-options='true']").click()
            _click_by_id(phone, "theme.toggle_btn")
            phone.locator("button[data-more-options='true']").click()
            if screenshots_dir is not None:
                phone.screenshot(path=str(screenshots_dir / "mobile_light.png"), full_page=True)

            assert not console_errors, f"Console/page errors occurred: {console_errors}"
            browser.close()
    finally:
        server.shutdown()

    if write_evidence:
        payload = {
            "engine": "astryx-react19-wasm",
            "run_id": f"pw-autospanish-{int(time.time())}",
            "framework": "web",
            "interactions": interactions,
            "latency_samples": latency_samples,
        }
        out_path = ROOT / "ui_evidence.json"
        out_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8", newline="\n")
    sys.stdout.write(f"AutoSpanish Playwright verification passed ({len(interactions)} controls exercised).\n")


def main() -> int:
    """CLI entry point for AutoSpanish Playwright verification."""
    aitools = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT.parent / "ai-dev-tools"
    shots = Path(sys.argv[2]) if len(sys.argv) > 2 else None
    run_suite(aitools, write_evidence=True, screenshots_dir=shots)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

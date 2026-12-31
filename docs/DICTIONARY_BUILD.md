# Dictionary Build Guide

How `app/src/main/assets/dictionary.db` and intermediate Wiktionary extracts are generated and updated offline.

## Provenance and Dump Metadata

- **Upstream source:** [Kaikki.org Spanish Wiktionary JSONL extract](https://kaikki.org/dictionary/Spanish/kaikki.org-dictionary-Spanish.jsonl) (derived from English Wiktionary).
- **Bundled snapshot:** Original repository snapshot landed in commit `7f792aa` (`2026-11-07`) with `78,943` base headwords (`78,964` merged rows including [core_words.json](../app/src/main/assets/core_words.json)). The exact upstream Kaikki snapshot clock time from initial import was not preserved; SQLite metadata records the snapshot date (`2026-11-07`), source URL, schema version, and build timestamp inside `metadata`.
- **License:** Wiktionary-derived rows remain under [Creative Commons Attribution-ShareAlike 4.0 International](https://creativecommons.org/licenses/by-sa/4.0/) and GFDL. Original core function-word rows (`core_words.json`) are MIT-licensed. See [Third-Party Notices](../THIRD_PARTY_NOTICES.md).

## Regenerating from Kaikki.org

Download the latest Kaikki.org Spanish extract and rebuild both an optional inspection JSON file and the read-only SQLite asset (`app/src/main/assets/dictionary.db`):

```bash
uv run --no-project python tools/build_dictionary.py \
  --download \
  --dump-date YYYY-MM-DD \
  --json-out build/dictionary.json \
  --db-out app/src/main/assets/dictionary.db
```

Or pass an already downloaded `.jsonl` / `.jsonl.gz` archive:

```bash
uv run --no-project python tools/build_dictionary.py \
  --kaikki-input path/to/kaikki.org-dictionary-Spanish.jsonl.gz \
  --dump-date YYYY-MM-DD \
  --db-out app/src/main/assets/dictionary.db
```

## Rebuilding or Exporting Locally

Rebuild `app/src/main/assets/dictionary.db` from a local JSON file + `core_words.json` (which also strips Wiktionary editorial label prefixes such as `Near-synonyms:` and `Coordinate term:` from examples):

```bash
uv run --no-project python tools/build_dictionary.py \
  --from-json path/to/dictionary.json \
  --db-out app/src/main/assets/dictionary.db
```

Export the tracked SQLite database back to JSON if you want to inspect rows without installing external SQLite tools:

```bash
uv run --no-project python tools/build_dictionary.py \
  --export-json-from-db app/src/main/assets/dictionary.db \
  --json-out build/dictionary.json
```

## Related Documentation

- [Project Overview](../README.md)
- [Developer Guide](DEVELOPMENT.md)
- [Third-Party Notices](../THIRD_PARTY_NOTICES.md)
- [AI Agent Reference](../AGENTS.md)

# Changelog

All notable changes to AutoSpanish are documented in this file.

## [0.2.0] - 2026-12-15

### Fixed
- Backup & Restore validates backup JSON atomically inside a Room transaction and prompts for double confirmation before replacing all data.
- Learn mode reviews read latest word state so rapid answers never overwrite earlier counts; deleting words or lists cleans up orphaned cross-references and restores list membership on undo.
- Export actions run on `Dispatchers.IO`, CSV exports add UTF-8 BOM and spreadsheet formula neutralization, and spaced-repetition intervals cap at 365 days / 3.0 ease.
- Upgraded `datastore-preferences` to `1.1.1` for Windows test compatibility and excluded screenshot tests unless `-Pscreenshots` is passed.

### Added
- Offline `core_words.json` supplement (function words and phrases), single-pass dictionary parsing with background warm-up, opt-in MyMemory online lookup (off by default), and explicit Wiktionary CC BY-SA 4.0 notices in Settings and APK assets (`DICTIONARY_LICENSE.txt`).
- Finite spaced-repetition flashcard sessions with completion summary, lenient accent/punctuation answer matching, same-POS distractors, Smart Review including new words, and preserved scroll/input state.
- WCAG AA dark/light contrast tokens, spacing/width tokens (`Sizes.contentMaxWidth`), `foss` product flavor (`AutoSpanish-Android-FOSS.apk` without Google ML Kit), and ARM ABI release filtering.

## [0.1.3] - 2026-11-28

### Added
- 50-word first-launch starter vocabulary pack, Compose screenshots, and Fastlane store metadata.

---

## Related Documentation

- [Project Overview](../README.md)
- [Android APK Installation Guide](APK_INSTALLATION.md)

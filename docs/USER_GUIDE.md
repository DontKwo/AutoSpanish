# AutoSpanish User Guide

Learn how to generate grammar-annotated flashcards, scan Spanish text, study lists, and export your vocabulary in AutoSpanish.

## Installing on Android

Download `AutoSpanish-Android.apk` (standard build with Google ML Kit camera OCR and phrase translation) or `AutoSpanish-Android-FOSS.apk` (de-Googled build without ML Kit) from [Latest Releases](https://github.com/DontKwo/AutoSpanish/releases/latest) and follow the [Android APK Installation Guide](APK_INSTALLATION.md).

## Vocabulary Generation & Offline Dictionary

1. Open **Home** or **Search** and type an English or Spanish word or phrase.
2. AutoSpanish checks its bundled offline Spanish dictionary (~78,900 Wiktionary headwords plus the offline core function-word supplement alongside curated irregular verbs, false-friend warnings, `ser`/`estar` shifts, prepositions, and regional variants) first.
3. Each generated flashcard includes noun gender and articles (`el`/`la`), plural forms, gendered pairs, conjugated verb tables, example sentences, synonyms, and false-friend warnings.
4. For words outside the bundled dictionary, the standard build checks downloaded on-device Google ML Kit models (optional one-time download in **Settings -> Offline translation**). Online fallback to the MyMemory translation API (**Settings -> Online lookup**) is off by default and sends only the typed text when enabled.

## Scanning Text (OCR, Standard Build Only)

1. Tap the three-dot menu in a list or open **Add word** and select the camera icon, then grant camera permission when prompted.
2. Frame printed Spanish or English text and tap any detected word to save it into a list.

## Study Modes, Backups & Exporting Lists

### Smart Review
Combines due words, weakest words, and unstudied words on **Home**.

### Flashcards
Finite spaced-repetition deck with progress indicator, flip card, four ratings (**Again**, **Hard**, **Good**, **Easy**), and a **Session complete** summary where you can **Study again** or tap **Done**.

### Learn Mode
Interactive multiple-choice (same part of speech when available) and lenient typed translation drills.

### Backup & Restore
Open **Settings -> Backup & Restore** to export a full JSON backup or restore one. Restoring asks whether to **Merge** or **Replace all...**, and replacing everything requires a second confirmation dialog so valid backups of the wrong format never erase existing words.

### Export Lists
Export any list as CSV (UTF-8 BOM and spreadsheet formula protection), Anki or Quizlet tab-separated text (`Export for Anki or Quizlet (.txt)`), printable PDF, or DOCX.

## Related Documentation

- [Project Overview](../README.md)
- [Android APK Installation Guide](APK_INSTALLATION.md)
- [Frequently Asked Questions](FAQ.md)
- [Developer Guide](DEVELOPMENT.md)
- [Third-Party Notices & Data Provenance](../THIRD_PARTY_NOTICES.md)
- [Security Policy](../SECURITY.md)

# Third Party Notices and Data Provenance

The following external dictionaries and linguistic datasets are included in this project, subject to their respective licenses and provenance terms:

## 1. Kaikki.org / English Wiktionary (Spanish Headword Dictionary)

The Spanish headword dictionary in `app/src/main/assets/dictionary.db` (reproducible via `tools/build_dictionary.py` and [Dictionary Build Guide](docs/DICTIONARY_BUILD.md)) is derived from English Wiktionary through the Kaikki.org machine-readable extract (<https://kaikki.org/dictionary/Spanish/>), initial snapshot committed 2026-11-07. It is licensed under Creative Commons Attribution-ShareAlike 4.0 International (<https://creativecommons.org/licenses/by-sa/4.0/>) and the GNU Free Documentation License. Entries were filtered to single headwords with glosses and reshaped into the app's data model while keeping conjugation tables and example sentences. This file stays under CC BY-SA 4.0. The MIT License in this repository covers the code and does not relicense this data.

## 2. Core Function Words Supplement

The starter function-word supplement in `app/src/main/assets/core_words.json` is original work written for AutoSpanish under the MIT License.

## 3. Linguistic Reference Tables

The five supplementary reference assets are curated linguistic reference tables included under Public Domain / Permissive Educational Reference terms:

- `app/src/main/assets/irregular_verbs.json`: Irregular stem-changing and irregular root verb paradigms.
- `app/src/main/assets/false_friends.json`: High-frequency Spanish-English false cognates and disambiguation notes.
- `app/src/main/assets/ser_estar_adjectives.json`: Adjectives whose meaning shifts between *ser* and *estar*.
- `app/src/main/assets/preposition_pairings.json`: Verbs requiring bound prepositions.
- `app/src/main/assets/regional_variants.json`: Lexical differences between Latin American and Peninsular Spanish.

## Related Documentation

- [Project Overview](README.md)
- [MIT License](LICENSE)

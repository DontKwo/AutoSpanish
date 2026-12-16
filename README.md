<p align="center">
  <img src="assets/logo.png" alt="AutoSpanish Logo" width="240" />
</p>

# AutoSpanish

**Type a Spanish word. Get a grammar-aware flashcard. Study it offline.**

[![Release](https://img.shields.io/github/v/release/DontKwo/AutoSpanish?style=flat-square)](https://github.com/DontKwo/AutoSpanish/releases/latest) [![CI](https://img.shields.io/github/actions/workflow/status/DontKwo/AutoSpanish/ci.yml?branch=main&style=flat-square)](https://github.com/DontKwo/AutoSpanish/actions/workflows/ci.yml) [![License](https://img.shields.io/github/license/DontKwo/AutoSpanish?style=flat-square)](LICENSE) ![Platform](https://img.shields.io/badge/platform-Android%208%2B-informational?style=flat-square) [![Downloads](https://img.shields.io/github/downloads/DontKwo/AutoSpanish/total?style=flat-square)](https://github.com/DontKwo/AutoSpanish/releases)

Writing flashcards by hand is slow, and most Spanish apps keep your words on their servers. AutoSpanish looks up what you type in a dictionary stored on your phone, fills in the card with gender, plural, conjugations and warnings, and schedules the reviews. Your lists stay on the device and export to CSV, PDF, DOCX, Anki or Quizlet.

---

## Download

| Platform | Download | How to Install |
| :--- | :--- | :--- |
| **Android** | [AutoSpanish-Android.apk](https://github.com/DontKwo/AutoSpanish/releases/latest/download/AutoSpanish-Android.apk) | [Android APK Guide](docs/APK_INSTALLATION.md) |

Android 8.0 or newer on ARM phones and tablets, about 65 MB ([de-Googled FOSS build](docs/APK_INSTALLATION.md#build-without-google-ml-kit) also available). Browse release notes on [All Releases](https://github.com/DontKwo/AutoSpanish/releases/latest).

---

## Screenshots

<p align="center">
  <img src="assets/screenshots/04_add_light.png" alt="Adding a word by typing it" width="250" />
  <img src="assets/screenshots/02_card_dark.png" alt="Flashcard showing the answer and rating buttons" width="250" />
  <img src="assets/screenshots/03_list_dark.png" alt="Word list with grammar notes" width="250" />
</p>

---

## How to Use

1. Download the APK from the table above and install it with the [Android APK Guide](docs/APK_INSTALLATION.md).
2. Tap **Add word** and type a Spanish or English word. The card is filled in for you.
3. Open **Smart Review** each day, flip the card, and rate how well you knew it.
4. Use **Learn** for multiple-choice and typing practice, and **Export** to take a list elsewhere.

---

## Key Features

- About 79,000 Spanish headwords plus offline core words are stored on the phone, so lookups need no connection.
- Each card carries gender, plural, conjugation tables, ser or estar hints and false-friend warnings.
- Spaced repetition decides what is due. Smart Review mixes due, weak and new words.
- Paste a paragraph or scan printed text (standard build), then pick the words to add.
- Back up to a JSON file you keep, and export to CSV, PDF, DOCX, Anki or Quizlet.
- No account and no ads. Online lookup is off until you turn it on.

---

## How It Compares

| | AutoSpanish | AnkiDroid | SpanishDict | Duolingo |
| :--- | :--- | :--- | :--- | :--- |
| Builds the card for you | Yes | No, you write or import cards | Premade lists | Fixed course |
| Works offline | Yes | Yes | Offline on iOS Premium | Cached lessons only |
| Account | None | Optional, for sync | Optional | Required |
| Pronunciation audio | Not yet | Depends on the deck | Yes | Yes |
| Price | Free | Free | Free with ads, paid tier | Free with ads, paid tier |
| Source | Open, MIT | Open, GPL-3.0 | Closed | Closed |

Checked against each project's own documentation on 2026-12-15.

---

## Roadmap

- Import a CSV or Anki text file into a list ([#8](https://github.com/DontKwo/AutoSpanish/issues/8))
- Translatable interface, starting with Spanish ([#6](https://github.com/DontKwo/AutoSpanish/issues/6))
- Daily reminder when cards are due ([#13](https://github.com/DontKwo/AutoSpanish/issues/13))

---

## Documentation

### User Documentation
- [User Guide](docs/USER_GUIDE.md)
- [Android APK Installation Guide](docs/APK_INSTALLATION.md)
- [Frequently Asked Questions](docs/FAQ.md)

### Developer Documentation
- [Developer Guide](docs/DEVELOPMENT.md)
- [Developer uv Installation](docs/UV_INSTALLATION.md)
- [Contributing](.github/CONTRIBUTING.md)
- [Changelog](docs/CHANGELOG.md)

### AI & Technical Documentation
- [AI Agent Reference](AGENTS.md)

### Legal & Security Policies
- [Security Policy](SECURITY.md)
- [Third-Party Notices](THIRD_PARTY_NOTICES.md) (dictionary data is CC BY-SA 4.0, from Wiktionary)
- [MIT License](LICENSE)

---

## Acknowledgement

Free and open source. If you use this code in a project, or build on a modified version, a credit to [DontKwo on GitHub](https://github.com/DontKwo) is much appreciated.

---

## Safety & Disclaimers

- **Official `main` Releases Only**: Download APKs exclusively from [DontKwo/AutoSpanish Releases](https://github.com/DontKwo/AutoSpanish/releases/latest) (`main` branch). Never install forked APK builds unless you are sure they contain no malware; only official `main` releases are maintained by the author, and I make no promises.
- **Phone Security Warnings**: Your phone and Google Play Protect will likely warn that installing unknown APKs is unrecognized, unsafe, or not recommended. Bypassing these warnings is strictly at your own discretion using [Android APK Installation Guide](docs/APK_INSTALLATION.md).
- **Educational & AS-IS Disclaimer**: Provided "AS IS" under the [MIT License](LICENSE) with zero warranty; automated translations, dictionary glosses, and grammar hints may contain mistakes and are used at your own risk. The standard build includes Google ML Kit for offline phrase translation and camera text recognition.

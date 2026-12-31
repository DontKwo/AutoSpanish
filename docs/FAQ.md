# AutoSpanish FAQ

Frequently asked questions regarding AutoSpanish features and functionality.

## Pronunciation and Audio

**Q: Does AutoSpanish have an audio pronunciation feature?**

A: No. As per the strict design requirements of the application, there are no audio, pronunciation, or Text-to-Speech (TTS) features anywhere in the app.

## Privacy and Offline Behavior

**Q: Is the app really offline?**

A: Looking up words in the built-in dictionary and studying need no connection. Two features use the network: downloading the phrase-translation models once from Settings (standard build only), and Online lookup, which is off by default and sends only the text you type to the MyMemory service when the dictionary has no entry.

**Q: What Google code is in the app?**

A: The standard build includes Google ML Kit for offline phrase translation and for reading text with the camera. ML Kit is closed source and Google documents that it can send usage and performance data. The app adds no analytics of its own. The `AutoSpanish-Android-FOSS.apk` flavor removes ML Kit, camera permissions, and Play Services components completely.

## Dictionary and Conjugations

**Q: Where does the dictionary come from?**

A: From English Wiktionary, through the Kaikki.org extract. It is licensed CC BY-SA 4.0. Details are in the [Third-Party Notices](../THIRD_PARTY_NOTICES.md).

**Q: How does AutoSpanish handle verb conjugations?**

A: AutoSpanish ships with an extensive, built-in Spanish dictionary (extracted from Wiktionary data). For verbs, the app primarily looks up the complete conjugation table directly from this dictionary data.
If a specific verb's table is not present in the dictionary, the app dynamically generates the conjugations using the `ConjugationEngine.kt` fallback, which utilizes rules and data from `AssetDictionaries.kt`.

## Deck Import, Anki, and Backups

**Q: Can I use my words in Anki?**

A: Yes. Export a list with "Export for Anki or Quizlet (.txt)", then in Anki choose File, Import and pick the file. Fields are separated by a tab.

**Q: Can I import Anki decks or other flashcard sets?**

A: No, AutoSpanish does not support importing standard flashcard "decks." The app is designed around generating words individually from dictionary data to provide rich grammatical context, rather than importing simple front/back cards.

However, you *can* backup and restore your entire AutoSpanish database (lists and words) as a single JSON payload using the Backup feature (managed by `BackupManager.kt`).

## Related Documentation

- [Project Overview](../README.md)
- [User Guide](USER_GUIDE.md)
- [Android APK Installation Guide](APK_INSTALLATION.md)
- [Developer Guide](DEVELOPMENT.md)
- [Security Policy](../SECURITY.md)

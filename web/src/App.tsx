import React, { useEffect, useMemo, useRef, useState } from "react";
import { loadGrammarAssets, searchOfflineDictionary } from "./engine/dictionaryLoader";
import {
  buildStudyCard,
  checkTypedAnswer,
  conjugateSpanishVerb,
  exportCardsToAnkiTsv,
  exportCardsToCsv,
  extractUniqueSpanishTokens,
  pronounRows,
  scheduleNextReview,
  stripAccents,
  type DictionaryEntry,
  type GrammarAssets,
  type ReviewRating,
  type StudyCard,
  type WordList,
} from "./engine/spanishEngine";
import {
  ExpandMorph,
  IconCrossfade,
  MaskRevealDialog,
  MoreOptionsMenu,
  RubberBandScroll,
  useConfirmPulse,
} from "./ui/MotionPrimitives";

type WorkspaceTab = "lookup" | "review" | "learn" | "lists";

const STORAGE_CARDS_KEY = "autospanish.cards.v1";
const STORAGE_LISTS_KEY = "autospanish.lists.v1";
const STORAGE_THEME_KEY = "autospanish.theme.v1";

const DEFAULT_LISTS: WordList[] = [{ id: "starter", name: "Starter Vocabulary" }];

const EMPTY_ASSETS: GrammarAssets = {
  coreWords: [],
  falseFriends: [],
  irregularVerbs: {},
  pairings: [],
  regional: [],
  serEstar: [],
};

function seedInitialCards(assets: GrammarAssets): StudyCard[] {
  const starterEntries: DictionaryEntry[] = [
    {
      id: -101,
      spanish: "hablar",
      lower: "hablar",
      unaccented: "hablar",
      pos: "VERB",
      english: ["to speak", "to talk"],
      examples: ["Hablo español todos los días."],
    },
    {
      id: -102,
      spanish: "canción",
      lower: "canción",
      unaccented: "cancion",
      pos: "NOUN",
      gender: "f",
      plural: "canciones",
      english: ["song"],
      examples: ["Esta canción es muy conocida."],
    },
    {
      id: -103,
      spanish: "embarazada",
      lower: "embarazada",
      unaccented: "embarazada",
      pos: "ADJECTIVE",
      english: ["pregnant"],
      examples: ["Ella está embarazada."],
    },
  ];
  return starterEntries.map((entry) => buildStudyCard(entry, assets, "starter"));
}

function speakSpanish(text: string): void {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) {
    return;
  }
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = "es-ES";
  window.speechSynthesis.cancel();
  window.speechSynthesis.speak(utterance);
}

function downloadText(filename: string, content: string, mime: string): void {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(url);
}

export function App(): React.ReactElement {
  const [theme, setTheme] = useState<"dark" | "light">(() => {
    const saved = localStorage.getItem(STORAGE_THEME_KEY);
    return saved === "light" ? "light" : "dark";
  });
  const [tab, setTab] = useState<WorkspaceTab>("lookup");
  const [assets, setAssets] = useState<GrammarAssets>(EMPTY_ASSETS);
  const [cards, setCards] = useState<StudyCard[]>(() => {
    try {
      const raw = localStorage.getItem(STORAGE_CARDS_KEY);
      return raw ? (JSON.parse(raw) as StudyCard[]) : [];
    } catch {
      return [];
    }
  });
  const [lists, setLists] = useState<WordList[]>(() => {
    try {
      const raw = localStorage.getItem(STORAGE_LISTS_KEY);
      return raw ? (JSON.parse(raw) as WordList[]) : DEFAULT_LISTS;
    } catch {
      return DEFAULT_LISTS;
    }
  });

  const [query, setQuery] = useState<string>("hablar");
  const [isSearching, setIsSearching] = useState<boolean>(false);
  const [results, setResults] = useState<DictionaryEntry[]>([]);
  const [selectedEntry, setSelectedEntry] = useState<DictionaryEntry | null>(null);
  const [targetListId, setTargetListId] = useState<string>("starter");
  const [showParagraph, setShowParagraph] = useState<boolean>(false);
  const [paragraphText, setParagraphText] = useState<string>("");
  const [extractedTokens, setExtractedTokens] = useState<string[]>([]);
  const [statusMessage, setStatusMessage] = useState<string>("");

  const [reviewIdx, setReviewIdx] = useState<number>(0);
  const [reviewFlipped, setReviewFlipped] = useState<boolean>(false);

  const [learnMode, setLearnMode] = useState<"mcq" | "type">("mcq");
  const [learnIdx, setLearnIdx] = useState<number>(0);
  const [typedGuess, setTypedGuess] = useState<string>("");
  const [learnFeedback, setLearnFeedback] = useState<string>("");

  const [newListName, setNewListName] = useState<string>("");
  const [listFilter, setListFilter] = useState<string>("");
  const [editingCard, setEditingCard] = useState<StudyCard | null>(null);
  const [editSpanish, setEditSpanish] = useState<string>("");
  const [editEnglish, setEditEnglish] = useState<string>("");

  const restoreRef = useRef<HTMLInputElement | null>(null);
  const addPulse = useConfirmPulse();
  const editPulse = useConfirmPulse();

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    localStorage.setItem(STORAGE_THEME_KEY, theme);
  }, [theme]);

  useEffect(() => {
    localStorage.setItem(STORAGE_CARDS_KEY, JSON.stringify(cards));
  }, [cards]);

  useEffect(() => {
    localStorage.setItem(STORAGE_LISTS_KEY, JSON.stringify(lists));
  }, [lists]);

  useEffect(() => {
    let active = true;
    const init = async (): Promise<void> => {
      const loaded = await loadGrammarAssets();
      if (!active) return;
      setAssets(loaded);
      setCards((prev) => (prev.length > 0 ? prev : seedInitialCards(loaded)));
      const initialHits = await searchOfflineDictionary("hablar", loaded);
      if (!active) return;
      if (initialHits.length > 0) {
        setResults(initialHits);
        setSelectedEntry(initialHits[0]);
      } else {
        const conj = conjugateSpanishVerb("hablar", loaded.irregularVerbs);
        const fallback: DictionaryEntry = {
          id: -1,
          spanish: "hablar",
          lower: "hablar",
          unaccented: "hablar",
          pos: "VERB",
          english: ["to speak", "to talk"],
          conjugations: conj,
        };
        setResults([fallback]);
        setSelectedEntry(fallback);
      }
    };
    void init();
    return () => {
      active = false;
    };
  }, []);

  const handleLookup = async (term: string = query): Promise<void> => {
    const clean = term.trim();
    if (!clean) return;
    setIsSearching(true);
    setStatusMessage("");
    const hits = await searchOfflineDictionary(clean, assets);
    setIsSearching(false);
    setResults(hits);
    setSelectedEntry(hits[0] ?? null);
    if (hits.length === 0) {
      setStatusMessage(`No offline dictionary entry matched "${clean}". You can create a custom card manually.`);
    }
  };

  const handleAddSelected = (): void => {
    const source: DictionaryEntry = selectedEntry ?? {
      id: -Date.now(),
      spanish: query.trim(),
      lower: query.trim().toLowerCase(),
      unaccented: stripAccents(query),
      pos: "OTHER",
      english: ["custom card"],
    };
    if (!source.spanish) return;
    const nextCard = buildStudyCard(source, assets, targetListId);
    setCards((prev) => [nextCard, ...prev]);
    addPulse.triggerPulse();
    setStatusMessage(`Saved "${nextCard.spanish}" to deck.`);
  };

  const selectedCardPreview = useMemo(() => {
    if (!selectedEntry) return null;
    return buildStudyCard(selectedEntry, assets, targetListId);
  }, [selectedEntry, assets, targetListId]);

  const dueCards = useMemo(() => {
    const now = Date.now();
    const due = cards.filter((c) => c.dueAtMs <= now);
    return due.length > 0 ? due : cards;
  }, [cards]);

  const currentReviewCard = dueCards.length > 0 ? dueCards[reviewIdx % dueCards.length] : null;

  const handleRateReview = (rating: ReviewRating): void => {
    if (!currentReviewCard) return;
    const updated = scheduleNextReview(currentReviewCard, rating);
    setCards((prev) => prev.map((c) => (c.id === updated.id ? updated : c)));
    setReviewFlipped(false);
    setReviewIdx((idx) => idx + 1);
  };

  const learnCard = cards.length > 0 ? cards[learnIdx % cards.length] : null;
  const mcqOptions = useMemo(() => {
    if (!learnCard) return [];
    const pool = cards.filter((c) => c.id !== learnCard.id).slice(0, 3);
    const items = [learnCard, ...pool].map((c) => ({
      id: c.id,
      text: c.english.join("; "),
      correct: c.id === learnCard.id,
    }));
    return items.sort((a, b) => a.text.localeCompare(b.text));
  }, [learnCard, cards]);

  const handleExtractTokens = (): void => {
    const tokens = extractUniqueSpanishTokens(paragraphText);
    setExtractedTokens(tokens);
  };

  const handleCreateList = (): void => {
    const clean = newListName.trim();
    if (!clean) return;
    const id = `list-${Date.now()}`;
    setLists((prev) => [...prev, { id, name: clean }]);
    setTargetListId(id);
    setNewListName("");
  };

  const handleOpenEdit = (card: StudyCard): void => {
    setEditingCard(card);
    setEditSpanish(card.spanish);
    setEditEnglish(card.english.join(", "));
  };

  const handleSaveEdit = (): void => {
    if (!editingCard || !editSpanish.trim() || !editEnglish.trim()) return;
    const updatedEnglish = editEnglish.split(",").map((s) => s.trim()).filter(Boolean);
    setCards((prev) =>
      prev.map((c) => (c.id === editingCard.id ? { ...c, spanish: editSpanish.trim(), english: updatedEnglish } : c)),
    );
    editPulse.triggerPulse();
    setEditingCard(null);
  };

  const filteredCards = useMemo(() => {
    const tok = stripAccents(listFilter);
    if (!tok) return cards;
    return cards.filter(
      (c) => stripAccents(c.spanish).includes(tok) || c.english.some((m) => stripAccents(m).includes(tok)),
    );
  }, [cards, listFilter]);

  const handleRestoreBackup = async (ev: React.ChangeEvent<HTMLInputElement>): Promise<void> => {
    const file = ev.target.files?.[0];
    if (!file) return;
    try {
      const parsed = JSON.parse(await file.text()) as { cards?: StudyCard[]; lists?: WordList[] };
      if (Array.isArray(parsed.cards)) setCards(parsed.cards);
      if (Array.isArray(parsed.lists) && parsed.lists.length > 0) setLists(parsed.lists);
      setStatusMessage("Backup restored locally.");
    } catch {
      setStatusMessage("Backup file is not valid AutoSpanish JSON.");
    }
  };

  return (
    <div className="as-shell">
      <header className="as-header">
        <div className="as-brand">
          <h1 className="ui-selectable-text">AutoSpanish Studio</h1>
          <span className="as-muted ui-selectable-text">{cards.length} words saved offline</span>
        </div>
        <nav className="as-nav" aria-label="Workspaces">
          <button
            id="nav.lookup"
            type="button"
            className={tab === "lookup" ? "as-tab-active" : ""}
            onClick={() => setTab("lookup")}
          >
            Add &amp; Lookup
          </button>
          <button
            id="nav.review"
            type="button"
            className={tab === "review" ? "as-tab-active" : ""}
            onClick={() => setTab("review")}
          >
            Smart Review ({dueCards.length})
          </button>
          <button
            id="nav.learn"
            type="button"
            className={tab === "learn" ? "as-tab-active" : ""}
            onClick={() => setTab("learn")}
          >
            Learn
          </button>
          <button
            id="nav.lists"
            type="button"
            className={tab === "lists" ? "as-tab-active" : ""}
            onClick={() => setTab("lists")}
          >
            Lists &amp; Export
          </button>
          <MoreOptionsMenu label="More options">
            <div className="as-row">
              <button
                id="theme.toggle_btn"
                type="button"
                onClick={() => setTheme((cur) => (cur === "dark" ? "light" : "dark"))}
              >
                <IconCrossfade
                  active={theme === "dark"}
                  label="Theme mode"
                  whenActive={<span>Switch to Light Theme</span>}
                  whenIdle={<span>Switch to Dark Theme</span>}
                />
              </button>
              <button
                id="lists.backup_json"
                type="button"
                onClick={() => downloadText("autospanish-backup.json", JSON.stringify({ lists, cards }, null, 2), "application/json")}
              >
                Backup JSON
              </button>
            </div>
          </MoreOptionsMenu>
        </nav>
      </header>

      {statusMessage && (
        <div role="status" className="as-success ui-selectable-text">
          {statusMessage}
        </div>
      )}

      {tab === "lookup" && (
        <main className="as-workbench">
          <section className="as-pane">
            <form
              className="as-row"
              onSubmit={(ev) => {
                ev.preventDefault();
                void handleLookup();
              }}
            >
              <input
                id="search.input"
                type="search"
                aria-label="Spanish or English word lookup"
                className="as-input-grow"
                value={query}
                onChange={(ev) => setQuery(ev.target.value)}
                placeholder="Type Spanish or English word..."
              />
              <button id="search.lookup_btn" type="submit" disabled={isSearching} className="ui-btn-primary">
                {isSearching ? "Searching..." : "Lookup"}
              </button>
            </form>

            <div className="as-row">
              <button
                id="search.paragraph_toggle"
                type="button"
                aria-expanded={showParagraph}
                onClick={() => setShowParagraph((cur) => !cur)}
              >
                {showParagraph ? "Hide Paragraph Extractor" : "Paste Paragraph"}
              </button>
            </div>

            <ExpandMorph open={showParagraph}>
              <div className="as-pane">
                <textarea
                  id="search.paragraph_input"
                  aria-label="Spanish paragraph for word extraction"
                  className="as-textarea"
                  value={paragraphText}
                  onChange={(ev) => setParagraphText(ev.target.value)}
                  placeholder="Paste Spanish text to extract study candidates..."
                />
                <button id="search.extract_btn" type="button" onClick={handleExtractTokens}>
                  Extract Words
                </button>
                {extractedTokens.length > 0 && (
                  <div className="as-row">
                    {extractedTokens.slice(0, 20).map((tok) => (
                      <button
                        key={tok}
                        data-testid="search.token_chip"
                        type="button"
                        onClick={() => {
                          setQuery(tok);
                          void handleLookup(tok);
                        }}
                      >
                        {tok}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </ExpandMorph>

            <RubberBandScroll className="as-scroll-list">
              {results.map((entry) => (
                <button
                  key={`${entry.id}-${entry.spanish}`}
                  data-testid="search.entry_row"
                  type="button"
                  className="as-entry-btn"
                  data-active={selectedEntry?.id === entry.id ? "true" : "false"}
                  onClick={() => setSelectedEntry(entry)}
                >
                  <strong className="ui-selectable-text">{entry.spanish}</strong>
                  <span className="as-muted ui-selectable-text">
                    {entry.pos} - {entry.english.slice(0, 3).join("; ")}
                  </span>
                </button>
              ))}
            </RubberBandScroll>
          </section>

          <section className="as-pane">
            {selectedCardPreview ? (
              <>
                <div className="as-row">
                  <h2 className="ui-selectable-text">{selectedCardPreview.spanish}</h2>
                  {selectedCardPreview.gender && (
                    <span className="as-tag">{selectedCardPreview.gender === "f" ? "la (f)" : "el (m)"}</span>
                  )}
                  <span className="as-tag">{selectedCardPreview.pos}</span>
                  <button
                    id="card.speak_btn"
                    type="button"
                    onClick={() => speakSpanish(selectedCardPreview.spanish)}
                  >
                    Listen
                  </button>
                </div>

                <div className="ui-selectable-text">{selectedCardPreview.english.join("; ")}</div>

                {selectedCardPreview.plural && (
                  <div className="as-muted ui-selectable-text">Plural: {selectedCardPreview.plural}</div>
                )}

                {selectedCardPreview.falseFriend && (
                  <div className="as-warn-box ui-selectable-text">
                    False friend alert: resembles &quot;{selectedCardPreview.falseFriend.lookLikeEnglish}&quot;, means{" "}
                    <strong>{selectedCardPreview.falseFriend.actualMeaning}</strong> ({selectedCardPreview.falseFriend.note}).
                  </div>
                )}

                {selectedCardPreview.serEstar && (
                  <div className="as-warn-box ui-selectable-text">
                    Ser vs Estar: ser = {selectedCardPreview.serEstar.ser}; estar = {selectedCardPreview.serEstar.estar}.
                  </div>
                )}

                {selectedCardPreview.regional && (
                  <div className="as-muted ui-selectable-text">{selectedCardPreview.regional.note}</div>
                )}

                {Object.keys(selectedCardPreview.conjugations).length > 0 && (
                  <details>
                    <summary>Verb Conjugation Table</summary>
                    <div className="as-conj-grid">
                      {Object.entries(selectedCardPreview.conjugations).map(([tense, forms]) => (
                        <div key={tense} className="as-conj-cell">
                          <strong className="ui-selectable-text">{tense}</strong>
                          {pronounRows(forms).map((row) => (
                            <div key={row.pronoun} className="as-muted ui-selectable-text">
                              {row.pronoun}: {row.form}
                            </div>
                          ))}
                        </div>
                      ))}
                    </div>
                  </details>
                )}

                <div className="as-row">
                  <select
                    id="add_word.list_select"
                    aria-label="Target vocabulary list"
                    value={targetListId}
                    onChange={(ev) => setTargetListId(ev.target.value)}
                  >
                    {lists.map((lst) => (
                      <option key={lst.id} value={lst.id}>
                        {lst.name}
                      </option>
                    ))}
                  </select>
                  <button
                    id="add_word.save_btn"
                    type="button"
                    data-pulse={addPulse.pulseProps["data-pulse"]}
                    className={`ui-btn-primary ${addPulse.pulseProps.className}`}
                    onClick={handleAddSelected}
                  >
                    Add Word to Deck
                  </button>
                </div>
              </>
            ) : (
              <div className="as-muted ui-selectable-text">Search or pick a Spanish headword to inspect grammar hints.</div>
            )}
          </section>
        </main>
      )}

      {tab === "review" && (
        <main className="as-study-panel">
          {currentReviewCard ? (
            <>
              <div className="as-row">
                <h2 className="ui-selectable-text">{currentReviewCard.spanish}</h2>
                <span className="as-tag">{currentReviewCard.pos}</span>
                <button
                  id="review.speak_btn"
                  type="button"
                  onClick={() => speakSpanish(currentReviewCard.spanish)}
                >
                  Pronounce
                </button>
              </div>

              <button
                id="review.flip_btn"
                type="button"
                aria-expanded={reviewFlipped}
                onClick={() => setReviewFlipped((cur) => !cur)}
              >
                {reviewFlipped ? "Hide Answer" : "Reveal Answer"}
              </button>

              <ExpandMorph open={reviewFlipped}>
                <div className="as-pane">
                  <strong className="ui-selectable-text">{currentReviewCard.english.join("; ")}</strong>
                  {currentReviewCard.falseFriend && (
                    <div className="as-warn-box ui-selectable-text">{currentReviewCard.falseFriend.note}</div>
                  )}
                  <div className="as-row">
                    <button id="review.rate_again" type="button" onClick={() => handleRateReview("again")}>
                      Again
                    </button>
                    <button id="review.rate_hard" type="button" onClick={() => handleRateReview("hard")}>
                      Hard
                    </button>
                    <button id="review.rate_good" type="button" className="ui-btn-primary" onClick={() => handleRateReview("good")}>
                      Good
                    </button>
                    <button id="review.rate_easy" type="button" onClick={() => handleRateReview("easy")}>
                      Easy
                    </button>
                  </div>
                </div>
              </ExpandMorph>
            </>
          ) : (
            <div className="as-muted ui-selectable-text">Add cards from Lookup to start Smart Review.</div>
          )}
        </main>
      )}

      {tab === "learn" && (
        <main className="as-study-panel">
          <div className="as-row">
            <button
              id="learn.mode_mcq"
              type="button"
              className={learnMode === "mcq" ? "as-tab-active" : ""}
              onClick={() => {
                setLearnMode("mcq");
                setLearnFeedback("");
              }}
            >
              Multiple Choice
            </button>
            <button
              id="learn.mode_type"
              type="button"
              className={learnMode === "type" ? "as-tab-active" : ""}
              onClick={() => {
                setLearnMode("type");
                setLearnFeedback("");
              }}
            >
              Type Spanish
            </button>
          </div>

          {learnCard ? (
            <>
              <h2 className="ui-selectable-text">
                {learnMode === "mcq" ? learnCard.spanish : learnCard.english.join("; ")}
              </h2>
              {learnMode === "mcq" ? (
                <div className="as-row">
                  {mcqOptions.map((opt) => (
                    <button
                      key={opt.id}
                      data-testid="learn.mcq_option"
                      type="button"
                      onClick={() => {
                        setLearnFeedback(opt.correct ? "Correct." : `Answer: ${learnCard.english.join("; ")}`);
                        setLearnIdx((idx) => idx + 1);
                      }}
                    >
                      {opt.text}
                    </button>
                  ))}
                </div>
              ) : (
                <form
                  className="as-row"
                  onSubmit={(ev) => {
                    ev.preventDefault();
                    const res = checkTypedAnswer(learnCard.spanish, typedGuess);
                    setLearnFeedback(
                      res.exact
                        ? "Exact match."
                        : res.near
                          ? `Close (check accent marks): ${learnCard.spanish}`
                          : `Expected: ${learnCard.spanish}`,
                    );
                    setTypedGuess("");
                    setLearnIdx((idx) => idx + 1);
                  }}
                >
                  <input
                    id="learn.type_input"
                    type="text"
                    aria-label="Type the Spanish translation"
                    value={typedGuess}
                    onChange={(ev) => setTypedGuess(ev.target.value)}
                    placeholder="Type Spanish word..."
                  />
                  <button id="learn.submit_btn" type="submit" className="ui-btn-primary">
                    Check Answer
                  </button>
                </form>
              )}
              {learnFeedback && <div className="as-success ui-selectable-text">{learnFeedback}</div>}
            </>
          ) : (
            <div className="as-muted ui-selectable-text">No cards available yet.</div>
          )}
        </main>
      )}

      {tab === "lists" && (
        <main className="as-pane">
          <div className="as-row">
            <input
              id="lists.filter_input"
              type="search"
              aria-label="Filter saved cards"
              value={listFilter}
              onChange={(ev) => setListFilter(ev.target.value)}
              placeholder="Filter saved words..."
            />
            <input
              id="lists.create_input"
              type="text"
              aria-label="New vocabulary list name"
              value={newListName}
              onChange={(ev) => setNewListName(ev.target.value)}
              placeholder="New list name..."
            />
            <button id="lists.create_btn" type="button" onClick={handleCreateList}>
              Create List
            </button>
          </div>

          <div className="as-row">
            <button
              id="lists.export_csv"
              type="button"
              onClick={() => downloadText("autospanish-cards.csv", exportCardsToCsv(filteredCards), "text/csv")}
            >
              Export CSV
            </button>
            <button
              id="lists.export_anki"
              type="button"
              onClick={() => downloadText("autospanish-anki.tsv", exportCardsToAnkiTsv(filteredCards), "text/tab-separated-values")}
            >
              Export Anki TSV
            </button>
            <input
              ref={restoreRef}
              id="lists.restore_input"
              type="file"
              aria-label="Restore JSON backup file"
              accept="application/json"
              onChange={(ev) => void handleRestoreBackup(ev)}
            />
          </div>

          <RubberBandScroll className="as-scroll-list">
            {filteredCards.map((card) => (
              <div key={card.id} className="as-entry-btn">
                <div className="as-row">
                  <strong className="ui-selectable-text">{card.spanish}</strong>
                  <span className="as-tag">{card.pos}</span>
                  <button data-testid="lists.edit_btn" type="button" onClick={() => handleOpenEdit(card)}>
                    Edit
                  </button>
                  <button
                    data-testid="lists.delete_btn"
                    type="button"
                    onClick={() => setCards((prev) => prev.filter((item) => item.id !== card.id))}
                  >
                    Delete
                  </button>
                </div>
                <span className="as-muted ui-selectable-text">{card.english.join("; ")}</span>
              </div>
            ))}
          </RubberBandScroll>
        </main>
      )}

      <MaskRevealDialog open={editingCard !== null} title="Edit Flashcard" onClose={() => setEditingCard(null)}>
        <div className="as-pane">
          <input
            id="edit_word.spanish_input"
            type="text"
            aria-label="Spanish word"
            value={editSpanish}
            onChange={(ev) => setEditSpanish(ev.target.value)}
          />
          <input
            id="edit_word.english_input"
            type="text"
            aria-label="English meanings"
            value={editEnglish}
            onChange={(ev) => setEditEnglish(ev.target.value)}
          />
          <div className="as-row">
            <button
              id="edit_word.save_btn"
              type="button"
              data-pulse={editPulse.pulseProps["data-pulse"]}
              className={`ui-btn-primary ${editPulse.pulseProps.className}`}
              onClick={handleSaveEdit}
            >
              Save Changes
            </button>
          </div>
        </div>
      </MaskRevealDialog>
    </div>
  );
}

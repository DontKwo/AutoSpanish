import React, { useEffect, useState } from "react";
import {
  AppShell,
  ErrorBanner,
  ThemeToggle,
  ToolbarWithDisclosure,
  useConfirmPulse,
} from "@dontkwo/astryx-ui";
import { searchOfflineDictionary } from "./engine/dictionaryLoader";
import {
  buildStudyCard,
  ensureSpanishWasm,
  exportCardsToAnkiTsv,
  exportCardsToCsv,
  exportCardsToDocx,
  exportCardsToPdf,
  extractUniqueSpanishTokens,
  scheduleNextReview,
} from "./engine/spanishEngine";
import type { DictionaryEntry, ReviewRating, StudyCard, ViewTab, WordList } from "./engine/types";
import { LearnView } from "./views/LearnView";
import { ListsView } from "./views/ListsView";
import { LookupView } from "./views/LookupView";
import { ReviewView } from "./views/ReviewView";

const STORAGE_CARDS = "autospanish_cards_v2";
const STORAGE_LISTS = "autospanish_lists_v2";
const STORAGE_THEME = "autospanish_theme_v1";

const DEFAULT_LISTS: WordList[] = [{ id: "starter", name: "Starter Essentials" }];

function buildStarterCards(): StudyCard[] {
  return [
    buildStudyCard(
      {
        id: 1,
        spanish: "hablar",
        lower: "hablar",
        unaccented: "hablar",
        pos: "VERB",
        english: ["to speak", "to talk"],
        examples: ["Hablamos español todos los días: We speak Spanish every day."],
      },
      "starter",
    ),
    buildStudyCard(
      {
        id: 2,
        spanish: "embarazada",
        lower: "embarazada",
        unaccented: "embarazada",
        pos: "ADJECTIVE",
        english: ["pregnant"],
      },
      "starter",
    ),
  ];
}

function renderActiveTab(
  tab: ViewTab,
  props: {
    query: string;
    onChangeQuery: (value: string) => void;
    onSubmitLookup: () => void;
    lookingUp: boolean;
    results: DictionaryEntry[];
    selectedEntry: DictionaryEntry | null;
    previewCard: StudyCard | null;
    onSelectEntry: (entry: DictionaryEntry) => void;
    lists: WordList[];
    targetListId: string;
    onChangeTargetList: (listId: string) => void;
    onSaveCard: () => void;
    savePulseProps: { "data-pulse": string; className: string };
    paragraphInput: string;
    onChangeParagraph: (text: string) => void;
    extractedTokens: string[];
    onExtractParagraph: () => void;
    onPickToken: (token: string) => void;
    onSpeak: (spanish: string) => void;
    cards: StudyCard[];
    onRate: (cardId: string, rating: ReviewRating) => void;
    onGoLookup: () => void;
    activeListId: string;
    onSelectList: (listId: string) => void;
    onCreateList: (name: string) => void;
    onRestoreBackupFile: (file: File) => void;
    onExportFormat: (format: "csv" | "anki" | "pdf" | "docx") => void;
    onEditWord: (cardId: string, spanish: string, english: string[]) => void;
    onDeleteWord: (cardId: string) => void;
  },
): React.ReactElement {
  switch (tab) {
    case "lookup":
      return (
        <LookupView
          query={props.query}
          onChangeQuery={props.onChangeQuery}
          onSubmitLookup={props.onSubmitLookup}
          lookingUp={props.lookingUp}
          results={props.results}
          selectedEntry={props.selectedEntry}
          previewCard={props.previewCard}
          onSelectEntry={props.onSelectEntry}
          lists={props.lists}
          targetListId={props.targetListId}
          onChangeTargetList={props.onChangeTargetList}
          onSaveCard={props.onSaveCard}
          savePulseProps={props.savePulseProps}
          paragraphInput={props.paragraphInput}
          onChangeParagraph={props.onChangeParagraph}
          extractedTokens={props.extractedTokens}
          onExtractParagraph={props.onExtractParagraph}
          onPickToken={props.onPickToken}
          onSpeak={props.onSpeak}
        />
      );
    case "review":
      return <ReviewView cards={props.cards} onRate={props.onRate} onSpeak={props.onSpeak} onGoLookup={props.onGoLookup} />;
    case "learn":
      return <LearnView cards={props.cards} onGoLookup={props.onGoLookup} />;
    case "lists":
      return (
        <ListsView
          lists={props.lists}
          cards={props.cards}
          activeListId={props.activeListId}
          onSelectList={props.onSelectList}
          onCreateList={props.onCreateList}
          onRestoreBackupFile={props.onRestoreBackupFile}
          onExportFormat={props.onExportFormat}
          onEditWord={props.onEditWord}
          onDeleteWord={props.onDeleteWord}
        />
      );
  }
}

function downloadBytes(filename: string, bytes: Uint8Array, mime: string): void {
  const copy = new Uint8Array(bytes.byteLength);
  copy.set(bytes);
  const blob = new Blob([copy.buffer], { type: mime });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout((): void => URL.revokeObjectURL(url), 1200);
}

export function App(): React.ReactElement {
  const [ready, setReady] = useState<boolean>(false);
  const [tab, setTab] = useState<ViewTab>("lookup");
  const [theme, setTheme] = useState<"light" | "dark">(() =>
    window.localStorage.getItem(STORAGE_THEME) === "light" ? "light" : "dark",
  );
  const [lists, setLists] = useState<WordList[]>(DEFAULT_LISTS);
  const [cards, setCards] = useState<StudyCard[]>([]);
  const [activeListId, setActiveListId] = useState<string>("all");
  const [targetListId, setTargetListId] = useState<string>("starter");

  const [query, setQuery] = useState<string>("");
  const [results, setResults] = useState<DictionaryEntry[]>([]);
  const [selectedEntry, setSelectedEntry] = useState<DictionaryEntry | null>(null);
  const [previewCard, setPreviewCard] = useState<StudyCard | null>(null);
  const [paragraphInput, setParagraphInput] = useState<string>("");
  const [extractedTokens, setExtractedTokens] = useState<string[]>([]);
  const [lookingUp, setLookingUp] = useState<boolean>(false);
  const [status, setStatus] = useState<{ msg: string; isError: boolean }>({
    msg: "Loading Rust/WASM linguistic engine...",
    isError: false,
  });
  const savePulse = useConfirmPulse();

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    window.localStorage.setItem(STORAGE_THEME, theme);
  }, [theme]);

  useEffect(() => {
    let alive = true;
    void ensureSpanishWasm().then(() => {
      if (!alive) return;
      const savedLists = window.localStorage.getItem(STORAGE_LISTS);
      const savedCards = window.localStorage.getItem(STORAGE_CARDS);
      const parsedLists = savedLists ? (JSON.parse(savedLists) as WordList[]) : DEFAULT_LISTS;
      const parsedCards = savedCards ? (JSON.parse(savedCards) as StudyCard[]) : buildStarterCards();
      setLists(parsedLists.length > 0 ? parsedLists : DEFAULT_LISTS);
      setCards(parsedCards);
      const starterEntry: DictionaryEntry = {
        id: 1,
        spanish: "hablar",
        lower: "hablar",
        unaccented: "hablar",
        pos: "VERB",
        english: ["to speak", "to talk"],
      };
      setResults([starterEntry]);
      setSelectedEntry(starterEntry);
      setPreviewCard(buildStudyCard(starterEntry, "starter"));
      setReady(true);
      setStatus({ msg: "Offline dictionary & grammar studio ready.", isError: false });
    });
    return (): void => {
      alive = false;
    };
  }, []);

  useEffect(() => {
    if (!ready) return;
    window.localStorage.setItem(STORAGE_LISTS, JSON.stringify(lists));
    window.localStorage.setItem(STORAGE_CARDS, JSON.stringify(cards));
  }, [ready, lists, cards]);

  const speakSpanish = (text: string): void => {
    if ("speechSynthesis" in window) {
      const utter = new SpeechSynthesisUtterance(text);
      utter.lang = "es-ES";
      window.speechSynthesis.cancel();
      window.speechSynthesis.speak(utter);
    }
    setStatus({ msg: `Pronouncing "${text}"`, isError: false });
  };

  const runLookup = async (override?: string): Promise<void> => {
    const q = (override ?? query).trim();
    if (!q || !ready || lookingUp) return;
    setLookingUp(true);
    setStatus({ msg: `Searching offline dictionary for "${q}"...`, isError: false });
    try {
      const found = await searchOfflineDictionary(q, (busy: boolean) => {
        if (busy) {
          setStatus({ msg: `Searching offline dictionary for "${q}"...`, isError: false });
        }
      });
      setResults(found);
      if (found.length > 0) {
        setSelectedEntry(found[0]);
        setPreviewCard(buildStudyCard(found[0], targetListId));
        setStatus({ msg: `Found ${found.length} match(es) for "${q}".`, isError: false });
      } else {
        setSelectedEntry(null);
        setPreviewCard(null);
        setStatus({ msg: `No offline entry found for "${q}".`, isError: true });
      }
    } catch {
      setResults([]);
      setSelectedEntry(null);
      setPreviewCard(null);
      setStatus({ msg: `Dictionary lookup failed for "${q}".`, isError: true });
    } finally {
      setLookingUp(false);
    }
  };

  const handleSaveCard = (): void => {
    if (!selectedEntry) return;
    const newCard = buildStudyCard(selectedEntry, targetListId);
    setCards((prev) => {
      if (prev.some((card) => card.spanish.toLowerCase() === newCard.spanish.toLowerCase())) {
        return prev;
      }
      return [newCard, ...prev];
    });
    savePulse.triggerPulse();
    setStatus({ msg: `Added "${newCard.spanish}" to list.`, isError: false });
  };

  const handleExportFormat = (format: "csv" | "anki" | "pdf" | "docx"): void => {
    const scope = activeListId === "all" ? cards : cards.filter((card) => card.listId === activeListId);
    if (format === "csv") {
      downloadBytes("autospanish_vocab.csv", exportCardsToCsv(scope), "text/csv;charset=utf-8");
    } else if (format === "anki") {
      downloadBytes("autospanish_anki.tsv", exportCardsToAnkiTsv(scope), "text/tab-separated-values");
    } else if (format === "pdf") {
      downloadBytes("autospanish_vocab.pdf", exportCardsToPdf("AutoSpanish Vocabulary", scope), "application/pdf");
    } else {
      downloadBytes(
        "autospanish_vocab.docx",
        exportCardsToDocx("AutoSpanish Vocabulary", scope),
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      );
    }
    setStatus({ msg: `Exported ${scope.length} cards (${format.toUpperCase()}).`, isError: false });
  };

  const handleBackupJson = (): void => {
    const raw = JSON.stringify({ formatVersion: 2, lists, cards }, null, 2);
    downloadBytes("autospanish_backup.json", new TextEncoder().encode(raw), "application/json");
    setStatus({ msg: "Downloaded deck JSON backup.", isError: false });
  };

  const handleRestoreFile = (file: File): void => {
    void file.text().then((raw) => {
      try {
        const parsed = JSON.parse(raw) as { lists?: WordList[]; cards?: StudyCard[] };
        if (!Array.isArray(parsed.lists) || !Array.isArray(parsed.cards)) {
          setStatus({ msg: "Invalid backup JSON format.", isError: true });
          return;
        }
        setLists(parsed.lists.length > 0 ? parsed.lists : DEFAULT_LISTS);
        setCards(parsed.cards);
        setStatus({ msg: `Restored ${parsed.cards.length} cards cleanly.`, isError: false });
      } catch {
        setStatus({ msg: "Could not parse backup JSON file.", isError: true });
      }
    });
  };

  const navButtons = [
    <button key="lookup" id="nav.lookup" type="button" className={tab === "lookup" ? "ui-btn-primary" : undefined} onClick={(): void => setTab("lookup")}>
      Lookup
    </button>,
    <button key="review" id="nav.review" type="button" className={tab === "review" ? "ui-btn-primary" : undefined} onClick={(): void => setTab("review")}>
      Review ({cards.length})
    </button>,
    <button key="learn" id="nav.learn" type="button" className={tab === "learn" ? "ui-btn-primary" : undefined} onClick={(): void => setTab("learn")}>
      Learn
    </button>,
    <button key="lists" id="nav.lists" type="button" className={tab === "lists" ? "ui-btn-primary" : undefined} onClick={(): void => setTab("lists")}>
      Lists ({lists.length})
    </button>,
  ];

  const moreActions = (
    <>
      <ThemeToggle
        theme={theme}
        testId="theme.toggle_btn"
        onToggle={(): void => setTheme((prev) => (prev === "dark" ? "light" : "dark"))}
      />
      <button id="lists.backup_json" type="button" onClick={handleBackupJson}>
        Backup JSON
      </button>
    </>
  );

  return (
    <AppShell
      markText="ES"
      title="AutoSpanish"
      subtitle="Unified Rust + WASM grammar enrichment, conjugation, and SM-2 spaced repetition"
      headerActions={<ToolbarWithDisclosure primaryActions={navButtons} secondaryActions={moreActions} />}
    >
      <ErrorBanner message={status.msg} isError={status.isError} />
      {ready
        ? renderActiveTab(tab, {
            query,
            onChangeQuery: setQuery,
            onSubmitLookup: (): void => {
              void runLookup();
            },
            lookingUp,
            results,
            selectedEntry,
            previewCard,
            onSelectEntry: (entry: DictionaryEntry): void => {
              setSelectedEntry(entry);
              setPreviewCard(buildStudyCard(entry, targetListId));
            },
            lists,
            targetListId,
            onChangeTargetList: setTargetListId,
            onSaveCard: handleSaveCard,
            savePulseProps: savePulse.pulseProps,
            paragraphInput,
            onChangeParagraph: setParagraphInput,
            extractedTokens,
            onExtractParagraph: (): void => setExtractedTokens(extractUniqueSpanishTokens(paragraphInput)),
            onPickToken: (tok: string): void => {
              setQuery(tok);
              void runLookup(tok);
            },
            onSpeak: speakSpanish,
            cards,
            onRate: (cardId: string, rating: ReviewRating): void => {
              setCards((prev) => prev.map((card) => (card.id === cardId ? scheduleNextReview(card, rating) : card)));
            },
            onGoLookup: (): void => setTab("lookup"),
            activeListId,
            onSelectList: setActiveListId,
            onCreateList: (name: string): void => {
              const id = `list-${Date.now()}`;
              setLists((prev) => [...prev, { id, name }]);
              setTargetListId(id);
              setStatus({ msg: `Created list "${name}".`, isError: false });
            },
            onRestoreBackupFile: handleRestoreFile,
            onExportFormat: handleExportFormat,
            onEditWord: (cardId: string, spanish: string, english: string[]): void => {
              setCards((prev) => prev.map((card) => (card.id === cardId ? { ...card, spanish, english } : card)));
              setStatus({ msg: `Updated "${spanish}".`, isError: false });
            },
            onDeleteWord: (cardId: string): void => {
              setCards((prev) => prev.filter((card) => card.id !== cardId));
              setStatus({ msg: "Deleted word from study deck.", isError: false });
            },
          })
        : null}
    </AppShell>
  );
}

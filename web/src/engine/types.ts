export interface DictionaryEntry {
  id: number;
  spanish: string;
  lower: string;
  unaccented: string;
  pos: string;
  english: string[];
  gender?: string | null;
  plural?: string | null;
  feminine?: string | null;
  masculine?: string | null;
  invariable?: boolean;
  conjugations?: Record<string, string[]>;
  synonyms?: string[];
  examples?: string[];
}

export interface StudyCard {
  id: string;
  spanish: string;
  english: string[];
  pos: string;
  gender: "m" | "f" | null;
  article: string | null;
  plural: string | null;
  counterpartForm: string | null;
  isReflexive: boolean;
  irregularityType: string | null;
  listId: string;
  conjugations: Record<string, string[]>;
  falseFriendWarning: string | null;
  serEstarHint: string | null;
  regionalNote: string | null;
  prepositionPairing: string | null;
  synonyms: string[];
  examples: string[];
  ease: number;
  intervalDays: number;
  repetitions: number;
  lapseCount: number;
  timesTried: number;
  timesCorrect: number;
  dueAtMs: number;
}

export interface WordList {
  id: string;
  name: string;
}

export type ReviewRating = "again" | "hard" | "good" | "easy";
export type ViewTab = "lookup" | "review" | "learn" | "lists";

export interface TauriWindow extends Window {
  __TAURI_INTERNALS__?: {
    invoke: (cmd: string, args?: Record<string, unknown>) => Promise<string>;
  };
}

import { describe, expect, it } from "vitest";
import {
  checkTypedAnswer,
  conjugateSpanishVerb,
  exportCardsToAnkiTsv,
  exportCardsToCsv,
  extractUniqueSpanishTokens,
  inferSpanishGender,
  scheduleNextReview,
  shardIdForToken,
  stripAccents,
  type StudyCard,
} from "./spanishEngine";

const SAMPLE_CARD: StudyCard = {
  id: "1",
  spanish: "canción",
  english: ["song"],
  pos: "NOUN",
  gender: "f",
  plural: "canciones",
  listId: "core",
  conjugations: {},
  falseFriend: null,
  serEstar: null,
  regional: null,
  prepositions: [],
  examples: [],
  ease: 2.5,
  intervalDays: 1,
  repetitions: 1,
  dueAtMs: 1_000_000,
};

describe("spanishEngine", () => {
  it("strips diacritics and hashes deterministically", () => {
    expect(stripAccents(" Canción ")).toBe("cancion");
    expect(shardIdForToken("Canción")).toBe(shardIdForToken("cancion"));
  });

  it("conjugates regular and irregular verbs", () => {
    const regular = conjugateSpanishVerb("hablar", {});
    expect(regular.present).toEqual(["hablo", "hablas", "habla", "hablamos", "habláis", "hablan"]);
    const irregular = conjugateSpanishVerb("ser", { ser: { present: ["soy", "eres", "es", "somos", "sois", "son"] } });
    expect(irregular.present?.[0]).toBe("soy");
  });

  it("infers Spanish noun gender and schedules SM-2", () => {
    expect(inferSpanishGender("problema", null)).toBe("m");
    expect(inferSpanishGender("nación", null)).toBe("f");
    const next = scheduleNextReview(SAMPLE_CARD, "good", 2_000_000);
    expect(next.repetitions).toBe(2);
    expect(next.intervalDays).toBe(6);
  });

  it("checks accented answers and extracts unique tokens", () => {
    expect(checkTypedAnswer("canción", "cancion")).toEqual({ exact: false, near: true });
    expect(extractUniqueSpanishTokens("Hola hola mundo!")).toEqual(["hola", "mundo"]);
  });

  it("exports CSV and Anki TSV formats cleanly", () => {
    expect(exportCardsToCsv([SAMPLE_CARD])).toContain('"canción","song","NOUN","f","canciones"');
    expect(exportCardsToAnkiTsv([SAMPLE_CARD])).toBe("canción [la]\tsong (NOUN)");
  });
});

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { beforeAll, describe, expect, it } from "vitest";
import {
  buildStudyCard,
  conjugateSpanishVerb,
  ensureSpanishWasm,
  exportCardsToAnkiTsv,
  exportCardsToCsv,
  exportCardsToDocx,
  exportCardsToPdf,
  extractUniqueSpanishTokens,
  isAnswerAccepted,
  scheduleNextReview,
  shardIdForToken,
  stripAccents,
} from "./spanishEngine";

beforeAll(async () => {
  const here = path.dirname(fileURLToPath(import.meta.url));
  const wasmBytes = fs.readFileSync(path.resolve(here, "../../../target/wasm-pkg/spanish_wasm_bg.wasm"));
  await ensureSpanishWasm(wasmBytes);
});

describe("spanishEngine via spanish-wasm", () => {
  it("strips diacritics and hashes deterministically", () => {
    expect(stripAccents(" Canción ")).toBe("cancion");
    expect(shardIdForToken("Canción")).toBe(shardIdForToken("cancion"));
  });

  it("conjugates regular, reflexive, and irregular verbs", () => {
    const regular = conjugateSpanishVerb("hablar");
    expect(regular.present).toEqual(["hablo", "hablas", "habla", "hablamos", "habláis", "hablan"]);
    expect(regular.conditional[0]).toBe("hablaría");
    const irregular = conjugateSpanishVerb("ser");
    expect(irregular.present[0]).toBe("soy");
    const refl = conjugateSpanishVerb("lavarse");
    expect(refl.present[0]).toBe("me lavo");
  });

  it("enriches cards and schedules canonical SM-2", () => {
    const card = buildStudyCard(
      {
        id: 1,
        spanish: "canción",
        lower: "canción",
        unaccented: "cancion",
        pos: "NOUN",
        english: ["song"],
        gender: "f",
        plural: "canciones",
      },
      "core",
    );
    expect(card.article).toBe("la");
    const rev1 = scheduleNextReview(card, "good", 1_000_000);
    const rev2 = scheduleNextReview(rev1, "good", 2_000_000);
    expect(rev2.repetitions).toBe(2);
    expect(rev2.intervalDays).toBe(4);
  });

  it("validates typed answers and extracts paragraph tokens", () => {
    expect(isAnswerAccepted(" House. ", ["house"])).toBe(true);
    expect(isAnswerAccepted("be", ["to be (permanent)"])).toBe(true);
    expect(isAnswerAccepted("nino", ["niño"])).toBe(true);
    expect(extractUniqueSpanishTokens("Hola hola mundo!")).toEqual(["hola", "mundo"]);
  });

  it("exports UTF-8 CSV, Anki TSV, DOCX, and PDF bytes", () => {
    const card = buildStudyCard(
      {
        id: 1,
        spanish: "año",
        lower: "año",
        unaccented: "ano",
        pos: "NOUN",
        english: ["year"],
      },
      "core",
    );
    const csv = new TextDecoder().decode(exportCardsToCsv([card]));
    expect(csv).toContain("año,year");
    const tsv = new TextDecoder().decode(exportCardsToAnkiTsv([card]));
    expect(tsv).toBe("año\tyear\n");
    expect(exportCardsToDocx("Vocab", [card]).length).toBeGreaterThan(100);
    const pdfText = new TextDecoder("latin1").decode(exportCardsToPdf("Vocab", [card]));
    expect(pdfText.startsWith("%PDF-1.4")).toBe(true);
  });
});

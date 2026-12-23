import React, { useState } from "react";
import * as stylex from "@stylexjs/stylex";
import { EmptyState, ExpandMorph, RubberBandScroll, SplitPaneLayout } from "@dontkwo/astryx-ui";
import { astryxTokens } from "@dontkwo/astryx-ui/tokens.stylex";
import type { DictionaryEntry, StudyCard, WordList } from "../engine/types";
import { WordDetailPanel } from "../components/WordDetailPanel";

const styles = stylex.create({
  col: {
    display: "flex",
    flexDirection: "column",
    gap: astryxTokens.sp3,
  },
  row: {
    display: "flex",
    flexWrap: "wrap",
    gap: astryxTokens.sp2,
    alignItems: "center",
  },
  inputGrow: {
    flex: astryxTokens.growInputFlex,
    minWidth: 0,
  },
  entryBtn: {
    width: "100%",
    justifyContent: "space-between",
    textAlign: "left",
    padding: astryxTokens.padRow,
  },
  paraInner: {
    display: "flex",
    flexDirection: "column",
    gap: astryxTokens.sp3,
    paddingTop: astryxTokens.sp3,
  },
  textarea: {
    width: "100%",
    minHeight: astryxTokens.ctlMin,
    padding: astryxTokens.sp2,
  },
});

export interface LookupViewProps {
  query: string;
  onChangeQuery: (value: string) => void;
  onSubmitLookup: () => void;
  lookingUp?: boolean;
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
}

export function LookupView(props: LookupViewProps): React.ReactElement {
  const [showParagraph, setShowParagraph] = useState<boolean>(false);
  const [tenseTab, setTenseTab] = useState<string>("present");

  const primary = (
    <div {...stylex.props(styles.col)}>
      <div {...stylex.props(styles.row)}>
        <input
          id="search.input"
          type="text"
          aria-label="Spanish or English word"
          placeholder="Search word or gloss..."
          value={props.query}
          onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => props.onChangeQuery(ev.target.value)}
          onKeyDown={(ev: React.KeyboardEvent<HTMLInputElement>): void => {
            if (ev.key === "Enter") {
              props.onSubmitLookup();
            }
          }}
          {...stylex.props(styles.inputGrow)}
        />
        <button
          id="search.lookup_btn"
          type="button"
          className="ui-btn-primary"
          aria-busy={Boolean(props.lookingUp)}
          onClick={props.onSubmitLookup}
        >
          {props.lookingUp ? "Searching..." : "Lookup"}
        </button>
      </div>

      <RubberBandScroll className="as-list-scroll">
        <div {...stylex.props(styles.col)}>
          {props.results.length === 0 ? (
            <EmptyState
              title="No matching dictionary entries"
              hint="Try an infinitive like hablar, a noun like casa, or an English gloss like song."
            />
          ) : (
            props.results.map((entry) => {
              const btnSx = stylex.props(styles.entryBtn);
              const isSelected = props.selectedEntry?.spanish === entry.spanish;
              return (
                <button
                  id={`search.entry_${entry.id}`}
                  key={`${entry.id}-${entry.spanish}`}
                  type="button"
                  data-testid="search.entry_row"
                  onClick={(): void => props.onSelectEntry(entry)}
                  style={btnSx.style}
                  className={[btnSx.className, isSelected ? "ui-btn-primary" : ""].filter(Boolean).join(" ")}
                >
                  <span>
                    <strong>{entry.spanish}</strong> - {entry.english.slice(0, 2).join("; ")}
                  </span>
                  <span className="as-tag">{entry.pos}</span>
                </button>
              );
            })
          )}
        </div>
      </RubberBandScroll>

      <div>
        <button
          id="search.paragraph_toggle"
          type="button"
          aria-expanded={showParagraph}
          onClick={(): void => setShowParagraph((prev) => !prev)}
        >
          {showParagraph ? "Hide Paragraph Extractor" : "Paragraph Extractor"}
        </button>
        <ExpandMorph open={showParagraph}>
          <div {...stylex.props(styles.paraInner)}>
            <textarea
              id="search.paragraph_input"
              aria-label="Spanish paragraph for word extraction"
              placeholder="Paste Spanish text to extract study tokens..."
              value={props.paragraphInput}
              onChange={(ev: React.ChangeEvent<HTMLTextAreaElement>): void =>
                props.onChangeParagraph(ev.target.value)
              }
              {...stylex.props(styles.textarea)}
            />
            <div {...stylex.props(styles.row)}>
              <button id="search.extract_btn" type="button" onClick={props.onExtractParagraph}>
                Extract Tokens
              </button>
              {props.extractedTokens.map((tok) => (
                <button
                  id={`search.token_${tok}`}
                  key={tok}
                  type="button"
                  data-testid="search.token_chip"
                  onClick={(): void => props.onPickToken(tok)}
                >
                  {tok}
                </button>
              ))}
            </div>
          </div>
        </ExpandMorph>
      </div>
    </div>
  );

  const secondary = (
    <div {...stylex.props(styles.col)}>
      <WordDetailPanel
        card={props.previewCard}
        tenseTab={tenseTab}
        onChangeTense={setTenseTab}
        onSpeak={props.onSpeak}
      />
      {props.previewCard ? (
        <div {...stylex.props(styles.row)}>
          <select
            id="add_word.list_select"
            aria-label="Target study list"
            value={props.targetListId}
            onChange={(ev: React.ChangeEvent<HTMLSelectElement>): void =>
              props.onChangeTargetList(ev.target.value)
            }
          >
            {props.lists.map((lst) => (
              <option key={lst.id} value={lst.id}>
                {lst.name}
              </option>
            ))}
          </select>
          <button
            id="add_word.save_btn"
            type="button"
            className={`ui-btn-primary ${props.savePulseProps.className}`.trim()}
            data-pulse={props.savePulseProps["data-pulse"]}
            onClick={props.onSaveCard}
          >
            Add to List
          </button>
        </div>
      ) : null}
    </div>
  );

  return <SplitPaneLayout primary={primary} secondary={secondary} />;
}

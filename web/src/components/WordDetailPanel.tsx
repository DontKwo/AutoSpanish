import React from "react";
import * as stylex from "@stylexjs/stylex";
import { EmptyState } from "@dontkwo/astryx-ui";
import { astryxTokens } from "@dontkwo/astryx-ui/tokens.stylex";
import type { StudyCard } from "../engine/types";

const PRONOUN_KEYS = ["yo", "tú", "él/ella", "nosotros", "vosotros", "ellos/ellas"];

const styles = stylex.create({
  root: {
    display: "flex",
    flexDirection: "column",
    gap: astryxTokens.sp3,
  },
  headRow: {
    display: "flex",
    flexWrap: "wrap",
    alignItems: "center",
    justifyContent: "space-between",
    gap: astryxTokens.sp2,
  },
  title: {
    margin: 0,
    fontSize: astryxTokens.textLg,
  },
  tagsRow: {
    display: "flex",
    flexWrap: "wrap",
    gap: astryxTokens.sp2,
    alignItems: "center",
  },
  gloss: {
    margin: 0,
    fontSize: astryxTokens.textBase,
    userSelect: "text",
  },
  sectionTitle: {
    margin: 0,
    fontSize: astryxTokens.textSm,
    color: astryxTokens.muted,
    textTransform: "uppercase",
    letterSpacing: "0.04em",
  },
  bullets: {
    margin: 0,
    paddingLeft: astryxTokens.sp4,
    fontSize: astryxTokens.textSm,
  },
});

export interface WordDetailPanelProps {
  card: StudyCard | null;
  tenseTab: string;
  onChangeTense: (tense: string) => void;
  onSpeak: (spanish: string) => void;
  emptyAction?: React.ReactNode;
}

export function WordDetailPanel({
  card,
  tenseTab,
  onChangeTense,
  onSpeak,
  emptyAction,
}: WordDetailPanelProps): React.ReactElement {
  if (!card) {
    return (
      <EmptyState
        title="No entry selected"
        hint="Search any Spanish or English word on the left to inspect grammar rules, conjugations, and study hints."
        action={emptyAction}
      />
    );
  }

  const tenseKeys = Object.keys(card.conjugations);
  const activeTense = tenseKeys.includes(tenseTab) ? tenseTab : (tenseKeys[0] ?? "present");
  const tenseForms = card.conjugations[activeTense] ?? [];
  const titleSx = stylex.props(styles.title);

  return (
    <div {...stylex.props(styles.root)}>
      <div {...stylex.props(styles.headRow)}>
        <h2
          style={titleSx.style}
          className={[titleSx.className, "ui-selectable-text"].filter(Boolean).join(" ")}
        >
          {card.article ? `${card.article} ` : ""}
          {card.spanish}
        </h2>
        <button
          id="card.speak_btn"
          type="button"
          data-frequency="frequent"
          onClick={(): void => onSpeak(card.spanish)}
        >
          Speak
        </button>
      </div>

      <div {...stylex.props(styles.tagsRow)}>
        <span className="as-tag">{card.pos}</span>
        {card.isReflexive ? <span className="as-tag">Reflexive</span> : null}
        {card.irregularityType ? <span className="as-tag">{card.irregularityType}</span> : null}
        {card.plural ? <span className="as-tag">pl. {card.plural}</span> : null}
        {card.counterpartForm ? <span className="as-tag">alt. {card.counterpartForm}</span> : null}
      </div>

      <p {...stylex.props(styles.gloss)}>{card.english.join("; ")}</p>

      {card.falseFriendWarning ? (
        <div className="as-badge-warn ui-selectable-text">
          <strong>False friend:</strong> {card.falseFriendWarning}
        </div>
      ) : null}

      {card.serEstarHint ? (
        <div className="as-badge-warn ui-selectable-text">
          <strong>Ser vs. Estar:</strong> {card.serEstarHint}
        </div>
      ) : null}

      {card.regionalNote ? (
        <div className="as-badge-warn ui-selectable-text">
          <strong>Regional variant:</strong> {card.regionalNote}
        </div>
      ) : null}

      {card.prepositionPairing ? (
        <div className="as-badge-warn ui-selectable-text">
          <strong>Preposition pairing:</strong> {card.prepositionPairing}
        </div>
      ) : null}

      {tenseKeys.length > 0 && tenseForms.length > 0 ? (
        <div {...stylex.props(styles.root)}>
          <p {...stylex.props(styles.sectionTitle)}>Conjugation</p>
          <div {...stylex.props(styles.tagsRow)}>
            {tenseKeys.map((tKey) => (
              <button
                id={`card.tense_${tKey}`}
                data-testid="card.tense_btn"
                key={tKey}
                type="button"
                className={activeTense === tKey ? "ui-btn-primary" : undefined}
                onClick={(): void => onChangeTense(tKey)}
              >
                {tKey.replace("_", " ")}
              </button>
            ))}
          </div>
          <table className="as-table">
            <tbody>
              {tenseForms.map((form, idx) => (
                <tr key={`${activeTense}-${idx}`}>
                  <th>{PRONOUN_KEYS[idx] ?? String(idx + 1)}</th>
                  <td className="ui-selectable-text">{form}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {card.synonyms.length > 0 ? (
        <p {...stylex.props(styles.gloss)}>
          <strong>Synonyms:</strong> {card.synonyms.join(", ")}
        </p>
      ) : null}

      {card.examples.length > 0 ? (
        <div {...stylex.props(styles.root)}>
          <p {...stylex.props(styles.sectionTitle)}>Examples</p>
          <ul {...stylex.props(styles.bullets)}>
            {card.examples.map((ex, idx) => (
              <li key={idx} className="ui-selectable-text">
                {ex}
              </li>
            ))}
          </ul>
        </div>
      ) : null}
    </div>
  );
}

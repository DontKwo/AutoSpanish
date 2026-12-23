import React, { useMemo, useState } from "react";
import * as stylex from "@stylexjs/stylex";
import { EmptyState, ErrorBanner } from "@dontkwo/astryx-ui";
import { astryxTokens } from "@dontkwo/astryx-ui/tokens.stylex";
import { isAnswerAccepted } from "../engine/spanishEngine";
import type { StudyCard } from "../engine/types";

const styles = stylex.create({
  pane: {
    backgroundColor: astryxTokens.surface,
    borderWidth: astryxTokens.borderW,
    borderStyle: "solid",
    borderColor: astryxTokens.border,
    borderRadius: astryxTokens.radius,
    padding: astryxTokens.sp4,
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
  promptText: {
    margin: 0,
    fontSize: astryxTokens.textMd,
  },
});

export interface LearnViewProps {
  cards: StudyCard[];
  onGoLookup: () => void;
}

export function LearnView({ cards, onGoLookup }: LearnViewProps): React.ReactElement {
  const [mode, setMode] = useState<"mcq" | "type">("mcq");
  const [index, setIndex] = useState<number>(0);
  const [typed, setTyped] = useState<string>("");
  const [feedback, setFeedback] = useState<{ msg: string; isError: boolean } | null>(null);

  const currentCard = cards.length > 0 ? cards[index % cards.length] : null;
  const options = useMemo(() => {
    if (!currentCard) {
      return [];
    }
    const items = [currentCard.spanish];
    for (const c of cards) {
      if (c.spanish !== currentCard.spanish && !items.includes(c.spanish)) {
        items.push(c.spanish);
        if (items.length >= 4) break;
      }
    }
    return items;
  }, [cards, currentCard]);

  if (!currentCard) {
    return (
      <div {...stylex.props(styles.pane)}>
        <EmptyState
          title="No cards available for practice"
          hint="Add vocabulary words in Lookup to unlock Multiple-Choice and Typed drills."
          action={
            <button id="learn.explore_btn" type="button" className="ui-btn-primary" onClick={onGoLookup}>
              Open Lookup
            </button>
          }
        />
      </div>
    );
  }

  const promptMeaning = currentCard.english.join("; ");
  const promptSx = stylex.props(styles.promptText);

  const advance = (): void => {
    setIndex((prev) => (prev + 1) % cards.length);
    setTyped("");
  };

  const handleMcq = (choice: string): void => {
    if (choice === currentCard.spanish) {
      setFeedback({ msg: `Correct: ${currentCard.spanish} = ${promptMeaning}`, isError: false });
      advance();
    } else {
      setFeedback({ msg: `Not quite: expected ${currentCard.spanish}`, isError: true });
    }
  };

  const handleTypedSubmit = (): void => {
    const ok = isAnswerAccepted(typed, [currentCard.spanish]);
    if (ok) {
      setFeedback({ msg: `Accepted: ${currentCard.spanish} (${promptMeaning})`, isError: false });
      advance();
    } else {
      setFeedback({ msg: `Expected "${currentCard.spanish}". Check spelling and retry.`, isError: true });
    }
  };

  return (
    <div {...stylex.props(styles.pane)}>
      <div {...stylex.props(styles.row)}>
        <button
          id="learn.mode_mcq"
          type="button"
          className={mode === "mcq" ? "ui-btn-primary" : undefined}
          onClick={(): void => {
            setMode("mcq");
            setFeedback(null);
          }}
        >
          Multiple Choice
        </button>
        <button
          id="learn.mode_type"
          type="button"
          className={mode === "type" ? "ui-btn-primary" : undefined}
          onClick={(): void => {
            setMode("type");
            setFeedback(null);
          }}
        >
          Typed Practice
        </button>
      </div>

      <p
        style={promptSx.style}
        className={[promptSx.className, "ui-selectable-text"].filter(Boolean).join(" ")}
      >
        Translate into Spanish: <strong>{promptMeaning}</strong>
      </p>

      {mode === "mcq" ? (
        <div {...stylex.props(styles.row)}>
          {options.map((opt) => (
            <button
              id={`learn.mcq_${opt}`}
              key={opt}
              type="button"
              data-testid="learn.mcq_option"
              onClick={(): void => handleMcq(opt)}
            >
              {opt}
            </button>
          ))}
        </div>
      ) : (
        <div {...stylex.props(styles.row)}>
          <input
            id="learn.type_input"
            type="text"
            aria-label="Typed Spanish answer"
            placeholder="Type Spanish word..."
            value={typed}
            onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => setTyped(ev.target.value)}
            onKeyDown={(ev: React.KeyboardEvent<HTMLInputElement>): void => {
              if (ev.key === "Enter") {
                handleTypedSubmit();
              }
            }}
            {...stylex.props(styles.inputGrow)}
          />
          <button
            id="learn.submit_btn"
            type="button"
            className="ui-btn-primary"
            onClick={handleTypedSubmit}
          >
            Check Answer
          </button>
        </div>
      )}

      {feedback ? <ErrorBanner message={feedback.msg} isError={feedback.isError} /> : null}
    </div>
  );
}

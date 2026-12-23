import React, { useState } from "react";
import * as stylex from "@stylexjs/stylex";
import { EmptyState, NumericField } from "@dontkwo/astryx-ui";
import { astryxTokens } from "@dontkwo/astryx-ui/tokens.stylex";
import type { ReviewRating, StudyCard } from "../engine/types";

const styles = stylex.create({
  cardPane: {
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
  head: {
    display: "flex",
    flexWrap: "wrap",
    alignItems: "center",
    justifyContent: "space-between",
    gap: astryxTokens.sp2,
  },
  rateRow: {
    display: "flex",
    flexWrap: "wrap",
    gap: astryxTokens.sp2,
    justifyContent: "center",
  },
  bigWord: {
    fontSize: astryxTokens.textLg,
    fontWeight: 700,
    margin: 0,
  },
  gloss: {
    margin: 0,
  },
  mutedHint: {
    color: astryxTokens.muted,
  },
});

export interface ReviewViewProps {
  cards: StudyCard[];
  onRate: (cardId: string, rating: ReviewRating) => void;
  onSpeak: (spanish: string) => void;
  onGoLookup: () => void;
}

export function ReviewView({ cards, onRate, onSpeak, onGoLookup }: ReviewViewProps): React.ReactElement {
  const [index, setIndex] = useState<number>(0);
  const [flipped, setFlipped] = useState<boolean>(false);
  const [sessionCap, setSessionCap] = useState<number>(20);

  if (cards.length === 0) {
    return (
      <div {...stylex.props(styles.cardPane)}>
        <EmptyState
          title="No cards to review yet"
          hint="Save words from Lookup or restore a study deck backup first."
          action={
            <button id="review.explore_btn" type="button" className="ui-btn-primary" onClick={onGoLookup}>
              Explore Dictionary
            </button>
          }
        />
      </div>
    );
  }

  const activeDeck = cards.slice(0, Math.max(1, sessionCap));
  const card = activeDeck[index % activeDeck.length];
  const wordSx = stylex.props(styles.bigWord);
  const glossSx = stylex.props(styles.gloss);
  const handleRate = (rating: ReviewRating): void => {
    onRate(card.id, rating);
    setFlipped(false);
    setIndex((prev) => (prev + 1) % activeDeck.length);
  };

  return (
    <div {...stylex.props(styles.cardPane)}>
      <div {...stylex.props(styles.head)}>
        <span>
          Card {(index % activeDeck.length) + 1} of {activeDeck.length} - Ease {card.ease.toFixed(2)} - Interval{" "}
          {card.intervalDays}d
        </span>
        <div style={{ display: "flex", alignItems: "center", gap: "var(--sp-2)" }}>
          <NumericField
            value={sessionCap}
            onChange={(nextVal: number): void => setSessionCap(Math.max(1, Math.min(100, Math.round(nextVal))))}
            ariaLabel="Session card cap"
            id="review.session_cap"
            min={1}
            max={100}
            step={1}
          />
          <button id="review.speak_btn" type="button" onClick={(): void => onSpeak(card.spanish)}>
            Speak
          </button>
        </div>
      </div>

      <div
        id="review.card_face"
        role="button"
        tabIndex={0}
        className="as-flashcard"
        onClick={(): void => setFlipped((prev) => !prev)}
        onKeyDown={(ev: React.KeyboardEvent<HTMLDivElement>): void => {
          if (ev.key === "Enter" || ev.key === " ") {
            ev.preventDefault();
            setFlipped((prev) => !prev);
          }
        }}
      >
        <p
          style={wordSx.style}
          className={[wordSx.className, "ui-selectable-text"].filter(Boolean).join(" ")}
        >
          {card.article ? `${card.article} ` : ""}
          {card.spanish}
        </p>
        <span className="as-tag">{card.pos}</span>
        {flipped ? (
          <p
            style={glossSx.style}
            className={[glossSx.className, "ui-selectable-text"].filter(Boolean).join(" ")}
          >
            <strong>{card.english.join("; ")}</strong>
          </p>
        ) : (
          <span {...stylex.props(styles.mutedHint)}>Tap Flip or press Space to reveal translation</span>
        )}
      </div>

      <div {...stylex.props(styles.rateRow)}>
        <button id="review.flip_btn" type="button" onClick={(): void => setFlipped((prev) => !prev)}>
          {flipped ? "Hide Answer" : "Flip Card"}
        </button>
        <button id="review.rate_again" type="button" onClick={(): void => handleRate("again")}>
          Again (1d)
        </button>
        <button id="review.rate_hard" type="button" onClick={(): void => handleRate("hard")}>
          Hard
        </button>
        <button
          id="review.rate_good"
          type="button"
          className="ui-btn-primary"
          onClick={(): void => handleRate("good")}
        >
          Good
        </button>
        <button id="review.rate_easy" type="button" onClick={(): void => handleRate("easy")}>
          Easy
        </button>
      </div>
    </div>
  );
}

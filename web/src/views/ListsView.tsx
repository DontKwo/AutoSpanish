import React, { useMemo, useState } from "react";
import * as stylex from "@stylexjs/stylex";
import {
  ConfirmDialog,
  EmptyState,
  MaskRevealDialog,
  RubberBandScroll,
  StyledDropzone,
} from "@dontkwo/astryx-ui";
import { astryxTokens } from "@dontkwo/astryx-ui/tokens.stylex";
import type { StudyCard, WordList } from "../engine/types";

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
  itemRow: {
    display: "flex",
    flexWrap: "wrap",
    justifyContent: "space-between",
    alignItems: "center",
    gap: astryxTokens.sp2,
    padding: astryxTokens.padRow,
    borderWidth: astryxTokens.borderW,
    borderStyle: "solid",
    borderColor: astryxTokens.border,
    borderRadius: astryxTokens.radius,
  },
  inputGrow: {
    flex: astryxTokens.growInputFlex,
    minWidth: 0,
  },
  stackCol: {
    display: "flex",
    flexDirection: "column",
    gap: astryxTokens.sp2,
  },
  dialogCol: {
    display: "flex",
    flexDirection: "column",
    gap: astryxTokens.sp3,
  },
  dialogActions: {
    display: "flex",
    justifyContent: "flex-end",
    gap: astryxTokens.sp2,
  },
});

export interface ListsViewProps {
  lists: WordList[];
  cards: StudyCard[];
  activeListId: string;
  onSelectList: (listId: string) => void;
  onCreateList: (name: string) => void;
  onRestoreBackupFile: (file: File) => void;
  onExportFormat: (format: "csv" | "anki" | "pdf" | "docx") => void;
  onEditWord: (cardId: string, spanish: string, english: string[]) => void;
  onDeleteWord: (cardId: string) => void;
}

export function ListsView(props: ListsViewProps): React.ReactElement {
  const [newListName, setNewListName] = useState<string>("");
  const [filterText, setFilterText] = useState<string>("");
  const [restoreName, setRestoreName] = useState<string>("");
  const [editing, setEditing] = useState<StudyCard | null>(null);
  const [editSpanish, setEditSpanish] = useState<string>("");
  const [editEnglish, setEditEnglish] = useState<string>("");
  const [deleteTarget, setDeleteTarget] = useState<StudyCard | null>(null);

  const visibleCards = useMemo(() => {
    const queryLower = filterText.trim().toLowerCase();
    return props.cards.filter((card) => {
      if (props.activeListId !== "all" && card.listId !== props.activeListId) {
        return false;
      }
      if (!queryLower) return true;
      return (
        card.spanish.toLowerCase().includes(queryLower) ||
        card.english.some((meaning) => meaning.toLowerCase().includes(queryLower))
      );
    });
  }, [props.cards, props.activeListId, filterText]);

  const openEditor = (card: StudyCard): void => {
    setEditing(card);
    setEditSpanish(card.spanish);
    setEditEnglish(card.english.join("; "));
  };

  return (
    <div {...stylex.props(styles.pane)}>
      <div {...stylex.props(styles.row)}>
        <input
          id="lists.create_input"
          type="text"
          aria-label="New vocabulary list name"
          placeholder="New list name..."
          value={newListName}
          onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => setNewListName(ev.target.value)}
          {...stylex.props(styles.inputGrow)}
        />
        <button
          id="lists.create_btn"
          type="button"
          className="ui-btn-primary"
          onClick={(): void => {
            if (newListName.trim()) {
              props.onCreateList(newListName.trim());
              setNewListName("");
            }
          }}
        >
          Create List
        </button>
      </div>

      <div {...stylex.props(styles.row)}>
        <button
          id="lists.filter_all"
          type="button"
          className={props.activeListId === "all" ? "ui-btn-primary" : undefined}
          onClick={(): void => props.onSelectList("all")}
        >
          All ({props.cards.length})
        </button>
        {props.lists.map((lst) => (
          <button
            id={`lists.tab_${lst.id}`}
            data-testid="lists.tab_btn"
            key={lst.id}
            type="button"
            className={props.activeListId === lst.id ? "ui-btn-primary" : undefined}
            onClick={(): void => props.onSelectList(lst.id)}
          >
            {lst.name}
          </button>
        ))}
      </div>

      <div {...stylex.props(styles.row)}>
        <input
          id="lists.filter_input"
          type="text"
          aria-label="Filter vocabulary list"
          placeholder="Filter words..."
          value={filterText}
          onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => setFilterText(ev.target.value)}
          {...stylex.props(styles.inputGrow)}
        />
        <button id="lists.export_csv" type="button" onClick={(): void => props.onExportFormat("csv")}>
          Export CSV
        </button>
        <button id="lists.export_anki" type="button" onClick={(): void => props.onExportFormat("anki")}>
          Export Anki
        </button>
        <button id="lists.export_pdf" type="button" onClick={(): void => props.onExportFormat("pdf")}>
          Export PDF
        </button>
        <button id="lists.export_docx" type="button" onClick={(): void => props.onExportFormat("docx")}>
          Export DOCX
        </button>
        <StyledDropzone
          label="Restore Backup (.json)"
          accept=".json,application/json"
          inputId="lists.restore_input"
          fileName={restoreName || undefined}
          onSelectFile={(file: File): void => {
            setRestoreName(file.name);
            props.onRestoreBackupFile(file);
          }}
        />
      </div>

      <RubberBandScroll className="as-list-scroll">
        <div {...stylex.props(styles.stackCol)}>
          {visibleCards.length === 0 ? (
            <EmptyState
              title="No matching words in this list"
              hint="Adjust the filter or save new words from the Lookup tab."
            />
          ) : (
            visibleCards.map((card) => (
              <div key={card.id} {...stylex.props(styles.itemRow)}>
                <div className="ui-selectable-text">
                  <strong>{card.spanish}</strong> - {card.english.join("; ")}{" "}
                  <span className="as-tag">{card.pos}</span>
                </div>
                <div {...stylex.props(styles.row)}>
                  <button
                    id={`lists.edit_${card.id}`}
                    type="button"
                    data-testid="lists.edit_btn"
                    onClick={(): void => openEditor(card)}
                  >
                    Edit
                  </button>
                  <button
                    id={`lists.delete_${card.id}`}
                    type="button"
                    data-testid="lists.delete_btn"
                    onClick={(): void => setDeleteTarget(card)}
                  >
                    Delete
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      </RubberBandScroll>

      <MaskRevealDialog open={Boolean(editing)} title="Edit Vocabulary Word" onClose={(): void => setEditing(null)}>
        <div {...stylex.props(styles.dialogCol)}>
          <input
            id="edit_word.spanish_input"
            type="text"
            aria-label="Edit Spanish word"
            value={editSpanish}
            onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => setEditSpanish(ev.target.value)}
          />
          <input
            id="edit_word.english_input"
            type="text"
            aria-label="Edit English meanings"
            value={editEnglish}
            onChange={(ev: React.ChangeEvent<HTMLInputElement>): void => setEditEnglish(ev.target.value)}
          />
          <div {...stylex.props(styles.dialogActions)}>
            <button
              id="edit_word.save_btn"
              type="button"
              className="ui-btn-primary"
              onClick={(): void => {
                if (editing && editSpanish.trim()) {
                  props.onEditWord(
                    editing.id,
                    editSpanish.trim(),
                    editEnglish
                      .split(";")
                      .map((part) => part.trim())
                      .filter(Boolean),
                  );
                  setEditing(null);
                }
              }}
            >
              Save Changes
            </button>
          </div>
        </div>
      </MaskRevealDialog>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Word"
        message={
          deleteTarget
            ? `Remove "${deleteTarget.spanish}" (${deleteTarget.english.join("; ")}) from your study deck?`
            : ""
        }
        confirmLabel="Delete"
        onCancel={(): void => setDeleteTarget(null)}
        onConfirm={(): void => {
          if (deleteTarget) {
            props.onDeleteWord(deleteTarget.id);
            setDeleteTarget(null);
          }
        }}
      />
    </div>
  );
}

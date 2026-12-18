package com.autospanish.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MoreVert
import com.autospanish.app.audio.rememberSpanishSpeaker
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.autospanish.app.R
import com.autospanish.app.ui.theme.ConfirmPulseBox
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import com.autospanish.app.grammar.GenderHeuristic

enum class WordInfoKind { PLURAL, CONJUGATIONS, SYNONYMS, REGIONAL, PREPOSITION, EXAMPLE }

@Composable
fun WordCard(
    word: WordEntity,
    onAddToList: () -> Unit,
    onRemoveFromHere: (() -> Unit)?,
    onDeleteGlobally: () -> Unit,
    onEdit: (WordEntity) -> Unit,
    modifier: Modifier = Modifier,
    spanishFirst: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
) {
    var menuExpanded by remember(word.id) { mutableStateOf(false) }
    var expandedInfo by remember(word.id) { mutableStateOf<WordInfoKind?>(null) }
    var showEditDialog by remember(word.id) { mutableStateOf(false) }
    val speak = rememberSpanishSpeaker()

    Card(
        modifier = if (selectionMode) modifier.fillMaxWidth().clickable { onToggleSelect() } else modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Sizes.cardRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = Dim.d2),
    ) {
        Column(modifier = Modifier.padding(Dim.d14)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (selectionMode) {
                    Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
                } else {
                    PosBadge(word.partOfSpeech)
                }
                androidx.compose.foundation.layout.Spacer(Modifier.width(Dim.d8))
                Column(Modifier.weight(1f)) {
                    val primary = if (spanishFirst) spanishHeadline(word) else word.englishMeanings.joinToString("; ")
                    val secondary = if (spanishFirst) word.englishMeanings.joinToString("; ") else spanishHeadline(word)
                    Text(
                        text = primary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!selectionMode) {
                    val primarySpanish = word.spanish.firstOrNull().orEmpty()
                    if (primarySpanish.isNotEmpty()) {
                        IconButton(onClick = { speak(primarySpanish) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.word_speak))
                        }
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more_options))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        infoMenuItems(word) { kind -> expandedInfo = kind; menuExpanded = false }
                        DropdownMenuItem(text = { Text(stringResource(R.string.add_word_pick_list)) }, onClick = { onAddToList(); menuExpanded = false })
                        if (onRemoveFromHere != null) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.list_remove_from_here)) }, onClick = { onRemoveFromHere(); menuExpanded = false })
                        }
                        DropdownMenuItem(text = { Text(stringResource(R.string.action_edit)) }, onClick = { showEditDialog = true; menuExpanded = false })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            onClick = { onDeleteGlobally(); menuExpanded = false },
                        )
                    }
                }
            }

            WordFlagsAndInfoPanel(word, expandedInfo, onDismissInfo = { expandedInfo = null })
        }
    }

    var pulseConfirm by remember(word.id) { mutableStateOf(false) }

    if (showEditDialog) {
        ConfirmPulseBox(pulseConfirm = pulseConfirm, onResetPulse = { pulseConfirm = false }) {
            EditWordDialog(
                word = word,
                onDismiss = { showEditDialog = false },
                onSave = { spanishForms, englishMeanings ->
                    pulseConfirm = true
                    onEdit(word.copy(spanish = spanishForms, englishMeanings = englishMeanings))
                    showEditDialog = false
                },
            )
        }
    }
}

/** Shared "show plural / conjugations / synonyms / ..." menu items, reused by [WordCard] and [WordDetailMenu]. */
@Composable
internal fun infoMenuItems(word: WordEntity, onPick: (WordInfoKind) -> Unit) {
    if (word.plural != null) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_plural)) }, onClick = { onPick(WordInfoKind.PLURAL) })
    }
    if (word.conjugations.isNotEmpty()) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_conjugations)) }, onClick = { onPick(WordInfoKind.CONJUGATIONS) })
    }
    if (word.synonyms.isNotEmpty()) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_synonyms)) }, onClick = { onPick(WordInfoKind.SYNONYMS) })
    }
    if (word.regionalNote != null) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_regional)) }, onClick = { onPick(WordInfoKind.REGIONAL) })
    }
    if (word.prepositionPairing != null) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_preposition)) }, onClick = { onPick(WordInfoKind.PREPOSITION) })
    }
    if (word.exampleSentences.isNotEmpty()) {
        DropdownMenuItem(text = { Text(stringResource(R.string.word_show_example)) }, onClick = { onPick(WordInfoKind.EXAMPLE) })
    }
}

/** Auto-flags row (irregularity, reflexive, ser/estar, false friend, counterpart) plus the expanded info panel. */
@Composable
internal fun WordFlagsAndInfoPanel(word: WordEntity, expandedInfo: WordInfoKind?, onDismissInfo: () -> Unit) {
    val autoFlags = buildAutoFlags(word)
    if (autoFlags.isNotEmpty() || word.timesTried > 0 || word.isDueForReview || word.isLeech) {
        Row(
            modifier = Modifier.padding(top = Dim.d8),
            horizontalArrangement = Arrangement.spacedBy(Dim.d6),
        ) {
            if (word.timesTried > 0) MasteryChip(word.masteryPercent)
            if (word.isDueForReview) FlagChip(stringResource(R.string.word_flag_review_due), false)
            if (word.isLeech) FlagChip(stringResource(R.string.word_flag_needs_practice), true)
            autoFlags.forEach { flag -> FlagChip(flag.first, flag.second) }
        }
    }

    expandedInfo?.let { kind ->
        Column(
            modifier = Modifier
                .padding(top = Dim.d10)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                .padding(Dim.d10)
                .clickable { onDismissInfo() },
        ) {
            Text(text = infoText(word, kind), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun spanishHeadline(word: WordEntity): String {
    val prefix = if (word.article != null) "${word.article} " else ""
    return "$prefix${word.spanish.joinToString(", ")}"
}

@Composable
internal fun PosBadge(pos: PartOfSpeech) {
    val label = stringResource(
        when (pos) {
            PartOfSpeech.NOUN -> R.string.pos_noun
            PartOfSpeech.VERB -> R.string.pos_verb
            PartOfSpeech.ADJECTIVE -> R.string.pos_adjective
            PartOfSpeech.ADVERB -> R.string.pos_adverb
            PartOfSpeech.OTHER -> R.string.pos_other
        },
    )
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .wrapContentWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Dim.d6, vertical = Dim.d3),
    )
}

@Composable
private fun MasteryChip(percent: Int) {
    val (bgColor, fgColor) = when {
        percent >= 80 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        percent >= 50 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        text = stringResource(R.string.word_mastery_percent, percent),
        style = MaterialTheme.typography.labelMedium,
        color = fgColor,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(bgColor, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Dim.d6, vertical = Dim.d3),
    )
}

@Composable
private fun FlagChip(text: String, warning: Boolean) {
    val (bgColor, fgColor) = if (warning) {
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = fgColor,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(bgColor, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = Dim.d6, vertical = Dim.d3),
    )
}

@Composable
private fun buildAutoFlags(word: WordEntity): List<Pair<String, Boolean>> {
    val flags = mutableListOf<Pair<String, Boolean>>()
    if (word.irregularityType != null) flags.add(stringResource(R.string.word_flag_irregular, word.irregularityType) to false)
    if (word.isReflexive) flags.add(stringResource(R.string.word_flag_reflexive) to false)
    if (word.serEstarHint != null) flags.add(word.serEstarHint to false)
    if (word.falseFriendWarning != null) flags.add(stringResource(R.string.word_flag_false_friend) to true)
    if (word.counterpartForm != null) flags.add(stringResource(R.string.word_flag_also, word.counterpartForm) to false)
    return flags
}

@Composable
private fun infoText(word: WordEntity, kind: WordInfoKind): String = when (kind) {
    WordInfoKind.PLURAL -> {
        val pluralArticle = word.article?.let { GenderHeuristic.toPlural(it) }
        val formatted = if (pluralArticle != null) "$pluralArticle ${word.plural}" else word.plural.orEmpty()
        stringResource(R.string.word_plural_prefix, formatted)
    }
    WordInfoKind.CONJUGATIONS -> word.conjugations.entries.joinToString("\n\n") { (tense, forms) ->
        "${tense.replaceFirstChar { it.uppercase() }}: ${forms.joinToString(", ")}"
    }
    WordInfoKind.SYNONYMS -> stringResource(R.string.word_synonyms_prefix, word.synonyms.joinToString(", "))
    WordInfoKind.REGIONAL -> word.regionalNote ?: ""
    WordInfoKind.PREPOSITION -> word.prepositionPairing ?: ""
    WordInfoKind.EXAMPLE -> word.exampleSentences.joinToString("\n")
}

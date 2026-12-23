use std::cmp::Ordering;
use std::collections::{BTreeMap, HashSet};

use crate::normalize::gloss_variants;
use crate::types::{DictionaryEntry, SenseResolution};

fn find_root(parent: &mut [usize], mut node: usize) -> usize {
    while parent[node] != node {
        parent[node] = parent[parent[node]];
        node = parent[node];
    }
    node
}

fn union_roots(parent: &mut [usize], left: usize, right: usize) {
    let root_left = find_root(parent, left);
    let root_right = find_root(parent, right);
    if root_left != root_right {
        parent[root_left] = root_right;
    }
}

fn is_synonym_of(entry: &DictionaryEntry, other: &DictionaryEntry) -> bool {
    entry.synonyms.as_ref().is_some_and(|syns| {
        syns.iter().any(|syn| syn.eq_ignore_ascii_case(&other.spanish) || syn.to_lowercase() == other.spanish.to_lowercase())
    })
}

fn best_of<'a>(
    cluster: &[&'a DictionaryEntry],
    raw_lower: &str,
    common_words: &HashSet<&str>,
) -> Option<&'a DictionaryEntry> {
    let mut ranked = cluster.to_vec();
    ranked.sort_by(|left, right| compare_candidates(left, right, cluster, raw_lower, common_words));
    ranked.into_iter().next()
}

fn compare_candidates(
    left: &DictionaryEntry,
    right: &DictionaryEntry,
    cluster: &[&DictionaryEntry],
    raw_lower: &str,
    common_words: &HashSet<&str>,
) -> Ordering {
    let bool_desc = |lhs: bool, rhs: bool| rhs.cmp(&lhs);

    bool_desc(
        common_words.contains(left.spanish.to_lowercase().as_str()),
        common_words.contains(right.spanish.to_lowercase().as_str()),
    )
    .then_with(|| {
        let left_first = left.english.first().is_some_and(|gloss| gloss_variants(gloss).iter().any(|val| val == raw_lower));
        let right_first = right.english.first().is_some_and(|gloss| gloss_variants(gloss).iter().any(|val| val == raw_lower));
        bool_desc(left_first, right_first)
    })
    .then_with(|| {
        let left_any = left.english.iter().any(|gloss| gloss_variants(gloss).iter().any(|val| val == raw_lower));
        let right_any = right.english.iter().any(|gloss| gloss_variants(gloss).iter().any(|val| val == raw_lower));
        bool_desc(left_any, right_any)
    })
    .then_with(|| {
        let left_inbound = cluster.iter().any(|other| !std::ptr::eq(*other, left) && is_synonym_of(other, left));
        let right_inbound = cluster.iter().any(|other| !std::ptr::eq(*other, right) && is_synonym_of(other, right));
        bool_desc(left_inbound, right_inbound)
    })
    .then_with(|| {
        let left_outbound = cluster.iter().any(|other| !std::ptr::eq(*other, left) && is_synonym_of(left, other));
        let right_outbound = cluster.iter().any(|other| !std::ptr::eq(*other, right) && is_synonym_of(right, other));
        left_outbound.cmp(&right_outbound)
    })
    .then_with(|| {
        let left_ex = left.example_sentences.as_ref().is_some_and(|vals| !vals.is_empty());
        let right_ex = right.example_sentences.as_ref().is_some_and(|vals| !vals.is_empty());
        bool_desc(left_ex, right_ex)
    })
    .then_with(|| {
        let left_syn = left.synonyms.as_ref().is_some_and(|vals| !vals.is_empty());
        let right_syn = right.synonyms.as_ref().is_some_and(|vals| !vals.is_empty());
        bool_desc(left_syn, right_syn)
    })
}

/// Picks the best Spanish dictionary entry matching an English query and folds alternate senses into synonyms.
pub fn resolve_sense(
    raw: &str,
    candidates: &[DictionaryEntry],
    common_words: &HashSet<&str>,
) -> Option<SenseResolution> {
    if candidates.is_empty() {
        return None;
    }
    let raw_lower = raw.trim().to_lowercase();
    let exact: Vec<&DictionaryEntry> = candidates
        .iter()
        .filter(|entry| {
            entry
                .english
                .iter()
                .any(|gloss| gloss_variants(gloss).iter().any(|val| val == &raw_lower))
        })
        .collect();
    let pool: Vec<&DictionaryEntry> = if exact.is_empty() {
        candidates.iter().collect()
    } else {
        exact
    };

    let mut parent: Vec<usize> = (0..pool.len()).collect();
    for outer in 0..pool.len() {
        for inner in (outer + 1)..pool.len() {
            if is_synonym_of(pool[outer], pool[inner]) || is_synonym_of(pool[inner], pool[outer]) {
                union_roots(&mut parent, outer, inner);
            }
        }
    }

    let mut clusters: BTreeMap<usize, Vec<&DictionaryEntry>> = BTreeMap::new();
    for idx in 0..pool.len() {
        let root = find_root(&mut parent, idx);
        clusters.entry(root).or_default().push(pool[idx]);
    }

    let cluster_reps: Vec<&DictionaryEntry> = clusters
        .values()
        .filter_map(|group| best_of(group, &raw_lower, common_words))
        .collect();
    let chosen = best_of(&cluster_reps, &raw_lower, common_words)?;

    let mut extra_synonyms = Vec::new();
    for rep in cluster_reps {
        if !std::ptr::eq(rep, chosen) && !extra_synonyms.contains(&rep.spanish) {
            extra_synonyms.push(rep.spanish.clone());
        }
    }

    Some(SenseResolution {
        entry: chosen.clone(),
        extra_synonyms,
    })
}

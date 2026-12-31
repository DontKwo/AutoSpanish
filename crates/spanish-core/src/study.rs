use std::collections::HashSet;

use crate::normalize::strip_accents;
use crate::types::{ReviewRating, SrsState, SrsUpdate};

const ONE_DAY_MS: i64 = 86_400_000;
const MAX_INTERVAL_DAYS: i32 = 365;
const MAX_EASE: f32 = 3.0;
const MIN_EASE: f32 = 1.3;
const LEECH_THRESHOLD: i32 = 3;

const LEAD_INS: &[&str] = &[
    "to ", "the ", "a ", "an ", "el ", "la ", "los ", "las ", "un ", "una ",
];

/// Applies one SM-2 spaced-repetition rating transition and updates review statistics.
pub fn apply_review(state: &SrsState, rating: ReviewRating, now_ms: i64) -> SrsUpdate {
    let quality = rating.quality();
    let was_lapse = quality < 3;

    let new_repetitions = if was_lapse { 0 } else { state.repetitions + 1 };
    let new_lapse_count = if was_lapse && state.repetitions > 0 {
        state.lapse_count + 1
    } else {
        state.lapse_count
    };

    let new_interval_days = if was_lapse || new_repetitions == 1 {
        1
    } else if new_repetitions == 2 {
        match rating {
            ReviewRating::Hard => 2,
            ReviewRating::Good => 4,
            ReviewRating::Easy => 6,
            ReviewRating::Again => 1,
        }
    } else {
        let factor = match rating {
            ReviewRating::Hard => 1.2_f32,
            ReviewRating::Good => state.ease_factor,
            ReviewRating::Easy => state.ease_factor * 1.3_f32,
            ReviewRating::Again => state.ease_factor,
        };
        let calculated = ((state.interval_days as f32) * factor) as i32;
        calculated.max(state.interval_days + 1).min(MAX_INTERVAL_DAYS)
    };

    let diff = (5 - quality) as f32;
    let delta = 0.1_f32 - diff * (0.08_f32 + diff * 0.02_f32);
    let new_ease = (state.ease_factor + delta).clamp(MIN_EASE, MAX_EASE);
    let new_next_review = now_ms.saturating_add(i64::from(new_interval_days) * ONE_DAY_MS);

    SrsUpdate {
        times_tried: state.times_tried + 1,
        times_correct: state.times_correct + i32::from(!was_lapse),
        next_review_date: new_next_review,
        interval_days: new_interval_days,
        ease_factor: new_ease,
        repetitions: new_repetitions,
        lapse_count: new_lapse_count,
        last_reviewed_date: now_ms,
        is_leech: new_lapse_count >= LEECH_THRESHOLD,
    }
}

fn strip_parentheticals(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    let mut depth = 0_usize;
    for ch in text.chars() {
        match ch {
            '(' => {
                depth += 1;
                out.push(' ');
            }
            ')' if depth > 0 => {
                depth -= 1;
                out.push(' ');
            }
            _ if depth == 0 => out.push(ch),
            _ => {}
        }
    }
    out
}

/// Normalizes typed or target answers by folding accents, dropping parentheticals and articles.
pub fn normalize_answer(text: &str) -> String {
    let lower = strip_accents(&text.to_lowercase());
    let without_parens = strip_parentheticals(&lower);
    let cleaned: String = without_parens
        .chars()
        .map(|ch| {
            if ch.is_alphanumeric() || ch == ' ' {
                ch
            } else {
                ' '
            }
        })
        .collect();
    let collapsed = cleaned.split_whitespace().collect::<Vec<_>>().join(" ");
    for prefix in LEAD_INS {
        if let Some(rest) = collapsed.strip_prefix(prefix) {
            if !rest.is_empty() {
                return rest.to_string();
            }
        }
    }
    collapsed
}

/// Checks whether a typed response satisfies accepted answer meanings.
pub fn is_answer_correct(given: &str, accepted: &[String]) -> bool {
    let candidates: Vec<String> = given
        .split([',', ';'])
        .map(normalize_answer)
        .filter(|item| !item.is_empty())
        .collect();
    if candidates.is_empty() {
        return false;
    }

    let targets: HashSet<String> = accepted
        .iter()
        .flat_map(|item| item.split(';'))
        .map(normalize_answer)
        .filter(|item| !item.is_empty())
        .collect();

    candidates.iter().all(|cand| targets.contains(cand))
}

use unicode_normalization::{char::is_combining_mark, UnicodeNormalization};

/// Strips Unicode combining diacritical marks (e.g. acute accents, diaeresis, and tilde).
pub fn strip_accents(text: &str) -> String {
    text.nfd().filter(|ch| !is_combining_mark(*ch)).collect()
}

/// Folds accents, lowercases, and trims whitespace for dictionary shard keys.
pub fn normalize_key(text: &str) -> String {
    strip_accents(text).to_lowercase().trim().to_string()
}

/// Deterministic FNV-1a bucket index across 128 web dictionary shards.
pub fn shard_id_for_token(token: &str) -> String {
    let norm = normalize_key(token);
    let mut acc: u32 = 0x811C_9DC5;
    for byte in norm.as_bytes() {
        acc = (acc ^ u32::from(*byte)).wrapping_mul(0x0100_0193);
    }
    format!("{:02x}", acc % 128)
}

/// Strips a leading case-insensitive "to " infinitive marker from an English gloss.
pub fn strip_to_prefix(gloss: &str) -> &str {
    let trimmed = gloss.trim();
    if trimmed.len() >= 3 && trimmed.as_bytes()[..3].eq_ignore_ascii_case(b"to ") {
        &trimmed[3..]
    } else {
        trimmed
    }
}

fn strip_trailing_punctuation(gloss: &str) -> &str {
    gloss.trim().trim_end_matches(['?', '!', '.']).trim()
}

/// Strips a Spanish reflexive infinitive suffix when the base ends in -ar/-er/-ir.
pub fn strip_reflexive_suffix(word: &str) -> Option<&str> {
    if word.chars().count() <= 4 || !word.ends_with("se") {
        return None;
    }
    let base = &word[..word.len() - 2];
    if base.ends_with("ar") || base.ends_with("er") || base.ends_with("ir") {
        Some(base)
    } else {
        None
    }
}

/// Expands a dictionary gloss into deduplicated lowercase variants for English matching.
pub fn gloss_variants(gloss: &str) -> Vec<String> {
    let trimmed = gloss.trim();
    let mut parts: Vec<&str> = Vec::new();
    for seg in trimmed.split(" / ") {
        for sub in seg.split(" or ") {
            let clean = sub.trim();
            if !clean.is_empty() {
                parts.push(clean);
            }
        }
    }

    let mut out: Vec<String> = Vec::new();
    let mut push_unique = |val: &str| {
        let lower = val.to_lowercase();
        if !lower.is_empty() && !out.contains(&lower) {
            out.push(lower);
        }
    };

    for item in std::iter::once(trimmed).chain(parts.into_iter()) {
        push_unique(item);
        push_unique(strip_to_prefix(item));
        push_unique(strip_trailing_punctuation(item));
    }
    out
}

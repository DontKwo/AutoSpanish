use std::collections::BTreeMap;
use std::io::{Read, Write};

use flate2::read::ZlibDecoder;
use flate2::write::ZlibEncoder;
use flate2::Compression;
use serde::{Deserialize, Serialize};

use crate::types::DictionaryEntry;

pub const PACK_MAGIC: &[u8; 4] = b"ASPK";
const PACK_VERSION: u16 = 1;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CompactEntryRecord {
    #[serde(rename = "s")]
    pub spanish: String,
    #[serde(rename = "p")]
    pub pos: String,
    #[serde(rename = "e")]
    pub english: Vec<String>,
    #[serde(rename = "pr", default, skip_serializing_if = "is_false")]
    pub profession: bool,
    #[serde(rename = "ff", default, skip_serializing_if = "Option::is_none")]
    pub feminine_form: Option<String>,
    #[serde(rename = "mf", default, skip_serializing_if = "Option::is_none")]
    pub masculine_form: Option<String>,
    #[serde(rename = "iv", default, skip_serializing_if = "is_false")]
    pub invariable: bool,
    #[serde(rename = "g", default, skip_serializing_if = "Option::is_none")]
    pub gender: Option<String>,
    #[serde(rename = "pl", default, skip_serializing_if = "Option::is_none")]
    pub plural_form: Option<String>,
    #[serde(rename = "c", default, skip_serializing_if = "Option::is_none")]
    pub conjugation_table: Option<BTreeMap<String, Vec<String>>>,
    #[serde(rename = "ex", default, skip_serializing_if = "Option::is_none")]
    pub example_sentences: Option<Vec<String>>,
    #[serde(rename = "sy", default, skip_serializing_if = "Option::is_none")]
    pub synonyms: Option<Vec<String>>,
    #[serde(rename = "an", default, skip_serializing_if = "Option::is_none")]
    pub antonyms: Option<Vec<String>>,
}

fn is_false(flag: &bool) -> bool {
    !*flag
}

impl From<&DictionaryEntry> for CompactEntryRecord {
    fn from(src: &DictionaryEntry) -> Self {
        Self {
            spanish: src.spanish.clone(),
            pos: src.pos.clone(),
            english: src.english.clone(),
            profession: src.profession,
            feminine_form: src.feminine_form.clone(),
            masculine_form: src.masculine_form.clone(),
            invariable: src.invariable,
            gender: src.gender.clone(),
            plural_form: src.plural_form.clone(),
            conjugation_table: src.conjugation_table.clone(),
            example_sentences: src.example_sentences.clone(),
            synonyms: src.synonyms.clone(),
            antonyms: src.antonyms.clone(),
        }
    }
}

impl From<CompactEntryRecord> for DictionaryEntry {
    fn from(src: CompactEntryRecord) -> Self {
        Self {
            spanish: src.spanish,
            english: src.english,
            pos: src.pos,
            profession: src.profession,
            feminine_form: src.feminine_form,
            masculine_form: src.masculine_form,
            invariable: src.invariable,
            gender: src.gender,
            plural_form: src.plural_form,
            conjugation_table: src.conjugation_table,
            example_sentences: src.example_sentences,
            synonyms: src.synonyms,
            antonyms: src.antonyms,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DictionaryPack {
    pub entries: Vec<CompactEntryRecord>,
    pub inflections: Vec<(String, u32)>,
    pub english: Vec<(String, u32)>,
}

impl DictionaryPack {
    /// Serializes and zlib-compresses the dictionary pack into `ASPK` container bytes.
    pub fn to_bytes(&self) -> Result<Vec<u8>, String> {
        let json_bytes = serde_json::to_vec(self).map_err(|err| err.to_string())?;
        let mut encoder = ZlibEncoder::new(Vec::new(), Compression::best());
        encoder.write_all(&json_bytes).map_err(|err| err.to_string())?;
        let compressed = encoder.finish().map_err(|err| err.to_string())?;

        let mut out = Vec::with_capacity(6 + compressed.len());
        out.extend_from_slice(PACK_MAGIC);
        out.extend_from_slice(&PACK_VERSION.to_le_bytes());
        out.extend_from_slice(&compressed);
        Ok(out)
    }

    /// Parses an `ASPK` container byte slice into an indexed dictionary pack.
    pub fn from_bytes(bytes: &[u8]) -> Result<Self, String> {
        if bytes.len() < 6 || &bytes[..4] != PACK_MAGIC {
            return Err("Invalid AutoSpanish dictionary pack header".to_string());
        }
        let version = u16::from_le_bytes([bytes[4], bytes[5]]);
        if version != PACK_VERSION {
            return Err(format!("Unsupported dictionary pack version {version}"));
        }
        let mut decoder = ZlibDecoder::new(&bytes[6..]);
        let mut json_bytes = Vec::new();
        decoder
            .read_to_end(&mut json_bytes)
            .map_err(|err| err.to_string())?;
        serde_json::from_slice(&json_bytes).map_err(|err| err.to_string())
    }
}

use std::io::{Cursor, Write};

use zip::write::SimpleFileOptions;
use zip::CompressionMethod;
use zip::ZipWriter;

use crate::types::WordExportRow;

const UTF8_BOM: &str = "\u{FEFF}";
const FORMULA_STARTS: &[char] = &['=', '+', '-', '@'];
const PAGE_WIDTH: f32 = 595.0;
const PAGE_HEIGHT: f32 = 842.0;
const MARGIN: f32 = 40.0;
const LINE_HEIGHT: f32 = 20.0;

#[derive(Debug, Clone, PartialEq)]
pub struct PdfDrawLine {
    pub page_number: usize,
    pub text: String,
    pub y: f32,
    pub is_title: bool,
}

fn escape_csv_cell(value: &str) -> String {
    let guarded = if value.chars().next().is_some_and(|ch| FORMULA_STARTS.contains(&ch)) {
        format!("'{value}")
    } else {
        value.to_string()
    };
    let needs_quotes = guarded.chars().any(|ch| ch == ',' || ch == '"' || ch == '\n' || ch == '\r');
    let escaped = guarded.replace('"', "\"\"");
    if needs_quotes {
        format!("\"{escaped}\"")
    } else {
        escaped
    }
}

fn unguard_formula(value: &str) -> String {
    let mut chars = value.chars();
    if let (Some('\''), Some(second)) = (chars.next(), chars.next()) {
        if FORMULA_STARTS.contains(&second) {
            return value[1..].to_string();
        }
    }
    value.to_string()
}

fn parse_csv_line(line: &str) -> Vec<String> {
    if line.contains('\t') && !line.starts_with('"') {
        return line.split('\t').map(ToString::to_string).collect();
    }
    let mut fields = Vec::new();
    let mut current = String::new();
    let mut in_quotes = false;
    let chars: Vec<char> = line.chars().collect();
    let mut idx = 0;
    while idx < chars.len() {
        let ch = chars[idx];
        if in_quotes {
            if ch == '"' && idx + 1 < chars.len() && chars[idx + 1] == '"' {
                current.push('"');
                idx += 2;
                continue;
            }
            if ch == '"' {
                in_quotes = false;
            } else {
                current.push(ch);
            }
        } else {
            match ch {
                '"' => in_quotes = true,
                ',' => {
                    fields.push(std::mem::take(&mut current));
                }
                _ => current.push(ch),
            }
        }
        idx += 1;
    }
    fields.push(current);
    fields
}

/// Exports words as UTF-8 BOM CSV with formula-injection guards matching Android `CsvExporter`.
pub fn export_csv(words: &[WordExportRow]) -> Vec<u8> {
    let mut out = String::from(UTF8_BOM);
    out.push_str("Spanish,English\r\n");
    for word in words {
        let spanish = escape_csv_cell(&word.spanish.join(", "));
        let english = escape_csv_cell(&word.english_meanings.join("; "));
        out.push_str(&spanish);
        out.push(',');
        out.push_str(&english);
        out.push_str("\r\n");
    }
    out.into_bytes()
}

/// Parses CSV or TSV two-column vocabulary rows with BOM removal, formula unguard, and header skip.
pub fn parse_csv_rows(raw_bytes: &[u8]) -> Vec<(String, String)> {
    let text = String::from_utf8_lossy(raw_bytes);
    let cleaned = text.trim_start_matches('\u{FEFF}');
    let normalized = cleaned.replace("\r\n", "\n").replace('\r', "\n");
    let mut rows = Vec::new();
    for (idx, line) in normalized.split('\n').enumerate() {
        if line.trim().is_empty() {
            continue;
        }
        let cols = parse_csv_line(line);
        let col1 = unguard_formula(cols.first().map(|s| s.trim()).unwrap_or_default());
        let col2 = unguard_formula(cols.get(1).map(|s| s.trim()).unwrap_or_default());
        if idx == 0
            && col1.eq_ignore_ascii_case("spanish")
            && (col2.is_empty() || col2.eq_ignore_ascii_case("english"))
        {
            continue;
        }
        if !col1.is_empty() || !col2.is_empty() {
            rows.push((col1, col2));
        }
    }
    rows
}

/// Exports words as Quizlet / Anki tab-separated lines.
pub fn export_quizlet_tsv(words: &[WordExportRow]) -> Vec<u8> {
    let mut out = String::new();
    for word in words {
        let term = word.spanish.join(", ").replace('\t', " ");
        let def = word.english_meanings.join("; ").replace('\t', " ");
        out.push_str(&term);
        out.push('\t');
        out.push_str(&def);
        out.push('\n');
    }
    out.into_bytes()
}

fn escape_xml(text: &str) -> String {
    text.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
        .replace('\'', "&apos;")
}

fn docx_paragraph(text: &str, bold: bool) -> String {
    let props = if bold { "<w:rPr><w:b/></w:rPr>" } else { "" };
    format!(
        "<w:p><w:r>{props}<w:t xml:space=\"preserve\">{}</w:t></w:r></w:p>",
        escape_xml(text)
    )
}

/// Generates a genuine OOXML `.docx` ZIP archive containing title and word definitions.
pub fn export_docx(title: &str, words: &[WordExportRow]) -> Result<Vec<u8>, String> {
    let content_types = r#"<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"#;

    let rels = r#"<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"#;

    let mut doc = String::from(
        r#"<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>"#,
    );
    doc.push_str(&docx_paragraph(title, true));
    for word in words {
        let line = format!("{}: {}", word.spanish.join(", "), word.english_meanings.join("; "));
        doc.push_str(&docx_paragraph(&line, false));
    }
    doc.push_str("</w:body></w:document>");

    let cursor = Cursor::new(Vec::new());
    let mut zip = ZipWriter::new(cursor);
    let opts = SimpleFileOptions::default().compression_method(CompressionMethod::Deflated);

    for (name, body) in [
        ("[Content_Types].xml", content_types),
        ("_rels/.rels", rels),
        ("word/document.xml", doc.as_str()),
    ] {
        zip.start_file(name, opts).map_err(|e| e.to_string())?;
        zip.write_all(body.as_bytes()).map_err(|e| e.to_string())?;
    }
    let inner = zip.finish().map_err(|e| e.to_string())?;
    Ok(inner.into_inner())
}

/// Wraps a single paragraph line against an abstract width measurement function.
pub fn wrap_pdf_line<F>(text: &str, max_width_px: f32, measure: &F) -> Vec<String>
where
    F: Fn(&str) -> f32,
{
    let cleaned = text.trim();
    if cleaned.is_empty() {
        return Vec::new();
    }
    if measure(cleaned) <= max_width_px {
        return vec![cleaned.to_string()];
    }

    let mut result = Vec::new();
    let mut current = String::new();
    for word in cleaned.split_whitespace() {
        let candidate = if current.is_empty() {
            word.to_string()
        } else {
            format!("{current} {word}")
        };
        if measure(&candidate) <= max_width_px {
            current = candidate;
            continue;
        }
        if !current.is_empty() {
            result.push(std::mem::take(&mut current));
        }
        if measure(word) <= max_width_px {
            current.push_str(word);
        } else {
            for ch in word.chars() {
                let mut next = current.clone();
                next.push(ch);
                if !current.is_empty() && measure(&next) > max_width_px {
                    result.push(std::mem::take(&mut current));
                }
                current.push(ch);
            }
        }
    }
    if !current.is_empty() {
        result.push(current);
    }
    result
}

/// Computes paginated A4 draw coordinates matching Android `PdfExporter`.
pub fn layout_pdf_lines<FT, FB>(
    title: &str,
    words: &[WordExportRow],
    measure_title: FT,
    measure_body: FB,
) -> Vec<PdfDrawLine>
where
    FT: Fn(&str) -> f32,
    FB: Fn(&str) -> f32,
{
    let max_text_width = PAGE_WIDTH - 2.0 * MARGIN;
    let mut out = Vec::new();
    let mut page_number = 1;
    let mut y = MARGIN + 20.0;

    for title_line in wrap_pdf_line(title, max_text_width, &measure_title) {
        out.push(PdfDrawLine {
            page_number,
            text: title_line,
            y,
            is_title: true,
        });
        y += LINE_HEIGHT * 1.3;
    }
    y += LINE_HEIGHT * 0.4;

    for word in words {
        let raw_line = format!("{}: {}", word.spanish.join(", "), word.english_meanings.join("; "));
        for seg in wrap_pdf_line(&raw_line, max_text_width, &measure_body) {
            if y > PAGE_HEIGHT - MARGIN {
                page_number += 1;
                y = MARGIN;
            }
            out.push(PdfDrawLine {
                page_number,
                text: seg,
                y,
                is_title: false,
            });
            y += LINE_HEIGHT;
        }
    }
    out
}

fn pdf_winansi_bytes(text: &str) -> String {
    let mut out = String::new();
    for ch in text.chars() {
        let code = ch as u32;
        if matches!(ch, '(' | ')' | '\\') {
            out.push('\\');
            out.push(ch);
        } else if (0x20..=0x7E).contains(&code) {
            out.push(ch);
        } else if (0xA0..=0xFF).contains(&code) {
            out.push_str(&format!("\\{:03o}", code));
        } else {
            out.push('?');
        }
    }
    out
}

/// Renders a standalone multi-page A4 PDF 1.4 byte stream using standard Helvetica + WinAnsiEncoding.
pub fn export_pdf_bytes(title: &str, words: &[WordExportRow]) -> Vec<u8> {
    let lines = layout_pdf_lines(
        title,
        words,
        |title_str| (title_str.chars().count() as f32) * 10.0,
        |body_str| (body_str.chars().count() as f32) * 7.0,
    );

    let max_page = lines.iter().map(|line| line.page_number).max().unwrap_or(1);
    let mut page_streams: Vec<String> = vec![String::new(); max_page];
    for item in lines {
        let stream = &mut page_streams[item.page_number - 1];
        let font = if item.is_title { "F2 18" } else { "F1 13" };
        let pdf_y = PAGE_HEIGHT - item.y;
        let escaped = pdf_winansi_bytes(&item.text);
        stream.push_str(&format!(
            "BT /{font} Tf {MARGIN:.1} {pdf_y:.1} Td ({escaped}) Tj ET\n"
        ));
    }

    let mut pdf = Vec::new();
    pdf.extend_from_slice(b"%PDF-1.4\n%\xE2\xE3\xCF\xD3\n");
    let mut offsets: Vec<usize> = vec![0];

    let mut push_obj = |body: &[u8]| {
        let id = offsets.len();
        offsets.push(pdf.len());
        pdf.extend_from_slice(format!("{id} 0 obj\n").as_bytes());
        pdf.extend_from_slice(body);
        pdf.extend_from_slice(b"\nendobj\n");
        id
    };

    let font_regular_id = 3 + max_page * 2;
    let font_bold_id = font_regular_id + 1;
    let kid_refs: Vec<String> = (0..max_page).map(|page_idx| format!("{} 0 R", 3 + page_idx * 2)).collect();
    push_obj(b"<< /Type /Catalog /Pages 2 0 R >>");
    push_obj(format!("<< /Type /Pages /Kids [{}] /Count {} >>", kid_refs.join(" "), max_page).as_bytes());

    for (page_idx, stream_text) in page_streams.iter().enumerate() {
        let content_id = 4 + page_idx * 2;
        let page_obj = format!(
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] \
             /Resources << /Font << /F1 {font_regular_id} 0 R /F2 {font_bold_id} 0 R >> >> \
             /Contents {content_id} 0 R >>"
        );
        push_obj(page_obj.as_bytes());
        let stream_bytes = stream_text.as_bytes();
        let mut content = format!("<< /Length {} >>\nstream\n", stream_bytes.len()).into_bytes();
        content.extend_from_slice(stream_bytes);
        content.extend_from_slice(b"endstream");
        push_obj(&content);
    }

    push_obj(b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");
    push_obj(
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>",
    );

    let xref_offset = pdf.len();
    let total_objs = offsets.len();
    pdf.extend_from_slice(format!("xref\n0 {total_objs}\n").as_bytes());
    pdf.extend_from_slice(b"0000000000 65535 f \n");
    for offset in &offsets[1..] {
        pdf.extend_from_slice(format!("{offset:010} 00000 n \n").as_bytes());
    }
    pdf.extend_from_slice(format!("trailer\n<< /Size {total_objs} /Root 1 0 R >>\nstartxref\n{xref_offset}\n%%EOF\n").as_bytes());
    pdf
}

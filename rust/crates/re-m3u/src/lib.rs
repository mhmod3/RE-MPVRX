//! Pure M3U/M3U8 parsing — the Rust half of Phase 1 (plan §5).
//!
//! The parser returns raw entries: URL resolution, title fallback from the resolved URL,
//! playlist naming and the SAF/HTTP shell stay in Kotlin (`M3UParser.kt`). The logic here
//! mirrors `KotlinM3uPureParser.kt` line for line, including its error messages.

use regex::Regex;
use std::sync::OnceLock;

const EXTINF_PREFIX: &str = "#EXTINF:";
const KODIPROP_PREFIX: &str = "#KODIPROP:";
const EXTVLCOPT_PREFIX: &str = "#EXTVLCOPT:";
const KODI_LICENSE_TYPE: &str = "inputstream.adaptive.license_type";
const KODI_LICENSE_KEY: &str = "inputstream.adaptive.license_key";
const HLS_ERROR: &str = "HLS media manifest must be played directly";
const BOM: char = '\u{FEFF}';

/// One raw playlist entry: values exactly as they appeared in the playlist, before URL
/// resolution. `resource` is the raw URL line (including any `|option` suffix).
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct RawEntry {
    pub resource: String,
    pub title: Option<String>,
    pub duration: i32,
    pub tvg_id: Option<String>,
    pub tvg_name: Option<String>,
    pub tvg_logo: Option<String>,
    pub group_title: Option<String>,
    pub license_type: Option<String>,
    pub license_key: Option<String>,
    pub user_agent: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ParseResult {
    Success { entries: Vec<RawEntry> },
    Error { message: String },
}

fn error(message: &str) -> ParseResult {
    ParseResult::Error {
        message: message.to_string(),
    }
}

pub fn crate_name() -> &'static str {
    "re-m3u"
}

/// Parses playlist text. Mirrors the Kotlin pure parser's line loop exactly.
pub fn parse(content: &str, max_lines: u32) -> ParseResult {
    let mut entries: Vec<RawEntry> = Vec::new();
    let mut pending = Pending::default();
    let mut line_count: u32 = 0;
    let mut found_content = false;

    for raw_line in java_lines(content) {
        line_count = line_count.saturating_add(1);
        if line_count > max_lines {
            return error(&format!("Playlist exceeds {max_lines} lines"));
        }

        let line = normalize_line(raw_line);
        if line.is_empty() {
            continue;
        }
        let first_character = line.chars().next().unwrap_or('\0');
        if entries.is_empty() && matches!(first_character, '<' | '{' | '[') {
            return error("URL did not return an M3U playlist");
        }
        found_content = true;

        if starts_with_ignore_case(&line, "#EXT-X-") {
            return error(HLS_ERROR);
        } else if starts_with_ignore_case(&line, "#EXTM3U") {
            // header line
        } else if starts_with_ignore_case(&line, EXTINF_PREFIX) {
            pending.clear_ext_inf();
            parse_ext_inf(line[EXTINF_PREFIX.len()..].trim(), &mut pending);
        } else if starts_with_ignore_case(&line, KODIPROP_PREFIX) {
            parse_kodi_property(line[KODIPROP_PREFIX.len()..].trim(), &mut pending);
        } else if starts_with_ignore_case(&line, EXTVLCOPT_PREFIX) {
            parse_vlc_option(line[EXTVLCOPT_PREFIX.len()..].trim(), &mut pending);
        } else if line.starts_with('#') {
            // comment
        } else {
            entries.push(RawEntry {
                resource: line,
                title: pending.title.take(),
                duration: pending.duration,
                tvg_id: pending.tvg_id.take(),
                tvg_name: pending.tvg_name.take(),
                tvg_logo: pending.tvg_logo.take(),
                group_title: pending.group_title.take(),
                license_type: pending.license_type.take(),
                license_key: pending.license_key.take(),
                user_agent: pending.user_agent.take(),
            });
            pending.clear();
        }
    }

    if !found_content {
        return error("Playlist is empty");
    }
    if entries.is_empty() {
        return error("No valid media URLs found in playlist");
    }
    ParseResult::Success { entries }
}

struct Pending {
    title: Option<String>,
    duration: i32,
    tvg_id: Option<String>,
    tvg_name: Option<String>,
    tvg_logo: Option<String>,
    group_title: Option<String>,
    license_type: Option<String>,
    license_key: Option<String>,
    user_agent: Option<String>,
}

impl Default for Pending {
    fn default() -> Self {
        Self {
            title: None,
            duration: -1,
            tvg_id: None,
            tvg_name: None,
            tvg_logo: None,
            group_title: None,
            license_type: None,
            license_key: None,
            user_agent: None,
        }
    }
}

impl Pending {
    fn clear_ext_inf(&mut self) {
        self.title = None;
        self.duration = -1;
        self.tvg_id = None;
        self.tvg_name = None;
        self.tvg_logo = None;
        self.group_title = None;
    }

    fn clear(&mut self) {
        self.clear_ext_inf();
        self.license_type = None;
        self.license_key = None;
        self.user_agent = None;
    }
}

fn parse_ext_inf(info: &str, pending: &mut Pending) {
    let comma_index = first_unquoted_comma(info);
    let descriptor = match comma_index {
        Some(index) => info[..index].trim(),
        None => info.trim(),
    };
    pending.title = comma_index.and_then(|index| {
        let title = info[index + 1..].trim();
        if title.is_empty() {
            None
        } else {
            Some(title.to_string())
        }
    });

    let duration_end = descriptor
        .char_indices()
        .find(|(_, ch)| java_is_whitespace(*ch))
        .map(|(index, _)| index)
        .unwrap_or(descriptor.len());
    let duration = parse_java_double(&descriptor[..duration_end]);
    pending.duration = duration.map(java_double_to_int).unwrap_or(-1);
    let metadata = if duration.is_none() {
        descriptor
    } else {
        descriptor[duration_end..].trim()
    };
    for caps in extinf_attribute_regex().captures_iter(metadata) {
        let key = caps.get(1).map(|m| m.as_str()).unwrap_or("").to_lowercase();
        let value = (2..=4)
            .filter_map(|group| caps.get(group))
            .map(|m| m.as_str())
            .find(|value| !value.is_empty());
        let Some(value) = value else { continue };
        match key.as_str() {
            "tvg-id" => pending.tvg_id = Some(value.to_string()),
            "tvg-name" => pending.tvg_name = Some(value.to_string()),
            "tvg-logo" => pending.tvg_logo = Some(value.to_string()),
            "group-title" => pending.group_title = Some(value.to_string()),
            _ => {}
        }
    }
}

fn parse_kodi_property(property: &str, pending: &mut Pending) {
    let Some(separator) = property.find('=') else {
        return;
    };
    if separator == 0 {
        return;
    }
    let key = property[..separator].trim().to_lowercase();
    let value = property[separator + 1..].trim();
    if value.is_empty() {
        return;
    }
    match key.as_str() {
        KODI_LICENSE_TYPE => pending.license_type = Some(value.to_string()),
        KODI_LICENSE_KEY => pending.license_key = Some(value.to_string()),
        _ => {}
    }
}

fn parse_vlc_option(option: &str, pending: &mut Pending) {
    let Some(separator) = option.find('=') else {
        return;
    };
    if separator == 0 {
        return;
    }
    let key = option[..separator].trim().to_lowercase();
    let value = option[separator + 1..].trim();
    if value.is_empty() {
        return;
    }
    if key == "http-user-agent" {
        pending.user_agent = Some(value.to_string());
    }
}

fn first_unquoted_comma(value: &str) -> Option<usize> {
    let mut quote: Option<char> = None;
    for (index, ch) in value.char_indices() {
        match quote {
            None if ch == '"' || ch == '\'' => quote = Some(ch),
            Some(open) if ch == open => quote = None,
            None if ch == ',' => return Some(index),
            _ => {}
        }
    }
    None
}

fn normalize_line(line: &str) -> String {
    let trimmed = java_trim(line);
    let without_bom = trimmed.strip_prefix(BOM).unwrap_or(trimmed);
    java_trim_start(without_bom).to_string()
}

fn starts_with_ignore_case(value: &str, prefix: &str) -> bool {
    match value.get(..prefix.len()) {
        Some(head) => head.eq_ignore_ascii_case(prefix),
        None => false,
    }
}

/// Splits text the way `java.io.BufferedReader.readLine` does: `\n`, `\r` or `\r\n`.
fn java_lines(content: &str) -> Vec<&str> {
    let mut lines = Vec::new();
    let bytes = content.as_bytes();
    let mut start = 0usize;
    let mut index = 0usize;
    while index < bytes.len() {
        match bytes[index] {
            b'\n' => {
                lines.push(&content[start..index]);
                index += 1;
                start = index;
            }
            b'\r' => {
                lines.push(&content[start..index]);
                index += if bytes.get(index + 1) == Some(&b'\n') {
                    2
                } else {
                    1
                };
                start = index;
            }
            _ => index += 1,
        }
    }
    if start < bytes.len() {
        lines.push(&content[start..]);
    }
    lines
}

/// `Char.isWhitespace` from the JVM (non-breaking spaces are not whitespace there).
fn java_is_whitespace(ch: char) -> bool {
    ch.is_whitespace() && !matches!(ch, '\u{00A0}' | '\u{2007}' | '\u{202F}')
}

fn java_trim(value: &str) -> &str {
    java_trim_start(java_trim_end(value))
}

fn java_trim_start(value: &str) -> &str {
    value.trim_start_matches(java_is_whitespace)
}

fn java_trim_end(value: &str) -> &str {
    value.trim_end_matches(java_is_whitespace)
}

fn parse_java_double(value: &str) -> Option<f64> {
    let text = java_trim(value);
    if text.is_empty() {
        return None;
    }
    match text {
        "NaN" | "+NaN" | "-NaN" => return Some(f64::NAN),
        "Infinity" | "+Infinity" => return Some(f64::INFINITY),
        "-Infinity" => return Some(f64::NEG_INFINITY),
        _ => {}
    }
    let number = match text.as_bytes().last() {
        Some(b'd' | b'D' | b'f' | b'F') => &text[..text.len() - 1],
        _ => text,
    };
    number.parse::<f64>().ok()
}

/// `Double.toInt()` on the JVM: truncation toward zero, saturating, NaN → 0.
fn java_double_to_int(value: f64) -> i32 {
    if value.is_nan() {
        0
    } else if value >= f64::from(i32::MAX) {
        i32::MAX
    } else if value <= f64::from(i32::MIN) {
        i32::MIN
    } else {
        value.trunc() as i32
    }
}

fn extinf_attribute_regex() -> &'static Regex {
    static REGEX: OnceLock<Regex> = OnceLock::new();
    REGEX.get_or_init(|| {
        Regex::new(
            r#"([A-Za-z0-9_.-]+)[ \t\n\x0B\x0C\r]*=[ \t\n\x0B\x0C\r]*(?:"([^"]*)"|'([^']*)'|([^ \t\n\x0B\x0C\r]+))"#,
        )
        .expect("valid extinf attribute regex")
    })
}

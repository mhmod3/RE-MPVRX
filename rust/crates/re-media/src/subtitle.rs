//! Phase 2.3 — subtitle sidecar discovery by name (mirror of `SubtitleDiscovery.find`).
//!
//! Directory listing stays on the Kotlin side behind [`SubtitleDirectorySource`] (SAF, network,
//! cache); this module owns the matching, ordering, traversal limits and budgets.

use fancy_regex::Regex;
use std::collections::HashSet;
use std::sync::OnceLock;
use std::time::{Duration, Instant};

pub const MAX_DEPTH: usize = 2;
pub const MAX_DIRECTORIES: usize = 32;
pub const MAX_ENTRIES: usize = 4096;
const MAX_TRACKS: usize = 64;
const MAX_SCAN: Duration = Duration::from_secs(2);

const EXTENSIONS: &[&str] = &[
    "srt", "vtt", "ass", "ssa", "sub", "idx", "sup", "xml", "ttml", "dfxp", "itt", "ebu", "imsc",
    "usf", "sbv", "srv1", "srv2", "srv3", "json", "sami", "smi", "mpl", "pjs", "stl", "rt", "psb",
    "cap", "scc", "vttx", "lrc", "krc", "txt", "pgs",
];
const GENERIC_EXCLUDED: &[&str] = &["txt", "json", "xml"];
const SUBTITLE_FOLDER_NAMES: &[&str] = &[
    "sub",
    "subs",
    "subtitle",
    "subtitles",
    "caption",
    "captions",
];
const TRACK_LABELS: &[&str] = &[
    "sub",
    "subs",
    "subtitle",
    "subtitles",
    "full",
    "forced",
    "sdh",
    "cc",
    "default",
    "simplified",
    "traditional",
    "hans",
    "hant",
    "brazilian",
    "latin",
    "american",
];
const VIDEO_EXTENSIONS: &[&str] = &[
    "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "3gp", "3g2", "mpg", "mpeg", "m2v",
    "ogv", "ts", "mts", "m2ts", "vob", "iso", "divx", "xvid", "f4v", "rm", "rmvb", "asf",
];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SubtitleEntry {
    pub name: String,
    pub path: String,
    pub is_directory: bool,
    pub size: i64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SubtitleListing {
    pub entries: Vec<SubtitleEntry>,
    pub complete: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SubtitleFindRequest {
    pub directory_path: String,
    pub video_file_name: String,
    pub video_path: Option<String>,
    pub language_names: Vec<String>,
    pub country_codes: Vec<String>,
}

pub trait SubtitleDirectorySource {
    fn should_continue(&self) -> bool;
    fn list(&self, path: &str, limit: u32) -> SubtitleListing;
}

fn compile(pattern: &str) -> Regex {
    Regex::new(pattern).expect("valid regex")
}

fn separators_re() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| compile(r"[^\p{L}\p{N}]+"))
}

fn episode_re() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        compile(r"(?i)(?:^|[^a-z0-9])(?:s([0-9]{1,3})[ ._-]*e([0-9]{1,4})|([0-9]{1,3})x([0-9]{1,4}))(?=$|[^0-9])")
    })
}

fn season_re() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| compile(r"(?i)^(?:season|s)[ ._-]*([0-9]+)$"))
}

pub fn is_subtitle(name: &str) -> bool {
    EXTENSIONS.contains(&extension(name).as_str())
}

fn extension(name: &str) -> String {
    name.rsplit_once('.')
        .map(|(_, ext)| ext.to_lowercase())
        .unwrap_or_default()
}

fn normalize(name: &str) -> String {
    separators_re()
        .replace_all(&name.to_lowercase(), " ")
        .trim()
        .to_string()
}

fn episode(name: &str) -> Option<(i32, i32)> {
    let caps = episode_re().captures(name).ok().flatten()?;
    let first = caps
        .get(1)
        .or_else(|| caps.get(3))?
        .as_str()
        .parse::<i32>()
        .ok()?;
    let second = caps
        .get(2)
        .or_else(|| caps.get(4))?
        .as_str()
        .parse::<i32>()
        .ok()?;
    Some((first, second))
}

fn substring_before_episode(name: &str) -> String {
    match episode_re().find(name).ok().flatten() {
        Some(m) => name[..m.start()].to_string(),
        None => String::new(),
    }
}

fn matches_media(candidate: &str, video_base: &str) -> bool {
    let name = normalize(candidate);
    let video = normalize(video_base);
    if name == video {
        return true;
    }
    if let Some(rest) = name.strip_prefix(&format!("{video} ")) {
        match rest.chars().next() {
            Some(ch) if ch.is_ascii_digit() => {}
            Some(_) => return true,
            None => {}
        }
    }
    let Some(video_episode) = episode(video_base) else {
        return false;
    };
    if episode(candidate) != Some(video_episode) {
        return false;
    }
    let candidate_title = normalize(&substring_before_episode(candidate));
    let video_title = normalize(&substring_before_episode(video_base));
    candidate_title.is_empty() || candidate_title == video_title
}

fn has_conflicting_episode(name: &str, video_episode: Option<(i32, i32)>) -> bool {
    match episode(name) {
        Some(value) => Some(value) != video_episode,
        None => false,
    }
}

fn has_conflicting_season(name: &str, video_episode: Option<(i32, i32)>) -> bool {
    let Some(caps) = season_re().captures(name).ok().flatten() else {
        return false;
    };
    let Some(season) = caps.get(1).and_then(|m| m.as_str().parse::<i32>().ok()) else {
        return false;
    };
    match video_episode {
        Some(video) => season != video.0,
        None => true,
    }
}

fn is_language_label(
    name: &str,
    language_names: &HashSet<String>,
    country_codes: &HashSet<String>,
) -> bool {
    let normalized = normalize(name);
    let tokens: Vec<&str> = normalized.split(' ').collect();
    let mut label: Vec<&str> = Vec::new();
    for (index, token) in tokens.iter().enumerate() {
        if token.is_empty() || TRACK_LABELS.contains(token) || token.parse::<i32>().is_ok() {
            continue;
        }
        if index == 0 || !country_codes.contains(*token) {
            label.push(token);
        }
    }
    if label.is_empty() {
        return false;
    }
    if language_names.contains(&label.join(" ")) {
        return true;
    }
    label.iter().all(|token| language_names.contains(*token))
}

#[derive(Clone)]
struct Directory {
    path: String,
    depth: usize,
    media_matched: bool,
    subtitle_folder: bool,
}

impl Directory {
    fn priority(&self) -> u8 {
        if self.media_matched {
            0
        } else if self.subtitle_folder {
            1
        } else {
            2
        }
    }
}

pub fn find_subtitles(
    request: &SubtitleFindRequest,
    source: &dyn SubtitleDirectorySource,
) -> Vec<SubtitleEntry> {
    let language_names: HashSet<String> = request.language_names.iter().cloned().collect();
    let country_codes: HashSet<String> = request.country_codes.iter().cloned().collect();
    let started = Instant::now();
    let within_budget = || source.should_continue() && started.elapsed() < MAX_SCAN;

    let mut current_video_name = request.video_file_name.clone();
    let mut video_base = current_video_name
        .rsplit_once('.')
        .map(|(base, _)| base.to_string())
        .unwrap_or_else(|| current_video_name.clone());
    if video_base.trim().is_empty() {
        return Vec::new();
    }
    let mut video_episode = episode(&video_base);

    let mut pending: Vec<Directory> = vec![Directory {
        path: request.directory_path.clone(),
        depth: 0,
        media_matched: false,
        subtitle_folder: false,
    }];
    let mut visited: HashSet<String> = HashSet::new();
    let mut matched: Vec<SubtitleEntry> = Vec::new();
    let mut generic: Vec<SubtitleEntry> = Vec::new();
    let mut remaining_entries = MAX_ENTRIES;
    let mut single_video = false;

    while !pending.is_empty()
        && visited.len() < MAX_DIRECTORIES
        && remaining_entries > 0
        && within_budget()
    {
        pending.sort_by(|a, b| {
            (a.priority(), a.depth, &a.path).cmp(&(b.priority(), b.depth, &b.path))
        });
        let directory = pending.remove(0);
        if !visited.insert(directory.path.clone()) {
            continue;
        }
        let listing = source.list(&directory.path, remaining_entries as u32);
        if !source.should_continue() {
            return Vec::new();
        }
        let entries: Vec<SubtitleEntry> = listing
            .entries
            .into_iter()
            .take(remaining_entries)
            .collect();
        remaining_entries -= entries.len();
        let videos: Vec<&SubtitleEntry> = entries
            .iter()
            .filter(|entry| {
                !entry.is_directory && VIDEO_EXTENSIONS.contains(&extension(&entry.name).as_str())
            })
            .collect();
        if directory.depth == 0 {
            if let Some(video_path) = &request.video_path {
                if let Some(found) = entries
                    .iter()
                    .find(|entry| !entry.is_directory && &entry.path == video_path)
                {
                    current_video_name = found.name.clone();
                    video_base = found
                        .name
                        .rsplit_once('.')
                        .map(|(base, _)| base.to_string())
                        .unwrap_or_else(|| found.name.clone());
                    video_episode = episode(&video_base);
                }
            }
            single_video = listing.complete
                && videos.len() == 1
                && videos[0].name.eq_ignore_ascii_case(&current_video_name);
        }
        let contains_other_video = videos.iter().any(|video| {
            let base = video
                .name
                .rsplit_once('.')
                .map(|(base, _)| base)
                .unwrap_or(&video.name);
            !matches_media(base, &video_base)
        });
        let allow_generic = directory.depth > 0
            && !contains_other_video
            && (directory.media_matched || single_video);
        let indexes: HashSet<String> = entries
            .iter()
            .filter(|entry| !entry.is_directory && extension(&entry.name) == "idx")
            .map(|entry| {
                entry
                    .name
                    .rsplit_once('.')
                    .map(|(base, _)| base.to_lowercase())
                    .unwrap_or_else(|| entry.name.to_lowercase())
            })
            .collect();

        for entry in &entries {
            if !source.should_continue() {
                return Vec::new();
            }
            if entry.is_directory || !is_subtitle(&entry.name) {
                continue;
            }
            let base = entry
                .name
                .rsplit_once('.')
                .map(|(base, _)| base)
                .unwrap_or(&entry.name);
            if has_conflicting_episode(base, video_episode) {
                continue;
            }
            if extension(&entry.name) == "sub" && indexes.contains(&base.to_lowercase()) {
                continue;
            }
            if matches_media(base, &video_base) {
                matched.push(entry.clone());
            } else if allow_generic
                && !GENERIC_EXCLUDED.contains(&extension(&entry.name).as_str())
                && is_language_label(base, &language_names, &country_codes)
            {
                generic.push(entry.clone());
            }
            if matched.len() + generic.len() >= MAX_TRACKS {
                break;
            }
        }
        if matched.len() + generic.len() >= MAX_TRACKS {
            break;
        }
        if directory.depth >= MAX_DEPTH || (directory.depth > 0 && contains_other_video) {
            continue;
        }

        let mut children: Vec<&SubtitleEntry> = entries
            .iter()
            .filter(|entry| {
                entry.is_directory
                    && !entry.name.starts_with('.')
                    && !has_conflicting_episode(&entry.name, video_episode)
                    && !has_conflicting_season(&entry.name, video_episode)
            })
            .collect();
        children.sort_by(|a, b| {
            let rank = |entry: &SubtitleEntry| {
                if matches_media(&entry.name, &video_base) {
                    0
                } else if SUBTITLE_FOLDER_NAMES.contains(&normalize(&entry.name).as_str()) {
                    1
                } else {
                    2
                }
            };
            (rank(a), a.name.to_lowercase()).cmp(&(rank(b), b.name.to_lowercase()))
        });
        for child in children {
            pending.push(Directory {
                path: child.path.clone(),
                depth: directory.depth + 1,
                media_matched: directory.media_matched || matches_media(&child.name, &video_base),
                subtitle_folder: directory.subtitle_folder
                    || SUBTITLE_FOLDER_NAMES.contains(&normalize(&child.name).as_str()),
            });
        }
    }

    if !source.should_continue() {
        return Vec::new();
    }

    let order = |list: &mut Vec<SubtitleEntry>| {
        list.sort_by(|a, b| {
            (a.name.to_lowercase(), &a.path).cmp(&(b.name.to_lowercase(), &b.path))
        });
    };
    order(&mut matched);
    order(&mut generic);
    let mut combined: Vec<SubtitleEntry> = matched;
    combined.extend(generic);
    let mut seen: HashSet<String> = HashSet::new();
    combined.retain(|entry| seen.insert(entry.path.clone()));
    combined.truncate(MAX_TRACKS);
    combined
}

pub fn crate_version() -> &'static str {
    "re-media-subtitle"
}

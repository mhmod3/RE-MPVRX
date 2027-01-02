//! Phase 2.1 — pure release-filename metadata parser (mirror of `MediaInfoParser.kt`).
//!
//! The Android-specific filename normalization (content URIs, NFKC, digit folding) stays in the
//! Kotlin shell; this crate receives the normalized name and returns the structured metadata.

pub mod subtitle;
pub mod zip;

use fancy_regex::{Captures, Regex};
use std::sync::OnceLock;

#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct ParsedMediaInfo {
    pub title: String,
    pub year: Option<String>,
    pub season: Option<i32>,
    pub episode: Option<i32>,
    pub episode_title: Option<String>,
    pub media_type: String,
    pub episode_end: Option<i32>,
    pub is_episode_ambiguous: bool,
}

fn compile(pattern: &str) -> Regex {
    Regex::new(pattern).expect("valid regex")
}

macro_rules! regex {
    ($name:ident, $pattern:expr) => {
        fn $name() -> &'static Regex {
            static RE: OnceLock<Regex> = OnceLock::new();
            RE.get_or_init(|| compile($pattern))
        }
    };
}

regex!(
    season_episode_re,
    r"(?<![\p{L}\p{N}])[Ss](\d{1,4})[\s.:_-]*[Ee](\d{1,4})(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}]|[Ee]\d)"
);
regex!(
    cross_format_re,
    r"(?<![\p{L}\p{N}])(\d{1,2})[xX](\d{1,4})(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}])"
);
regex!(
    ep_marker_re,
    r"(?<![\p{L}\p{N}])[Ee][Pp][\s.:_-]*(\d{1,4})(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}])"
);
regex!(
    e_prefix_re,
    r"(?<![\p{L}\p{N}])[Ee](\d{1,4})(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}]|[Ee]\d)"
);
regex!(
    episode_word_re,
    r"(?i)(?<![\p{L}\p{N}])(?:ep(?:isodes?)?|episoden?|episodios?|capítulos?|épisodes?|episódios?|folgen?|эпизод|епізод|серия|серія|серії|الحلقة|حلقة|एपिसोड|कड़ी|कड़ी|エピソード)[\s.:_-]*(\d{1,4})(?:v\d{1,2})?(?=$|[^\p{L}\p{N}])"
);
regex!(
    season_word_re,
    r"(?i)(?<![\p{L}\p{N}])(?:season|staffel|saison|temporada|сезон|الموسم|موسم|सीज़न|सीजन|シーズン|s)[\s.:_-]*(\d{1,2})(?![\p{L}\p{N}])|(?:第)?(\d{1,2})[季期]"
);
regex!(
    year_re,
    r"(?<![\p{L}\p{N}])(?:18[789]\d|19\d{2}|20\d{2})(?![\p{L}\p{N}])"
);
regex!(
    hash_episode_re,
    r"#(\d{1,4})(?:[Vv]\d{1,2})?(?![\p{L}\p{N}])"
);
regex!(cjk_episode_re, r"(?:第)?(\d{1,4})[話话集]");
regex!(
    dash_episode_re,
    r"[\s._]+-[\s._]*(\d{1,4})(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}])"
);
regex!(
    episode_continuation_re,
    r"^(?:[\s._]*[Ee](\d{1,4})|[-+&~][Ee]?(\d{1,4})|[\s._]*[-+&~][\s._]*[Ee](\d{1,4}))(?:[Vv]\d{1,2})?(?=$|[^\p{L}\p{N}]|[Ee]\d)"
);
regex!(
    season_continuation_re,
    r"^[\s._]*[-+&~][\s._]*[Ss]\d{1,4}[\s.:_-]*[Ee](\d{1,4})(?:[Vv]\d{1,2})?(?![\p{L}\p{N}])"
);
regex!(fractional_episode_re, r"^\.\d{1,2}(?![\p{L}\p{N}])");
regex!(filesize_re, r"\b\d+\.?\d*\s*[MmGg][Bb]\b");
regex!(bitrate_re, r"\b\d+\s*[KkMm]bps\b");
regex!(
    audio_channel_re,
    r"(?i)\b(?:DDP?|AAC|DD\+?)?\.?([257])\.([01])\b"
);
regex!(japanese_season_re, r"(?i)(\w+)\s+no\s+[Ss]hou");
regex!(web_dl_re, r"(?i)\bWEB[-.]?DL\b");
regex!(h_codec_re, r"\b[Hh]\.?26[45]\b");
regex!(
    compound_audio_re,
    r"(?i)\b(?:DTS[-.]?HD(?:[-.]?MA)?|TrueHD|DD\+?|DDP)\b"
);
regex!(hdr10_plus_re, r"(?i)\bHDR10\+?\b");
regex!(dolby_vision_re, r"(?i)\b(?:DoVi|Dolby\.?Vision)\b");
regex!(
    technical_metadata_re,
    r"(?i)(?<![\p{L}\p{N}])(?:\d{3,4}[pi]|\d{3,4}x\d{3,4}|[48]k|uhd|[hx][ ._-]?26[45]|hevc|av1|xvid|divx|web[ ._-]?dl|webrip|blu[ ._-]?ray|b[dr]rip|dvdrip|hdtv|dts[ ._-]?hd(?:[ ._-]?ma)?|(?:aac|ddp?|dd\+)[ ._-]?[257][ .][01])(?=$|[^\p{L}\p{N}])"
);
regex!(bracket_re, r"\[([^\[\]]*)]|\(([^()]*)\)|【([^【】]*)】");
regex!(leading_group_re, r"^\s*\[([^\[\]]+)]\s*");
regex!(
    checksum_re,
    r"(?i)^(?:[a-f0-9]{8}|[a-f0-9]{32}|[a-f0-9]{40}|[a-f0-9]{64})$"
);
regex!(whitespace_re, r"\s+");
regex!(leading_separators_re, r"^[\s\-_.]+");
regex!(trailing_separators_re, r"[\s\-_.]+$");
regex!(trailing_dash_re, r"\s*-\s*$");
regex!(
    extension_re,
    r"(?i)\.(?:mkv|mp4|avi|mov|wmv|flv|webm|m4v|mpg|mpeg|m2ts|vob|ogm|rmvb|srt|ass|ssa|vtt|sub|ts|mts|m2v|mp3|m4a|m4b|flac|ogg|opus|wav|zip|rar|7z)$"
);
regex!(japanese_season_phrase_re, r"(?i)\w+\s+no\s+[Ss]hou");
regex!(dot_underscore_re, r"[._]");
regex!(trailing_group_re, r"-[\p{L}\p{N}][\p{L}\p{N}._-]*$");

const JAPANESE_NUMBERS: &[(&str, i32)] = &[
    ("ichi", 1),
    ("ni", 2),
    ("san", 3),
    ("yon", 4),
    ("shi", 4),
    ("go", 5),
    ("roku", 6),
    ("nana", 7),
    ("shichi", 7),
    ("hachi", 8),
    ("kyuu", 9),
    ("ku", 9),
    ("juu", 10),
];

const RELEASE_GROUPS: &[&str] = &[
    "YTS",
    "RARBG",
    "EVO",
    "iExTV",
    "FGT",
    "PSA",
    "Batch",
    "HorribleSubs",
    "SubsPlease",
    "Erai-raws",
    "ASW",
    "Judas",
    "EMBER",
    "GHOSTS",
    "ION10",
    "SPARKS",
    "AMIABLE",
    "GECKOS",
    "YIFY",
    "ShAaNiG",
    "USURY",
    "STUTTERSHIT",
    "DDR",
    "QxR",
    "NTb",
    "NTG",
    "CAKES",
    "FLUX",
    "MZABI",
    "EDITH",
    "GalaxyRG",
    "MkvCage",
    "Joy",
    "BonsaiHD",
    "TrollHD",
    "NOGRP",
    "Pahe",
    "Tigole",
    "PHOCiS",
    "RUSTED",
    "DSNP",
    "PECULATE",
    "SuccessfulCrab",
    "PLAY",
    "HONE",
    "KOGI",
    "DEMAND",
    "ROVERS",
];

const VIDEO_CODECS: &[&str] = &[
    "h264", "h265", "x264", "x265", "hevc", "av1", "avc", "mpeg4", "divx", "xvid", "vp9", "vp8",
];
const AUDIO_CODECS: &[&str] = &[
    "aac", "flac", "mp3", "opus", "ac3", "dts", "eac3", "truehd", "atmos", "lpcm", "pcm", "vorbis",
    "ogg",
];
const SOURCE_TAGS: &[&str] = &[
    "bluray", "bdrip", "brrip", "dvdrip", "hdrip", "webdl", "webrip", "hdtv", "cam", "tc", "hdcam",
    "hdts", "dvdscr", "dvdr", "pdtv", "sdtv", "tvrip", "r5", "amzn", "nf", "hulu", "atvp", "pcok",
    "hmax", "crater", "hbo", "stan", "pmtp", "dsnp", "dnsp", "crav", "voot", "zee5", "sonyliv",
    "jio", "mx", "hotstar", "itunes", "vudu", "roku", "tubi",
];
const RESOLUTION_TAGS: &[&str] = &[
    "480p", "480i", "576p", "576i", "720p", "720i", "1080p", "1080i", "2160p", "4k", "8k", "uhd",
];
const SCENE_TAGS: &[&str] = &[
    "proper",
    "repack",
    "remux",
    "extended",
    "unrated",
    "imax",
    "theatrical",
    "directors",
    "internal",
    "limited",
    "remastered",
    "uncut",
    "complete",
];
const LANGUAGE_TAGS: &[&str] = &[
    "english", "french", "german", "spanish", "hindi", "multi", "dual", "dubbed", "subbed",
    "engsub", "vostfr", "vf", "ita", "jpn", "kor", "chi", "rus", "ara", "por", "pol", "tur", "dut",
    "swe", "nor", "dan", "fin", "hun", "cze", "gre", "rom", "heb", "tha", "ind", "vie",
];
const MISC_NOISE: &[&str] = &[
    "10bit",
    "8bit",
    "hdr",
    "hdr10",
    "hdr10plus",
    "dolby",
    "vision",
    "dovi",
    "sdr",
    "bt709",
    "bt2020",
    "hlg",
    "pq",
    "batch",
    "dvd",
    "uncensored",
    "censored",
    "horriblesubs",
    "subsplease",
    "hybrid",
    "open",
    "matte",
];

fn noise_regexes() -> &'static Vec<Regex> {
    static RE: OnceLock<Vec<Regex>> = OnceLock::new();
    RE.get_or_init(|| {
        let mut tags: Vec<&str> = Vec::new();
        tags.extend_from_slice(VIDEO_CODECS);
        tags.extend_from_slice(AUDIO_CODECS);
        tags.extend_from_slice(SOURCE_TAGS);
        tags.extend_from_slice(RESOLUTION_TAGS);
        tags.extend_from_slice(SCENE_TAGS);
        tags.extend_from_slice(LANGUAGE_TAGS);
        tags.extend_from_slice(MISC_NOISE);
        tags.extend_from_slice(&[
            "mkv", "mp4", "avi", "mov", "wmv", "flv", "webm", "m4v", "mpg", "mpeg", "m2ts", "vob",
            "ogm", "rmvb", "srt", "ass", "ssa", "vtt", "sub", "ts", "mts", "m2v", "mp3", "m4a",
            "m4b", "flac", "ogg", "opus", "wav", "zip", "rar", "7z",
        ]);
        tags.extend_from_slice(RELEASE_GROUPS);
        tags.iter()
            .map(|tag| compile(&format!(r"(?i)\b{}\b", fancy_regex::escape(tag))))
            .collect()
    })
}

fn find<'t>(re: &Regex, text: &'t str) -> Option<fancy_regex::Match<'t>> {
    re.find(text).ok().flatten()
}

fn caps<'t>(re: &Regex, text: &'t str) -> Option<Captures<'t, str>> {
    re.captures(text).ok().flatten()
}

fn to_int(value: &str) -> Option<i32> {
    value.parse::<i32>().ok()
}

fn first_int(caps: &Captures<'_, str>, groups: std::ops::RangeInclusive<usize>) -> Option<i32> {
    groups
        .filter_map(|index| caps.get(index))
        .map(|m| m.as_str())
        .find_map(to_int)
}

fn collapse_whitespace(value: &str) -> String {
    whitespace_re().replace_all(value, " ").to_string()
}

pub fn parse_file_name(file_name: &str, maximum_year: i32) -> ParsedMediaInfo {
    if file_name.trim().is_empty() {
        return ParsedMediaInfo {
            title: String::new(),
            media_type: "movie".to_string(),
            ..Default::default()
        };
    }

    let season_episode = caps(season_episode_re(), file_name);
    let cross_format = caps(cross_format_re(), file_name);
    let episode_word = caps(episode_word_re(), file_name);
    let season_word = caps(season_word_re(), file_name);
    let episode_marker = caps(ep_marker_re(), file_name);
    let e_prefix = caps(e_prefix_re(), file_name)
        .or_else(|| caps(hash_episode_re(), file_name))
        .or_else(|| caps(cjk_episode_re(), file_name));

    let mut season: Option<i32> = None;
    let mut episode: Option<i32> = None;

    if let Some(caps) = &season_episode {
        season = caps.get(1).and_then(|m| to_int(m.as_str()));
        episode = caps.get(2).and_then(|m| to_int(m.as_str()));
    } else if let Some(caps) = &cross_format {
        season = caps.get(1).and_then(|m| to_int(m.as_str()));
        episode = caps.get(2).and_then(|m| to_int(m.as_str()));
    } else if let Some(caps) = &episode_word {
        episode = caps.get(1).and_then(|m| to_int(m.as_str()));
    } else if let Some(caps) = &episode_marker {
        episode = caps.get(1).and_then(|m| to_int(m.as_str()));
    } else if let Some(caps) = &e_prefix {
        episode = caps.get(1).and_then(|m| to_int(m.as_str()));
    }

    if season.is_none() {
        if let Some(caps) = &season_word {
            season = first_int(caps, 1..=2);
        }
    }

    let year_match = find_year(file_name, &season_episode, &cross_format, maximum_year);
    let year = year_match.as_ref().map(|(_, value)| value.clone());
    let title_source = match &year_match {
        Some((start, value)) => {
            let end = start + value.len();
            format!(
                "{}{}{}",
                &file_name[..*start],
                " ".repeat(value.chars().count()),
                &file_name[end..]
            )
        }
        None => file_name.to_string(),
    };

    let japanese_season = extract_japanese_season(file_name);
    if season.is_none() {
        season = japanese_season;
    }

    let title_boundary = find_title_boundary(
        file_name,
        &season_episode,
        &cross_format,
        &episode_word,
        &season_word,
        &episode_marker,
        &e_prefix,
        &year_match,
    );

    let mut clean_title = match title_boundary {
        Some(boundary) if boundary > 0 => clean_raw_title(&title_source[..boundary]),
        _ => clean_raw_title(&title_source),
    };

    let mut episode_title: Option<String> = None;
    let primary_end = get_episode_end_index(
        file_name,
        &season_episode,
        &cross_format,
        &episode_word,
        &episode_marker,
        &e_prefix,
    );
    let extent = match (primary_end, episode) {
        (Some(end_index), Some(first)) => Some(read_episode_extent(file_name, end_index, first)),
        _ => None,
    };
    let episode_end_index = extent
        .as_ref()
        .map(|extent| extent.end_index)
        .or(primary_end);
    let mut episode_end = extent.as_ref().and_then(|extent| extent.last_episode);
    let mut is_episode_ambiguous = extent.as_ref().is_some_and(|extent| extent.ambiguous);
    if is_episode_ambiguous {
        episode = None;
    }
    if let Some(end_index) = episode_end_index {
        if end_index < file_name.len() {
            let after = &file_name[end_index..];
            let candidate = clean_raw_title(after);
            if !candidate.trim().is_empty() && candidate != clean_title {
                episode_title = Some(candidate);
            }
        }
    }

    if episode.is_none()
        && !is_episode_ambiguous
        && (year.is_none() || season.is_some() || find(leading_group_re(), file_name).is_some())
    {
        if let Some(dash) = find_dash_episode(file_name) {
            let first_episode = dash.episode;
            let dash_extent = read_episode_extent(file_name, dash.end, first_episode);
            episode = if dash_extent.ambiguous {
                None
            } else {
                Some(first_episode)
            };
            episode_end = dash_extent.last_episode;
            is_episode_ambiguous = dash_extent.ambiguous;
            if season.is_none() {
                season = Some(1);
            }
            let candidate = clean_raw_title(&title_source[..dash.start]);
            if !candidate.trim().is_empty() {
                clean_title = candidate;
            }
            let tail = clean_raw_title(&file_name[dash_extent.end_index..]);
            episode_title = if !tail.trim().is_empty() && tail != clean_title {
                Some(tail)
            } else {
                None
            };
        }
    }

    if episode.is_some() && season.is_none() {
        season = Some(1);
    }

    if let Some(japanese) = japanese_season {
        if season == Some(japanese) {
            clean_title =
                collapse_whitespace(&japanese_season_phrase_re().replace_all(&clean_title, ""))
                    .trim()
                    .to_string();
        }
    }

    if season.is_some() {
        clean_title = collapse_whitespace(&season_word_re().replace_all(&clean_title, ""))
            .trim()
            .to_string();
    }

    clean_title = final_cleanup(&clean_title);

    let media_type = if season.is_some() || episode.is_some() {
        "tv"
    } else {
        "movie"
    };

    ParsedMediaInfo {
        title: clean_title,
        year,
        season,
        episode,
        episode_title,
        media_type: media_type.to_string(),
        episode_end,
        is_episode_ambiguous,
    }
}

#[allow(clippy::filter_next)]
fn find_year(
    file_name: &str,
    season_episode: &Option<Captures<'_, str>>,
    cross_format: &Option<Captures<'_, str>>,
    maximum_year: i32,
) -> Option<(usize, String)> {
    let marker_start = [
        season_episode
            .as_ref()
            .and_then(|c| c.get(0))
            .map(|m| m.start()),
        cross_format
            .as_ref()
            .and_then(|c| c.get(0))
            .map(|m| m.start()),
    ]
    .into_iter()
    .flatten()
    .min()
    .unwrap_or(file_name.len());
    let metadata_start = find_metadata_boundary(file_name).unwrap_or(file_name.len());
    let limit = marker_start.min(metadata_start);

    let mut candidates: Vec<(usize, usize, String)> = Vec::new();
    {
        for candidate in year_re().find_iter(file_name).flatten() {
            let start = candidate.start();
            let value = candidate.as_str();
            let valid_year = to_int(value).is_some_and(|y| (1878..=maximum_year).contains(&y));
            if start < limit
                && valid_year
                && !clean_raw_title(&file_name[..start]).trim().is_empty()
            {
                candidates.push((start, candidate.end(), value.to_string()));
            }
        }
    }
    if candidates.is_empty() {
        return None;
    }

    let exclude: Vec<(usize, usize)> = [
        season_episode
            .as_ref()
            .and_then(|c| c.get(0))
            .map(|m| (m.start(), m.end().saturating_sub(1))),
        cross_format
            .as_ref()
            .and_then(|c| c.get(0))
            .map(|m| (m.start(), m.end().saturating_sub(1))),
    ]
    .into_iter()
    .flatten()
    .collect();
    candidates
        .into_iter()
        .filter(|(start, end, _)| {
            let start = *start;
            let last = end.saturating_sub(1);
            exclude.iter().all(|(range_start, range_end)| {
                !(start >= *range_start && start <= *range_end
                    || last >= *range_start && last <= *range_end)
            })
        })
        .next_back()
        .map(|(start, _, value)| (start, value))
}

struct DashEpisode {
    start: usize,
    end: usize,
    episode: i32,
}

fn find_dash_episode(file_name: &str) -> Option<DashEpisode> {
    let caps = caps(dash_episode_re(), file_name)?;
    let whole = caps.get(0)?;
    let episode = caps.get(1).and_then(|m| to_int(m.as_str()))?;
    if (1900..=2100).contains(&episode) {
        return None;
    }
    if [480, 720, 1080, 2160].contains(&episode)
        && find(leading_group_re(), file_name).is_none()
        && find(technical_metadata_re(), &file_name[whole.end()..]).is_none()
    {
        return None;
    }
    Some(DashEpisode {
        start: whole.start(),
        end: whole.end(),
        episode,
    })
}

struct EpisodeExtent {
    end_index: usize,
    last_episode: Option<i32>,
    ambiguous: bool,
}

fn read_episode_extent(file_name: &str, start_index: usize, first_episode: i32) -> EpisodeExtent {
    let mut end_index = start_index;
    let mut last_episode: Option<i32> = None;
    let mut ambiguous = false;
    while end_index < file_name.len() {
        let remaining = &file_name[end_index..];
        if let Some(fraction) = find(fractional_episode_re(), remaining) {
            return EpisodeExtent {
                end_index: end_index + fraction.end(),
                last_episode,
                ambiguous: true,
            };
        }
        let (continuation, is_season_continuation) = match caps(season_continuation_re(), remaining)
        {
            Some(caps) => (Some(caps), true),
            None => (caps(episode_continuation_re(), remaining), false),
        };
        let Some(continuation) = continuation else {
            break;
        };
        let Some(next_episode) = first_int(&continuation, 1..=3) else {
            break;
        };
        if is_season_continuation || next_episode <= last_episode.unwrap_or(first_episode) {
            ambiguous = true;
        }
        last_episode = Some(next_episode);
        end_index += continuation.get(0).map(|m| m.end()).unwrap_or(0);
    }
    EpisodeExtent {
        end_index,
        last_episode,
        ambiguous,
    }
}

fn extract_japanese_season(text: &str) -> Option<i32> {
    let caps = caps(japanese_season_re(), text)?;
    let word = caps.get(1)?.as_str().to_lowercase();
    JAPANESE_NUMBERS
        .iter()
        .find(|(name, _)| *name == word)
        .map(|(_, number)| *number)
}

#[allow(clippy::too_many_arguments)]
fn find_title_boundary(
    _file_name: &str,
    season_episode: &Option<Captures<'_, str>>,
    cross_format: &Option<Captures<'_, str>>,
    episode_word: &Option<Captures<'_, str>>,
    season_word: &Option<Captures<'_, str>>,
    episode_marker: &Option<Captures<'_, str>>,
    e_prefix: &Option<Captures<'_, str>>,
    year_match: &Option<(usize, String)>,
) -> Option<usize> {
    let mut candidates: Vec<usize> = Vec::new();
    for caps in [
        season_episode,
        cross_format,
        episode_word,
        episode_marker,
        e_prefix,
    ]
    .into_iter()
    .flatten()
    {
        if let Some(m) = caps.get(0) {
            candidates.push(m.start());
        }
    }
    if let Some(caps) = season_word {
        if let Some(m) = caps.get(0) {
            let season_start = m.start();
            if candidates.is_empty()
                || season_start < candidates.iter().copied().min().unwrap_or(usize::MAX)
            {
                candidates.push(season_start);
            }
        }
    }
    if candidates.is_empty() {
        if let Some((start, _)) = year_match {
            candidates.push(*start);
        }
    }
    candidates.into_iter().min()
}

fn get_episode_end_index(
    _file_name: &str,
    season_episode: &Option<Captures<'_, str>>,
    cross_format: &Option<Captures<'_, str>>,
    episode_word: &Option<Captures<'_, str>>,
    episode_marker: &Option<Captures<'_, str>>,
    e_prefix: &Option<Captures<'_, str>>,
) -> Option<usize> {
    for caps in [
        season_episode,
        cross_format,
        episode_word,
        episode_marker,
        e_prefix,
    ]
    .into_iter()
    .flatten()
    {
        if let Some(m) = caps.get(0) {
            return Some(m.end());
        }
    }
    None
}

fn clean_raw_title(raw: &str) -> String {
    let mut title = extension_re().replace_all(raw, "").to_string();
    while let Some(caps) = caps(leading_group_re(), &title) {
        let Some(group) = caps.get(0) else { break };
        let remaining = title[group.end()..].to_string();
        let following_source = remaining.split(" - ").next().unwrap_or("");
        let following_stripped = strip_metadata_brackets(following_source);
        let following_title = &following_stripped
            [..find_metadata_boundary(&following_stripped).unwrap_or(following_stripped.len())];
        let group_contents = caps.get(1).map(|m| m.as_str()).unwrap_or("");
        if !is_release_metadata(group_contents) && !following_title.chars().any(char::is_alphabetic)
        {
            break;
        }
        title = remaining;
    }
    if let Some(metadata_start) = find_metadata_boundary(&title) {
        title = title[..metadata_start].to_string();
    }
    title = strip_metadata_brackets(&title);
    let suffix = title
        .rsplit_once('-')
        .map(|(_, suffix)| suffix.trim())
        .unwrap_or("")
        .to_string();
    if RELEASE_GROUPS
        .iter()
        .any(|group| group.eq_ignore_ascii_case(&suffix))
    {
        title = title
            .rsplit_once('-')
            .map(|(head, _)| head.to_string())
            .unwrap_or(title);
    }
    let replaced = dot_underscore_re().replace_all(&title, " ").to_string();
    let trimmed = replaced
        .trim_matches(|c| c == ' ' || c == '[' || c == ']' || c == '(' || c == ')')
        .to_string();
    final_cleanup(&trimmed)
}

fn strip_metadata_brackets(value: &str) -> String {
    let mut out = String::new();
    let mut last = 0usize;
    {
        for caps in bracket_re().captures_iter(value).flatten() {
            let Some(whole) = caps.get(0) else { continue };
            out.push_str(&value[last..whole.start()]);
            let contents = (1..=3)
                .filter_map(|index| caps.get(index))
                .map(|m| m.as_str())
                .find(|s| !s.is_empty())
                .unwrap_or("");
            if is_release_metadata(contents) {
                out.push(' ');
            } else {
                out.push(' ');
                out.push_str(contents);
                out.push(' ');
            }
            last = whole.end();
        }
    }
    out.push_str(&value[last..]);
    out
}

fn find_metadata_boundary(value: &str) -> Option<usize> {
    for matched in technical_metadata_re().find_iter(value).flatten() {
        let start = matched.start();
        let suffix = strip_metadata_brackets(&value[start..]);
        let suffix = extension_re().replace_all(&suffix, "").to_string();
        if is_release_metadata(&suffix) {
            return Some(start);
        }
        let stripped = trailing_group_re().replace_all(&suffix, "").to_string();
        if is_release_metadata(&stripped) {
            return Some(start);
        }
    }
    None
}

fn is_release_metadata(value: &str) -> bool {
    let trimmed = value.trim();
    if value.trim().is_empty() || checksum_re().is_match(trimmed).unwrap_or(false) {
        return true;
    }
    let mut remaining = value.to_string();
    for re in [
        technical_metadata_re(),
        audio_channel_re(),
        filesize_re(),
        bitrate_re(),
        web_dl_re(),
        h_codec_re(),
        compound_audio_re(),
        hdr10_plus_re(),
        dolby_vision_re(),
    ] {
        remaining = re.replace_all(&remaining, " ").to_string();
    }
    for re in noise_regexes() {
        remaining = re.replace_all(&remaining, " ").to_string();
    }
    remaining
        .chars()
        .all(|c| c.is_whitespace() || "._-+&[]()".contains(c))
}

fn final_cleanup(title: &str) -> String {
    let value = whitespace_re().replace_all(title, " ").to_string();
    let value = leading_separators_re().replace_all(&value, "").to_string();
    let value = trailing_separators_re().replace_all(&value, "").to_string();
    let value = trailing_dash_re().replace_all(&value, "").to_string();
    value.trim().to_string()
}

pub fn crate_name() -> &'static str {
    "re-media"
}

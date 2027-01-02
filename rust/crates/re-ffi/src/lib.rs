//! The single UniFFI facade of the Rust workspace: every crate's exported symbols live in
//! `librust_re.so` (one dlopen, one STL).
uniffi::setup_scaffolding!();

/// Phase 0 bridge probe: proves the Kotlin -> UniFFI -> Rust round trip.
#[uniffi::export]
pub fn rust_hello() -> String {
    format!("hello from {}", re_m3u::crate_name())
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct M3uEntry {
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

#[derive(uniffi::Enum, Debug, Clone, PartialEq, Eq)]
pub enum M3uOutcome {
    Success { entries: Vec<M3uEntry> },
    Error { message: String },
}

/// Phase 1: pure M3U parsing (raw entries; URL resolution stays in Kotlin).
#[uniffi::export]
pub fn parse_m3u(content: String, max_lines: u32) -> M3uOutcome {
    match re_m3u::parse(&content, max_lines) {
        re_m3u::ParseResult::Success { entries } => M3uOutcome::Success {
            entries: entries
                .into_iter()
                .map(|entry| M3uEntry {
                    resource: entry.resource,
                    title: entry.title,
                    duration: entry.duration,
                    tvg_id: entry.tvg_id,
                    tvg_name: entry.tvg_name,
                    tvg_logo: entry.tvg_logo,
                    group_title: entry.group_title,
                    license_type: entry.license_type,
                    license_key: entry.license_key,
                    user_agent: entry.user_agent,
                })
                .collect(),
        },
        re_m3u::ParseResult::Error { message } => M3uOutcome::Error { message },
    }
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct MediaInfoResult {
    pub title: String,
    pub year: Option<String>,
    pub season: Option<i32>,
    pub episode: Option<i32>,
    pub episode_title: Option<String>,
    pub media_type: String,
    pub episode_end: Option<i32>,
    pub is_episode_ambiguous: bool,
}

/// Phase 2.1: pure release-filename metadata (normalized name in, structured info out).
#[uniffi::export]
pub fn parse_media_info(file_name: String, maximum_year: u32) -> MediaInfoResult {
    let parsed = re_media::parse_file_name(&file_name, maximum_year as i32);
    MediaInfoResult {
        title: parsed.title,
        year: parsed.year,
        season: parsed.season,
        episode: parsed.episode,
        episode_title: parsed.episode_title,
        media_type: parsed.media_type,
        episode_end: parsed.episode_end,
        is_episode_ambiguous: parsed.is_episode_ambiguous,
    }
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct ZipEntryInfo {
    pub name: String,
    pub is_directory: bool,
    pub size: i64,
    pub time: i64,
    pub stored: bool,
    pub local_header_offset: i64,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum ZipError {
    #[error("{message}")]
    Invalid { message: String },
}

/// Foreign-implemented random access for the ZIP central-directory parser.
#[uniffi::export(with_foreign)]
pub trait ZipSource: Send + Sync {
    fn size(&self) -> i64;
    fn read_at(&self, offset: i64, length: i32) -> Option<Vec<u8>>;
}

struct ZipSourceAdapter(std::sync::Arc<dyn ZipSource>);

impl re_media::zip::ZipSource for ZipSourceAdapter {
    fn size(&self) -> i64 {
        self.0.size()
    }

    fn read_at(&self, offset: i64, length: i32) -> Option<Vec<u8>> {
        self.0.read_at(offset, length)
    }
}

/// Phase 2.2: ZIP central-directory entries from any positional byte source.
#[uniffi::export]
pub fn read_zip_central_directory(
    source: std::sync::Arc<dyn ZipSource>,
) -> Result<Vec<ZipEntryInfo>, ZipError> {
    let adapter = ZipSourceAdapter(source);
    match re_media::zip::read_central_directory(&adapter) {
        Ok(entries) => Ok(entries
            .into_iter()
            .map(|entry| ZipEntryInfo {
                name: entry.name,
                is_directory: entry.is_directory,
                size: entry.size,
                time: entry.time,
                stored: entry.stored,
                local_header_offset: entry.local_header_offset,
            })
            .collect()),
        Err(error) => Err(ZipError::Invalid {
            message: error.message,
        }),
    }
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct SubtitleFindRequest {
    pub directory_path: String,
    pub video_file_name: String,
    pub video_path: Option<String>,
    pub language_names: Vec<String>,
    pub country_codes: Vec<String>,
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct SubtitleEntryInfo {
    pub name: String,
    pub path: String,
    pub is_directory: bool,
    pub size: i64,
}

#[derive(uniffi::Record, Debug, Clone, PartialEq, Eq)]
pub struct SubtitleListingInfo {
    pub entries: Vec<SubtitleEntryInfo>,
    pub complete: bool,
}

/// Foreign-implemented directory listing for the subtitle discovery traversal.
#[uniffi::export(with_foreign)]
pub trait SubtitleDirectorySource: Send + Sync {
    fn should_continue(&self) -> bool;
    fn list(&self, path: String, limit: u32) -> SubtitleListingInfo;
}

struct SubtitleSourceAdapter(std::sync::Arc<dyn SubtitleDirectorySource>);

impl re_media::subtitle::SubtitleDirectorySource for SubtitleSourceAdapter {
    fn should_continue(&self) -> bool {
        self.0.should_continue()
    }

    fn list(&self, path: &str, limit: u32) -> re_media::subtitle::SubtitleListing {
        let listing = self.0.list(path.to_string(), limit);
        re_media::subtitle::SubtitleListing {
            entries: listing
                .entries
                .into_iter()
                .map(|entry| re_media::subtitle::SubtitleEntry {
                    name: entry.name,
                    path: entry.path,
                    is_directory: entry.is_directory,
                    size: entry.size,
                })
                .collect(),
            complete: listing.complete,
        }
    }
}

/// Phase 2.3: name-only subtitle discovery (the Kotlin side supplies the directory listings).
#[uniffi::export]
pub fn find_subtitles(
    request: SubtitleFindRequest,
    source: std::sync::Arc<dyn SubtitleDirectorySource>,
) -> Vec<SubtitleEntryInfo> {
    let adapter = SubtitleSourceAdapter(source);
    let request = re_media::subtitle::SubtitleFindRequest {
        directory_path: request.directory_path,
        video_file_name: request.video_file_name,
        video_path: request.video_path,
        language_names: request.language_names,
        country_codes: request.country_codes,
    };
    re_media::subtitle::find_subtitles(&request, &adapter)
        .into_iter()
        .map(|entry| SubtitleEntryInfo {
            name: entry.name,
            path: entry.path,
            is_directory: entry.is_directory,
            size: entry.size,
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hello_round_trip() {
        assert_eq!(rust_hello(), "hello from re-m3u");
    }

    #[test]
    fn parse_m3u_exposes_entries() {
        let outcome = parse_m3u(
            "#EXTM3U\n#EXTINF:-1 tvg-id=\"a\" tvg-name=\"Chan\" group-title=\"G\",My Title\nhttp://example.com/a.m3u8\n"
                .to_string(),
            100,
        );
        match outcome {
            M3uOutcome::Success { entries } => {
                assert_eq!(entries.len(), 1);
                assert_eq!(entries[0].resource, "http://example.com/a.m3u8");
                assert_eq!(entries[0].title.as_deref(), Some("My Title"));
                assert_eq!(entries[0].tvg_id.as_deref(), Some("a"));
                assert_eq!(entries[0].tvg_name.as_deref(), Some("Chan"));
                assert_eq!(entries[0].group_title.as_deref(), Some("G"));
                assert_eq!(entries[0].duration, -1);
            }
            other => panic!("unexpected outcome: {other:?}"),
        }
    }
}

use re_m3u::{parse, ParseResult, RawEntry};

const MAX_LINES: u32 = 1_000_000;

fn entries(content: &str) -> Vec<RawEntry> {
    match parse(content, MAX_LINES) {
        ParseResult::Success { entries } => entries,
        ParseResult::Error { message } => panic!("expected success, got error: {message}"),
    }
}

fn error(content: &str) -> String {
    match parse(content, MAX_LINES) {
        ParseResult::Error { message } => message,
        ParseResult::Success { entries } => panic!("expected error, got {entries:?}"),
    }
}

#[test]
fn missing_extm3u_header_still_parses_urls() {
    let parsed = entries("http://example.com/stream.m3u8\n");
    assert_eq!(parsed.len(), 1);
    assert_eq!(parsed[0].resource, "http://example.com/stream.m3u8");
    assert_eq!(parsed[0].title, None);
    assert_eq!(parsed[0].duration, -1);
}

#[test]
fn extinf_without_url_is_no_valid_media_urls() {
    assert_eq!(
        error("#EXTM3U\n#EXTINF:-1,Only a title\n"),
        "No valid media URLs found in playlist"
    );
}

#[test]
fn extinf_attributes_tvg_group() {
    let content = concat!(
        "#EXTM3U\n",
        "#EXTINF:-1 tvg-id=\"chan.id\" tvg-name='Channel Name' tvg-logo=\"http://logo.png\" ",
        "group-title=\"News\",Title Here\n",
        "http://example.com/live.m3u8\n"
    );
    let parsed = entries(content);
    assert_eq!(parsed.len(), 1);
    let entry = &parsed[0];
    assert_eq!(entry.title.as_deref(), Some("Title Here"));
    assert_eq!(entry.tvg_id.as_deref(), Some("chan.id"));
    assert_eq!(entry.tvg_name.as_deref(), Some("Channel Name"));
    assert_eq!(entry.tvg_logo.as_deref(), Some("http://logo.png"));
    assert_eq!(entry.group_title.as_deref(), Some("News"));
    assert_eq!(entry.duration, -1);
}

#[test]
fn extinf_unquoted_attributes() {
    let content = "#EXTINF:12.5 tvg-id=abc group-title=Sports,Match\nhttp://example.com/a.m3u8\n";
    let parsed = entries(content);
    assert_eq!(parsed[0].duration, 12);
    assert_eq!(parsed[0].tvg_id.as_deref(), Some("abc"));
    assert_eq!(parsed[0].group_title.as_deref(), Some("Sports"));
    assert_eq!(parsed[0].title.as_deref(), Some("Match"));
}

#[test]
fn quoted_comma_in_attributes_is_not_the_title_separator() {
    let content = "#EXTINF:-1 tvg-name=\"a,b\",Real Title, with comma\nhttp://example.com/a.m3u8\n";
    let parsed = entries(content);
    assert_eq!(parsed[0].tvg_name.as_deref(), Some("a,b"));
    assert_eq!(parsed[0].title.as_deref(), Some("Real Title, with comma"));
}

#[test]
fn extinf_without_title_has_no_title() {
    let content = "#EXTINF:-1 tvg-name=\"Fallback\",\nhttp://example.com/a.m3u8\n";
    let parsed = entries(content);
    assert_eq!(parsed[0].title, None);
    assert_eq!(parsed[0].tvg_name.as_deref(), Some("Fallback"));
}

#[test]
fn bom_is_stripped_from_first_line() {
    let content = "\u{FEFF}#EXTM3U\n#EXTINF:-1,BOM title\nhttp://example.com/a.m3u8\n";
    let parsed = entries(content);
    assert_eq!(parsed.len(), 1);
    assert_eq!(parsed[0].title.as_deref(), Some("BOM title"));
}

#[test]
fn utf8_titles_survive() {
    let content = "#EXTM3U\n#EXTINF:-1,قناة الأخبار 日本語\nhttp://example.com/a.m3u8\n";
    let parsed = entries(content);
    assert_eq!(parsed[0].title.as_deref(), Some("قناة الأخبار 日本語"));
}

#[test]
fn hls_manifest_is_rejected() {
    assert_eq!(
        error("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nhttp://example.com/a.m3u8\n"),
        "HLS media manifest must be played directly"
    );
    assert_eq!(
        error("#EXTM3U\n#ext-x-targetduration:10\n"),
        "HLS media manifest must be played directly"
    );
}

#[test]
fn kodi_license_and_vlc_user_agent_are_captured() {
    let content = concat!(
        "#EXTM3U\n",
        "#KODIPROP:inputstream.adaptive.license_type=com.widevine\n",
        "#KODIPROP:inputstream.adaptive.license_key=http://license.example.com/key\n",
        "#EXTVLCOPT:http-user-agent=VLC/3.0\n",
        "#EXTINF:-1,Protected\n",
        "http://example.com/protected.mpd\n"
    );
    let parsed = entries(content);
    assert_eq!(parsed[0].license_type.as_deref(), Some("com.widevine"));
    assert_eq!(
        parsed[0].license_key.as_deref(),
        Some("http://license.example.com/key")
    );
    assert_eq!(parsed[0].user_agent.as_deref(), Some("VLC/3.0"));
}

#[test]
fn comments_blank_lines_and_crlf_are_ignored() {
    let content = "#EXTM3U\r\n\r\n# a comment\r\n#EXTINF:-1,One\r\nhttp://example.com/1.m3u8\r\n\r\n#EXTINF:-1,Two\r\nhttp://example.com/2.m3u8\r\n";
    let parsed = entries(content);
    assert_eq!(parsed.len(), 2);
    assert_eq!(parsed[0].title.as_deref(), Some("One"));
    assert_eq!(parsed[1].title.as_deref(), Some("Two"));
    assert_eq!(parsed[1].duration, -1);
}

#[test]
fn pending_state_resets_between_entries() {
    let content = concat!(
        "#EXTM3U\n",
        "#KODIPROP:inputstream.adaptive.license_type=com.widevine\n",
        "#EXTINF:5 group-title=First,One\n",
        "http://example.com/1.m3u8\n",
        "http://example.com/2.m3u8\n"
    );
    let parsed = entries(content);
    assert_eq!(parsed.len(), 2);
    assert_eq!(parsed[0].duration, 5);
    assert_eq!(parsed[1].duration, -1);
    assert_eq!(parsed[1].title, None);
    assert_eq!(parsed[1].license_type, None);
}

#[test]
fn url_with_option_suffix_is_kept_raw() {
    let parsed = entries("http://example.com/a.m3u8|User-Agent=VLC\n");
    assert_eq!(
        parsed[0].resource,
        "http://example.com/a.m3u8|User-Agent=VLC"
    );
}

#[test]
fn relative_urls_are_left_unresolved() {
    let parsed = entries("#EXTM3U\n#EXTINF:-1,Rel\nstreams/a.m3u8\n");
    assert_eq!(parsed[0].resource, "streams/a.m3u8");
}

#[test]
fn non_playlist_payload_is_rejected() {
    assert_eq!(
        error("<html><body>404</body></html>\n"),
        "URL did not return an M3U playlist"
    );
    assert_eq!(
        error("{\"error\":\"not found\"}\n"),
        "URL did not return an M3U playlist"
    );
    assert_eq!(error("[1, 2, 3]\n"), "URL did not return an M3U playlist");
}

#[test]
fn empty_playlist_is_rejected() {
    assert_eq!(error("   \n\t\n"), "Playlist is empty");
    assert_eq!(error(""), "Playlist is empty");
}

#[test]
fn line_limit_is_enforced() {
    match parse("#EXTM3U\n#EXTINF:-1,One\nhttp://example.com/a.m3u8\n", 1) {
        ParseResult::Error { message } => assert_eq!(message, "Playlist exceeds 1 lines"),
        other => panic!("unexpected {other:?}"),
    }
}

#[test]
fn non_numeric_duration_falls_back_to_minus_one() {
    let parsed = entries("#EXTINF:abc,Title\nhttp://example.com/a.m3u8\n");
    assert_eq!(parsed[0].duration, -1);
    assert_eq!(parsed[0].title.as_deref(), Some("Title"));
}

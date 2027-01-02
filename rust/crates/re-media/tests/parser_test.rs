use re_media::parse_file_name;

#[test]
fn regular_episode() {
    let info = parse_file_name("Dexter.S01E02.1080p.BluRay.mkv", 2027);
    assert_eq!(info.title, "Dexter");
    assert_eq!(info.season, Some(1));
    assert_eq!(info.episode, Some(2));
    assert_eq!(info.media_type, "tv");
    assert_eq!(info.year, None);
}

#[test]
fn regular_movie() {
    let info = parse_file_name("The.Dark.Knight.2008.1080p.BluRay.mkv", 2027);
    assert_eq!(info.title, "The Dark Knight");
    assert_eq!(info.year.as_deref(), Some("2008"));
    assert_eq!(info.media_type, "movie");
    assert_eq!(info.season, None);
    assert_eq!(info.episode, None);
}

#[test]
fn episode_with_title() {
    let info = parse_file_name("Breaking.Bad.S05E16.Felina.720p.mkv", 2027);
    assert_eq!(info.title, "Breaking Bad");
    assert_eq!(info.season, Some(5));
    assert_eq!(info.episode, Some(16));
    assert_eq!(info.episode_title.as_deref(), Some("Felina"));
}

#[test]
fn blank_input_is_empty_movie() {
    let info = parse_file_name("   ", 2027);
    assert_eq!(info.title, "");
    assert_eq!(info.media_type, "movie");
}

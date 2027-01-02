use re_media::subtitle::{
    find_subtitles, SubtitleDirectorySource, SubtitleEntry, SubtitleFindRequest, SubtitleListing,
};
use std::collections::HashMap;

struct MapSource(HashMap<String, Vec<SubtitleEntry>>);

impl SubtitleDirectorySource for MapSource {
    fn should_continue(&self) -> bool {
        true
    }

    fn list(&self, path: &str, limit: u32) -> SubtitleListing {
        SubtitleListing {
            entries: self
                .0
                .get(path)
                .map(|entries| entries.iter().take(limit as usize).cloned().collect())
                .unwrap_or_default(),
            complete: true,
        }
    }
}

fn file(dir: &str, name: &str) -> SubtitleEntry {
    SubtitleEntry {
        name: name.to_string(),
        path: format!("{dir}/{name}"),
        is_directory: false,
        size: 10,
    }
}

#[test]
fn finds_matching_sidecar_subtitles() {
    let root = "/media/show";
    let mut tree = HashMap::new();
    tree.insert(
        root.to_string(),
        vec![
            file(root, "Show.S01E02.mkv"),
            file(root, "Show.S01E02.srt"),
            file(root, "Show.S01E03.srt"),
            file(root, "notes.txt"),
        ],
    );
    let source = MapSource(tree);
    let request = SubtitleFindRequest {
        directory_path: root.to_string(),
        video_file_name: "Show.S01E02.mkv".to_string(),
        video_path: Some(format!("{root}/Show.S01E02.mkv")),
        language_names: vec!["english".to_string()],
        country_codes: vec!["us".to_string()],
    };
    let found = find_subtitles(&request, &source);
    let names: Vec<&str> = found.iter().map(|entry| entry.name.as_str()).collect();
    assert_eq!(names, vec!["Show.S01E02.srt"]);
}

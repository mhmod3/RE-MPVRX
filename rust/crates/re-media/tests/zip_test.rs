use re_media::zip::{dos_to_java_time, read_central_directory, ZipSource};

struct MemorySource(Vec<u8>);

impl ZipSource for MemorySource {
    fn size(&self) -> i64 {
        self.0.len() as i64
    }

    fn read_at(&self, offset: i64, length: i32) -> Option<Vec<u8>> {
        let start = usize::try_from(offset).ok()?;
        let end = start.checked_add(usize::try_from(length).ok()?)?;
        if end > self.0.len() {
            return None;
        }
        Some(self.0[start..end].to_vec())
    }
}

#[test]
fn not_a_zip_archive() {
    let source = MemorySource(vec![0u8; 100]);
    let error = read_central_directory(&source).unwrap_err();
    assert_eq!(error.message, "Not a ZIP archive");
}

#[test]
fn too_short_is_not_a_zip() {
    let source = MemorySource(vec![1, 2, 3]);
    let error = read_central_directory(&source).unwrap_err();
    assert_eq!(error.message, "Not a ZIP archive");
}

#[test]
fn dos_time_is_utc_epoch_millis() {
    // 2023-11-14 22:13:20 UTC → date bits: year=2023 (43), month=11, day=14; time: 22:13:20.
    let date: u16 = ((2023 - 1980) << 9) | (11 << 5) | 14;
    let time: u16 = (22 << 11) | (13 << 5) | (20 / 2);
    assert_eq!(dos_to_java_time(date, time), 1_700_000_000_000);
    assert_eq!(dos_to_java_time(0, time), -1);
}

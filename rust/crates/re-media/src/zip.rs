//! Phase 2.2 — ZIP central-directory reader (mirror of `ZipArchiveMedia.readCentralDirectory`).
//!
//! The random-access I/O stays on the caller's side behind [`ZipSource`] (FileChannel on Android,
//! which also serves SAF `content://` descriptors); this module is the pure byte parsing.

const MAX_ENTRIES: u64 = 100_000;
const MAX_CENTRAL_DIRECTORY_BYTES: u64 = 64 * 1024 * 1024;
const EOCD_SIGNATURE: u32 = 0x0605_4b50;
const EOCD_LENGTH: u64 = 22;
const ZIP64_LOCATOR_SIGNATURE: u32 = 0x0706_4b50;
const ZIP64_LOCATOR_LENGTH: u64 = 20;
const ZIP64_EOCD_SIGNATURE: u32 = 0x0606_4b50;
const ZIP64_EOCD_LENGTH: u64 = 56;
const CENTRAL_HEADER_SIGNATURE: u32 = 0x0201_4b50;
const CENTRAL_HEADER_LENGTH: usize = 46;

pub trait ZipSource {
    fn size(&self) -> i64;
    /// Positional read of `length` bytes at `offset`. `None` means EOF before the full read.
    fn read_at(&self, offset: i64, length: i32) -> Option<Vec<u8>>;
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ZipEntry {
    pub name: String,
    pub is_directory: bool,
    pub size: i64,
    pub time: i64,
    pub stored: bool,
    pub local_header_offset: i64,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ZipParseError {
    pub message: String,
}

impl ZipParseError {
    fn new(message: &str) -> Self {
        Self {
            message: message.to_string(),
        }
    }
}

fn u16_at(bytes: &[u8], index: usize) -> u16 {
    u16::from_le_bytes([bytes[index], bytes[index + 1]])
}

fn u32_at(bytes: &[u8], index: usize) -> u32 {
    u32::from_le_bytes([
        bytes[index],
        bytes[index + 1],
        bytes[index + 2],
        bytes[index + 3],
    ])
}

fn i64_at(bytes: &[u8], index: usize) -> i64 {
    i64::from_le_bytes([
        bytes[index],
        bytes[index + 1],
        bytes[index + 2],
        bytes[index + 3],
        bytes[index + 4],
        bytes[index + 5],
        bytes[index + 6],
        bytes[index + 7],
    ])
}

fn read_fully(
    source: &dyn ZipSource,
    position: i64,
    length: usize,
) -> Result<Vec<u8>, ZipParseError> {
    if position < 0 {
        return Err(ZipParseError::new("Truncated ZIP archive"));
    }
    source
        .read_at(position, length as i32)
        .ok_or_else(|| ZipParseError::new("Truncated ZIP archive"))
}

/// Milliseconds since the Unix epoch, interpreted in UTC so both implementations agree.
pub fn dos_to_java_time(date: u16, time: u16) -> i64 {
    if date == 0 {
        return -1;
    }
    let year = i64::from((date >> 9) & 0x7F) + 1980;
    let month = i64::from((date >> 5) & 0x0F);
    let day = i64::from(date & 0x1F);
    let hour = i64::from((time >> 11) & 0x1F);
    let minute = i64::from((time >> 5) & 0x3F);
    let second = i64::from(time & 0x1F) * 2;
    let days = days_from_civil(year, month, day);
    (days * 86_400 + hour * 3_600 + minute * 60 + second) * 1_000
}

/// Days since 1970-01-01 for a proleptic Gregorian date (Howard Hinnant's algorithm).
fn days_from_civil(year: i64, month: i64, day: i64) -> i64 {
    let y = if month <= 2 { year - 1 } else { year };
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = y - era * 400;
    let mp = if month > 2 { month - 3 } else { month + 9 };
    let doy = (153 * mp + 2) / 5 + day - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468
}

pub fn read_central_directory(source: &dyn ZipSource) -> Result<Vec<ZipEntry>, ZipParseError> {
    let file_size = source.size();
    if file_size < EOCD_LENGTH as i64 {
        return Err(ZipParseError::new("Not a ZIP archive"));
    }
    let tail_length = file_size.min(EOCD_LENGTH as i64 + 0xFFFF) as usize;
    let tail_start = file_size - tail_length as i64;
    let tail = read_fully(source, tail_start, tail_length)?;
    let mut eocd: Option<usize> = None;
    let last_index = tail_length - EOCD_LENGTH as usize;
    for index in (0..=last_index).rev() {
        if u32_at(&tail, index) == EOCD_SIGNATURE
            && index + EOCD_LENGTH as usize + u16_at(&tail, index + 20) as usize <= tail_length
        {
            eocd = Some(index);
            break;
        }
    }
    let eocd = eocd.ok_or_else(|| ZipParseError::new("Not a ZIP archive"))?;

    let mut entry_count = i64::from(u16_at(&tail, eocd + 10));
    let mut directory_size = i64::from(u32_at(&tail, eocd + 12));
    let mut directory_offset = i64::from(u32_at(&tail, eocd + 16));
    let mut directory_end = tail_start + eocd as i64;
    if entry_count == 0xFFFF || directory_size == 0xFFFF_FFFF || directory_offset == 0xFFFF_FFFF {
        let locator_position = directory_end - ZIP64_LOCATOR_LENGTH as i64;
        if locator_position >= 0 {
            let locator = read_fully(source, locator_position, ZIP64_LOCATOR_LENGTH as usize)?;
            if u32_at(&locator, 0) == ZIP64_LOCATOR_SIGNATURE {
                let zip64_position = i64_at(&locator, 8);
                if zip64_position < 0
                    || zip64_position > locator_position - ZIP64_EOCD_LENGTH as i64
                {
                    return Err(ZipParseError::new("Invalid ZIP64 directory"));
                }
                let zip64 = read_fully(source, zip64_position, ZIP64_EOCD_LENGTH as usize)?;
                if u32_at(&zip64, 0) != ZIP64_EOCD_SIGNATURE {
                    return Err(ZipParseError::new("Invalid ZIP64 directory"));
                }
                entry_count = i64_at(&zip64, 32);
                directory_size = i64_at(&zip64, 40);
                directory_offset = i64_at(&zip64, 48);
                directory_end = zip64_position;
            }
        }
    }
    if !(0..=MAX_ENTRIES as i64).contains(&entry_count) {
        return Err(ZipParseError::new("ZIP archive has too many entries"));
    }
    let max_directory_size = directory_end.min(MAX_CENTRAL_DIRECTORY_BYTES as i64);
    if !(0..=max_directory_size).contains(&directory_size) {
        return Err(ZipParseError::new("Invalid ZIP central directory"));
    }

    let directory_start = directory_end - directory_size;
    let directory = read_fully(source, directory_start, directory_size as usize)?;
    let offset_shift = directory_start - directory_offset;
    let mut entries: Vec<ZipEntry> = Vec::with_capacity(entry_count as usize);
    let mut position = 0usize;
    let directory_limit = directory.len();
    while position + CENTRAL_HEADER_LENGTH <= directory_limit
        && u32_at(&directory, position) == CENTRAL_HEADER_SIGNATURE
    {
        if entries.len() as i64 >= MAX_ENTRIES as i64 {
            return Err(ZipParseError::new("ZIP archive has too many entries"));
        }
        let name_length = u16_at(&directory, position + 28) as usize;
        let extra_length = u16_at(&directory, position + 30) as usize;
        let comment_length = u16_at(&directory, position + 32) as usize;
        let name_start = position + CENTRAL_HEADER_LENGTH;
        let next = name_start + name_length + extra_length + comment_length;
        if next > directory_limit {
            return Err(ZipParseError::new("Truncated ZIP central directory"));
        }
        let name =
            String::from_utf8_lossy(&directory[name_start..name_start + name_length]).to_string();
        let mut size = i64::from(u32_at(&directory, position + 24));
        let mut compressed_size = i64::from(u32_at(&directory, position + 20));
        let mut local_header_offset = i64::from(u32_at(&directory, position + 42));
        if size == 0xFFFF_FFFF
            || compressed_size == 0xFFFF_FFFF
            || local_header_offset == 0xFFFF_FFFF
        {
            let mut extra = name_start + name_length;
            let extra_end = extra + extra_length;
            while extra + 4 <= extra_end {
                let id = u16_at(&directory, extra);
                let length = u16_at(&directory, extra + 2) as usize;
                if id == 0x0001 {
                    let mut field = extra + 4;
                    let field_end = (field + length).min(extra_end);
                    if size == 0xFFFF_FFFF && field + 8 <= field_end {
                        size = i64_at(&directory, field);
                        field += 8;
                    }
                    if compressed_size == 0xFFFF_FFFF && field + 8 <= field_end {
                        compressed_size = i64_at(&directory, field);
                        field += 8;
                    }
                    if local_header_offset == 0xFFFF_FFFF && field + 8 <= field_end {
                        local_header_offset = i64_at(&directory, field);
                    }
                    break;
                }
                extra += 4 + length;
            }
        }
        let encrypted = (u16_at(&directory, position + 8) & 1) != 0;
        entries.push(ZipEntry {
            name: name.clone(),
            is_directory: name.ends_with('/') || name.ends_with('\\'),
            size,
            time: dos_to_java_time(
                u16_at(&directory, position + 14),
                u16_at(&directory, position + 12),
            ),
            stored: u16_at(&directory, position + 10) == 0 && !encrypted && compressed_size == size,
            local_header_offset: local_header_offset + offset_shift,
        });
        position = next;
    }
    if (entries.len() as i64) < entry_count {
        return Err(ZipParseError::new("Invalid ZIP central directory"));
    }
    Ok(entries)
}

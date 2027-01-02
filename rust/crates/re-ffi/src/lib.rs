//! The single UniFFI facade of the Rust workspace: every crate's exported symbols live in
//! `librust_re.so` (one dlopen, one STL).
uniffi::setup_scaffolding!();

/// Phase 0 bridge probe: proves the Kotlin -> UniFFI -> Rust round trip.
#[uniffi::export]
pub fn rust_hello() -> String {
    format!("hello from {}", re_m3u::crate_name())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hello_round_trip() {
        assert_eq!(rust_hello(), "hello from re-m3u");
    }
}

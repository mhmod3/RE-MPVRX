# Rust build log — `hybrid-rust`

Dated evidence for every gate run on the `hybrid-rust` branch (plan §6). Local commands and
GitHub Actions runs are recorded with their recorded results; nothing is estimated.

## Gate procedure

| Gate | Where | Command |
|------|-------|---------|
| Rust formatting | CI `rust` job | `cargo fmt --check` |
| Rust lints | CI `rust` job | `cargo clippy --all-targets --locked -- -D warnings` |
| Rust tests | CI `rust` job | `cargo test --workspace --locked` |
| Kotlin unit tests (incl. `rustHello` round trip) | CI `build` job | `./gradlew testStandardDebugUnitTest --build-cache --stacktrace --no-daemon --max-workers=2` |
| Release APK | CI `build` job | `./gradlew assembleStandardRelease -PtargetAbi=arm64-v8a ...` (runs `buildRust` via `preBuild`: cargo-ndk, four ABIs) |
| APK verification | CI `build` job | `apksigner verify --verbose --print-certs` (v2/v3) + `librust_re.so` listing per ABI and inside the APK |
| R8 probe + lambda pin checks | CI `build` job | existing `Probe R8 configuration` / `Verify lambda keep rules` steps |

Local host gates run on the developer machine (Windows, Rust 1.100.1): `cargo fmt --check`,
`cargo clippy --all-targets --locked -- -D warnings`, `cargo test --workspace --locked` — all
green on 2027-01-02 before the push. The device has no Android SDK/JDK 17, so the Android gates
run on GitHub Actions.

## Phase 0 — infrastructure

### 2027-01-02 — Phase 0 complete (CI run `53302874346`, commit `e05ee3c8`)

Workflow run: https://github.com/mhmod3/RE-MPVRX/actions/runs/53302874346 (branch `hybrid-rust`,
triggered by the push). Both jobs green:

| Gate | Result |
|------|--------|
| `cargo fmt --check` | green |
| `cargo clippy --all-targets --locked -- -D warnings` | green |
| `cargo test --workspace --locked` | green (`re-ffi::tests::hello_round_trip`, 1 passed) |
| `./gradlew testStandardDebugUnitTest` | BUILD SUCCESSFUL in 9m 52s (includes `RustBridgeTest`) |
| `./gradlew assembleStandardRelease -PtargetAbi=arm64-v8a` | BUILD SUCCESSFUL in 7m 4s |
| APK | `app/build/outputs/apk/standard/release/app-standard-arm64-v8a-release.apk` — **63,035,779 bytes** (baseline `docs/RE-MPVRX_REVIEW.md`: 62,742,603 bytes → **+293,176 B**) |
| APK signature | `apksigner verify`: `Verifies`; v2 scheme `true`; v3 `false` (same as baseline); 1 signer |
| Packaged native library | `lib/arm64-v8a/librust_re.so` listed inside the APK (373,400 bytes stored) |
| R8 config probe | `rules-file read: YES (marker-rules=4 dontoptimize=1 printconfiguration=1); MPVLib keep: identity; Latch keep: identity` |
| Lambda keep checks | step green (see run job summary for renamed-class counts) |

`librust_re.so` output of `buildRust` (cargo-ndk, release, all four shipped ABIs):

| ABI | Size (bytes) |
|-----|--------------|
| `arm64-v8a` | 585,008 |
| `armeabi-v7a` | 406,332 |
| `x86` | 536,052 |
| `x86_64` | 539,984 |

Baseline for the plan's +8 MB alert threshold: **63,035,779 bytes** (arm64-v8a release APK,
Phase 0).

Notes:
- `cargo-ndk` 4.1.2, NDK `27.3.13750724`, `uniffi` 0.33.0, JNA 5.19.1.
- First run (`53302502372`) failed on two trivial issues fixed in `e05ee3c8`: an invalid Gradle
  `Provider<Directory>.file(...)` call and `rust/crates/re-ffi/src/bin/uniffi-bindgen.rs` being
  swallowed by the `.gitignore` `bin/` rule.
- The Rust workspace adds one crate beyond the plan's list: `re-ffi` is the single UniFFI facade
  that produces `librust_re.so`; domain crates (`re-m3u`, …) stay plain rlibs so every crate's
  symbols ship in one library (§3 single-library rule).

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

## Phase 0 — infrastructure

_Status: pending the first CI run of the `hybrid-rust` branch._

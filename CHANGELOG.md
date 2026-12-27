# Changelog

All notable changes to **VoidUI** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [2.0.0] - 2026-12-26

### Fixed
- **Home screen apps disappearing on startup**: Guarded `AppRepo` with `hasLoaded` tracking and prevented `HomeState.reconcile()` from pruning user apps, folders, or dock icons before the initial full installed-package scan finishes (or during transient empty package broadcasts).
- **Home screen apps moving on their own**:
  - Added a `+2.0px` floating-point tolerance in `LayoutDoctor.maxAllowedRows()` so bottom-row icons are never erroneously evicted due to rounding.
  - Upgraded `LayoutDoctor.validateAndRepair()` to a **two-pass stability-first algorithm** that locks already-valid user placements strictly in place before relocating only genuine conflicts.
  - Stopped `LaunchedEffect` from re-running `LayoutDoctor` on every item count change before app loading completes, and guarded `dropAt()` against stale geometry.
- **Control Center icon legibility**: Replaced aggressive fisheye/chromatic glass distortion on tiles with soft frosted blur and a smoked translucent scrim so white icons stay sharp over light wallpapers.
- **Mobile Data subtitle**: Fixed tile subtitle readout so Mobile Data no longer displays `"Wi-Fi • On"`.

### Changed
- **Default non-tinted original icons**: Changed fresh-launch icon style from Clear Glass (`2`) to crisp, full-color Default (`0`), removed the white sheen wash overlay on style `0`, and added a one-time migration (`voidui_default_nontinted_icons_v1`) for existing installs.
- **Control Center grid**: Balanced non-hero quick toggles into a crisp `4×3` grid (12 tiles, zero orphan rows).
- **Neutral VoidUI identity**: Completed transition to neutral **VoidUI** branding with switchable OS Fusion styles (`Balanced`, `iOS`, `HyperOS`, `ColorOS`, `XOS`) and removed legacy beta theme remnants.

### Added
- **3D Mora Desktop Mate**: Multi-pose 3D companion sprites (`Idle`, `Walk`, `Sit on Dock` with legs dangling, and 2-frame running `Charging Chibi` driven by real `ACTION_BATTERY_CHANGED`).
- **Companion Trigger Modes**: Added `Off`, `Always On`, `Wake Word ("Mora" / "Jarvis")`, and `Hold Search Pill` with an inline `"Hold"` cue.
- **Switchable Roblox Avatar**: 3-angle spin avatar selectable alongside Mora.
- **iOS 18 OLED Calculator**: Pure `#000000` black layout with circular `#A5A5A5` / `#333333` / `#FF9F0A` keys and live expression history.
- **Automated GitHub Release APK workflow**: `.github/workflows/android-release.yml` builds and attaches `VoidUI-<tag>.apk` and SHA-256 checksum to GitHub Releases on version tags or manual dispatch.
- **Unit Test Coverage**: Added `HomeStateStabilityTest` verifying startup reconciliation safety, valid-coordinate locking, and floating-point bottom-row tolerance.

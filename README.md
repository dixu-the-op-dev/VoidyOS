<div align="center">

<img src="app/src/main/res/drawable/img_voidui_mark.png" alt="VoidUI Logo" width="112" height="112" />

# VoidUI · `VoidyOS`

### Flagship Android Launcher · Liquid Glass · 3D Mora Desktop Mate · XArena

<p>
  <strong>Blending iOS precision, HyperOS depth refraction, ColorOS obsidian Fluid Cloud, and XOS App Drawer &amp; Control Center — engineered to stay silky smooth even on 3 GB RAM phones.</strong>
</p>

<p>
  <img src="https://img.shields.io/badge/Repository-VoidyOS-111827?style=for-the-badge&logo=github&logoColor=white" alt="VoidyOS Repository" />
  <img src="https://img.shields.io/badge/Version-2.0.0-0A84FF?style=for-the-badge&logo=android&logoColor=white" alt="Version 2.0.0" />
  <img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Min_SDK-API_26_(Android_8.0)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Min SDK 26" />
  <img src="https://img.shields.io/badge/License-MIT-F59E0B?style=for-the-badge" alt="MIT License" />
</p>

<p>
  <a href="../../releases/latest"><strong>⬇ Download Latest APK</strong></a> •
  <a href="docs/workflows/android-release.yml"><strong>⚙ Release Workflow</strong></a> •
  <a href="../../issues"><strong>🐞 Issues</strong></a>
</p>

<p>
  <a href="#-highlights">Highlights</a> •
  <a href="#-os-fusion-styles">OS Styles</a> •
  <a href="#-3d-mora-desktop-mate">3D Mora Sidekick</a> •
  <a href="#-control-center--liquid-glass">Control Center</a> •
  <a href="#-xarena--built-in-suite">XArena &amp; Apps</a> •
  <a href="#-download--install">Download APK</a> •
  <a href="#-build-from-source">Build</a>
</p>

---

</div>

## ✨ Highlights

| Feature | Description |
| :--- | :--- |
| **Switchable OS Fusion** | Choose between **Balanced**, **iOS**, **HyperOS**, **ColorOS**, and **XOS** styling profiles — accent palettes, dock optics, and motion curves adapt live. |
| **Default Non-Tinted Icons** | Crisp, full-color original app icons are enabled by default (`iconStyle = 0`). Optional **iOS Tinted Glass** and **iOS Clear Glass** modes remain one tap away in Settings. |
| **Rock-Solid Home Grid** | Two-pass stability-first `LayoutDoctor` locks valid user placements and eliminates floating-point row eviction. Startup reconciliation waits for a full package scan before ever pruning missing apps, so icons never disappear or drift. |
| **OriginOS 6 Control Centre** | Translucent frosted-glass Connectivity Hub (`Wi-Fi`, green `Mobile Data`, `Airplane`), Media Player card, split `Vibrate / Mute` pill, `Do Not Disturb` pill, vertical `Volume` & `Brightness` sliders, and a labeled 4×3 circular toggle grid (`VoWiFi`, `Bluetooth`, `Auto-rotate`, `Flashlight`, `Location`, `Personal hotspot`, `Device controls`, `Wallet`, `Quick Share`, `Calculator`, `Ultra Game Mode`, `Scan code`). |
| **Dynamic Bar / Fluid Cloud** | Obsidian-black top-center live capsule supporting media playback, active timers, fast-charge rings, calls, and notification morphing. |
| **3D Mora Desktop Mate** | Multi-pose animated 3D companion modeled after Mora (idle, dock-walking, sitting on the dock with dangling legs, and a 2-frame running chibi while charging), plus a switchable 3-angle Roblox avatar. |
| **Wake-Word & Voice AI** | Functional on-device trigger pipeline supporting **Mora** & **Jarvis** wake words, **Always On**, and **Hold Search Pill** activation modes. |
| **Redmagic-Inspired XArena** | Console-style game space with poster carousel, live Radar auto-detection, **Standard / XBoost** vs. **Esports** modes, and an in-game AI orb. |
| **XOS App Drawer** | Fast-scroll A–Z rail, horizontal category buckets, instant search, smart folders, app lock (PIN / Biometric), and custom icon/label overrides. |
| **iOS 18 OLED Built-in Suite** | Pure `#000000` OLED Calculator with circular `#A5A5A5` / `#333333` / `#FF9F0A` keys and live expression history, alongside Clock, Calendar, Notes, Weather, Gallery, Compass, Recorder, Contacts, and Dialer. |
| **3 GB RAM Engineered** | Adaptive performance tiering, zero idle polling loops, bounded bitmap icon caching, and safe `DisplayManager` / `Bitmap` lifecycle management. |

---

## 🎨 OS Fusion Styles

Switch your entire launcher aesthetic instantly from **Settings → OS Style**:

| Style | Dock & Glass Optics | Signature Feel |
| :--- | :--- | :--- |
| **Balanced** *(Default)* | Soft frosted Liquid Glass | Blended flagship daily-driver aesthetic with neutral accents. |
| **iOS** | Crisp translucent pill & dock | Clean symmetry, smooth springs, pure `#000000` OLED utilities. |
| **HyperOS** | Layered depth refraction | Bold wallpaper depth layering and elevated card polish. |
| **ColorOS** | Obsidian Fluid Cloud capsule | Rich dark contrast and fluid live-event capsule morphing. |
| **XOS** | High-clarity frosted tiles | Signature category App Drawer, 4×3 Control Center, and XArena. |

---

## 🎀 3D Mora Desktop Mate

**Mora** lives directly on your desktop like a mobile Desktop Mate — draggable, interactive, and reactive to your real battery charging state (`ACTION_BATTERY_CHANGED`). Switch seamlessly between **Mora** and the **3-Angle Roblox Avatar** at any time.

<div align="center">

| Idle | Walking on Dock | Sitting on Dock | Charging Chibi (Frame A) | Charging Chibi (Frame B) |
| :---: | :---: | :---: | :---: | :---: |
| <img src="app/src/main/res/drawable/img_mora_3d_idle.png" alt="Mora 3D Idle" height="160" /> | <img src="app/src/main/res/drawable/img_mora_3d_walk.png" alt="Mora 3D Walking" height="160" /> | <img src="app/src/main/res/drawable/img_mora_3d_sit.png" alt="Mora 3D Sitting on Dock" height="160" /> | <img src="app/src/main/res/drawable/img_mora_chibi_run_a.png" alt="Mora Chibi Charging Frame A" height="120" /> | <img src="app/src/main/res/drawable/img_mora_chibi_run_b.png" alt="Mora Chibi Charging Frame B" height="120" /> |

<br />

| Roblox Front | Roblox Side | Roblox Back |
| :---: | :---: | :---: |
| <img src="app/src/main/res/drawable/img_sidekick_roblox_front.jpg" alt="Roblox Avatar Front" height="140" /> | <img src="app/src/main/res/drawable/img_sidekick_roblox_side.jpg" alt="Roblox Avatar Side" height="140" /> | <img src="app/src/main/res/drawable/img_sidekick_roblox_back.jpg" alt="Roblox Avatar Back" height="140" /> |

</div>

### Activation Modes
- **Always On** — Companion roams, walks, and sits on the dock continuously.
- **Wake Word (`"Mora"` / `"Jarvis"`)** — Listens for your wake phrase via the built-in voice matcher when microphone permission is granted.
- **Hold Search Pill** — Press and hold the dock search bar (labeled with a subtle `"Hold"` cue) to summon your companion instantly.
- **Off** — Zero visual or listener overhead.

---

## 🎛 Control Centre & Liquid Glass

- **OriginOS 6 Milky Frosted Glass**: Soft translucent blur with zero fisheye or rainbow distortion and a delicate luminous hairline rim lets your wallpaper glow cleanly through every card while keeping white icons & labels razor-sharp.
- **Iconic Layout**: Top `2×2` Connectivity Hub + Media Player card, asymmetric split `Vibrate / Mute` + `Do Not Disturb` pills beside tall white-fill vertical `Volume` (blue speaker) and `Brightness` (auto-sun) sliders, and 12 labeled circular quick toggles (`4×3`).
- **Liquid Glass Studio**: Fine-tune blur, opacity, corner radius, rim highlights, and per-slot presets (Dock, Control Centre, Cards, Keys, Dynamic Bar).
- **Depth Wallpaper Engine**: Optional ML Kit subject-segmentation layering places the lock/home clock cleanly behind wallpaper subjects, with automatic memory-safe downsampling.

---

## 🎮 XArena & Built-in Suite

- **XArena Game Lobby**: Horizontal poster carousel with real installed-game discovery (`XosGameRadar`), 2-mode switcher (**Standard / Default XBoost** vs. **Esports Mode**), and quick launch controls.
- **Widgets & Smart Stacks**: Solid-by-default crisp widgets with optional per-widget Liquid Glass opt-in, resize/move editing gestures, and drag-to-stack Smart Stacks.
- **iOS 18 OLED Calculator & Utilities**: Built-in pure-black calculator, Notes, Calendar, Weather, Clock, Gallery, Compass, Recorder, Contacts, and Dialer.
- **Backup & Restore**: Export and restore launcher configuration, icons, layout coordinates, and folders locally.

---

## 📲 Download & Install

1. Open the **[Releases](../../releases)** tab of this repository.
2. Download the latest **`VoidyOS-vX.Y.Z.apk`** (and optional `.sha256` checksum).
3. On your Android device (Android 8.0 / API 26 or newer), allow *Install unknown apps* for your browser or file manager and install the APK.
4. Press Home and select **VoidUI** as your default launcher.

> **Automated APK Releases**: Pushing any version tag such as `v2.0.0` (or clicking **Run workflow** on **`VoidUI Release APK`** in the **Actions** tab) automatically builds the APK, generates its SHA-256 checksum, and attaches both files to a new GitHub Release.

---

## 🛠 Build from Source

### Prerequisites
- **JDK 17** (Temurin recommended)
- **Android SDK** with API 35/36 build tools (`ANDROID_SDK_ROOT` set)
- **Gradle Wrapper** (included)

### Commands

```bash
# Clone the VoidyOS repository
git clone <your-VoidyOS-repo-url>
cd VoidyOS

# Build the debug APK
./gradlew assembleDebug

# Output APK location:
# app/build/outputs/apk/debug/app-debug.apk

# Run local JVM / Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

### Publishing the APK to GitHub Releases

Ready-to-use workflow templates are included under `docs/workflows/` (stored there so initial pushes don't require GitHub's `workflow` OAuth scope):
1. On GitHub, open **`VoidyOS` → Add file → Create new file**, name it **`.github/workflows/android-release.yml`**, and paste the contents of [`docs/workflows/android-release.yml`](docs/workflows/android-release.yml).
2. Open the **Actions** tab → **`VoidUI Release APK`** → **Run workflow** (keep `tag_name: v2.0.0`).
3. GitHub Actions automatically builds `VoidyOS-v2.0.0.apk`, generates its `.sha256` checksum, and attaches both files directly to your **[Releases](../../releases)** page!

Or trigger automatically on future updates by pushing a tag:
```bash
git tag v2.0.0
git push origin v2.0.0
```

---

## 🏗 Project Architecture

```text
app/src/main/java/com/xos20/launcher/
├── XosLauncherUi.kt          # Home grid, AppRepo, IconStore, HomeState, Settings, Dock wiring
├── XosLayoutDoctor.kt        # Two-pass stability-first grid & Dock Safe Zone validator
├── XosAdaptiveShell.kt       # Window size classes, compact/medium/expanded geometry & safe zone
├── XosControlCenterV2.kt     # Frosted XOS + Redmagic Control Center (4×3 grid + sliders)
├── XosIosDock.kt             # Translucent iOS dock & Hold-Search companion trigger cue
├── XosSidekickAi.kt          # 3D Mora multi-pose Desktop Mate, charging chibi & Roblox avatar
├── XosCustomApps.kt          # Built-in suite including iOS 18 OLED Calculator
├── XosBackupRestore.kt       # JSON layout/config export & import
├── jarvis/                   # Wake-word matcher (Mora / Jarvis), voice loop & launcher bridge
└── liquidglass/              # Optical glass config, presets, blur/scrim engine & Studio UI
```

---

## 🔐 Permissions & Limitations

| Permission | Purpose | Honest Limitation |
| :--- | :--- | :--- |
| `QUERY_ALL_PACKAGES` | Enumerate installed apps for Home, Drawer & XArena | Required for Android 11+ launchers. |
| `POST_NOTIFICATIONS` | Launcher status & reminder notifications | Runtime prompt required on Android 13+. |
| `RECORD_AUDIO` | Wake-word detection (`Mora` / `Jarvis`) & voice input | Only active when wake-word or voice trigger is enabled. |
| `CAMERA` | Flashlight torch toggle & camera shortcut | Does not capture photos in background. |
| `ACCESS_WIFI_STATE` / `ACCESS_NETWORK_STATE` | Accurate Wi-Fi / Mobile Data status badges | Read-only state queries where restricted by OEMs. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Dynamic Bar & launcher notification shade sync | Optional; requires user toggle in Notification Access. |
| `BIND_ACCESSIBILITY_SERVICE` | Dynamic Bar camera-cutout positioning & app exclusion | Optional; strictly user-enabled in Accessibility settings. |
| `FOREGROUND_SERVICE` | Active local file-sharing & live session services | Runs only while an active feature session is open. |

> *Honest note*: Third-party Android launchers cannot replace OEM system-level quick settings or lock-screen security outside the launcher. VoidUI's Control Center, Notification Shade, and Dynamic Bar operate as responsive launcher overlays and optional user-granted services.

---

## 🗺 Roadmap

- [x] Neutral **VoidUI** branding & switchable OS Fusion styles
- [x] Default crisp non-tinted icons (`iconStyle = 0`) with one-time migration
- [x] Stability-first `LayoutDoctor` & guarded `AppRepo` startup reconciliation
- [x] Frosted 4×3 XOS Control Center with readable glass scrim
- [x] 3D **Mora** multi-pose Desktop Mate (Idle, Walk, Sit on Dock, Charging Chibi)
- [x] Automated GitHub Actions APK Release workflow
- [ ] Optional signed release keystore pipeline for Play/F-Droid style updates
- [ ] Expanded widget theme packs & community backup gallery

---

## 🤝 Contributing & Security

- Contributions are welcome! See **[CONTRIBUTING.md](CONTRIBUTING.md)** for branch, code style, and PR guidelines.
- Found a bug or want to request a feature? Use the templates in **`.github/ISSUE_TEMPLATE/`**.
- To report a security issue responsibly, please review **[SECURITY.md](SECURITY.md)**.

---

## 📄 License

Released under the **[MIT License](LICENSE)**.

<div align="center">
  <sub>Built with Kotlin, Jetpack Compose, and Material 3 · Designed for smoothness from 3 GB RAM phones to flagships.</sub>
</div>

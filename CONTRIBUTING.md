# Contributing to VoidUI

Thank you for helping improve **VoidUI**!

## Development Setup
1. Install **JDK 17** and **Android SDK** (API 35/36).
2. Clone the repo and open in Android Studio or build from CLI:
   ```bash
   ./gradlew assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
3. Never commit `local.properties`, `.env`, keystores, or build outputs.

## Guidelines
- Write Kotlin + Jetpack Compose with Material 3 tokens (`MaterialTheme.colorScheme`).
- Keep interactive touch targets at least `48.dp × 48.dp` and provide meaningful `contentDescription` labels.
- Prioritize **3 GB RAM smoothness**: avoid idle polling loops and unbounded bitmap allocations.
- Keep `HomeState` and `LayoutDoctor` changes covered by JVM/Robolectric tests.
- Every user-facing feature must work with real Android APIs or honestly communicate OS restrictions.

## Submitting a Pull Request
1. Create a focused branch (`fix/home-grid-lock`, `feat/new-widget`, etc.).
2. Verify `./gradlew assembleDebug` and relevant unit tests pass.
3. Describe what changed, why, and include screenshots for UI tweaks.

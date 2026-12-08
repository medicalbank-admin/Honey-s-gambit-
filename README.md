# Honey's Gambit

**Love at first checkmate.**

Honey's Gambit is a native **Android application** built with Kotlin and Jetpack Compose.

## Current Android build

- Application ID: `com.honeysgambit.app`
- Version: `1.5.0`
- Minimum Android: API 24 (Android 7.0)
- UI: Jetpack Compose + Material 3
- Chess rules: Chesslib legal move engine
- Build: GitHub Actions generates a debug APK on pushes to `main`

## Gameplay currently implemented

- Local two-player chess on one device.
- Legal move validation and available-move indicators.
- Check, checkmate, stalemate and draw status.
- Castling, en passant and promotion supported by the chess rules engine.
- Board flip, new game, move history and undo with chess-clock restoration.
- Local chess clocks with 3, 5, 10 and 15-minute presets; the active clock starts after the first move and time expiration ends the game.
- Premium midnight, ivory and champagne-gold visual direction.

## Download the Android APK

1. Open the repository's **Actions** tab.
2. Select the latest successful **Honey's Gambit Android Build** run.
3. Scroll to **Artifacts** and download `honeys-gambit-debug-apk`.
4. Extract the ZIP and install the APK on your Android device. Android may ask you to allow installation from your browser or file manager.

The debug APK is for testing. A signed release build and Play Store publication are separate steps.

## Roadmap

1. Full algebraic move notation, promotion selection and improved board presentation.
2. Additional time controls and increment modes.
3. Stockfish-powered AI opponents and difficulty settings.
4. Game replay, analysis and puzzles.
5. Online accounts, friend challenges, matchmaking, ratings, tournaments and leaderboards.

This project is under active development. Features listed in the roadmap are not yet implemented.


## Android release build and signing

GitHub Actions now builds the **release variant**. Until a permanent signing key is configured, the workflow labels its output as an unsigned release APK; Android will not install that APK as a normal app. Do not distribute an unsigned build as a finished release.

To enable installable, update-safe signed releases, add these four repository Actions secrets under Settings → Secrets and variables → Actions:
- `ANDROID_KEYSTORE_BASE64`: Base64 text of your private JKS/keystore file
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Keep the keystore and passwords private and backed up. The same keystore must be used for every future update. Never commit the keystore into this public repository.

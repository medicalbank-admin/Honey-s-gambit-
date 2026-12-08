# Honey's Gambit

**Love at first checkmate.**

Honey's Gambit is an **Android application**, built natively with Kotlin and Jetpack Compose. It is not a website.

## Android project

- Application ID: `com.honeysgambit.app`
- Minimum Android: API 24 (Android 7.0)
- UI: Jetpack Compose + Material 3
- Build system: Gradle / Android Gradle Plugin

## Build

Open this repository in Android Studio, allow Gradle sync, then choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

GitHub Actions checks the Android debug build on every push to `main`.

## Product roadmap

1. Native Android chessboard and premium Honey's Gambit design.
2. Complete chess rules, legal move validation, castling, en passant, promotion, check and checkmate.
3. Stockfish-powered AI opponents and difficulty settings.
4. Chess clocks, game history, analysis and puzzles.
5. Online accounts, friend challenges, matchmaking, ratings, tournaments and leaderboards.

The current Android screen is an early visual and interaction prototype. Its board tap interaction is **not yet a complete chess rules engine**; full legal chess gameplay is the next required implementation step.

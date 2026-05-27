# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Android AI chat client built with Jetpack Compose. Supports multiple API providers (DeepSeek as default), streaming SSE responses, document parsing, and Markdown rendering.

## Build & Run

```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Run tests
./gradlew test

# Run single test class
./gradlew test --tests "com.example.myapp.ExampleUnitTest"

# Install on connected device/emulator
./gradlew installDebug
```

## Architecture

Single-module Android app (`app/`) using Jetpack Compose for UI.

**Key files in `app/src/main/java/com/example/myapp/`:**
- `MainActivity.kt` - Entry point, loads config from SharedPreferences, renders `ChatScreen`
- `Screens.kt` - Main UI (~248KB), contains all Compose screens including chat, settings, history
- `ApiService.kt` - OkHttp-based API client with SSE streaming to OpenAI-compatible endpoints
- `Models.kt` - Data models (`ChatMessage`, `ChatSession`, `ApiProvider`, `AppConfig`, etc.) and persistence functions
- `DocumentParser.kt` - Office document parsing (docx/xlsx/pptx) via Apache POI
- `TableFullscreenActivity.kt` - Fullscreen table viewer

**Data flow:**
- SharedPreferences stores all state (sessions, config, providers) serialized as JSON via Gson
- `ChatSession` uses Compose `mutableStateOf`/`mutableStateListOf` for reactive UI updates
- API calls use OkHttp with coroutine-based streaming (`streamChat` function)

**Dependencies:**
- OkHttp for networking
- Gson for JSON serialization
- Markwon for Markdown rendering (with LaTeX, tables, strikethrough extensions)
- Jsoup for HTML parsing
- Apache POI for Office document support

## Key Patterns

- All persistence goes through `SharedPreferences` with Gson serialization
- Streaming API responses use SSE (Server-Sent Events) parsing in `ApiService.kt`
- UI state is managed via Compose state (`remember`, `mutableStateOf`) rather than ViewModel
- Theme system supports multiple presets and dark mode via `AppConfig.themeId`

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Android AI chat client built with Jetpack Compose. Supports multiple API providers (DeepSeek as default), streaming SSE responses, document parsing, and Markdown rendering. UI language is Chinese.

## Build & Run

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew assembleRelease        # Build release APK
./gradlew test                   # Run unit tests
./gradlew test --tests "com.example.myapp.ExampleUnitTest"  # Single test class
./gradlew installDebug           # Install on connected device/emulator
```

- Gradle 8.0, AGP 8.1.1, Kotlin 1.8.10, Compose compiler 1.4.3
- compileSdk/targetSdk 33, minSdk 26
- Repository mirrors configured for China (Alibaba, Huawei, Tencent, NetEase)

## Architecture

Single-module Android app (`app/`) — no ViewModel, no DI, no Room. All state is managed via Compose `mutableStateOf` directly in composables. All persistence goes through `SharedPreferences` with Gson serialization.

**Source files in `app/src/main/java/com/example/myapp/`:**

| File | Lines | Purpose |
|---|---|---|
| `Screens.kt` | ~6200 | Monolithic UI — all Compose screens, dialogs, and rendering components |
| `Models.kt` | ~530 | Data models, persistence functions, preset/theme definitions |
| `ApiService.kt` | ~490 | OkHttp API client with SSE streaming, web search, page fetching |
| `DocumentParser.kt` | ~190 | Office document parsing (docx/xlsx/pptx) via Apache POI |
| `TableFullscreenActivity.kt` | ~335 | Landscape fullscreen table viewer |
| `MainActivity.kt` | ~30 | Entry point, loads config, renders `ChatScreen` |

**Key screens in `Screens.kt`:**
- `ChatScreen` (line ~212) — main screen orchestrating chat, sidebar, settings
- `MessageBubble` (line ~3109) — message rendering with Markdown, code blocks, tables
- `RolePresetSelectorDialog` (line ~5466) — preset picker
- `RolePresetManagerDialog` (line ~5607) — custom preset CRUD
- `SettingsDrawer` (line ~4158) — settings panel

**Data flow:**
- `SharedPreferences` stores all state (sessions, config, providers, presets) as JSON via Gson
- `ChatSession` uses `mutableStateOf`/`mutableStateListOf` for reactive UI
- `ChatSessionDto` / `toDto()` / `toSession()` handles serialization round-trips
- API calls use OkHttp with coroutine-based SSE streaming (`streamChat`)

**Preset system:**
- `PresetTemplate` — structured role definition with `buildSystemPrompt()` that concatenates non-empty fields
- `builtInRolePresets` — 30+ built-in presets in `Models.kt`
- Custom presets saved to SharedPreferences key `"role_presets"`, loaded via `loadCustomPresets()`
- Legacy migration from `_LegacyRolePreset` format handled automatically

**Theme system:**
- 6 `ThemePreset` entries (purple, ocean, emerald, amber, twilight, charcoal)
- `MyAppTheme` in `ui/theme/Theme.kt` builds Material3 `ColorScheme` from `AppConfig`
- Supports dynamic colors (Android 12+) and custom status bar color

## Key Dependencies

- OkHttp 4.12.0 — networking
- Gson 2.10.1 — JSON serialization
- Markwon 4.6.2 — Markdown rendering (LaTeX, tables, strikethrough)
- Jsoup 1.17.2 — HTML parsing
- Apache POI 5.2.5 — Office document support
- KaTeX (bundled in `assets/katex/`) — LaTeX rendering in WebView

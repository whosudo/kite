# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Android AI chat client built with Jetpack Compose. Supports multiple API providers (DeepSeek as default), streaming SSE responses, document parsing, and Markdown rendering. UI language is Chinese.

## Build & Run

**This project builds inside WSL2 (distro `archlinux`), not on Windows.** The Windows host has no JDK, no Android SDK, and no Gradle cache, so `gradlew.bat` fails immediately there; the only complete toolchain lives in WSL. Always drive builds through `wsl -d archlinux`, never from PowerShell/CMD.

```bash
# Preferred: the wrapper scripts set up the whole toolchain themselves
wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_build.sh          # assembleDebug
wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_build_release.sh  # assembleRelease (R8 + resource shrinking)

# Any other Gradle task: replicate the environment manually
wsl -d archlinux -- bash -lc '
  export JAVA_HOME=/home/sugar/jdk17
  export PATH="$JAVA_HOME/bin:$PATH"
  export ANDROID_HOME=/home/sugar/Android/Sdk
  cd /mnt/e/1mycode/Myapp
  bash ./gradlew test --console=plain   # or: assembleDebug, installDebug, lint, ...
'
```

WSL toolchain facts:

- Project path inside WSL: `/mnt/e/1mycode/Myapp` (i.e. Windows `E:\1mycode\Myapp`)
- JDK: `/home/sugar/jdk17` — Temurin OpenJDK 17.0.9
- Android SDK: `/home/sugar/Android/Sdk` — platforms `android-33/34/35`, build-tools `33.0.1/34.0.0`, plus `platform-tools`, `cmdline-tools`, `licenses`
- Gradle user home: `/home/sugar/.gradle` (~4.2 GB, already contains the `gradle-8.0-bin` distribution)
- `gradlew.bat` exists in the repo but is dead weight on this machine until a Windows JDK + SDK are installed

### `local.properties` SDK-path swap

`local.properties` is gitignored, and its `sdk.dir` must point at the WSL SDK:

- Both build scripts rewrite it to `sdk.dir=/home/sugar/Android/Sdk` for the duration of the build, copying the previous content to `local.properties.winbak` and restoring it via `trap restore EXIT`.
- Current state: the file holds the WSL path because an earlier build's restore did not complete. If a Windows toolchain is ever added, reset it to the Windows form (`sdk.dir=C\:\\Android\\Sdk`).
- If a build is killed mid-run, check for a leftover `local.properties.winbak` and restore it by hand.

### Build outputs

- `app/build/outputs/apk/debug/app-debug.apk` (~35 MB)
- `app/build/outputs/apk/release/app-release.apk` (~7 MB, signed with `app/release.keystore`)
- `adb` is not on PATH inside WSL; the binary is at `/home/sugar/Android/Sdk/platform-tools/adb` (v37.0.0). WSL2 has no USB passthrough by default, so deploying to a phone normally means `adb connect <ip>:5555` or sideloading the APK manually.

### Toolchain versions

- Gradle 8.0, AGP 8.1.1, Kotlin 1.8.10, Compose compiler 1.4.3
- compileSdk/targetSdk 33, minSdk 26
- Repository mirrors configured for China (Alibaba, Huawei, Tencent, NetEase); the Gradle wrapper distribution also comes from the Tencent mirror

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

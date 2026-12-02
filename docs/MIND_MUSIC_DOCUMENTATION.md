# MIND MUSIC — Architecture, Setup, Audit & Roadmap Documentation

## 1. Architecture Overview
MIND MUSIC implements a modular Clean Architecture + MVVM design:
- **`domain/`**: Unified `MusicProvider` contract, `MusicTrack`, `Playlist`, `PlaybackState`, `EqualizerState`, `YouTubeCategory`, and `LicensedProviderState`.
- **`core/designsystem/`**: Dual **Obsidian Black** (`#080A0D` / `#70D6D0` / `#8B86E8`) and **Porcelain White** (`#F2F3F5` / `#277E80` / `#7168B5`) skeuomorphic design system with `Space Grotesk`, `Plus Jakarta Sans`, and `JetBrains Mono`, `SkeuoPanel`, `SkeuoPhysicalButton`, and interactive `RotaryVolumeKnob`.
- **`core/database/`**: Normalized Room database (`tracks`, `playlists`, `playlist_tracks`, `favorites`, `search_history`, `playback_history`, `equalizer_presets`, `excluded_folders`) with foreign keys, unique indices, and explicit non-destructive migrations (`MIGRATION_1_2`).
- **`core/preferences/`**: DataStore Preferences persisting theme mode, visual deck mode, visualizer mode, playback resumption state, equalizer contour, and YouTube region (`BD` default).
- **`core/security/`**: `WebViewSecurityPolicy` (allowlisted YouTube embed origins, blocks `youtube.com/watch` and external redirects) and `CredentialStatusProvider` (redacted logging, HTTPS-only backend URL validation).
- **`playback/`**: Media3 `ExoPlayer` + `MediaSessionService` (`MindMusicService`), audio focus, becoming-noisy handling, lock-screen & Bluetooth controls, `AudioEffectsController` (`Equalizer`, `BassBoost`, optional session `Visualizer`), and `PlaybackCoordinator`.
- **`providers/`**: `LocalMusicProvider` (MediaStore + SAF), `YouTubeMusicProvider` (YouTube Data API v3 + backend proxy, debounced search, pagination, deduplication, TTL cache), and `AppleMusicProvider` (honest MusicKit backend status & catalog proxy).
- **`backend/`**: Node.js + TypeScript + Express + Zod + Helmet + rate-limit REST proxy for keeping YouTube/Apple credentials server-side.

## 2. Build & Installation Instructions
1. Open the project in Android Studio (AGP 9.1.1, Compile/Target SDK 36, Min SDK 24) or build from CLI with `gradle assembleDebug`.
2. Run unit & Robolectric tests with `gradle :app:testDebugUnitTest`.
3. Install `app/build/outputs/apk/debug/app-debug.apk` on Android 7.0+ (API 24+) devices.

## 3. API & Backend Setup Instructions
### Option A — Deploy the Included Backend (Recommended for Production)
1. `cd backend && npm install`
2. Copy `backend/.env.example` to `backend/.env` and set `YOUTUBE_API_KEY` (and optionally `APPLE_TEAM_ID`, `APPLE_KEY_ID`, `APPLE_PRIVATE_KEY_BASE64`).
3. Deploy to Render, Railway, Cloud Run, or Fly.io over HTTPS (`npm run build && npm start`).
4. Enter your HTTPS backend URL in **Settings → Discovery & API → HTTPS Backend URL** (or set `MIND_MUSIC_BACKEND_URL` in AI Studio Secrets).

### Option B — Prototype Mode via AI Studio Secrets
1. Set `YOUTUBE_API_KEY` in the **Secrets panel in AI Studio** (do not commit `.env`).
2. Local music playback, playlists, favorites, equalizer, and dual themes work 100% offline with zero keys required.

## 4. Audit & Bug-Fix Notes (Initial Build vs Template)
- Replaced placeholder `"My Application"` identity (`metadata.json`, `settings.gradle.kts`, `strings.xml`, `applicationId`) with unique `com.aistudio.mindmusic.k7m2px` and `MIND MUSIC`.
- Replaced default green Android launcher icon with custom Hi-Fi vinyl/waveform adaptive vector + multi-density PNGs.
- Hardened `AndroidManifest.xml` (`usesCleartextTraffic="false"`, `allowBackup="false"`, `foregroundServiceType="mediaPlayback"`, scoped `READ_MEDIA_AUDIO` / `maxSdkVersion=32` `READ_EXTERNAL_STORAGE`).
- Hardened YouTube playback using official YouTube IFrame API inside a lifecycle-aware WebView with `allowFileAccess=false`, `allowContentAccess=false`, `MIXED_CONTENT_NEVER_ALLOW`, and external redirect blocking.

## 5. Known Limitations & Provider Compliance
- **YouTube Playback**: Uses the official YouTube IFrame Player API strictly in foreground UI. Audio extraction, MP3 conversion, ad-bypassing, and hidden background YouTube playback are intentionally prohibited.
- **Apple MusicKit Streaming**: Apple MusicKit for Android is distributed as a proprietary `.aar` requiring an Apple Developer Program membership and an active Apple Music subscriber token. Until linked and authorized, MIND MUSIC transparently displays setup requirements without fabricating playback.
- **Live FFT Visualizer**: Android's `Visualizer` API requires session permissions that vary by OEM; when unavailable or during YouTube embedded playback, the UI switches to a clearly labeled `PLAYBACK MOTION` indicator rather than claiming live FFT capture.

## 6. Future Development Roadmap
- **Phase 1–2 (Completed)**: Offline local MediaStore/SAF library, Media3 `MediaSessionService`, Dual Themes, Skeuomorphic Now Playing, Native YouTube Discovery, Secured Official Embedded Player, Equalizer & Visualizers.
- **Phase 3 (Optional Licensed SDK)**: Bundle official Apple MusicKit Android `.aar` when Apple Developer credentials are provisioned.
- **Phase 4 (Advanced Analytics & Smart Library)**: Optional local-only listening statistics dashboards, smart duplicate audio cleanup, and custom crossfade DSP renderer.

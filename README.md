# 1Day

**English** · [中文](README.zh-CN.md)

**Film a few 2-second clips a day, share them in a room with friends, and stitch a vlog on your iPhone.**

1Day is a native iOS video diary (SwiftUI + AVFoundation). Tap once to record 2-second clips in a camcorder-style frame, keep them in your own dated diary or share a room with friends, and render a finished MP4 locally without sending personal footage to a render server.

[Website](https://1day.cassieliang.com) · [中文官网](https://1day.cassieliang.com/zh) · [App Store](https://apps.apple.com/app/id6794565199) · [Release notes](https://1day.cassieliang.com/updates)

<p align="center">
  <img src="landing-page/public/assets/app-theme-en.png" width="230" alt="Choose a theme in the 1Day app">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-friends-en.png" width="230" alt="A shared room with demo participants in 1Day">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-film-en.png" width="230" alt="The finished film in 1Day">
</p>

Captured from an isolated iOS Simulator build. Illustrated scenes and shared participants are demo data, not live user footage.

## What it does

- **Camcorder-style capture**: Tap once to film 2-second clips with REC, date, and border filmed into the video. Supports 0.5x/1x/2x zoom, landscape capture, and front-and-back picture-in-picture with a movable, resizable window.
- **Dated rooms with friends**: Create a room and invite friends with a 6-character code. Clips are grouped by date at the top of the room and displayed uncropped; tap an avatar for today's clips, long-press for all of theirs, double-tap to nudge, double-tap a clip for a heart, long-press for reactions, and chat with APNs push notifications.
- **Personal diary ("Mine")**: Clips stay on your iPhone, organized by day with a calendar picker and daily mood entries.
- **On-device vlog & "Pick for me"**: `VideoStitcher` assembles clips locally on iPhone with original sound, music, both, or recorded voiceover. Optional AI "Pick for me" selects clips and suggests a title using only timestamps and captions—never video.
- **Bilingual & account control**: Full English and Simplified Chinese UI. Sign in with Apple or Google keeps rooms across devices; leaving a room or deleting an account removes the corresponding cloud records.

> **Release status**: **1.6** is live on the [App Store](https://apps.apple.com/app/id6794565199) (approved December 3, 2026). Active development on `main` is on **1.6.1 (build 39)**.

## How it works

```mermaid
flowchart LR
    Create["Choose a template<br/>or build your own"] --> Record["Record 2–10s clips"]
    Record --> Review["Review, caption,<br/>react, and comment"]
    Review --> Render["Render on-device<br/>with AVFoundation"]
    Render --> Keep["Save to Photos<br/>or share an MP4"]

    Room["Room<br/>(Cloudflare Worker)"] <--> Review
```

## Architecture

`ChallengeStore` owns observable SwiftUI state and isolates local media, persistence, sync, and rendering behind separate services:

```mermaid
flowchart TD
    Views["SwiftUI views"] --> Store["ChallengeStore"]
    Store --> Repo["ChallengeRepository<br/>challenge metadata"]
    Store --> Files["ClipFileStore<br/>local media"]
    Store --> Sync["RoomSyncService"]
    Sync --> Cloud["Cloudflare Worker<br/>D1 + R2"]
    Store --> Reminder["ReminderService<br/>local notifications"]
    Files --> Stitcher["VideoStitcher"]
    Cloud --> Cache["Downloaded clip cache"]
    Cache --> Stitcher
    Stitcher --> Film["MP4 → Photos / ShareLink"]
```

- **On-device media pipeline**: `VideoStitcher` normalizes camera transforms, builds alternating `AVMutableComposition` tracks, mixes audio crossfades, and renders Core Animation overlays via `AVVideoCompositionCoreAnimationTool`.
- **Cloudflare Worker backend (`workers/api`)**: Stores rooms, clips metadata, reactions, chat, and mood entries in D1, media/avatars in R2, and dispatches APNs alerts (migrated off CloudKit via `workers/api/scripts/migrate-cloudkit.mjs`). Every route requires a bearer token; shared clip IDs derive from `room + participant + slot` for idempotent re-recording.
- **Optional prompt suggestions (`workers/suggest-prompts`)**: Only called if the user requests suggestions. Sends the user's sentence, prompt count, language, and a random installation ID to DeepSeek—never video clips.

## Tech stack

| Area | Implementation |
| --- | --- |
| App | Swift 5.9, SwiftUI, Observation, iOS 17+ |
| Capture & rendering | AVFoundation (`AVCaptureSession`, `AVMutableComposition`, `AVVideoComposition`, `AVAudioMix`, Core Animation) |
| Backend | Cloudflare Worker (`workers/api`), D1, R2, APNs, Sign in with Apple / Google |
| Persistence | Codable metadata in UserDefaults, local media files |
| Landing page | React 19, Vite 6, prerendered bilingual routes (`landing-page/`), Vercel |
| Optional prompts | Cloudflare Worker (`workers/suggest-prompts`), DeepSeek |
| Project generation | XcodeGen (`ios/project.yml`) |

## Repository layout

```text
ios/
├── AISetlog/
│   ├── App/               # App entry point and lifecycle
│   ├── Models/            # Challenges, cards, clips, templates, interactions
│   ├── Presentation/      # Localized presentation logic
│   ├── Resources/         # Theme, localization, and media fixtures
│   ├── Services/          # Cloud/, Media/, Persistence/
│   └── Views/             # Home, plans, mood, record, film, rooms, avatar, settings
└── project.yml            # XcodeGen project definition
landing-page/              # React/Vite product site (1day.cassieliang.com)
workers/api/               # Backend: auth, rooms, clips, chat, push (D1 + R2)
workers/suggest-prompts/   # Optional filming-prompt service
docs/                      # Product specs and beta protocol
```

## Local development

### iOS app

Requires macOS, Xcode with iOS 17+ SDK, and [XcodeGen](https://github.com/yonaskolb/XcodeGen):

```bash
cd ios
xcodegen generate --spec project.yml
open AISetlog.xcodeproj
```

Run the `AISetlog` scheme on an iPhone or Simulator (verify camera capture and Core Animation overlays on a physical device). Shared rooms require an Apple Developer team for Sign in with Apple / push entitlements and a reachable backend (`auth.liangyue.site` or your own [`workers/api`](workers/api) deploy).

### Landing page

```bash
cd landing-page
npm install
npm run dev          # local dev server
npm run build        # production bundle + prerendered bilingual routes
```

## Testing & limits

- `ios/AISetlogTests` holds pure-logic unit tests (sync, offline cache, upload retry, account deletion, invites, mood, import, film export). CI runs them on `macos-latest` together with swift-format lint; UI is still checked on a physical iPhone.
- The beta testing protocol lives in [docs/BETA_TESTING.md](docs/BETA_TESTING.md); this repository makes no unmeasured adoption or retention claims.

## License

[MIT](LICENSE)

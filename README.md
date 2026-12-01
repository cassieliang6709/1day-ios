# 1Day

**English** · [中文](README.zh-CN.md)

**Give today a theme. Live it on your own or with friends, and turn it into a short film on-device.**

1Day is a native iOS video diary (SwiftUI + AVFoundation). Pick a theme, record 2–10 second clips across one day or seven, and let the app assemble a finished MP4 locally without sending personal footage to a render server.

[Website](https://1day.cassieliang.com) · [中文官网](https://1day.cassieliang.com/zh) · [App Store](https://apps.apple.com/us/app/1-day/id6794565199) · [TestFlight](https://testflight.apple.com/join/cRQm6Va2) · [Release notes](https://1day.cassieliang.com/updates)

<p align="center">
  <img src="landing-page/public/assets/app-theme-en.png" width="230" alt="Choose a theme in the 1Day app">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-friends-en.png" width="230" alt="A shared room with demo participants in 1Day">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-film-en.png" width="230" alt="The finished film in 1Day">
</p>

Captured from an isolated iOS Simulator build. Illustrated scenes and shared participants are demo data, not live user footage.

## What it does

- **Solo or shared rooms**: Run one-day or seven-day challenges solo (no account required), or open a shared room with a six-character code, clip cards, chat, emoji reactions, comments, pokes, and APNs alerts.
- **Short clips, automatic editing**: Record 2, 5, or 10-second clips in portrait or landscape. `VideoStitcher` assembles audio crossfades, title cards, captions, reactions, and comments into an MP4 on-device; mixed orientations sit on a blurred backdrop instead of cropping.
- **Plans, mood, and recap (v1.5 dev)**: Weekly calendar for daily plans and mood, Reminders import, optional AI to-do expansion, custom clip ordering, and gentle playback/export look controls.
- **Bilingual & account control**: Full English and Simplified Chinese UI. Sign in with Apple or Google is only needed for shared rooms; leaving a room or deleting an account removes the corresponding cloud records.

> **Release status**: Development is on **1.5 (build 35)** via [TestFlight](https://testflight.apple.com/join/cRQm6Va2). The latest App Store release verified on September 8, 2026 is **1.1** (August 25, 2026).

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

- There is no automated test suite (removed on 2026-11-21); changes are verified by building and running on a physical iPhone.
- The beta testing protocol lives in [docs/BETA_TESTING.md](docs/BETA_TESTING.md); this repository makes no unmeasured adoption or retention claims.

## License

[MIT](LICENSE)

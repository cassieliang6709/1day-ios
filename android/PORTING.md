# Android port — shared rules for parallel agents

Repo: ~/Developer/01_Career_Portfolio/1day (public). iOS source of truth: ios/AISetlog/. Spec: docs/android/android-port-prompts.md (read the "主 Prompt" section and "风险" section). Design rules: DESIGN.md. Repo rules: AGENTS.md.

Goal: 1:1 copy of the iOS app's look and behaviour, talking to the same backend (https://auth.liangyue.site, Worker source in workers/api/src).

## Already built (do NOT edit these files; they are shared)
- android/app/build.gradle.kts (deps: Compose BOM 2025.06, navigation-compose, CameraX 1.4.2, Media3 1.7.1, OkHttp, kotlinx.serialization, coil3, credentials + googleid, WorkManager, DataStore)
- com.cassie.oneday.OneDayApp: `OneDayApp.instance.{sessions, api, rooms, account, library}`
- api/OneDayApi.kt (auth header, refresh, errors as ApiFailure), api/RoomApi.kt (all room endpoints), api/Ids.kt (record names, dayIndex, invite codes, ROOM_CAPACITY), api/SessionStore.kt
- model/Models.kt (wire models matching the Worker; Caption JSON helpers)
- data/AccountStore.kt (session StateFlow, displayName), data/ClipLibrary.kt (personal library "我的": LocalClip list + files)
- ui/theme/OneDayTheme.kt (`OneDay.colors.*`, OneDayRadius, OneDaySpace, OneDayType — the only allowed tokens)
- ui/design/Components.kt (PrimaryActionButton, ToolButton, SoftActionButton, CapsuleButton, TextActionButton, IconBubble, GoogleSignInButton, ClipTileFrame, EmptyShootTile, FloatingTabBar)
- ui/shell/RootShell.kt + Routes.kt (NavHost; your screens are already wired by function name)
- i18n/Strings.kt: `Strings.pick(zh, en)`, `Strings.isChinese`

## How to work
1. Only create/edit files inside your own package(s) listed in your task. Need a missing API call? Call `OneDayApp.instance.api` directly from a file in your package. Need a shared change? Don't make it — list it in your final report.
2. UI text: copy the exact Chinese and English text from ios/AISetlog/Resources/Localization/Strings+*.swift, written as `Strings.pick("中文", "English")`. Never invent copy.
3. Read the iOS view files for your screens fully before writing. Match layout, spacing tokens, sizes, gestures.
4. Kotlin: no `!!`; files < 400 lines (split files); comments only for "why".
5. Compile check: from android/ run
   `JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ./gradlew compileDebugKotlin --console=plain -q`
   Other agents compile in the same tree at the same time. If Gradle waits on a lock, retry. If errors are in files outside your package, ignore them (someone else is mid-edit) and retry later; fix only your own errors. Your work is done only when your package compiles with zero errors.
6. Don't install to the emulator, don't commit, don't push, don't touch workers/ or ios/.
7. Final report (short): files created, what works, what's stubbed, any shared change you need.

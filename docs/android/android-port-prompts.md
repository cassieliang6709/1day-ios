# 1Day 安卓版：交给 AI 编码 agent 的 Prompt

写于 2026-12-22。事实都从当前分支 `refactor/quality-20` 的代码里读出来，出处写在括号里。

## 已定的事（2026-12-22 Cassie 确认）

1. **工程放在 `android/`**。根目录未跟踪的 `android-app/`（只剩 IDE 和构建残留）已移进废纸篓。
2. **Worker 改动单独开会话做**。安卓只用 Google 登录，所以 Worker 只剩两处要改：Google audience（阶段 2 之前）和 FCM 推送（阶段 7 之前）。
3. **字体**：拉丁字母用 Nunito，中文用系统字体。SF Rounded 的许可不允许在安卓上用。
4. **开发期连线上库**，只在专门的测试房间里写数据，测试账号单独注册。
5. **Prompt 用中文**，代码标识符、commit message 和 PR 用英文。
6. **安卓只做 Google 登录，不做 Apple 登录**。后果见「风险 2」。

- [x] Cassie 确认上面几条
- [ ] 在 Google Cloud 建 Android client 和 Web client（Cassie 操作，见「风险 1」）
- [ ] Worker 会话：把 Web client ID 加进 `GOOGLE_AUDIENCES` 并部署
- [ ] 跑阶段 0（参考截图和视频格式取证）
- [ ] 把主 Prompt 和阶段 1 Prompt 一起交给编码 agent

---

## 上次的安卓尝试：做到哪、为什么不复用

1. **做了什么**：2026-10-16 的 commit `d3a07c5`（「chore: add local android-app work」）加进来一个 **Flutter** 工程，共 4340 行。原生部分只有一个 `OneDayMedia.kt`，用 Media3 Transformer 拼片。功能是离线单人版：选 1 天或 7 天模板、拍 2/5/10 秒、拼成片加字幕。
2. **没做什么**：它的 README 写明没有房间、没有登录、没有后端。原因是当时 iOS 的房间还存在 CloudKit 里，安卓接不进去。
3. **为什么归档**：2026-12-04 的 commit `2d01cca` 把它和旧 PRD、原型一起移走了，完整内容留在本地分支 `archive/docs-prototypes-android`。commit message 没写原因，下面是我从代码推断的：
   - 产品模型过时了。它按「1 天 / 7 天模板 + 清单」组织；iOS 在 `08f539d` 已经「新建去掉一日 / 7 日，房间不用写清单」，又在 `bbee372` 改成「拍完自动存进我的，再勾发到哪几个房间」。
   - 后端换了。iOS 已经从 CloudKit 搬到自己的 Cloudflare Worker（`workers/api/README.md`），旧代码里关于共享房间的设计前提都不成立了。
4. **这次怎么用它**：代码不复用，只借两条经验。
   - Media3 Transformer 不支持合成里的交叉淡化（旧 README 原话的意思），iOS 成片有淡入淡出（`VideoStitcher+Composition.swift` 里的 `fadeSeconds`）。安卓要自己写 GL 效果，或者接受硬切。阶段 6 的 Prompt 写了这一点。
   - 它用 Java 17 才编译过，新工程直接锁 JDK 17。
5. **为什么不用 Flutter**：1:1 复刻的难点在相机和视频合成，这两块 Flutter 最后都要写原生 Kotlin（上次就是这样），中间还隔一层 MethodChannel。直接写 Kotlin 少一层。

---

## 主 Prompt（每一轮都先贴这一段）

> 下面整段直接复制。阶段 Prompt 贴在它后面。

```markdown
# 任务：做 1Day 的安卓版，1:1 还原 iOS 版，接同一个后端

你在仓库 `~/Developer/01_Career_Portfolio/1day`（公开仓库）里工作。1Day 是一个视频日记 App：每天拍几秒，存进「我的」，也可以发到和朋友共享的「房间」，最后把片段拼成一支 vlog（成片）。iOS 版已经上架（1.6.1），源码在 `ios/AISetlog/`。你要在 `android/` 目录下写安卓版。

## 目标

1. 界面和行为与 iOS 版 1:1：同样的页面、同样的布局和间距、同样的文案、同样的交互（单击、双击、长按、左滑各做什么）。
2. 接同一个后端：iOS 用户和安卓用户能在同一个房间里看到彼此的片段、表情、留言和拍一拍。
3. 不改 iOS 代码，不改 `workers/`，不碰线上 D1 和 R2 的结构。发现后端缺什么，写进 `docs/android/backend-gaps.md`，停下来告诉我。

## 先读这些（按顺序，读全文，不要只看开头）

1. `AGENTS.md`：仓库规矩。特别是「名词对照」：代码里的 `Challenge` 在界面上叫「房间 / 选题」，`DayClip` 叫「片段」，`VideoStitcher` 的产物叫「成片」。安卓代码沿用 iOS 的类型名，方便两边对照。
2. `DESIGN.md`：设计规范。YAML 里的 token 是唯一可用的值，§3 组件尺寸照抄，§5 是禁止项。
3. `ios/AISetlog/Resources/Theme.swift`：token 的具体数值（颜色 hex、cream 和 blue 两套皮肤、深色模式）。
4. `ios/AISetlog/Resources/Localization/Strings+*.swift`：全部中英双语文案（约 630 条），安卓文案从这里逐条搬，不自己写。
5. `docs/android/android-port-prompts.md`：本文件，后端契约和风险都在里面。
6. 当前阶段相关的 iOS 源码（阶段 Prompt 会点名）。

## 事实来源的优先级

行为对不上时，按这个顺序以前面的为准：

1. iOS 源码 `ios/AISetlog/`（行为、算法、请求格式）
2. `docs/android/reference/` 里的 iPhone 真机截图（视觉）
3. `DESIGN.md`（规范；源码和规范冲突时，照源码做，把冲突记进 `docs/android/design-diffs.md`）。已知的有意差异：安卓没有 Apple 登录按钮，登录卡片只放 Google 按钮
4. Worker 源码 `workers/api/src/`（接口真正接受什么）

不确定时去读源码，不要猜。读不到就写「没找到」，问我。

## 技术栈

- Kotlin + Jetpack Compose（Material 3 只用来搭骨架，所有颜色、圆角、字号都用自己的 `OneDay` token，不用 Material 默认值）
- minSdk 29（Android 10，分区存储从这一版起是默认），targetSdk 用最新稳定版，JDK 17
- 相机：CameraX（`camera-video` 录像）
- 播放：Media3 ExoPlayer；合成成片：Media3 Transformer
- 网络：OkHttp + kotlinx.serialization；协程 + Flow
- 本地数据：Room（SQLite）存片段和房间缓存，DataStore 存设置；会话 token 用 Android Keystore 加密后存
- 后台上传和下载：WorkManager
- 登录：只有 Google，用 Credential Manager（`GetGoogleIdOption`）。安卓不做 Apple 登录
- 结构：单 Activity；包按 iOS 目录分（`models`、`presentation`、`services`、`views`），`presentation` 只放纯 Kotlin，不依赖 Android，时间当参数传进来，好写单测（对应 iOS 的 `Presentation/` 铁律）

## 后端契约（必须和 iOS 逐字节一致）

基地址 `https://auth.liangyue.site`。所有请求带 `Authorization: Bearer <token>`，时间一律是 1970 年以来的毫秒数（登录响应里的 `expiresAt` 例外，是秒）。

登录：
- 安卓只调 `POST /auth/google`，body `{"identityToken": "<Google 给的 ID token>"}`
- 返回 `{"token", "userId", "expiresAt"}`。`userId` 形如 `google:<sub>` 或 `apple:<sub>`
- authorID：Apple 用户去掉 `apple:` 前缀，Google 用户保留 `google:` 前缀（`workers/api/src/http.js` 的 `authorIdFor`，iOS 的 `OneDayAPI.authorID`）。所有记录名里的作者都用 authorID
- token 有效期 90 天；剩不到 14 天时调 `POST /auth/refresh` 换新的，同一时间只发一个刷新请求（iOS `SessionRefresher`）
- 收到 401：只有当这个请求带的 token 等于当前存的 token 时才清掉登录状态（iOS `OneDayAPI.check`，防止慢请求把刚登录的新会话踢掉）

记录名（服务端会校验，格式错了直接 403）：
- 片段 `{code}_{authorID}_day{day}`，同一天第二条起加 `_{UUID}`（iOS 用大写 UUID）
- 成员 `{code}_{authorID}`
- 表情 `{code}_{targetAuthorID}_day{day}_{authorID}_{emoji 的每个 Unicode 码点十进制，用 - 连接}`
- 拍一拍 `{code}_poke_{authorID}_{targetAuthorID}_{yyyy-MM-dd}`（日期格式见 iOS `PokeLimiter.dayStamp`）
- 留言和聊天：大写 UUID
- 邀请码：6 位，字母表 `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`（iOS `InviteCode`），建房冲突（409）就换一个重试，最多 5 次
- 房间最多 6 人（客户端检查，iOS `ChallengeStore.roomCapacity`）

day 怎么算：房间 `startDate`（毫秒）按手机本地时区取当天零点，到今天零点的天数 + 1（iOS `Challenge.currentDay`，sevenDay 分支）。

接口清单和每个 body 的字段：照 `workers/api/README.md` 的表 + iOS 的 `ios/AISetlog/Services/Cloud/RoomAPIClient*.swift`、`MoodSync.swift`、`RoomPoke.swift`、`RoomChatTransport.swift`。字段名、可空性、数字类型逐个对上。

媒体：
- `POST /media`，body 是文件本身，必须带 `content-type`（只收 `video/mp4`、`video/quicktime`、`image/png`、`image/jpeg`）和 `content-length`，最大 80 MB，返回 `{"key"}`
- `GET /media/{key}` 下载
- 先传文件拿到 key，再 `PUT /clips/{id}` 写记录

字幕：`captionsJSON` 是 iOS `JSONEncoder` 把 `[Caption]` 编出来的字符串：`[{"id":"<大写UUID>","text":"…","sticker":{"x":0.5,"y":0.43,"style":"outline","scale":1,"angle":0,"tint":"…"}}]`。同时要写 `overlayText` = 第一条字幕的文字。iOS 读的时候如果 `overlayText` 和 JSON 第一条对不上，会丢掉 JSON（`Caption.fromCloud`），所以两个字段必须一起写对。

## 验收标准（每一轮都要过）

1. 编译和测试：`./gradlew assembleDebug testDebugUnitTest lint` 全过。
2. 逐屏截图对比：同一个测试账号、同一份数据，iPhone 截图在 `docs/android/reference/`，安卓截图用 `adb exec-out screencap -p` 存到 `docs/android/screens/<阶段>/`。生成一个并排对比页 `docs/android/compare/<阶段>.html`（左 iOS、右安卓、同高缩放）。位置差超过一个 spacing token（4pt），或颜色和 `Theme.swift` 不一致，就算没过。
3. 互通测试：每轮列出「iOS 做 X → 安卓看到 Y」和反方向的清单，逐条在真机上做，记录结果和截图。连的是线上库，只在测试房间里操作。
4. 报告：哪项过了、证据（命令输出或截图路径）、哪项没验。没验的写没验。

## 规矩

- 每次 commit 只 `git add` 具体文件，不 `git add -A`；commit message 用英文。不 push，不开 PR，等我看过。
- 不写解释「做了什么」的注释，只写「为什么」。Kotlin 文件不超过 400 行，Compose 组件函数不超过 100 行。
- 不许 `!!`。
- 不写只在改文案和布局时才会失败的测试。单测只测纯逻辑：记录名拼接、day 计算、字幕 JSON 编解码、会话刷新、上传重试。
- 后端字段、iOS 行为没读到就问，不要编。
```

---

## 阶段计划

每轮把「主 Prompt + 这一轮的 Prompt」一起贴给 agent。前一轮验收过了再开下一轮。

| 阶段 | 内容 | 依赖 |
|---|---|---|
| 0 | 参考截图、视频格式取证（人 + Claude，不写 App 代码） | 无 |
| 1 | 工程骨架、设计 token、双语文案、底部 tab | 0 |
| 2 | Google 登录、会话、API 客户端、契约测试 | 1；要先改 Worker 的 Google audience |
| 3 | 房间只读：房间列表、房间页、播放 iOS 拍的片段 | 2 |
| 4 | 拍摄：相机、DV 取景框、回看、字幕、存进「我的」、发到房间 | 3 |
| 5 | 房间互动：表情、留言、聊天、拍一拍、建房、加入、邀请 | 4 |
| 6 | 「我的」页、心情日记、成片合成与保存 | 4 |
| 7 | 设置、删号、通知、上架准备 | 5、6；推送要改 Worker |

### 阶段 0：准备参考材料（不交给编码 agent）

由 Cassie 或一个 Claude 会话用 `run-1day` / `iphone-use` 做：

1. 在 iPhone 上用测试账号建一个测试房间（建议房间名带 `ANDROID-TEST`），拍几段横竖都有的片段，回表情、留言。
2. 逐屏截图存到 `docs/android/reference/`，文件名用 `<页面>-<状态>.png`。至少要有：相机页、拍完回看、字幕编辑、「我的」浏览、「我的」选择模式、房间列表、房间页（今天 / 过去某天 / 只看一个人）、聊天、成片页、设置（登录 / 没登录）、加入房间、建房、头像设置、心情弹框、首次打开引导、权限说明页。深色模式各补一张。
3. 视频格式取证：从测试房间下载一段 iOS 拍的片段（R2 上是 `.mov`，`content-type` 是 `video/quicktime`），用 `ffprobe` 记下编码（HEVC 还是 H.264）、分辨率、帧率、HDR 与否、旋转元数据，写进 `docs/android/media-facts.md`。iOS 用的是 `AVCaptureMovieFileOutput` 默认设置（`ClipRecorder.swift`），在新 iPhone 上大概率是 HEVC，但要实测，不要猜。
4. 导出一支 iOS 成片，留作阶段 6 对比。

**验收**：`reference/` 截图齐全，`media-facts.md` 每个数字都有对应的 ffprobe 命令。

### 阶段 1：骨架、token、文案、tab

```markdown
## 本轮：工程骨架 + 设计系统 + 文案

1. 在 `android/` 建 Gradle 工程（Kotlin DSL、version catalog），包名 `com.cassie.oneday`，applicationId 先用 `com.cassie.oneday.dev`。
2. 把 `ios/AISetlog/Resources/Theme.swift` 的全部 token 搬成 Kotlin `object OneDay`：颜色（cream、blue 两套皮肤 × 浅色 / 深色）、圆角（tile 12、chip 14、card 24、hero 32）、间距（4/8/12/16/20/28）、字号档位、点击区域 44。用 dp 对 pt 1:1。
3. 字体：拉丁字母用 Nunito（放进 `res/font`），中文用系统字体。字号档位照 iOS Dynamic Type 默认大小（title2 22、headline 17、body 17、callout 16、subheadline 15、caption 12、caption2 11）。
4. 把 `Strings+*.swift` 全部搬成 Kotlin 的 `Strings` 对象，结构和 iOS 一样是计算属性，按 `AppLanguage`（系统 / 英文 / 中文）返回。带参数的文案改成函数。写一个脚本 `android/scripts/check-strings.py`，对比 iOS 和安卓的文案条数和每条的中英文内容，不一致就报错。
5. 照 `ios/AISetlog/Views/DesignSystem/` 和 `Views/Components/FloatingTabBar.swift` 做组件：PrimaryActionStyle、ToolButtonStyle、SoftActionStyle、胶囊小按钮、文字按钮、IconBubble、ClipTile、MoodTodayBadge、FloatingTabBar。尺寸和状态照 `DESIGN.md` §3。
6. 做一个只在 debug 包里出现的组件预览页，每个组件的每个状态各摆一个。
7. 根壳：照 `Views/RootShellView.swift` 做两个 tab（相机、房间）和空页面占位。

先读：`Theme.swift`、`DESIGN.md`、`Views/DesignSystem/*`、`Views/Components/FloatingTabBar.swift`、`Views/RootShellView.swift`、`Resources/Localization/*`。

验收：
- `check-strings.py` 通过，打印两边条数。
- 组件预览页截图，和 iOS 同组件并排对比（iOS 那边从 `reference/` 里截取）。
- 浅色、深色、两套皮肤各截一张 tab 栏。
```

### 阶段 2：登录、会话、API 客户端

前置条件：Worker 的 `GOOGLE_AUDIENCES` 已加上安卓用的 Web client ID（见风险 1）。

```markdown
## 本轮：登录 + 会话 + API 客户端

1. 照 `ios/AISetlog/Services/Cloud/OneDayAPI.swift` 和 `AuthService.swift` 写 `OneDayApi`：url 拼接（每段路径单独百分号编码）、send/get/upload/download、错误映射（401/403/404/409/429/5xx 对应 iOS 的 `Failure`）、14 天刷新窗口、单飞刷新、401 只清自己那个 token。
2. 会话存储：token、userId、expiresAt 用 Keystore 加密后存，只在本机可读（对应 iOS `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`）。
3. Google 登录：Credential Manager + `GetGoogleIdOption`，`serverClientId` 用 Web client ID（从 `local.properties` 读，不提交进仓库），拿到 ID token 后 `POST /auth/google`。
4. 不做 Apple 登录，界面上不出现 Apple 按钮。
5. 设置页的「没登录」卡片和登录页，照 `Views/Settings/SignInView.swift`、`SettingsView.swift` 和 `DESIGN.md`「设置·没登录」「登录按钮」，只保留 Google 按钮：白底、1pt 细边、官方 G 图标 18、胶囊形，高度设置页 46、登录页 50。不用 Google SDK 自带的方块按钮（`DESIGN.md` §5 第 9 条）。
6. 写 `RoomApiClient`，覆盖 iOS `RoomAPIClient*.swift` 的全部方法，这一轮只接 `GET /me/rooms` 来验证。
7. 契约单测：记录名拼接（片段 / 成员 / 表情 / 拍一拍，表情用多码点 emoji 测）、authorID 规则、day 计算（跨时区、跨夏令时）、字幕 JSON 能被 iOS 的解码规则读回来（拿 iOS 真实产出的 JSON 当 fixture）。

先读：`OneDayAPI.swift`、`AuthService.swift`、`AccountStore.swift`、`RoomAPIClient*.swift`、`workers/api/src/{index,auth,http,rooms}.js`。

验收：
- 用同一个 Google 账号在 iPhone 和安卓上登录，`GET /me/rooms` 返回的 `memberCodes` 完全一样（打印出来对比）。
- 单测全过，每条测试写清「生产代码哪种 bug 会让它失败」。
- 杀掉 App 重开仍是登录状态；手动把 token 改坏，下一个请求 401 后回到未登录。
```

### 阶段 3：房间只读

```markdown
## 本轮：房间列表 + 房间页（只读）

1. 房间列表：照 `Views/Plans/PlansHomeView*.swift`、`RoomInviteCard.swift`、`Components/StoryCard.swift`。
2. 同步：照 `RoomSyncService*.swift`、`RoomClipCache.swift`、`RoomContentCache.swift`。拉成员、片段、互动；片段下载最多 4 个并行、滑动窗口；封面优先（最新一段和最早一段先下，见 `RoomAPIClient.coverFirst`）；每下完一个就存清单，中途退出不重下。
3. 房间页：照 `DESIGN.md`「房间页」6 条和 `Views/Timeline/StoryTimelineView*.swift`、`RoomDateStrip.swift`、`RoomFeed.swift`、`RoomFrames.swift`、`PersonFrame.swift`。日期条按周左右滑、不往以后翻；头像行跟着选中那天走；片子格子 3:4（横拍 4:3），整条视频不裁，竖拍放进横框时空处用同一段画面的模糊图补满。
4. 播放：ExoPlayer 播 iOS 传上来的 `.mov`。按 `docs/android/media-facts.md` 的编码，在 `MediaCodecList` 里检查设备能不能硬解；不能解的格子显示封面和「无法播放」，不要崩。
5. 这一轮的单击、双击、长按先只做「只看 TA」和进单人页，回表情和拍一拍留到阶段 5。

验收：
- 测试房间在 iPhone 和安卓上各截 4 张（今天、过去某天、只看一个人、单人页），并排对比。
- iPhone 拍的横、竖片段在安卓上都能播，方向正确，没有黑边裁错。
- 飞行模式打开房间：显示缓存内容，不白屏。
```

### 阶段 4：拍摄与发到房间

```markdown
## 本轮：相机 + DV 取景框 + 回看 + 字幕 + 存进「我的」+ 发到房间

1. 相机页：照 `Views/CameraTabView.swift`、`Views/Record/RecordClipView*.swift`、`CameraComponents.swift`、`ZoomControlRow.swift`、`Views/Recording/CenteredCaptureControl.swift`。CameraX 录像，时长 2/5/10 秒（`Challenge.ClipLength`），前后摄切换、变焦档位、补光灯。
2. DV 取景框：默认机型是 camcorder（`CameraStyle.defaultCamera`）。iOS 在拍完后把取景框和日期戳烤进视频（`CameraStyleBaker.bake`），并在文件里写 QuickTime 元数据 `mdta/com.cassie.oneday.camera-style` = `camcorder`。安卓用 Media3 Transformer 的 `OverlayEffect` 烤同样的画面（照 `CameraStyle.overlay(size:date:)` 的绘制逻辑一比一画），并写同一个元数据 key。iOS 合成成片时靠这个 key 决定要不要再画日期标签（`VideoStitcher+Captions.swift`、`+Stickers.swift`），写错会重复或漏画。
3. 输出格式：H.264 High + AAC，`.mp4`，上传时 `content-type: video/mp4`。像素在烤框时转正，不依赖旋转元数据。码率让 10 秒片段远小于 80 MB 上限。
4. 回看与字幕：照 `ClipPreviewView*.swift`、`CaptionEditors.swift`、`CaptionStickerView.swift`、`Presentation/CaptionGestureMath.swift`。字幕贴纸的 x、y、scale、angle、style、tint 语义和 iOS 一致（x、y 是画面比例坐标）。
5. 拍完：自动存进「我的」（`ClipDraftStore.swift`、`ClipFiling.swift`），下面勾发到哪几个房间（`RoomSendList.swift`），左滑丢弃。
6. 上传：WorkManager 后台上传，失败重试，App 被杀也能续传。先 `POST /media` 再 `PUT /clips/{id}`，同一天第二条起记录名带 `_UUID`。

先读：上面列的文件 + `ClipRecorder*.swift`、`CameraStyle.swift`、`ChallengeStore+Clips.swift`、`ChallengeStore+RoomSync.swift`。

验收：
- 安卓拍一段发到测试房间，iPhone 刷新后看到：能播、方向对、DV 框和 iOS 拍的长得一样（并排截帧对比）、字幕位置一致。
- iPhone 把这段和自己拍的一起做成片：日期标签不重复也不缺。
- 上传到一半杀掉 App，重开后能续传成功，D1 里只有一条记录。
```

### 阶段 5：房间互动

```markdown
## 本轮：表情、留言、聊天、拍一拍、建房、加入、邀请

1. 回表情：双击别人的片子回 ❤️（中间冒大爱心，已经回过不撤回）；长按出菜单，上面 5 个表情，下面拍一拍。表情显示在片子右上角，带回的人的小头像，最多 4 个。照 `DESIGN.md`「房间页」第 5、6 条和 `Components/ReactionGlyph.swift`、`Models/ClipInteraction.swift`。
2. 留言和聊天：照 `Views/Timeline/RoomChatView.swift`、`RoomChatConversation*.swift`、`Services/RoomChatSession.swift`、`Cloud/RoomChatTransport.swift`（包括 `POST /rooms/{code}/comments/missing` 补漏逻辑）。
3. 拍一拍：每人每天对同一个人只能拍一次（`RoomPoke.swift` 的 `PokeLimiter`），发出后震动、头像晃一下、名字换成「已拍一拍」。
4. 建房和加入：照 `ChallengeStore+Rooms.swift`、`Views/Home/JoinInviteSheet.swift`、`Views/Plans/FriendsInviteSheet.swift`。邀请文案和链接照 `Strings+Record.swift`（`oneday://join?code=XXXXXX`），安卓注册同一个 scheme。满 6 人提示房间已满。
5. 成员资料：名字、头像（PNG 上传）、心情，照 `RoomAPIClient+Members.swift` 和 `RoomSyncService+Members.swift`。

验收（每条都要两个方向各做一次）：
- [ ] iOS 回表情 → 安卓片子右上角出现，带头像；安卓撤回 → iOS 消失
- [ ] 安卓发留言 → iOS 聊天里出现，时间顺序对
- [ ] iOS 拍一拍安卓用户 → 安卓房间里看到
- [ ] 安卓建房 → iOS 用邀请码加入 → 两边成员列表一样
- [ ] iOS 发的邀请链接在安卓上点开直接进加入页
- [ ] 第 7 个人加入被拒
```

### 阶段 6：「我的」、心情、成片

```markdown
## 本轮：「我的」页 + 心情日记 + 成片

1. 「我的」浏览和选择模式：照 `DESIGN.md`「我的」两节和 `Views/Library/*`。按天分组、今天永远第一组、3:4 小图、选择模式自动勾今天、右上角「帮我挑」+「生成 · N 段」。
2. 心情：照 `Views/Mood/*`、`Services/MoodStore.swift`、`Cloud/MoodSync.swift`（游标分页 `GET /moods?after=`，`PUT /moods` 分批）。心情只在「我的」页，不进房间页。语音输入用安卓 `SpeechRecognizer`。
3. 「帮我挑」：调 `workers/suggest-prompts` 的 `https://oneday-api.liangyue.site/api/pick-clips`，只传文字标签，画面不出手机（`DESIGN.md` §6 第 4 条），请求格式照 `ClipPickService.swift`。
4. 成片：照 `VideoStitcher*.swift`、`FilmSoundtrack.swift`、`Views/Film/*`。Media3 Transformer 拼接；横竖混拍时成片方向跟多数片段走，少数方向用模糊铺底；字幕、贴纸、品牌片尾照 iOS 画；配乐用 `ios/AISetlog/Resources/Music/*.m4a`（复制到安卓 assets）。iOS 片段之间有交叉淡化，Media3 合成不直接支持：先做硬切出第一版，再写一个自定义 `GlEffect` 补淡化，两版都给我看。
5. 成片页：一个「保存」主按钮 + 圆形工具行（换顺序 · 调整 · 分享）。保存到相册用 `MediaStore`。

验收：
- 用同一组片段（阶段 0 留的）在两端各出一支成片，抽 5 帧并排对比：字幕位置、片尾、方向、模糊铺底。
- 安卓记的心情，iPhone 同账号能看到；反之亦然。
- 30 段片段的成片能在中端机上做完，不崩、不 ANR，记录耗时。
```

### 阶段 7：收尾

```markdown
## 本轮：设置、删号、通知、发布准备

前置条件：Worker 已加 FCM 推送（见 `docs/android/backend-gaps.md`）。

1. 设置：语言、外观、皮肤，照 `Views/Settings/*` 和 `Localization.swift`。
2. 删号：照 `AccountDeletionCoordinator.swift`、`AccountDeletionService.swift`（`GET /rooms/{code}/mine`、`POST /records/delete` 每批 500、`DELETE /me/private`、匿名化自己建的房间）。中途断网再打开要能续删（iOS 有删除日志 `AccountDeletionJournalStore`）。
3. 通知：FCM 注册，`PUT /push/device`（按 Worker 新的安卓格式）。提醒拍摄的本地通知照 `FilmReminder.swift`、`ReminderService.swift`。
4. 首次打开引导和权限说明照 `FirstRunOnboardingView.swift`、`PermissionPrimerView.swift`。
5. 头像：iOS 用 Image Playground 生成（安卓没有），安卓只做拍照 + 抠头像（ML Kit Subject Segmentation）+ 装饰，照 `Services/Avatar/*`。

验收：
- 安卓删号后，iOS 看到该成员的片段、表情、留言都消失，自建房间的主人名变成 `Strings.deletedMemberName`（中文「已注销的用户」）。
- iOS 发片段 → 安卓收到通知，点开进对应房间。
```

---

## 接同一个数据库的风险

按严重程度排。第 1、3 条要改 Worker，本次没改。

### 1. Google 登录：Worker 要多认一个 audience

- **现状**：`GOOGLE_AUDIENCES` 里只有两个 iOS client ID（正式版和 dev 版，`ios/project.yml` 第 37、43 行能对上）。
- **问题**：安卓的 Credential Manager 必须传一个 **Web 类型**的 client ID 当 `serverClientId`，拿到的 ID token 里 `aud` 就是这个 Web client ID。Worker 校验时要求 `aud` 在名单里（`auth.js` 的 `verifyIdentityToken`），不在就 401。
- **要做**：在 Google Cloud 同一个项目里建 Android client（填包名和签名 SHA-1，debug 和 release 各一个）和一个 Web client；把 Web client ID 加进 `wrangler.toml` 的 `GOOGLE_AUDIENCES`，重新部署。
- **OAuth 发布状态：2026-12-22 已改为 In production**。之前是 Testing，但只用基本 scope（`openid`、`email`、`profile`）时本来就不受测试用户名单限制（Google Cloud 帮助文档 answer/15549945；线上 D1 里 2026-11-25 已有 Google 用户成功登录）。发布时补了品牌信息：主页 `https://1day.liangyue.site`、隐私政策 `https://1day.liangyue.site/privacy`、授权域名 `liangyue.site`，没传 logo（传 logo 就要走 Google 审核）。以后要加敏感 scope 时需要提交审核。
- **互通**：Google 的 `sub` 是账号级的，不同 client 拿到的一样，所以同一个 Google 账号在两端是同一个 `userId`。阶段 2 验收会实测。

### 2. Apple 登录：安卓不做，用 Apple 登录的 iPhone 用户没法在安卓上登同一个账号

- **决定**：安卓只做 Google 登录（2026-12-22）。Worker 不用为 Apple 改任何东西。
- **影响谁**：iOS 上用 Apple 登录的人，换到安卓手机时只能用 Google 新登一个账号。新账号的 `userId` 不同，看不到原来的房间，要重新用邀请码加入；原来拍的片段留在旧账号下。
- **不影响谁**：iOS 和安卓的朋友在同一个房间里互通不受影响，房间只看 authorID，不管对方用什么方式登录。
- **以后要补**：步骤记在这里，不用重查。建 Services ID（主 App ID 选 `com.cassie.AISetlog`）→ Worker 加 `POST /auth/apple/callback` 接 `form_post`（iOS 请求了 `fullName`，`AccountStore.swift` 第 113 行，所以只能用 `form_post`）→ Services ID 加进 `APPLE_AUDIENCES`，同时把 `push.js` 用的 APNs topic 白名单拆成单独的变量 → 实测同一个 Apple ID 在网页授权和 App 内授权下 `sub` 是否一致。

### 3. 推送：Worker 只会发 APNs

- **现状**：`push.js` 只发 APNs；`PUT /push/device` 要求 token 是十六进制、topic 在 `APPLE_AUDIENCES` 里；`devices` 表没有平台字段。
- **问题**：FCM 的 token 含 `:`、`-`、`_`，会被拒；就算存进去也不会发。另外 iOS 的通知文案是 `loc-key` + 参数，由 iOS 本机的本地化文件拼出来，FCM 没有这个机制。
- **要做**：D1 加一个 migration 给 `devices` 加 `platform` 列；`putDevice` 按平台分别校验；`notifyRoom` 里安卓设备走 FCM HTTP v1（要一个 Firebase 服务账号密钥存成 secret），发 data 消息，文案由安卓 App 按 `format` + `args` 自己拼。
- **没做之前**：安卓打开 App 和回到前台时拉一次房间，不会漏数据，只是没有提醒。

### 4. 视频编码：iOS 传上来的大概率是 HEVC 的 .mov

- **现状**：iOS 录像用 `AVCaptureMovieFileOutput` 默认设置，上传 `video/quicktime`（`RoomAPIClient+Clips.swift`）。新 iPhone 默认是 HEVC；有没有 HDR 要看阶段 0 的 ffprobe。
- **安卓播放**：ExoPlayer 能读 `.mov` 容器；HEVC 大多数 2017 年以后的安卓机能硬解，便宜机型可能不行。HDR（HLG / Dolby Vision）在不支持的屏幕上会发灰。阶段 3 要检测解码能力，不能解时显示封面而不是崩。
- **安卓上传**：用 H.264 + AAC 的 `.mp4`。iOS 的 AVFoundation 能直接播，Worker 也收。不要为了「和 iOS 一样」去录 HEVC，兼容性更差。
- **根治办法**（以后再说）：让 iOS 录像时指定 H.264，或者在服务端转码。两个都超出这次范围。

### 5. 成片合成

- **拼接**：Media3 Transformer 的 `Composition` 可以按顺序拼片、叠文字和图片、混配乐。
- **淡化**：iOS 片段之间有交叉淡化，Media3 不直接支持（上次安卓尝试也卡在这）。方案：自定义 `GlEffect` 按时间做 alpha 混合，或者接受硬切。阶段 6 两版都做，给 Cassie 看了再定。
- **横竖混拍**：iOS 跟多数片段定方向，少数用模糊铺底（`DESIGN.md` §1 第 1 条、§6 第 5 条）。安卓要先把每段转成目标画幅，再拼；模糊铺底用两层：底层放大 + 高斯模糊，上层等比放进。
- **耗时**：Transformer 走硬件编码，速度和 iOS 接近，但要在中端机上实测 30 段的情况。

### 6. iOS 独有能力的对应方案

| iOS 能力 | 代码在哪 | 安卓方案 |
|---|---|---|
| DV 取景框烤进视频 | `CameraStyle.swift` 的 `CameraStyleBaker` | Media3 `OverlayEffect` 按同样逻辑画；写同一个元数据 key `com.cassie.oneday.camera-style`（Media3 的 MP4 muxer 支持 `mdta` 元数据，要实测 iOS 能读到） |
| 画中画双摄（前后摄同时录） | `ClipRecorder+DualCamera.swift`、`PiPComposer.swift`、`DualCameraStage.swift` | CameraX `ConcurrentCamera`（1.3 起）。只有部分机型支持，用 `availableConcurrentCameraInfos` 判断，不支持就隐藏入口。小窗位置照 `PiPInsetLayout.swift` |
| 锁屏和控制中心一键拍 | `LockedCapture/`、`CaptureControls/`、`CaptureShared/` | 快捷设置磁贴（`TileService`）+ 桌面小组件。锁屏直接拍安卓没有对应能力，入口放在磁贴里 |
| Image Playground 生成头像 | `Views/Avatar/AvatarSetupFlow*.swift` | 不做生成，只保留拍照抠头像和装饰 |
| Vision 抠人像 | `AvatarHeadExtractor.swift` | ML Kit Subject Segmentation |
| 语音输入心情 | `SpeechDictation.swift` | 安卓 `SpeechRecognizer` |
| 导入提醒事项 | `RemindersImport.swift` | 安卓没有系统提醒事项，去掉这个入口 |
| 后台导出成片 | `BackgroundFilmExport.swift` | WorkManager 前台服务（带进度通知） |
| SF Rounded 字体 | 全局 | 不能用，换 Nunito（见拍板第 3 条） |

### 7. 数据规则对不上会出的错

这些不改 Worker，但安卓写错就会出数据问题：

1. **day 跟时区走**：day 是按手机本地时区算的。iOS 和安卓要用同一个算法，否则同一天拍的片段在两端落到不同格子里。
2. **字幕两个字段要一致**：`overlayText` 和 `captionsJSON` 第一条不一致时，iOS 会丢掉整个字幕列表。
3. **UUID 大小写**：iOS 写大写。服务端两种都认，但 iOS 有地方按字符串拼前缀去比（`takeID(fromClipRecordName:)`），安卓统一写大写最稳。
4. **读房间不查成员身份**：`GET /rooms/{code}/clips` 等读接口只要登录就能读，不检查是不是成员（`rooms.js`）。这是现状，不是安卓引入的，但安卓测试时不要把测试房间的邀请码发到公开地方。
5. **开发期间写的是线上库**：所有测试只在测试房间里做；测试结束后用 App 里的删号流程清理测试账号，不直接改 D1。

---

## 查证范围

- 读了：`AGENTS.md`、`DESIGN.md`、`ios/AISetlog/` 目录结构（257 个 Swift 文件）、`OneDayAPI.swift`、`AuthService.swift`、`RoomAPIClient*.swift`、`RoomChatRecordCodec.swift`、`RoomPoke.swift`、`MoodSync.swift`、`Caption.swift`、`Challenge.swift` 的 day 计算、`CameraStyle.swift` 的烤框逻辑、`VideoStitcher` 对烤框元数据的用法、`workers/api/` 的 `wrangler.toml`、`README.md`、`index.js`、`auth.js`、`http.js`、`media.js`、`push.js` 前 80 行和发送部分、`rooms.js` 的路由和记录名校验、`migrations/0001_init.sql`；旧安卓工程的 README、`pubspec.yaml`、`OneDayMedia.kt` 开头和归档 commit。
- 没验：iOS 片段的实际编码（要 ffprobe）、Media3 写的 `mdta` 元数据 iOS 能否读到。两条都放进了对应阶段的验收。
- 没改：Worker、线上 D1 和 R2、iOS 代码。没 push。

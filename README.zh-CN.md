# 1Day（日日）

[English](README.md) · **中文**

**每天拍几段 2 秒的片子，和朋友放在同一个房间里，在 iPhone 上一键拼成 vlog。**

1Day 是一款原生 iOS 视频日记（SwiftUI + AVFoundation）。点一下拍 2 秒，DV 机取景框和日期直接拍进画面；留在「我的」日记里，或发到朋友房间按天互看，最后在手机本地合成 MP4，不把个人素材传给渲染服务器。

[官网](https://1day.cassieliang.com) · [中文官网](https://1day.cassieliang.com/zh) · [App Store](https://apps.apple.com/app/id6794565199) · [更新日志](https://1day.cassieliang.com/zh/updates)

<p align="center">
  <img src="landing-page/public/assets/app-theme-en.png" width="230" alt="在真实的 1Day App 里选主题">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-friends-en.png" width="230" alt="1Day 里带演示成员的共享故事">
  &nbsp;&nbsp;
  <img src="landing-page/public/assets/app-film-en.png" width="230" alt="1Day 里的成片">
</p>

截图是在独立的 iOS 模拟器构建里截的真实 App 界面。插画故事和共享成员都是演示数据，不是用户素材，也不能证明有真实的多人使用。

## 1.6 版（App Store 已上线）

**1.6 已于 2026 年 12 月 3 日通过 App Store 审核并上线**（[App Store](https://apps.apple.com/app/id6794565199)），`main` 分支当前开发版本为 **1.6.1 (build 39)**。底部有两个入口：**相机**和**房间**。

- **复古 DV 相机**：点一下拍 2 秒，REC、日期和边框直接拍进片子；支持 0.5x、1x、2x 三档变焦、横屏，以及前后双摄同时拍（小窗可拖动、缩放）。
- **全新房间页**：建房间并把 6 位邀请码发给朋友。顶部一排日期，有人拍过的日子下面带点，点哪天看哪天；片子完整显示不再裁边。
- **轻互动与通知**：点朋友头像只看 TA 今天的片子，长按看 TA 的全部，双击拍一拍；双击片子回爱心，长按选其他表情；房间内可聊天，支持 APNs 推送通知。
- **自己的日记**：存在「我的」里的片子只留在你的 iPhone 上，按天排好并可记心情，右上角日历可直达某一天。
- **一键拼成 vlog**：在 iPhone 本地用 AVFoundation 合成 MP4，支持原声、音乐、混合或自己录旁白；新增「帮我挑」，让 AI 挑片段并起标题（只发时间和字幕文字，不发视频）。
- **账号与清理**：支持 Apple 和 Google 登录，换手机后房间仍在。退出房间或删除账号会删掉对应的云端记录。

## 想法

多数日子是靠几个小瞬间被记住的，而不是一段长录像。1Day 给每个瞬间一条提示，让每段片段保持很短，最后再统一剪辑。结果是一支属于自己的影片，不需要相册里堆满素材，也不需要花一晚上用剪辑软件。

## 产品亮点

- **一天或七天。** 今天拍几个瞬间，或者一周内每天回来拍一段。
- **有引导，也可以自己来。** 从中英双语主题开始，自己写提示，或不按提示顺序、按时间拍。
- **刻意很短。** 片段可选 2、5、10 秒，并可把挑战锁定为竖拍或横拍。
- **和朋友一起。** 创建房间，用六位邀请码邀请朋友，把大家的片段收进同一个共享故事。
- **不只是片段列表。** 朋友可以留表情回应和评论，这些互动可以出现在最终成片里。
- **完整的相机流程。** 切换前后摄像头，回看一段，加叠加文字，或重拍同一个瞬间。
- **自动剪辑。** AVFoundation 把片段、音频、交叉淡化、标题卡、提示字幕、名字、日期、回应和评论合成在一起。
- **成片由你决定。** 预览结果，调整标题卡、字幕和转场长度，然后存到相册或分享 MP4。
- **本地优先。** 单人挑战不需要账号和后端。共享房间需要登录账号。
- **房间提醒。** 推送通知（APNs，由 Worker 发送）告知房间里的新片段、聊天和回应。
- **英文和简体中文。** 产品文案、提示、模板和权限说明跟随所选的 App 语言。

## 工作流程

```mermaid
flowchart LR
    Create["选模板<br/>或自己写"] --> Record["拍 2–10 秒片段"]
    Record --> Review["回看、加字幕、<br/>回应和评论"]
    Review --> Render["用 AVFoundation<br/>在手机上合成"]
    Render --> Keep["存到相册<br/>或分享 MP4"]

    Room["房间<br/>（Cloudflare Worker）"] <--> Review
```

## 工程实现

### 手机上的视频合成

`VideoStitcher` 加载并统一每段素材，保留摄像头的方向变换，建立交替的合成轨道，用交叉淡化混音，并通过 `AVVideoCompositionCoreAnimationTool` 加 Core Animation 叠加层。导出的 MP4 可直接分享，个人素材不会发到渲染服务器。

代价是：设备上的媒体行为比集中式渲染更难预测。实现里明确处理了方向、轨道生命周期、音频范围、空输入和模拟器限制。

### 本地优先的服务边界

`ChallengeStore` 持有可观察的 App 状态，存储和 I/O 交给别的组件：

```mermaid
flowchart TD
    Views["SwiftUI 视图"] --> Store["ChallengeStore"]
    Store --> Repo["ChallengeRepository<br/>挑战元数据"]
    Store --> Files["ClipFileStore<br/>本地媒体"]
    Store --> Sync["RoomSyncService"]
    Sync --> Cloud["Cloudflare Worker<br/>D1 + R2"]
    Store --> Reminder["ReminderService<br/>本地通知"]
    Files --> Stitcher["VideoStitcher"]
    Cloud --> Cache["已下载的片段缓存"]
    Cache --> Stitcher
    Stitcher --> Film["MP4 → 相册 / ShareLink"]
```

这样核心流程离线也能用，存储、协作、通知、拍摄和合成各自放在职责单一的组件后面。

### 后端：Cloudflare Worker

房间、成员、片段、回应、聊天、拍一拍和心情日记存在 D1；视频和头像存在 R2；房间提醒直接发给 APNs。App 已从 CloudKit 迁到这个 Worker（`workers/api`，地址 `auth.liangyue.site`）。每个接口都需要 bearer token，调用者始终是自己所写内容的作者。`workers/api/scripts/migrate-cloudkit.mjs` 负责把旧的 CloudKit 数据迁过来。接口和部署步骤见 [Worker](workers/api)。

### 幂等的协作

共享片段的 ID 由 `房间 + 成员 + 槽位` 推导。重拍会更新同一条记录，不会产生重复。房间码就是房间的键，所以加入房间是直接读取，不是查询。房间码只是方便邀请，不是安全密钥。

### 向后兼容的状态

已保存的挑战使用稳定的提示 key 和容忍版本差异的解码。旧的中英文提示字符串、旧版挑战默认值和最初的单挑战存储格式，都会被迁移或解析，不会丢掉用户的片段。

### 可选的提示建议

核心的单人拍摄流程留在手机上。用户请求建议时，App 会把他们写的那句话、提示条数、语言和一个随机的安装标识发给另一个 Cloudflare Worker。该 Worker 用 DeepSeek 生成提示建议，不会收到用户的视频片段。用户也可以不调用这个服务，自己写提示。配置见 [Worker](workers/suggest-prompts)。

## 技术栈

| 方面 | 实现 |
| --- | --- |
| App | Swift 5.9、SwiftUI、Observation、iOS 17+ |
| 拍摄 | AVFoundation（`AVCaptureSession`、`AVCaptureMovieFileOutput`） |
| 合成 | AVMutableComposition、AVVideoComposition、AVAudioMix、Core Animation |
| 协作 | Cloudflare Worker（`workers/api`）、D1、R2、APNs、Sign in with Apple、Google 登录、深度链接 |
| 持久化 | UserDefaults 里的 Codable 元数据，媒体存磁盘 |
| 通知 | UserNotifications |
| 网站 | React 19、Vite 6、预渲染的双语路由、Vercel |
| 可选的提示建议 | Cloudflare Worker（`workers/suggest-prompts`）、DeepSeek |
| 工程生成 | XcodeGen |

## 仓库结构

```text
ios/
├── AISetlog/
│   ├── App/               # App 入口和生命周期
│   ├── Models/            # 挑战、卡片、片段、模板、互动
│   ├── Presentation/      # 本地化的展示逻辑
│   ├── Resources/         # 主题、本地化和媒体夹具
│   ├── Services/
│   │   ├── Cloud/         # Worker API 客户端、认证和房间同步
│   │   ├── Media/         # 相机拍摄和 AVFoundation 合成器
│   │   └── Persistence/   # 元数据仓库和片段文件存储
│   └── Views/             # 首页、计划、心情、拍摄、成片、房间、头像、设置
└── project.yml             # XcodeGen 工程定义
landing-page/               # React/Vite 产品官网（1day.cassieliang.com）
workers/api/                # 后端：认证、房间、片段、聊天、推送（D1 + R2）
workers/suggest-prompts/    # 可选的拍摄提示服务
docs/                       # 产品文档、内测流程和素材
```

## 运行 iOS App

### 环境要求

- 装有 Xcode 和 iOS 17 或更新 SDK 的 macOS
- [XcodeGen](https://github.com/yonaskolb/XcodeGen)

```bash
cd ios
xcodegen generate --spec project.yml
open AISetlog.xcodeproj
```

选 `AISetlog` scheme，在 iPhone 或 iOS 模拟器上运行。模拟器可以走通产品流程和导出夹具；相机行为和 Core Animation 叠加层需要在真机上验证。

共享房间还需要一个 Apple Developer 团队（Sign in with Apple 和推送权限）和一个可访问的后端。App 连接的是 `auth.liangyue.site` 上的 Worker；想跑自己的后端，请部署 [`workers/api`](workers/api)。

## 运行官网

源码：[`landing-page/`](landing-page)。线上站点是 [1day.cassieliang.com](https://1day.cassieliang.com)（原 `1day.liangyue.site` 已 301 永久重定向至新域名）。

路由：`/`、`/updates`、`/privacy`、`/about` 是英文版，`/zh`、`/zh/updates`、`/zh/privacy`、`/zh/about` 是中文版。

```bash
cd landing-page
npm install
npm run dev
```

生产构建和本地预览：

```bash
npm run build
npm run preview
```

构建会生成客户端包并预渲染全部八个路由。

## 测试与限制

- `ios/AISetlogTests` 放纯逻辑单元测试（同步、离线缓存、上传重试、删号、邀请码、心情、导入、成片导出），CI 在 `macos-latest` 上和 swift-format lint 一起跑；界面仍在真机上看。
- 内测流程和保护隐私的结果模板留在 [docs/BETA_TESTING.md](docs/BETA_TESTING.md)；仓库不声称未经测量的留存或使用量数据。

## 项目状态

1Day 1.6 已在 [App Store](https://apps.apple.com/app/id6794565199) 上架。

## 许可证

[MIT](LICENSE)

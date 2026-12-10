# 1Day 1.6.1 — App Store 提交清单

2026-12-11 起草，对应构建版本 **1.6.1 (40)**。线上版本是 **1.6**（2026-12-03 上架），本版本聚焦 1.6 之后的稳定性修复、数据安全与隐私链接更新，同时完成国区 ASO 中文标题与关键词升级。

## 构建号核查结论

- `ios/project.yml` 原为 `MARKETING_VERSION: "1.6.1"`、`CURRENT_PROJECT_VERSION: "39"`（由 2026-11-26 提交 `354ae94 1.6.1 (39)` 设置，当时 PR #43 的 46 个 iOS 提交尚未合入）。
- 为避免 2026-11-26 的 build 39 已上传过 TestFlight/App Store Connect 导致重复 build 拒收，按仓库 `AGENTS.md` 规范将全部 3 个 target（`AISetlog`、`OneDayLockedCapture`、`OneDayCaptureControls`）的 `CURRENT_PROJECT_VERSION` 递增至 **40**。

## 1.6 → 1.6.1 真实变更台账

以下修复均来自已合入 `main` 的 PR #43（`6404fb4`）及本次发布准备提交：

1. **保存防丢片**（`2a395c4`、`a35f7b3`）：重拍和存草稿改用 `AtomicFile.install` 原子替换，失败保留旧片段；归档失败提示「没归档成功」且保留临时录像。
2. **成片与录后导出加固**（`2bdb5fd`、`d439c59`）：`VideoStitcher` 跳过损坏/缺失片段继续导出；录完后处理（转正、双摄画中画、裁剪、DV 边框）通过 `BackgroundTime` 申请后台时间；连续切换配乐时取消上一次导出。
3. **锁屏导入容错**（`7bc575a`）：`LockedCaptureImporter` 遇到损坏片段时跳过该条并继续导入其余正常片段。
4. **听写音频会话恢复**（`a035531`）：`SpeechDictation` 结束时恢复原始 `AVAudioSession` 类别/模式/选项，修复语音输入后全 App 播放无声。
5. **账号与会话安全**（`c9a6acd`、`780b8f8`、`98d8503`、`6794e47`）：心情日记记录所属账号防跨账号串传；401 只清理发起该请求时的旧会话；注销账号时先调云端清理心情记录、推送设备并将房主匿名化；AI 提示与「帮我挑」请求附带登录 token（服务端兼容无 token 的 1.6 旧版）。
6. **并发、崩溃防护与日志隐私**（`9473ec2`、`04cec2d`–`ad271a0`、`5cde73f`、`520db35`）：移除潜在崩溃的强制解包；开启 `SWIFT_STRICT_CONCURRENCY=complete` 并清零警告；`ClipRecorder.secondaryPreviewLayer` 恢复 `weak`；日志统一迁至默认打码的 `os.Logger`。
7. **隐私政策域名更新**（本 PR，`SettingsView.swift`）：设置页隐私政策链接从 `1day.liangyue.site` 更新为 `1day.cassieliang.com`。

> 备注：在 2026-11-26 的 `1.6 (38)`（`1314cb0`）与 `1.6.1 (39)`（`354ae94`）之间还存在两项交互提交：`94e2cfa`（首次启动不强制登录，可先自己拍拍看）与 `04f5634`（房间页今日先拍后看）。`StoreCopy.md` 的 1.6.1 更新日志仅列出上面确认的稳定性与质量改进，不夸大或重复写未确认基线的功能。

## 国区 ASO 字符数与合规核对表

| 字段 | 语言 | 推荐内容 | 字符数 / 上限 | 核对结果 |
| --- | --- | --- | --- | --- |
| App 名称 | zh-Hans | `1Day - 复古DV视频日记与合拍Vlog` | 22 / 30 | 通过（备选 2 为 20 字，备选 3 为 19 字） |
| App 名称 | en-US | `1Day: Video Diary & Day Vlog` | 28 / 30 | 保持不变 |
| 副标题 | zh-Hans | `和朋友拍同一天的视频日记` | 12 / 30 | 保持不变 |
| 副标题 | en-US | `Film one day, with friends` | 26 / 30 | 保持不变 |
| 关键词 | zh-Hans | `异地闺蜜,异地恋,每日一秒,双摄,前后同拍,画中画,共享相册,生活记录,心情,免费,自动剪辑,回忆,老式摄像机,日常打卡,一起拍,情侣,成片,留念,短片,日历,手账,语音,旁白,配乐,拼接,碎片` | 97 / 100 | 通过（无标题/副标题重复词，无竞品商标词） |
| 关键词 | en-US / ar-SA | `1 second,daily,shared,camcorder,retro,dv,mood,journal,memories,dual camera,pip,besties,stitch,clips` | 99 / 100 | 通过（无标题/副标题重复词，无竞品商标词） |
| 推广文本 | zh-Hans | 见 `StoreCopy.md` | 60 / 170 | 通过 |
| 推广文本 | en-US | 见 `StoreCopy.md` | 137 / 170 | 通过 |
| 隐私政策 URL | zh-Hans | `https://1day.cassieliang.com/zh/privacy` | — | HTTP 200 已验 |
| 隐私政策 URL | en-US | `https://1day.cassieliang.com/privacy` | — | HTTP 200 已验 |

## App Store Connect 提交 3 步清单

1. **归档并上传新构建**：本 PR 合入 `main` 后，切回 `main` 拉取最新代码，执行 `cd ios && xcodegen generate --spec project.yml`，用 Xcode 归档并上传 **1.6.1 (40)** 到 App Store Connect（等待处理约 10–30 分钟）。
2. **新建 1.6.1 版本并更新元数据与 ASO**：
   - 在 App Store Connect 新建 iOS 版本 `1.6.1`，选中构建 **1.6.1 (40)**。
   - **简体中文（zh-Hans）**：将 App 名称改为 `1Day - 复古DV视频日记与合拍Vlog`（或另两个备选之一），粘贴 `StoreCopy.md` 中的新版推广文本、描述（含 `1day.cassieliang.com/zh/privacy`）、关键词与 1.6.1 更新日志。
   - **英文（en-US / ar-SA）**：App 名称保持 `1Day: Video Diary & Day Vlog`，粘贴 `StoreCopy.md` 中的英文推广文本、描述（含 `1day.cassieliang.com/privacy`）、关键词与 1.6.1 更新日志。
   - 左侧「App 隐私」与「App 信息」里的隐私政策 URL 统一更新为 `https://1day.cassieliang.com/privacy`（中文区 `https://1day.cassieliang.com/zh/privacy`），支持网址更新为 `https://1day.cassieliang.com`。
3. **核对审核备注并提审**：无需重拍截图（无大改版 UI），App 隐私采集类别与 1.6 相同无需新增，粘贴下方审核备注，点击「添加以供审核」→「提交审核」。

## App 隐私说明

- 与 1.6 相比未新增任何数据收集类别，沿用 1.6 已申报的 5 项（姓名、照片或视频、其他用户内容、用户 ID、设备 ID，均用于 App 功能、关联到用户身份、不用于追踪）。
- 1.6.1 补齐了注销账号时对云端心情记录与推送设备的清理，进一步满足审核对账号删除完整性的要求。
- 隐私政策网页域名已由 `1day.liangyue.site` 迁至 `1day.cassieliang.com`（旧域名保留 301 永久重定向）。

## 审核备注（en-US）

```text
1Day records short clips and stitches them into a film on-device.

Version 1.6.1 is a stability and data-safety release: atomic clip saving,
resilient vlog export and lock-screen import, audio session restoration after
voice dictation, per-account mood scoping, safer 401 session handling, more
complete server-side account deletion, and an updated privacy policy domain
(https://1day.cassieliang.com/privacy).

No sign-in is needed to try the app. On the first screen tap
"Try it on my own first". Filming, Mine and making a vlog all work without
an account, and clips stay on the device.

Sign-in is asked for only when a feature shares with friends: creating a room,
joining with an invite code or link, and sending a clip to a room. Sign in with
Apple and Sign in with Google are offered; your own Apple ID works, and no demo
account is needed. After signing in, the action you tapped continues.

Core loop, no account:
  1. Tap the Camera tab, tap the shutter once (it films a short clip)
  2. Tap "Done". The clip appears in Mine
  3. In Mine, tap "Make vlog" -> "Make" to stitch the day's clips

Rooms with friends need two signed-in accounts on two devices:
  create a room, send the invite code, join with the code on the second device.
  In a room: tap a date to see that day, tap a friend's avatar to see only
  their clip, long-press for all of theirs, double-tap the avatar to send a
  nudge (a push notification to that friend). Double-tap a friend's clip to
  send a heart; long-press it for more reactions.

"Pick for me" sends the text labels of the user's clips (times and captions,
not the video) to our server, which asks DeepSeek to choose clips and suggest
a title. Nothing is stored. It falls back to an on-device pick when offline.
```

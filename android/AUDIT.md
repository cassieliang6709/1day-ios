# 安卓版差距清单（对照 iOS 源码）

2026-12-23 夜间写。iOS（`ios/AISetlog/`）是参照，`DESIGN.md` 是规范。工程师按自己负责的那块从 P0 往下改。

- **P0**：坏了，或者一眼看上去就是坏的
- **P1**：明显跟 iOS 不一样，用户会注意到
- **P2**：打磨

分工：

| 谁 | 管哪些 |
|---|---|
| 总负责（feat/android-app） | 第 1 节共享层：`ui/theme/`、`ui/design/`、`ui/shell/`、截图测试 |
| 工程师 A | 第 2 节：拍摄、回看、片段播放、「我的」、成片 |
| 工程师 B | 第 3 节：房间列表、房间页、聊天、个人页、建房、加入、设置、登录、引导 |

工程师不改第 1 节的文件。需要共享组件改动，写进报告，由总负责来改。

## 0. 看图：不开模拟器的截图测试

```bash
cd android && ./gradlew recordRoborazziDebug --tests '*ScreensTest*' --max-workers=2
```

图会输出到 `android/screenshots/`（git 不追踪）。第一次跑时 Robolectric 要用一个 207MB 的安卓运行时，已经通过代理下载好，放在 `~/.m2` 里，三个 worktree 共用；如果测试卡在 `testDebugUnitTest` 不动，先查这个 jar 在不在。页面清单在 `app/src/test/java/com/cassie/oneday/screens/ScreensTest.kt`，新页面加一行 `Page(...)`。当前截图里的数据都是空的（没登录、没片段），只能看布局和样式，看不出有数据时的样子。

---

## 1. 共享层（总负责）

| 级别 | 问题 | iOS 怎么做 | 改法 |
|---|---|---|---|
| ✅ 已做 | `ui/design/Depth.kt`：`oneDaySoftShadow`、`oneDayGlow`、`glassSurface`、`overVideoControl`、`OneDayCanvas` 可以直接用 | | 页面要用景深效果时，调这几个，不要自己写 `shadow()` |
| P1 | 整个 App 看着发平：没有景深 | `OneDayCanvas` 背景有模糊光斑（`DesignSystem/OneDaySurfaces.swift:3-45`）；`glassSurface`、材质毛玻璃（同文件 `:61-104`）；卡片和按钮带 `oneDaySoftShadow` / `oneDayGlow`（`Resources/Theme.swift:247-269`） | 加共享的 `Modifier.oneDaySoftShadow()`、`oneDayGlow()`、`glassSurface()` 和 `OneDayCanvas` 背景，再给共享组件补上 |
| ✅ 已修 | `SoftActionButton` 底色用错 | `SoftActionStyle` 是 `surface`（白）+ 1pt `hairline` 描边 + 软阴影 0.6（`OneDayControls.swift:39-52`） | Android 用的是 `surfaceSoft`，没描边也没阴影（`Components.kt:95-101`）。登录页、房间页都用它，改一处全改 |
| ✅ 已修 | `PrimaryActionButton` 没有光晕 | 主按钮带 `oneDayGlow`（`OneDayControls.swift:18-36`） | 加 glow |
| ✅ 已修 | `IconBubble` 是一个扁平圆（新参数 `overVideo = true` 用在视频上面） | 材质模糊 + 白色 55% 描边 + 阴影（`OneDayControls.swift:99-142`） | 跟着 glassSurface 一起改 |
| P1 | 字体不是圆体 | 每个字号都是 `design: .rounded` | SF Rounded 不能打包进 Android。换成可以免费打包的圆体（Nunito / Quicksand，OFL 授权），只管西文和数字，中文回退系统字体 |
| ✅ 已修 | 底部 tab 切换时胶囊直接跳过去 | `matchedGeometryEffect` 让胶囊滑过去，切换时有触感反馈（`FloatingTabBar.swift:20-54`） | 用 `animateDpAsState` 让指示胶囊滑动；切换时触感反馈 |
| P1 | 设置、登录、加入房间全是整页推进 | 都是 sheet：半屏或大屏，能下拉关掉 | `ui/shell` 给这三个加 `ModalBottomSheet` 的入口；页面内容不用改 |
| P2 | 关闭按钮的样式各页不统一 | 一律用 `IconBubble(xmark)` | 共享一个 `CloseBubble`，工程师各自换上 |
| P2 | 底部 tab 栏的底色 | `.regularMaterial` | 跟 glassSurface 一起改 |
| P2 | 头像颜色和 iOS 的 `Identity.tint` 色值不一样 | `Theme.swift:114-121` | 用同一组 8 个色值 |
| P2 | 蓝色皮肤的 `brandLight` 是写死的 4D93FF | iOS 按 HSB 从品牌色算（`Theme.swift:66-82`） | 用同样的算法 |

已经对上的，不用动：颜色色值、间距（4/8/12/16/20/28）、圆角（12/14/24/32）、`ToolButton`、`ClipTileFrame`、`EmptyShootTile`。

---

## 2. 工程师 A：拍摄、回看、播放、我的、成片

### 截图里一眼能看到的

- **P0** 拍摄 tab 没有权限时，显示「相机 / 通知」那一页，主按钮「好的」被底部 tab 栏盖住，点不到（截图 `03-camera.png`；Cassie 的录屏里也是这样）。`CameraScreen.kt` 里的权限页底部要留出 `OneDaySpace.tabBarClearance`。这一页本身也太空了，可以对照 iOS `PermissionPrimerView.swift` 改。
- **P1** 成片页在没有片段时，把异常信息「no clips」原样显示在页面上（`05-film.png`，来源是 `FilmMaker.kt:41` 的 `StitchFailed`）。改成双语的空状态，或者在没有片段时直接不让进这个页面。

### 片段播放

- **P0** 点开一个片段，看到的是一整块黑底全屏播放器，右上角一个 X，加的字幕不显示（`ui/social/ClipPlayback.kt:72-105`，`ui/mine/MinePlayer.kt:30-54`）。iOS 的 `ClipPreviewView` 是这样的：同一段视频模糊后铺满背景，视频是 24 圆角的卡片，上下有渐变遮罩，顶部有「第 N 天 · 标题」胶囊，左上关闭，右上聊天按钮和 ··· 菜单，下面有作者和时间、可以拖的字幕，最底下一排操作按钮（`ClipPreviewView.swift:201-226`、`+TopBar.swift:33-95`、`+Controls.swift`）。先把字幕、模糊背景、圆角卡片和关闭按钮做出来，操作按钮可以晚一步。
- **P0** `DayPlayerOverlay` 用的是系统控制条（`useController = true`，`MinePlayer.kt:45`），整个 App 只有这里是这个样子。
- **P2** 同一个关闭动作，一个在左上（`MinePlayer.kt:48`），一个在右上（`ClipPlayback.kt:97`）。

### 成片 / vlog

- **P0** `FilmPlayer` 用的是系统控制条（`FilmScreenUi.kt:140-156`）。iOS 的 `VlogPlayer` 是圆角卡片：点一下显示或隐藏控制，暂停时中间一个 62pt 的毛玻璃播放钮，带软阴影和细描边（`VlogPlayer.swift:88-135`）。
- **P1** 「换顺序」是一个列表弹窗，靠上下箭头挪（`FilmDialogs.kt:60-83`）。iOS 是全屏页：上面大图循环播放选中的片段，下面是可以拖动排序的缩略图胶片条（`LibraryVlogArrange.swift`）。
- **P1** 「调整」只有两个开关（`FilmDialogs.kt:35-50`）。iOS 是把工具行换成配乐面板：原声 / 音乐 / 混音三段、按心情换一首、配音（`LibraryVlogSheet.swift:93-113`、`FilmSoundtrackPanel.swift`）。
- **P1** 成片两侧是黑边，iOS 用模糊背景铺满（已知差距）。
- **P2** 顶部一直挂着返回箭头和标题；iOS 是沉浸式页面，右上一个 X。

### 拍完后的回看

- **P1** 没有关闭按钮，只能左滑丢掉或按返回键（`ReviewScreen.kt:102-109`）。iOS 左上角一直有 X（`RecordClipView+Lifecycle.swift:101`）。
- **P1** 「重拍」是自己画的胶囊，和主按钮一样高（`ReviewScreen.kt:158-170`）。应该用共享的 `ToolButton`：44 的圆形图标，文字放在图标下面（iOS `RecordClipView+Review.swift:48-56`）。
- **P2** iOS 回看时的字幕只是居中一行文字（`CaptionEditors.swift:3-34`），拖动和配色留到片段播放页。Android 在这里就给了完整的贴纸编辑器。

### 拍摄

- **P1** 顶栏只有「自由拍摄」几个字（`CaptureScreen.kt:105-109`）。iOS 是 1Day 标志加标题（`RecordClipView+Lifecycle.swift:136-146`）。按 DESIGN.md 减字的原则，不放字也可以，但不要放一行孤零零的「自由拍摄」。
- **P2** iOS 没有 2/5/10 秒选择器，片段固定 2 秒（`RecordClipView.swift:54-56`）。Android 多了一个（`CaptureScreen.kt:147,193-214`）。去不去掉需要问 Cassie。
- **P2** 变焦条只有黑色 32% 底（`ZoomControlRow.kt:29-33`）。iOS 是黑色 28% + 毛玻璃 + 白色 22% 描边。
- **P2** 没有横拍和双摄按钮（属于功能差距，见 `docs/android/STATUS.md`）。

### 我的

- **P1** 「日历」打开的是一个日期文字列表（`MineHeader.kt:96-111`）。iOS 是月历：星期栏、7 列、可以左右翻月、每天下面有心情点（`DayStrip.swift:16-44`）。
- **P1** 心情选择：表情下面没有文字，选中只是背景变浅，也没有「完成」按钮（`MoodUi.kt:89-120`）。iOS 选中时放大到 1.08 倍，加品牌色描边和打勾；没选中的变暗；下面有备注框和「完成」（`MoodTodayCard.swift:40-92`、`DailyCheckInSheet.swift`）。
- **P2** 还没选心情时显示实心笑脸（`MoodUi.kt:83`），看起来像已经选过。iOS 用虚线脸 `face.dashed`。
- **P2** 备注框多了一个麦克风按钮，iOS 没有。

已经对上的：顶栏顺序、选择模式、按天分组的三列网格、空着的「今天」格子。

---

## 3. 工程师 B：房间、朋友、聊天、设置、登录、引导

### 房间页

- **P1** 「拍一段」出现了两次：自己的空格子一直在（`RoomClipGrid.kt:84-86`），头像行的 + 也能拍。iOS 的网格里不放没拍的人（`RoomFrames.swift:53-56`），整个房间都没人拍的时候才放一个「拍一段」（`StoryTimelineView+Room.swift:76-79`）。DESIGN.md 要求一个操作只有一个按钮。
- **P1** 一个人当天拍了几段，网格里只显示第一段（`RoomClipGrid.kt:124`）。iOS 可以左右翻，下面有页码点（`PersonFrame.swift:74-87,253-266`）。
- **P1** 头像不能长按，没有「只看今天的 / 看 TA 的全部 / 拍一拍」菜单（`RoomPeopleRow.kt:76-85`）。DESIGN.md 写了这个菜单，iOS 在 `RoomStories.swift:79-87`。
- **P1** 拍一拍时头像不晃，也没有触感反馈（iOS `RoomStories.swift:32,56-63`）。
- **P1** 房间页里没有邀请入口。iOS 在头像行最后放了一个虚线框的「+ 邀请」（`StoryTimelineView+Room.swift:230-243`）。
- **P1** 不能改房间名。iOS 点标题就能直接改（`TimelineHeader.swift:19-73`）。
- **P1** 「大家今天都拍了」的卡片没做：`Strings.everyoneFilmedToday` 已经有了，但没有地方用（iOS `StoryTimelineView+Room.swift:70-73`）。
- **P1** 「今天」按钮只看选中的是不是今天（`RoomScreen.kt:141`）。iOS 在日期条翻到别的周时也会显示（`StoryTimelineView+Room.swift:179-183`）。
- **P2** 底部输入栏和没登录的提示条是实色底；iOS 是材质毛玻璃。

已经对上的：双击点爱心、长按出 5 个表情加拍一拍、表情角标、锁住的格子、视频完整显示不裁切。

### 房间列表（底部 tab「房间」）

说明：新的「A + C」布局和 DV 皮肤在 feat/rooms-restyle 分支上，设计会话已经撤回，**今晚不合并、也不照着它改**。下面这些只针对现在的布局。

- **P1** 卡片封面上不显示最新片段的字幕。iOS `PortraitTile.swift:48-71` 底部有渐变遮罩，字幕叠在上面。
- **P1** 没有「有新片段」的小红点，也没有记录每个房间上次看到哪里（iOS `PlansHomeView.swift:24-25`、`PortraitTile.swift:22-27`）。
- **P1** 头像堆最多显示 3 个，多出来的人不显示（`RoomsScreen.kt:216-240`）。iOS 的 `RoomAvatarLayout` 会把每个人都摆出来（`AvatarStack.swift:114-139`）。
- **P1** 「房间」标题是 22sp bold；iOS 是 28pt heavy（`PlansHomeView+Rooms.swift:166`）。
- **P2** 自己的头像没有 you 的描边；也没有「邀请中」的虚线状态。
- **P2** 没有封面时，占位格子里没有 `video.fill` 图标。

### 聊天

- **P1** 同一个人连着发几条，每条都带头像和名字（`ChatRows.kt:39-99`）。iOS 会把连续的合并（`RoomChatConversation+Rows.swift:14-32`）。
- **P2** 引用某个片段的回复没有左边竖线，也不能点过去（iOS `:172-202`）。
- **P2** 长按删除是居中弹窗（`ChatScreen.kt:179-191`）。iOS 是贴着气泡弹出的菜单。
- **P2** 片段事件行的播放图标和时间太小（`ChatRows.kt:121-133`）。iOS 是 20pt 的 `play.fill` 带阴影，时间是 20pt 粗体。

### 个人页

基本对上。**P2**：返回按钮换成共享 `IconBubble`；背景换成 `OneDayCanvas`（等共享层做好）。

### 建房间

- **P2** 建好后多了一页「6 位码 / 分享 / 进入房间」（`CreateRoomScreen.kt:78-150`）。iOS 建完直接进房间，邀请在房间页里做。要不要去掉需要问 Cassie。
- **P2** 输入框用的是 Material 的 `OutlinedTextField`，样式和 App 其他地方不一致。
- **P2** 「取消」是文字链接，iOS 用 X 按钮。

### 加入房间

基本一模一样。**P1**：iOS 是半屏 sheet（共享层来改入口）。**P2**：没有头图标，也没有背景渐变。

### 设置

- **P1** 没有切换皮肤（奶油 / 蓝）的选项。iOS 在 `SettingsView.swift:301-310`，主题里两个皮肤都有了。
- **P2** 分组卡片没有毛玻璃（等共享层）；账号几行的颜色都一样（iOS 已登录是薄荷绿，删除账号是红）；名字旁边没有铅笔图标。

### 登录

- **P1** 是整页，不是半屏 sheet（共享层来改）。
- **P2** 「用邮箱登录」按钮跟着 `SoftActionButton` 修好就对了。
- 没对比：邮箱验证码页的细节（倒计时、出错状态）。

### 首次打开的引导

- **P1** Android 完全没有。iOS 是欢迎页 → 权限说明页 → 设头像（`FirstRunOnboardingView.swift`、`PermissionPrimerView.swift`、`AvatarSetupFlow.swift`）。字符串已经有了（`StringsGenOnboarding.kt`），但没有地方用。量比较大，可以放在其他 P1 之后。

---

## 没查的

- TalkBack 读屏和 VoiceOver 是否对等
- 设头像流程的细节
- 有数据时的截图：现在的截图测试没有假数据，这部分等加了假数据再补

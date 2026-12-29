# 2026 跨年合拍小程序

两页：`pages/reel` 看合拍、分享；`pages/capture` 拍或选 2 秒，凑进房间。没有支付，也不显示价格。

## AppID

| AppID | 原来的小程序 | 说明 |
|---|---|---|
| `wx6443bed7f0984d5d` | `fashion-wechat-miniprogram` 仓库 | 已填在 `project.config.json` |
| `wx9c91be82fd0dced3` | 正助 | 备选，换的话改 `appid` 这一行 |

上传会成为该 AppID 下的新版本，发布后替换原来的小程序。先确认那个小程序不再用，名称和类目也要一起改。

## 发版 3 步

1. **配域名**：微信公众平台 → 开发 → 开发设置 → 服务器域名，`request 合法域名` 加 `https://auth.liangyue.site`。
2. **预览**：微信开发者工具导入本目录，真机预览，走一遍「拍 → 凑进 → 分享」。
3. **上传提审**：开发者工具点「上传」，再到公众平台「版本管理」提交审核。

默认不发请求（`apiMode: 'demo'`），所以第 1 步可以等接口要上线时再做。

## 提审前要确认

- **域名备案**：微信要求服务器域名[完成 ICP 备案](https://developers.weixin.qq.com/miniprogram/dev/framework/ability/network)。`liangyue.site` 没备案的话第 1 步加不进去，只能先用本地数据上线。
- **隐私指引**：页面用到相机、麦克风、相册和剪贴板，要在公众平台「用户隐私保护指引」里声明，否则接口调用会被拒。
- **AI 类目**：`light-reaction` 返回模型写的句子，属于深度合成。开发者社区的说法是个人主体选不了这个类目（未在正式规则里核实）。没有类目就不要把 `utils/config.js` 的 `apiMode` 改成 `auto`。
- **App 链接**：「复制 App 链接」可能被审核当成引导下载。被打回就删掉 `reel.wxml` 里那个按钮。

## 接口

`utils/config.js` 的 `apiMode`：

- `demo`（现在）：不发请求，全部用本地数据。
- `auto`：先请求后端，失败、超时或响应带 `fallback: true` 时用本地数据。域名和 AI 类目都通过后再切。

`light-reaction` 和 `entitlement` 现在要登录 token，小程序访客会拿到 401。切到 `auto` 前后端要先放开。

凑的那一格存在本机，下次打开还在；朋友看不到，因为后端没有给访客上传的接口。

## 测试

在装了 `playwright-core`、本机有 Chrome 的目录里运行：

```bash
node --test --test-timeout=30000 <仓库>/wechat-miniprogram/tools/tests/miniprogram.test.mjs
```

测试用浏览器模拟小程序运行环境，能查逻辑和数据绑定，查不了真机上的排版、录像和权限弹窗。

## 素材

`assets/` 里的涂鸦、图标和分享封面由 H5 的手绘数据导出。改了 `web-ny2026-h5/js/doodles.js` 后，先起 H5 的本地服务，再在装了 `playwright-core` 的目录里运行：

```bash
node <仓库>/wechat-miniprogram/tools/render-assets.cjs http://127.0.0.1:8126
```

`styles/hand-font.wxss` 内嵌两份字体（都是 SIL OFL 1.1）：

- 小赖字体，只含 `reel.wxml` 用到的字，见 `assets/OFL.txt`。
- OneDay Print Kai（霞鹜文楷的改名裁剪版，和 App 一致），只含 `utils/room.js` 里的句子，见 `assets/OneDayPrintKai-OFL.txt`。就是 H5 的 `print-kai-lines.woff2`，重裁方法见 H5 的 README。

完整的文楷有 1.5 MB，放不进 2 MB 的主包。模型写的句子只要有一个字不在子集里，整句就用系统字体，不混排。

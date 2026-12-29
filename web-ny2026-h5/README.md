# 2026 跨年合拍 H5

纯静态页面，没有构建步骤。微信里打开就能看合拍、凑一格、存跨年相纸。

## 本地看

```bash
python3 -m http.server 8126 --directory web-ny2026-h5
# http://127.0.0.1:8126/?room=1228&by=小鹿
```

直接双击 `index.html` 也能看，但浏览器不许 `file://` 页面导出图片，生成相纸要走上面的地址。

## 链接参数

| 参数 | 作用 | 不合法或没写时 |
|---|---|---|
| `room` | 房间号，4–12 位大写字母或数字 | `1228` |
| `by` | 邀请人称呼，最多 8 个字 | 小鹿 |

邀请人不能用 `from`：微信分享时会自己加 `from=singlemessage`，会覆盖掉。

## 部署

```bash
npx wrangler pages deploy web-ny2026-h5 --project-name <项目名>
```

部署后把 `index.html` 里的 `og:image` 改成完整网址。

## 接口

`js/config.js` 的 `apiMode`：

- `demo`（现在）：不发请求，全部用本地数据。
- `auto`：先请求 `https://auth.liangyue.site`，失败、超时（普通接口 2.5 秒，`light-reaction` 8 秒）或响应带 `fallback: true` 时用本地数据。

切到 `auto` 前，后端要先做两件事：

1. 给 H5 的域名加 CORS 响应头。`workers/api` 现在一个都没有，浏览器会拦掉全部请求。
2. 让没登录的访客能调 `light-reaction` 和 `entitlement`。这两个接口现在要登录 token，H5 访客会拿到 401。

## 现在还是示例的部分

- 房间里的 5 位朋友是固定示例，页面上写着「示例房间」。后端没有给访客读房间成员、上传片段的接口。
- 访客凑的那一格只在自己手机上，刷新就没了，朋友看不到。
- 「预约」只记在访客这台手机的浏览器里，后台收不到名单。

## 测试

在装了 `playwright-core`、本机有 Chrome 的目录里运行：

```bash
node --test --test-timeout=30000 <仓库>/web-ny2026-h5/tests/*.test.mjs
```

加上 `SHOTS=<目录>` 会顺便存截图。

## 字体

相纸那句话和 App 一样用霞鹜文楷的改名裁剪版 OneDay Print Kai（SIL OFL 1.1，见 `assets/OneDayPrintKai-OFL.txt`）：

- `print-kai-lines.woff2`（29 KB）只含 `js/room-data.js` 里的句子，打开页面就加载。
- `print-kai.woff2`（1.5 MB）含 GB2312 的 6763 个汉字，收到模型写的句子才加载。
- 字体 4 秒内没到，或句子里有它没有的字，整句改用系统字体，不混排。

改了 `js/room-data.js` 的句子要重新裁小的那份。小程序用的是同一份，所以两边的句子一起裁：

```bash
cat web-ny2026-h5/js/room-data.js wechat-miniprogram/utils/room.js > /tmp/lines.txt
pyftsubset web-ny2026-h5/assets/print-kai.woff2 --text-file=/tmp/lines.txt --flavor=woff2 --layout-features='' \
  --no-hinting --output-file=web-ny2026-h5/assets/print-kai-lines.woff2
```

其余手写字是小赖字体（SIL OFL 1.1，见 `assets/OFL.txt`），只打包了页面用到的字。改了手写文案要重新裁：

```bash
cat web-ny2026-h5/js/*.js web-ny2026-h5/index.html > /tmp/chars.txt
pyftsubset Xiaolai.ttf --text-file=/tmp/chars.txt --flavor=woff2 --layout-features='' \
  --output-file=web-ny2026-h5/assets/xiaolai-subset.woff2
```

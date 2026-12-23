# 1Day 安卓版上架清单（2026-12-23）

## 结论

先上 Google Play，国内应用商店暂缓。

- Google Play：账号开好后 2–4 周能上线。卡点是账号类型和测试期，技术上缺的都能补。
- 国内商店（小米、华为、应用宝等）：卡在资质上。后端在 Cloudflare（境外），工信部 APP 备案和 ICP 备案都要求国内接入，1Day 又带房间、分享，属于社交类，审核更严。这些不是改代码能解决的，等安卓版在 Google Play 跑稳了再评估。

## 要 Cassie 拍板的

1. **用哪种 Google Play 开发者账号**：推荐用公司（Liangyue Hangzhou）开组织账号。
   - 组织账号：要邓白氏编码 D-U-N-S（企业的国际身份编号，免费申请，常见要等 1–4 周）。好处是不用跑「12 个测试者连续测 14 天」，商店里显示公司名。
   - 个人账号：当天就能开，25 美元。但 2023-11-13 之后注册的个人账号，第一次上线前必须让至少 12 人连续 14 天参加封闭测试。
   - 如果你已经有 Play 开发者账号，告诉我是哪种、哪年注册的。
2. **正式包名**：推荐 `com.cassie.oneday`。上架后永远不能改。
3. **商店名称**：推荐和 iOS 保持一致。

## 工程上还要做的（我来做）

- [ ] 正式包名：现在所有构建都是 `com.cassie.oneday.dev`，release 改成正式包名，debug 保留 `.dev`，两个能同时装在手机上
- [ ] 签名：生成上传密钥，开 Play App Signing。密钥文件和密码放本机，不进仓库（仓库是公开的）
- [ ] Google 登录：给正式包名 + Play 签名证书指纹（SHA-1）建 Android OAuth 客户端；核对后端 `GOOGLE_AUDIENCES`
- [ ] 打 AAB（Play 要求的安装包格式），开 R8 压缩混淆，并验证混淆后相机、上传、登录都正常
- [ ] 版本号规则：versionCode 每次上传 +1，versionName 跟 iOS 对齐
- [ ] 补完 `android/AUDIT.md` 里的 P1：圆体字体、设置/登录改成底部弹层、录制时 tab 栏变灰、成片转场真机验证
- [ ] 举报和拉黑：两端现在都没有。Google Play 的用户生成内容政策要求能在 App 内举报内容和用户。房间是邀请码私密分享，可能不算，但审核有被拒的风险。最省事的做法是在成员和片段的长按菜单里加「举报」（发邮件或写进后端）和「移出房间」，iOS 一起加

## 商店资料（我起草，你看）

- [ ] 隐私政策：现在的文案只写了 iPhone，要补上安卓、Google 登录和邮箱登录
- [ ] 删除账号网页入口：Play 要求提供一个网页链接，让用户不装 App 也能申请删号。现在隐私页只留了邮箱，最好单独做一个页面
- [ ] 数据安全表：照实际收集的数据填（账号邮箱、头像、视频片段、心情）
- [ ] 内容分级问卷、目标年龄
- [ ] 商店图：512×512 图标、1024×500 宣传图、手机截图（中英各一套）
- [ ] 中英文简介

## 上线顺序

1. 开账号（组织账号先申请 D-U-N-S）
2. 我把工程这一节做完，你在小米上过一遍 `android/AUDIT.md` 第 0 节的真机清单
3. 内部测试轨道：你和身边几个安卓用户先装
4. 个人账号：封闭测试 12 人 × 14 天，再申请正式发布；组织账号：直接提交正式发布审核（通常一周内）

## 来源

- Google Play 封闭测试要求（第三方整理，以 Play Console 为准）：https://www.testerscommunity.com/blog/google-play-closed-testing-requirements-2026 、https://ontest.app/blog/google-play-12-testers-14-days-requirement-explained
- 国内商店资质（第三方博客，以各商店官方说明为准）：https://blog.csdn.net/weixin_43972437/article/details/163310252 、https://www.icp110.cn/articles/article-35.html

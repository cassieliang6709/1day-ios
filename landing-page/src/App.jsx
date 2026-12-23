import { useEffect, useState } from 'react';
import { AndroidLogo, AppleLogo, ArrowRight } from '@phosphor-icons/react';

export const APP_STORE_URL = 'https://apps.apple.com/app/id6794565199';
export const ANDROID_APK_URL = 'https://github.com/cassieliang6709/1day-ios/releases/download/android-v0.1.0/1day-android-0.1.0.apk';
const COMPANY_ZH = '量越（杭州）电子商务有限公司';
const COMPANY_EN = 'Liangyue (Hangzhou) E-Commerce Co., Ltd. (量越（杭州）电子商务有限公司)';
const CONTACT_EMAIL = 'cassie@cassieliang.com';
const PORTFOLIO_URL = 'https://liangyue.site';

const HERO_SHOTS = ['mine', 'room', 'dual', 'vlog'];

export const COPY = {
  en: {
    'meta.title': '1Day — Film 2 seconds a day. Skip the editing.',
    'meta.description': 'Tap once for a 2-second camcorder clip, share a room with friends, and turn the week into a vlog on your iPhone.',
    'meta.privacyTitle': '1Day Video Diary Privacy Policy',
    'meta.privacyDescription': 'Learn how 1Day handles data for your own diary, shared rooms, and optional AI features.',
    'meta.aboutTitle': 'About us — 1Day',
    'meta.aboutDescription': `1Day is built and operated by ${COMPANY_EN}.`,
    'meta.updatesTitle': 'What’s new — 1Day',
    'meta.updatesDescription': 'New features and improvements, version by version.',
    'nav.features': 'Features',
    'nav.privacy': 'Privacy',
    'nav.updates': 'Updates',
    'nav.about': 'About us',
    'nav.lang': '中文',
    'nav.store': 'App Store',
    'nav.aria': 'Primary navigation',
    'store.aria': 'Download 1Day on the App Store',
    'store.cta': 'Get 1Day',
    'android.cta': 'Android beta',
    'android.aria': 'Download the 1Day Android beta (APK)',
    'hero.titleLead': 'Film 2 seconds a day.',
    'hero.titleEm': 'Skip the editing.',
    'hero.lede': 'Tap once for a 2-second camcorder clip. Keep it on your phone, or drop it in a shared room with friends and turn the week into a vlog.',
    'hero.secondary': 'What’s new in 1.6',
    'hero.meta': 'Free on iPhone (iOS 17+) and Android 10+ (beta APK) · No account needed',
    'hero.tablist': '1Day 1.6 screens',
    'step.0.tab': 'Mine',
    'step.0.caption': 'Your clips, kept by day on your iPhone.',
    'step.1.tab': 'Room',
    'step.1.caption': 'A shared timeline with friends.',
    'step.2.tab': 'Dual-cam',
    'step.2.caption': 'Front and back at once, with date baked in.',
    'step.3.tab': 'Vlog',
    'step.3.caption': 'Stitched on your phone, ready to save.',
    'showcase.title': 'Inside 1Day',
    'card.room.title': 'A room for your friends',
    'card.room.body': 'Send a 6-character code to start a room. Browse everyone’s clips by date without cropping, double-tap a clip for a heart, or double-tap an avatar to nudge someone.',
    'card.dual.title': 'Dual-cam with a camcorder frame',
    'card.dual.body': 'REC and the date are recorded right into each 2-second clip. Shoot wide or landscape, and move the front camera window wherever it fits.',
    'card.mine.title': 'A quiet diary just for you',
    'card.mine.body': 'Don’t want to share? Keep clips in Mine on your iPhone, add a mood for the day, and jump back through the calendar anytime.',
    'card.vlog.title': 'Turn clips into a vlog on your phone',
    'card.vlog.body': 'Pick the clips yourself, or tap “Pick for me” to let AI pick highlights and a title using only timestamps and captions. Keep original sound, add music, or record a voiceover.',
    'alt.room': '1Day 1.6 shared room screen with date strip, friend avatars, and uncropped clips',
    'alt.dual': '1Day 1.6 front and back dual-camera clip with camcorder REC frame and timestamp',
    'alt.mine': '1Day 1.6 Mine video diary sorted by day with mood badge and calendar button',
    'alt.vlog': '1Day 1.6 finished vlog player with Reorder, Adjust, Share, and Save buttons',
    'privacy.title': 'Your clips stay on your phone',
    'privacy.sub': 'You can film, keep a diary, and export vlogs without signing in. You only sign in with Apple or Google when you join a shared room.',
    'privacy.more': 'Read full privacy policy',
    'faq.0.q': 'Where are my clips stored?',
    'faq.0.a': 'Clips in Mine stay on your iPhone. Only clips you send to a shared room are uploaded to 1Day’s cloud service (Cloudflare R2; room metadata in Cloudflare D1).',
    'faq.1.q': 'Who can see clips I share in a room?',
    'faq.1.a': 'Anyone in the room. The 6-character code works as an invite, so anyone who has it can join and see shared clips.',
    'faq.2.q': 'Where is the vlog rendered?',
    'faq.2.a': 'Locally on your iPhone. A finished film leaves the app only when you save it to Photos or share it.',
    'faq.3.q': 'What does "Pick for me" or prompt generation send?',
    'faq.3.a': '"Pick for me" sends only clip timestamps and caption text, never videos. Prompt suggestions send only your sentence, prompt count, language, and a random rate-limit ID. Both features are optional.',
    'cta.title': 'Try it with a friend for 3 days',
    'cta.sub': 'Free on the App Store for iPhone (iOS 17+), and as a beta APK for Android 10+. English and Chinese.',
    'cta.secondary': '1.6 release notes',
    'footer.company': `© 2026 ${COMPANY_EN}`,
    'footer.privacy': 'Privacy Policy',
    'footer.store': 'App Store',
    'footer.android': 'Android APK',
    'footer.support': 'Support',
    'footer.portfolio': 'Made by Cassie',
    'legal.back': '← Back to 1Day',
    'legal.contact': 'Contact',
    'legal.privacyTitle': 'Privacy Policy',
    'legal.privacyDate': 'Updated December 4, 2026',
    'legal.privacyContactPrefix': 'Questions or deletion requests: ',
    'about.title': 'About us',
    'updates.home': 'Back to home',
    'updates.browse': 'Browse by version',
    'updates.eyebrow': '1Day · A little better, every day',
    'updates.title': 'App release notes',
    'updates.intro': 'New features and improvements, version by version.',
    'updates.statusReleased': 'Released',
    'updates.noteReleased': 'Features available in this version',
  },
  zh: {
    'meta.title': '1Day — 每天拍两秒，不用自己剪 vlog',
    'meta.description': '点一下拍 2 秒复古 DV 片段，留给自己当日记或和朋友建房间互看，在 iPhone 本地拼成一支 vlog。',
    'meta.privacyTitle': '1Day 视频日记隐私政策',
    'meta.privacyDescription': '了解 1Day 如何处理个人日记、共享房间和可选 AI 功能的数据。',
    'meta.aboutTitle': '关于我们 — 1Day',
    'meta.aboutDescription': `1Day 由${COMPANY_ZH}开发和运营。`,
    'meta.updatesTitle': '更新日志 — 1Day',
    'meta.updatesDescription': '看看每个版本带来的新功能与体验改进。',
    'nav.features': '功能',
    'nav.privacy': '隐私',
    'nav.updates': '更新日志',
    'nav.about': '关于我们',
    'nav.lang': 'EN',
    'nav.store': '下载 App',
    'nav.aria': '主导航',
    'store.aria': '在 App Store 下载 1Day',
    'store.cta': '下载 1Day',
    'android.cta': '安卓测试版',
    'android.aria': '下载 1Day 安卓测试版（APK）',
    'hero.titleLead': '每天拍两秒',
    'hero.titleEm': '不用自己剪 vlog',
    'hero.lede': '点一下拍 2 秒复古 DV 片段。可以只留给自己当日记，也可以和异地朋友建个房间互看，最后在手机里直接拼成一支 vlog。',
    'hero.secondary': '1.6 更新了什么',
    'hero.meta': 'iPhone（iOS 17+）和安卓 10 以上（测试版安装包）免费下载 · 不用登录也能拍',
    'hero.tablist': '1Day 1.6 真实界面预览',
    'step.0.tab': '我的',
    'step.0.caption': '留给自己的片段，按天存在手机里。',
    'step.1.tab': '房间',
    'step.1.caption': '和朋友共享的时间线。',
    'step.2.tab': '双摄',
    'step.2.caption': '前后镜头一起拍，自带日期边框。',
    'step.3.tab': '成片',
    'step.3.caption': '在手机本地拼好，直接存相册。',
    'showcase.title': '怎么用 1Day',
    'card.room.title': '和朋友建一个房间',
    'card.room.body': '发个 6 位邀请码就能一起拍。按顶部日期翻看大家每天的片段，画面完整不裁边；双击片段回爱心，双击头像拍一拍。',
    'card.dual.title': '前后双摄和复古 DV 边框',
    'card.dual.body': 'REC 和日期会直接拍进 2 秒画面里。支持 0.5x / 1x / 2x 和横屏，前置小窗想放哪就拖到哪。',
    'card.mine.title': '只留给自己的视频日记',
    'card.mine.body': '不想发给别人也没关系。片段按天排在「我的」里，顺手记个当天心情，点日历就能翻回任何一天。',
    'card.vlog.title': '在手机里拼成一支 vlog',
    'card.vlog.body': '自己选片段，或者点「帮我挑」让 AI 按时间和字幕帮你挑片起标题，视频不会传出手机。可以留原声、配音乐，或者自己录段旁白。',
    'alt.room': '1Day 1.6 朋友房间界面：顶部日期条、好友头像与完整 3:4 片段',
    'alt.dual': '1Day 1.6 前后双摄片段界面：带复古 DV 边框、REC 与时间水印',
    'alt.mine': '1Day 1.6 我的日记界面：按天排列的三列片段、心情图标与日历入口',
    'alt.vlog': '1Day 1.6 成片页面：视频播放器、换顺序调整分享与底部保存主按钮',
    'privacy.title': '你拍的先留在手机里',
    'privacy.sub': '自己拍、存进「我的」和导成片都不用登录。只有建房间或加入朋友房间时，才需要用 Apple 或 Google 登录。',
    'privacy.more': '看完整隐私政策',
    'faq.0.q': '片段存在哪？',
    'faq.0.a': '存在「我的」里的片子只留在你的 iPhone 上。只有你主动发到房间的片子，才会上传到 1Day 云端（片段存在 Cloudflare R2，房间元数据存在 Cloudflare D1）。',
    'faq.1.q': '分享到房间，谁能看到？',
    'faq.1.a': '房间里的成员。6 位房间码用来拉人进房，拿到码的人都可以加入并看到房里分享的内容。',
    'faq.2.q': 'vlog 在哪生成？',
    'faq.2.a': '在你的 iPhone 本地生成。成片只有在你选择存进相册或分享时，才会离开 App。',
    'faq.3.q': '「帮我挑」或生成拍摄提示，会发送什么？',
    'faq.3.a': '「帮我挑」只发送片段的时间和字幕文字，不发送视频。生成拍摄提示只发送你写的一句话、提示数量、语言和随机限流标识符，不发送视频或照片。两项都可以不用。',
    'cta.title': '叫上朋友拍三天试试',
    'cta.sub': 'iPhone（iOS 17+）在 App Store 免费下载，安卓 10 以上可下载测试版安装包，中英双语。',
    'cta.secondary': '看 1.6 更新日志',
    'footer.company': `© 2026 ${COMPANY_ZH}`,
    'footer.privacy': '隐私政策',
    'footer.store': 'App Store 商店页',
    'footer.android': '安卓安装包',
    'footer.support': '支持',
    'footer.portfolio': 'Cassie 的个人主页',
    'legal.back': '← 返回 1Day',
    'legal.contact': '联系我们',
    'legal.privacyTitle': '隐私政策',
    'legal.privacyDate': '更新日期：2026 年 12 月 4 日',
    'legal.privacyContactPrefix': '问题或数据删除请求：',
    'about.title': '关于我们',
    'updates.home': '返回首页',
    'updates.browse': '按版本浏览',
    'updates.eyebrow': '1Day · 一点点变好',
    'updates.title': 'App 版本更新',
    'updates.intro': '看看每个版本带来的新功能与体验改进。',
    'updates.statusReleased': '已发布',
    'updates.noteReleased': '此版本的主要功能',
  },
};

export const metadata = {
  zh: {
    title: COPY.zh['meta.title'],
    description: COPY.zh['meta.description'],
    privacyTitle: COPY.zh['meta.privacyTitle'],
    privacyDescription: COPY.zh['meta.privacyDescription'],
    og: '/assets/og-zh.png',
  },
  en: {
    title: COPY.en['meta.title'],
    description: COPY.en['meta.description'],
    privacyTitle: COPY.en['meta.privacyTitle'],
    privacyDescription: COPY.en['meta.privacyDescription'],
    og: '/assets/og-en.png',
  },
};

export function pageMetadata(locale, isPrivacy = false) {
  const base = metadata[locale];
  if (isPrivacy) {
    return { ...base, title: base.privacyTitle, description: base.privacyDescription };
  }
  return base;
}

const PRIVACY_SECTIONS = {
  en: [
    ['Overview', '1Day helps you record 2-second video clips and assemble them into a vlog on your phone. Clips in Mine and your personal diary data stay on your device. Shared rooms use 1Day’s cloud service and support Apple or Google sign-in so your rooms return on a new phone.'],
    ['Information we handle', 'The app may handle the name and stable identifier provided through Apple or Google sign-in, room membership, captions, reactions, chat messages, and video clips you choose to send to a shared room. Camera, microphone, and photo-library access are used only after you grant permission.'],
    ['Storage and sharing', 'Clips in Mine and your personal diary are stored on your device. Shared-room metadata is stored in Cloudflare D1, and clips and avatars you send to a room are stored in Cloudflare R2. A room code is an invitation, not a password: people who receive it can join that room and access its shared content. Finished films are rendered on-device and leave the app only when you choose to save or share them.'],
    ['Optional AI features', '"Pick for me" sends only clip timestamps and caption text to select clips and suggest a title; it never sends your videos. If you generate filming prompts from a sentence, only that sentence, prompt count, selected language, and a random installation identifier for rate limiting are sent—never videos or photos. Both features are optional.'],
  ],
  zh: [
    ['概览', '1Day 帮你记录 2 秒短视频片段，并在手机本地拼成一支 vlog。存在「我的」里的片段和日记数据保存在你的设备上。共享房间使用 1Day 的云端服务，支持 Apple 或 Google 登录，换手机后房间仍在。'],
    ['我们处理的信息', '应用可能会处理 Apple 或 Google 登录提供的名称与账号标识符、房间成员、文字说明、表情回应、聊天消息，以及你选择发到共享房间的视频片段。相机、麦克风和照片图库仅在你授权后使用。'],
    ['存储与分享', '存在「我的」里的片段和日记存储在你的设备上。共享房间的元数据存储于 Cloudflare D1，你选择发到房间的片段和头像存储于 Cloudflare R2。房间码是邀请方式，而非密码；收到房间码的人可以加入并访问其中的共享内容。成片在手机本地合成，只会在你选择保存或分享时离开应用。'],
    ['可选 AI 功能', '「帮我挑」仅发送片段的时间与字幕文字，用于挑选片段并起标题，不发送视频文件。如果你使用一句话生成拍摄提示，应用只发送这句话、提示数量、所选语言和随机安装标识符（用于限流），不发送视频或照片。两项功能均为可选。'],
  ],
};

const ABOUT_SECTIONS = {
  en: [
    ['Company', `1Day is built and operated by ${COMPANY_EN}, founded in April 2024 and registered in Hangzhou, China. In December 2026, the company joined NVIDIA Inception, NVIDIA's program for startups.`],
    ['Founder', "1Day is built by Yue (Cassie) Liang, the company's founder. She is studying for an M.S. in Artificial Intelligence at Northeastern University with a focus on systems and ML inference, and designs, builds, and ships 1Day herself. More at cassieliang.com."],
    ['What we make', '1Day is an iOS video diary app. People film a few seconds a day, keep the clips for themselves or share them in a room with friends, then pick their favorites and turn them into a vlog.'],
    ['Technology', 'The iOS app is written in Swift and SwiftUI, and capture, editing, and rendering happen on the phone. Our cloud service runs on Cloudflare Workers and uses a large language model to suggest daily filming prompts and help pick clips. On our roadmap, we plan to use vision-language models to understand video clips directly and automate highlight selection and ordering.'],
  ],
  zh: [
    ['公司', `1Day 由${COMPANY_ZH}开发和运营。公司成立于 2024 年 4 月，注册在中国杭州。2026 年 12 月，公司加入 NVIDIA 初创加速计划（NVIDIA Inception）。`],
    ['创始人', '1Day 由公司创始人梁悦（Cassie）独立开发。她在美国东北大学读人工智能硕士，方向是系统与机器学习推理，1Day 的设计、开发和上线都由她一人完成。个人主页：cassieliang.com。'],
    ['我们在做什么', '1Day 是一款 iOS 视频日记 App。用户每天拍几秒片段，可以留给自己，也可以分享到和朋友共用的房间，最后挑出喜欢的片段拼成一支 vlog。'],
    ['技术', 'iOS 端用 Swift 和 SwiftUI 开发，视频的拍摄、剪辑和合成都在手机上完成。云端服务跑在 Cloudflare Workers 上，用大语言模型生成每日拍摄提示，并帮用户挑选片段。研发规划中，我们计划引入视觉语言模型，直接理解视频画面并自动挑选与排序片段。'],
  ],
};

const UPDATES = [
  {
    version: '1.6',
    date: '2026-12-03',
    zh: '房间新样子、DV 取景框与「帮我挑」',
    en: 'Dated room view, camcorder frame, and "Pick for me"',
    zhItems: [
      'DV 机风格的取景框：REC、日期和边框直接拍进片子，支持 0.5x/1x/2x 变焦、横屏和前后双摄画中画。',
      '房间新样子：上面一排日期，有人拍过的日子下面带点，点哪天看哪天；片子完整显示，不再裁掉边。',
      '点朋友头像只看 TA 今天的片子，长按看全部，双击拍一拍；双击片子回爱心，长按选其他表情，支持房间聊天与通知。',
      '「我的」右上角新增日历，选一天即可只看那天的片子，每天可记一个心情。',
      '新增「帮我挑」：AI 从一天里挑几段做成 vlog 并起标题（只传时间和字幕文字，不传视频）；支持原声、音乐、混合或自己录旁白。',
      '用 Apple 或 Google 登录，换手机后房间还在。',
    ],
    enItems: [
      'Camcorder-style frame with REC, date, and border filmed into each clip, plus 0.5x/1x/2x zoom, landscape, and front-and-back PiP.',
      'New room page: a row of dates at the top with dots on days that have clips; clips display in full without cropping.',
      'Tap a friend’s avatar for today’s clips, long-press for all of theirs, or double-tap to nudge. Double-tap a clip for a heart, long-press for other reactions, and chat with push alerts.',
      'Calendar in Mine to pick any day’s clips alongside your daily mood.',
      '"Pick for me": AI picks clips and suggests a title using only clip times and captions (never video), with original sound, music, mix, or voiceover.',
      'Sign in with Apple or Google so your rooms come back on a new phone.',
    ],
  },
  {
    version: '1.2',
    date: '2026-09-09',
    zh: '按自己的方式，过好、拍下、回看一天',
    en: 'Plan, capture, and revisit a day your way',
    zhItems: [
      '说一句今天想做什么，获得一组拍摄提示，再按自己的想法修改。',
      '把自定义题目存进模板库，配上喜欢的封面，下次还能继续用。',
      '想拍哪个瞬间就先拍哪个，不必按照题目顺序完成。',
      '全屏回看片段，左右滑动就能接着看下一刻。',
      '调整柔和度、亮度和暖色效果，让回看与成片更合心意，保留原始素材。',
      '合拍时更清楚地看到谁在房间里、谁已经拍了，以及还有谁尚未记录。',
    ],
    enItems: [
      'Describe what you want to do today, get filming prompts, and make them your own.',
      'Save your custom prompts to the template library with a cover you love, ready to use again.',
      'Capture any available moment first, without following a fixed order.',
      'Review clips full-screen and swipe to the next moment.',
      'Adjust softness, brightness, and warmth for playback and the finished film while preserving the original footage.',
      'See who is in a shared room, who has filmed, and who has yet to contribute.',
    ],
  },
  {
    version: '1.1',
    date: '2026-08-25',
    zh: '给平常的一天，留下一支短片',
    en: 'A short film of an ordinary day',
    zhItems: [
      '选择完美的一天、慢慢重启等主题，跟着瞬间提示拍摄。',
      '通过房间码邀请朋友，把不同视角留在同一个故事里。',
      '在时间轴与网格之间切换，回看已经拍下的瞬间。',
      '在手机上将片段串成影片，也可以创建自己的拍摄题目。',
    ],
    enItems: [
      'Choose a theme such as Perfect Day or Soft Reset and follow moment prompts.',
      'Invite friends with a room code and bring different perspectives into one story.',
      'Switch between a timeline and a grid to revisit your moments.',
      'Assemble clips into a film on your phone, or create your own filming prompts.',
    ],
  },
];

function shotSrc(locale, name) {
  return `/assets/1.6/${locale}-${name}.webp`;
}

function resolveRoute(pathname) {
  const locale = pathname.startsWith('/zh') ? 'zh' : 'en';
  if (/\/privacy\/?$/.test(pathname)) return { locale, view: 'privacy' };
  if (/\/updates\/?$/.test(pathname)) return { locale, view: 'updates' };
  if (/\/about\/?$/.test(pathname)) return { locale, view: 'about' };
  return { locale, view: 'home' };
}

function resolvePageMeta(locale, view) {
  const t = COPY[locale];
  if (view === 'about') return { title: t['meta.aboutTitle'], description: t['meta.aboutDescription'] };
  if (view === 'updates') return { title: t['meta.updatesTitle'], description: t['meta.updatesDescription'] };
  if (view === 'privacy') return { title: t['meta.privacyTitle'], description: t['meta.privacyDescription'] };
  return { title: t['meta.title'], description: t['meta.description'] };
}

function PrimaryStoreButton({ t }) {
  return (
    <a
      className="btn-primary"
      href={APP_STORE_URL}
      target="_blank"
      rel="noreferrer"
      aria-label={t['store.aria']}
    >
      <AppleLogo weight="fill" aria-hidden="true" />
      <span>{t['store.cta']}</span>
    </a>
  );
}

function AndroidApkButton({ t }) {
  return (
    <a className="btn-secondary" href={ANDROID_APK_URL} aria-label={t['android.aria']}>
      <AndroidLogo weight="fill" aria-hidden="true" />
      <span>{t['android.cta']}</span>
    </a>
  );
}

function HeroShowcase({ locale, t }) {
  const [step, setStep] = useState(0);
  const [auto, setAuto] = useState(true);

  useEffect(() => {
    if (!auto || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      return undefined;
    }
    const timer = setInterval(() => {
      setStep((current) => (current + 1) % HERO_SHOTS.length);
    }, 4500);
    return () => clearInterval(timer);
  }, [auto]);

  const selectStep = (index) => {
    setStep(index);
    setAuto(false);
  };

  // The dual-camera capture sheet has no iOS status bar, so hide the island to avoid covering the dark top frame.
  const hideIsland = HERO_SHOTS[step] === 'dual';

  return (
    <figure className="hero-stage">
      <div className="hero-backdrop" aria-hidden="true" />
      <div className="phone-frame">
        <div className={hideIsland ? 'phone-screen no-island' : 'phone-screen'}>
          <span className="phone-island" aria-hidden="true" />
          {HERO_SHOTS.map((name, index) => (
            <img
              key={name}
              className={index === step ? 'phone-slide active' : 'phone-slide'}
              src={shotSrc(locale, name)}
              alt={t[`alt.${name}`]}
              width="720"
              height="1565"
              fetchPriority={index === 0 ? 'high' : 'auto'}
            />
          ))}
        </div>
      </div>
      <div className="step-bar" role="tablist" aria-label={t['hero.tablist']}>
        {HERO_SHOTS.map((name, index) => (
          <button
            key={name}
            type="button"
            role="tab"
            className={index === step ? 'step-btn active' : 'step-btn'}
            aria-selected={index === step}
            onClick={() => selectStep(index)}
          >
            {t[`step.${index}.tab`]}
          </button>
        ))}
      </div>
      <figcaption className="hero-caption" aria-live="polite">
        {t[`step.${step}.caption`]}
      </figcaption>
    </figure>
  );
}

function PrivacyPolicy({ locale }) {
  const t = COPY[locale];
  const isZh = locale === 'zh';
  const homeHref = isZh ? '/zh' : '/';
  const switchHref = isZh ? '/privacy' : '/zh/privacy';

  return (
    <main className="legal-page">
      <header className="nav shell">
        <a href={homeHref} className="brand" aria-label="1Day">
          <img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" />
        </a>
        <div className="nav-actions">
          <a className="lang-toggle" href={switchHref}>{t['nav.lang']}</a>
        </div>
      </header>
      <article className="legal-copy">
        <p className="legal-eyebrow">1Day</p>
        <h1>{t['legal.privacyTitle']}</h1>
        <p className="legal-updated">{t['legal.privacyDate']}</p>
        {PRIVACY_SECTIONS[locale].map(([heading, body]) => (
          <section key={heading}>
            <h2>{heading}</h2>
            <p>{body}</p>
          </section>
        ))}
        <h2>{t['legal.contact']}</h2>
        <p>
          {t['legal.privacyContactPrefix']}
          <a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>
        </p>
        <p>
          <a className="text-link legal-back" href={homeHref}>{t['legal.back']}</a>
        </p>
      </article>
    </main>
  );
}

function About({ locale }) {
  const t = COPY[locale];
  const isZh = locale === 'zh';
  const homeHref = isZh ? '/zh' : '/';
  const switchHref = isZh ? '/about' : '/zh/about';

  return (
    <main className="legal-page">
      <header className="nav shell">
        <a href={homeHref} className="brand" aria-label="1Day">
          <img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" />
        </a>
        <div className="nav-actions">
          <a className="lang-toggle" href={switchHref}>{t['nav.lang']}</a>
        </div>
      </header>
      <article className="legal-copy">
        <p className="legal-eyebrow">1Day</p>
        <h1>{t['about.title']}</h1>
        {ABOUT_SECTIONS[locale].map(([heading, body]) => (
          <section key={heading}>
            <h2>{heading}</h2>
            <p>{body}</p>
          </section>
        ))}
        <h2>{t['legal.contact']}</h2>
        <p><a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a></p>
        <p>
          <a className="text-link legal-back" href={homeHref}>{t['legal.back']}</a>
        </p>
      </article>
    </main>
  );
}

function Changelog({ locale }) {
  const t = COPY[locale];
  const isZh = locale === 'zh';
  const homeHref = isZh ? '/zh' : '/';
  const switchHref = isZh ? '/updates' : '/zh/updates';
  const dateLocale = isZh ? 'zh-CN' : 'en-US';

  return (
    <main className="updates-page">
      <header className="nav shell">
        <a href={homeHref} className="brand" aria-label="1Day">
          <img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" />
        </a>
        <a className="updates-home" href={homeHref}>{t['updates.home']}</a>
        <div className="nav-actions">
          <a className="lang-toggle" href={switchHref}>{t['nav.lang']}</a>
        </div>
      </header>
      <div className="updates-layout shell">
        <aside className="updates-months">
          <p>{t['updates.browse']}</p>
          {UPDATES.map((entry) => (
            <a key={entry.version} href={`#version-${entry.version.replace('.', '-')}`}>
              v{entry.version}
              <span>{t['updates.statusReleased']}</span>
            </a>
          ))}
        </aside>
        <article>
          <p className="legal-eyebrow">{t['updates.eyebrow']}</p>
          <h1>{t['updates.title']}</h1>
          <p className="updates-intro">{t['updates.intro']}</p>
          <div className="updates-timeline">
            {UPDATES.map((entry) => {
              const items = isZh ? entry.zhItems : entry.enItems;
              const formattedDate = new Date(`${entry.date}T12:00:00Z`).toLocaleDateString(dateLocale, {
                year: 'numeric',
                month: 'long',
                day: 'numeric',
                timeZone: 'UTC',
              });
              return (
                <section id={`version-${entry.version.replace('.', '-')}`} key={entry.version}>
                  <div className="update-date">
                    <strong>v{entry.version}</strong>
                    <span>{t['updates.statusReleased']}</span>
                    <time dateTime={entry.date}>{formattedDate}</time>
                  </div>
                  <h2>{entry[locale]}</h2>
                  <p className="release-note">{t['updates.noteReleased']}</p>
                  <ul>
                    {items.map((item) => <li key={item}>{item}</li>)}
                  </ul>
                </section>
              );
            })}
          </div>
        </article>
      </div>
    </main>
  );
}

export function App({ pathname }) {
  const resolvedPath = pathname ?? (typeof window === 'undefined' ? '/' : window.location.pathname);
  const { locale, view } = resolveRoute(resolvedPath);
  const page = resolvePageMeta(locale, view);
  const t = COPY[locale];
  const prefix = locale === 'zh' ? '/zh' : '';
  const switchHomeHref = locale === 'zh' ? '/' : '/zh';

  useEffect(() => {
    document.documentElement.lang = locale === 'zh' ? 'zh-CN' : 'en';
    document.title = page.title;
    const description = document.querySelector('meta[name="description"]');
    if (description) description.content = page.description;
  }, [locale, page.description, page.title]);

  if (view === 'updates') return <Changelog locale={locale} />;
  if (view === 'about') return <About locale={locale} />;
  if (view === 'privacy') return <PrivacyPolicy locale={locale} />;

  return (
    <div className="site-page">
      <header className="nav shell">
        <a href="#top" className="brand" aria-label="1Day">
          <img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" />
        </a>
        <nav className="nav-links" aria-label={t['nav.aria']}>
          <a href="#features">{t['nav.features']}</a>
          <a href="#privacy">{t['nav.privacy']}</a>
          <a href={`${prefix}/updates`}>{t['nav.updates']}</a>
          <a href={`${prefix}/about`}>{t['nav.about']}</a>
        </nav>
        <div className="nav-actions">
          <a className="lang-toggle" href={switchHomeHref}>{t['nav.lang']}</a>
          <a
            className="nav-store"
            href={APP_STORE_URL}
            target="_blank"
            rel="noreferrer"
            aria-label={t['store.aria']}
          >
            <AppleLogo weight="fill" aria-hidden="true" />
            <span>{t['nav.store']}</span>
          </a>
        </div>
      </header>

      <main id="top">
        <section className="hero shell">
          <div className="hero-copy">
            <h1>
              {t['hero.titleLead']}
              <br />
              <em>{t['hero.titleEm']}</em>
            </h1>
            <p className="hero-lede">{t['hero.lede']}</p>
            <div className="hero-actions">
              <PrimaryStoreButton t={t} />
              <AndroidApkButton t={t} />
              <a className="text-link" href={`${prefix}/updates`}>
                <span>{t['hero.secondary']}</span>
                <ArrowRight aria-hidden="true" />
              </a>
            </div>
            <p className="hero-meta">{t['hero.meta']}</p>
          </div>
          <HeroShowcase locale={locale} t={t} />
        </section>

        <section id="features" className="section shell">
          <div className="section-head">
            <h2>{t['showcase.title']}</h2>
          </div>

          <div className="showcase-grid">
            <article className="card card-warm card-room">
              <div className="card-copy">
                <h3>{t['card.room.title']}</h3>
                <p>{t['card.room.body']}</p>
              </div>
              <div className="card-visual">
                <div className="mini-phone">
                  <div className="mini-phone-screen">
                    <span className="mini-phone-island" aria-hidden="true" />
                    <img src={shotSrc(locale, 'room')} alt={t['alt.room']} width="720" height="1565" />
                  </div>
                </div>
              </div>
            </article>

            <article className="card card-dual">
              <div className="card-copy">
                <h3>{t['card.dual.title']}</h3>
                <p>{t['card.dual.body']}</p>
              </div>
              <div className="card-visual">
                <div className="mini-phone">
                  <div className="mini-phone-screen">
                    <img src={shotSrc(locale, 'dual')} alt={t['alt.dual']} width="720" height="1565" />
                  </div>
                </div>
              </div>
            </article>

            <article className="card card-mine">
              <div className="card-copy">
                <h3>{t['card.mine.title']}</h3>
                <p>{t['card.mine.body']}</p>
              </div>
              <div className="card-visual">
                <div className="mini-phone">
                  <div className="mini-phone-screen">
                    <span className="mini-phone-island" aria-hidden="true" />
                    <img src={shotSrc(locale, 'mine')} alt={t['alt.mine']} width="720" height="1565" />
                  </div>
                </div>
              </div>
            </article>

            <article className="card card-accent card-vlog">
              <div className="card-visual">
                <div className="mini-phone full">
                  <div className="mini-phone-screen">
                    <span className="mini-phone-island" aria-hidden="true" />
                    <img src={shotSrc(locale, 'vlog')} alt={t['alt.vlog']} width="720" height="1565" />
                  </div>
                </div>
              </div>
              <div className="card-copy">
                <h3>{t['card.vlog.title']}</h3>
                <p>{t['card.vlog.body']}</p>
              </div>
            </article>
          </div>
        </section>

        <section id="privacy" className="section shell">
          <div className="privacy-grid">
            <div className="privacy-intro">
              <h2>{t['privacy.title']}</h2>
              <p>{t['privacy.sub']}</p>
              <a className="text-link" href={`${prefix}/privacy`}>
                <span>{t['privacy.more']}</span>
                <ArrowRight aria-hidden="true" />
              </a>
            </div>
            <div className="faq-list">
              {[0, 1, 2, 3].map((idx) => (
                <details key={idx} open={idx === 0}>
                  <summary>{t[`faq.${idx}.q`]}</summary>
                  <p>{t[`faq.${idx}.a`]}</p>
                </details>
              ))}
            </div>
          </div>
        </section>

        <section className="section cta-wrap shell">
          <div className="cta-box">
            <h2>{t['cta.title']}</h2>
            <p>{t['cta.sub']}</p>
            <div className="cta-actions">
              <PrimaryStoreButton t={t} />
              <AndroidApkButton t={t} />
              <a className="text-link" href={`${prefix}/updates`}>
                <span>{t['cta.secondary']}</span>
                <ArrowRight aria-hidden="true" />
              </a>
            </div>
          </div>
        </section>
      </main>

      <footer className="footer shell">
        <p className="footer-copy">{t['footer.company']}</p>
        <div className="footer-links">
          <a href={`${prefix}/updates`}>{t['nav.updates']}</a>
          <a href={`${prefix}/about`}>{t['nav.about']}</a>
          <a href={`${prefix}/privacy`}>{t['footer.privacy']}</a>
          <a href={APP_STORE_URL} target="_blank" rel="noreferrer">{t['footer.store']}</a>
          <a href={ANDROID_APK_URL}>{t['footer.android']}</a>
          <a href={`mailto:${CONTACT_EMAIL}`}>{t['footer.support']}</a>
          <a href={PORTFOLIO_URL} target="_blank" rel="noreferrer">{t['footer.portfolio']}</a>
        </div>
      </footer>
    </div>
  );
}

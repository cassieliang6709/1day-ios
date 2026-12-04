import { useEffect, useState } from 'react';
import { AppleLogo, ArrowRight, Camera, CameraRotate, CheckCircle, Clock, FilmStrip, MusicNotes, Smiley, UsersThree, VideoCamera } from '@phosphor-icons/react';

export const APP_STORE_URL = 'https://apps.apple.com/app/id6794565199';

export const metadata = {
  zh: { title: '1Day — 每天拍几秒，和朋友拼成 vlog', description: '点一下拍 2 秒复古 DV 片段，建房间和朋友按天互看、双击回爱心，在 iPhone 本地一键拼成 vlog。', privacyTitle: '1Day 视频日记隐私政策', privacyDescription: '了解 1Day 如何处理个人日记、共享房间和可选 AI 功能的数据。', og: '/assets/og-zh.png' },
  en: { title: '1Day — Film a few seconds a day, make it a vlog', description: 'Tap once for a 2-second camcorder clip, share a dated room with friends, and stitch a finished vlog on your iPhone.', privacyTitle: '1Day Video Diary Privacy Policy', privacyDescription: 'Learn how 1Day handles data for your own diary, shared rooms, and optional AI features.', og: '/assets/og-en.png' },
};

export function pageMetadata(locale, isPrivacy = false) {
  const base = metadata[locale];
  return isPrivacy ? { ...base, title: base.privacyTitle, description: base.privacyDescription } : base;
}

const copy = {
  zh: {
    nav: ['怎么用', '隐私'], storeAria: '在 App Store 下载 1Day', storeLabel: '下载 1Day 1.6', storeCompact: 'App Store', eyebrow: '1.6 现已在 App Store 上线',
    title: <>每天拍几秒，<br /><em>和朋友拼成 vlog。</em></>, lede: '点一下拍 2 秒，DV 取景框和日期直接拍进画面。留在「我的」日记里，或发进朋友房间按天互看，最后在手机本地一键拼成一支 vlog。', learn: '看看怎么用',
    footer: ['隐私政策', 'App Store', '支持'], portfolio: 'Cassie 的个人主页', back: '← 返回 1Day', privacyTitle: '隐私政策', privacyDate: '更新日期：2026 年 12 月 4 日',
    heroCaption: '示意画面 · 按 1.6 界面绘制，成员为示例', heroAria: '1Day 界面示意：拍下来、分享到房间、拼成 vlog',
    phone: { steps: ['拍下来', '分享到房间', '拼成 vlog'], chips: [['DV 取景框，带上日期', '点一下拍 2 秒'], ['按日期看房间，双击回爱心', '谁拍了，一眼看到'], ['AI 帮挑片段、配音乐', '在手机上生成']], tabs: ['相机', '房间'], mode: '自由拍摄', greeting: '下午好', today: '12月4日 周五', moodTitle: '今天的心情', moods: ['开心', '平静', '累', '难过', '生气'], roomsTitle: '房间', join: '加入', newRoom: '新建房间', cards: [['我的', '你 · 12:30'], ['我们的周末', '小白 · 12:15']], members: ['小白', '你'], memberInitial: '小', whoIn: '成片里有谁', clips: '2 段', sound: '声音', soundOptions: ['原声', '音乐', '混合'] },
    whyLabel: '为什么做 1Day', whyTitle: '一天过去了，总该留下点什么', beforeLabel: '以前', nowLabel: '现在',
    before: ['想记录，又不知道拍什么', '拍了一堆，散在相册里懒得剪', '朋友这天怎么过的，只能等他发动态'],
    now: [['点一下拍 2 秒', 'DV 机边框和日期直接拍进画面，支持前后双摄。片段按天留在「我的」里'], ['建房间一起拍', '把 6 位邀请码发给朋友，按顶部日期翻看大家拍的片子，双击回爱心、拍一拍'], ['一键拼成 vlog', '自己选段或让 AI「帮我挑」选片起名，配原声、音乐或旁白，在 iPhone 本地生成']],
    moreLabel: '1.6 主要功能', moreTitle: '拍得更像你的一天',
    features: [['DV 复古取景框', 'REC、日期和边框直接拍进片子，支持 0.5x、1x、2x 变焦与横屏。'], ['前后双摄画中画', '前后镜头同时拍，你的脸在小窗里，可拖动和缩放。'], ['房间按天看与互动', '顶部一排日期，点哪天看哪天；片子完整不裁边，双击回爱心、长按选表情、房间内聊天。'], ['「帮我挑」与配音', 'AI 只根据时间和字幕挑片段并起标题；支持原声、音乐、混合或自己录旁白。']],
    faqLabel: '隐私', faqTitle: '你拍的，先留在你手机上',
    faq: [['片段存在哪？', '存在「我的」里的片子只留在你的 iPhone 上。只有你发到房间的片子，才会上传到 1Day 的云端服务（Cloudflare R2）。'], ['分享到房间，谁能看到？', '房间里的成员。6 位房间码是邀请方式，不是密码：收到房间码的人可以加入房间，看到里面分享的内容。'], ['vlog 在哪生成？', '在你的 iPhone 本地生成。成片只有在你选择存进相册或分享时，才会离开 App。'], ['「帮我挑」或生成拍摄提示，会发送什么？', '「帮我挑」只发送片子的时间和字幕文字，不发送视频。生成拍摄提示只发送你写的一句话、提示数量、语言和随机限流标识符，同样不发送视频和照片。这两项都可以不用。']],
    faqMore: '看完整隐私政策',
    ctaTitle: '叫上朋友，先拍 3 天试试。', ctaText: '1.6 现已在 App Store 上线，支持 iPhone（iOS 17+），中英双语。', ctaSecondary: '看看 1.6 更新了什么',
    privacySections: [
      ['概览', '1Day 帮你记录 2 秒短视频片段，并在手机本地拼成一支 vlog。存在「我的」里的片段和日记数据保存在你的设备上。共享房间使用 1Day 的云端服务，支持 Apple 或 Google 登录，换手机后房间仍在。'],
      ['我们处理的信息', '应用可能会处理 Apple 或 Google 登录提供的名称与账号标识符、房间成员、文字说明、表情回应、聊天消息，以及你选择发到共享房间的视频片段。相机、麦克风和照片图库仅在你授权后使用。'],
      ['存储与分享', '存在「我的」里的片段和日记存储在你的设备上。共享房间的元数据存储于 Cloudflare D1，你选择发到房间的片段和头像存储于 Cloudflare R2。房间码是邀请方式，而非密码；收到房间码的人可以加入并访问其中的共享内容。成片在手机本地合成，只会在你选择保存或分享时离开应用。'],
      ['可选 AI 功能', '「帮我挑」仅发送片段的时间与字幕文字，用于挑选片段并起标题，不发送视频文件。如果你使用一句话生成拍摄提示，应用只发送这句话、提示数量、所选语言和随机安装标识符（用于限流），不发送视频或照片。两项功能均为可选。'],
    ],
  },
  en: {
    nav: ['How it works', 'Privacy'], storeAria: 'Download 1Day on the App Store', storeLabel: 'Get 1Day 1.6', storeCompact: 'App Store', eyebrow: '1.6 is now on the App Store',
    title: <>Film a few seconds a day.<br /><em>Make it a vlog.</em></>, lede: 'Tap once for a 2-second clip with a camcorder frame and date baked in. Keep clips in Mine or share a dated room with friends, then stitch a vlog on your iPhone.', learn: 'See how it works',
    footer: ['Privacy Policy', 'App Store', 'Support'], portfolio: 'Made by Cassie', back: '← Back to 1Day', privacyTitle: 'Privacy Policy', privacyDate: 'Updated December 4, 2026',
    heroCaption: 'Illustration · drawn from 1.6, demo members', heroAria: '1Day UI illustration: film it, share to a room, make a vlog',
    phone: { steps: ['Film it', 'Share to a room', 'Make a vlog'], chips: [['Camcorder frame, dated', 'Tap once for 2 seconds'], ['Browse by date, double-tap to heart', 'See who filmed at a glance'], ['AI picks clips, add music', 'Made on your phone']], tabs: ['Camera', 'Rooms'], mode: 'Free-form', greeting: 'Good afternoon', today: 'Fri, Dec 4', moodTitle: 'Today’s mood', moods: ['Happy', 'Calm', 'Tired', 'Sad', 'Angry'], roomsTitle: 'Rooms', join: 'Join', newRoom: 'New room', cards: [['Mine', 'You · 12:30'], ['Our Weekend', 'Mia · 12:15']], members: ['Mia', 'You'], memberInitial: 'M', whoIn: 'Who’s in it', clips: '2 clips', sound: 'Sound', soundOptions: ['Original', 'Music', 'Mix'] },
    whyLabel: 'Why 1Day', whyTitle: 'A day goes by. Something should stay.', beforeLabel: 'Before', nowLabel: 'Now',
    before: ['You want to film, but don’t know what', 'Clips pile up in your camera roll, never edited', 'You only see a friend’s day if they post it'],
    now: [['Tap once for 2 seconds', 'Camcorder frame and date baked in, plus front-and-back capture. Clips stay sorted by day in Mine.'], ['Share a room with friends', 'Invite friends with a 6-character code, browse clips by date, double-tap for a heart, or nudge.'], ['Stitch a vlog on-device', 'Pick clips yourself or let "Pick for me" choose and title them. Add original sound, music, or voiceover.']],
    moreLabel: 'New in 1.6', moreTitle: 'Make it look like your day',
    features: [['Camcorder-style frame', 'REC, the date, and border are filmed into the clip, with 0.5x/1x/2x zoom and landscape.'], ['Front and back at once', 'Film both cameras together with a small window you can drag and resize.'], ['Dated rooms & reactions', 'A row of dates at the top of every room. Full uncropped clips, double-tap hearts, reactions, and chat.'], ['"Pick for me" & audio', 'AI picks clips and names your vlog using times and captions only. Use original sound, music, or voiceover.']],
    faqLabel: 'Privacy', faqTitle: 'What you film stays on your phone first',
    faq: [['Where are my clips stored?', 'Clips in Mine stay on your iPhone. Only clips you send to a room are uploaded to 1Day’s cloud service (Cloudflare R2).'], ['Who can see clips I share in a room?', 'Members of that room. A 6-character room code is an invitation, not a password: anyone who receives it can join and see what is shared there.'], ['Where is the vlog made?', 'On your iPhone. A finished film leaves the app only when you choose to save or share it.'], ['What is sent when I use "Pick for me" or prompt suggestions?', '"Pick for me" sends only the times and caption text of your clips, never the video. Prompt suggestions send only your sentence, prompt count, language, and a random identifier for rate limiting. Both features are optional.']],
    faqMore: 'Read the full privacy policy',
    ctaTitle: 'Try 3 days with a friend.', ctaText: '1.6 is now on the App Store for iPhone (iOS 17+), in English and Chinese.', ctaSecondary: 'See what’s new in 1.6',
    privacySections: [
      ['Overview', '1Day helps you record 2-second video clips and assemble them into a vlog on your iPhone. Clips in Mine and your personal diary data stay on your device. Shared rooms use 1Day’s cloud service and support Apple or Google sign-in so your rooms return on a new phone.'],
      ['Information we handle', 'The app may handle the name and stable identifier provided through Apple or Google sign-in, room membership, captions, reactions, chat messages, and video clips you choose to send to a shared room. Camera, microphone, and photo-library access are used only after you grant permission.'],
      ['Storage and sharing', 'Clips in Mine and your personal diary are stored on your device. Shared-room metadata is stored in Cloudflare D1, and clips and avatars you send to a room are stored in Cloudflare R2. A room code is an invitation, not a password: people who receive it can join that room and access its shared content. Finished films are rendered on-device and leave the app only when you choose to save or share them.'],
      ['Optional AI features', '"Pick for me" sends only clip timestamps and caption text to select clips and suggest a title; it never sends your videos. If you generate filming prompts from a sentence, only that sentence, prompt count, selected language, and a random installation identifier for rate limiting are sent—never videos or photos. Both features are optional.'],
    ],
  },
};

function StoreButton({ locale, compact = false }) { const t = copy[locale]; return <a className={`store-button ${compact ? 'compact' : ''}`} href={APP_STORE_URL} target="_blank" rel="noreferrer" aria-label={t.storeAria}><AppleLogo weight="fill" /><span>{compact ? t.storeCompact : t.storeLabel}</span></a>; }
// Hero phone drawn in HTML/CSS (approved 2026-11-18). It is an illustration of the 1.6 UI, so keep it in sync with the App and keep the caption saying so.
const moodFaces = {
  smile: <><circle cx="8.5" cy="9" r="1.1" /><circle cx="15.5" cy="9" r="1.1" /><path d="M10 12.2q2 1.6 4 0" /></>,
  calm: <><path d="M7.3 9.2q1.2 1 2.4 0M14.3 9.2q1.2 1 2.4 0M10.5 12.6q1.5 .9 3 0" /></>,
  happy: <><path d="M7.3 9.6q1.2-1.2 2.4 0M14.3 9.6q1.2-1.2 2.4 0" /><path className="fill" d="M9.4 11.6h5.2q-.4 2.6-2.6 2.6t-2.6-2.6z" /></>,
  tired: <><path d="M7.3 9.4h2.4M14.3 9.4h2.4M10.8 12.8h2.4M18 3.5h2l-2 2h2" /></>,
  sad: <><circle cx="8.5" cy="9" r="1.1" /><circle cx="15.5" cy="9" r="1.1" /><path d="M10 13.4q2-1.4 4 0" /></>,
  angry: <><path d="M7 7.6l2.6 1.2M17 7.6l-2.6 1.2" /><circle cx="8.6" cy="10" r="1" /><circle cx="15.4" cy="10" r="1" /><path d="M10 13.6q2-1.2 4 0" /></>,
};
function Mascot({ size = 28, mood = 'smile', tone = '' }) {
  return <span className={`ph-mascot ${tone}`} style={{ width: size, height: size * .86 }} aria-hidden="true"><svg viewBox="0 0 24 20">{moodFaces[mood] ?? moodFaces.smile}</svg></span>;
}
// In-screen controls are mouse/touch shortcuts only (tabIndex -1, inside aria-hidden); the step buttons below the phone are the accessible way to switch.
function PhoneTabBar({ t, active, go }) {
  return <div className="ph-tabbar">{t.phone.tabs.map((label, index) => { const Icon = index === 0 ? Camera : UsersThree; return <button type="button" tabIndex={-1} key={label} className={index === active ? 'on' : ''} onClick={() => go(index)}><Icon weight={index === active ? 'fill' : 'regular'} />{label}</button>; })}</div>;
}
function CameraScene({ t, go }) {
  return <div className="ph-cam">
    <div className="ph-cam-head"><span className="ph-close">×</span><div><Mascot size={30} /><b>1day</b></div><small>{t.phone.mode}</small></div>
    <div className="ph-viewfinder"><i className="ph-sun" /><i className="ph-ground" /><span className="ph-corner tl" /><span className="ph-corner tr" /><span className="ph-corner bl" /><span className="ph-corner br" /><span className="ph-rec"><i />REC</span><span className="ph-date">DEC 4 2026<br />2:06 PM</span></div>
    <div className="ph-cam-controls"><span className="ph-round" /><button type="button" tabIndex={-1} className="ph-shutter ph-tap" onClick={() => go(1)}><i /></button><span className="ph-round" /></div>
    <PhoneTabBar t={t} active={0} go={go} />
  </div>;
}
const moods = [['happy', 'm-happy'], ['calm', 'm-calm'], ['tired', 'm-tired'], ['sad', 'm-sad'], ['angry', 'm-angry']];
function DvCover({ variant, date }) {
  return <div className={`ph-dv ${variant}`}><span className="ph-corner tl" /><span className="ph-corner tr" /><span className="ph-corner bl" /><span className="ph-corner br" /><span className="ph-rec"><i />REC</span><span className="ph-date">{date}</span></div>;
}
function HomeScene({ t, go }) {
  const p = t.phone;
  return <div className="ph-home">
    <div className="ph-greet"><span className="ph-avatar lg a2"><Mascot size={20} /></span><span><b>{p.greeting}</b><small>{p.today}</small></span></div>
    <div className="ph-mood"><small>{p.moodTitle}</small><div>{moods.map(([face, tone], index) => <span key={face} className={index === 0 ? 'on' : ''}><Mascot size={30} mood={face} tone={tone} /><em>{p.moods[index]}</em></span>)}</div></div>
    <div className="ph-rooms-head"><h4>{p.roomsTitle}</h4><span className="ph-pill">{p.join}</span><span className="ph-pill yellow">+ {p.newRoom}</span></div>
    <div className="ph-room-grid">{p.cards.map(([name, meta], index) => <button type="button" tabIndex={-1} key={name} className="ph-room-card ph-tap" onClick={() => go(2)}><DvCover variant={`v${index + 1}`} date={<>DEC 4 2026<br />{index === 0 ? '12:30 PM' : '12:15 PM'}</>} /><span className="ph-room-faces">{index === 0 ? <span className="ph-avatar sm a2"><Mascot size={10} /></span> : <><span className="ph-avatar sm a1">{p.memberInitial}</span><span className="ph-avatar sm a2"><Mascot size={10} /></span></>}</span><span className="ph-room-meta"><b>{name}</b><small>{meta}</small></span></button>)}</div>
    <PhoneTabBar t={t} active={1} go={go} />
  </div>;
}
function FilmScene({ t, go }) {
  const p = t.phone;
  return <div className="ph-film">
    <div className="ph-top-row"><button type="button" tabIndex={-1} className="ph-icon-btn ph-tap" onClick={() => go(1)}>‹</button></div>
    <div className="ph-player"><i className="f1" /><i className="f2" /><i className="f3" /><span className="ph-play">▶</span><div className="ph-progress"><i /></div></div>
    <div className="ph-card"><small>{p.whoIn}</small><div className="ph-who">{p.members.map((name, index) => <span key={name}><span className={`ph-avatar a${index + 1}`}>{index === 0 ? p.memberInitial : <Mascot size={14} />}</span><b>{name}</b><em>{p.clips}</em></span>)}</div></div>
    <div className="ph-card"><small>{p.sound}</small><div className="ph-seg">{p.soundOptions.map((label, index) => <span key={label} className={index === 2 ? 'on' : ''}>{label}</span>)}</div></div>
  </div>;
}
function HeroPhone({ t }) {
  const [scene, setScene] = useState(0); const [auto, setAuto] = useState(true);
  useEffect(() => {
    if (!auto || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;
    const timer = setInterval(() => setScene((current) => (current + 1) % 3), 4500);
    return () => clearInterval(timer);
  }, [auto]);
  const go = (index) => { setScene(index); setAuto(false); }; const chips = t.phone.chips[scene]; const [ChipA, ChipB] = [[VideoCamera, Clock], [Smiley, UsersThree], [MusicNotes, CheckCircle]][scene]; const scenes = [CameraScene, HomeScene, FilmScene];
  return <figure className="hero-phone" aria-label={t.heroAria}>
    <div className="hero-blob" aria-hidden="true" />
    <div className="phone-frame" aria-hidden="true"><div className="ph-screen"><span className="ph-island" /><div className="ph-status"><b>9:41</b><span><i className="ph-signal" /><i className="ph-battery" /></span></div>{scenes.map((Scene, index) => <section key={index} className={`ph-scene ${index === scene ? 'on' : ''}`}><Scene t={t} go={go} /></section>)}</div></div>
    <span key={`a${scene}`} className="hero-chip chip-top"><ChipA weight="fill" aria-hidden="true" />{chips[0]}</span>
    <span key={`b${scene}`} className="hero-chip chip-bottom"><ChipB weight="fill" aria-hidden="true" />{chips[1]}</span>
    <div className="ph-steps" role="group" aria-label={t.heroAria}>{t.phone.steps.map((label, index) => <button key={label} type="button" className={index === scene ? 'on' : ''} aria-pressed={index === scene} onClick={() => go(index)}><span>{index + 1}</span>{label}</button>)}</div>
    <figcaption>{t.heroCaption}</figcaption>
  </figure>;
}
function PrivacyPolicy({ locale }) { const t = copy[locale]; const zh = locale === 'zh'; return <main className="legal-page"><header className="nav shell"><a href={zh ? '/zh' : '/'} className="brand" aria-label="1Day home"><img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" /></a><a className="language" href={zh ? '/privacy' : '/zh/privacy'}>{zh ? 'EN' : '中文'}</a></header><article className="legal-copy"><p className="eyebrow">1Day</p><h1>{t.privacyTitle}</h1><p className="legal-updated">{t.privacyDate}</p>{t.privacySections.map(([heading, body]) => <section key={heading}><h2>{heading}</h2><p>{body}</p></section>)}<h2>{zh ? '联系我们' : 'Contact'}</h2><p>{zh ? '问题或数据删除请求：' : 'Questions or deletion requests: '}<a href="mailto:cassie@cassieliang.com">cassie@cassieliang.com</a></p><p><a className="text-link legal-back" href={zh ? '/zh' : '/'}>{t.back}</a></p></article></main>; }

const COMPANY = '量越（杭州）电子商务有限公司';
const COMPANY_EN = 'Liangyue (Hangzhou) E-Commerce Co., Ltd. (量越（杭州）电子商务有限公司)';
const CONTACT_EMAIL = 'cassie@cassieliang.com';
const aboutCopy = {
  zh: { title: '关于我们', sections: [['公司', `1Day 由${COMPANY}开发和运营。公司成立于 2024 年 4 月，注册在中国杭州。`], ['我们在做什么', '1Day 是一款 iOS 视频日记 App。用户每天拍几秒片段，可以留给自己，也可以分享到和朋友共用的房间，最后挑出喜欢的片段拼成一支 vlog。'], ['技术', 'iOS 端用 Swift 和 SwiftUI 开发，视频的拍摄、剪辑和合成都在手机上完成。云端服务跑在 Cloudflare Workers 上，用大语言模型生成每日拍摄提示，并帮用户挑选片段。研发规划中，我们计划引入视觉语言模型，直接理解视频画面并自动挑选与排序片段。']] },
  en: { title: 'About us', sections: [['Company', `1Day is built and operated by ${COMPANY_EN}, founded in April 2024 and registered in Hangzhou, China.`], ['What we make', '1Day is an iOS video diary app. People film a few seconds a day, keep the clips for themselves or share them in a room with friends, then pick their favorites and turn them into a vlog.'], ['Technology', 'The iOS app is written in Swift and SwiftUI, and capture, editing, and rendering happen on the phone. Our cloud service runs on Cloudflare Workers and uses a large language model to suggest daily filming prompts and help pick clips. On our roadmap, we plan to use vision-language models to understand video clips directly and automate highlight selection and ordering.']] },
};
function About({ locale }) { const t = copy[locale]; const a = aboutCopy[locale]; const zh = locale === 'zh'; return <main className="legal-page"><header className="nav shell"><a href={zh ? '/zh' : '/'} className="brand" aria-label="1Day home"><img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" /></a><a className="language" href={zh ? '/about' : '/zh/about'}>{zh ? 'EN' : '中文'}</a></header><article className="legal-copy"><p className="eyebrow">1Day</p><h1>{a.title}</h1>{a.sections.map(([heading, body]) => <section key={heading}><h2>{heading}</h2><p>{body}</p></section>)}<h2>{zh ? '联系我们' : 'Contact'}</h2><p><a href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a></p><p><a className="text-link legal-back" href={zh ? '/zh' : '/'}>{t.back}</a></p></article></main>; }

const updates = [
  {version: '1.6', date: '2026-12-03', zh: '房间新样子、DV 取景框与「帮我挑」', en: 'Dated room view, camcorder frame, and "Pick for me"', zhItems: ['DV 机风格的取景框：REC、日期和边框直接拍进片子，支持 0.5x/1x/2x 变焦、横屏和前后双摄画中画。', '房间新样子：上面一排日期，有人拍过的日子下面带点，点哪天看哪天；片子完整显示，不再裁掉边。', '点朋友头像只看 TA 今天的片子，长按看全部，双击拍一拍；双击片子回爱心，长按选其他表情，支持房间聊天与通知。', '「我的」右上角新增日历，选一天即可只看那天的片子，每天可记一个心情。', '新增「帮我挑」：AI 从一天里挑几段做成 vlog 并起标题（只传时间和字幕文字，不传视频）；支持原声、音乐、混合或自己录旁白。', '用 Apple 或 Google 登录，换手机后房间还在。'], enItems: ['Camcorder-style frame with REC, date, and border filmed into each clip, plus 0.5x/1x/2x zoom, landscape, and front-and-back PiP.', 'New room page: a row of dates at the top with dots on days that have clips; clips display in full without cropping.', 'Tap a friend’s avatar for today’s clips, long-press for all of theirs, or double-tap to nudge. Double-tap a clip for a heart, long-press for other reactions, and chat with push alerts.', 'Calendar in Mine to pick any day’s clips alongside your daily mood.', '"Pick for me": AI picks clips and suggests a title using only clip times and captions (never video), with original sound, music, mix, or voiceover.', 'Sign in with Apple or Google so your rooms come back on a new phone.']},
  {version: '1.2', date: '2026-09-09', zh: '按自己的方式，过好、拍下、回看一天', en: 'Plan, capture, and revisit a day your way', zhItems: ['说一句今天想做什么，获得一组拍摄提示，再按自己的想法修改。', '把自定义题目存进模板库，配上喜欢的封面，下次还能继续用。', '想拍哪个瞬间就先拍哪个，不必按照题目顺序完成。', '全屏回看片段，左右滑动就能接着看下一刻。', '调整柔和度、亮度和暖色效果，让回看与成片更合心意，保留原始素材。', '合拍时更清楚地看到谁在房间里、谁已经拍了，以及还有谁尚未记录。'], enItems: ['Describe what you want to do today, get filming prompts, and make them your own.', 'Save your custom prompts to the template library with a cover you love, ready to use again.', 'Capture any available moment first, without following a fixed order.', 'Review clips full-screen and swipe to the next moment.', 'Adjust softness, brightness, and warmth for playback and the finished film while preserving the original footage.', 'See who is in a shared room, who has filmed, and who has yet to contribute.']},
  {version: '1.1', date: '2026-08-25', zh: '给平常的一天，留下一支短片', en: 'A short film of an ordinary day', zhItems: ['选择完美的一天、慢慢重启等主题，跟着瞬间提示拍摄。', '通过房间码邀请朋友，把不同视角留在同一个故事里。', '在时间轴与网格之间切换，回看已经拍下的瞬间。', '在手机上将片段串成影片，也可以创建自己的拍摄题目。'], enItems: ['Choose a theme such as Perfect Day or Soft Reset and follow moment prompts.', 'Invite friends with a room code and bring different perspectives into one story.', 'Switch between a timeline and a grid to revisit your moments.', 'Assemble clips into a film on your phone, or create your own filming prompts.']},
];
function Changelog({locale}) {
  const zh = locale === 'zh'; const home = zh ? '/zh' : '/';
  return <main className="updates-page"><header className="nav shell"><a href={home} className="brand"><img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" /></a><a className="updates-home" href={home}>{zh ? '返回首页' : 'Back to home'}</a><a className="language" href={zh ? '/updates' : '/zh/updates'}>{zh ? 'EN' : '中文'}</a></header><div className="updates-layout shell"><aside className="updates-months"><p>{zh ? '按版本浏览' : 'Browse by version'}</p>{updates.map(entry=><a key={entry.version} href={`#version-${entry.version.replace('.', '-')}`}>v{entry.version}<span>{entry.beta ? (zh ? 'TestFlight 公测' : 'TestFlight beta') : entry.pending ? (zh ? '待发布' : 'Upcoming') : (zh ? '已发布' : 'Released')}</span></a>)}</aside><article><p className="eyebrow">1Day · {zh ? '一点点变好' : 'A little better, every day'}</p><h1>{zh ? 'App 版本更新' : 'App release notes'}</h1><p className="updates-intro">{zh ? '看看每个版本带来的新功能与体验改进。' : 'New features and improvements, version by version.'}</p><div className="updates-timeline">{updates.map(entry=><section id={`version-${entry.version.replace('.', '-')}`} key={entry.version}><div className="update-date"><strong>v{entry.version}</strong><span>{entry.beta ? (zh ? 'TestFlight 公测' : 'TestFlight beta') : entry.pending ? (zh ? '待发布' : 'Upcoming') : (zh ? '已发布' : 'Released')}</span>{entry.date && <time dateTime={entry.date}>{new Date(entry.date+'T12:00:00Z').toLocaleDateString(zh ? 'zh-CN' : 'en-US', {year:'numeric',month:'long',day:'numeric',timeZone:'UTC'})}</time>}</div><h2>{entry[locale]}</h2><p className="release-note">{entry.beta ? (zh ? '这一版正在 TestFlight 公测，还没在 App Store 上线。' : 'This version is in TestFlight beta and not yet on the App Store.') : entry.pending ? (zh ? '以下为下一版更新预告，尚未在 App Store 上线。' : 'A preview of the next release, not yet available on the App Store.') : (zh ? '此版本的主要功能' : 'Features available in this version')}</p><ul>{entry[zh ? 'zhItems' : 'enItems'].map(item=><li key={item}>{item}</li>)}</ul></section>)}</div></article></div></main>;
}

export function App({ pathname }) {
  const path = pathname ?? (typeof window === 'undefined' ? '/' : window.location.pathname); const locale = path.startsWith('/zh') ? 'zh' : 'en'; const isPrivacy = path.endsWith('/privacy') || path.endsWith('/privacy/'); const isUpdates = /\/updates\/?$/.test(path); const isAbout = /\/about\/?$/.test(path); const page = isAbout ? {title: locale === 'zh' ? '关于我们 — 1Day' : 'About us — 1Day', description: locale === 'zh' ? `1Day 由${COMPANY}开发和运营。` : `1Day is built and operated by ${COMPANY_EN}.`} : isUpdates ? {title: locale === 'zh' ? '更新日志 — 1Day' : 'What’s new — 1Day', description: locale === 'zh' ? '看看每个版本带来的新功能与体验改进。' : 'New features and improvements, version by version.'} : pageMetadata(locale, isPrivacy); const t = copy[locale]; const home = locale === 'zh' ? '/zh' : '';
  useEffect(() => { document.documentElement.lang = locale === 'zh' ? 'zh-CN' : 'en'; document.title = page.title; const description = document.querySelector('meta[name="description"]'); if (description) description.content = page.description; }, [locale, page.description, page.title]);
  if (isUpdates) return <Changelog locale={locale} />;
  if (isAbout) return <About locale={locale} />;
  if (isPrivacy) return <PrivacyPolicy locale={locale} />;
  return <main className="site-page">
    <header className="nav shell"><a href="#top" className="brand" aria-label="1Day home"><img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" /></a><nav aria-label="Main navigation"><a href="#why">{t.nav[0]}</a><a href="#faq">{t.nav[1]}</a><a href={`${home}/updates`}>{locale === 'zh' ? '更新日志' : 'Updates'}</a><a href={`${home}/about`}>{aboutCopy[locale].title}</a></nav><div className="nav-actions"><a className="language" href={locale === 'zh' ? '/' : '/zh'}>{locale === 'zh' ? 'EN' : '中文'}</a><StoreButton locale={locale} compact /></div></header>
    <section id="top" className="hero shell"><div className="hero-copy"><p className="eyebrow">{t.eyebrow}</p><h1>{t.title}</h1><p className="lede">{t.lede}</p><div className="hero-actions"><StoreButton locale={locale} /><a className="text-link" href="#why">{t.learn} <ArrowRight /></a></div></div><HeroPhone t={t} /></section>
    <section id="why" className="why-section shell"><div className="why-intro"><p className="eyebrow">{t.whyLabel}</p><h2>{t.whyTitle}</h2></div><div className="why-compare"><div className="why-before"><p className="why-tag">{t.beforeLabel}</p><ul>{t.before.map((item) => <li key={item}><Clock aria-hidden="true" />{item}</li>)}</ul></div><div className="why-now"><p className="why-tag">{t.nowLabel}</p><ol>{t.now.map(([title, text], index) => { const Icon = [Camera, UsersThree, FilmStrip][index]; return <li key={title}><span className="feature-icon"><Icon weight="duotone" aria-hidden="true" /></span><span><strong>{title}</strong><small>{text}</small></span></li>; })}</ol></div></div></section>
    <section className="more-section shell"><p className="eyebrow">{t.moreLabel}</p><h2>{t.moreTitle}</h2><div className="more-grid">{t.features.map(([title, text], index) => { const Icon = [VideoCamera, CameraRotate, Smiley, MusicNotes][index]; return <div key={title}><span className="feature-icon"><Icon weight="duotone" aria-hidden="true" /></span><strong>{title}</strong><p>{text}</p></div>; })}</div></section>
    <section id="faq" className="faq-section shell"><div><p className="eyebrow">{t.faqLabel}</p><h2>{t.faqTitle}</h2><a className="text-link" href={`${home}/privacy`}>{t.faqMore} <ArrowRight /></a></div><div className="faq-list">{t.faq.map(([q, a]) => <details key={q}><summary>{q}</summary><p>{a}</p></details>)}</div></section>
    <section className="cta-section shell"><h2>{t.ctaTitle}</h2><p>{t.ctaText}</p><div className="hero-actions"><StoreButton locale={locale} /><a className="text-link" href={`${home}/updates`}>{t.ctaSecondary} <ArrowRight /></a></div></section>
    <footer className="site-footer shell"><StoreButton locale={locale} /><div><a href={`${home}/updates`}>{locale === 'zh' ? '更新日志' : 'Updates'}</a><a href={`${home}/about`}>{aboutCopy[locale].title}</a><a href={`${home}/privacy`}>{t.footer[0]}</a><a href={APP_STORE_URL}>{t.footer[1]}</a><a href="mailto:cassie@cassieliang.com">{t.footer[2]}</a><a href="https://liangyue.site" target="_blank" rel="noreferrer">{t.portfolio}</a></div><p className="footer-company">© 2026 {locale === 'zh' ? COMPANY : COMPANY_EN}</p></footer>
  </main>;
}

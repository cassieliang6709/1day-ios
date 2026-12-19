import { useState } from 'react';
import { ArrowRight, ChatCircleDots, EnvelopeSimple, QrCode } from '@phosphor-icons/react';

// TODO: Drop your WeChat beta group QR code image at:
// landing-page/public/assets/wechat-group-qr.png
const WECHAT_QR_IMAGE_SRC = '/assets/wechat-group-qr.png';

// TODO: Replace with your real Discord invite URL when ready (e.g. 'https://discord.gg/YOUR_INVITE').
// Leave empty ('') to show the "Coming soon" state until live.
export const DISCORD_INVITE_URL = '';

const CONTACT_EMAIL = 'cassie@cassieliang.com';

const COMMUNITY_COPY = {
  en: {
    eyebrow: '1Day · Beta Community',
    title: 'Join the 1Day community',
    intro:
      'Roast a bug, wish for a feature, or hang out with other people filming 2 seconds a day. I read everything myself.',
    wechatTitle: 'WeChat Beta Group',
    wechatBody:
      'Scan the QR code in WeChat to join the beta group, share feedback, and get TestFlight builds early.',
    wechatPlaceholderTitle: 'WeChat QR code coming soon',
    wechatPlaceholderSub: 'Drop wechat-group-qr.png into public/assets/ to display it here.',
    wechatAlt: '1Day WeChat beta group QR code',
    discordTitle: 'Discord Community',
    discordBody:
      'English & global hangout for feature requests, bug reports, and vlog tips with fellow 1Day users.',
    discordCta: 'Join Discord',
    discordSoon: 'Invite link coming soon',
    emailTitle: 'Direct Email',
    emailBody: 'Prefer email? Write straight to Cassie — no ticket queue, reply within 24–48h.',
    emailCta: 'Email cassie@cassieliang.com',
    back: '← Back to 1Day',
    lang: '中文',
  },
  zh: {
    eyebrow: '1Day · 内测社区',
    title: '加入 1Day 内测群',
    intro: '遇到 Bug 来骂我、想要新功能来许愿，或者和同样每天拍两秒的朋友一起玩。每条消息我都会亲自看。',
    wechatTitle: '微信内测群',
    wechatBody: '微信扫码加入内测交流群，第一时间反馈问题、聊新点子、抢先体验新版本。',
    wechatPlaceholderTitle: '微信群二维码即将更新',
    wechatPlaceholderSub: '把二维码图片放到 public/assets/wechat-group-qr.png 即可自动展示。',
    wechatAlt: '1Day 微信内测群二维码',
    discordTitle: 'Discord 社区',
    discordBody: '海外用户与创作者频道，交流拍摄玩法、提需求、看更新预告。',
    discordCta: '加入 Discord',
    discordSoon: '邀请链接即将开放',
    emailTitle: '直接发邮件',
    emailBody: '想私下聊或发详细截图？直接写信给 Cassie，通常 24–48 小时内回复。',
    emailCta: '发邮件给 cassie@cassieliang.com',
    back: '← 返回 1Day',
    lang: 'EN',
  },
};

export function CommunityPage({ locale }) {
  const isZh = locale === 'zh';
  const copy = COMMUNITY_COPY[locale];
  const homeHref = isZh ? '/zh' : '/';
  const switchHref = isZh ? '/community' : '/zh/community';
  const [qrMissing, setQrMissing] = useState(false);

  return (
    <main className="legal-page community-page">
      <header className="nav shell">
        <a href={homeHref} className="brand" aria-label="1Day">
          <img className="brand-logo" src="/assets/brand/1day-logo-lockup-cream.png" alt="1Day" />
        </a>
        <div className="nav-actions">
          <a className="lang-toggle" href={switchHref}>
            {copy.lang}
          </a>
        </div>
      </header>

      <section className="community-wrap shell">
        <div className="community-head">
          <p className="legal-eyebrow">{copy.eyebrow}</p>
          <h1>{copy.title}</h1>
          <p className="community-intro">{copy.intro}</p>
        </div>

        <div className="community-grid">
          <article className="card card-warm community-card">
            <div className="community-card-head">
              <span className="community-badge" aria-hidden="true">
                <QrCode weight="bold" />
              </span>
              <h2>{copy.wechatTitle}</h2>
            </div>
            <p>{copy.wechatBody}</p>
            <div className="community-qr-box">
              {qrMissing ? (
                <div className="community-qr-placeholder" role="img" aria-label={copy.wechatPlaceholderTitle}>
                  <QrCode size={42} weight="duotone" aria-hidden="true" />
                  <strong>{copy.wechatPlaceholderTitle}</strong>
                  <span>{copy.wechatPlaceholderSub}</span>
                </div>
              ) : (
                <img
                  className="community-qr-img"
                  src={WECHAT_QR_IMAGE_SRC}
                  alt={copy.wechatAlt}
                  width="220"
                  height="220"
                  onError={() => setQrMissing(true)}
                />
              )}
            </div>
          </article>

          <article className="card community-card">
            <div className="community-card-head">
              <span className="community-badge" aria-hidden="true">
                <ChatCircleDots weight="bold" />
              </span>
              <h2>{copy.discordTitle}</h2>
            </div>
            <p>{copy.discordBody}</p>
            <div className="community-card-foot">
              {DISCORD_INVITE_URL ? (
                <a className="btn-primary" href={DISCORD_INVITE_URL} target="_blank" rel="noreferrer">
                  <span>{copy.discordCta}</span>
                  <ArrowRight aria-hidden="true" />
                </a>
              ) : (
                <span className="btn-disabled" aria-disabled="true">
                  {copy.discordSoon}
                </span>
              )}
            </div>
          </article>

          <article className="card community-card">
            <div className="community-card-head">
              <span className="community-badge" aria-hidden="true">
                <EnvelopeSimple weight="bold" />
              </span>
              <h2>{copy.emailTitle}</h2>
            </div>
            <p>{copy.emailBody}</p>
            <div className="community-card-foot">
              <a className="btn-primary" href={`mailto:${CONTACT_EMAIL}`}>
                <EnvelopeSimple weight="bold" aria-hidden="true" />
                <span>{copy.emailCta}</span>
              </a>
            </div>
          </article>
        </div>

        <p className="community-back-wrap">
          <a className="text-link legal-back" href={homeHref}>
            {copy.back}
          </a>
        </p>
      </section>
    </main>
  );
}

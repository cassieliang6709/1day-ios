import { useEffect, useState } from 'react';
import { AppleLogo, ArrowSquareOut, Check, Copy } from '@phosphor-icons/react';

const APP_STORE_URL = 'https://apps.apple.com/app/id6794565199';
const CODE_PATTERN = /^[A-Z0-9]{6}$/;

const JOIN_COPY = {
  en: {
    eyebrow: '1Day · Room Invite',
    title: 'Join a room on 1Day',
    titleNoCode: 'Film with friends on 1Day',
    subtitle: 'Tap below to open this room directly in 1Day, or copy the 6-character invite code.',
    subtitleNoCode: 'Open 1Day to enter a 6-character invite code and start filming together.',
    codeLabel: 'Invite code',
    copy: 'Copy code',
    copied: 'Copied',
    openApp: 'Open in 1Day',
    downloadApp: 'Download 1Day on the App Store',
    hint: 'Don’t have 1Day yet? Install it from the App Store, then paste this code in Rooms → Join.',
    back: '← Back to 1Day',
    lang: '中文',
  },
  zh: {
    eyebrow: '1Day · 房间邀请',
    title: '加入朋友的 1Day 房间',
    titleNoCode: '在 1Day 和朋友一起拍',
    subtitle: '点击下方按钮直接打开 1Day 加入房间，也可以复制 6 位邀请码在 App 内输入。',
    subtitleNoCode: '打开 1Day 输入 6 位邀请码，和朋友在同一个房间互看每天的 2 秒片段。',
    codeLabel: '房间邀请码',
    copy: '复制邀请码',
    copied: '已复制',
    openApp: '在 1Day 中打开',
    downloadApp: '去 App Store 下载 1Day',
    hint: '还没装 1Day？先去 App Store 下载，打开 App 后在「房间 → 加入」里粘贴这个邀请码即可。',
    back: '← 返回 1Day',
    lang: 'EN',
  },
};

export function extractInviteCode(pathname, search = '') {
  const cleanPath = (pathname || '').replace(/\/+$/, '');
  const match = cleanPath.match(/^(?:\/(?:zh|en))?\/join\/([^/?#]+)$/i);
  let candidate = match ? decodeURIComponent(match[1]) : '';

  if (!candidate && search) {
    const params = new URLSearchParams(search);
    candidate = params.get('code') || '';
  }

  const normalized = candidate.trim().toUpperCase();
  return CODE_PATTERN.test(normalized) ? normalized : '';
}

export function JoinPage({ locale, pathname }) {
  const isZh = locale === 'zh';
  const copy = JOIN_COPY[locale];
  const homeHref = isZh ? '/zh' : '/';

  const [code, setCode] = useState(() => extractInviteCode(pathname, ''));
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    const resolved = extractInviteCode(window.location.pathname, window.location.search);
    if (resolved) setCode(resolved);
  }, []);

  const switchBase = isZh ? '/join' : '/zh/join';
  const switchHref = code ? `${switchBase}/${code}` : switchBase;
  const deepLinkHref = code ? `oneday://join?code=${code}` : 'oneday://join';

  const handleCopy = async () => {
    if (!code) return;
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = code;
      textarea.setAttribute('readonly', '');
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand('copy');
      document.body.removeChild(textarea);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  return (
    <main className="legal-page join-page">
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

      <section className="join-wrap shell">
        <article className="card card-warm join-card">
          <p className="legal-eyebrow">{copy.eyebrow}</p>
          <h1>{code ? copy.title : copy.titleNoCode}</h1>
          <p className="join-subtitle">{code ? copy.subtitle : copy.subtitleNoCode}</p>

          {code ? (
            <div className="join-code-box">
              <span className="join-code-label">{copy.codeLabel}</span>
              <code className="join-code-value">{code}</code>
              <button type="button" className="join-copy-btn" onClick={handleCopy}>
                {copied ? <Check weight="bold" aria-hidden="true" /> : <Copy weight="bold" aria-hidden="true" />}
                <span>{copied ? copy.copied : copy.copy}</span>
              </button>
            </div>
          ) : null}

          <div className="join-actions">
            <a className="btn-primary join-btn-full" href={deepLinkHref}>
              <ArrowSquareOut weight="bold" aria-hidden="true" />
              <span>{copy.openApp}</span>
            </a>
            <a
              className="btn-secondary join-btn-full"
              href={APP_STORE_URL}
              target="_blank"
              rel="noreferrer"
            >
              <AppleLogo weight="fill" aria-hidden="true" />
              <span>{copy.downloadApp}</span>
            </a>
          </div>

          <p className="join-hint">{copy.hint}</p>
        </article>

        <p className="community-back-wrap">
          <a className="text-link legal-back" href={homeHref}>
            {copy.back}
          </a>
        </p>
      </section>
    </main>
  );
}

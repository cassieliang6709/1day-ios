import { mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { metadata, render } from '../.ssr/entry-server.js';

const root = resolve(import.meta.dirname, '..');
const dist = resolve(root, 'dist');
const origin = 'https://1day.cassieliang.com';
const pages = [
  ['/', 'en', 'index.html'],
  ['/zh', 'zh', 'zh.html'],
  ['/privacy', 'en', 'privacy.html'],
  ['/zh/privacy', 'zh', 'zh/privacy.html'],
  ['/updates', 'en', 'updates.html'],
  ['/zh/updates', 'zh', 'zh/updates.html'],
  ['/about', 'en', 'about.html'],
  ['/zh/about', 'zh', 'zh/about.html'],
  ['/community', 'en', 'community/index.html'],
  ['/zh/community', 'zh', 'zh/community/index.html'],
  ['/join', 'en', 'join/index.html'],
  ['/zh/join', 'zh', 'zh/join/index.html'],
];
const template = await readFile(resolve(dist, 'index.html'), 'utf8');
const escape = (value) =>
  value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');

function pageInfo(pathname, locale) {
  const baseMeta = { ...metadata[locale], lang: locale === 'zh' ? 'zh-CN' : 'en' };
  if (pathname.endsWith('/about')) {
    return {
      meta: {
        ...baseMeta,
        title: locale === 'zh' ? '关于我们 — 1Day' : 'About us — 1Day',
        description:
          locale === 'zh'
            ? '1Day 由量越（杭州）电子商务有限公司开发和运营。'
            : '1Day is built and operated by Liangyue (Hangzhou) E-Commerce Co., Ltd. (量越（杭州）电子商务有限公司).',
      },
      translations: { zh: '/zh/about', en: '/about' },
    };
  }
  if (pathname.endsWith('/updates')) {
    return {
      meta: {
        ...baseMeta,
        title: locale === 'zh' ? '更新日志 — 1Day' : 'What’s new — 1Day',
        description:
          locale === 'zh'
            ? '看看每个版本带来的新功能与体验改进。'
            : 'New features and improvements, version by version.',
      },
      translations: { zh: '/zh/updates', en: '/updates' },
    };
  }
  if (pathname.endsWith('/privacy')) {
    return {
      meta: { ...baseMeta, title: baseMeta.privacyTitle, description: baseMeta.privacyDescription },
      translations: { zh: '/zh/privacy', en: '/privacy' },
    };
  }
  if (pathname.endsWith('/community')) {
    return {
      meta: {
        ...baseMeta,
        title: locale === 'zh' ? '内测社区 — 1Day' : 'Beta Community — 1Day',
        description:
          locale === 'zh'
            ? '加入 1Day 微信内测群、Discord 社区，或直接发邮件给 Cassie。'
            : 'Join the 1Day WeChat beta group, Discord community, or email Cassie directly.',
      },
      translations: { zh: '/zh/community', en: '/community' },
    };
  }
  if (pathname.endsWith('/join')) {
    return {
      meta: {
        ...baseMeta,
        title: locale === 'zh' ? '加入房间 — 1Day' : 'Join a room — 1Day',
        description:
          locale === 'zh'
            ? '在 1Day 中打开房间邀请链接，或前往 App Store 下载 1Day。'
            : 'Open your room invite in 1Day or download the app on the App Store.',
      },
      translations: { zh: '/zh/join', en: '/join' },
    };
  }
  return { meta: baseMeta, translations: { zh: '/zh', en: '/' } };
}

function documentFor(pathname, locale) {
  const { meta, translations } = pageInfo(pathname, locale);
  const canonical = `${origin}${pathname}`;
  const ld = JSON.stringify({
    '@context': 'https://schema.org',
    '@type': 'SoftwareApplication',
    name: '1Day',
    applicationCategory: 'LifestyleApplication',
    operatingSystem: 'iOS',
    description: meta.description,
    url: canonical,
  }).replace(/</g, '\\u003c');
  const seo = `<link rel="canonical" href="${canonical}" /><link rel="alternate" hreflang="zh-CN" href="${origin}${translations.zh}" /><link rel="alternate" hreflang="en" href="${origin}${translations.en}" /><link rel="alternate" hreflang="x-default" href="${origin}${translations.en}" /><meta property="og:type" content="website" /><meta property="og:site_name" content="1Day" /><meta property="og:locale" content="${locale === 'zh' ? 'zh_CN' : 'en_US'}" /><meta property="og:title" content="${escape(meta.title)}" /><meta property="og:description" content="${escape(meta.description)}" /><meta property="og:url" content="${canonical}" /><meta property="og:image" content="${origin}${meta.og}" /><meta name="twitter:card" content="summary_large_image" /><meta name="twitter:title" content="${escape(meta.title)}" /><meta name="twitter:description" content="${escape(meta.description)}" /><meta name="twitter:image" content="${origin}${meta.og}" /><script type="application/ld+json">${ld}</script>`;
  return template
    .replace(/<html[^>]*>/, `<html lang="${meta.lang}">`)
    .replace(/<title>[\s\S]*?<\/title>/, `<title>${escape(meta.title)}</title>`)
    .replace(/<meta name="description"[^>]*>/, `<meta name="description" content="${escape(meta.description)}" />`)
    .replace('</head>', `${seo}</head>`)
    .replace('<div id="root"></div>', `<div id="root">${render(pathname)}</div>`);
}

for (const [pathname, locale, filename] of pages) {
  const target = resolve(dist, filename);
  await mkdir(dirname(target), { recursive: true });
  await writeFile(target, documentFor(pathname, locale));
}

await writeFile(resolve(dist, 'robots.txt'), `User-agent: *\nAllow: /\nSitemap: ${origin}/sitemap.xml\n`);
const sitemapRoutes = [
  '/',
  '/zh',
  '/privacy',
  '/zh/privacy',
  '/updates',
  '/zh/updates',
  '/about',
  '/zh/about',
  '/community',
  '/zh/community',
];
const sitemapEntries = sitemapRoutes.map((route) => `<url><loc>${origin}${route}</loc></url>`).join('');
await writeFile(
  resolve(dist, 'sitemap.xml'),
  `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">${sitemapEntries}</urlset>\n`,
);
await rm(resolve(root, '.ssr'), { recursive: true, force: true });

// Renders the hand-drawn art from ../web-ny2026-h5 into PNG/JPG, because mini programs cannot run
// the SVG displacement filter that gives the lines their wobble. How to run it: see README.md.
const path = require('path');
const { createRequire } = require('module');
const { chromium } = createRequire(path.join(process.cwd(), 'run.cjs'))('playwright-core');

const ORIGIN = process.argv[2] || 'http://127.0.0.1:8126';
const OUT = path.join(__dirname, '..', 'assets');
const WEB_OUT = path.join(__dirname, '..', '..', 'web-ny2026-h5', 'assets');

const ANIMATED = ['firework', 'sun', 'cup', 'cloud', 'spark', 'paws', 'burst', 'moon'];
const STILL = ['blinds', 'mug', 'dusk', 'star', 'mascot'];
const ICONS = ['firework', 'sun', 'cup', 'cloud'];
const ICON_COLORS = { off: '#68635B', on: '#FFFFFF' };

async function shoot(page, markup, file, { width, height }, options = {}) {
  await page.setViewportSize({ width, height });
  await page.evaluate((html) => {
    document.querySelector('#mount').innerHTML = html;
  }, markup);
  await page.evaluate(() => Promise.all([...document.images].map((image) => image.decode())));
  await page.screenshot({ path: file, omitBackground: true, animations: 'disabled', ...options });
}

async function prepare(browser, scale) {
  const page = await browser.newPage({ deviceScaleFactor: scale });
  await page.goto(ORIGIN);
  await page.evaluate(async () => {
    await document.fonts.load('40px XiaolaiNote');
    document.querySelectorAll('main,.sheet,#toast').forEach((el) => el.remove());
    const mount = document.createElement('div');
    mount.id = 'mount';
    document.body.append(mount);
    const style = document.createElement('style');
    style.textContent =
      'html,body{background:transparent!important}*{animation:none!important}' +
      '.boil{width:auto}.f1,.f2{opacity:1}[data-frame="1"] .f2,[data-frame="2"] .f1{display:none}';
    document.head.append(style);
  });
  return page;
}

const art = (page, name, className) =>
  page.evaluate(([n, c]) => window.OneDay.doodles.svg(n, c), [name, className]);

async function renderArt(browser) {
  const page = await prepare(browser, 2);
  const size = { width: 132, height: 132 };
  const wrap = (svg, frame) =>
    `<div data-frame="${frame}" style="width:132px;height:132px;padding:6px;display:grid;place-items:center">${svg.replace('<svg ', '<svg style="width:100%;height:100%" ')}</div>`;
  for (const name of ANIMATED) {
    const svg = await art(page, name, 'paint');
    await shoot(page, wrap(svg, 1), path.join(OUT, `doodle-${name}-1.png`), size);
    await shoot(page, wrap(svg, 2), path.join(OUT, `doodle-${name}-2.png`), size);
  }
  for (const name of STILL) {
    await shoot(page, wrap(await art(page, name, ''), 1), path.join(OUT, `art-${name}.png`), size);
  }
  await page.close();
}

async function renderIcons(browser) {
  const page = await prepare(browser, 3);
  for (const name of ICONS) {
    for (const [state, color] of Object.entries(ICON_COLORS)) {
      const markup = `<svg class="ic" style="width:24px;height:24px;color:${color}"><use href="#i-${name}"/></svg>`;
      await shoot(page, markup, path.join(OUT, `icon-${name}-${state}.png`), { width: 24, height: 24 });
    }
  }
  await page.close();
}

const cell = (name, focus) =>
  `<img src="assets/photo-${name}.webp" style="width:100%;height:100%;min-height:0;object-fit:cover;object-position:${focus};border-radius:16px">`;

function coverMarkup(firework, { width, height, columns, photos }) {
  return (
    `<div data-frame="1" style="position:relative;width:${width}px;height:${height}px;background:#131211;padding:16px;display:grid;grid-template:minmax(0,1fr) auto/minmax(0,1fr);gap:10px">` +
    `<div style="min-height:0;display:grid;grid-template-columns:repeat(${columns},minmax(0,1fr));grid-auto-rows:minmax(0,1fr);gap:8px">` +
    `${photos.map(([name, focus]) => cell(name, focus)).join('')}</div>` +
    `<div style="display:flex;align-items:center;justify-content:center;gap:14px;color:#FFFDF8;white-space:nowrap" class="hand">` +
    `<span style="width:56px">${firework.replace('<svg ', '<svg style="width:56px" ')}</span><span style="font-size:36px;line-height:56px">2026 → 2027</span></div></div>`
  );
}

async function renderCovers(browser) {
  const page = await prepare(browser, 2);
  const firework = await art(page, 'firework', '');
  const jpeg = { type: 'jpeg', quality: 78, omitBackground: false };
  const wide = { width: 400, height: 320, columns: 3, photos: [['dinner', '50% 40%'], ['selfie', '50% 30%'], ['sunset', '60% 50%']] };
  const square = { width: 320, height: 320, columns: 2, photos: [['dinner', '50% 42%'], ['selfie', '50% 30%'], ['park', '50% 72%'], ['sunset', '60% 50%']] };
  await shoot(page, coverMarkup(firework, wide), path.join(OUT, 'share-card.jpg'), wide, jpeg);
  await shoot(page, coverMarkup(firework, square), path.join(OUT, 'share-square.jpg'), square, jpeg);
  await shoot(page, coverMarkup(firework, square), path.join(WEB_OUT, 'share-square.jpg'), square, jpeg);
  await page.close();
}

(async () => {
  const browser = await chromium.launch({ channel: 'chrome' });
  await Promise.all([renderArt(browser), renderIcons(browser), renderCovers(browser)]);
  await browser.close();
})();

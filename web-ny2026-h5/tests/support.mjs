import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';

const { chromium } = createRequire(path.join(process.cwd(), 'run.cjs'))('playwright-core');
const ROOT = path.join(path.dirname(fileURLToPath(import.meta.url)), '..');
const MIME = {
  '.html': 'text/html',
  '.js': 'text/javascript',
  '.css': 'text/css',
  '.webp': 'image/webp',
  '.jpg': 'image/jpeg',
  '.woff2': 'font/woff2',
};
const CORS = { 'access-control-allow-origin': '*', 'access-control-allow-headers': '*' };

export const fixture = (name) => path.join(ROOT, 'tests/fixtures', name);
export const photo = path.join(ROOT, 'assets/share-square.jpg');
export const WECHAT_UA =
  'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148 MicroMessenger/8.0.50';

let server;
let browser;

export async function start() {
  server = http.createServer((request, response) => {
    const { pathname } = new URL(request.url, 'http://localhost');
    const file = path.join(ROOT, pathname === '/' ? 'index.html' : pathname);
    if (!fs.existsSync(file)) {
      response.statusCode = 404;
      response.end();
      return;
    }
    response.setHeader('content-type', MIME[path.extname(file)] ?? 'application/octet-stream');
    response.end(fs.readFileSync(file));
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  browser = await chromium.launch({ channel: 'chrome' });
}

export async function stop() {
  await browser.close();
  server.close();
}

export const answer = (body, status = 200) => (route) => route.fulfill({ status, headers: CORS, json: body });

export function answers({ campaign = {}, entitlement = {}, reaction = {} }) {
  return (route) => {
    const url = route.request().url();
    let body = reaction;
    if (url.includes('/campaigns/')) body = campaign;
    if (url.includes('/entitlement')) body = entitlement;
    return answer(body)(route);
  };
}

// Counts blob: URLs so a test can tell whether a picked video was given back.
function trackObjectUrls() {
  window.liveUrls = new Set();
  const { createObjectURL, revokeObjectURL } = URL;
  URL.createObjectURL = (blob) => {
    const url = createObjectURL.call(URL, blob);
    window.liveUrls.add(url);
    return url;
  };
  URL.revokeObjectURL = (url) => {
    window.liveUrls.delete(url);
    revokeObjectURL.call(URL, url);
  };
}

// api: a route handler for the backend; passing one also switches the page to apiMode 'auto'.
export async function openPage(t, { width = 375, height = 812, query = '?room=1228&by=阿岳', userAgent, api } = {}) {
  const phone = width < 500;
  const context = await browser.newContext({
    viewport: { width, height },
    hasTouch: phone,
    isMobile: phone,
    ...(userAgent ? { userAgent } : {}),
  });
  t.after(() => context.close());
  const page = await context.newPage();
  page.logs = [];
  page.on('console', (message) => page.logs.push(`${message.type()}: ${message.text()}`));
  page.on('pageerror', (error) => page.logs.push(`pageerror: ${error.message}`));
  await page.addInitScript(trackObjectUrls);
  if (api) {
    const config = fs.readFileSync(path.join(ROOT, 'js/config.js'), 'utf8').replace("apiMode: 'demo'", "apiMode: 'auto'");
    await page.route('**/js/config.js', (route) => route.fulfill({ contentType: 'text/javascript', body: config }));
    await page.route('https://auth.liangyue.site/**', api);
  }
  await page.goto(`http://127.0.0.1:${server.address().port}/${query}`);
  await page.evaluate(() => document.fonts.ready);
  return page;
}

// The font files Chrome really drew the text with, which computed styles cannot tell.
// Does not wait for document.fonts.ready: it never settles in the test where the font request hangs.
export async function fontsOf(page, selector) {
  const session = await page.context().newCDPSession(page);
  await session.send('DOM.enable');
  await session.send('CSS.enable');
  const { root } = await session.send('DOM.getDocument', { depth: -1 });
  const { nodeId } = await session.send('DOM.querySelector', { nodeId: root.nodeId, selector });
  const { node } = await session.send('DOM.describeNode', { nodeId, depth: -1 });
  const names = new Set();
  const visit = async ({ backendNodeId, nodeType, children = [] }) => {
    if (nodeType === 1) {
      const { nodeIds } = await session.send('DOM.pushNodesByBackendIdsToFrontend', { backendNodeIds: [backendNodeId] });
      const { fonts } = await session.send('CSS.getPlatformFontsForNode', { nodeId: nodeIds[0] });
      fonts.forEach(({ familyName }) => names.add(familyName));
    }
    for (const child of children) await visit(child);
  };
  await visit(node);
  return [...names];
}

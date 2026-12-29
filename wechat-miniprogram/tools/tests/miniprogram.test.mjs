import assert from 'node:assert/strict';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { createRequire } from 'node:module';
import { after, before, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { fontsOf } from '../../../web-ny2026-h5/tests/support.mjs';

const { chromium } = createRequire(path.join(process.cwd(), 'run.cjs'))('playwright-core');
const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.join(HERE, '../..');
const read = (file) => fs.readFileSync(path.join(ROOT, file), 'utf8');

const RPX = /(-?[\d.]+)rpx/g;
const TAGS = /(^|[\s,}])(page|view|text|image|camera)(?=[\s,{:.+]|$)/gm;
const toCss = (wxss) =>
  wxss
    .replace(/@import.*\n/, '')
    .replace(RPX, (_, size) => `${size / 7.5}vw`)
    .replace(TAGS, (_, lead, tag) => lead + (tag === 'page' ? 'body' : `wx-${tag}`));
const RESET = 'body{margin:0}button{border:0}wx-view,wx-image,wx-camera{display:block}wx-camera{background:#8a8172}';
const cssOf = (page) => RESET + read('styles/hand-font.wxss') + toCss(read('app.wxss')) + toCss(read(`pages/${page}/${page}.wxss`));

const MODULES = ['utils/config', 'utils/room', 'utils/pen', 'utils/api', 'pages/reel/reel', 'pages/capture/capture'];
const modules = Object.fromEntries(MODULES.map((id) => [id, read(`${id}.js`)]));
const shared = {
  wxml: { reel: read('pages/reel/reel.wxml'), capture: read('pages/capture/capture.wxml') },
  css: { reel: cssOf('reel'), capture: cssOf('capture') },
};

let server;
let browser;

async function open(t, options = {}) {
  const page = await browser.newPage({ viewport: { width: 375, height: 724 }, deviceScaleFactor: 2 });
  t.after(() => page.close());
  page.problems = [];
  page.on('pageerror', (error) => page.problems.push(error.message));
  await page.goto(`http://127.0.0.1:${server.address().port}/`);
  await page.addScriptTag({ content: fs.readFileSync(path.join(HERE, 'runtime.js'), 'utf8') });
  const live = options.api ? { 'utils/config': modules['utils/config'].replace("apiMode: 'demo'", "apiMode: 'auto'") } : {};
  await page.evaluate((setup) => window.startMiniProgram(setup), { ...shared, modules: { ...modules, ...live }, options });
  return page;
}

const text = (page, selector) => page.locator(selector).first().innerText();
const count = (page, selector) => page.locator(selector).count();
const callsTo = (page, name) =>
  page.evaluate((wanted) => window.calls.filter(([called]) => called === wanted).map(([, value]) => value), name);
const goCapture = (page) => page.getByText('拍我的 2 秒凑一格').click();
const onReel = (page) => page.waitForFunction(() => window.current === 'reel');

async function shot(page, name) {
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/${name}.png`, fullPage: true });
}

async function commit(page) {
  await page.getByText('凑进这一格').click();
  await onReel(page);
}

const VIDEO = { fileType: 'video', tempFilePath: 'tmp-video', thumbTempFilePath: '/assets/photo-night.jpg' };

describe('mini program', { concurrency: 4 }, () => {
  before(async () => {
    server = http.createServer((request, response) => {
      const file = path.join(ROOT, request.url);
      if (request.url === '/') {
        response.setHeader('content-type', 'text/html');
        response.end('<!doctype html><meta charset="utf-8"><style></style><div id="root"></div>');
      } else if (fs.existsSync(file)) response.end(fs.readFileSync(file));
      else {
        response.statusCode = 404;
        response.end();
      }
    });
    await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
    browser = await chromium.launch({ channel: 'chrome' });
  });
  after(async () => {
    await browser.close();
    server.close();
  });

  test('whole flow with the sample photo', async (t) => {
    const page = await open(t);
    assert.match(await text(page, '.invite'), /阿岳/);
    assert.equal(await count(page, '.member'), 6);
    await shot(page, 'mp-1-reel');

    const friend = page.locator('.member').nth(1);
    await friend.click();
    const doodle = await page.locator('.window .doodle').innerHTML();
    await friend.click();
    assert.notEqual(await page.locator('.window .doodle').innerHTML(), doodle);
    await page.locator('.window').click();
    assert.equal(await count(page, '.paused'), 1);
    await page.locator('.window').click();
    await page.evaluate(() => window.page.setData({ at: 6 }));
    await shot(page, 'mp-2-outro');
    await page.locator('.member').nth(5).click();
    assert.match(await text(page, '.blank'), /留给你/);

    await goCapture(page);
    await shot(page, 'mp-3-camera');
    await page.getByText('用示例图试玩').click();
    const lines = new Set();
    for (let i = 0; i < 3; i++) {
      lines.add(await text(page, '.note .line'));
      await page.locator('.note').click();
    }
    assert.equal(lines.size, 3);
    for (const line of lines) assert.ok(line.length >= 6 && line.length <= 9, line);
    const doodles = new Set();
    for (const i of [1, 2, 3, 0]) {
      await page.locator('.brush').nth(i).click();
      doodles.add(await page.locator('.spot').innerHTML());
    }
    assert.equal(doodles.size, 4);
    await page.locator('.brush').nth(0).click();
    assert.equal(await count(page, '.spot'), 0);
    await page.locator('.brush').nth(0).click();
    await shot(page, 'mp-4-print');

    await commit(page);
    assert.match(await text(page, '.on'), /我/);
    assert.equal(await text(page, '.cta'), '喊朋友来凑');
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth), 375);
    await shot(page, 'mp-5-joined');

    const [message, timeline] = await page.evaluate(() => [window.page.onShareAppMessage(), window.page.onShareTimeline()]);
    assert.match(message.path, /room=1228&by=%E9/);
    assert.match(timeline.query, /^room=1228/);
    for (const { imageUrl } of [message, timeline]) assert.ok(fs.existsSync(path.join(ROOT, imageUrl)));
    await page.getByText('复制 App 链接').click();
    assert.match((await callsTo(page, 'clipboard'))[0], /apps\.apple\.com/);
    assert.deepEqual(await callsTo(page, 'request'), []);
    assert.deepEqual(page.problems, []);
  });

  test('playback advances and loops', async (t) => {
    const page = await open(t);
    await page.evaluate(() => {
      window.page.setData({ at: 6 });
      window.page.schedule();
    });
    await page.waitForFunction(() => window.page.data.at === 0, null, { timeout: 6000 });
    await page.waitForFunction(() => window.page.data.at === 1, null, { timeout: 5000 });
  });

  test('records two seconds while the API is down', async (t) => {
    const page = await open(t, { api: 'down' });
    await goCapture(page);
    await page.locator('.shutter').click();
    await shot(page, 'mp-3b-recording');
    await page.waitForSelector('.print', { timeout: 6000 });
    assert.equal(await count(page, '.ai'), 0);
    await commit(page);
    assert.equal(await page.evaluate(() => window.page.data.joined), true);
  });

  test('takes a photo when recording is refused, and keeps the local line on 401', async (t) => {
    const page = await open(t, { recordFails: true, api: '401' });
    await goCapture(page);
    await page.locator('.shutter').click();
    await page.waitForSelector('.print');
    assert.equal(await count(page, '.ai'), 0);
    await page.getByText('重拍').click();
    await page.waitForSelector('.finder');
  });

  test('applies the model line although setData copies the picture', async (t) => {
    const page = await open(t, { api: 'ok' });
    await goCapture(page);
    await page.getByText('相册').click();
    await page.waitForSelector('.ai');
    assert.equal(await text(page, '.note .line'), '灯牌把雨夜照暖了');
    const [{ timeout }] = (await callsTo(page, 'request')).filter(({ url }) => url.endsWith('light-reaction'));
    assert.ok(timeout > 7000, `the Worker gives the model 7000 ms, the client waits ${timeout}`);
    await shot(page, 'mp-4b-ai');
  });

  test('writes every local line in Print Kai', async (t) => {
    const page = await open(t);
    await goCapture(page);
    for (const kind of ['sample', 'picked']) {
      await page.evaluate((lines) => {
        const { SAMPLE, LINES } = window.requireModule('utils/room');
        window.page.showPrint(SAMPLE, { lines: LINES[lines], doodle: '', fromAI: false });
      }, kind);
      for (let i = 0; i < 3; i++) {
        assert.deepEqual(await fontsOf(page, '.note .line'), ['OneDay Print Kai'], await text(page, '.note .line'));
        await page.locator('.note').click();
      }
    }
  });

  const AI_LINES = {
    AI_LINE: '灯牌把雨夜照暖了',
    TWELVE: '灯牌把雨夜照暖了留给明年',
    TWELVE_WITH_COMMA: '灯牌把雨夜照暖，了留给明年',
    TOO_LONG: '灯牌把整条湿漉漉的街都照暖了我们慢慢走回家',
    ENDLESS: '灯牌把整条湿漉漉的街都照暖了我们慢慢走回家'.repeat(4),
  };
  for (const width of [320, 375]) {
    for (const [name, reaction] of Object.entries(AI_LINES)) {
      test(`keeps ${name} inside the note in one font at ${width}px`, async (t) => {
        const page = await open(t, { api: 'ok', reaction: { reaction } });
        await page.setViewportSize({ width, height: 724 });
        await goCapture(page);
        await page.getByText('相册').click();
        await page.waitForSelector('.ai');
        assert.equal((await fontsOf(page, '.note .line')).length, 1);
        const written = (await text(page, '.note .line')).replaceAll('\n', '');
        if (name === 'ENDLESS') {
          assert.match(written, /^[^…]+…$/);
          assert.ok(reaction.startsWith(written.slice(0, -1)), written);
        } else assert.equal(written, reaction);
        const box = await page.evaluate(() => {
          const edges = (selector) => document.querySelector(selector).getBoundingClientRect();
          const range = document.createRange();
          range.selectNodeContents(document.querySelector('.line'));
          const [note, line, label] = [edges('.note'), range.getBoundingClientRect(), edges('.ai')];
          return {
            inside: line.right <= label.left && label.right <= note.right && line.top >= note.top && line.bottom <= note.bottom,
            clipped: [...document.querySelectorAll('.line wx-text')].some((row) => row.scrollWidth > row.clientWidth),
          };
        });
        assert.deepEqual(box, { inside: true, clipped: false });
        await shot(page, `mp-line-${name}-${width}`);
      });
    }
  }

  test('keeps the local line when the server fell back too', async (t) => {
    const page = await open(t, { api: 'ok', reaction: { reaction: '灯牌把雨夜照暖了', fallback: true } });
    await goCapture(page);
    await page.getByText('相册').click();
    await page.waitForTimeout(200);
    assert.equal(await count(page, '.ai'), 0);
    assert.notEqual(await text(page, '.note .line'), '灯牌把雨夜照暖了');
  });

  test('offers settings when the camera is refused', async (t) => {
    const page = await open(t);
    await goCapture(page);
    await page.evaluate(() => window.page.onCameraError());
    await shot(page, 'mp-3c-denied');
    await page.getByText('去打开相机').click();
    assert.equal(await count(page, 'wx-camera'), 1);
  });

  test('Moments preview shows no actions and no share menu', async (t) => {
    const page = await open(t, { scene: 1154 });
    assert.equal(await count(page, '.cta'), 0);
    assert.deepEqual(await callsTo(page, 'showShareMenu'), []);
  });

  test('opens when the inviter holds a bare percent sign', async (t) => {
    const page = await open(t, { query: { room: '%', by: '100%好运' } });
    assert.match(await text(page, '.invite'), /100%好运给你留了一格/);
    assert.match(await text(page, '.invite'), /1228/);
  });

  test('ignores the other buttons while recording', async (t) => {
    const page = await open(t);
    await goCapture(page);
    await page.locator('.shutter').click();
    await page.evaluate(() => {
      window.page.useSample();
      window.page.pickFromAlbum();
      window.page.flip();
    });
    assert.equal(await count(page, '.print'), 0);
    assert.equal(await page.evaluate(() => window.page.data.facing), 'back');
    await page.waitForSelector('.print', { timeout: 6000 });
    assert.match(await page.locator('.shot .lens').getAttribute('data-src'), /photo-night/);
  });

  for (const event of ['onHide', 'onCameraError']) {
    test(`drops the recording on ${event}`, async (t) => {
      const page = await open(t);
      await goCapture(page);
      await page.locator('.shutter').click();
      await page.evaluate((name) => window.page[name](), event);
      await page.waitForTimeout(2600);
      assert.equal(await page.evaluate(() => window.page.data.recording), false);
      assert.equal(await count(page, '.print'), 0);
      assert.deepEqual(await callsTo(page, 'takePhoto'), []);
      assert.deepEqual(await callsTo(page, 'toast'), []);
    });
  }

  test('keeps an album video that has no cover frame', async (t) => {
    const page = await open(t, { picked: [{ ...VIDEO, thumbTempFilePath: '' }] });
    await goCapture(page);
    await page.getByText('相册').click();
    assert.equal(await count(page, '.shot video'), 1);
    await commit(page);
    assert.equal(await page.evaluate(() => window.page.data.joined), true);
    assert.equal(await count(page, '.window video'), 1);
    assert.equal(await count(page, '.empty'), 0);
    assert.deepEqual(page.problems, []);
  });

  test('stays on the camera when the album returns nothing', async (t) => {
    const page = await open(t, { picked: [] });
    await goCapture(page);
    await page.getByText('相册').click();
    assert.equal(await count(page, '.finder'), 1);
    assert.deepEqual(page.problems, []);
  });

  test('removes the saved files that a new clip replaces', async (t) => {
    const old = { src: 'saved-old-frame', videoSrc: 'saved-old-video', doodle: '', savedAt: 1 };
    const page = await open(t, { picked: [VIDEO], store: { 'ny2026.clip.1228': old } });
    await page.getByText('换一张').click();
    await page.getByText('相册').click();
    await commit(page);
    assert.deepEqual(await callsTo(page, 'removeSavedFile'), ['saved-old-frame', 'saved-old-video']);
    assert.equal(await page.evaluate(() => window.store['ny2026.clip.1228'].videoSrc), 'saved-1');
  });

  test('shows a clip that could not be saved now, without storing a path that will die', async (t) => {
    const page = await open(t, { picked: [{ fileType: 'image', tempFilePath: 'tmp-photo' }], saveFails: true });
    await goCapture(page);
    await page.getByText('相册').click();
    await commit(page);
    assert.equal(await page.evaluate(() => window.page.data.joined), true);
    assert.equal(await page.evaluate(() => JSON.stringify(window.store).includes('tmp-photo')), false);
  });

  test('still joins when storage is full', async (t) => {
    const page = await open(t, { picked: [VIDEO], storageFails: true });
    await goCapture(page);
    await page.getByText('相册').click();
    await commit(page);
    assert.equal(await page.locator('.window video').getAttribute('data-src'), 'saved-1');
  });

  test('lets the visitor try again when saving throws', async (t) => {
    const page = await open(t, { storageBroken: true });
    await goCapture(page);
    await page.getByText('用示例图试玩').click();
    await page.getByText('凑进这一格').click();
    await page.waitForFunction(() => window.calls.some(([name]) => name === 'toast'));
    assert.equal(await page.evaluate(() => window.page.data.saving), false);
    assert.equal(await page.evaluate(() => window.current), 'capture');
    assert.deepEqual(page.problems, []);
  });

  test('goes to the reel when there is no page to go back to', async (t) => {
    const page = await open(t, { startOn: 'capture', query: { room: 'AB12' }, noPageBehind: true });
    await page.getByText('用示例图试玩').click();
    await page.getByText('凑进这一格').click();
    await page.waitForFunction(() => window.calls.some(([name]) => name === 'redirectTo'));
    assert.deepEqual(await callsTo(page, 'redirectTo'), ['/pages/reel/reel?room=AB12']);
    assert.equal(await page.evaluate(() => window.page.data.saving), false);
  });

  for (const [maxMembers, members] of [[0, 6], [-1, 2], [99, 6]]) {
    test(`draws ${members} members when the server says maxMembers ${maxMembers}`, async (t) => {
      const page = await open(t, { api: 'ok', entitlement: { maxMembers } });
      await page.waitForTimeout(200);
      assert.equal(await count(page, '.member'), members);
    });
  }

  test('copies the Android link on libraries without getDeviceInfo', async (t) => {
    const page = await open(t, { oldLibrary: true });
    await page.getByText('复制 App 链接').click();
    assert.match((await callsTo(page, 'clipboard'))[0], /\.apk$/);
  });

  test('says so when the clipboard is refused', async (t) => {
    const page = await open(t, { clipboardFails: true });
    await page.getByText('复制 App 链接').click();
    assert.match((await callsTo(page, 'toast'))[0], /没复制上/);
  });
});

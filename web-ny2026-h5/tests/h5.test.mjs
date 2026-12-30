import assert from 'node:assert/strict';
import fs from 'node:fs';
import { after, before, describe, test } from 'node:test';
import { answer, answers, fixture, openPage, photo, start, stop, WECHAT_UA } from './support.mjs';

const text = (page, selector) => page.locator(selector).innerText();
const count = (page, selector) => page.locator(selector).count();
const liveUrls = (page) => page.evaluate(() => window.liveUrls.size);
const overflow = (page) =>
  page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);

async function shot(page, name) {
  if (!process.env.SHOTS) return;
  await page.waitForTimeout(500);
  await page.screenshot({ path: `${process.env.SHOTS}/${name}.png` });
}

async function waitForLog(page, pattern) {
  const deadline = Date.now() + 12000;
  while (!page.logs.some((line) => new RegExp(pattern).test(line))) {
    assert.ok(Date.now() < deadline, `no log matched ${pattern}`);
    await page.waitForTimeout(50);
  }
}

async function pick(page, file) {
  await page.setInputFiles('#album', file);
  await page.waitForSelector('#print.on');
}

async function join(page) {
  await page.click('#commit');
  await page.waitForSelector('.joined');
  await page.waitForFunction(() => !document.querySelector('.sheet.on'));
}

async function makePoster(page) {
  await page.click('#make-poster');
  await page.waitForSelector('#poster.on');
}

async function wholeFlow(t, name, size) {
  const page = await openPage(t, size);
  assert.equal(await text(page, '#inviter'), '阿岳');
  assert.equal(await count(page, '#strip button'), 6);
  assert.equal(await overflow(page), 0);
  await shot(page, `${name}-1-room`);

  const friend = page.locator('#strip button').nth(3);
  await friend.click();
  const firstDoodle = await page.locator('#stage .doodle').innerHTML();
  await friend.click();
  assert.notEqual(await page.locator('#stage .doodle').innerHTML(), firstDoodle);
  await page.locator('#strip button').nth(5).click();
  assert.match(await text(page, '#stage'), /留给你/);

  await page.click('[data-sample]');
  const brushes = page.locator('#brushes button');
  await brushes.nth(0).click();
  assert.equal(await count(page, '#print-doodle svg'), 0);
  const doodles = new Set();
  for (const i of [1, 2, 3, 0]) {
    await brushes.nth(i).click();
    doodles.add(await page.locator('#print-doodle').innerHTML());
  }
  assert.equal(doodles.size, 4);
  const lines = new Set();
  for (let i = 0; i < 3; i++) {
    lines.add(await text(page, '#note .line'));
    await page.click('#note');
  }
  assert.equal(lines.size, 3);
  for (const line of lines) assert.ok(line.replace('，', '').length >= 4 && line.replace('，', '').length <= 12, line);
  await shot(page, `${name}-3-print`);

  await join(page);
  assert.equal(await count(page, '.thumb.empty'), 0);
  await shot(page, `${name}-4-joined`);
  await makePoster(page);
  const image = await page.$eval('#poster-image', (el) => [el.naturalWidth, el.naturalHeight, el.src.slice(0, 15)]);
  assert.deepEqual(image, [1080, 1920, 'data:image/jpeg']);
  assert.equal(await overflow(page), 0);
  await shot(page, `${name}-5-poster`);

  const [download] = await Promise.all([page.waitForEvent('download'), page.click('#poster-save')]);
  assert.equal(download.suggestedFilename(), '1Day-2026.jpg');
  await page.goBack();
  assert.equal(await count(page, '#poster.on'), 0);
  await page.click('#reserve');
  await page.reload();
  assert.equal(await text(page, '#reserve'), '已记下');
  assert.deepEqual(page.logs, []);
}

const AI = { reaction: '灯牌把雨夜照暖了', alternatives: ['湿漉漉的街也发光'], suggestedDoodle: 'cheers' };

async function keepsLocalLine(t, api) {
  const page = await openPage(t, { api });
  await pick(page, photo);
  await waitForLog(page, 'local answer: .*light-reaction|local answer: .*aborted|local answer: .*fetch');
  assert.ok((await text(page, '#note .line')).length >= 6);
  assert.notEqual(await text(page, '#note .line'), AI.reaction);
  assert.equal(await count(page, '#note small'), 0);
  assert.equal(await count(page, '#strip button'), 6);
}

describe('H5', { concurrency: 4 }, () => {
  before(start);
  after(stop);

  test('whole flow at 375x812', (t) => wholeFlow(t, 'm', {}));
  test('whole flow at 1440x900', (t) => wholeFlow(t, 'd', { width: 1440, height: 900 }));
  test('whole flow at 375x640', (t) => wholeFlow(t, 'short', { height: 640 }));
  test('whole flow at 320x568', (t) => wholeFlow(t, 'narrow', { width: 320, height: 568 }));

  test('uploads a photo', async (t) => {
    const page = await openPage(t);
    await pick(page, photo);
    assert.equal(await count(page, '#print-picture img'), 1);
    await join(page);
    await makePoster(page);
    assert.deepEqual(page.logs, []);
  });

  test('uploads a video, plays it inline and prints it', async (t) => {
    const page = await openPage(t);
    await pick(page, fixture('clip.mp4'));
    assert.equal(await count(page, '#print-picture video[playsinline][webkit-playsinline]'), 1);
    await join(page);
    assert.equal(await count(page, '#stage video[webkit-playsinline]'), 1);
    await makePoster(page);
    assert.deepEqual(page.logs, []);
  });

  test('treats a video without a MIME type as a video', async (t) => {
    const page = await openPage(t);
    // Playwright fills in a MIME type from the file name, so the file is built in the page instead.
    const type = await page.evaluate((base64) => {
      const bytes = Uint8Array.from(atob(base64), (char) => char.charCodeAt(0));
      const transfer = new DataTransfer();
      transfer.items.add(new File([bytes], 'WX_20261228.MP4'));
      const input = document.querySelector('#album');
      input.files = transfer.files;
      const [file] = input.files;
      input.dispatchEvent(new Event('change'));
      return file.type;
    }, fs.readFileSync(fixture('clip.mp4'), 'base64'));
    assert.equal(type, '');
    await page.waitForSelector('#print.on');
    assert.equal(await count(page, '#print-picture video'), 1);
  });

  test('says so when a photo cannot be read', async (t) => {
    const page = await openPage(t);
    await page.setInputFiles('#album', { name: 'bad.jpg', mimeType: 'image/jpeg', buffer: Buffer.from('nope') });
    await page.waitForSelector('#toast.on');
    assert.match(await text(page, '#toast'), /读不出来/);
  });

  test('shows hostile invite parameters as text', async (t) => {
    const page = await openPage(t, { query: '?room=<img>&by=<img src=x onerror=alert(1)>' });
    assert.equal(await text(page, '#room'), '1228');
    assert.equal(await count(page, '#inviter img'), 0);
  });

  test('uses the live API when it answers', async (t) => {
    const api = answers({ campaign: { foundingSeatsTotal: 321 }, entitlement: { maxMembers: 4 }, reaction: AI });
    const page = await openPage(t, { api });
    await page.waitForFunction(() => document.querySelectorAll('#strip button').length === 4);
    assert.equal(await text(page, '#seats'), '321');
    await pick(page, photo);
    await page.waitForSelector('#note small');
    assert.equal(await text(page, '#note .line'), AI.reaction);
    await join(page);
    await makePoster(page);
    await shot(page, 'm-live-4room');
  });

  for (const status of [401, 404, 500]) {
    test(`keeps the local line when the API answers ${status}`, (t) => keepsLocalLine(t, answer({}, status)));
  }
  test('keeps the local line when offline', (t) => keepsLocalLine(t, (route) => route.abort()));
  test('keeps the local line while the API hangs', (t) => keepsLocalLine(t, () => {}));
  test('keeps the local line when the server fell back too', (t) =>
    keepsLocalLine(t, answers({ reaction: { ...AI, fallback: true } })));

  test('guides WeChat visitors to a browser for the store', async (t) => {
    const page = await openPage(t, { userAgent: WECHAT_UA });
    await page.click('#ios');
    await page.waitForSelector('#browser.on');
    await page.click('#copy-store');
    await page.waitForSelector('#toast.on');
    await page.click('#browser .quiet');
    await page.waitForFunction(() => !document.querySelector('.sheet.on'));
    await page.click('[data-sample]');
    await join(page);
    await makePoster(page);
    assert.equal(await page.locator('#poster-save').isVisible(), false);
  });

  test('never runs markup from the server', async (t) => {
    const attack = '<img src=x onerror="window.hacked=1">';
    const api = answers({
      campaign: { outroText: attack, watermarkText: attack },
      reaction: { reaction: attack, alternatives: [`${attack}2`], suggestedDoodle: 'sun' },
    });
    const page = await openPage(t, { api });
    await pick(page, photo);
    await page.waitForSelector('#note small');
    assert.equal(await page.locator('#note .line').textContent(), attack);
    await page.click('#note');
    assert.equal(await count(page, '#note img'), 0);
    await join(page);
    await page.waitForFunction(() => document.querySelector('.outro'), null, { timeout: 8000 });
    assert.equal(await count(page, '#stage img'), 0);
    assert.equal(await text(page, '.outro .hand'), attack);
    assert.equal(await page.evaluate(() => window.hacked), undefined);
  });

  test('gives a cancelled video back', async (t) => {
    const page = await openPage(t);
    await pick(page, fixture('clip.mp4'));
    assert.equal(await liveUrls(page), 1);
    await page.click('#print [data-close]');
    await page.waitForFunction(() => !document.querySelector('.sheet.on'));
    assert.equal(await liveUrls(page), 0);
    assert.equal(await count(page, '#print-picture video'), 0);
  });

  test('gives the old video back when another one replaces it', async (t) => {
    const page = await openPage(t);
    for (let i = 0; i < 3; i++) {
      await pick(page, fixture('clip.mp4'));
      await join(page);
      assert.equal(await liveUrls(page), 1);
    }
    await pick(page, photo);
    await join(page);
    assert.equal(await liveUrls(page), 0);
  });

  test('gives an unreadable video back', async (t) => {
    const page = await openPage(t);
    await page.setInputFiles('#album', { name: 'bad.mp4', mimeType: 'video/mp4', buffer: Buffer.from('nope') });
    await page.waitForSelector('#toast.on');
    assert.equal(await liveUrls(page), 0);
  });

  test('keeps only the last of two quick picks', async (t) => {
    const page = await openPage(t);
    await page.setInputFiles('#album', fixture('clip.mp4'));
    await page.setInputFiles('#album', photo);
    await page.waitForSelector('#print.on');
    await page.waitForTimeout(1500);
    assert.equal(await count(page, '#print-picture img'), 1);
    assert.equal(await liveUrls(page), 0);
  });

  test('waits for a slow model answer', async (t) => {
    const slow = answers({ reaction: AI });
    const api = async (route) => {
      if (route.request().url().includes('light-reaction')) await new Promise((resolve) => setTimeout(resolve, 5000));
      await slow(route).catch(() => {});
    };
    const page = await openPage(t, { api });
    await pick(page, photo);
    await page.waitForSelector('#note small', { timeout: 7000 });
    assert.equal(await text(page, '#note .line'), AI.reaction);
  });

  for (const [maxMembers, cells] of [[0, 6], [-1, 2], [99, 6], ['x', 6]]) {
    test(`draws ${cells} cells when the server says maxMembers ${maxMembers}`, async (t) => {
      const page = await openPage(t, { api: answers({ entitlement: { maxMembers } }) });
      await page.waitForTimeout(500);
      assert.equal(await count(page, '#strip button'), cells);
    });
  }

  test('asks for remote pictures with CORS so the poster can be exported', async (t) => {
    const page = await openPage(t);
    await page.route('https://media.example/**', (route) =>
      route.fulfill({ path: photo, contentType: 'image/jpeg', headers: { 'access-control-allow-origin': '*' } })
    );
    const exported = await page.evaluate(async () => {
      const canvas = document.createElement('canvas');
      canvas.getContext('2d').drawImage(await window.OneDay.media.loadImage('https://media.example/a.jpg'), 0, 0);
      return canvas.toDataURL('image/jpeg').slice(0, 15);
    });
    assert.equal(exported, 'data:image/jpeg');
  });

  for (const [works, message] of [[true, /已复制/], [false, /没复制上/]]) {
    test(`reports the old copy command honestly when it ${works ? 'works' : 'fails'}`, async (t) => {
      const page = await openPage(t);
      await page.evaluate((result) => {
        Object.defineProperty(navigator, 'clipboard', { value: undefined });
        document.execCommand = () => {
          const input = document.activeElement;
          window.copied = [input.readOnly, input.value.slice(input.selectionStart, input.selectionEnd)];
          return result;
        };
      }, works);
      await page.click('[data-sample]');
      await join(page);
      await page.click('#invite');
      await page.waitForFunction(() => window.copied && document.querySelector('#toast.on'));
      const [readOnly, selected] = await page.evaluate(() => window.copied);
      assert.equal(readOnly, true);
      assert.match(selected, /room=1228/);
      assert.match(await text(page, '#toast'), message);
    });
  }
});

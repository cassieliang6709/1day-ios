import assert from 'node:assert/strict';
import { after, before, describe, test } from 'node:test';
import { answers, fontsOf, openPage, photo, start, stop } from './support.mjs';

const AI_LINE = '灯牌把雨夜照暖了';
const TWELVE = '灯牌把雨夜照暖了留给明年';
const TWELVE_WITH_COMMA = '灯牌把雨夜照暖，了留给明年';
const TOO_LONG = '灯牌把整条湿漉漉的街都照暖了我们慢慢走回家';
const ENDLESS = TOO_LONG.repeat(4);
const PHONES = [{ width: 320, height: 568 }, { width: 375, height: 812 }];
const FULL_FONT = '**/assets/print-kai.woff2';

async function openLine(t, reaction, { size, font } = {}) {
  const page = await openPage(t, { ...size, api: answers({ reaction: { reaction } }) });
  if (font) await page.route(FULL_FONT, font);
  await page.setInputFiles('#album', photo);
  await page.waitForSelector('#note small', { timeout: 10000 });
  return page;
}

const noteBox = (page) =>
  page.evaluate(() => {
    const box = (el) => el.getBoundingClientRect();
    const range = document.createRange();
    range.selectNodeContents(document.querySelector('#note .line'));
    const [note, line, label] = [box(document.querySelector('#note')), box(range), box(document.querySelector('#note small'))];
    const size = Math.min(...[...document.querySelectorAll('#note .line, #note .line *')].map((el) => parseFloat(getComputedStyle(el).fontSize)));
    return {
      size,
      inside: line.left >= note.left && line.right <= label.left && label.right <= note.right && line.top >= note.top && line.bottom <= note.bottom,
      textClipped: [...document.querySelectorAll('#note .line *')].some((el) => el.scrollWidth > el.clientWidth),
    };
  });

// Records what the poster writes, because a canvas cannot be asked about its text afterwards.
async function posterText(page) {
  await page.evaluate(() => {
    window.written = [];
    const { fillText } = CanvasRenderingContext2D.prototype;
    CanvasRenderingContext2D.prototype.fillText = function (value, x, y, ...rest) {
      window.written.push({ value, x, y, font: this.font, right: x + this.measureText(value).width });
      return fillText.call(this, value, x, y, ...rest);
    };
  });
  await page.click('#commit');
  await page.waitForSelector('.joined');
  await page.waitForFunction(() => !document.querySelector('.sheet.on'));
  await page.click('#make-poster');
  await page.waitForSelector('#poster.on', { timeout: 10000 });
  const written = await page.evaluate(() => window.written);
  return written.filter(({ x, y }) => x === 206 && y > 1560);
}

async function shot(page, name, selector) {
  if (!process.env.SHOTS) return;
  await page.waitForTimeout(500);
  await page.locator(selector).screenshot({ path: `${process.env.SHOTS}/${name}.png` });
}

describe('H5 note line', { concurrency: 4 }, () => {
  before(start);
  after(stop);

  test('writes a local line in Print Kai without loading the full font', async (t) => {
    const page = await openPage(t);
    const loaded = [];
    page.on('request', (request) => loaded.push(request.url()));
    await page.click('[data-sample]');
    for (let i = 0; i < 3; i++) {
      assert.deepEqual(await fontsOf(page, '#note .line'), ['OneDay Print Kai']);
      await page.click('#note');
    }
    assert.equal(loaded.some((url) => url.endsWith('/print-kai.woff2')), false);
  });

  test('has every local line in the small font', async (t) => {
    const page = await openPage(t);
    const text = await page.evaluate(() => Object.values(window.OneDay.data.LINES).flat().map((line) => line.text).join(''));
    await page.evaluate(async (value) => {
      const probe = document.createElement('p');
      probe.id = 'probe';
      probe.textContent = value;
      probe.style.fontFamily = window.OneDay.pen.family(value);
      document.body.append(probe);
      await window.OneDay.pen.load(value);
    }, text);
    assert.deepEqual(await fontsOf(page, '#probe'), ['OneDay Print Kai']);
  });

  test('writes a model line in Print Kai on the note and the poster', async (t) => {
    const page = await openLine(t, AI_LINE);
    assert.deepEqual(await fontsOf(page, '#note .line'), ['OneDay Print Kai']);
    await shot(page, 'line-ai-note', '.print');
    const rows = await posterText(page);
    assert.equal(rows.map(({ value }) => value).join(''), AI_LINE);
    for (const { font } of rows) assert.match(font, /OneDay Print Kai/);
    await shot(page, 'line-ai-poster', '#poster-image');
  });

  const broken = [
    ['cannot be loaded', (route) => route.abort(), AI_LINE],
    ['hangs', () => {}, AI_LINE],
    ['lacks a character', undefined, '灯牌把雨夜照煖了'],
  ];
  for (const [name, font, line] of broken) {
    test(`writes the whole line in one system font when Print Kai ${name}`, async (t) => {
      const page = await openLine(t, line, { font });
      const fonts = await fontsOf(page, '#note .line');
      assert.equal(fonts.length, 1, fonts.join());
      assert.doesNotMatch(fonts[0], /Print Kai|Xiaolai/);
      const rows = await posterText(page);
      assert.equal(rows.map(({ value }) => value).join(''), line);
      for (const row of rows) assert.doesNotMatch(row.font, /Print Kai|Xiaolai/);
    });
  }

  for (const size of PHONES) {
    for (const [name, line] of Object.entries({ AI_LINE, TWELVE, TWELVE_WITH_COMMA, TOO_LONG, ENDLESS })) {
      test(`keeps ${name} inside the note at ${size.width}px`, async (t) => {
        const page = await openLine(t, line, { size });
        const box = await noteBox(page);
        assert.equal(box.inside, true);
        assert.equal(box.textClipped, false);
        assert.ok(box.size >= 13, `${box.size}px is too small to read`);
        await shot(page, `line-${name}-${size.width}`, '.print');
      });
    }
  }

  for (const [name, line] of Object.entries({ TWELVE, TWELVE_WITH_COMMA, TOO_LONG, ENDLESS })) {
    test(`keeps ${name} inside the poster`, async (t) => {
      const page = await openLine(t, line);
      const rows = await posterText(page);
      assert.equal(rows.length, name.startsWith('TWELVE') ? 1 : 2);
      const written = rows.map(({ value }) => value).join('');
      assert.ok(line.startsWith(written.replace(/…$/, '')), written);
      for (const { value, right, y } of rows) {
        assert.ok(right <= 972, `${value} ends at ${right}`);
        assert.ok(y < 1740, `${value} runs into the date`);
      }
      await shot(page, `line-${name}-poster`, '#poster-image');
    });
  }

  test('fits the line again when the window gets narrower', async (t) => {
    const page = await openLine(t, TWELVE_WITH_COMMA, { size: { width: 430, height: 800 } });
    await page.setViewportSize({ width: 320, height: 568 });
    await page.waitForTimeout(100);
    const box = await noteBox(page);
    assert.equal(box.inside, true);
    assert.equal(box.textClipped, false);
  });
});

(function (app) {
  const LINES_FONT = '"OneDay Print Kai Lines"';
  const FULL_FONT = '"OneDay Print Kai"';
  const SYSTEM = '-apple-system, "PingFang SC", "Helvetica Neue", sans-serif';
  const LOAD_TIMEOUT_MS = 4000;
  const LIMIT = 12;
  const PAUSE = /[，、。！？；：\s]/;

  const localChars = new Set(
    [...Object.values(app.data.LINES).flat(), ...app.data.FRIENDS.map((friend) => friend.line)]
      .flatMap((line) => [...line.text])
  );

  // The full font holds exactly the GB2312 characters, so decoding that table saves shipping a list.
  function gb2312() {
    const bytes = [];
    for (let high = 0xb0; high <= 0xf7; high++) {
      for (let low = 0xa1; low <= 0xfe; low++) bytes.push(high, low);
    }
    return new Set(new TextDecoder('gbk').decode(new Uint8Array(bytes)));
  }
  let fullChars;
  const inFullFont = (char) => {
    fullChars ??= gb2312();
    return /[ -~，。、！？：；「」（）…—“”‘’·]/.test(char) || fullChars.has(char);
  };

  function printFont(text) {
    const chars = [...text];
    if (chars.every((char) => localChars.has(char))) return LINES_FONT;
    return chars.every(inFullFont) ? FULL_FONT : '';
  }

  // Browsers replace missing characters one by one, which mixes two hands in a sentence.
  // Naming Print Kai only when it can write every character keeps the sentence in one font.
  function family(text) {
    const font = printFont(text);
    const ready = font === LINES_FONT || (font && document.fonts.check(`16px ${font}`, text));
    return ready ? `${font}, ${SYSTEM}` : SYSTEM;
  }

  // Never rejects: a font that fails or hangs must not cost the visitor the note or the poster.
  async function loadFont(font, text) {
    let timer;
    const timeout = new Promise((resolve, reject) => {
      timer = setTimeout(() => reject(new Error('timed out')), LOAD_TIMEOUT_MS);
    });
    try {
      await Promise.race([document.fonts.load(`16px ${font}`, text), timeout]);
    } catch (error) {
      console.info('[1Day] font not ready:', error.message);
    } finally {
      clearTimeout(timer);
    }
  }

  async function load(text) {
    const font = printFont(text);
    if (font) await loadFont(font, text);
  }

  const ems = (chars) => chars.reduce((sum, char) => sum + (char > '\u2000' ? 1 : 0.62), 0);

  function breakAt(chars) {
    const middle = Math.ceil(chars.length / 2);
    const third = chars.length / 3;
    const pauses = chars.map((char, i) => (PAUSE.test(char) ? i + 1 : 0)).filter((at) => at >= third && at <= third * 2);
    if (!pauses.length) return middle;
    return pauses.reduce((best, at) => (Math.abs(at - middle) < Math.abs(best - middle) ? at : best));
  }

  function cut(chars, room) {
    if (ems(chars) <= room) return chars;
    const kept = [...chars];
    while (ems(kept) > room - 1) kept.pop();
    return [...kept, '…'];
  }

  function twoRows(chars, room) {
    const at = breakAt(chars);
    const halves = [chars.slice(0, at), chars.slice(at)];
    if (halves.every((half) => ems(half) <= room)) return halves;
    const first = [...chars];
    while (ems(first) > room) first.pop();
    return [first, cut(chars.slice(first.length), room)];
  }

  // One row while it stays close to full size, two rows after that, and '…' once two rows would be unreadable.
  // wechat-miniprogram/utils/pen.js holds the same rules.
  function fit(text, { width, size }) {
    const chars = [...text];
    const oneRow = width / ems(chars);
    if (chars.filter((char) => char !== '，').length <= LIMIT && oneRow >= size * 0.8) {
      return { rows: [text], size: Math.min(size, oneRow) };
    }
    const rows = twoRows(chars, width / (size * 0.6));
    return { rows: rows.map((row) => row.join('')), size: Math.min(size * 0.9, width / Math.max(...rows.map(ems))) };
  }

  app.pen = { family, load, loadFont, fit };
})(window.OneDay);

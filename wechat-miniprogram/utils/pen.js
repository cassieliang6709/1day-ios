const { LINES } = require('./room');

const SIZE_RPX = 46;
// What pages/capture/capture.wxss leaves for the line: the note minus its icon, and minus the "AI 生成" label.
const WIDTH_RPX = 534;
const WIDTH_BESIDE_LABEL_RPX = 440;
const LIMIT = 12;
const PAUSE = /[，、。！？；：\s]/;

// The packaged Print Kai only holds the lines in room.js; the full font would not fit the 2 MB package.
const packagedChars = new Set(
  Object.values(LINES)
    .flat()
    .flatMap((line) => Array.from(line.text))
);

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
// web-ny2026-h5/js/pen.js holds the same rules.
function fit(text, { width, size }) {
  const chars = Array.from(text);
  const oneRow = width / ems(chars);
  if (chars.filter((char) => char !== '，').length <= LIMIT && oneRow >= size * 0.8) {
    return { rows: [text], size: Math.min(size, oneRow) };
  }
  const rows = twoRows(chars, width / (size * 0.6));
  return { rows: rows.map((row) => row.join('')), size: Math.min(size * 0.9, width / Math.max(...rows.map(ems))) };
}

// A missing character would fall back on its own and mix two fonts in one sentence, so it is all or nothing.
const inPrintKai = (text) => Array.from(text).every((char) => packagedChars.has(char));

function write(line, fromAI) {
  const width = fromAI ? WIDTH_BESIDE_LABEL_RPX : WIDTH_RPX;
  return Object.assign({ printKai: inPrintKai(line.text) }, line, fit(line.text, { width, size: SIZE_RPX }));
}

module.exports = { write };

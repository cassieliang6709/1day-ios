import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';

// The format rules and banned words of the approved print-line prompt
// (https://oneday-design-review.pages.dev/prompt-lab), applied to the lines shown without a model.
const BANNED = (
  '你 您 咱们 还在扛 扛 再忙也 辛苦 续命 稳了 翻篇 休战 认输 收工 打工人 好好吃饭 早点睡 慢下来 慢半拍 喘口气 ' +
  '放松 加油 愿 记得 别忘 治愈 松弛 烟火气 温柔 美好 值得 刚好 时光 岁月 微光 仪式感 小确幸 生活 热饭 终于 总算 ' +
  '今天也 这一刻 接住 陪'
).split(' ');
const BANNED_MARKS = /[！!？?…—～~“”"'‘’。.]/u;
const ONCE_PER_SET = ['拍', '懒得'];

function loadData() {
  const window = { OneDay: {} };
  vm.runInNewContext(readFileSync(new URL('../js/room-data.js', import.meta.url), 'utf8'), {
    window,
  });
  return window.OneDay.data;
}

const { LINES, FRIENDS } = loadData();

function assertLineRules(text) {
  const length = [...text.replace('，', '')].length;
  assert.ok(length >= 4 && length <= 12, `${text} has ${length} characters`);
  assert.ok(text.split('，').length <= 2, `${text} has more than one comma`);
  assert.doesNotMatch(text, BANNED_MARKS, text);
  assert.doesNotMatch(text, /\p{Extended_Pictographic}/u, text);
  const hit = BANNED.find((word) => text.includes(word));
  assert.equal(hit, undefined, `${text} uses ${hit}`);
  const [before, after] = text.split('，');
  if (after !== undefined)
    assert.notEqual([...before].length, [...after].length, `${text} is symmetric`);
}

test('friend lines follow the print-line prompt', () => {
  for (const { line } of FRIENDS) assertLineRules(line.text);
});

for (const [mood, lines] of Object.entries(LINES)) {
  test(`${mood} lines follow the print-line prompt`, () => {
    assert.equal(lines.length, 3);
    for (const { text } of lines) assertLineRules(text);
    const openings = lines.map(({ text }) => text.slice(0, 2));
    assert.equal(new Set(openings).size, openings.length, `${mood} repeats an opening`);
    for (const word of ONCE_PER_SET) {
      const uses = lines.filter(({ text }) => text.includes(word)).length;
      assert.ok(uses <= 1, `${mood} uses ${word} in ${uses} lines`);
    }
  });
}

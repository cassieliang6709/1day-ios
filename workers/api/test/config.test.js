import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { pushTemplate, serveAsset, serveConfig, validateConfig } from '../src/config.js';

const load = (name) => JSON.parse(readFileSync(new URL(`../config/${name}`, import.meta.url), 'utf8'));

test('the config that ships passes validation', () => {
  assert.deepEqual(validateConfig(load('remote-config.json')), []);
});

test('the example config, which uses every field, passes validation', () => {
  assert.deepEqual(validateConfig(load('remote-config.example.json')), []);
});

test('copy that is missing one language is rejected', () => {
  const config = load('remote-config.json');
  config.copy = { startTodayCTA: { zh: '今天拍点什么' } };
  assert.deepEqual(validateConfig(config), ['copy.startTodayCTA: missing en']);
});

test('copy keys outside the allowlist are rejected', () => {
  const config = load('remote-config.json');
  config.copy = { deleteChallenge: { zh: '删', en: 'Delete' } };
  assert.deepEqual(validateConfig(config), ['copy.deleteChallenge: not on the allowlist']);
});

test('a push template that reads a value the kind never sends is rejected', () => {
  const config = load('remote-config.json');
  config.push = { zh: { anonymous: { clip: '%1$@ 刚拍了一段' } } };
  assert.deepEqual(validateConfig(config), ['push.zh.anonymous.clip: uses more %@ than the 0 values it gets']);
});

test('an unknown feature switch is rejected so a typo cannot silently do nothing', () => {
  const config = load('remote-config.json');
  config.features = { clipPicks: { enabled: false } };
  assert.deepEqual(validateConfig(config), ['features.clipPicks: unknown feature']);
});

const zhNamed = {
  clip: { format: '%1$@ 刚拍了一段', args: ['authorName'] },
  poke: { format: '%1$@ 拍了拍你', args: ['authorName'] },
};
const enAnonymous = {
  clip: { format: 'Someone just filmed a clip', args: [] },
  poke: { format: 'Someone poked you', args: [] },
};
const push = {
  push: {
    zh: { named: { poke: '%1$@ 拍了拍你，今天拍了吗' } },
    en: { anonymous: { poke: 'Someone poked you, film something?' } },
  },
};

test('push templates follow the language and naming the device registered with', () => {
  assert.deepEqual(pushTemplate(push, zhNamed, 'poke'), { format: '%1$@ 拍了拍你，今天拍了吗', args: ['authorName'] });
  assert.deepEqual(pushTemplate(push, enAnonymous, 'poke'), { format: 'Someone poked you, film something?', args: [] });
});

test('without a template for that kind the device keeps its own copy', () => {
  assert.equal(pushTemplate(push, zhNamed, 'clip'), null);
  assert.equal(pushTemplate(push, enAnonymous, 'comment'), null);
});

test('a device that registered with hidden names never gets a named template', () => {
  const config = { push: { en: { named: { poke: '%1$@ poked you' } } } };
  assert.equal(pushTemplate(config, enAnonymous, 'poke'), null);
});

test('config answers 304 when the app already has this version', async () => {
  const first = await serveConfig(new Request('https://x/config'));
  assert.equal(first.status, 200);
  const tag = first.headers.get('etag');
  const again = await serveConfig(new Request('https://x/config', { headers: { 'if-none-match': tag } }));
  assert.equal(again.status, 304);
});

test('assets only read under public/ and refuse path tricks', async () => {
  const asked = [];
  const env = {
    MEDIA: {
      async get(key) {
        asked.push(key);
        return { body: 'x', httpEtag: '"e"', httpMetadata: {} };
      },
    },
  };
  const ok = await serveAsset(new Request('https://x/assets/music/snow.m4a'), env, ['assets', 'music', 'snow.m4a']);
  assert.equal(ok.status, 200);
  assert.equal(ok.headers.get('content-type'), 'audio/mp4');
  for (const bad of [['assets'], ['assets', '..', 'secret'], ['assets', 'music', 'a..b.m4a'], ['assets', 'Music', 'x']]) {
    const response = await serveAsset(new Request('https://x/assets'), env, bad);
    assert.equal(response.status, 404, bad.join('/'));
  }
  assert.deepEqual(asked, ['public/music/snow.m4a']);
});

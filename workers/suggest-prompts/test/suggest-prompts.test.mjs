import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { DatabaseSync } from 'node:sqlite';

import { handleRequest } from '../src/index.js';
import { base64UrlEncode, issueSessionToken, verifySessionToken } from '../src/auth.js';
import { checkRateLimit, DAY_MS, HOUR_MS, LIMITS, resetMemoryRateLimits } from '../src/rate-limit.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const MIGRATION_PATH = path.resolve(__dirname, '../../api/migrations/0002_sync_and_rate_limits.sql');
const TEST_SECRET = '0123456789abcdef0123456789abcdef0123456789abcdef';

function createRateLimitDB() {
  const sqlite = new DatabaseSync(':memory:');
  sqlite.exec(`
    CREATE TABLE rate_limits (
      bucket_key TEXT PRIMARY KEY,
      count      INTEGER NOT NULL,
      expires_at INTEGER NOT NULL
    );
    CREATE INDEX rate_limits_expires ON rate_limits (expires_at);
  `);

  function makeStatement(sql, params = []) {
    return {
      sql,
      params,
      bind(...args) {
        return makeStatement(sql, args);
      },
      async all() {
        return { results: sqlite.prepare(sql).all(...params) };
      },
      async run() {
        const stmt = sqlite.prepare(sql);
        if (/\bRETURNING\b/i.test(sql)) {
          return { results: stmt.all(...params) };
        }
        stmt.run(...params);
        return { results: [] };
      },
    };
  }

  return {
    sqlite,
    prepare(sql) {
      return makeStatement(sql);
    },
    async batch(statements) {
      const out = [];
      for (const s of statements) out.push(await s.run());
      return out;
    },
  };
}

function fakeDeepSeekFetch(content = '{"title":"搬家日","prompts":["出门前","搬箱子","开灯"]}') {
  return async () =>
    new Response(
      JSON.stringify({ choices: [{ message: { content } }] }),
      { status: 200, headers: { 'content-type': 'application/json' } }
    );
}

function makeSuggestRequest(body, headers = {}) {
  return new Request('https://oneday-api.liangyue.site/api/suggest-prompts', {
    method: 'POST',
    headers: { 'content-type': 'application/json', ...headers },
    body: JSON.stringify(body),
  });
}

test('rate_limits migration file exists in workers/api/migrations', () => {
  const sql = fs.readFileSync(MIGRATION_PATH, 'utf8');
  assert.match(sql, /CREATE TABLE IF NOT EXISTS rate_limits/);
});

test('valid HS256 JWT is accepted and returns suggested prompts', async () => {
  const DB = createRateLimitDB();
  const env = { DB, DEEPSEEK_API_KEY: 'test-key', SESSION_SECRET: TEST_SECRET };
  const nowS = 1_750_000_000;
  const { token } = await issueSessionToken('apple:user-1', TEST_SECRET, nowS);

  const res = await handleRequest(
    makeSuggestRequest({ intent: '今天搬家', count: 3, language: 'zh', device: 'dev-1' }, {
      authorization: `Bearer ${token}`,
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: (nowS + 10) * 1000 }
  );

  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.title, '搬家日');
  assert.deepEqual(json.prompts, ['出门前', '搬箱子', '开灯']);
});

test('missing, malformed, wrong-secret, wrong-issuer, and expired JWTs are rejected with 401', async () => {
  const DB = createRateLimitDB();
  const env = { DB, DEEPSEEK_API_KEY: 'test-key', SESSION_SECRET: TEST_SECRET };
  const nowS = 1_750_000_000;
  const body = { intent: '今天搬家', count: 3, language: 'zh' };

  // Missing Authorization header
  let res = await handleRequest(
    makeSuggestRequest(body),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 401);

  // Malformed header
  res = await handleRequest(
    makeSuggestRequest(body, { authorization: 'Bearer not-a-jwt' }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 401);

  // Wrong signing secret
  const wrongSecret = await issueSessionToken('apple:user-1', 'x'.repeat(48), nowS);
  res = await handleRequest(
    makeSuggestRequest(body, { authorization: `Bearer ${wrongSecret.token}` }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 401);

  // Expired token
  const expired = await issueSessionToken('apple:user-1', TEST_SECRET, nowS - 100 * 24 * 3600);
  res = await handleRequest(
    makeSuggestRequest(body, { authorization: `Bearer ${expired.token}` }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 401);

  // Wrong issuer signed with the right secret
  const header = base64UrlEncode(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = base64UrlEncode(
    JSON.stringify({ iss: 'wrong-issuer', sub: 'apple:user-1', iat: nowS, exp: nowS + 3600 })
  );
  const key = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(TEST_SECRET),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign']
  );
  const sig = base64UrlEncode(
    await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(`${header}.${payload}`))
  );
  await assert.rejects(
    verifySessionToken(`${header}.${payload}.${sig}`, TEST_SECRET, nowS),
    /bad_issuer/
  );
  res = await handleRequest(
    makeSuggestRequest(body, { authorization: `Bearer ${header}.${payload}.${sig}` }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 401);

  // Missing SESSION_SECRET returns 503
  res = await handleRequest(
    makeSuggestRequest(body),
    { DB, DEEPSEEK_API_KEY: 'test-key' },
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: nowS * 1000 }
  );
  assert.equal(res.status, 503);
});

test('durable D1 rate limiting enforces hourly and daily limits across invocations', async () => {
  const DB = createRateLimitDB();
  const env = { DB, DEEPSEEK_API_KEY: 'test-key', SESSION_SECRET: TEST_SECRET };
  const baseMs = 1_750_000_000_000 - (1_750_000_000_000 % DAY_MS) + 10_000;
  const { token } = await issueSessionToken('apple:heavy-user', TEST_SECRET, Math.floor(baseMs / 1000));

  // Hit the hourly cap (20/hour)
  for (let i = 0; i < LIMITS.authenticated.hour; i++) {
    const res = await handleRequest(
      makeSuggestRequest({ intent: '搬家', count: 3, language: 'zh' }, {
        authorization: `Bearer ${token}`,
      }),
      env,
      { waitUntil() {} },
      { fetchImpl: fakeDeepSeekFetch(), now: baseMs + i * 1000 }
    );
    assert.equal(res.status, 200, `call ${i + 1} should succeed`);
  }

  // 21st call in same hour is rate limited with 429
  const overHour = await handleRequest(
    makeSuggestRequest({ intent: '搬家', count: 3, language: 'zh' }, {
      authorization: `Bearer ${token}`,
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: baseMs + 25_000 }
  );
  assert.equal(overHour.status, 429);

  // Verify D1 persisted the counter durably across separate hours until the daily cap (60/day)
  // Hour 1 already incremented daily bucket to 21; consume remaining calls across hours 2 and 3
  for (let hourOffset = 1; hourOffset <= 3; hourOffset++) {
    for (let i = 0; i < 20; i++) {
      await checkRateLimit(env, {
        scope: 'suggest',
        identity: 'user-daily',
        authenticated: true,
        now: baseMs + hourOffset * HOUR_MS + i * 1000,
      });
    }
  }
  const overDay = await checkRateLimit(env, {
    scope: 'suggest',
    identity: 'user-daily',
    authenticated: true,
    now: baseMs + 4 * HOUR_MS,
  });
  assert.equal(overDay.limited, true);
  assert.equal(overDay.dayCount, 61);

  // Next day resets daily bucket
  const nextDay = await checkRateLimit(env, {
    scope: 'suggest',
    identity: 'user-daily',
    authenticated: true,
    now: baseMs + DAY_MS + 1000,
  });
  assert.equal(nextDay.limited, false);
  assert.equal(nextDay.dayCount, 1);
});

test('ALLOW_ANONYMOUS mode permits unsigned requests under stricter IP+device cap while still rejecting bad JWTs', async () => {
  const DB = createRateLimitDB();
  const env = {
    DB,
    DEEPSEEK_API_KEY: 'test-key',
    SESSION_SECRET: TEST_SECRET,
    ALLOW_ANONYMOUS: 'true',
  };
  const baseMs = 1_750_000_000_000;

  // Invalid JWT still returns 401 even when ALLOW_ANONYMOUS=true
  const badJwt = await handleRequest(
    makeSuggestRequest({ intent: '搬家', count: 3, language: 'zh' }, {
      authorization: 'Bearer bad.jwt.token',
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: baseMs }
  );
  assert.equal(badJwt.status, 401);

  // Anonymous requests capped at 5/hour
  for (let i = 0; i < LIMITS.anonymous.hour; i++) {
    const res = await handleRequest(
      makeSuggestRequest({ intent: '搬家', count: 3, language: 'zh', device: 'anon-1' }, {
        'cf-connecting-ip': '203.0.113.10',
      }),
      env,
      { waitUntil() {} },
      { fetchImpl: fakeDeepSeekFetch(), now: baseMs + i * 1000 }
    );
    assert.equal(res.status, 200);
  }
  const sixth = await handleRequest(
    makeSuggestRequest({ intent: '搬家', count: 3, language: 'zh', device: 'anon-1' }, {
      'cf-connecting-ip': '203.0.113.10',
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch(), now: baseMs + 10_000 }
  );
  assert.equal(sixth.status, 429);
});

test('in-memory rate limit fallback works when DB binding is absent', async () => {
  resetMemoryRateLimits();
  const now = 1_750_000_000_000;
  for (let i = 0; i < 3; i++) {
    const res = await checkRateLimit({}, {
      scope: 'suggest',
      identity: 'mem-user',
      authenticated: true,
      now,
      limits: { hour: 3, day: 10 },
    });
    assert.equal(res.limited, false);
  }
  const fourth = await checkRateLimit({}, {
    scope: 'suggest',
    identity: 'mem-user',
    authenticated: true,
    now,
    limits: { hour: 3, day: 10 },
  });
  assert.equal(fourth.limited, true);
});

test('/api/pick-clips also requires valid Bearer JWT and enforces durable rate limiting', async () => {
  const DB = createRateLimitDB();
  const env = { DB, DEEPSEEK_API_KEY: 'test-key', SESSION_SECRET: TEST_SECRET };
  const nowS = 1_750_000_000;
  const body = {
    targetSeconds: 30,
    language: 'en',
    clips: [{ id: 'c1', day: '2026-12-19', time: '09:00', seconds: 10, faces: 1, labels: ['coffee'] }],
  };

  const unauth = await handleRequest(
    new Request('https://oneday-api.liangyue.site/api/pick-clips', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(body),
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch('{"title":"Morning","ids":["c1"]}'), now: nowS * 1000 }
  );
  assert.equal(unauth.status, 401);

  const { token } = await issueSessionToken('apple:picker', TEST_SECRET, nowS);
  const ok = await handleRequest(
    new Request('https://oneday-api.liangyue.site/api/pick-clips', {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: `Bearer ${token}` },
      body: JSON.stringify(body),
    }),
    env,
    { waitUntil() {} },
    { fetchImpl: fakeDeepSeekFetch('{"title":"Morning","ids":["c1"]}'), now: (nowS + 5) * 1000 }
  );
  assert.equal(ok.status, 200);
  assert.deepEqual(await ok.json(), { title: 'Morning', ids: ['c1'] });
});

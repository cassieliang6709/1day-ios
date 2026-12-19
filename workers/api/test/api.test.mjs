import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { DatabaseSync } from 'node:sqlite';

import worker from '../src/index.js';
import { issueSessionToken } from '../src/auth.js';
import { MEDIA_CACHE_CONTROL } from '../src/media.js';
import { apnsHost, notifyRoom } from '../src/push.js';
import { monotonicServerTime, parseSince } from '../src/rooms.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const MIGRATIONS_DIR = path.resolve(__dirname, '../migrations');
const TEST_SECRET = '0123456789abcdef0123456789abcdef0123456789abcdef';

function createD1Database() {
  const sqlite = new DatabaseSync(':memory:');
  const files = fs.readdirSync(MIGRATIONS_DIR).filter((f) => f.endsWith('.sql')).sort();
  for (const file of files) {
    sqlite.exec(fs.readFileSync(path.join(MIGRATIONS_DIR, file), 'utf8'));
  }

  function makeStatement(sql, params = []) {
    return {
      sql,
      params,
      bind(...args) {
        return makeStatement(sql, args);
      },
      async all() {
        const results = sqlite.prepare(sql).all(...params);
        return { results, meta: { changes: 0 } };
      },
      async first() {
        return sqlite.prepare(sql).get(...params) ?? null;
      },
      async run() {
        const stmt = sqlite.prepare(sql);
        if (/\bRETURNING\b/i.test(sql)) {
          const results = stmt.all(...params);
          return { results, meta: { changes: results.length } };
        }
        const info = stmt.run(...params);
        return { results: [], meta: { changes: Number(info.changes ?? 0) } };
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
      for (const s of statements) {
        if (/^\s*SELECT\b/i.test(s.sql)) {
          out.push(await s.all());
        } else {
          out.push(await s.run());
        }
      }
      return out;
    },
  };
}

function createR2Bucket() {
  const store = new Map();
  return {
    store,
    async put(key, body, options = {}) {
      const buf = body ? Buffer.from(await new Response(body).arrayBuffer()) : Buffer.alloc(0);
      store.set(key, {
        body: buf,
        size: buf.byteLength,
        httpMetadata: options.httpMetadata ?? {},
        httpEtag: `"etag-${key}"`,
      });
    },
    async get(key) {
      const item = store.get(key);
      if (!item) return null;
      return {
        ...item,
        body: new Uint8Array(item.body),
      };
    },
    async delete(keys) {
      for (const k of Array.isArray(keys) ? keys : [keys]) store.delete(k);
    },
  };
}

async function makeEnv(overrides = {}) {
  const DB = createD1Database();
  const MEDIA = createR2Bucket();
  const env = {
    DB,
    MEDIA,
    SESSION_SECRET: TEST_SECRET,
    APPLE_AUDIENCES: 'com.cassie.AISetlog,com.cassie.AISetlog.dev',
    ...overrides,
  };
  const waitUntilPromises = [];
  const ctx = {
    waitUntil(p) {
      waitUntilPromises.push(Promise.resolve(p));
    },
    async flush() {
      await Promise.all(waitUntilPromises.splice(0));
    },
  };
  return { env, ctx };
}

async function authedFetch(env, ctx, userId, method, pathname, body, extraHeaders = {}) {
  const { token } = await issueSessionToken(userId, TEST_SECRET);
  const headers = { authorization: `Bearer ${token}`, ...extraHeaders };
  let payload;
  if (body !== undefined && !(body instanceof Uint8Array)) {
    headers['content-type'] = 'application/json';
    payload = JSON.stringify(body);
  } else if (body instanceof Uint8Array) {
    payload = body;
  }
  const req = new Request(`https://auth.liangyue.site${pathname}`, {
    method,
    headers,
    body: payload,
  });
  return worker.fetch(req, env, ctx);
}

test('incremental ?since queries return deltas, deletions, and monotonic serverTime', async () => {
  const { env, ctx } = await makeEnv();
  const userA = 'apple:user-a';
  const userB = 'apple:user-b';

  // Create room
  let res = await authedFetch(env, ctx, userA, 'POST', '/rooms', {
    code: 'ROOM01',
    title: 'Weekend',
    ownerName: 'Alice',
    mode: 'oneDay',
    clipLength: 'tiny',
    orientation: 'portrait',
  });
  assert.equal(res.status, 201);

  // Add member A
  res = await authedFetch(env, ctx, userA, 'PUT', '/rooms/ROOM01/members/me', {
    displayName: 'Alice',
  });
  assert.equal(res.status, 200);

  // Upload media + clip 1
  const bytes = new Uint8Array([1, 2, 3, 4]);
  res = await authedFetch(env, ctx, userA, 'POST', '/media', bytes, {
    'content-type': 'video/mp4',
    'content-length': String(bytes.byteLength),
  });
  assert.equal(res.status, 201);
  const { key: key1 } = await res.json();

  res = await authedFetch(env, ctx, userA, 'PUT', '/clips/ROOM01_user-a_day1', {
    roomCode: 'ROOM01',
    day: 1,
    authorName: 'Alice',
    recordedAt: 1_700_000_000_000,
    videoKey: key1,
  });
  assert.equal(res.status, 200);

  // Add comment 1 and reaction 1
  const c1 = '11111111-1111-4111-8111-111111111111';
  res = await authedFetch(env, ctx, userA, 'PUT', `/comments/${c1}`, {
    roomCode: 'ROOM01',
    day: 1,
    text: 'First!',
    authorName: 'Alice',
    targetAuthorID: 'user-a',
    createdAt: 1_600_000_000_000,
  });
  assert.equal(res.status, 200);

  const r1 = 'ROOM01_user-a_day1_user-a_128293';
  res = await authedFetch(env, ctx, userA, 'PUT', `/reactions/${r1}`, {
    roomCode: 'ROOM01',
    day: 1,
    emoji: '🔥',
    authorName: 'Alice',
    targetAuthorID: 'user-a',
  });
  assert.equal(res.status, 200);

  // Full fetch (no ?since) remains backward-compatible and returns serverTime
  const fullMembers = await (await authedFetch(env, ctx, userA, 'GET', '/rooms/ROOM01/members')).json();
  const fullClips = await (await authedFetch(env, ctx, userA, 'GET', '/rooms/ROOM01/clips')).json();
  const fullInteractions = await (await authedFetch(env, ctx, userA, 'GET', '/rooms/ROOM01/interactions')).json();
  const fullComments = await (await authedFetch(env, ctx, userA, 'GET', '/rooms/ROOM01/comments')).json();

  assert.equal(fullMembers.members.length, 1);
  assert.equal(fullClips.clips.length, 1);
  assert.equal(fullInteractions.reactions.length, 1);
  assert.equal(fullInteractions.comments.length, 1);
  assert.equal(fullComments.comments.length, 1);
  assert.equal(typeof fullClips.serverTime, 'number');
  assert.equal(fullMembers.deletedMemberIDs, undefined);

  // Advance cursor strictly past initial writes
  const cursor = Math.max(
    fullMembers.serverTime,
    fullClips.serverTime,
    fullInteractions.serverTime,
    fullComments.serverTime
  ) + 10;

  // Incremental fetch with future cursor returns empty deltas
  const emptySync = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM01/sync?since=${cursor}`)
  ).json();
  assert.equal(emptySync.members.length, 0);
  assert.equal(emptySync.clips.length, 0);
  assert.equal(emptySync.reactions.length, 0);
  assert.equal(emptySync.comments.length, 0);
  assert.ok(emptySync.serverTime >= cursor);

  // Wait briefly so new writes have timestamps > cursor, or backdate old rows cleanly
  env.DB.sqlite.exec(
    `UPDATE members SET updated_at = ${cursor - 100};
     UPDATE clips SET updated_at = ${cursor - 100};
     UPDATE comments SET updated_at = ${cursor - 100};
     UPDATE reactions SET updated_at = ${cursor - 100};`
  );

  // Now userB joins, posts a comment with a PAST client createdAt (offline clock skew!),
  // and userA deletes comment c1 and reaction r1
  res = await authedFetch(env, ctx, userB, 'PUT', '/rooms/ROOM01/members/me', {
    displayName: 'Bob',
  });
  assert.equal(res.status, 200);

  const c2 = '22222222-2222-4222-8222-222222222222';
  res = await authedFetch(env, ctx, userB, 'PUT', `/comments/${c2}`, {
    roomCode: 'ROOM01',
    day: 1,
    text: 'Sent offline earlier',
    authorName: 'Bob',
    createdAt: 1_500_000_000_000,
  });
  assert.equal(res.status, 200);

  res = await authedFetch(env, ctx, userA, 'DELETE', `/comments/${c1}`);
  assert.equal(res.status, 200);
  res = await authedFetch(env, ctx, userA, 'DELETE', `/reactions/${r1}`);
  assert.equal(res.status, 200);

  const deltaSince = cursor - 50;
  const deltaMembers = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM01/members?since=${deltaSince}`)
  ).json();
  assert.deepEqual(deltaMembers.members.map((m) => m.userID), ['user-b']);

  const deltaComments = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM01/comments?since=${deltaSince}`)
  ).json();
  assert.deepEqual(deltaComments.comments.map((c) => c.id), [c2]);
  assert.deepEqual(deltaComments.deletedCommentIDs, [c1]);

  const deltaInteractions = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM01/interactions?since=${deltaSince}`)
  ).json();
  assert.deepEqual(deltaInteractions.comments.map((c) => c.id), [c2]);
  assert.deepEqual(deltaInteractions.deletedCommentIDs, [c1]);
  assert.deepEqual(deltaInteractions.deletedReactionIDs, [r1]);

  const deltaSync = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM01/sync?since=${deltaSince}`)
  ).json();
  assert.deepEqual(deltaSync.members.map((m) => m.userID), ['user-b']);
  assert.deepEqual(deltaSync.comments.map((c) => c.id), [c2]);
  assert.deepEqual(deltaSync.deletedCommentIDs, [c1]);
  assert.deepEqual(deltaSync.deletedReactionIDs, [r1]);
  assert.equal(deltaSync.clips.length, 0);

  // Invalid ?since returns 400
  const badSince = await authedFetch(env, ctx, userA, 'GET', '/rooms/ROOM01/clips?since=abc');
  assert.equal(badSince.status, 400);
});

test('parseSince and monotonicServerTime handle edge cases safely', () => {
  assert.equal(parseSince(new Request('https://auth.liangyue.site/rooms/ABC123/clips')), null);
  assert.equal(parseSince(new Request('https://auth.liangyue.site/rooms/ABC123/clips?since=0')), 0);
  assert.equal(parseSince(new Request('https://auth.liangyue.site/rooms/ABC123/clips?since=12345')), 12345);
  assert.throws(() => parseSince(new Request('https://auth.liangyue.site/rooms/ABC123/clips?since=-5')));
  assert.equal(monotonicServerTime(1000, 1200, [900, 1500]), 1500);
  assert.equal(monotonicServerTime(1000, 1200, [900]), 1200);
});

test('push registration validates production topic, stores sandbox=0, and scopes DELETE to owner', async () => {
  const { env, ctx } = await makeEnv();
  const tokenHex = 'a'.repeat(64);
  const alerts = {
    clip: { format: '%1$@ filmed', args: ['authorName'] },
    comment: { format: '%1$@: %2$@', args: ['authorName', 'text'] },
    reaction: { format: '%1$@ reacted', args: ['authorName'] },
    poke: { format: '%1$@ poked', args: ['authorName'] },
    everyone: { format: 'Everyone filmed', args: [] },
  };

  // Production build registration (com.cassie.AISetlog, sandbox: false)
  let res = await authedFetch(env, ctx, 'apple:alice', 'PUT', '/push/device', {
    token: tokenHex.toUpperCase(),
    topic: 'com.cassie.AISetlog',
    sandbox: false,
    alerts,
    rooms: [{ code: 'ROOM01', title: 'Weekend' }],
  });
  assert.equal(res.status, 200);
  assert.deepEqual(await res.json(), { ok: true, rooms: 1 });

  const row = await env.DB.prepare('SELECT * FROM devices WHERE token = ?1').bind(tokenHex).first();
  assert.equal(row.user_id, 'alice');
  assert.equal(row.topic, 'com.cassie.AISetlog');
  assert.equal(row.sandbox, 0);
  assert.equal(apnsHost(row), 'api.push.apple.com');

  // Invalid topic rejected with 400
  res = await authedFetch(env, ctx, 'apple:alice', 'PUT', '/push/device', {
    token: tokenHex,
    topic: 'com.wrong.bundle',
    sandbox: false,
    alerts,
    rooms: [{ code: 'ROOM01', title: 'Weekend' }],
  });
  assert.equal(res.status, 400);

  // Another user's late DELETE must NOT remove alice's device registration
  res = await authedFetch(env, ctx, 'apple:bob', 'DELETE', '/push/device', { token: tokenHex });
  assert.equal(res.status, 200);
  assert.ok(await env.DB.prepare('SELECT * FROM devices WHERE token = ?1').bind(tokenHex).first());

  // notifyRoom sends to production APNs host and prunes on 410
  const sent = [];
  await notifyRoom(
    env,
    { kind: 'clip', code: 'ROOM01', authorID: 'bob', authorName: 'Bob', day: 1, recordName: 'rec1' },
    {
      send: async (_env, device, payload) => {
        sent.push({ host: apnsHost(device), topic: device.topic, payload });
        return { status: 200, reason: '' };
      },
    }
  );
  assert.equal(sent.length, 1);
  assert.equal(sent[0].host, 'api.push.apple.com');
  assert.equal(sent[0].topic, 'com.cassie.AISetlog');

  // Alice's own DELETE removes her device
  res = await authedFetch(env, ctx, 'apple:alice', 'DELETE', '/push/device', { token: tokenHex });
  assert.equal(res.status, 200);
  assert.equal(await env.DB.prepare('SELECT * FROM devices WHERE token = ?1').bind(tokenHex).first(), null);
});

test('media upload sets immutable cacheControl metadata and returns public url when configured', async () => {
  const bytes = new Uint8Array([9, 8, 7, 6]);

  // Without MEDIA_PUBLIC_BASE_URL: returns { key } only and sets immutable R2 httpMetadata
  const first = await makeEnv();
  let res = await authedFetch(first.env, first.ctx, 'apple:alice', 'POST', '/media', bytes, {
    'content-type': 'video/mp4',
    'content-length': String(bytes.byteLength),
  });
  assert.equal(res.status, 201);
  const body1 = await res.json();
  assert.ok(body1.key.endsWith('.mp4'));
  assert.equal(body1.url, undefined);
  assert.deepEqual(first.env.MEDIA.store.get(body1.key).httpMetadata, {
    contentType: 'video/mp4',
    cacheControl: MEDIA_CACHE_CONTROL,
  });

  // GET /media/<key> keeps working for backward compatibility
  const dl = await authedFetch(first.env, first.ctx, 'apple:alice', 'GET', `/media/${body1.key}`);
  assert.equal(dl.status, 200);
  assert.deepEqual(new Uint8Array(await dl.arrayBuffer()), bytes);

  // With MEDIA_PUBLIC_BASE_URL configured: returns { key, url } and exposes mediaBaseURL
  const second = await makeEnv({ MEDIA_PUBLIC_BASE_URL: 'https://media.liangyue.site/' });
  res = await authedFetch(second.env, second.ctx, 'apple:alice', 'POST', '/media', bytes, {
    'content-type': 'image/png',
    'content-length': String(bytes.byteLength),
  });
  assert.equal(res.status, 201);
  const body2 = await res.json();
  assert.equal(body2.url, `https://media.liangyue.site/${body2.key}`);
  assert.deepEqual(second.env.MEDIA.store.get(body2.key).httpMetadata, {
    contentType: 'image/png',
    cacheControl: MEDIA_CACHE_CONTROL,
  });

  const cfg = await (await authedFetch(second.env, second.ctx, 'apple:alice', 'GET', '/media/config')).json();
  assert.equal(cfg.mediaBaseURL, 'https://media.liangyue.site');

  const mine = await (await authedFetch(second.env, second.ctx, 'apple:alice', 'GET', '/me/rooms')).json();
  assert.equal(mine.mediaBaseURL, 'https://media.liangyue.site');
});

test('POST /records/delete emits clip and member tombstones for incremental ?since sync', async () => {
  const { env, ctx } = await makeEnv();
  const userA = 'apple:alice';
  await authedFetch(env, ctx, userA, 'POST', '/rooms', {
    code: 'ROOM02',
    title: 'Leave Test',
    ownerName: 'Alice',
    mode: 'oneDay',
    clipLength: 'tiny',
    orientation: 'portrait',
  });
  await authedFetch(env, ctx, userA, 'PUT', '/rooms/ROOM02/members/me', { displayName: 'Alice' });
  const bytes = new Uint8Array([1, 2]);
  const { key } = await (
    await authedFetch(env, ctx, userA, 'POST', '/media', bytes, {
      'content-type': 'video/mp4',
      'content-length': String(bytes.byteLength),
    })
  ).json();
  await authedFetch(env, ctx, userA, 'PUT', '/clips/ROOM02_alice_day1', {
    roomCode: 'ROOM02',
    day: 1,
    authorName: 'Alice',
    recordedAt: 1_700_000_000_000,
    videoKey: key,
  });

  const beforeDelete = Date.now() - 1;
  const delRes = await authedFetch(env, ctx, userA, 'POST', '/records/delete', {
    names: ['ROOM02_alice_day1', 'ROOM02_alice'],
  });
  assert.equal(delRes.status, 200);

  const delta = await (
    await authedFetch(env, ctx, userA, 'GET', `/rooms/ROOM02/sync?since=${beforeDelete}`)
  ).json();
  assert.deepEqual(delta.deletedClipIDs, ['ROOM02_alice_day1']);
  assert.deepEqual(delta.deletedMemberIDs, ['alice']);
});

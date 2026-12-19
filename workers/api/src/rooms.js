import {
  bad,
  forbidden,
  HttpError,
  int,
  isUUID,
  json,
  notFound,
  readJson,
  recordName,
  roomCode,
  str,
  time,
} from './http.js';
import { notifyRoom } from './push.js';
import { mediaPrefix, publicMediaBaseURL } from './media.js';

const NAME = 64;
const TITLE = 200;
const TEXT = 4000;
const CAPTIONS = 32 * 1024;
const CHUNK = 50;
const MAX_EPOCH_MS = 8_640_000_000_000_000;

const chunks = (list, size = CHUNK) => {
  const out = [];
  for (let i = 0; i < list.length; i += size) out.push(list.slice(i, i + size));
  return out;
};
const marks = (n, from = 1) => Array.from({ length: n }, (_, i) => `?${i + from}`).join(',');

export function parseSince(request) {
  const raw = new URL(request.url).searchParams.get('since');
  if (raw === null || raw === '') return null;
  if (!/^\d+$/.test(raw)) throw bad('bad_since');
  const value = Number(raw);
  if (!Number.isSafeInteger(value) || value < 0 || value > MAX_EPOCH_MS) throw bad('bad_since');
  return value;
}

export function monotonicServerTime(now, since, timestamps = []) {
  let cursor = Math.max(now, since ?? 0);
  for (const ts of timestamps) {
    if (typeof ts === 'number' && Number.isFinite(ts) && ts > cursor) cursor = ts;
  }
  return cursor;
}

async function clearDeletion(env, code, kind, recordId) {
  await env.DB.prepare(
    'DELETE FROM room_deletions WHERE room_code = ?1 AND kind = ?2 AND record_id = ?3'
  )
    .bind(code, kind, recordId)
    .run();
}

async function recordDeletion(env, code, kind, recordId, deletedAt) {
  await env.DB.prepare(
    `INSERT INTO room_deletions (room_code, kind, record_id, deleted_at)
     VALUES (?1, ?2, ?3, ?4)
     ON CONFLICT (room_code, kind, record_id) DO UPDATE SET deleted_at = excluded.deleted_at`
  )
    .bind(code, kind, recordId, deletedAt)
    .run();
}

async function listDeletions(env, code, kinds, since) {
  const pick = marks(kinds.length, 3);
  const { results } = await env.DB.prepare(
    `SELECT kind, record_id, deleted_at FROM room_deletions
      WHERE room_code = ?1 AND deleted_at >= ?2 AND kind IN (${pick})`
  )
    .bind(code, since, ...kinds)
    .all();
  return results ?? [];
}


export function roomJson(r) {
  return {
    code: r.code,
    title: r.title,
    startDate: r.start_date,
    ownerID: r.owner_id,
    ownerName: r.owner_name,
    mode: r.mode,
    clipLength: r.clip_length,
    orientation: r.orientation,
    cameraStyle: r.camera_style ?? null,
    templateName: r.template_name ?? null,
    momentTitles: r.moment_titles ?? null,
  };
}

function memberJson(m) {
  return {
    userID: m.user_id,
    displayName: m.display_name,
    avatarKey: m.avatar_key ?? null,
    moodKind: m.mood_kind ?? null,
    moodDay: m.mood_day ?? null,
    roomTitle: m.room_title ?? null,
    roomTitleAt: m.room_title_at ?? null,
    joinedAt: m.joined_at,
    updatedAt: m.updated_at,
  };
}

function clipJson(c) {
  return {
    id: c.id,
    day: c.day,
    authorID: c.author_id,
    authorName: c.author_name,
    recordedAt: c.recorded_at,
    videoKey: c.video_key,
    overlayText: c.overlay_text ?? null,
    captionSticker: c.caption_sticker ?? null,
    captionsJSON: c.captions_json ?? null,
  };
}

function reactionJson(r) {
  return {
    id: r.id,
    day: r.day,
    emoji: r.emoji,
    authorID: r.author_id,
    authorName: r.author_name,
    targetAuthorID: r.target_author_id,
    createdAt: r.created_at,
  };
}

function commentJson(c) {
  return {
    id: c.id,
    roomCode: c.room_code,
    day: c.day ?? null,
    text: c.text,
    authorID: c.author_id,
    authorName: c.author_name,
    targetAuthorID: c.target_author_id ?? null,
    createdAt: c.created_at,
  };
}


export const memberId = (code, userId) => `${code}_${userId}`;

export function clipIdBelongs(id, code, me, day) {
  const first = `${code}_${me}_day${day}`;
  return id === first || (id.startsWith(`${first}_`) && isUUID(id.slice(first.length + 1)));
}

export function reactionId(code, target, me, day, emoji) {
  const scalars = Array.from(emoji, (c) => String(c.codePointAt(0))).join('-');
  return `${code}_${target}_day${day}_${me}_${scalars}`;
}

export function pokeIdBelongs(id, code, me, target) {
  const prefix = `${code}_poke_${me}_${target}_`;
  return id.startsWith(prefix) && /^\d{4}-\d{2}-\d{2}$/.test(id.slice(prefix.length));
}

function ownMedia(key, me) {
  return typeof key === 'string' && key.startsWith(mediaPrefix(me)) && key.length < 300;
}


async function createRoom(request, env, { me }) {
  const b = await readJson(request);
  const code = roomCode(b.code);
  const now = Date.now();
  const result = await env.DB.prepare(
    `INSERT INTO rooms (code, title, start_date, owner_id, owner_name, mode, clip_length,
       orientation, camera_style, template_name, moment_titles, created_at)
     VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?3)
     ON CONFLICT (code) DO NOTHING`
  )
    .bind(
      code,
      str(b.title, TITLE),
      now,
      me,
      str(b.ownerName, NAME),
      str(b.mode, 32),
      str(b.clipLength, 32),
      str(b.orientation, 32),
      str(b.cameraStyle, 32, { optional: true }),
      str(b.templateName, TITLE, { optional: true }),
      str(b.momentTitles, TEXT, { optional: true })
    )
    .run();
  if (!result.meta?.changes) throw new HttpError(409, 'code_taken');
  const room = await env.DB.prepare('SELECT * FROM rooms WHERE code = ?1').bind(code).first();
  return json(roomJson(room), 201);
}

async function getRoom(env, code) {
  const room = await env.DB.prepare('SELECT * FROM rooms WHERE code = ?1').bind(code).first();
  if (!room) throw notFound();
  return json(roomJson(room));
}

async function patchRoom(request, env, { me }, code) {
  const b = await readJson(request);
  const ownerName = str(b.ownerName, NAME);
  const room = await env.DB.prepare('SELECT owner_id FROM rooms WHERE code = ?1').bind(code).first();
  if (!room) throw notFound();
  if (room.owner_id !== me) throw forbidden();
  await env.DB.prepare('UPDATE rooms SET owner_name = ?2 WHERE code = ?1').bind(code, ownerName).run();
  return json({ ok: true });
}

async function myRooms(env, { me }) {
  const [members, owned] = await env.DB.batch([
    env.DB.prepare(
      'SELECT room_code, display_name, avatar_key FROM members WHERE user_id = ?1 ORDER BY updated_at DESC'
    ).bind(me),
    env.DB.prepare('SELECT * FROM rooms WHERE owner_id = ?1').bind(me),
  ]);
  const rows = members.results ?? [];
  const mediaBaseURL = publicMediaBaseURL(env);
  return json({
    memberCodes: rows.map((m) => m.room_code),
    owned: (owned.results ?? []).map(roomJson),
    displayName: rows.find((m) => m.display_name)?.display_name ?? null,
    avatarKey: rows.find((m) => m.avatar_key)?.avatar_key ?? null,
    ...(mediaBaseURL ? { mediaBaseURL } : {}),
  });
}


async function queryMembers(env, code, since) {
  if (since === null) {
    const { results } = await env.DB.prepare('SELECT * FROM members WHERE room_code = ?1')
      .bind(code)
      .all();
    return results ?? [];
  }
  const { results } = await env.DB.prepare(
    'SELECT * FROM members WHERE room_code = ?1 AND updated_at >= ?2'
  )
    .bind(code, since)
    .all();
  return results ?? [];
}

async function listMembers(request, env, code) {
  const since = parseSince(request);
  const now = Date.now();
  const [rows, deletions] = await Promise.all([
    queryMembers(env, code, since),
    since === null ? [] : listDeletions(env, code, ['member'], since),
  ]);
  const serverTime = monotonicServerTime(now, since, [
    ...rows.map((m) => m.updated_at),
    ...deletions.map((d) => d.deleted_at),
  ]);
  const payload = { members: rows.map(memberJson), serverTime };
  if (since !== null) payload.deletedMemberIDs = deletions.map((d) => d.record_id);
  return json(payload);
}

async function putMember(request, env, { me }, code) {
  const b = await readJson(request);
  const displayName = str(b.displayName, NAME, { optional: true }) ?? '';
  const joinedAt = time(b.joinedAt, { optional: true });
  const avatarKey = b.avatarKey ?? null;
  if (avatarKey !== null && !ownMedia(avatarKey, me)) throw bad('bad_media');
  const moodKind = str(b.moodKind, 32, { optional: true });
  const moodDay = time(b.moodDay, { optional: true });
  if ((moodKind === null) !== (moodDay === null)) throw bad();
  const roomTitle = str(b.roomTitle, TITLE, { optional: true });
  const roomTitleAt = time(b.roomTitleAt, { optional: true });
  if ((roomTitle === null) !== (roomTitleAt === null)) throw bad();

  const id = memberId(code, me);
  const now = Date.now();
  const old = await env.DB.prepare('SELECT avatar_key FROM members WHERE id = ?1').bind(id).first();
  await env.DB.prepare(
    `INSERT INTO members (id, room_code, user_id, display_name, joined_at, avatar_key,
       mood_kind, mood_day, room_title, room_title_at, updated_at)
     VALUES (?1, ?2, ?3, ?4, COALESCE(?5, ?11), ?6, ?7, ?8, ?9, ?10, ?11)
     ON CONFLICT (id) DO UPDATE SET
       display_name  = CASE WHEN excluded.display_name <> '' THEN excluded.display_name ELSE members.display_name END,
       joined_at     = CASE WHEN ?5 IS NOT NULL THEN excluded.joined_at ELSE members.joined_at END,
       avatar_key    = COALESCE(excluded.avatar_key, members.avatar_key),
       mood_kind     = COALESCE(excluded.mood_kind, members.mood_kind),
       mood_day      = COALESCE(excluded.mood_day, members.mood_day),
       room_title    = COALESCE(excluded.room_title, members.room_title),
       room_title_at = COALESCE(excluded.room_title_at, members.room_title_at),
       updated_at    = excluded.updated_at`
  )
    .bind(id, code, me, displayName, joinedAt, avatarKey, moodKind, moodDay, roomTitle, roomTitleAt, now)
    .run();
  if (avatarKey && old?.avatar_key && old.avatar_key !== avatarKey) {
    await deleteMediaIfUnused(env, [old.avatar_key]);
  }
  await clearDeletion(env, code, 'member', me);
  return json({ ok: true });
}


async function queryClips(env, code, since) {
  if (since === null) {
    const { results } = await env.DB.prepare(
      'SELECT * FROM clips WHERE room_code = ?1 ORDER BY day, recorded_at'
    )
      .bind(code)
      .all();
    return results ?? [];
  }
  const { results } = await env.DB.prepare(
    'SELECT * FROM clips WHERE room_code = ?1 AND updated_at >= ?2 ORDER BY day, recorded_at'
  )
    .bind(code, since)
    .all();
  return results ?? [];
}

async function listClips(request, env, code) {
  const since = parseSince(request);
  const now = Date.now();
  const [rows, deletions] = await Promise.all([
    queryClips(env, code, since),
    since === null ? [] : listDeletions(env, code, ['clip'], since),
  ]);
  const serverTime = monotonicServerTime(now, since, [
    ...rows.map((c) => c.updated_at),
    ...deletions.map((d) => d.deleted_at),
  ]);
  const payload = { clips: rows.map(clipJson), serverTime };
  if (since !== null) payload.deletedClipIDs = deletions.map((d) => d.record_id);
  return json(payload);
}

async function putClip(request, env, ctx, { me }, id) {
  const b = await readJson(request);
  const code = roomCode(b.roomCode);
  const day = int(b.day, { min: 0, max: 100_000 });
  if (!clipIdBelongs(id, code, me, day)) throw forbidden();
  const videoKey = b.videoKey;
  if (!ownMedia(videoKey, me)) throw bad('bad_media');
  const authorName = str(b.authorName, NAME);
  const old = await env.DB.prepare('SELECT video_key FROM clips WHERE id = ?1').bind(id).first();
  await env.DB.prepare(
    `INSERT INTO clips (id, room_code, day, author_id, author_name, recorded_at, video_key,
       overlay_text, caption_sticker, captions_json, updated_at)
     VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11)
     ON CONFLICT (id) DO UPDATE SET
       author_name = excluded.author_name, recorded_at = excluded.recorded_at,
       video_key = excluded.video_key, overlay_text = excluded.overlay_text,
       caption_sticker = excluded.caption_sticker, captions_json = excluded.captions_json,
       updated_at = excluded.updated_at`
  )
    .bind(
      id,
      code,
      day,
      me,
      authorName,
      time(b.recordedAt),
      videoKey,
      str(b.overlayText, TEXT, { optional: true }),
      str(b.captionSticker, TEXT, { optional: true }),
      str(b.captionsJSON, CAPTIONS, { optional: true }),
      Date.now()
    )
    .run();
  if (old?.video_key && old.video_key !== videoKey) await deleteMediaIfUnused(env, [old.video_key]);
  await clearDeletion(env, code, 'clip', id);
  ctx.waitUntil(
    notifyRoom(env, { kind: 'clip', code, authorID: me, authorName, day, recordName: id })
  );
  if (!old) ctx.waitUntil(notifyIfEveryoneFilmed(env, { code, day, me, id, authorName }));
  return json({ ok: true });
}

export function everyoneJustFilmed({ members, filmed, earlierByMe }) {
  return members > 1 && !earlierByMe && filmed >= members;
}

async function notifyIfEveryoneFilmed(env, { code, day, me, id, authorName }) {
  const [members, filmed, earlier] = await Promise.all([
    env.DB.prepare('SELECT COUNT(*) AS n FROM members WHERE room_code = ?1').bind(code).first(),
    env.DB.prepare(
      `SELECT COUNT(DISTINCT author_id) AS n FROM clips
        WHERE room_code = ?1 AND day = ?2 AND author_id IN (SELECT user_id FROM members WHERE room_code = ?1)`
    ).bind(code, day).first(),
    env.DB.prepare(
      'SELECT 1 AS hit FROM clips WHERE room_code = ?1 AND day = ?2 AND author_id = ?3 AND id <> ?4 LIMIT 1'
    ).bind(code, day, me, id).first(),
  ]);
  if (!everyoneJustFilmed({ members: members?.n ?? 0, filmed: filmed?.n ?? 0, earlierByMe: Boolean(earlier) })) return;
  await notifyRoom(env, {
    kind: 'everyone', code, authorID: me, authorName, day, recordName: `${code}_everyone_day${day}`,
  });
}

async function patchClip(request, env, { me }, id) {
  const b = await readJson(request);
  const clip = await env.DB.prepare('SELECT author_id FROM clips WHERE id = ?1').bind(id).first();
  if (!clip) throw notFound();
  if (clip.author_id !== me) throw forbidden();
  await env.DB.prepare(
    'UPDATE clips SET overlay_text = ?2, captions_json = ?3, updated_at = ?4 WHERE id = ?1'
  )
    .bind(
      id,
      str(b.overlayText, TEXT, { optional: true }),
      str(b.captionsJSON, CAPTIONS, { optional: true }),
      Date.now()
    )
    .run();
  return json({ ok: true });
}


async function putReaction(request, env, ctx, { me }, id) {
  const b = await readJson(request);
  const code = roomCode(b.roomCode);
  const day = int(b.day, { min: 0, max: 100_000 });
  const emoji = str(b.emoji, 32);
  const target = str(b.targetAuthorID, 200);
  if (!emoji || id !== reactionId(code, target, me, day, emoji)) throw forbidden();
  const authorName = str(b.authorName, NAME);
  const now = Date.now();
  const result = await env.DB.prepare(
    `INSERT INTO reactions (id, room_code, day, emoji, author_id, author_name, target_author_id, created_at, updated_at)
     VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?8)
     ON CONFLICT (id) DO NOTHING`
  )
    .bind(id, code, day, emoji, me, authorName, target, now)
    .run();
  await clearDeletion(env, code, 'reaction', id);
  if (result.meta?.changes) {
    ctx.waitUntil(notifyRoom(env, { kind: 'reaction', code, authorID: me, authorName, day, recordName: id }));
  }
  return json({ ok: true });
}

async function deleteOwn(env, table, id, me) {
  const row = await env.DB.prepare(`SELECT author_id, room_code FROM ${table} WHERE id = ?1`).bind(id).first();
  if (!row) return json({ ok: true });
  if (row.author_id !== me) throw forbidden();
  const kind = table === 'reactions' ? 'reaction' : 'comment';
  await env.DB.prepare(`DELETE FROM ${table} WHERE id = ?1`).bind(id).run();
  await recordDeletion(env, row.room_code, kind, id, Date.now());
  return json({ ok: true });
}

async function queryReactions(env, code, since) {
  if (since === null) {
    const { results } = await env.DB.prepare('SELECT * FROM reactions WHERE room_code = ?1')
      .bind(code)
      .all();
    return results ?? [];
  }
  const { results } = await env.DB.prepare(
    'SELECT * FROM reactions WHERE room_code = ?1 AND COALESCE(updated_at, created_at) >= ?2'
  )
    .bind(code, since)
    .all();
  return results ?? [];
}

async function queryComments(env, code, since) {
  if (since === null) {
    const { results } = await env.DB.prepare(
      'SELECT * FROM comments WHERE room_code = ?1 ORDER BY created_at'
    )
      .bind(code)
      .all();
    return results ?? [];
  }
  const { results } = await env.DB.prepare(
    'SELECT * FROM comments WHERE room_code = ?1 AND COALESCE(updated_at, created_at) >= ?2 ORDER BY created_at'
  )
    .bind(code, since)
    .all();
  return results ?? [];
}

async function listCommentsEndpoint(request, env, code) {
  const since = parseSince(request);
  const now = Date.now();
  const [rows, deletions] = await Promise.all([
    queryComments(env, code, since),
    since === null ? [] : listDeletions(env, code, ['comment'], since),
  ]);
  const serverTime = monotonicServerTime(now, since, [
    ...rows.map((c) => c.updated_at ?? c.created_at),
    ...deletions.map((d) => d.deleted_at),
  ]);
  const payload = { comments: rows.map(commentJson), serverTime };
  if (since !== null) payload.deletedCommentIDs = deletions.map((d) => d.record_id);
  return json(payload);
}

async function interactions(request, env, code) {
  const since = parseSince(request);
  const now = Date.now();
  const [reactions, comments, deletions] = await Promise.all([
    queryReactions(env, code, since),
    queryComments(env, code, since),
    since === null ? [] : listDeletions(env, code, ['reaction', 'comment'], since),
  ]);
  const serverTime = monotonicServerTime(now, since, [
    ...reactions.map((r) => r.updated_at ?? r.created_at),
    ...comments.map((c) => c.updated_at ?? c.created_at),
    ...deletions.map((d) => d.deleted_at),
  ]);
  const payload = {
    reactions: reactions.map(reactionJson),
    comments: comments.map(commentJson),
    serverTime,
  };
  if (since !== null) {
    payload.deletedReactionIDs = deletions.filter((d) => d.kind === 'reaction').map((d) => d.record_id);
    payload.deletedCommentIDs = deletions.filter((d) => d.kind === 'comment').map((d) => d.record_id);
  }
  return json(payload);
}

async function syncRoom(request, env, code) {
  const since = parseSince(request);
  const now = Date.now();
  const [members, clips, reactions, comments, deletions] = await Promise.all([
    queryMembers(env, code, since),
    queryClips(env, code, since),
    queryReactions(env, code, since),
    queryComments(env, code, since),
    since === null ? [] : listDeletions(env, code, ['member', 'clip', 'reaction', 'comment'], since),
  ]);
  const serverTime = monotonicServerTime(now, since, [
    ...members.map((m) => m.updated_at),
    ...clips.map((c) => c.updated_at),
    ...reactions.map((r) => r.updated_at ?? r.created_at),
    ...comments.map((c) => c.updated_at ?? c.created_at),
    ...deletions.map((d) => d.deleted_at),
  ]);
  const payload = {
    members: members.map(memberJson),
    clips: clips.map(clipJson),
    reactions: reactions.map(reactionJson),
    comments: comments.map(commentJson),
    serverTime,
  };
  if (since !== null) {
    payload.deletedMemberIDs = deletions.filter((d) => d.kind === 'member').map((d) => d.record_id);
    payload.deletedClipIDs = deletions.filter((d) => d.kind === 'clip').map((d) => d.record_id);
    payload.deletedReactionIDs = deletions.filter((d) => d.kind === 'reaction').map((d) => d.record_id);
    payload.deletedCommentIDs = deletions.filter((d) => d.kind === 'comment').map((d) => d.record_id);
  }
  return json(payload);
}

async function putComment(request, env, ctx, { me }, id) {
  if (!isUUID(id)) throw bad('bad_id');
  const b = await readJson(request);
  const code = roomCode(b.roomCode);
  const text = str(b.text, TEXT);
  const authorName = str(b.authorName, NAME);
  const day = int(b.day, { optional: true, min: 0, max: 100_000 });
  const existing = await env.DB.prepare('SELECT author_id FROM comments WHERE id = ?1').bind(id).first();
  if (existing && existing.author_id !== me) throw forbidden();
  const now = Date.now();
  await env.DB.prepare(
    `INSERT INTO comments (id, room_code, day, text, author_id, author_name, target_author_id, created_at, updated_at)
     VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9)
     ON CONFLICT (id) DO UPDATE SET text = excluded.text, author_name = excluded.author_name, updated_at = excluded.updated_at`
  )
    .bind(
      id,
      code,
      day,
      text,
      me,
      authorName,
      str(b.targetAuthorID, 200, { optional: true }),
      time(b.createdAt, { optional: true }) ?? now,
      now
    )
    .run();
  await clearDeletion(env, code, 'comment', id);
  if (!existing) {
    ctx.waitUntil(
      notifyRoom(env, { kind: 'comment', code, authorID: me, authorName, day, text, recordName: id })
    );
  }
  return json({ ok: true });
}

async function missingComments(request, env, code) {
  const b = await readJson(request);
  if (!Array.isArray(b.ids) || b.ids.length > 1000 || !b.ids.every(isUUID)) throw bad();
  const present = new Set();
  for (const part of chunks(b.ids)) {
    const { results } = await env.DB.prepare(
      `SELECT id FROM comments WHERE room_code = ?1 AND id IN (${marks(part.length, 2)})`
    )
      .bind(code, ...part)
      .all();
    for (const row of results ?? []) present.add(row.id);
  }
  const elsewhere = new Set();
  const rest = b.ids.filter((id) => !present.has(id));
  for (const part of chunks(rest)) {
    const { results } = await env.DB.prepare(
      `SELECT id FROM comments WHERE id IN (${marks(part.length)})`
    )
      .bind(...part)
      .all();
    for (const row of results ?? []) elsewhere.add(row.id);
  }
  return json({
    missing: rest.filter((id) => !elsewhere.has(id)),
    elsewhere: [...elsewhere],
  });
}

async function putPoke(request, env, ctx, { me }, id) {
  const b = await readJson(request);
  const code = roomCode(b.roomCode);
  const target = str(b.targetAuthorID, 200);
  if (!pokeIdBelongs(id, code, me, target)) throw forbidden();
  const authorName = str(b.authorName, NAME);
  const result = await env.DB.prepare(
    `INSERT INTO pokes (id, room_code, author_id, author_name, target_author_id, created_at)
     VALUES (?1, ?2, ?3, ?4, ?5, ?6)
     ON CONFLICT (id) DO NOTHING`
  )
    .bind(id, code, me, authorName, target, Date.now())
    .run();
  if (result.meta?.changes) {
    ctx.waitUntil(
      notifyRoom(env, { kind: 'poke', code, authorID: me, authorName, targetAuthorID: target, day: 1, recordName: id })
    );
  }
  return json({ ok: true });
}


async function myRecordNames(env, { me }, code) {
  const rows = await env.DB.batch(
    ['clips', 'reactions', 'comments', 'pokes'].map((table) =>
      env.DB.prepare(`SELECT id FROM ${table} WHERE room_code = ?1 AND author_id = ?2`).bind(code, me)
    )
  );
  const names = [memberId(code, me)];
  for (const r of rows) for (const row of r.results ?? []) names.push(row.id);
  return json({ names });
}

const OWNED = [
  ['clips', 'author_id'],
  ['reactions', 'author_id'],
  ['comments', 'author_id'],
  ['pokes', 'author_id'],
  ['members', 'user_id'],
];

async function deleteRecords(request, env, { me }) {
  const b = await readJson(request);
  if (!Array.isArray(b.names) || b.names.length > 2000) throw bad();
  const names = [...new Set(b.names.map(recordName))];
  const media = [];
  const deletedAt = Date.now();
  const tombstones = [];
  for (const part of chunks(names, 40)) {
    const pick = marks(part.length, 2);
    const meta = await env.DB.batch([
      env.DB.prepare(`SELECT id, room_code, video_key AS k FROM clips WHERE author_id = ?1 AND id IN (${pick})`).bind(me, ...part),
      env.DB.prepare(`SELECT id, room_code, user_id, avatar_key AS k FROM members WHERE user_id = ?1 AND id IN (${pick})`).bind(me, ...part),
      env.DB.prepare(`SELECT id, room_code FROM reactions WHERE author_id = ?1 AND id IN (${pick})`).bind(me, ...part),
      env.DB.prepare(`SELECT id, room_code FROM comments WHERE author_id = ?1 AND id IN (${pick})`).bind(me, ...part),
    ]);
    for (const row of meta[0].results ?? []) {
      if (row.k) media.push(row.k);
      tombstones.push([row.room_code, 'clip', row.id]);
    }
    for (const row of meta[1].results ?? []) {
      if (row.k) media.push(row.k);
      tombstones.push([row.room_code, 'member', row.user_id]);
    }
    for (const row of meta[2].results ?? []) tombstones.push([row.room_code, 'reaction', row.id]);
    for (const row of meta[3].results ?? []) tombstones.push([row.room_code, 'comment', row.id]);
    await env.DB.batch(
      OWNED.map(([table, owner]) =>
        env.DB.prepare(`DELETE FROM ${table} WHERE ${owner} = ?1 AND id IN (${pick})`).bind(me, ...part)
      )
    );
  }
  for (const part of chunks(tombstones, 40)) {
    await env.DB.batch(
      part.map(([code, kind, recordId]) =>
        env.DB.prepare(
          `INSERT INTO room_deletions (room_code, kind, record_id, deleted_at)
           VALUES (?1, ?2, ?3, ?4)
           ON CONFLICT (room_code, kind, record_id) DO UPDATE SET deleted_at = excluded.deleted_at`
        ).bind(code, kind, recordId, deletedAt)
      )
    );
  }
  const remaining = new Set();
  for (const part of chunks(names, 40)) {
    const pick = marks(part.length);
    const found = await env.DB.batch(
      OWNED.map(([table]) => env.DB.prepare(`SELECT id FROM ${table} WHERE id IN (${pick})`).bind(...part))
    );
    for (const r of found) for (const row of r.results ?? []) remaining.add(row.id);
  }
  await deleteMediaIfUnused(env, media);
  return json({ confirmed: names.filter((n) => !remaining.has(n)) });
}

export async function deleteMediaIfUnused(env, keys) {
  const unique = [...new Set(keys.filter(Boolean))];
  if (!unique.length || !env.MEDIA) return;
  const used = new Set();
  for (const part of chunks(unique, 40)) {
    const pick = marks(part.length);
    const found = await env.DB.batch([
      env.DB.prepare(`SELECT video_key AS k FROM clips WHERE video_key IN (${pick})`).bind(...part),
      env.DB.prepare(`SELECT avatar_key AS k FROM members WHERE avatar_key IN (${pick})`).bind(...part),
    ]);
    for (const r of found) for (const row of r.results ?? []) used.add(row.k);
  }
  const gone = unique.filter((k) => !used.has(k));
  if (gone.length) await env.MEDIA.delete(gone);
}


export async function roomRoutes(request, env, ctx, who, segments) {
  const method = request.method;
  const [head, a, b, c] = segments;
  const one = (value) => decodeURIComponent(value);

  if (head === 'rooms') {
    if (!a && method === 'POST') return createRoom(request, env, who);
    if (!a) return null;
    const code = roomCode(one(a));
    if (!b) {
      if (method === 'GET') return getRoom(env, code);
      if (method === 'PATCH') return patchRoom(request, env, who, code);
      return null;
    }
    if (b === 'members' && !c && method === 'GET') return listMembers(request, env, code);
    if (b === 'members' && c === 'me' && method === 'PUT') return putMember(request, env, who, code);
    if (b === 'clips' && !c && method === 'GET') return listClips(request, env, code);
    if (b === 'interactions' && !c && method === 'GET') return interactions(request, env, code);
    if (b === 'comments' && !c && method === 'GET') return listCommentsEndpoint(request, env, code);
    if (b === 'sync' && !c && method === 'GET') return syncRoom(request, env, code);
    if (b === 'comments' && c === 'missing' && method === 'POST') return missingComments(request, env, code);
    if (b === 'mine' && !c && method === 'GET') return myRecordNames(env, who, code);
    return null;
  }
  if (head === 'me' && a === 'rooms' && !b && method === 'GET') return myRooms(env, who);
  if (head === 'records' && a === 'delete' && !b && method === 'POST') return deleteRecords(request, env, who);
  if (!a || b) return null;
  const id = recordName(one(a));
  if (head === 'clips') {
    if (method === 'PUT') return putClip(request, env, ctx, who, id);
    if (method === 'PATCH') return patchClip(request, env, who, id);
  }
  if (head === 'reactions') {
    if (method === 'PUT') return putReaction(request, env, ctx, who, id);
    if (method === 'DELETE') return deleteOwn(env, 'reactions', id, who.me);
  }
  if (head === 'comments') {
    if (method === 'PUT') return putComment(request, env, ctx, who, id);
    if (method === 'DELETE') return deleteOwn(env, 'comments', id, who.me);
  }
  if (head === 'pokes' && method === 'PUT') return putPoke(request, env, ctx, who, id);
  return null;
}

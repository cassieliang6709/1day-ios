import remoteConfig from '../config/remote-config.json' with { type: 'json' };
import { json } from './http.js';

const LANGS = ['zh', 'en'];
const FEATURES = new Set(['promptSuggestions', 'clipPick']);
const PARAMS = new Set(['promptSuggestTimeout', 'clipPickTimeout']);
const COPY_KEYS = new Set([
  'firstRunHeadline',
  'firstRunGuide',
  'startTodayCTA',
  'mineEmptyTitle',
  'listIntentPlaceholder',
  'quickStartTitle',
]);
const MOODS = new Set(['happy', 'calm', 'tired', 'sad', 'angry']);
const VERSION = /^\d+(\.\d+){0,2}$/;
const DAY = /^\d{4}-\d{2}-\d{2}$/;
const ID = /^[a-z0-9][a-z0-9-]{0,40}$/;

// 推送参数的顺序和 iOS 端 SharedActivityNotificationService.alertCopy 一致，模板里的 %1$@ %2$@ 按这个顺序取值。
export const PUSH_ARGS = {
  named: {
    clip: ['authorName'],
    comment: ['authorName', 'text'],
    reaction: ['authorName'],
    poke: ['authorName'],
    everyone: [],
  },
  anonymous: { clip: [], comment: ['text'], reaction: [], poke: [], everyone: [] },
};

const body = JSON.stringify(remoteConfig);
let etag = null;

async function configETag() {
  if (etag) return etag;
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(body));
  const hex = [...new Uint8Array(digest)]
    .slice(0, 12)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
  etag = `"${hex}"`;
  return etag;
}

export async function serveConfig(request) {
  if (request.method !== 'GET' && request.method !== 'HEAD') {
    return json({ error: 'method_not_allowed' }, 405, { allow: 'GET, HEAD' });
  }
  const tag = await configETag();
  const headers = { etag: tag, 'cache-control': 'public, max-age=300' };
  if (request.headers.get('if-none-match') === tag) return new Response(null, { status: 304, headers });
  return new Response(request.method === 'HEAD' ? null : body, {
    headers: { 'content-type': 'application/json', ...headers },
  });
}

const ASSET_SEGMENT = /^[a-z0-9][a-z0-9._-]{0,80}$/;
const ASSET_TYPES = { m4a: 'audio/mp4', mp3: 'audio/mpeg', json: 'application/json', png: 'image/png', jpg: 'image/jpeg' };

export async function serveAsset(request, env, segments) {
  if (request.method !== 'GET') return json({ error: 'method_not_allowed' }, 405, { allow: 'GET' });
  const parts = segments.slice(1);
  if (!parts.length || !parts.every((p) => ASSET_SEGMENT.test(p) && !p.includes('..'))) {
    return json({ error: 'not_found' }, 404);
  }
  if (!env.MEDIA) return json({ error: 'unavailable' }, 503);
  const object = await env.MEDIA.get(`public/${parts.join('/')}`);
  if (!object) return json({ error: 'not_found' }, 404);
  const ext = parts.at(-1).split('.').pop();
  return new Response(object.body, {
    headers: {
      'content-type': object.httpMetadata?.contentType ?? ASSET_TYPES[ext] ?? 'application/octet-stream',
      'cache-control': 'public, max-age=86400',
      etag: object.httpEtag,
    },
  });
}

export function pushTemplate(config, alerts, kind) {
  const sample = alerts.clip ?? alerts.everyone;
  if (!sample) return null;
  const lang = /[\u3400-\u9fff]/.test(sample.format) ? 'zh' : 'en';
  const named = (alerts.clip?.args ?? []).includes('authorName') ? 'named' : 'anonymous';
  const format = config.push?.[lang]?.[named]?.[kind];
  if (typeof format !== 'string' || !format) return null;
  return { format, args: PUSH_ARGS[named][kind] };
}

export function activePushTemplate(alerts, kind) {
  return pushTemplate(remoteConfig, alerts, kind);
}

function checkVersions(entry, where, errors) {
  for (const key of ['minVersion', 'maxVersion']) {
    if (entry[key] !== undefined && !VERSION.test(entry[key])) errors.push(`${where}.${key}: not a version`);
  }
}

function checkDates(entry, where, errors) {
  for (const key of ['start', 'end']) {
    if (entry[key] !== undefined && !DAY.test(entry[key])) errors.push(`${where}.${key}: use YYYY-MM-DD`);
  }
}

function checkBothLanguages(value, where, errors, check) {
  for (const lang of LANGS) {
    if (value?.[lang] === undefined) errors.push(`${where}: missing ${lang}`);
    else check(value[lang], `${where}.${lang}`);
  }
}

function text(errors, max) {
  return (value, where) => {
    if (typeof value !== 'string' || !value.trim() || value.length > max) errors.push(`${where}: text 1–${max} chars`);
  };
}

function placeholders(format) {
  return [...format.matchAll(/%(?:(\d+)\$)?@/g)].map((m, i) => (m[1] ? Number(m[1]) : i + 1));
}

export function validateConfig(config) {
  const errors = [];
  if (config.schema !== 1) errors.push('schema: must be 1');

  const update = config.update ?? {};
  for (const key of ['minimum', 'recommended']) {
    if (update[key] !== null && update[key] !== undefined && !VERSION.test(update[key])) {
      errors.push(`update.${key}: not a version`);
    }
  }
  if (typeof update.storeURL !== 'string' || !update.storeURL.startsWith('https://')) {
    errors.push('update.storeURL: https URL required');
  }

  for (const [name, rule] of Object.entries(config.features ?? {})) {
    if (!FEATURES.has(name)) errors.push(`features.${name}: unknown feature`);
    if (typeof rule?.enabled !== 'boolean') errors.push(`features.${name}.enabled: boolean required`);
    checkVersions(rule ?? {}, `features.${name}`, errors);
  }

  for (const [name, value] of Object.entries(config.params ?? {})) {
    if (!PARAMS.has(name)) errors.push(`params.${name}: unknown param`);
    if (typeof value !== 'number' || value < 1 || value > 60) errors.push(`params.${name}: seconds 1–60`);
  }

  if (config.banner) {
    const banner = config.banner;
    if (!ID.test(banner.id ?? '')) errors.push('banner.id: lowercase id required');
    checkBothLanguages(banner, 'banner', errors, text(errors, 60));
    if (banner.url !== undefined && !String(banner.url).startsWith('https://')) errors.push('banner.url: https only');
    checkVersions(banner, 'banner', errors);
    checkDates(banner, 'banner', errors);
  }

  const topicIDs = new Set();
  (config.topics ?? []).forEach((topic, i) => {
    const where = `topics[${i}]`;
    if (!ID.test(topic.id ?? '')) errors.push(`${where}.id: lowercase id required`);
    if (topicIDs.has(topic.id)) errors.push(`${where}.id: duplicate`);
    topicIDs.add(topic.id);
    checkBothLanguages(topic, where, errors, (value, at) => {
      text(errors, 24)(value?.title, `${at}.title`);
      const prompts = value?.prompts;
      if (!Array.isArray(prompts) || prompts.length < 2 || prompts.length > 8) {
        errors.push(`${at}.prompts: 2–8 prompts`);
      } else {
        prompts.forEach((p, j) => text(errors, 40)(p, `${at}.prompts[${j}]`));
      }
    });
    checkVersions(topic, where, errors);
    checkDates(topic, where, errors);
  });

  for (const [key, value] of Object.entries(config.copy ?? {})) {
    if (!COPY_KEYS.has(key)) errors.push(`copy.${key}: not on the allowlist`);
    checkBothLanguages(value, `copy.${key}`, errors, text(errors, 120));
  }

  const trackIDs = new Set();
  (config.tracks ?? []).forEach((track, i) => {
    const where = `tracks[${i}]`;
    if (!ID.test(track.id ?? '')) errors.push(`${where}.id: lowercase id required`);
    if (trackIDs.has(track.id)) errors.push(`${where}.id: duplicate`);
    trackIDs.add(track.id);
    if (!/^music\/[a-z0-9-]+\.m4a$/.test(track.path ?? '')) errors.push(`${where}.path: music/<name>.m4a`);
    if (!Number.isInteger(track.bytes) || track.bytes < 1 || track.bytes > 5_000_000) {
      errors.push(`${where}.bytes: 1–5000000`);
    }
    if (!Array.isArray(track.moods) || !track.moods.every((m) => MOODS.has(m))) errors.push(`${where}.moods: unknown mood`);
    checkBothLanguages(track.name, `${where}.name`, errors, text(errors, 16));
    checkVersions(track, where, errors);
  });

  for (const [lang, byNaming] of Object.entries(config.push ?? {})) {
    if (!LANGS.includes(lang)) errors.push(`push.${lang}: zh or en`);
    for (const [naming, byKind] of Object.entries(byNaming ?? {})) {
      const allowed = PUSH_ARGS[naming];
      if (!allowed) {
        errors.push(`push.${lang}.${naming}: named or anonymous`);
        continue;
      }
      for (const [kind, format] of Object.entries(byKind ?? {})) {
        const where = `push.${lang}.${naming}.${kind}`;
        if (!allowed[kind]) {
          errors.push(`${where}: unknown kind`);
          continue;
        }
        text(errors, 300)(format, where);
        if (typeof format === 'string' && placeholders(format).some((n) => n > allowed[kind].length)) {
          errors.push(`${where}: uses more %@ than the ${allowed[kind].length} values it gets`);
        }
      }
    }
  }
  return errors;
}

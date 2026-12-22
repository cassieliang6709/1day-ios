import { issueSessionToken } from './auth.js';
import { json, readJson } from './http.js';

const CODE_TTL_S = 10 * 60;
const MAX_ATTEMPTS = 5;
const RESEND_GAP_S = 60;
const WINDOW_S = 24 * 60 * 60;
const MAX_SENDS_PER_WINDOW = 10;
const MAX_EMAIL_LENGTH = 254;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const encoder = new TextEncoder();

function normalizeEmail(value) {
  if (typeof value !== 'string') return null;
  const email = value.trim().toLowerCase();
  if (email.length > MAX_EMAIL_LENGTH || !EMAIL.test(email)) return null;
  return email;
}

async function sha256Hex(text) {
  const digest = await crypto.subtle.digest('SHA-256', encoder.encode(text));
  return [...new Uint8Array(digest)].map((byte) => byte.toString(16).padStart(2, '0')).join('');
}

// The id ends up in record ids and R2 keys that room members can see, so it is a hash and
// never the address itself. No secret in the hash: rotating SESSION_SECRET must not change ids.
export async function emailUserId(email) {
  return `email:${(await sha256Hex(`oneday-email-v1:${email}`)).slice(0, 32)}`;
}

function codeHash(email, code, secret) {
  return sha256Hex(`${secret}:${email}:${code}`);
}

function sixDigits() {
  const [value] = crypto.getRandomValues(new Uint32Array(1));
  return String(value % 1_000_000).padStart(6, '0');
}

function sameText(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function message(code, chinese) {
  if (chinese) {
    return {
      subject: `1Day 登录验证码：${code}`,
      text: `你的 1Day 验证码是 ${code}，10 分钟内有效。\n\n不是你本人操作的话，忽略这封邮件即可。`,
    };
  }
  return {
    subject: `Your 1Day code: ${code}`,
    text: `Your 1Day sign-in code is ${code}. It expires in 10 minutes.\n\nIf you didn't ask for it, you can ignore this email.`,
  };
}

async function deliver(env, email, code, chinese) {
  const { subject, text } = message(code, chinese);
  if (!env.RESEND_API_KEY) {
    // Only `wrangler dev` sets EMAIL_DEV_LOG, so a missing key in production fails closed.
    if (env.EMAIL_DEV_LOG === '1') {
      console.log(JSON.stringify({ msg: 'dev email code', email, code }));
      return true;
    }
    return false;
  }
  const response = await fetch('https://api.resend.com/emails', {
    method: 'POST',
    headers: {
      authorization: `Bearer ${env.RESEND_API_KEY}`,
      'content-type': 'application/json',
    },
    body: JSON.stringify({ from: env.EMAIL_FROM, to: [email], subject, text }),
  });
  if (!response.ok) console.warn('email send failed', response.status);
  return response.ok;
}

async function startEmail(request, env) {
  if (!env.SESSION_SECRET || !env.DB) return json({ error: 'unavailable' }, 503);
  const body = await readJson(request);
  const email = normalizeEmail(body.email);
  if (!email) return json({ error: 'bad_email' }, 400);

  const now = Math.floor(Date.now() / 1000);
  const row = await env.DB.prepare(
    'SELECT sent_at, window_start, window_sends FROM email_codes WHERE email = ?'
  )
    .bind(email)
    .first();
  if (row && now - row.sent_at < RESEND_GAP_S) {
    return json({ error: 'too_soon', retryAfter: RESEND_GAP_S - (now - row.sent_at) }, 429);
  }
  const freshWindow = !row || now - row.window_start >= WINDOW_S;
  const windowStart = freshWindow ? now : row.window_start;
  const windowSends = freshWindow ? 1 : row.window_sends + 1;
  if (windowSends > MAX_SENDS_PER_WINDOW) return json({ error: 'too_many' }, 429);

  const code = sixDigits();
  await env.DB.prepare(
    `INSERT INTO email_codes (email, code_hash, expires_at, attempts, sent_at, window_start, window_sends)
     VALUES (?1, ?2, ?3, 0, ?4, ?5, ?6)
     ON CONFLICT (email) DO UPDATE SET code_hash = ?2, expires_at = ?3, attempts = 0,
       sent_at = ?4, window_start = ?5, window_sends = ?6`
  )
    .bind(email, await codeHash(email, code, env.SESSION_SECRET), now + CODE_TTL_S, now, windowStart, windowSends)
    .run();

  const sent = await deliver(env, email, code, body.language === 'zh');
  if (!sent) {
    // The mail never left, so don't make the user wait out the resend gap or leave a live code behind.
    // The daily send count stays, so a broken mailer still can't be hammered.
    await env.DB.prepare('UPDATE email_codes SET sent_at = 0, expires_at = 0 WHERE email = ?').bind(email).run();
    return json({ error: 'unavailable' }, 503);
  }
  return json({ ok: true, expiresIn: CODE_TTL_S });
}

async function verifyEmail(request, env) {
  if (!env.SESSION_SECRET || !env.DB) return json({ error: 'unavailable' }, 503);
  const body = await readJson(request);
  const email = normalizeEmail(body.email);
  const code = typeof body.code === 'string' ? body.code.trim() : '';
  if (!email || !/^\d{6}$/.test(code)) return json({ error: 'bad_request' }, 400);

  const now = Math.floor(Date.now() / 1000);
  const row = await env.DB.prepare('SELECT code_hash, expires_at, attempts FROM email_codes WHERE email = ?')
    .bind(email)
    .first();
  if (!row || row.expires_at <= now || row.attempts >= MAX_ATTEMPTS) {
    return json({ error: 'code_expired' }, 401);
  }
  if (!sameText(row.code_hash, await codeHash(email, code, env.SESSION_SECRET))) {
    await env.DB.prepare('UPDATE email_codes SET attempts = attempts + 1 WHERE email = ?').bind(email).run();
    return json({ error: 'wrong_code', attemptsLeft: MAX_ATTEMPTS - row.attempts - 1 }, 401);
  }

  // Expire the code but keep the row, so the resend limits survive a successful sign-in.
  await env.DB.prepare('UPDATE email_codes SET expires_at = 0 WHERE email = ?').bind(email).run();
  const userId = await emailUserId(email);
  const session = await issueSessionToken(userId, env.SESSION_SECRET);
  return json({ token: session.token, userId, expiresAt: session.expiresAt });
}

export const EMAIL_SIGN_IN = {
  '/auth/email/start': startEmail,
  '/auth/email/verify': verifyEmail,
};

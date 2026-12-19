const SESSION_ISSUER = 'oneday-api';
const SESSION_TTL_S = 90 * 24 * 60 * 60;

const encoder = new TextEncoder();
const decoder = new TextDecoder();

export class AuthError extends Error {
  constructor(reason) {
    super(reason);
    this.reason = reason;
  }
}

export function base64UrlEncode(bytes) {
  const data = typeof bytes === 'string' ? encoder.encode(bytes) : new Uint8Array(bytes);
  let binary = '';
  for (const byte of data) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function base64UrlDecode(text) {
  if (!/^[A-Za-z0-9_-]*$/.test(text)) throw new AuthError('malformed');
  const padded = text.replace(/-/g, '+').replace(/_/g, '/') + '='.repeat((4 - (text.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function decodeJson(part) {
  try {
    const value = JSON.parse(decoder.decode(base64UrlDecode(part)));
    if (value && typeof value === 'object' && !Array.isArray(value)) return value;
  } catch (error) {
    if (error instanceof AuthError) throw error;
  }
  throw new AuthError('malformed');
}

function splitToken(token) {
  if (typeof token !== 'string') throw new AuthError('malformed');
  const parts = token.split('.');
  if (parts.length !== 3 || parts.some((part) => part.length === 0)) {
    throw new AuthError('malformed');
  }
  return parts;
}

async function hmacKey(secret) {
  if (typeof secret !== 'string' || secret.length < 32) {
    throw new AuthError('no_session_secret');
  }
  return crypto.subtle.importKey(
    'raw',
    encoder.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign', 'verify']
  );
}

export async function issueSessionToken(userId, secret, now = Math.floor(Date.now() / 1000)) {
  const header = base64UrlEncode(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const exp = now + SESSION_TTL_S;
  const payload = base64UrlEncode(
    JSON.stringify({ iss: SESSION_ISSUER, sub: userId, iat: now, exp })
  );
  const signature = await crypto.subtle.sign(
    'HMAC',
    await hmacKey(secret),
    encoder.encode(`${header}.${payload}`)
  );
  return { token: `${header}.${payload}.${base64UrlEncode(signature)}`, expiresAt: exp };
}

export async function verifySessionToken(token, secret, now = Math.floor(Date.now() / 1000)) {
  const [headerPart, payloadPart, signaturePart] = splitToken(token);
  const header = decodeJson(headerPart);
  if (header.alg !== 'HS256') throw new AuthError('bad_alg');

  const valid = await crypto.subtle.verify(
    'HMAC',
    await hmacKey(secret),
    base64UrlDecode(signaturePart),
    encoder.encode(`${headerPart}.${payloadPart}`)
  );
  if (!valid) throw new AuthError('bad_signature');

  const claims = decodeJson(payloadPart);
  if (claims.iss !== SESSION_ISSUER) throw new AuthError('bad_issuer');
  if (typeof claims.exp !== 'number' || claims.exp <= now) throw new AuthError('expired');
  if (typeof claims.sub !== 'string' || !claims.sub) throw new AuthError('no_subject');
  return claims.sub;
}

export async function authenticateRequest(request, env, now = Math.floor(Date.now() / 1000)) {
  if (typeof env.SESSION_SECRET !== 'string' || env.SESSION_SECRET.length < 32) {
    throw new AuthError('no_session_secret');
  }
  const header = request.headers.get('authorization');
  if (!header) {
    if (env.ALLOW_ANONYMOUS === 'true') {
      return { userId: null, authenticated: false };
    }
    throw new AuthError('missing_token');
  }
  const match = /^Bearer\s+(\S+)$/i.exec(header);
  if (!match) throw new AuthError('malformed');
  const userId = await verifySessionToken(match[1], env.SESSION_SECRET, now);
  return { userId, authenticated: true };
}

export const HOUR_MS = 60 * 60 * 1000;
export const DAY_MS = 24 * HOUR_MS;

export const LIMITS = {
  authenticated: { hour: 20, day: 60 },
  anonymous: { hour: 5, day: 10 },
};

const fallbackBuckets = new Map();

function bumpMemory(bucketKey, expiresAt, now, store = fallbackBuckets) {
  const existing = store.get(bucketKey);
  const count = existing && existing.expiresAt > now ? existing.count + 1 : 1;
  store.set(bucketKey, { count, expiresAt });
  if (store.size > 5000) {
    for (const [key, entry] of store) {
      if (entry.expiresAt <= now) store.delete(key);
    }
  }
  return count;
}

export function resetMemoryRateLimits() {
  fallbackBuckets.clear();
}

export async function checkRateLimit(
  env,
  { scope, identity, authenticated, now = Date.now(), ctx, limits }
) {
  const policy = limits ?? (authenticated ? LIMITS.authenticated : LIMITS.anonymous);
  const hourBucket = Math.floor(now / HOUR_MS);
  const dayBucket = Math.floor(now / DAY_MS);
  const hourKey = `${scope}:${identity}:h:${hourBucket}`;
  const dayKey = `${scope}:${identity}:d:${dayBucket}`;
  const hourExpires = (hourBucket + 1) * HOUR_MS;
  const dayExpires = (dayBucket + 1) * DAY_MS;

  if (env?.DB) {
    const sql = `
      INSERT INTO rate_limits (bucket_key, count, expires_at)
      VALUES (?1, 1, ?2)
      ON CONFLICT (bucket_key) DO UPDATE SET
        count = CASE WHEN rate_limits.expires_at <= ?3 THEN 1 ELSE rate_limits.count + 1 END,
        expires_at = CASE WHEN rate_limits.expires_at <= ?3 THEN excluded.expires_at ELSE rate_limits.expires_at END
      RETURNING count
    `;
    const [hourRes, dayRes] = await env.DB.batch([
      env.DB.prepare(sql).bind(hourKey, hourExpires, now),
      env.DB.prepare(sql).bind(dayKey, dayExpires, now),
    ]);
    const hourCount = hourRes?.results?.[0]?.count ?? 0;
    const dayCount = dayRes?.results?.[0]?.count ?? 0;

    if (ctx?.waitUntil && Math.random() < 0.05) {
      ctx.waitUntil(
        env.DB.prepare('DELETE FROM rate_limits WHERE expires_at <= ?1')
          .bind(now)
          .run()
          .catch(() => {})
      );
    }

    return {
      limited: hourCount > policy.hour || dayCount > policy.day,
      hourCount,
      dayCount,
    };
  }

  // Fallback for local tests without a D1 binding; production binds DB in wrangler.toml.
  const hourCount = bumpMemory(hourKey, hourExpires, now);
  const dayCount = bumpMemory(dayKey, dayExpires, now);
  return {
    limited: hourCount > policy.hour || dayCount > policy.day,
    hourCount,
    dayCount,
  };
}

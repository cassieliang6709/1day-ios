(function (app) {
  const { config, data } = app;

  const DEMO_CAMPAIGN = {
    outroText: '2026 → 2027',
    watermarkText: '1Day · 2026',
    foundingSeatsTotal: 500,
  };
  const DEMO_ENTITLEMENT = { maxMembers: 6 };

  // The server may suggest any doodle in the shared iOS/Android set; the print only offers four.
  const DOODLE_FOR = { sun: 'sun', walk: 'sun', cup: 'cup', cloud: 'cloud', rain: 'cloud', cheers: 'firework', off: '' };

  async function request(path, options = {}) {
    const abort = new AbortController();
    const timer = setTimeout(() => abort.abort(), config.apiTimeoutMs);
    try {
      const response = await fetch(config.apiBase + path, { ...options, signal: abort.signal });
      if (!response.ok) throw new Error(`${path} answered ${response.status}`);
      return await response.json();
    } finally {
      clearTimeout(timer);
    }
  }

  async function withFallback(call, fallback) {
    if (config.apiMode === 'demo') return fallback;
    try {
      return await call();
    } catch (error) {
      console.info('[1Day] using the local answer:', error.message);
      return fallback;
    }
  }

  const campaign = () =>
    withFallback(async () => ({ ...DEMO_CAMPAIGN, ...(await request('/api/campaigns/ny2026')) }), DEMO_CAMPAIGN);

  const entitlement = (room) =>
    withFallback(
      async () => ({ ...DEMO_ENTITLEMENT, ...(await request(`/api/rooms/${encodeURIComponent(room)}/entitlement`)) }),
      DEMO_ENTITLEMENT
    );

  const localReaction = (mood) => ({ lines: data.LINES[mood], doodle: 'sun', fromAI: false });

  function parseReaction(body) {
    // fallback means no model saw the picture, so the server's stock line knows no more than ours does.
    if (body.fallback) throw new Error('light-reaction answered with its own fallback');
    const texts = [...new Set([body.reaction, ...(body.alternatives || [])])].filter(Boolean);
    if (!texts.length) throw new Error('light-reaction answered without text');
    return {
      lines: texts.map((text) => ({ text, icon: 'star' })),
      doodle: DOODLE_FOR[body.suggestedDoodle] ?? 'sun',
      fromAI: true,
    };
  }

  const lightReaction = ({ mood, imageBase64 }) =>
    withFallback(
      async () =>
        parseReaction(
          await request('/api/ai/light-reaction', {
            method: 'POST',
            headers: { 'content-type': 'application/json' },
            body: JSON.stringify({
              imageBase64,
              mimeType: 'image/jpeg',
              locale: 'zh-CN',
              capturedAt: new Date().toISOString(),
            }),
          })
        ),
      localReaction(mood)
    );

  app.api = { campaign, entitlement, lightReaction, localReaction };
})(window.OneDay);

const config = require('./config');
const { LINES } = require('./room');

const DEMO_CAMPAIGN = { outroText: '2026 → 2027' };
const DEMO_ENTITLEMENT = { maxMembers: 6 };

// The server may suggest any doodle in the shared iOS/Android set; the print only offers four.
const DOODLE_FOR = { sun: 'sun', walk: 'sun', cup: 'cup', cloud: 'cloud', rain: 'cloud', cheers: 'firework', off: '' };
// The Worker rejects larger frames, so sending one would only waste the visitor's data.
const MAX_IMAGE_BASE64 = 240000;

function request(path, { method = 'GET', data } = {}) {
  return new Promise((resolve, reject) => {
    wx.request({
      url: config.apiBase + path,
      method,
      data,
      timeout: config.apiTimeoutMs,
      header: { 'content-type': 'application/json' },
      success: ({ statusCode, data: body }) => {
        if (statusCode === 200) resolve(body);
        else reject(new Error(`${path} answered ${statusCode}`));
      },
      fail: ({ errMsg }) => reject(new Error(errMsg)),
    });
  });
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
  withFallback(
    async () => Object.assign({}, DEMO_CAMPAIGN, await request('/api/campaigns/ny2026')),
    DEMO_CAMPAIGN
  );

const entitlement = (room) =>
  withFallback(
    async () => Object.assign({}, DEMO_ENTITLEMENT, await request(`/api/rooms/${encodeURIComponent(room)}/entitlement`)),
    DEMO_ENTITLEMENT
  );

const localReaction = (kind) => ({ lines: LINES[kind], doodle: 'firework', fromAI: false });

function parseReaction(body) {
  // fallback means no model saw the picture, so the server's stock line knows no more than ours does.
  if (body.fallback) throw new Error('light-reaction answered with its own fallback');
  const texts = [...new Set([body.reaction].concat(body.alternatives || []))].filter(Boolean);
  if (!texts.length) throw new Error('light-reaction answered without text');
  const doodle = DOODLE_FOR[body.suggestedDoodle];
  return {
    lines: texts.map((text) => ({ text, icon: 'star' })),
    doodle: doodle === undefined ? 'sun' : doodle,
    fromAI: true,
  };
}

const shrink = (src) =>
  new Promise((resolve, reject) => {
    wx.compressImage({
      src,
      quality: 60,
      compressedWidth: 384,
      success: ({ tempFilePath }) => resolve(tempFilePath),
      fail: ({ errMsg }) => reject(new Error(errMsg)),
    });
  });

const readBase64 = (filePath) =>
  new Promise((resolve, reject) => {
    wx.getFileSystemManager().readFile({
      filePath,
      encoding: 'base64',
      success: ({ data }) => resolve(data),
      fail: ({ errMsg }) => reject(new Error(errMsg)),
    });
  });

const lightReaction = (src) =>
  withFallback(async () => {
    const imageBase64 = await readBase64(await shrink(src));
    if (imageBase64.length > MAX_IMAGE_BASE64) throw new Error('frame is too large to send');
    return parseReaction(
      await request('/api/ai/light-reaction', {
        method: 'POST',
        data: { imageBase64, mimeType: 'image/jpeg', locale: 'zh-CN', capturedAt: new Date().toISOString() },
      })
    );
  }, localReaction('picked'));

module.exports = { campaign, entitlement, lightReaction, localReaction };

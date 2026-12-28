const config = require('./config');

const photo = (name) => `/assets/photo-${name}.jpg`;
const thumb = (name) => `/assets/thumb-${name}.jpg`;

const FRIENDS = [
  { id: 'linxi', name: '林夕', src: photo('coffee'), thumb: thumb('coffee'), sound: '冰块叮当声', doodle: 'spark', left: 74, top: 24, size: 30 },
  { id: 'xiaolu', name: '小鹿', src: photo('park'), thumb: thumb('park'), sound: '梧桐叶沙沙声', doodle: 'paws', left: 78, top: 78, size: 32 },
  { id: 'ali', name: '阿梨', src: photo('dinner'), thumb: thumb('dinner'), sound: '拉面碰杯声', doodle: 'burst', left: 52, top: 15, size: 42 },
  { id: 'zhouzhou', name: '周周', src: photo('selfie'), thumb: thumb('selfie'), sound: '屋里哼歌声', doodle: 'cloud', left: 84, top: 17, size: 26 },
  { id: 'migao', name: '米糕', src: photo('night'), thumb: thumb('night'), sound: '雨打伞面声', doodle: 'moon', left: 74, top: 32, size: 27 },
];
const EMPTY_CELL = { id: 'me', name: '你', src: '', videoSrc: '', savedAt: 0 };
const SAMPLE = { src: photo('sunset'), videoSrc: '', sound: '窗外电车声' };

const LINES = {
  sample: [
    { text: '百叶窗漏了一杯晚霞', icon: 'blinds' },
    { text: '窗台陶杯陪你看日落', icon: 'mug' },
    { text: '橘子光落进最后三天', icon: 'dusk' },
  ],
  picked: [
    { text: '今天的光留给明年', icon: 'star' },
    { text: '跨年前再按一次快门', icon: 'dusk' },
    { text: '两秒刚好装下今天', icon: 'mug' },
  ],
};

const storageKey = (room) => `ny2026.clip.${room}`;

// A name like 100%好运 is not valid percent-encoding, and decodeURIComponent throws on it.
function decode(value) {
  try {
    return decodeURIComponent(value);
  } catch (error) {
    return value;
  }
}

function parseInvite({ room = '', by = '' }) {
  const code = decode(room).toUpperCase();
  const inviter = Array.from(decode(by).trim()).slice(0, 8).join('');
  return {
    room: /^[A-Z0-9]{4,12}$/.test(code) ? code : config.defaultRoom,
    inviter: inviter || config.defaultInviter,
  };
}

const isPackaged = (path) => path.startsWith('/assets/');

// The clip as it can be shown right now. It may hold temporary paths, which die with the session and are never stored.
const sessionClips = {};

// Resolves to '' when the file could not be saved, usually because the quota is full.
function keepFile(tempFilePath) {
  if (!tempFilePath || isPackaged(tempFilePath)) return Promise.resolve(tempFilePath);
  return new Promise((resolve) => {
    wx.getFileSystemManager().saveFile({
      tempFilePath,
      success: ({ savedFilePath }) => resolve(savedFilePath),
      fail: () => resolve(''),
    });
  });
}

function dropFiles({ src = '', videoSrc = '' }) {
  const saved = [src, videoSrc].filter((path) => path && !isPackaged(path));
  saved.forEach((filePath) => {
    wx.getFileSystemManager().removeSavedFile({
      filePath,
      fail: ({ errMsg }) => console.info('[1Day] could not remove an old clip:', errMsg),
    });
  });
}

async function saveMine(room, picked) {
  const clip = Object.assign({}, picked, { savedAt: Date.now() });
  const key = storageKey(room);
  // Old files go first: saved files share a small quota, and the new ones may need their space.
  dropFiles(sessionClips[room] || wx.getStorageSync(key) || {});
  wx.removeStorageSync(key);

  const [src, videoSrc] = await Promise.all([keepFile(clip.src), keepFile(clip.videoSrc)]);
  sessionClips[room] = Object.assign({}, clip, { src: src || clip.src, videoSrc: videoSrc || clip.videoSrc });
  if (!src && !videoSrc) return;
  try {
    wx.setStorageSync(key, Object.assign({}, clip, { src, videoSrc }));
  } catch (error) {
    // saveFile has already moved the temporary files, so asking the visitor to retry would lose the clip.
    console.info('[1Day] the clip lasts for this session only:', error.message);
  }
}

function cellsOf(room, maxMembers) {
  const saved = sessionClips[room] || wx.getStorageSync(storageKey(room));
  const mine = saved
    ? Object.assign({}, saved, { id: 'me', name: '我', left: 74, top: 24, size: 32 })
    : EMPTY_CELL;
  return FRIENDS.slice(0, maxMembers - 1)
    .concat(mine)
    // Some Android albums return a video without a cover frame, so src alone does not mean "filled".
    .map((cell) => Object.assign({ filled: Boolean(cell.src || cell.videoSrc) }, cell));
}

module.exports = { LINES, SAMPLE, parseInvite, saveMine, cellsOf };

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
const EMPTY_CELL = { id: 'me', name: '你', src: '' };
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

function parseInvite({ room = '', by = '' }) {
  const code = decodeURIComponent(room).toUpperCase();
  const inviter = Array.from(decodeURIComponent(by).trim()).slice(0, 8).join('');
  return {
    room: /^[A-Z0-9]{4,12}$/.test(code) ? code : config.defaultRoom,
    inviter: inviter || config.defaultInviter,
  };
}

function keepFile(tempFilePath) {
  // Temporary paths die with the session; packaged sample photos are not temporary and cannot be saved.
  if (!tempFilePath || tempFilePath.startsWith('/assets/')) return Promise.resolve(tempFilePath);
  return new Promise((resolve) => {
    wx.getFileSystemManager().saveFile({
      tempFilePath,
      success: ({ savedFilePath }) => resolve(savedFilePath),
      fail: () => resolve(tempFilePath),
    });
  });
}

async function saveMine(room, clip) {
  const [src, videoSrc] = await Promise.all([keepFile(clip.src), keepFile(clip.videoSrc)]);
  wx.setStorageSync(storageKey(room), Object.assign({}, clip, { src, videoSrc }));
}

function cellsOf(room, maxMembers) {
  const saved = wx.getStorageSync(storageKey(room));
  const mine = saved
    ? Object.assign({}, saved, { id: 'me', name: '我', left: 74, top: 24, size: 32 })
    : EMPTY_CELL;
  return FRIENDS.slice(0, maxMembers - 1).concat(mine);
}

module.exports = { LINES, SAMPLE, parseInvite, saveMine, cellsOf };

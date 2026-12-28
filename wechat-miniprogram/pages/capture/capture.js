const api = require('../../utils/api');
const { SAMPLE, parseInvite, saveMine } = require('../../utils/room');

const CLIP_MS = 2000;
const CLIP_SECONDS = CLIP_MS / 1000;

Page({
  data: {
    room: '',
    facing: 'back',
    cameraDenied: false,
    recording: false,
    brushes: [
      { doodle: 'firework', label: '烟花' },
      { doodle: 'sun', label: '太阳' },
      { doodle: 'cup', label: '咖啡' },
      { doodle: 'cloud', label: '云朵' },
    ],
    picture: null,
    doodle: '',
    lines: [],
    lineAt: 0,
    fromAI: false,
    saving: false,
  },

  onLoad(query) {
    this.setData({ room: parseInvite(query).room });
  },
  onUnload() {
    clearTimeout(this.stopTimer);
  },

  onCameraError() {
    this.setData({ cameraDenied: true });
  },
  openSetting() {
    wx.openSetting({
      success: ({ authSetting }) => this.setData({ cameraDenied: !authSetting['scope.camera'] }),
    });
  },
  flip() {
    this.setData({ facing: this.data.facing === 'back' ? 'front' : 'back' });
  },

  shoot() {
    if (this.data.recording) return;
    this.camera = wx.createCameraContext();
    this.setData({ recording: true });
    this.camera.startRecord({
      success: () => {
        this.stopTimer = setTimeout(() => this.stop(), CLIP_MS);
      },
      // Some devices refuse to record while the microphone is taken; a still frame keeps the flow alive.
      fail: () => this.takePhoto(),
    });
  },
  stop() {
    this.camera.stopRecord({
      compressed: true,
      success: ({ tempThumbPath, tempVideoPath }) =>
        this.develop({ src: tempThumbPath, videoSrc: tempVideoPath, sound: '你的原声' }),
      fail: () => this.takePhoto(),
    });
  },
  takePhoto() {
    this.camera.takePhoto({
      quality: 'high',
      success: ({ tempImagePath }) => this.develop({ src: tempImagePath, videoSrc: '', sound: '安静的一格' }),
      fail: () => {
        this.setData({ recording: false });
        wx.showToast({ title: '没拍到，再按一次', icon: 'none' });
      },
    });
  },

  pickFromAlbum() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image', 'video'],
      sourceType: ['album'],
      success: ({ tempFiles: [file] }) => {
        const isVideo = file.fileType === 'video';
        this.develop({
          src: isVideo ? file.thumbTempFilePath : file.tempFilePath,
          videoSrc: isVideo ? file.tempFilePath : '',
          sound: isVideo ? '你的原声' : '安静的一格',
        });
      },
    });
  },

  useSample() {
    this.showPrint(SAMPLE, api.localReaction('sample'));
  },

  async develop(picture) {
    this.showPrint(picture, api.localReaction('picked'));
    const reaction = await api.lightReaction(picture.src);
    // The server answer arrives late; it must not overwrite a line or doodle the visitor already chose.
    if (reaction.fromAI && this.data.picture === picture && !this.touched) this.setData(this.reactionData(reaction));
  },
  showPrint(picture, reaction) {
    this.touched = false;
    this.setData(Object.assign({ picture, recording: false }, this.reactionData(reaction)));
  },
  reactionData: ({ lines, doodle, fromAI }) => ({ lines, doodle, fromAI, lineAt: 0 }),

  // Longer album videos still count as two seconds.
  keepShort({ detail }) {
    if (detail.currentTime >= CLIP_SECONDS) wx.createVideoContext('clip').seek(0);
  },

  pickDoodle({ currentTarget }) {
    this.touched = true;
    const { doodle } = currentTarget.dataset;
    this.setData({ doodle: doodle === this.data.doodle ? '' : doodle });
  },
  nextLine() {
    this.touched = true;
    this.setData({ lineAt: (this.data.lineAt + 1) % this.data.lines.length });
  },
  retake() {
    this.setData({ picture: null });
  },

  async commit() {
    if (this.data.saving) return;
    this.setData({ saving: true });
    const { room, picture, doodle, lines, lineAt } = this.data;
    await saveMine(room, Object.assign({}, picture, { doodle, line: lines[lineAt] }));
    wx.navigateBack();
  },
});

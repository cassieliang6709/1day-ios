const api = require('../../utils/api');
const pen = require('../../utils/pen');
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
  onHide() {
    this.cancelRecording();
  },
  onUnload() {
    this.cancelRecording();
  },

  onCameraError() {
    this.cancelRecording();
    this.setData({ cameraDenied: true });
  },
  openSetting() {
    wx.openSetting({
      success: ({ authSetting }) => this.setData({ cameraDenied: !authSetting['scope.camera'] }),
    });
  },
  flip() {
    if (this.data.recording) return;
    this.setData({ facing: this.data.facing === 'back' ? 'front' : 'back' });
  },

  // Camera callbacks arrive late. Each shot has its own number, and a callback whose number is stale does nothing.
  shoot() {
    if (this.data.recording) return;
    const shot = this.newShot();
    this.camera = wx.createCameraContext();
    this.setData({ recording: true });
    this.camera.startRecord({
      success: () => {
        if (shot === this.shot) this.stopTimer = setTimeout(() => this.stop(shot), CLIP_MS);
        else this.abandonRecording();
      },
      // Some devices refuse to record while the microphone is taken; a still frame keeps the flow alive.
      fail: () => this.takePhoto(shot),
    });
  },
  newShot() {
    this.shot = (this.shot || 0) + 1;
    return this.shot;
  },
  stop(shot) {
    this.camera.stopRecord({
      compressed: true,
      success: ({ tempThumbPath, tempVideoPath }) => {
        if (shot === this.shot) this.develop({ src: tempThumbPath, videoSrc: tempVideoPath, sound: '你的原声' });
      },
      fail: () => this.takePhoto(shot),
    });
  },
  takePhoto(shot) {
    if (shot !== this.shot) return;
    this.camera.takePhoto({
      quality: 'high',
      success: ({ tempImagePath }) => {
        if (shot === this.shot) this.develop({ src: tempImagePath, videoSrc: '', sound: '安静的一格' });
      },
      fail: () => {
        if (shot === this.shot) this.missShot();
      },
    });
  },
  missShot() {
    this.setData({ recording: false });
    wx.showToast({ title: '没拍到，再按一次', icon: 'none' });
  },
  cancelRecording() {
    if (!this.data.recording) return;
    this.newShot();
    clearTimeout(this.stopTimer);
    this.abandonRecording();
    this.setData({ recording: false });
  },
  abandonRecording() {
    this.camera.stopRecord({
      fail: ({ errMsg }) => console.info('[1Day] recording had already stopped:', errMsg),
    });
  },

  pickFromAlbum() {
    if (this.data.recording) return;
    wx.chooseMedia({
      count: 1,
      mediaType: ['image', 'video'],
      sourceType: ['album'],
      success: ({ tempFiles: [file] }) => {
        if (file) this.develop(this.pictureOf(file));
      },
    });
  },
  pictureOf({ fileType, tempFilePath, thumbTempFilePath }) {
    if (fileType === 'video') return { src: thumbTempFilePath || '', videoSrc: tempFilePath, sound: '你的原声' };
    return { src: tempFilePath, videoSrc: '', sound: '安静的一格' };
  },

  useSample() {
    if (this.data.recording) return;
    this.showPrint(SAMPLE, api.localReaction('sample'));
  },

  async develop(picture) {
    const print = this.showPrint(picture, api.localReaction('picked'));
    const reaction = await api.lightReaction(picture.src);
    // The server answer arrives late; it must not overwrite a line or doodle the visitor already chose.
    if (reaction.fromAI && this.print === print && !this.touched) this.setData(this.reactionData(reaction));
  },
  showPrint(picture, reaction) {
    this.touched = false;
    // A number, not the picture object: setData copies what it is given, so identity cannot be compared.
    this.print = (this.print || 0) + 1;
    this.setData(Object.assign({ picture, recording: false }, this.reactionData(reaction)));
    return this.print;
  },
  reactionData: ({ lines, doodle, fromAI }) => ({
    lines: lines.map((line) => pen.write(line, fromAI)),
    doodle,
    fromAI,
    lineAt: 0,
  }),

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
    this.print += 1;
    this.setData({ picture: null });
  },

  async commit() {
    if (this.data.saving) return;
    this.setData({ saving: true });
    const { room, picture, doodle, lines, lineAt } = this.data;
    try {
      await saveMine(room, Object.assign({}, picture, { doodle, line: lines[lineAt] }));
      // Opened directly, this page has nothing behind it.
      wx.navigateBack({ fail: () => wx.redirectTo({ url: `/pages/reel/reel?room=${room}` }) });
    } catch (error) {
      console.info('[1Day] could not save the clip:', error.message);
      wx.showToast({ title: '没存上，再点一次', icon: 'none' });
    } finally {
      this.setData({ saving: false });
    }
  },
});

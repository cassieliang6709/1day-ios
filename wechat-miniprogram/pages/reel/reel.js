const api = require('../../utils/api');
const config = require('../../utils/config');
const { cellsOf, parseInvite } = require('../../utils/room');

const CLIP_MS = 2000;
const OUTRO_MS = 3000;
const TIMELINE_SCENE = 1154;
const DOODLE_CYCLE = ['firework', 'sun', 'cup', 'cloud'];

Page({
  data: {
    room: '',
    inviter: '',
    maxMembers: 6,
    cells: [],
    at: 0,
    playing: true,
    joined: false,
    outro: '2026 → 2027',
    // Moments opens a shared page in a preview where navigation and the clipboard are disabled.
    preview: false,
  },

  onLoad(query) {
    this.setData(
      Object.assign(parseInvite(query), {
        preview: wx.getEnterOptionsSync().scene === TIMELINE_SCENE,
      })
    );
    if (!this.data.preview) {
      wx.showShareMenu({
        menus: ['shareAppMessage', 'shareTimeline'],
        fail: ({ errMsg }) => console.info('[1Day] no share menu:', errMsg),
      });
    }
    this.loadRemote();
  },

  onShow() {
    this.refresh();
    this.schedule();
  },
  onHide() {
    clearTimeout(this.timer);
  },
  onUnload() {
    clearTimeout(this.timer);
  },

  async loadRemote() {
    const [campaign, entitlement] = await Promise.all([api.campaign(), api.entitlement(this.data.room)]);
    this.setData({ outro: campaign.outroText, maxMembers: entitlement.maxMembers });
    this.refresh();
  },

  refresh() {
    const cells = cellsOf(this.data.room, this.data.maxMembers);
    const mine = cells[cells.length - 1];
    // On the first draw there is nothing to compare with, so a saved clip does not steal the opening.
    const hasNewClip = this.mineSavedAt !== undefined && mine.savedAt !== this.mineSavedAt;
    this.mineSavedAt = mine.savedAt;
    this.setData({
      cells,
      joined: mine.filled,
      at: hasNewClip ? cells.length - 1 : Math.min(this.data.at, cells.length),
    });
  },

  schedule() {
    clearTimeout(this.timer);
    if (!this.data.playing) return;
    const { at, cells } = this.data;
    this.timer = setTimeout(
      () => {
        this.setData({ at: (at + 1) % (cells.length + 1) });
        this.schedule();
      },
      at === cells.length ? OUTRO_MS : CLIP_MS
    );
  },

  togglePlay() {
    this.setData({ playing: !this.data.playing });
    this.schedule();
  },

  tapMember({ currentTarget }) {
    const { index } = currentTarget.dataset;
    const cell = this.data.cells[index];
    if (index === this.data.at && cell.filled) {
      const next = DOODLE_CYCLE[(DOODLE_CYCLE.indexOf(cell.doodle) + 1) % DOODLE_CYCLE.length];
      this.setData({ [`cells[${index}].doodle`]: next });
    }
    this.setData({ at: index });
    this.schedule();
  },

  goCapture() {
    wx.navigateTo({ url: `/pages/capture/capture?room=${this.data.room}` });
  },

  copyAppLink() {
    // getDeviceInfo needs base library 2.20.1; older WeChat only has the combined call.
    const { platform } = wx.getDeviceInfo ? wx.getDeviceInfo() : wx.getSystemInfoSync();
    wx.setClipboardData({
      data: platform === 'ios' ? config.appStoreUrl : config.androidUrl,
      success: () => wx.showToast({ title: '链接已复制，去浏览器打开', icon: 'none' }),
      fail: () => wx.showToast({ title: '没复制上，再点一次', icon: 'none' }),
    });
  },

  shareQuery() {
    return `room=${this.data.room}&by=${encodeURIComponent(this.data.inviter)}`;
  },

  onShareAppMessage() {
    return {
      title: '2026 最后 3 天，给你留了一格',
      path: `/pages/reel/reel?${this.shareQuery()}`,
      imageUrl: '/assets/share-card.jpg',
    };
  },

  onShareTimeline() {
    return {
      title: '2026 最后 3 天，每人 2 秒凑一支跨年胶卷',
      query: this.shareQuery(),
      imageUrl: '/assets/share-square.jpg',
    };
  },
});

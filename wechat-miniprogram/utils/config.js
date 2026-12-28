module.exports = {
  apiBase: 'https://auth.liangyue.site',
  // 'demo' never touches the network. 'auto' tries the server first and falls back to the same local
  // answers. Switch only after the domain and the AI category are approved (see README.md).
  apiMode: 'demo',
  apiTimeoutMs: 2500,
  // The Worker gives the vision model 7 s. The visitor already sees a local line, so waiting costs nothing.
  reactionTimeoutMs: 8000,
  defaultRoom: '1228',
  defaultInviter: '小鹿',
  appStoreUrl: 'https://apps.apple.com/app/id6794565199',
  androidUrl: 'https://dl.cassieliang.com/android/1day-android-0.1.0.apk',
};

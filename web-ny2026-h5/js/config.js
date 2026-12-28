window.OneDay = window.OneDay || {};

window.OneDay.config = {
  apiBase: 'https://auth.liangyue.site',
  // 'demo' never touches the network. Switch to 'auto' once the API is deployed with CORS for this
  // origin: every call then tries the server first and falls back to the same local answers.
  // The browser itself logs each failed request to the console, which is why 'auto' is not the default.
  apiMode: 'demo',
  apiTimeoutMs: 2500,
  // The Worker gives the vision model 7 s. The visitor already sees a local line, so waiting costs nothing.
  reactionTimeoutMs: 8000,
  defaultRoom: '1228',
  defaultInviter: '小鹿',
  appStoreUrl: 'https://apps.apple.com/app/id6794565199',
  androidUrl: 'https://dl.cassieliang.com/android/1day-android-0.1.0.apk',
};

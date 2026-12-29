// A browser stand-in for the mini program runtime: compiles WXML, runs Page(), and stubs wx.
// It proves logic and bindings, not how WeChat itself lays out or records.
window.startMiniProgram = function ({ modules, wxml, css, options }) {
  const calls = (window.calls = []);
  const store = (window.store = { ...options.store });
  const note = (name, value) => calls.push([name, value]);
  const fail = (callbacks, errMsg) => callbacks.fail?.({ errMsg });
  const later = (action, ms = 5) => setTimeout(action, ms);

  const REPLIES = {
    'light-reaction': options.reaction ?? { reaction: '灯牌把雨夜照暖了', suggestedDoodle: 'cloud' },
    entitlement: options.entitlement ?? { maxMembers: 6 },
    ny2026: { outroText: '2026 → 2027' },
  };
  function request(call) {
    note('request', { url: call.url, timeout: call.timeout });
    const reply = REPLIES[call.url.split('/').pop()];
    later(() => {
      if (options.api === 'ok') call.success({ statusCode: 200, data: reply });
      else if (options.api === '401') call.success({ statusCode: 401, data: {} });
      else fail(call, 'request:fail url not in domain list');
    });
  }

  const camera = {
    startRecord: (call) => (options.recordFails ? fail(call, 'no microphone') : call.success({})),
    stopRecord(call) {
      note('stopRecord');
      const { recorded = { tempThumbPath: '/assets/photo-night.jpg', tempVideoPath: '' } } = options;
      call.success?.(recorded);
    },
    takePhoto(call) {
      note('takePhoto');
      call.success({ tempImagePath: '/assets/photo-park.jpg' });
    },
  };

  let savedFiles = 0;
  const files = {
    saveFile(call) {
      note('saveFile', call.tempFilePath);
      if (options.saveFails) fail(call, 'quota');
      else call.success({ savedFilePath: `saved-${++savedFiles}` });
    },
    removeSavedFile: ({ filePath }) => note('removeSavedFile', filePath),
    readFile: (call) => call.success({ data: 'AAAA' }),
  };

  window.wx = {
    request,
    getEnterOptionsSync: () => ({ scene: options.scene ?? 1007 }),
    showShareMenu: () => note('showShareMenu'),
    getSystemInfoSync: () => ({ platform: 'android' }),
    setClipboardData(call) {
      note('clipboard', call.data);
      if (options.clipboardFails) fail(call, 'privacy refused');
      else call.success();
    },
    showToast: ({ title }) => note('toast', title),
    getStorageSync(key) {
      if (options.storageBroken && window.current === 'capture') throw new Error('storage is broken');
      return store[key] || '';
    },
    setStorageSync(key, value) {
      if (options.storageFails) throw new Error('storage is full');
      store[key] = structuredClone(value);
    },
    removeStorageSync: (key) => delete store[key],
    navigateTo: ({ url }) => mount('capture', Object.fromEntries(new URLSearchParams(url.split('?')[1]))),
    redirectTo: ({ url }) => note('redirectTo', url),
    navigateBack(call = {}) {
      if (options.noPageBehind) fail(call, 'cannot navigate back at first page');
      else mount('reel');
    },
    getFileSystemManager: () => files,
    compressImage: (call) => call.success({ tempFilePath: call.src }),
    createVideoContext: () => ({ seek() {} }),
    createCameraContext: () => camera,
    openSetting: (call) => call.success({ authSetting: { 'scope.camera': true } }),
    chooseMedia: (call) =>
      call.success({ tempFiles: options.picked ?? [{ fileType: 'image', tempFilePath: '/assets/photo-dinner.jpg' }] }),
  };
  if (!options.oldLibrary) window.wx.getDeviceInfo = () => ({ platform: 'ios' });

  const loaded = {};
  let definition;
  function load(id) {
    if (loaded[id]) return loaded[id].exports;
    const module = (loaded[id] = { exports: {} });
    const requireFrom = (relative) => load(new URL(relative, `http://x/${id}`).pathname.slice(1));
    new Function('require', 'module', 'Page', modules[id])(requireFrom, module, (page) => (definition = page));
    return module.exports;
  }
  window.requireModule = load;

  function evaluate(source, scope) {
    const run = (code) => new Function('scope', `with (scope) { return (${code}) }`)(scope);
    const whole = source.match(/^\{\{((?:(?!\}\}).)+)\}\}$/);
    if (whole) return run(whole[1]);
    return source.replace(/\{\{(.+?)\}\}/g, (_, code) => run(code));
  }

  function build(parent, scope, out) {
    let matched = false;
    for (const node of parent.childNodes) {
      if (node.nodeType === Node.TEXT_NODE) {
        if (node.data.trim()) out.append(String(evaluate(node.data, scope)));
        continue;
      }
      if (node.nodeType !== Node.ELEMENT_NODE) continue;
      const isChained = node.hasAttribute('wx:else') || node.hasAttribute('wx:elif');
      if (isChained && matched) continue;
      if (node.hasAttribute('wx:elif')) {
        matched = Boolean(evaluate(node.getAttribute('wx:elif'), scope));
        if (!matched) continue;
      } else if (node.hasAttribute('wx:if')) {
        matched = Boolean(evaluate(node.getAttribute('wx:if'), scope));
        if (!matched) continue;
      }
      const list = node.getAttribute('wx:for');
      const items = list ? evaluate(list, scope) : [undefined];
      items.forEach((item, index) => {
        const inner = list ? { ...scope, item, index } : scope;
        if (node.tagName === 'block') build(node, inner, out);
        else out.append(element(node, inner));
      });
    }
  }

  function element(node, scope) {
    const page = window.page;
    const native = ['button', 'video'].includes(node.tagName);
    const el = document.createElement(native ? node.tagName : `wx-${node.tagName}`);
    const dataset = {};
    for (const { name, value: source } of node.attributes) {
      const value = evaluate(source, scope);
      if (name.startsWith('wx:')) continue;
      if (name.startsWith('data-')) dataset[name.slice(5)] = value;
      else if (name.startsWith('bind')) {
        if (typeof page[value] !== 'function') throw new Error(`no handler named ${value}`);
        if (name === 'bindtap') el.onclick = () => page[value]({ currentTarget: { dataset }, detail: {} });
      } else if (name === 'disabled') el.toggleAttribute('disabled', Boolean(value));
      else if (name === 'src') showSource(el, node, value);
      else if (name === 'style') el.setAttribute(name, value.replace(/([\d.]+)rpx/g, (_, size) => `${size / 7.5}vw`));
      else el.setAttribute(name, value);
    }
    build(node, scope, el);
    return el;
  }

  function showSource(el, node, value) {
    if (!value || /undefined|null/.test(value)) throw new Error(`<${node.tagName}> has no usable src: "${value}"`);
    el.dataset.src = value;
    if (node.tagName !== 'image' || !value.startsWith('/assets/')) return;
    el.style.background = `url(${value}) center / ${node.getAttribute('mode') === 'aspectFill' ? 'cover' : '100% 100%'}`;
  }

  // WXML allows bare attributes and "<" inside expressions; the XML parser used here does not.
  function parse(source) {
    const xml = source
      .replace(/"[^"]*"/g, (quoted) => quoted.replace(/</g, '&lt;').replace(/&&/g, '&amp;&amp;'))
      .replace(/<[a-z](?:"[^"]*"|[^">])*>/g, (tag) =>
        tag.replace(/("[^"]*")|\s([a-z:]+)(?=[\s>])/g, (_, quoted, bare) => quoted ?? ` ${bare}="true"`)
      );
    const tree = new DOMParser().parseFromString(`<root xmlns:wx="wx">${xml}</root>`, 'text/xml');
    const problem = tree.querySelector('parsererror');
    if (problem) throw new Error(problem.textContent);
    return tree.documentElement;
  }
  const trees = Object.fromEntries(Object.entries(wxml).map(([name, source]) => [name, parse(source)]));

  const pages = {};
  function render() {
    const root = document.querySelector('#root');
    root.replaceChildren();
    build(trees[window.current], window.page.data, root);
  }

  function assign(data, key, value) {
    if (value === undefined) throw new Error(`setData received undefined for ${key}`);
    const parts = key.replace(/\[(\d+)\]/g, '.$1').split('.');
    const last = parts.pop();
    // WeChat copies data on its way into the page, so identity with the original object is lost.
    parts.reduce((target, part) => target[part], data)[last] = structuredClone(value);
  }

  function create(name, query) {
    delete loaded[`pages/${name}/${name}`];
    load(`pages/${name}/${name}`);
    const page = { ...definition, data: structuredClone(definition.data) };
    page.setData = (changes) => {
      for (const [key, value] of Object.entries(changes)) assign(page.data, key, value);
      if (window.page === page) render();
    };
    pages[name] = page;
    window.page = page;
    window.current = name;
    page.onLoad?.(query);
    return page;
  }

  function mount(name, query) {
    if (window.current === 'reel') window.page.onHide?.();
    if (window.current === 'capture') window.page.onUnload?.();
    document.querySelector('style').textContent = css[name];
    if (query) create(name, query);
    window.page = pages[name];
    window.current = name;
    window.page.onShow?.();
    render();
  }

  mount(options.startOn ?? 'reel', options.query ?? { room: '1228', by: encodeURIComponent('阿岳') });
};

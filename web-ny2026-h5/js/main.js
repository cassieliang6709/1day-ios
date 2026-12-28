(function (app) {
  const $ = (selector) => document.querySelector(selector);
  const { api, config, data, dom, doodles, media, poster, print, reel, sheets } = app;
  const inWeChat = /MicroMessenger/i.test(navigator.userAgent);

  const EMPTY_CELL = { id: 'me', name: '你', src: '' };
  const room = { code: '', inviter: '', maxMembers: 6, mine: null, outro: '', watermark: '' };

  function readInvite() {
    const params = new URLSearchParams(location.search);
    const code = (params.get('room') || '').toUpperCase();
    room.code = /^[A-Z0-9]{4,12}$/.test(code) ? code : config.defaultRoom;
    // WeChat appends its own from=singlemessage to shared links, so the inviter travels as "by".
    room.inviter = [...(params.get('by') || '').trim()].slice(0, 8).join('') || config.defaultInviter;
    $('#room').textContent = room.code;
    $('#inviter').textContent = room.inviter;
  }

  const cells = () => [...data.FRIENDS.slice(0, room.maxMembers - 1), room.mine || EMPTY_CELL];

  function drawActions() {
    document.body.classList.toggle('joined', Boolean(room.mine));
  }

  function join(clip) {
    const replaced = room.mine;
    room.mine = { ...clip, id: 'me', name: '我', zoom: 1.4, doodleAt: [0.72, 0.24, 0.3] };
    const all = cells();
    reel.setCells(all, all.length - 1);
    media.release(replaced);
    reel.setPlaying(true);
    drawActions();
    scrollTo({ top: 0, behavior: 'smooth' });
    sheets.toast(`${all.length}/${all.length} 凑齐了`);
  }

  function today() {
    const now = new Date();
    const pad = (n) => String(n).padStart(2, '0');
    return `${now.getFullYear()}.${pad(now.getMonth() + 1)}.${pad(now.getDate())}`;
  }

  async function makePoster() {
    const button = $('#make-poster');
    button.disabled = true;
    try {
      const url = await poster.render({
        room: room.code,
        cells: cells(),
        outro: room.outro,
        watermark: room.watermark,
        line: room.mine.line,
        date: today(),
      });
      $('#poster-image').src = url;
      $('#poster-save').href = url;
      sheets.open('#poster');
    } catch (error) {
      console.info('[1Day] poster failed:', error.message);
      sheets.toast('相纸没冲出来，再点一次');
    } finally {
      button.disabled = false;
    }
  }

  // Older WeChat WebViews refuse the async clipboard; a selected input still copies there.
  function copyBySelection(text) {
    const input = dom.el('input');
    input.value = text;
    // readOnly keeps the iOS keyboard down, and iOS ignores select() without an explicit range.
    input.readOnly = true;
    document.body.append(input);
    input.focus({ preventScroll: true });
    input.setSelectionRange(0, text.length);
    const copied = document.execCommand('copy');
    input.remove();
    return copied;
  }

  async function copy(text) {
    let copied = true;
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      copied = copyBySelection(text);
    }
    sheets.toast(copied ? '链接已复制' : '没复制上，用右上角菜单试试');
  }

  function invite() {
    const url = new URL(location.href);
    url.search = new URLSearchParams({ room: room.code, by: room.inviter }).toString();
    copy(url.href);
  }

  function openStore(event) {
    if (!inWeChat) return;
    event.preventDefault();
    $('#copy-store').dataset.url = event.currentTarget.href;
    sheets.open('#browser');
  }

  function pickFile(event) {
    const [file] = event.target.files;
    // Reset first: picking the same photo twice would otherwise not fire change again.
    event.target.value = '';
    if (file) print.openFile(file);
  }

  const RESERVED_KEY = 'oneday.ny2026.founding';
  function drawReserve(reserved) {
    $('#reserve').textContent = reserved ? '已记下' : '预约';
    $('#reserve').setAttribute('aria-pressed', String(reserved));
  }
  function reserve() {
    localStorage.setItem(RESERVED_KEY, '1');
    drawReserve(true);
    sheets.toast('记在这台手机了，开售后在 App 内购买');
  }

  function bind() {
    document.querySelectorAll('input[type=file]').forEach((input) => {
      input.onchange = pickFile;
    });
    document.querySelectorAll('[data-sample]').forEach((button) => {
      button.onclick = print.openSample;
    });
    $('#make-poster').onclick = makePoster;
    $('#invite').onclick = invite;
    $('#reserve').onclick = reserve;
    $('#ios').href = config.appStoreUrl;
    $('#android').href = config.androidUrl;
    $('#ios').onclick = openStore;
    $('#android').onclick = openStore;
    $('#copy-store').onclick = (event) => copy(event.currentTarget.dataset.url);
    print.onCommit = join;
  }

  function useCampaign({ outroText, watermarkText, foundingSeatsTotal }) {
    room.outro = outroText;
    room.watermark = watermarkText;
    reel.setOutro(outroText);
    $('#seats').textContent = foundingSeatsTotal;
  }

  async function start() {
    readInvite();
    bind();
    drawReserve(localStorage.getItem(RESERVED_KEY) === '1');
    dom.fill($('#mascot'), doodles.drawing('mascot'));
    dom.fill($('#roll'), doodles.drawing('roll'));
    document.body.classList.toggle('wechat', inWeChat);
    reel.setCells(cells());
    reel.setPlaying(!matchMedia('(prefers-reduced-motion: reduce)').matches);

    const [campaign, entitlement] = await Promise.all([api.campaign(), api.entitlement(room.code)]);
    useCampaign(campaign);
    if (entitlement.maxMembers !== room.maxMembers) {
      room.maxMembers = entitlement.maxMembers;
      reel.setCells(cells());
    }
  }

  start();
})(window.OneDay);

(function (app) {
  const $ = (selector) => document.querySelector(selector);
  const { doodles } = app;
  const CLIP_MS = 2000;
  const OUTRO_MS = 3000;
  const DOODLE_CYCLE = ['firework', 'sun', 'cup', 'cloud'];

  const state = { cells: [], at: 0, elapsed: 0, playing: false, outro: '', last: 0 };

  const isOutro = () => state.at === state.cells.length;
  const segmentMs = () => (isOutro() ? OUTRO_MS : CLIP_MS);
  const position = ([x, y]) => `${x * 100}% ${y * 100}%`;

  function clipMarkup(cell) {
    const [x, y, width] = cell.doodleAt;
    const style = `style="object-position:${position(cell.focus)}"`;
    const picture = cell.videoUrl
      ? `<video class="pic" src="${cell.videoUrl}" poster="${cell.src}" muted autoplay loop playsinline ${style}></video>`
      : `<img class="pic" src="${cell.src}" alt="" ${style}>`;
    const doodle = cell.doodle
      ? `<div class="doodle" style="left:${x * 100}%;top:${y * 100}%;width:${width * 100}%">${doodles.svg(cell.doodle, 'paint')}</div>`
      : '';
    return `${picture}<div class="shade"></div>${doodle}<p class="sound">${cell.sound}</p>`;
  }

  const emptyMarkup = () => '<div class="blank"><span class="hand">这一格留给你</span></div>';

  const outroMarkup = () =>
    `<div class="outro"><div class="fw a">${doodles.svg('firework')}</div><div class="fw b">${doodles.svg('firework')}</div>` +
    `<div class="fw c">${doodles.svg('spark')}</div><p class="hand">${state.outro}</p></div>`;

  function drawStage() {
    const cell = state.cells[state.at];
    let markup = outroMarkup();
    if (cell) markup = cell.src ? clipMarkup(cell) : emptyMarkup();
    $('#stage').innerHTML = markup;
    document.querySelectorAll('#strip button').forEach((button, i) => {
      button.classList.toggle('on', i === state.at);
      button.setAttribute('aria-pressed', String(i === state.at));
    });
    drawBars();
  }

  function drawBars() {
    document.querySelectorAll('#bars i').forEach((bar, i) => {
      let filled = i < state.at ? 1 : 0;
      if (i === state.at) filled = Math.min(1, state.elapsed / segmentMs());
      bar.style.setProperty('--p', filled);
    });
  }

  function thumbMarkup(cell) {
    if (!cell.src) return '<span class="thumb empty"><svg class="ic"><use href="#i-plus"/></svg></span>';
    // background-size is relative to the tile width, so a 3:4 photo needs at least 100% to cover a square.
    return `<span class="thumb" style="background-image:url(${cell.src});background-size:${cell.zoom * 100}% auto;background-position:${position(cell.focus)}"></span>`;
  }

  function drawStrip() {
    const strip = $('#strip');
    strip.style.setProperty('--n', state.cells.length);
    strip.innerHTML = state.cells
      .map((cell) => `<button type="button" aria-label="看${cell.name}的 2 秒">${thumbMarkup(cell)}<span>${cell.name}</span></button>`)
      .join('');
    strip.querySelectorAll('button').forEach((button, i) => {
      button.onclick = () => tap(i);
    });
    $('#bars').innerHTML = '<i></i>'.repeat(state.cells.length) + '<i class="long"></i>';
  }

  function tap(index) {
    const cell = state.cells[index];
    if (index === state.at && cell.src) {
      const next = DOODLE_CYCLE.indexOf(cell.doodle) + 1;
      cell.doodle = DOODLE_CYCLE[next % DOODLE_CYCLE.length];
    }
    state.at = index;
    state.elapsed = 0;
    drawStage();
  }

  function tick(now) {
    if (!state.playing) return;
    state.elapsed += Math.min(100, now - state.last);
    state.last = now;
    if (state.elapsed >= segmentMs()) {
      state.at = (state.at + 1) % (state.cells.length + 1);
      state.elapsed = 0;
      drawStage();
    } else {
      drawBars();
    }
    requestAnimationFrame(tick);
  }

  function setPlaying(playing) {
    if (playing === state.playing) return;
    state.playing = playing;
    $('#cine').classList.toggle('paused', !playing);
    $('#play').setAttribute('aria-label', playing ? '暂停' : '播放');
    if (!playing) return;
    state.last = performance.now();
    requestAnimationFrame(tick);
  }

  function setCells(cells, at = 0) {
    state.cells = cells;
    state.at = at;
    state.elapsed = 0;
    drawStrip();
    drawStage();
  }

  function setOutro(text) {
    state.outro = text;
    if (isOutro()) drawStage();
  }

  $('#play').onclick = () => setPlaying(!state.playing);

  app.reel = { setCells, setOutro, setPlaying };
})(window.OneDay);

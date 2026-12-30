(function (app) {
  const $ = (selector) => document.querySelector(selector);
  const { dom, doodles, pen } = app;
  const CLIP_MS = 2000;
  const OUTRO_MS = 3000;
  const DOODLE_CYCLE = ['firework', 'sun', 'cup', 'cloud'];

  const state = { cells: [], at: 0, elapsed: 0, playing: false, outro: '', last: 0 };

  const isOutro = () => state.at === state.cells.length;
  const segmentMs = () => (isOutro() ? OUTRO_MS : CLIP_MS);
  const percent = (fraction) => `${fraction * 100}%`;
  const position = ([x, y]) => `${percent(x)} ${percent(y)}`;

  function captionNode({ line, sound }) {
    if (!line) return dom.el('p', { className: 'sound', text: sound });
    const text = dom.el('span', { className: 'said', text: line.text });
    text.style.fontFamily = pen.family(line.text);
    return dom.el('p', { className: 'caption' }, [text, dom.el('small', { text: sound })]);
  }

  function clipNodes(cell) {
    const nodes = [
      dom.picture(cell, { className: 'pic' }),
      dom.el('div', { className: 'shade' }),
      captionNode(cell),
    ];
    if (!cell.doodle) return nodes;
    const [x, y, width] = cell.doodleAt;
    const style = { left: percent(x), top: percent(y), width: percent(width) };
    return [...nodes, dom.el('div', { className: 'doodle', style }, [doodles.drawing(cell.doodle, 'paint')])];
  }

  const emptyNodes = () => [
    dom.el('div', { className: 'blank' }, [dom.el('span', { className: 'hand', text: '这一格留给你' })]),
  ];

  const outroNodes = () => [
    dom.el('div', { className: 'outro' }, [
      dom.el('div', { className: 'fw a' }, [doodles.drawing('firework')]),
      dom.el('div', { className: 'fw b' }, [doodles.drawing('firework')]),
      dom.el('div', { className: 'fw c' }, [doodles.drawing('spark')]),
      dom.el('p', { className: 'hand', text: state.outro }),
    ]),
  ];

  function drawStage() {
    const cell = state.cells[state.at];
    let nodes = outroNodes();
    if (cell) nodes = cell.src ? clipNodes(cell) : emptyNodes();
    dom.fill($('#stage'), ...nodes);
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

  function thumb(cell) {
    if (!cell.src) return dom.el('span', { className: 'thumb empty' }, [dom.icon('plus')]);
    // background-size is relative to the tile width, so a 3:4 photo needs at least 100% to cover a square.
    const style = {
      backgroundImage: `url("${cell.src}")`,
      backgroundSize: `${percent(cell.zoom)} auto`,
      backgroundPosition: position(cell.focus),
    };
    return dom.el('span', { className: 'thumb', style });
  }

  function memberButton(cell, index) {
    const attrs = { type: 'button', 'aria-label': `看${cell.name}的 2 秒` };
    const button = dom.el('button', { attrs }, [thumb(cell), dom.el('span', { text: cell.name })]);
    button.onclick = () => tap(index);
    return button;
  }

  function drawStrip() {
    const strip = $('#strip');
    strip.style.setProperty('--n', state.cells.length);
    dom.fill(strip, ...state.cells.map(memberButton));
    dom.fill($('#bars'), ...state.cells.map(() => dom.el('i')), dom.el('i', { className: 'long' }));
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

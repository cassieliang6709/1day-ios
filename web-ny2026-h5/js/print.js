(function (app) {
  const $ = (selector) => document.querySelector(selector);
  const { api, data, dom, doodles, media, pen, sheets } = app;
  const LINE_SIZE = 23;
  const BRUSHES = [
    ['firework', '烟花'],
    ['sun', '太阳'],
    ['cup', '咖啡'],
    ['cloud', '云朵'],
  ];

  let draft = null;
  let latestPick = 0;
  let onCommit = () => {};

  function drawDoodle() {
    dom.fill($('#print-doodle'), ...(draft.doodle ? [doodles.drawing(draft.doodle, 'paint')] : []));
    document.querySelectorAll('#brushes button').forEach((button) => {
      button.setAttribute('aria-pressed', String(button.dataset.doodle === draft.doodle));
    });
  }

  function writeLine() {
    const { text } = draft.lines[draft.lineAt];
    const line = $('#note .line');
    const { rows, size } = pen.fit(text, { width: line.clientWidth, size: LINE_SIZE });
    line.style.fontFamily = pen.family(text);
    line.style.fontSize = `${size}px`;
    dom.fill(line, ...rows.map((row) => dom.el('span', { text: row })));
  }

  function drawNote() {
    const line = draft.lines[draft.lineAt];
    const note = $('#note');
    dom.fill(note, doodles.drawing(line.icon), dom.el('span', { className: 'line' }));
    if (draft.fromAI) note.append(dom.el('small', { text: 'AI 生成' }));
    writeLine();
    note.setAttribute('aria-label', `${line.text}，换一句`);
    note.classList.remove('write');
    void note.offsetWidth;
    note.classList.add('write');
  }

  function useReaction({ lines, doodle, fromAI }) {
    Object.assign(draft, { lines, fromAI, lineAt: 0, doodle });
    drawDoodle();
    drawNote();
  }

  function discard() {
    dom.fill($('#print-picture'));
    media.release(draft);
    draft = null;
  }

  function open(picture, reaction) {
    // First, because opening closes any earlier sheet and that discards the draft it was showing.
    sheets.open('#print', discard);
    draft = { sound: '你的原声', focus: [0.5, 0.5], videoUrl: '', touched: false, ...picture };
    dom.fill($('#print-picture'), dom.picture(draft, { alt: '你的 2 秒' }));
    useReaction({ ...reaction, doodle: 'firework' });
  }

  function openSample() {
    latestPick++;
    open(data.SAMPLE, api.localReaction('sample'));
  }

  async function openFile(file) {
    const pick = ++latestPick;
    let picture;
    try {
      picture = await media.fromFile(file);
    } catch (error) {
      console.info('[1Day] could not read the picked file:', error.message);
      if (pick === latestPick) sheets.toast('这张读不出来，换一张试试');
      return;
    }
    // Videos take seconds to decode; whatever the visitor picked meanwhile wins.
    if (pick !== latestPick) {
      media.release(picture);
      return;
    }
    open(picture, api.localReaction(picture.mood));
    const mine = draft;
    const reaction = await api.lightReaction(picture);
    // Waiting here means the model line never changes font in front of the visitor.
    if (reaction.fromAI) await Promise.all(reaction.lines.map((line) => pen.load(line.text)));
    // The server answer arrives late; it must not overwrite a line or doodle the visitor already chose.
    if (reaction.fromAI && draft === mine && !mine.touched) useReaction(reaction);
  }

  dom.fill(
    $('#brushes'),
    ...BRUSHES.map(([doodle, label]) =>
      dom.el('button', { attrs: { type: 'button', 'data-doodle': doodle, 'aria-label': label } }, [dom.icon(doodle)])
    )
  );
  $('#brushes').onclick = (event) => {
    const button = event.target.closest('button');
    if (!button) return;
    draft.touched = true;
    draft.doodle = draft.doodle === button.dataset.doodle ? '' : button.dataset.doodle;
    drawDoodle();
  };
  $('#note').onclick = () => {
    draft.touched = true;
    draft.lineAt = (draft.lineAt + 1) % draft.lines.length;
    drawNote();
  };
  window.addEventListener('resize', () => {
    if (draft) writeLine();
  });
  $('#commit').onclick = () => {
    const { src, videoUrl, focus, sound, doodle, lines, lineAt } = draft;
    // The room owns the video from here on, so closing the sheet must not release it.
    draft = null;
    sheets.close();
    onCommit({ src, videoUrl, focus, sound, doodle, line: lines[lineAt] });
  };

  // The sample opens on the first tap, so its small font is fetched ahead of that.
  pen.load(data.LINES.sample[0].text);

  app.print = {
    openSample,
    openFile,
    set onCommit(handler) {
      onCommit = handler;
    },
  };
})(window.OneDay);

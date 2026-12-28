(function (app) {
  const $ = (selector) => document.querySelector(selector);
  const { api, data, doodles, sheets } = app;
  const BRUSHES = [
    ['firework', '烟花'],
    ['sun', '太阳'],
    ['cup', '咖啡'],
    ['cloud', '云朵'],
  ];

  let draft = null;
  let onCommit = () => {};

  function drawPicture() {
    const { src, videoUrl, focus } = draft;
    const style = `style="object-position:${focus[0] * 100}% ${focus[1] * 100}%"`;
    $('#print-picture').innerHTML = videoUrl
      ? `<video src="${videoUrl}" poster="${src}" muted autoplay loop playsinline ${style}></video>`
      : `<img src="${src}" alt="你的 2 秒" ${style}>`;
  }

  function drawDoodle() {
    $('#print-doodle').innerHTML = draft.doodle ? doodles.svg(draft.doodle, 'paint') : '';
    document.querySelectorAll('#brushes button').forEach((button) => {
      button.setAttribute('aria-pressed', String(button.dataset.doodle === draft.doodle));
    });
  }

  function drawNote() {
    const line = draft.lines[draft.lineAt];
    const note = $('#note');
    note.innerHTML = `${doodles.svg(line.icon)}<span class="hand">${line.text}</span>${draft.fromAI ? '<small>AI 生成</small>' : ''}`;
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

  function open(picture, reaction) {
    draft = { sound: '你的原声', focus: [0.5, 0.5], videoUrl: '', touched: false, ...picture };
    drawPicture();
    useReaction({ ...reaction, doodle: 'firework' });
    sheets.open('#print');
  }

  const openSample = () => open(data.SAMPLE, api.localReaction('sample'));

  async function openFile(file) {
    let picture;
    try {
      picture = await app.media.fromFile(file);
    } catch (error) {
      console.info('[1Day] could not read the picked file:', error.message);
      sheets.toast('这张读不出来，换一张试试');
      return;
    }
    open(picture, api.localReaction(picture.mood));
    const mine = draft;
    const reaction = await api.lightReaction(picture);
    // The server answer arrives late; it must not overwrite a line or doodle the visitor already chose.
    if (reaction.fromAI && draft === mine && !mine.touched) useReaction(reaction);
  }

  $('#brushes').innerHTML = BRUSHES.map(
    ([doodle, label]) =>
      `<button type="button" data-doodle="${doodle}" aria-label="${label}"><svg class="ic"><use href="#i-${doodle}"/></svg></button>`
  ).join('');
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
  $('#commit').onclick = () => {
    const { src, videoUrl, focus, sound, doodle, lines, lineAt } = draft;
    sheets.close();
    onCommit({ src, videoUrl, focus, sound, doodle, line: lines[lineAt] });
  };

  app.print = {
    openSample,
    openFile,
    set onCommit(handler) {
      onCommit = handler;
    },
  };
})(window.OneDay);

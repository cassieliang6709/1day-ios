(function (app) {
  // Text always goes through textContent: names, reactions and campaign copy can come from the server.
  function el(tag, { style = {}, attrs = {}, text, className } = {}, children = []) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    Object.assign(node.style, style);
    for (const [name, value] of Object.entries(attrs)) node.setAttribute(name, value);
    node.append(...children);
    return node;
  }

  // For the drawings and icons that ship with the page. Never pass server or visitor text here.
  function trustedSvg(markup) {
    const template = document.createElement('template');
    template.innerHTML = markup;
    return template.content.firstElementChild;
  }

  const icon = (name) => trustedSvg(`<svg class="ic"><use href="#i-${name}"/></svg>`);

  // A detached <video> keeps its decoder until the source is dropped, which adds up in WeChat's WebView.
  function unloadVideo(video) {
    video.pause();
    video.removeAttribute('src');
    video.load();
  }

  function fill(container, ...nodes) {
    container.querySelectorAll('video').forEach(unloadVideo);
    container.replaceChildren(...nodes);
  }

  function picture({ src, videoUrl, focus }, { className = '', alt = '' } = {}) {
    const style = { objectPosition: `${focus[0] * 100}% ${focus[1] * 100}%` };
    if (!videoUrl) return el('img', { className, style, attrs: { src, alt } });
    const video = el('video', {
      className,
      style,
      attrs: { poster: src, loop: '', playsinline: '', 'webkit-playsinline': '' },
    });
    // The muted attribute is ignored on scripted elements, and autoplay is refused without it.
    video.muted = true;
    video.autoplay = true;
    video.src = videoUrl;
    return video;
  }

  app.dom = { el, fill, icon, picture, trustedSvg, unloadVideo };
})(window.OneDay);

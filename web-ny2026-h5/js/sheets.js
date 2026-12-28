(function (app) {
  const $ = (selector) => document.querySelector(selector);
  let current = null;
  let returnFocus = null;
  let onClosed = null;

  function hide() {
    if (!current) return;
    current.classList.remove('on');
    current.setAttribute('aria-hidden', 'true');
    current.inert = true;
    current = null;
    document.documentElement.classList.remove('locked');
    if (returnFocus) returnFocus.focus({ preventScroll: true });
    if (onClosed) onClosed();
    onClosed = null;
  }

  // Sheets push a history entry so WeChat's own back button closes the sheet instead of the page.
  function open(id, whenClosed = null) {
    const replacing = Boolean(current);
    hide();
    onClosed = whenClosed;
    returnFocus = document.activeElement;
    current = $(id);
    current.inert = false;
    current.classList.add('on');
    current.setAttribute('aria-hidden', 'false');
    document.documentElement.classList.add('locked');
    $('#toast').classList.remove('on');
    if (!replacing) history.pushState({ sheet: id }, '');
    current.querySelector('[data-close]').focus({ preventScroll: true });
  }

  const close = () => {
    if (current) history.back();
  };

  let toastTimer = 0;
  function toast(text) {
    const el = $('#toast');
    el.textContent = text;
    el.classList.add('on');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('on'), 2400);
  }

  addEventListener('popstate', hide);
  addEventListener('keydown', (event) => {
    if (event.key === 'Escape') close();
  });
  document.addEventListener('click', (event) => {
    if (event.target.closest('[data-close]') || event.target === current) close();
  });

  app.sheets = { open, close, toast };
})(window.OneDay);

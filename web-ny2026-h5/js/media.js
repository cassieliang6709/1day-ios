(function (app) {
  const FRAME = { width: 720, height: 960 };
  const API_FRAME = { width: 384, height: 512 };
  const VIDEO_READY_MS = 8000;
  const CLIP_SECONDS = 2;

  function canvasOf({ width, height }) {
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    return canvas;
  }

  function loadImage(src) {
    return new Promise((resolve, reject) => {
      const image = new Image();
      // Without this a picture from another origin taints the canvas and the poster cannot be exported.
      if (/^https?:/i.test(src)) image.crossOrigin = 'anonymous';
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error('image could not be decoded'));
      image.src = src;
    });
  }

  function loadVideo(src) {
    const video = document.createElement('video');
    video.muted = true;
    video.preload = 'auto';
    video.setAttribute('playsinline', '');
    video.setAttribute('webkit-playsinline', '');

    let timer = 0;
    const ready = new Promise((resolve, reject) => {
      timer = setTimeout(() => reject(new Error('video did not become playable')), VIDEO_READY_MS);
      video.onerror = () => reject(new Error('video could not be decoded'));
      // iOS WebViews only decode a first frame after playback starts, so loadeddata is not enough.
      video.ontimeupdate = () => {
        if (video.videoWidth && video.currentTime > 0) resolve();
      };
      video.src = src;
      video.play().catch(() => reject(new Error('video playback was refused')));
    });
    const settle = () => {
      clearTimeout(timer);
      video.onerror = null;
      video.ontimeupdate = null;
      video.pause();
    };
    return ready.then(
      () => {
        settle();
        return video;
      },
      (error) => {
        settle();
        app.dom.unloadVideo(video);
        throw error;
      }
    );
  }

  function cover(ctx, source, box, focus = [0.5, 0.5], zoom = 1) {
    const w = source.videoWidth || source.naturalWidth || source.width;
    const h = source.videoHeight || source.naturalHeight || source.height;
    const scale = Math.max(box.width / w, box.height / h) * zoom;
    const cw = box.width / scale;
    const ch = box.height / scale;
    const sx = Math.min(w - cw, Math.max(0, focus[0] * w - cw / 2));
    const sy = Math.min(h - ch, Math.max(0, focus[1] * h - ch / 2));
    ctx.drawImage(source, sx, sy, cw, ch, box.x || 0, box.y || 0, box.width, box.height);
  }

  function moodOf(canvas) {
    const small = canvasOf({ width: 12, height: 16 });
    const ctx = small.getContext('2d');
    ctx.drawImage(canvas, 0, 0, 12, 16);
    const { data } = ctx.getImageData(0, 0, 12, 16);
    let red = 0;
    let green = 0;
    let blue = 0;
    for (let i = 0; i < data.length; i += 4) {
      red += data[i];
      green += data[i + 1];
      blue += data[i + 2];
    }
    const pixels = data.length / 4;
    const luminance = (0.3 * red + 0.59 * green + 0.11 * blue) / pixels;
    if (luminance < 80) return 'dark';
    return (red - blue) / pixels > 32 ? 'warm' : 'bright';
  }

  // Some Android WeChat builds hand over album videos without a MIME type.
  const isVideoFile = ({ type, name }) => type.startsWith('video/') || (!type && /\.(mp4|m4v|mov|webm|3gp)$/i.test(name));

  function describe(source) {
    const frame = canvasOf(FRAME);
    cover(frame.getContext('2d'), source, FRAME);
    const thumb = canvasOf(API_FRAME);
    thumb.getContext('2d').drawImage(frame, 0, 0, API_FRAME.width, API_FRAME.height);
    return {
      src: frame.toDataURL('image/jpeg', 0.86),
      imageBase64: thumb.toDataURL('image/jpeg', 0.7).split(',')[1],
      mood: moodOf(frame),
    };
  }

  // The caller owns the returned videoUrl and hands it back through release().
  async function fromFile(file) {
    const url = URL.createObjectURL(file);
    const isVideo = isVideoFile(file);
    let keepUrl = false;
    try {
      const source = isVideo ? await loadVideo(url) : await loadImage(url);
      const picture = { ...describe(source), videoUrl: isVideo ? url : '' };
      if (isVideo) app.dom.unloadVideo(source);
      keepUrl = isVideo;
      return picture;
    } finally {
      if (!keepUrl) URL.revokeObjectURL(url);
    }
  }

  function release(clip) {
    if (clip && clip.videoUrl) URL.revokeObjectURL(clip.videoUrl);
  }

  // Longer album videos still count as two seconds. Media events do not bubble, hence the capture phase.
  document.addEventListener(
    'timeupdate',
    ({ target }) => {
      if (target.currentTime >= CLIP_SECONDS) target.currentTime = 0;
    },
    true
  );

  app.media = { fromFile, release, loadImage, cover };
})(window.OneDay);

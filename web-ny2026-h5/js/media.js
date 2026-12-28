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
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error('image could not be decoded'));
      image.src = src;
    });
  }

  function loadVideo(src) {
    return new Promise((resolve, reject) => {
      const video = document.createElement('video');
      const timer = setTimeout(() => reject(new Error('video did not become playable')), VIDEO_READY_MS);
      video.muted = true;
      video.playsInline = true;
      video.preload = 'auto';
      video.onerror = () => {
        clearTimeout(timer);
        reject(new Error('video could not be decoded'));
      };
      // iOS WebViews only decode a first frame after playback starts, so loadeddata is not enough.
      video.ontimeupdate = () => {
        if (!video.videoWidth || video.currentTime === 0) return;
        clearTimeout(timer);
        video.ontimeupdate = null;
        video.pause();
        resolve(video);
      };
      video.src = src;
      video.play().catch(() => {
        clearTimeout(timer);
        reject(new Error('video playback was refused'));
      });
    });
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

  async function fromFile(file) {
    const url = URL.createObjectURL(file);
    const isVideo = file.type.startsWith('video/');
    try {
      const source = isVideo ? await loadVideo(url) : await loadImage(url);
      const frame = canvasOf(FRAME);
      cover(frame.getContext('2d'), source, FRAME);
      const thumb = canvasOf(API_FRAME);
      thumb.getContext('2d').drawImage(frame, 0, 0, API_FRAME.width, API_FRAME.height);
      return {
        src: frame.toDataURL('image/jpeg', 0.86),
        videoUrl: isVideo ? url : '',
        imageBase64: thumb.toDataURL('image/jpeg', 0.7).split(',')[1],
        mood: moodOf(frame),
      };
    } finally {
      if (!isVideo) URL.revokeObjectURL(url);
    }
  }

  // Longer album videos still count as two seconds. Media events do not bubble, hence the capture phase.
  document.addEventListener(
    'timeupdate',
    ({ target }) => {
      if (target.currentTime >= CLIP_SECONDS) target.currentTime = 0;
    },
    true
  );

  app.media = { fromFile, loadImage, cover };
})(window.OneDay);

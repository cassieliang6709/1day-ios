(function (app) {
  const { doodles, media, pen } = app;
  const SIZE = { width: 1080, height: 1920 };
  const CARD = { x: 54, y: 54, width: 972, height: 1812 };
  const FILM = { x: 92, y: 372, width: 896, height: 1188 };
  const LINE = { x: 206, y: 1674, width: 766, size: 64 };
  const INK = '#1B1917';
  const SUB = '#68635B';
  const HAND = '"XiaolaiNote", "Kaiti SC", cursive';
  const UI = '-apple-system, "PingFang SC", "Helvetica Neue", sans-serif';

  function roundedPath(ctx, { x, y, width, height }, r) {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.arcTo(x + width, y, x + width, y + height, r);
    ctx.arcTo(x + width, y + height, x, y + height, r);
    ctx.arcTo(x, y + height, x, y, r);
    ctx.arcTo(x, y, x + width, y, r);
    ctx.closePath();
  }

  function fillRounded(ctx, box, r, color) {
    roundedPath(ctx, box, r);
    ctx.fillStyle = color;
    ctx.fill();
  }

  function text(ctx, value, { x, y, font, color, align = 'left' }) {
    ctx.font = font;
    ctx.fillStyle = color;
    ctx.textAlign = align;
    ctx.fillText(value, x, y);
  }

  function drawPaper(ctx) {
    ctx.fillStyle = '#F7F5F0';
    ctx.fillRect(0, 0, SIZE.width, SIZE.height);
    ctx.save();
    ctx.shadowColor = 'rgba(60,44,24,.20)';
    ctx.shadowBlur = 48;
    ctx.shadowOffsetY = 18;
    fillRounded(ctx, CARD, 60, '#FFFFFF');
    ctx.restore();
  }

  function drawHeader(ctx, { room, outro }) {
    doodles.paint(ctx, 'fireworkInk', { x: 884, y: 200, width: 172 });
    text(ctx, outro, { x: 104, y: 222, font: `98px ${HAND}`, color: INK });
    text(ctx, '跨年密友胶卷', { x: 108, y: 312, font: `600 36px ${UI}`, color: INK });
    text(ctx, `房间 ${room}`, { x: 350, y: 312, font: `500 36px ${UI}`, color: SUB });
  }

  function drawHoles(ctx, y) {
    ctx.fillStyle = 'rgba(255,253,248,.16)';
    for (let x = FILM.x + 40; x < FILM.x + FILM.width - 50; x += 46) {
      roundedPath(ctx, { x, y, width: 24, height: 14 }, 5);
      ctx.fill();
    }
  }

  function drawCell(ctx, cell, image, box) {
    ctx.save();
    roundedPath(ctx, box, 34);
    ctx.clip();
    media.cover(ctx, image, box, cell.focus);
    const shade = ctx.createLinearGradient(0, box.y + box.height - 120, 0, box.y + box.height);
    shade.addColorStop(0, 'rgba(20,12,6,0)');
    shade.addColorStop(1, 'rgba(20,12,6,.6)');
    ctx.fillStyle = shade;
    ctx.fillRect(box.x, box.y + box.height - 120, box.width, 120);
    if (cell.doodle) {
      const [x, y, width] = cell.doodleAt;
      ctx.shadowColor = 'rgba(24,15,8,.5)';
      ctx.shadowBlur = 8;
      ctx.shadowOffsetY = 3;
      doodles.paint(ctx, cell.doodle, {
        x: box.x + x * box.width,
        y: box.y + y * box.height,
        width: width * box.width,
      });
    }
    ctx.restore();
    text(ctx, cell.name, { x: box.x + 26, y: box.y + box.height - 26, font: `600 32px ${UI}`, color: '#FFFFFF' });
  }

  function drawEmptyCell(ctx, box) {
    ctx.save();
    roundedPath(ctx, { x: box.x + 3, y: box.y + 3, width: box.width - 6, height: box.height - 6 }, 32);
    ctx.setLineDash([16, 14]);
    ctx.lineWidth = 4;
    ctx.strokeStyle = 'rgba(255,253,248,.4)';
    ctx.stroke();
    ctx.restore();
    text(ctx, '留给你', {
      x: box.x + box.width / 2,
      y: box.y + box.height / 2 + 16,
      font: `50px ${HAND}`,
      color: 'rgba(255,253,248,.75)',
      align: 'center',
    });
  }

  function drawFilm(ctx, cells, images) {
    fillRounded(ctx, FILM, 48, '#131211');
    drawHoles(ctx, FILM.y + 22);
    drawHoles(ctx, FILM.y + FILM.height - 36);
    const rows = Math.ceil(cells.length / 2);
    const gap = 18;
    const width = (FILM.width - 26 * 2 - gap) / 2;
    const height = (FILM.height - 58 * 2 - gap * (rows - 1)) / rows;
    cells.forEach((cell, i) => {
      const box = {
        x: FILM.x + 26 + (i % 2) * (width + gap),
        y: FILM.y + 58 + Math.floor(i / 2) * (height + gap),
        width,
        height,
      };
      if (images[i]) drawCell(ctx, cell, images[i], box);
      else drawEmptyCell(ctx, box);
    });
  }

  function drawLine(ctx, value) {
    const { rows, size } = pen.fit(value, LINE);
    const step = size * 1.25;
    rows.forEach((row, i) => {
      const y = LINE.y + (i - (rows.length - 1) / 2) * step;
      text(ctx, row, { x: LINE.x, y, font: `${size}px ${pen.family(value)}`, color: '#45403A' });
    });
  }

  function drawFooter(ctx, { line, watermark, date }) {
    doodles.paint(ctx, line.icon, { x: 140, y: 1652, width: 84 });
    drawLine(ctx, line.text);
    text(ctx, date, { x: 108, y: 1798, font: `600 34px ${UI}`, color: '#E35A2D' });
    text(ctx, watermark, { x: 972, y: 1800, font: `46px ${HAND}`, color: SUB, align: 'right' });
  }

  async function render(poster) {
    await Promise.all([pen.load(poster.line.text), pen.loadFont(HAND, poster.outro + poster.watermark)]);
    const images = await Promise.all(poster.cells.map((cell) => (cell.src ? media.loadImage(cell.src) : null)));
    const canvas = document.createElement('canvas');
    canvas.width = SIZE.width;
    canvas.height = SIZE.height;
    const ctx = canvas.getContext('2d');
    drawPaper(ctx);
    drawHeader(ctx, poster);
    drawFilm(ctx, poster.cells, images);
    drawFooter(ctx, poster);
    // WeChat can only long-press-save http(s) and data: images, never blob: ones.
    return canvas.toDataURL('image/jpeg', 0.92);
  }

  app.poster = { render };
})(window.OneDay);

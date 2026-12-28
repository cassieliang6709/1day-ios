(function (app) {
  const INK = '#2B2724';
  const PENCIL = '#45403a';
  const WHITE = '#FFFDF8';
  const YELLOW = '#F9D76B';
  const ORANGE = '#E35A2D';

  const stroke = (d, color, width, fill, place) => ({ d, color, width, fill, place });

  const face = (x, y, s) =>
    stroke(
      `M${x - 8 * s} ${y - 3 * s}v${3 * s}M${x + 8 * s} ${y - 3 * s}v${3 * s}` +
        `M${x - 5 * s} ${y + 6 * s}c${3 * s} ${4 * s} ${7 * s} ${4 * s} ${10 * s} 0`,
      INK,
      3 * s
    );

  const paw = (x, y, deg) => [
    stroke('M-7 5C-8 0-4-3 0-3S8 0 7 5 3 9 0 8-6 10-7 5z', WHITE, 1, WHITE, { x, y, deg }),
    stroke('M-9-6l-1.500-4M-3-9l-.5-5M4-9l1-5M10-5l2-4', WHITE, 4.6, null, { x, y, deg }),
  ];

  // Uneven lengths and angles keep the rays from looking like a computed star.
  const WOBBLE = [0, 5, -3, 6, -5, 2, -6, 4];
  function rays({ count, from, to, turn, bend }) {
    let d = '';
    for (let i = 0; i < count; i++) {
      const w = WOBBLE[i % WOBBLE.length];
      const a = ((i * 360) / count + turn + w) * (Math.PI / 180);
      const point = (r, off) =>
        `${(75 + Math.cos(a + off) * r).toFixed(1)} ${(75 + Math.sin(a + off) * r).toFixed(1)}`;
      const end = to + w;
      d += `M${point(from + w / 2, 0)}Q${point((from + end) / 2, bend)} ${point(end, 0)}`;
    }
    return d;
  }
  const firework = (long, short, core) => ({
    box: [150, 150],
    strokes: [
      stroke(rays({ count: 8, from: 30, to: 62, turn: -90, bend: 0.06 }), long, 6),
      stroke(rays({ count: 8, from: 36, to: 52, turn: -67, bend: -0.05 }), short, 5),
      stroke(rays({ count: 5, from: 9, to: 20, turn: -80, bend: 0 }), core, 5),
    ],
  });

  const ART = {
    firework: firework(WHITE, YELLOW, ORANGE),
    fireworkInk: firework(ORANGE, YELLOW, PENCIL),
    sun: {
      box: [108, 108],
      strokes: [
        stroke('M54 30c15-1 25 9 24 24-1 14-11 24-25 23-14 0-24-10-23-24 1-13 10-22 24-23z', WHITE, 4.5, YELLOW),
        stroke('M54 6l1 12M87 19l-8 9M102 53l-12 1M90 89l-9-8M55 102l-1-12M20 90l8-9M5 55l12-1M19 20l9 8', WHITE, 5),
        face(54, 54, 1.1),
      ],
    },
    cup: {
      box: [108, 108],
      strokes: [
        stroke('M23 48c0 20 3 37 11 45 10 5 28 5 37 0 8-9 11-25 11-45-18 5-41 5-59 0z', WHITE, 4.5, YELLOW),
        stroke('M82 56c16-4 19 19-3 23M40 35c-8-9 7-13 0-24M62 35c-8-9 7-13 0-24', WHITE, 5),
        face(52, 71, 1.05),
      ],
    },
    cloud: {
      box: [108, 108],
      strokes: [
        stroke('M28 76c-20 0-22-22-4-26-2-21 24-29 34-13 13-12 33-2 30 15 18 2 17 24-1 24z', WHITE, 4, WHITE),
        stroke('M36 87l-4 11M55 88l-4 11M74 87l-4 11', YELLOW, 5),
        face(56, 57, 1.1),
      ],
    },
    burst: {
      box: [150, 82],
      strokes: [
        stroke('M75 58V16M50 62L36 28M100 62l14-34M31 74L10 57M119 74l21-17', WHITE, 6),
        stroke('M62 52l-4-14M88 52l4-14M41 66L29 55M109 66l12-11', YELLOW, 5),
      ],
    },
    paws: {
      box: [130, 104],
      strokes: [paw(18, 84, 30), paw(46, 78, 44), paw(62, 50, 34), paw(92, 44, 46), paw(108, 16, 36)].flat(),
    },
    moon: {
      box: [100, 84],
      strokes: [
        stroke('M46 8C24 18 20 50 42 64c14 9 30 5 38-6C56 60 40 36 46 8z', WHITE, 4.5, YELLOW),
        stroke('M76 14v14M69 21h14M92 38v8M88 42h8', WHITE, 4),
      ],
    },
    spark: {
      box: [108, 80],
      strokes: [
        stroke('M54 10c2 18 8 26 26 29-18 3-24 11-26 29-2-18-8-26-26-29 18-3 24-11 26-29z', WHITE, 4, YELLOW),
        stroke('M92 8v14M85 15h14M14 56v12M8 62h12', WHITE, 4.5),
      ],
    },
    blinds: {
      box: [40, 40],
      strokes: [
        stroke('M11 24c3-7 15-7 18 0l-1.500 11c-4 1-11 1-15 0z', YELLOW, 0.5, YELLOW),
        stroke('M8 13c1 8 2 15 4 22 5 1.500 11 1.500 16 0 2-7 3-14 4-22-7-1.500-17-1.500-24 0z', PENCIL, 2.2),
        stroke('M20 3v4M10 4.500l2 3.500M30 4.500l-2 3.500', ORANGE, 2.2),
      ],
    },
    mug: {
      box: [40, 40],
      strokes: [
        stroke('M8 16c0 8 1 14 4 18 4 2 10 2 14 0 3-4 4-10 4-18-7 1.500-15 1.500-22 0z', PENCIL, 2.2, YELLOW),
        stroke('M30 19c7-1 7 9-2 10M15 11c-3-3 2-5 0-8M23 11c-3-3 2-5 0-8', PENCIL, 2.2),
      ],
    },
    dusk: {
      box: [40, 40],
      strokes: [
        stroke('M10 27c0-7 4-11 10-11s10 4 10 11z', PENCIL, 2.2, YELLOW),
        stroke('M3 28c11-1 23-1 34 0M9 34c7-1 15-1 22 0', PENCIL, 2.2),
        stroke('M20 5v5M7 11l4 4M33 11l-4 4', ORANGE, 2.2),
      ],
    },
    star: {
      box: [40, 40],
      strokes: [
        stroke('M19 5c1 9 5 13 14 14-9 2-13 6-14 15-1-9-5-13-14-15 9-1 13-5 14-14z', PENCIL, 2.2, YELLOW),
        stroke('M33 4v6M30 7h6M35 30v5', ORANGE, 2.2),
      ],
    },
    roll: {
      box: [80, 80],
      strokes: [
        stroke('M44 24c10-1 20-1 30 0 1 11 1 23 0 34-10 1-20 1-30 0z', PENCIL, 3, WHITE),
        stroke('M12 18c10-2 23-2 33 0 1 16 1 32 0 47-10 2-23 2-33 0-1-15-1-31 0-47z', PENCIL, 3, YELLOW),
        stroke('M22 17c0-3 0-5 1-8h11c1 3 1 5 1 8', PENCIL, 3, ORANGE),
        stroke('M52 31h4M62 31h4M52 51h4M62 51h4', PENCIL, 3),
        face(28.500, 41, 0.9),
      ],
    },
    mascot: {
      box: [212, 180],
      strokes: [
        stroke('M80 150c0 6 0 11-1 16-3 1-7 1-10 2M124 149c1 6 1 11 2 16 3 1 7 1 10 1M46 112c-12 1-19 9-15 20', INK, 3.6),
        stroke('M57 66c-1-4-1-8 0-11 5-2 12-2 17 0 1 3 1 7 0 11z', INK, 3.4, ORANGE),
        stroke('M84 66c3-7 5-13 8-18 8-2 16-2 24 0 3 5 5 11 8 18z', INK, 3.4, WHITE),
        stroke('M46 80c0-10 4-15 14-15 28-2 56-2 82 0 10 0 14 5 14 15 1 18 1 36 0 54 0 11-5 16-15 16-27 1-54 1-80 0-10 0-15-5-15-15-1-19-1-37 0-55z', INK, 3.6, WHITE),
        stroke('M50 127c35 2 68 2 102 0 0 13-2 20-13 20-26 1-52 1-76 0-10 0-13-6-13-20z', YELLOW, 0.5, YELLOW),
        stroke('M71 96c0-13 5-19 17-19 9-1 18-1 27 0 12 0 17 6 17 18 1 9 1 17 0 26 0 12-6 17-17 18-9 1-18 1-27 0-12-1-17-6-17-18-1-8-1-17 0-25z', INK, 3.6, '#FDF3D3'),
        stroke('M91 99v7M112 99v7M94 117c4 6 11 6 15 0M138 77h9', INK, 4),
        stroke('M156 110c13-5 19-16 18-31', INK, 3.6),
        stroke('M174 80c-9-3-12-14-5-19 3-2 6 0 7 3 0-6 8-7 9-1 1 8-2 16-11 17z', INK, 3.4, WHITE),
        stroke('M80 113l5-2M118 111l5 2M186 46l5-7M193 58l8-3', ORANGE, 3.6),
      ],
    },
  };

  function pathMarkup({ d, color, width, fill, place }) {
    const move = place ? ` transform="translate(${place.x} ${place.y}) rotate(${place.deg})"` : '';
    return `<path d="${d}" fill="${fill || 'none'}" stroke="${color}" stroke-width="${width}" stroke-linecap="round" stroke-linejoin="round"${move}/>`;
  }

  function svg(name, className = '') {
    const { box, strokes } = ART[name];
    const body = strokes.map(pathMarkup).join('');
    return (
      `<svg class="boil ${className}" viewBox="0 0 ${box[0]} ${box[1]}" aria-hidden="true">` +
      `<g class="f1" filter="url(#sketch)">${body}</g><g class="f2" filter="url(#sketch2)">${body}</g></svg>`
    );
  }

  const drawing = (name, className) => app.dom.trustedSvg(svg(name, className));

  function paint(ctx, name, { x, y, width }) {
    const { box, strokes } = ART[name];
    const k = width / box[0];
    ctx.save();
    ctx.translate(x - width / 2, y - (box[1] * k) / 2);
    ctx.scale(k, k);
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    for (const s of strokes) {
      ctx.save();
      if (s.place) {
        ctx.translate(s.place.x, s.place.y);
        ctx.rotate((s.place.deg * Math.PI) / 180);
      }
      const path = new Path2D(s.d);
      if (s.fill) {
        ctx.fillStyle = s.fill;
        ctx.fill(path);
      }
      ctx.strokeStyle = s.color;
      ctx.lineWidth = s.width;
      ctx.stroke(path);
      ctx.restore();
    }
    ctx.restore();
  }

  app.doodles = { svg, drawing, paint };
})(window.OneDay);

(function (app) {
  const photo = (name) => `assets/photo-${name}.webp`;

  // focus: the point of the photo to keep when it is cropped, as fractions of width and height.
  // doodleAt: where the doodle sits inside the film window, as fractions, plus its width.
  const FRIENDS = [
    { id: 'linxi', name: '林夕', src: photo('coffee'), sound: '冰块叮当声', doodle: 'spark', focus: [0.4, 0.45], zoom: 1.5, doodleAt: [0.72, 0.24, 0.27] },
    { id: 'xiaolu', name: '小鹿', src: photo('park'), sound: '梧桐叶沙沙声', doodle: 'paws', focus: [0.52, 0.7], zoom: 2.2, doodleAt: [0.76, 0.76, 0.3] },
    { id: 'ali', name: '阿梨', src: photo('dinner'), sound: '拉面碰杯声', doodle: 'burst', focus: [0.54, 0.42], zoom: 1.7, doodleAt: [0.52, 0.16, 0.4] },
    { id: 'zhouzhou', name: '周周', src: photo('selfie'), sound: '屋里哼歌声', doodle: 'cloud', focus: [0.52, 0.36], zoom: 1.7, doodleAt: [0.83, 0.2, 0.24] },
    { id: 'migao', name: '米糕', src: photo('night'), sound: '雨打伞面声', doodle: 'moon', focus: [0.46, 0.55], zoom: 1.4, doodleAt: [0.74, 0.34, 0.25] },
  ];

  const SAMPLE = { src: photo('sunset'), sound: '窗外电车声', focus: [0.6, 0.5] };

  const line = (text, icon) => ({ text, icon });
  const LINES = {
    sample: [line('百叶窗漏了一杯晚霞', 'blinds'), line('窗台陶杯陪你看日落', 'mug'), line('橘子光落进最后三天', 'dusk')],
    warm: [line('橘色的光舍不得走', 'dusk'), line('暖光刚好落在这里', 'star'), line('把这片暖留到明年', 'mug')],
    dark: [line('夜色也想一起跨年', 'star'), line('灯光替你守着今晚', 'dusk'), line('今晚的光留给明年', 'star')],
    bright: [line('亮亮的一格留给你', 'star'), line('今天的光很干净', 'dusk'), line('把这片亮带去明年', 'star')],
  };

  app.data = { FRIENDS, SAMPLE, LINES };
})(window.OneDay);

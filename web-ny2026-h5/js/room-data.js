(function (app) {
  const photo = (name) => `assets/photo-${name}.webp`;

  const line = (text, icon) => ({ text, icon });

  // focus: the point of the photo to keep when it is cropped, as fractions of width and height.
  // doodleAt: where the doodle sits inside the film window, as fractions, plus its width.
  const FRIENDS = [
    { id: 'linxi', name: '林夕', src: photo('coffee'), line: line('大早上的我就喝冰的了'), sound: '冰块叮当声', doodle: 'spark', focus: [0.4, 0.45], zoom: 1.5, doodleAt: [0.72, 0.24, 0.27] },
    { id: 'xiaolu', name: '小鹿', src: photo('park'), line: line('我其实是来拍狗的'), sound: '梧桐叶沙沙声', doodle: 'paws', focus: [0.52, 0.7], zoom: 2.2, doodleAt: [0.76, 0.76, 0.3] },
    { id: 'ali', name: '阿梨', src: photo('dinner'), line: line('两个蛋的那碗是我的'), sound: '拉面碰杯声', doodle: 'burst', focus: [0.54, 0.42], zoom: 1.7, doodleAt: [0.52, 0.16, 0.4] },
    { id: 'zhouzhou', name: '周周', src: photo('selfie'), line: line('哼着歌就把自己拍了'), sound: '屋里哼歌声', doodle: 'cloud', focus: [0.52, 0.36], zoom: 1.7, doodleAt: [0.83, 0.2, 0.24] },
    { id: 'migao', name: '米糕', src: photo('night'), line: line('看见便利店又想拐进去'), sound: '雨打伞面声', doodle: 'moon', focus: [0.46, 0.55], zoom: 1.4, doodleAt: [0.74, 0.34, 0.25] },
  ];

  const SAMPLE = { src: photo('sunset'), sound: '窗外电车声', focus: [0.6, 0.5] };

  const LINES = {
    sample: [line('杯子挪了三次才拍成这样', 'mug'), line('帘子我一直没拉上', 'blinds'), line('盯着窗台发了好一会儿呆', 'dusk')],
    warm: [line('就为这点暖色多站了一会儿', 'dusk'), line('本来想走，又回头拍了一张', 'star'), line('颜色调了半天还是原图好看', 'mug')],
    dark: [line('黑成这样我还是按了快门', 'star'), line('看不太清也舍不得删', 'dusk'), line('屏幕调到最亮才看清', 'star')],
    bright: [line('光这么好我多拍了几张', 'star'), line('这张我自己先存了', 'dusk'), line('眯着眼睛才找到取景框', 'star')],
  };

  app.data = { FRIENDS, SAMPLE, LINES };
})(window.OneDay);

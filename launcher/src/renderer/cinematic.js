/* The silent startup: a chunk-loading spiral, the flowerbed loading in tile by tile, then the logo builds itself block by block. */
const CINE = {
  SPIRAL_END: 1.25,
  REVEAL_START: 1.05,
  REVEAL_END: 2.9,
  TILE_FADE: 0.28,
  LOGO_START: 2.0,
  LOGO_DROP: 0.5,
  TITLE_IN: 3.05,
  QUOTE: 3.6,
  OUT: 4.9,
  END: 5.7,
  TILE: 40,
  SPIRAL_CELLS: 13,
  SPIRAL_SIZE: 9,
  LOGO_GRID: 10,
  TITLE: 'UNK CLIENT',
  QUOTE_TEXT: '"If Im not The Best, Then what am i?"',
  COLORS: ['#e879f9', '#c026d3', '#a855f7', '#d8b4fe', '#7e22ce', '#6b21a8'],
  GOLD_FILTER: 'sepia(1) saturate(2.4) hue-rotate(-12deg) brightness(.92)',
  // The 1 in 100 version: the title comes in spelled wrong and has to fix itself.
  RARE_ODDS: 100,
  RARE_TITLE: 'UNK CIENT',
  RARE_QUOTE: 'hold on',
  RARE_FIX: 3.9,
  RARE_FIXED_QUOTE: 'ok we good',
};

const clamp01 = (value) => Math.max(0, Math.min(1, value));
const easeOutBack = (p) => 1 + 2.4 * (p - 1) ** 3 + 1.4 * (p - 1) ** 2;

function buildCineTitle(text) {
  const title = $('#cine-title');
  title.replaceChildren();
  [...text].forEach((letter, i) => {
    const span = el('span', 'cine-letter', letter === ' ' ? '\u00a0' : letter);
    span.style.animationDelay = `${i * 0.045}s`;
    title.append(span);
  });
}

/** Spiral order, like Minecraft's world loading map: ring by ring outward from the middle. */
function spiralOrder(cols, rows) {
  const cx = (cols - 1) / 2;
  const cy = (rows - 1) / 2;
  const cells = [];
  for (let y = 0; y < rows; y++) {
    for (let x = 0; x < cols; x++) {
      const ring = Math.max(Math.abs(x - cx), Math.abs(y - cy));
      const angle = (Math.atan2(y - cy, x - cx) + Math.PI * 2.5) % (Math.PI * 2);
      cells.push({ x, y, order: ring * 10 + angle / (Math.PI * 2) });
    }
  }
  cells.sort((a, b) => a.order - b.order);
  cells.forEach((cell, i) => {
    cell.rank = cells.length > 1 ? i / (cells.length - 1) : 0;
    cell.color = CINE.COLORS[(cell.x * 7 + cell.y * 13) % CINE.COLORS.length];
  });
  return cells;
}

function drawSpiral(ctx, w, h, t, cells) {
  const fade = 1 - clamp01((t - CINE.SPIRAL_END) / 0.3);
  if (fade <= 0) return;
  const size = CINE.SPIRAL_SIZE;
  const span = CINE.SPIRAL_CELLS * size;
  const left = Math.round(w / 2 - span / 2);
  const top = Math.round(h / 2 - span / 2);
  const filled = Math.floor(clamp01(t / CINE.SPIRAL_END) * cells.length);
  ctx.globalAlpha = fade;
  for (let i = 0; i < filled; i++) {
    const cell = cells[i];
    ctx.fillStyle = cell.color;
    ctx.fillRect(left + cell.x * size, top + cell.y * size, size - 1, size - 1);
  }
  ctx.fillStyle = '#d8b4fe';
  ctx.font = "700 16px 'Pixelify Sans', sans-serif";
  ctx.textAlign = 'center';
  ctx.fillText(`${Math.round((filled / cells.length) * 100)}%`, w / 2, top + span + 26);
  ctx.globalAlpha = 1;
}

/** Black tiles over the flowerbed clear in the same spiral, each flashing purple as it goes. */
function drawReveal(ctx, t, tiles) {
  const spread = CINE.REVEAL_END - CINE.REVEAL_START - CINE.TILE_FADE;
  for (const tile of tiles) {
    const local = (t - CINE.REVEAL_START - tile.rank * spread) / CINE.TILE_FADE;
    if (local >= 1) continue;
    const x = tile.x * CINE.TILE;
    const y = tile.y * CINE.TILE;
    if (local < 0) {
      ctx.fillStyle = '#000';
      ctx.fillRect(x, y, CINE.TILE, CINE.TILE);
    } else {
      ctx.fillStyle = `rgba(0, 0, 0, ${1 - local})`;
      ctx.fillRect(x, y, CINE.TILE, CINE.TILE);
      ctx.fillStyle = `rgba(168, 85, 247, ${(1 - local) * 0.7})`;
      ctx.fillRect(x + 1, y + 1, CINE.TILE - 2, CINE.TILE - 2);
    }
  }
}

/** The logo drops in as blocks, bottom row first, like it's being built. */
function drawLogo(ctx, t, logo, image, rare) {
  if (!image.complete || !image.naturalWidth || t < CINE.LOGO_START) return;
  const grid = CINE.LOGO_GRID;
  const cell = logo.size / grid;
  const source = image.naturalWidth / grid;
  const shake = rare && t < CINE.RARE_FIX ? Math.sin(t * 22) * 4 : 0;
  ctx.imageSmoothingEnabled = false;
  if (state.gold) ctx.filter = CINE.GOLD_FILTER;
  for (const block of logo.blocks) {
    const p = clamp01((t - CINE.LOGO_START - block.delay) / CINE.LOGO_DROP);
    if (p <= 0) continue;
    const drop = (1 - easeOutBack(p)) * logo.fall;
    ctx.globalAlpha = clamp01(p * 4);
    ctx.drawImage(image, block.col * source, block.row * source, source, source,
      Math.round(logo.x + block.col * cell + shake), Math.round(logo.y + block.row * cell - drop), Math.ceil(cell), Math.ceil(cell));
  }
  ctx.globalAlpha = 1;
  ctx.filter = 'none';
}

function logoBlocks() {
  const blocks = [];
  for (let row = 0; row < CINE.LOGO_GRID; row++) {
    for (let col = 0; col < CINE.LOGO_GRID; col++) {
      blocks.push({ row, col, delay: (CINE.LOGO_GRID - 1 - row) * 0.055 + Math.random() * 0.14 });
    }
  }
  return blocks;
}

function playCinematic() {
  const box = $('#cinematic');
  const finish = () => {
    box.remove();
    document.body.classList.remove('cine-running');
  };
  if (!state.intro || !animationsOn()) {
    finish();
    return Promise.resolve();
  }

  const rare = Math.floor(Math.random() * CINE.RARE_ODDS) === 0;
  return new Promise((resolve) => {
    const canvas = $('#cine-canvas');
    const ctx = canvas.getContext('2d');
    const stack = $('#cine-stack');
    const quote = $('#cine-quote');
    const image = new Image();
    image.src = 'logo.png';
    const spiral = spiralOrder(CINE.SPIRAL_CELLS, CINE.SPIRAL_CELLS);
    const logo = { blocks: logoBlocks() };
    let tiles = [];

    const resize = () => {
      canvas.width = innerWidth;
      canvas.height = innerHeight;
      tiles = spiralOrder(Math.ceil(innerWidth / CINE.TILE), Math.ceil(innerHeight / CINE.TILE));
      // The canvas logo lands exactly where the invisible logo sits in the title stack.
      const spot = $('#cine-logo').getBoundingClientRect();
      Object.assign(logo, { x: spot.left, y: spot.top, size: spot.width, fall: innerHeight * 0.55 });
    };
    buildCineTitle(rare ? CINE.RARE_TITLE : CINE.TITLE);
    resize();
    addEventListener('resize', resize);
    document.body.classList.add('cine-running');

    const started = performance.now();
    let done = false;
    let fixed = false;
    const end = () => {
      if (done) return;
      done = true;
      removeEventListener('resize', resize);
      removeEventListener('keydown', end);
      finish();
      resolve();
    };
    box.onclick = end;
    addEventListener('keydown', end);

    const frame = (now) => {
      if (done) return;
      const t = (now - started) / 1000;
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      drawReveal(ctx, t, tiles);
      drawSpiral(ctx, canvas.width, canvas.height, t, spiral);
      drawLogo(ctx, t, logo, image, rare);
      // The canvas paints the black itself from the first frame on.
      box.style.setProperty('--black', 0);

      const leave = clamp01((t - CINE.OUT) / (CINE.END - CINE.OUT));
      canvas.style.opacity = 1 - leave;
      stack.style.opacity = t >= CINE.TITLE_IN ? 1 - leave : 0;
      if (t >= CINE.TITLE_IN && !stack.classList.contains('shown')) stack.classList.add('shown');
      if (rare) {
        if (t >= CINE.RARE_FIX && !fixed) {
          fixed = true;
          buildCineTitle(CINE.TITLE);
        }
        quote.textContent = t < CINE.QUOTE ? '' : fixed ? CINE.RARE_FIXED_QUOTE : CINE.RARE_QUOTE;
      } else if (t >= CINE.QUOTE) {
        quote.textContent = CINE.QUOTE_TEXT.slice(0, Math.floor((t - CINE.QUOTE) * 45));
      }
      if (t >= CINE.OUT) {
        box.classList.add('leaving');
        document.body.classList.remove('cine-running');
      }
      if (t >= CINE.END) end();
      else requestAnimationFrame(frame);
    };
    requestAnimationFrame(frame);
    // Windows stops animating a launcher that opens behind something else, so this makes sure the intro still ends.
    setTimeout(end, (CINE.END + 1) * 1000);
  });
}

/** A short burst when you press Play. */
function launchFx() {
  if (!animationsOn()) return;
  const box = el('div');
  box.id = 'launch-fx';
  const words = el('div', 'launch-words');
  'LOADING IN'.split('').forEach((letter, i) => {
    const span = el('span', 'cine-letter', letter === ' ' ? '\u00a0' : letter);
    span.style.animationDelay = `${i * 0.04}s`;
    words.append(span);
  });
  box.append(words);
  document.body.append(box);
  setTimeout(() => box.remove(), 1500);
}

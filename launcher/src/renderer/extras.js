/* Secrets: the gold theme, the secret song, the aim trainer, and the fake error. */
const AURA_ERROR_ODDS = 150;
const AIM = {
  W: 640,
  H: 360,
  SECONDS: 40,
  HEARTS: 3,
  BEST_KEY: 'unk-aim-best',
  LIFE_START: 1.6,
  LIFE_END: 0.75,
  SPAWN_START: 0.85,
  SPAWN_END: 0.38,
  SIZE: 26,
  COMBO_STEP: 5,
  // Pixel heads as 8x8 grids: 0 is skin, 1 is black, 2 is the eye color.
  HEADS: {
    creeper: { colors: ['#5fbf3a', '#4aa72f', '#0b0b0b'], pixels: ['00000000', '01100110', '01100110', '00011000', '00111100', '00111100', '00100100', '00000000'].join('') },
    zombie: { colors: ['#4e8a3c', '#43792f', '#1f3550'], pixels: ['00000000', '00000000', '00000000', '00000000', '02200220', '00011000', '00111100', '00000000'].join('') },
    enderman: { colors: ['#161616', '#101010', '#d86fff'], pixels: ['00000000', '00000000', '00000000', '00000000', '22200222', '00000000', '00000000', '00000000'].join('') },
  },
};

/* Gold theme */
async function toggleGold() {
  await saveSetting({ gold: !state.gold });
  toast(state.gold ? 'Gold theme unlocked' : 'Back to purple');
}

/* Secret song */
function toggleSecretSong() {
  const on = !document.body.classList.contains('secret-night');
  document.body.classList.toggle('secret-night', on);
  if (on) {
    playEggTrack('secret');
    toast('Secret song found');
  } else {
    stopEggTrack();
  }
}

/* Fake error */
function showAuraError() {
  $('#aura-error').hidden = false;
}

function setupAuraError() {
  $('#aura-ok').onclick = () => ($('#aura-error').hidden = true);
  $('#aura-more').onclick = () => {
    $('#aura-error').hidden = true;
    toast('Aura levels are now illegal');
  };
}

/* Aim trainer: mob heads pop up and shrink away. Click them before they're gone. Miss three and you're out. */
function readBest() {
  try {
    return Number(localStorage.getItem(AIM.BEST_KEY)) || 0;
  } catch {
    return 0;
  }
}

function saveBest(best) {
  try {
    localStorage.setItem(AIM.BEST_KEY, String(best));
  } catch {
    // Storage can be unavailable, and then the high score just lasts for this launch.
  }
}

const aim = { running: false, best: 0 };

function drawHead(ctx, kind, x, y, size) {
  const head = AIM.HEADS[kind];
  const pixel = size / 8;
  for (let i = 0; i < 64; i++) {
    const shade = (i * 7 + Math.floor(i / 8) * 3) % 5 === 0 ? 1 : 0;
    const mark = Number(head.pixels[i]);
    ctx.fillStyle = mark === 2 ? head.colors[2] : mark === 1 ? '#0b0b0b' : head.colors[shade];
    ctx.fillRect(Math.floor(x - size / 2 + (i % 8) * pixel), Math.floor(y - size / 2 + Math.floor(i / 8) * pixel), Math.ceil(pixel), Math.ceil(pixel));
  }
}

function drawHearts(ctx, hearts) {
  for (let i = 0; i < AIM.HEARTS; i++) {
    const x = 12 + i * 22;
    ctx.fillStyle = i < hearts ? '#e11d48' : '#3b2a33';
    ctx.fillRect(x + 2, 12, 6, 4);
    ctx.fillRect(x + 10, 12, 6, 4);
    ctx.fillRect(x, 16, 18, 6);
    ctx.fillRect(x + 2, 22, 14, 4);
    ctx.fillRect(x + 6, 26, 6, 3);
  }
}

function startAim() {
  const box = $('#aim');
  const canvas = $('#aim-canvas');
  const ctx = canvas.getContext('2d');
  canvas.width = AIM.W;
  canvas.height = AIM.H;
  ctx.imageSmoothingEnabled = false;
  box.hidden = false;
  aim.best = Math.max(aim.best, readBest());

  const scene = new Image();
  scene.src = sceneUrl();
  const game = { score: 0, hits: 0, shots: 0, combo: 0, hearts: AIM.HEARTS, left: AIM.SECONDS, spawn: 0.5, targets: [], pops: [], mouse: { x: AIM.W / 2, y: AIM.H / 2 } };
  aim.game = game;
  aim.running = true;
  let last = performance.now();

  const toGame = (e) => {
    const rect = canvas.getBoundingClientRect();
    return { x: ((e.clientX - rect.left) / rect.width) * AIM.W, y: ((e.clientY - rect.top) / rect.height) * AIM.H };
  };
  canvas.onmousemove = (e) => {
    game.mouse = toGame(e);
  };
  canvas.onmousedown = (e) => {
    if (!aim.running) return;
    const at = toGame(e);
    game.shots++;
    const hit = game.targets.find((t) => Math.abs(at.x - t.x) < t.size / 2 + 3 && Math.abs(at.y - t.y) < t.size / 2 + 3);
    if (hit) {
      hit.dead = true;
      game.hits++;
      game.combo++;
      const multiplier = 1 + Math.floor(game.combo / AIM.COMBO_STEP);
      game.score += multiplier;
      game.pops.push({ x: hit.x, y: hit.y, age: 0, text: multiplier > 1 ? `+${multiplier}` : '+1' });
    } else {
      game.combo = 0;
    }
  };

  const frame = (now) => {
    if (!aim.running) return;
    const dt = Math.min(0.05, (now - last) / 1000);
    last = now;
    game.left -= dt;
    game.spawn -= dt;
    const pace = clamp01((AIM.SECONDS - game.left) / AIM.SECONDS);
    if (game.spawn <= 0) {
      game.spawn = AIM.SPAWN_START + (AIM.SPAWN_END - AIM.SPAWN_START) * pace;
      const kinds = Object.keys(AIM.HEADS);
      game.targets.push({
        x: 40 + Math.random() * (AIM.W - 80),
        y: 60 + Math.random() * (AIM.H - 100),
        kind: kinds[Math.floor(Math.random() * kinds.length)],
        age: 0,
        life: AIM.LIFE_START + (AIM.LIFE_END - AIM.LIFE_START) * pace,
        size: AIM.SIZE,
      });
    }

    ctx.drawImage(scene, 0, 0, AIM.W, AIM.H);
    ctx.fillStyle = 'rgba(11, 7, 20, .6)';
    ctx.fillRect(0, 0, AIM.W, AIM.H);

    for (const target of game.targets) {
      target.age += dt;
      const p = target.age / target.life;
      // Pops in big, then shrinks until it's gone.
      target.size = AIM.SIZE * (p < 0.12 ? 0.6 + (p / 0.12) * 0.6 : 1.2 - p * 0.75);
      if (p >= 1 && !target.dead) {
        target.dead = true;
        game.combo = 0;
        game.hearts--;
      }
      if (!target.dead) drawHead(ctx, target.kind, target.x, target.y, target.size);
    }
    game.targets = game.targets.filter((t) => !t.dead);

    ctx.font = "700 16px 'Pixelify Sans', sans-serif";
    ctx.textAlign = 'center';
    for (const pop of game.pops) {
      pop.age += dt;
      ctx.globalAlpha = 1 - pop.age / 0.6;
      ctx.fillStyle = '#e879f9';
      ctx.fillText(pop.text, pop.x, pop.y - 18 - pop.age * 40);
    }
    ctx.globalAlpha = 1;
    game.pops = game.pops.filter((pop) => pop.age < 0.6);

    // Crosshair.
    const { x, y } = game.mouse;
    ctx.fillStyle = '#f6f1ff';
    ctx.fillRect(Math.round(x) - 7, Math.round(y) - 1, 5, 2);
    ctx.fillRect(Math.round(x) + 2, Math.round(y) - 1, 5, 2);
    ctx.fillRect(Math.round(x) - 1, Math.round(y) - 7, 2, 5);
    ctx.fillRect(Math.round(x) - 1, Math.round(y) + 2, 2, 5);
    drawHearts(ctx, game.hearts);

    const accuracy = game.shots ? Math.round((game.hits / game.shots) * 100) : 100;
    if (game.left <= 0 || game.hearts <= 0) {
      aim.running = false;
      aim.best = Math.max(aim.best, game.score);
      saveBest(aim.best);
      const why = game.hearts <= 0 ? 'Out of hearts.' : 'Time!';
      $('#aim-status').textContent = `${why} Score ${game.score}, ${accuracy}% accuracy. Best ${aim.best}.`;
      $('#aim-again').hidden = false;
      return;
    }
    const combo = game.combo >= AIM.COMBO_STEP ? `   Combo x${1 + Math.floor(game.combo / AIM.COMBO_STEP)}` : '';
    $('#aim-status').textContent = `Score ${game.score}   ${accuracy}%   Time ${Math.ceil(game.left)}   Best ${aim.best}${combo}`;
    requestAnimationFrame(frame);
  };
  $('#aim-again').hidden = true;
  requestAnimationFrame(frame);
}

function closeAim() {
  aim.running = false;
  $('#aim').hidden = true;
}

function setupExtras() {
  setupAuraError();
  $('#aim-close').onclick = closeAim;
  $('#aim-again').onclick = startAim;
  if (Math.floor(Math.random() * AURA_ERROR_ODDS) === 0) setTimeout(showAuraError, 7000);
}

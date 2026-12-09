const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => [...document.querySelectorAll(selector)];

const FREESTYLE_LINK = 'https://www.tiktok.com/@freestylepkreal?is_from_webapp=1&sender_device=pc';
const GHOST_LINK = 'https://www.youtube.com/@ghostbytmg';
const SLOW_MS = 2500;
const LOGO_CLICKS_FOR_EGG = 7;
const KONAMI = 'ArrowUp ArrowUp ArrowDown ArrowDown ArrowLeft ArrowRight ArrowLeft ArrowRight b a';
const DEFAULT_SKIN = 'default-skin.png';
const HOME_SERVER_COUNT = 4;
const CONSOLE_RENDER_LIMIT = 1500;

const LINKS = [
  { label: 'UNK on YouTube', sub: '@UNK12391', url: 'https://www.youtube.com/@UNK12391' },
  { label: 'UNKISM on YouTube', sub: '@UNKISM12391', url: 'https://www.youtube.com/@UNKISM12391' },
  { label: 'UNKISM on TikTok', sub: '@unkism12391', url: 'https://www.tiktok.com/@unkism12391' },
  { label: 'UNK on TikTok', sub: '@unk12391', url: 'https://www.tiktok.com/@unk12391' },
];

const GLAZE = [
  'UNK is the greatest to ever touch a keyboard',
  'Mojang wishes they had UNK',
  "UNK doesn't lag. The server lags behind UNK",
  "Scientists can't explain UNK's aim",
  'UNK once won a fight by loading in',
  'Herobrine checks under his bed for UNK',
  "UNK's FPS is just a suggestion",
  'Creepers apologize before exploding near UNK',
  'The flowers bloom when UNK logs on',
  'UNK blinks and the chunk loads',
  'UNK made a whole client because the game wasn\'t good enough',
  'The Ender Dragon respawns just to see UNK again',
  'Villagers give UNK a discount out of fear',
  'Your favorite PvPer has UNK as their wallpaper',
  'UNK\'s crosshair aims itself out of respect',
  'Anti-cheat flagged UNK for being too good, then apologized',
  'UNK doesn\'t press W. The world moves backwards',
  'Water buckets clutch themselves around UNK',
  'Netherite is just UNK\'s starter gear',
  'UNK has a 1.21.11 on a 10 scale',
  'Iron golems salute when UNK walks by',
  'If UNK loses, the server was wrong',
  'Phantoms stay up all night worrying about UNK',
  'UNK touched grass once and it became a flowerbed',
  'They said you can\'t be the best. UNK asked what else there is',
];

const FACTS = [
  'Built different. Scientifically confirmed by nobody.',
  'Has never missed a shot, according to UNK.',
  'Literally the reason this client exists.',
  'Has more flowers in one launcher than most people have seen in their life.',
  'Every death on record was the server\'s fault.',
  'Coded an entire client just to admire one pixel head.',
];

const STATS = [
  ['10,000%', 'aim accuracy'],
  ['-5 ms', 'ping'],
  ['0*', 'deaths (*lag)'],
  ['999', 'CPS on a bad day'],
  ['1 of 1', 'UNKs in existence'],
  ['100%', 'self glaze rating'],
];

const REVIEWS = [
  ['Creeper', 'Exploded out of respect. Would do it again.'],
  ['Random Villager', 'Hrmm. Hrmm hrmm. (He means five stars.)'],
  ['Ender Dragon', 'I just live here until UNK needs the XP.'],
  ['Herobrine', 'I removed myself from the game after seeing the crosshair.'],
  ['Some Guy In Spawn', 'UNK killed me 40 times and I said thank you every time.'],
];

const RANKS = [
  [1, 'Glaze rank: Casual Fan'],
  [10, 'Glaze rank: Certified Glazer'],
  [25, 'Glaze rank: UNK Believer'],
  [50, 'Glaze rank: Professional Glazer'],
  [100, 'Glaze rank: Donut'],
  [250, 'Glaze rank: Please go outside'],
];

const RARE_GREETINGS = ['Welcome back, Legend', 'Oh look, the best player alive', 'They missed you', 'Touch grass? Not today', 'Skill issue detected nearby'];
const RARE_GREETING_ODDS = 12;
const LOVE_CLICKS = 13;
const LOVE_WINDOW_MS = 9000;

const SLOW_LINES = ['your internet is shit', 'bro is on dial-up', 'did you pay the wifi bill', 'tell your family to get off netflix'];
const OFFLINE_LINES = ['your internet just died lol', 'the wifi left you on read'];
const CATEGORIES = {
  mod: ['optimization', 'utility', 'decoration', 'adventure', 'magic', 'technology', 'storage', 'equipment', 'worldgen', 'library'],
  resourcepack: ['16x', '32x', '64x', 'realistic', 'simplistic', 'themed', 'vanilla-like', 'pvp'],
  shader: ['cartoon', 'cursed', 'fantasy', 'realistic', 'semi-realistic', 'vanilla-like'],
  modpack: ['adventure', 'combat', 'lightweight', 'multiplayer', 'optimization', 'quests', 'technology', 'magic', 'kitchen-sink'],
};
const LOADER_LABELS = { fabric: 'Fabric', quilt: 'Quilt', vanilla: 'Vanilla' };
const ACCENTS = {
  violet: '#9333ea', orchid: '#c026d3', indigo: '#4f46e5', rose: '#e11d48', sky: '#0284c7',
  teal: '#0d9488', lime: '#65a30d', amber: '#d97706', coral: '#ea580c',
  // Minecraft-flavored presets.
  grass: '#5d9b39', diamond: '#2bc7b9', redstone: '#c81e1e', emerald: '#17b04a', lapis: '#2a4fb8', stone: '#7d7d7d',
};
const CUSTOM_ACCENT = /^#[0-9a-f]{6}$/i;
const THEMES = [
  { id: 'dirt', name: 'Classic Dirt', note: 'The old Minecraft menu background' },
  { id: 'midnight', name: 'Midnight Bloom', note: 'Purple flowers under a crescent moon' },
  { id: 'dusk', name: 'Violet Dusk', note: 'Sunset glow over the field' },
  { id: 'morning', name: 'Pink Morning', note: 'Bright sky and soft pink blooms' },
  { id: 'aurora', name: 'Aurora', note: 'Northern lights over teal flowers' },
  { id: 'frost', name: 'Frost Bloom', note: 'A snowy field under a cold moon' },
];
const sceneUrl = () => `scenes/${THEMES.some((t) => t.id === state?.theme) ? state.theme : 'midnight'}.png`;

// Icons are drawn as pixel bitmaps so they match the rest of the art.
const ICONS = {
  home: ['......##......', '.....####.....', '....######....', '...########...', '..##########..', '.############.', '..##########..', '..###....###..', '..###....###..', '..###....###..', '..###....###..'],
  library: ['.############.', '.#..........#.', '.############.', '..#........#..', '..#.######.#..', '..#........#..', '..#........#..', '..##########..'],
  browse: ['....######....', '..##..##..##..', '.#...#..#...#.', '.#...#..#...#.', '.############.', '.#...#..#...#.', '.#...#..#...#.', '.############.', '.#...#..#...#.', '..##..##..##..', '....######....'],
  servers: ['.############.', '.#..........#.', '.#.##.....#.#.', '.#..........#.', '.############.', '.#..........#.', '.#.##.....#.#.', '.#..........#.', '.############.'],
  wardrobe: ['......##......', '.....#..#.....', '......##......', '......#.......', '.....###......', '...##...##....', '.##.......##..', '##############'],
  console: ['##############', '#............#', '#.#..........#', '#..#.........#', '#...#........#', '#..#..####...#', '#.#..........#', '#............#', '##############'],
  glaze: ['.....####.....', '...#.####.#...', '..###.##.###..', '.####.##.####.', '..##.####.##..', '.####.##.####.', '..###.##.###..', '...#.####.#...', '.....####.....', '......##......', '......##......', '....######....'],
  settings: ['.....####.....', '..#..####..#..', '.###.####.###.', '..##########..', '...###..###...', '####......####', '####......####', '...###..###...', '..##########..', '.###.####.###.', '..#..####..#..', '.....####.....'],
};
const NAV = [
  ['home', 'Home'], ['library', 'Library'], ['browse', 'Browse'], ['servers', 'Servers'], ['wardrobe', 'Wardrobe'],
  ['console', 'Console'], ['glaze', 'Self Glaze'],
];

let state;
let toastTimer;
let discover = { type: 'mod', sort: 'relevance', category: '', page: 0, query: '' };
let searchToken = 0;
let homeViewer;
let wardrobeViewer;
let look = { skin: DEFAULT_SKIN, cape: null, slim: false };
let glazeCount = 0;
let logoClicks = 0;
let keyHistory = [];
let slowShown = 0;
let typedLetters = '';
let lookRequest = 0;
let currentPage = 'home';
let loveClicks = [];
let consoleLines = [];
let contentType = 'mod';
let newLoader = 'fabric';
const pings = new Map();
const pick = (list) => list[Math.floor(Math.random() * list.length)];

/* Sound */
const playSound = new Audio('sounds/play.ogg');
playSound.volume = 0.5;

function toast(message) {
  const box = $('#toast');
  box.textContent = message;
  box.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => box.classList.remove('show'), 3500);
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

/* Smooth, filled icons with rounded corners, so they match the Play button. */
const ring = (cx, cy, r) => `M${cx - r} ${cy}a${r} ${r} 0 1 0 ${2 * r} 0a${r} ${r} 0 1 0 ${-2 * r} 0Z`;
const SOFT_ICONS = {
  home: [['M4 11 L12 4 L20 11 V20 H14.5 V15 H9.5 V20 H4 Z']],
  library: [['M4 5 H8 V20 H4 Z'], ['M10 5 H14 V20 H10 Z'], ['M15.6 6.6 L18.9 5.7 L21 19 L17.7 19.9 Z']],
  browse: [[`${ring(10.5, 10.5, 7)}${ring(10.5, 10.5, 3.8)}`, 'evenodd'], ['M15 13.6 L20.6 19.2 L19.2 20.6 L13.6 15 Z']],
  servers: [['M4 4.5 H20 V10.5 H4 Z'], ['M4 13.5 H20 V19.5 H4 Z'], ['M7 7.5 H9', 'cut-line'], ['M7 16.5 H9', 'cut-line'], ['M15 7.5 H17', 'cut-line'], ['M15 16.5 H17', 'cut-line']],
  wardrobe: [['M8 4 L3.8 7 L5.6 11 L7.6 10.2 V20 H16.4 V10.2 L18.4 11 L20.2 7 L16 4 C14.6 6.6 9.4 6.6 8 4 Z']],
  console: [['M3 5 H21 V19 H3 Z'], ['M6.8 9.2 L9.6 12 L6.8 14.8', 'cut-line'], ['M11.6 15 H16', 'cut-line']],
  glaze: [[[0, 72, 144, 216, 288].map((a) => {
    const t = (a - 90) * Math.PI / 180;
    return ring(12 + Math.cos(t) * 4.6, 11 + Math.sin(t) * 4.6, 3.6);
  }).join('')], [ring(12, 11, 1.9), 'cut'], ['M12 17 V21.5', 'line']],
  phone: [['M7.5 2.5 H16.5 Q18.5 2.5 18.5 4.5 V19.5 Q18.5 21.5 16.5 21.5 H7.5 Q5.5 21.5 5.5 19.5 V4.5 Q5.5 2.5 7.5 2.5 Z'], ['M10.5 18.2 H13.5', 'cut-line']],
  settings: [['M4 5.3 H20 V6.7 H4 Z'], ['M4 11.3 H20 V12.7 H4 Z'], ['M4 17.3 H20 V18.7 H4 Z'], [ring(9, 6, 2.6)], [ring(15.5, 12, 2.6)], [ring(8, 18, 2.6)]],
};

function icon(name) {
  const soft = SOFT_ICONS[name];
  if (soft) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    svg.classList.add('soft-icon');
    for (const [d, kind] of soft) {
      const path = document.createElementNS(ns, 'path');
      path.setAttribute('d', d);
      path.setAttribute('stroke-linejoin', 'round');
      path.setAttribute('stroke-linecap', 'round');
      if (kind === 'cut' ) {
        path.setAttribute('class', 'icon-cut');
      } else if (kind === 'cut-line') {
        path.setAttribute('class', 'icon-cut-line');
        path.setAttribute('fill', 'none');
        path.setAttribute('stroke-width', '1.8');
      } else if (kind === 'line') {
        path.setAttribute('fill', 'none');
        path.setAttribute('stroke', 'currentColor');
        path.setAttribute('stroke-width', '1.8');
      } else {
        path.setAttribute('fill', 'currentColor');
        path.setAttribute('stroke', 'currentColor');
        path.setAttribute('stroke-width', '1.6');
        if (kind === 'evenodd') path.setAttribute('fill-rule', 'evenodd');
      }
      svg.append(path);
    }
    return svg;
  }
  const rows = ICONS[name];
  const width = Math.max(...rows.map((r) => r.length));
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns, 'svg');
  svg.setAttribute('viewBox', `0 0 ${width} ${Math.max(width, rows.length)}`);
  svg.setAttribute('fill', 'currentColor');
  svg.setAttribute('shape-rendering', 'crispEdges');
  svg.setAttribute('aria-hidden', 'true');
  const offset = Math.floor((width - rows.length) / 2);
  rows.forEach((row, y) => {
    [...row].forEach((c, x) => {
      if (c !== '#') return;
      const pixel = document.createElementNS(ns, 'rect');
      pixel.setAttribute('x', x);
      pixel.setAttribute('y', y + Math.max(offset, 0));
      pixel.setAttribute('width', 1);
      pixel.setAttribute('height', 1);
      svg.append(pixel);
    });
  });
  return svg;
}

function cleanError(err) {
  return err.message.replace(/^Error invoking remote method '[^']+': (Error: )?/, '');
}

function compact(n) {
  if (n >= 1e6) return `${(n / 1e6).toFixed(1)}M`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(1)}K`;
  return String(n);
}

function timeAgo(when) {
  const minutes = Math.round((Date.now() - when) / 60000);
  if (minutes < 1) return 'just now';
  if (minutes < 60) return `${minutes}m ago`;
  if (minutes < 1440) return `${Math.round(minutes / 60)}h ago`;
  return `${Math.round(minutes / 1440)}d ago`;
}

function formatPlaytime(seconds) {
  const minutes = Math.round(seconds / 60);
  return minutes < 60 ? `${minutes}m played` : `${(minutes / 60).toFixed(1)}h played`;
}

const playtime = () => formatPlaytime(state.playSeconds);

/* Petals */
function animationsOn() {
  return state?.animations !== false && !matchMedia('(prefers-reduced-motion: reduce)').matches;
}

function startPetals() {
  const canvas = $('#petals');
  const ctx = canvas.getContext('2d');
  const petals = Array.from({ length: 34 }, () => ({
    x: Math.random(),
    y: Math.random(),
    fall: 0.00003 + Math.random() * 0.00006,
    drift: 0.00002 + Math.random() * 0.00003,
    size: 3 + Math.floor(Math.random() * 2) * 2,
    phase: Math.random() * 6,
    color: pick(['#e879f9', '#c026d3', '#a855f7', '#d8b4fe']),
  }));
  const resize = () => {
    canvas.width = innerWidth;
    canvas.height = innerHeight;
  };
  addEventListener('resize', resize);
  resize();

  let last = performance.now();
  const frame = (now) => {
    const dt = now - last;
    last = now;
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    if (state.petals === false) {
      requestAnimationFrame(frame);
      return;
    }
    for (const p of petals) {
      if (animationsOn()) {
        p.y += p.fall * dt;
        p.x += p.drift * dt;
      }
      if (p.y > 1.02) p.y = -0.02;
      if (p.x > 1.02) p.x = -0.02;
      const x = Math.round(p.x * canvas.width + Math.sin(now / 1600 + p.phase) * 16);
      const y = Math.round(p.y * canvas.height);
      ctx.globalAlpha = 0.75;
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.ellipse(x, y, p.size + 1, (p.size + 1) * 0.55, now / 2400 + p.phase, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;
    requestAnimationFrame(frame);
  };
  requestAnimationFrame(frame);
}

function petalBurst(x, y) {
  if (!animationsOn()) return;
  for (let i = 0; i < 18; i++) {
    const bit = el('div', 'burst');
    bit.style.left = `${x}px`;
    bit.style.top = `${y}px`;
    bit.style.background = pick(['#e879f9', '#c026d3', '#a855f7', '#d8b4fe']);
    bit.style.setProperty('--dx', `${(Math.random() - 0.5) * 320}px`);
    bit.style.setProperty('--dy', `${Math.random() * 280 - 100}px`);
    document.body.append(bit);
    setTimeout(() => bit.remove(), 1000);
  }
}

/** Shows a spinning flower, then roasts your internet if the wait drags on. */
async function withLoader(target, work) {
  const loader = el('div', 'loader');
  const flower = el('div', 'petal-spin');
  for (let i = 0; i < 9; i++) flower.append(el('i'));
  loader.append(flower, el('div', '', 'Loading'));
  target.replaceChildren(loader);
  const timer = setTimeout(() => {
    loader.classList.add('slow');
    const line = el('div');
    SLOW_LINES[slowShown++ % SLOW_LINES.length].split(' ').forEach((word, i) => {
      const span = el('span', '', word);
      span.style.animationDelay = `${i * 0.08}s`;
      line.append(span, ' ');
    });
    loader.replaceChildren(flower, line);
  }, SLOW_MS);
  try {
    return await work();
  } finally {
    clearTimeout(timer);
  }
}

/* Navigation */
function buildRail() {
  const rail = $('#rail');
  for (const [page, label] of NAV) {
    const item = el('button', `rail-item${page === 'glaze' ? ' flower' : ''}${page === 'home' ? ' active' : ''}`);
    item.dataset.page = page;
    item.append(icon(page), el('span', '', label));
    item.onclick = () => showPage(page);
    rail.append(item);
  }
  rail.prepend(railMarker());
  // Not a page: it pops UNK Phone out, the same as Alt+P in game.
  const phone = el('button', 'rail-item');
  phone.title = 'UNK Phone (Alt+P)';
  phone.append(icon('phone'), el('span', '', 'Phone'));
  phone.onclick = () => window.unk.phone.toggle();
  rail.append(phone);
  const settings = el('button', 'rail-item rail-push');
  settings.dataset.page = 'settings';
  settings.append(icon('settings'), el('span', '', 'Settings'));
  settings.onclick = () => showPage('settings');
  const account = el('div');
  account.id = 'account';
  const button = el('button');
  button.id = 'account-button';
  button.setAttribute('aria-haspopup', 'true');
  const menu = el('div');
  menu.id = 'account-menu';
  menu.hidden = true;
  account.append(button, menu);
  rail.append(settings, account);
}

function railMarker() {
  const marker = el('div');
  marker.id = 'rail-marker';
  return marker;
}

function moveRailMarker(name) {
  const target = $(`.rail-item[data-page=${name}]`);
  $('#rail-marker').style.transform = `translateY(${target.offsetTop}px)`;
}

/** Pages switch instantly. No transition. */
function showPage(name) {
  moveRailMarker(name);
  currentPage = name;
  $$('.rail-item').forEach((b) => b.classList.toggle('active', b.dataset.page === name));
  $$('.page').forEach((p) => p.classList.toggle('active', p.id === `page-${name}`));
  document.body.classList.toggle('dim', name !== 'home');
  if (name === 'library') renderInstances();
  if (name === 'browse') {
    renderBrowseTarget();
    if (!$('#search-results').children.length) runSearch();
  }
  if (name === 'servers') renderServers();
  if (name === 'wardrobe') renderWardrobe();
  if (name === 'console') renderConsole();
  if (name === 'home') renderHome();
}

/* Accounts */
function closeAccountMenu() {
  $('#account-menu').hidden = true;
}

async function signIn() {
  closeAccountMenu();
  try {
    state = await window.unk.login();
    afterAccountChange();
    toast(`Signed in as ${state.user.name}`);
  } catch (err) {
    toast(cleanError(err));
  }
}

function afterAccountChange() {
  renderAccount();
  renderPlay();
  loadSkin();
  renderAccountList();
}

function renderAccount() {
  const button = $('#account-button');
  button.replaceChildren();
  const face = el('img');
  face.src = 'logo.png';
  face.alt = '';
  button.append(face, el('span', '', state.user ? state.user.name : 'Sign in'));

  const menu = $('#account-menu');
  menu.replaceChildren();
  for (const acct of state.accounts) {
    const row = el('div', `account-row${state.user?.uuid === acct.uuid ? ' current' : ''}`);
    const use = el('button', '', acct.name);
    use.onclick = async () => {
      state = await window.unk.switchAccount(acct.uuid);
      closeAccountMenu();
      afterAccountChange();
      toast(`Switched to ${acct.name}`);
    };
    const remove = el('button', 'remove', 'Remove');
    remove.setAttribute('aria-label', `Remove ${acct.name}`);
    remove.onclick = async () => {
      state = await window.unk.removeAccount(acct.uuid);
      afterAccountChange();
    };
    row.append(use, remove);
    menu.append(row);
  }
  const add = el('button', '', state.accounts.length ? 'Add another account' : 'Sign in with Microsoft');
  add.id = 'account-add';
  add.onclick = signIn;
  menu.append(add);
}

/* Skins */
// The Home skin has no buttons. It breathes, watches your cursor, and every so often does something on its own.
const EMOTES = { wave: 2, look: 2.4, shift: 1.7, punch: 0.45, jump: 0.7, nod: 1 };
const skinMood = { lookX: 0, lookY: 0, yaw: 0, pitch: 0, emote: null, startedAt: 0, next: 5, queued: null };
const smoothstep = (p) => p * p * (3 - 2 * p);

/** Minecraft's sneak pose, from 0 (standing) to 1 (crouched). Set every frame so nothing sticks. */
function crouchPose(player, s) {
  const { skin, cape } = player;
  skin.body.rotation.x = 0.4538 * s;
  skin.body.position.z = -2.1244 * s;
  skin.body.position.y = -6 - 2.1037 * s;
  skin.head.position.y = -3.6183 * s;
  for (const arm of [skin.leftArm, skin.rightArm]) {
    arm.position.z = 0.1683 * s;
    arm.position.y = -2 - 2.5394 * s;
    arm.rotation.x = 0.4104 * s;
  }
  skin.leftLeg.position.z = -0.1 - 3.45 * s;
  skin.rightLeg.position.z = -0.1 - 3.45 * s;
  cape.position.y = 8 - 1.8512 * s;
  cape.position.z = -2 + 0.3366 * s;
  cape.rotation.x = 0.1885 + 0.2942 * s;
}

function doEmote(name, t) {
  skinMood.emote = name;
  skinMood.startedAt = t;
}

function homeAnimation() {
  return new window.skinview3d.FunctionAnimation((player, t, delta) => {
    const { skin } = player;
    const follow = 1 - Math.exp(-delta * 8);
    skinMood.yaw += (skinMood.lookX - skinMood.yaw) * follow;
    skinMood.pitch += (skinMood.lookY - skinMood.pitch) * follow;

    if (skinMood.queued) {
      doEmote(skinMood.queued, t);
      skinMood.queued = null;
    }
    if (!skinMood.emote && t > skinMood.next) doEmote(pick(Object.keys(EMOTES)), t);
    const name = skinMood.emote;
    const p = name ? (t - skinMood.startedAt) / EMOTES[name] : 0;
    if (name && p >= 1) {
      skinMood.emote = null;
      skinMood.next = t + 7 + Math.random() * 8;
    }
    const active = skinMood.emote;
    const env = active ? smoothstep(Math.min(1, p / 0.18, (1 - p) / 0.18)) : 0;

    // Breathing and a slow arm sway underneath everything.
    crouchPose(player, active === 'shift' ? Math.floor(p * 8) % 2 : 0);
    const sway = Math.cos(t * 2) * 0.03;
    skin.leftArm.rotation.z = sway + 0.06;
    skin.rightArm.rotation.z = -sway - 0.06;
    if (active !== 'shift') {
      skin.leftArm.rotation.x = Math.sin(t * 1.3) * 0.04;
      skin.rightArm.rotation.x = -Math.sin(t * 1.3) * 0.04;
    }
    player.position.y = 0;
    skin.body.rotation.y = skinMood.yaw * 0.2;
    skin.head.rotation.y = skinMood.yaw;
    skin.head.rotation.x = skinMood.pitch;

    if (active === 'wave') {
      skin.rightArm.rotation.x = -Math.PI * 0.95 * env;
      skin.rightArm.rotation.z = -0.1 + Math.sin(p * Math.PI * 8) * 0.45 * env;
    } else if (active === 'look') {
      skin.head.rotation.y = skinMood.yaw * (1 - env) + Math.sin(p * Math.PI * 2) * 0.9 * env;
    } else if (active === 'punch') {
      const swing = Math.sin(p * Math.PI);
      skin.rightArm.rotation.x = -1.7 * swing;
      skin.body.rotation.y = skinMood.yaw * 0.2 - 0.35 * swing;
    } else if (active === 'jump') {
      const hop = Math.sin(p * Math.PI);
      player.position.y = hop * 4;
      skin.leftArm.rotation.z += hop * 0.5;
      skin.rightArm.rotation.z -= hop * 0.5;
    } else if (active === 'nod') {
      skin.head.rotation.x = skinMood.pitch + Math.sin(p * Math.PI * 4) * 0.35 * env;
    }
  });
}

function watchCursor() {
  addEventListener('mousemove', (e) => {
    const box = $('#home-skin').getBoundingClientRect();
    if (!box.width) return;
    const dx = (e.clientX - (box.left + box.width / 2)) / (innerWidth / 2);
    const dy = (e.clientY - (box.top + box.height * 0.25)) / (innerHeight / 2);
    skinMood.lookX = Math.max(-0.9, Math.min(0.9, dx * 1.1));
    skinMood.lookY = Math.max(-0.5, Math.min(0.55, dy * 0.8));
  });
}

function applyLook3d(viewer) {
  Promise.resolve(viewer.loadSkin(look.skin, { model: look.slim ? 'slim' : 'default' })).catch(() => {});
  Promise.resolve(viewer.loadCape(look.cape)).catch(() => {});
}

/** Shows what the signed-in player is really wearing, straight from Mojang. */
async function loadSkin() {
  const request = ++lookRequest;
  look = { skin: DEFAULT_SKIN, cape: null, slim: false };
  if (state.user) {
    const worn = await window.unk.skin(state.user.uuid).catch(() => null);
    // Mojang can be slow. If a skin was changed while this was waiting, this answer is out of date.
    if (request !== lookRequest) return;
    look = worn || look;
  }
  $('#nametag').textContent = state.user ? state.user.name : 'UNK';
  if (homeViewer) applyLook3d(homeViewer);
  if (wardrobeViewer) applyLook3d(wardrobeViewer);
}

function makeViewer(canvas, width, height) {
  const viewer = new window.skinview3d.SkinViewer({ canvas, width, height, enableControls: true });
  viewer.controls.enableZoom = false;
  viewer.fov = 40;
  viewer.zoom = 0.9;
  return viewer;
}

function setupHomeSkin() {
  homeViewer = makeViewer($('#home-skin'), 300, 380);
  homeViewer.autoRotate = false;
  homeViewer.controls.enableRotate = false;
  homeViewer.playerObject.rotation.y = -0.3;
  homeViewer.animation = homeAnimation();
  // Click it and it swings at you.
  $('#home-skin').onclick = () => {
    skinMood.queued = 'punch';
  };
  watchCursor();
  loadSkin();
}

/* Servers */
function pingServer(address) {
  if (!pings.has(address)) pings.set(address, window.unk.servers.ping(address));
  return pings.get(address);
}

function serverCard(server, removable) {
  const card = el('div', 'server');
  card.tabIndex = 0;
  card.setAttribute('role', 'button');
  const image = el('img', 'server-icon');
  image.alt = '';
  image.src = 'logo.png';
  const text = el('div', 'server-text');
  text.append(el('div', 'server-name', server.name), el('div', 'server-sub', server.tag ? `${server.tag} · ${server.address}` : server.address));
  const count = el('div', 'server-count off');
  count.append(el('i'), el('span', '', '...'));
  card.append(image, text, count);
  // removable: true = one of your servers (★ adds it to Favorites, Remove deletes it);
  // 'favorite' = in Favorites (↑ ↓ to reorder, Remove takes it off).
  let actions = null;
  const action = (label, title, fn) => {
    if (!actions) {
      actions = el('div', 'server-actions');
      card.append(actions);
    }
    const b = el('button', 'server-action', label);
    b.title = title;
    b.onclick = async (e) => {
      e.stopPropagation();
      state = await fn();
      renderServers();
      renderHome();
    };
    actions.append(b);
  };
  if (removable === true) {
    const isFav = state.featured.some((f) => f.address === server.address);
    if (!isFav) action('★', 'Add to Favorites (shows on Home)', () => window.unk.favorites.add(server));
    action('Remove', 'Remove this server', () => window.unk.servers.remove(server.address));
  } else if (removable === 'favorite') {
    action('↑', 'Move up', () => window.unk.favorites.move(server.address, -1));
    action('↓', 'Move down', () => window.unk.favorites.move(server.address, 1));
    action('Remove', 'Remove from Favorites', () => window.unk.favorites.remove(server.address));
  }
  card.onclick = () => play(server.address);
  card.onkeydown = (e) => {
    if (e.key === 'Enter') play(server.address);
  };
  pingServer(server.address).then((r) => {
    count.classList.toggle('off', !r.online);
    count.lastChild.textContent = r.online ? compact(r.players) : 'Offline';
    if (r.favicon) image.src = r.favicon;
  });
  return card;
}

function renderServers() {
  $('#my-servers-block').hidden = !state.servers.length;
  $('#my-servers').replaceChildren(...state.servers.map((s) => serverCard(s, true)));
  $('#featured-servers').replaceChildren(...state.featured.map((s) => serverCard(s, 'favorite')));
}

/* Home */
function greetingWord() {
  const hour = new Date().getHours();
  if (hour < 12) return 'Good morning';
  if (hour < 18) return 'Good afternoon';
  return 'Good evening';
}

function renderHome() {
  $('#greeting').textContent = state.user ? `${greetingWord()}, ${state.user.name}` : greetingWord();
  $('#hero-chips').textContent = state.recent[0] ? `${playtime()}  ·  Last on ${state.recent[0].name}` : playtime();
  renderSwitch();
  $('#recent-block').hidden = !state.recent.length;
  $('#recent').replaceChildren(...state.recent.map((s) => serverCard(s, false)));
  $('#home-servers').replaceChildren(...state.featured.slice(0, HOME_SERVER_COUNT).map((s) => serverCard(s, false)));
}

function renderPlay() {
  $('#play').disabled = !state.user || state.playing;
  $('#play-more').disabled = !!state.playing;
  if (!state.user) $('#status').textContent = 'Sign in to play';
  else if (!state.playing) $('#status').textContent = state.lastPlayed ? `Last played ${timeAgo(state.lastPlayed)}` : 'Ready when you are';
}

function setBusy(busy) {
  $('#play').disabled = busy;
  $('#play-more').disabled = busy;
  $('#progress').hidden = !busy;
  if (!busy) $('#progress-bar').style.transform = 'scaleX(0)';
}

function closePlayMenu() {
  $('#play-menu').hidden = true;
  $('#play-more').setAttribute('aria-expanded', 'false');
}

function openPlayMenu() {
  const menu = $('#play-menu');
  menu.replaceChildren();
  for (const server of [...state.servers, ...state.featured]) {
    const item = el('button');
    item.append(el('span', '', server.name), el('small', '', server.tag || ''));
    item.onclick = () => {
      closePlayMenu();
      play(server.address);
    };
    menu.append(item);
  }
  menu.hidden = false;
  $('#play-more').setAttribute('aria-expanded', 'true');
}

async function play(server) {
  if (!state.user) {
    toast('Sign in first');
    return;
  }
  showPage('home');
  launchFx();
  gameStarted();
  if (state.sounds) playSound.play().catch(() => {});
  setBusy(true);
  $('#status').textContent = 'Getting ready';
  await window.unk.play(server);
}

/* Browse */
function renderBrowseTarget() {
  const target = discover.type === 'modpack'
    ? 'Modpacks install as their own instance, on whatever version they need.'
    : `Showing what works on ${state.instance.name} (${describe(state.instance)}). Switch instances in Library.`;
  $('#browse-target').textContent = target;
  $('#search').placeholder = discover.type === 'modpack' ? 'Search Modrinth modpacks' : `Search Modrinth for ${state.instance.version}`;
}

function renderCategories() {
  const box = $('#categories');
  box.replaceChildren();
  for (const name of CATEGORIES[discover.type]) {
    const chip = el('button', `chip${discover.category === name ? ' active' : ''}`, name);
    chip.onclick = () => {
      discover.category = discover.category === name ? '' : name;
      discover.page = 0;
      renderCategories();
      runSearch();
    };
    box.append(chip);
  }
}

async function runSearch() {
  const token = ++searchToken;
  const results = $('#search-results');
  $('#pager').replaceChildren();
  renderBrowseTarget();
  if (state.instance.loader === 'vanilla' && (discover.type === 'mod' || discover.type === 'shader')) {
    results.replaceChildren(el('p', 'note', 'This instance is vanilla, so it can\'t run mods or shaders. Pick or make a Fabric instance in Library.'));
    return;
  }
  let found;
  try {
    found = await withLoader(results, () => window.unk.mods.search(discover));
  } catch {
    if (token === searchToken) results.replaceChildren(el('p', 'note', pick(OFFLINE_LINES)));
    return;
  }
  if (token !== searchToken) return;
  results.replaceChildren();
  if (!found.hits.length) results.append(el('p', 'note', 'Nothing found. Skill issue.'));
  found.hits.forEach((hit) => {
    const row = el('div', 'row clickable');
    row.tabIndex = 0;
    if (hit.icon) {
      const image = el('img');
      image.src = hit.icon;
      image.alt = '';
      image.loading = 'lazy';
      row.append(image);
    }
    const text = el('div', 'row-text');
    text.append(
      el('div', 'row-title', hit.title),
      el('div', 'row-sub', hit.description),
      el('div', 'row-sub', `${hit.author} · ${compact(hit.downloads)} downloads`),
    );
    const add = installButton(hit.id, hit.title);
    row.append(text, add);
    row.onclick = (e) => {
      if (e.target !== add) openProject(hit.id);
    };
    row.onkeydown = (e) => {
      if (e.key === 'Enter' && e.target === row) openProject(hit.id);
    };
    results.append(row);
  });

  const pager = $('#pager');
  const prev = el('button', 'button', 'Back');
  const next = el('button', 'button', 'Next');
  prev.disabled = discover.page === 0;
  next.disabled = discover.page + 1 >= found.pages;
  const turn = (by) => {
    discover.page += by;
    $('#page-browse').scrollTop = 0;
    runSearch();
  };
  prev.onclick = () => turn(-1);
  next.onclick = () => turn(1);
  pager.append(prev, el('span', '', `Page ${discover.page + 1} of ${Math.max(found.pages, 1)}`), next);
}

function installButton(id, title) {
  const add = el('button', 'button', 'Install');
  const type = discover.type;
  add.onclick = async (e) => {
    e.stopPropagation();
    add.disabled = true;
    add.textContent = 'Installing';
    if (type === 'modpack') {
      const made = await makeInstance(() => window.unk.instances.installModpack(id));
      add.textContent = made ? 'Installed' : 'Install';
      add.disabled = made;
      return;
    }
    try {
      const added = await window.unk.mods.install(id, type);
      add.textContent = added ? 'Installed' : 'Already installed';
    } catch (err) {
      add.disabled = false;
      add.textContent = 'Install';
      toast(`Could not install ${title}: ${cleanError(err)}`);
    }
  };
  return add;
}

async function openProject(id) {
  const panel = $('#project');
  $('#discover-list').hidden = true;
  panel.hidden = false;
  let project = null;
  try {
    project = await withLoader(panel, () => window.unk.mods.details(id));
  } catch {
    panel.replaceChildren(el('p', 'note', pick(OFFLINE_LINES)));
  }
  const back = el('button', 'text-link', 'Back to Browse');
  back.onclick = () => {
    panel.hidden = true;
    $('#discover-list').hidden = false;
  };
  if (!project) {
    panel.prepend(back);
    return;
  }
  panel.replaceChildren(back);
  const head = el('div', 'project-head');
  if (project.icon) {
    const image = el('img');
    image.src = project.icon;
    image.alt = '';
    head.append(image);
  }
  const info = el('div');
  info.append(el('h1', '', project.title), el('p', 'note', project.description));
  head.append(info, installButton(project.id, project.title));
  panel.append(head);

  const meta = el('div', 'chips');
  for (const label of [`${compact(project.downloads)} downloads`, `${compact(project.follows)} follows`, project.license, ...project.categories]) {
    if (label) meta.append(el('span', 'chip', label));
  }
  panel.append(meta);

  const open = el('button', 'text-link', 'View on Modrinth');
  open.style.marginTop = '12px';
  open.onclick = () => window.unk.openLink(`https://modrinth.com/project/${encodeURIComponent(project.slug)}`);
  panel.append(open);

  if (project.gallery.length) {
    const gallery = el('div', 'gallery');
    for (const url of project.gallery) {
      const image = el('img');
      image.src = url;
      image.alt = '';
      image.loading = 'lazy';
      gallery.append(image);
    }
    panel.append(gallery);
  }
}

/* Library: instances work like Modrinth profiles. Pick one and Play, Browse and the content list all follow it. */
function describe(instance) {
  return `${LOADER_LABELS[instance.loader] || instance.loader} ${instance.version}`;
}

function instanceIcon(instance) {
  if (instance.unk || instance.icon) {
    const image = el('img', 'instance-icon');
    image.src = instance.unk ? 'logo.png' : instance.icon;
    image.alt = '';
    return image;
  }
  return el('div', `instance-icon ${instance.loader}`, instance.name.slice(0, 1).toUpperCase());
}

async function selectInstance(id) {
  if (id !== state.instance.id) {
    state = await window.unk.instances.select(id);
    contentType = 'mod';
    // Browse results were for the old instance's version.
    $('#search-results').replaceChildren();
  }
  renderInstances();
  renderHome();
}

function renderInstances() {
  const current = state.instance;
  $('#instances').replaceChildren(...state.instances.map((instance) => {
    const selected = instance.id === current.id;
    const card = el('button', `instance-card${selected ? ' active' : ''}`);
    card.setAttribute('role', 'option');
    card.setAttribute('aria-selected', String(selected));
    const text = el('div', 'instance-card-text');
    text.append(el('div', 'row-title', instance.name), el('div', 'row-sub', describe(instance)));
    card.append(instanceIcon(instance), text);
    card.onclick = () => selectInstance(instance.id);
    return card;
  }));

  $('#instance-icon').replaceChildren(instanceIcon(current));
  $('#instance-name').textContent = current.name;
  const extras = [describe(current)];
  if (current.unk) extras.push('UNK mod and FPS pack');
  if (current.pack?.version) extras.push(`Pack ${current.pack.version}`);
  if (current.playSeconds) extras.push(formatPlaytime(current.playSeconds));
  $('#instance-meta').textContent = extras.join('  ·  ');
  $('#rename-instance').hidden = Boolean(current.unk);
  $('#remove-instance').hidden = Boolean(current.unk);

  // Any Fabric instance shows the switch. It only turns on where a UNK build exists for that version.
  $('#unk-mod-row').hidden = Boolean(current.unk) || current.loader !== 'fabric';
  $('#unk-mod').checked = current.unkModOn;
  $('#unk-mod').disabled = !current.unkModReady;
  $('#unk-mod-note').textContent = current.unkModReady
    ? 'Right Shift menu, profiles, zoom and the rest, added on top of this instance\'s mods'
    : `Not out for ${current.version} yet`;

  // Vanilla can't load mods or shaders, so only resource packs show.
  const vanilla = current.loader === 'vanilla';
  $('#content-tabs [data-type=mod]').hidden = vanilla;
  $('#content-tabs [data-type=shader]').hidden = vanilla;
  if (vanilla) contentType = 'resourcepack';
  $$('#content-tabs .tab').forEach((t) => t.classList.toggle('active', t.dataset.type === contentType));
  refreshMods();
}

function emptyContentNote() {
  if (contentType === 'resourcepack') return 'No resource packs yet. Find some in Browse or drop .zip files here.';
  if (contentType === 'shader') return 'No shaders yet. Find some in Browse.';
  return state.instance.unk ? 'Your mods show up here after the first launch.' : 'No mods yet. Find some in Browse or drop .jar files here.';
}

async function refreshMods() {
  const filter = $('#library-filter').value.trim().toLowerCase();
  const type = contentType;
  const items = (await window.unk.mods.list(type)).filter((m) => m.name.toLowerCase().includes(filter));
  if (type !== contentType) return;
  const list = $('#mod-list');
  list.replaceChildren();
  if (!items.length) list.append(el('p', 'note', filter ? 'Nothing matches that.' : emptyContentNote()));
  for (const item of items) {
    const row = el('div', `row${item.enabled ? '' : ' off'}`);
    const text = el('div', 'row-text');
    text.append(el('div', 'row-title', item.name));
    if (item.required) text.append(el('div', 'row-sub', 'Required by UNK Client'));
    row.append(text);
    if (!item.required) {
      const toggle = el('button', `switch${item.enabled ? ' on' : ''}`);
      toggle.setAttribute('role', 'switch');
      toggle.setAttribute('aria-checked', String(item.enabled));
      toggle.setAttribute('aria-label', item.name);
      toggle.onclick = () => act(() => window.unk.mods.toggle(type, item.file));
      const trash = el('button', 'remove', 'Remove');
      trash.onclick = () => act(() => window.unk.mods.trash(type, item.file));
      row.append(toggle, trash);
    }
    list.append(row);
  }
}

async function act(work) {
  try {
    await work();
  } catch (err) {
    toast(cleanError(err));
  }
  refreshMods();
}

function setInstanceBusy(busy) {
  for (const id of ['#new-instance', '#import-pack', '#import-modrinth', '#new-create']) $(id).disabled = busy;
  if (!busy) {
    $('#instance-status').textContent = '';
    $('#new-status').textContent = '';
  }
}

/** Runs anything that makes a new instance, then switches to it. Returns true if one was made. */
async function makeInstance(work) {
  setInstanceBusy(true);
  try {
    const result = await work();
    if (!result) return false;
    state = result.state;
    $('#search-results').replaceChildren();
    renderInstances();
    renderHome();
    const skipped = result.skipped?.length ? ` Skipped ${result.skipped.length} that aren't out for this version.` : '';
    toast(`${state.instance.name} is ready.${skipped}`);
    return true;
  } catch (err) {
    toast(cleanError(err));
    return false;
  } finally {
    setInstanceBusy(false);
  }
}

function setupDrop() {
  const zone = $('#drop-zone');
  addEventListener('dragover', (e) => e.preventDefault());
  addEventListener('drop', (e) => e.preventDefault());
  zone.addEventListener('dragover', () => zone.classList.add('over'));
  zone.addEventListener('dragleave', () => zone.classList.remove('over'));
  zone.addEventListener('drop', (e) => {
    zone.classList.remove('over');
    const files = [...e.dataTransfer.files].map((f) => window.unk.pathForFile(f));
    const pack = files.find((f) => f.toLowerCase().endsWith('.mrpack'));
    if (pack) makeInstance(() => window.unk.instances.importFile(pack));
    else act(() => window.unk.mods.add(files, contentType));
  });
}

/* New instance */
let versionRequest = 0;
async function fillVersions() {
  const request = ++versionRequest;
  const select = $('#new-version');
  select.disabled = true;
  select.replaceChildren(el('option', '', 'Loading versions'));
  try {
    const list = await window.unk.instances.versions({ loader: newLoader, snapshots: $('#new-snapshots').checked });
    if (request !== versionRequest) return;
    select.replaceChildren(...list.map((v) => {
      const option = el('option', '', v.type === 'snapshot' ? `${v.id} (snapshot)` : v.id);
      option.value = v.id;
      return option;
    }));
    select.disabled = !list.length;
  } catch {
    if (request === versionRequest) select.replaceChildren(el('option', '', pick(OFFLINE_LINES)));
  }
}

function drawLoaders() {
  const box = $('#new-loader');
  box.replaceChildren(...Object.entries(LOADER_LABELS).map(([id, label]) => {
    const chip = el('button', `chip${newLoader === id ? ' active' : ''}`, label);
    chip.type = 'button';
    chip.setAttribute('role', 'radio');
    chip.setAttribute('aria-checked', String(newLoader === id));
    chip.onclick = () => {
      newLoader = id;
      drawLoaders();
      fillVersions();
    };
    return chip;
  }));
  $('#new-fps-row').hidden = newLoader !== 'fabric';
}

function openNewDialog() {
  $('#new-name').value = '';
  $('#new-status').textContent = '';
  $('#new-dialog').hidden = false;
  drawLoaders();
  fillVersions();
  $('#new-name').focus();
}

function closeDialogs() {
  $('#new-dialog').hidden = true;
  $('#modrinth-dialog').hidden = true;
}

async function openModrinthDialog() {
  $('#modrinth-dialog').hidden = false;
  const box = $('#modrinth-profiles');
  const profiles = await withLoader(box, () => window.unk.instances.modrinthApp()).catch(() => []);
  box.replaceChildren();
  if (!profiles.length) box.append(el('p', 'note', 'No Modrinth App profiles on this PC.'));
  for (const profile of profiles) {
    const row = el('div', 'row');
    const text = el('div', 'row-text');
    const about = profile.version ? `${LOADER_LABELS[profile.loader] || profile.loader} ${profile.version}` : 'Version unknown';
    text.append(el('div', 'row-title', profile.name), el('div', 'row-sub', `${about}  ·  ${profile.mods} mods`));
    const add = el('button', 'button', 'Import');
    add.disabled = !profile.version;
    add.onclick = async () => {
      add.disabled = true;
      add.textContent = 'Importing';
      if (await makeInstance(() => window.unk.instances.fromModrinthApp(profile.folder))) closeDialogs();
      add.disabled = false;
      add.textContent = 'Import';
    };
    row.append(text, add);
    box.append(row);
  }
}

function setupLibrary() {
  $('#new-instance').onclick = openNewDialog;
  $('#import-pack').onclick = () => makeInstance(() => window.unk.instances.importFile());
  $('#import-modrinth').onclick = openModrinthDialog;
  $('#new-cancel').onclick = closeDialogs;
  $('#modrinth-close').onclick = closeDialogs;
  $('#new-snapshots').onchange = fillVersions;
  $('#new-form').onsubmit = async (e) => {
    e.preventDefault();
    const version = $('#new-version').value;
    if ($('#new-version').disabled || !version) return;
    const made = await makeInstance(() => window.unk.instances.create({
      name: $('#new-name').value,
      version,
      loader: newLoader,
      fpsMods: $('#new-fps').checked,
    }));
    if (made) closeDialogs();
  };
  $('#open-mods').onclick = () => window.unk.instances.openFolder();
  $('#unk-mod').onchange = async (e) => {
    const on = e.target.checked;
    try {
      state = await window.unk.instances.setUnkMod(state.instance.id, on);
      toast(on ? 'UNK Client mod added' : 'UNK Client mod removed');
    } catch (err) {
      toast(cleanError(err));
    }
    $('#instance-status').textContent = '';
    renderInstances();
  };
  $('#instance-play').onclick = () => play();
  $('#rename-instance').onclick = () => {
    const title = $('#instance-name');
    title.contentEditable = 'true';
    title.focus();
    getSelection().selectAllChildren(title);
    const finish = async () => {
      title.contentEditable = 'false';
      title.onblur = null;
      title.onkeydown = null;
      state = await window.unk.instances.rename(state.instance.id, title.textContent);
      renderInstances();
      renderHome();
    };
    title.onblur = finish;
    title.onkeydown = (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        title.blur();
      }
    };
  };
  let confirmTimer;
  $('#remove-instance').onclick = async (e) => {
    const button = e.currentTarget;
    // Two clicks, so one stray click can't throw an instance away.
    if (!button.classList.contains('confirm')) {
      button.classList.add('confirm');
      button.textContent = 'Click again to remove';
      clearTimeout(confirmTimer);
      confirmTimer = setTimeout(() => {
        button.classList.remove('confirm');
        button.textContent = 'Remove';
      }, 3000);
      return;
    }
    clearTimeout(confirmTimer);
    button.classList.remove('confirm');
    button.textContent = 'Remove';
    const name = state.instance.name;
    try {
      state = await window.unk.instances.remove(state.instance.id);
      $('#search-results').replaceChildren();
      renderInstances();
      renderHome();
      toast(`${name} moved to the Recycle Bin`);
    } catch (err) {
      toast(cleanError(err));
    }
  };
  $$('#content-tabs .tab').forEach((tab) => {
    tab.onclick = () => {
      contentType = tab.dataset.type;
      renderInstances();
    };
  });
  window.unk.onInstanceStatus((text) => {
    $('#instance-status').textContent = text;
    $('#new-status').textContent = text;
  });
}

/* The instance picker under Play */
function renderSwitch() {
  const button = $('#instance-switch');
  const text = el('span', 'instance-switch-text');
  text.append(el('b', '', state.instance.name), el('small', '', describe(state.instance)));
  button.replaceChildren(instanceIcon(state.instance), text, el('i', '', '▾'));
  // The arrow next to Play is the picker now: it shows what will launch.
  const more = $('#play-more');
  more.replaceChildren(instanceIcon(state.instance), el('i', '', '▾'));
  more.title = `${state.instance.name} · ${describe(state.instance)}`;
}

function closeInstanceMenu() {
  $('#instance-menu').hidden = true;
  $('#instance-switch').setAttribute('aria-expanded', 'false');
  $('#play-more').setAttribute('aria-expanded', 'false');
}

function openInstanceMenu() {
  const menu = $('#instance-menu');
  menu.replaceChildren(...state.instances.map((instance) => {
    const item = el('button', instance.id === state.instance.id ? 'current' : '');
    item.append(instanceIcon(instance), el('span', '', instance.name), el('small', '', describe(instance)));
    item.onclick = () => {
      closeInstanceMenu();
      selectInstance(instance.id);
    };
    return item;
  }));
  const manage = el('button', 'manage', 'Manage instances');
  manage.onclick = () => {
    closeInstanceMenu();
    showPage('library');
  };
  menu.append(manage);
  menu.hidden = false;
  $('#play-more').setAttribute('aria-expanded', 'true');
}

/* Wardrobe */
function renderWardrobe() {
  if (!wardrobeViewer) {
    wardrobeViewer = makeViewer($('#wardrobe-skin'), 300, 420);
    wardrobeViewer.autoRotate = true;
    wardrobeViewer.animation = new window.skinview3d.IdleAnimation();
    applyLook3d(wardrobeViewer);
  }
  $('#wardrobe-name').textContent = state.user ? state.user.name : 'Not signed in';
  if (!state.user) $('#wardrobe-worn').textContent = 'Sign in to wear your skins. You can still upload and preview them.';
  else $('#wardrobe-worn').textContent = `${look.slim ? 'Slim' : 'Classic'} skin, ${look.cape ? 'wearing a cape' : 'no cape'}`;
  renderSkinLibrary();
  renderCapes();
}

function previewSkin(skin) {
  wardrobeViewer.loadSkin(skin.data, { model: skin.slim ? 'slim' : 'default' });
  $$('.skin-card').forEach((card) => card.classList.toggle('previewing', card.dataset.id === skin.id));
}

function drawSkinFace(canvas, data) {
  const image = new Image();
  image.onload = () => {
    const ctx = canvas.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(image, 8, 8, 8, 8, 0, 0, 64, 64);
    ctx.drawImage(image, 40, 8, 8, 8, 0, 0, 64, 64);
  };
  image.src = data;
}

async function renderSkinLibrary() {
  const box = $('#skin-library');
  const saved = await window.unk.skins.list();
  box.replaceChildren();
  if (!saved.length) box.append(el('p', 'note', 'No saved skins yet.'));
  for (const skin of saved) {
    const card = el('div', 'skin-card');
    card.dataset.id = skin.id;
    const face = el('canvas');
    face.width = 64;
    face.height = 64;
    face.title = 'Preview';
    face.onclick = () => previewSkin(skin);
    drawSkinFace(face, skin.data);

    const wear = el('button', 'mini wear', 'Wear');
    wear.onclick = async () => {
      wear.disabled = true;
      wear.textContent = 'Wearing';
      try {
        await window.unk.skins.wear(skin.id);
        lookRequest++;
        look = { ...look, skin: skin.data, slim: skin.slim };
        applyLook3d(homeViewer);
        applyLook3d(wardrobeViewer);
        $('#wardrobe-worn').textContent = `Now wearing ${skin.name}`;
      } catch (err) {
        toast(cleanError(err));
      }
      wear.disabled = false;
      wear.textContent = 'Wear';
    };
    const slim = el('button', 'mini ghost slim-toggle', skin.slim ? 'Slim' : 'Classic');
    slim.title = 'Switch between wide and slim arms';
    slim.onclick = async () => {
      await window.unk.skins.setSlim(skin.id, !skin.slim);
      await renderSkinLibrary();
    };
    const remove = el('button', 'remove', 'Remove');
    remove.onclick = async () => {
      await window.unk.skins.remove(skin.id);
      renderSkinLibrary();
    };
    const buttons = el('div', 'skin-buttons');
    buttons.append(wear, slim, remove);
    card.append(face, el('div', 'skin-name', skin.name), buttons);
    box.append(card);
  }
}

async function renderCapes() {
  const block = $('#capes-block');
  block.hidden = true;
  if (!state.user) return;
  const owned = await window.unk.capes.list().catch(() => []);
  if (!owned.length) return;
  const list = $('#cape-list');
  list.replaceChildren();
  const option = (label, id, active, data) => {
    const chip = el('button', `chip${active ? ' active' : ''}`, label);
    chip.setAttribute('aria-pressed', String(active));
    chip.onclick = async () => {
      try {
        await window.unk.capes.wear(id);
        lookRequest++;
        // Mojang's profile lags behind a change, so the preview updates from what's already here.
        look = { ...look, cape: data };
        applyLook3d(homeViewer);
        applyLook3d(wardrobeViewer);
        renderCapes();
      } catch (err) {
        toast(cleanError(err));
      }
    };
    list.append(chip);
  };
  option('No cape', null, !owned.some((c) => c.active), null);
  for (const cape of owned) option(cape.name, cape.id, cape.active, cape.data);
  block.hidden = false;
}

async function addSkinFiles(files) {
  for (const file of files) {
    try {
      await window.unk.skins.add(window.unk.pathForFile(file));
    } catch (err) {
      toast(cleanError(err));
    }
  }
  renderSkinLibrary();
}

function setupWardrobe() {
  $('#upload-skin').onclick = () => $('#skin-file').click();
  $('#skin-file').onchange = (e) => {
    addSkinFiles([...e.target.files]);
    e.target.value = '';
  };
  $('#wardrobe-skin').addEventListener('drop', (e) => addSkinFiles([...e.dataTransfer.files]));
}

/* Console */
function consoleClass(line) {
  if (/ERROR|Exception|FATAL/.test(line)) return 'err';
  if (/WARN/.test(line)) return 'warn';
  return '';
}

function appendConsole(line, box) {
  const atBottom = box.scrollHeight - box.scrollTop - box.clientHeight < 40;
  box.append(el('div', consoleClass(line), line));
  while (box.childElementCount > CONSOLE_RENDER_LIMIT) box.firstChild.remove();
  if (atBottom) box.scrollTop = box.scrollHeight;
}

function matchesFilter(line) {
  const filter = $('#console-filter').value.trim().toLowerCase();
  return !filter || line.toLowerCase().includes(filter);
}

function renderConsole() {
  const box = $('#console');
  box.replaceChildren();
  const lines = consoleLines.filter(matchesFilter).slice(-CONSOLE_RENDER_LIMIT);
  if (!lines.length) box.textContent = 'The game log shows up here when you press Play.';
  for (const line of lines) box.append(el('div', consoleClass(line), line));
  box.scrollTop = box.scrollHeight;
}

function setupConsole() {
  window.unk.console.get().then((lines) => {
    consoleLines = [...lines];
  });
  window.unk.onConsole((line) => {
    consoleLines.push(line);
    if ($('#page-console').classList.contains('active') && matchesFilter(line)) appendConsole(line, $('#console'));
  });
  $('#console-filter').oninput = renderConsole;
  $('#console-copy').onclick = () => {
    navigator.clipboard.writeText(consoleLines.join('\n'));
    toast('Log copied');
  };
  $('#console-clear').onclick = async () => {
    await window.unk.console.clear();
    consoleLines = [];
    renderConsole();
  };
}

/* Self Glaze */
function newGlaze() {
  $('#glaze-message').textContent = pick(GLAZE);
}

function setupGlaze() {
  newGlaze();
  setInterval(newGlaze, 5000);
  for (const link of LINKS) {
    const card = el('button', 'link-card');
    card.append(el('span', '', link.label), el('small', '', link.sub));
    card.onclick = () => window.unk.openLink(link.url);
    $('#links').append(card);
  }
  for (const [value, label] of STATS) {
    const stat = el('div', 'glaze-stat');
    stat.append(el('b', '', value), el('small', '', label));
    $('#glaze-stats').append(stat);
  }
  for (const [who, review] of REVIEWS) {
    const row = el('div', 'row');
    const text = el('div', 'row-text');
    text.append(el('div', 'row-title', review), el('div', 'row-sub', who));
    row.append(text);
    $('#glaze-reviews').append(row);
  }
  for (const fact of FACTS) $('#glaze-facts').append(el('div', 'row', fact));
  $('#glaze-button').onclick = (e) => {
    glazeCount++;
    petalBurst(e.clientX, e.clientY);
    newGlaze();
    $('#glaze-rank').textContent = [...RANKS].reverse().find(([needed]) => glazeCount >= needed)[1];
    $('#glaze-count').textContent = `${glazeCount} glaze${glazeCount === 1 ? '' : 's'} delivered. UNK is pleased.`;
  };
  $('#glaze-logo').onclick = (e) => petalBurst(e.clientX, e.clientY);
}

/* Easter eggs */
function openEgg(message, { url, image, track, love } = {}) {
  $('#egg-title').textContent = message;
  $('#egg-link').hidden = !url;
  $('#egg-link').onclick = () => window.unk.openLink(url);
  $('#egg-image').hidden = !image;
  if (image) $('#egg-image').src = image;
  $('#egg').classList.toggle('love', Boolean(love));
  if (track) playEggTrack(track);
  const hearts = $('#hearts');
  hearts.replaceChildren();
  for (let i = 0; i < 40; i++) {
    const heart = el('span', '', '\u2764');
    heart.style.left = `${Math.random() * 100}%`;
    heart.style.fontSize = `${14 + Math.random() * 26}px`;
    heart.style.animationDuration = `${3 + Math.random() * 5}s`;
    heart.style.animationDelay = `${Math.random() * 3}s`;
    hearts.append(heart);
  }
  $('#egg').hidden = false;
  $('#egg-close').focus();
}

function closeEgg() {
  $('#egg').hidden = true;
  stopEggTrack();
}

function petalStorm() {
  for (let i = 0; i < 14; i++) {
    setTimeout(() => petalBurst(Math.random() * innerWidth, Math.random() * innerHeight * 0.7), i * 90);
  }
  toast(pick(GLAZE));
}

function typedWord(key) {
  typedLetters = (typedLetters + key.toLowerCase()).slice(-12);
  if (typedLetters.endsWith('strange')) {
    typedLetters = '';
    openEgg('Mist LOVES DrStrange', { image: 'strange.webp', track: 'phonk' });
  } else if (typedLetters.endsWith('glaze')) {
    typedLetters = '';
    petalStorm();
  } else if (typedLetters.endsWith('24karat')) {
    typedLetters = '';
    toggleGold();
  } else if (typedLetters.endsWith('midnight')) {
    typedLetters = '';
    toggleSecretSong();
  } else if (typedLetters.endsWith('clutch')) {
    typedLetters = '';
    startAim();
  }
}

function setupEggs() {
  $('#egg-close').onclick = closeEgg;
  $('#brand').onclick = () => {
    if (++logoClicks >= LOGO_CLICKS_FOR_EGG) {
      logoClicks = 0;
      openEgg('GhostByTMG is my pookie', { url: GHOST_LINK });
    }
  };
  // The most hidden one: the little square next to the Home greeting, clicked fast.
  $('.dot').onclick = () => {
    const now = Date.now();
    loveClicks = [...loveClicks.filter((t) => now - t < LOVE_WINDOW_MS), now];
    if (loveClicks.length >= LOVE_CLICKS) {
      loveClicks = [];
      void   ('UNK loves Maddie so much omg', { track: 'love', love: true });
    }
  };
  addEventListener('keydown', (e) => {
    keyHistory = [...keyHistory, e.key].slice(-10);
    if (keyHistory.join(' ') === KONAMI) {
      keyHistory = [];
      openEgg('FreestylePK is my pookie', { url: FREESTYLE_LINK });
    }
    if (e.key === 'Escape' && !$('#egg').hidden) closeEgg();
    if (e.key === 'Escape' && !$('#aim').hidden) closeAim();
    if (e.key === 'Escape') closeDialogs();
    if (e.key.length === 1 && !e.target.closest?.('input, select, textarea, [contenteditable="true"]')) typedWord(e.key);
  });
}

/* Settings */
const toRgb = (color) => [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16));
const mixColor = (a, b, t) => `#${toRgb(a).map((v, i) => Math.round(v + (toRgb(b)[i] - v) * t).toString(16).padStart(2, '0')).join('')}`;
const accentColor = (accent) => ACCENTS[accent] || (CUSTOM_ACCENT.test(accent || '') ? accent : ACCENTS.violet);

function applyLook() {
  const root = document.documentElement;
  root.dataset.gold = state.gold ? 'on' : 'off';
  root.dataset.animations = state.animations ? 'on' : 'off';
  // Vanilla look (default): Minecraft font, stone buttons and square panels, tinted by the accent.
  root.dataset.style = state.uiStyle === 'unk' ? 'unk' : 'vanilla';
  applyCustom(root);
  root.style.setProperty('--scene-image', `url('${sceneUrl()}')`);
  root.dataset.theme = sceneUrl().slice(7, -4);
  // Any accent, named or picked, is turned into the four shades the styles use. Gold overrides them all.
  const shades = { '--accent': 0, '--accent-bright': 0.18, '--accent-deep': -0.38, '--accent-soft': 0.7 };
  for (const [name, amount] of Object.entries(shades)) {
    const base = accentColor(state.accent);
    if (state.gold) root.style.removeProperty(name);
    else root.style.setProperty(name, amount >= 0 ? mixColor(base, '#ffffff', amount) : mixColor(base, '#000000', -amount));
  }
}

/* Customize: your colors for each part, the font (or your own font file), and your own background. */
const FONTS = {
  pixel: "'Pixelify Sans', 'Outfit', sans-serif",
  outfit: "'Outfit', sans-serif",
  system: "'Segoe UI', system-ui, sans-serif",
  mono: "Consolas, 'Cascadia Mono', monospace",
  custom: "'UNK Custom Font', 'Outfit', sans-serif",
};
const COLOR_VARS = {
  bg: ['--bg'],
  panel: ['--surface', '--surface-solid'],
  button: ['--stone'],
  text: ['--text'],
  muted: ['--muted'],
};

function hexToRgba(hex, alpha) {
  const n = parseInt(hex.slice(1), 16);
  return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${alpha})`;
}

function applyCustom(root) {
  const colors = state.customColors || {};
  for (const [key, vars] of Object.entries(COLOR_VARS)) {
    const value = CUSTOM_ACCENT.test(colors[key] || '') ? colors[key] : null;
    for (const v of vars) {
      if (!value) root.style.removeProperty(v);
      else root.style.setProperty(v, key === 'panel' && v === '--surface' ? hexToRgba(value, 0.85) : value);
    }
    if (key === 'button' && value) {
      root.style.setProperty('--stone-light', mixColor(value, '#ffffff', 0.35));
      root.style.setProperty('--stone-dark', mixColor(value, '#000000', 0.45));
    } else if (key === 'button') {
      root.style.removeProperty('--stone-light');
      root.style.removeProperty('--stone-dark');
    }
  }
  // Your own font file, loaded from the saved data.
  let face = document.getElementById('custom-font-face');
  if (state.uiFont === 'custom' && state.customFont) {
    if (!face) {
      face = document.createElement('style');
      face.id = 'custom-font-face';
      document.head.append(face);
    }
    face.textContent = `@font-face { font-family: 'UNK Custom Font'; src: url('${state.customFont}'); }`;
  } else if (face) {
    face.remove();
  }
  root.style.setProperty('--ui-font', FONTS[state.uiFont] || FONTS.pixel);
  // Your own background picture.
  if (state.theme === 'custom' && state.customBackground) {
    root.style.setProperty('--scene-image', `url('${state.customBackground}')`);
    root.dataset.theme = 'custom';
  }
}

function readFileAsDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}

function setupCustomize() {
  const colors = state.customColors || {};
  for (const input of document.querySelectorAll('#custom-colors input[type=color]')) {
    const key = input.dataset.color;
    const fallback = getComputedStyle(document.documentElement).getPropertyValue(COLOR_VARS[key][0]).trim();
    input.value = CUSTOM_ACCENT.test(colors[key] || '') ? colors[key] : (CUSTOM_ACCENT.test(fallback) ? fallback : '#333333');
    input.oninput = async () => {
      await saveSetting({ customColors: { ...(state.customColors || {}), [key]: input.value } });
      applyLook();
    };
  }
  $('#reset-colors').onclick = async () => {
    await saveSetting({ customColors: {} });
    applyLook();
    setupCustomize();
  };
  const fontSelect = $('#ui-font');
  fontSelect.value = state.uiFont || 'pixel';
  $('#font-name').textContent = state.customFontName ? `Loaded: ${state.customFontName}` : '';
  fontSelect.onchange = async () => {
    if (fontSelect.value === 'custom' && !state.customFont) {
      $('#font-file').click();
      return;
    }
    await saveSetting({ uiFont: fontSelect.value });
    applyLook();
  };
  $('#pick-font').onclick = () => $('#font-file').click();
  $('#font-file').onchange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    if (file.size > 8 * 1024 * 1024) {
      toast('That font file is too big (8 MB max).');
      return;
    }
    await saveSetting({ customFont: await readFileAsDataUrl(file), customFontName: file.name, uiFont: 'custom' });
    applyLook();
    setupCustomize();
  };
  $('#pick-background').onclick = () => $('#background-file').click();
  $('#background-file').onchange = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    if (file.size > 8 * 1024 * 1024) {
      toast('That picture is too big (8 MB max).');
      return;
    }
    await saveSetting({ customBackground: await readFileAsDataUrl(file), theme: 'custom' });
    applyLook();
    renderThemes();
  };
  $('#clear-background').onclick = async () => {
    await saveSetting({ customBackground: '', theme: 'dirt' });
    applyLook();
    renderThemes();
  };
}

function renderThemes() {
  $('#themes').replaceChildren(...THEMES.map((theme) => {
    const card = el('button', `theme-card${sceneUrl().includes(`/${theme.id}.`) ? ' active' : ''}`);
    card.setAttribute('role', 'radio');
    card.setAttribute('aria-checked', String(card.classList.contains('active')));
    const picture = el('img');
    picture.src = `scenes/${theme.id}.png`;
    picture.alt = '';
    card.append(picture, el('b', '', theme.name), el('small', '', theme.note));
    card.onclick = async () => {
      await saveSetting({ theme: theme.id });
      renderThemes();
    };
    return card;
  }));
}

function renderAccents() {
  const box = $('#accents');
  const swatch = (color, label, active) => {
    const button = el('button', `swatch${active ? ' active' : ''}`);
    button.style.background = color;
    button.setAttribute('role', 'radio');
    button.setAttribute('aria-checked', String(active));
    button.setAttribute('aria-label', label);
    button.title = label;
    return button;
  };
  const named = Object.entries(ACCENTS).map(([name, color]) => {
    const button = swatch(color, name, state.accent === name);
    button.onclick = async () => {
      await saveSetting({ accent: name });
      renderAccents();
    };
    return button;
  });
  const custom = CUSTOM_ACCENT.test(state.accent || '');
  const pickButton = swatch(custom ? state.accent : '', 'Pick your own color', custom);
  pickButton.classList.add('custom');
  pickButton.textContent = custom ? '' : '+';
  pickButton.onclick = () => {
    $('#accent-custom').value = custom ? state.accent : accentColor(state.accent);
    $('#accent-custom').click();
  };
  box.replaceChildren(...named, pickButton);
}

async function renderAccountList() {
  const list = $('#account-list');
  if (!state.accounts.length) {
    list.replaceChildren(el('p', 'note', 'No accounts yet. Add your Microsoft account to play.'));
    return;
  }
  list.replaceChildren(...state.accounts.map((acct) => {
    const active = state.user?.uuid === acct.uuid;
    const row = el('div', `account-card${active ? ' active' : ''}`);
    const face = el('canvas', 'account-face');
    face.width = 64;
    face.height = 64;
    window.unk.skin(acct.uuid).then((worn) => worn && drawSkinFace(face, worn.skin)).catch(() => {});
    const text = el('div', 'row-text');
    text.append(el('div', 'row-title', acct.name), el('div', 'row-sub', 'Microsoft'));
    row.append(face, text);
    if (active) {
      row.append(el('span', 'active-badge', '✓ Active'));
    } else {
      const use = el('button', 'button secondary', 'Use');
      use.onclick = async () => {
        state = await window.unk.switchAccount(acct.uuid);
        afterAccountChange();
        toast(`Switched to ${acct.name}`);
      };
      row.append(use);
    }
    const remove = el('button', 'remove', 'Remove');
    remove.setAttribute('aria-label', `Remove ${acct.name}`);
    remove.onclick = async () => {
      state = await window.unk.removeAccount(acct.uuid);
      afterAccountChange();
    };
    row.append(remove);
    return row;
  }));
}

async function saveSetting(change) {
  state = await window.unk.setSettings(change);
  applyLook();
}

function setupSettings() {
  renderThemes();
  renderAccents();
  renderAccountList();
  $('#accent-custom').onchange = async (e) => {
    await saveSetting({ accent: e.target.value });
    renderAccents();
  };
  $('#add-account').onclick = signIn;
  setupCustomize();
  $('#reset-favorites').onclick = async () => {
    state = await window.unk.favorites.reset();
    renderServers();
    renderHome();
  };
  $('#vanilla-style').checked = state.uiStyle !== 'unk';
  $('#vanilla-style').onchange = async (e) => {
    await saveSetting({ uiStyle: e.target.checked ? 'vanilla' : 'unk' });
    applyLook();
  };

  const scale = $('#ui-scale');
  scale.value = state.uiScale;
  $('#ui-scale-value').textContent = `${state.uiScale}%`;
  scale.oninput = () => ($('#ui-scale-value').textContent = `${scale.value}%`);
  scale.onchange = () => saveSetting({ uiScale: Number(scale.value) });

  const ram = $('#ram');
  ram.max = state.maxRam;
  ram.value = state.ramGb;
  $('#ram-value').textContent = state.ramGb;
  ram.oninput = () => ($('#ram-value').textContent = ram.value);
  ram.onchange = () => window.unk.setRam(Number(ram.value));

  const bind = (id, key, read) => {
    const input = $(id);
    if (input.type === 'checkbox') input.checked = state[key];
    else input.value = state[key];
    input.onchange = () => saveSetting({ [key]: read(input) });
  };
  bind('#animations', 'animations', (i) => i.checked);
  bind('#petals-toggle', 'petals', (i) => i.checked);
  bind('#sounds', 'sounds', (i) => i.checked);
  bind('#intro', 'intro', (i) => i.checked);
  bind('#fullscreen', 'fullscreen', (i) => i.checked);
  bind('#hide-launch', 'hideOnLaunch', (i) => i.checked);
  bind('#pause-unfocused', 'pauseUnfocused', (i) => i.checked);
  bind('#keep-music', 'keepMusic', (i) => i.checked);
  bind('#jvm', 'jvmArgs', (i) => i.value);
  bind('#game-width', 'gameWidth', (i) => Math.max(640, Number(i.value) || 1280));
  bind('#game-height', 'gameHeight', (i) => Math.max(480, Number(i.value) || 720));
}

/* Startup */
async function init() {
  // The game can bring the launcher up on a page (e.g. "Change Skin" opens the wardrobe).
  window.unk.onNavigate?.((page) => showPage(page));
  state = await window.unk.state();
  if (!ACCENTS[state.accent] && !CUSTOM_ACCENT.test(state.accent || '')) state = await window.unk.setSettings({ accent: 'violet' });
  applyLook();
  buildRail();
  startPetals();

  $('#min').onclick = () => window.unk.minimize();
  $('#max').onclick = () => window.unk.maximize();
  $('#close').onclick = () => window.unk.close();
  $('#play').onclick = () => play();
  $('#play-more').onclick = (e) => {
    e.stopPropagation();
    if ($('#instance-menu').hidden) openInstanceMenu();
    else closeInstanceMenu();
  };
  $('#all-servers').onclick = () => showPage('servers');
  $('#instance-switch').onclick = (e) => {
    e.stopPropagation();
    if ($('#instance-menu').hidden) openInstanceMenu();
    else closeInstanceMenu();
  };

  addEventListener('click', (e) => {
    if (!e.target.closest?.('#account')) closeAccountMenu();
    if (!e.target.closest?.('#play-menu')) closePlayMenu();
    if (!e.target.closest?.('#instance-menu')) closeInstanceMenu();
  });
  $('#account-button').onclick = () => {
    if (!state.accounts.length) {
      if (state.signInReady) signIn();
      return;
    }
    $('#account-menu').hidden = !$('#account-menu').hidden;
  };

  $$('#page-browse .tab').forEach((tab) => {
    tab.onclick = () => {
      $$('#page-browse .tab').forEach((t) => t.classList.toggle('active', t === tab));
      discover = { ...discover, type: tab.dataset.type, category: '', page: 0 };
      renderCategories();
      runSearch();
    };
  });
  renderCategories();

  let searchTimer;
  $('#search').oninput = (e) => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => {
      discover = { ...discover, query: e.target.value.trim(), page: 0 };
      runSearch();
    }, 300);
  };
  $('#sort').onchange = (e) => {
    discover = { ...discover, sort: e.target.value, page: 0 };
    runSearch();
  };
  $('#library-filter').oninput = refreshMods;
  setupLibrary();

  $('#server-form').onsubmit = async (e) => {
    e.preventDefault();
    state = await window.unk.servers.add({ name: $('#server-name').value.trim(), address: $('#server-address').value.trim() });
    e.target.reset();
    renderServers();
  };

  setupDrop();
  setupGlaze();
  setupEggs();
  setupSettings();
  setupConsole();
  setupWardrobe();
  setupExtras();
  renderAccount();
  renderPlay();
  renderHome();
  moveRailMarker('home');
  setupHomeSkin();
  await setupMusic();

  startMusic();
  await playCinematic();

  window.unk.onStatus((text) => ($('#status').textContent = text));
  window.unk.onProgress((fraction, type) => {
    $('#progress-bar').style.transform = `scaleX(${fraction})`;
    $('#status').textContent = `Downloading ${type}`;
  });
  window.unk.onClosed(async (crash) => {
    gameStopped();
    setBusy(false);
    state = await window.unk.state();
    renderPlay();
    renderHome();
    if (crash) {
      const blame = crash.suspect ? ` Probably ${crash.suspect}.` : '';
      $('#status').textContent = `Game crashed: ${crash.reason}.${blame} Check the Console.`;
    }
  });
  window.unk.onError((message) => {
    gameStopped();
    setBusy(false);
    renderPlay();
    $('#status').textContent = message;
  });
}

init();

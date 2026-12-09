/* Background music from the player's own music folder, plus the tracks the easter eggs take over with. */
const FADE_TICK_MS = 50;
const QUICK_FADE_MS = 1000;

const music = { audio: new Audio(), tracks: [], eggAudio: null, paused: false, tabbedOut: false, swelled: false, inGame: false };
music.audio.loop = true;

function fadeIn(audio, target, ms) {
  clearInterval(music.fade);
  if (ms <= 0) {
    audio.volume = target;
    return;
  }
  audio.volume = 0;
  const started = performance.now();
  music.fade = setInterval(() => {
    const progress = Math.min(1, (performance.now() - started) / ms);
    // Squaring it keeps the start very quiet, which reads as a slower swell than a straight line.
    audio.volume = target * progress * progress;
    if (progress >= 1) clearInterval(music.fade);
  }, FADE_TICK_MS);
}

const musicVolume = () => state.musicVolume / 100;

/** The first play of a launch fades in over the time set in Settings, and every play after that comes back quickly. */
function startMusic() {
  const track = music.tracks.find((t) => t.name === state.music);
  const tabbedOut = music.tabbedOut && !(music.inGame && state.keepMusic);
  if (!track || music.paused || tabbedOut) {
    clearInterval(music.fade);
    music.audio.pause();
    return;
  }
  if (music.audio.src !== track.url) music.audio.src = track.url;
  music.audio.play().catch(() => {});
  fadeIn(music.audio, musicVolume(), music.swelled ? QUICK_FADE_MS : state.musicFade * 1000);
  music.swelled = true;
}

function pauseMusic() {
  music.paused = true;
  clearInterval(music.fade);
  music.audio.pause();
}

function setTabbedOut(tabbedOut) {
  const next = tabbedOut && state.pauseUnfocused;
  // The window reports focus at odd moments, like just after opening. Only a real change should touch the music.
  if (next === music.tabbedOut) return;
  music.tabbedOut = next;
  if (music.eggAudio) {
    if (music.tabbedOut) music.eggAudio.pause();
    else music.eggAudio.play().catch(() => {});
    return;
  }
  startMusic();
}

/** While the game runs, the launcher stops drawing so every bit of GPU goes to Minecraft. */
function setLauncherAsleep(asleep) {
  window.gameRunning = asleep;
  for (const viewer of [homeViewer, wardrobeViewer]) {
    if (viewer) viewer.renderPaused = asleep;
  }
}

/** Called when the game starts. The music keeps going only if that setting is on. */
function gameStarted() {
  music.inGame = true;
  setLauncherAsleep(true);
  if (!state.keepMusic) pauseMusic();
}

function gameStopped() {
  music.inGame = false;
  setLauncherAsleep(false);
  resumeMusic();
}

function resumeMusic() {
  music.paused = false;
  startMusic();
}

/** Plays a built-in track over everything until stopEggTrack is called. */
function playEggTrack(name) {
  pauseMusic();
  music.eggAudio = new Audio(`sounds/${name}.ogg`);
  music.eggAudio.loop = true;
  music.eggAudio.volume = 0.7;
  music.eggAudio.play().catch(() => {});
}

function stopEggTrack() {
  if (!music.eggAudio) return;
  music.eggAudio.pause();
  music.eggAudio = null;
  resumeMusic();
}

async function refreshTracks() {
  music.tracks = await window.unk.music.list();
  const select = $('#music-track');
  select.replaceChildren(el('option', '', 'No music'));
  select.firstChild.value = '';
  for (const track of music.tracks) {
    const option = el('option', '', track.name);
    option.value = track.name;
    select.append(option);
  }
  select.value = music.tracks.some((t) => t.name === state.music) ? state.music : '';
  $('#music-note').textContent = music.tracks.length
    ? `${music.tracks.length} track${music.tracks.length === 1 ? '' : 's'} in your music folder`
    : 'Your music folder is empty. Add MP3, OGG, WAV, FLAC, or M4A files, then press Refresh.';
}

async function setupMusic() {
  await refreshTracks();
  music.tabbedOut = !document.hasFocus() && state.pauseUnfocused;
  addEventListener('blur', () => setTabbedOut(true));
  addEventListener('focus', () => setTabbedOut(false));
  $('#music-track').onchange = async (e) => {
    await saveSetting({ music: e.target.value });
    startMusic();
  };
  const volume = $('#music-volume');
  volume.value = state.musicVolume;
  $('#music-volume-value').textContent = state.musicVolume;
  volume.oninput = () => {
    $('#music-volume-value').textContent = volume.value;
    clearInterval(music.fade);
    music.audio.volume = Number(volume.value) / 100;
  };
  volume.onchange = () => saveSetting({ musicVolume: Number(volume.value) });
  const fade = $('#music-fade');
  fade.value = state.musicFade;
  $('#music-fade-value').textContent = state.musicFade;
  fade.oninput = () => ($('#music-fade-value').textContent = fade.value);
  fade.onchange = () => saveSetting({ musicFade: Number(fade.value) });
  $('#music-open').onclick = () => window.unk.music.openFolder();
  $('#music-refresh').onclick = refreshTracks;
}

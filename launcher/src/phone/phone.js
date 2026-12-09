'use strict';

/*
 * UNK Phone: friends, chat, voice calls and live Minecraft POV sharing between UNK Clients.
 *
 * - Your number is your Minecraft account. Your phone's address is "unkphone-<uuid>".
 * - The free public PeerJS server only passes small messages between phones (friend requests,
 *   chat, call setup). Voice and video go straight between the two PCs over WebRTC, encrypted.
 * - Only friends can call or message you. Anyone can send you a friend request.
 * - The UNK mod in Minecraft shows the same phone in game. It reads the state this page pushes
 *   and sends actions back, both through the launcher (see phone-window.js).
 */

const $ = (s) => document.querySelector(s);
const SERVER = 'wss://0.peerjs.com/peerjs';
const ICE = [{ urls: ['stun:stun.l.google.com:19302', 'stun:stun1.l.google.com:19302', 'stun:stun2.l.google.com:19302'] }];
const PREFIX = 'unkphone-';
const RING_MS = 35000;
const OFFLINE_MS = 8000;
const HEARTBEAT_MS = 5000;
const PRESENCE_MS = 20000;
const ONLINE_FOR_MS = 50000;
const ACK_MS = 8000;
const CHAT_KEEP = 200;
const CHAT_MAX = 500;
const NAME_OK = /^[A-Za-z0-9_]{2,16}$/;
const UUID_OK = /^[0-9a-f]{32}$/;
const FRAME_FPS = 10;
const FRAME_WIDTH = 640;

/* Outside the launcher (a plain browser tab) the phone runs in test mode with a made-up identity from ?me=Name. */
const api = window.unkPhone || testShim();

function testShim() {
  const fakeUuid = (name) => Array.from(name.toLowerCase().padEnd(16, '_').slice(0, 16)).map((c) => c.charCodeAt(0).toString(16).padStart(2, '0')).join('');
  const name = new URLSearchParams(location.search).get('me') || 'Tester';
  return {
    test: true,
    me: async () => ({ name, uuid: fakeUuid(name) }),
    lookup: async (n) => ({ name: n, uuid: fakeUuid(n) }),
    profile: async () => null,
    skin: async () => null,
    hasGame: async () => true,
    show() {}, hide() {}, setBig() {},
    onShown() {},
    pushState(s) { window.lastState = s; },
    pushFrame() {},
    framesWanted: async () => false,
    onAction(handler) { window.unkAction = handler; },
  };
}

let me = null;
let call = null;
/** What you wear (set from the game), and what other UNK players nearby wear. */
let myCosmetics = { badge: true, head: '', back: '', aura: '' };
const emotes = {}; // uuid -> { id, at }
const COS_ID = /^[a-z0-9_]{0,32}$/;
/** Only known fields with safe values pass between players. */
const cleanCosmetics = (d) => ({
  badge: Boolean(d?.badge),
  head: COS_ID.test(d?.head || '') ? d.head : '',
  back: COS_ID.test(d?.back || '') ? d.back : '',
  aura: COS_ID.test(d?.aura || '') ? d.aura : '',
});
const cosmetics = {};
const cosmeticsAskedAt = {};
const askedBy = {}; // players who asked what we wear: they get told when it changes
let openChat = null; // uuid of the chat on screen

/*
 * Your status. online: normal. dnd (Do Not Disturb): no pop-ups or sounds, and calls are turned
 * away. invisible (Appear Offline): friends see you as offline, but you still get messages.
 */
const STATUSES = ['online', 'dnd', 'invisible'];
let myStatus = (() => {
  try { const s = localStorage.getItem('unkphone.status'); return STATUSES.includes(s) ? s : 'online'; } catch { return 'online'; }
})();
const friendStatus = {}; // uuid -> 'online' | 'dnd'

/* Which server you're on (from the game), shared with friends unless you turn it off or Appear Offline. */
const SERVER_OK = /^(Singleplayer|[A-Za-z0-9.-]{1,64}(:\d{1,5})?)$/;
let myServer = { name: '', at: 0 };
let shareServer = (() => { try { return localStorage.getItem('unkphone.shareServer') !== 'off'; } catch { return true; } })();
const friendServer = {}; // uuid -> server they're on ('' = not in a game)
const currentServer = () => (Date.now() - myServer.at < 20000 ? myServer.name : '');

function setMyServer(name) {
  const next = SERVER_OK.test(name || '') ? name : '';
  const before = currentServer();
  myServer = { name: next, at: Date.now() };
  if (next !== before && shareServer && myStatus !== 'invisible') {
    for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: 'status' });
  }
}

function setShareServer(on) {
  shareServer = Boolean(on);
  try { localStorage.setItem('unkphone.shareServer', shareServer ? 'on' : 'off'); } catch { /* storage off */ }
  for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: 'status' });
  pushState();
}
let lastToast = { text: '', at: 0 };

/* ---------- Saved data: friends, requests and chats, kept per Minecraft account ---------- */

const blank = () => ({ friends: {}, incoming: {}, outgoing: {}, chats: {}, unread: {}, groups: {} });
let data = blank();
const seen = {}; // uuid -> last time we heard from them

const dataKey = () => `unkphone.${me?.uuid || 'none'}`;

function load() {
  data = blank();
  if (!me) return;
  try {
    const saved = JSON.parse(localStorage.getItem(dataKey()));
    if (saved && typeof saved === 'object') data = { ...blank(), ...saved };
  } catch { /* fresh start */ }
  // Contacts from the first phone version become friend requests to send.
  try {
    const old = JSON.parse(localStorage.getItem('unkphone.contacts')) || [];
    for (const c of old) if (c?.uuid && !data.friends[c.uuid] && c.uuid !== me.uuid) data.outgoing[c.uuid] = { name: c.name, at: Date.now() };
    localStorage.removeItem('unkphone.contacts');
  } catch { /* nothing to move */ }
}

let saveTimer;
function save() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    try { localStorage.setItem(dataKey(), JSON.stringify(data)); } catch { /* storage off */ }
  }, 200);
  render();
}

const isFriend = (uuid) => Boolean(data.friends[uuid]);
const isOnline = (uuid) => Date.now() - (seen[uuid] || 0) < ONLINE_FOR_MS;
const nameOf = (uuid) => data.friends[uuid]?.name || data.incoming[uuid]?.name || data.outgoing[uuid]?.name || 'Someone';

/* ---------- Small UI helpers ---------- */

function showScreen(name) {
  for (const s of document.querySelectorAll('.screen')) s.classList.toggle('active', s.id === `screen-${name}`);
}

let toastTimer;
function toast(text, ms = 3500) {
  lastToast = { text, at: Date.now() };
  const t = $('#toast');
  t.textContent = text;
  t.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { t.hidden = true; }, ms);
  pushState();
}

/** A ping for every message, friend request and new friend (none while on Do Not Disturb). */
function notify(text) {
  if (myStatus === 'dnd') return;
  toast(text);
  ding();
}

function ding() {
  try {
    const ctx = new AudioContext();
    const now = ctx.currentTime;
    for (const [freq, at] of [[1046, 0], [1568, 0.09]]) {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.value = freq;
      gain.gain.setValueAtTime(0, now + at);
      gain.gain.linearRampToValueAtTime(0.14, now + at + 0.01);
      gain.gain.exponentialRampToValueAtTime(0.001, now + at + 0.25);
      osc.connect(gain).connect(ctx.destination);
      osc.start(now + at);
      osc.stop(now + at + 0.3);
    }
    setTimeout(() => ctx.close().catch(() => {}), 600);
  } catch { /* no audio */ }
}

let connState = 'offline';
function setStatus(kind) {
  connState = kind;
  const dot = $('#status-dot');
  const shown = kind === 'online' && myStatus !== 'online' ? myStatus : kind;
  dot.className = `status-dot ${shown}`;
  dot.title = {
    online: 'Online: friends can reach you',
    dnd: 'Do Not Disturb: no pop-ups, calls are turned away',
    invisible: 'Appear Offline: friends see you as offline',
    connecting: 'Connecting…',
    offline: 'Offline',
  }[shown];
  pushState();
}

function setMyStatus(next) {
  if (!STATUSES.includes(next) || next === myStatus) return;
  const wasInvisible = myStatus === 'invisible';
  myStatus = next;
  try { localStorage.setItem('unkphone.status', next); } catch { /* storage off */ }
  $('#presence').value = next;
  if (next === 'invisible') {
    // Tell friends we went offline.
    for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: 'bye' });
  } else {
    for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: wasInvisible ? 'ping' : 'status' });
  }
  setStatus(connState);
}

const headCache = new Map();
async function drawHead(canvas, uuid) {
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, 8, 8);
  if (!uuid) return;
  let img = headCache.get(uuid);
  if (img === undefined) {
    img = null;
    try {
      const look = await api.skin(uuid);
      if (look?.skin) {
        img = new Image();
        img.src = look.skin;
        await img.decode();
      }
    } catch { img = null; }
    headCache.set(uuid, img);
  }
  if (!img) {
    ctx.fillStyle = '#6b21a8';
    ctx.fillRect(0, 0, 8, 8);
    return;
  }
  ctx.imageSmoothingEnabled = false;
  ctx.drawImage(img, 8, 8, 8, 8, 0, 0, 8, 8);
  ctx.drawImage(img, 40, 8, 8, 8, 0, 0, 8, 8);
}

const node = (tag, className, text) => {
  const n = document.createElement(tag);
  if (className) n.className = className;
  if (text != null) n.textContent = text;
  return n;
};

function headCanvas(uuid, cls = 'head') {
  const c = node('canvas', cls);
  c.width = c.height = 8;
  drawHead(c, uuid);
  return c;
}

/* ---------- Rendering the phone page ---------- */

function render() {
  renderHome();
  if (openChat) renderChat();
  pushState();
}

function renderHome() {
  const reqList = $('#requests');
  reqList.replaceChildren();
  for (const [uuid, r] of Object.entries(data.incoming)) {
    const li = node('li');
    const who = node('div', 'who');
    who.append(node('b', '', r.name), node('small', '', 'wants to be friends'));
    const yes = node('button', 'mini ok', '✓');
    yes.title = 'Accept';
    yes.onclick = () => acceptFriend(uuid);
    const no = node('button', 'mini', '✕');
    no.title = 'Decline';
    no.onclick = () => declineFriend(uuid);
    li.append(headCanvas(uuid), who, no, yes);
    reqList.append(li);
  }
  for (const [uuid, r] of Object.entries(data.outgoing)) {
    const li = node('li', 'pending');
    const who = node('div', 'who');
    who.append(node('b', '', r.name), node('small', '', 'request sent'));
    const cancel = node('button', 'mini', '✕');
    cancel.title = 'Cancel request';
    cancel.onclick = () => cancelRequest(uuid);
    li.append(headCanvas(uuid), who, cancel);
    reqList.append(li);
  }
  $('#requests-title').hidden = reqList.children.length === 0;

  const list = $('#friends');
  list.replaceChildren();
  const friends = friendList();
  $('#friends-empty').hidden = friends.length > 0;
  for (const f of friends) {
    const li = node('li');
    li.onclick = () => showChat(f.uuid);
    const head = node('div', 'head-wrap');
    head.append(headCanvas(f.uuid), node('span', `presence ${f.status === 'dnd' ? 'dnd' : f.online ? 'on' : ''}`));
    const who = node('div', 'who');
    who.append(node('b', '', f.name), node('small', '', f.preview || ({ online: 'Online', dnd: 'Do Not Disturb', offline: 'Offline' })[f.status]));
    if (f.server) who.append(node('small', 'playing', `Playing on ${f.server}`));
    li.append(head, who);
    if (f.unread) li.append(node('span', 'badge', String(f.unread)));
    const dial = node('button', 'round call tiny', '☎');
    dial.title = `Call ${f.name}`;
    dial.onclick = (e) => { e.stopPropagation(); startCall(f.uuid); };
    li.append(dial);
    list.append(li);
  }
}

function friendList() {
  return Object.entries(data.friends).map(([uuid, f]) => {
    const msgs = data.chats[uuid] || [];
    const last = msgs[msgs.length - 1];
    return {
      uuid,
      name: f.name,
      online: isOnline(uuid),
      status: isOnline(uuid) ? (friendStatus[uuid] || 'online') : 'offline',
      server: isOnline(uuid) ? (friendServer[uuid] || '') : '',
      unread: data.unread[uuid] || 0,
      lastAt: last?.at || f.since || 0,
      preview: last ? `${last.from === 'me' ? 'You: ' : ''}${last.text}` : '',
    };
  }).sort((a, b) => (b.online - a.online) || (b.lastAt - a.lastAt) || a.name.localeCompare(b.name));
}

function showChat(uuid) {
  if (!isFriend(uuid)) return;
  openChat = uuid;
  markRead(uuid);
  $('#chat-name').textContent = nameOf(uuid);
  drawHead($('#chat-head'), uuid);
  showScreen('chat');
  renderChat();
  $('#chat-input').focus();
}

function closeChat() {
  openChat = null;
  if (!call) showScreen('home');
  render();
}

function renderChat() {
  const uuid = openChat;
  const box = $('#messages');
  const atBottom = box.scrollHeight - box.scrollTop - box.clientHeight < 40;
  box.replaceChildren();
  $('#chat-status').textContent = isOnline(uuid) ? 'Online' : 'Offline';
  for (const m of data.chats[uuid] || []) {
    const row = node('div', `msg ${m.from === 'me' ? 'mine' : 'theirs'}`);
    row.append(node('span', 'bubble', m.text));
    if (m.from === 'me' && m.status !== 'sent') {
      const st = node('small', `msg-status ${m.status}`, m.status === 'failed' ? 'Not delivered · tap to retry' : 'Sending…');
      if (m.status === 'failed') st.onclick = () => resend(uuid, m.id);
      row.append(st);
    }
    box.append(row);
  }
  if (atBottom || !box.dataset.ready) box.scrollTop = box.scrollHeight;
  box.dataset.ready = '1';
}

/* ---------- Signaling (PeerJS server) ---------- */

const sig = { ws: null, id: null, online: false, heartbeat: null, retry: 0, retryTimer: null };

function connect(id) {
  disconnect();
  sig.id = id;
  setStatus('connecting');
  const token = Math.random().toString(36).slice(2);
  const ws = new WebSocket(`${SERVER}?key=peerjs&id=${encodeURIComponent(id)}&token=${token}&version=1.5.4`);
  sig.ws = ws;
  ws.onmessage = (e) => {
    let m;
    try { m = JSON.parse(e.data); } catch { return; }
    onSignal(m);
  };
  ws.onclose = () => {
    if (sig.ws !== ws) return;
    sig.online = false;
    setStatus('offline');
    clearInterval(sig.heartbeat);
    sig.retry = Math.min(sig.retry + 1, 6);
    sig.retryTimer = setTimeout(() => { if (sig.ws === ws) connect(id); }, 500 * 2 ** sig.retry);
  };
  sig.heartbeat = setInterval(() => { if (ws.readyState === 1) ws.send('{"type":"HEARTBEAT"}'); }, HEARTBEAT_MS);
}

function disconnect() {
  clearInterval(sig.heartbeat);
  clearTimeout(sig.retryTimer);
  const old = sig.ws;
  sig.ws = null;
  sig.online = false;
  if (old) {
    old.onclose = null;
    try { old.close(); } catch { /* already closed */ }
  }
  setStatus('offline');
}

/** The public server only relays messages shaped like PeerJS's own, so every phone message rides in a CANDIDATE envelope. */
function sendTo(uuid, msg) {
  if (!sig.ws || sig.ws.readyState !== 1) return false;
  // Every message says your status; "quiet" ones don't make you look online (Appear Offline).
  msg = { ...msg, st: myStatus === 'dnd' ? 'dnd' : 'online' };
  if (myStatus === 'invisible') msg.quiet = true;
  else if (shareServer && isFriend(uuid)) msg.srv = currentServer();
  sig.ws.send(JSON.stringify({
    type: 'CANDIDATE',
    dst: PREFIX + uuid,
    payload: { candidate: { candidate: 'unkphone', unk: msg }, type: 'media', connectionId: 'mc_unkphone' },
  }));
  return true;
}

function onSignal(m) {
  switch (m.type) {
    case 'OPEN':
      sig.online = true;
      sig.retry = 0;
      setStatus('online');
      announce();
      break;
    case 'ID-TAKEN':
      disconnect();
      toast('Your phone is already open in another UNK Client.', 6000);
      break;
    case 'ERROR':
      toast(`Phone server: ${m.payload?.msg || 'error'}`);
      break;
    case 'CANDIDATE': {
      const msg = m.payload?.candidate?.unk;
      const src = typeof m.src === 'string' && m.src.startsWith(PREFIX) ? m.src.slice(PREFIX.length) : '';
      if (msg && typeof msg === 'object' && UUID_OK.test(src) && src !== me?.uuid) onMessage(src, msg);
      break;
    }
    default:
      break;
  }
}

/** On connecting: say hi to friends (so they see us online) and resend pending friend requests. */
function announce() {
  if (!me) return;
  for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: 'ping' });
  for (const uuid of Object.keys(data.outgoing)) sendTo(uuid, { kind: 'friend-req', name: me.name });
}

/* ---------- Incoming messages ---------- */

function onMessage(src, p) {
  const friend = isFriend(src);
  if (friend && !p.quiet && p.kind !== 'bye') {
    const wasOnline = isOnline(src);
    const before = friendStatus[src];
    const beforeSrv = friendServer[src];
    seen[src] = Date.now();
    friendStatus[src] = p.st === 'dnd' ? 'dnd' : 'online';
    friendServer[src] = typeof p.srv === 'string' && SERVER_OK.test(p.srv) ? p.srv : '';
    if (!wasOnline || before !== friendStatus[src] || beforeSrv !== friendServer[src]) render();
  }
  switch (p.kind) {
    case 'ping':
      // Appear Offline: don't answer, so we stay offline to them.
      if (friend && myStatus !== 'invisible') sendTo(src, { kind: 'pong' });
      break;
    case 'pong':
    case 'status':
      break;
    case 'bye':
      if (friend) {
        seen[src] = 0;
        render();
      }
      break;
    case 'friend-req': onFriendRequest(src, p); break;
    case 'friend-ok': onFriendAccepted(src, p); break;
    case 'friend-no':
      if (data.outgoing[src]) {
        delete data.outgoing[src];
        save();
      }
      break;
    case 'unfriend':
      if (friend) {
        delete data.friends[src];
        if (openChat === src) closeChat();
        save();
      }
      break;
    // Cosmetics: anyone can ask what you wear (only what other players already see in game).
    case 'cos-q':
      askedBy[src] = Date.now();
      sendTo(src, { kind: 'cos', data: myCosmetics });
      break;
    case 'cos':
      if (p.data && typeof p.data === 'object') {
        cosmetics[src] = cleanCosmetics(p.data);
        pushState();
      }
      break;
    // Emotes: a nearby UNK player started (or stopped, id '') an emote.
    case 'emote':
      if (COS_ID.test(p.id || '')) {
        emotes[src] = { id: p.id || '', at: Date.now() };
        pushState();
      }
      break;
    case 'chat': if (friend) onChat(src, p); break;
    case 'ginv': case 'gmsg': case 'gleave': case 'gmembers': onGroupMessage(src, p); break;
    case 'pinv': case 'pjoin': case 'pstate': case 'pleave': case 'ppos': case 'pkick': onPartyMessage(src, p); break;
    case 'chat-ack': onChatAck(src, p); break;
    default:
      if (p.kind === 'call' && !friend) {
        sendTo(src, { kind: 'decline', id: p.id }); // only friends can call
        return;
      }
      onCallMessage(src, p);
  }
}

function cleanName(name, fallback = 'Someone') {
  const n = String(name || '');
  return NAME_OK.test(n) ? n : fallback;
}

function onFriendRequest(src, p) {
  const name = cleanName(p.name);
  if (isFriend(src)) {
    sendTo(src, { kind: 'friend-ok', name: me.name });
    return;
  }
  if (data.outgoing[src]) {
    // We both asked: that's a yes from both sides.
    delete data.outgoing[src];
    makeFriend(src, name);
    sendTo(src, { kind: 'friend-ok', name: me.name });
    return;
  }
  if (data.incoming[src]) return;
  data.incoming[src] = { name, at: Date.now() };
  save();
  notify(`${name} sent you a friend request.`);
  // Trust Mojang's name for this account over the one in the message.
  api.profile(src).then((prof) => {
    if (prof?.name && data.incoming[src]) {
      data.incoming[src].name = prof.name;
      save();
    }
  }).catch(() => {});
}

function onFriendAccepted(src, p) {
  if (!data.outgoing[src]) return; // only people we asked can make themselves our friend
  const name = cleanName(p.name, data.outgoing[src].name);
  delete data.outgoing[src];
  makeFriend(src, name);
  notify(`${name} accepted your friend request. You're friends now!`);
}

function makeFriend(uuid, name) {
  data.friends[uuid] = { name, since: Date.now() };
  delete data.incoming[uuid];
  seen[uuid] = Date.now();
  save();
}

function onChat(src, p) {
  const text = String(p.text || '').slice(0, CHAT_MAX);
  const id = String(p.id || '').slice(0, 24);
  if (!text.trim() || !id) return;
  sendTo(src, { kind: 'chat-ack', id });
  const msgs = (data.chats[src] ||= []);
  if (msgs.some((m) => m.id === id && m.from === 'them')) return; // a resend we already have
  msgs.push({ id, from: 'them', text, at: Date.now() });
  if (msgs.length > CHAT_KEEP) msgs.splice(0, msgs.length - CHAT_KEEP);
  if (openChat === src && document.hasFocus()) markRead(src, false);
  else data.unread[src] = (data.unread[src] || 0) + 1;
  // Every message pings you, unless you're reading that chat right now.
  if (!(openChat === src && document.hasFocus())) notify(`${nameOf(src)}: ${text.slice(0, 60)}`);
  save();
}

function onChatAck(src, p) {
  const m = (data.chats[src] || []).find((x) => x.id === p.id && x.from === 'me');
  if (m && m.status !== 'sent') {
    m.status = 'sent';
    save();
  }
}

/* ---------- Friend actions ---------- */

async function addFriend(input) {
  const name = String(input || '').trim();
  if (!me) { toast('Sign in to UNK Client first.'); return; }
  if (!NAME_OK.test(name)) { toast("That isn't a Minecraft username."); return; }
  let who = null;
  try { who = await api.lookup(name); } catch { who = null; }
  if (!who) { toast(`No Minecraft player called ${name}.`); return; }
  const uuid = who.uuid.replace(/-/g, '').toLowerCase();
  if (uuid === me.uuid) { toast("That's you."); return; }
  if (isFriend(uuid)) { toast(`${who.name} is already your friend.`); return; }
  if (data.incoming[uuid]) { acceptFriend(uuid); return; }
  data.outgoing[uuid] = { name: who.name, at: Date.now() };
  save();
  sendTo(uuid, { kind: 'friend-req', name: me.name });
  toast(`Friend request sent to ${who.name}. It reaches them when they're online.`);
}

function acceptFriend(uuid) {
  const r = data.incoming[uuid];
  if (!r) return;
  makeFriend(uuid, r.name);
  sendTo(uuid, { kind: 'friend-ok', name: me.name });
  toast(`You and ${r.name} are friends now.`);
}

function declineFriend(uuid) {
  if (!data.incoming[uuid]) return;
  delete data.incoming[uuid];
  sendTo(uuid, { kind: 'friend-no' });
  save();
}

function cancelRequest(uuid) {
  if (!data.outgoing[uuid]) return;
  delete data.outgoing[uuid];
  save();
}

function removeFriend(uuid) {
  if (!isFriend(uuid)) return;
  const name = nameOf(uuid);
  delete data.friends[uuid];
  delete data.unread[uuid];
  sendTo(uuid, { kind: 'unfriend' });
  if (openChat === uuid) closeChat();
  save();
  toast(`Removed ${name} from friends.`);
}

/* ---------- Chat ---------- */

const newMsgId = () => `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`;

function sendChat(uuid, input) {
  const text = String(input || '').trim().slice(0, CHAT_MAX);
  if (!text || !isFriend(uuid)) return;
  const msg = { id: newMsgId(), from: 'me', text, at: Date.now(), status: 'sending' };
  (data.chats[uuid] ||= []).push(msg);
  if (data.chats[uuid].length > CHAT_KEEP) data.chats[uuid].splice(0, data.chats[uuid].length - CHAT_KEEP);
  deliver(uuid, msg);
  save();
}

function deliver(uuid, msg) {
  msg.status = 'sending';
  sendTo(uuid, { kind: 'chat', id: msg.id, text: msg.text });
  setTimeout(() => {
    if (msg.status === 'sending') {
      msg.status = 'failed';
      save();
    }
  }, ACK_MS);
}

function resend(uuid, id) {
  const msg = (data.chats[uuid] || []).find((m) => m.id === id && m.from === 'me');
  if (!msg) return;
  deliver(uuid, msg);
  save();
}

function markRead(uuid, doSave = true) {
  if (!data.unread[uuid]) return;
  delete data.unread[uuid];
  if (doSave) save();
}

/* ---------- Group chats ---------- */

/*
 * A group is a chat with up to 12 people. Whoever makes it can add friends; everyone in it can
 * talk, even to members who aren't their friends. Each message is sent to every member directly.
 */
const GROUP_MAX = 12;
const GID_OK = /^[a-z0-9]{6,16}$/;
const cleanGroupName = (s) => String(s || '').replace(/[^\w '!?.&-]/g, '').trim().slice(0, 24) || 'Group';

function groupMembers(g) {
  return Object.entries(g.members || {}).map(([uuid, name]) => ({ uuid, name }));
}

function sendToGroup(g, msg) {
  for (const uuid of Object.keys(g.members)) if (uuid !== me?.uuid) sendTo(uuid, msg);
}

function createGroup(name, uuids) {
  if (!me) return;
  const gid = Math.random().toString(36).slice(2, 12);
  const members = { [me.uuid]: me.name };
  for (const u of (Array.isArray(uuids) ? uuids : []).slice(0, GROUP_MAX - 1)) if (isFriend(u)) members[u] = nameOf(u);
  if (Object.keys(members).length < 2) { toast('Pick at least one friend for the group.'); return; }
  const g = { name: cleanGroupName(name), owner: me.uuid, members, chats: [], unread: 0 };
  data.groups[gid] = g;
  sendToGroup(g, { kind: 'ginv', gid, gname: g.name, owner: g.owner, members: groupMembers(g) });
  save();
  toast(`Made the group ${g.name}.`);
}

function addToGroup(gid, uuid) {
  const g = data.groups[gid];
  if (!g || !isFriend(uuid) || g.members[uuid] || Object.keys(g.members).length >= GROUP_MAX) return;
  g.members[uuid] = nameOf(uuid);
  sendTo(uuid, { kind: 'ginv', gid, gname: g.name, owner: g.owner, members: groupMembers(g) });
  sendToGroup(g, { kind: 'gmembers', gid, members: groupMembers(g) });
  save();
}

function leaveGroup(gid) {
  const g = data.groups[gid];
  if (!g) return;
  sendToGroup(g, { kind: 'gleave', gid });
  delete data.groups[gid];
  save();
}

function sendGroup(gid, input) {
  const g = data.groups[gid];
  const text = String(input || '').trim().slice(0, CHAT_MAX);
  if (!g || !text) return;
  const id = newMsgId();
  g.chats.push({ id, from: me.uuid, name: me.name, text, at: Date.now() });
  if (g.chats.length > CHAT_KEEP) g.chats.splice(0, g.chats.length - CHAT_KEEP);
  sendToGroup(g, { kind: 'gmsg', gid, id, text, name: me.name });
  save();
}

function cleanMemberList(list) {
  const members = {};
  for (const m of Array.isArray(list) ? list.slice(0, GROUP_MAX) : []) {
    if (UUID_OK.test(m?.uuid || '')) members[m.uuid] = cleanName(m.name, 'Player');
  }
  return members;
}

function onGroupMessage(src, p) {
  const gid = String(p.gid || '');
  if (!GID_OK.test(gid)) return;
  const g = data.groups[gid];
  switch (p.kind) {
    case 'ginv': {
      // Only friends can put you in a group.
      if (!isFriend(src) || g) return;
      const members = cleanMemberList(p.members);
      if (!members[me?.uuid]) return;
      data.groups[gid] = { name: cleanGroupName(p.gname), owner: src, members, chats: [], unread: 0 };
      save();
      notify(`${nameOf(src)} added you to the group ${cleanGroupName(p.gname)}.`);
      break;
    }
    case 'gmembers':
      if (g && g.owner === src) {
        const members = cleanMemberList(p.members);
        if (members[me?.uuid]) { g.members = members; save(); }
      }
      break;
    case 'gleave':
      if (g && g.members[src]) {
        delete g.members[src];
        save();
      }
      break;
    case 'gmsg': {
      if (!g || !g.members[src]) return;
      const text = String(p.text || '').slice(0, CHAT_MAX);
      const id = String(p.id || '').slice(0, 24);
      if (!text.trim() || !id || g.chats.some((m) => m.id === id && m.from === src)) return;
      g.chats.push({ id, from: src, name: g.members[src], text, at: Date.now() });
      if (g.chats.length > CHAT_KEEP) g.chats.splice(0, g.chats.length - CHAT_KEEP);
      if (openGroup !== gid) {
        g.unread = (g.unread || 0) + 1;
        notify(`${g.name} - ${g.members[src]}: ${text.slice(0, 50)}`);
      }
      save();
      break;
    }
    default: break;
  }
}

let openGroup = null; // the group chat open in game (so its messages don't pop up)

/* ---------- Party ---------- */

/*
 * A party is a live group of up to 8 friends playing together. Members share where they are
 * (server, dimension, coordinates) with each other every couple of seconds, so the game can
 * show them on the party HUD. Nothing is shared outside the party, and none of it is saved.
 */
const PARTY_MAX = 8;
let party = null; // { id, leader, members: { uuid: { name, server, dim, x, y, z, at } } }
let partyInvite = null; // { id, from, name, at }

const partyOthers = () => (party ? Object.keys(party.members).filter((u) => u !== me?.uuid) : []);

function partyBroadcast() {
  if (!party || party.leader !== me?.uuid) return;
  const members = Object.entries(party.members).map(([uuid, m]) => ({ uuid, name: m.name }));
  for (const u of partyOthers()) sendTo(u, { kind: 'pstate', pid: party.id, leader: party.leader, members });
}

function partyInviteFriend(uuid) {
  if (!me || !isFriend(uuid)) return;
  if (!party) party = { id: Math.random().toString(36).slice(2, 12), leader: me.uuid, members: { [me.uuid]: { name: me.name } } };
  if (party.leader !== me.uuid) { toast('Only the party leader can invite.'); return; }
  if (Object.keys(party.members).length >= PARTY_MAX) { toast('The party is full (8).'); return; }
  sendTo(uuid, { kind: 'pinv', pid: party.id, name: me.name });
  toast(`Invited ${nameOf(uuid)} to your party.`);
  pushState();
}

function partyAccept() {
  if (!partyInvite || Date.now() - partyInvite.at > 120000) { partyInvite = null; pushState(); return; }
  if (party) partyLeave();
  party = { id: partyInvite.id, leader: partyInvite.from, members: { [partyInvite.from]: { name: partyInvite.name }, [me.uuid]: { name: me.name } } };
  sendTo(partyInvite.from, { kind: 'pjoin', pid: partyInvite.id, name: me.name });
  partyInvite = null;
  pushState();
}

function partyLeave() {
  if (!party) return;
  for (const u of partyOthers()) sendTo(u, { kind: 'pleave', pid: party.id });
  party = null;
  pushState();
}

function partyKick(uuid) {
  if (!party || party.leader !== me?.uuid || !party.members[uuid] || uuid === me.uuid) return;
  sendTo(uuid, { kind: 'pkick', pid: party.id });
  delete party.members[uuid];
  partyBroadcast();
  pushState();
}

const posOk = (n) => Number.isFinite(Number(n)) && Math.abs(Number(n)) < 3e7;

function partySetPos(a) {
  if (!party || !me) return;
  const pos = { server: SERVER_OK.test(a.server || '') ? a.server : '', dim: String(a.dim || '').slice(0, 40), at: Date.now() };
  if (posOk(a.x) && posOk(a.y) && posOk(a.z)) Object.assign(pos, { x: Number(a.x), y: Number(a.y), z: Number(a.z) });
  Object.assign(party.members[me.uuid] || (party.members[me.uuid] = { name: me.name }), pos);
  for (const u of partyOthers()) sendTo(u, { kind: 'ppos', pid: party.id, ...pos });
}

function onPartyMessage(src, p) {
  const pid = String(p.pid || '');
  if (!GID_OK.test(pid)) return;
  switch (p.kind) {
    case 'pinv':
      if (!isFriend(src)) return;
      partyInvite = { id: pid, from: src, name: cleanName(p.name, nameOf(src)), at: Date.now() };
      notify(`${partyInvite.name} invited you to their party.`);
      pushState();
      break;
    case 'pjoin':
      if (!party || party.id !== pid || party.leader !== me?.uuid || !isFriend(src)) return;
      if (Object.keys(party.members).length >= PARTY_MAX) return;
      party.members[src] = { name: cleanName(p.name, nameOf(src)) };
      partyBroadcast();
      notify(`${party.members[src].name} joined your party.`);
      pushState();
      break;
    case 'pstate':
      if (!party || party.id !== pid || party.leader !== src) return;
      {
        const keep = party.members;
        const next = {};
        for (const m of Array.isArray(p.members) ? p.members.slice(0, PARTY_MAX) : []) {
          if (UUID_OK.test(m?.uuid || '')) next[m.uuid] = { ...(keep[m.uuid] || {}), name: cleanName(m.name, 'Player') };
        }
        if (!next[me.uuid]) { party = null; toast('You left the party.'); } else party.members = next;
      }
      pushState();
      break;
    case 'pleave':
      if (!party || party.id !== pid || !party.members[src]) return;
      if (src === party.leader) { party = null; toast('The party ended (the leader left).'); } else {
        delete party.members[src];
        partyBroadcast();
      }
      pushState();
      break;
    case 'pkick':
      if (party && party.id === pid && party.leader === src) { party = null; toast('You were removed from the party.'); pushState(); }
      break;
    case 'ppos':
      if (party && party.id === pid && party.members[src]) {
        const m = party.members[src];
        m.server = SERVER_OK.test(p.server || '') ? p.server : '';
        m.dim = String(p.dim || '').slice(0, 40);
        m.at = Date.now();
        if (posOk(p.x) && posOk(p.y) && posOk(p.z)) Object.assign(m, { x: Number(p.x), y: Number(p.y), z: Number(p.z) });
        pushState();
      }
      break;
    default: break;
  }
}

/* ---------- Calls ---------- */

const newCallId = () => Math.random().toString(36).slice(2, 12);

function newCall(dir, uuid, name, id = newCallId()) {
  return { id, dir, state: 'ringing', uuid, name, pendingIce: [], timers: [], muted: false, theirPov: false };
}

async function getMic() {
  try {
    return await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true } });
  } catch {
    toast("No microphone found, so they won't hear you.", 5000);
    const ctx = new AudioContext();
    return ctx.createMediaStreamDestination().stream; // silent stand-in so the call still connects
  }
}

async function setupPeer(c, offerSdp) {
  const pc = new RTCPeerConnection({ iceServers: ICE });
  c.pc = pc;
  c.dc = pc.createDataChannel('ctl', { negotiated: true, id: 0 });
  c.dc.onmessage = (e) => onControl(c, e.data);
  pc.onicecandidate = (e) => {
    if (e.candidate) sendTo(c.uuid, { kind: 'ice', id: c.id, candidate: e.candidate.toJSON() });
  };
  pc.ontrack = (e) => {
    if (call !== c) return;
    if (e.track.kind === 'audio') $('#remote-audio').srcObject = new MediaStream([e.track]);
    else $('#remote-video').srcObject = new MediaStream([e.track]);
  };
  pc.onconnectionstatechange = () => {
    if (call !== c) return;
    if (pc.connectionState === 'connected') {
      c.reconnecting = false;
      $('#call-quality').hidden = true;
      describeRoute(c);
    } else if (pc.connectionState === 'disconnected') {
      c.reconnecting = true;
      $('#call-quality').textContent = 'Reconnecting…';
      $('#call-quality').hidden = false;
    } else if (pc.connectionState === 'failed') {
      hangup("Couldn't connect. One of your networks blocks direct calls.");
    }
    pushState();
  };

  c.mic = await getMic();
  if (offerSdp) {
    await pc.setRemoteDescription({ type: 'offer', sdp: offerSdp });
    for (const t of c.mic.getTracks()) pc.addTrack(t, c.mic);
    c.video = pc.getTransceivers().find((t) => t.receiver.track.kind === 'video');
    if (c.video) c.video.direction = 'sendrecv';
  } else {
    for (const t of c.mic.getTracks()) pc.addTrack(t, c.mic);
    c.video = pc.addTransceiver('video', { direction: 'sendrecv' });
  }
}

async function flushIce(c) {
  for (const cand of c.pendingIce.splice(0)) {
    try { await c.pc.addIceCandidate(cand); } catch { /* stale */ }
  }
}

async function describeRoute(c) {
  try {
    const stats = await c.pc.getStats();
    let pairId;
    stats.forEach((s) => { if (s.type === 'transport' && s.selectedCandidatePairId) pairId = s.selectedCandidatePairId; });
    const pair = pairId && stats.get(pairId);
    const local = pair && stats.get(pair.localCandidateId);
    c.route = local?.candidateType === 'relay' ? 'relayed' : 'direct';
  } catch { /* optional */ }
}

async function startCall(uuid) {
  if (call) return;
  if (!me) { toast('Sign in to UNK Client first.'); return; }
  if (!isFriend(uuid)) { toast('You can only call friends.'); return; }
  if (!sig.online) { toast("You're offline. Check your internet."); return; }
  const c = newCall('out', uuid, nameOf(uuid));
  call = c;
  showRing(c);
  startRingtone(false);
  try {
    await setupPeer(c, null);
    if (call !== c) return;
    await c.pc.setLocalDescription(await c.pc.createOffer());
    sendTo(uuid, { kind: 'call', id: c.id, name: me.name, sdp: c.pc.localDescription.sdp });
    c.timers.push(setTimeout(() => { if (call === c && c.state === 'ringing') hangup('No answer.'); }, RING_MS));
    c.timers.push(setTimeout(() => { if (call === c && !c.reached) hangup(`${c.name} isn't online right now.`); }, OFFLINE_MS));
  } catch (err) {
    if (call === c) endCall(`Call failed: ${err.message}`);
  }
  pushState();
}

async function onCallMessage(src, p) {
  if (p.kind === 'call') {
    if (call) {
      if (call.uuid !== src || call.id !== p.id) sendTo(src, { kind: 'busy', id: p.id });
      return;
    }
    if (typeof p.sdp !== 'string' || typeof p.id !== 'string') return;
    if (myStatus === 'dnd') {
      sendTo(src, { kind: 'decline', id: p.id, dnd: true });
      return;
    }
    const c = newCall('in', src, nameOf(src), p.id);
    c.offerSdp = p.sdp;
    call = c;
    sendTo(src, { kind: 'ringing', id: c.id });
    showRing(c);
    startRingtone(true);
    api.show();
    c.timers.push(setTimeout(() => { if (call === c && c.state === 'ringing') endCall(`Missed call from ${c.name}.`); }, RING_MS));
    pushState();
    return;
  }

  const c = call;
  if (!c || c.uuid !== src || p.id !== c.id) return;
  switch (p.kind) {
    case 'ringing':
      if (c.dir === 'out' && c.state === 'ringing') {
        c.reached = true;
        $('#ring-label').textContent = 'Ringing…';
        pushState();
      }
      break;
    case 'answer':
      if (c.dir !== 'out' || c.state !== 'ringing') return;
      try {
        await c.pc.setRemoteDescription({ type: 'answer', sdp: p.sdp });
        await flushIce(c);
        goActive(c);
      } catch (err) {
        hangup(`Call failed: ${err.message}`);
      }
      break;
    case 'ice':
      if (c.pc && c.pc.remoteDescription) {
        try { await c.pc.addIceCandidate(p.candidate); } catch { /* stale */ }
      } else {
        c.pendingIce.push(p.candidate);
      }
      break;
    case 'decline': endCall(p.dnd ? `${c.name} has Do Not Disturb on.` : `${c.name} declined.`); break;
    case 'busy': endCall(`${c.name} is on another call.`); break;
    case 'hangup': endCall(c.state === 'ringing' && c.dir === 'in' ? `Missed call from ${c.name}.` : 'Call ended.'); break;
    default: break;
  }
}

async function accept() {
  const c = call;
  if (!c || c.dir !== 'in' || c.state !== 'ringing' || c.accepting) return;
  c.accepting = true;
  stopRingtone();
  try {
    await setupPeer(c, c.offerSdp);
    if (call !== c) return;
    await c.pc.setLocalDescription(await c.pc.createAnswer());
    sendTo(c.uuid, { kind: 'answer', id: c.id, sdp: c.pc.localDescription.sdp });
    await flushIce(c);
    goActive(c);
  } catch (err) {
    hangup(`Call failed: ${err.message}`);
  }
}

function decline() {
  if (!call) return;
  sendTo(call.uuid, { kind: 'decline', id: call.id });
  endCall('Declined.');
}

function hangup(reason = 'Call ended.') {
  if (!call) return;
  sendTo(call.uuid, { kind: 'hangup', id: call.id });
  endCall(reason);
}

function goActive(c) {
  if (call !== c) return;
  c.state = 'active';
  c.startedAt = Date.now();
  for (const t of c.timers.splice(0)) clearTimeout(t);
  stopRingtone();
  $('#call-name').textContent = c.name;
  drawHead($('#call-head'), c.uuid);
  $('#stage').classList.remove('pov');
  $('#their-pov').hidden = true;
  $('#call-quality').hidden = true;
  $('#mute-btn').setAttribute('aria-pressed', 'false');
  $('#pov-btn').setAttribute('aria-pressed', 'false');
  $('#size-btn').hidden = false;
  showScreen('call');
  const tick = () => {
    const s = Math.floor((Date.now() - c.startedAt) / 1000);
    $('#call-timer').textContent = `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}${c.route === 'relayed' ? ' · relayed' : ''}`;
  };
  tick();
  c.timers.push(setInterval(tick, 1000));
  pushState();
}

function endCall(message) {
  const c = call;
  if (!c) return;
  call = null;
  for (const t of c.timers) { clearTimeout(t); clearInterval(t); }
  stopRingtone();
  stopPov(c, true);
  try { c.pc?.close(); } catch { /* closed */ }
  for (const t of c.mic?.getTracks() || []) t.stop();
  $('#remote-audio').srcObject = null;
  $('#remote-video').srcObject = null;
  $('#stage').classList.remove('pov');
  $('#size-btn').hidden = true;
  big = false;
  api.setBig(false);
  showScreen(openChat ? 'chat' : 'home');
  render();
  if (message) toast(message);
}

function showRing(c) {
  $('#ring-name').textContent = c.name;
  $('#ring-label').textContent = c.dir === 'in' ? 'is calling you…' : 'Calling…';
  $('#ring-incoming').hidden = c.dir !== 'in';
  $('#ring-outgoing').hidden = c.dir !== 'out';
  $('#screen-ring').classList.add('ringing');
  drawHead($('#ring-head'), c.uuid);
  showScreen('ring');
}

/* ---------- Mute and POV ---------- */

function toggleMute() {
  if (!call || !call.mic) return;
  const tracks = call.mic.getAudioTracks();
  call.muted = !call.muted;
  for (const t of tracks) t.enabled = !call.muted;
  $('#mute-btn').setAttribute('aria-pressed', String(call.muted));
  $('#mute-btn').title = call.muted ? 'Unmute mic' : 'Mute mic';
  pushState();
}

/** A moving test picture, used instead of the Minecraft window in test mode. */
function fakePov() {
  const canvas = document.createElement('canvas');
  canvas.width = 640;
  canvas.height = 360;
  const ctx = canvas.getContext('2d');
  const started = Date.now();
  const draw = () => {
    if (canvas.stopped) return;
    const t = (Date.now() - started) / 1000;
    ctx.fillStyle = '#4f9a3a';
    ctx.fillRect(0, 0, 640, 360);
    ctx.fillStyle = '#87ceeb';
    ctx.fillRect(0, 0, 640, 170);
    ctx.fillStyle = '#fff';
    ctx.font = '28px sans-serif';
    ctx.fillText(`${me.name}'s POV  ${t.toFixed(1)}s`, 20, 40);
    ctx.fillStyle = '#8b5a2b';
    ctx.fillRect(320 + Math.sin(t) * 200, 200, 60, 60);
    requestAnimationFrame(draw);
  };
  draw();
  const stream = canvas.captureStream(30);
  stream.stopCanvas = () => { canvas.stopped = true; };
  return stream;
}

/*
 * Your POV comes from the UNK mod: it sends JPEG frames of only the world (no HUD, chat,
 * inventory, menus or phone). They're painted onto a canvas, and the canvas is the video.
 */
const povCanvas = document.createElement('canvas');
let povPainting = false;

function paintWaiting() {
  povCanvas.width = 960;
  povCanvas.height = 540;
  const ctx = povCanvas.getContext('2d');
  ctx.fillStyle = '#0b0714';
  ctx.fillRect(0, 0, 960, 540);
  ctx.fillStyle = '#a99bc0';
  ctx.font = '28px sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('Waiting for Minecraft…', 480, 280);
}

function gamePov() {
  paintWaiting();
  return povCanvas.captureStream(30);
}

async function onPovFrame(bytes) {
  if (!call?.pov || povPainting) return; // skip frames while one is still being drawn
  povPainting = true;
  try {
    const bitmap = await createImageBitmap(new Blob([bytes], { type: 'image/jpeg' }));
    if (povCanvas.width !== bitmap.width || povCanvas.height !== bitmap.height) {
      povCanvas.width = bitmap.width;
      povCanvas.height = bitmap.height;
    }
    povCanvas.getContext('2d').drawImage(bitmap, 0, 0);
    bitmap.close();
  } catch { /* bad frame, skip it */ } finally {
    povPainting = false;
  }
}

async function togglePov() {
  const c = call;
  if (!c || c.state !== 'active' || !c.video) return;
  if (c.pov) {
    stopPov(c);
    return;
  }
  if (!(await api.hasGame())) {
    toast('Start Minecraft from UNK Client first. Your POV comes from the game.', 4500);
    return;
  }
  const stream = api.test ? fakePov() : gamePov();
  if (call !== c) {
    for (const t of stream.getTracks()) t.stop();
    return;
  }
  const track = stream.getVideoTracks()[0];
  track.contentHint = 'motion';
  track.addEventListener('ended', () => { if (call === c && c.pov === stream) stopPov(c); });
  await c.video.sender.replaceTrack(track);
  try {
    const params = c.video.sender.getParameters();
    if (!params.encodings || !params.encodings.length) params.encodings = [{}];
    params.encodings[0].maxBitrate = 3000000;
    params.encodings[0].maxFramerate = 30;
    params.degradationPreference = 'maintain-framerate';
    await c.video.sender.setParameters(params);
  } catch { /* defaults are fine */ }
  c.pov = stream;
  sendControl(c, { pov: true });
  $('#pov-btn').setAttribute('aria-pressed', 'true');
  $('#pov-btn').title = 'Stop sharing your POV';
  $('#self-video').srcObject = stream;
  $('#self-video').hidden = false;
  pushState();
}

function stopPov(c, silent) {
  if (!c.pov) return;
  for (const t of c.pov.getTracks()) t.stop();
  c.pov.stopCanvas?.();
  c.pov = null;
  try { c.video?.sender.replaceTrack(null); } catch { /* closed */ }
  if (!silent) sendControl(c, { pov: false });
  $('#pov-btn').setAttribute('aria-pressed', 'false');
  $('#pov-btn').title = 'Share your Minecraft POV';
  $('#self-video').srcObject = null;
  $('#self-video').hidden = true;
  pushState();
}

function sendControl(c, msg) {
  if (c.dc && c.dc.readyState === 'open') c.dc.send(JSON.stringify(msg));
}

function onControl(c, raw) {
  if (call !== c) return;
  let msg;
  try { msg = JSON.parse(raw); } catch { return; }
  if ('pov' in msg) {
    c.theirPov = Boolean(msg.pov);
    $('#stage').classList.toggle('pov', c.theirPov);
    $('#their-pov').hidden = !c.theirPov;
    if (c.theirPov) $('#their-pov').textContent = `${c.name}'s POV`;
    pushState();
  }
}

/* ---------- Their POV, passed on to the mod so you can watch it in game ---------- */

const frameCanvas = document.createElement('canvas');
let frameBusy = false;

async function pumpFrame() {
  const c = call;
  if (frameBusy || !c || !c.theirPov) return;
  const video = $('#remote-video');
  if (!video.videoWidth) return;
  frameBusy = true;
  try {
    if (!(await api.framesWanted())) return;
    const scale = Math.min(1, FRAME_WIDTH / video.videoWidth);
    frameCanvas.width = Math.round(video.videoWidth * scale);
    frameCanvas.height = Math.round(video.videoHeight * scale);
    frameCanvas.getContext('2d').drawImage(video, 0, 0, frameCanvas.width, frameCanvas.height);
    const blob = await new Promise((resolve) => frameCanvas.toBlob(resolve, 'image/jpeg', 0.72));
    if (blob) api.pushFrame(new Uint8Array(await blob.arrayBuffer()));
  } catch { /* skip this frame */ } finally {
    frameBusy = false;
  }
}

/* ---------- Ringtone ---------- */

let ringtone = null;

/* Which ringtone rings for incoming calls (set by the launcher from the in-game settings). */
let ringChoice = { name: 'Classic', volume: 80, bytes: null };
let previewTimer;

/** Built-in ringtones: [frequency, start seconds, length seconds, wave] notes, repeated every `every` ms. */
const RING_PATTERNS = {
  Classic: { every: 2000, wave: 'sine', notes: [[880, 0, 0.18], [660, 0.2, 0.18], [880, 0.4, 0.18], [660, 0.6, 0.18]] },
  Chime: { every: 2400, wave: 'triangle', notes: [[1046, 0, 0.5], [784, 0.25, 0.5], [1318, 0.5, 0.7]] },
  Arcade: { every: 1600, wave: 'square', notes: [[523, 0, 0.08], [659, 0.09, 0.08], [784, 0.18, 0.08], [1046, 0.27, 0.16], [784, 0.5, 0.08], [1046, 0.6, 0.2]] },
  Soft: { every: 2600, wave: 'sine', notes: [[587, 0, 0.6], [740, 0.35, 0.8]] },
};

function setRingtone(a) {
  ringChoice = {
    name: String(a.name || 'Classic'),
    volume: Math.max(0, Math.min(100, Number(a.volume) || 0)),
    bytes: a.data ? new Uint8Array(a.data) : null,
  };
  if (a.preview && !call) {
    startRingtone(true);
    clearTimeout(previewTimer);
    previewTimer = setTimeout(() => { if (!call) stopRingtone(); }, 4000);
  }
}

function startRingtone(incoming) {
  stopRingtone();
  const ctx = new AudioContext();
  const master = ctx.createGain();
  master.gain.value = incoming ? ringChoice.volume / 80 : 0.5;
  master.connect(ctx.destination);
  ringtone = { ctx, timer: null, source: null };

  // Your own sound file, looped.
  if (incoming && ringChoice.bytes) {
    const r = ringtone;
    ctx.decodeAudioData(ringChoice.bytes.slice().buffer).then((buf) => {
      if (ringtone !== r) return;
      const src = ctx.createBufferSource();
      src.buffer = buf;
      src.loop = true;
      src.connect(master);
      src.start();
      r.source = src;
    }).catch(() => { if (ringtone === r) playPattern(ctx, master, RING_PATTERNS.Classic); });
    return;
  }
  playPattern(ctx, master, incoming ? (RING_PATTERNS[ringChoice.name] || RING_PATTERNS.Classic) : { every: 3000, wave: 'sine', notes: [[425, 0, 1]] });
}

function playPattern(ctx, master, p) {
  const beep = () => {
    const now = ctx.currentTime;
    for (const [freq, at, len] of p.notes) {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = p.wave;
      osc.frequency.value = freq;
      gain.gain.setValueAtTime(0, now + at);
      gain.gain.linearRampToValueAtTime(p.wave === 'square' ? 0.06 : 0.16, now + at + 0.02);
      gain.gain.linearRampToValueAtTime(0, now + at + len);
      osc.connect(gain).connect(master);
      osc.start(now + at);
      osc.stop(now + at + len + 0.05);
    }
  };
  beep();
  if (ringtone) ringtone.timer = setInterval(beep, p.every);
}

function stopRingtone() {
  $('#screen-ring').classList.remove('ringing');
  if (!ringtone) return;
  clearInterval(ringtone.timer);
  try { ringtone.source?.stop(); } catch { /* already stopped */ }
  ringtone.ctx.close().catch(() => {});
  ringtone = null;
}

/* ---------- State for the mod, and actions from it ---------- */

let pushTimer;
function pushState() {
  clearTimeout(pushTimer);
  pushTimer = setTimeout(() => {
    const chats = {};
    for (const uuid of Object.keys(data.friends)) {
      chats[uuid] = (data.chats[uuid] || []).slice(-60).map((m) => ({ id: m.id, from: m.from, text: m.text, at: m.at, status: m.status || 'sent' }));
    }
    api.pushState({
      me,
      online: sig.online,
      status: myStatus,
      shareServer,
      friends: friendList().map(({ uuid, name, online, status, server, unread, preview }) => ({ uuid, name, online, status, server, unread, preview })),
      incoming: Object.entries(data.incoming).map(([uuid, r]) => ({ uuid, name: r.name })),
      outgoing: Object.entries(data.outgoing).map(([uuid, r]) => ({ uuid, name: r.name })),
      chats,
      call: call && {
        state: call.state,
        dir: call.dir,
        uuid: call.uuid,
        name: call.name,
        reached: Boolean(call.reached),
        muted: call.muted,
        pov: Boolean(call.pov),
        theirPov: call.theirPov,
        reconnecting: Boolean(call.reconnecting),
        startedAt: call.startedAt || 0,
        relayed: call.route === 'relayed',
      },
      toast: lastToast,
      groups: Object.entries(data.groups || {}).map(([gid, g]) => ({
        gid,
        name: g.name,
        owner: g.owner,
        members: groupMembers(g),
        unread: g.unread || 0,
        chats: (g.chats || []).slice(-60).map((m) => ({ id: m.id, from: m.from === me?.uuid ? 'me' : m.from, name: m.name, text: m.text, at: m.at })),
      })),
      party: party && {
        leader: party.leader,
        members: Object.entries(party.members).map(([uuid, m]) => ({
          uuid,
          name: m.name,
          server: m.server || '',
          dim: m.dim || '',
          x: m.x, y: m.y, z: m.z,
          fresh: uuid === me?.uuid || Date.now() - (m.at || 0) < 10000,
        })),
      },
      partyInvite: partyInvite && Date.now() - partyInvite.at < 120000 ? { name: partyInvite.name } : null,
      cosmetics,
      emotes,
      now: Date.now(),
    });
  }, 50);
}

/** The fight coach's voice: reads an answer out loud ('' stops it). Prefers Windows' natural voices. */
function speak(text) {
  try {
    speechSynthesis.cancel();
    if (!text) return;
    const voices = speechSynthesis.getVoices().filter((v) => v.lang.startsWith('en'));
    const voice = voices.find((v) => /natural/i.test(v.name)) || voices.find((v) => /guy|david|mark/i.test(v.name)) || voices[0];
    const u = new SpeechSynthesisUtterance(text.slice(0, 1500));
    if (voice) u.voice = voice;
    u.rate = 1.05;
    speechSynthesis.speak(u);
  } catch { /* no voice */ }
}

function onAction(a) {
  const uuid = typeof a.uuid === 'string' ? a.uuid : '';
  switch (a.type) {
    case 'addFriend': addFriend(a.name); break;
    case 'acceptFriend': acceptFriend(uuid); break;
    case 'declineFriend': declineFriend(uuid); break;
    case 'cancelRequest': cancelRequest(uuid); break;
    case 'removeFriend': removeFriend(uuid); break;
    case 'send': sendChat(uuid, a.text); break;
    case 'retry': resend(uuid, String(a.id || '')); break;
    case 'read': markRead(uuid); break;
    case 'call': startCall(uuid); break;
    case 'accept': accept(); break;
    case 'decline': decline(); break;
    case 'hangup': if (call?.state === 'ringing' && call.dir === 'in') decline(); else hangup(); break;
    case 'mute': toggleMute(); break;
    case 'pov': togglePov(); break;
    case 'setCosmetics':
      if (a.cosmetics && typeof a.cosmetics === 'object') {
        const next = cleanCosmetics(a.cosmetics);
        const changed = JSON.stringify(next) !== JSON.stringify(myCosmetics);
        myCosmetics = next;
        // Changed what you wear: tell the UNK players around you right away, so they see it live.
        if (changed) {
          for (const [id, at] of Object.entries({ ...cosmeticsAskedAt, ...askedBy })) {
            if (Date.now() - at < 1800000) sendTo(id, { kind: 'cos', data: myCosmetics });
          }
        }
      }
      break;
    case 'setStatus': setMyStatus(String(a.status || '')); break;
    case 'speak': speak(String(a.text || '')); break;
    case 'ringtone': setRingtone(a); break;
    case 'groupCreate': createGroup(a.name, a.uuids); break;
    case 'groupAdd': addToGroup(String(a.gid || ''), uuid); break;
    case 'groupLeave': leaveGroup(String(a.gid || '')); break;
    case 'groupSend': sendGroup(String(a.gid || ''), a.text); break;
    case 'groupOpen': {
      const gid = String(a.gid || '');
      openGroup = data.groups[gid] ? gid : null;
      if (openGroup && data.groups[gid].unread) { data.groups[gid].unread = 0; save(); }
      break;
    }
    case 'partyInvite': partyInviteFriend(uuid); break;
    case 'partyAccept': partyAccept(); break;
    case 'partyDecline': partyInvite = null; pushState(); break;
    case 'partyLeave': partyLeave(); break;
    case 'partyKick': partyKick(uuid); break;
    case 'partyPos': partySetPos(a); break;
    case 'setServer': setMyServer(String(a.server || '')); break;
    case 'shareServer': setShareServer(a.on); break;
    case 'emote':
      if (COS_ID.test(a.id || '')) {
        for (const id of Array.isArray(a.uuids) ? a.uuids.slice(0, 24) : []) {
          if (UUID_OK.test(id) && id !== me?.uuid) sendTo(id, { kind: 'emote', id: a.id || '' });
        }
      }
      break;
    case 'cosmeticsQuery':
      for (const id of Array.isArray(a.uuids) ? a.uuids.slice(0, 16) : []) {
        if (UUID_OK.test(id) && id !== me?.uuid && Date.now() - (cosmeticsAskedAt[id] || 0) > 600000) {
          cosmeticsAskedAt[id] = Date.now();
          sendTo(id, { kind: 'cos-q' });
        }
      }
      break;
    default: break;
  }
}

/* ---------- Who am I ---------- */

async function refreshMe() {
  let next = null;
  try { next = await api.me(); } catch { next = null; }
  if (next) next = { name: next.name, uuid: next.uuid.replace(/-/g, '').toLowerCase() };
  const changed = (next?.uuid || null) !== (me?.uuid || null);
  me = next;
  $('#my-number').textContent = me ? `Your number: ${me.name}` : 'Sign in to UNK Client to get a number';
  if (!changed) return;
  if (call) endCall();
  openChat = null;
  showScreen('home');
  load();
  render();
  if (me) connect(PREFIX + me.uuid);
  else disconnect();
}

/** Every so often, ping friends we haven't heard from, so their online dots stay right. */
let lastSharedServer = '';
function presence() {
  if (!sig.online) return;
  // Left the game (the game stops reporting a server): tell friends.
  if (currentServer() !== lastSharedServer) {
    lastSharedServer = currentServer();
    if (shareServer && myStatus !== 'invisible') for (const uuid of Object.keys(data.friends)) sendTo(uuid, { kind: 'status' });
  }
  for (const uuid of Object.keys(data.friends)) {
    if (Date.now() - (seen[uuid] || 0) > PRESENCE_MS) sendTo(uuid, { kind: 'ping' });
  }
  render();
}

/* ---------- Wire up ---------- */

let big = false;

function init() {
  $('#add-form').onsubmit = (e) => {
    e.preventDefault();
    const name = $('#add-input').value.trim();
    if (!name) return;
    $('#add-input').value = '';
    addFriend(name);
  };
  $('#chat-form').onsubmit = (e) => {
    e.preventDefault();
    const text = $('#chat-input').value;
    $('#chat-input').value = '';
    if (openChat) sendChat(openChat, text);
  };
  $('#chat-back').onclick = closeChat;
  $('#chat-call').onclick = () => { if (openChat) startCall(openChat); };
  $('#chat-remove').onclick = () => { if (openChat && confirm(`Remove ${nameOf(openChat)} from friends?`)) removeFriend(openChat); };
  $('#presence').value = myStatus;
  $('#presence').onchange = (e) => setMyStatus(e.target.value);
  $('#accept-btn').onclick = accept;
  $('#decline-btn').onclick = decline;
  $('#cancel-btn').onclick = () => hangup('Cancelled.');
  $('#hangup-btn').onclick = () => hangup();
  $('#mute-btn').onclick = toggleMute;
  $('#pov-btn').onclick = togglePov;
  $('#hide-btn').onclick = () => api.hide();
  $('#size-btn').onclick = () => {
    big = !big;
    api.setBig(big);
    $('#size-btn').title = big ? 'Smaller' : 'Bigger video';
  };
  api.onShown?.(() => {
    if (openChat) markRead(openChat);
    if (!call && !openChat) $('#add-input').focus();
  });
  api.onAction?.(onAction);
  api.onPovFrame?.(onPovFrame);
  addEventListener('focus', () => { if (openChat) markRead(openChat); });
  addEventListener('beforeunload', () => { if (call) sendTo(call.uuid, { kind: 'hangup', id: call.id }); });
  addEventListener('keydown', (e) => {
    if (e.key === 'Escape') api.hide();
  });

  refreshMe();
  setInterval(refreshMe, 5000);
  setInterval(presence, PRESENCE_MS / 2);
  setInterval(pumpFrame, 1000 / FRAME_FPS);
}

init();

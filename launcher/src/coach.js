// Ask the Coach: an AI PvP coach (Claude) that reads your fight and answers questions about it.
// Uses each player's own Anthropic API key, stored encrypted on their PC (Electron safeStorage),
// so nobody's key ships inside UNK Client. Requests only go out when the player asks a question.
const { app, safeStorage } = require('electron');
const fs = require('fs');
const path = require('path');

const MODEL = 'claude-opus-5-5';
const MAX_TURNS = 20;
const MAX_TEXT = 2000;
const MAX_CONTEXT = 12000;

const SYSTEM = [
  'You are the UNK Client fight coach: a friendly, sharp Minecraft PvP coach, like a chess coach going over a game.',
  'You get data recorded from one of the player\'s fights (accuracy, hits, misses, crits, combos, reach, damage, a timeline of',
  'graded exchanges from Brilliant to Blunder) plus a few trends from recent fights. Base what you say on that data, and say',
  'which numbers you mean. Give concrete things to practise (W-tapping, strafing, jump-resets, crit timing, spacing, rod or',
  'block-hitting only when relevant). The server may use 1.8-style combat (no cooldown) or 1.9+ cooldown combat; if the data',
  'suggests one, coach for it. The player reads your answer in a small in-game window: plain text only, no markdown, no',
  'headings or tables, at most about 120 words unless they ask for more. Stay on Minecraft PvP and the player\'s improvement.',
].join(' ');

const keyFile = () => path.join(app.getPath('userData'), 'coach-key.bin');

function readKey() {
  try {
    const raw = fs.readFileSync(keyFile());
    return safeStorage.isEncryptionAvailable() ? safeStorage.decryptString(raw) : '';
  } catch {
    return '';
  }
}

/** Saves (or with an empty key, removes) the player's API key. */
function setKey(key) {
  const k = String(key || '').trim();
  try {
    if (!k) {
      fs.rmSync(keyFile(), { force: true });
      return { ok: true, hasKey: false };
    }
    if (!/^sk-ant-[A-Za-z0-9_-]{20,}$/.test(k)) return { error: "That doesn't look like an Anthropic API key (they start with sk-ant-)." };
    if (!safeStorage.isEncryptionAvailable()) return { error: "Windows can't store the key safely on this PC." };
    fs.writeFileSync(keyFile(), safeStorage.encryptString(k));
    client = null;
    return { ok: true, hasKey: true };
  } catch (err) {
    return { error: `Couldn't save the key: ${err.message}` };
  }
}

let client = null;
function getClient() {
  const key = readKey();
  if (!key) return null;
  if (!client) {
    const Anthropic = require('@anthropic-ai/sdk');
    client = new Anthropic({ apiKey: key, maxRetries: 1, timeout: 60000 });
  }
  return client;
}

/** body: { context, history: [{ role: 'user'|'assistant', text }], question } -> { answer } or { error } / { needKey }. */
async function ask(body) {
  if (body?.check) return { hasKey: Boolean(readKey()) };
  let anthropic;
  try {
    anthropic = getClient();
  } catch {
    return { error: 'The coach is missing from this UNK Client build. Update UNK Client.' };
  }
  if (!anthropic) return { needKey: true };

  const context = String(body?.context || '').slice(0, MAX_CONTEXT);
  const question = String(body?.question || '').trim().slice(0, MAX_TEXT);
  if (!question) return { error: 'Type a question first.' };
  const messages = [];
  const history = Array.isArray(body?.history) ? body.history.slice(-MAX_TURNS) : [];
  for (const h of history) {
    const role = h?.role === 'assistant' ? 'assistant' : 'user';
    const text = String(h?.text || '').slice(0, MAX_TEXT);
    if (!text) continue;
    if (!messages.length && role !== 'user') continue; // must start with the player
    messages.push({ role, content: text });
  }
  // The fight data rides on the first message, so every question is about this fight.
  const first = `Here is my fight data:\n${context}`;
  if (messages.length) messages[0] = { role: 'user', content: `${first}\n\n${messages[0].content}` };
  messages.push({ role: 'user', content: messages.length ? question : `${first}\n\n${question}` });

  try {
    const response = await anthropic.beta.messages.create({
      model: MODEL,
      max_tokens: 16000,
      betas: ['server-side-fallback-2026-07-01'],
      fallbacks: 'default',
      output_config: { effort: 'low' },
      system: SYSTEM,
      messages,
    });
    if (response.stop_reason === 'refusal') return { error: "The coach can't help with that one. Ask about your fight." };
    const answer = response.content.filter((b) => b.type === 'text').map((b) => b.text).join('\n').trim();
    return answer ? { answer } : { error: 'The coach had nothing to say. Try asking another way.' };
  } catch (err) {
    const Anthropic = require('@anthropic-ai/sdk');
    if (err instanceof Anthropic.AuthenticationError) return { needKey: true, error: 'Your API key was rejected. Paste a new one.' };
    if (err instanceof Anthropic.PermissionDeniedError) return { error: "Your API key can't use this model. Check your Anthropic account." };
    if (err instanceof Anthropic.RateLimitError) return { error: 'Too many questions too fast, or your account is out of credit. Wait a bit.' };
    if (err instanceof Anthropic.APIConnectionError) return { error: "Couldn't reach Anthropic. Check your internet." };
    if (err instanceof Anthropic.APIError) return { error: `Anthropic error ${err.status ?? ''}. Try again.`.replace('  ', ' ') };
    return { error: `Something went wrong: ${err.message}` };
  }
}

/*
 * Talk to the coach: Windows' built-in speech recognizer (offline, free) listens once through the
 * default microphone and returns what you said. Nothing is recorded or kept.
 */
const LISTEN_SCRIPT = `
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
try {
  Add-Type -AssemblyName System.Speech
  $r = New-Object System.Speech.Recognition.SpeechRecognitionEngine
  $r.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
  $r.SetInputToDefaultAudioDevice()
  $r.InitialSilenceTimeout = [TimeSpan]::FromSeconds(6)
  $r.EndSilenceTimeout = [TimeSpan]::FromSeconds(1.2)
  $r.BabbleTimeout = [TimeSpan]::FromSeconds(6)
  $res = $r.Recognize([TimeSpan]::FromSeconds(12))
  $r.Dispose()
  if ($res -and $res.Text) { [Console]::Out.Write('OK:' + $res.Text) } else { [Console]::Out.Write('NONE:') }
} catch { [Console]::Out.Write('ERR:' + $_.Exception.Message) }
`;

let listening = null;
function listen() {
  if (listening) return listening;
  const { execFile } = require('child_process');
  const encoded = Buffer.from(LISTEN_SCRIPT, 'utf16le').toString('base64');
  listening = new Promise((resolve) => {
    execFile('powershell.exe', ['-NoProfile', '-NonInteractive', '-EncodedCommand', encoded],
      { windowsHide: true, timeout: 30000, encoding: 'utf8' }, (err, stdout) => {
        listening = null;
        const raw = String(stdout || '');
        const at = raw.search(/(OK|NONE|ERR):/);
        const out = at >= 0 ? raw.slice(at) : '';
        if (out.startsWith('OK:')) return resolve({ text: out.slice(3).trim().slice(0, MAX_TEXT) });
        if (out.startsWith('NONE:')) return resolve({ error: "Didn't catch that. Click Talk and speak right away." });
        if (out.startsWith('ERR:')) return resolve({ error: /audio|device|microphone/i.test(out) ? 'No microphone found.' : `Speech didn't work: ${out.slice(4, 120)}` });
        return resolve({ error: err?.killed ? 'Stopped listening.' : "Speech recognition isn't available on this PC." });
      });
  });
  return listening;
}

module.exports = { ask, setKey, listen };

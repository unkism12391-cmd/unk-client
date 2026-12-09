const { BrowserWindow, safeStorage } = require('electron');
const { Auth, lexicon } = require('msmc');
const config = require('./config');

const REDIRECT = 'http://localhost';

function auth() {
  return new Auth({ client_id: config.azureClientId, redirect: REDIRECT, prompt: 'select_account' });
}

function isConfigured() {
  return Boolean(config.azureClientId);
}

/** Shows Microsoft's sign-in page and catches the redirect, because nothing is running at http://localhost to load it. */
function getAuthCode(link) {
  return new Promise((resolve, reject) => {
    const win = new BrowserWindow({
      width: 520,
      height: 680,
      title: 'Sign in',
      autoHideMenuBar: true,
      backgroundColor: '#ffffff',
      webPreferences: { contextIsolation: true, sandbox: true },
    });
    let finished = false;

    const catchRedirect = (event, url) => {
      if (!url.startsWith(REDIRECT)) return;
      event.preventDefault();
      finished = true;
      const params = new URL(url).searchParams;
      const code = params.get('code');
      win.close();
      if (code) resolve(code);
      else reject(new Error(params.get('error_description') || 'Microsoft refused the sign-in'));
    };

    win.webContents.on('will-redirect', catchRedirect);
    win.webContents.on('will-navigate', catchRedirect);
    win.on('closed', () => {
      if (!finished) reject(new Error('Sign-in window closed'));
    });
    win.loadURL(link);
  });
}

/** msmc throws bare codes or { response, ts } objects, so this turns them into errors worth showing to a player. */
function explain(err) {
  if (err instanceof Error) return err;
  const code = typeof err === 'string' ? err : err.ts;
  if (code === 'error.auth.minecraft.login' && err.response?.status === 403) {
    return new Error("Mojang hasn't approved UNK Client yet");
  }
  return new Error(lexicon.getCode(code) || code);
}

async function guarded(work) {
  try {
    return await work();
  } catch (err) {
    throw explain(err);
  }
}

/** The refresh token is stored encrypted, never as plain text. */
function login() {
  return guarded(async () => {
    const manager = auth();
    const xbox = await manager.login(await getAuthCode(manager.createLink()));
    const minecraft = await xbox.getMinecraft();
    return {
      name: minecraft.profile.name,
      uuid: minecraft.profile.id,
      token: safeStorage.encryptString(xbox.save()).toString('base64'),
    };
  });
}

function launchAuth(account) {
  return guarded(async () => {
    const refreshToken = safeStorage.decryptString(Buffer.from(account.token, 'base64'));
    const xbox = await auth().refresh(refreshToken);
    const minecraft = await xbox.getMinecraft();
    return minecraft.mclc();
  });
}

module.exports = { isConfigured, login, launchAuth, getAuthCode, auth };

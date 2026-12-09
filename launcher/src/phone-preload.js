const { contextBridge, ipcRenderer } = require('electron');

const invoke = (channel) => (...args) => ipcRenderer.invoke(channel, ...args);

contextBridge.exposeInMainWorld('unkPhone', {
  me: invoke('phone:me'),
  lookup: invoke('phone:lookup'),
  profile: invoke('phone:profile'),
  skin: invoke('skin:get'),
  hasGame: invoke('phone:hasGame'),
  show: invoke('phone:show'),
  hide: invoke('phone:hide'),
  setBig: invoke('phone:big'),
  onShown: (handler) => ipcRenderer.on('phone:shown', () => handler()),
  // For the UNK mod in Minecraft: what the phone shows, actions it asks for, and the friend's POV frames.
  pushState: (state) => ipcRenderer.send('phone:state', state),
  pushFrame: (bytes) => ipcRenderer.send('phone:frame', bytes),
  framesWanted: invoke('phone:framesWanted'),
  onAction: (handler) => ipcRenderer.on('phone:action', (_, action) => handler(action)),
  onPovFrame: (handler) => ipcRenderer.on('phone:povFrame', (_, bytes) => handler(bytes)),
});

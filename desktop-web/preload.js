const { contextBridge, ipcRenderer } = require('electron');
const inv = (c) => (...a) => ipcRenderer.invoke(c, ...a);
contextBridge.exposeInMainWorld('tauDesk', {
  platform: 'win',
  usage: inv('usage'), usageReset: inv('usageReset'),
  settings: inv('settings'), setSettings: inv('setSettings'),
  info: inv('info'), openMail: inv('mail'),
  rules: inv('rules'), rulesSet: inv('rulesSet'), cdSet: inv('cdSet'),
  blockDone: inv('blockDone'), blockLeave: inv('blockLeave'),
  logGet: inv('logGet'), logOpen: inv('logOpen'),
  updCheck: inv('updCheck'), updInstall: inv('updInstall'),
  onUpd: (f) => ipcRenderer.on('upd', (_e, o) => f(o)),
  fullscreen: inv('fullscreen'),
  linkInfo: inv('linkInfo'), linkCreate: inv('linkCreate'), linkUnlink: inv('linkUnlink'), linkRelay: inv('linkRelay'),
  onLink: (f) => ipcRenderer.on('link', (_e, o) => f(o)),
});

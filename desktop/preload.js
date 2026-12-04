const { contextBridge, ipcRenderer } = require('electron');
const call = (c, ...a) => ipcRenderer.invoke(c, ...a);
contextBridge.exposeInMainWorld('tauDesk', {
  licStatus: () => call('lic:status'),
  licActivate: (t) => call('lic:activate', t),
  usage: () => call('usage:get'),
  usageReset: () => call('usage:reset'),
  settings: () => call('set:get'),
  setSettings: (s) => call('set:put', s),
  info: () => call('info'),
  openMail: () => call('mail'),
  fullscreen: (on) => call('fs', !!on),
  platform: process.platform,
});

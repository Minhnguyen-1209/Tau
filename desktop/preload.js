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
  rules: () => call('rules:get'),
  rulesSet: (r) => call('rules:set', r),
  cdSet: (v) => call('cd:set', v),
  blockDone: (p) => call('block:done', p),
  blockLeave: (p) => call('block:leave', p),
  onPill: (f) => ipcRenderer.on('pill', (_e, t) => f(t)),
  updCheck: () => call('upd:check'),
  updInstall: () => call('upd:install'),
  onUpd: (f) => ipcRenderer.on('upd', (_e, o) => f(o)),
  platform: process.platform,
});

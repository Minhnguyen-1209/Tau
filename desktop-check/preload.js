const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('chk', {
  run: () => ipcRenderer.invoke('run'),
  openWeb: () => ipcRenderer.invoke('web'),
  noGpu: () => ipcRenderer.invoke('nogpu'),
  copy: (t) => ipcRenderer.invoke('copy', t),
  openDir: () => ipcRenderer.invoke('dir'),
});

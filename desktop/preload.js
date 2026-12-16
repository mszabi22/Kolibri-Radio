const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('radio', {
  cachedStations: () => ipcRenderer.invoke('stations:cached'),
  fetchStations: () => ipcRenderer.invoke('stations:fetch'),
  proxyPort: () => ipcRenderer.invoke('proxy:port'),
  loadStore: () => ipcRenderer.invoke('store:load'),
  saveStore: (d) => ipcRenderer.invoke('store:save', d),
  exportSettings: (d) => ipcRenderer.invoke('settings:export', d),
  importSettings: () => ipcRenderer.invoke('settings:import'),
  onTitle: (cb) => ipcRenderer.on('icy', (_e, t) => cb(t))
});

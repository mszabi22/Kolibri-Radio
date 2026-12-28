const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('radio', {
  cachedStations: () => ipcRenderer.invoke('stations:cached'),
  fetchStations: () => ipcRenderer.invoke('stations:fetch'),
  proxyPort: () => ipcRenderer.invoke('proxy:port'),
  loadStore: () => ipcRenderer.invoke('store:load'),
  saveStore: (d) => ipcRenderer.invoke('store:save', d),
  exportSettings: (d) => ipcRenderer.invoke('settings:export', d),
  importSettings: () => ipcRenderer.invoke('settings:import'),
  getWeather: (city) => ipcRenderer.invoke('weather:get', city),
  getForecast: (city) => ipcRenderer.invoke('weather:forecast', city),
  setAlarm: (a) => ipcRenderer.send('alarm:set', a),
  getAutostart: () => ipcRenderer.invoke('autostart:get'),
  setAutostart: (on) => ipcRenderer.invoke('autostart:set', on),
  onAlarm: (cb) => ipcRenderer.on('alarm', (_e, p) => cb(p)),
  checkUpdate: () => ipcRenderer.invoke('update:check'),
  installUpdate: () => ipcRenderer.invoke('update:install'),
  onUpdateProgress: (cb) => ipcRenderer.on('update:progress', (_e, p) => cb(p)),
  appInfo: () => ipcRenderer.invoke('app:info'),
  reportState: (s) => ipcRenderer.send('player:state', s),
  onCommand: (cb) => ipcRenderer.on('cmd', (_e, c) => cb(c)),
  onTitle: (cb) => ipcRenderer.on('icy', (_e, t) => cb(t))
});

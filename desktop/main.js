const { app, BrowserWindow, ipcMain, protocol, net, shell, Tray, Menu, powerMonitor, nativeImage } = require('electron');
const path = require('path'), fs = require('fs'), { pathToFileURL } = require('url');
const license = require('./lib/license'), { Usage } = require('./lib/usage'), { fetchCfg } = require('./lib/remote');

const OWNER = 'Nguyễn Tuấn Minh', EMAIL = 'ripminh1209@gmail.com', YEAR = '2026';
protocol.registerSchemesAsPrivileged([{ scheme: 'tau', privileges: { standard: true, secure: true, supportFetchAPI: true } }]);

let win = null, tray = null, quitting = false, usage = null, store = {}, storeFile = '';
const load = () => { try { store = JSON.parse(fs.readFileSync(storeFile, 'utf8')); } catch (e) { store = {}; } };
const save = () => { try { fs.mkdirSync(path.dirname(storeFile), { recursive: true }); fs.writeFileSync(storeFile, JSON.stringify(store)); } catch (e) {} };
const settings = () => Object.assign({ autostart: false, tray: true }, store.settings || {});

async function refreshCfg(force) {
  if (!force && Date.now() - (store.cfgAt || 0) < 3600000) return;
  const c = await fetchCfg();
  if (c) { store.cfg = c; store.cfgAt = Date.now(); save(); }
}
const revoked = () => ((store.cfg && store.cfg.revoked) || []).map(Number);
function licStatus() {
  const st = license.status({ token: store.token, seen: store.seen }, revoked());
  const now = Date.now();
  if (st.s !== 'clock' && now > (store.seen || 0)) { store.seen = now; save(); }
  return st;
}

function serve() {
  const root = __dirname;
  protocol.handle('tau', (req) => {
    let p = decodeURIComponent(new URL(req.url).pathname);
    if (p === '/' || p === '') p = '/shell/index.html';
    const f = path.resolve(root, '.' + p);
    if (!(f.startsWith(path.join(root, 'shell') + path.sep) || f.startsWith(path.join(root, 'pages') + path.sep))) return new Response('no', { status: 403 });
    return net.fetch(pathToFileURL(f).toString());
  });
}

function createWindow() {
  win = new BrowserWindow({
    width: 1180, height: 760, minWidth: 820, minHeight: 560, title: 'Tau', backgroundColor: '#FAF5F0', autoHideMenuBar: true,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true, nodeIntegration: false },
  });
  win.setMenuBarVisibility(false);
  win.loadURL('tau://app/shell/index.html');
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https?:/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.on('close', (e) => { if (!quitting && settings().tray && tray) { e.preventDefault(); win.hide(); } });
}

function makeTray() {
  try {
    tray = new Tray(nativeImage.createFromPath(path.join(__dirname, 'icon.png')).resize({ width: 16, height: 16 }));
    tray.setToolTip('Tau (đang đo thời gian dùng máy tính)');
    tray.setContextMenu(Menu.buildFromTemplate([
      { label: 'Mở Tau', click: () => { win.show(); win.focus(); } },
      { label: 'Thoát hẳn', click: () => { quitting = true; app.quit(); } },
    ]));
    tray.on('click', () => { win.show(); win.focus(); });
  } catch (e) { tray = null; }
}

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { if (win) { win.show(); win.focus(); } });
  app.whenReady().then(async () => {
    storeFile = path.join(app.getPath('userData'), 'tau.json'); load();
    serve();
    usage = new Usage(path.join(app.getPath('userData'), 'usage.json'), () => { try { return powerMonitor.getSystemIdleTime(); } catch (e) { return 0; } });
    if (process.env.TAU_FAKE) {
      const k = (o) => { const d = new Date(Date.now() - o * 86400000); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };
      for (let i = 0; i < 7; i++) usage.data.days[k(i)] = { chrome: 4000 + i * 300, Code: 5000 - i * 200, Discord: 1200 + i * 90, WINWORD: 800 };
    }
    ipcMain.handle('lic:status', () => licStatus());
    ipcMain.handle('lic:activate', async (_e, t) => {
      await refreshCfg(true);
      const old = store.token; store.token = String(t || '').trim();
      const st = licStatus();
      if (st.s !== 'ok') store.token = old; save();
      return st;
    });
    ipcMain.handle('usage:get', () => ({ supported: process.platform === 'win32' || !!process.env.TAU_FAKE, ...usage.summary() }));
    ipcMain.handle('usage:reset', () => { usage.data = { days: {} }; usage.save(); return true; });
    ipcMain.handle('set:get', () => settings());
    ipcMain.handle('set:put', (_e, s) => {
      store.settings = Object.assign(settings(), { autostart: !!s.autostart, tray: !!s.tray }); save();
      try { app.setLoginItemSettings({ openAtLogin: store.settings.autostart }); } catch (e) {}
      return store.settings;
    });
    ipcMain.handle('info', () => ({ version: app.getVersion(), owner: OWNER, email: EMAIL, year: YEAR, cfg: store.cfg || {}, status: licStatus() }));
    ipcMain.handle('mail', () => shell.openExternal('mailto:' + EMAIL));
    ipcMain.handle('fs', (_e, on) => { if (win) win.setFullScreen(on); return true; });
    createWindow(); makeTray();
    usage.start();
    refreshCfg(false).then(() => win && win.webContents.send('cfg'));
    setInterval(() => refreshCfg(true), 3600000);
  });
  app.on('before-quit', () => { quitting = true; if (usage) usage.stop(); });
  app.on('window-all-closed', () => { if (!settings().tray || !tray) app.quit(); });
}

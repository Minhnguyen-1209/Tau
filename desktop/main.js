const { app, BrowserWindow, ipcMain, protocol, net, shell, Tray, Menu, powerMonitor, nativeImage } = require('electron');
const { execFile } = require('child_process');
const path = require('path'), fs = require('fs'), { pathToFileURL } = require('url');
const updater = require('./lib/updater'), license = require('./lib/license'), { Usage } = require('./lib/usage'), { fetchCfg } = require('./lib/remote');

const { dialog } = require('electron');
let logFile = '';
function log(...a) {
  try {
    const line = new Date().toISOString() + ' ' + a.map((x) => (x && x.stack) || String(x)).join(' ') + '\n';
    if (!logFile) logFile = path.join(app.getPath('userData'), 'tau-log.txt');
    fs.mkdirSync(path.dirname(logFile), { recursive: true });
    fs.appendFileSync(logFile, line);
    try { const st = fs.statSync(logFile); if (st.size > 200000) fs.writeFileSync(logFile, fs.readFileSync(logFile, 'utf8').slice(-80000)); } catch (e) {}
  } catch (e) {}
}
process.on('uncaughtException', (e) => { log('uncaughtException', e); });
process.on('unhandledRejection', (e) => { log('unhandledRejection', e); });
const OWNER = 'Nguyễn Tuấn Minh', EMAIL = 'ripminh1209@gmail.com', YEAR = '2026';
// Bảng kiểu dự phòng (độ ưu tiên 0): phòng khi bảng kiểu mặc định của trình duyệt không được nạp trên một số máy Windows
const UA_FALLBACK = ':where(html,address,blockquote,center,dialog,div,figure,figcaption,footer,form,header,hr,legend,main,p,pre,article,aside,h1,h2,h3,h4,h5,h6,hgroup,nav,section,dd,dl,dt,menu,ol,ul,details,summary,fieldset,optgroup,body){display:block}'
  + ':where(head,link,meta,script,style,title,template,area,base,datalist,noembed,noframes,param,rp,[hidden]){display:none}'
  + ':where(li){display:list-item}:where(table){display:table}:where(caption){display:table-caption}:where(colgroup){display:table-column-group}:where(col){display:table-column}:where(thead){display:table-header-group}:where(tbody){display:table-row-group}:where(tfoot){display:table-footer-group}:where(tr){display:table-row}:where(td,th){display:table-cell}'
  + ':where(input,button,select,textarea,img,iframe,canvas,svg,label,span,a,b,i,em,strong,small,code,kbd){display:inline}:where(input,button,select,textarea,img,iframe,canvas,svg){display:inline-block}'
  + ':where(h1){font-size:2em;margin:.67em 0}:where(h2){font-size:1.5em;margin:.83em 0}:where(h3){font-size:1.17em;margin:1em 0}:where(h4){margin:1.33em 0}:where(h5){font-size:.83em;margin:1.67em 0}:where(h6){font-size:.67em;margin:2.33em 0}'
  + ':where(h1,h2,h3,h4,h5,h6,b,strong,th){font-weight:bold}:where(i,em,cite,var,address){font-style:italic}:where(p,blockquote,ul,ol,dl,pre){margin-block:1em}:where(ul,ol){padding-inline-start:40px}:where(ul){list-style-type:disc}:where(ol){list-style-type:decimal}'
  + ':where(pre,code,kbd,samp,tt){font-family:monospace}:where(pre){white-space:pre}:where(small){font-size:smaller}:where(td,th){padding:1px}:where(body){margin:8px}';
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

// ---- Chặn chương trình & giới hạn thời gian (do chính người dùng đặt, hiển thị rõ ràng) ----
// Giống bản điện thoại: hết giới hạn thì chờ N giây, sau đó được dùng M giây thực tế rồi lại phải chờ, có đếm số lần mở.
const PROTECT = new Set(['explorer', 'tau', 'electron', 'winlogon', 'csrss', 'dwm', 'svchost', 'lsass', 'services', 'system', 'searchhost', 'shellexperiencehost', 'startmenuexperiencehost', 'textinputhost', 'sihost', 'taskmgr', 'logonui', 'fontdrvhost', 'wininit', 'ctfmon', 'applicationframehost']);
const NAME_OK = /^[\w .\-]{1,60}$/;
const todayKey = () => require('./lib/usage').dayKey();
const rules = () => (store.rules || []).filter((r) => r && NAME_OK.test(r.p) && !PROTECT.has(String(r.p).toLowerCase()));
const cd = () => Object.assign({ wait: 15, open: 60 }, store.cd || {});
const opensOf = (p) => (((store.opens || {})[todayKey()]) || {})[String(p).toLowerCase()] || 0;
const nm = (n) => n.charAt(0).toUpperCase() + n.slice(1);
let blockWin = null, pillWin = null, warned = {}, gates = {}, lastTickAt = 0, pillName = '';

function minimizeAll() {
  if (process.platform !== 'win32') return;
  execFile('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', '(New-Object -ComObject Shell.Application).MinimizeAll()'], { windowsHide: true }, () => {});
}
function pill(text) {
  if (!text) { if (pillWin) pillWin.hide(); return; }
  if (!pillWin) {
    pillWin = new BrowserWindow({ width: 230, height: 46, x: 20, y: 20, frame: false, transparent: true, alwaysOnTop: true, skipTaskbar: true, focusable: false, resizable: false, hasShadow: false, show: false, webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true } });
    pillWin.setIgnoreMouseEvents(true);
    pillWin.setAlwaysOnTop(true, 'screen-saver');
    pillWin.loadURL('tau://app/shell/pill.html');
    pillWin.on('closed', () => { pillWin = null; });
    pillWin.webContents.once('did-finish-load', () => { pillWin && pillWin.webContents.send('pill', text); pillWin && pillWin.showInactive(); });
    return;
  }
  try { const w = Math.min(560, Math.max(160, Math.round(text.length * 8.4 + 52))); const b0 = pillWin.getBounds(); if (Math.abs(b0.width - w) > 4) pillWin.setBounds({ x: b0.x, y: b0.y, width: w, height: 46 }); } catch (e) {}
  pillWin.webContents.send('pill', text);
  if (!pillWin.isVisible()) pillWin.showInactive();
}
const fmt = (s) => { s = Math.max(0, Math.round(s)); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60); return h ? h + 'g ' + m + 'p' : m + ' phút'; };

function enforce(name) {
  const now = Date.now(); const dt = lastTickAt ? Math.min(Math.max((now - lastTickAt) / 1000, 0), 5) : 0; lastTickAt = now;
  if (blockWin) return;
  if (!name || PROTECT.has(name.toLowerCase())) { pill(''); pillName = ''; return; }
  const r = rules().find((x) => String(x.p).toLowerCase() === name.toLowerCase());
  if (!r || licStatus().s !== 'ok') { pill(''); pillName = ''; return; }
  const key = name.toLowerCase(), g = (gates[key] = gates[key] || { unLeft: 0 });
  const used = usage.todaySec(name), restricted = r.min === 0 || used >= r.min * 60;
  if (!restricted) {
    const left = r.min * 60 - used;
    pill(nm(name) + ' · ' + fmt(used) + ' / ' + r.min + 'p'); pillName = name;
    const wk = todayKey() + key;
    if (left <= 300 && !warned[wk]) { warned[wk] = 1; try { new (require('electron').Notification)({ title: 'Sắp hết giờ', body: nm(name) + ': còn khoảng ' + Math.ceil(left / 60) + ' phút trong giới hạn hôm nay.' }).show(); } catch (e) {} }
    return;
  }
  if (g.unLeft > 0) {
    g.unLeft -= dt;
    if (g.unLeft > 0) { pill(nm(name) + ' · đã dùng ' + fmt(used) + ' · còn ' + Math.ceil(g.unLeft) + 's'); pillName = name; return; }
    g.unLeft = 0;
  }
  pill(''); openBlock(name, r.min === 0 ? 'always' : 'limit', r.min, used);
}
function openBlock(name, why, min, used) {
  const c = cd();
  blockWin = new BrowserWindow({ fullscreen: true, frame: false, alwaysOnTop: true, skipTaskbar: true, backgroundColor: '#FAF5F0', title: 'Tau', webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true } });
  blockWin.setAlwaysOnTop(true, 'screen-saver');
  blockWin.loadURL('tau://app/shell/block.html?p=' + encodeURIComponent(name) + '&why=' + why + '&min=' + min + '&wait=' + c.wait + '&open=' + c.open + '&n=' + opensOf(name) + '&used=' + Math.round(used));
  blockWin.on('closed', () => { blockWin = null; lastTickAt = 0; });
}

const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.json': 'application/json', '.png': 'image/png', '.jpg': 'image/jpeg', '.svg': 'image/svg+xml', '.ico': 'image/x-icon', '.woff2': 'font/woff2', '.mp3': 'audio/mpeg', '.wav': 'audio/wav' };
function serve() {
  const root = __dirname;
  protocol.handle('tau', async (req) => {
    try {
      let p = decodeURIComponent(new URL(req.url).pathname);
      if (p === '/' || p === '') p = '/shell/index.html';
      const f = path.resolve(root, '.' + p);
      const ok = f.startsWith(path.join(root, 'shell') + path.sep) || f.startsWith(path.join(root, 'pages') + path.sep);
      if (!ok) return new Response('forbidden', { status: 403 });
      const buf = await fs.promises.readFile(f);
      const ext = path.extname(f).toLowerCase();
      let body = buf;
      if (ext === '.html') {
        // Phòng khi bảng kiểu mặc định của trình duyệt không áp dụng: không bao giờ hiện chữ của style/script ra màn hình
        body = Buffer.from(buf.toString('utf8').replace(/<head>/i, '<head><style>' + UA_FALLBACK + '</style>'), 'utf8');
      }
      return new Response(body, { headers: { 'content-type': MIME[ext] || 'application/octet-stream', 'x-content-type-options': 'nosniff' } });
    } catch (e) {
      log('serve error', req.url, e);
      return new Response('not found', { status: 404 });
    }
  });
}

function createWindow() {
  win = new BrowserWindow({
    width: 1180, height: 760, minWidth: 820, minHeight: 560, title: 'Tau', backgroundColor: '#FAF5F0', autoHideMenuBar: true,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true, nodeIntegration: false },
  });
  win.setMenuBarVisibility(false);
  win.webContents.on('did-fail-load', (_e, code, desc, url) => {
    log('did-fail-load', code, desc, url);
    const msg = encodeURIComponent('<meta charset="utf-8"><body style="font:15px Segoe UI;padding:30px;background:#FBF4E8;color:#573D2D"><h2>Tau không tải được giao diện</h2><p>Lỗi: ' + desc + ' (' + code + ')<br>' + url + '</p><p>Nhật ký lỗi: ' + (logFile || '') + '</p><p>Hãy gửi nội dung tệp nhật ký cho chủ sở hữu: ' + EMAIL + '</p>');
    win.loadURL('data:text/html;charset=utf-8,' + msg);
  });
  win.webContents.on('render-process-gone', (_e, d) => log('render-process-gone', JSON.stringify(d)));
  win.webContents.on('console-message', (_e, level, m) => { if (level >= 2) log('shell console', m); });
  win.webContents.on('preload-error', (_e, p, err) => log('preload-error', p, String(err)));
  win.webContents.on('did-finish-load', () => {
    setTimeout(async () => {
      try {
        const r = await win.webContents.executeJavaScript('JSON.stringify({n:document.body?document.body.children.length:-1,t:typeof window.tauDesk,u:location.href,hd:getComputedStyle(document.head).display,ua:navigator.userAgent})');
        log('page check', r);
        const o = JSON.parse(r);
        if (o.n < 3 && !/^file:/.test(o.u)) { log('trang trống, thử tải trực tiếp từ tệp'); win.loadFile(path.join(__dirname, 'shell', 'index.html')); }
      } catch (e) { log('page check lỗi', String(e)); }
    }, 1500);
  });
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
   try {
    storeFile = path.join(app.getPath('userData'), 'tau.json'); load();
    log('khởi động', app.getVersion(), 'build', updater.buildNumber(), process.platform, process.versions.electron, 'portable=' + (process.env.PORTABLE_EXECUTABLE_FILE || 'không'));
    serve();
    usage = new Usage(path.join(app.getPath('userData'), 'usage.json'), () => { try { return powerMonitor.getSystemIdleTime(); } catch (e) { return 0; } });
    if (process.env.TAU_FAKE) {
      const k = (o) => { const d = new Date(Date.now() - o * 86400000); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };
      for (let i = 0; i < 7; i++) usage.data.days[k(i)] = { chrome: 4000 + i * 300, Code: 5000 - i * 200, Discord: 1200 + i * 90, WINWORD: 800 };
    }
    ipcMain.handle('rules:get', () => ({ rules: rules(), known: usage.known(), used: Object.fromEntries(rules().map((r) => [r.p, Math.round(usage.todaySec(r.p))])), opens: Object.fromEntries(rules().map((r) => [r.p, opensOf(r.p)])), cd: cd(), supported: process.platform === 'win32' || !!process.env.TAU_FAKE }));
    ipcMain.handle('rules:set', (_e, list) => {
      const seen = new Set(); const out = [];
      for (const r of Array.isArray(list) ? list : []) {
        const p = String((r && r.p) || '').trim(), key = p.toLowerCase(), min = Math.max(0, Math.min(1440, parseInt(r && r.min, 10) || 0));
        if (!NAME_OK.test(p) || PROTECT.has(key) || seen.has(key)) continue;
        seen.add(key); out.push({ p, min });
      }
      store.rules = out; save(); return out;
    });
    ipcMain.handle('cd:set', (_e, v) => {
      store.cd = { wait: Math.max(5, Math.min(600, parseInt(v && v.wait, 10) || 15)), open: Math.max(10, Math.min(3600, parseInt(v && v.open, 10) || 60)) };
      save(); return store.cd;
    });
    ipcMain.handle('block:done', (_e, p) => {
      const k = todayKey(), key = String(p).toLowerCase(); store.opens = store.opens || {};
      for (const d of Object.keys(store.opens)) if (d !== k) delete store.opens[d];
      const o = (store.opens[k] = store.opens[k] || {}); o[key] = (o[key] || 0) + 1; save();
      gates[key] = { unLeft: cd().open };
      if (blockWin) blockWin.close(); return true;
    });
    ipcMain.handle('block:leave', (_e, p) => { gates[String(p).toLowerCase()] = { unLeft: 0 }; if (blockWin) blockWin.close(); minimizeAll(); return true; });
    let upd = null;
    const sendUpd = (o) => { if (win && !win.isDestroyed()) win.webContents.send('upd', o); };
    const doCheck = async () => { try { upd = await updater.check(); } catch (e) { upd = { error: String(e.message || e) }; } sendUpd(upd); return upd; };
    ipcMain.handle('upd:check', () => doCheck());
    ipcMain.handle('upd:install', async () => {
      try {
        if (!upd || !upd.available || !upd.canInstall) return { ok: false, msg: 'Không có bản mới hoặc không cài tự động được.' };
        const tmp = await updater.download(upd.latest, (p) => sendUpd({ progress: p }));
        if (process.env.TAU_UPDATE_DRYRUN) return { ok: true, dry: tmp };
        if (updater.installAndRestart(tmp)) { quitting = true; setTimeout(() => app.quit(), 300); }
        return { ok: true };
      } catch (e) { return { ok: false, msg: String(e.message || e) }; }
    });
    setTimeout(doCheck, 4000); setInterval(doCheck, 3 * 3600000);
    ipcMain.handle('log:get', () => { try { return fs.readFileSync(logFile || path.join(app.getPath('userData'), 'tau-log.txt'), 'utf8').slice(-6000); } catch (e) { return ''; } });
    ipcMain.handle('log:open', () => { try { shell.showItemInFolder(logFile || path.join(app.getPath('userData'), 'tau-log.txt')); } catch (e) {} return true; });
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
    ipcMain.handle('info', () => ({ version: app.getVersion() + (updater.buildNumber() ? '.' + updater.buildNumber() : ''), owner: OWNER, email: EMAIL, year: YEAR, cfg: store.cfg || {}, status: licStatus() }));
    ipcMain.handle('mail', () => shell.openExternal('mailto:' + EMAIL));
    ipcMain.handle('fs', (_e, on) => { if (win) win.setFullScreen(on); return true; });
    createWindow(); makeTray();
    usage.onErr = (e) => log('usage', e);
    usage.onFg = enforce;
    if (process.env.TAU_FAKE_FG) setInterval(() => usage.tick(process.env.TAU_FAKE_FG), 1000);
    usage.start();
    refreshCfg(false).then(() => win && win.webContents.send('cfg'));
    setInterval(() => refreshCfg(true), 3600000);
   } catch (e) { log('lỗi khởi động', e); try { dialog.showErrorBox('Tau không khởi động được', String((e && e.stack) || e) + '\n\nNhật ký: ' + logFile); } catch (e2) {} }
  });
  app.on('before-quit', () => { quitting = true; if (usage) usage.stop(); });
  app.on('window-all-closed', () => { if (!settings().tray || !tray) app.quit(); });
}

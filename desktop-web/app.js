// Tau cho Windows: giao diện web (dùng chung với Android) + đo thời gian dùng chương trình + chặn/giới hạn + khay hệ thống.
// Mọi dữ liệu lưu trên máy này. Chỉ ghi TÊN chương trình đang ở trước và số giây.
const { app, BrowserWindow, shell, Menu, Tray, ipcMain, nativeImage, powerMonitor, Notification } = require('electron');
const path = require('path'), fs = require('fs');
const { pathToFileURL } = require('url');
const { spawn } = require('child_process');
const { Usage } = require('./lib/usage');
const updater = require('./lib/updater');
const { Link } = require('./lib/link');

app.setPath('userData', path.join(app.getPath('appData'), 'Tau-Windows'));
if (!app.requestSingleInstanceLock()) app.quit();

const OWNER = 'Nguyễn Tuấn Minh', EMAIL = 'ripminh1209@gmail.com';
const ud = (f) => path.join(app.getPath('userData'), f);
const logf = () => ud('tau-log.txt');
const log = (s) => { try { fs.mkdirSync(app.getPath('userData'), { recursive: true }); fs.appendFileSync(logf(), new Date().toISOString() + ' ' + s + '\n'); } catch (e) {} };
process.on('uncaughtException', (e) => log('uncaught ' + (e && e.stack || e)));
const readJson = (f, d) => { try { return JSON.parse(fs.readFileSync(ud(f), 'utf8')); } catch (e) { return d; } };
const writeJson = (f, o) => { try { fs.mkdirSync(app.getPath('userData'), { recursive: true }); fs.writeFileSync(ud(f), JSON.stringify(o)); } catch (e) { log('ghi ' + f + ' lỗi ' + e); } };
const dayKey = () => { const d = new Date(); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };

let win = null, tray = null, quitting = false, usage = null;
let settings = Object.assign({ autostart: false, tray: true }, readJson('settings.json', {}));
let rulesData = Object.assign({ rules: [], cd: { wait: 30, open: 300 }, opens: {}, focus: { end: 0, fv: 0 }, ent: { end: 0, ev: 0 }, focusApps: [] }, readJson('rules.json', {}));
let link = null;
const saveRules = () => writeJson('rules.json', rulesData);

const PROTECTED = new Set(['explorer', 'tau', 'tau-windows-web', 'tau check', 'tau-check', 'dwm', 'csrss', 'winlogon', 'taskmgr', 'lockapp', 'searchhost', 'searchapp', 'shellexperiencehost', 'startmenuexperiencehost', 'applicationframehost', 'textinputhost', 'systemsettings', 'sihost', 'services', 'svchost', 'lsass', 'cmd', 'powershell', 'conhost', 'regedit', 'mmc']);
const validName = (p) => typeof p === 'string' && /^[\w .\-]{1,60}$/.test(p) && !PROTECTED.has(p.toLowerCase());

function errorPage(msg) {
  const h = `<meta charset=utf-8><body style="font:15px Segoe UI,sans-serif;background:#FAF5F0;padding:30px;color:#1F2937"><h2 style="color:#C2410C">Tau không mở được giao diện</h2><p>${String(msg).replace(/</g, '&lt;')}</p><p>Nhật ký: <code>${logf().replace(/</g, '&lt;')}</code></p><p>Gửi nội dung tệp này cho chủ sở hữu (${EMAIL}) để được hỗ trợ.</p>`;
  return 'data:text/html;charset=utf-8,' + encodeURIComponent(h);
}

function applyLogin() {
  try { app.setLoginItemSettings({ openAtLogin: !!settings.autostart, path: process.env.PORTABLE_EXECUTABLE_FILE || process.execPath, args: settings.tray ? ['--hidden'] : [] }); } catch (e) { log('autostart lỗi ' + e); }
}

function create() {
  const icon = nativeImage.createFromPath(path.join(__dirname, 'icon.png'));
  win = new BrowserWindow({ width: 1280, height: 820, minWidth: 380, minHeight: 560, title: 'Tau', icon, backgroundColor: '#2b2623', show: false, webPreferences: { sandbox: true, contextIsolation: true, preload: path.join(__dirname, 'preload.js') } });
  Menu.setApplicationMenu(null);
  win.once('ready-to-show', () => { if (!process.argv.includes('--hidden')) win.show(); });
  win.on('close', (e) => { if (!quitting && settings.tray) { e.preventDefault(); win.hide(); } });
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^(https?|mailto):/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { if (!url.startsWith('file:') && !url.startsWith('data:')) { e.preventDefault(); if (/^(https?|mailto):/.test(url)) shell.openExternal(url); } });
  win.webContents.on('did-fail-load', (_e, code, desc, url) => { log('did-fail-load ' + code + ' ' + desc + ' ' + url); win.loadURL(errorPage('Lỗi nạp trang: ' + desc + ' (' + code + ')')); });
  win.webContents.on('render-process-gone', (_e, d) => { log('render-process-gone ' + d.reason); win.loadURL(errorPage('Tiến trình hiển thị bị dừng: ' + d.reason)); });
  win.webContents.on('console-message', (_e, lv, msg) => { if (lv >= 3) log('console: ' + msg); });
  const idx = path.join(__dirname, 'app', 'index.html');
  if (!fs.existsSync(idx)) { log('thiếu ' + idx); win.loadURL(errorPage('Thiếu tệp giao diện: ' + idx)); return; }
  win.loadURL(pathToFileURL(idx).href);
  setTimeout(async () => {
    try { const n = await win.webContents.executeJavaScript('document.body?document.body.innerText.length:0'); if (n < 20) { log('trang trống sau 4 giây'); win.loadURL(errorPage('Trang giao diện nạp xong nhưng không có nội dung.')); } } catch (e) { log('kiểm tra trống lỗi ' + e); }
  }, 4000);
}

function makeTray() {
  try {
    tray = new Tray(nativeImage.createFromPath(path.join(__dirname, 'icon.png')).resize({ width: 16, height: 16 }));
    tray.setToolTip('Tau');
    tray.setContextMenu(Menu.buildFromTemplate([{ label: 'Mở Tau', click: () => { win.show(); win.focus(); } }, { type: 'separator' }, { label: 'Thoát hẳn', click: () => { quitting = true; app.quit(); } }]));
    tray.on('click', () => { win.show(); win.focus(); });
  } catch (e) { log('tray lỗi ' + e); }
}

/* ---- chặn & giới hạn ---- */
const allowed = {}; let blockWin = null;
function opensToday() { return rulesData.opens[dayKey()] || {}; }
function showBlock(r, used, focus) {
  if (blockWin) return;
  const p = r.p, why = focus ? 'focus' : r.min === 0 ? 'always' : 'limit';
  blockWin = new BrowserWindow({ fullscreen: true, frame: false, alwaysOnTop: true, skipTaskbar: true, backgroundColor: '#FAF5F0', webPreferences: { sandbox: true, contextIsolation: true, preload: path.join(__dirname, 'preload.js') } });
  blockWin.setAlwaysOnTop(true, 'screen-saver');
  blockWin.on('closed', () => { blockWin = null; });
  blockWin.loadFile(path.join(__dirname, 'block.html'), { query: { p, why, min: String(r.min), wait: String(rulesData.cd.wait), open: String(rulesData.cd.open), n: String(opensToday()[p.toLowerCase()] || 0), used: String(Math.round(used)), fend: String(rulesData.focus.end) } });
  log('chặn ' + p + ' (' + why + ')');
}
function closeBlock() { if (blockWin) { try { blockWin.destroy(); } catch (e) {} blockWin = null; } }
const focusOn = () => rulesData.focus.end > Date.now();
function onForeground(name) {
  if (!name || blockWin) return;
  const l = name.toLowerCase(), r = rulesData.rules.find((x) => x.p.toLowerCase() === l);
  if (focusOn() && (r || rulesData.focusApps.some((x) => x.toLowerCase() === l))) { showBlock({ p: name, min: 0 }, 0, true); return; }
  if (!r) return;
  const used = usage.todaySec(name);
  if (!(r.min === 0 || used >= r.min * 60)) return;
  if ((allowed[l] || 0) > Date.now()) return;
  showBlock(r, used);
}

/* ---- Liên kết điện thoại ---- */
const notify = (title, body) => { try { if (Notification.isSupported()) new Notification({ title, body, silent: false }).show(); } catch (e) {} log('thông báo: ' + title + ' - ' + body); };
const cleanApps = (l) => { const o = [], seen = new Set(); for (const x of Array.isArray(l) ? l : []) { if (validName(x) && !seen.has(x.toLowerCase())) { seen.add(x.toLowerCase()); o.push(x); } } return o.slice(0, 200); };
function linkState() {
  const u = usage ? usage.summary().today : { total: 0, apps: {} };
  const top = Object.entries(u.apps || {}).map(([p, s]) => ({ p, s: Math.round(s) })).sort((a, b) => b.s - a.s).slice(0, 12);
  return { t: 'state', v: updater.buildNumber() || 0, ts: Date.now(), total: u.total || 0, top, focus: rulesData.focus, ent: rulesData.ent,
    rules: rulesData.rules, focusApps: rulesData.focusApps, cd: rulesData.cd, known: usage ? usage.known().filter(validName).slice(0, 60) : [],
    ips: link ? link.ips() : [], port: link ? link.port : 0, win: process.platform === 'win32' && !!(usage && usage.running) };
}
let pushT = null;
function pushSoon() { clearTimeout(pushT); pushT = setTimeout(() => { if (link && link.paired()) link.pushState(linkState()); }, 800); try { win && win.webContents.send('link', link ? link.info() : null); } catch (e) {} }
function setFocus(end, fv, who) {
  const now = Date.now(); end = +end || 0;
  if (end && (end < now || end > now + 12 * 3600e3)) end = 0;
  if (fv < rulesData.focus.fv) return false;
  rulesData.focus = { end, fv }; saveRules();
  if (end) notify('Tau: tập trung', who + ' bắt đầu tập trung ' + Math.max(1, Math.round((end - now) / 60000)) + ' phút. Các chương trình trong danh sách chặn sẽ bị khoá.');
  else { notify('Tau: tập trung', who + ' đã dừng phiên tập trung.'); if (blockWin) closeBlock(); }
  return true;
}
function setEnt(end, ev, who) {
  const now = Date.now(); end = +end || 0;
  if (end && (end < now || end > now + 12 * 3600e3)) end = 0;
  if (ev < rulesData.ent.ev) return false;
  rulesData.ent = { end, ev }; saveRules();
  if (end) notify('Tau: giải trí', who + ' hẹn giờ giải trí ' + Math.max(1, Math.round((end - now) / 60000)) + ' phút.');
  return true;
}
async function onLinkCmd(m) {
  switch (m.t) {
    case 'get': return linkState();
    case 'focus': setFocus(m.end, +m.fv || Date.now(), 'Điện thoại'); pushSoon(); return linkState();
    case 'ent': setEnt(m.end, +m.ev || Date.now(), 'Điện thoại'); pushSoon(); return linkState();
    case 'rules': {
      if (Array.isArray(m.rules)) {
        const out = [], seen = new Set();
        for (const x of m.rules) { if (!x || !validName(x.p) || seen.has(x.p.toLowerCase())) continue; seen.add(x.p.toLowerCase()); out.push({ p: x.p, min: Math.max(0, Math.min(1440, parseInt(x.min) || 0)) }); }
        rulesData.rules = out.slice(0, 200);
      }
      if (Array.isArray(m.focusApps)) rulesData.focusApps = cleanApps(m.focusApps);
      saveRules(); notify('Tau: luật chặn', 'Điện thoại vừa cập nhật danh sách chặn (' + rulesData.rules.length + ' giới hạn, ' + rulesData.focusApps.length + ' chương trình chặn khi tập trung).');
      pushSoon(); return linkState();
    }
    default: return { t: 'err', msg: 'không hiểu lệnh' };
  }
}
function linkTick() {
  const now = Date.now(); let ch = false;
  if (rulesData.focus.end && rulesData.focus.end <= now) { rulesData.focus = { end: 0, fv: now }; saveRules(); notify('Tau: tập trung', 'Hết giờ tập trung.'); if (blockWin) closeBlock(); ch = true; }
  if (rulesData.ent.end && rulesData.ent.end <= now) { rulesData.ent = { end: 0, ev: now }; saveRules(); notify('Tau: giải trí', 'Hết giờ giải trí. Tập trung hoặc nghỉ một chút nhé.'); ch = true; }
  if (ch) pushSoon();
}

/* ---- IPC ---- */
function linkHandlers() {
  ipcMain.handle('linkInfo', () => Object.assign(link.info(), { focus: rulesData.focus, ent: rulesData.ent }));
  ipcMain.handle('linkCreate', () => { const c = link.create(); pushSoon(); return c; });
  ipcMain.handle('linkUnlink', () => { link.unlink(); return true; });
  ipcMain.handle('linkRelay', (_e, u) => { try { link.setRelay(String(u || '').trim() || 'https://ntfy.sh'); return { ok: true }; } catch (e) { return { ok: false, msg: String(e.message) }; } });
}
function handlers() {
  linkHandlers();
  ipcMain.handle('usage', () => { const s = usage.summary(); return Object.assign({ supported: process.platform === 'win32' && usage.running }, s); });
  ipcMain.handle('usageReset', () => { usage.data = { days: {} }; usage.save(); return true; });
  ipcMain.handle('settings', () => settings);
  ipcMain.handle('setSettings', (_e, s) => { settings = { autostart: !!(s && s.autostart), tray: !!(s && s.tray) }; writeJson('settings.json', settings); applyLogin(); if (settings.tray && !tray) makeTray(); return true; });
  ipcMain.handle('info', () => ({ version: 'Windows ' + (updater.buildNumber() || 'dev'), owner: OWNER, email: EMAIL, year: '2026', status: { s: 'ok', daysLeft: 99999 }, cfg: { notice: '' } }));
  ipcMain.handle('mail', () => shell.openExternal('mailto:' + EMAIL));
  ipcMain.handle('rules', () => ({ supported: process.platform === 'win32', rules: rulesData.rules, cd: rulesData.cd, used: Object.fromEntries(rulesData.rules.map((r) => [r.p, Math.round(usage.todaySec(r.p))])), opens: Object.fromEntries(rulesData.rules.map((r) => [r.p, opensToday()[r.p.toLowerCase()] || 0])), known: usage.known().filter(validName) }));
  ipcMain.handle('rulesSet', (_e, list) => {
    const out = [], seen = new Set();
    for (const x of Array.isArray(list) ? list : []) {
      if (!x || !validName(x.p) || seen.has(x.p.toLowerCase())) continue;
      seen.add(x.p.toLowerCase()); out.push({ p: x.p, min: Math.max(0, Math.min(1440, parseInt(x.min) || 0)) });
    }
    rulesData.rules = out; saveRules(); return out;
  });
  ipcMain.handle('cdSet', (_e, v) => { rulesData.cd = { wait: Math.max(5, Math.min(600, parseInt(v && v.wait) || 30)), open: Math.max(10, Math.min(3600, parseInt(v && v.open) || 300)) }; saveRules(); return true; });
  ipcMain.handle('blockDone', (_e, p) => {
    const l = String(p).toLowerCase(); allowed[l] = Date.now() + rulesData.cd.open * 1000;
    const d = (rulesData.opens[dayKey()] = rulesData.opens[dayKey()] || {}); d[l] = (d[l] || 0) + 1; saveRules(); closeBlock(); return true;
  });
  ipcMain.handle('blockLeave', () => { closeBlock(); try { spawn('powershell.exe', ['-NoProfile', '-Command', '(New-Object -ComObject Shell.Application).MinimizeAll()'], { windowsHide: true }); } catch (e) {} return true; });
  ipcMain.handle('logGet', () => { try { return fs.readFileSync(logf(), 'utf8').slice(-6000); } catch (e) { return ''; } });
  ipcMain.handle('logOpen', () => shell.openPath(app.getPath('userData')));
  ipcMain.handle('fullscreen', (_e, on) => { if (win) win.setFullScreen(!!on); return true; });
  ipcMain.handle('updCheck', () => checkUpd());
  ipcMain.handle('updInstall', async () => {
    try { const r = await updater.check(); if (!r.available) return { ok: false, msg: 'Chưa có bản mới' };
      const tmp = await updater.download(r.latest, (p) => { try { win.webContents.send('upd', { progress: p }); } catch (e) {} });
      if (process.env.TAU_UPDATE_DRY) return { ok: true, dry: true };
      const ok = updater.installAndRestart(tmp); if (ok) { quitting = true; setTimeout(() => app.exit(0), 300); } return { ok: true };
    } catch (e) { log('cập nhật lỗi ' + e); return { ok: false, msg: String(e.message || e) }; }
  });
}
async function checkUpd() {
  let o;
  try { o = await updater.check(); } catch (e) { o = { error: true, current: updater.buildNumber() }; }
  try { win && win.webContents.send('upd', o); } catch (e) {}
  return o;
}

app.on('second-instance', () => { if (win) { win.show(); if (win.isMinimized()) win.restore(); win.focus(); } });
app.whenReady().then(() => {
  usage = new Usage(ud('usage.json'), () => powerMonitor.getSystemIdleTime());
  usage.onErr = (e) => log('đo thời gian lỗi ' + e);
  usage.onFg = onForeground;
  link = new Link({ dir: app.getPath('userData'), log, onCmd: onLinkCmd });
  link.on('change', () => { try { win && win.webContents.send('link', link.info()); } catch (e) {} });
  handlers(); create(); if (settings.tray) makeTray(); applyLogin();
  link.start(); setInterval(linkTick, 1000); setInterval(() => { if (link.paired()) link.pushState(linkState()); }, 5 * 60 * 1000); setTimeout(pushSoon, 4000);
  if (process.platform === 'win32') usage.start();
  setTimeout(checkUpd, 8000); setInterval(checkUpd, 4 * 3600 * 1000);
});
app.on('before-quit', () => { quitting = true; try { link && link.stop(); } catch (e) {} try { usage && usage.stop(); } catch (e) {} });
app.on('window-all-closed', () => { if (!settings.tray || quitting) app.quit(); });

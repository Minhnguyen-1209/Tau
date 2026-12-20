// Tau cho Windows (bản web): mở giao diện web đi kèm trong một cửa sổ. Nếu trang không hiện được thì báo lỗi rõ ràng, không để cửa sổ trống.
const { app, BrowserWindow, shell, Menu } = require('electron');
const path = require('path'), fs = require('fs');
const { pathToFileURL } = require('url');

if (!app.requestSingleInstanceLock()) { app.quit(); }
let win = null;
const logf = () => path.join(app.getPath('userData'), 'tau-log.txt');
const log = (s) => { try { fs.mkdirSync(app.getPath('userData'), { recursive: true }); fs.appendFileSync(logf(), new Date().toISOString() + ' ' + s + '\n'); } catch (e) {} };
process.on('uncaughtException', (e) => log('uncaught ' + (e && e.stack || e)));

function errorPage(msg) {
  const h = `<meta charset=utf-8><body style="font:15px Segoe UI,sans-serif;background:#FAF5F0;padding:30px;color:#1F2937"><h2 style="color:#C2410C">Tau không mở được giao diện</h2><p>${String(msg).replace(/</g, '&lt;')}</p><p>Nhật ký: <code>${logf().replace(/</g, '&lt;')}</code></p><p>Gửi nội dung tệp này cho chủ sở hữu (ripminh1209@gmail.com) để được hỗ trợ.</p>`;
  return 'data:text/html;charset=utf-8,' + encodeURIComponent(h);
}

function create() {
  win = new BrowserWindow({ width: 1280, height: 820, minWidth: 380, minHeight: 560, title: 'Tau', backgroundColor: '#2b2623', show: false, webPreferences: { sandbox: true, contextIsolation: true } });
  Menu.setApplicationMenu(null);
  win.once('ready-to-show', () => win.show());
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^(https?|mailto):/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { if (!url.startsWith('file:') && !url.startsWith('data:')) { e.preventDefault(); if (/^(https?|mailto):/.test(url)) shell.openExternal(url); } });
  win.webContents.on('did-fail-load', (_e, code, desc, url) => { log('did-fail-load ' + code + ' ' + desc + ' ' + url); win.loadURL(errorPage('Lỗi nạp trang: ' + desc + ' (' + code + ')')); });
  win.webContents.on('render-process-gone', (_e, d) => { log('render-process-gone ' + d.reason); win.loadURL(errorPage('Tiến trình hiển thị bị dừng: ' + d.reason)); });
  win.webContents.on('console-message', (_e, lv, msg) => { if (lv >= 3) log('console: ' + msg); });
  const idx = path.join(__dirname, 'app', 'index.html');
  if (!fs.existsSync(idx)) { log('thiếu ' + idx); win.loadURL(errorPage('Thiếu tệp giao diện: ' + idx)); return; }
  win.loadURL(pathToFileURL(idx).href);
  // Kiểm tra sau 4 giây: nếu trang vẫn trống thì báo lỗi thay vì để cửa sổ trắng.
  setTimeout(async () => {
    try { const n = await win.webContents.executeJavaScript('document.body?document.body.innerText.length:0'); if (n < 20) { log('trang trống sau 4 giây'); win.loadURL(errorPage('Trang giao diện nạp xong nhưng không có nội dung.')); } } catch (e) { log('kiểm tra trống lỗi ' + e); }
  }, 4000);
}

app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
app.whenReady().then(create);
app.on('window-all-closed', () => app.quit());

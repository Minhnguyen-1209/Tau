// Tau Check: không phụ thuộc mã của app Tau. Thử từng bước khởi động của một app Electron và báo kết quả.
const { app, BrowserWindow, ipcMain, protocol, clipboard, shell, net } = require('electron');
const path = require('path'), fs = require('fs'), os = require('os'), cp = require('child_process');
const { pathToFileURL } = require('url');

protocol.registerSchemesAsPrivileged([{ scheme: 'tauchk', privileges: { standard: true, secure: true, supportFetchAPI: true } }]);
if (process.argv.includes('--no-gpu')) app.disableHardwareAcceleration();

const dataDir = () => path.join(app.getPath('appData'), 'Tau-Check');
let logLines = [];
const log = (s) => { logLines.push(new Date().toISOString() + ' ' + s); try { fs.mkdirSync(dataDir(), { recursive: true }); fs.writeFileSync(path.join(dataDir(), 'report.txt'), logLines.join('\n')); } catch (e) {} };
process.on('uncaughtException', (e) => log('LỖI không bắt được: ' + (e && e.stack || e)));
process.on('unhandledRejection', (e) => log('LỖI promise: ' + (e && e.stack || e)));

function appDir() { return path.join(__dirname, 'app'); }

async function runChecks() {
  const checks = [];
  const add = (name, ok, detail) => { checks.push({ name, ok, detail }); log((ok ? 'OK  ' : 'LỖI') + ' ' + name + ' :: ' + detail); };
  add('Phiên bản', true, `Electron ${process.versions.electron} · Chromium ${process.versions.chrome} · Node ${process.versions.node} · ${process.platform} ${os.release()} ${process.arch}`);
  add('Đóng gói', true, `isPackaged=${app.isPackaged} · thư mục=${__dirname}`);
  try { const g = app.getGPUFeatureStatus(); const bad = Object.entries(g).filter(([, v]) => /unavailable|software|fail|blocklist/.test(v)); add('Card đồ hoạ (GPU)', bad.length === 0, bad.length ? 'Tắt/lỗi: ' + bad.map(([k, v]) => k + '=' + v).join(', ') : 'Mọi tính năng GPU đều bật'); } catch (e) { add('Card đồ hoạ (GPU)', false, String(e)); }
  try { const info = await app.getGPUInfo('basic'); const d = (info.gpuDevice || [])[0] || {}; add('Thiết bị GPU', true, `vendor=${d.vendorId} device=${d.deviceId} driver=${info.auxAttributes && info.auxAttributes.driverVersion}`); } catch (e) { add('Thiết bị GPU', false, String(e)); }
  try { const out = cp.execSync('tasklist /FO CSV /NH', { encoding: 'utf8', timeout: 8000 }); const t = out.split('\n').filter((l) => /^"tau/i.test(l)).map((l) => l.split('","')[0].replace('"', '') + ' (pid ' + l.split('","')[1] + ')'); add('Tau khác đang chạy ngầm', t.length === 0, t.length ? 'Đang chạy: ' + t.join(', ') + ' → thoát hẳn (Task Manager → End task) rồi mở lại' : 'Không thấy tiến trình Tau nào'); } catch (e) { add('Tau khác đang chạy ngầm', true, 'Không kiểm tra được (' + String(e).slice(0, 80) + ')'); }
  const td = path.join(app.getPath('appData'), 'Tau');
  try { const f = fs.existsSync(td) ? fs.readdirSync(td) : null; add('Thư mục dữ liệu Tau', !!f, f ? f.join(', ') : 'Không thấy ' + td); } catch (e) { add('Thư mục dữ liệu Tau', false, String(e)); }
  // Thử mở trang thật: file://, và giao thức riêng đọc bằng fs (không dùng net.fetch)
  const test = path.join(appDir(), 'index.html');
  add('Tệp giao diện đi kèm', fs.existsSync(test), test);
  const probe = async (label, url, setup) => {
    return new Promise((resolve) => {
      const w = new BrowserWindow({ show: false, width: 800, height: 600, webPreferences: { sandbox: true } });
      const t = setTimeout(() => { add(label, false, 'Quá 10 giây không nạp xong'); try { w.destroy(); } catch (e) {} resolve(); }, 10000);
      w.webContents.on('did-fail-load', (_e, code, desc) => { clearTimeout(t); add(label, false, `did-fail-load ${code} ${desc}`); try { w.destroy(); } catch (e) {} resolve(); });
      w.webContents.on('render-process-gone', (_e, d) => { add(label, false, 'Tiến trình hiển thị chết: ' + d.reason); });
      w.webContents.on('did-finish-load', async () => {
        clearTimeout(t);
        try { const n = await w.webContents.executeJavaScript('document.body ? document.body.innerText.length : -1'); add(label, n > 20, `Nạp xong, có ${n} ký tự chữ trên trang`); } catch (e) { add(label, false, String(e)); }
        try { w.destroy(); } catch (e) {} resolve();
      });
      w.loadURL(url).catch((e) => { add(label, false, 'loadURL lỗi: ' + e); resolve(); });
    });
  };
  await probe('Nạp trang bằng file://', pathToFileURL(test).href);
  try {
    protocol.handle('tauchk', async (req) => {
      const rel = decodeURIComponent(new URL(req.url).pathname);
      const fp = path.join(appDir(), rel);
      if (!fp.startsWith(appDir())) return new Response('no', { status: 403 });
      const ext = path.extname(fp).toLowerCase();
      return new Response(fs.readFileSync(fp), { headers: { 'content-type': ext === '.html' ? 'text/html; charset=utf-8' : ext === '.js' ? 'text/javascript' : 'application/octet-stream' } });
    });
    await probe('Nạp trang bằng giao thức riêng (đọc tệp bằng fs)', 'tauchk://app/index.html');
  } catch (e) { add('Giao thức riêng', false, String(e)); }
  try { protocol.handle('tauchk2', (req) => net.fetch(pathToFileURL(path.join(appDir(), 'index.html')).href)); } catch (e) {}
  const ok = checks.filter((c) => c.ok).length;
  const text = 'TAU CHECK ' + new Date().toISOString() + '\n' + checks.map((c) => (c.ok ? '[OK]   ' : '[LỖI] ') + c.name + ' :: ' + c.detail).join('\n') + `\n=> ${ok}/${checks.length} mục đạt`;
  log('Xong: ' + ok + '/' + checks.length);
  return { checks, text };
}

app.whenReady().then(() => {
  log('Khởi động Tau Check');
  ipcMain.handle('run', runChecks);
  ipcMain.handle('copy', (_e, t) => clipboard.writeText(t));
  ipcMain.handle('dir', () => shell.openPath(dataDir()));
  ipcMain.handle('nogpu', () => { app.relaunch({ args: process.argv.slice(1).concat('--no-gpu') }); app.exit(0); });
  ipcMain.handle('web', () => {
    const w = new BrowserWindow({ width: 1200, height: 800, title: 'Tau (bản web)', backgroundColor: '#FAF5F0', webPreferences: { sandbox: true } });
    w.webContents.on('did-fail-load', (_e, c, d) => log('Tau web did-fail-load ' + c + ' ' + d));
    w.webContents.on('console-message', (_e, lv, msg) => { if (lv >= 2) log('Tau web console: ' + msg); });
    w.loadURL(pathToFileURL(path.join(appDir(), 'index.html')).href);
  });
  const win = new BrowserWindow({ width: 900, height: 760, title: 'Tau Check', backgroundColor: '#FFFFFF', webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: false } });
  win.webContents.on('render-process-gone', (_e, d) => log('Cửa sổ chính: tiến trình hiển thị chết ' + d.reason));
  win.loadFile(path.join(__dirname, 'report.html')).catch((e) => log('Không mở được report.html: ' + e));
});
app.on('window-all-closed', () => app.quit());

// Tự cập nhật bản Windows: tìm bản mới nhất (webwin-v<số>) trên GitHub Releases, tải về cạnh file đang chạy,
// rồi một tệp .cmd nhỏ thay file cũ sau khi Tau thoát và mở lại. Dữ liệu người dùng giữ nguyên.
const fs = require('fs'), path = require('path'), os = require('os');
const { net } = require('electron');
const { Readable } = require('stream'), { pipeline } = require('stream/promises');
const { spawn } = require('child_process');

const API = process.env.TAU_UPDATE_URL || 'https://api.github.com/repos/Minhnguyen-1209/Tau/releases?per_page=40';
const exePath = () => process.env.PORTABLE_EXECUTABLE_FILE || '';

function buildNumber() {
  try { return JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'build-info.json'), 'utf8')).build | 0; } catch (e) { return 0; }
}

async function check() {
  const cur = buildNumber();
  const r = await net.fetch(API, { headers: { Accept: 'application/vnd.github+json', 'User-Agent': 'Tau-Desktop' } });
  if (!r.ok) throw new Error('HTTP ' + r.status);
  const list = await r.json();
  let best = null;
  for (const rel of list) {
    const m = /^webwin-v(\d+)$/.exec(rel.tag_name || '');
    if (!m || rel.draft) continue;
    const a = (rel.assets || []).find((x) => x.name === 'Tau-Windows-Web.exe');
    if (a && (!best || +m[1] > best.build)) best = { build: +m[1], url: a.browser_download_url, size: a.size };
  }
  return { current: cur, latest: best, available: !!(best && best.build > cur), canInstall: !!exePath() && cur > 0 };
}

async function download(info, onProgress) {
  const target = exePath(); if (!target) throw new Error('Không biết đường dẫn file đang chạy');
  const tmp = target.replace(/\.exe$/i, '') + '.new.exe';
  const r = await net.fetch(info.url, { headers: { 'User-Agent': 'Tau-Desktop' } });
  if (!r.ok) throw new Error('HTTP ' + r.status);
  const total = info.size || +r.headers.get('content-length') || 0; let got = 0;
  const src = Readable.fromWeb(r.body);
  src.on('data', (c) => { got += c.length; if (onProgress && total) onProgress(got / total); });
  await pipeline(src, fs.createWriteStream(tmp));
  const sz = fs.statSync(tmp).size;
  if (sz < 1024 || (info.size && sz !== info.size)) { try { fs.unlinkSync(tmp); } catch (e) {} throw new Error('Tệp tải về không đủ dung lượng'); }
  return tmp;
}

// Thay file cũ bằng file mới sau khi Tau thoát, rồi mở lại. Gọi xong thì app phải thoát.
function installAndRestart(tmp) {
  const target = exePath();
  const bat = path.join(os.tmpdir(), 'tau-update.cmd');
  fs.writeFileSync(bat, [
    '@echo off', 'set n=0', 'ping 127.0.0.1 -n 3 >nul', ':retry',
    'move /Y "' + tmp + '" "' + target + '" >nul 2>&1',
    'if errorlevel 1 (', '  set /a n+=1', '  if %n% GEQ 40 exit /b 1', '  ping 127.0.0.1 -n 2 >nul', '  goto retry', ')',
    'start "" "' + target + '"', 'del "%~f0"',
  ].join('\r\n'));
  if (process.platform === 'win32') spawn('cmd.exe', ['/c', bat], { detached: true, stdio: 'ignore', windowsHide: true }).unref();
  return process.platform === 'win32';
}

module.exports = { check, download, installAndRestart, buildNumber };

// Đo thời gian dùng chương trình trên Windows: chỉ ghi TÊN chương trình đang ở trước và số giây, lưu trên máy này.
// Không ghi tiêu đề cửa sổ, nội dung, phím bấm, và không gửi đi đâu.
const { spawn } = require('child_process');
const fs = require('fs'), path = require('path');

const PS = `
Add-Type @"
using System;using System.Runtime.InteropServices;
public class TauW{[DllImport("user32.dll")]public static extern IntPtr GetForegroundWindow();
[DllImport("user32.dll")]public static extern int GetWindowThreadProcessId(IntPtr h,out int p);}
"@
[Console]::OutputEncoding=[System.Text.Encoding]::UTF8
while($true){$h=[TauW]::GetForegroundWindow();$p=0;[void][TauW]::GetWindowThreadProcessId($h,[ref]$p)
$n="";try{$n=(Get-Process -Id $p -ErrorAction Stop).ProcessName}catch{}
[Console]::Out.WriteLine($n);[Console]::Out.Flush();Start-Sleep -Seconds 2}
`;

const IGNORE = new Set(['', 'LockApp', 'idle']);
const dayKey = (t = Date.now()) => { const d = new Date(t); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };

class Usage {
  constructor(file, idleFn) {
    this.file = file; this.idleFn = idleFn || (() => 0);
    this.data = { days: {} }; this.last = 0; this.proc = null; this.timer = null; this.running = false;
    try { this.data = JSON.parse(fs.readFileSync(file, 'utf8')); if (!this.data.days) this.data = { days: {} }; } catch (e) {}
  }
  tick(name, now = Date.now()) {
    const dt = this.last ? Math.min(Math.max((now - this.last) / 1000, 0), 5) : 0;
    this.last = now;
    if (IGNORE.has(name)) return;
    if (dt && this.idleFn() <= 120) {
      const k = dayKey(now), d = (this.data.days[k] = this.data.days[k] || {});
      d[name] = (d[name] || 0) + dt;
    }
    if (this.onFg) { try { this.onFg(name); } catch (e) {} }
  }
  todaySec(name) {
    const d = this.data.days[dayKey()] || {}, l = String(name).toLowerCase();
    let t = 0; for (const k of Object.keys(d)) if (k.toLowerCase() === l) t += d[k];
    return t;
  }
  known() {
    const set = new Set();
    for (const d of Object.values(this.data.days)) for (const k of Object.keys(d)) set.add(k);
    return [...set].sort((a, b) => a.localeCompare(b));
  }
  save() {
    try {
      const keys = Object.keys(this.data.days).sort();
      while (keys.length > 120) delete this.data.days[keys.shift()]; // giữ tối đa ~4 tháng
      fs.mkdirSync(path.dirname(this.file), { recursive: true });
      fs.writeFileSync(this.file, JSON.stringify(this.data));
    } catch (e) {}
  }
  start() {
    if (this.running) return true;
    if (process.platform !== 'win32') return false;
    this.running = true;
    const enc = Buffer.from(PS, 'utf16le').toString('base64');
    try {
      this.proc = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-EncodedCommand', enc], { windowsHide: true });
    } catch (e) { this.running = false; if (this.onErr) this.onErr(e); return false; }
    this.proc.on('error', (e) => { this.running = false; if (this.onErr) this.onErr(e); });
    if (this.proc.stderr) this.proc.stderr.on('data', (c) => { if (this.onErr) this.onErr(new Error('powershell: ' + String(c).slice(0, 300))); });
    let buf = '';
    if (!this.proc.stdout) return false;
    this.proc.stdout.on('data', (c) => { buf += c.toString('utf8'); let i; while ((i = buf.indexOf('\n')) >= 0) { this.tick(buf.slice(0, i).trim()); buf = buf.slice(i + 1); } });
    this.proc.on('exit', () => { this.running = false; });
    this.timer = setInterval(() => this.save(), 30000);
    return true;
  }
  stop() { this.running = false; try { this.proc && this.proc.kill(); } catch (e) {} clearInterval(this.timer); this.save(); }
  summary() {
    const out = []; const now = Date.now();
    for (let i = 6; i >= 0; i--) { const k = dayKey(now - i * 86400000), d = this.data.days[k] || {}; out.push({ day: k, total: Math.round(Object.values(d).reduce((a, b) => a + b, 0)), apps: d }); }
    return { today: out[6], week: out };
  }
}
module.exports = { Usage, dayKey };

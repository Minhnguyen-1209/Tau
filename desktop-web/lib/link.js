// Liên kết điện thoại ↔ máy tính của Tau.
// Mã liên kết 12 ký tự do máy tính tạo; cả hai phía cùng suy ra khoá AES-256 và tên kênh từ mã đó.
// Mọi tin nhắn được mã hoá (AES-256-GCM) và có giờ + mã riêng để chống phát lại.
// Đường 1: mạng nhà (điện thoại gọi thẳng vào máy tính, không qua ai). Đường 2: Internet qua máy chủ trung chuyển công khai (ntfy),
// máy chủ đó chỉ thấy dữ liệu đã mã hoá.
const crypto = require('crypto'), http = require('http'), os = require('os'), zlib = require('zlib'), fs = require('fs'), path = require('path');
const { EventEmitter } = require('events');

const ALPHA = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
const SALT = 'tau-link-v1', AAD = Buffer.from('tau1');
const DEFAULT_RELAY = 'https://ntfy.sh';
const WINDOW = 5 * 60 * 1000;

const normCode = (s) => String(s || '').toUpperCase().replace(/[^A-Z2-7]/g, '');
const fmtCode = (c) => c.match(/.{1,4}/g).join('-');
function newCode() {
  const b = crypto.randomBytes(12); let s = '';
  for (let i = 0; i < 12; i++) s += ALPHA[b[i] & 31];
  return s;
}
function derive(code) {
  const k = crypto.pbkdf2Sync(code, SALT, 60000, 48, 'sha256');
  return { key: k.subarray(0, 32), id: k.subarray(32, 48).toString('hex') };
}
const b64u = (b) => b.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64u = (s) => Buffer.from(String(s).replace(/-/g, '+').replace(/_/g, '/'), 'base64');

function seal(key, obj) {
  const iv = crypto.randomBytes(12);
  const c = crypto.createCipheriv('aes-256-gcm', key, iv); c.setAAD(AAD);
  const ct = Buffer.concat([c.update(zlib.deflateRawSync(Buffer.from(JSON.stringify(obj), 'utf8'))), c.final()]);
  return b64u(Buffer.concat([iv, ct, c.getAuthTag()]));
}
function open(key, text) {
  const raw = unb64u(text);
  if (raw.length < 12 + 16 + 2) throw new Error('ngắn');
  const iv = raw.subarray(0, 12), tag = raw.subarray(raw.length - 16), ct = raw.subarray(12, raw.length - 16);
  const d = crypto.createDecipheriv('aes-256-gcm', key, iv); d.setAAD(AAD); d.setAuthTag(tag);
  const pt = Buffer.concat([d.update(ct), d.final()]);
  return JSON.parse(zlib.inflateRawSync(pt).toString('utf8'));
}

class Link extends EventEmitter {
  // opts: dir (thư mục lưu), log(fn), onCmd(msg) -> Promise<object>
  constructor(opts) {
    super();
    this.dir = opts.dir; this.log = opts.log || (() => {}); this.onCmd = opts.onCmd;
    this.file = path.join(this.dir, 'link.json');
    this.cfg = { code: '', relay: DEFAULT_RELAY, port: 0 };
    try { Object.assign(this.cfg, JSON.parse(fs.readFileSync(this.file, 'utf8'))); } catch (e) {}
    this.seen = new Set(); this.server = null; this.port = 0; this.abort = null; this.stopped = true;
    this.lastPhone = 0; this.via = ''; this.relayOk = false; this.pubFail = 0;
    this.derive();
  }
  derive() {
    if (this.cfg.code && this.cfg.code.length === 12) { const d = derive(this.cfg.code); this.key = d.key; this.id = d.id; }
    else { this.key = null; this.id = ''; }
  }
  save() { try { fs.mkdirSync(this.dir, { recursive: true }); fs.writeFileSync(this.file, JSON.stringify(this.cfg)); } catch (e) { this.log('ghi link lỗi ' + e); } }
  paired() { return !!this.key; }
  topicC() { return 'tau' + this.id + 'c'; }   // điện thoại → máy tính
  topicS() { return 'tau' + this.id + 's'; }   // máy tính → điện thoại
  ips() {
    const out = [];
    for (const list of Object.values(os.networkInterfaces())) for (const a of list || []) if (a.family === 'IPv4' && !a.internal) out.push(a.address);
    return out;
  }
  info() {
    return { paired: this.paired(), code: this.paired() ? fmtCode(this.cfg.code) : '', relay: this.cfg.relay, port: this.port, ips: this.ips(), lastPhone: this.lastPhone, via: this.via, relayOk: this.relayOk };
  }
  create() {
    this.cfg.code = newCode(); this.save(); this.derive(); this.seen.clear();
    this.restart(); this.emit('change');
    return fmtCode(this.cfg.code);
  }
  unlink() {
    this.cfg.code = ''; this.save(); this.derive(); this.lastPhone = 0; this.via = '';
    this.restart(); this.emit('change');
  }
  setRelay(url) {
    if (!/^https:\/\/[\w.\-]+(:\d+)?(\/[\w.\-]*)?$/.test(url || '')) throw new Error('Địa chỉ máy chủ phải bắt đầu bằng https://');
    this.cfg.relay = url.replace(/\/$/, ''); this.save(); this.restart(); this.emit('change');
  }

  /* ---- xử lý một tin đến (LAN hoặc relay) ---- */
  async process(text) {
    if (!this.key) return null;
    let m;
    try { m = open(this.key, text); } catch (e) { return null; }
    if (!m || typeof m !== 'object' || !m.id || Math.abs(Date.now() - (m.ts || 0)) > WINDOW || this.seen.has(m.id)) return null;
    this.seen.add(m.id); if (this.seen.size > 600) this.seen.delete(this.seen.values().next().value);
    this.lastPhone = Date.now();
    let r;
    try { r = await this.onCmd(m); } catch (e) { this.log('lệnh ' + m.t + ' lỗi ' + e); r = { t: 'err', msg: String(e.message || e) }; }
    this.emit('change');
    return seal(this.key, Object.assign({ id: crypto.randomBytes(8).toString('hex'), ts: Date.now(), re: m.id }, r || { t: 'ok' }));
  }

  /* ---- mạng nhà ---- */
  startLan() {
    if (this.server || !this.key) return;
    const tryPort = (p, left) => {
      const s = http.createServer((req, res) => {
        if (req.method !== 'POST' || req.url !== '/m') { res.writeHead(404); return res.end(); }
        let n = 0; const chunks = [];
        req.on('data', (c) => { n += c.length; if (n > 16384) { req.destroy(); } else chunks.push(c); });
        req.on('end', async () => {
          const out = await this.process(Buffer.concat(chunks).toString('utf8').trim());
          if (out) { this.via = 'lan'; res.writeHead(200, { 'Content-Type': 'text/plain' }); res.end(out); } else { res.writeHead(403); res.end(); }
        });
      });
      s.on('error', (e) => { if (e.code === 'EADDRINUSE' && left > 0) tryPort(p + 1, left - 1); else this.log('LAN lỗi ' + e); });
      s.listen(p, '0.0.0.0', () => { this.server = s; this.port = p; this.log('LAN nghe cổng ' + p); this.emit('change'); });
    };
    tryPort(this.cfg.port || 47653, 10);
  }

  /* ---- Internet (ntfy) ---- */
  async publish(topic, body) {
    const r = await fetch(this.cfg.relay + '/' + topic, { method: 'POST', body, signal: AbortSignal.timeout(10000) });
    if (!r.ok) throw new Error('relay ' + r.status);
  }
  async pushState(state) {
    if (!this.key) return;
    let env = seal(this.key, Object.assign({ id: crypto.randomBytes(8).toString('hex'), ts: Date.now() }, state));
    if (env.length > 3900 && state.known) { const s2 = Object.assign({}, state); delete s2.known; env = seal(this.key, Object.assign({ id: crypto.randomBytes(8).toString('hex'), ts: Date.now() }, s2)); }
    try { await this.publish(this.topicS(), env); this.pubFail = 0; this.relayOk = true; }
    catch (e) { this.relayOk = false; if (this.pubFail++ < 3) this.log('đẩy trạng thái lên relay lỗi ' + e); }
  }
  async subscribeLoop() {
    let backoff = 2000, since = String(Math.floor(Date.now() / 1000));
    const gen = this.gen = (this.gen || 0) + 1;
    while (gen === this.gen && !this.stopped && this.key) {
      const ac = new AbortController(); this.abort = ac;
      let idle = setTimeout(() => ac.abort(), 100000);
      try {
        const r = await fetch(this.cfg.relay + '/' + this.topicC() + '/json?since=' + encodeURIComponent(since), { signal: ac.signal });
        if (!r.ok) throw new Error('relay ' + r.status);
        this.relayOk = true; backoff = 2000; this.emit('change');
        const rd = r.body.getReader(), dec = new TextDecoder(); let buf = '';
        for (;;) {
          const { done, value } = await rd.read(); if (done) break;
          clearTimeout(idle); idle = setTimeout(() => ac.abort(), 100000);
          buf += dec.decode(value, { stream: true }); let i;
          while ((i = buf.indexOf('\n')) >= 0) {
            const line = buf.slice(0, i).trim(); buf = buf.slice(i + 1); if (!line) continue;
            let ev; try { ev = JSON.parse(line); } catch (e) { continue; }
            if (ev.id) since = ev.id;
            if (ev.event !== 'message' || !ev.message) continue;
            const out = await this.process(ev.message);
            if (out) { this.via = 'net'; try { await this.publish(this.topicS(), out); } catch (e) { this.log('trả lời qua relay lỗi ' + e); } }
          }
        }
      } catch (e) { if (!this.stopped && !(e && e.name === 'AbortError')) { this.relayOk = false; if (backoff <= 2000) this.log('relay: ' + (e && e.message || e)); this.emit('change'); } }
      clearTimeout(idle);
      if (gen !== this.gen || this.stopped) break;
      await new Promise((ok) => setTimeout(ok, backoff)); backoff = Math.min(backoff * 2, 60000);
    }
  }

  start() {
    this.stopped = false;
    if (!this.key) return;
    this.startLan();
    this.subscribeLoop();
  }
  stop() {
    this.stopped = true; this.gen = (this.gen || 0) + 1;
    try { this.abort && this.abort.abort(); } catch (e) {}
    if (this.server) { try { this.server.close(); } catch (e) {} this.server = null; this.port = 0; }
  }
  restart() {
    this.stop();
    // vòng cũ bị vô hiệu bằng số thế hệ; đợi một nhịp rồi chạy lại
    setTimeout(() => { if (this.key) { this.stopped = false; this.startLan(); this.subscribeLoop(); } }, 300);
  }
}
module.exports = { Link, derive, seal, open, normCode, fmtCode, newCode };

// Cấu hình công khai của chủ sở hữu (tau-config.json trên GitHub). Chỉ tải xuống. Lỗi mạng thì dùng bản đã lưu.
const https = require('https');
const URL = 'https://raw.githubusercontent.com/Minhnguyen-1209/Tau/main/tau-config.json';
function fetchCfg() {
  return new Promise((res) => {
    try {
      const rq = https.get(URL, { timeout: 6000 }, (r) => {
        if (r.statusCode !== 200) { r.resume(); return res(null); }
        let d = ''; r.on('data', (c) => (d += c)); r.on('end', () => { try { res(JSON.parse(d)); } catch (e) { res(null); } });
      });
      rq.on('error', () => res(null)); rq.on('timeout', () => { rq.destroy(); res(null); });
    } catch (e) { res(null); }
  });
}
module.exports = { fetchCfg };

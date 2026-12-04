// Kiểm tra key do chủ sở hữu cấp (cùng định dạng với app Android). Chỉ chứa khoá công khai.
const crypto = require('crypto');
const PUB = 'MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0ezhdyIVgB2FKAk3BtCnOQk25IU4O3rZsLPqhcjjZeOoMcqDoQ93vyiEOtXyAEV/VEikWPlv1oosf3xrqCpRGg==';
const DAY = 86400000;
const pubKey = crypto.createPublicKey({ key: Buffer.from(PUB, 'base64'), format: 'der', type: 'spki' });

function b32(s) {
  const a = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let buf = 0, bits = 0; const out = [];
  for (const ch of s.toUpperCase()) {
    if ('- \n\r\t='.includes(ch)) continue;
    const v = a.indexOf(ch);
    if (v < 0) return null;
    buf = (buf << 5) | v; bits += 5;
    if (bits >= 8) { bits -= 8; out.push((buf >> bits) & 255); buf &= (1 << bits) - 1; }
  }
  return Buffer.from(out);
}

function parse(token) {
  try {
    const raw = b32(token || '');
    if (!raw || raw.length !== 72) return null;
    const head = raw.subarray(0, 8);
    const ok = crypto.verify('sha256', Buffer.concat([Buffer.from('TAU2'), head]), { key: pubKey, dsaEncoding: 'ieee-p1363' }, raw.subarray(8, 72));
    return ok ? { exp: head.readUInt32BE(0), id: head.readUInt32BE(4) } : null;
  } catch (e) { return null; }
}

// store: { token, seen }; revoked: mảng mã key bị thu hồi
function status(store, revoked, now = Date.now()) {
  if (!store.token) return { s: 'none' };
  const p = parse(store.token);
  if (!p) return { s: 'bad' };
  if ((revoked || []).includes(p.id)) return { s: 'revoked' };
  if (now < (store.seen || 0) - 2 * DAY) return { s: 'clock' };
  const left = p.exp - Math.floor(now / DAY);
  return left < 0 ? { s: 'expired' } : { s: 'ok', daysLeft: left, id: p.id };
}

module.exports = { parse, status, DAY };

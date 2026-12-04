// Sao chép các trang web dùng chung với bản Android vào desktop/pages (một nguồn duy nhất).
const fs = require('fs'), path = require('path');
const src = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'assets'), dst = path.join(__dirname, '..', 'pages');
fs.mkdirSync(dst, { recursive: true });
for (const f of fs.readdirSync(src)) fs.copyFileSync(path.join(src, f), path.join(dst, f));
console.log('Đã chép', fs.readdirSync(dst).length, 'tệp trang');

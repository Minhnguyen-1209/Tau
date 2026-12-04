#!/usr/bin/env python3
"""Tạo key bằng dòng lệnh (có thể dùng trang tools/key-maker.html thay thế).
Dùng: python3 tools/make-key.py tau-license-private.pem [số ngày, mặc định 90; 0 = vĩnh viễn]
In ra key và mã key (dùng để thu hồi trong tau-config.json)."""
import sys, time, base64, struct, os, datetime
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.asymmetric.utils import decode_dss_signature
key = serialization.load_pem_private_key(open(sys.argv[1], "rb").read(), None)
days = int(sys.argv[2]) if len(sys.argv) > 2 else 90
PERM = 4000000
if days > 0:
    d = datetime.date.today() + datetime.timedelta(days=days)
    exp = (d - datetime.date(1970, 1, 1)).days
    when = d.strftime("%d/%m/%Y")
else:
    exp, when = PERM, "vĩnh viễn"
kid = int.from_bytes(os.urandom(4), "big") % 2000000000 + 1
head = struct.pack(">II", exp, kid)
r, s = decode_dss_signature(key.sign(b"TAU2" + head, ec.ECDSA(hashes.SHA256())))
b = base64.b32encode(head + r.to_bytes(32, "big") + s.to_bytes(32, "big")).decode().rstrip("=")
print("-".join(b[i:i + 5] for i in range(0, len(b), 5)))
print("Mã key:", kid, "· Hết hạn:", d.strftime("%d/%m/%Y"), file=sys.stderr)

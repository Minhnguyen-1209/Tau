#!/usr/bin/env python3
"""Tạo key vào Tau (chạy trên máy của chủ sở hữu, giữ file private key bí mật, KHÔNG đưa lên GitHub).

Dùng:  python3 tools/make-key.py tau-license-private.pem          # hết hạn sau 90 ngày
       python3 tools/make-key.py tau-license-private.pem 30       # hết hạn sau 30 ngày
Cần:   pip install cryptography
"""
import sys, time, base64, struct
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.asymmetric.utils import decode_dss_signature

pem = sys.argv[1]
days = int(sys.argv[2]) if len(sys.argv) > 2 else 90
key = serialization.load_pem_private_key(open(pem, "rb").read(), None)
exp = int(time.time() // 86400) + days            # ngày hết hạn (số ngày từ 1970)
msg = b"TAU1" + struct.pack(">I", exp)
r, s = decode_dss_signature(key.sign(msg, ec.ECDSA(hashes.SHA256())))
raw = struct.pack(">I", exp) + r.to_bytes(32, "big") + s.to_bytes(32, "big")
b32 = base64.b32encode(raw).decode().rstrip("=")
print("-".join(b32[i:i + 5] for i in range(0, len(b32), 5)))
print("Hết hạn:", time.strftime("%d/%m/%Y", time.gmtime(exp * 86400)), file=sys.stderr)

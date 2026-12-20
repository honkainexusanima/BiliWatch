"""自带 v2 签名：不加 4096 对齐间隙、不加预留填充，比 apksigner 省约 4KB。"""
import struct
import sys
import hashlib

from cryptography.hazmat.primitives.serialization import pkcs12, Encoding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding

MAGIC = b"APK Sig Block 42"
V2_ID = 0x7109871A
ALG_SIG = 0x0101          # RSASSA-PKCS1-v1_5 + SHA-256
ALG_DIG = 0x0103          # 内容摘要：分块 SHA-256
CHUNK = 4096


def lp(b):
    return struct.pack("<I", len(b)) + b


def seq(items):
    return lp(b"".join(items))


def content_digest(data, prefix):
    digs = []
    for i in range(0, len(data), CHUNK):
        chunk = data[i:i + CHUNK]
        if prefix:
            digs.append(hashlib.sha256(struct.pack("<I", len(chunk)) + chunk).digest())
        else:
            digs.append(hashlib.sha256(chunk).digest())
    return hashlib.sha256(b"".join(digs)).digest()


def sign(p12, aligned, out, prefix):
    d = open(aligned, "rb").read()
    eocd = d.rfind(b"PK\x05\x06")
    cd_off = struct.unpack("<I", d[eocd + 16:eocd + 20])[0]
    content = d[:cd_off]
    key, cert, _ = pkcs12.load_key_and_certificates(open(p12, "rb").read(), b"biliwatch")
    cert_der = cert.public_bytes(Encoding.DER)
    pub_der = key.public_key().public_bytes(Encoding.DER,
                                            __import__("cryptography").hazmat.primitives.serialization.PublicFormat.SubjectPublicKeyInfo)
    dig = content_digest(content, prefix)
    signed = (seq([struct.pack("<I", ALG_DIG) + struct.pack("<I", 32) + dig])
              + seq([lp(cert_der)])
              + seq([]))
    sig = key.sign(signed, padding.PKCS1v15(), hashes.SHA256())
    value = (lp(signed)
             + seq([struct.pack("<I", ALG_SIG) + struct.pack("<I", len(sig)) + sig])
             + lp(pub_der))
    pairs = struct.pack("<Q", 12 + len(value)) + struct.pack("<I", V2_ID) + value
    size = len(pairs) + 24
    block = struct.pack("<Q", size) + pairs + struct.pack("<Q", size) + MAGIC
    new_cd = cd_off + len(block)
    body = d[cd_off:eocd + 22]
    out_bytes = bytearray(content + block + body)
    struct.pack_into("<I", out_bytes, len(content) + len(block) + (eocd - cd_off) + 16, new_cd)
    open(out, "wb").write(out_bytes)
    print("signed", len(out_bytes), "block", len(block), "prefix", prefix)


if __name__ == "__main__":
    sign(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4] == "1")

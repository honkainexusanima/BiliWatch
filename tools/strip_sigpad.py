"""去掉 apksigner 为将来签名方案预留的 4096 对齐填充，只保留真实的签名块。
v2 摘要只覆盖「签名块之前的内容」，块内填充与文件尾部偏移都可安全重排。"""
import struct
import sys

MAGIC = b"APK Sig Block 42"


def main(src, dst):
    d = open(src, "rb").read()
    eocd = d.rfind(b"PK\x05\x06")
    cd_size, cd_off = struct.unpack("<II", d[eocd + 12:eocd + 20])
    p = d.rfind(MAGIC, 0, cd_off)
    if p < 0:
        raise SystemExit("no signing block")
    block_end = p + 16
    size = struct.unpack("<Q", d[p - 8:p])[0]
    block_start = block_end - (size + 8)
    body = d[block_start + 8:p - 8]
    # 填充对：长度字段 + id 0x42726577 + 全零
    PAD_ID = b"\x77\x65\x72\x42"
    idx = body.rfind(PAD_ID)
    dropped = 0
    if idx > 8 and body[idx + 4:].count(0) == len(body) - idx - 4:
        kept = body[:idx - 8]
        dropped = 1
    else:
        kept = body
    if not dropped:
        print("nothing to strip")
        open(dst, "wb").write(d)
        return
    new_size = len(kept) + 24
    new_block = struct.pack("<Q", new_size) + kept + struct.pack("<Q", new_size) + MAGIC
    new_cd_off = block_start + len(new_block)
    out = bytearray(d[:block_start] + new_block + d[cd_off:eocd + 22])
    struct.pack_into("<I", out, len(out) - 22 + 16, new_cd_off)
    open(dst, "wb").write(out)
    print("dropped %d padding pairs, %d -> %d bytes" % (dropped, len(d), len(out)))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])

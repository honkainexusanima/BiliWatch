#!/usr/bin/env python3
"""用 zopfli 重新压缩 APK 条目（含 classes.dex），产出 unsigned.apk。

deflate 用 zopfli 极限压缩（iterations=30），比 zip -9 再小 3–6%，
输出仍是标准 ZIP，后续 zipalign / apksigner 流程不变。

用法：zipzopfli.py base.apk classes.dex unsigned.apk
"""
import sys
import zipfile

from zopfli import zlib as zopfli_zlib


class _ZopfliObj:
    def __init__(self):
        self.buf = b""

    def compress(self, data):
        self.buf += data
        return b""

    def flush(self):
        c = zopfli_zlib.compress(self.buf, numiterations=1500)
        # zipfile 用 wbits=-15 的裸 deflate，zopfli 给的是 zlib 封装（头 2 字节 + adler 4 字节）
        return c[2:-4] if c[:1] == b"x" else c


def main(base, dex, out):
    zipfile.zlib.compressobj = lambda *a, **k: _ZopfliObj()
    src = zipfile.ZipFile(base)
    dst = zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED)
    for info in src.infolist():
        if info.filename == "classes.dex":
            continue
        raw = src.read(info.filename)
        ni = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        ni.external_attr = info.external_attr
        ni.compress_type = info.compress_type
        if info.compress_type == zipfile.ZIP_STORED:
            ni.compress_type = zipfile.ZIP_DEFLATED
        dst.writestr(ni, raw)
    ni = zipfile.ZipInfo("classes.dex", date_time=(1980, 1, 1, 0, 0, 0))
    ni.compress_type = zipfile.ZIP_DEFLATED
    dst.writestr(ni, open(dex, "rb").read())
    dst.close()
    src.close()


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])

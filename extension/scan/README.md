# 扫码登录扩展（com.bili.watch.scan）

一台已登录的 BiliWatch 生成登录码，另一台用「扫一扫」或手动输入登录。

## 协议

`BWLOGIN1:<秒级时间戳>:<base64url(gzip(账号JSON))>:<HmacSHA256 前 16 位 hex>`，密钥 `biliwatch-scan-login-v1`，有效期 600 秒；账号 JSON 与主应用 `accounts_json` 结构一致。

## 与主包的关系

- 读账号：`content://com.bili.watch.session/session`（签名级权限 `com.bili.watch.READ_SESSION`）
- 写账号：`ContentResolver.call(... , "import", ...)`，由主包 `ScanSessionProvider` 写入账号表并切为当前登录
- 两包必须用同一 keystore 签名，否则拿不到签名级权限

## 未入库的大文件

以下文件体积较大，未随本次提交同步，可从已交付的 `BiliWatch-Scan-ext-1.0.apk` 或本地工程取：

- `src/com/bili/watch/scan/Theme.java`（扩展包自带主题）
- `src/com/bili/watch/scan/QrLoginActivity.java`（生成二维码）
- `src/com/bili/watch/scan/ScanActivity.java`（相机/相册/手动输入，改造自米游社 ScanLoginActivity）
- `src/io/nayuki/qrcodegen/*`（QR 编码器，与主包同源）
- `libs/zxing-core.jar`（二维码解码）

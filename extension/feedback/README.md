# 反馈助手扩展（com.watch.feedback）

米游社手表版与哔哩哔哩手表版共用同一个扩展包：页内按产品线切换，默认跟随已安装的宿主。

## 目录

- `src/com/watch/feedback/FeedbackAssistantActivity.java`：WebView 容器与 JS 桥（`deviceInfo` / `readStore` / `writeStore` / `copyText` / `closePage` / `toast`）
- `assets/feedback/index.html`：内置反馈页面（登录/注册、提交、管理员处理、导出）
- `res/drawable/ic_feedback.png`：图标
- `build.sh`：aapt2 → javac → R8 → zipalign → apksigner（与主包同一 keystore，`biliwatch`）

## index.html 的来源

本文件直接取自米游社手表版工程的 `extension/feedback/assets/feedback/index.html`，仅做三处改动：

1. 设备信息：`deviceInfo()` 的兜底对象增加 `apps: []`。
2. 产品线：新增 `PRODUCTS`、`hostList()`、`hostByName()`、`productName()`、`pickProduct()`、`productSwitch()`、`productShort()`，`envLine()` 改为按所选产品读取版本；登录页 `renderAuth()` 与首页 `renderHome()`、提交页 `renderCompose()` 都插入产品线切换；提交时条目写入 `product` 字段，列表与详情展示产品线。
3. 设置页增加“返回首页”入口。

## 混淆

必须整包 keep 并保留 `JavascriptInterface` 注解（见 `proguard-rules.pro`），否则 R8 去掉注解后 JS 桥调用全部失效，页面读不到宿主版本、也存不了数据。

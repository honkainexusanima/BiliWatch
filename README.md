# BiliWatch

哔哩哔哩手表版（非官方）。纯 Java 手写 View，无第三方依赖，构建产物约 160 KB，适配 240×320 小屏。

## 功能

- 首页信息流、热门、入站必刷、直播推荐、搜索（视频 / 番剧）
- 直播间：m3u8 播放、抽奖（天选时刻）、预约开播提醒、断流重连
- 视频详情、分P、简介、相关推荐、点赞 / 投币 / 收藏 / 稍后再看
- 播放器：硬件解码、倍速、清晰度、弹幕（行数/速度/透明度/字号）、跳片头片尾、后台播放、上下滑切条、听视频、本地文件播放
- 播放缓存：看过的视频整段落盘，退出播放器后保留，再看同一视频直接读本地（按链接里的清晰度分开存）
- 评论区：表情内联渲染、带图评论（最多 3 图）、写评论支持表情与图片/动图上传
- 关注动态：图文/视频/opus 动态流、表情与配图、发带图动态
- 私信：会话列表、文字·表情·图片收发、图片点击放大
- 个人中心：关注分组、UP 主投稿与数据、收藏夹、历史、消息中心、创作中心
- 多账号保存与切换、全应用备份 / 恢复
- 存储与缓存页：缓存总占用 + 图片/临时/播放缓存/下载残片/离线视频分项统计与逐项清理，自动清理策略（关 / 启动清 / 超 300MB / 超 500MB / 超 1GB）与上次清理记录
- 设置项（画质/循环/恢复播放/评论显示等）
- 检查更新：读取 GitHub 上的 `BiliWatch-update` 版本清单，比对 versionCode，下载后校验大小与 SHA-256 再交给系统安装器

## 构建

需要 Android SDK build-tools（含 aapt2、d8）与 JDK 17：

```sh
chmod +x build.sh   # 从网页/接口提交的文件不带执行位
SDK=/path/to/sdk JDK=/path/to/jdk ./build.sh
```

产物：`build/BiliWatch.apk`。

## 说明

- 非官方客户端，接口参考 [BiliTerminal-Revival](https://github.com/jiabenguiyi/BiliTerminal-Revival) 与 [Re-BiliTerminal](https://github.com/cyq114514/Re-BiliTerminal)。
- 仓库不含任何账号、Cookie 或签名文件；首次安装从零登录。
- 更新清单：https://github.com/honkainexusanima/BiliWatch-update

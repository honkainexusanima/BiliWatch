# BiliWatch

> 最新 2.9.242（versionCode 272）+ YouTube 扩展 1.5：媒体中心三类（收音机 1584 台 / 电视 245 频道 / 在线音乐）全部内置原生界面与自带播放器，媒体表联网取、离线有精简兜底；音乐新增歌单与专辑（网易云公开接口，整张列表 · 播放全部 · 全部下载带歌词）。本轮修掉三个实际问题：一、电台/电视台列表全空——首启读表拿不到内容却把空结果写进内存，之后再进永远不再重试；二、播放器切后台被系统回收后，前台服务与通知残留，声音还在放却没有界面可操作，现在主界面顶部有「正在播放」条、通知栏「关闭」会真正停止并释放；三、定时关闭除固定分钟外可以指定几点几分。


哔哩哔哩手表版（非官方）。纯 Java 手写 View，无第三方依赖，安装包约 400 KB，适配 240×320 小屏。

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
- 媒体中心（原生页面）：**收音机** 1584 个台（国内 134 + 世界 1450，按国家/类型筛、搜台、长按直接录一段）、**电视直播** 245 个频道（国内 48 + 国际 197，每条带备用源，坏源自动换、长按录屏）、**在线音乐** 网易云 / QQ / 酷狗 搜歌直连播放，版权受限时自动退到 B 站同名音频轨；音乐另支持**歌单**与**专辑**（搜索分类切换、封面列表、整张曲目、播放全部、全部下载并写 .lrc），单曲可看歌词、歌手、下载；三类都走应用自带播放器（后台续播、小窗、进度拖动）
- 媒体表联网获取（GitHub 原始文件 → 豆包 CDN → 安装包内精简表兜底），缓存 7 天；列表为空时页面内有「重新获取」，不会再把空表写进内存
- 播放器不丢：切后台被回收后主界面顶部「正在播放 · 标题」条一键回前台，右侧 × 彻底停止；通知栏「关闭」= 暂停 + 释放 + 收服务；从通知进到没有内容的播放器会直接提示而不是留一张不能操作的黑屏
- 定时关闭：15/30/60 分钟，或指定时刻（hh:mm，过了算明天，带 23/30/45/60/90 分钟快捷键）
- 后台播放：收音机 / 电视 / 音乐 / 普通视频切后台、熄屏、锁屏都不停；视频类会自动摘掉画面只留声音，回前台接回画面；通知栏与锁屏提供上一集 / 暂停 / 下一集 / 关闭
- 检查更新：读取 GitHub 上的 `BiliWatch-update` 版本清单，比对 versionCode，下载后校验大小与 SHA-256 再交给系统安装器

## 下载（2.9.242）

| 平台 | 包 |
| --- | --- |
| Android 7.0+（minSdk 24） | [BiliWatch-2.9.242.apk](https://aka.doubaocdn.com/s/alsAgR5luM) |
| Android 4.4+（minSdk 19） | [BiliWatch-2.9.242-lite.apk](https://aka.doubaocdn.com/s/RBr0CMMKGe) |
| YouTube 扩展 | [BiliWatch-YouTube-ext-1.5.apk](https://aka.doubaocdn.com/s/IcOhoLZ6j5) |
| Windows x64（内置 JRE） | [BiliWatch-2.9.242-win-x64.zip](https://aka.doubaocdn.com/s/Kyd48wo9D3) |
| Debian/Ubuntu | [biliwatch_2.9.242_amd64.deb](https://aka.doubaocdn.com/s/UwWlxfhEHo) |
| 通用便携包（需本机 Java 11+） | [BiliWatch-2.9.242-portable.zip](https://aka.doubaocdn.com/s/9kmgQ6d8FV) |
| macOS Intel | [BiliWatch-2.9.242-mac-x64.zip](https://aka.doubaocdn.com/s/CvQNqr8VSh) |
| macOS Apple 芯片 | [BiliWatch-2.9.242-mac-arm64.zip](https://aka.doubaocdn.com/s/D5VXQc8kNU) |
| 源码 | [BiliWatch-src-2.9.242.tgz](https://aka.doubaocdn.com/s/7BFFkVcoOa) · [BiliWatch-desktop-src-2.9.242.tgz](https://aka.doubaocdn.com/s/GOlImeDbD0) |

全部产物同步在 [Releases](https://github.com/honkainexusanima/BiliWatch-update/releases/tag/v2.9.242)。

## 构建

需要 Android SDK build-tools（含 aapt2、d8）与 JDK 17：

```sh
chmod +x build.sh   # 从网页/接口提交的文件不带执行位
SDK=/path/to/sdk JDK=/path/to/jdk ./build.sh
```

产物：`build/BiliWatch.apk`（minSdk 24）；`build.sh --lite` 出 `build-lite/BiliWatch-lite.apk`（minSdk 19 / Android 4.4+）。

## 说明

- 非官方客户端，接口接口均来自哔哩哔哩公开 Web API。
- 仓库不含任何账号、Cookie 或签名文件；首次安装从零登录。
- 更新清单：https://github.com/honkainexusanima/BiliWatch-update

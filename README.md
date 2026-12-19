# BiliWatch

哔哩哔哩手表版（非官方）。纯 Java 手写 View，无第三方运行时依赖，适配 240×320 小屏（可自适应）。当前版本 **2.9.204**（versionCode 234），构建产物约 344 KB。

最新构建与版本清单在 [BiliWatch-update](https://github.com/honkainexusanima/BiliWatch-update)；本仓库是客户端源码。

## 功能

- **看**：推荐、热门、分区（23 个区，最新/排行双视角，长按置顶常用区）、排行榜（18 个分区）、番剧影视榜（番剧/国创/电影/纪录片/电视剧）、每周必看、入站必刷、番剧索引、专栏榜、追番日历、话题广场
- **搜**：视频 / 番剧 / 影视 / 直播 / 专栏 / 用户六类，排序、时长、分区筛选，空状态直接铺热搜与搜索历史
- **播**：内置播放器（倍速、清晰度按片源过滤、字幕、弹幕行数/速度/透明度/字号/屏蔽/空降、跳片头片尾、后台播放、听视频、定时关闭、画面模式、可自定义侧栏、播放队列、缓存视频本地直放）；可作为系统“打开方式”和浏览器打开 B 站链接
- **互动**：点赞 / 投币 / 收藏（选择收藏夹）/ 分享 / 评论 / 楼中楼查看与回复 / 评论过滤器 / 举报 / 发带图评论与动态
- **直播**：一页切关注 / 推荐 / 八个分区，人气与最新排序，m3u8 播放、天选时刻抽奖、开播预约与断流重连，另有在线榜、粉丝勋章、充电榜
- **账号**：扫码（可配扫码助手）/ 网页 / 粘贴登录、多账号保存切换与并行操作、全应用备份恢复、设备间扫码登录
- **关注**：分组一览、成员查看、新建改名删除、批量合并删除、成员批量移组移出、粉丝列表与关注直播
- **我的**：空间、投稿、收藏夹、历史、稍后再看、消息中心（回复/@/赞/系统/私信）、创作中心、数据看板
- **个性化**：三列菜单、拖动排序、折叠不常用功能（独立折叠页可直接打开）、字体导入（压缩/完整两档）、语言包、图标包
- **其它**：存储与缓存分项统计与清理、检查更新（读 `BiliWatch-update` 的 `update.json`，校验大小与 SHA-256）

## 构建

需要 Android SDK build-tools（含 aapt2、d8）与 JDK 17：

```sh
chmod +x build.sh   # 从网页/接口提交的文件不带执行位
SDK=/path/to/sdk JDK=/path/to/jdk ./build.sh
```

产物：`build/BiliWatch.apk`。

## 桌面版（Windows / Debian）

与手机端共用同一套内核（`Net` WBI 签名 / Cookie / 设备指纹、`BiliApi` 全部接口、`Models`），界面用 Swing 重写，不依赖 Android 运行时。

| 平台 | 产物 | 说明 |
| --- | --- | --- |
| Windows 10/11 x64 | `BiliWatch-Desktop-2.9.204-Windows-x64.zip` | 内置 Java 17，解压双击 `BiliWatch.bat` |
| Debian / Ubuntu | `biliwatch_2.9.204_all.deb` | `sudo dpkg -i`，内置裁剪运行时 |
| 任意桌面 | `BiliWatch-Desktop-2.9.204-portable.zip` | 仅 jar + 脚本，需 Java 11+ |

下载：https://github.com/honkainexusanima/BiliWatch-update/releases/tag/desktop-v2.9.204
桌面端源码快照也在该 Release（`desktop-src-2.9.204.tgz`）。

自检：`java -jar BiliWatch.jar --selftest`（设备指纹 / 登录态 / 推荐 / 热门 / 排行 / 番剧榜 / 搜索 / 详情 / 取流 / 评论）。

## 说明

- 非官方客户端，接口均为哔哩哔哩公开 Web API。
- 仓库不含任何账号、Cookie 或签名文件；首次安装从零登录。
- 更新清单：https://github.com/honkainexusanima/BiliWatch-update

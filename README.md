当前版本：**2.9.211**（versionCode 241） · [下载 / Release](https://github.com/honkainexusanima/BiliWatch-update/releases/tag/v2.9.211)

# BiliWatch-update

BiliWatch 是面向小屏 / 手表（默认 240×320，可自适应）的非官方哔哩哔哩客户端，包名 `com.bili.watch`。本仓库是公开版本清单，客户端通过 `update.json` 检查更新；桌面版（Windows / Debian / macOS 双架构）也在同一个 Release 里。

## 当前版本

- 版本：**2.9.211**（versionCode 241）
- 主包：**356,634 字节**（约 348 KB）
- SHA-256：`4c81d43c4fab4be81c285418c8ed98e6db0dfd54a564d101139b38dd3c4080ef`
- 更新清单：[`update.json`](./update.json)

### 全部平台下载（CDN 直链）

| 平台 | 文件 | 直链 |
| --- | --- | --- |
| Android 7.0+ | BiliWatch-2.9.211.apk | https://aka.doubaocdn.com/s/jDeiZV6N9K |
| Windows x64（内置 JRE 17） | BiliWatch-Desktop-2.9.211-Windows-x64.zip | https://aka.doubaocdn.com/s/Wa9sVTZeaE |
| Debian / Ubuntu（内置运行时） | biliwatch_2.9.211_all.deb | https://aka.doubaocdn.com/s/cZbKbMS5Vn |
| 便携（需 Java 11+） | BiliWatch-Desktop-2.9.211-portable.zip | https://aka.doubaocdn.com/s/L3hUwro7o2 |
| macOS Intel（x86_64，内置运行时） | BiliWatch-Desktop-2.9.211-macOS-Intel.zip | https://aka.doubaocdn.com/s/5om44Zv2Md |
| macOS Apple 芯片（arm64，内置运行时） | BiliWatch-Desktop-2.9.211-macOS-AppleSilicon.zip | https://aka.doubaocdn.com/s/C6tm2bE4jd |
| 桌面可执行 jar | BiliWatch-2.9.211.jar | https://aka.doubaocdn.com/s/O9mxkvWHPG |
| 扫码助手 1.3 | 扫码助手-1.3.apk | https://aka.doubaocdn.com/s/xnnyZyHsHN |
| YouTube 扩展 1.2 | BiliWatch-YouTube-ext-1.2.apk | https://aka.doubaocdn.com/s/FHuKbXDGxn |

GitHub Release 同页有全部同一批附件与两端源码快照：https://github.com/honkainexusanima/BiliWatch-update/releases/tag/v2.9.211

### 2.9.211 压内存不减功能

- **封面不再整图解码**：改成按目标尺寸做子采样（`ImageReader.setSourceSubsampling`），1080P/4K 封面不会在内存里铺开，列表峰值直接降下来；缓存图统一转 RGB（头像保留透明）。
- 图片缓存从「固定 90 张」改成 **16MB 字节预算**，超出按最近最少使用淘汰。
- 启动参数收紧：`-Xms16m -Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=32m -XX:MaxMetaspaceSize=96m -XX:CompressedClassSpaceSize=32m`，写入 Windows 的 `BiliWatch.bat`、Linux 的 `run.sh`、deb 的 `biliwatch`、macOS 的 `BiliWatch.app/Contents/MacOS/BiliWatch`。
- 实测（同机同账号，首页 18 张封面）：GUI 峰值 RSS **283MB → 约 137MB（-52%）**，纯接口自检 **61MB**；功能一项没删，35 项自检仍全 PASS。
- 手动 `java -jar BiliWatch.jar` 不会带上这些参数，想省内存请用上面的启动脚本或安装包。

### 2.9.211 桌面端看得清 + 功能补齐

- **修“看不清”**：桌面按钮改成自绘圆角（不再跟随系统浅色主题，Windows 下不会出现白底浅字），全局皮肤统一深底白字，文本框/下拉/提示框一并改深色；基准字号 13 → 14，设置里新增「界面字号：小 13 / 标准 14 / 大 16 / 特大 18」，重启生效。
- 侧栏按「发现 / 我的 / 直播 / 系统」分组并可滚动，选中项高亮成主题色。
- 对照 bilibili.com 补齐 16 个页面，全部复用手机端同一套 `BiliApi`：每周必看（期数 → 当期视频）、入站必刷、稍后再看、追番（我的追番 / 番剧索引 / 国创 / 电影 / 电视剧 / 纪录片，进作品可看剧集并直接播）、关注、粉丝、关注分组（进组看成员）、我的空间（粉丝/关注/投稿数 + 投稿流）、消息、黑名单、粉丝勋章、硬币记录、经验记录、登录记录、大会员、专栏榜、番剧索引、话题广场、漫画、会员购、关注直播、直播分区。
- 番剧可直接播放：剧集列表走 `bangumiEpisodes`，点一话用同一套取流播，取不到才退回网页。
- 桌面自检扩到 35 项（推荐/热门/排行/番剧榜/搜索/详情/取流/评论 + 25 个新接口探活），带历史 Cookie 实测全 PASS。

### 2.9.211 修闪退 + 菜单去重

- **修「关注分组」点一下就闪退**：`FollowTagsActivity` 漏在 `AndroidManifest.xml` 注册，一点必然 `ActivityNotFoundException`；已补注册，并把全工程「所有 Activity 类 vs 清单声明」比对了一遍，其余 65 个都已注册。
- 菜单去掉三项重复磁贴，功能一个没少：
  - 「账号」→ 设置 → 账号（同一页）；
  - 「关于」→ 设置 → 关于（同一页）；
  - 「数据看板」→ 探索第一格（粉丝 / 关注 / 播放 / 获赞，硬笔流水在探索的硬币、经验记录里）。
- 首页「推荐 / 排行 / 关注 / 我的」四个页签本来就与热门、排行榜、动态、我的空间重叠，这几项保留了完整版（排行榜带分区筛选、动态页能转发点赞评论），只把纯重复的入口删掉。

### 2.9.208 macOS 双架构 + 一键自更新

- 新增 `BiliWatch.app`：Intel（x86_64）与 Apple 芯片（arm64）两个包，各自内置对应架构 Java 17 运行时。
- 桌面端「设置 → 更新」支持一键自更新：下载 jar → 校验 SHA-256 → 旧包改 `.bak` → 替换并重启（macOS 用 `open -n` 重开 app）。
- `update.json` 增 `macX64` / `macArm64` / `jarUrl` / `jarSha256`。

### 2.9.207 日程写入真实开播时间

- 预约直播加进系统日程时不再是「现在」，而是真实开播时间。三级解析：主播动态里的「直播预约」卡（`desc1.text` 形如 `12-16 23:30 直播`）→ 直播间的 `live_start_time` → 房间标题 / 简介里的日期（支持 `12-20 19:30`、`12月20日 19:30`、`2026-12-20 19:30`）。
- 预约列表每行显示开播时间，进列表后台最多补查 6 个。

### 2.9.206 直播预约加进日程

- 直播间与预约列表新增「日程」按钮，走 `Intent.ACTION_INSERT` + `CalendarContract` 写入系统日历，不申请日历权限。

### 2.9.204 功能去重

- 直播原来有三个入口（推荐直播 / 关注直播 / 直播分区），现合并成一张「直播」页：顶部横滑「关注 / 推荐 / 网游 / 手游 / 单机 / 娱乐 / 电台 / 虚拟 / 生活」，关注与推荐页自动隐藏人气/最新切换。
- 「探索」与「工具箱」本来就是同一批站内工具，合并为「探索」一页；工具箱页与独立热搜页删除（热搜已在搜索页空状态里），设置里的工具箱入口一并去掉。
- 「打开链接」并入「浏览器」：浏览器入口本身就是输网址 + B 站链接走原生页，重复的那个菜单项删掉，`LinkActivity` 只作为外链路由保留。
- 排行榜移出番剧 / 电影 / 电视剧 / 纪录片四个分区（`ranking/v2` 对它们返回 -400），这四类统一到「番剧影视榜」，不再有两套入口。

### 2.9.203 对照网页版补功能

- 新增「分区」总览，按网页版左侧分区列摆 23 个区（动画/番剧/国创/音乐/游戏/知识/科技/生活/影视/电影/电视剧/综艺…），进区可切「最新 / 排行」并可继续加载。
- 长按分区把常用区置顶，置顶名用强调色显示，存在本地，重开仍在。
- 排行榜扩到 18 个可用分区。
- 新增「番剧影视榜」：番剧 / 国创 / 电影 / 纪录片 / 电视剧五个榜，显示排名、评分、更新进度与追番人数，点条目直达番剧详情。

### 2.9.202 折叠项独立页

- 菜单底部“已折叠 N 项”改为打开专门的「已折叠的功能」页，不再跳去排序页。
- 每项带图标与名称，**点一下直接打开**；侧边“打开”按钮同效。
- **长按立即展开**，不用再去多选模式；底部“全部展开”一触恢复，旁边“排序”进拖动页。
- 空状态会直接告诉你去哪里折叠（菜单排序 → 折叠功能）。

### 2.9.201 关注分组可看可改

- 专门的群组管理页：分组名 + 人数，点行进组看成员，长按可重命名 / 删除 / 复制组名，内置组只读。
- 分组成员接口 `/x/relation/tag` 返回空时自动退回关注列表按 `tagid` 过滤，不再出现空组。
- 批量编辑：多选几个组一键「合并到…」（成员搬过去再删空组）或「删除」，带通知栈进度。
- 成员页「管理」新增「移组」与「移出」，批量把选中用户加进其它组（保留原组）或从当前组移出。

### 2.9.200 可作为浏览器 / 打开方式

- 新增独立入口 `BiliWatch 浏览器`，注册 http/https；设置 → 界面 → 接管网页链接 可关。
- B 站域名与短链直跳原生视频 / 番剧 / 直播间 / 空间 / 动态 / 专栏 / 搜索页；其余网址进内置极简浏览器。
- 支持 `bilibili://` / `bstar://` 协议转换；无 WebView 时给复制 / 外部打开出口。

### 2.9.199 扫码链路修复

- 登录码载荷 604 → 293 字符，二维码 85 格 → 61 格；扫码页铺满高度、4 格静区、亮度拉满、点开全屏。
- 主应用可自解 `BWLOGIN1`；助手未装 / 拒授权 / 只回文本均有可点补救入口；返回后状态自动刷新。

### 2.9.198 菜单折叠与独立图标

“折叠功能”模式 + 36 个独立矢量图标 + 折叠状态持久化。

### 2.9.197 工具箱精简

只保留 B 站 / YouTube 相关工具，删除约 40 项通用小工具，包体 360,730 → 340,250 字节。

## 功能概览

- **首页与内容**：推荐、热门、分区、排行、番剧影视榜、每周必看、番剧索引、专栏榜、搜索（含热搜）、动态、关注分组、追番追剧、稍后再看、收藏夹、历史、消息。
- **播放**：内置播放器、倍速、清晰度、字幕、弹幕、全屏、播放队列、后台播放、系统“打开方式”、缓存视频直接播放。
- **互动**：点赞、投币、收藏、分享、评论、楼中楼、评论过滤器、点踩与举报。
- **账号**：扫码 / 网页 / 粘贴登录、多账号切换、多账号并行操作、已关注识别、设备间扫码登录。
- **关注分组**：分组一览、成员查看、新建 / 改名 / 删除、批量合并与批量删除、成员批量移组 / 移出。
- **直播**：一张页切关注 / 推荐 / 各分区，人气与最新排序，另有在线榜、粉丝勋章、充电榜、预约直播。
- **浏览器**：可作为系统浏览器 / 打开方式；B 站链接走原生页，其他网址走内置极简浏览器。
- **个性化**：三列菜单、拖动排序、折叠不常用功能（有独立折叠页可直接打开）、字体导入、语言包、图标包。
- **更多**：探索页集中放追番日历、硬币 / 经验 / 登录记录、大会员、话题广场、笔记、番剧影视榜。
- **可选扩展**：YouTube 扩展（内嵌入口，不占桌面图标）、扫码助手、通知栈进度。

## 安装与扩展

1. 主包最低 Android 7.0（API 24），无需 Google 服务。
2. 扫码登录需另装 **扫码助手 1.3**：https://aka.doubaocdn.com/s/xnnyZyHsHN
3. **YouTube 扩展 1.2**：https://aka.doubaocdn.com/s/FHuKbXDGxn（无独立桌面图标，从菜单「YouTube」进入）

## 若干入口

- **看某个分区**：菜单 → 分区 → 点区名；顶部切「最新 / 排行」；长按区名可置顶常用区。
- **看直播**：菜单 → 直播 → 顶部横滑选关注 / 推荐 / 分区。
- **番剧影视榜**：探索 → 番剧影视榜。
- **折叠了功能又找不到？** 菜单底部「已折叠 N 项」→ 点一下就能打开，长按直接展开。
- **关注分组**：菜单 → 关注分组 → 点行进组；组内「管理」可批量取关 / 移组 / 移出；分组页「批量」可合并或删除多个组。
- **当浏览器**：任意应用点链接选“BiliWatch 浏览器”；不想要就设置 → 界面 → 接管网页链接 → 关。

## 更新与校验

客户端读取 `update.json` 中的 `versionCode`、`size`、`sha256`、`apkUrl`，下载后应校验 SHA-256。`scanUrl`、`youtubeExtUrl` 分别指向扫码助手与 YouTube 扩展。

## 说明

- 非官方第三方客户端，与哔哩哔哩官方无隶属关系。
- 仅使用账号自己的 Cookie 与公开接口，不上传到第三方服务器。
- 客户端源码：https://github.com/honkainexusanima/BiliWatch


## 桌面版

Windows / Debian / macOS 与手机端共用同一套内核（`Net`、`BiliApi`、`Models`、`Prefs`），功能对齐手机版。

- Windows x64：`BiliWatch-Desktop-2.9.211-Windows-x64.zip`（内置 Java 17，解压即用）
- Debian / Ubuntu：`biliwatch_2.9.211_all.deb`（内置裁剪运行时，装完命令 `biliwatch`）
- 便携：`BiliWatch-Desktop-2.9.211-portable.zip`（需 Java 11+）
- macOS Intel：`BiliWatch-Desktop-2.9.211-macOS-Intel.zip`
- macOS Apple 芯片：`BiliWatch-Desktop-2.9.211-macOS-AppleSilicon.zip`

桌面端（含 macOS）均内置检查更新；字小可在「设置 → 界面字号」放大：启动时静默检查一次，也可在「设置 → 更新 → 检查更新」；发现新版本可一键自更新（下载 jar、校验 SHA-256、替换后重启）。

## 全平台发布约定

每个版本的 Release 同页放全部平台的安装包：Android APK、扫码助手、YouTube 扩展、Windows x64（内置 JRE）、Debian/Ubuntu deb（内置运行时）、通用便携包、macOS Intel 与 Apple 芯片 .app，以及 Android / 桌面源码快照。清单是本仓库 `update.json`；桌面端（Windows / Debian / macOS，含 Intel 与 Apple 芯片）读 `desktop` 段，内置检查更新与一键自更新。

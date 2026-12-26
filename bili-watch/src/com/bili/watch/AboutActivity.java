package com.bili.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 关于：版本、检查更新、更新日志、开源地址。 */
public class AboutActivity extends Activity {
    private static final String[][] LOG = {
            {"2.9.245", "纯瘦身，功能一行没删。① 把混淆后的类名从 o 包里提到根包，名字更短，dex 再省一点；堆栈打印（带 PrintStream/PrintWriter 的那两个重载）也一并当空操作去掉。② 启动图标在 xxhdpi 里跟默认那张是同一张图，删掉重复的一份，改由系统按密度缩放。③ 实测：dex 812,532 → 811,604 字节，安装包 434,703 → 430,522 字节（低安卓版同比例下降）。顺便说清为什么只能挤出这么多：这个包的 91% 是 classes.dex，46,186 行手写代码编译后 R8 压到 811 KB，平均一行不到 18 字节；换更激进的新版 R8（根包命名 + 30 轮优化 + 更多 assumenosideeffects）实测只再省 928 字节，调试信息剥离、zopfli 极限压缩也早就做了；资源里 33 个图标全在用、电台电视台内置表已是兜底必需。再想大幅变小只有一条路——把少用的页面拆成首次打开自动下载的扩展包，那会改离线可用性，所以没动。"},
            {"2.9.244", "下载画质上不去的根子找到了：以前取流只用 durl（音视频打包好的单个 mp4），这条路 B 站最多只发到 1080P，4K/1080P60/HDR/杜比视界只在 DASH 里有，所以选项里永远看不到 4K，能选的 1080P 还常被降成 720P。现在下载分两条路：durl 给不到你要的档位、或者你要 4K 这类高画质时，自动改走 DASH，把视频轨和音频轨分别下下来，再用系统 MediaMuxer 合成一个普通 mp4（不依赖 ffmpeg，进度按 视频轨 0–70% / 音频轨 70–95% / 合成 95–100% 显示）。清晰度列表也改成把 DASH 的可用档位合进来，4K、1080P60、8K 会正常出现并标注「DASH 合成」。另外一句实话：4K 要登录且大会员，没登录只有 360P/480P，登录普通账号到 1080P，这是账号权限，客户端绕不过去——真降档了会明确告诉你「最高只到 X，按 X 下载」，不再默默下一个低清文件。"},
            {"2.9.243", "已下载的东西能导出到别处了。本地文件页里长按选中（可多选，文件夹也行），工具栏多了「导出」：Android 5.0 以上直接弹系统的选目录界面，目标可以挑下载、图片、内存卡任意目录，选过的路径会记住授权，下次还能写；4.4 那代系统没有这个界面，就导到 应用目录/导出 下面，数据线接电脑直接拷。复制在后台跑，只发进度提示不挡操作，重名自动加 (2)，导完告诉你成功几项、失败几项。"},
            {"2.9.242", "四件事。① 台网列表全空修好了：以前首次启动在界面上读表拿不到内容，会把“空结果”记进内存，之后怎么进都不再重试，于是电台/电视台一直是空；现在空结果不缓存、后台自动重试三次，内置一份精简表兜底离线也能看，两个页面空列表底下都多了「重新获取」，设置里的刷新也会真的清掉旧缓存。② 播放器在后台“人间蒸发”修好了：播放器被系统回收后前台服务与通知会残留，声音还在放却没有界面可操作；现在主界面顶部会显示「正在播放 · 歌名」条（点一下回到播放器、右侧×彻底停止），通知栏「关闭」也会真正暂停并释放播放器，播放器销毁时一并收掉服务，从通知点进空播放器会直接提示“没有正在播放的内容”而不是留一张不能动的黑屏。③ 定时关闭能指定时刻：除 15/30/60 分钟，新增「指定时刻关闭」，填几点几分（过了就算明天），带 23/30/45/60/90 分钟快捷键，到点暂停。④ 音乐更好用：搜索加了「歌单 / 专辑」两类，歌单专辑走网易云公开接口，点进去看整张列表、播放全部、全部下载（连歌词一起存到本地音乐目录）。"},
            {"2.9.241", "YouTube 扩展 1.5 瘦身 18%（67,056 → 54,782 字节），播放器整体改由主程序负责。① 扩展里那套 986 行的自带播放器整块删掉：界面、控制条、SurfaceView、倍速/线路/后台听全部不用再写一遍，点视频直接交给主程序播放器串流播放，画中画、投屏、画面比例、后台播放跟本站视频同一套。② 主程序播放器新增「直连地址」模式：扩展这种已经拿到可直连地址的来源不再先整段下载去嗅探 m3u8，点开即播，不浪费流量也不拖起播。③ 扩展侧新增轻量详情页，保留简介、点赞/踩、订阅频道、评论翻页、写评论、复制链接、浏览器打开和相关视频，功能没减。④ 列表长按进详情，单击直接播；图标资源 PNG 全部换无损 WebP，混淆去掉多余 keep，体积再降。"},
            {"2.9.240", "本地视频画面修复：① 打开本地文件时补上画面尺寸回调，之前尺寸读不到就只能铺满容器，横片竖片全被拉变形；现在按视频比例等比显示，上下（或左右）留黑边。② 本地横向视频在竖屏下会自动转横屏，退出时自动还原；长按菜单里可关掉自动转屏，也能「按视频比例转屏」手动切。③ 本地文件、录制的视频、电视直播都走同一套适配，切「画面模式」立即生效。"},
            {"2.9.239", "YouTube 扩展 1.3：彻底不用 WebView。① 扩展改成原生界面 + YouTube 官方 InnerTube JSON 接口，首页推荐、热门、订阅、搜索、频道页、播放列表、历史、稍后观看、喜欢的视频全部原生加载，滚动不再卡网页。② 播放改成系统 MediaPlayer 直链播放：360p/720p 可选、0.75～2 倍速、前后 10 秒、仅音频后台听（息屏也放），并内置 ANDROID / IOS / TV / WEB / 移动网页五条线路自动切换，全被挡时再走公共 Invidious 镜像取直链。③ 详情页有简介、评论（可写评论）、点赞、踩、订阅频道，评论与相关视频都是原生列表。④ 登录只靠本机 Cookie（含 SAPISID 自动做 SAPISIDHASH 鉴权），不再需要网页登录页。⑤ 主应用里点 YouTube 视频改为交给扩展原生播放，不再用 IFrame 嵌网页；扩展包同时支持被 YouTube 链接直接唤起。"},
            {"2.9.238", "网页登录确认 + 扫码助手 1.4。① 电脑/别的设备显示 B 站登录二维码时，手机系统相机或扫码助手扫出的 passport 确认链接，现在点「用其他应用打开」能选 BiliWatch：里面列出本机已登录账号，选哪个就用哪个替网页确认，网页随即登录（只把 qrcode_key 发给官方确认接口，Cookie 不出本机）。② 扫码助手 1.4 换成多档解码：全帧 → 中央裁剪 → 反色三档，每第三帧放开二维码/一维码全码制，静态图还加四向旋转与全局二值化；预览提到 960×720，新增补光按钮，缓冲区按相机要求归还，不再扫两下就卡死。③ 扫到网页登录码不再只说「本扩展不管」，直接给你交接到主应用确认。"},
            {"2.9.237", "本地文件管理防闪退。① 目录读不出来（外置卡拔了、目录被系统清掉、没有权限）时不再直接崩，自动退回该分类根目录并提示一句；单条文件的名称/大小/时间读失败只跳过那一条。② 文件时间一直显示成 5 万年以后——毫秒时间戳被当成秒又乘了 1000，现在按毫秒格式化。③ 打开本地视频/音乐时路径改用百分号编码传给播放器，中文、空格、带 # 的名字以前会打不开甚至崩，现在照常播。④ 删除/移动/改名/新建全部加了兜底与上限：深目录删除限 16 层、移动目标最多列 300 个、全部页最多汇总 3000 条，改完只提示失败原因，不会整页闪退。"},
            {"2.9.236", "纯瘦身，一行功能没删。① 换用新版 R8（9.6.3，比 build-tools 里那个 3.3 收得更彻底）重跑混淆压缩，dex 从 809 KB 降到 772 KB；② 三个 activity 的图标跟主图标本是同一张，改成资源别名，不再重复打包三份；③ 顺手把日志/堆栈打印的调用点一并去掉。安装包 418 KB → 405 KB，低安卓版 427 KB → 414 KB，界面与功能与上一版完全一致。"},
            {"2.9.235", "三件事。① 电视源全量复核：247 个频道逐个按「序号是否推进 / 有没有 ENDLIST / 分片是否冻结」三轮采样，确认此前 26 个疑似坏源其实是正常直播；另修好 16 个——浙江九个频道原来挂的 cztv 主站流是固定三段死循环（就是「老内容一直播」的来源），换成 cztv 直播边缘流；东方卫视换 bestv 148 线路、CCTV-14 换央视 kcdnvip 线路、湖南卫视换芒果直播流、Caracol 换备用线路，MTV Classic BR→MTV Live、Nickelodeon Teen→Nick Jr.、Al Arabiya English→Al Arabiya，删掉 CBS Sports HQ、ABC TV Plus 两个彻底无源的台，现 245 个（国内 48 / 国际 197）。② 媒体表改成 GitHub 原始文件优先、CDN 兜底，以后换源只改仓库文件，装好的客户端刷新即生效。③ 换新图标；主线程异常不再弹「应用已停止」，记完栈提示一句就自动回主界面。"},
            {"2.9.230", "修两处。① 关注分组：B 站 /x/relation/tag 的 data 直接是成员数组，老代码按 {list:[...]} 读，每次都解析失败退回「全部关注」，而 followings 的 tagid 参数官方早就不认了，于是点哪个分组进去看到的都是同一份全量关注。现在数组/对象两种形状都认，分组名、人数、成员对得上。② 视频评论区：热度排序本来就不带新评论，发完还停在热评第一页，自己那条永远看不到。现在发送成功会自动切到按时间、把刚发的那条本地置顶显示并打「我」标记，服务端列表带上它之后本地副本自动撤掉；评论工具条新增「我的」筛选，一键只看自己的评论。"},
            {"2.9.229", "长按手势重新排了一遍，复制不再跟正常长按抢。以前每个文字控件都自己吃下长按去「弹复制」，结果卡片/行/磁贴上长按想开菜单（稍后再看、置顶、改片单、删笔记…）时，只要按到标题那行字就被复制截胡，菜单永远出不来；反过来按在字的缝隙里才出菜单，手感完全不一致。现在长按只有一个裁判：先看这块文字自己有没有长按动作，再看外层最近的带长按的容器，都没有才轮到复制。同时把按钮/磁贴里的说明文字（原来被 noCopy 挂了个空手势）改成真正的穿透，点字和点按钮一个效果；正文/登录信息/崩溃栈这类整段文本改成系统可选可拉选，长按出系统的复制全选菜单，不再弹自制面板；长按判定也从写死的 800ms 收到系统标准 500ms。"},
            {"2.9.228", "播放页终于有歌词了。原来点歌只是把音频地址丢给播放页，播放页只有画面/弹幕/字幕三层，歌词只藏在长按歌曲进的详情页里，所以「一放歌就没词」。现在从在线音乐点播会带上歌名、歌手、音源和 id，播放页后台拉词（先按音源 id 取，取不到再拿「歌名 歌手」跨网易/QQ/酷狗找一遍），底部三行滚动显示，当前行加粗高亮；底栏新增「词」键一键开关（关掉后进度条照常，长按仍可看整首），点歌词弹出全屏时间轴列表，可复制。开关状态记在设置里。"},
            {"2.9.227", "两件事：① 媒体表改成联网获取——1550 个电台、226 个频道的表不再打进安装包，首次打开收音机/电视时从豆包 CDN 拉一次，落在 files/media/radio.txt 与 tv.txt，之后秒开；缓存满 7 天后台静默换新，设置 → 媒体 → 「刷新电台/电视表」可手动更新。安装包因此少了 57KB。② 拿汉字当图标的按钮全部换成真图形：chip / pill / 强调按钮里凡是单字（刷、榜、搜、删、图、音、发、镜、存、选、体、回、大、自、‹、⋯ 等）一律显示矢量图标，不再出现「一个字当图标」的样子；图标取自 icons 包或自绘矢量，点按区域不变。"},
            {"2.9.226", "三处变化：① 投屏修好——以前只取设备描述里第一个 controlURL，常拿到 RenderingControl 而不是 AVTransport，电视必然拒收；现在按 service 挑 AVTransport，相对路径按描述文件目录解析，SSDP 同时问 MediaRenderer / AVTransport / ssdp:all 三类。中转服务补上 HEAD 与 Content-Type 透传（电视投屏前常先发 HEAD 探长度，老代码把回体也发了就会被判协议错），直播流也能投了（之前只认点播的 info.url）。② 菜单里的「我的关注」「粉丝」并入最上面的账号框：框里直接显示 UID · 关注 · 粉丝，点进去是账号管理处，里面有账号切换与账号签到入口。③ 账号管理处每个账号都显示等级 / 关注 / 粉丝（公开接口，不用切 Cookie），右上角一键展开/折叠，单张卡片点一下也能单独折。顺带把电台与电视频道表从 JSON 换成紧凑文本，包体和内存都小一点，功能一条没少。"},
            {"2.9.225", "新增两件事：① 录音/录像——收音机、电视直播、B 站直播都能录。做法是对着正在播的流地址直接抓字节落盘（不走录屏、不用额外权限）：普通音频流存 mp3/aac，HLS 按分片拼成 ts，FLV 存 flv。入口有三处：播放器底栏的「录制」（直播/串流才有）、电视频道列表右侧红点、收音机列表长按，B 站直播间控制条也有「录制」。录制期间前台服务撑住，通知栏显示已录时长和体积，可直接在通知里停；成品落在 Android/data/com.bili.watch/files/recordings。② 本地文件页——正在下载 / 视频 / 音乐 / 录制 / 全部 五个分类，能自建多级文件夹，选中后批量删除、移动、置顶、改名，点文件直接用播放器打开。菜单里叫「本地文件」。"},
            {"2.9.224", "在线音乐补三项：① 歌词——三家平台都能取词，本平台取不到就去别家按「歌名 歌手」找，逐行带时间显示；② 歌手——名字、头像、热门歌列表、简介（网易走歌手介绍接口，QQ 取歌手详情），列表里点一首直接播；③ 下载——存到手机音乐目录并同时写一份 .lrc 同名歌词，也能一键复制音频直链。列表里长按任意一首进这个页面。QQ 搜索因官方接口开始风控，改走聚合接口（带数字 id、歌手 mid、封面），换平台兜底；网易歌手简介改用介绍接口，曲线救国。"},
            {"2.9.223", "全量体检电台与电视频道：1551 个电台逐个试播，18 个不通的逐个换路径/换头部重试，17 个恢复（Icecast 服务器要 /stream 路径、灵商的 old 域名换新域名），1 个确实停播（TNT Atlanta）移除，现存 1550 个。228 个电视频道全部复检，France 24 换源，ESPN8 The Ocho 与 CNN Originals 已无可用源移除，现存 226 个（国内 48 / 国际 178）；CCTV-5+ / CCTV-16 全网只剩 AV1 源，标签注明「仅AV1」。"},
            {"2.9.222", "电视直播修通：之前给所有直播流硬塞 B 站 Referer，大量电视台（尤其境外）直接 403；现在按桌面浏览器 UA 请求、只对需要的站带 Referer。播放前先把主播放列表拆开，跳过设备解不了的 AV1、挑合适 H.264 子码流再播；同频道备用源失败自动往下换。全部频道重新体检：CCTV-5+/16 补 H.264 源，Stadium、i24NEWS、CNN Originals 换源，9 个确实无源的台移除，共 231 个（国内 48 / 国际 183）。"},
            {"2.9.209", "修「关注分组」闪退：这个页面漏在清单里注册，点进去必然 ActivityNotFound；已补上。菜单去掉三项重复磁贴：账号（设置→账号已有）、关于（设置→关于已有）、数据看板（并入探索第一格），功能都还在。"},
            {"2.9.208", "桌面端新增 macOS 版（Intel 与 Apple 芯片各一个 .app，内置 Java 运行时），并支持一键自更新：查到新版直接下载校验 sha256 后替换 jar 并重启。"},
            {"2.9.207", "日程改用真实开播时间：从主播的动态「直播预约」卡（形如 12-20 19:30 直播）解析，其次用直播间开播时间，再次从房间标题/简介里认日期时间；预约列表也会显示开播时间，查不到才退回当前时间。"},
            {"2.9.206", "直播预约可加进系统日程：直播间点「预约」后会问一次，已预约的直播间出现「日程」按钮；直播页新增「预约」分区，列表里每行都能一键加日程或取消预约。"},
            {"2.9.205", "清理失效与重复：去掉课堂/综艺两个取不到内容的分区，番剧与资讯隐藏不可用的「排行」，国创等空区直接进排行；菜单去掉与设置重复的缓存入口，抽屉去掉重复的账号与关于；看板只留数据，不再重复菜单入口。"},
            {"2.9.204", "去重：直播三入口并成一页、探索与工具箱合并、链接入口并入浏览器；排行榜移出番剧影视分区。"},
            {"2.9.203", "补齐分区浏览（最新/排行、长按置顶）、排行榜扩到 21 个分区、新增番剧影视榜。"},
            {"2.9.202", "修复扫码与分享；评论、动态、私信可发图。"},
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.applyMetrics(this);
        setContentView(build());
    }

    private View build() {
        FrameLayout root = Ui.pageRoot(this);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 8), Ui.statusH(this), Ui.dp(this, 8), 0);
        page.addView(Ui.topBar(this, "关于", v -> finish(), null));

        ScrollView scroll = Ui.scrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);

        LinearLayout hero = Ui.row(this);
        hero.setBackground(Ui.glass(this, 14));
        hero.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        TextView logo = Ui.bold(this, "B", 18, 0xFFFFFFFF);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(Ui.stroke(0x55FB7299, 0x99FB7299, 14, this));
        hero.addView(logo, Ui.lp(Ui.dp(this, 42), Ui.dp(this, 42)));
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 8), 0, 0, 0);
        col.addView(Ui.bold(this, "BiliWatch", 13, Ui.TEXT));
        col.addView(Ui.text(this, "版本 " + Update.myName(this) + " · 240×320 手表版", 8, Ui.SUB));
        col.addView(Ui.text(this, "com.bili.watch", 8, Ui.SUB));
        hero.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        list.addView(hero, Cards.fullWidth(this, 4));

        list.addView(row("检查更新", "读版本清单，有新版可下", v -> Update.manual(this)));
        list.addView(row("更新日志", "2.9.2 起的版本记录", v -> showLog()));
        list.addView(row("开源地址", "github.com/honkainexusanima/BiliWatch", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("repo",
                        "https://github.com/honkainexusanima/BiliWatch"));
                Ui.toast(this, "仓库地址已复制");
            }
        }));

        list.addView(crashBlock(), Cards.fullWidth(this, 6));

        TextView foot = Ui.text(this, "非官方客户端，与官方无关", 8, Ui.SUB);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        list.addView(foot);

        scroll.addView(list, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return root;
    }

    /** 崩溃记录直接放本页，不再单独开一个页面。 */
    private View crashBlock() {
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.glass(this, 12));
        box.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "崩溃记录", 10, Ui.TEXT), Ui.lp(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = Ui.chip(this, "清空");
        clear.setOnClickListener(v -> {
            if (Crash.list().length() == 0) {
                Ui.toast(this, "没有记录");
                return;
            }
            Sheet.confirm(this, "清空崩溃记录？", "只删崩溃栈信息", "清空", () -> {
                Crash.clear();
                setContentView(build());
            });
        });
        head.addView(clear, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 22)));
        box.addView(head);

        org.json.JSONArray arr = Crash.list();
        if (arr.length() == 0) {
            TextView ok = Ui.text(this, "没有闪退记录", 8.5f, Ui.SUB);
            ok.setPadding(0, Ui.dp(this, 4), 0, 0);
            box.addView(ok);
            return box;
        }
        int shown = 0;
        for (int i = arr.length() - 1; i >= 0 && shown < 3; i--) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            shown++;
            final org.json.JSONObject item = o;
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(0x0DFFFFFF, 8, this));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            TextView nm = Ui.text(this, o.optString("name"), 8.5f, Ui.TEXT);
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(nm);
            card.addView(Ui.text(this, Crash.time(o.optLong("t")) + " · "
                    + o.optString("ver"), 8f, Ui.SUB));
            card.setOnClickListener(v -> showStack(item));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 4);
            box.addView(card, lp);
        }
        if (arr.length() > 3) {
            TextView more = Ui.text(this, "共 " + arr.length() + " 条，只显示最近 3 条", 8f, Ui.SUB);
            more.setPadding(0, Ui.dp(this, 3), 0, 0);
            box.addView(more);
        }
        return box;
    }

    private void showStack(final org.json.JSONObject o) {
        String text = o.optString("name") + "\n\n" + o.optString("thread") + " 线程\n\n"
                + o.optString("stack");
        TextView tv = Ui.text(this, text, 8, Ui.TEXT);
        Ui.selectable(tv);
        tv.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
        ScrollView sc = Ui.scrollView(this);
        sc.addView(tv);
        Sheet.view(this, Crash.time(o.optLong("t")), sc, "复制", () -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("crash", text));
                Ui.toast(this, "已复制到剪贴板");
            }
        });
    }

    private View row(String title, String sub, View.OnClickListener click) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.glass(this, 12));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, title, 10, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView arrow = Ui.text(this, "›", 12, Ui.SUB);
        head.addView(arrow);
        card.addView(head);
        card.addView(Ui.text(this, sub, 8, Ui.SUB));
        card.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 4), 0, 0);
        card.setLayoutParams(lp);
        return card;
    }

    private void showLog() {
        StringBuilder sb = new StringBuilder();
        for (String[] row : LOG) {
            sb.append("● ").append(row[0]).append('\n').append(row[1]).append("\n\n");
        }
        TextView tv = Ui.text(this, sb.toString().trim(), 8.5f, Ui.TEXT);
        tv.setLineSpacing(Ui.dp(this, 2), 1f);
        ScrollView sc = Ui.scrollView(this);
        sc.addView(tv);
        Sheet.view(this, "更新日志", sc, "知道了", null);
    }



    public static Intent intent(Activity a) {
        return new Intent(a, AboutActivity.class);
    }
}

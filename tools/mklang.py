#!/usr/bin/env python3
# 生成 BiliWatch 内置语言包：英文手工词表 + 米游社同键复用 + 繁体自动转换
import json, os, re, glob, sys
sys.path.insert(0, os.path.dirname(__file__))
from lang2 import EN2
from lang_ja2 import JA2

SRC = '/home/user/Doubao/chats/38458771780405762/bili-watch/src/com/bili/watch'
MI = '/home/user/Doubao/chats/38455948808671234/MiyousheWatch/language'
OUT = '/home/user/Doubao/chats/38458771780405762/bili-watch/assets/lang'

import opencc
s2tw = opencc.OpenCC('s2twp')

# ---- 手工英文（高频界面词，共 3 次以上出现） ----
EN = {
 "弹幕": "Danmaku", "界面": "Interface", "稍后再看": "Watch later", "加载失败": "Failed to load",
 "投币": "Coin", "请先登录": "Please sign in", "加载更多结果": "Load more", "读取失败": "Failed to read",
 "已赞": "Liked", "标准": "Standard", "未登录": "Not signed in", "收藏夹": "Favorites",
 "没有更多了": "No more", "详": "Info", "搜": "Search", "移除": "Remove", "私信": "Direct message",
 "分享": "Share", "赞 ": "Like ", "已投币": "Coined", "退出登录": "Sign out",
 "我的关注": "My followings", "发送失败：": "Send failed: ", "小": "Small", "大": "Large",
 "中": "Medium", "热": "Hot", "章": "Chapter", "删": "Delete", "发": "Post", "听": "Listen",
 "赞": "Like", "藏": "Save", "镜": "Cast", "链": "Link", "播": "Play", "追番": "Bangumi",
 "人气": "Popularity", "抽奖": "Lottery", "精简": "Lite", "网络": "Network", "发弹幕": "Send danmaku",
 "视频 ": "Video ", "跳到 ": "Jump to ", " 个账号": " accounts", "发送失败": "Send failed",
 " 条回复": " replies", "关注分组": "Groups", "操作失败": "Action failed", "跟随系统": "Follow system",
 "处理中…": "Processing…", "没认出这个链接": "Unrecognized link", "360P 省流": "360P Saver",
 "480P 均衡": "480P Balanced", "720P 清晰": "720P Clear", "第": "No.", "弹": "Danmaku",
 "字": "Text", "笔": "Pen", "截": "Shot", "定": "Pin", "满": "Full", "稍": "Later",
 "币": "Coin", "投": "Coin", "向": "For you", "锁": "Lock", "评": "Comment", "速": "Speed",
 "屏": "Screen", "组": "Group", "粉": "Fans", "秒": "sec", "签名": "Bio", "空间": "Space",
 "番剧": "Bangumi", "清理": "Clean", "投票": "Vote", "创建": "Create", "新建": "New",
 "最新": "Latest", " 个": " items", "排行": "Ranking", "直播": "Live", "影视": "Movies",
 "手势": "Gestures", "投稿": "Uploads", " 天前": " days ago", "黑名单": "Blocklist",
 "已暂停": "Paused", "清晰度": "Quality", "已开奖": "Drawn", "发动态": "Post",
 "完成 ": "Done ", "按热度": "By heat", "按时间": "By time", "已点赞": "Liked",
 "已解锁": "Unlocked", "换一张": "Change", "分P（": "Part (", "主题色": "Accent color",
 "复制全文": "Copy all", "[消息]": "[Message]", " 小时前": " hours ago",
 "系统通知": "System notices", "画面模式": "Screen mode", "视频详情": "Video details",
 "全部显示": "Show all", "播放最多": "Most played", "入站必刷": "Must watch",
 "关注直播": "Following live", "播放全部": "Play all", "取消收藏": "Unfavorite",
 "直播间 ": "Live room ", "还没有评论": "No comments yet", "新建收藏夹": "New folder",
 "默认清晰度": "Default quality", "播放失败：": "Play failed: ", "4K 超清": "4K Ultra",
 "清空全部缓存": "Clear all cache", "加载更多投稿": "More uploads",
 "系统不支持选图": "Picker unsupported", "已加入稍后再看": "Added to watch later",
 "还在取流，稍等": "Fetching stream…", "没有 UP 主信息": "No uploader info",
 "1080P+ 高码率": "1080P+ High bitrate",
 # 设置项
 "应用图标": "App icon", "扫码登录": "QR sign-in", "设备间扫码登录": "Cross-device QR",
 "网页登录": "Web sign-in", "恢复已屏蔽推荐": "Restore hidden",
 "播放页按钮": "Player buttons", "弹幕字号": "Danmaku size", "界面边距": "Screen margins",
 "清空下载": "Clear downloads", "清空接口缓存": "Clear API cache", "版本": "Version",
 "清除全部本地数据": "Wipe local data", "洗脑循环": "Loop", "长按倍速": "Long-press speed",
 "滑动手势": "Swipe gestures", "从上次进度继续": "Resume last position",
 "线路失败自动换线": "Auto-switch CDN", "播放时保持常亮": "Keep screen on",
 "后台播放": "Background play", "同步观看进度": "Sync progress", "视频 AI 总结": "AI summary",
 "隐私模式（不记录观看）": "Privacy mode", "启动即听视频": "Start in audio mode",
 "高能进度条": "Highlight bar", "播放缓存": "Play cache", "退出即删缓存": "Clear on exit",
 "合并重复弹幕": "Merge duplicate danmaku", "强制为滚动弹幕": "Force scrolling danmaku",
 "圆屏适配": "Round screen fit", "24 小时制": "24-hour clock",
 "列表显示封面": "Show covers", "回复我的提醒": "Reply notices",
 "＠我 提醒": "Mention notices", "收到的赞提醒": "Like notices",
 "私信入口": "DM entry", "仅 Wi-Fi 下载": "Wi-Fi only downloads",
 "举报入口": "Report entry", "热评优先排序": "Hot comments first", "强制 HTTPS": "Force HTTPS",
 # 菜单磁贴补充
 "区": "Areas", "动": "Feed", "必": "Picks", "聊": "Chat", "关": "Following",
 "史": "History", "创": "My space", "存": "Cache", "列": "Queue", "账": "Accounts",
 "设": "Settings", "资": "Profile", "直": "Live", "排": "Rank",
}

JA = {
 "弹幕": "コメント", "界面": "画面", "稍后再看": "後で見る", "加载失败": "読み込み失敗",
 "投币": "コイン", "请先登录": "ログインしてください", "加载更多结果": "さらに読み込む",
 "读取失败": "取得失敗", "已赞": "いいね済み", "未登录": "未ログイン", "收藏夹": "お気に入り",
 "没有更多了": "これ以上ありません", "移除": "削除", "私信": "メッセージ", "分享": "共有",
 "退出登录": "ログアウト", "我的关注": "フォロー中", "小": "小", "大": "大", "中": "中",
 "热": "人気", "删": "削除", "发": "投稿", "听": "音声", "赞": "いいね", "藏": "保存",
 "链": "リンク", "播": "再生", "追番": "アニメ", "网络": "ネットワーク",
 "发弹幕": "コメント送信", "关注分组": "グループ", "跟随系统": "システム設定",
 "处理中…": "処理中…", "第": "第", "评": "コメント", "速": "速度", "屏": "画面",
 "签名": "自己紹介", "空间": "スペース", "番剧": "アニメ", "清理": "クリア",
 "投票": "投票", "创建": "作成", "新建": "新規", "最新": "最新", "排行": "ランキング",
 "直播": "ライブ", "影视": "映画・ドラマ", "手势": "ジェスチャー", "投稿": "投稿",
 "黑名单": "ブロック", "已暂停": "一時停止", "清晰度": "画質", "按热度": "人気順",
 "按时间": "時間順", "主题色": "テーマ色", "系统通知": "システム通知",
 "视频详情": "動画詳細", "全部显示": "すべて表示", "播放全部": "すべて再生",
 "还没有评论": "コメントはまだありません", "应用图标": "アプリアイコン",
 "扫码登录": "QR ログイン", "网页登录": "Web ログイン", "弹幕字号": "コメント文字サイズ",
 "界面边距": "画面の余白", "版本": "バージョン", "洗脑循环": "ループ再生",
 "滑动手势": "スワイプ操作", "后台播放": "バックグラウンド再生",
 "同步观看进度": "視聴位置を同期", "视频 AI 总结": "AI 要約", "播放缓存": "再生キャッシュ",
 "圆屏适配": "丸型画面対応", "24 小时制": "24 時間表示", "列表显示封面": "一覧にサムネ表示",
 "仅 Wi-Fi 下载": "Wi-Fi のみでダウンロード", "强制 HTTPS": "HTTPS を強制",
 "区": "エリア", "动": "動画", "聊": "チャット", "关": "フォロー", "史": "履歴",
 "创": "マイページ", "存": "キャッシュ", "列": "キュー", "账": "アカウント",
 "设": "設定", "资": "プロフィール",
}

def load_mi(lang):
    p = os.path.join(MI, lang + '.json')
    try:
        return json.load(open(p, encoding='utf-8'))['strings']
    except Exception:
        return {}

def collect():
    out = set()
    for f in glob.glob(os.path.join(SRC, '*.java')):
        s = open(f, encoding='utf-8').read()
        for m in re.finditer(r'"((?:[^"\\\n]|\\.)*)"', s):
            t = m.group(1)
            if not re.search(r'[\u4e00-\u9fff]', t):
                continue
            if len(t) > 22 or 'http' in t or '\n' in t or t.startswith('%'):
                continue
            out.add(t)
    return out

cands = collect()
mi_en = load_mi('en')

en = {}
# 米游社同键复用（仅当候选里真的有这条）
for k, v in mi_en.items():
    if k in cands and k not in en and v and len(v) < 90:
        en[k] = v.strip() if not k.endswith(' ') else v
en.update(EN)
en.update(EN2)
en = {k: v for k, v in en.items() if k in cands or k in EN}

os.makedirs(OUT, exist_ok=True)

def write(code, name, strings):
    doc = {"version": 1, "code": code, "name": name,
           "strings": {k: v for k, v in strings.items() if v}}
    p = os.path.join(OUT, code + '.json')
    json.dump(doc, open(p, 'w', encoding='utf-8'), ensure_ascii=False,
              separators=(',', ':'))
    print(code, len(doc['strings']), os.path.getsize(p))

write('en', 'English', en)
CN_KEYS = list(en.keys())
JA.update(JA2)
write('ja', '日本語', {k: v for k, v in JA.items() if k in cands})

# 繁体：原文转繁体，键仍是源码里的简体
# 单字映射（与 LangT.java 同源），逐字转换已能覆盖的条目不再进词表
chars = set()
for f in glob.glob(os.path.join(SRC, '*.java')):
    for m in re.finditer(r'[\u4e00-\u9fff]', open(f, encoding='utf-8').read()):
        chars.add(m.group(0))
CH = {}
for c in chars:
    t = s2tw.convert(c)
    if t != c and len(t) == 1:
        CH[c] = t

def per_char(s):
    return ''.join(CH.get(c, c) for c in s)

tw = {}
for k in list(en.keys()) + list(CN_KEYS):
    if k in tw:
        continue
    v = s2tw.convert(k)
    if v != k and v != per_char(k):
        tw[k] = v
TW_FIX = {"退出登录": "登出", "已退出登录": "已登出", "去登录": "前往登入",
          "登录": "登入", "已登录：": "登入中：", "重新登录": "重新登入"}
for k, v in TW_FIX.items():
    if k in cands:
        tw[k] = v
write('zh-TW', '繁體中文', tw)

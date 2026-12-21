/*!
 * watch-tv.js —— 电视直播模块（从《英汉手表词典》抽离）
 * 依赖：hls.min.js（同目录；未提前引入时自动加载）、watch-core.js（toast）
 * 引入：<script src="watch-core.js"></script>
 *       <script src="hls.min.js"></script>
 *       <script src="watch-tv.js"></script>
 * 接口：WatchTV.open() / close() / stop() / play(i) / step(n) / toggle() / hits(q,limit) / info()
 * 特点：央视 18 路官方 HLS 源 + 国内/国际频道 250+，分类筛选、小窗、画中画、只听声音。
 * 样式：默认随脚本注入；也可删掉脚本里的 CSS 改用 <link rel="stylesheet" href="watch-tv.css">
 */
(function(){
  if(window.WatchTV)return;
  var CSS="/* 电视直播模块样式 —— 抽取自《英汉手表词典》 */\n/* ===== 电视直播 ===== */\n.tv{position:fixed;top:0;left:0;right:0;bottom:0;z-index:56;background:#f5f2ea;display:none;flex-direction:column}\n\nbody.dark .tv{background:#0d1211}\n\nbody.tvopen .tv{display:flex}\n\n.tvhead{height:46px;flex:none;display:flex;align-items:center;padding:0 8px;border-bottom:1px solid #e2dccd;background:#fffdf8}\n\nbody.dark .tvhead{background:#141b18;border-bottom-color:#26302b}\n\n.tvback{width:40px;height:38px;border:0;background:none;color:#1f5c4d;font-size:23px;line-height:36px;padding:0;position:relative;z-index:2}\n\nbody.dark .tvback{color:#8fbfae}\n\n.tvttl{flex:1;font-size:14.5px;font-weight:600;color:#16201c;text-align:center;margin-left:-40px;white-space:nowrap;overflow:hidden;pointer-events:none}\n\nbody.dark .tvttl{color:#e8f0ea}\n\n.tvminibtn{width:40px;height:36px;border:0;border-radius:8px;background:#e6efe9;color:#1f5c4d;font-size:11px;margin-right:4px}\n\nbody.dark .tvminibtn{background:#1b2722;color:#8fbfae}\n\n.tvoff{width:40px;height:36px;border:0;border-radius:8px;background:#f3e4df;color:#9a4433;font-size:12px}\n\nbody.dark .tvoff{background:#3a2622;color:#e0b8ad}\n\n.tvtabs{height:32px;box-sizing:border-box;flex:none;display:flex;gap:0;padding:3px 8px;background:#f5f2ea}\n\nbody.dark .tvtabs{background:#0d1211}\n\n.tvtabs button{flex:1;height:26px;border:1px solid #e2dccd;border-radius:13px;background:#fffdf8;color:#3f4a45;font-size:11px;padding:0;margin-right:3px}\n\n.tvtabs{position:relative}\n\n.tvtabs button.tvcatbtn{flex:none;width:92px;border-color:#1f5c4d;color:#1f5c4d;background:#edf4ef;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;padding:0 4px}\n\n.tvcats{display:none;position:absolute;z-index:8;top:78px;left:0;right:0;height:34px;white-space:nowrap;overflow-x:auto;overflow-y:hidden;-webkit-overflow-scrolling:touch;background:#fffdf8;border-bottom:1px solid #e2dccd;padding:4px 8px;box-sizing:border-box;box-shadow:0 3px 10px rgba(20,40,30,.12)}\n\nbody.tvcatopen .tvcats{display:block}\n\n.tvcats button{height:25px;border:1px solid #e2dccd;border-radius:12px;background:#fffdf8;color:#3f4a45;font-size:11px;padding:0 9px;margin-right:5px;vertical-align:top}\n\n.tvcats button.on{border-color:#1f5c4d;color:#fff;background:#1f5c4d;font-weight:600}\n\nbody.dark .tvcats{background:#141b18;border-bottom-color:#26302b}\n\nbody.dark .tvcats button{background:#141b18;border-color:#26302b;color:#b6c4bb}\n\nbody.dark .tvcats button.on{border-color:#2c6a58;color:#fff;background:#2c6a58}\n\nbody.dark .tvtabs button.tvcatbtn{background:#17241f;border-color:#2c6a58;color:#8fbfae}\n\n.tvtabs button.on{border-color:#1f5c4d;color:#1f5c4d;font-weight:600;background:#edf4ef}\n\nbody.dark .tvtabs button{background:#141b18;border-color:#26302b;color:#b6c4bb}\n\nbody.dark .tvtabs button.on{border-color:#2c6a58;color:#8fbfae;background:#17241f}\n\n.tvstage{height:132px;flex:none;position:relative;background:#050807;overflow:hidden}\n\nbody.tvlisten .tvstage{height:54px}\n\nbody.tvchan .tvstage{height:0}\n\n#tvVideo{width:100%;height:100%;display:block;background:#050807;object-fit:contain}\n\nbody.tvlisten #tvVideo{opacity:0}\n\n.tvmsg{position:absolute;left:0;right:0;top:50%;margin-top:-15px;text-align:center;color:#b9c7bf;font-size:11px;line-height:16px;padding:0 14px;pointer-events:none}\n\n.tvmsg.hide{display:none}\n\n.tvlistenbox{display:none;position:absolute;left:0;right:0;top:0;bottom:0;align-items:center;justify-content:center;gap:0;color:#cfe3d8}\n\nbody.tvlisten .tvlistenbox{display:flex}\n\n.tvlistenbox .eq{font-size:18px;color:#8fbfae;margin-right:8px}\n\n.tvlistenbox .tx{font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:230px}\n\n.tvmeta{height:24px;flex:none;display:flex;align-items:center;padding:0 10px;gap:0}\n\n#tvName{flex:1;min-width:0;font-size:12px;font-weight:600;color:#254239;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\nbody.dark #tvName{color:#dfe9e2}\n\n#tvSt{flex:none;font-size:10px;color:#7d837c;margin-left:6px}\n\n.tvctl{height:46px;flex:none;display:flex;gap:0;padding:0 8px 6px;align-items:stretch}\n\n.tvctl button{flex:1;height:40px;border:0;border-radius:9px;background:#eef3ef;color:#254239;font-size:13px;padding:0;min-width:40px;margin-right:4px}\n\n.tvctl button:last-child{margin-right:0}\n\n.tvctl button.main{flex:1.35;background:#1f5c4d;color:#fff;font-size:18px}\n\n.tvctl button.on{background:#dbe9df;color:#1f5c4d;font-weight:600}\n\nbody.dark .tvctl button{background:#1b2722;color:#dfe9e2}\n\nbody.dark .tvctl button.main{background:#2c6a58}\n\nbody.dark .tvctl button.on{background:#24382f;color:#8fbfae}\n\n.tvminibox{display:none;position:fixed;right:8px;bottom:8px;width:176px;height:124px;z-index:210;background:#050807;border-radius:10px;overflow:hidden;box-shadow:0 6px 18px rgba(0,0,0,.45);border:1px solid #3a5147}\n\nbody.tvminion .tvminibox{display:block}\n\n.tvminih{height:26px;display:flex;align-items:center;background:#1f302a;color:#dbe9df;padding:0 3px 0 6px;touch-action:none;cursor:move}\n\n.tvminih .tvminit{flex:1;font-size:10px;white-space:nowrap;overflow:hidden}\n\n.tvminih button{width:25px;height:22px;border:0;border-radius:5px;background:#34483f;color:#dbe9df;font-size:9px;padding:0;margin-left:2px;white-space:nowrap}\n\n#tvMiniPiP{width:32px;font-size:8px;letter-spacing:-.5px}\n\n.tvminiv{position:absolute;left:0;right:0;top:26px;bottom:0}\n\n.tvminiv video{width:100%;height:100%;display:block;object-fit:contain;background:#000}\n\n.tvlist{flex:1;min-height:0;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:0 16px 18px 8px}\n\n.tvrow{display:flex;align-items:center;height:41px;border-bottom:1px solid #efe9db;gap:0}\n\nbody.dark .tvrow{border-bottom-color:#1d2622}\n\n.tvrow.on{background:#edf4ef;border-radius:7px}\n\nbody.dark .tvrow.on{background:#17241f}\n\n.tvnum{width:24px;flex:none;text-align:center;font-size:10px;color:#9aa49e;margin-right:2px}\n\n.tvrow .nm{flex:1;min-width:0;font-size:12.5px;color:#16201c;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\nbody.dark .tvrow .nm{color:#e8f0ea}\n\n.tvrow .tag{flex:none;font-size:9px;color:#7d837c;border:1px solid #e2dccd;border-radius:8px;padding:1px 4px;line-height:13px;margin-left:5px}\n\n.tvrow .go{width:32px;height:32px;flex:none;border:0;border-radius:16px;background:#1f5c4d;color:#fff;font-size:13px;padding:0;margin-left:6px}\n\n.tvempty{padding:26px 10px;text-align:center;color:#7d837c;font-size:12px;line-height:1.8}";
  var HTML="<section class=\"tv\" id=\"tv\">\n <div class=\"tvhead\"><button class=\"tvback\" id=\"tvBack\" aria-label=\"返回\">‹</button><div class=\"tvttl\">电视直播</div><button class=\"tvminibtn\" id=\"tvMiniBtn\">小窗</button><button class=\"tvoff\" id=\"tvOff\">停止</button></div>\n <div class=\"tvtabs\" id=\"tvTabs\"><button data-g=\"cn\" class=\"on\">国内频道</button><button data-g=\"intl\">国际频道</button><button class=\"tvcatbtn\" id=\"tvCatBtn\">全部 ▾</button></div>\n <div class=\"tvcats\" id=\"tvCats\"></div>\n <div class=\"tvstage\" id=\"tvStage\">\n  <video id=\"tvVideo\" playsinline webkit-playsinline preload=\"none\" x5-video-player-type=\"h5\"></video>\n  <div class=\"tvmsg\" id=\"tvMsg\">选择频道开始收看<br>支持直播与“听电视”后台播放</div>\n  <div class=\"tvlistenbox\"><span class=\"eq\">♪</span><span class=\"tx\" id=\"tvListenTx\">听电视 · 未选择频道</span></div>\n </div>\n <div class=\"tvmeta\"><span id=\"tvName\">未选择频道</span><span id=\"tvSt\">就绪</span></div>\n <div class=\"tvctl\">\n  <button id=\"tvPrev\" aria-label=\"上一个频道\">‹‹</button>\n  <button class=\"main\" id=\"tvPlay\" aria-label=\"播放\">▶</button>\n  <button id=\"tvNext\" aria-label=\"下一个频道\">››</button>\n  <button id=\"tvListen\" aria-label=\"听电视\">听</button>\n  <button id=\"tvChan\" aria-label=\"频道列表\">频道</button>\n  <button id=\"tvFull\" aria-label=\"全屏\">全屏</button>\n </div>\n <div class=\"tvlist\" id=\"tvList\"></div>\n</section>\n<div class=\"tvminibox\" id=\"tvMiniBox\">\n <div class=\"tvminih\" id=\"tvMiniHead\"><span class=\"tvminit\">小窗</span><button id=\"tvMiniPlay\">❚❚</button><button id=\"tvMiniPiP\">画中画</button><button id=\"tvMiniExpand\">还原</button><button id=\"tvMiniClose\">✕</button></div>";
  function withHls(cb){
    if(window.Hls){cb();return;}
    var base='';
    try{
      var cs=document.currentScript||(function(){var a=document.getElementsByTagName('script'),i;for(i=a.length-1;i>=0;i--){if(/watch-tv\.js/.test(a[i].src||''))return a[i];}return null;})();
      base=(cs&&cs.src||'').replace(/watch-tv\.js.*$/,'');
    }catch(e){base='';}
    var sc=document.createElement('script');sc.src=base+'hls.min.js';
    sc.onload=function(){cb();};sc.onerror=function(){cb();};
    document.head.appendChild(sc);
  }
  function boot(){
    if(!document.getElementById('wd-tv-style')){
      var st=document.createElement('style');st.id='wd-tv-style';
      st.appendChild(document.createTextNode(CSS));document.head.appendChild(st);
    }
    if(!document.getElementById('wd-WatchTV-root')){
      var box=document.createElement('div');box.id='wd-WatchTV-root';box.innerHTML=HTML;document.body.appendChild(box);
    }
(function(){
 if(window.__tvInit)return;window.__tvInit=1;
 var V=document.getElementById('tvVideo'),LIST=document.getElementById('tvList'),MSG=document.getElementById('tvMsg');
 var NAME=document.getElementById('tvName'),ST=document.getElementById('tvSt'),PLAY=document.getElementById('tvPlay');
 var LISTEN=document.getElementById('tvListen'),TABS=document.getElementById('tvTabs'),LBOXF=document.getElementById('tvListenTx'),CHAN=document.getElementById('tvChan');
 var MINIBOX=document.getElementById('tvMiniBox'),MINIHOST=document.getElementById('tvMiniHost'),MINIPLAY=document.getElementById('tvMiniPlay'),MINIHEAD=document.getElementById('tvMiniHead');
  var CATS=document.getElementById('tvCats'),CATBTN=document.getElementById('tvCatBtn');
 var CH=[
  {n:'CCTV-1 综合',g:'cn',t:'央视',u:['https://ldncctvwbcdtxy.liveplay.myqcloud.com/ldncctvwbcd/cdrmldcctv1_1/index.m3u8?b=200-2100']},
  {n:'CCTV-2 财经',g:'cn',t:'央视',u:['https://ldocctvwbcdks.v.kcdnvip.com/ldocctvwbcd/cdrmldcctv2_1/index.m3u8?b=200-2100']},
  {n:'CCTV-3 综艺',g:'cn',t:'央视',u:['https://ldocctvwbcdks.v.kcdnvip.com/ldocctvwbcd/cdrmldcctv3_1/index.m3u8?b=200-1200']},
  {n:'CCTV-4 中文国际',g:'cn',t:'央视',u:['https://ldocctvwbcdbd.a.bdydns.com/ldocctvwbcd/cdrmldcctv4_1/index.m3u8?b=200-2100']},
  {n:'CCTV-5 体育',g:'cn',t:'央视',u:['https://ldcctvwbcdtxy.liveplay.myqcloud.com/ldcctvwbcd/cdrmldcctv5_1/index.m3u8?b=200-2100']},
  {n:'CCTV-5+ 体育赛事',g:'cn',t:'央视',u:['https://hlslive1-byte-w4.volcfcdn.com/live/hls_cdrm/enc1/av1/cctv5plus/main.m3u8?b=200-2100']},
  {n:'CCTV-6 电影',g:'cn',t:'央视',u:['https://ldocctvwbcdtxy.liveplay.myqcloud.com/ldocctvwbcd/cdrmldcctv6_1/index.m3u8?b=200-1200']},
  {n:'CCTV-7 国防军事',g:'cn',t:'央视',u:['https://ldocctvwbcdbyte.volcfcdn.com/ldocctvwbcd/cdrmldcctv7_1/index.m3u8?b=200-2100']},
  {n:'CCTV-8 电视剧',g:'cn',t:'央视',u:['https://ldocctvwbcdbd.a.bdydns.com/ldocctvwbcd/cdrmldcctv8_1/index.m3u8?b=200-1200']},
  {n:'CCTV-9 纪录',g:'cn',t:'央视',u:['https://ldocctvwbcdbyte.volcfcdn.com/ldocctvwbcd/cdrmldcctv9_1/index.m3u8?b=200-2100']},
  {n:'CCTV-10 科教',g:'cn',t:'央视',u:['https://ldocctvwbcdbyte.volcfcdn.com/ldocctvwbcd/cdrmldcctv10_1/index.m3u8?b=200-2100']},
  {n:'CCTV-11 戏曲',g:'cn',t:'央视',u:['https://ldocctvwbcdks.v.kcdnvip.com/ldocctvwbcd/cdrmldcctv11_1/index.m3u8?b=200-2100']},
  {n:'CCTV-12 社会与法',g:'cn',t:'央视',u:['https://ldocctvwbcdks.v.kcdnvip.com/ldocctvwbcd/cdrmldcctv12_1/index.m3u8?b=200-2100']},
  {n:'CCTV-13 新闻',g:'cn',t:'央视',u:['https://ldncctvwbcdbyte.volcfcdn.com/ldncctvwbcd/cdrmldcctv13_1/index.m3u8?b=200-2100']},
  {n:'CCTV-14 少儿',g:'cn',t:'央视',u:['https://ldocctvwbcdbyte.volcfcdn.com/ldocctvwbcd/cdrmldcctv14_1/index.m3u8?b=200-2100']},
  {n:'CCTV-15 音乐',g:'cn',t:'央视',u:['https://ldocctvwbcdbyte.volcfcdn.com/ldocctvwbcd/cdrmldcctv15_1/index.m3u8?b=200-2100']},
  {n:'CCTV-16 奥林匹克',g:'cn',t:'央视',u:['https://hlslive1-bd-w4.a.bdydns.com/live/hls_cdrm/enc1/av1/cctv16/main.m3u8?b=200-2100']},
  {n:'CCTV-17 农业农村',g:'cn',t:'央视',u:['https://ldocctvwbcdbd.a.bdydns.com/ldocctvwbcd/cdrmldcctv17_1/index.m3u8?b=200-2100']},

  {n:'浙江卫视',g:'cn',t:'综合',u:['https://ali-m-l.cztv.com/channels/lantian/channel01/1080p.m3u8']},
  {n:'浙江钱江都市',g:'cn',t:'都市',u:['https://ali-m-l.cztv.com/channels/lantian/channel02/1080p.m3u8']},
  {n:'浙江经济生活',g:'cn',t:'经济',u:['https://ali-m-l.cztv.com/channels/lantian/channel03/1080p.m3u8']},
  {n:'浙江影视娱乐',g:'cn',t:'影视',u:['https://ali-m-l.cztv.com/channels/lantian/channel04/1080p.m3u8']},
  {n:'浙江民生休闲',g:'cn',t:'生活',u:['https://ali-m-l.cztv.com/channels/lantian/channel05/1080p.m3u8']},
  {n:'浙江新闻',g:'cn',t:'新闻',u:['https://ali-m-l.cztv.com/channels/lantian/channel06/1080p.m3u8']},
  {n:'浙江教育科技',g:'cn',t:'科教',u:['https://ali-m-l.cztv.com/channels/lantian/channel07/1080p.m3u8']},
  {n:'浙江少儿',g:'cn',t:'少儿',u:['https://ali-m-l.cztv.com/channels/lantian/channel08/1080p.m3u8']},
  {n:'浙江国际',g:'cn',t:'国际',u:['https://ali-m-l.cztv.com/channels/lantian/channel10/1080p.m3u8']},
  {n:'安徽卫视',g:'cn',t:'综合',u:['https://restream.pdtvhd.com/memfs/c1cd2ed0-3b2b-4c25-af98-a7fb0b1eb130.m3u8']},
  {n:'CCTV+ 1',g:'cn',t:'新闻',u:['https://cd-live-stream.news.cctvplus.com/live/smil:CHANNEL1.smil/playlist.m3u8']},
  {n:'CCTV+ 2',g:'cn',t:'新闻',u:['https://cd-live-stream.news.cctvplus.com/live/smil:CHANNEL2.smil/playlist.m3u8']},
  {n:'河北卫视',g:'cn',t:'综合',u:['https://event.pull.hebtv.com/live/live101.m3u8']},
  {n:'哈尔滨新闻',g:'cn',t:'新闻',u:['https://stream.hrbtv.net/xwzh/playlist.m3u8']},
  {n:'哈尔滨影视',g:'cn',t:'影视',u:['https://stream.hrbtv.net/yspd/playlist.m3u8']},
  {n:'荆门新闻',g:'cn',t:'新闻',u:['https://stream.jmtv.com.cn/xwzh/sd/live.m3u8']},
  {n:'赤峰综合',g:'cn',t:'综合',u:['https://play1-qk.nmtv.cn/live/1735546697341033.m3u8']},
  {n:'白城综合',g:'cn',t:'综合',u:['https://stream2.jlntv.cn/baicheng1/sd/live.m3u8']},
  {n:'四平综合',g:'cn',t:'综合',u:['https://stream2.jlntv.cn/sptv/sd/live.m3u8']},
  {n:'西藏卫视中文',g:'cn',t:'综合',u:['https://pili-live-hls-zdzz-tv.zzxwcm.cn/zdzz-tv/nqzh.m3u8']},
  {n:'西藏卫视藏语',g:'cn',t:'民族',u:['https://live.vtibet.cn/live/ZYWS20261016.stream.m3u8']},
  {n:'安多卫视',g:'cn',t:'民族',u:['https://play.kankanlive.com/live/1711956137852982.m3u8']},
  {n:'湖南经济',g:'cn',t:'经济',u:['https://p8.vzan.com/slowlive/415983998730568937/live.m3u8']},
  {n:'ABN China',g:'cn',t:'华侨',u:['https://mediaserver.abnvideos.com/streams/abnchina.m3u8']},
  {n:'东方卫视',g:'cn',t:'综合',u:['https://bp-resource-dfl.bestv.cn/155/3/video.m3u8']},
  {n:'河南梨园',g:'cn',t:'戏曲',u:['https://dxtx.hntv.tv/live/lypd.m3u8?txSecret=10c771842a0be59e8b575d765173ec96&txTime=7B923E0A&wsSecret=7ef43c411006a93e219ff26c270cd17e&wsTime=1794683078']},
  {n:'河南文物宝库',g:'cn',t:'文化',u:['https://dxtx.hntv.tv/live/wwbk.m3u8?txSecret=317b89626134fd6bea6e129455b5ff18&txTime=7C4C635C&wsSecret=554143bee5572056cf58f534ef258505&wsTime=1794683078']},
  {n:'河南武术',g:'cn',t:'体育',u:['https://dxtx.hntv.tv/live/wssj.m3u8?txSecret=c38b4d31ba4c45c6babb5c47132123e3&txTime=7ABB976A&wsSecret=4e7e5ffff236954da6e999ad1b783163&wsTime=1794683078']},
  {n:'内蒙古卫视',g:'cn',t:'综合',u:['https://play1-qk.nmtv.cn/live/1769652018126032.m3u8']},
  {n:'如皋综合',g:'cn',t:'综合',u:['https://l.cztvcloud.com/channels/lantian/SXshengzhou1/720p.m3u8']},
  {n:'延边卫视',g:'cn',t:'综合',u:['https://srs.iyb983.cn/video/CYS/index.m3u8']},
  {n:'湖南卫视',g:'cn',t:'综合',u:['https://txmov2.a.kwimgs.com/bs3/video-hls/5199687338554291078_hlsb.m3u8']},
  {n:'AL24 News',g:'intl',t:'阿尔及利亚 · 新闻',u:['https://cdn.live.easybroadcast.io/abr_corp/66_al24_u4yga6h/corp/66_al24_u4yga6h_240p/chunks.m3u8']},
  {n:'Aagaaz Times',g:'intl',t:'印度 · 新闻',u:['https://live1.ottlive.co.in/aagaaztimes/index.m3u8']},
  {n:'Afghanistan Intl',g:'intl',t:'阿富汗 · 新闻',u:['https://hls.afintl.com/hls/stream.m3u8']},
  {"n":"BBC News","g":"intl","t":"新闻","u":["https://vs-hls-push-ww-live.akamaized.net/x=4/i=urn:bbc:pips:service:bbc_news_channel_hd/t=3840/v=pv14/b=5070016/main.m3u8"]},
  {"n":"CNN","g":"intl","t":"新闻","u":["https://d3bp6dwmpbdajl.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-ury0meh5m4nzm/index.m3u8"]},
  {"n":"ABC News","g":"intl","t":"新闻","u":["https://abc-news-dmd-streams-1.akamaized.net/out/v1/701126012d044971b3fa89406a440133/index.m3u8"]},
  {"n":"NBC News NOW","g":"intl","t":"新闻","u":["https://nbculocallive.akamaized.net/hls/live/2037098/sandiego/stream1/master.m3u8"]},
  {"n":"CBS News 24/7","g":"intl","t":"新闻","u":["https://jmp2.uk/plu-6350fdd266e9ea0007bedec5.m3u8"]},
  {"n":"Fox News Channel","g":"intl","t":"新闻","u":["https://tvsen6.aynaott.com/foxnews/index.m3u8"]},
  {"n":"Sky News","g":"intl","t":"新闻","u":["https://dash4.antik.sk/live/test_skynews/playlist.m3u8"]},
  {"n":"Sky News Arabia","g":"intl","t":"新闻","u":["https://live-stream.skynewsarabia.com/c-horizontal-channel/horizontal-stream/index.m3u8"]},
  {"n":"Al Jazeera","g":"intl","t":"新闻","u":["https://live-hls-apps-aja-fa.getaj.net/AJA/01.m3u8"]},
  {"n":"Al Jazeera English","g":"intl","t":"新闻","u":["https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8"]},
  {"n":"DW English","g":"intl","t":"新闻","u":["https://amg01644-amg01644c1-amgplt0343.playout.now3.amagi.tv/ts-eu-w1-n2/playlist/amg01644-amg01644c1-amgplt0343/playlist.m3u8"]},
  {"n":"DW Arabic","g":"intl","t":"新闻","u":["https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/master.m3u8"]},
  {"n":"France 24","g":"intl","t":"新闻","u":["https://freem3u.xyz/api/live/play.m3u8?vid=10007"]},
  {"n":"France 24 Arabic","g":"intl","t":"新闻","u":["https://live.france24.com/hls/live/2037222-b/F24_AR_HI_HLS/master_2300.m3u8"]},
  {"n":"Euronews","g":"intl","t":"新闻","u":["https://cdn-euronews.akamaized.net/live/eds/euronews-pl/26382/index.m3u8"]},
  {"n":"Euronews English","g":"intl","t":"新闻","u":["https://dash4.antik.sk/live/test_euronews/playlist.m3u8"]},
  {"n":"CNBC UK","g":"intl","t":"新闻","u":["https://amg01079-nbcuuk-amg01079c2-samsung-gb-1258.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"TRT World","g":"intl","t":"新闻","u":["https://dash2.antik.sk/live/test_trt_world_atktv/playlist.m3u8"]},
  {"n":"TRT Arabi","g":"intl","t":"新闻","u":["https://tv-trtarabi.medya.trt.com.tr/master.m3u8"]},
  {"n":"TRT Haber","g":"intl","t":"新闻","u":["https://tv-trthaber.medya.trt.com.tr/master.m3u8"]},
  {"n":"NHK World-Japan","g":"intl","t":"新闻","u":["https://cdn.pishow.tv/ott/live/455/master.m3u8"]},
  {"n":"CGTN","g":"intl","t":"新闻","u":["https://amg00405-rakutentv-cgtn-rakuten-i9tar.amagi.tv/master.m3u8"]},
  {"n":"CGTN Arabic","g":"intl","t":"新闻","u":["https://dash3.antik.sk/live/test_cgtn_arb_tizen/playlist.m3u8"]},
  {"n":"CGTN French","g":"intl","t":"新闻","u":["https://amg01314-cgtn-amg01314c2-rakuten-us-1319.playouts.now.amagi.tv/cgtn-fr-rakuten/playlist.m3u8"]},
  {"n":"RT DE","g":"intl","t":"新闻","u":["https://rt-ger.rttv.com/dvr/rtdeutsch/playlist.m3u8"]},
  {"n":"RT India","g":"intl","t":"新闻","u":["https://mumbai-edge.smartplaytv.in/RTIndia/index.m3u8"]},
  {"n":"Arirang TV","g":"intl","t":"新闻","u":["https://freem3u.xyz/api/live/play.m3u8?vid=111"]},
  {"n":"Arirang UN","g":"intl","t":"新闻","u":["https://amdlive-ch02-ctnd-com.akamaized.net/arirang_2ch/smil:arirang_2ch.smil/playlist.m3u8"]},
  {"n":"i24NEWS Arabic","g":"intl","t":"新闻","u":["https://hlspackager.akamaized.net/live/DB/i24_ARABIC/HLS/i24_ARABIC.m3u8"]},
  {"n":"i24NEWS French","g":"intl","t":"新闻","u":["https://i24newsfrench-cdn.encoders.immergo.tv/master.m3u8"]},
  {"n":"i24NEWS Hebrew","g":"intl","t":"新闻","u":["https://i24newshebrew-cdn.encoders.immergo.tv/master.m3u8"]},
  {"n":"Rai News 24","g":"intl","t":"新闻","u":["https://d3k8wzt41aflvx.cloudfront.net/RAINEWS24/Live.m3u8"]},
  {"n":"Antena 3 CNN","g":"intl","t":"新闻","u":["https://live77cdn2.antenaplay.ro/live2_aws4_sdi02/live2_aws4_sdi02_5000k.m3u8"]},
  {"n":"CNA (Singapore)","g":"intl","t":"新闻","u":["https://d2e1asnsl7br7b.cloudfront.net/7782e205e72f43aeb4a48ec97f66ebbe/index.m3u8"]},
  {"n":"NDTV","g":"intl","t":"新闻","u":["https://yupprestreamliveus.akamaized.net/v1/vglive-sk-401405/0194a671d8dd1ebd416a3e0a8a4524/0194a67abb941ebd47043cd206ba4f/main.m3u8"]},
  {"n":"NDTV 24x7","g":"intl","t":"新闻","u":["https://raw.githubusercontent.com/amazeyourself/adaptive-streams/refs/heads/main/streams/in/YuppTV/NDTV24x7.m3u8"]},
  {"n":"NDTV India","g":"intl","t":"新闻","u":["https://backupndtvindiaelemarchana.akamaized.net/hls/live/2004134/ndtvindia/master_1.m3u8"]},
  {"n":"TV5 News","g":"intl","t":"新闻","u":["https://cdn.pishow.tv/ott/live/387/master.m3u8"]},
  {"n":"B1","g":"intl","t":"新闻","u":["https://hls02ns.antenaplay.ro/hls/b1-tv-hd/index.m3u8"]},
  {"n":"LCI","g":"intl","t":"新闻","u":["https://r.eu.cdn-redge.media/livehls/oeu/mt/live/lci/live.livx/playlist.m3u8"]},
  {"n":"ntv","g":"intl","t":"新闻","u":["https://protokolldns.xyz/ntv.l.i.v.e5547892023/index.m3u8"]},
  {"n":"CP24","g":"intl","t":"新闻","u":["https://tvsen6.aynaott.com/cp24/index.m3u8"]},
  {"n":"NCTV","g":"intl","t":"新闻","u":["https://pantera1-100gb-cl-movistar.dps.live/nctv/nctv.smil/playlist.m3u8"]},
  {"n":"Red+","g":"intl","t":"新闻","u":["https://inforedvos.lcdn.claro.net.co/Content/HLS_HLS_DIR/Live/channel(REDMASHDWEB)/master.m3u8"]},
  {"n":"WELT","g":"intl","t":"新闻","u":["https://dash4.antik.sk/live/test_welt_tizen/playlist.m3u8"]},
  {"n":"CNews","g":"intl","t":"新闻","u":["https://raw.githubusercontent.com/Paradise-91/ParaTV/main/streams/canalplus/cnews-dm.m3u8"]},
  {"n":"TVN24","g":"intl","t":"新闻","u":["https://edge.essastream.com/vozzmedia/index.m3u8"]},
  {"n":"VoA TV","g":"intl","t":"新闻","u":["https://voa-ingest.akamaized.net/hls/live/2033874/tvmc06/playlist.m3u8"]},
  {"n":"Telesur English","g":"intl","t":"新闻","u":["https://mblenmain01.telesur.ultrabase.net/mblivev3/hd/playlist.m3u8"]},
  {"n":"Telesur","g":"intl","t":"新闻","u":["https://mblesmain01.telesur.ultrabase.net/mbliveMain/hd/playlist.m3u8"]},
  {"n":"Times Now Navbharat","g":"intl","t":"新闻","u":["https://yupprestreamliveus.akamaized.net/v1/vglive-sk-717514/main.m3u8"]},
  {"n":"24 News","g":"intl","t":"新闻","u":["https://cdn4.mjunoon.tv:8087/streamtest/146M/chunks.m3u8"]},
  {"n":"Aaj Tak","g":"intl","t":"新闻","u":["https://feeds.intoday.in/aajtak/api/aajtakhd/master.m3u8"]},
  {"n":"ERT News","g":"intl","t":"新闻","u":["https://ert-ucdn.broadpeak-aas.com/bpk-tv/ERTNews/default/index.m3u8"]},
  {"n":"Belarus-24","g":"intl","t":"新闻","u":["https://ngtrk.dc.beltelecom.by/ngtrk/smil:belarus24.smil/playlist.m3u8"]},
  {"n":"Perviy Informationniy","g":"intl","t":"新闻","u":["https://ngtrk.dc.beltelecom.by/ngtrk/smil:informacionnyy.smil/playlist.m3u8"]},
  {"n":"MS NOW","g":"intl","t":"新闻","u":["https://tvsen6.aynaott.com/msnbc/index.m3u8"]},
  {"n":"Newsy","g":"intl","t":"新闻","u":["https://547f72e6652371c3.mediapackage.us-east-1.amazonaws.com/out/v1/e3e6e29095844c4ba7d887f01e44a5ef/index.m3u8"]},
  {"n":"NTN24","g":"intl","t":"新闻","u":["https://stream1.bitred.cl/ntn24/index.m3u8"]},
  {"n":"7 Info","g":"intl","t":"新闻","u":["https://video1.getstreamhosting.com:1936/8042/8042/playlist.m3u8"]},
  {"n":"ADN 40","g":"intl","t":"新闻","u":["https://mdstrm.com/live-stream-playlist/60b578b060947317de7b57ac.m3u8"]},
  {"n":"Digi 24","g":"intl","t":"新闻","u":["https://edge-ar.rcs-rds.ro/digi24ar/index.m3u8"]},
  {"n":"CNBC TV18 Prime","g":"intl","t":"财经","u":["https://n18syndication.akamaized.net/bpk-tv/CNBC_Tv18_Prime_HD_NW18_MOB/output01/index.m3u8"]},
  {"n":"Fox Business Network","g":"intl","t":"财经","u":["https://tvsen6.aynaott.com/foxbusiness/index.m3u8"]},
  {"n":"CNBC-e","g":"intl","t":"财经","u":["https://hnpsechtsc.turknet.ercdn.net/xpnvudnlsv/cnbc-e/cnbc-e.m3u8"]},
  {"n":"Bloomberg HT","g":"intl","t":"财经","u":["https://mumbai-edge.smartplaytv.in/BloombergHT/index.m3u8"]},
  {"n":"Yahoo! Finance","g":"intl","t":"财经","u":["https://d1ewctnvcwvvvu.cloudfront.net/playlist.m3u8"]},
  {"n":"Schwab Network","g":"intl","t":"财经","u":["https://content.uplynk.com/channel/f9aafa1f132e40af9b9e7238bc18d128.m3u8"]},
  {"n":"Al Arabiya Business","g":"intl","t":"财经","u":["https://live.alarabiya.net/alarabiapublish/aswaaq.smil/playlist.m3u8"]},
  {"n":"Zee Business","g":"intl","t":"财经","u":["https://vg-zeefta.akamaized.net/ptnr-yupptv/title-zee_business/v1/master/611d79b11b77e2f571934fd80ca1413453772ac7/af1b3fa3-f56d-4741-9c63-78409a798988/main.m3u8"]},
  {"n":"NDTV Profit","g":"intl","t":"财经","u":["https://ndtvprofit.akamaized.net/hls/live/2107404/ndtvprofit/chunklist_5.m3u8"]},
  {"n":"CGTN Global Biz","g":"intl","t":"财经","u":["https://fastlive.cctvplus.com/out/v1/2b3d8a0c805d437f9dc85b764c2ac599/index.m3u8"]},
  {"n":"Negocios TV","g":"intl","t":"财经","u":["https://streaming013.gestec-video.com/hls/negociostv.m3u8"]},
  {"n":"Canal Z","g":"intl","t":"财经","u":["https://d1hz1p2gea2zy4.cloudfront.net/live/rmgtv/RMG-TRENDSZFR-LIVE/index.m3u8"]},
  {"n":"Kanaal Z","g":"intl","t":"财经","u":["https://d1hz1p2gea2zy4.cloudfront.net/live/rmgtv/RMG-TRENDSZNL-LIVE/index.m3u8"]},
  {"n":"Telewizja Biznesowa","g":"intl","t":"财经","u":["https://s-pl-01.mediatool.tv/playout/tbpl-abr/index.m3u8"]},
  {"n":"DeFiance Media","g":"intl","t":"财经","u":["https://amg01529-defiancetv-defiancemedia-glewed-tre8x.amagi.tv/playlist.m3u8"]},
  {"n":"Business Rockstars","g":"intl","t":"财经","u":["https://stream-us-east-1.getpublica.com/playlist.m3u8?network_id=2220"]},
  {"n":"30A Investment Pitch","g":"intl","t":"财经","u":["https://30a-tv.com/feeds/xodglobal/30atv.m3u8"]},
  {"n":"News Capital Market","g":"intl","t":"财经","u":["https://newscapital.com/hls/stream.m3u8?token=Nc360PermanentSecureKey987"]},
  {"n":"CBS Sports HQ","g":"intl","t":"体育","u":["https://jmp2.uk/plu-5e9f2c05172a0f0007db4786.m3u8"]},
  {"n":"NBC Sports NOW","g":"intl","t":"体育","u":["https://d4whmvwm0rdvi.cloudfront.net/10007/99993008/hls/master.m3u8?ads.xumo_channelId=99993008"]},
  {"n":"Sky Racing 1","g":"intl","t":"体育","u":["https://636ffd31f0e12.streamlock.net/RacingStream1/RacingStream1/playlist.m3u8"]},
  {"n":"Eurosport 1","g":"intl","t":"体育","u":["https://r.eu.cdn-redge.media/livehls/oeu/mt/live/eurosport_1/live.livx/playlist.m3u8"]},
  {"n":"Eurosport 2","g":"intl","t":"体育","u":["https://r.eu.cdn-redge.media/livehls/oeu/mt/live/eurosport_2/live.livx/playlist.m3u8"]},
  {"n":"NFL Channel","g":"intl","t":"体育","u":["https://jmp2.uk/plu-5ced7d5df64be98e07ed47b6.m3u8"]},
  {"n":"ESPN8: The Ocho","g":"intl","t":"体育","u":["https://d3b6q2ou5kp8ke.cloudfront.net/ESPNTheOcho.m3u8"]},
  {"n":"FightBox","g":"intl","t":"体育","u":["https://nosignal1.antenaplay.ro/hls/fightbox-hd/index.m3u8"]},
  {"n":"MLB","g":"intl","t":"体育","u":["https://jmp2.uk/plu-5e66968a70f34c0007d050be.m3u8"]},
  {"n":"FIFA+","g":"intl","t":"体育","u":["https://jmp2.uk/plu-660c29b5aec9680008f5b4a4.m3u8"]},
  {"n":"PGA Tour","g":"intl","t":"体育","u":["https://d11k1mnrgfposz.cloudfront.net/playlist.m3u8"]},
  {"n":"PokerGo","g":"intl","t":"体育","u":["https://jmp2.uk/plu-5fc54366b04b2300072e31af.m3u8"]},
  {"n":"Stadium","g":"intl","t":"体育","u":["https://wurl120sports.global.transmit.live/hls/679a907dce42a042c23ace37/v1/stadium_gracenote/samsung_us/latest/main/hls/playlist.m3u8"]},
  {"n":"FITE 24/7","g":"intl","t":"体育","u":["https://d3d85c7qkywguj.cloudfront.net/scheduler/scheduleMaster/263.m3u8"]},
  {"n":"FloRacing","g":"intl","t":"体育","u":["https://amg02278-amg02278c1-flosports-worldwide-7592.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"FloHockey","g":"intl","t":"体育","u":["https://amg02278-amg02278c2-flosports-worldwide-9916.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"MUTV","g":"intl","t":"体育","u":["https://fastly.live.brightcove.com/6374054671112/eu-west-1/6058004203001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0IjoiYXplMnp5LmVncmVzcy55ODN1ZWIiLCJhY2NvdW50X2lkIjoiNjA1ODAwNDIwMzAwMSIsImVobiI6ImZhc3RseS5saXZlLmJyaWdodGNvdmUuY29tIiwiaXNzIjoiYmxpdmUtcGxheWJhY2stc291cmNlLWFwaSIsInN1YiI6InBhdGhtYXB0b2tlbiIsImF1ZCI6WyI2MDU4MDA0MjAzMDAxIl0sImp0aSI6IjYzNzQwNTQ2NzExMTIifQ.3FmuTna3DAmY7xlhK5fk6LMrosrtrR5VsU2QOgYO5y4/playlist-hls.m3u8"]},
  {"n":"TNT Sports Premium","g":"intl","t":"体育","u":["https://play-fulltv.com.ar/playtvpre/tntsportschile.m3u8"]},
  {"n":"DD Sports","g":"intl","t":"体育","u":["https://d3qs3d2rkhfqrt.cloudfront.net/out/v1/b17adfe543354fdd8d189b110617cddd/index.m3u8"]},
  {"n":"A Spor","g":"intl","t":"体育","u":["https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/aspor/aspor.m3u8"]},
  {"n":"TR Sport","g":"intl","t":"体育","u":["https://livetr.teleromagna.it/mia/live/playlist.m3u8"]},
  {"n":"TVR Sport","g":"intl","t":"体育","u":["https://tvr-sport.lg.mncdn.com/tvrsport/smil:tvrsport.smil/playlist.m3u8"]},
  {"n":"FUEL TV","g":"intl","t":"体育","u":["https://amg01074-fueltv-fueltvemeaen-rakuten-b6j62.amagi.tv/hls/amagi_hls_data_rakutenAA-fueltvemeaen/CDN/master.m3u8"]},
  {"n":"NHRA TV","g":"intl","t":"体育","u":["https://d265y4sk8257lt.cloudfront.net/nh.m3u8"]},
  {"n":"PFL MMA","g":"intl","t":"体育","u":["https://jmp2.uk/plu-64f6180130ab3300083d896b.m3u8"]},
  {"n":"XFC TV","g":"intl","t":"体育","u":["https://stream-us-east-1.getpublica.com/playlist.m3u8?network_id=2247"]},
  {"n":"Rally TV","g":"intl","t":"体育","u":["https://rally-tv-live.akamaized.net/hls/live/2117704/RallyTV-Pri/master.m3u8"]},
  {"n":"Equidia","g":"intl","t":"体育","u":["https://raw.githubusercontent.com/Paradise-91/ParaTV/main/streams/equidia/live2.m3u8"]},
  {"n":"M Sports","g":"intl","t":"体育","u":["https://cdn.rabta.stream/M-Sports/index.m3u8"]},
  {"n":"KTV Sport","g":"intl","t":"体育","u":["https://kwtspta.cdn.mangomolo.com/sp/smil:sp.stream.smil/chunklist.m3u8"]},
  {"n":"Cinemax Latin America","g":"intl","t":"影视","u":["https://streaming.onnethn.com/CINEMAX/playlist.m3u8"]},
  {"n":"MBC+ Drama","g":"intl","t":"影视","u":["https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-plus-drama/e37251ec2aac8f6c98f75cd0fa37cd28/index.m3u8"]},
  {"n":"MBC Bollywood","g":"intl","t":"影视","u":["https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-bollywood/546eb40d7dcf9a209255dd2496903764/index.m3u8"]},
  {"n":"BET Cinema","g":"intl","t":"影视","u":["https://jmp2.uk/plu-58af4c093a41ca9d4ecabe96.m3u8"]},
  {"n":"BET Comedy Movies","g":"intl","t":"影视","u":["https://jmp2.uk/plu-68c32d88f56983aba40052bd.m3u8"]},
  {"n":"Pluto TV Comedy Movies","g":"intl","t":"影视","u":["https://jmp2.uk/plu-62ea3d24b8e02600071fa296.m3u8"]},
  {"n":"DUST","g":"intl","t":"影视","u":["https://dqi7ayt2o24fn.cloudfront.net/playlist.m3u8"]},
  {"n":"70s Cinema","g":"intl","t":"影视","u":["https://jmp2.uk/plu-5f4d878d3d19b30007d2e782.m3u8"]},
  {"n":"80s Rewind","g":"intl","t":"影视","u":["https://jmp2.uk/plu-5ca525b650be2571e3943c63.m3u8"]},
  {"n":"00s Replay","g":"intl","t":"影视","u":["https://jmp2.uk/plu-62ba60f059624e000781c436.m3u8"]},
  {"n":"FrightFlix","g":"intl","t":"影视","u":["https://stream-us-east-1.getpublica.com/playlist.m3u8?network_id=2229"]},
  {"n":"Goldmines","g":"intl","t":"影视","u":["https://mumt04.tangotv.in/m18aqlK4GOLDMINES/index.m3u8"]},
  {"n":"B4U Movies","g":"intl","t":"影视","u":["https://amg00877-b4unew-amg00877c2-xiaomi-in-5489.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"B4U Kadak","g":"intl","t":"影视","u":["https://amg00877-b4unew-amg00877c4-xiaomi-in-5473.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"Star Maa Movies","g":"intl","t":"影视","u":["https://da86m1sqpm3o0.cloudfront.net/28072023/smil:maamovies.smil/chunklist_b2628000.m3u8"]},
  {"n":"Moviedome","g":"intl","t":"影视","u":["https://jmp2.uk/plu-615c1e5ce3039400070a0547.m3u8"]},
  {"n":"ON Movies","g":"intl","t":"影视","u":["https://freem3u.xyz/api/live/play.m3u8?vid=181"]},
  {"n":"ZB Cinema","g":"intl","t":"影视","u":["https://server.zillarbarta.com/ZBCINEMA/index.m3u8"]},
  {"n":"Runtime","g":"intl","t":"影视","u":["https://jmp2.uk/plu-6086d3f420fc8500075f8dbf.m3u8"]},
  {"n":"ScreamIN","g":"intl","t":"影视","u":["https://rakutenaa-zylo-screamin-rakuten-p11ej.amagi.tv/playlist/rakutenAA-zylo-screamin-rakuten/playlist.m3u8"]},
  {"n":"ServusTV","g":"intl","t":"影视","u":["https://s6.hopslan.com/servuz1/index.m3u8"]},
  {"n":"Tamasha","g":"intl","t":"影视","u":["https://ncdn.telewebion.ir/hdtest/live/playlist.m3u8"]},
  {"n":"CineWow","g":"intl","t":"影视","u":["https://hls01ns.antenaplay.ro/hls/cinewow-sd/index.m3u8"]},
  {"n":"Maxcine","g":"intl","t":"影视","u":["https://183.giatvcdn.com/giatvplayout7/giatv-208138/playlist.m3u8"]},
  {"n":"Maxcine 2","g":"intl","t":"影视","u":["https://183.giatvcdn.com/giatvplayout7/giatv-209163/playlist.m3u8"]},
  {"n":"Kinoteatr","g":"intl","t":"影视","u":["https://stream8.cinerama.uz/1009/tracks-v1a1/playlist.m3u8"]},
  {"n":"Bonanza","g":"intl","t":"影视","u":["https://jmp2.uk/plu-68e9913c4a666b9054849832.m3u8"]},
  {"n":"Charge!","g":"intl","t":"影视","u":["https://fast-channels.sinclairstoryline.com/CHARGE/index.m3u8"]},
  {"n":"Hero","g":"intl","t":"影视","u":["https://live-fi.tvkaista.net/hero/live.m3u8?hd=true"]},
  {"n":"Maah TV","g":"intl","t":"影视","u":["https://hls.maahtv.live/hls/stream.m3u8"]},
  {"n":"Yo! MTV","g":"intl","t":"音乐","u":["https://jmp2.uk/plu-5d14fc31252d35decbc4080b.m3u8"]},
  {"n":"MTV Classic BR","g":"intl","t":"音乐","u":["https://jmp2.uk/plu-66a01dcb8561260008b0a41d.m3u8"]},
  {"n":"TRT Muzik","g":"intl","t":"音乐","u":["https://tv-trtmuzik.medya.trt.com.tr/master.m3u8"]},
  {"n":"Trace Brazuca","g":"intl","t":"音乐","u":["https://cdn-uw2-prod.tsv2.amagi.tv/linear/amg01131-tracetv-tracebrazuca-samsungbr/playlist.m3u8"]},
  {"n":"Stingray iConcerts","g":"intl","t":"音乐","u":["https://dash4.antik.sk/live/test_stingray_iconcerts_hd_hevc50/playlist.m3u8"]},
  {"n":"TMF","g":"intl","t":"音乐","u":["https://tmf-nl-nl.fast.rakuten.tv/v1/master/0547f18649bd788bec7b67b746e47670f558b6b2/production-hls-aes128-yourchannels-10-restreaming/bitok/eyJzdGlkIjoiMzUzNGNiZTAtNWY4MS00ZmU4LWE1NGYtYjgyMjJmMTM3ZmZjIiwibWt0IjoibmwiLCJjaCI6IjEwIiwicHRmIjo1fQ%3D%3D/mpgmedia/TMF/TMF_NL/TMF_NL.m3u8"]},
  {"n":"Ocko","g":"intl","t":"音乐","u":["https://ocko-live-dash.ssl.cdn.cra.cz/cra_live2/ocko.stream.1.smil/playlist.m3u8"]},
  {"n":"AFN TV","g":"intl","t":"音乐","u":["https://bozztv.com/1gbw5/tintv2/tintv2/playlist.m3u8"]},
  {"n":"Tarab","g":"intl","t":"音乐","u":["https://shd-amg-fast.edgenextcdn.net/tx002/playlist.m3u8"]},
  {"n":"Fairuz","g":"intl","t":"音乐","u":["https://shd-amg-fast.edgenextcdn.net/tx029/playlist.m3u8"]},
  {"n":"MBC FM","g":"intl","t":"音乐","u":["https://dbbv9umqcd7cs.cloudfront.net/out/v1/db15b75c3cc0400c91961468d6a232ac/index.m3u8"]},
  {"n":"MBC Loud","g":"intl","t":"音乐","u":["https://radio-loud-fm.mbc.net/radio-loud-fm_1.m3u8"]},
  {"n":"MBC Mood","g":"intl","t":"音乐","u":["https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-mood/78367bf48ccdba501d0d014a10c21031/index.m3u8"]},
  {"n":"RTV Vida","g":"intl","t":"音乐","u":["https://vidartv2.todostreaming.es/live/radiovida-emisiontvhd.m3u8"]},
  {"n":"8XM","g":"intl","t":"音乐","u":["https://cdn4.mjunoon.tv:8087/streamtest/131M/chunks.m3u8"]},
  {"n":"DMF","g":"intl","t":"音乐","u":["https://d-m-f.iptv-playoutcenter.de/dmf/dmf1/playlist.m3u8"]},
  {"n":"M-1","g":"intl","t":"音乐","u":["https://m-1.data.lt/m-1/smil:m-1.smil/playlist.m3u8"]},
  {"n":"K100","g":"intl","t":"音乐","u":["https://k100streymi.mbl.is/beint/k100/index.m3u8"]},
  {"n":"La-X","g":"intl","t":"音乐","u":["https://stream.eleden.com/livelax/ngrp:livelax_all/playlist.m3u8"]},
  {"n":"BEATTV","g":"intl","t":"音乐","u":["https://tv.beatfm.nl/live.m3u8"]},
  {"n":"TVUNO","g":"intl","t":"音乐","u":["https://streamtv.onliv3.online:1936/karibtv/karibtv/playlist.m3u8"]},
  {"n":"T2 TV","g":"intl","t":"音乐","u":["https://t2hls.wns.live/hls/stream.m3u8"]},
  {"n":"Pankh","g":"intl","t":"音乐","u":["https://samitaorigin.tangotv.in/PANKH/SAMITAORIGIN/index.m3u8"]},
  {"n":"BOKTV","g":"intl","t":"音乐","u":["https://livestream2.bokradio.co.za/hls/Bok5c.m3u8"]},
  {"n":"ABC Kids","g":"intl","t":"少儿","u":["https://c.mjh.nz/abc-kids.m3u8"]},
  {"n":"ABC Entertains","g":"intl","t":"少儿","u":["https://c.mjh.nz/abc-me.m3u8"]},
  {"n":"Cartoonito","g":"intl","t":"少儿","u":["https://boing.akamaized.net/6380673432112/eu-central-1/6284318116001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0Ijoib3dwbnN1LmVncmVzcy5haGc3NmwiLCJhY2NvdW50X2lkIjoiNjI4NDMxODExNjAwMSIsImVobiI6ImJvaW5nLmFrYW1haXplZC5uZXQiLCJpc3MiOiJibGl2ZS1wbGF5YmFjay1zb3VyY2UtYXBpIiwic3ViIjoicGF0aG1hcHRva2VuIiwiYXVkIjpbIjYyODQzMTgxMTYwMDEiXSwianRpIjoiNjM4MDY3MzQzMjExMiJ9.WACYETOZxZYmZHRpxwRrATxVZQBdSoeaWdfhtLKx1kI/playlist-hls.m3u8"]},
  {"n":"Nickelodeon CIS","g":"intl","t":"少儿","u":["https://stream8.cinerama.uz/1500/playlist.m3u8"]},
  {"n":"Nickelodeon Teen","g":"intl","t":"少儿","u":["https://jmp2.uk/plu-60f5fabf0721880007cd50e3.m3u8"]},
  {"n":"Nickelodeon Toons","g":"intl","t":"少儿","u":["https://jmp2.uk/plu-645951c0e94c38000802d2cb.m3u8"]},
  {"n":"Disney Channel (Germany)","g":"intl","t":"少儿","u":["https://s6.hopslan.com/disneyX/index.m3u8"]},
  {"n":"KiKA","g":"intl","t":"少儿","u":["https://dash4.antik.sk/live/test_kika_tizen/playlist.m3u8"]},
  {"n":"Boing (Italy)","g":"intl","t":"少儿","u":["https://boing.akamaized.net/6380392800112/eu-central-1/6284318116001/eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJob3N0Ijoib3dwbnN1LmVncmVzcy5haGc3NmwiLCJhY2NvdW50X2lkIjoiNjI4NDMxODExNjAwMSIsImVobiI6ImJvaW5nLmFrYW1haXplZC5uZXQiLCJpc3MiOiJibGl2ZS1wbGF5YmFjay1zb3VyY2UtYXBpIiwic3ViIjoicGF0aG1hcHRva2VuIiwiYXVkIjpbIjYyODQzMTgxMTYwMDEiXSwianRpIjoiNjM4MDM5MjgwMDExMiJ9.0RWQ0yZrauU0cHSnbpBYhgyRPeq1Lyw6nOn_fo7_cg0/playlist-hls.m3u8"]},
  {"n":"Clan","g":"intl","t":"少儿","u":["https://lge-lgla2.otteravision.com/lge/lgcla/lgcla.m3u8"]},
  {"n":"Dora TV","g":"intl","t":"少儿","u":["https://jmp2.uk/plu-62e951258a26d40007b3034c.m3u8"]},
  {"n":"Brat TV","g":"intl","t":"少儿","u":["https://streams2.sofast.tv/v1/master/611d79b11b77e2f571934fd80ca1413453772ac7/04072b68-dc6a-4d5e-98af-f356ba8d5063/playlist.m3u8"]},
  {"n":"Super!","g":"intl","t":"少儿","u":["https://495c5a85d9074f29acffeaea9e0215eb.msvdn.net/super/super_main/super_main_hbbtv/playlist.m3u8"]},
  {"n":"ducktv","g":"intl","t":"少儿","u":["https://dash3.antik.sk/live/duck_tv/index.m3u8"]},
  {"n":"BBC Earth US","g":"intl","t":"纪录","u":["https://amg00793-amg00793c6-xumo-us-2669.playouts.now.amagi.tv/BBCStudios-BBCEarthA-hls/playlist.m3u8"]},
  {"n":"History Asia","g":"intl","t":"纪录","u":["https://freem3u.xyz/api/live/play.m3u8?vid=9856"]},
  {"n":"CGTN Documentary","g":"intl","t":"纪录","u":["https://amg00405-rakutentv-cgtndocumentary-rakuten-0ql8j.amagi.tv/master.m3u8"]},
  {"n":"RT Documentary","g":"intl","t":"纪录","u":["https://rt-rtd.rttv.com/dvr/rtdoc/playlist.m3u8"]},
  {"n":"Asharq Discovery","g":"intl","t":"纪录","u":["https://svs.itworkscdn.net/asharqdiscoverylive/asharqd.smil/playlist_dvr.m3u8"]},
  {"n":"DocuBox","g":"intl","t":"纪录","u":["https://dash3.antik.sk/live/test_docubox_medium_atk/playlist.m3u8"]},
  {"n":"DocuBay TV","g":"intl","t":"纪录","u":["https://cc-mgr91yrk4pehy.akamaized.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-mgr91yrk4pehy/playlist.m3u8"]},
  {"n":"WaterBear","g":"intl","t":"纪录","u":["https://amg01415-waterbearnetwor-waterbear-samsunguk-1h0y8.amagi.tv/playlist/amg01415-waterbearnetwor-waterbear-samsunguk/playlist.m3u8"]},
  {"n":"WildEarth","g":"intl","t":"纪录","u":["https://dqga3jatxofgx.cloudfront.net/WildEarth.m3u8"]},
  {"n":"Crime 360","g":"intl","t":"纪录","u":["https://jmp2.uk/plu-657880c46e4f6a00087404d0.m3u8"]},
  {"n":"FBI Files","g":"intl","t":"纪录","u":["https://jmp2.uk/plu-62bdaa32a1b2fd00076693e8.m3u8"]},
  {"n":"N24 Doku","g":"intl","t":"纪录","u":["https://jmp2.uk/plu-60080e8a4bf36000076a81b1.m3u8"]},
  {"n":"INWILD","g":"intl","t":"纪录","u":["https://amg00861-terninternation-inwild-samsunguk-w5wic.amagi.tv/playlist/amg00861-terninternation-inwild-samsunguk/playlist.m3u8"]},
  {"n":"Atlas","g":"intl","t":"纪录","u":["https://cdn.whiplash.cc/whiplash-atlas/index.m3u8"]},
  {"n":"China Travel","g":"intl","t":"纪录","u":["https://fastlive.cctvplus.com/out/v1/ca6f9297b7314a63959435028af287fc/index.m3u8"]},
  {"n":"CCTV-9","g":"intl","t":"纪录","u":["https://xykt-fix.github.io/Y77.m3u8"]},
  {"n":"NBCLX","g":"intl","t":"娱乐","u":["https://nbculocallive.akamaized.net/hls/live/2037096/lx/use1.m3u8"]},
  {"n":"ABC TV Plus","g":"intl","t":"娱乐","u":["https://c.mjh.nz/abc-tv-plus.m3u8"]},
  {"n":"MBC 4","g":"intl","t":"娱乐","u":["https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-4/24f134f1cd63db9346439e96b86ca6ed/index.m3u8"]},
  {"n":"MBC Drama (United Arab Emirates)","g":"intl","t":"娱乐","u":["https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-drama/2c28a458e2f3253e678b07ac7d13fe71/index.m3u8"]},
  {"n":"Star Maa","g":"intl","t":"娱乐","u":["https://da86m1sqpm3o0.cloudfront.net/28072023/smil:starmaa1.smil/chunklist_b2628000.m3u8"]},
  {"n":"Asianet","g":"intl","t":"娱乐","u":["https://da86m1sqpm3o0.cloudfront.net/28072023/smil:starasianet.smil/chunklist_b1928000.m3u8"]},
  {"n":"CNN en Español","g":"intl","t":"新闻","u":["https://amg00803-cnnfast-amg00803c3-lg-es-5477.playouts.now.amagi.tv/playlist.m3u8"]},
  {"n":"CNN Originals","g":"intl","t":"纪录","u":["https://amg01918-cnnus-amg01918c2-vizio-us-9192.playouts.now.amagi.tv/playlist/amg01918-cnnus-cnnoriginals-vizious/playlist.m3u8"]}
 ];
 var cur=-1,filter='cn',tvCat='all',hls=null,urls=[],ui=0,listen=false,trying=false,wantPlay=false;window.__tvMini=false;
 function has(c){return (' '+document.body.className+' ').indexOf(' '+c+' ')>=0;}
 function setStatus(t){ST.textContent=t;}
 function setMsg(t){if(!MSG)return;if(t){MSG.innerHTML=t;MSG.className='tvmsg';}else{MSG.className='tvmsg hide';}}
 function showVideo(on){try{V.style.visibility=on?'':'hidden';V.style.opacity=on?'1':'0';}catch(e){}}
 function setIcon(){var p=(cur>=0&&V&&!V.paused)?'❚❚':'▶';PLAY.textContent=p;if(MINIPLAY)MINIPLAY.textContent=p;}
 function stopHls(){if(hls){try{hls.destroy();}catch(e){}hls=null;}}
 function loadHls(cb){
  /* hls.js 已内置，外部 CDN 仅作极端兜底 */
  if(window.Hls)return cb(true);
  if(window.__hlsFail)return cb(false);
  if(window.__hlsLoad)return window.__hlsLoad.push(cb);
  window.__hlsLoad=[cb];var u='https://fastly.jsdelivr.net/npm/hls.js@0.14.17/dist/hls.min.js',done=false,to;
  function fin(ok){
   if(done)return;done=true;if(to)clearTimeout(to);if(!ok)window.__hlsFail=1;
   var q=window.__hlsLoad||[];window.__hlsLoad=[];
   for(var j=0;j<q.length;j++){try{q[j](ok);}catch(e){}}
  }
  to=setTimeout(function(){fin(false);},9000);
  var sc=document.createElement('script');sc.src=u;
  sc.onload=function(){fin(!!window.Hls);};sc.onerror=function(){fin(false);};
  document.head.appendChild(sc);
 }
 function safePlay(){
  wantPlay=true;
  try{var p=V.play();if(p&&p.catch)p.catch(function(){setStatus('点 ▶ 继续');setIcon();});}catch(e){}
 }
 function attempt(k){
  if(!urls.length||k>=urls.length){trying=false;window.__tvOn=false;setStatus('无法播放，换台试试');setMsg('该频道直播源暂时不可用，请换台');return;}
  trying=true;ui=k;stopHls();setStatus('连接中…');showVideo(false);setMsg('正在连接直播源…');
  try{V.onerror=null;V.pause();V.removeAttribute('src');V.load();}catch(e){}
  var src=urls[k],nativeTried=false;
  function nativeTry(){
   if(nativeTried)return;nativeTried=true;
   V.onerror=function(){V.onerror=null;attempt(k+1);};
   try{V.src=src;V.load();safePlay();}catch(e){attempt(k+1);}
  }
  if(!window.MediaSource||!window.Hls){nativeTry();return;}
  loadHls(function(ok){
   if(!ok){nativeTry();return;}
   try{
    hls=new window.Hls({enableWorker:false,debug:false,lowLatencyMode:false,maxBufferLength:24,backBufferLength:30,manifestLoadingTimeOut:9000,levelLoadingTimeOut:9000,fragLoadingTimeOut:12000});
    var failed=false;
    hls.on(window.Hls.Events.MANIFEST_PARSED,function(){safePlay();});
    hls.on(window.Hls.Events.MEDIA_ATTACHED,function(){safePlay();});
    hls.on(window.Hls.Events.ERROR,function(ev,data){
     if(!data||!data.fatal)return;
     if(data.details==='bufferStalledError'){try{hls.startLoad();}catch(e){}return;}
     if(failed)return;failed=true;stopHls();
     if(!nativeTried)nativeTry();else attempt(k+1);
    });
    hls.loadSource(src);hls.attachMedia(V);
   }catch(e){nativeTry();}
  });
 }
 function play(i){
  if(i<0||i>=CH.length)return;
  if(!CH[i].u||!CH[i].u.length){showVideo(false);cur=i;NAME.textContent=CH[i].n;LBOXF.textContent='听电视 · '+CH[i].n;setMsg('该频道由央视官网提供，已在新窗口打开');setStatus('官网直播');try{window.open(CH[i].web,'_blank');}catch(e){}return;}
  closeCats();document.body.className=document.body.className.replace(/\s*tvchan/g,'');
  CHAN.textContent='频道';
  if(CH[i].g!==filter){filter=CH[i].g;tvCat='all';var tb=TABS.querySelectorAll('button'),ti;for(ti=0;ti<tb.length;ti++)if(tb[ti].getAttribute('data-g'))tb[ti].className=tb[ti].getAttribute('data-g')===filter?'on':'';renderCats();}
  cur=i;urls=CH[i].u.slice(0);ui=0;trying=true;wantPlay=true;window.__tvOn=true;
  NAME.textContent=CH[i].n;LBOXF.textContent='听电视 · '+CH[i].n;
  showVideo(false);setMsg('正在连接直播源…');setStatus('连接中…');setIcon();render();
  attempt(0);
 }
 function goStep(d){
  if(cur<0){var z=listIdx();if(z.length)play(z[0]);return;}
  var arr=listIdx();if(!arr.length)return;
  var p=arr.indexOf(cur);if(p<0)p=0;p=(p+d+arr.length)%arr.length;play(arr[p]);
 }
 function firstOf(g){for(var i=0;i<CH.length;i++){if(CH[i].g===g)return i;}return 0;}
 function catOf(t){var p=(t||'').split('·');return (p.length>1?p[p.length-1]:t||'其他').trim();}
 function listIdx(){var a=[],i,c;for(i=0;i<CH.length;i++){c=CH[i];if(c.g===filter&&(tvCat==='all'||catOf(c.t)===tvCat))a.push(i);}if(filter==='intl'&&tvCat==='all'){var H=['BBC News','CNN','Al Jazeera English','CGTN','NBC News NOW','CNN en Español','France 24 Arabic','DW English','Sky News','Euronews English','CNBC UK','NHK World-Japan','ABC News','CBS News 24/7','Bloomberg TV'];a.sort(function(x,y){var ix=H.indexOf(CH[x].n),iy=H.indexOf(CH[y].n);if(ix<0)ix=99;if(iy<0)iy=99;return ix-iy||x-y;});}return a;}
 function catList(){var m={},a=[],i,k;for(i=0;i<CH.length;i++){if(CH[i].g!==filter)continue;k=catOf(CH[i].t);if(!m[k]){m[k]=1;a.push(k);}}var o=['新闻','财经','体育','影视','音乐','少儿','纪录','娱乐'];a.sort(function(x,y){var ix=o.indexOf(x),iy=o.indexOf(y);if(ix<0)ix=99;if(iy<0)iy=99;return ix-iy||(x<y?-1:x>y?1:0);});return a;}
 function renderCats(){var a=catList(),h='<button data-c="all" class="'+(tvCat==='all'?'on':'')+'">全部·'+CH.filter(function(c){return c.g===filter;}).length+'</button>',i;for(i=0;i<a.length;i++)h+='<button data-c="'+a[i]+'" class="'+(tvCat===a[i]?'on':'')+'">'+a[i]+'</button>';CATS.innerHTML=h;CATBTN.textContent='分类·'+(tvCat==='all'?'全部':tvCat)+' ▾';var tb=TABS.querySelectorAll('button[data-g]'),cn=0,it=0;for(i=0;i<CH.length;i++){if(CH[i].g==='cn')cn++;else it++;}if(tb.length>1){tb[0].textContent='国内 '+cn;tb[1].textContent='国际 '+it;}}
 function closeCats(){document.body.className=document.body.className.replace(/\s*tvcatopen/g,'');}
 function render(){
  var a=listIdx(),h='',i,n=0;
  for(i=0;i<a.length;i++){var c=CH[a[i]];n++;h+='<div class="tvrow'+(a[i]===cur?' on':'')+'" data-i="'+a[i]+'"><span class="tvnum">'+(n<10?'0':'')+n+'</span><span class="nm">'+c.n+'</span><span class="tag">'+c.t+'</span><span class="go">▶</span></div>';}
  LIST.innerHTML=h||'<div class="tvempty">该分类暂无频道</div>';
  try{var rl=LIST.querySelector('.tvrow.on');if(rl){var rt=rl.getBoundingClientRect().top,lt=LIST.getBoundingClientRect().top;if(rt<lt||rt>lt+LIST.clientHeight-42)LIST.scrollTop+=rt-lt-8;}}catch(e){}
  CATBTN.textContent='分类·'+(tvCat==='all'?'全部':tvCat)+' ▾';
 }
 function restoreVideo(){
  try{if(document.pictureInPictureElement&&document.exitPictureInPicture){var ep=document.exitPictureInPicture();if(ep&&ep.catch)ep.catch(function(){});}}catch(e){}
  if(MINIHOST&&V.parentNode===MINIHOST){try{document.getElementById('tvStage').appendChild(V);}catch(e){}}
  document.body.className=document.body.className.replace(/\s*tvminion/g,'');
  window.__tvMini=false;
 }
 function open(){
  closeCats();if(has('tvminion'))restoreVideo();
  document.body.className=document.body.className.replace(/\s*tvchan/g,'');CHAN.textContent='频道';
  if(!has('tvopen'))document.body.className+=' tvopen';
  renderCats();render();setIcon();
  if(window.__tvOn){if(!V.paused)showVideo(true);else showVideo(false);safePlay();}else showVideo(false);
 }
 function close(){closeCats();document.body.className=document.body.className.replace(/\s*tvopen/g,'');}
 function openMini(){
  if(cur<0||!window.__tvOn){try{if(window.toast)window.toast('先选择频道再开小窗');}catch(e){}return;}
  if(!MINIHOST||!MINIBOX)return;
  setListen(false);MINIHOST.appendChild(V);
  document.body.className=document.body.className.replace(/\s*tvchan/g,'');CHAN.textContent='频道';
  document.body.className=document.body.className.replace(/\s*tvminion/g,'')+' tvminion';
  close();window.__tvMini=true;showVideo(true);safePlay();setIcon();
 }
 function nativePip(){
  try{if(V.requestPictureInPicture&&document.pictureInPictureEnabled){var p=V.requestPictureInPicture();if(p&&p.catch)p.catch(function(){openMini();});return true;}}catch(e){}
  return false;
 }
 function stop(){window.__tvOn=false;window.__tvMini=false;wantPlay=false;showVideo(false);restoreVideo();try{V.pause();V.removeAttribute('src');V.load();}catch(e){}stopHls();urls=[];cur=-1;setStatus('已停止');setMsg('选择频道开始收看<br>支持直播与“听电视”后台播放');NAME.textContent='未选择频道';LBOXF.textContent='听电视 · 未选择频道';setListen(false);setIcon();render();}
 function toggle(){
  if(cur<0){if(listIdx().length)play(listIdx()[0]);return;}
  if(V.paused){if(window.__tvOn)safePlay();else if(listIdx().length)play(cur<0?listIdx()[0]:cur);}else{wantPlay=false;V.pause();}
  setTimeout(setIcon,120);
 }
 function setListen(on){
  listen=!!on;
  document.body.className=document.body.className.replace(/\s*tvlisten/g,'');
  if(listen)document.body.className+=' tvlisten';
  LISTEN.className=listen?'on':'';LISTEN.textContent=listen?'看':'听';
  setIcon();
 }
 function full(){
  try{
   if(V.webkitEnterFullscreen)V.webkitEnterFullscreen();
   else if(V.requestFullscreen)V.requestFullscreen();
   else setStatus('当前环境不支持全屏');
  }catch(e){}
 }
 V.onplay=function(){wantPlay=true;setStatus('直播中');setIcon();setMsg('');};
 V.onplaying=function(){trying=false;showVideo(true);setStatus('直播中');setIcon();setMsg('');};
 V.onpause=function(){setStatus(trying?'连接中…':'已暂停');setIcon();};
 V.onwaiting=function(){setStatus('缓冲中…');};
 V.oncanplay=function(){if(wantPlay&&V.paused)safePlay();};
 V.ontimeupdate=function(){if(!V.paused)setStatus('直播中');};
 V.onvolumechange=function(){};
 TABS.onclick=function(ev){
  var t=ev.target||ev.srcElement,g=t.getAttribute&&t.getAttribute('data-g');if(!g)return;
  filter=g;tvCat='all';closeCats();var bs=TABS.querySelectorAll('button'),i;for(i=0;i<bs.length;i++)if(bs[i].getAttribute('data-g'))bs[i].className=bs[i].getAttribute('data-g')===g?'on':'';
  renderCats();render();
 };
 CATBTN.onclick=function(ev){if(ev&&ev.stopPropagation)ev.stopPropagation();var on=!has('tvcatopen');document.body.className=document.body.className.replace(/\s*tvcatopen/g,'');if(on)document.body.className+=' tvcatopen';};
 CATS.onclick=function(ev){
  var t=ev.target||ev.srcElement,c=t.getAttribute&&t.getAttribute('data-c');if(c==null)return;
  tvCat=c;closeCats();renderCats();render();
 };
 LIST.onclick=function(ev){
  var t=ev.target||ev.srcElement,d=0,i;
  while(t&&t!==LIST&&d<3){i=t.getAttribute&&t.getAttribute('data-i');if(i!=null&&i!=='')break;i=null;t=t.parentNode;d++;}
  if(i==null||i===''||isNaN(parseInt(i,10)))return;play(parseInt(i,10));
 };
 document.getElementById('tvBack').onclick=close;
 document.getElementById('tvOff').onclick=stop;
 document.getElementById('tvPlay').onclick=toggle;
 document.getElementById('tvPrev').onclick=function(){goStep(-1);};
 document.getElementById('tvNext').onclick=function(){goStep(1);};
 LISTEN.onclick=function(){setListen(!listen);};
 CHAN.onclick=function(){
  var on=!has('tvchan');
  document.body.className=document.body.className.replace(/\s*tvchan/g,'');
  if(on)document.body.className+=' tvchan';
  CHAN.textContent=on?'画面':'频道';
 };
 document.getElementById('tvFull').onclick=full;
 document.getElementById('tvMiniBtn').onclick=openMini;
 document.getElementById('tvMiniPiP').onclick=function(){if(!nativePip()){try{if(window.toast)window.toast('Chrome 59 不支持系统画中画，请用应用内小窗');}catch(e){}}};
 document.getElementById('tvMiniExpand').onclick=open;
 document.getElementById('tvMiniClose').onclick=stop;
 document.getElementById('tvMiniPlay').onclick=toggle;
 (function(){
  var md={on:false,sx:0,sy:0,ox:0,oy:0};
  function p(ev){var t=(ev.touches&&ev.touches[0])||ev;return {x:t.clientX,y:t.clientY};}
  function down(ev){
   var t=ev.target||ev.srcElement;if(t&&t.tagName==='BUTTON')return;
   var q=p(ev),r=MINIBOX.getBoundingClientRect();md.on=true;md.sx=q.x;md.sy=q.y;md.ox=r.left;md.oy=r.top;
   document.addEventListener('mousemove',move,false);document.addEventListener('mouseup',up,false);
   document.addEventListener('touchmove',move,{passive:false});document.addEventListener('touchend',up,false);
   if(ev.cancelable)ev.preventDefault();
  }
  function move(ev){
   if(!md.on)return;var q=p(ev),nx=md.ox+q.x-md.sx,ny=md.oy+q.y-md.sy;
   nx=Math.max(4,Math.min(window.innerWidth-180,nx));ny=Math.max(4,Math.min(window.innerHeight-128,ny));
   MINIBOX.style.left=nx+'px';MINIBOX.style.top=ny+'px';MINIBOX.style.right='auto';MINIBOX.style.bottom='auto';
   if(ev.cancelable)ev.preventDefault();
  }
  function up(){md.on=false;document.removeEventListener('mousemove',move,false);document.removeEventListener('mouseup',up,false);document.removeEventListener('touchmove',move,false);document.removeEventListener('touchend',up,false);}
  if(MINIHEAD){MINIHEAD.addEventListener('mousedown',down,false);MINIHEAD.addEventListener('touchstart',down,{passive:false});}
 })();
 window.tvOpen=open;window.tvClose=close;window.tvStop=stop;window.tvStep=goStep;window.tvToggle=toggle;
 window.tvOpenIndex=function(i){open();play(i);};
 window.tvHits=function(q,lim){q=(q||'').toLowerCase().trim();if(!q)return [];lim=lim||20;var a=[],i;for(i=0;i<CH.length;i++){var n=CH[i].n.toLowerCase(),t=(CH[i].t||'').toLowerCase();if(n.indexOf(q)>=0||t.indexOf(q)>=0||('cctv '+n).indexOf(q)>=0)a.push({i:i,n:CH[i].n,t:CH[i].t,u:!!CH[i].u.length});if(a.length>=lim)break;}return a;};
 window.tvPause=function(){wantPlay=false;try{V.pause();}catch(e){}setIcon();};
 window.tvInfo=function(){return {cur:cur,name:cur>=0?CH[cur].n:'',playing:!!(V&&!V.paused),listen:listen,status:ST.textContent,hls:!!hls};};
 renderCats();render();
})();
    window.WatchTV={open:window.tvOpen,close:window.tvClose,stop:window.tvStop,play:window.tvOpenIndex,step:window.tvStep,toggle:window.tvToggle,pause:window.tvPause,hits:window.tvHits,info:window.tvInfo};
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',function(){withHls(boot);},false);else withHls(boot);
})();

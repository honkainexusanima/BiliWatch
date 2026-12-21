/*!
 * watch-music.js —— 在线音乐模块（从《英汉手表词典》抽离）
 * 依赖：watch-core.js（toast）
 * 引入：<script src="watch-core.js"></script>
 *       <script src="watch-music.js"></script>
 * 接口：WatchMusic.open() 打开；WatchMusic.step(n) 上/下一首；WatchMusic.title() 当前曲名
 * 特点：网易云 / QQ 双平台切换、公开音源搜索、链接直播、本地文件播放，受限曲目自动切备用源或跳下一首。
 * 样式：默认随脚本注入；也可删掉脚本里的 CSS 改用 <link rel="stylesheet" href="watch-music.css">
 */
(function(){
  if(window.WatchMusic)return;
  var CSS="/* 在线音乐模块样式 —— 抽取自《英汉手表词典》 */\n.mu{position:fixed;top:0;left:0;right:0;bottom:0;z-index:55;background:#f5f2ea;display:none;flex-direction:column}\n\nbody.dark .mu{background:#0d1211}\n\nbody.muopen .mu{display:flex}\n\n.muhead{position:relative;height:44px;flex:none;border-bottom:1px solid #e2dccd}\n\nbody.dark .muhead{border-bottom-color:#26302b}\n\n.muback{position:absolute;left:0;top:0;width:44px;height:44px;border:0;background:none;color:#1f5c4d;font-size:22px;line-height:44px}\n\nbody.dark .muback{color:#8fc9b4}\n\n.muttl{height:44px;line-height:44px;text-align:center;font-size:15px;font-weight:600;color:#1c2a25}\n\nbody.dark .muttl{color:#e8f0ea}\n\n.muadd{position:absolute;right:5px;top:6px;height:32px;padding:0 9px;border:1px solid #d8dfd8;border-radius:8px;background:#fffdf8;color:#3f4a45;font-size:12px}\n\nbody.dark .muadd{background:#141d1a;color:#dfe9e2;border-color:#2c3833}\n\n.mufind{flex:none;padding:6px}\n\n.mutabs{display:flex;gap:4px}\n\n.mutabs button{flex:1;height:30px;border:1px solid #dfe3dc;border-radius:8px;background:#fffdf8;color:#5b6660;font-size:11px;padding:0}\n\nbody.dark .mutabs button{background:#141d1a;color:#a9b8ae;border-color:#2c3833}\n\n.mutabs button.on{background:#1f5c4d;border-color:#1f5c4d;color:#fff}\n\n.murow{display:flex;gap:5px;margin-top:5px}\n\n.murow input{flex:1;min-width:0;height:38px;box-sizing:border-box;border:1px solid #dfe3dc;border-radius:9px;background:#fff;color:#1c2a25;font-size:14px;padding:0 8px;outline:none}\n\nbody.dark .murow input{background:#141d1a;color:#dfe9e2;border-color:#2c3833}\n\n.murow button{width:60px;height:38px;border:0;border-radius:9px;background:#1f5c4d;color:#fff;font-size:13px}\n\n.mutip{height:16px;line-height:16px;margin-top:3px;font-size:10px;color:#7d8b82;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}\n\n.mulist{flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:0 6px 4px}\n\n.muempty{text-align:center;font-size:11px;color:#8a938c;padding:26px 10px;line-height:1.7}\n\n.muit{display:block;width:100%;text-align:left;border:0;border-bottom:1px solid #efe8d8;background:#fffdf8;color:#1c2a25;border-radius:8px;margin-bottom:4px;padding:5px 8px;min-height:44px;box-sizing:border-box}\n\nbody.dark .muit{background:#141d1a;color:#e8f0ea;border-bottom-color:#26302b}\n\n.muit.on{background:#e6efe8}\n\nbody.dark .muit.on{background:#1d2c25}\n\n.mun{display:block;font-size:12px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\n.mua{display:block;font-size:10px;color:#7d8b82;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\n.muplay{flex:none;height:66px;border-top:1px solid #e2dccd;background:#fffdf8;padding:4px 6px;box-sizing:border-box}\n\nbody.dark .muplay{background:#141b18;border-top-color:#26302b}\n\n.munow{height:18px;line-height:18px;font-size:10px;color:#5b6660;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\nbody.dark .munow{color:#a9b8ae}\n\n.muctl{display:flex;gap:4px;margin-top:2px}\n\n.muctl button{flex:1;height:38px;border:0;border-radius:8px;background:#eef3ef;color:#254239;font-size:13px}\n\n.muctl button#muPlay{background:#1f5c4d;color:#fff;font-size:15px}\n\nbody.dark .muctl button{background:#1b2722;color:#dfe9e2}\n\nbody.dark .muctl button#muPlay{background:#2c6a58;color:#fff}\n.muit{position:relative;padding-right:34px}\n\n.mudots{position:absolute;right:4px;top:50%;margin-top:-14px;width:26px;height:28px;border:1px solid #d8dfd8;border-radius:7px;background:#f3f7f4;color:#3f4a45;font-size:13px;line-height:1;padding:0}\n\nbody.dark .mudots{background:#1b2722;color:#dfe9e2;border-color:#2c3833}\n\n.mudet{position:absolute;left:0;right:0;top:0;bottom:0;z-index:60;background:#f5f2ea;display:none;flex-direction:column}\n\nbody.dark .mudet{background:#0d1211}\n\n.mudet.on{display:flex}\n\n.mudh{position:relative;height:40px;flex:none;border-bottom:1px solid #e2dccd}\n\nbody.dark .mudh{border-bottom-color:#26302b}\n\n.mudbk{position:absolute;left:0;top:0;width:40px;height:40px;border:0;background:none;color:#1f5c4d;font-size:20px;line-height:40px}\n\nbody.dark .mudbk{color:#8fc9b4}\n\n.mudt{height:40px;line-height:40px;text-align:center;font-size:13px;font-weight:600;color:#1c2a25;padding:0 44px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}\n\nbody.dark .mudt{color:#e8f0ea}\n\n.mudtabs{display:flex;gap:4px;flex:none;padding:6px}\n\n.mudtabs button{flex:1;height:30px;border:1px solid #dfe3dc;border-radius:8px;background:#fffdf8;color:#5b6660;font-size:11px;padding:0}\n\nbody.dark .mudtabs button{background:#141d1a;color:#a9b8ae;border-color:#2c3833}\n\n.mudtabs button.on{background:#1f5c4d;border-color:#1f5c4d;color:#fff}\n\n.mudbody{flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:0 8px 10px;font-size:12px;color:#1c2a25;line-height:1.7}\n\nbody.dark .mudbody{color:#dfe9e2}\n\n.mulr{padding:1px 0;white-space:pre-wrap;word-break:break-word}\n\n.mulr.on{color:#1f5c4d;font-weight:600}\n\nbody.dark .mulr.on{color:#8fc9b4}\n\n.mulrt{color:#8a938c;font-size:9px;margin-right:5px}\n\n.muart{display:flex;gap:8px;align-items:center;padding:4px 0 8px}\n\n.muart img{width:54px;height:54px;border-radius:9px;object-fit:cover;background:#e6e6e6}\n\n.muartn{font-size:14px;font-weight:600}\n\n.muacts{display:flex;gap:6px;padding:6px 0 10px}\n\n.muacts button{flex:1;height:36px;border:1px solid #dfe3dc;border-radius:9px;background:#fffdf8;color:#254239;font-size:12px}\n\nbody.dark .muacts button{background:#141d1a;color:#dfe9e2;border-color:#2c3833}\n\n.mupath{font-size:10px;color:#7d8b82;word-break:break-all}\n\n.muempty2{text-align:center;font-size:11px;color:#8a938c;padding:22px 8px}";
  var HTML="<section class=\"mu\" id=\"mu\">\n <div class=\"muhead\"><button class=\"muback\" id=\"muBack\" aria-label=\"返回\">‹</button><div class=\"muttl\">音乐</div><button class=\"muadd\" id=\"muPick\" aria-label=\"本地音乐\">本地</button></div>\n <div class=\"mufind\">\n  <div class=\"mutabs\" id=\"muSrv\"><button data-sv=\"netease\" class=\"on\">网易云</button><button data-sv=\"tencent\">QQ音乐</button><button data-sv=\"kugou\">酷狗</button></div>\n  <div class=\"murow\"><input id=\"muQ\" type=\"text\" placeholder=\"歌名/歌手，或网易ID/QQ链接\" autocomplete=\"off\"><button id=\"muGo\">搜索</button></div>\n  <div class=\"mutip\" id=\"muTip\">搜索歌曲后点结果播放；版权受限歌曲可能失败</div>\n </div>\n <div class=\"mulist\" id=\"muList\"><div class=\"muempty\">输入歌名搜索，或在网易云歌曲页复制歌曲 ID<br>也可粘贴 MP3/M4A 音频直链</div></div>\n <div class=\"muplay\">\n  <div class=\"munow\" id=\"muNow\">未播放</div>\n  <div class=\"muctl\"><button id=\"muPrev\" aria-label=\"上一首\">‹‹</button><button id=\"muPlay\" aria-label=\"播放\">▶</button><button id=\"muNext\" aria-label=\"下一首\">››</button><button id=\"muDl\" aria-label=\"下载\">下载</button></div>\n </div>\n <div class=\"mudet\" id=\"muDet\">\n  <div class=\"mudh\"><button class=\"mudbk\" id=\"muDetBack\" aria-label=\"返回\">‹</button><div class=\"mudt\" id=\"muDetTtl\">歌曲</div></div>\n  <div class=\"mudtabs\" id=\"muDetTabs\"><button data-t=\"lrc\" class=\"on\">歌词</button><button data-t=\"art\">歌手</button><button data-t=\"dl\">下载</button></div>\n  <div class=\"mudbody\" id=\"muDetBody\"></div>\n </div>\n <audio id=\"muAudio\" preload=\"none\"></audio>\n <input id=\"muFile\" type=\"file\" accept=\"audio/*\" style=\"display:none\">\n</section>";
  function boot(){
    if(!document.getElementById('wd-mu-style')){
      var st=document.createElement('style');st.id='wd-mu-style';
      st.appendChild(document.createTextNode(CSS));document.head.appendChild(st);
    }
    if(!document.getElementById('wd-WatchMusic-root')){
      var box=document.createElement('div');box.id='wd-WatchMusic-root';box.innerHTML=HTML;document.body.appendChild(box);
    }
(function(){
 if(window.__muInit)return;window.__muInit=1;
 var A=document.getElementById('muAudio'),LIST=document.getElementById('muList'),TIP=document.getElementById('muTip'),Q=document.getElementById('muQ'),NOW=document.getElementById('muNow'),PLAY=document.getElementById('muPlay');
 var srv='netease',items=[],queue=[],qi=-1,cur=null,busy=false,failN=0;
 var DET=document.getElementById('muDet'),DETB=document.getElementById('muDetBody'),DETT=document.getElementById('muDetTtl'),DTABS=document.getElementById('muDetTabs');
 var detIt=null,detTab='lrc';
 function esc(t){return String(t||'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');}
 function tip(t){TIP.textContent=t;}
 function toast2(t){try{if(window.toast)window.toast(t);}catch(e){}}
 function nameOf(u){var n=u.split('#')[0].split('?')[0].split('/').pop();try{n=decodeURIComponent(n);}catch(e){}if(!n||n==='url'){try{n=u.split('/')[2]||'链接播放';}catch(e){n='链接播放';}}return n||u;}
 function isAudio(u){return /\.(mp3|m4a|aac|flac|wav|ogg|opus)(\?|#|$)/i.test(u);}
 function render(){
  if(!items.length){LIST.innerHTML='<div class="muempty">没有结果，换个关键词或直接粘贴音频直链</div>';return;}
  var h='',i,it;
  for(i=0;i<items.length;i++){it=items[i];
   h+='<div class="muit'+(it===cur?' on':'')+'" data-i="'+i+'"><span class="mun">'+esc(it.title)+'</span><span class="mua">'+esc(it.author||'')+'</span><button class="mudots" data-dots="'+i+'" aria-label="歌词歌手下载">⋯</button></div>';
  }
  LIST.innerHTML=h;
 }
 function setNow(t){NOW.textContent=t||'未播放';NOW.setAttribute('title',t||'');}
 function resolve(it,cb){
  if(it.play){cb(it.play);return;}
  if(it.sv==='kugou'){
   var hash=it.hash||it.id;
   if(!hash){tip('酷狗缺少歌曲编号，换一首试试');cb(null);return;}
   var kn='muKgP'+(+new Date())+Math.floor(Math.random()*1000),kdone=false,ktm;
   function kend(u){if(kdone)return;kdone=true;clearTimeout(ktm);try{delete window[kn];}catch(e){window[kn]=null;}cb(u);}
   ktm=setTimeout(function(){kend(null);},8000);
   window[kn]=function(j){
    var u=j&&j.url;
    if(u){u=u.replace(/^http:/,'https:');it.play=u;it.alts=[];var bk=j.backup_url||[],i;for(i=0;i<bk.length;i++){it.alts.push(String(bk[i]).replace(/^http:/,'https:'));}}
    kend(u||null);
   };
   var sc=document.createElement('script');
   sc.src='https://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&format=jsonp&callback='+kn+'&hash='+encodeURIComponent(hash);
   sc.onerror=function(){kend(null);};
   document.body.appendChild(sc);
   return;
  }
  if(it.sv==='netease'&&it.id){
   it.play='https://api.injahow.cn/meting/?server=netease&type=url&id='+encodeURIComponent(it.id);
   it.alts=['https://music.163.com/song/media/outer/url?id='+it.id+'.mp3','https://meting.jinghuashang.cn/?type=url&id='+it.id,'https://api.injahow.cn/meting/?server=netease&type=url&id='+encodeURIComponent(it.id)];
   cb(it.play);return;
  }
  if(it.sv==='tencent'&&it.id&&window.fetch){
   var same=[],i,settled=false,tm,attempt=0;
   function done(u){if(settled)return;settled=true;clearTimeout(tm);cb(u);}
   tm=setTimeout(function(){done(null);},12000);
   for(i=0;i<queue.length;i++){if(queue[i].sv==='tencent'&&queue[i].title===it.title&&queue[i].id)same.push(queue[i]);}
   if(same.length<1)same=[it];
   var k=0;
   (function tryOne(){
    if(k>=same.length||attempt>=3){done(null);return;}
    var c=same[k++];
    if(c.play){done(c.play);return;}
    attempt++;
    fetch('https://api.vkeys.cn/v2/music/tencent?mid='+encodeURIComponent(c.id)+'&_='+Date.now(),{cache:'no-store'}).then(function(r){return r.json();}).then(function(j){
     var x=j&&j.data&&j.data.url;
     if(j&&j.code===200&&x){x=x.replace(/^http:/,'https:');c.play=x;it.play=x;it.alts=[];done(x);}else if(attempt<3){setTimeout(tryOne,500);}else tryOne();
    }).catch(function(){if(attempt<3){setTimeout(tryOne,500);}else tryOne();});
   })();
   return;
  }
  it.alts=[];cb(it.url);
 }
 function playAt(i){
  var it=queue[i];if(!it)return;
  it.altI=0;
  cur=it;qi=i;setNow(it.title+(it.author?' · '+it.author:'')+' · 获取地址');
  resolve(it,function(u){
   if(cur!==it)return;
   if(!u){failN++;if(queue.length>1&&failN<6){tip('该曲暂无可用地址，自动换下一首…');setTimeout(function(){muStep(1);},700);return;}tip('无法获取播放地址，请换歌或换平台');setNow(it.title);return;}
   failN=0;setNow(it.title+(it.author?' · '+it.author:''));
   A.src=u;A.load();
   try{var p=A.play();if(p&&p.catch)p.catch(function(){tip('已暂停：点下方▶播放，或换一首');});}catch(e){tip('播放失败');}
   render();
  });
 }
 function setQueue(it){queue=[it];items=[it];qi=0;render();playAt(0);}
 function direct(u,name){
  if(!u)return;
  var id,mid;
  if(/^\d{5,}$/.test(u)){setQueue({title:name||('网易云 '+u),author:'直链',sv:'netease',id:u});return;}
  else if(/music\.163\.com/.test(u)){
   id=(u.match(/[?&#]id=(\d+)/)||[])[1];
   if(id){setQueue({title:name||('网易云 '+id),author:'直链',sv:'netease',id:id});return;}
  }else if(/y\.qq\.com|qq\.com\/music/.test(u)&&!isAudio(u)){
   mid=(u.match(/songmid=([0-9A-Za-z]+)/)||[])[1]||(u.match(/songDetail\/([0-9A-Za-z]+)/)||[])[1];
   if(mid){setQueue({title:name||('QQ '+mid),author:'直链',sv:'tencent',id:mid});return;}
   tip('未能识别QQ歌曲编号，请粘贴含 songmid 的链接，或切换平台搜索');return;
  }else if(/kugou\.com/.test(u)&&!isAudio(u)){
   tip('酷狗分享页无法直连，请切换酷狗搜索歌名');return;
  }
  if(!isAudio(u)&&!/music\.163\.com\/song\/media/.test(u)){tip('请粘贴音频直链（MP3/M4A/AAC）');return;}
  setQueue({title:name||nameOf(u),author:'直链',url:u});
  tip('正在播放直链');
 }
 function altSearch(q,sv){
  if(busy)return;busy=true;
  var done=false,tm=setTimeout(function(){if(done)return;done=true;busy=false;tip('备用搜索也超时了，请稍后重试');},12000);
  fetch('https://api.i-meto.com/meting/api?server='+sv+'&type=search&id='+encodeURIComponent(q)+'&limit=15').then(function(r){return r.json();}).then(function(d){
   if(done)return;done=true;clearTimeout(tm);busy=false;
   var arr=[],i,x,url,id;
   for(i=0;i<d.length&&i<15;i++){x=d[i];if(!x)continue;url=x.url||'';
    if(sv==='netease')id=(url.match(/[?&]id=(\d+)/)||[])[1]||'';
    else id=(url.match(/[?&]id=([A-Za-z0-9]+)/)||[])[1]||'';
    arr.push({title:x.title||x.name||'未命名',author:x.author||x.artist||'',url:'',sv:sv,id:id});
   }
   items=arr;queue=arr.slice();qi=-1;cur=null;render();
   tip(arr.length?('备用源找到 '+arr.length+' 首，点歌名播放'):'备用源也没有找到，换个关键词');
  }).catch(function(){if(done)return;done=true;clearTimeout(tm);busy=false;tip('备用搜索失败，请检查网络');});
 }
 function vSearch(q){
  if(busy)return;busy=true;
  var sv=srv==='tencent'?'tencent':'netease',fin=false;
  function end(){if(fin)return false;fin=true;busy=false;clearTimeout(tm);return true;}
  var tm=setTimeout(function(){if(end()){tip('主搜索超时，尝试备用源…');altSearch(q,sv);}},12000);
  tip('搜索中…');
  fetch('https://api.vkeys.cn/v2/music/'+sv+'?word='+encodeURIComponent(q)).then(function(r){return r.json();}).then(function(j){
   if(!end())return;
   var d=(j&&j.data)||[],arr=[],i,x;
   for(i=0;i<d.length&&i<15;i++){x=d[i];if(!x)continue;
    arr.push({title:x.song||x.title||'未命名',author:x.singer||x.author||'',url:'',sv:sv,id:String(sv==='netease'?(x.id||''):(x.mid||'')),numId:String(x.id||''),cover:x.cover||''});
   }
   items=arr;queue=arr.slice();qi=-1;cur=null;render();
   tip(arr.length?('找到 '+arr.length+' 首，点歌名播放'):'没有找到，尝试备用源…');
   if(!arr.length)altSearch(q,sv);
  }).catch(function(){if(!end())return;tip('主搜索失败，尝试备用源…');altSearch(q,sv);});
 }
 function kgSearch(q){
  if(busy)return;busy=true;
  tip('搜索中…');LIST.innerHTML='<div class="muempty">正在搜索酷狗…</div>';
  var n='muKgCb'+(+new Date())+Math.floor(Math.random()*1000),done=false;
  var tm=setTimeout(function(){if(done)return;done=true;busy=false;tip('酷狗搜索超时，请重试');LIST.innerHTML='<div class="muempty">酷狗搜索超时</div>';},12000);
  window[n]=function(d){
   if(done)return;done=true;clearTimeout(tm);busy=false;
   try{delete window[n];}catch(e){window[n]=null;}
   var lists=(d&&d.data&&d.data.lists)||[],arr=[],i,x;
   for(i=0;i<lists.length&&i<15;i++){x=lists[i];if(!x)continue;
    arr.push({title:x.SongName||x.FileName||'未命名',author:x.SingerName||'',url:'',sv:'kugou',id:x.FileHash||x.HQFileHash||'',hash:x.FileHash||''});
   }
   items=arr;queue=arr.slice();qi=-1;cur=null;render();
   tip(arr.length?('找到 '+arr.length+' 首；酷狗受版权限制的曲目可能无法播放'):'酷狗没有找到结果');
  };
  var sc=document.createElement('script');
  sc.src='https://songsearch.kugou.com/song_search_v2?keyword='+encodeURIComponent(q)+'&page=1&pagesize=15&callback='+n;
  sc.onerror=function(){if(done)return;done=true;clearTimeout(tm);busy=false;tip('酷狗搜索失败，请检查网络');LIST.innerHTML='<div class="muempty">酷狗搜索失败</div>';};
  document.body.appendChild(sc);
 }
 function search(){
  if(busy)return;
  var q=(Q.value||'').replace(/^\s+|\s+$/g,'');if(!q){tip('请输入歌名或链接');return;}
  if(/^https?:/i.test(q)||/^\d{5,}$/.test(q)||/music\.163\.com/.test(q)){direct(q);return;}
  if(srv==='kugou'){kgSearch(q);return;}
  if(!window.fetch){tip('浏览器版本不支持在线搜索');return;}
  vSearch(q);return;
  busy=true;tip('搜索中…');LIST.innerHTML='<div class="muempty">正在搜索…</div>';
  var u='https://api.i-meto.com/meting/api?server='+srv+'&type=search&id='+encodeURIComponent(q)+'&limit=15';
  var done=false;
  var timer=setTimeout(function(){if(done)return;done=true;busy=false;vSearch(q);},12000);
  fetch(u).then(function(r){return r.json();}).then(function(d){
   if(done)return;done=true;clearTimeout(timer);
   busy=false;
   if(!d||!d.length||!d[0]||!d[0].title){tip('没有找到，或搜索接口暂不可用');LIST.innerHTML='<div class="muempty">没有结果，换关键词或换平台试试</div>';return;}
   items=[];var i,x;
   for(i=0;i<d.length&&i<15;i++){x=d[i];if(x&&x.url){
    var mm=x.url.match(/[?&]id=([^&]+)/),mid=mm?mm[1]:'';
    items.push({title:x.title||'未命名',author:x.author||'',url:x.url,sv:srv,id:mid});
   }}
   queue=items.slice();qi=-1;cur=null;render();tip('找到 '+items.length+' 首，点歌名播放');
  }).catch(function(){if(done)return;done=true;clearTimeout(timer);busy=false;vSearch(q);});
 }
 function muStep(dir){
  if(queue.length<1)return;
  if(queue.length===1){playAt(0);return;}
  var n=(qi+(dir>0?1:-1)+queue.length)%queue.length;
  if(n<0)n=queue.length-1;playAt(n);
 }

 function firstArtist(a){var n=String(a||'');var cut=n.split(/\s*[\/、,&]\s*|\s+feat\.?\s+/i);return (cut[0]||n).replace(/^\s+|\s+$/g,'');}
 function fname(it){return String((it&&it.title)||'music').replace(/[\\/:*?"<>|]/g,'_');}
 function lrcRows(txt){
  var ls=String(txt||'').split(/\r?\n/),out=[],i,m,line,re=/^\[\d{1,2}:\d{1,2}(?:[.:]\d{1,3})?\]/,st=/\s*\[\d{1,2}:\d{1,2}(?:[.:]\d{1,3})?\]/g;
  for(i=0;i<ls.length;i++){
   line=String(ls[i]||'').replace(/\s+$/,'');
   if(!re.test(line)){continue;}
   out.push(line.replace(st,'').replace(/^\s*/,''));
  }
  return out;
 }
 function vlyric(sv,id,ok,fail){
  fetch('https://api.vkeys.cn/v2/music/'+sv+'/lyric?id='+encodeURIComponent(id)+'&_='+Date.now(),{cache:'no-store'})
   .then(function(r){return r.json();}).then(function(j){
     var d=j&&j.data&&(j.data.lrc||j.data.lyric||'');
     if(d&&d.length>8)ok(d);else fail();
   }).catch(fail);
 }
 function getLyric(it,ok){
  var done=false;
  function fin(t){if(done)return;done=true;ok(t||'');}
  if(it.sv==='netease'&&it.id){vlyric('netease',it.id,fin,function(){byName();});return;}
  if(it.sv==='tencent'&&(it.numId||it.id)){vlyric('tencent',it.numId||it.id,fin,function(){byName();});return;}
  byName();
  function byName(){
   fetch('https://api.vkeys.cn/v2/music/netease?word='+encodeURIComponent((it.title||'')+' '+(it.author||''))+'&num=3',{cache:'no-store'})
    .then(function(r){return r.json();}).then(function(j){
      var d=(j&&j.data)||[];
      if(!d.length)return fin('');
      vlyric('netease',d[0].id,fin,function(){fin('');});
    }).catch(function(){fin('');});
  }
 }
 function showLrc(){
  if(!detIt)return;
  DETB.innerHTML='<div class="muempty2">正在取歌词…</div>';
  var it=detIt;
  getLyric(it,function(txt){
   if(detIt!==it||detTab!=='lrc')return;
   var rows=lrcRows(txt);
   if(!rows.length){DETB.innerHTML='<div class="muempty2">这首歌没取到歌词<br>换个版本或在别的平台搜同一首再进来看</div>';return;}
   var h='',i;
   for(i=0;i<rows.length;i++){h+='<div class="mulr">'+esc(rows[i])+'</div>';}
   DETB.innerHTML='<div class="mupath" style="padding:4px 0 6px">共 '+rows.length+' 行</div>'+h;
   DETB.scrollTop=0;
  });
 }
 function showArt(){
  if(!detIt)return;
  var it=detIt,name=firstArtist(it.author)||it.title,sv=it.sv==='kugou'?'netease':it.sv;
  DETB.innerHTML='<div class="muempty2">正在找「'+esc(name)+'」…</div>';
  if(!window.fetch){DETB.innerHTML='<div class="muempty2">浏览器不支持联网查歌手</div>';return;}
  fetch('https://api.vkeys.cn/v2/music/'+sv+'?word='+encodeURIComponent(name)+'&num=20',{cache:'no-store'})
   .then(function(r){return r.json();}).then(function(j){
    if(!detIt||detTab!=='art')return;
    var d=(j&&j.data)||[],arr=[],i,x,pic='';
    for(i=0;i<d.length;i++){
     x=d[i];if(!x)continue;
     var sn=x.singer||x.author||'';
     if(sn&&sn.indexOf(name)<0)continue;
     if(!pic)pic=x.cover||'';
     arr.push({title:x.song||x.title||'未命名',author:sn,sv:sv,id:String(sv==='netease'?(x.id||''):(x.mid||'')),numId:String(x.id||''),cover:x.cover||''});
     if(arr.length>=15)break;
    }
    var h='<div class="muart">'+(pic?'<img src="'+esc(pic)+'" alt="">':'')+'<div><div class="muartn">'+esc(name)+'</div><div class="mua">'+esc(sv==='netease'?'网易云':'QQ音乐')+' · 同歌手 '+arr.length+' 首</div></div></div>';
    if(!arr.length){DETB.innerHTML=h+'<div class="muempty2">这个平台没找到该歌手的歌，换平台搜索试试</div>';return;}
    for(i=0;i<arr.length;i++){
     h+='<div class="muit" data-a="'+i+'" style="padding-right:8px"><span class="mun">'+esc(arr[i].title)+'</span><span class="mua">'+esc(arr[i].author)+'</span></div>';
    }
    DETB.innerHTML=h;
    DETB.onclick=function(e){
     var t=e.target||e.srcElement,d=0;
     while(t&&t!==DETB&&d<4){if(t.getAttribute&&t.getAttribute('data-a')!=null){
       var k=+t.getAttribute('data-a'),pick=arr[k];
       if(pick){queue=arr.slice();qi=k;cur=pick;playAt(k);tip('正在播放：'+pick.title);}
       return;}t=t.parentNode;d++;}
    };
   }).catch(function(){DETB.innerHTML='<div class="muempty2">歌手信息获取失败，检查网络后重试</div>';});
 }
 function showDl(){
  if(!detIt)return;
  var it=detIt;
  DETB.innerHTML='<div class="muacts"><button id="muDl2">下载到本机</button><button id="muCpy">复制直链</button></div>'
   +'<div class="mupath" id="muPath">文件名：'+esc(fname(it))+'.mp3<br>点「下载到本机」会先解析可用音源，再存到浏览器下载目录</div>';
  document.getElementById('muDl2').onclick=function(){
   var p=document.getElementById('muPath');p.textContent='正在解析地址…';
   resolve(it,function(u){
    if(!u){p.textContent='没取到可用地址（可能受版权限制），换平台或换一首再试';return;}
    p.textContent='地址：'+u;
    fetch(u).then(function(r){return r.blob();}).then(function(b){
      if(!b.size)throw new Error('empty');
      var a=document.createElement('a');a.href=URL.createObjectURL(b);a.download=fname(it)+'.mp3';
      document.body.appendChild(a);a.click();
      setTimeout(function(){try{URL.revokeObjectURL(a.href);}catch(e){}if(a.parentNode)a.parentNode.removeChild(a);},1500);
      p.textContent='已开始下载：'+fname(it)+'.mp3';
      toast2('已开始下载');
    }).catch(function(){
      try{window.open(u,'_blank');p.textContent='浏览器拦了直接下载，已在新窗口打开音频，用浏览器菜单保存';}
      catch(e){p.textContent='该音源跨域限制，无法直接下载';}
    });
   });
  };
  document.getElementById('muCpy').onclick=function(){
   var p=document.getElementById('muPath');p.textContent='正在取直链…';
   resolve(it,function(u){
    if(!u){p.textContent='没取到可用地址';return;}
    p.textContent=u;
    function ok(){toast2('直链已复制');p.textContent='直链已复制：'+u;}
    try{
     if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(u).then(ok,function(){fb();});}
     else fb();
    }catch(e){fb();}
    function fb(){
     var ta=document.createElement('textarea');ta.value=u;document.body.appendChild(ta);ta.select();
     try{document.execCommand('copy');ok();}catch(e){p.textContent='复制失败，请手动选中上面的地址';}
     document.body.removeChild(ta);
    }
   });
  };
 }
 function paintTabs(){
  var bs=DTABS.getElementsByTagName('button'),i;
  for(i=0;i<bs.length;i++)bs[i].className=bs[i].getAttribute('data-t')===detTab?'on':'';
 }
 function showTab(){
  paintTabs();
  if(detTab==='lrc')showLrc();else if(detTab==='art')showArt();else showDl();
 }
 function openDet(i){
  var it=items[i];if(!it){tip('先搜索一首');return;}
  detIt=it;detTab='lrc';DETT.textContent=it.title+(it.author?' · '+it.author:'');
  DET.className='mudet on';showTab();
 }
 DTABS.onclick=function(e){
  var t=e.target||e.srcElement;
  if(!t.getAttribute||!t.getAttribute('data-t'))return;
  detTab=t.getAttribute('data-t');showTab();
 };
 document.getElementById('muDetBack').onclick=function(){DET.className='mudet';detIt=null;};
 window.muDetail=function(){if(cur){var i=items.indexOf(cur);if(i>=0)openDet(i);}};

 window.muStep=muStep;
 window.muTitle=function(){return cur?cur.title:'未播放';};
 window.muOpen=function(){document.body.className=document.body.className.replace(/\s*(calcopen|calopen|chemopen|offopen|gopen|pdopen|setopen|clockopen|mpopen|radopen|muopen)/g,'')+' muopen';};
 document.getElementById('muBack').onclick=function(){document.body.className=document.body.className.replace(/\s*muopen/g,'');};
 document.getElementById('muGo').onclick=search;
 Q.onkeydown=function(e){if((e.keyCode||e.which)===13){search();}}
 document.getElementById('muSrv').onclick=function(e){
  var t=e.target||e.srcElement;if(!t.getAttribute||!t.getAttribute('data-sv'))return;
  var bs=this.getElementsByTagName('button'),i;
  for(i=0;i<bs.length;i++)bs[i].className=bs[i]===t?'on':'';
  srv=t.getAttribute('data-sv');tip('已切换平台，重新搜索即可');
 };
 LIST.onclick=function(e){
  var t=e.target||e.srcElement,d=0;
  while(t&&t!==LIST&&d<4){
   if(t.getAttribute&&t.getAttribute('data-dots')!=null){openDet(+t.getAttribute('data-dots'));return;}
   if(t.getAttribute&&t.getAttribute('data-i')!=null){playAt(+t.getAttribute('data-i'));return;}
   t=t.parentNode;d++;
  }
 };
 document.getElementById('muPrev').onclick=function(){muStep(-1);};
 document.getElementById('muNext').onclick=function(){muStep(1);};
 PLAY.onclick=function(){if(!cur){tip('先搜索或粘贴歌曲');return;}if(A.paused){try{A.play();}catch(e){}}else A.pause();};
 document.getElementById('muDl').onclick=function(){
  if(!cur){tip('先播放一首歌再下载');return;}
  var it=cur,n=(it.title||'music').replace(/[\\/:*?"<>|]/g,'_')+'.mp3',w=null;
  try{w=window.open('','_blank');}catch(e){w=null;}
  tip('正在准备下载…');
  resolve(it,function(u){
   if(!u){tip('无法获取下载地址');if(w){try{w.close();}catch(e){}}return;}
   fetch(u).then(function(r){return r.blob();}).then(function(b){
   if(!b.size)throw new Error('empty');
   var a=document.createElement('a');a.href=URL.createObjectURL(b);a.download=n;document.body.appendChild(a);a.click();
   setTimeout(function(){try{URL.revokeObjectURL(a.href);}catch(e){}if(a.parentNode)a.parentNode.removeChild(a);},1500);
   if(w){try{w.close();}catch(e){}}
   tip('已开始下载');
  }).catch(function(){
   if(w){try{w.location.href=u;tip('已在新窗口打开音频，可用浏览器菜单保存');return;}catch(e){}}
   tip('受版权或跨域限制，无法直接下载');
   });
  });
 };
 document.getElementById('muPick').onclick=function(){document.getElementById('muFile').click();};
 document.getElementById('muFile').onchange=function(){
  var f=this.files&&this.files[0];if(!f)return;
  var fr=new FileReader();
  fr.onload=function(){setQueue({title:f.name.replace(/\.\w+$/,''),author:'本地文件',url:fr.result});tip('已载入本地音乐');};
  fr.readAsDataURL(f);this.value='';
 };
 A.onplay=function(){PLAY.innerHTML='❚❚';if(cur)tip('正在播放：'+cur.title);};
 A.onpause=function(){PLAY.innerHTML='▶';};
 var skipTry=0;
 A.onplaying=function(){skipTry=0;};
 A.onended=function(){if(queue.length>1)muStep(1);else PLAY.innerHTML='▶';};
 A.onerror=function(){PLAY.innerHTML='▶';
  if(cur&&cur.alts&&cur.alts.length){var u=cur.alts.shift();if(u){A.src=u;A.load();try{A.play();}catch(e){}tip('切换备用音源…');return;}}
  if(queue.length>1&&skipTry<4){skipTry++;tip('该曲受限，自动换下一首…');setTimeout(function(){muStep(1);},700);}
  else tip('无法播放：链接失效或受版权限制，换平台或换歌试试');
 };
 tip('搜索歌曲后点结果播放；版权受限歌曲可能失败');
})();
    window.WatchMusic={open:window.muOpen,step:window.muStep,title:window.muTitle};
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',boot,false);else boot();
})();

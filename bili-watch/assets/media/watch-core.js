/*!
 * watch-core.js —— 媒体三件套公共依赖（从《英汉手表词典》抽离）
 * 提供：window.toast / window.ncRange / window.ncNum / window.ncCommit / window.ncApply
 *       以及按钮、输入框、正文字号的最小基础样式（与词典内显示一致）
 * 引入：<script src="watch-core.js"></script>（放在三个模块之前）
 * 注意：若目标项目已有同名函数或自己完整的 CSS 重置，本文件不会覆盖已存在的函数；
 *       想完全接管基础样式，可在引入前设置 window.WATCHDICT_NO_BASE=1
 */
(function(){
  var BASE='body{margin:0;padding:0;color:#16201c;font-family:-apple-system,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;font-size:16px;line-height:1.5;-webkit-text-size-adjust:100%;-webkit-tap-highlight-color:transparent}'
   +'button{font-family:inherit;color:inherit;background:none;border:0;padding:0;cursor:pointer}'
   +'input{font-family:inherit;-webkit-appearance:none;border-radius:0}';
  if(!window.WATCHDICT_NO_BASE && !document.getElementById('wd-core-style')){
    var st=document.createElement('style');st.id='wd-core-style';
    st.appendChild(document.createTextNode(BASE));
    (document.head||document.documentElement).appendChild(st);
  }
  if(typeof window.toast!=='function'){
    window.toast=function(t){
      var el=document.getElementById('wdtoast');
      if(!el){el=document.createElement('div');el.id='wdtoast';
        el.style.cssText='position:fixed;left:50%;bottom:40px;margin-left:-80px;width:160px;text-align:center;background:#1b221f;color:#f7f4ec;padding:7px 0;border-radius:14px;font-size:12px;z-index:99999;opacity:0;transition:opacity .2s;pointer-events:none';
        document.body.appendChild(el);}
      el.innerHTML=t;el.style.opacity='1';clearTimeout(el._t);
      el._t=setTimeout(function(){el.style.opacity='0';},1400);
    };
  }
  if(typeof window.ncRange!=='function')window.ncRange=function(rid,nid){var r=document.getElementById(rid),n=document.getElementById(nid);if(r&&n)n.value=r.value;};
  if(typeof window.ncNum!=='function')window.ncNum=function(nid,rid){var n=document.getElementById(nid),r=document.getElementById(rid);if(n&&r&&document.activeElement!==n)r.value=n.value;};
  if(typeof window.ncCommit!=='function')window.ncCommit=function(rid,nid){var r=document.getElementById(rid),n=document.getElementById(nid);if(!r||!n)return;n.value=r.value;try{if(n.onchange)n.onchange.call(n);else n.dispatchEvent(new Event('change',{bubbles:true}));}catch(e){}};
  if(typeof window.ncApply!=='function')window.ncApply=function(nid,rid){var n=document.getElementById(nid),r=document.getElementById(rid);if(!n||!r)return;r.value=n.value;try{if(r.onchange)r.onchange.call(r);}catch(e){}};
})();

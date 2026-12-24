(function(night, space) {
  if(location.origin!=='https://group.gorkor.com' || window!==top)return;
  // On touch the timeline opens the composer before WebView dispatches click.
  // Ignore only the same gesture landing on the newly mounted photo picker.
  if (!window.__lumaComposerGuard) {
    window.__lumaComposerGuard=true;
    window.addEventListener('touchstart',start=>{
      const icon=start.target;
      if(start.touches.length!==1 || !icon.closest('.log-none-right .log--one'))return;
      // The original target may already be detached when the finger lifts.
      function finish(end){
        icon.removeEventListener('touchend',finish,true);
        icon.removeEventListener('touchcancel',finish,true);
        if(end.type==='touchend' && end.cancelable && !icon.isConnected &&
           document.querySelector('.addImg-box'))end.preventDefault();
      }
      icon.addEventListener('touchend',finish,{capture:true,passive:false});
      icon.addEventListener('touchcancel',finish,true);
    },{capture:true,passive:true});
  }
  if (window.__lumaStop) window.__lumaStop();
  const sheet = document.createElement('style');
  sheet.textContent = !night ? '' : `
    html, html body, html .container_inner, html .page, html .timeLine,
    html .group-time, html .dropLoaded-down, html .dropLoaded-noData {
      background-color:#0e0e11!important; color:#c9c9ce!important;
    }
    html .bg-f, html .msg-show, html .comment-list, html .group-time_layout,
    html .tl-right, html .log--one, html .detail-wrap, html header, html footer,
    html input, html textarea, html select, html [data-luma-bg="card"] {
      background-color:#1a1b20!important;
    }
    html [data-luma-bg="base"], html body .reply-msg, html blockquote {
      background-color:#0e0e11!important;
    }
    html div, html li, html ul, html ol, html section, html p, html header,
    html footer, html input, html textarea, html select {
      border-color:#2b2b31!important;
    }
    html body [data-luma-ink="text"], html input, html textarea, html select,
    html .comment-list, html .reply-msg, html .set-timeMain, html .article_title {
      color:#c9c9ce!important;
    }
    html ::placeholder { color:#a6a6af!important }
    html body [data-luma-ink="accent"], html body .mainC, html body .sortActive,
    html body .r-3-r, html body .foot_btn, html body .msg-sAct {
      color:#c79ab1!important;
    }
    html body .maleColor, html body .maleColor *, html body .msg-sAct.maleColor {
      color:#9ccaf8!important;
    }
    html body .femaleColor, html body .femaleColor *, html body .msg-sAct.femaleColor {
      color:#ffaba4!important;
    }
    html body .comment-list .reply-msg, html body .reply-msg * {
      color:#c9c9ce!important;
    }`;
  if(night) sheet.textContent += `
    html body [data-luma-edge] {
      left:-2px!important; right:auto!important; width:calc(100% + 4px)!important;
      max-width:none!important; box-sizing:border-box!important;
      background-color:#1a1b20!important; border-inline-color:transparent!important;
    }
    html body .foot_btn, html body .foot_btn::before, html body .foot_btn::after,
    html body [data-luma-edge][data-luma-split] *,
    html body [data-luma-edge][data-luma-split] *::before,
    html body [data-luma-edge][data-luma-split] *::after {
      border-left-color:#34353d!important; border-right-color:#34353d!important;
    }
    html body [data-luma-edge][data-luma-split]::after {
      content:""!important; display:block!important; pointer-events:none!important;
      position:absolute!important; left:50%!important; top:0!important;
      width:3px!important; height:100%!important; z-index:2!important;
      transform:translateX(-50%)!important; border:0!important;
      background:linear-gradient(to right,#1a1b20 1px,#34353d 1px,#34353d 2px,#1a1b20 2px)!important;
    }`;
  // Add guidance only under the site's unavailable-post notice.
  sheet.textContent += `
    html body [data-luma-missing]::after {
      content:"清除异常消息请前往官方 APP";
      display:block; margin-top:8px; font-size:13px; font-weight:400;
      line-height:1.6; text-align:center; white-space:normal;
      color:${night?'#aaaab5':'#686873'}; pointer-events:none;
    }`;
  const missing='此动态无权限查看或不存在或已被删除';
  function checkNotice(el){
    if(!el || !el.matches('div,p,span,section,main,li') ||
       el.closest('.comment-list,.reply-msg,.timeLine,[contenteditable]'))return;
    if(!el.childElementCount && el.textContent.trim()===missing)
      el.setAttribute('data-luma-missing','');
    else el.removeAttribute('data-luma-missing');
  }
  function scanNotice(root){
    if(root.nodeType!==1)return;
    checkNotice(root);
    const nodes=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);
    while(nodes.nextNode()){
      if(nodes.currentNode.data.trim()===missing)checkNotice(nodes.currentNode.parentElement);
    }
  }
  const notices=new MutationObserver(records=>{
    for(const r of records){
      checkNotice(r.type==='characterData'?r.target.parentElement:r.target);
      if(r.type==='childList')r.addedNodes.forEach(scanNotice);
    }
  });
  notices.observe(document.body,{subtree:true,childList:true,characterData:true});
  scanNotice(document.body);
  document.head.appendChild(sheet);
  // Classify other site colors without changing inline styles or filtering photos.
  let colors;
  if(night){
    const classify = roots => {
      const nodes = new Set();
      for(const root of roots){
        if(!root.isConnected || root.nodeType!==1 || nodes.has(root)) continue;
        nodes.add(root);
        root.querySelectorAll('*').forEach(el=>nodes.add(el));
      }
      for(const el of nodes){
        el.removeAttribute('data-luma-bg');
        el.removeAttribute('data-luma-ink');
      }
      const changes=[];
      for(const el of nodes){
        if(el.matches('img,video,canvas,script,style,svg,svg *')) continue;
        const style=getComputedStyle(el);
        const bg=style.backgroundColor.match(/[\d.]+/g);
        const fg=style.color.match(/[\d.]+/g);
        let surface, ink;
        if(bg && bg.length===3 && Math.min(...bg)>210 && Math.max(...bg)-Math.min(...bg)<24)
          surface=+bg[0]>249?'card':'base';
        if(fg && fg.length===3){
          const [r,g,b]=fg.map(Number);
          if(Math.max(r,g,b)-Math.min(r,g,b)<30 && Math.max(r,g,b)<196) ink='text';
          else if(r>g+22 && b>g+12 && r<170) ink='accent';
        }
        if(surface || ink) changes.push([el,surface,ink]);
      }
      for(const [el,surface,ink] of changes){
        if(surface) el.setAttribute('data-luma-bg',surface);
        if(ink) el.setAttribute('data-luma-ink',ink);
      }
    };
    classify([document.body]);
    colors=new MutationObserver(records=>{
      const roots=new Set();
      for(const r of records){
        if(r.type==='attributes') roots.add(r.target);
        else r.addedNodes.forEach(el=>roots.add(el));
      }
      classify(roots);
    });
    colors.observe(document.body,{subtree:true,childList:true,attributes:true,attributeFilter:['class','style']});
  }
  let target, old, priority, frame, observer, lastHeight, edge;
  function restore(){
    if(target) target.style.setProperty('padding-bottom',old,priority);
    target = null;
  }
  function layout(){
    let bar;
    for (let x of [.5,.2,.8]) {
      let el = document.elementFromPoint(innerWidth*x,innerHeight-4);
      while(el && el !== document.body){
        const r = el.getBoundingClientRect();
        if(r.width >= innerWidth*.7 && r.height >= 30 && r.height <= 150 &&
           Math.abs(r.bottom-innerHeight)<10 && getComputedStyle(el).position==='fixed'){
          bar=el; break;
        }
        el=el.parentElement;
      }
      if(bar) break;
    }
    const wide = night && bar && bar.getBoundingClientRect().width >= innerWidth-3 ? bar : null;
    if(edge!==wide){
      if(edge){edge.removeAttribute('data-luma-edge');edge.removeAttribute('data-luma-split');}
      edge=wide;
      if(edge) edge.setAttribute('data-luma-edge','');
    }
    if(edge){
      const text=edge.textContent.replace(/\s/g,'');
      if(text.includes('添加回复') && text.includes('写信'))edge.setAttribute('data-luma-split','');
      else edge.removeAttribute('data-luma-split');
    }
    if(!space) return;
    const next = bar && bar.previousElementSibling;
    const height = bar && bar.offsetHeight+12;
    if(next===target && lastHeight===height) return;
    restore();
    if(!next) return;
    target=next;
    lastHeight=height;
    old=next.style.paddingBottom;
    priority=next.style.getPropertyPriority('padding-bottom');
    const base=parseFloat(getComputedStyle(next).paddingBottom)||0;
    next.style.setProperty('padding-bottom',Math.max(base,height)+'px','important');
  }
  function queue(){
    if(!frame) frame=requestAnimationFrame(()=>{frame=0;layout()});
  }
  if(space || night){
    // Handle newly inserted controls before paint, even inside an animation frame.
    observer=new MutationObserver(records=>{
      if(records.some(r=>r.type!=='attributes')) layout();
      else queue();
    });
    observer.observe(document.body,{characterData:true,childList:true,subtree:true,attributes:true,attributeFilter:['class','style']});
    addEventListener('resize',queue);
    layout();
  }
  window.__lumaStop=()=>{
    notices.disconnect();
    document.querySelectorAll('[data-luma-missing]').forEach(el=>el.removeAttribute('data-luma-missing'));
    if(colors){
      colors.disconnect();
      document.querySelectorAll('[data-luma-bg],[data-luma-ink]').forEach(el=>{
        el.removeAttribute('data-luma-bg');
        el.removeAttribute('data-luma-ink');
      });
    }
    if(observer) observer.disconnect();
    if(edge){edge.removeAttribute('data-luma-edge');edge.removeAttribute('data-luma-split');}
    removeEventListener('resize',queue);
    cancelAnimationFrame(frame);
    restore();
    sheet.remove();
  };
})

(function(enabled,expected){
  if(window!==top || location.origin!==expected || !document.body)return;
  const key=Symbol.for('app.luma.browser.night');
  if(window[key])window[key]();
  if(!enabled)return;
  const html=document.documentElement;
  const css=document.createElement('style');
  const attr='data-luma-tone';
  const rules={
    canvas:'background-color:#101115', panel:'background-color:#1a1b20',
    muted:'background-color:#24252b', ink:'color:#e2e2e6', secondary:'color:#b8b9c2',
    edge:'border-color:#35363e',link:'color:#a5baff',warm:'color:#ffb391',
    green:'color:#85d9c3', violet:'color:#dab5f8'
  };
  css.textContent=Object.keys(rules).map(k=>'['+attr+'~="'+k+'"]{'+rules[k]+'!important}').join('\n')+
    'html{color-scheme:dark}input::placeholder,textarea::placeholder{color:#a0a2af!important}';
  if(['www.baidu.com','m.baidu.com'].includes(location.hostname)){
    // The two search controls are drawn with dark bitmap icons on some mobile layouts.
    css.textContent+='form [class*="voice"],form [class*="camera"],form [class*="photo"],'+
      'form [class*="audio"],form [class*="image-icon"]{filter:brightness(0) invert(.8)}'+
      'form [class*="voice"] + *,form [class*="audio"] + *{filter:brightness(0) invert(.8)}';
  }
  const rgb=s=>(s.match(/[\d.]+/g)||[]).map(Number);
  const light=a=>.2126*a[0]+.7152*a[1]+.0722*a[2];
  const spread=a=>Math.max(a[0],a[1],a[2])-Math.min(a[0],a[1],a[2]);
  const opaque=a=>a.length===3 || a[3]>.88;
  function nativeDark(){
    const scheme=document.querySelector('meta[name="color-scheme"]');
    if(scheme && scheme.content.trim()==='only light')return true;
    const body=rgb(getComputedStyle(document.body).backgroundColor);
    const bg=opaque(body)?body:rgb(getComputedStyle(html).backgroundColor);
    if(opaque(bg) && light(bg)<104)return true;
    let dark=0;
    for(const y of [.18,.45,.74]){
      let el=document.elementFromPoint(innerWidth/2,innerHeight*y);
      while(el){
        const c=rgb(getComputedStyle(el).backgroundColor);
        if(opaque(c)){if(light(c)<105)dark++;break;}
        el=el.parentElement;
      }
    }
    return dark>=2;
  }
  if(nativeDark())return;
  const pending=new Set();
  let frame=0;
  function schedule(el){
    if(!el || el.nodeType!==1 || el===css)return;
    pending.add(el);
    if(!frame)frame=requestAnimationFrame(paint);
  }
  function paint(){
    frame=0;
    const nodes=new Set();
    for(const el of pending){
      if(!el.isConnected || nodes.has(el))continue;
      nodes.add(el);
      el.querySelectorAll('*').forEach(n=>nodes.add(n));
    }
    pending.clear();
    for(const el of nodes)el.removeAttribute(attr);
    const changes=[];
    for(const el of nodes){
      if(el.matches('svg,svg *,img,picture,video,canvas,iframe,script,style,noscript,head,head *'))continue;
      const cs=getComputedStyle(el);
      const bg=rgb(cs.backgroundColor),fg=rgb(cs.color);
      const tags=[];
      const l=light(bg);
      const solid=opaque(bg);
      const neutral=spread(bg)<46;
      const media=cs.backgroundImage!=='none' && cs.backgroundImage.includes('url(');
      if(el===html)tags.push('canvas');
      else if(!media && solid && neutral && l>145)tags.push(l>247?'panel':'muted');
      if(!media && !(solid && !neutral && l>130) && light(fg)<178 && (fg.length===3 || fg[3]>.45)){
        if(spread(fg)<38)tags.push(light(fg)<102?'ink':'secondary');
        else if(fg[2]>fg[0] && fg[2]>fg[1])tags.push(fg[0]>fg[1]?'violet':'link');
        else tags.push(fg[1]>fg[0]?'green':'warm');
      }
      const border=rgb(cs.borderTopColor);
      if(spread(border)<32 && light(border)>165 && opaque(border))tags.push('edge');
      if(tags.length)changes.push([el,tags.join(' ')]);
    }
    if(!css.isConnected)document.head.appendChild(css);
    for(const [el,t] of changes)el.setAttribute(attr,t);
  }
  const observer=new MutationObserver(records=>{
    for(const r of records){
      if(r.type==='attributes')schedule(r.target);
      else r.addedNodes.forEach(schedule);
    }
  });
  schedule(html);
  observer.observe(html,{subtree:true,childList:true,attributes:true,attributeFilter:['class','style']});
  window[key]=()=>{
    observer.disconnect();cancelAnimationFrame(frame);
    css.remove();
    document.querySelectorAll('['+attr+']').forEach(el=>el.removeAttribute(attr));
    delete window[key];
  };
})

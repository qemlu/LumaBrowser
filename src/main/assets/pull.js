(function(night,site,automatic){
  if(window!==top || location.origin!==site || !document.body)return;
  const key=Symbol.for('app.luma.pull');
  if(window[key])window[key]();
  // Only inspect the touched scroll chain. Native code receives a boolean.
  const hideKey=Symbol.for('app.luma.canHide');
  let originNode=null;
  function remember(e){
    originNode=e.touches.length===1 ? e.target : null;
  }
  window[hideKey]=()=>{
    if(!originNode || !originNode.isConnected || getSelection().toString() ||
       originNode.closest('input,textarea,select,[contenteditable],video,canvas,[role=dialog]') ||
       document.querySelector('input:focus,textarea:focus,[contenteditable]:focus') ||
       (window.visualViewport && visualViewport.scale>1.01))return false;
    for(let el=originNode;el && el!==document.documentElement;el=el.parentElement){
      if(el.scrollTop>0)return true;
      if(el.scrollHeight>el.clientHeight+1 && /auto|scroll/.test(getComputedStyle(el).overflowY))return false;
    }
    return scrollY>0 || document.documentElement.scrollHeight<=innerHeight+1;
  };
  if(automatic)addEventListener('touchstart',remember,{capture:true,passive:true});
  let start=null, badge=null, ready=false, busy=false, timeout;
  function reset(){
    clearTimeout(timeout);
    if(badge)badge.remove();
    start=badge=null;
    ready=busy=false;
  }
  function begin(e){
    if(busy)return;
    reset();
    if(!e.isTrusted || e.touches.length!==1 || scrollY>0 ||
       (window.visualViewport && visualViewport.scale>1.01) ||
       e.target.closest('input,textarea,select,[contenteditable],video,canvas,iframe,[role=dialog]') ||
       document.querySelector('textarea:focus,input:focus,[contenteditable]:focus,.addImg-box') ||
       getSelection().toString())return;
    for(let el=e.target;el;el=el.parentElement)if(el.scrollTop>0)return;
    const t=e.touches[0];
    start={x:t.clientX,y:t.clientY,url:location.href};
  }
  function move(e){
    if(!start)return;
    if(e.touches.length!==1 || scrollY>0 || start.url!==location.href || e.defaultPrevented)return reset();
    const t=e.touches[0], y=t.clientY-start.y, x=Math.abs(t.clientX-start.x);
    if(y < -6 || (x>10 && x>y*.7))return reset();
    if(y<10 && !badge)return;
    if(!badge){
      badge=document.createElement('luma-refresh');
      badge.setAttribute('role','status');
      badge.style.cssText='position:fixed;top:0;left:50%;margin-left:-21px;display:grid;place-items:center;width:42px;height:42px;border-radius:50%;box-shadow:0 2px 10px #0003;pointer-events:none;z-index:2147483647;background:'+(night?'#303039;color:#f2eaf0':'#fff;color:#182422');
      const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
      svg.setAttribute('width','24');svg.setAttribute('height','24');
      const path=document.createElementNS(svg.namespaceURI,'path');
      path.setAttribute('d','M4 12a8 8 0 1 1 2.4 5.7 M6 23v-6h6');
      path.setAttribute('fill','none');path.setAttribute('stroke','currentColor');
      path.setAttribute('stroke-width','2.6');
      svg.appendChild(path);badge.appendChild(svg);document.body.appendChild(badge);
    }
    const ratio=Math.min(1.3,Math.max(0,y/98));
    ready=ratio>=1;
    badge.setAttribute('aria-label',ready?'松开刷新':'下拉刷新');
    badge.style.opacity=String(Math.min(1,ratio*1.5));
    badge.style.transform='translateY('+(ratio*102-44)+'px) rotate('+(ratio*280)+'deg)';
  }
  function end(e){
    if(!start)return;
    if(!ready || e.touches.length || start.url!==location.href || scrollY>0)return reset();
    if(e.cancelable)e.preventDefault();
    start=null;busy=true;
    badge.setAttribute('aria-label','正在刷新');
    badge.firstChild.animate([{transform:'rotate(0deg)'},{transform:'rotate(360deg)'}],{duration:700,iterations:Infinity});
    timeout=setTimeout(reset,6000);
    location.reload();
  }
  const handlers={touchstart:begin,touchmove:move,touchend:end,touchcancel:reset,pagehide:reset};
  for(const name in handlers)addEventListener(name,handlers[name],{capture:true,passive:name!=='touchend'});
  window[key]=()=>{
    removeEventListener('touchstart',remember,true);
    delete window[hideKey];
    reset();
    for(const name in handlers)removeEventListener(name,handlers[name],true);
  };
})

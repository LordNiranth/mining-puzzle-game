p='game/index.html';s=open(p).read()
js="""<script>{const n={};const L=(...a)=>console.log('PROBE',JSON.stringify(a));
for(const t of ['pointerdown','pointermove','pointerup','pointercancel','touchstart','touchmove','touchend','touchcancel','scroll','blur','focus','resize'])addEventListener(t,e=>{n[t]=(n[t]||0)+1;if(n[t]>4&&t.endsWith('move')||n[t]>12)return;const o=e.touches?.[0]||e;setTimeout(()=>L(t,Math.round(o.clientX),Math.round(o.clientY),e.target?.outerHTML?.slice(0,40),e.cancelable,e.defaultPrevented,Math.round(scrollY),e.button,e.isPrimary,e.pointerType))},{capture:true,passive:true});
setTimeout(()=>L('page',innerWidth,innerHeight,devicePixelRatio,visualViewport.scale,navigator.userAgent.match(/Chrome[^ ]*/)[0],...[...document.querySelectorAll('#tray button')].map(b=>{const r=b.getBoundingClientRect();return [r.x|0,r.y|0,r.width|0,r.height|0,getComputedStyle(b).touchAction]})),5000)}</script>"""
s=s.replace('</body>',js+'</body>');assert js in s;open(p,'w').write(s)

// Checks the special blocks, then deals thousands of sets and confirms each one can be placed.
// "bad" must be 0. The win rates come from a simple automated player, so real players should do better.
const fs=require('fs'),path=require('path');
const html=fs.readFileSync(path.join(__dirname,'../game/index.html'),'utf8');
const rules=html.slice(html.indexOf('const SHAPES'),html.indexOf('/*END RULES*/'));
const test=String.raw`
const A=require('assert');
{const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[58]='line:coal';b[60]='rock:h3';b[2]='hook';b[26]='rock:h2';b[42]='dot:mine';b[49]='bump';b[33]='rock:h2';b[7]='bump';b[13]='hook';const q=resolve(b,8).b;
 A(!q[2]);A.equal(q[26],'rock:h1');A.equal(q[60],'rock:h2');A(!q[49]);A.equal(q[33],'rock:h1');A.equal(q[7],'bump');A.equal(q[13],'hook');console.log('coal: burns row and column, one hit each, sets off a mine: ok')}
{const row=(m,x=3)=>{const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[56+x]='line:'+m;b[56+x+1]='rock:h3';b[48+x]='rock:h3';b[47]='hook';return b};
 let q=resolve(row('mine'),8);A.equal(q.b[60],'rock:h1');A.equal(q.b[51],'rock:h2');A.equal(q.b[47],'hook');
 q=resolve(row('coal'),8);A.equal(q.b[60],'rock:h2');A.equal(q.b[51],'rock:h2');
 const b=row('mine');b[61]='line:mine';q=resolve(b,8);A(!q.b[60]);console.log('mine: 2 hits in row, 1 beside it, 3 between two mines: ok')}
{let b=Array(64).fill(0);for(let x=0;x<8;x++)b[56+x]='line';b[63]='line:sand';b[26]='rock:h2';b[2]='hook';b[42]='bump';b[3]='dot';const q=resolve(b,8);A.equal(q.b[26],'rock:h2');A.equal(q.b[18],'hook');A.equal(q.b[58],'bump');A.equal(q.b[59],'dot');console.log('rock stays, blocks land on it: ok')}
{let b=Array(64).fill(0);for(let x=0;x<8;x++)b[56+x]='line';b[58]='rock:h3';let r=resolve(b,8);A.equal(r.b[58],'rock:h2');A.equal(r.b.filter(Boolean).length,1);b[59]='line:coal';b[51]='rock:h1';r=resolve(b,8);A(!r.b[51]&&r.b[58]=='rock:h2')}
{const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[58]='rock:m2';b[0]='rock:m2';b[9]='rock:h2';b[20]='dot:mine';b[21]='line:sand';let q=resolve(b,8).b;A.equal(q[58],'rock:m12');A.equal(q[0],'rock:m2');
 let h=heal(q);A.equal(h.b[58],'rock:m11');h=heal(h.b);A.equal(h.b[58],'rock:m10');A(!h.healed.length);h=heal(h.b);A.equal(h.b[58],'rock:m2');A.equal(h.healed+'','58');h=heal(h.b);A.equal(h.b[58],'rock:m2');A(!h.healed.length);A.equal(h.b[9],'rock:h2');A.equal(h.b[20],'dot:mine');A.equal(h.b[21],'line:sand');
 const c=Array(64).fill(0);for(let i=0;i<8;i++)c[56+i]='line';c[58]='rock:m10';A(!resolve(c,8).b[58]);console.log('magmite: heals after 2 ignored sets, never above 2, leaves everything else alone: ok')}
{/*shiverite in a cleared row: beside it in the row 3 hits, touching it 2, further away none, ordinary blocks untouched*/
 const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[58]='rock:s1';b[59]='rock:h5';b[49]='rock:h4';b[50]='hook';b[41]='rock:h3';b[53]='rock:h2';
 let q=resolve(b,8);A(!q.b[58]);A.equal(q.b[59],'rock:h2');A.equal(q.b[49],'rock:h2');A.equal(q.b[50],'hook');A.equal(q.b[41],'rock:h3');A.equal(q.b[53],'rock:h2');A.equal(q.waves[0].shards+'','58');
 /*one shiverite sets off the next, and a rock between two takes both*/
 b[51]='rock:s1';b[49]=0;b[42]='rock:h5';b[52]='rock:h5';q=resolve(b,8);A(!q.b[51]);A.equal(q.b[42],'rock:h3');A.equal(q.b[52],'rock:h3');A(!q.b[59]);
 /*coal and mines set it off too; sand leaves it where it is; it never heals or changes by itself*/
 const c=Array(64).fill(0);for(let i=0;i<8;i++)c[56+i]='line';c[58]='line:coal';c[10]='rock:s1';c[1]='rock:h3';q=resolve(c,8);A(!q.b[10]);A.equal(q.b[1],'rock:h1');
 c[58]='line:mine';c[10]=0;c[49]='rock:s1';c[40]='rock:h3';q=resolve(c,8);A(!q.b[49]);A.equal(q.b[40],'rock:h1');
 c[58]='line:sand';c[49]=0;c[41]='rock:s1';q=resolve(c,8);A.equal(q.b[41],'rock:s1');A.equal(heal(q.b).b[41],'rock:s1');
 console.log('shiverite: 1 clear, 2 more hits to every rock touching it, chains, leaves blocks alone: ok')}
{/*driftite: sand makes blocks fall up and stop under rock, until the last driftite breaks*/
 const base=()=>{const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[63]='line:sand';b[8]='rock:d2';b[26]='rock:h2';b[50]='hook';b[41]='bump';b[33]='corner';b[18]='dot';return b};
 let q=resolve(base(),8);A.equal(q.b[26],'rock:h2');A.equal(q.b[34],'hook');A.equal(q.b[2],'dot');A.equal(q.b[1],'corner');A.equal(q.b[9],'bump');A.equal(q.b[8],'rock:d2');A.equal(q.waves[0].floats,0);
 A.deepEqual(q.waves[0].moves.find(m=>m[0]==34),[34,-2]);
 let b=base();b[8]=0;b[58]='rock:d2';q=resolve(b,8);A.equal(q.b[58],'rock:d1');A.equal(q.b[34],'hook');A.equal(q.waves[0].floats,1);
 b[58]='rock:d1';q=resolve(b,8);A(!q.b.some(drifty));A.equal(q.b[58],'hook');A.equal(q.b[57],'bump');A.equal(q.b[49],'corner');A.equal(q.waves[0].floats,1);
 A.equal(heal(['rock:d1']).b[0],'rock:d1');console.log('driftite: sand falls up while it is there, down once the last one breaks: ok')}
{/*creepstone: grows into a square beside it, 2 sets after the sprout shows or 4 with a block on it, swallowing a block but not rock*/
 const b=Array(64).fill(0);b[27]='rock:c1';b[26]='dot';b[19]='rock:h2';b[35]='hook:mine';
 b[19]='rock:h2';for(let i=0;i<80;i++)A([26,28,35].includes(sprout(b,8).k));A(!canGrow(b,8,19));A(!canGrow(b,8,29));
 let r=creep(b,8,{k:28,p:0});A(r.bud.p==2&&r.bud.k==28&&r.grew<0&&!r.b[28]);const kept=JSON.stringify(b);
 r=creep(r.b,8,r.bud);A.equal(r.grew,28);A.equal(r.b[28],'rock:c1');A(r.bud&&r.bud.p==0);A.equal(JSON.stringify(b),kept);b.forEach((v,k)=>v&&A.equal(r.b[k],v));
 /*a block slows it: 4 sets from the start, 2 more if it was halfway, and faster again once the block is gone*/
 const cov=b.slice();cov[28]='line';let u={k:28,p:0};for(const p of[1,2,3]){r=creep(cov,8,u);A(r.grew<0&&r.bud.k==28&&r.bud.p==p&&r.b[28]=='line');u=r.bud}r=creep(cov,8,u);A(r.grew==28&&r.b[28]=='rock:c2'&&r.bud);
 r=creep(cov,8,{k:28,p:2});A(r.grew<0&&r.bud.p==3);A.equal(creep(cov,8,r.bud).grew,28);A.equal(creep(b,8,{k:28,p:3}).grew,28);
 /*sprouts in older saves*/A.equal(creep(b,8,{k:28,ripe:true}).grew,28);A.equal(creep(b,8,{k:28,ripe:false}).bud.p,2);A.equal(creep(cov,8,{k:28,ripe:true}).bud.p,3);
 const full=Array(64).fill(0);for(let i=0;i<7;i++)full[56+i]='line';full[48]='rock:c1';A(canGrow(full,8,56));r=creep(full,8,{k:56,p:3});A.equal(r.b[56],'rock:c2');A.equal(resolve(r.b,8).waves.length,0);r.b[63]='line';let z=resolve(r.b,8);A.equal(z.b[56],'rock:c1');A(!z.b[57]);for(let i=57;i<64;i++)z.b[i]='line';A(!resolve(z.b,8).b[56]);A(canGrow((()=>{const c=Array(64).fill(0);c[27]='rock:c2';return c})(),8,28));
 const dead=b.slice();dead[27]=0;r=creep(dead,8,{k:28,p:3});A(r.grew<0&&!r.b[28]&&!r.bud);
 const edge=Array(64).fill(0);for(let i=0;i<7;i++)edge[56+i]='line';edge[62]='rock:c1';A(!canGrow(edge,8,63));A(canGrow(edge,8,54));
 const many=Array(64).fill(0);for(const k of[0,2,16,18,32,34])many[k]='rock:c1';A.equal(sprout(many,8),null);
 const q=resolve((()=>{const c=Array(64).fill(0);for(let i=0;i<8;i++)c[56+i]='line';c[58]='rock:c1';c[2]='line:crystal';return c})(),8);A(!q.b[58]);
 console.log('creepstone: grows after 2 sets, 4 under a block, swallows blocks but not rock, takes 2 clears then, stops when its stone breaks, never finishes a line: ok')}
{/*echolith: each hit repeats the last special from its own square; specials in the same clear go first*/
 const base=()=>{const b=Array(64).fill(0);for(let i=0;i<8;i++)b[56+i]='line';b[58]='rock:e2';b[10]='rock:h3';b[49]='rock:h2';b[20]='hook';b[21]='bump';b[34]='bump';return b};
 let q=resolve(base(),8,null);A.equal(q.b[58],'rock:e1');A.equal(q.b[10],'rock:h3');A.equal(q.last,null);A.equal(q.waves[0].echoes.length,0);
 q=resolve(base(),8,'coal');A.equal(q.b[58],'rock:e1');A.equal(q.b[10],'rock:h2');A(!q.b[34]);A.equal(q.b[49],'rock:h2');A.equal(q.waves[0].echoes+'','58');A.equal(q.last,'coal');
 q=resolve(base(),8,'mine');A.equal(q.b[49],'rock:h1');A.equal(q.b[10],'rock:h3');A.equal(q.b[58],'rock:e1');
 q=resolve(base(),8,'crystal:hook');A(!q.b[20]);A.equal(q.b[21],'bump');
 q=resolve(base(),8,'sand');A.equal(q.b[60],'hook');A.equal(q.b[61],'bump');A.equal(q.b[50],'bump');
 let b=base();b[62]='line:mine';b[54]='rock:h3';q=resolve(b,8,'coal');A.equal(q.last,'mine');A.equal(q.b[49],'rock:h1');A.equal(q.b[54],'rock:h2');A.equal(q.b[10],'rock:h3');
 b=base();b[34]='bump:crystal';q=resolve(b,8,'coal');A.equal(q.last,'crystal:bump');A(!q.b[21]);A.equal(q.b[20],'hook');/*an echo can set off a new special*/
 b=base();b[60]='rock:e1';b[12]='rock:h3';q=resolve(b,8,'coal');A(!q.b[60]);A.equal(q.b[12],'rock:h2');A.equal(q.b[10],'rock:h2');
 b=base();b[51]='rock:e2';q=resolve(b,8,'mine');A.equal(q.waves[0].echoes+'','58,51');A.equal(q.b[58],0);A.equal(q.b[51],'rock:e1');
 console.log('echolith: repeats coal, crystal, sand and mine, after specials in the same clear: ok')}
let healedAll=0;
let echoed=0,grown=0,ups=0,downs=0,shivs=0,lonely=0;let bad=0,deals=0,max=0;const out=[];
for(const d of(process.argv[2]?process.argv[2].split(',').map(Number):[1,5,10,11,15,16,20,21,25,26,28,30,31,33,35,36,38,40,41,43,45,46,48,50,51,53,55,56,58,60,61,62,63,64,65,70])){let win=0,turns=0,WT=0;const N=150;for(let g=0;g<N;g++){const n=8;const t0=turns;let b=floor(d,n),L=0,q=[],st=0,turn=g,bud=sprout(b,n),last=null;{const c=Array(6).fill(0);let m=0,s=0,D=0,C=0,E=0;b.forEach(v=>{if(v)magmite(v)?m++:shiver(v)?s++:drifty(v)?D++:creepy(v)?C++:echoing(v)?E++:c[+kind(v)[1]]++});const f=depthInfo(d);if(c+''!=f.list+''||m!=f.mag||s!=f.shiv||D!=f.drift||C!=f.creep||E!=f.echo)bad++;b.forEach((v,k)=>{if(shiver(v)&&d<36){shivs++;if(!near(k,n).some(j=>b[j]&&!shiver(b[j])))lonely++}})}
 out:for(;;){const e=q.splice(0,2);e.push(kindsAt(d)[turn++%kindsAt(d).length]);const t=performance.now(),D=deal(b,n,e,d,last);max=Math.max(max,performance.now()-t);deals++;turns++;let c=b,cl=last;
  for(const w of D.way){if(!fits(c,n,SHAPES[w.it.id],w.x,w.y))bad++;({b:c,last:cl}=play1(c,n,w.it,w.x,w.y,cl))}
  let H=D.hand.slice();while(H.length){let z=null;H.forEach((it,i)=>spots(b,n,SHAPES[it.id]).forEach(([x,y])=>{const r=play1(b,n,it,x,y,last);let v=r.waves.reduce((a,w)=>a+w.lines*2+4*(w.cracked.length+w.broke),0)-r.b.filter(Boolean).length;
    for(let k=0;k<64;k++)if(!r.b[k]){const X=k%8,Y=k>>3;let w=0;if(X==0||r.b[k-1])w++;if(X==7||r.b[k+1])w++;if(Y==0||r.b[k-8])w++;if(Y==7||r.b[k+8])w++;if(w>2)v-=w-1}
    if(!z||v>z.v)z={v,i,r}}));if(!z)break out;H.splice(z.i,1);b=z.r.b;last=z.r.last;echoed+=z.r.waves.reduce((a,w)=>a+w.echoes.length,0);const f=z.r.waves[0]?.lines||0;L+=z.r.waves.reduce((a,w)=>a+w.lines,0);if(d>=MINES&&z.r.waves.reduce((a,w)=>a+w.broke+w.cracked.length,0)>1)q.push('mine');if(f==2)q.push('coal');if(f>2)q.push('crystal');st=f?st+1:0;if(st==2){q.push('sand');st=0}else if(z.r.waves.some(w=>w.floats))q.push('sand');for(const w of z.r.waves)w.moves.forEach(m=>m[1]<0?ups++:downs++)
   if(!b.some(v=>v&&hue(v)=="rock")){win++;WT+=turns-t0;break out}}const hl=heal(b);b=hl.b;healedAll+=hl.healed.length;const g0=creep(b,n,bud);b=g0.b;bud=g0.bud;if(g0.grew>=0)grown++;if(resolve(b,n).waves.length)bad++}}
 out.push(\`depth \${d}: bot clears it \${Math.round(100*win/N)}% , \${(WT/(win||1)).toFixed(1)} sets per win, \${depthInfo(d).list.slice(1)}, magmite \${depthInfo(d).mag}, shiverite \${depthInfo(d).shiv}, driftite \${depthInfo(d).drift}, creepstone \${depthInfo(d).creep}, echolith \${depthInfo(d).echo}\`)}
console.log({deals,bad,maxMs:max|0,healedAll,shivs,lonely,ups,downs,grown,echoed});console.log(out.join('\n'))`.replace(/\\`/g,'`').replace(/\\\$/g,'$');
new Function('require',rules+test)(require);

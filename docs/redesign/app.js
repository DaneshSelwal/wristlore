/* Clickable preview. Sample readings only: nothing here talks to a watch. */
const LITE="../../wristlore-lite/app/src/main/assets/", MAIN="../../android/app/src/main/assets/";
const ANIM=["ClaudeSun","Nine","Fold","Hello","Nimbus","Codex","Gemini","Agy","Alpine","Lagoon","Cosmos","Pulse"];
const FACES=[...ANIM,"Arctic","ClaudeDay","ClaudeNight","EmberPixel","NeonGrid","Sunset"];
const TEMPLATES=["Nimbus","Codex","Gemini","Agy","Alpine","Lagoon","Cosmos"];
const TITLES={ClaudeSun:"Claude Sun 6",Nimbus:"Claude Sky",Agy:"agy",ClaudeDay:"Claude Day",ClaudeNight:"Claude Night"};
const title=n=>TITLES[n]||n;
const DETAIL={Nine:"A cat turns to see who’s there.",Fold:"A paper boat folds into a bird and takes flight.",Hello:"Claude peeks over the edge of the dial.",
 Nimbus:"Claude’s hilltop studio. Watch the clouds race ahead of the storm.",Codex:"A terminal robot tends a server garden under the circuit canopy.",
 Gemini:"A twin-finned stargazer works beneath a binary star.",Agy:"A floating courier codes between the sky islands.",Alpine:"A steam train passes beneath the mountain cableway.",
 Lagoon:"A whale and calf swim through the reef.",Cosmos:"A rocket launches and lands below the rings.",Pulse:"A seconds counter for testing. It has no clock.",ClaudeSun:"Claude types by day and sleeps at night."};
const WEATHER={Clear:"sun",Clouds:"cloud",Wind:"wind",Rain:"rain",Snow:"snow",Ice:"ice",Fog:"fog",Storm:"storm",Partly:"partly"};
const COLORS={Original:null,Peach:"#ffab83",Mint:"#8cffe4",Gold:"#ffda72",Pearl:"#fff6ed"};
const still=matchMedia("(prefers-reduced-motion: reduce)").matches;
const S={app:"lite",tab:"faces",page:null,pos:0,phase:0,get night(){const m=this.phase%2;return m<=1?m:2-m},set night(v){this.phase=v},turned:false,weather:"Clear",tint:"Original",state:"ready",sheet:null,pct:0,msg:"",
  photoNight:false,report:"empty",range:"7 days",span:"Day",small:false,big:false,toggles:{}};
const $=q=>document.querySelector(q), phone=$("#phone"), scroll=$("#scroll");
const face=()=>FACES[Math.round(S.pos)];
const world=()=>S.app==="lite"?face():S.state==="nokey"?"Fold":"ClaudeSun";
const W=()=>S.small?320:390;

document.body.insertAdjacentHTML("beforeend",`<svg width="0" height="0" style="position:absolute" aria-hidden="true">${Object.entries(COLORS).filter(c=>c[1]).map(([k,c])=>`<filter id="tint-${k}" color-interpolation-filters="sRGB"><feFlood flood-color="${c}"/><feComposite in2="SourceAlpha" operator="in"/></filter>`).join("")}</svg>`);
/* ---------- colour ---------- */
function paint(){
  const a=lightOf(FACES[Math.floor(S.pos)]||"Fold",S.night), b=lightOf(FACES[Math.ceil(S.pos)]||"Fold",S.night), f=S.pos%1;
  const c=S.app==="lite"?Object.fromEntries(PARTS.map(p=>[p,["ink","accent"].includes(p)?(f>.5?b:a)[p]:mix(a[p],b[p],f)])):lightOf(world(),S.night);
  const on=contrast(c.accent,[255,255,255])>4.5?[255,255,255]:mix(c.accent,[0,0,0],.86);
  const v={ground:c.ground,ink:c.ink,accent:c.accent,on,muted:mix(c.ground,c.ink,.72),raised:mix(c.ground,c.ink,.085),line:mix(c.ground,c.ink,.16),rim:S.night>.5?mix(c.near,c.ink,.34):mix(c.near,[20,22,28],.62)};
  for(const k in v) phone.style.setProperty("--"+k,css(v[k]));
}
/* ---------- the scene: sky, wheel, ridges, ground ---------- */
let geo={};
function drawScene(){
  const cv=$(".stage canvas"); if(!cv) return;
  const {w,h,horizon,cx,cy,R,kind}=geo, d=devicePixelRatio||1, g=cv.getContext("2d");
  if(cv.width!==w*d){cv.width=w*d;cv.height=h*d}
  g.setTransform(d,0,0,d,0,0);
  const list=S.app==="lite"?[[Math.floor(S.pos),1],[Math.ceil(S.pos),S.pos%1]]:[[world(),1]];
  for(const [n,alpha] of list){ if(!alpha) continue; g.globalAlpha=alpha; land(g,lightOf(typeof n==="number"?FACES[n]:n,S.night),typeof n==="number"?n:0); }
  g.globalAlpha=1;
  function land(g,c,index){
    const sky=g.createLinearGradient(0,0,0,horizon); sky.addColorStop(0,css(c.top)); sky.addColorStop(1,css(c.low));
    g.fillStyle=sky; g.fillRect(0,0,w,h);
    const base=g.globalAlpha, star=smooth(.45,1,S.night);
    if(star) for(let i=0;i<46;i++){ // stars, a few of them four-pointed like the ones on the faces
      const x=hash(i*3+1)*w,y=hash(i*3+2)*horizon*.9,r=.7+hash(i*3+3)*.9; g.fillStyle="#FFF3D6"; g.globalAlpha=base*star*(.35+.6*hash(i+90));
      if(i%6===0){g.fillRect(x-3.5,y-.6,7,1.2);g.fillRect(x-.6,y-3.5,1.2,7)} else {g.beginPath();g.arc(x,y,r,0,7);g.fill()}
    }
    g.globalAlpha=base;
    if(kind!=="strip"){
      const O=geo.orbit, ang=kind==="arc"?Math.PI+Math.PI*geo.progress:(-135+180*S.phase)*Math.PI/180;
      g.strokeStyle=css(c.ink); g.globalAlpha=base*.24; g.lineWidth=kind==="arc"?6:1.2; g.lineCap="round";
      g.beginPath(); kind==="arc"?g.arc(cx,cy,O,Math.PI,2*Math.PI):g.arc(cx,cy,O,0,7); g.stroke(); g.globalAlpha=base;
      if(kind==="arc"){g.strokeStyle=css(c.accent);g.beginPath();g.arc(cx,cy,O,Math.PI,ang);g.stroke();
        S.night>.5?moon(cx+O*Math.cos(ang),cy+O*Math.sin(ang)):sunDisc(cx+O*Math.cos(ang),cy+O*Math.sin(ang));}
      else {sunDisc(cx+O*Math.cos(ang),cy+O*Math.sin(ang));moon(cx-O*Math.cos(ang),cy-O*Math.sin(ang))}
    }
    function sunDisc(x,y){g.fillStyle="#FFA733";g.globalAlpha=base*.32;g.beginPath();g.arc(x,y,25,0,7);g.fill();g.globalAlpha=base;g.beginPath();g.arc(x,y,16,0,7);g.fill()}
    function moon(x,y){g.fillStyle="#E9E2F2";g.globalAlpha=base*.16;g.beginPath();g.arc(x,y,25,0,7);g.fill();g.globalAlpha=base;
      g.beginPath();g.arc(x,y,16,Math.PI*.22,Math.PI*1.28);g.arc(x+6,y-5,13.5,Math.PI*1.12,Math.PI*.38,true);g.fill()}
    const shift=(S.pos-index)*60;
    layer(c.far,horizon-6,kind==="strip"?44:66,c.form,c.seed,.5);
    layer(c.near,horizon+4,kind==="strip"?24:34,c.form,c.seed+.37,1);
    layer(c.ground,horizon+12,12,["peaks","roofs","clouds"].includes(c.form)?"hills":c.form,c.seed+.7,0);
    function layer(col,y0,amp,form,seed,par){g.fillStyle=css(col);g.beginPath();g.moveTo(0,h);
      for(let x=0;x<=w;x+=2) g.lineTo(x,y0-amp*ridge(form,seed,(x+shift*par)/400)); g.lineTo(w,h);g.fill()}
  }
}
/* ---------- stages ---------- */
function stage(kind,extra={}){
  const w=W(), H=S.small?640:844;
  if(kind==="strip"){geo={kind,w,h:176,horizon:150,cx:w/2,cy:0,R:0};return `<div class="stage" style="height:176px"><canvas></canvas>${extra.html||""}</div>`}
  if(kind==="arc"){const O=Math.min(150,w/2-40),cy=O+112;geo={kind,w,h:cy+44,horizon:cy+10,cx:w/2,cy,R:0,orbit:O,progress:extra.progress};
    return `<div class="stage" style="height:${geo.h}px"><canvas></canvas>${extra.html||""}</div>`}
  const R=Math.round(Math.min(w*.355,H*.172)), orbit=R+29, cy=88+orbit+20, horizon=cy+R*.52;
  geo={kind,w,h:cy+R+22,horizon,cx:w/2,cy,R,orbit};
  return `<div class="stage" style="height:${geo.h}px"><canvas></canvas>${extra.html||""}<div id="lenses"></div><button class="body-hit" id="body" role="switch" aria-label="Night" ></button></div>`;
}
function lensHtml(n,on){
  if(n==="Custom") return `<div class="blank">No picture in this file</div>`;
  if(S.app==="main"&&S.state==="nokey") return `<div class="blank" style="font:700 calc(56px*var(--s))/1 var(--display);color:#7E8790">--:--</div>`;
  const root=S.app==="lite"?LITE:MAIN;
  const png=`<img src="${root}faces/${n}.png" alt="${title(n)}">`;
  if(!on||S.app!=="lite"||still||!ANIM.includes(n)) return png;
  const wx=n==="Nimbus"&&S.weather!=="Clear"?"-"+S.weather:"";
  const nights=n==="Pulse"?"":`<img class="n" src="${LITE}previews/${n}-night${wx}.gif" alt="">`;
  const tint=TEMPLATES.includes(n)&&COLORS[S.tint]?["clock","clock-night"].map((f,i)=>`<img class="${i?"n":"d"}" style="filter:url(#tint-${S.tint})" src="${LITE}${f}.png" alt="">`).join(""):"";
  return png+`<img class="day" src="${LITE}previews/${n}${wx}.gif" alt="">`+nights+tint;
}
let lensKey="";
function placeLenses(){
  const box=$("#lenses"); if(!box) return;
  const {R,cx,cy,w,kind,orbit}=geo, list=kind==="gallery"?[-1,0,1].map(o=>Math.round(S.pos)+o).filter(i=>i>=0&&i<FACES.length):[0];
  const key=[kind,S.app,list,S.weather,S.tint,S.photoNight,S.state,R].join();
  if(key!==lensKey||!box.children.length){ lensKey=key;
    box.innerHTML=list.map(i=>{const n=kind==="gallery"?FACES[i]:"ClaudeSun";
      const inner=kind==="photo"?`<img src="${LITE}wallpapers/ClaudeDay.jpg" alt="Claude Day photo"><img class="n" src="${LITE}wallpapers/ClaudeNight.jpg" alt="">`:lensHtml(n,i===Math.round(S.pos)||kind!=="gallery");
      return `<div class="lens ${S.app==="main"&&S.state==="off"?"asleep":""}" data-i="${i}" style="--r:${R}px;width:${2*R}px;height:${2*R}px">${inner}<i></i></div>`}).join("");
  }
  for(const el of box.children){const o=kind==="gallery"?el.dataset.i-S.pos:0, k=1-.36*Math.min(1,Math.abs(o)), x=cx+o*(R*1.62+w*.055), y=cy+Math.abs(o)*14;
    el.style.transform=`translate(${x-R}px,${y-R}px) scale(${k})`; el.style.zIndex=Math.abs(o)<.5?2:1;}
  box.querySelectorAll("img.n").forEach(e=>e.style.opacity=S.night); box.querySelectorAll("img.d").forEach(e=>e.style.opacity=1-S.night);
  const a=-135*Math.PI/180, b=$("#body");
  if(b){b.style.left=cx+orbit*Math.cos(a)+"px";b.style.top=cy+orbit*Math.sin(a)+"px";b.setAttribute("aria-checked",S.night>.5)}
}
const ring=(pct,label)=>{const r=geo.R+3,c=2*Math.PI*r;return `<svg class="ring" role="progressbar" aria-label="${label}" aria-valuenow="${pct}" style="left:${geo.cx-r-6}px;top:${geo.cy-r-6}px" width="${2*r+12}" height="${2*r+12}"><circle cx="${r+6}" cy="${r+6}" r="${r}" fill="none" stroke="var(--accent)" stroke-width="7" stroke-linecap="round" stroke-dasharray="${c*pct/100} ${c}" transform="rotate(-90 ${r+6} ${r+6})"/></svg>`};
/* ---------- pieces ---------- */
const row=(i,b,s,go,right)=>`<button class="row" ${go?`data-go="${go}"`:""}><span class="disc">${icon(i,22)}</span><span><b>${b}</b>${s?`<small>${s}</small>`:""}</span>${right??(go?icon("next",20):"")}</button>`;
const toggle=(k,b,s,def=true)=>{const on=S.toggles[k]??def;return `<button class="row" role="switch" aria-checked="${on}" data-toggle="${k}:${def}"><span></span><span style="margin-left:-16px"><b>${b}</b><small>${s}</small></span><span class="switch ${on?"on":""}"></span></button>`};
const seg=(key,list)=>`<div class="seg">${list.map(x=>`<button data-set="${key}:${x}" aria-pressed="${S[key]===x}">${x}</button>`).join("")}</div>`;
const facts=l=>`<div class="facts">${l.map(([a,b])=>`<div><span>${a}</span><span class="dim">${b}</span></div>`).join("")}</div>`;
const note=t=>`<p class="note">${icon("alert",20)}<span>${t}</span></p>`;
const head=(t,back)=>stage("strip",{html:`<div class="top">${back?`<button class="count" style="margin-left:-14px" data-go="${back}" aria-label="Back">${icon("back")}</button>`:""}</div><h2 style="position:absolute;left:24px;right:20px;top:${back?88:74}px;font-size:calc(38px*var(--s))">${t}</h2>`});
const wave=(seed,n=26,color="var(--accent)",w=92,h=36)=>{let p="";for(let i=0;i<n;i++)p+=`${i?"L":"M"}${(i/(n-1)*w).toFixed(1)} ${(h*(.2+.6*(.5+.3*Math.sin(i*.7+seed)+.5*(hash(i+seed*9)-.5)))).toFixed(1)}`;return `<svg class="spark" style="width:${w}px;height:${h}px" viewBox="0 0 ${w} ${h}" aria-hidden="true"><path d="${p}" fill="none" stroke="${color}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/></svg>`};
/* ---------- Lite ---------- */
const lite={
  faces(){
    const n=face(), ready=S.state!=="nokey", busy=S.pct>0&&S.pct<100;
    return stage("gallery",{html:`<div class="top"><span class="word">Wristlore</span><button class="count" data-sheet="all">${Math.round(S.pos)+1} of ${FACES.length}${icon("grid",22)}</button></div>`})+(busy?`<div id="r"></div>`:"")+
    `<div class="ground stack"><div class="stack" style="gap:6px"><h2>${title(n)}</h2><p>${DETAIL[n]||"A still face. It looks the same day and night."}</p>${!S.turned&&ANIM.includes(n)&&n!=="Pulse"?`<p class="dim small">${S.night>.5?"Turn the moon to see it by day.":"Turn the sun to see it at night."}</p>`:""}</div>
    ${busy?`<p class="say" aria-live="polite"><b class="val">${S.pct}%</b>&ensp;Sending ${title(n)}. Keep the watch close.</p>`:S.msg?`<p class="say" role="status">${S.msg}</p>`:""}
    <button class="cta" ${busy?"disabled":""} ${ready?`data-sheet="install"`:`data-go="link"`}>${ready?"Install on watch":"Set up watch"}</button>
    ${n==="Nimbus"?`<div class="rail" role="group" aria-label="Preview weather">${Object.entries(WEATHER).map(([k,i])=>`<button class="pick" data-set="weather:${k}" aria-pressed="${S.weather===k}"><span>${icon(i,22)}</span>${k}</button>`).join("")}</div>`:""}
    ${TEMPLATES.includes(n)?`<div class="rail" role="group" aria-label="Clock colour">${Object.entries(COLORS).map(([k,c])=>`<button class="pick color" style="--c:${c||"linear-gradient(135deg,#FFAB83,#FFE27A 50%,#7BFFD6)"}" data-set="tint:${k}" aria-pressed="${S.tint===k}"><span></span>${k}</button>`).join("")}</div>`:""}
    ${TEMPLATES.includes(n)&&S.tint!=="Original"?`<button class="quiet wide">${icon("save",20)}Save a copy</button>`:""}
    ${DETAIL[n]?note("Experimental. It may restart the watch and erase today’s counters."):""}
    <p class="dim small">Live time, weekday, date, weather and steps. Needs one free slot on the watch.</p></div>`;
  },
  photos(){return stage("photo",{html:`<div class="top"><span class="word">Photos</span></div>`})+
    `<div class="ground stack"><h2>Claude ${S.night>.5?"Night":"Day"}</h2><p>A still photo for the Album dial in Nothing X. Your watch adds the clock. No Bluetooth or key needed.</p>
    <button class="cta" data-say="Saved to Pictures/Wristlore. In the real app, Nothing X opens now.">Save photo and open Nothing X</button>${S.msg?`<p class="say" role="status">${S.msg}</p>`:""}<div class="gap" style="height:8px"></div>
    <h3>Then, in Nothing X</h3>${["Choose your watch and open Dial gallery.","Open Album dial and add the photo from Pictures/Wristlore.","Move the clock near the top, then sync."].map((t,i)=>`<div class="row" style="min-height:48px"><span class="val" style="width:24px">${i+1}</span><span class="say">${t}</span></div>`).join("")}
    <p class="dim small">Nothing X may sync album photos to your account.</p></div>`},
  report(){return head("Health report")+`<div class="ground stack"><p>Reads what Nothing X saved in Health Connect. It stays on this phone until you share it.</p>${seg("range",["Today","Yesterday","7 days","30 days"])}
    ${{empty:`<button class="cta" data-set="report:loading">Read my records</button><button class="quiet wide" data-say="">${icon("shield",20)}Choose what it can read</button>`,
      loading:`<div style="display:grid;place-items:center;padding:34px 0;gap:14px"><svg width="72" height="72" viewBox="0 0 72 72" aria-hidden="true"><circle cx="36" cy="36" r="28" fill="none" stroke="var(--line)" stroke-width="2"/><g><circle cx="36" cy="8" r="7" fill="#FFA733"/>${still?"":`<animateTransform attributeName="transform" type="rotate" from="0 36 36" to="360 36 36" dur="1.6s" repeatCount="indefinite"/>`}</g></svg><p role="status">Reading Nothing X records</p></div>`,
      error:`${note("No Nothing X records for these dates. Sync in Nothing X, then check that it can write to Health Connect.")}<button class="cta" data-set="report:loading">Read again</button><button class="quiet wide">${icon("open",20)}Open Nothing X</button>`,
      ready:`<div class="gap" style="height:4px"></div><h3>18 to 24 December</h3><p class="dim small">Sample values</p>${[["Thu 24","6,204 steps, 4.25 km","Slept 7h 44m, resting 54 bpm"],["Wed 23","9,310 steps, 6.80 km","Slept 6h 58m, run 32 min"],["Tue 22","7,045 steps, 5.02 km","Slept 7h 12m, resting 55 bpm"]].map(([d,a,b])=>`<div class="row"><span class="val" style="width:84px;white-space:nowrap">${d}</span><span><b>${a}</b><small>${b}</small></span></div>`).join("")}
        <button class="cta">${icon("share",20)}Share text file</button><button class="quiet wide">${icon("save",20)}Save a copy</button>`}[S.report]}</div>`},
  link(){const ok=S.state!=="nokey";return head("Your watch")+`<div class="ground stack"><p>${ok?"The key for your Pro 2 is saved on this phone. Sync in Nothing X first, then pause it while you install a face.":"No key saved yet. To install faces, Lite needs the pairing key your watch already uses."}</p>
    ${S.msg?`<p class="say" role="status">${S.msg}</p>`:""}${ok?`<button class="cta" data-say="Watch verified. Connection released.">Check saved watch</button>`:`<button class="cta" data-sheet="pick">Set up watch</button>`}
    <div>${row("link","Check the Bluetooth link","Looks for the watch. Sends nothing.","",icon("next",20))}${row("alert",ok?"Pause Nothing X":"I have the current key","Opens its App info page","",icon("next",20))}${row("open","Open Nothing X","Turn syncing back on","",icon("next",20))}${ok?row("trash","Forget the key","The watch stays paired","",icon("next",20)):""}</div>
    ${note("Never unbind or reset the watch to use this app.")}</div>`},
};
/* ---------- Main app ---------- */
const GROUPS=[["On your wrist",[["cards","Widgets"],["globe","World clock"],["run","Workouts"],["sun","Display and units"]]],["From your phone",[["bell","Notifications","notifications"],["reply","Quick replies"],["phone","Calls"],["music","Music, find phone"],["camera","Camera remote"],["person","Contacts"]]],
 ["Health",[["heart","Monitoring"],["moon","Quiet and sleep"],["glass","Reminders"],["cycle","Cycle tracking"]]],["Plan",[["alarm","Alarms","alarms"],["todo","To-do"],["cloud","Weather"]]]];
const main={
  watch(){
    if(S.state==="nokey") return stage("single")+`<div class="ground stack"><h2>Connect your watch</h2><p>Your CMF Watch Pro 2 needs to be unbound first. It shows a QR code when it is.</p>${["In Bluetooth settings, forget “CMF Watch Pro 2” if it is listed.","Wake the watch and hold it next to the phone.","Tap Connect, then confirm on the watch."].map((t,i)=>`<div class="row" style="min-height:48px"><span class="val" style="width:24px">${i+1}</span><span class="say">${t}</span></div>`).join("")}<button class="cta">Connect watch</button></div>`;
    const off=S.state==="off";
    return stage("single",{html:`<div class="top"><span class="word">Everything X</span></div>`})+(off?"":`<div id="r"></div>`)+`<div class="ground stack"><div class="stack" style="gap:6px"><h2>CMF Watch Pro 2</h2><p>${off?"Not connected. Last seen today at 08:12, with 61% battery.":"Connected, 72% battery. Synced 4 minutes ago."}</p></div>
    ${off?`<button class="cta">Sync now</button>${note("Close Nothing X if it is open. The watch talks to one app at a time.")}`:""}
    <div style="display:flex;gap:8px;flex-wrap:wrap"><button class="quiet">${icon("find",20)}Find watch</button>${off?"":`<button class="quiet">${icon("sync",20)}Sync now</button>`}<button class="quiet">${icon("report",20)}Watch report</button></div>
    ${toggle("stay","Stay connected","For notifications, music and finding your phone")}
    ${GROUPS.map(([t,l])=>`<div><h3 style="margin:12px 0 4px">${t}</h3><div class="two">${l.map(([i,b,g])=>`<button class="row" data-go="${g||"notifications"}"><span class="disc">${icon(i,22)}</span><span><b style="font-size:calc(15px*var(--s));line-height:1.2">${b}</b></span></button>`).join("")}</div></div>`).join("")}</div>`},
  health(){const none=S.state==="nokey",st=none?0:6204;return stage("arc",{progress:none?0:st/8000,html:`<div class="top"><span class="word">Today</span><span class="small">Thu 24 December</span></div><div style="position:absolute;left:0;right:0;top:${S.small?150:176}px;text-align:center"><div class="huge" style="${S.small?"font-size:54px":""}">${st.toLocaleString("en")}</div><div class="say">of 8,000 steps</div></div>`})+
    `<div class="ground stack">${none?`<p>Your day appears here after the first sync.</p><button class="cta" data-go="watch">Connect watch</button>`:`<div class="two" style="margin-top:4px"><div><div class="val" style="font-size:calc(30px*var(--s))">312</div><span class="dim">of 500 kcal</span></div><div><div class="val" style="font-size:calc(30px*var(--s))">4.25 km</div><span class="dim">of 5 km</span></div></div>
    <div>${row("heart","62 bpm","Heart rate, resting 54","heart",wave(1))}${row("bed","7h 44m","Slept 23:10 to 07:04","heart",`<svg class="spark" viewBox="0 0 92 36" aria-hidden="true">${[[0,1],[8,2],[22,3],[34,2],[42,1],[52,2],[66,3],[76,1],[84,0]].map(([x,l],i,a)=>`<rect x="${x}" y="${l*9.5}" width="${((a[i+1]||[92])[0]-x-1)}" height="7" rx="3" fill="var(--accent)" opacity="${.4+l*.2}"/>`).join("")}</svg>`)}${row("drop","97%","Blood oxygen at 06:40","heart",wave(4))}${row("stress","31, normal","Stress at 09:20","heart",wave(7))}</div>
    <h3>Last workout</h3>${row("run","Run, 5.02 km","Tue 22 Dec, 28m 14s, 151 bpm","heart")}
    <h3>Steps this week</h3><svg viewBox="0 0 340 130" width="100%" role="img" aria-label="Steps this week, sample values">${[7.1,5.2,8.4,9.3,7.0,9.31,6.2].map((v,i)=>`<rect x="${i*49+9}" y="${100-v*9.6}" width="24" height="${v*9.6}" rx="12" fill="var(--accent)" opacity="${i===6?1:.45}"/><text x="${i*49+21}" y="122" text-anchor="middle" fill="var(--muted)" font-size="14">${"FSSMTWT"[i]}</text>`).join("")}<path d="M0 23H340" stroke="var(--muted)" stroke-dasharray="1 6" stroke-width="2" stroke-linecap="round"/></svg>`}
    <p class="dim small">A wellness tool, not a medical device.</p></div>`},
  heart(){return head("Heart rate","health")+`<div class="ground stack">${seg("span",["Day","Week","Month","Year"])}<div style="display:flex;justify-content:space-between;align-items:center"><button class="count" aria-label="Earlier">${icon("back",22)}</button><span>Today</span><button class="count" aria-label="Later" style="opacity:.35">${icon("next",22)}</button></div>
    <div><span class="huge">68</span> <span class="say">bpm on average</span></div>${wave(2,60,"var(--accent)",W()-48,150)}<div class="small dim" style="display:flex;justify-content:space-between"><span>00:00</span><span>12:00</span><span>24:00</span></div>
    ${facts([["Resting","54 bpm"],["Highest","148 bpm"],["Lowest","49 bpm"]])}<h3 style="margin-top:10px">Time in each zone</h3><div class="bar"><i style="flex:4;background:var(--accent)"></i><i style="flex:11;background:var(--accent);opacity:.7"></i><i style="flex:63;background:var(--accent);opacity:.45"></i><i style="flex:22;background:var(--accent);opacity:.22"></i></div>
    <div class="legend">${[["High","140 and up","4%",1],["Elevated","100 to 139","11%",.7],["Normal","60 to 99","63%",.45],["Low","under 60","22%",.22]].map(([a,b,c,o])=>`<i style="background:var(--accent);opacity:${o}"></i><span>${a}</span><span class="dim">${b}</span><b>${c}</b>`).join("")}</div></div>`},
  faces(){return head("Watch faces")+`<div class="ground stack"><h3>On your watch</h3><div class="grid">${["ClaudeSun","Sunset","Arctic"].map((n,i)=>`<button aria-pressed="${!i}"><img src="${MAIN}faces/${n}.png" alt="">${title(n)}</button>`).join("")}</div>
    ${row("photo","Wallpaper","Turn a photo into a face","watch")}${row("up","Change the order","Swipe order on the watch","watch")}
    <h3>Ready to install</h3><div class="grid">${["ClaudeDay","ClaudeNight","EmberPixel","NeonGrid"].map(n=>`<button><img src="${MAIN}faces/${n}.png" alt="">${title(n)}</button>`).join("")}<button><span class="hole">${icon("plus",30)}</span>From a file</button></div></div>`},
  you(){return head("You")+`<div class="ground stack"><div>${row("person","Body details","Height, weight and age, for calories","notifications")}${row("spark","Claude","Let Claude read your daily totals","notifications")}${row("sun","Appearance","Day, night or follow the phone","notifications")}${row("shield","Permissions","Everything is allowed","notifications")}${row("info","About this watch","Firmware, key and log","notifications")}</div></div>`},
  notifications(){return head("Notifications","watch")+`<div class="ground stack"><div>${toggle("fwd","Send to the watch","Messages, calls, email and other apps")}${toggle("scr","Only when the screen is off","Skip alerts while you use the phone",false)}${toggle("call","Call alerts","The watch rings for incoming calls")}</div>
    <h3>Notification access</h3><p>Allowed. Alerts are sent while the watch is connected.</p><button class="quiet">${icon("open",20)}Open notification access</button><h3 style="margin-top:12px">Apps</h3><p>3 apps are muted.</p><button class="quiet">Choose apps</button><h3 style="margin-top:12px">Try it</h3><p>Sends one sample alert to the watch.</p><button class="quiet">${icon("bell",20)}Send a test</button></div>`},
  alarms(){return head("Alarms","watch")+`<div class="ground stack">${[["06:30","Weekdays",true,31],["08:15","Weekends",false,96]].map(([t,d,on,r],k)=>`<div><button class="row" role="switch" aria-checked="${S.toggles["a"+k]??on}" data-toggle="a${k}:${on}"><span></span><span style="margin-left:-16px"><b class="huge" style="font-size:calc(52px*var(--s));${(S.toggles["a"+k]??on)?"":"opacity:.5"}">${t}</b><small>${d}</small></span><span class="switch ${(S.toggles["a"+k]??on)?"on":""}"></span></button><div style="display:flex;gap:4px">${[..."MTWTFSS"].map((l,i)=>`<span class="disc ${r>>i&1?"on":""}" style="flex:1;max-width:42px;height:42px;font-size:14px">${l}</span>`).join("")}</div></div>`).join("")}<button class="cta" style="margin-top:10px">${icon("plus",20)}Add alarm</button></div>`},
};
/* ---------- sheets ---------- */
const sheets={
  all:()=>`<h3 style="margin-bottom:16px">All faces</h3><div class="grid">${FACES.map((n,i)=>`<button data-face="${i}" aria-pressed="${i===Math.round(S.pos)}"><img src="${LITE}faces/${n}.png" alt="">${title(n)}</button>`).join("")}<button data-close><span class="hole">${icon("plus",30)}</span>Import a .bin file</button></div>`,
  install:()=>`<div class="stack"><h2 style="font-size:calc(34px*var(--s))">Install ${title(face())}?</h2>${DETAIL[face()]?note("Experimental. May restart the watch and erase today’s counters. Sun 6 ran about 22 hours before a restart on 11 Dec 2026. The cause is unknown."):""}<p>Keep the watch nearby. If Nothing X is connected, the upload will stop. No faces will be removed.</p><button class="cta" data-install>Install</button><button class="quiet wide" data-close>Not now</button></div>`,
  pick:()=>`<div class="stack"><h3>Which watch?</h3>${row("watch","CMF Watch Pro 2","Ends in 00:00","",icon("next",20)).replace("<button",`<button data-sheet="key"`)}<p class="dim small">Sample entry. Don’t see yours? Wake its screen and hold it close.</p></div>`,
  key:()=>`<div class="stack"><h3>Enter the pairing key</h3><p>32 characters, 0 to 9 and a to f. It is encrypted on this phone and left out of backups.</p><input class="field" type="password" disabled placeholder="Turned off in this preview" aria-label="Pairing key"><button class="cta" data-link>Verify</button><button class="quiet wide" data-close>Not now</button></div>`,
};
/* ---------- render ---------- */
const NAV={lite:[["faces","Faces","faces"],["photos","Photos","photo"],["report","Report","report"],["link","Watch","watch"]],main:[["watch","Watch","watch"],["health","Health","heart"],["faces","Faces","faces"],["you","You","person"]]};
function render(keep){
  const y=scroll.scrollTop; lensKey="";
  scroll.innerHTML=(S.app==="lite"?lite:main)[S.page||S.tab]();
  if($("#r")&&geo.R) $("#r").outerHTML="", $(".stage").insertAdjacentHTML("beforeend",S.app==="lite"?ring(S.pct,"Installing"):ring(72,"Battery"));
  $("#nav").innerHTML=NAV[S.app].map(([k,l,i])=>`<button data-tab="${k}" ${S.tab===k?`aria-current="page"`:""}><span>${icon(i)}</span>${l}</button>`).join("");
  $("#sheet").classList.toggle("on",!!S.sheet); $("#scrim").classList.toggle("on",!!S.sheet); if(S.sheet) $("#sheet>div").innerHTML=sheets[S.sheet]();
  phone.classList.toggle("small",S.small); phone.classList.toggle("big",S.big);
  document.querySelectorAll("#desk [data-opt]").forEach(b=>{const [k,v]=b.dataset.opt.split(":");b.setAttribute("aria-pressed",String(k==="night"?Math.round(S.night):S[k])===v)});
  scroll.scrollTop=keep?y:0; frame(); bindStage();
}
function frame(){paint();drawScene();placeLenses()}
let anim;
function to(prop,target,ms,done){cancelAnimationFrame(anim);const from=S[prop],t0=performance.now();if(still||!ms||document.hidden){S[prop]=target;frame();done&&done();return}
  (function step(t){const k=Math.min(1,Math.max(0,(t-t0)/ms)),e=1-(1-k)**3;S[prop]=from+(target-from)*e;frame();k<1?anim=requestAnimationFrame(step):done&&done()})(t0)}
const settle=()=>render(true);
const turnTo=night=>{const now=Math.round(S.phase);S.turned=true;to("phase",(now%2===1)===night?now:now+1,700,settle)};
function go(i){S.tint="Original";S.weather="Clear";S.msg="";to("pos",Math.max(0,Math.min(FACES.length-1,i)),420,settle)}
function bindStage(){
  const st=$(".stage"), body=$("#body");
  if(body){let drag=null;
    body.onpointerdown=e=>{e.stopPropagation();body.setPointerCapture(e.pointerId);drag={x:e.clientX,y:e.clientY,moved:false,start:Math.round(S.phase),turned:0}};
    body.onpointermove=e=>{if(!drag)return;if(Math.hypot(e.clientX-drag.x,e.clientY-drag.y)>6)drag.moved=true;if(!drag.moved)return;
      const b=st.getBoundingClientRect();const a=(Math.atan2(e.clientY-b.top-geo.cy,e.clientX-b.left-geo.cx)*180/Math.PI+135+720)%360;drag.turned=a>270?0:Math.min(1,a/180);S.phase=drag.start+drag.turned;frame()};
    body.onpointerup=()=>{if(!drag)return;const go=!drag.moved||drag.turned>.25,t=drag.start+(go?1:0);drag=null;S.turned=true;to("phase",t,700,settle)};
    body.onkeydown=e=>{if(e.key==="Enter"||e.key===" "){e.preventDefault();turnTo(S.night<=.5);$("#body").focus()}};
  }
  if(geo.kind==="gallery"){let d=null;st.onpointerdown=e=>{d={x:e.clientX,p:S.pos}};st.onpointermove=e=>{if(!d||Math.abs(e.clientX-d.x)<5)return;S.pos=Math.max(0,Math.min(FACES.length-1,d.p-(e.clientX-d.x)/(geo.R*1.62+geo.w*.055)));frame()};
    st.onpointerup=st.onpointerleave=e=>{if(!d)return;const dx=e.clientX-d.x,p=Math.round(d.p);d=null;if(Math.abs(dx)>40)go(p-Math.sign(dx)*Math.max(1,Math.round(Math.abs(dx)/geo.w)));else if(S.pos!==p)go(p);else if(e.type==="pointerup"&&!e.target.closest("button")){const x=e.clientX-st.getBoundingClientRect().left;if(x<geo.cx-geo.R)go(p-1);if(x>geo.cx+geo.R)go(p+1)}}}
}
addEventListener("keydown",e=>{if(e.target.closest("input"))return;if(S.app==="lite"&&S.tab==="faces"&&!S.sheet){if(e.key==="ArrowRight")go(Math.round(S.pos)+1);if(e.key==="ArrowLeft")go(Math.round(S.pos)-1)}if(e.key==="Escape"&&S.sheet){S.sheet=null;render(true)}});
document.addEventListener("click",e=>{
  if(e.target.id==="scrim"){S.sheet=null;return render(true)}
  const b=e.target.closest("button");if(!b)return;const d=b.dataset;
  if(d.opt){const [k,v]=d.opt.split(":");if(k==="night"){return turnTo(v==="1")}S[k]=v==="true"?true:v==="false"?false:v;if(k==="app"){S.tab=v==="lite"?"faces":"watch";S.page=null;S.state="ready"}S.msg="";S.pct=0;S.sheet=null;return render(k!=="app")}
  if(d.tab){S.tab=d.tab;S.page=null;S.msg="";return render()}
  if(d.go){NAV[S.app].some(x=>x[0]===d.go)?(S.tab=d.go,S.page=null):S.page=d.go;S.msg="";return render()}
  if(d.set){const [k,v]=d.set.split(":");S[k]=v;render(true);if(k==="report"&&v==="loading")setTimeout(()=>{if(S.report==="loading"){S.report="ready";render(true)}},1700);return}
  if(d.toggle){const [k,v]=d.toggle.split(":");S.toggles[k]=!(S.toggles[k]??v==="true");return render(true)}
  if(d.sheet){S.sheet=d.sheet;return render(true)}
  if(d.face){S.sheet=null;render(true);return go(+d.face)}
  if(d.say!==undefined){S.msg=d.say;return render(true)}
  if("close" in d){S.sheet=null;return render(true)}
  if("link" in d){S.sheet=null;S.state="ready";S.msg="Watch verified. Connection released.";return render(true)}
  if("install" in d){S.sheet=null;S.msg="";S.pct=1;render();const t=setInterval(()=>{if(!S.pct)return clearInterval(t);S.pct+=3;if(S.pct>=100){clearInterval(t);S.pct=0;S.msg="Watch confirmed installation."}if(S.tab==="faces"&&S.app==="lite")render(true)},110)}
});
/* open on a screen: index.html#main,health,night,small */
for(const h of location.hash.slice(1).split(",").filter(Boolean)){if(h==="lite"||h==="main"){S.app=h;S.tab=h==="lite"?"faces":"watch"}else if(h==="night")S.night=1;else if(h==="small")S.small=true;else if(h==="big")S.big=true;else if(["nokey","off"].includes(h))S.state=h;else if(["loading","error","empty"].includes(h)||h==="read")S.report=h==="read"?"ready":h;else if(FACES.includes(h))S.pos=FACES.indexOf(h);else if(sheets[h]&&h!=="key")S.sheet=h;else if(NAV[S.app].some(x=>x[0]===h))S.tab=h;else if(main[h])S.page=h}
render();

// One world per watch face. Same values as design/src/Worlds.kt.
// form, seed, then day and night: top, low, far, near, ground, ink, accent
const sun = ["hills", .12,
  ["FFB98A","FFE6CC","F2B48F","DF8E69","FFF6EE","40211A","A93E19"],
  ["0A0E24","2A2450","221F45","191836","10112A","FFEFDD","FFA27A"]];
const WORLDS = {
  ClaudeSun: sun, ClaudeDay: sun, ClaudeNight: sun,
  Nine: ["roofs", .31,
    ["F3CE9C","FBE9CF","E3B67F","C99560","FFF8EE","1F2622","A8380F"],
    ["0D0D0C","2B2823","24211D","1B1916","121110","F3E6C8","FF8A5C"]],
  Fold: ["sea", .2,
    ["8DBBD8","DDEBF2","8FB3CC","5E8CAD","F3F8FA","10304B","A93A1D"],
    ["05101A","143A5C","0F304D","0C2740","081B2D","FFF3DC","FF9470"]],
  Hello: ["flat", .5,
    ["E2D6B4","F6F2E4","DDAE90","C97F5F","FBF9F1","33231F","A63E1C"],
    ["0C0B0B","2A2422","3A2620","241B18","141211","EFE3DC","F08B66"]],
  Nimbus: ["hills", .62,
    ["C9A2BE","F6C7B0","B4809A","7E5A7C","FCF3F3","35203A","98355A"],
    ["11132F","4A2F50","45305A","332449","1B1530","FFF0DE","FFAF8F"]],
  Codex: ["roofs", .77,
    ["8FD6C2","D8F3E8","6DB8A4","3B8C7C","F0FAF6","0C3531","0B6655"],
    ["04211F","0D5048","0B3F3A","08302D","05201F","E9FFF6","7BFFD6"]],
  Gemini: ["peaks", .4,
    ["C9A8EC","F6D3EA","B588D6","8A5FB5","FAF4FD","2E1747","852A99"],
    ["1A0F3A","5B2F7C","4A2A6E","36205A","1D1238","FBEFFF","F5B6FF"]],
  Agy: ["clouds", .15,
    ["6FB2E0","CFE9F2","63C7A6","3E7FA6","F1F8FB","0E2C4D","1D5FA8"],
    ["08234C","1E6F90","1C5478","163B63","0B2344","FFF6DC","FFE27A"]],
  Alpine: ["peaks", .08,
    ["FFC07C","FFE2BE","E29A7A","A85A5C","FFF6EF","44202C","A03339"],
    ["101A3E","3A2C52","2F2A52","26203F","1B1530","FFF1DB","FFE08F"]],
  Lagoon: ["hills", .35,
    ["6FC6D6","CDEFF0","5AAEB8","2F7F92","EFFAFA","07333F","0B6477"],
    ["041A33","0B4E68","0A4460","083450","06223A","E9FFFB","A5FFE9"]],
  Cosmos: ["hills", .88,
    ["B9A3E6","FFD3B8","9F86D2","6C55A8","F8F4FE","27174A","5E3BB0"],
    ["170E36","4A2A7E","3B2469","2C1B52","190F35","FFF3DC","FFD98A"]],
  Arctic: ["peaks", .66,
    ["A9D3EE","E3F2FA","8DBCDD","5589B0","F4FAFD","0B2A42","0D6193"],
    ["030A14","123258","0E2745","0A1D35","061324","EAF6FF","6FD3FF"]],
  EmberPixel: ["roofs", .05,
    ["FFB48A","FFE0CC","E9895A","B9542A","FFF5F0","3A1508","AE380A"],
    ["000000","2B0F04","3A1506","220C03","0B0502","FFF1EA","FF7A40"]],
  NeonGrid: ["roofs", .5,
    ["CBEB8F","EDF9D2","A9CF62","6E9A2C","F8FCEE","1F2E08","44690B"],
    ["020401","14240A","122008","0C1605","060B03","F4FFE6","B6FF3C"]],
  Sunset: ["peaks", .52,
    ["FFBE73","F9C5C9","D98BA6","8E4F7E","FFF5F2","3B1636","A4325E"],
    ["05030D","5A1A4A","2C1238","1B0C27","0F0819","FFF1DE","FFB340"]],
  Pulse: ["flat", .5,
    ["C8CED4","EEF1F3","B0B8C0","7B858F","F7F8F9","1C2126","3E4C59"],
    ["000000","14181C","1C2126","12161A","080A0C","F2F5F7","DDE3E8"]],
};
WORLDS.Custom = WORLDS.Pulse;
const PARTS = ["top","low","far","near","ground","ink","accent"];
const rgb = h => [0,2,4].map(i => parseInt(h.slice(i,i+2),16));
const css = c => `rgb(${c.map(Math.round).join()})`;
const mix = (a,b,t) => a.map((v,i) => v+(b[i]-v)*t);
const smooth = (a,b,t) => { t=Math.min(1,Math.max(0,(t-a)/(b-a))); return t*t*(3-2*t); };
const lum = c => { const f=c.map(v=>{v/=255;return v<=.03928?v/12.92:((v+.055)/1.055)**2.4}); return .2126*f[0]+.7152*f[1]+.0722*f[2]; };
const contrast = (a,b) => { const [x,y]=[lum(a),lum(b)].sort((p,q)=>q-p); return (x+.05)/(y+.05); };
/** Colours of a world while night t (0 day, 1 night) falls. */
function lightOf(name, t) {
  const [form,seed,d,n] = WORLDS[name] || WORLDS.Fold, g = smooth(.25,.5,t), out = {form,seed};
  PARTS.forEach((p,i) => out[p] = mix(rgb(d[i]), rgb(n[i]), i<4 ? t : i===4 ? g : g>.5?1:0));
  return out;
}
const hash = n => { const v=Math.sin(n*127.1+311.7)*43758.5453; return v-Math.floor(v); };
const tri = v => 1-Math.abs(((v%1)+1)%1*2-1);
/** Height 0..1 of a ridge at u (one unit = 400 dp). */
function ridge(form, s, u) {
  const T = Math.PI*2;
  if (form==="hills") return .5+.32*Math.sin(T*(u*.9+s))+.18*Math.sin(T*(u*2.1+s*1.7));
  if (form==="peaks") return Math.max(tri(u*1.6+s), .72*tri(u*2.9+s*2.3));
  if (form==="sea") return .45+.09*Math.sin(T*(u*9+s));
  if (form==="roofs") return .2+.8*hash(Math.floor(u*9+s*9));
  if (form==="clouds") { const c=u*4.5+s*5, k=Math.floor(c), f=2*(c-k)-1; return .25+(.35+.4*hash(k))*Math.sqrt(1-f*f); }
  return .45;
}

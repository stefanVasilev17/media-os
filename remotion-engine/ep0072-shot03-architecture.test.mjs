import {test} from 'node:test';
import assert from 'node:assert/strict';
import {BOXES,ROUTES,architectureMarkup,routePoint} from './src/episodes/ep0072/shot03Architecture.ts';
import {IDS,LEAD,requireTimeline} from './src/episodes/ep0072/shot03Timing.ts';
// Exact verified production clock, synthetic visual input only.
const t=requireTimeline(Object.fromEntries(IDS.map((x,i)=>[x,[165,304,623,787][i]])),846);
const contains=(box,p)=>p[0]>box.x&&p[0]<box.x+box.w&&p[1]>box.y&&p[1]<box.y+box.h;
test('V2 has two primary nodes, three certificate nodes and nonoverlapping safe bounds',()=>{const a=Object.values(BOXES);assert.equal(a.length,5);for(let i=0;i<a.length;i++){const r=a[i];assert.ok(r.x>=70&&r.y>=200&&r.x+r.w<=1850&&r.y+r.h<=950);for(const q of a.slice(i+1))assert.ok(r.x+r.w<=q.x||q.x+q.w<=r.x||r.y+r.h<=q.y||q.y+q.h<=r.y);}});
test('single directed rail per relationship, on-rail packets and no node-interior crossings',()=>{assert.equal(Object.keys(ROUTES).length,3);for(const route of Object.values(ROUTES)){assert.deepEqual(routePoint(route,0),route[0]);assert.deepEqual(routePoint(route,1),route.at(-1));for(let i=0;i<=100;i++){const p=routePoint(route,i/100);assert.ok(Object.values(BOXES).every(b=>!contains(b,p)));}}});
test('V2 uses the original cue clock and replaces the boundary lesson instead of stacking it',()=>{for(let f=0;f<t.duration;f++){const m=architectureMarkup(f,t);assert.equal(m.includes('How the terminal trusts a chip'),f>=LEAD);assert.equal(m.includes('EMV card'),f>=LEAD);assert.equal(m.includes('Payment terminal'),f>=LEAD);assert.equal(m.includes('Local chip check'),f>=165);assert.equal(m.includes('Payment approval is separate'),f>=623);assert.equal(m.includes('Authentic chip ≠ approved payment'),f>=304&&f<623);assert.equal(m.includes('A chain of signed certificates'),f>=623);assert.equal(m.includes('CA public key'),f>=623);assert.equal(m.includes('Issuer certificate'),f>=641);assert.equal(m.includes('Chip certificate'),f>=659);assert.equal(m.includes('RSA can verify certificate signatures'),f>=787);assert.ok(!m.includes('APPROVED PAYMENT')&&!m.includes('Signed response')&&!m.includes('Secure processor')&&!m.includes('Crypto engine'));assert.equal(m,architectureMarkup(f,t));}});
test('readability budget: fixed large text, no full-diagram fade or multiple simultaneous packet paths',()=>{for(let f=0;f<t.duration;f++){const m=architectureMarkup(f,t),labels=[...m.matchAll(/<text[^>]+>([^<]+)<\/text>/g)];assert.ok(labels.length<=11,'label budget at '+f);for(const x of m.matchAll(/font-size="(\d+)"/g))assert.ok(Number(x[1])>=33);const words=labels.flatMap(x=>x[1].split(/\s+/));assert.ok(words.length<=48,'word budget at '+f);assert.ok((m.match(/<circle /g)||[]).length<=4,'packet budget at '+f);}});
test('each stable phase is static after its finite cue animation',()=>{assert.equal(architectureMarkup(240,t),architectureMarkup(280,t));assert.equal(architectureMarkup(360,t),architectureMarkup(600,t));assert.equal(architectureMarkup(710,t),architectureMarkup(770,t));assert.equal(architectureMarkup(820,t),architectureMarkup(845,t));});

test('V5 uses restrained system panels, neutral arrows, semantic icons and the original typeface',()=>{
 const m=architectureMarkup(845,t);
 assert.ok(m.includes('font-family="Manrope Variable"'));
 assert.equal((m.match(/data-material="s03v5-system-node"/g)||[]).length,3);
 assert.equal((m.match(/data-terminal="s03v5-system-panel"/g)||[]).length,1);
 assert.equal((m.match(/data-flow="s03v5-system-arrow"/g)||[]).length,3);
 assert.equal((m.match(/data-material="s03v5-amber-notice"/g)||[]).length,2);
 for(const icon of ['key','certificate','chip'])assert.ok(m.includes('data-icon="'+icon+'"'));
 for(const color of ['#0C1B26','#203747','#8296A3','#DCE7EE','#20E6E7','#FFD078'])assert.ok(m.includes(color));
 assert.ok(!/filter=|<filter|<pattern|linearGradient|radialGradient|s03v4-|at-glass-|Arial/.test(m));
 for(const route of Object.values(ROUTES)){const [x,y]=route[0],[end,ey]=route.at(-1);assert.equal(y,ey);assert.ok(m.includes(`M${x+5} ${y}H${end-24}`));assert.ok(m.includes(`M${end-24} ${ey-11}L${end-5} ${ey}L${end-24} ${ey+11}Z`));}
});
test('V5 cue motion is a single finite highlight on the existing straight shaft',()=>{
 for(let f=0;f<t.duration;f++){const m=architectureMarkup(f,t);const highlights=[...m.matchAll(/data-flow-packet="s03v5-on-shaft" d="M([\d.]+) ([\d.]+)H([\d.]+)"/g)];assert.equal(highlights.length,(m.match(/data-flow-packet=/g)||[]).length);assert.ok(highlights.length<=2);for(const h of highlights){const [,xs,ys,xe]=h.map(Number);assert.ok(Object.values(ROUTES).some(r=>r[0][1]===ys&&xs>=r[0][0]+5&&xe<=r.at(-1)[0]-24&&xe>=xs&&xe-xs<=38.000001));}}
});

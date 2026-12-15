import {test} from 'node:test';
import assert from 'node:assert/strict';
import {BOXES,ROUTES,architectureMarkup,routePoint} from './src/episodes/ep0072/shot03Architecture.ts';
import {IDS,requireTimeline} from './src/episodes/ep0072/shot03Timing.ts';
const t=requireTimeline(Object.fromEntries(IDS.map((x,i)=>[x,55+i*120])),655);
const contains=(box,p)=>p[0]>box.x&&p[0]<box.x+box.w&&p[1]>box.y&&p[1]<box.y+box.h;
test('all architecture lanes fit and do not overlap',()=>{const a=Object.values(BOXES);for(let i=0;i<a.length;i++){const r=a[i];assert.ok(r.x>=70&&r.y>=200&&r.x+r.w<=1850&&r.y+r.h<=950);for(const q of a.slice(i+1))assert.ok(r.x+r.w<=q.x||q.x+q.w<=r.x||r.y+r.h<=q.y||q.y+q.h<=r.y);}});
test('all packet points stay on visible corridor and outside node interiors',()=>{for(const route of Object.values(ROUTES)){assert.deepEqual(routePoint(route,0),route[0]);assert.deepEqual(routePoint(route,1),route.at(-1));for(let i=0;i<=100;i++){const p=routePoint(route,i/100);assert.ok(Object.values(BOXES).every(b=>!contains(b,p)));}}});
test('educational labels only appear on the exact original cue',()=>{for(let f=0;f<t.duration;f++){const m=architectureMarkup(f,t);for(const [i,label] of ['Local chip authentication','Separate decisions','Certificate trust chain','RSA · possible trust mechanism'].entries())assert.equal(m.includes(label),f>=t.cueFrames[IDS[i]]);assert.ok(!m.includes('APPROVED PAYMENT')&&!m.includes('Signed response'));assert.equal(m,architectureMarkup(f,t));}});

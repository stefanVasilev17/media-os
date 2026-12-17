import {test} from 'node:test';
import assert from 'node:assert/strict';
import {ASSETS,IDS,STATUS_COLORS,camera,lines,curve,metrics,state,PERFORMANCE} from './src/cinematic-v3/assetRegistry.ts';
test('versioned catalog, semantic states and bounded camera',()=>{
 assert.equal(IDS.length,5);assert.equal(new Set(IDS).size,5);assert.equal(Object.keys(STATUS_COLORS).length,4);
 for(const id of IDS){assert.ok(id.endsWith('@3'));assert.ok(ASSETS[id].width>2&&ASSETS[id].ports.length);}
 for(let f=0;f<360;f++){const c=camera(f);assert.ok(c.scale<=1.018&&Math.abs(c.x)<=8);assert.deepEqual(state(f),state(f));assert.ok(metrics(f).served<=metrics(f).demand)}
 assert.ok(PERFORMANCE.maxStillMs>0);
});
test('route endpoints stay on lateral sides; gateway captions are below the routes',()=>{
 for(const p of lines){assert.deepEqual(curve(p,0),p.a);assert.deepEqual(curve(p,1),p.d);for(let t=0;t<=1;t+=.01){const q=curve(p,t);assert.ok(q.x>=335&&q.x<=1505&&q.y>=315&&q.y<=755);for(const y of [315,535,755])assert.ok(!(q.x>880&&q.x<1180&&q.y>y+75&&q.y<y+118));}}
});
test('editorial graph focus and recovery',()=>{
 assert.equal(state(0).chart,0);assert.equal(state(165).status,'degraded');assert.ok(metrics(165).demand>100);assert.equal(state(250).chart,1);assert.equal(state(359).chart,0);assert.equal(state(359).status,'healthy');
});

import {test} from 'node:test';
import assert from 'node:assert/strict';
import {state,metrics,nodes,paths,cubic,packetPhase,FRAMES} from './src/cinematic-v2/benchmarkState.ts';
test('exact frame repeatability, smooth camera and bounded motion',()=>{
 for(let f=0;f<FRAMES;f++){
  assert.deepEqual(state(f),state(f));
  if(f>0){assert.ok(Math.abs(state(f).focus-state(f-1).focus)<.04);assert.ok(Math.abs(metrics(f).demand-metrics(f-1).demand)<4);}
  assert.ok(metrics(f).served<=metrics(f).demand&&metrics(f).served<=100);
 }
 assert.throws(()=>state(-1));assert.throws(()=>state(360));
});
test('healthy to overloaded to recovered and demand exceeds capacity',()=>{
 assert.equal(state(0).statuses[1],'healthy');assert.equal(state(165).statuses[1],'degraded');
 assert.ok(metrics(165).demand>100);assert.ok(metrics(165).served<metrics(165).demand);
 assert.equal(state(250).statuses[1],'recovering');assert.equal(state(359).statuses[1],'healthy');
 assert.equal(state(359).focus,0);
});
test('fixed ports and bounded cubic routes',()=>{
 assert.equal(nodes.length,3);assert.equal(paths().length,6);
 for(const p of paths()){assert.deepEqual(cubic(p.a,p.b,p.c,p.d,0),p.a);assert.deepEqual(cubic(p.a,p.b,p.c,p.d,1),p.d);}
 for(let f=0;f<360;f++)assert.ok(packetPhase(f,2)>=0&&packetPhase(f,2)<1);
});

import test from 'node:test';
import assert from 'node:assert/strict';
import {SAMPLE,PREVIEW_CLOCK as c,metricState,validateClock,BYTE_MIN} from './src/episodes/ep005/Shot10MetricModel.ts';
const duration=1920,s=f=>metricState(f,c,duration);
test('exact arithmetic: 99 of 100 requests, 99 of 199 MB, below 50 percent',()=>{
 assert.equal(SAMPLE.hits+SAMPLE.misses,SAMPLE.requests);
 assert.equal(SAMPLE.hits*SAMPLE.hitMB,SAMPLE.cachedMB);
 assert.equal(SAMPLE.cachedMB+SAMPLE.missMB,SAMPLE.totalMB);
 assert.equal(SAMPLE.requestRatio,.99);assert.equal((SAMPLE.byteRatio*100).toFixed(1),'49.7');assert.ok(SAMPLE.byteRatio<.5);
});
test('counting is causal and bounded; miss is not counted twice',()=>{
 for(let f=0;f<duration;f++){const a=s(f);assert.deepEqual(a,s(f));assert.equal(a.hits+a.miss,a.counted);assert.ok(a.counted>=0&&a.counted<=100);if(f<c.SHOT10_E04)assert.equal(a.miss,0);}
 assert.equal(s(c.SHOT10_E04).counted,100);assert.equal(s(c.SHOT10_E04).hits,99);
});
test('payload and byte metric only reveal at real editorial events',()=>{
 assert.equal(s(c.SHOT10_E05-1).payload,0);assert.equal(s(c.SHOT10_E07-1).largeReveal,0);assert.equal(s(c.SHOT10_E08-1).totalReveal,0);assert.equal(s(c.SHOT10_E10-1).byteReveal,0);assert.equal(s(c.SHOT10_E11-1).comparison,0);
 assert.equal(s(duration-1).comparison,1);assert.ok(s(duration-1).termEnd-c.SHOT10_E11>=BYTE_MIN);
});
test('opening has no analytical overlay and starts moving in first second',()=>{assert.equal(s(0).transition,0);assert.equal(s(0).reveal,0);assert.ok(s(15).transition>0);});
test('preview cue fixture passes and invalid production pacing fails',()=>{validateClock(c,duration);assert.throws(()=>validateClock({...c,SHOT10_E07:c.SHOT10_E06+2},duration));});

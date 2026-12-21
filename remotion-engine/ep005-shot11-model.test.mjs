import test from 'node:test';
import assert from 'node:assert/strict';
import {VOLUME,PREVIEW_CLOCK as c,volumeState,validateClock} from './src/episodes/ep005/Shot11VolumeModel.ts';
const duration=1980,s=f=>volumeState(f,c,duration);
test('200 PB user delivery conserved, 95 percent cache = 190 PB and upstream 10 PB',()=>{assert.equal(VOLUME.cachePB+VOLUME.upstreamPB,VOLUME.userPB);assert.equal(VOLUME.userPB*VOLUME.cacheRatio,VOLUME.cachePB);assert.equal(VOLUME.upstreamPB,10);});
test('upstream and additional cache are disclosed only on their own cues',()=>{assert.equal(s(c.SHOT11_E04-1).upstreamReveal,0);assert.equal(s(c.SHOT11_E05-1).extraReveal,0);assert.equal(s(c.SHOT11_E05+24).extraReveal,1);});
test('opening transitions without frozen frames and does not change demand',()=>{assert.equal(s(0).handoff,0);assert.ok(s(15).handoff>0);for(let f=0;f<duration;f++){assert.equal(s(f).userPB,200);assert.deepEqual(s(f),s(f));}});
test('cost, latency and service outcome cues do not invent measured figures',()=>{assert.equal(s(c.SHOT11_E06-1).cost,0);assert.equal(s(c.SHOT11_E07-1).delayReveal,0);assert.equal(s(c.SHOT11_E09-1).completion,0);assert.equal(s(c.SHOT11_E10-1).time,0);assert.equal(s(c.SHOT11_E11-1).load,0);assert.equal(s(duration-1).final,1);});
test('clock rejects out of order or compressed events',()=>{validateClock(c,duration);assert.throws(()=>validateClock({...c,SHOT11_E04:c.SHOT11_E03+2},duration));});

test('panels sharing a screen-space lane never overlap during transitions',()=>{for(let f=0;f<duration;f++){const a=s(f);assert.equal(a.oldLabOpacity*a.newLabOpacity,0);assert.equal(a.trafficOpacity*a.costOpacity,0);assert.equal(a.costOpacity*a.outcomeOpacity,0);assert.equal(a.trafficOpacity*a.outcomeOpacity,0);}});

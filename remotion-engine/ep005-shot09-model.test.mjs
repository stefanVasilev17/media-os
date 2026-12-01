import test from 'node:test';
import assert from 'node:assert/strict';
import {EVENTS,PREVIEW_CLOCK as c,validateClock,failoverState} from './src/episodes/ep005/Shot09FailoverModel.ts';
const duration=1980,s=f=>failoverState(f,c,duration);
test('fixture clock is ordered; reject fabricated gaps and invalid duration',()=>{
 validateClock(c,duration);assert.equal(EVENTS.length,12);
 assert.throws(()=>validateClock({...c,SHOT09_E06:c.SHOT09_E05+1},duration));
 assert.throws(()=>validateClock(c,500));
});
test('opening keeps all regions online and both stored versions intact',()=>{
 const p=s(0);assert.equal(p.later,0);assert.deepEqual(p.regionOnline,[true,true,true]);assert.deepEqual(p.versionPresent,[true,true,true]);
});
test('authorized cache hit works while origin A is unavailable',()=>{
 for(let f=c.SHOT09_E03;f<c.SHOT09_E04;f++){assert.ok(s(f).aUnavailable&&s(f).hitActive);assert.equal(s(f).missActive,false);}
 assert.equal(s(c.SHOT09_E03+50).cacheSuccess,true);
});
test('B is online but missing required object; no successful fallback response before C readiness and arrival',()=>{
 for(let f=c.SHOT09_E05;f<c.SHOT09_E07;f++){const p=s(f);assert.equal(p.regionOnline[1],true);assert.equal(p.versionPresent[1],false);assert.equal(p.eligible[1],false);assert.equal(p.cResponding,false);}
 assert.ok(s(c.SHOT09_E06).bError);assert.equal(s(c.SHOT09_E07).bError,false);
 for(let f=0;f<duration;f++){const p=s(f);assert.deepEqual(p,s(f));if(p.cResponding)assert.ok(p.cVerified&&p.cArrived&&p.eligible[2]);if(f<c.SHOT09_E08)assert.equal(p.cResponding,false);}
 assert.ok(s(c.SHOT09_E09).cResponding);assert.deepEqual(s(duration-1).eligible,[false,false,true]);
});
test('glossary reading window and final contrast remain available',()=>{
 assert.ok(s(duration-1).termEnd-c.SHOT09_E09>=192);assert.equal(s(duration-1).compare,1);assert.equal(s(duration-1).both,1);
});

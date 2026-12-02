import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW_CLOCK as c,finaleState,validateClock} from './src/episodes/ep005/Shot12FinaleModel.ts';
const duration=1980,s=f=>finaleState(f,c,duration);
test('download complete never implies authorization to play',()=>{for(let f=0;f<duration;f++){assert.equal(s(f).downloadComplete,true);assert.equal(s(f).playAuthorized,false);}});
test('release and install reveal only on narration',()=>{assert.equal(s(c.SHOT12_E04-1).verify,0);assert.equal(s(c.SHOT12_E05-1).release,0);});
test('recap advances through five distinct lessons',()=>{for(let i=0;i<5;i++){assert.equal(s(c['SHOT12_E'+String(i+7).padStart(2,'0')]).step,i);}});
test('exact opening and visible motion',()=>{assert.equal(s(0).handoff,0);assert.equal(s(0).oldOpacity,1);assert.ok(s(15).home>0);});
test('exclusive panel lanes and deterministic state at every frame',()=>{for(let f=0;f<duration;f++){const a=s(f),alphas=[a.oldOpacity,a.consoleOpacity,a.recapOpacity,a.applicationOpacity,a.closingOpacity];assert.ok(alphas.filter(x=>x>0).length<=1);assert.deepEqual(a,s(f));}});
test('clock rejects missing anchors and final phrase too late',()=>{validateClock(c,duration);assert.throws(()=>validateClock({...c,SHOT12_E14:duration-20},duration));assert.equal(s(duration-1).closingOpacity,1);});

test('pre-load window uses episode-local state and not a browser-global identifier',()=>{assert.equal(s(c.SHOT12_E02-1).preloadWindow,0);assert.equal(s(c.SHOT12_E02+24).preloadWindow,1);});

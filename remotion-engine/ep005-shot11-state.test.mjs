import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot11State,validateShot11} from './src/episodes/ep005/Shot11State.ts';
import {shot10State} from './src/episodes/ep005/Shot10State.ts';
test('exact SHOT10 state at frame zero',()=>{validateShot11(PREVIEW);const old=shot10State(PREVIEW.previousProps.durationInFrames-1,PREVIEW.previousProps);assert.deepEqual(shot11State(0,PREVIEW).prior,old);assert.equal(shot11State(0,PREVIEW).handoff,0);});
test('reject preview for production',()=>assert.throws(()=>validateShot11(PREVIEW,true)));

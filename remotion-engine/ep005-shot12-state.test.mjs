import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot12State,validateShot12} from './src/episodes/ep005/Shot12State.ts';
import {shot11State} from './src/episodes/ep005/Shot11State.ts';
test('exact inherited final service metrics and camera at frame zero',()=>{validateShot12(PREVIEW);const prior=shot11State(PREVIEW.previousProps.durationInFrames-1,PREVIEW.previousProps);assert.deepEqual(shot12State(0,PREVIEW).prior,prior);assert.equal(shot12State(0,PREVIEW).oldOpacity,1);});
test('production cannot use preview predecessor or fabricated receipt',()=>assert.throws(()=>validateShot12(PREVIEW,true)));

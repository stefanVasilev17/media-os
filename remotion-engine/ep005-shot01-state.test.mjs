import test from 'node:test';
import assert from 'node:assert/strict';
import {validateShot01,shot01State,PREVIEW_PROPS,BEAT_IDS,TERM_MIN_FRAMES} from './src/episodes/ep005/Shot01State.ts';
test('all eight editorial preview beats are ordered and never production evidence',()=>{validateShot01(PREVIEW_PROPS);assert.equal(BEAT_IDS.length,8);assert.throws(()=>validateShot01(PREVIEW_PROPS,true));});
test('storage and final calendar never appear before aligned cues',()=>{const p=PREVIEW_PROPS,c=p.cueFrames;assert.equal(shot01State(c.SHOT01_B04-1,p).storage,0);assert.equal(shot01State(c.SHOT01_B07-1,p).calendar,0);assert.equal(shot01State(c.SHOT01_B08-1,p).payoff,0);assert.equal(shot01State(p.durationInFrames-1,p).calendar,1);});
test('frame order and full reading window fail closed',()=>{assert.throws(()=>validateShot01({...PREVIEW_PROPS,cueFrames:{...PREVIEW_PROPS.cueFrames,SHOT01_B05:200}}));assert.throws(()=>validateShot01({...PREVIEW_PROPS,termStartFrame:PREVIEW_PROPS.cueFrames.SHOT01_B04-TERM_MIN_FRAMES+1}));});
test('world is deterministic and no simultaneous storage or hero metric',()=>{for(let f=0;f<PREVIEW_PROPS.durationInFrames;f++){const a=shot01State(f,PREVIEW_PROPS);assert.deepEqual(a,shot01State(f,PREVIEW_PROPS));assert.equal(a.storage*a.metric,0);assert.equal(a.storage*a.term,0);assert.ok(a.progress>=0&&a.progress<1);}});

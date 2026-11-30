import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,validateShot02,shot02State,AVERAGE_LONG,AVERAGE_SHORT,slotPositions,timeWindowWidth,BEATS} from './src/episodes/ep005/Shot02State.ts';
test('exact volume and equal segment count, 24h to 2h is twelve times rate',()=>{assert.equal(AVERAGE_SHORT/AVERAGE_LONG,12);assert.equal(AVERAGE_LONG.toFixed(2),'18.52');assert.equal(AVERAGE_SHORT.toFixed(2),'222.22');assert.equal(timeWindowWidth(24)/timeWindowWidth(2),12);assert.equal(slotPositions(24).length,slotPositions(2).length);});
test('all eight cues, production rejects missing decoded predecessor and Take',()=>{validateShot02(PREVIEW);assert.equal(BEATS.length,8);assert.throws(()=>validateShot02(PREVIEW,true));});
test('deterministic continuation and events never precede cues',()=>{const p=PREVIEW,c=p.cueFrames;for(let f=0;f<p.durationInFrames;f++){const a=shot02State(f,p);assert.deepEqual(a,shot02State(f,p));if(f<c.SHOT02_B02)assert.equal(a.model,0);if(f<c.SHOT02_B04)assert.equal(a.long,0);if(f<c.SHOT02_B05)assert.equal(a.short,0);if(f<c.SHOT02_B06)assert.equal(a.payoff,0);if(f<c.SHOT02_B08)assert.equal(a.request,0);}assert.equal(shot02State(0,p).zoom,shot02State(0,p).previous.zoom);});
test('term reading and cue ordering fail closed',()=>{assert.throws(()=>validateShot02({...PREVIEW,termStartFrame:PREVIEW.termStartFrame+1}));assert.throws(()=>validateShot02({...PREVIEW,cueFrames:{...PREVIEW.cueFrames,SHOT02_B08:1360}}));});

import fs from 'node:fs';
test('exact locked predecessor props and decoded frame required, frame zero only',()=>{
 const s=fs.readFileSync(new URL('./src/episodes/ep005/Shot02GeneratedScene.tsx',import.meta.url),'utf8');
 assert.ok(s.includes('frame===0&&p.previousLastFrameDataUri'));
 assert.ok(s.includes('ATConsoleV2')&&s.includes('ATCameraRigV2')&&s.includes('ATTrafficPathV2'));
 assert.ok(shot02State(29,PREVIEW).progress>shot02State(0,PREVIEW).progress);
 const worker=fs.readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
 assert.ok(worker.includes('source-last-real-encoded-frame-1674.png'));
 assert.ok(worker.includes('EP005_SHOT02_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED'));
 assert.ok(worker.includes('EP005_SHOT02_FRAME1_TO30_STATIC_PREDECESSOR_COVER_PROHIBITED'));
});

test('V2 recognizable single download file replaces ambiguous memory squares and removes redundant copy',()=>{
 const s=fs.readFileSync(new URL('./src/episodes/ep005/Shot02GeneratedScene.tsx',import.meta.url),'utf8');
 assert.ok(s.includes('<DownloadPayload reveal={s.modelAlpha} volume={s.volume}/>'));
 assert.ok(s.includes('const file=new Shape()')&&s.includes('const fold=new Shape()')&&s.includes('const arrow=new Shape()'));
 assert.ok(!s.includes('Array.from({length:12}'));
 for(const label of ['ILLUSTRATIVE MODEL · DECIMAL UNITS','Same data · Uniform delivery'])assert.ok(!s.includes(label));
 for(const label of ['1,000,000 × 200 GB','200 PB','TOTAL VIEWER DATA','average','REQUIRED AVERAGE'])assert.ok(s.includes(label));
 assert.ok(s.includes('frame===0&&p.previousLastFrameDataUri'));
 assert.ok(s.includes('hours={24}')&&s.includes('hours={2}'));
});

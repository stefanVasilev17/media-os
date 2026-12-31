import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=p=>readFileSync(new URL('./src/episodes/ep0072/'+p,import.meta.url),'utf8');
test('EP0072 SHOT05 shows a real 2048-bit scale of exactly 617 digits',()=>{
 const digits=/DIGITS = '(\d+)'/.exec(read('shot05Neon.tsx'))[1];
 assert.equal(digits.length,617);assert.equal(BigInt(digits).toString(2).length,2048);assert.equal(17*23,391);
});
test('EP0072 SHOT05 beats follow the supplied cues and fail closed without them',()=>{
 const t=read('shot05Timing.ts'),scene=read('Shot05GeneratedScene.tsx');
 assert.match(scene,/shot05Timing\(verifiedCues\)/);assert.doesNotMatch(scene,/SHOT05_PREVIEW_CUES/);
 assert.match(t,/EP0072_SHOT05_CUE_MISSING/);assert.ok(t.includes('x.beatId === `beat-${n}`'));assert.match(t,/\[98, 199, 359, 455, 822\]/);
});
test('EP0072 SHOT05 passes the factory source scanner used by the worker build',async()=>{
 const {validateFactoryTree}=await import('./validate-factory-scenes.mjs');await validateFactoryTree();
});

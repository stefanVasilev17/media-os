import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot01GeneratedScene.tsx',import.meta.url),'utf8');
test('EP007 source requires approved voice and exactly nine ordered literal anchors',()=>{assert.match(scene,/EP007_EXACT_PRODUCTION_INPUT_REQUIRED/);assert.match(scene,/EP007_REAL_CUE_CLOCK_REQUIRED/);assert.match(scene,/Object.keys\(c\).length!==9/);assert.match(scene,/c\[id\]<=c\[IDS\[i-1\]\]/);assert.match(scene,/directorCpuApproved!==true/);});
test('EP007 hypothetical scenario is clearly qualified',()=>{assert.match(scene,/UNCONFIRMED CLAIM/);assert.match(scene,/Hypothetical scenario — no confirmed RSA break/);assert.match(scene,/Normal illustrative infrastructure remains operational/);assert.match(scene,/Like/);assert.match(scene,/Subscribe/);});
test('EP007 worker only accepts exact scoped composition',()=>{const id='EP007-SHOT01-RSA-TRUST-V1-VISUAL';assert.equal(requireSupportedTargetComposition(id),id);assert.throws(()=>requireSupportedTargetComposition(id+'/extra'));assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT02-RSA-TRUST-V1-VISUAL'));});

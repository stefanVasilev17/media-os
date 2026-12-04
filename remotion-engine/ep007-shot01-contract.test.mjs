import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot01GeneratedScene.tsx',import.meta.url),'utf8');
test('EP007 source requires approved voice and exactly nine ordered literal anchors',()=>{assert.match(scene,/EP007_EXACT_PRODUCTION_INPUT_REQUIRED/);assert.match(scene,/EP007_REAL_CUE_CLOCK_REQUIRED/);assert.match(scene,/Object.keys\(c\).length!==9/);assert.match(scene,/c\[id\]<=c\[IDS\[i-1\]\]/);assert.match(scene,/directorCpuApproved!==true/);});
test('EP007 hypothetical scenario is clearly qualified',()=>{assert.match(scene,/UNCONFIRMED CLAIM/);assert.match(scene,/Hypothetical scenario — no confirmed RSA break/);assert.match(scene,/Normal illustrative infrastructure remains operational/);assert.match(scene,/Like/);assert.match(scene,/Subscribe/);});
test('EP007 worker only accepts exact scoped composition',()=>{const id='EP007-SHOT01-RSA-TRUST-V1-VISUAL';assert.equal(requireSupportedTargetComposition(id),id);assert.throws(()=>requireSupportedTargetComposition(id+'/extra'));assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT02-RSA-TRUST-V1-VISUAL'));});

test('EP007 scene accepts real hyphenated UUID and rejects malformed take identities',()=>{
 const guard=scene.split('\n').find(line=>line.includes('EP007_EXACT_PRODUCTION_INPUT_REQUIRED'));
 const pattern=guard.match(/!\/([^/]+)\/\.test\(p\.voiceTakeId\?\?''\)/);
 assert.ok(pattern,'The actual scene voiceTakeId guard must be present');
 const re=new RegExp(pattern[1]);
 assert.equal(re.test('9e9acdd9-7250-4bfe-85b9-7dbd880de694'),true);
 for(const invalid of ['', '9e9acdd972504bfe85b97dbd880de694','a'.repeat(36),'9e9acdd9-7250-4bfe-85b9-7dbd880de69z','9e9acdd9-7250-4bfe-85b9-7dbd880de694/extra'])assert.equal(re.test(invalid),false);
});

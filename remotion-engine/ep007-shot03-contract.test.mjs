import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot03GeneratedScene.tsx',import.meta.url),'utf8');
const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
test('SHOT03 uses verified measured final frame of locked SHOT02 V3',()=>{
 assert.match(scene,/c75e250899ecf8d6963bada1ea57a972d6b4ced5/);
 assert.match(scene,/previousLastEncodedFrame!==prevFrames-1/);
 assert.match(scene,/seamOpacity=1-smooth\(f\/seam\)/);
 assert.match(worker,/await preflightEp007Shot03PreviousVideo/);
 assert.match(worker,/await verifyEp007Shot03SeamAndMotion/);
 assert.match(worker,/EP007_SHOT03_REAL_SHOT02_LAST_FRAME_PRECPU_SHA_PASS/);
 assert.match(worker,/EP007_SHOT03_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED/);
 assert.match(worker,/EP007_SHOT03_FRAME1_TO30_STATIC_PREDECESSOR_COVER_PROHIBITED/);
});
test('SHOT03 visual grammar: private key stays in vault, public copies and ciphertext travel',()=>{
 for(const term of ['Public-key encryption','Mathematically linked','Private key','Stored inside bank','SIMPLIFIED MODEL','Public copies','Encrypt with public key','Decrypt inside bank','Ciphertext','Public: encrypt','Private: decrypt'])assert.ok(scene.includes(term),term);
 assert.equal((scene.match(/privateKey scale=/g)||[]).length,1);
 assert.match(scene,/<KeyArtifact x=\{98\} y=\{78\} color=\{GOLD\} privateKey/);
 assert.match(scene,/x=\{packetX\} y=\{packetY\}/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED/);
});
test('SHOT03 exact worker target',()=>{
 assert.equal(requireSupportedTargetComposition('EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'),'EP007-SHOT03-PUBLIC-KEY-V1-VISUAL');
 assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT03-PUBLIC-KEY-V1-VISUAL/extra'));
});

import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot02GeneratedScene.tsx',import.meta.url),'utf8');
const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
test('SHOT02 exact locked V5 frame source and moving seam',()=>{
 assert.match(scene,/5938d36f-14c2-4baa-af4b-9127a9ddab14/);
 assert.match(scene,/cb2585de3de7fe518d855da2477dfbd83c154e21/);
 assert.match(scene,/previousLastEncodedFrame!==1132/);
 assert.match(scene,/seamOpacity=1-smooth\(f\/seam\)/);
 assert.match(scene,/previousLastFrameDataUri/);
 assert.match(worker,/await preflightEp007Shot02PreviousVideo/);
 assert.match(worker,/await verifyEp007Shot02SeamAndMotion/);
 assert.match(worker,/EP007_SHOT02_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED/);
 assert.match(worker,/EP007_SHOT02_FRAME1_TO30_STATIC_PREDECESSOR_COVER_PROHIBITED/);
});
test('SHOT02 isolated teaching traffic and encrypted traffic are distinct',()=>{
 for(const term of ['WITHOUT ENCRYPTION','Client-side encryption','Plaintext','Ciphertext','Contents unreadable','How do they agree on a secret?'])assert.ok(scene.includes(term),term);
 assert.match(scene,/start=\{h\} end=\{n-1\} color=\{CY\}/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/EP007_SHOT02_ACTUAL_LOCKED_PREDECESSOR_REQUIRED/);
});
test('SHOT02 scoped worker rejects variant IDs',()=>{
 assert.equal(requireSupportedTargetComposition('EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL'),'EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL');
 assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL/extra'));
});

test('SHOT02 V2 observer has no pedestal and client-side encryption label fits its boundary',()=>{
 const observer=scene.slice(scene.indexOf('function Observer('),scene.indexOf('function ClientEncryption('));
 assert.doesNotMatch(observer,/M-135 76/);
 assert.match(observer,/Traffic observer/);
 assert.match(observer,/Contents unreadable/);
 assert.match(observer,/>Observer<\/text>/);
 const label=scene.match(/<text x="(\d+)" y="(\d+)" textAnchor="middle" textLength="(\d+)" lengthAdjust="spacingAndGlyphs" fill=\{CY\} fontSize="(\d+)" fontWeight="650">Client-side encryption<\/text>/);
 assert.ok(label);
 const [,x,y,w,size]=label.map(Number);
 assert.ok(x-w/2>=448&&x+w/2<=690&&y-size>=165&&y+5<=816);
});

test('SHOT02 V3 removes redundant teaching label without removing unencrypted traffic distinction',()=>{
 assert.doesNotMatch(scene,/>Teaching example<\/text>/);
 assert.match(scene,/>WITHOUT ENCRYPTION<\/text>/);
});

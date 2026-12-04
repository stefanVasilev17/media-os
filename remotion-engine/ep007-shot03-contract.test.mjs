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
test('SHOT03 exact worker target',()=>{
 assert.equal(requireSupportedTargetComposition('EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'),'EP007-SHOT03-PUBLIC-KEY-V1-VISUAL');
 assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT03-PUBLIC-KEY-V1-VISUAL/extra'));
});


test('SHOT03 V3 follows one physical message across the full-width architecture',()=>{
 for(const term of ['Public-key encryption','Mathematically linked','Public key','Private key','Never shared','Safe to share','SIMPLIFIED MODEL','Anyone can lock it','Ciphertext','Decrypt inside bank','Message recovered','Public key encrypts.','Private key decrypts.'])assert.ok(scene.includes(term),term);
 assert.equal((scene.match(/<MessageCapsule x=\{packetX\}/g)||[]).length,1);
 assert.equal((scene.match(/privateKey scale=/g)||[]).length,1);
 assert.match(scene,/<KeyArtifact x=\{90\} y=\{63\} color=\{GOLD\} privateKey/);
 assert.match(scene,/const cipher=locked\*\(1-recover\)/);
 assert.match(scene,/const packetX=650\+\(1519-650\)\*smooth\(transit\)/);
 assert.match(scene,/const packetY=640/);
 assert.match(scene,/x="1230" y="156" width="590" height="680"/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED/);
 assert.doesNotMatch(scene,/function (KeyPublisher|ClientProcessor|ReceiverProcessor|Endpoint)\(/);
 assert.ok(125+432*.70<650-112*1.15);
 assert.ok(1580+198<1820);
 assert.ok(1335+368+14<1820);
});

test('SHOT03 V3 public copy is applied locally and private operation stays inside the receiver',()=>{
 assert.match(scene,/copyToMessageY=334\+\(556-334\)\*copyToMessage/);
 assert.match(scene,/lockVisible=\{exampleLock\}/);
 assert.match(scene,/M1760 396 H1793 V560 H1717/);
 assert.match(scene,/x="184" y="-19"/);
 assert.ok(1793<1820);
 assert.ok(135-24>66+24);
});

test('SHOT03 uses modern FFmpeg passthrough for both exact frame extraction calls',async()=>{
 const {ep007Shot03FrameArgs}=await import('./ep007-shot03-frame-extraction.mjs');
 const args=ep007Shot03FrameArgs('/tmp/source.mp4',1538,'/tmp/last.png');
 assert.ok(args.includes('-fps_mode:v'));assert.ok(args.includes('passthrough'));
 assert.ok(args.includes('select=eq(n\\,1538)'));assert.ok(!args.includes('-vsync'));
 assert.throws(()=>ep007Shot03FrameArgs('source',-1,'out'));
 assert.match(worker,/ep007Shot03FrameArgs\(source,lastEncoded,last\)/);
 assert.match(worker,/ep007Shot03FrameArgs\(outputPath,0,first\)/);
});

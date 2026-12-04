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



test('SHOT03 V4 cinematic hardware, separate key pair, route-bound public tokens, one continuous payload',()=>{
 for(const term of ['Public-key encryption','Mathematically linked','Public key','Private key','Never shared','Safe to share','SIMPLIFIED MODEL','Ciphertext','Decrypt inside bank','Public key encrypts.','Private key decrypts.'])assert.ok(scene.includes(term),term);
 for(const name of ['Distributor','SecureCore','RotorGate','KeyDock','Cable','Payload'])assert.match(scene,new RegExp('function '+name+'\\('));
 assert.equal((scene.match(/<Payload x=\{packetX\}/g)||[]).length,1);
 assert.equal((scene.match(/privateKey color=\{GOLD\}/g)||[]).length,1);
 assert.match(scene,/const cipher=smooth\(\(encrypt-\.34\)\/\.48\)\*\(1-recover\)/);
 assert.match(scene,/routePoint\(path,localProgress\)/);
 assert.match(scene,/const zoom=1\+\.09\*cameraKeys/);
 assert.match(scene,/const cameraX=960\+100\*cameraKeys/);
 assert.doesNotMatch(scene,/function (ChipHousing|PublicModule|PrivateVault|MessageCapsule|ReceiverBay)\(/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED/);
 assert.ok(1660+135<1920);
 assert.ok(1700+99*.92<1920);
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

test('SHOT03 V4 keeps plaintext local before encryption and private key operation local',()=>{
 assert.match(scene,/\[\[428,620\],\[620,620\],\[703,620\]\].*active=\{reveal\*fade\(j,16\)\}/);
 assert.match(scene,/\[\[922,620\],\[1383,620\]\].*active=\{rise\(sendAt,7\)\*fade\(arrive,12\)\}/);
 assert.match(scene,/\[\[1602,620\],\[1700,620\]\].*active=\{recover\}/);
 assert.match(scene,/M1660 454 V515 H1602 V620/);
 assert.doesNotMatch(scene,/active=\{privateActivity\}\/>/);
 assert.ok(1795*1.09+960-1060*1.09<1920);
});

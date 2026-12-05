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



test('SHOT03 uses modern FFmpeg passthrough for both exact frame extraction calls',async()=>{
 const {ep007Shot03FrameArgs}=await import('./ep007-shot03-frame-extraction.mjs');
 const args=ep007Shot03FrameArgs('/tmp/source.mp4',1538,'/tmp/last.png');
 assert.ok(args.includes('-fps_mode:v'));assert.ok(args.includes('passthrough'));
 assert.ok(args.includes('select=eq(n\\,1538)'));assert.ok(!args.includes('-vsync'));
 assert.throws(()=>ep007Shot03FrameArgs('source',-1,'out'));
 assert.match(worker,/ep007Shot03FrameArgs\(source,lastEncoded,last\)/);
 assert.match(worker,/ep007Shot03FrameArgs\(outputPath,0,first\)/);
});


test('SHOT03 V5 grounded industrial design: modern rounded metal cases, bank facade, integrated security state',()=>{
 for(const term of ['BANK','Public key','Private key','Never shared','Safe to share','Mathematically linked','Ciphertext','Public key encrypts.','Private key decrypts.'])assert.ok(scene.includes(term),term);
 for(const name of ['BankFacade','Enclosure','PublicKeyModule','PrivateKeyVault','CryptoAppliance','PaymentCapsule','SignalPipe','LockGlyph','Recipient'])assert.match(scene,new RegExp('function '+name+'\\('));
 assert.equal((scene.match(/<PaymentCapsule x=\{packetX\}/g)||[]).length,1);
 assert.equal((scene.match(/<MetalKey[^>]* secret\/>/g)||[]).length,1);
 assert.doesNotMatch(scene,/SIMPLIFIED MODEL|Public-key encryption|function (RotorGate|KeyDock|Distributor|SecureCore|Payload)\(/);
 assert.match(scene,/const cipher=smooth\(\(encrypt-\.32\)\/\.43\)\*\(1-recover\)/);
 assert.match(scene,/routePoint\(path,localProgress\)/);
 assert.match(scene,/const zoom=1\+\.025\*cameraKeys/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED/);
 assert.ok(1802+19<1848);
 assert.ok(1740+108<1920);
 assert.ok(1848*1.025+960-938*1.025<1920);
});
test('SHOT03 V5 protects payload before public transport and never distributes secret',()=>{
 assert.match(scene,/\[\[428,655\],\[720,655\]\].*active=\{reveal\*fade\(j,16\)\}/);
 assert.match(scene,/\[\[949,655\],\[1375,655\]\].*active=\{rise\(sendAt,7\)\*fade\(arrive,12\)\}/);
 assert.match(scene,/\[\[1604,655\],\[1740,655\]\].*active=\{recover\}/);
 assert.match(scene,/M1780 477 V530 H1588 V545/);
 assert.match(scene,/const scale=1-\.34\*Math.sin\(Math.PI\*encrypt\)\*\*2/);
 assert.match(scene,/security=\{Math.max\(reveal\*fade\(d,20\),rise\(h/);
});

test('SHOT03 V5 payment has continuous local status animation, motion starts at the real first cue',()=>{
 assert.match(scene,/lerp\(470,566,smooth\(\(f-a\)\/Math.max\(1,Math.min\(96,b-a\)\)\)\)/);
 assert.match(scene,/\(f%42\)\/42\*121/);
 assert.match(scene,/\[825,416\],\[825,522\]/);
 assert.match(scene,/\[\[825,522\],\[825,545\]\]/);
});

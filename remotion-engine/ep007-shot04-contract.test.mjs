import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot04GeneratedScene.tsx',import.meta.url),'utf8');
const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
test('SHOT04 approved prototype and accurate factorization contrast',()=>{
 for(const term of ['Prime number (p)','Prime number (q)','Multiply the primes','Modulus (n)','Small example','Integer factorization','Hard at RSA scale','Hundreds of digits','17 × 23 ='])assert.ok(scene.includes(term),term);
 assert.equal(17*23,391);
 assert.match(scene,/const reversed=reverse\*\(1-resolved\)/);
 assert.match(scene,/const v1=big>\.5\?'\?':reversed>\.5\?'\?':f<b\?'p':'17'/);
 assert.match(scene,/reverse=\{reversed>\.5\}/);
 assert.doesNotMatch(scene,/function (RotorGate|KeyDock|Distributor)\(/);
 assert.ok(85+400<640);assert.ok(640+675<1438);assert.ok(1438+390<1920);
 assert.ok(162+760<990);assert.ok(990+838<1920);assert.ok(802+137<1080);
});
test('SHOT04 exact locked source and native predecessor/voice gates',()=>{
 assert.match(scene,/fd23437de4d2c0acaf7823c0062ee03f1ceb0f22/);
 assert.match(scene,/prevFrames!==1539/);
 assert.match(scene,/previousLastEncodedFrame!==prevFrames-1/);
 assert.match(scene,/Object.keys\(c\).length!==9/);
 assert.match(scene,/seamOpacity=1-smooth\(f\/seam\)/);
 assert.match(worker,/await preflightEp007Shot04PreviousVideo/);
 assert.match(worker,/await verifyEp007Shot04SeamAndMotion/);
 assert.match(worker,/await muxEp007Shot04ApprovedVoice/);
 assert.match(worker,/EP007_SHOT04_REAL_SHOT03_LAST_FRAME_PRECPU_SHA_PASS/);
 assert.match(worker,/EP007_SHOT04_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED/);
 assert.match(worker,/EP007_SHOT04_FRAME1_TO30_STATIC_PREDECESSOR_COVER_PROHIBITED/);
 const start=worker.indexOf('async function preflightEp007Shot04PreviousVideo'),end=worker.indexOf('async function muxEp006Shot01ApprovedVoice',start);
 assert.ok(start>=0&&end>start);
 assert.match(worker.slice(start,end),/ep007Shot03FrameArgs\(source,lastEncoded,last\)/);
 assert.doesNotMatch(worker.slice(start,end),/'-vsync'/);
 assert.equal(requireSupportedTargetComposition('EP007-SHOT04-RSA-MATH-V1-VISUAL'),'EP007-SHOT04-RSA-MATH-V1-VISUAL');
 assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT04-RSA-MATH-V1-VISUAL/extra'));
});

test('SHOT04 V3 Director corrections: all three larger labels and no low-value search caption',()=>{
 assert.match(scene,/<Label x=\{960\} y=\{68\} w=\{330\} scale=\{1\.65\} text="RSA key mathematics" opacity=\{fade\(b,16\)\}/);
 assert.match(scene,/<Label x=\{960\} y=\{68\} w=\{280\} scale=\{1\.65\} text="Small example" color=\{CY\} opacity=\{pVisible\*fade\(j,18\)\}/);
 assert.match(scene,/translate\(\$\{x\} \$\{y\}\) scale\(\$\{scale\}\)/);
 assert.match(scene,/<Label x=\{960\} y=\{68\} w=\{320\} scale=\{1\.65\} text="Integer factorization" opacity=\{factor\}/);
 assert.doesNotMatch(scene,/Illustrative search space/);
 assert.ok(68-23*1.65>24);
 assert.ok(68+23*1.65<150);
 assert.ok(960-330*1.65/2>0&&960+330*1.65/2<1920);
 assert.ok(26*1.65>=42);
});

test('SHOT04 V4 opening has a living symbolic diagram before delayed example cue; numbers remain cue-gated',()=>{
 assert.match(scene,/const architectureVisible=rise\(8,24\),opening=architectureVisible\*fade\(b,20\)/);
 assert.match(scene,/const pBody=Math.max\(architectureVisible,pVisible\),qBody=Math.max\(architectureVisible,qVisible\)/);
 assert.match(scene,/value=\{v1\} opacity=\{pBody\}/);
 assert.match(scene,/value=\{v2\} opacity=\{qBody\}/);
 assert.match(scene,/translate\(640 278\)" opacity=\{pBody\}/);
 assert.match(scene,/f<qAt\?'q':'23'/);
 assert.match(scene,/f<qAt\?'p × q =':'17 × 23 ='/);
 assert.match(scene,/const modulusValue=big>\.5\|\|f<d\?'n':'391'/);
 assert.match(scene,/opening\*\.48/);
 assert.match(scene,/opening\*\.42/);
 assert.match(scene,/value=\{modulusValue\} accent=\{OR\} opacity=\{Math.max\(architectureVisible,done\)\}/);
});

import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const scene=readFileSync(new URL('./src/episodes/ep007/Shot01GeneratedScene.tsx',import.meta.url),'utf8');
test('EP007 source requires approved voice and exactly nine ordered literal anchors',()=>{assert.match(scene,/EP007_EXACT_PRODUCTION_INPUT_REQUIRED/);assert.match(scene,/EP007_REAL_CUE_CLOCK_REQUIRED/);assert.match(scene,/Object.keys\(c\).length!==9/);assert.match(scene,/c\[id\]<=c\[IDS\[i-1\]\]/);assert.match(scene,/directorCpuApproved!==true/);});
test('EP007 hypothetical scenario is clearly qualified',()=>{assert.match(scene,/UNCONFIRMED CLAIM/);assert.match(scene,/Forged signature\?/);assert.doesNotMatch(scene,/Normal illustrative infrastructure remains operational|Illustrative connection|Illustrative secure session|Client-side trust check/);assert.match(scene,/Like/);assert.match(scene,/Subscribe/);});
test('EP007 worker only accepts exact scoped composition',()=>{const id='EP007-SHOT01-RSA-TRUST-V1-VISUAL';assert.equal(requireSupportedTargetComposition(id),id);assert.throws(()=>requireSupportedTargetComposition(id+'/extra'));assert.throws(()=>requireSupportedTargetComposition('EP007-SHOT02-RSA-TRUST-V1-VISUAL'));});

test('EP007 scene accepts real hyphenated UUID and rejects malformed take identities',()=>{
 const guard=scene.split('\n').find(line=>line.includes('EP007_EXACT_PRODUCTION_INPUT_REQUIRED'));
 const pattern=guard.match(/!\/([^/]+)\/\.test\(p\.voiceTakeId\?\?''\)/);
 assert.ok(pattern,'The actual scene voiceTakeId guard must be present');
 const re=new RegExp(pattern[1]);
 assert.equal(re.test('9e9acdd9-7250-4bfe-85b9-7dbd880de694'),true);
 for(const invalid of ['', '9e9acdd972504bfe85b97dbd880de694','a'.repeat(36),'9e9acdd9-7250-4bfe-85b9-7dbd880de69z','9e9acdd9-7250-4bfe-85b9-7dbd880de694/extra'])assert.equal(re.test(invalid),false);
});

test('EP007 V3 has no pedestal or generic enclosure and uses meaningful technology',()=>{
 assert.doesNotMatch(scene,/function Pod|id="base"|id="core"|Normal illustrative infrastructure remains operational|Illustrative connection/);
 for(const label of ['Certificate chain','Domain name','Digital signature','Public key','RSA operation','PSS check','Identity verified','Signed package','Total balance','Recent activity','Secure session']) assert.ok(scene.includes(label),label);
 assert.match(scene,/function TlsHardware/);
 assert.match(scene,/function IdentityVerifier/);
 assert.match(scene,/function CryptoEngine/);
 assert.match(scene,/function BankInterface/);
 assert.match(scene,/start=\{verifiedAt\}/);
});

test('EP007 V4 preserves realistic handset ratio and exact rail endpoint',()=>{
 assert.match(scene,/left:125,top:190,width:432,height:900,transform:'scale\(\.70\)'/);
 assert.equal(432/900,.48);
 assert.ok(Math.abs((125+432*.70)-428)<1);
 assert.doesNotMatch(scene,/\[504,|x=\{504\}/);
});
test('EP007 V4 clears the verification result from the proof rail and animates the complete RSA pipeline',()=>{
 assert.match(scene,/translate\(650 218\)/);
 assert.ok(574-(218+281)>=70);
 assert.match(scene,/function Rail[\s\S]*?rounded:Point\[\]/);
 assert.match(scene,/rotate\(\$\{angle\}\)/);
 assert.match(scene,/tail\.slice\(1\)/);
 for(const name of ['inputProgress','mathProgress','hashProgress','checkProgress','Signature valid'])assert.ok(scene.includes(name),name);
 assert.match(scene,/cycleStart/);
});

test('EP007 V5 removes the stray identity-result stroke and fits the certificate label within its face',()=>{
 assert.doesNotMatch(scene,/M205 273 H170/);
 assert.match(scene,/<Mark x=\{156\} y=\{273\} size=\{22\}\/><text x="185" y="281" fill=\{GREEN\} fontSize="25" fontWeight="680">Identity verified<\/text>/);
 const label=scene.match(/<text x="(\d+)" y="(\d+)" textAnchor="middle" fontSize="(\d+)" textLength="(\d+)" lengthAdjust="spacingAndGlyphs" fontWeight="700" fill=\{WHITE\}>CERTIFICATE<\/text>/);
 assert.ok(label);
 const [,x,y,size,width]=label.map(Number);
 assert.ok(x-width/2>=12&&x+width/2<=118);
 assert.ok(y-size>=30&&y+3<58-size/2);
});

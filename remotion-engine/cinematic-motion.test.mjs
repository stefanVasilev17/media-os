import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {PRESET_IDS,PRESETS,TARGET_ASSETS,lookupMotion,motionCatalog} from './src/cinematic-motion/presets.ts';
import {compileMotionScene,worldPort} from './src/cinematic-motion/timeline.ts';
import {DEMOS,requestDemo,recoveryDemo,legacyDemo} from './src/cinematic-motion/demos.ts';
const copy=structuredClone;
const use=(demo)=>compileMotionScene(copy(demo));
const node=(state,key)=>state.nodes.find(n=>n.key===key);

test('all 17 review-only presets are used by isolated demos',()=>{
 assert.equal(PRESET_IDS.length,17);
 assert.ok(Object.isFrozen(PRESETS)&&Object.isFrozen(PRESETS['asset-arrive@1'].aliases));
 assert.equal(new Set(DEMOS.flatMap(d=>d.spec.events.map(e=>e.preset))).size,17);
 assert.equal(TARGET_ASSETS.ANY_CINEMATIC.length,26);assert.equal(TARGET_ASSETS.V4_STATE.length,18);
 assert.ok(!TARGET_ASSETS.V4_STATE.includes('payment-card@1'));assert.ok(!TARGET_ASSETS.V4_PORT_PAIR.includes('payment-card@1'));
 for(const p of motionCatalog().presets)assert.equal(p.status,'REVIEW_ONLY_NEVER_AUTO_PROMOTE');
});
test('Library First preserves versions and emits missing only after valid exact lookup',()=>{
 assert.deepEqual(lookupMotion('push in'),{decision:'REVIEW_EXISTING',id:'camera-focus@1'});
 assert.deepEqual(lookupMotion('REVEAL@1'),{decision:'REVIEW_EXISTING',id:'asset-arrive@1'});
 assert.equal(lookupMotion('focus@99').decision,'REVIEW_VERSION_MISMATCH');
 assert.equal(lookupMotion('UNREGISTERED_BEHAVIOR').decision,'MISSING_BEHAVIOR');
 assert.throws(()=>lookupMotion('../secrets'),/INVALID_MOTION_QUERY/);
});
test('frame seek is deterministic and independent of input/output mutation and evaluation order',()=>{
 const input=copy(requestDemo),c=compileMotionScene(input);
 const a=c.evaluate(95);input.nodes[0].position[0]=15;
 const expected=copy(a);a.nodes[0].position[0]=99;a.camera.center[0]=42;
 c.evaluate(0);c.evaluate(179);assert.deepEqual(c.evaluate(95),expected);
 for(const d of DEMOS){const scene=use(d.spec);for(let f=d.spec.durationInFrames-1;f>=0;f--)assert.ok(scene.evaluate(f).nodes.every(n=>n.visibility>=0&&n.visibility<=1));}
});
test('arrival, wait, route decision and transfer are cue-bound with no wall-time dependence',()=>{
 const c=use(requestDemo);
 assert.equal(node(c.evaluate(29),'server').state,'active');
 assert.equal(node(c.evaluate(30),'server').state,'waiting');
 assert.equal(node(c.evaluate(50),'server').phase,0);
 assert.equal(node(c.evaluate(29),'data').visibility,0);
 assert.equal(node(c.evaluate(53),'data').visibility,1);
 assert.equal(node(c.evaluate(53),'router').selectedRoute,0);
 assert.equal(node(c.evaluate(54),'router').selectedRoute,1);
 const first=c.evaluate(78),last=c.evaluate(113);
 assert.deepEqual(first.flows[0].position,worldPort(node(first,'router'),'out-2'));
 assert.deepEqual(last.flows[0].position,worldPort(node(last,'data'),'in'));
 assert.equal(node(last,'router').state,'waiting');
});
test('response returns from destination to origin without implying success',()=>{
 const c=use(requestDemo);
 const a=c.evaluate(114),b=c.evaluate(149);
 assert.deepEqual(a.flows[0].position,worldPort(node(a,'data'),'in'));
 assert.deepEqual(b.flows[0].position,worldPort(node(b,'router'),'out-2'));
 assert.equal(node(b,'router').state,'waiting');
 assert.equal(node(c.evaluate(150),'router').state,'success');
});
test('failure leaves circuit open, blocked transfer never reaches destination, retry requires close',()=>{
 const c=use(recoveryDemo),blocked=c.evaluate(71),restore=c.evaluate(72);
 assert.equal(node(c.evaluate(23),'switch').breakerOpen,false);
 assert.equal(node(c.evaluate(24),'switch').breakerOpen,true);
 assert.equal(blocked.flows[0].blocked,true);
 assert.equal(blocked.flows[0].progress,.62);
 assert.notDeepEqual(blocked.flows[0].position,worldPort(node(blocked,'service'),'in'));
 assert.equal(node(restore,'switch').breakerOpen,false);
 assert.equal(node(restore,'switch').state,'active');
 assert.equal(node(c.evaluate(125),'service').state,'active');
 assert.equal(node(c.evaluate(126),'service').state,'success');
});
test('camera holds and returns, legacy geometry supports visibility without invented state',()=>{
 const c=use(legacyDemo);
 assert.equal(node(c.evaluate(0),'laptop').visibility,0);
 assert.equal(node(c.evaluate(23),'laptop').visibility,1);
 assert.equal(c.evaluate(47).camera.zoom,1.55);
 assert.equal(c.evaluate(71).camera.zoom,1);
 assert.equal(node(c.evaluate(71),'mail').visibility,0);
});
test('port transformation applies exact local scale, rotation, translation',()=>{
 const p={assetId:'enterprise-server@4',position:[3,2,1],rotation:[0,0,Math.PI/2],scale:2,visibility:1};
 const point=worldPort(p,'out-1');
 assert.ok(Math.abs(point[0]-3)<1e-10);
 assert.ok(Math.abs(point[1]-(2+1.68))<1e-10);
 assert.ok(Math.abs(point[2]-1)<1e-10);
});
const rejects=(demo,change,reason)=>{const s=copy(demo);change(s);assert.throws(()=>compileMotionScene(s),reason);};
test('missing assets, unknown presets, bad frame cues and duplicate keys fail closed',()=>{
 rejects(requestDemo,s=>s.nodes[0].assetId='fake@1',/MISSING_COMPONENT/);
 rejects(requestDemo,s=>s.events[0].preset='fake@1',/MISSING_BEHAVIOR/);
 rejects(requestDemo,s=>s.events[0].cueId='not-verified',/UNVERIFIED_CUE/);
 rejects(requestDemo,s=>s.cues[0].endFrame=999, /INVALID_VERIFIED_CUE/);
 rejects(requestDemo,s=>s.cues[0].endFrame=0,/INVALID_VERIFIED_CUE/);
 rejects(requestDemo,s=>s.nodes[1].key=s.nodes[0].key,/INVALID_OR_DUPLICATE_KEY/);
 rejects(requestDemo,s=>s.fps=60,/INVALID_DURATION_OR_FPS/);
 rejects(requestDemo,s=>s.nodes[0].scale=Infinity,/INVALID_POSE/);
 rejects(requestDemo,s=>s.nodes[0].extra='tool authority',/INVALID_NODE_FIELDS/);
});
test('rejects overlaps, wrong targets, incompatible assets and malformed routes',()=>{
 rejects(requestDemo,s=>s.events.push({preset:'state-success@1',cueId:'request',target:'server'}),/OVERLAPPING_CHANNEL_CUES/);
 rejects(requestDemo,s=>s.events.push({preset:'route-select@1',cueId:'lookup',target:'router',route:4}),/INVALID_ROUTE_PARAMETER/);
 rejects(requestDemo,s=>s.events[0].target='absent',/INCOMPATIBLE_PRESET_TARGET/);
 rejects(legacyDemo,s=>s.events.push({preset:'state-success@1',cueId:'focus',target:'laptop'}),/INCOMPATIBLE_PRESET_TARGET/);
 rejects(requestDemo,s=>s.nodes[0].assetId='payment-card@1',/UNKNOWN_OR_UNSUPPORTED_PORT/);
 rejects(requestDemo,s=>s.links[0].from.port='unknown',/UNKNOWN_OR_UNSUPPORTED_PORT/);
 rejects(legacyDemo,s=>s.events[0].preset='asset-collapse@1',/INVALID_VISIBILITY_TRANSITION/);
});
test('rejects flow through unselected route, hidden node, moving node or open breaker',()=>{
 rejects(requestDemo,s=>s.events.find(e=>e.preset==='route-select@1').route=0,/FLOW_ON_UNSELECTED_ROUTE/);
 rejects(requestDemo,s=>s.events=s.events.filter(e=>e.preset!=='asset-arrive@1'),/FLOW_TO_HIDDEN_NODE/);
 rejects(requestDemo,s=>s.cues.find(c=>c.id==='reveal').endFrame=100,/FLOW_DURING_VISIBILITY_MOTION/);
 rejects(recoveryDemo,s=>s.events=s.events.filter(e=>e.preset!=='breaker-close@1'),/FLOW_FROM_OPEN_BREAKER/);
 rejects(legacyDemo,s=>s.nodes[0].visible=true,/INVALID_VISIBILITY_TRANSITION/);
});
test('Java catalog mirrors Remotion definitions and exact Git source hashes',()=>{
 const manifest=JSON.parse(readFileSync(new URL('../backend/src/main/resources/episode-production/remotion-motion-candidates-v1.json',import.meta.url)));
 const {sources,phase2BaseCommit,...catalog}=manifest;
 assert.deepEqual(catalog,motionCatalog());
 assert.equal(phase2BaseCommit,'17a965cac89b006ec12d2e36247c59606867d31c');
 assert.equal(sources.length,3);
 for(const {path,gitBlobSha} of sources){
  const bytes=readFileSync(new URL('../'+path,import.meta.url));
  assert.equal(createHash('sha1').update('blob '+bytes.length+'\0').update(bytes).digest('hex'),gitBlobSha);
 }
});

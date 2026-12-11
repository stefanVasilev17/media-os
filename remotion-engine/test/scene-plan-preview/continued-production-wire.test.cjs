const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const crypto=require('node:crypto');
const {parseAdmittedScenePlan,admittedFrameState,planFrameState,parsePlan}=require(process.env.MEDIAOS_COMPILED_ADAPTER||'./scene-plan-adapter.js');
const fixture=JSON.parse(fs.readFileSync(__dirname+'/continued-production-wire-fixture.json','utf8'));
const shot=i=>structuredClone(fixture.shots[i]);
const state=(i,f)=>admittedFrameState(parseAdmittedScenePlan(shot(i)),f);
const changed=(i,mutate)=>{const props=shot(i);const wire=JSON.parse(props.scenePlanJson);mutate(wire);props.scenePlanJson=JSON.stringify(wire);return props;};
test('Java fixture is explicitly synthetic and has all three wires',()=>{assert.equal(fixture.scope,'OFFLINE_SYNTHETIC_PRODUCTION_WIRE_TEST');assert.equal(fixture.shots.length,3);});
test('V1 component uses the original primitive state',()=>{const p=parseAdmittedScenePlan(shot(0));for(const f of [0,20,89])assert.deepEqual(admittedFrameState(p,f),planFrameState(parsePlan(JSON.parse(shot(0).scenePlanJson)),f));});
test('SHOT01 final props exactly match SHOT02 frame zero',()=>{assert.deepEqual(state(0,89),state(1,0));assert.equal(state(1,0).flows[0].activity,1);});
test('SHOT02 final props exactly match SHOT03 frame zero',()=>assert.deepEqual(state(1,89),state(2,0)));
test('carried flow phase continues while activity quiets',()=>{assert.equal(state(1,1).flows[0].frame,90);assert.equal(state(1,1).flows[0].activity,0);assert.equal(state(2,0).flows[0].frame,178);});
test('new node follows actual Java current-voice cue',()=>{assert.equal(state(1,5).nodes.length,2);assert.equal(state(1,6).nodes[2].reveal,1/6);assert.equal(state(1,11).nodes[2].reveal,1);});
test('new flow follows current cue and continuous phase',()=>{assert.equal(state(1,14).flows.length,1);assert.equal(state(1,15).flows[1].frame,104);assert.equal(state(1,35).flows[1].reveal,1);});
test('Java prior wire SHA links exact fixture bytes',()=>{for(let i=1;i<3;i++){const w=JSON.parse(shot(i).scenePlanJson);assert.equal(w.predecessor.planWireSha256,crypto.createHash('sha256').update(shot(i-1).scenePlanJson).digest('hex'));}});
test('V1 cannot claim a later SHOT',()=>{const p=shot(0);p.shotKey='SHOT02';assert.throws(()=>parseAdmittedScenePlan(p));});
test('protected and synthetic production episode keys rejected',()=>{for(const ep of ['EP001','EP007','EP900','EP0008']){let p=shot(1);p.episodeKey=ep;assert.throws(()=>parseAdmittedScenePlan(p));}});
for(const [name,mutate] of [
 ['foreign scope',w=>w.scope='SYNTHETIC_CONTINUITY_LOCAL_ONLY'],['foreign episode',w=>w.episodeKey='EP009'],['wrong shot',w=>w.shotKey='SHOT03'],['skipped predecessor',w=>w.predecessor.shotKey='SHOT02'],['bad render id',w=>w.predecessor.renderId='abc'],['bad video digest',w=>w.predecessor.videoSha256='abc'],['bad predecessor digest',w=>w.predecessorStateSha256='abc'],['nonzero initial phase',w=>w.predecessor.phaseOffset=1],['moved locked node',w=>w.plan.nodes[0].centerX+=10],['changed locked label',w=>w.plan.nodes[0].label='New'],['removed carried flow',w=>w.plan.flows.shift()],['partial reveal',w=>w.plan.nodes[0].revealEnd=2],['reanimated flow',w=>w.plan.flows[0].endFrame=3],['new node at seam',w=>w.plan.nodes[2].revealStart=0],['unexpected field',w=>w.phaseOffset=999]
])test('reject '+name,()=>assert.throws(()=>parseAdmittedScenePlan(changed(1,mutate))));
test('compact SHOT40 structural path, no full history embedded',()=>{let p=changed(2,w=>{w.shotKey='SHOT40';w.predecessor.shotKey='SHOT39';w.predecessor.phaseOffset=38*89;});p.shotKey='SHOT40';const x=parseAdmittedScenePlan(p);assert.equal(x.phaseOffset,39*89);});
test('reject out of range local frame',()=>assert.throws(()=>state(1,90)));

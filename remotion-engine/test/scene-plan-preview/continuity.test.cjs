// Run on the actual compiled adapter. No Remotion, remote calls, queue or fake deps.
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {parsePlan,planFrameState,parseContinuitySequence,continuityFrameState}=require(process.env.MEDIAOS_COMPILED_ADAPTER||'./scene-plan-adapter.js');
const fixture=JSON.parse(fs.readFileSync(process.env.MEDIAOS_PREVIEW_FIXTURE||__dirname+'/java-preview.json','utf8'));
const clone=x=>JSON.parse(JSON.stringify(x));
const first=()=>clone(fixture.result.plan);
const make=()=>JSON.parse(fs.readFileSync(__dirname+'/continuity-preview.json','utf8'));
const at=(seq,i,frame)=>continuityFrameState(parseContinuitySequence({...seq,shotIndex:i}),frame);
test('original fixture V1 unchanged and strict plan parser works',()=>assert.deepEqual(planFrameState(parsePlan(first()),89),{...planFrameState(first(),89)}));
test('first shot uses exact original frame-state for every frame',()=>{const x=make();for(let i=0;i<90;i++)assert.deepEqual(at(x,0,i),planFrameState(parsePlan(x.plans[0]),i));});
test('complete prior final primitive props equal next initial props',()=>{const x=make();assert.deepEqual(at(x,0,89),at(x,1,0));});
test('third shot continues exact previous phase and props',()=>{const x=make();assert.deepEqual(at(x,1,89),at(x,2,0));assert.equal(at(x,2,1).flows[0].frame,179);});
test('carried flow stays visible even before V1 placeholder start',()=>{const x=make();assert.equal(at(x,1,0).flows.length,1);assert.equal(at(x,1,0).flows[0].reveal,1);});
test('carried flow phase continues across frames',()=>{const x=make();assert.equal(at(x,1,0).flows[0].frame,89);assert.equal(at(x,1,1).flows[0].frame,90);});
test('final active flow retains exact seam activity then quiets',()=>{const x=make();x.plans[0].flows[0].endFrame=90;assert.deepEqual(at(x,0,89),at(x,1,0));assert.equal(at(x,1,0).flows[0].activity,1);assert.equal(at(x,1,1).flows[0].activity,0);});
test('new node follows local cue and is fully revealed on end-1',()=>{const x=make();assert.equal(at(x,1,3).nodes.length,2);assert.equal(at(x,1,4).nodes[2].reveal,1/6);assert.equal(at(x,1,9).nodes[2].reveal,1);});
test('new flow follows local cue while phase is continuous',()=>{const x=make();assert.equal(at(x,1,13).flows.length,1);assert.equal(at(x,1,14).flows[1].reveal,1/11);assert.equal(at(x,1,14).flows[1].frame,103);assert.equal(at(x,1,24).flows[1].reveal,1);});
test('validated sequence cannot be mutated',()=>{const x=parseContinuitySequence(make());assert(Object.isFrozen(x)&&Object.isFrozen(x.plans)&&Object.isFrozen(x.plans[1].flows[0]));});
const bad=[
 ['foreign scope',x=>x.scope='ADMITTED_SCENE_PLAN_V1'],['real episode',x=>x.episodeKey='EP008'],['forged carry ids',x=>x.carryIds=['request']],['forged phase',x=>x.phaseOffset=90],['missing previous plan',x=>x.plans.splice(0,2)],['invalid shot index',x=>x.shotIndex=3],['negative index',x=>x.shotIndex=-1],['frame budget',x=>x.plans[2].durationInFrames=9001],['two-frame carry',x=>{x.plans[2].durationInFrames=2;}],
 ['removed node',x=>{x.plans[1].nodes=x.plans[1].nodes.slice(0,1);x.plans[1].flows=[];}],['removed flow',x=>x.plans[1].flows.shift()],['renamed node',x=>x.plans[1].nodes[0].label='Changed'],['changed component',x=>x.plans[1].nodes[0].component='Other'],['changed blob',x=>x.plans[1].nodes[0].blob='0'.repeat(40)],['reordered nodes',x=>x.plans[1].nodes.reverse()],['changed node and valid route geometry',x=>{x.plans[1].nodes[0].centerX+=10;x.plans[1].flows[0].startX+=10;}],['partial carried reveal',x=>{x.plans[1].nodes[0].revealEnd=2;x.plans[1].flows[0].startFrame=2;x.plans[1].flows[0].endFrame=3;}],['reanimated carried flow',x=>x.plans[1].flows[0].endFrame=3],['new node visible at seam',x=>{x.plans[1].nodes[2].revealStart=0;}],['swapped carry flow ids',x=>{x.plans[2].flows.reverse();}],['cross-namespace duplicate',x=>x.plans[1].nodes[2].id=x.plans[1].flows[0].id],['total frame budget',x=>{const a=clone(x.plans[2]);a.durationInFrames=9000;x.plans=[x.plans[0],x.plans[1],...Array.from({length:21},()=>clone(a))];}]
];
for(const [name,mutate] of bad)test('reject '+name,()=>{const x=make();mutate(x);assert.throws(()=>parseContinuitySequence(x));});
test('reject out of range frames',()=>{const x=parseContinuitySequence(make());for(const f of [-1,90,1.5,NaN])assert.throws(()=>continuityFrameState(x,f));});

import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {Vector3,OrthographicCamera} from 'three';
import {validateShot01,shot01State,PREVIEW_PROPS,BEAT_IDS,TERM_MIN_FRAMES,clientFieldCell,CLIENT_FIELD_COUNT,TERM_TOP_MIN} from './src/episodes/ep005/Shot01State.ts';
test('all eight editorial preview beats are ordered and never production evidence',()=>{validateShot01(PREVIEW_PROPS);assert.equal(BEAT_IDS.length,8);assert.throws(()=>validateShot01(PREVIEW_PROPS,true));});
test('storage and final calendar never appear before aligned cues',()=>{const p=PREVIEW_PROPS,c=p.cueFrames;assert.equal(shot01State(c.SHOT01_B04-1,p).storage,0);assert.equal(shot01State(c.SHOT01_B07-1,p).calendar,0);assert.equal(shot01State(c.SHOT01_B08-1,p).payoff,0);assert.equal(shot01State(p.durationInFrames-1,p).calendar,1);});
test('frame order and full reading window fail closed',()=>{assert.throws(()=>validateShot01({...PREVIEW_PROPS,cueFrames:{...PREVIEW_PROPS.cueFrames,SHOT01_B05:200}}));assert.throws(()=>validateShot01({...PREVIEW_PROPS,termStartFrame:PREVIEW_PROPS.cueFrames.SHOT01_B04-TERM_MIN_FRAMES+1}));});
test('world is deterministic and no simultaneous storage or hero metric',()=>{for(let f=0;f<PREVIEW_PROPS.durationInFrames;f++){const a=shot01State(f,PREVIEW_PROPS);assert.deepEqual(a,shot01State(f,PREVIEW_PROPS));assert.equal(a.storage*a.metric,0);assert.equal(a.storage*a.term,0);assert.ok(a.progress>=0&&a.progress<1);}});

test('V2 hero reveal is monotonic, finite and preserves the settled V1 pose',()=>{
 const p=PREVIEW_PROPS;assert.equal(shot01State(0,p).entrance,0);assert.equal(shot01State(24,p).entrance,1);
 for(let f=1;f<=24;f++)assert.ok(shot01State(f,p).entrance>shot01State(f-1,p).entrance);
 assert.equal(shot01State(25,p).entrance,1);
});
test('V2 separate client silhouettes clear early source labels and bottom term at editorial camera poses',()=>{
 const p=PREVIEW_PROPS,c=p.cueFrames;
 for(let f=0;f<p.durationInFrames;f++){
  const s=shot01State(f,p);if(s.field<=.005)continue;
  const camera=new OrthographicCamera(-960,960,540,-540,.1,100);
  camera.position.set(s.lookX+4.9,5.1,22);camera.zoom=s.zoom;camera.lookAt(s.lookX,1.65,0);camera.updateProjectionMatrix();camera.updateMatrixWorld();
  const bounds=[];
  for(let i=0;i<CLIENT_FIELD_COUNT;i++){
   const cell=clientFieldCell(i,f,s.field,c.SHOT01_B02);if(!cell.visible)continue;
   const pts=[];
   for(const x of [-3.8,3.5])for(const y of [-.15,4.85])for(const z of [-3.4,3.55]){
    const v=new Vector3(x,y,z).multiplyScalar(cell.scale).add(new Vector3(...cell.position)).project(camera);
    pts.push([960*(1+v.x),540*(1-v.y)]);
   }
   const b=[Math.min(...pts.map(v=>v[0])),Math.min(...pts.map(v=>v[1])),Math.max(...pts.map(v=>v[0])),Math.max(...pts.map(v=>v[1]))];
   assert.ok(b[0]>=900&&b[2]<=1885&&b[1]>=520&&b[3]<=1030,'field bounds frame '+f+' device '+i+' '+b);
   if(s.term>0)assert.ok(b[3]<=TERM_TOP_MIN-10,'term clearance '+f+' '+b);
   for(const a of bounds)assert.ok(Math.max(b[0]-a[2],a[0]-b[2],b[1]-a[3],a[1]-b[3])>=16,'individual silhouette gap '+f);
   bounds.push(b);
  }
  if(f===c.SHOT01_B05+60)assert.equal(bounds.length,12);
 }
});
test('V2 removes five redundant labels, retains first metric source and schematic timeline',()=>{
 const s=fs.readFileSync(new URL('./src/episodes/ep005/Shot01GeneratedScene.tsx',import.meta.url),'utf8');
 for(const label of ['Conceptual console interface','PRE-LOAD · PLAY LOCKED','Source: Rockstar Games Support','Source: AWS · Nov 10 peak','Cohorts, not a measured traffic chart.'])assert.ok(!s.includes(label),label);
 assert.equal((s.match(/Source: AWS · Nov 23, 2026/g)||[]).length,1);
 assert.ok(s.includes('RELEASE TIMELINE · SCHEMATIC'));assert.ok(s.includes('Required free space · Device-dependent'));assert.ok(s.includes('Not GTA VI only.'));
 assert.ok(s.includes("bottom:TERM_BOTTOM")&&s.includes("padding:'12px 26px'")&&s.includes("display:'flex'"));
});

import {atGlossaryCardOpacity} from './src/components/architectural-thinking/ATReadableTermCardPolicy.mjs';
test('V3 initial 3.6x metric stays visible for entire actual term opacity window without overlapping storage',()=>{
 const p=PREVIEW_PROPS,c=p.cueFrames;
 for(const start of [p.termStartFrame,p.termStartFrame+12,c.SHOT01_B02+45]){
  const props={...p,termStartFrame:start};validateShot01(props);
  for(let f=0;f<props.durationInFrames;f++){
   const s=shot01State(f,props),alpha=atGlossaryCardOpacity(f,start,c.SHOT01_B04);
   if(alpha>0)assert.ok(s.metric>=alpha,'metric faded ahead of glossary at frame '+f);
   if(f>=start&&f<=c.SHOT01_B04-15)assert.equal(s.metric,1);
   if(f<c.SHOT01_B02||f>=c.SHOT01_B04)assert.equal(s.metric,0);
   assert.equal(s.metric*s.storage,0);
  }
 }
});

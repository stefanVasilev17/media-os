import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {OrthographicCamera,Vector3} from 'three';
import {PREVIEW,validateShot05,shot05State,BEATS,TERM_MIN,SERVICE,GATE,CACHE,deniedPort,C} from './src/episodes/ep005/Shot05State.ts';
test('exact eight original cues and predecessor gate',()=>{validateShot05(PREVIEW);assert.equal(BEATS.length,8);assert.throws(()=>validateShot05(PREVIEW,true));assert.throws(()=>validateShot05({...PREVIEW,termStartFrame:PREVIEW.cueFrames.SHOT05_B06-TERM_MIN+1}));});
test('permission precedes content and denied player never receives bytes',()=>{const p=PREVIEW,c=p.cueFrames;for(let f=0;f<p.durationInFrames;f++){const s=shot05State(f,p);assert.deepEqual(s,shot05State(f,p));assert.equal(s.bBytes,0);assert.equal(s.cacheFilled,true);assert.equal(s.cacheCopies,1);assert.equal(s.contentId,'FILE A');if(s.aBytes>0)assert.ok(s.allowed&&s.lookup>=1);if(s.cBytes>0)assert.ok(s.thirdAllowed&&s.thirdLookup>=1);if(f<c.SHOT05_B05)assert.equal(s.allowed,false);if(f<c.SHOT05_B06)assert.equal(s.denied,false);if(f<c.SHOT05_B07)assert.equal(s.cBytes,0);}const end=shot05State(p.durationInFrames-1,p);assert.equal(end.aBytes,1);assert.equal(end.cBytes,1);assert.equal(end.denied,true);});
test('inherited exact camera and consoles at frame zero',()=>{const s=shot05State(0,PREVIEW);assert.equal(s.camera.zoom,s.prior.zoom);assert.equal(s.camera.lookX,s.prior.lookX);assert.deepEqual(s.aPos,[-12.6,0,2.4]);assert.deepEqual(s.bPos,[-12.6,0,-1.7]);assert.notDeepEqual(shot05State(12,PREVIEW).aPos,s.aPos);});
test('real encoded seam and authorization symbols',()=>{const s=fs.readFileSync(new URL('./src/episodes/ep005/Shot05GeneratedScene.tsx',import.meta.url),'utf8');for(const v of ['frame===0&&p.previousLastFrameDataUri','ControlService','Proof','Gate','Access denied','Content identity','SIGNED_TITLE'])assert.ok(s.includes(v));assert.ok(!s.includes('from={cachePort} to={bPort}'));const w=fs.readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');assert.ok(w.includes('source-last-real-encoded-frame-1969.png'));assert.ok(w.includes('EP005_SHOT05_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED'));});

test('third viewer reveals only after separate layout clearance',()=>{const p=PREVIEW,b=p.cueFrames.SHOT05_B07;assert.equal(shot05State(b+18,p).third,0);assert.equal(shot05State(b+18,p).thirdLayout,1);const s=shot05State(b+36,p);assert.equal(s.third,1);assert.equal(s.aPos[2],-5.5);assert.equal(s.bPos[2],5.5);assert.equal(s.deviceScale,.49);const src=fs.readFileSync(new URL('./src/episodes/ep005/Shot05GeneratedScene.tsx',import.meta.url),'utf8');assert.ok(src.includes("lift={48*s.focus} opacity={inherited}>PLAYER A"));assert.ok(src.includes("lift={48*s.focus} opacity={inherited}>PLAYER B"));assert.ok(src.includes("left:1210,top:145,width:600"));assert.ok(!src.includes('t={s.reject} color={RED}'));});

test('V2 semantic palette and compact cue-bound legend replace request-path captions',()=>{const src=fs.readFileSync(new URL('./src/episodes/ep005/Shot05GeneratedScene.tsx',import.meta.url),'utf8');for(const v of ['File A request','Permission check','Authorized','Blocked','Entitlement check','Edge authorization','Access denied','legendOpacity=modern*(1-s.identity)','right:88,top:44,width:832,height:52','color={CONTROL}','color={REQUEST}','ModuleTag','DeviceName'])assert.ok(src.includes(v),v);for(const v of ['SIGNED ACCESS · TIME LIMIT','>ENTITLEMENT CHECK<','>EDGE AUTHORIZATION<','>ACCESS DENIED<','>FILE A</Label>'])assert.ok(!src.includes(v),v);assert.ok(src.includes('dx={20} dy={35} width={244}'));assert.ok(src.includes('dx={16} dy={-16} width={228}'));assert.ok(src.includes('dx={42} dy={12} width={184}'));assert.ok(src.includes('lift={96}'));});

test('V2 projected annotation layout reserves top strip and clears service/gate/cache bodies at real cue poses',()=>{
 const p={...PREVIEW,durationInFrames:1745,termStartFrame:715,cueFrames:{SHOT05_B01:2,SHOT05_B02:144,SHOT05_B03:545,SHOT05_B04:681,SHOT05_B05:933,SHOT05_B06:1086,SHOT05_B07:1254,SHOT05_B08:1595}};
 const bounds=(cam,center,half)=>{const a=[];for(const x of [-1,1])for(const y of [-1,1])for(const z of [-1,1])a.push(project(cam,[center[0]+x*half[0],center[1]+y*half[1],center[2]+z*half[2]]));return [Math.min(...a.map(v=>v[0])),Math.min(...a.map(v=>v[1])),Math.max(...a.map(v=>v[0])),Math.max(...a.map(v=>v[1]))];};
 const project=(cam,at)=>{const v=new Vector3(...at).project(cam);return [960*(1+v.x),540*(1-v.y)];};
 const overlap=(a,b)=>a[0]<b[2]&&a[2]>b[0]&&a[1]<b[3]&&a[3]>b[1];
 const tag=(cam,at,dx,dy,w)=>{const [x,y]=project(cam,at);return [x+dx,y+dy-22,x+dx+w,y+dy+22];};
 const legend=[1000,44,1832,96],identity=[1210,145,1810,249];
 for(let f=144;f<p.durationInFrames;f+=3){
  const s=shot05State(f,p),pose=s.camera,high=pose.wide*(1-pose.handoff),cam=new OrthographicCamera(-960,960,540,-540,.1,100);
  cam.position.set(pose.lookX+4.9+(1.8-4.9)*high,5.1+(28-5.1)*high,22-2*high);cam.zoom=pose.zoom;cam.lookAt(pose.lookX,1.65,0);cam.updateProjectionMatrix();cam.updateMatrixWorld();
  const service=bounds(cam,SERVICE,[1.9,.9,.98]),gate=bounds(cam,GATE,[1.025,.75,3.3]),cache=bounds(cam,CACHE,[1.35,1.06,1.36]);
  const bodies=[cache,...(s.service>.01?[service]:[]),...(s.gate>.01?[gate]:[])];
  const labels=[];
  if(s.service>.01)labels.push(tag(cam,[SERVICE[0]+2.1,SERVICE[1],SERVICE[2]+.3],20,35,244));
  if(s.gate>.01)labels.push(tag(cam,[GATE[0]+1.18,1.36,GATE[2]-3.05],16,-16,228));
  if(s.denied&&s.reject>=1)labels.push(tag(cam,[deniedPort[0],.55,deniedPort[2]],42,12,184));
  for(const a of labels){assert.ok(a[0]>=24&&a[1]>=24&&a[2]<=1896&&a[3]<=1056,'tag bounds '+f);for(const b of bodies)assert.ok(!overlap(a,b),'module overlap '+f+' '+a+' / '+b);if(s.identity>.01)assert.ok(!overlap(a,identity),'identity overlap '+f);}
  if(s.rights*(1-s.identity)>.01){for(const b of bodies)assert.ok(!overlap(legend,b),'legend overlaps object '+f);for(const a of labels)assert.ok(!overlap(legend,a),'legend overlaps tag '+f);}
 }
});

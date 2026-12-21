import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,EVENTS,validateShot08,shot08State,MRAP_MIN,REPLICATION_MIN} from './src/episodes/ep005/Shot08State.ts';
const p=PREVIEW,c=p.cueFrames;
test('preview contract has exact ordered editorial anchors; production rejects unverified input',()=>{
 validateShot08(p);assert.equal(EVENTS.length,13);assert.throws(()=>validateShot08(p,true));
 assert.ok(c.SHOT08_E04-c.SHOT08_E02>=MRAP_MIN);assert.ok(c.SHOT08_E09-c.SHOT08_E07>=REPLICATION_MIN);
 assert.throws(()=>validateShot08({...p,cueFrames:{...c,SHOT08_E11:c.SHOT08_E10+2}}));
});
test('opening inherits the predecessor pose and remains alive without resetting verification',()=>{
 const s=shot08State(0,p);assert.deepEqual(s.pose,s.prior.pose);assert.equal(s.oldReplay,1);assert.equal(s.reveal,0);assert.equal(s.downloadVerified,200);
 assert.notDeepEqual(shot08State(15,p).pose,s.pose);assert.equal(shot08State(15,p).oldReplay,1);
});
test('routing never implicitly copies the patch; old version remains addressable throughout',()=>{
 for(let f=0;f<p.durationInFrames;f++){
  const s=shot08State(f,p);assert.deepEqual(s,shot08State(f,p));assert.equal(s.retainedVersion,'1.0');assert.equal(s.downloadVerified,200);
  if(f<c.SHOT08_E09){assert.equal(s.copied[1],false);assert.equal(s.copied[2],false);}
  if(f>=c.SHOT08_E05&&f<c.SHOT08_E09)assert.deepEqual(s.copied,[true,false,false]);
  if(f<c.SHOT08_E10)assert.equal(s.allReady,false);
  if(s.published){assert.ok(s.allReady);assert.ok(s.copied.every(Boolean));assert.equal(s.requestedVersion,'1.1');}
  else assert.equal(s.requestedVersion,'1.0');
  assert.equal(s.manifestVersion,s.requestedVersion);
 }
 assert.equal(shot08State(c.SHOT08_E11-1,p).allReady,true);assert.equal(shot08State(c.SHOT08_E11-1,p).published,false);
 assert.equal(shot08State(c.SHOT08_E11,p).published,true);
});

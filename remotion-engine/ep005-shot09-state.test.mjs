import test from 'node:test';
import assert from 'node:assert/strict';
import {PREVIEW,shot09State,validateShot09,PREDECESSOR_SOURCE} from './src/episodes/ep005/Shot09State.ts';
import {shot08State} from './src/episodes/ep005/Shot08State.ts';
test('exact inherited state, camera, release, storage and request position at frame zero',()=>{
 const old=shot08State(PREVIEW.previousProps.durationInFrames-1,PREVIEW.previousProps),s=shot09State(0,PREVIEW);
 assert.deepEqual(s.prior,old);assert.deepEqual(s.pose,old.pose);assert.equal(s.routeRegion,old.routeRegion);
 assert.equal(s.routeT,old.routeT);assert.equal(s.routeActive,old.routeActive);
 assert.equal(s.prior.downloadVerified,200);assert.equal(s.prior.manifestVersion,'1.1');assert.ok(s.prior.allReady);
 assert.deepEqual(shot09State(20,PREVIEW).pose,old.pose);validateShot09(PREVIEW);
});
test('production rejects preview, wrong predecessor, missing real frame and unapproved inputs',()=>{
 assert.throws(()=>validateShot09(PREVIEW,true));
 assert.throws(()=>validateShot09({...PREVIEW,previewOnly:false,previousSourceCommit:PREDECESSOR_SOURCE},true));
 assert.throws(()=>validateShot09({...PREVIEW,previousProps:{...PREVIEW.previousProps,durationInFrames:500}}));
});

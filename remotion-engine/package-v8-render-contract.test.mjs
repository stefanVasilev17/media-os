import {test} from 'node:test';
import assert from 'node:assert/strict';
import {fixture,seal,sha} from './package-v8-render-fixture.mjs';
import {validatePackageGraphJob} from './package-v8-render-contract.mjs';
test('exact reviewed graph and original V8 plan accepted',()=>{
 const job=fixture(),v=validatePackageGraphJob(job,sha,sha);
 assert.equal(v.plan.resultWidth,360);assert.equal(v.graph.version,job.inputProps.universalVersionId);
});
test('modified or mismatched immutable receipt fails closed',()=>{
 for(const patch of [
  p=>p.universalGraphJson+=' ',p=>p.universalPackagePlanSha256='0'.repeat(64),
  p=>p.universalPackageOriginRenderId=p.voiceTakeId,p=>p.universalCpuApproved=false,
  p=>p.sourceRevisionId=p.voiceTakeId,p=>p.universalUnexpected=true,
  p=>p.audioSha256='c'.repeat(64),p=>delete p.universalReviewRunId,
  p=>{const c=JSON.parse(p.universalTimingJson);c[0].endFrame++;seal(p,'universalTiming',c)},
  p=>{const g=JSON.parse(p.universalGraphJson);g.parentVersion=null;seal(p,'universalGraph',g)},
  p=>{const g=JSON.parse(p.universalGraphJson);g.nodes[0].properties.metalness=.5;seal(p,'universalGraph',g)}
 ]){const job=fixture();patch(job.inputProps);assert.throws(()=>validatePackageGraphJob(job,sha,sha))}
 assert.throws(()=>validatePackageGraphJob(fixture(),sha,'b'.repeat(40)));
});

import test from 'node:test';
import assert from 'node:assert/strict';
import {verifyPackageV8Render,hasPackageGraph} from './package-v8-render-contract.mjs';
import {renderFixture,digest} from './package-v8-render-fixture.mjs';
test('exact reviewed package manifest accepts base and selective edit',()=>{
 for(const edited of [false,true]){const p=renderFixture(edited),r=verifyPackageV8Render(p,digest);assert.equal(r.graph.version,p.universalVersionId);assert.equal(r.plan.resultWidth,360);assert.equal(r.graph.nodes.find(n=>n.id==='v8-verifier').properties.scale,edited?1.2:1);}
});
test('refuse partial receipts, changed identity, mixed routes and unapproved graph',()=>{
 for(const change of [{universalCpuApproved:false},{universalVersionId:'00000000-0000-4000-8000-000000000000'},{universalHistoricalRenderId:'00000000-0000-4000-8000-000000000000'},{audioSha256:'b'.repeat(64)},{sourceRevisionId:null},{dynamicCandidateSha256:'a'.repeat(64)},{universalExtra:true}]){
  const p={...renderFixture(),...change};assert.throws(()=>verifyPackageV8Render(p,digest));
 }
 const p=renderFixture();delete p.universalTimingJson;assert.ok(hasPackageGraph(p));assert.throws(()=>verifyPackageV8Render(p,digest));
});
test('refuse changed timing, plan and graph bytes even with syntactically valid JSON',()=>{
 for(const key of ['Graph','Timing','PackagePlan']){const p=renderFixture();p['universal'+key+'Json']+=' ';assert.throws(()=>verifyPackageV8Render(p,digest));}
 const p=renderFixture(),timing=JSON.parse(p.universalTimingJson);timing[1].startFrame++;p.universalTimingJson=JSON.stringify(timing);p.universalTimingSha256=digest(p.universalTimingJson);assert.throws(()=>verifyPackageV8Render(p,digest));
 const q=renderFixture(),plan=JSON.parse(q.universalPackagePlanJson);plan.resultWidth=361;q.universalPackagePlanJson=JSON.stringify(plan);q.universalPackagePlanSha256=digest(q.universalPackagePlanJson);assert.throws(()=>verifyPackageV8Render(q,digest));
});

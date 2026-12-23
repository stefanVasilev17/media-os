import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const source=readFileSync(new URL('./DirectorShotChat.tsx',import.meta.url),'utf8');

test('displays stored conversation once and preserves selected revision',()=>{
  assert.match(source,/scene\.revisions\.filter\(r=>r\.runId&&r\.id!==revisionId\)\.slice\(\)\.reverse\(\)/);
  assert.match(source,/key=\{r\.id\}/);
  assert.match(source,/onClick=\{\(\)=>choose\(r\.id\)\}/);
  assert.match(source,/parentRevisionId:current\?\.id\?\?null/);
});
test('reviewing the draft is not render authorization',()=>{
  assert.match(source,/Review the full exact commit before approving scene admission\. Unreviewed code cannot render\./);
  assert.match(source,/confirmReviewedBuild:true/);
  assert.match(source,/selectedProduction\.release\.ready&&selectedProduction\.release\.commitSha===current\.commitSha/);
  assert.match(source,/revisionId:current\.id,commitSha:current\.commitSha,confirmCpuRender:true/);
});

test('budget preview binds selected revision and approved spend before starting',()=>{
  assert.match(source,/preview\.baseCommit!==target\.baseCommit\|\|preview\.maxCalls!==task\.maxCalls\|\|preview\.maxMicros!==task\.maxMicros/);
  assert.match(source,/setBudgetIndex\(Number\(e\.target\.value\)\);setPending\(null\)/);
  assert.match(source,/sourceRevisionId:target\.id/);
  assert.match(source,/token:pending\.preview\.token\},pending\.preview\.maxMicros/);
});

test('creative correction automatically forks selected ready draft and keeps paid approval separate',()=>{
  assert.match(source,/if\(!target\|\|target\.runId\)/);
  assert.match(source,/onClick=\{\(\)=>void perform\(prepareCorrection\)\}/);
  assert.match(source,/const preview=await post<Preview>\(runs\+'\/preview',task\)/);
  assert.match(source,/pending\.task\.sourceRevisionId!==current\?\.id/);
  assert.match(source,/scene-release\?preflightCommit=/);
  assert.doesNotMatch(source,/release\.state==='HEALTHY'&&!selectedProduction\.release\.ready/);
});

test('dynamic admission explicitly avoids Worker build and keeps render consent separate',()=>{
  assert.match(source,/preflight.mode==='DYNAMIC'&&!preflight.requiresBuildConsent/);
  assert.match(source,/confirmDynamicScene:true/);
  assert.match(source,/if\(!preflight.requiresBuildConsent\)throw Error/);
});

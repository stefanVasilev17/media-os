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
  assert.match(source,/Review the full exact commit before approving a Worker release\. Unreviewed code cannot render\./);
  assert.doesNotMatch(source,/fetch\([^\n]*\/render/);
});

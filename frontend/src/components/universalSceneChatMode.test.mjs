import {test} from 'node:test';
import assert from 'node:assert/strict';
import {GRAPH_BUDGET,checkedGraphHead,graphModeCanEdit,graphSelectionMatches,previewMatches,resolvePreviewTask,graphRenderBlocker} from './universalSceneChatMode.mjs';
const a='11111111-1111-4111-8111-111111111111',b='22222222-2222-4222-8222-222222222222';
const head={versionId:a,parentVersionId:null,sourceRevisionId:b,rootCommit:'a'.repeat(40),graphSha256:'b'.repeat(64),reviewRunId:null,editable:true};
const request={...GRAPH_BUDGET,sceneVersionId:a};
const task={...request,maxMicros:658984};
const preview={...task,baseCommit:head.rootCommit};
test('graph head validates identity without exposing raw graph content',()=>{
 assert.equal(checkedGraphHead(null),null);assert.equal(checkedGraphHead(head),head);
 assert.throws(()=>checkedGraphHead({...head,versionId:'newest'}));
 assert.throws(()=>checkedGraphHead({...head,graphSha256:'wrong'}));
 assert.throws(()=>checkedGraphHead({...head,editable:'true'}));
});
test('editing follows current verified head and original lock',()=>{
 assert.equal(graphModeCanEdit({universal:head,enabled:true},false),true);
 assert.equal(graphModeCanEdit({universal:{...head,editable:false},enabled:true},false),false);
 assert.equal(graphModeCanEdit({universal:head,enabled:true},true),false);
 assert.equal(graphModeCanEdit({universal:head,enabled:false},false),false);
});
test('stale or blocked head cannot submit previously displayed consent',()=>{
 assert.equal(graphSelectionMatches(head,task),true);
 assert.equal(graphSelectionMatches({...head,versionId:b},task),false);
 assert.equal(graphSelectionMatches({...head,editable:false},task),false);
 assert.equal(graphSelectionMatches(null,task),false);
});
test('preview must match exact version, source, calls and monetary cap',()=>{
 assert.equal(previewMatches(preview,task,head.rootCommit),true);
 assert.equal(previewMatches({...preview,sceneVersionId:b},task,head.rootCommit),false);
 assert.equal(previewMatches({...preview,sceneVersionId:null},task,head.rootCommit),false);
 assert.equal(previewMatches({...preview,maxMicros:1},task,head.rootCommit),false);
 assert.equal(previewMatches({...preview,maxCalls:5},task,head.rootCommit),false);
 assert.equal(previewMatches(preview,task,'c'.repeat(40)),false);
 assert.equal(previewMatches({...preview,sceneVersionId:null},{maxCalls:3,maxMicros:task.maxMicros},head.rootCommit),true);
});

test('automatic graph quote binds the returned positive monetary authorization to the exact task',()=>{
 assert.equal(request.maxMicros,0);
 assert.deepEqual(resolvePreviewTask(preview,request,head.rootCommit),task);
 assert.deepEqual(resolvePreviewTask({...preview,maxMicros:2834644},request,head.rootCommit),{...request,maxMicros:2834644});
 for(const maxMicros of [0,-1,1.5,NaN,Infinity,Number.MAX_SAFE_INTEGER+1])
  assert.equal(resolvePreviewTask({...preview,maxMicros},request,head.rootCommit),null);
 assert.equal(resolvePreviewTask({...preview,sceneVersionId:b},request,head.rootCommit),null);
 assert.equal(resolvePreviewTask({...preview,maxCalls:2},request,head.rootCommit),null);
 assert.equal(resolvePreviewTask(preview,request,'c'.repeat(40)),null);
 assert.equal(resolvePreviewTask({...preview,sceneVersionId:null},{...GRAPH_BUDGET},head.rootCommit),null);
 assert.equal(resolvePreviewTask({...preview,maxMicros:task.maxMicros+1},task,head.rootCommit),null);
});

test('render controls follow the exact newly reviewed graph rather than task identity',()=>{
 const history={universalVersionId:a,universalRenderReady:true};
 assert.equal(graphRenderBlocker({versionId:a,busy:false},history),'');
 assert.ok(graphRenderBlocker({versionId:b,busy:false},history));
 assert.ok(graphRenderBlocker({versionId:a,busy:true},history));
 assert.ok(graphRenderBlocker({versionId:a,busy:false},{...history,universalRenderReady:false}));
 assert.ok(graphRenderBlocker({versionId:a,busy:false},undefined));
 assert.equal(graphRenderBlocker({versionId:null,busy:false},{}),'');
 assert.equal(graphRenderBlocker(undefined,{}),'');
});

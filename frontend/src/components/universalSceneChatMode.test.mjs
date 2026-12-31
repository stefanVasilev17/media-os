import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import {GRAPH_BUDGET,checkedGraphHead,graphModeCanEdit,graphSelectionMatches,previewMatches,resolvePreviewTask,savedGraphRecoveryAvailable,savedGraphReviewMatches,graphRenderBlocker,studioProposalMatches,graphChatInstruction,directorMessageText,STUDIO_PREFIX,STUDIO_SCENE_TOOLS_PREFIX} from './universalSceneChatMode.mjs';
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

test('saved graph recovery is only previewed for a validated latest blocked generation and current head',()=>{
 const attempt={runId:b,status:'BLOCKED',phase:'UNIVERSAL_SCENE_EDIT',baseCommit:head.rootCommit,summary:'Old error. Saved patch replay: CORE_SCHEMA_VALID_NOW'};
 assert.equal(savedGraphRecoveryAvailable(head,attempt),true);
 assert.equal(savedGraphRecoveryAvailable(head,{...attempt,summary:'GRAPH_SCHEMA/PROPERTY_NOT_ALLOWED'}),false);
 assert.equal(savedGraphRecoveryAvailable(head,{...attempt,phase:'AI_REVIEW'}),false);
 assert.equal(savedGraphRecoveryAvailable(head,{...attempt,status:'UNCERTAIN'}),false);
 assert.equal(savedGraphRecoveryAvailable(head,{...attempt,baseCommit:'c'.repeat(40)}),false);
 assert.equal(savedGraphRecoveryAvailable({...head,editable:false},attempt),false);
 assert.equal(savedGraphRecoveryAvailable(null,attempt),false);
 assert.equal(savedGraphRecoveryAvailable(head,undefined),false);
});
test('saved graph review matches one model-quoted review only and exact graph identity',()=>{
 const task={id:b,commitSha:head.rootCommit,sceneVersionId:a};
 const quote={token:b,expiresAt:'2030-01-01T10:00:00Z',baseCommit:head.rootCommit,sceneVersionId:a,maxCalls:1,maxMicros:329492};
 assert.equal(savedGraphReviewMatches(head,task,quote),true);
 assert.equal(savedGraphReviewMatches(head,task,{...quote,maxMicros:1417321}),true);
 for(const maxMicros of [0,-1,1.5,NaN,Infinity])assert.equal(savedGraphReviewMatches(head,task,{...quote,maxMicros}),false);
 assert.equal(savedGraphReviewMatches(head,task,{...quote,maxCalls:2}),false);
 assert.equal(savedGraphReviewMatches(head,task,{...quote,sceneVersionId:b}),false);
 assert.equal(savedGraphReviewMatches(head,task,{...quote,baseCommit:'c'.repeat(40)}),false);
 assert.equal(savedGraphReviewMatches(head,task,{...quote,token:'bad'}),false);
 assert.equal(savedGraphReviewMatches({...head,versionId:b},task,quote),false);
 assert.equal(savedGraphReviewMatches({...head,editable:false},task,quote),false);
});

test('Director request feedback stays outside the scrolling message history and before recovery controls',()=>{
 const source=readFileSync(new URL('./DirectorShotChat.tsx',import.meta.url),'utf8');
 const history=source.indexOf('<div className="shot-revision-messages"');
 const afterHistory=source.indexOf('  </div>\n  {error&&<div className="shot-revision-message system" role="alert">',history);
 const error=source.indexOf('{error&&<div className="shot-revision-message system" role="alert">');
 const busy=source.indexOf('{busy&&<p role="status">Request in progress');
 const recovery=source.indexOf('>Review saved scene only</button>');
 assert.ok(history>=0&&afterHistory>history&&error>afterHistory&&busy>error&&recovery>busy);
 assert.equal(source.slice(history,afterHistory).includes('{error&&'),false);
});

test('Studio proposal is only available for the exact current editable graph and one scope',()=>{
 const proposal={revision:b,version:a,packageId:b,episodeId:null,shot:'SHOT05',instruction:'Move the label'};
 assert.equal(studioProposalMatches(head,proposal),true);
 assert.equal(studioProposalMatches({...head,editable:false},proposal),false);
 assert.equal(studioProposalMatches({...head,sourceRevisionId:a},proposal),false);
 assert.equal(studioProposalMatches({...head,versionId:b},proposal),false);
 assert.equal(studioProposalMatches(head,{...proposal,episodeId:a}),false);
 assert.equal(studioProposalMatches(head,{...proposal,packageId:null}),false);
 assert.equal(studioProposalMatches(head,{...proposal,instruction:' '}),false);
 assert.equal(studioProposalMatches(head,{...proposal,instruction:'x'.repeat(1201)}),false);
 assert.equal(studioProposalMatches(head,{...proposal,shot:'../SHOT05'}),false);
 assert.equal(studioProposalMatches(null,proposal),false);
});

test('direct graph conversation uses a single scoped Flash request without changing legacy or explicit Pro',()=>{
 assert.equal(graphChatInstruction('What is in this scene?',head),STUDIO_SCENE_TOOLS_PREFIX+'What is in this scene?');
 assert.equal(graphChatInstruction('Move the label.',head),STUDIO_SCENE_TOOLS_PREFIX+'Move the label.');
 assert.equal(graphChatInstruction('Move the label.',null),'Move the label.');
 assert.equal(graphChatInstruction('Move the label.\nMODEL: PRO',head),'Move the label.\nMODEL: PRO');
 assert.equal(graphChatInstruction('Move the label.',head,{instruction:'Move the label.'}),'Move the label.');
 assert.equal(directorMessageText(STUDIO_PREFIX+'Question'),'Question');
 assert.equal(directorMessageText(STUDIO_SCENE_TOOLS_PREFIX+'Question'),'Question');
 assert.equal(directorMessageText('Legacy'),'Legacy');
 assert.equal(directorMessageText(null),null);
});

test('native Studio proposal preserves the exact persisted shot key and never crosses scopes',()=>{
 const proposal={revision:b,version:a,packageId:null,episodeId:b,shot:'SHOT 05',instruction:'Move the label'};
 assert.equal(studioProposalMatches(head,proposal),true);
 assert.equal(studioProposalMatches(head,{...proposal,shot:'SHOT 105'}),true);
 for(const shot of ['SHOT05','SHOT 5','SHOT 0005','SHOT  05','SHOT 05 ','../SHOT 05'])
  assert.equal(studioProposalMatches(head,{...proposal,shot}),false);
 assert.equal(studioProposalMatches(head,{...proposal,packageId:b}),false);
 assert.equal(studioProposalMatches(head,{...proposal,packageId:b,episodeId:null}),false);
 assert.equal(studioProposalMatches(head,{...proposal,packageId:b,episodeId:null,shot:'SHOT05'}),true);
 assert.equal(studioProposalMatches({...head,versionId:b},proposal),false);
});

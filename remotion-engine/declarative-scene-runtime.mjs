import {existsSync,lstatSync,readFileSync,realpathSync} from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {validateDynamicCandidate,validateDynamicJob} from './dynamic-scene-runtime.mjs';
import {renderReviewedScene} from './reviewed-scene-render.mjs';
import {parsePlanSource,syntheticLuxuryArchitecturePlan,syntheticReferenceArchitecturePlan,syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
const ENGINE=path.dirname(fileURLToPath(import.meta.url));
const VISUAL='remotion-engine/src/episodes/ep0072/Shot04CreativeVisual.tsx';
const COMPOSITION='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL';
const SHA=/^[a-f0-9]{40}$/;
function baseReader(file){
 const p=path.join(ENGINE,file.slice('remotion-engine/'.length));
 if(!existsSync(p))return null;
 if(!lstatSync(p).isFile()||realpathSync(p)!==p)throw Error('SCENE_PLAN_BASE_PATH');
 return readFileSync(p);
}
export function candidatePlan(job,source,overlay,reader=baseReader){
 const props=validateDynamicJob(job,source,overlay);
 const files=validateDynamicCandidate(overlay,job.inputProps.dynamicCandidateSha256,reader);
 if(files.length!==2)throw Error('SCENE_PLAN_SCOPE');
 const plan=parsePlanSource(files.find(f=>f.path===VISUAL)?.content);
 return {...props,sourceRevisionId:job.inputProps.sourceRevisionId,reviewedReleaseId:job.inputProps.reviewedReleaseId,scenePlan:plan};
}
export async function renderDeclarativeScene(job,source,overlay,output,onProgress){
 const inputProps=candidatePlan(job,source,overlay);
 await renderReviewedScene({...job,inputProps},source,source,output,{trustedPlanBundle:true,onProgress});
}
export async function verifyDeclarativeRuntime(source){
 if(!SHA.test(source??''))return {supported:false,reason:'DYNAMIC_COMPILER_NOT_PROVEN'};
 const id='00000000-0000-4000-8000-000000000001';
 // Synthetic metadata-only composition selection in the same scrubbed, UID-dropped trusted renderer.
 // No production queue, model code, credentials, voice or video output.
 const job={compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,
 inputProps:{sourceRevisionId:id,reviewedReleaseId:id,expectedSourceCommit:source,directorCpuApproved:true,previewOnly:false,durationInFrames:1800,scenePlan:syntheticLuxuryArchitecturePlan()}};
 try{await renderReviewedScene(job,source,source,null,{trustedPlanBundle:true,selectOnly:true});await renderReviewedScene({...job,inputProps:{...job.inputProps,scenePlan:syntheticReferenceArchitecturePlan()}},source,source,null,{trustedPlanBundle:true,selectOnly:true});await renderReviewedScene({...job,inputProps:{...job.inputProps,scenePlan:syntheticSimpleProofPlan()}},source,source,null,{trustedPlanBundle:true,selectOnly:true});return {supported:true,reason:'DECLARATIVE_RUNTIME_PROVEN'};}
 catch{return {supported:false,reason:'DYNAMIC_COMPILER_NOT_PROVEN'};}
}

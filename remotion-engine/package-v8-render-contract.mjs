import {createHash} from 'node:crypto';
import {validateShot04Job} from './ep0072-shot04-worker.mjs';
import {validatePlan} from './scene-plan-schema.mjs';
import {validatePackageV8Graph} from './package-v8-graph.mjs';
const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const ORIGIN='18fb8b32-b538-40c9-bc83-fb8c79680129';
const keys=['universalVersionId','universalStreamId','universalReviewRunId','universalGraphJson','universalGraphSha256','universalTimingJson','universalTimingSha256','universalCpuApproved','universalPackageOriginRenderId','universalPackagePlanJson','universalPackagePlanSha256'];
const fail=()=>{throw Error('PACKAGE_V8_EXACT_GRAPH_RECEIPT_REQUIRED')};
const require=ok=>{if(!ok)fail()};
export const hasPackageGraph=p=>Object.keys(p??{}).some(k=>k.startsWith('universalPackage'));
function parse(raw,digest,max){
 require(typeof raw==='string'&&Buffer.byteLength(raw)<=max&&/^[a-f0-9]{64}$/.test(digest)&&createHash('sha256').update(raw).digest('hex')===digest);
 return JSON.parse(raw);
}
export function validatePackageGraphJob(job,source,ownerSource){
 const p=job.inputProps,frames=validateShot04Job(job,p,source);
 require(source===ownerSource&&keys.every(k=>Object.hasOwn(p,k))&&Object.keys(p).filter(k=>k.startsWith('universal')).every(k=>keys.includes(k)));
 require(!['sourceRevisionId','reviewedReleaseId','dynamicSceneCommit','dynamicRuntimeCommit','dynamicCandidateSha256'].some(k=>Object.hasOwn(p,k))&&!Object.hasOwn(job,'dynamicCandidateJson'));
 require([p.universalVersionId,p.universalStreamId,p.universalReviewRunId].every(v=>UUID.test(v))&&p.universalCpuApproved===true&&p.universalPackageOriginRenderId===ORIGIN);
 const plan=validatePlan(parse(p.universalPackagePlanJson,p.universalPackagePlanSha256,32768));
 require(plan.version===8&&plan.resultWidth===360);
 const rawGraph=parse(p.universalGraphJson,p.universalGraphSha256,262144);
 const verified=validatePackageV8Graph(rawGraph,plan,p.cueFrames,frames);
 const g=verified.graph;
 require(g.version===p.universalVersionId&&g.shot===p.universalStreamId&&g.voiceSha256===p.audioSha256&&UUID.test(g.parentVersion??''));
 const cues=parse(p.universalTimingJson,p.universalTimingSha256,32768);
 require(Array.isArray(cues)&&cues.length===verified.cues.length&&cues.every((c,i)=>c&&Object.keys(c).length===4&&c.beatId===verified.cues[i].id&&c.startFrame===verified.cues[i].startFrame&&c.endFrame===verified.cues[i].endFrame+1&&typeof c.anchor==='string'&&c.anchor.length>0&&c.anchor.length<=200));
 return {plan,graph:g};
}

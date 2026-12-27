import {parseUniversalGraph} from './universal-scene-graph.mjs';
import {approvedAsset} from './universal-scene-assets.mjs';
import {validatePackageV8Graph,v8Cues} from './package-v8-graph.mjs';
import {validatePlan,syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
export const fields=['universalVersionId','universalStreamId','universalReviewRunId','universalGraphJson','universalGraphSha256','universalTimingJson','universalTimingSha256','universalCpuApproved','universalPackagePlanJson','universalPackagePlanSha256','universalHistoricalRenderId'];
const anchors=['Initial approved visual phase','a private key stays protected inside the chip','verify a signature using the corresponding public key','One terminal can verify many cards without storing their signing secrets.','a fresh challenge from the terminal','an old response','Authenticity and confidentiality are different jobs.'];
const require=ok=>{if(!ok)throw Error('PACKAGE_V8_RENDER_RECEIPT_INVALID')};
const uuid=x=>typeof x==='string'&&UUID.test(x);
const sha=x=>typeof x==='string'&&SHA.test(x);
export const hasPackageGraph=p=>!!p&&Object.keys(p).some(k=>k.startsWith('universal'));
export function decodePackageV8Render(p){
 require(hasPackageGraph(p)&&Object.keys(p).filter(k=>k.startsWith('universal')).length===fields.length&&fields.every(k=>Object.hasOwn(p,k)));
 require(p.episodeKey==='EP0072'&&p.shotKey==='SHOT04'&&p.packageId==='9dac04aa-6177-4a24-8f82-3b76d9242c68'&&p.universalCpuApproved===true&&p.universalHistoricalRenderId==='18fb8b32-b538-40c9-bc83-fb8c79680129');
 require(!Object.hasOwn(p,'sourceRevisionId')&&!Object.hasOwn(p,'reviewedReleaseId')&&!Object.keys(p).some(k=>k.startsWith('dynamic')));
 require([p.universalVersionId,p.universalStreamId,p.universalReviewRunId,p.voiceTakeId].every(uuid)&&[p.audioSha256,p.universalGraphSha256,p.universalTimingSha256,p.universalPackagePlanSha256].every(sha));
 require(typeof p.universalPackagePlanJson==='string'&&p.universalPackagePlanJson.length<=16384&&typeof p.universalTimingJson==='string'&&p.universalTimingJson.length<=32768);
 const plan=validatePlan(JSON.parse(p.universalPackagePlanJson)),expected=validatePlan({...syntheticSimpleProofPlan(),resultWidth:360});
 const canonical=x=>Array.isArray(x)?x.map(canonical):x&&typeof x==='object'?Object.fromEntries(Object.keys(x).sort().map(k=>[k,canonical(x[k])])):x;
 require(JSON.stringify(canonical(plan))===JSON.stringify(canonical(expected)));
 const graph=parseUniversalGraph(p.universalGraphJson,approvedAsset);
 require(graph.version===p.universalVersionId&&graph.shot===p.universalStreamId&&uuid(graph.parentVersion)&&graph.voiceSha256===p.audioSha256&&graph.frames===p.durationInFrames&&graph.nodes.some(n=>['container','text','asset'].includes(n.kind)));
 const timing=JSON.parse(p.universalTimingJson),cues=v8Cues(p.cueFrames,p.durationInFrames);
 require(Array.isArray(timing)&&timing.length===cues.length&&timing.every((c,i)=>c&&Object.keys(c).length===4&&c.beatId===cues[i].id&&c.anchor===anchors[i]&&c.startFrame===cues[i].startFrame&&c.endFrame===cues[i].endFrame+1));
 return {plan,graph:validatePackageV8Graph(graph,plan,p.cueFrames,p.durationInFrames).graph};
}
export function verifyPackageV8Render(p,digest){
 const result=decodePackageV8Render(p);
 for(const [json,hash] of [['universalGraphJson','universalGraphSha256'],['universalTimingJson','universalTimingSha256'],['universalPackagePlanJson','universalPackagePlanSha256']])require(digest(p[json])===p[hash]);
 return result;
}

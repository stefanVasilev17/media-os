import {compileMotionScene,type SceneSpec} from '../cinematic-motion/timeline.ts';
type Binding={packageId:string;jobId:string;episodeKey:string;shotKey:string;narrationRevision:number;selectedTakeId:string;measuredAudioSeconds:string;sourceSha256:string;readinessFingerprint:string;assetCatalogSha256:string;motionCatalogSha256:string;motionSourceCommit:string;visualStorySha256:string};
type Reuse={requestedKey:string;assetId:string;resolution:string;sourcePath:string;gitBlobSha:string};
export type ReviewPlan={schemaVersion:string;status:string;binding:Binding;reuse:Reuse[];blockers:string[];reviewNotes:string[];compositionSha256:string;compositionPayloadJson:string;sceneSpec:SceneSpec;providerDispatchEnabled:boolean;productionReleaseAllowed:boolean};
const sha=(x:unknown)=>typeof x==='string'&&/^[a-f0-9]{64}$/.test(x);
const uuid=(x:unknown)=>typeof x==='string'&&/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/i.test(x);
const check=(condition:unknown,message:string)=>{if(!condition)throw Error(message)};
const canonical=(x:unknown):string=>JSON.stringify(x,(_key,v)=>v&&typeof v==='object'&&!Array.isArray(v)?Object.fromEntries(Object.keys(v).sort().map(k=>[k,v[k]])):v);
export function readReviewScene(plan:ReviewPlan):SceneSpec{
 check(plan&&plan.schemaVersion==='mediaos.deterministic-remotion-scene.v1'
   &&plan.status==='REVIEW_ONLY_NATIVE_VALIDATION_REQUIRED'&&plan.providerDispatchEnabled===false&&plan.productionReleaseAllowed===false
   &&Array.isArray(plan.blockers)&&plan.blockers.length===0,'REVIEW_ONLY_PLAN_REQUIRED');
 const b=plan.binding;
 check(b&&uuid(b.packageId)&&uuid(b.jobId)&&uuid(b.selectedTakeId)&&/^EP[0-9]{3,}$/.test(b.episodeKey)
   &&Number(b.episodeKey.slice(2))>=6&&/^SHOT[0-9]{2}$/.test(b.shotKey)
   &&Number.isInteger(b.narrationRevision)&&b.narrationRevision>0
   &&[b.sourceSha256,b.readinessFingerprint,b.assetCatalogSha256,b.motionCatalogSha256,b.visualStorySha256,plan.compositionSha256].every(sha)
   &&b.motionSourceCommit==='c1cbc3d732e72a69e7074d9f5c1ff152a57789b4','INVALID_SCENE_BINDING');
 check(typeof plan.compositionPayloadJson==='string'&&plan.compositionPayloadJson.length<200000,'INVALID_PAYLOAD');
 const payload:unknown=JSON.parse(plan.compositionPayloadJson);
 check(canonical(payload)===canonical([b,plan.reuse,plan.sceneSpec]),'PLAN_PAYLOAD_MISMATCH');
 check(Array.isArray(plan.reuse)&&plan.reuse.length>0&&plan.reuse.length<=100
   &&plan.reuse.every(a=>a.resolution==='CINEMATIC_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW'
    &&/^[a-f0-9]{40}$/.test(a.gitBlobSha)&&['remotion-engine/src/cinematic-v3/PremiumAssets.tsx','remotion-engine/src/cinematic-v4/Asset.tsx'].includes(a.sourcePath)),'UNAPPROVED_ASSET_REUSE');
 const spec=plan.sceneSpec;
 const reused=new Set(plan.reuse.map(a=>a.assetId));
 check(spec&&Array.isArray(spec.nodes)&&new Set(spec.nodes.map(n=>n.assetId)).size===spec.nodes.length
   &&spec.nodes.every(n=>reused.has(n.assetId))&&spec.nodes.length===reused.size,'ASSET_REUSE_MISMATCH');
 const secs=Number(b.measuredAudioSeconds);
 check(typeof b.measuredAudioSeconds==='string'&&/^[0-9]+(?:\.[0-9]+)?$/.test(b.measuredAudioSeconds)&&Number.isFinite(secs)
   &&Math.ceil(secs*30-1e-8)===spec.durationInFrames,'MEASURED_AUDIO_DURATION_MISMATCH');
 compileMotionScene(spec);
 return spec;
}

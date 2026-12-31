import {parseUniversalGraph} from './universal-scene-graph.mjs';
import {projectUniversalFrame} from './universal-scene-projection.mjs';
import {approvedAsset,approvedFlatProfiles,approvedNativeProfiles,EP003_DATABASE} from './universal-scene-assets.mjs';

const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
const fields=['universalVersionId','universalStreamId','universalReviewRunId','universalGraphJson','universalGraphSha256','universalTimingJson','universalTimingSha256','universalCpuApproved'];
const valid=(value)=>{if(!value)throw Error('UNIVERSAL_REVIEWED_RENDER_CONTRACT_INVALID');};
const uuid=value=>typeof value==='string'&&value.length===36&&UUID.test(value);
const sha=value=>typeof value==='string'&&value.length===64&&SHA.test(value);
export const hasUniversalRender=props=>!!props&&Object.keys(props).some(k=>k.startsWith('universal'));
export const isPackageFirstPass=props=>props?.packageFirstPass===true;
// Presence, not truth: a malformed marker must reach the strict validator, never a fallback.
export const hasAuthoredScene=props=>!!props&&Object.hasOwn(props,'authoredScene');

// Semantic validation only: the worker must still obtain its admitted receipt and verify private media.
function verifyPackageFirstPass(props){
 valid(uuid(props.packageId)&&sha(props.sourceSha256)&&sha(props.narrationSha256)
  &&Number.isInteger(props.scriptRevision)&&props.scriptRevision>0
  &&Number.isInteger(props.voiceBytes)&&props.voiceBytes>0&&props.voiceBytes<=25165824
  &&props.directorCpuApproved===true&&props.previewOnly===false
  &&Array.isArray(props.nativeBeats)&&props.nativeBeats.length===0
  &&Number.isInteger(props.audioFrames)&&props.audioFrames>0
  &&props.durationInFrames===props.audioFrames+props.audioOffsetFrames
  &&props.durationInFrames<=108000);
 const first=props.shotKey==='SHOT01';
 valid(props.audioOffsetFrames===(first?0:54));
 const predecessor=['previousRenderId','previousVideoSha256','previousVideoBytes','previousFrameCount','previousLastEncodedFrame'];
 if(first)valid(predecessor.every(k=>!Object.hasOwn(props,k))&&!Object.hasOwn(props,'previousLastFrameDataUri'));
 else valid(uuid(props.previousRenderId)&&sha(props.previousVideoSha256)
  &&Number.isInteger(props.previousVideoBytes)&&props.previousVideoBytes>0&&props.previousVideoBytes<=536870912
  &&Number.isInteger(props.previousFrameCount)&&props.previousFrameCount>0&&props.previousFrameCount<=108000
  &&props.previousLastEncodedFrame===props.previousFrameCount-1);
}

/** Independent static bounds over all animation keyframes. Do not iterate every frame. */
function verifyWorldBounds(graph){
 const byId=new Map(graph.nodes.map(n=>[n.id,n]));
 const maxima=new Map();
 for(const n of graph.nodes)if(n.kind==='animation'){
  const p=n.properties,t=byId.get(p.target),base=t.properties[p.property]??(['scale','zoom','opacity'].includes(p.property)?1:0);
  const max=Math.max(Math.abs(base),...p.keyframes.map(k=>Math.abs(k.value)));
  if(!maxima.has(t.id))maxima.set(t.id,new Map());
  maxima.get(t.id).set(p.property,max);
 }
 for(const n of graph.nodes)if(['group','container','text','asset'].includes(n.kind)){
  let cursor=n,chain=[];
  while(cursor){chain.push(cursor);valid(chain.length<=17);cursor=byId.get(cursor.parent);}
  let scale=1,translation=0;
  for(const node of chain.reverse()){
   const p=node.properties,m=maxima.get(node.id);
   translation+=scale*Math.hypot(m?.get('x')??Math.abs(p.x??0),m?.get('y')??Math.abs(p.y??0));
   scale*=m?.get('scale')??p.scale??1;
   valid(Number.isFinite(scale)&&Number.isFinite(translation)&&scale<=100&&translation<=32768);
  }
 }
}
/** Browser-safe semantic validation. Worker separately checks exact SHA-256 bytes;
 * the database separately checks current version, independent review and Director consent. */
export function decodeUniversalRender(props){
 valid(hasUniversalRender(props)&&Object.keys(props).filter(k=>k.startsWith('universal')).length===fields.length&&fields.every(k=>Object.hasOwn(props,k)));
 valid(props.universalCpuApproved===true&&props.packageSceneRevision!==true&&!Object.hasOwn(props,'sourceRevisionId')&&!Object.hasOwn(props,'reviewedReleaseId'));
 valid(!Object.keys(props).some(k=>k.startsWith('dynamic')));
 const firstPass=isPackageFirstPass(props);
 valid(!Object.hasOwn(props,'packageFirstPass')||firstPass);
 valid(typeof props.episodeKey==='string'&&(firstPass?/^EP[0-9]{3,}$/.test(props.episodeKey):/^EP[0-9]{3}$/.test(props.episodeKey)&&Number(props.episodeKey.slice(2))>=9));
 if(firstPass)verifyPackageFirstPass(props);
 valid(typeof props.shotKey==='string'&&/^SHOT(?:0[1-9]|[1-9][0-9])$/.test(props.shotKey)&&props.workspaceShotKey==='SHOT '+props.shotKey.slice(4));
 valid(uuid(props.universalVersionId)&&uuid(props.universalStreamId)&&uuid(props.universalReviewRunId)&&uuid(props.voiceTakeId)&&sha(props.audioSha256)&&sha(props.universalGraphSha256)&&sha(props.universalTimingSha256));
 // Only explicit existing approval plus a verified adapter may enter the reviewed graph.
 const graph=parseUniversalGraph(props.universalGraphJson,approvedAsset);
 valid(graph.version===props.universalVersionId&&graph.shot===props.universalStreamId&&uuid(graph.parentVersion)
   &&graph.voiceSha256===props.audioSha256&&graph.frames===props.durationInFrames
   &&graph.nodes.some(n=>['container','text','asset'].includes(n.kind)));
 valid(typeof props.universalTimingJson==='string'&&new TextEncoder().encode(props.universalTimingJson).byteLength<=32768);
 let raw;try{raw=JSON.parse(props.universalTimingJson);}catch{valid(false);}
 valid(Array.isArray(raw)&&raw.length>0&&raw.length<=(firstPass?40:24)&&Array.isArray(props.verifiedCues)&&props.verifiedCues.length===raw.length);
 let next=-1;
 const cues=raw.map((cue,i)=>{
  const other=props.verifiedCues[i];
  valid(cue&&other&&Object.keys(cue).length===4&&Object.keys(other).length===4
   &&cue.beatId==='beat-'+(i+1)&&typeof cue.anchor==='string'&&cue.anchor.trim().length>0&&cue.anchor.length<=(firstPass?400:200)
   &&['beatId','anchor','startFrame','endFrame'].every(k=>Object.hasOwn(cue,k)&&Object.hasOwn(other,k)&&cue[k]===other[k])
   &&Number.isInteger(cue.startFrame)&&Number.isInteger(cue.endFrame)&&cue.startFrame>=(firstPass?props.audioOffsetFrames:0)&&cue.endFrame>cue.startFrame&&cue.endFrame<=graph.frames
   &&(next<0||next===cue.startFrame));
  next=cue.endFrame;
  return {id:cue.beatId,startFrame:cue.startFrame,endFrame:cue.endFrame-1};
 });
 valid(next===graph.frames);
 projectUniversalFrame(graph,0,cues,EP003_DATABASE.id,EP003_DATABASE.blobSha,approvedNativeProfiles,approvedFlatProfiles);
 verifyWorldBounds(graph);
 return {graph,cues};
}

/** Hand-written scene compiled into this worker. Same voice, cue, predecessor and CPU contract as a
 * reviewed graph, but the picture is unrestricted Remotion/Three.js source pinned by commit. */
export function verifyAuthoredScene(props,sceneKeys){
 valid(props?.authoredScene===true&&isPackageFirstPass(props)&&!hasUniversalRender(props)
  &&props.packageSceneRevision!==true&&!Object.hasOwn(props,'sourceRevisionId')&&!Object.hasOwn(props,'reviewedReleaseId')
  &&!Object.keys(props).some(k=>k.startsWith('dynamic')));
 valid(typeof props.episodeKey==='string'&&/^EP[0-9]{3,}$/.test(props.episodeKey)
  &&typeof props.shotKey==='string'&&/^SHOT(?:0[1-9]|[1-9][0-9])$/.test(props.shotKey)
  &&props.workspaceShotKey==='SHOT '+props.shotKey.slice(4));
 verifyPackageFirstPass(props);
 valid(uuid(props.voiceTakeId)&&sha(props.audioSha256));
 const cues=props.verifiedCues;
 valid(Array.isArray(cues)&&cues.length>0&&cues.length<=40&&cues[0].startFrame>=props.audioOffsetFrames);
 cues.forEach((cue,i)=>valid(cue&&cue.beatId==='beat-'+(i+1)&&typeof cue.anchor==='string'&&cue.anchor.trim().length>0
  &&Number.isInteger(cue.startFrame)&&Number.isInteger(cue.endFrame)&&cue.endFrame>cue.startFrame
  &&cue.endFrame===(cues[i+1]?.startFrame??props.durationInFrames)));
 const key=props.episodeKey+'-'+props.shotKey;
 if(!sceneKeys.includes(key))throw Error('AUTHORED_SCENE_NOT_BUILT_FOR_THIS_WORKER_'+key);
 return key;
}

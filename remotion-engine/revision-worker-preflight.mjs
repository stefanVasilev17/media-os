import {FACTORY_REVISION_SHOT, revisionTimeline} from './src/factory/revision-shot-contract.mjs';
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import {hasUniversalRender,decodeUniversalRender,isPackageFirstPass,hasAuthoredScene,verifyAuthoredScene} from './universal-scene-render-contract.mjs';

// Written by `npm run generate:factory` in the same build as the scene bundle.
const bundledSceneKeys=()=>JSON.parse(readFileSync(new URL('./factory-scenes.json',import.meta.url),'utf8')).sceneKeys;

export function validateRevisionRenderJob(job, sourceCommit, sceneKeys=bundledSceneKeys) {
  if (job.compositionId !== FACTORY_REVISION_SHOT) throw Error('FACTORY_REVISION_COMPOSITION_REQUIRED');
  const props = job.inputProps;
  if (!/^[a-f0-9]{40}$/.test(sourceCommit) || props?.expectedSourceCommit !== sourceCommit) {
    throw Error('FACTORY_REVISION_WORKER_SHA_NOT_PINNED');
  }
  if (job.width !== 1920 || job.height !== 1080 || job.fps !== 30) {
    throw Error('FACTORY_REVISION_REQUIRES_1920X1080_30FPS');
  }
  if (job.durationInFrames !== props.durationInFrames) throw Error('FACTORY_REVISION_FRAME_MISMATCH');
  if(props.packageSceneRevision===true){
    const sha=/^[a-f0-9]{64}$/;
    const uuid=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
    if(!uuid.test(props.previousRenderId??'')||!uuid.test(props.voiceTakeId??'')||
       !sha.test(props.previousVideoSha256??'')||!sha.test(props.audioSha256??'')||!sha.test(props.inputFingerprint??'')||
       props.previousSourceCommit!=='b20d9386b269049c673ac2051236d3ccc13f55f8'||
       !Number.isInteger(props.previousFrameCount)||props.previousFrameCount<600||props.previousFrameCount>9000||
       props.previousLastEncodedFrame!==props.previousFrameCount-1||props.directorCpuApproved!==true||props.previewOnly!==false)
      throw Error('PACKAGE_REVISION_SIGNED_INPUTS_REQUIRED');
    if(props.previousLastFrameDataUri!==undefined)throw Error('PACKAGE_REVISION_PREDECESSOR_MUST_BE_WORKER_DERIVED');
  }
  if(isPackageFirstPass(props)){
    if(Object.hasOwn(props,'previousLastFrameDataUri'))throw Error('PACKAGE_FIRST_PASS_PREDECESSOR_MUST_BE_WORKER_DERIVED');
    if(hasAuthoredScene(props))verifyAuthoredScene(props,sceneKeys());
    else if(!hasUniversalRender(props))throw Error('PACKAGE_FIRST_PASS_REVIEWED_GRAPH_REQUIRED');
    if(!Number.isInteger(props.maximumFrames)||props.maximumFrames<job.durationInFrames||props.maximumFrames>9054)throw Error('PACKAGE_FIRST_PASS_CPU_BOUND_REQUIRED');
  }else revisionTimeline(props);
  if(hasUniversalRender(props)){
    decodeUniversalRender(props);
    const digest=raw=>createHash('sha256').update(raw,'utf8').digest('hex');
    if(digest(props.universalGraphJson)!==props.universalGraphSha256||digest(props.universalTimingJson)!==props.universalTimingSha256)
      throw Error('UNIVERSAL_REVIEWED_RENDER_DIGEST_MISMATCH');
  }
  return true;
}

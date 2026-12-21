import {FACTORY_REVISION_SHOT, revisionTimeline} from './src/factory/revision-shot-contract.mjs';

export function validateRevisionRenderJob(job, sourceCommit) {
  if (job.compositionId !== FACTORY_REVISION_SHOT) throw Error('FACTORY_REVISION_COMPOSITION_REQUIRED');
  const props = job.inputProps;
  if (!/^[a-f0-9]{40}$/.test(sourceCommit) || props?.expectedSourceCommit !== sourceCommit) {
    throw Error('FACTORY_REVISION_WORKER_SHA_NOT_PINNED');
  }
  if (job.width !== 1920 || job.height !== 1080 || job.fps !== 30) {
    throw Error('FACTORY_REVISION_REQUIRES_1920X1080_30FPS');
  }
  if (job.durationInFrames !== props.durationInFrames) throw Error('FACTORY_REVISION_FRAME_MISMATCH');
  revisionTimeline(props);
  return true;
}

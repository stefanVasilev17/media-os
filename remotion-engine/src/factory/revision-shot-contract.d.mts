export const FACTORY_REVISION_SHOT: 'AT-FACTORY-REVISION-SHOT';

import type {ModelId, AssetState} from '../cinematic-v4/geometry';
export const PREMIUM_SHAPES: readonly string[];
export function isPremiumShape(shape: unknown): shape is ModelId;

export type RevisionObject = {
  shape: 'box' | 'cylinder' | 'sphere' | ModelId;
  x: number;
  y: number;
  z: number;
  color: string;
  state?: AssetState | null;
  scale?: number | null;
  yaw?: number | null;
};
export type RevisionCue = {beatId: string; anchor: string; startFrame: number; endFrame: number};
export type NativeBeat = {anchor: string; objects: RevisionObject[]; cameraZoom?: number | null};
export type RevisionShotProps = {
  episodeKey: string;
  packageSceneRevision?: boolean;
  packageFirstPass?: boolean;
  authoredScene?: boolean;
  audioOffsetFrames?: number;
  packageId?: string;
  sourceSha256?: string;
  previousLastFrameDataUri?: string;
  shotKey: string;
  durationInFrames: number;
  verifiedCues: RevisionCue[];
  nativeBeats: NativeBeat[];
  universalVersionId?:string;
  universalStreamId?:string;
  universalReviewRunId?:string;
  universalGraphJson?:string;
  universalGraphSha256?:string;
  universalTimingJson?:string;
  universalTimingSha256?:string;
  universalCpuApproved?:boolean;
};
export type TimedBeat = NativeBeat & {startFrame: number; endFrame: number};
export function revisionTimeline(props: unknown): TimedBeat[];
export function revisionBeatAtFrame(timeline: TimedBeat[], frame: number): {beat: TimedBeat; scale: number; phase: number; zoom: number} | null;

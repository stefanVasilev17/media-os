export const FACTORY_REVISION_SHOT: 'AT-FACTORY-REVISION-SHOT';

export type RevisionObject = {
  shape: 'box' | 'cylinder' | 'sphere';
  x: number;
  y: number;
  z: number;
  color: string;
};
export type RevisionCue = {beatId: string; anchor: string; startFrame: number; endFrame: number};
export type NativeBeat = {anchor: string; objects: RevisionObject[]};
export type RevisionShotProps = {
  episodeKey: string;
  shotKey: string;
  durationInFrames: number;
  verifiedCues: RevisionCue[];
  nativeBeats: NativeBeat[];
};
export type TimedBeat = NativeBeat & {startFrame: number; endFrame: number};
export function revisionTimeline(props: unknown): TimedBeat[];
export function revisionBeatAtFrame(timeline: TimedBeat[], frame: number): {beat: TimedBeat; scale: number} | null;

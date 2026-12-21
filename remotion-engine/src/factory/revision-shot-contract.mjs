export const FACTORY_REVISION_SHOT = 'AT-FACTORY-REVISION-SHOT';

const hasText = (value) => typeof value === 'string' && value.trim().length > 0;

// Match geometry to selected-voice cues by the exact anchor, not by array index.
// For repeated phrases, pair occurrences in chronological cue order with authored beat order.
export function revisionTimeline(props) {
  if (typeof props?.episodeKey !== 'string' || !/^EP[0-9]{3}$/.test(props.episodeKey)
      || Number(props.episodeKey.slice(2)) < 9
      || typeof props.shotKey !== 'string' || !/^SHOT(?:0[1-9]|[1-9][0-9])$/.test(props.shotKey)) {
    throw Error('FACTORY_REVISION_EPISODE_OR_SHOT_INVALID');
  }
  const {durationInFrames, verifiedCues, nativeBeats} = props;
  if (!Number.isInteger(durationInFrames) || durationInFrames < 1 || durationInFrames > 108000
      || !Array.isArray(verifiedCues) || !verifiedCues.length
      || !Array.isArray(nativeBeats) || !nativeBeats.length) {
    throw Error('FACTORY_REVISION_DURATION_OR_BEATS_INVALID');
  }

  const cuesByAnchor = new Map();
  for (const cue of verifiedCues) {
    if (!hasText(cue?.beatId) || !hasText(cue.anchor)
        || !Number.isInteger(cue.startFrame) || !Number.isInteger(cue.endFrame)
        || cue.startFrame < 0 || cue.endFrame <= cue.startFrame || cue.endFrame > durationInFrames) {
      throw Error('FACTORY_REVISION_CUE_INVALID');
    }
    if (!cuesByAnchor.has(cue.anchor)) cuesByAnchor.set(cue.anchor, []);
    cuesByAnchor.get(cue.anchor).push(cue);
  }
  for (const cues of cuesByAnchor.values()) cues.sort((a, b) => a.startFrame - b.startFrame);

  const usedByAnchor = new Map();
  const timeline = nativeBeats.map((beat) => {
    if (!hasText(beat?.anchor) || !Array.isArray(beat.objects) || !beat.objects.length) {
      throw Error('FACTORY_REVISION_NATIVE_BEAT_INVALID');
    }
    for (const object of beat.objects) {
      if (!['box', 'cylinder', 'sphere'].includes(object?.shape)
          || ![object.x, object.y, object.z].every(Number.isFinite)
          || typeof object.color !== 'string' || !/^#(?:[0-9a-f]{3}|[0-9a-f]{6})$/i.test(object.color)) {
        throw Error('FACTORY_REVISION_NATIVE_OBJECT_INVALID');
      }
    }
    const index = usedByAnchor.get(beat.anchor) ?? 0;
    const cue = cuesByAnchor.get(beat.anchor)?.[index];
    if (!cue) throw Error('FACTORY_REVISION_NATIVE_BEAT_MISSING_VERIFIED_CUE');
    usedByAnchor.set(beat.anchor, index + 1);
    return {...beat, startFrame: cue.startFrame, endFrame: cue.endFrame};
  }).sort((a, b) => a.startFrame - b.startFrame);

  for (const [anchor, count] of usedByAnchor) {
    if (cuesByAnchor.get(anchor).length !== count) throw Error('FACTORY_REVISION_CUE_AMBIGUOUS');
  }
  if (timeline.some((beat, i) => beat.startFrame === timeline[i - 1]?.startFrame)) {
    throw Error('FACTORY_REVISION_CUE_AMBIGUOUS');
  }
  return timeline;
}

// Never reveal geometry before its spoken anchor. Hold through pauses until the next cue.
export function revisionBeatAtFrame(timeline, frame) {
  let beat;
  for (const entry of timeline) {
    if (entry.startFrame > frame) break;
    beat = entry;
  }
  if (!beat) return null;
  const rise = Math.max(1, Math.min(12, beat.endFrame - beat.startFrame - 1));
  const t = Math.min(1, (frame - beat.startFrame) / rise);
  return {beat, scale: 0.83 + 0.17 * (1 - (1 - t) ** 3)};
}

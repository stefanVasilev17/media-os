export const FACTORY_REVISION_SHOT = 'AT-FACTORY-REVISION-SHOT';

export const PREMIUM_SHAPES = Object.freeze([
  'enterprise-server@4', 'network-gateway@4', 'traffic-router@4', 'database@1', 'memory-cache@1', 'message-broker@1', 'object-storage@1', 'dns-resolver@1', 'network-firewall@1', 'rate-limiter@1', 'circuit-breaker@1', 'scheduler@1', 'identity-provider@1', 'credential-vault@1', 'payment-terminal@1', 'payment-card@1', 'bank-issuer@1', 'transaction-ledger@1', 'risk-engine@1', 'monitoring-dashboard@1', 'container-orchestrator@1'
]);
export const isPremiumShape = (shape) => PREMIUM_SHAPES.includes(shape);
const optionalBound = (value, min, max) => value == null || (Number.isFinite(value) && value >= min && value <= max);
const onlyKeys = (obj, allowed) => obj != null && typeof obj === 'object' && !Array.isArray(obj) && Object.keys(obj).every(k => allowed.includes(k));
const hasText = (value) => typeof value === 'string' && value.trim().length > 0;

// Match geometry to selected-voice cues by the exact anchor, not by array index.
// For repeated phrases, pair occurrences in chronological cue order with authored beat order.
export function revisionTimeline(props) {
  const packageRsa = props?.packageSceneRevision === true && props.episodeKey === 'EP007' && props.shotKey === 'SHOT06'
    && /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/.test(props.packageId ?? '')
    && props.sourceSha256 === '7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
  const nativeEpisode = typeof props?.episodeKey === 'string' && /^EP[0-9]{3}$/.test(props.episodeKey)
    && Number(props.episodeKey.slice(2)) >= 9 && props.packageSceneRevision !== true;
  if ((!nativeEpisode && !packageRsa)
      || typeof props.shotKey !== 'string' || !/^SHOT(?:0[1-9]|[1-9][0-9])$/.test(props.shotKey)) {
    throw Error('FACTORY_REVISION_EPISODE_OR_SHOT_INVALID');
  }
  const {durationInFrames, verifiedCues, nativeBeats} = props;
  if (!Number.isInteger(durationInFrames) || durationInFrames < 1 || durationInFrames > 108000
      || !Array.isArray(verifiedCues) || !verifiedCues.length
      || !Array.isArray(nativeBeats) || !nativeBeats.length || nativeBeats.length > 24) {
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
    if (!onlyKeys(beat, ['anchor','objects','cameraZoom']) || !hasText(beat?.anchor) || !Array.isArray(beat.objects) || !beat.objects.length || beat.objects.length > 12 || !optionalBound(beat.cameraZoom, 1, 1.08)) {
      throw Error('FACTORY_REVISION_NATIVE_BEAT_INVALID');
    }
    for (const object of beat.objects) {
      const premium = isPremiumShape(object?.shape);
      if (!onlyKeys(object, ['shape','x','y','z','color','state','scale','yaw']) || (!premium && !['box', 'cylinder', 'sphere'].includes(object?.shape))
          || ![object.x, object.y, object.z].every(v => Number.isFinite(v) && Math.abs(v) <= 5)
          || !optionalBound(object.scale, .25, .9) || !optionalBound(object.yaw, -Math.PI, Math.PI)
          || (object.state != null && !['quiet','active','success','waiting','failure'].includes(object.state))
          || (!premium && [object.state, object.scale, object.yaw].some(v => v != null))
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
  const index = timeline.indexOf(beat);
  const previousZoom = timeline[index - 1]?.cameraZoom ?? 1;
  const zoom = previousZoom + ((beat.cameraZoom ?? 1) - previousZoom) * (1 - (1 - t) ** 3);
  return {beat, zoom, phase: Math.max(0, Math.min(1, (frame - beat.startFrame) / Math.max(1, beat.endFrame - beat.startFrame))), scale: 0.83 + 0.17 * (1 - (1 - t) ** 3)};
}

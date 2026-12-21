import React, {useMemo} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {AbsoluteFill, useCurrentFrame, useVideoConfig} from 'remotion';
import {Box3, OrthographicCamera, Vector3} from 'three';
import {revisionBeatAtFrame, revisionTimeline} from './revision-shot-contract.mjs';
import type {RevisionObject, RevisionShotProps, TimedBeat} from './revision-shot-contract.mjs';

// Preserve the established premium background without pulling the legacy component tree into this composition.
const AT_PREMIUM_BACKGROUND = 'radial-gradient(ellipse at 24% 43%,#0B2634 0%,#04131E 25%,#000911 57%,#00060B 100%)';

export const revisionDefaultProps: RevisionShotProps = {
  episodeKey: 'EP009', shotKey: 'SHOT01', durationInFrames: 90,
  verifiedCues: [
    {beatId: 'preview-1', anchor: 'input', startFrame: 0, endFrame: 28},
    {beatId: 'preview-2', anchor: 'storage', startFrame: 30, endFrame: 65},
  ],
  nativeBeats: [
    {anchor: 'input', objects: [{shape: 'box', x: -1.2, y: 0, z: 0, color: '#27DCE7'}]},
    {anchor: 'storage', objects: [
      {shape: 'cylinder', x: 0, y: 0, z: 0, color: '#20E6E7'},
      {shape: 'sphere', x: 1.7, y: 0.3, z: 0.2, color: '#FFD078'},
    ]},
  ],
};

// Frame the complete authored layout once; identical coordinates stay aligned across cue changes.
function frameWorld(timeline: TimedBeat[], aspect: number) {
  const bounds = new Box3();
  const points = timeline.flatMap((beat) => beat.objects.map(({x, y, z}) => new Vector3(x, y, z)));
  bounds.setFromPoints(points);
  const center = bounds.getCenter(new Vector3());
  const direction = new Vector3(4, 3, 8).normalize();
  const right = new Vector3(0, 1, 0).cross(direction).normalize();
  const up = direction.clone().cross(right);
  let horizontal = 0, vertical = 0, depth = 0;
  for (const point of points) {
    const offset = point.sub(center);
    horizontal = Math.max(horizontal, Math.abs(offset.dot(right)));
    vertical = Math.max(vertical, Math.abs(offset.dot(up)));
    depth = Math.max(depth, Math.abs(offset.dot(direction)));
  }
  // The margin includes the unit-size primitives, not just their centers.
  const halfHeight = Math.max(2.3, vertical + 1.2, (horizontal + 1.2) / aspect);
  const distance = depth + 8;
  const camera = new OrthographicCamera(-halfHeight * aspect, halfHeight * aspect,
    halfHeight, -halfHeight, 0.1, distance + depth + 8);
  camera.position.copy(center).addScaledVector(direction, distance);
  camera.lookAt(center);
  return camera;
}

function RevisionMesh({object, scale}: {object: RevisionObject; scale: number}) {
  return <mesh position={[object.x, object.y, object.z]} scale={scale}>
    {object.shape === 'box' ? <boxGeometry args={[1.2, 0.82, 0.95]}/>
      : object.shape === 'cylinder' ? <cylinderGeometry args={[0.55, 0.55, 1.05, 40]}/>
        : <sphereGeometry args={[0.56, 32, 24]}/>}
    <meshStandardMaterial color={object.color} roughness={0.42} metalness={0.18}/>
  </mesh>;
}

export const FactoryRevisionShot: React.FC<RevisionShotProps> = (props) => {
  const frame = useCurrentFrame();
  const {width, height} = useVideoConfig();
  const {episodeKey, shotKey, durationInFrames, verifiedCues, nativeBeats} = props;
  const timeline = useMemo(() => revisionTimeline({episodeKey, shotKey, durationInFrames, verifiedCues, nativeBeats}),
    [episodeKey, shotKey, durationInFrames, verifiedCues, nativeBeats]);
  const camera = useMemo(() => frameWorld(timeline, width / height), [timeline, width, height]);
  const active = revisionBeatAtFrame(timeline, frame);
  return <AbsoluteFill style={{background: AT_PREMIUM_BACKGROUND}}>
    <ThreeCanvas width={width} height={height} camera={camera} orthographic
      gl={{alpha: true, antialias: true}}>
      <hemisphereLight args={['#e6f6ff', '#364955', 1.65]}/>
      <directionalLight position={[3, 5, 7]} intensity={2.2}/>
      <directionalLight position={[-5, 2, -6]} color="#9bd9f9" intensity={1.4}/>
      {active?.beat.objects.map((object, index) =>
        <RevisionMesh key={`${active.beat.startFrame}:${index}`} object={object} scale={active.scale}/>)}
    </ThreeCanvas>
  </AbsoluteFill>;
};

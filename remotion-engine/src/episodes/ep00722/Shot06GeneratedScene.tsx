import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {keys, ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {SHOT03_STORY_END} from './shot03Timing';
import {cover, lens} from './shot04Kit';
import {SHOT04_STORY_END} from './shot04Timing';
import {makeGalaxy} from './shot05Galaxy';
import {SHOT05_STORY_END} from './shot05Timing';
import {makeTrust} from './shot06Cafe';
import {makeLane} from './shot06Lane';
import {CAFE, CAP, DIVE} from './shot06Kit';
import {shot06Clock} from './shot06Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
/** The last image of SHOT05; the lens dives into the gold top of the exposed key. */
const makeDive = (r: T.WebGLRenderer) => {
  const g = makeGalaxy(r), gold = cover(g.scene, 1, 1, null, CAP), end = g.cam(SHOT05_STORY_END); gold.geometry = new T.CircleGeometry(1, 64);
  return {scene: g.scene, cam: (f: number) => keys(Math.max(f, 10), [[10, ...end], [30, -4, 95, -35, 0, 78, -50, 45], [DIVE, 0, 83.4, -49.2, 0, 79, -50, 42]]), update: (f: number, c: T.PerspectiveCamera) => {g.update(SHOT05_STORY_END + f, c); const k = ss(f, 36, DIVE - 1); gold.visible = k > 0; gold.position.copy(lens(c, 0, 0, -1)); gold.quaternion.copy(c.quaternion); gold.scale.setScalar(Math.max(.001, .1 + 1.25 * k)); gold.material.opacity = k; return 0;}};
};
/** One key can be stolen by hand; a method that computes keys takes them all. The cafe terminal still says yes. */
export const Shot06GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot06Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT06 3D world'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = <X,>(make: (q: T.WebGLRenderer) => X) => {let x: X | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), dive: once(makeDive), lane: once(makeLane), trust: once(makeTrust)};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), w = f < DIVE ? e.dive() : f < CAFE ? e.lane() : e.trust(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), n = SHOT03_STORY_END + SHOT04_STORY_END + SHOT05_STORY_END + f;
    const look: Look = {focus, aperture: f < CAFE ? 2 : 4, bloom: .1, exposure: 1.12, flash: 0, flashColor: '#1f5f78', fringe: .012, fade: 1}, N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
    const place = (hit: number) => {e.cam.position.set(p[0] + N(23, 1) * d + Math.sin(f * 2.4) * hit, p[1] + N(29, 2) * d + Math.cos(f * 3.1) * hit, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld();};
    place(0); const quake = w.update(f, e.cam); if (quake > .01) place(quake * focus * .004); e.post.render(w.scene, e.cam, look, n); continueRender(hold);
  }, [f, ready, build, hold]);
  return <AbsoluteFill style={{background: '#000'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{width: 1920, height: 1080}}/>
    {previousLastFrameDataUri && frame < 12 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 12)}}/>}
  </AbsoluteFill>;
};

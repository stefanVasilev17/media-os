import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import {SHOT01_STORY_END, ShotCue} from './shot01Timing';
import {makeTunnel} from './shot01Worlds';
import {makeCity} from './shot02City';
import {shot02Clock} from './shot02Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
const DIVE = 14;
/** The empty Visa card is a window to the bank; one flight follows the question through the city. */
export const Shot02GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot02Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT02 3D world'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = <X,>(make: () => X) => {let v: X | undefined; return () => v ??= make();};
    return {r, post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), tunnel: once(makeTunnel), city: once(() => makeCity(r))};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), look: Look = {focus: 17, aperture: 9, bloom: .12, exposure: 1.12, flash: 0, flashColor: '#1f5f78', fringe: .012, fade: 1};
    let scene: T.Scene, p: number[], n: number, shake = 0;
    if (f < DIVE) { // Same tunnel, same camera, same time as the last frame of SHOT01.
      const w = e.tunnel(), t = SHOT01_STORY_END + f * .42; w.update(t); scene = w.scene; p = w.cam(t); n = t; look.bloom = .2; look.fringe = .05; look.flash = ss(f, 8, DIVE) * 1.9;
    } else {
      const w = e.city(); w.update(f); scene = w.scene; p = w.cam(f); w.light(p[2]); n = f; look.focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]); if (f < 160) look.focus += (p[2] - 58 - look.focus) * (1 - ss(f, 142, 160)); look.aperture = f > 960 ? 7 : 8; look.flash = 1.9 * Math.exp(-(f - DIVE) / 3.2);
      const hit = f - 717; if (hit >= 0) shake = Math.exp(-hit / 6) * .12;
    }
    const N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]) * (f < DIVE ? .004 : .0025);
    e.cam.position.set(p[0] + N(23, 1) * d + Math.sin(n * 2.4) * shake, p[1] + N(29, 2) * d + Math.cos(n * 3.1) * shake, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * (f < DIVE ? .006 : .004));
    e.post.render(scene, e.cam, look, n); continueRender(hold);
  }, [f, ready, build, hold]);
  return <AbsoluteFill style={{background: '#000'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{width: 1920, height: 1080}}/>
    {previousLastFrameDataUri && frame < 6 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - frame / 6}}/>}
  </AbsoluteFill>;
};

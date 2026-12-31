import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {makeBorder} from './shot03Border';
import {SHOT02_STORY_END} from './shot02Timing';
import {shot03Clock} from './shot03Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
/** The card shows its papers at the border; the chain of signatures stands, and falls, like dominoes. */
export const Shot03GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot03Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT03 3D world'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), world: makeBorder(r)};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), w = e.world; w.update(f); const p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]); w.light(p[3]);
    const look: Look = {focus, aperture: 7, bloom: .1, exposure: 1.12, flash: 0, flashColor: '#1f5f78', fringe: .012, fade: 1}, hit = f - 966, shake = hit >= 0 ? Math.exp(-hit / 7) * .16 : 0;
    // Hand-held drift continues from the drift SHOT02 ended with.
    const drift = (n: number, a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, live = ss(f, 10, 50), N = (a: number, b: number) => drift(SHOT02_STORY_END, a, b) * (1 - live) + drift(f, a, b) * live, d = focus * .0025;
    e.cam.position.set(p[0] + N(23, 1) * d + Math.sin(f * 2.4) * shake, p[1] + N(29, 2) * d + Math.cos(f * 3.1) * shake, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004);
    e.post.render(w.scene, e.cam, look, f); continueRender(hold);
  }, [f, ready, build, hold]);
  return <AbsoluteFill style={{background: '#000'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{width: 1920, height: 1080}}/>
    {previousLastFrameDataUri && frame < 12 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 12)}}/>}
  </AbsoluteFill>;
};

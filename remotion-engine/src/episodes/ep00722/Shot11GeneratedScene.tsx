import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {AMB, BAD, OK, TXT} from './shot09Kit';
import {SHOT10_STORY_END} from './shot10Timing';
import {HIT, JOINED, REFUSED, SWAP, WIPE, WIPED, World} from './shot11Kit';
import {makePlug} from './shot11Plug';
import {makeTable} from './shot11Table';
import {shot11Clock} from './shot11Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
const W = 1920, H = 1080, HALF = W / 2, DOORS = 46;
/** Changing one side is not enough: find the old algorithm everywhere, replace it, test the pairs, keep it out. */
export const Shot11GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot11Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), first = useRef<HTMLCanvasElement>(null), second = useRef<HTMLCanvasElement>(null), eng = useRef<(ReturnType<typeof build> | undefined)[]>([]), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT11 3D world'));
  const wipe = ss(f, WIPE, WIPED), edge = wipe * W, showA = wipe < 1, showB = wipe > 0, open = ss(f, 0, DOORS);
  const build = useCallback((c: HTMLCanvasElement, make: (r: T.WebGLRenderer) => World) => {const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), world: make(r)};}, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !first.current || !second.current) return; const n = SHOT10_STORY_END + f, cv = [first.current, second.current];
    [showA, showB].forEach((on, i) => {
      if (!on) return; const e = eng.current[i] ??= build(cv[i], i ? makeTable : makePlug), w = e.world, p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
      const look: Look = {focus, aperture: 1.6, bloom: .1, exposure: 1.3, flash: 0, flashColor: '#1f5f78', fringe: .006, fade: 1};
      e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld(); w.update(f); e.post.render(w.scene, e.cam, look, n);
    }); continueRender(hold);
  }, [f, ready, build, hold, showA, showB]);
  const cap = (t: string, a: number, z: number, color: string) => f < a || f >= z ? null : <div style={{position: 'absolute', left: 0, top: 46, width: W, fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: 56, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b'}}>{t}</div>;
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={first} width={width} height={height} style={{position: 'absolute', width: W, height: H, visibility: showA ? 'visible' : 'hidden'}}/>
    <canvas ref={second} width={width} height={height} style={{position: 'absolute', width: W, height: H, visibility: showB ? 'visible' : 'hidden', clipPath: showA ? `inset(0 ${W - edge}px 0 0)` : undefined}}/>
    {showA && showB && <div style={{position: 'absolute', left: edge - 5, top: 0, width: 10, height: H, background: '#9fe0f0', boxShadow: '0 0 40px #5bbcd6'}}/>}
    {cap('New plug. Old socket.', 48, HIT, TXT)}{cap('It does not fit', HIT + 2, SWAP - 2, BAD)}{cap('Both sides must change', SWAP + 4, JOINED - 4, TXT)}{cap('Connected', JOINED, WIPE, OK)}
    {cap('Where is the old RSA?', 324, 378, TXT)}{cap('Find it everywhere', 384, 500, AMB)}{cap('Update it, or replace it', 506, 598, TXT)}{cap('Test every pair', 604, 714, OK)}{cap('All of them, together', 720, 790, TXT)}{cap('Secure paths open', 794, REFUSED - 8, OK)}{cap('The old RSA stays out', REFUSED + 2, 9999, BAD)}
    {previousLastFrameDataUri && open < 1 && [0, 1].map(i => <div key={i} style={{position: 'absolute', left: i * HALF + (i ? 1 : -1) * HALF * 1.03 * open, top: 0, width: HALF, height: H, overflow: 'hidden', boxShadow: open > 0 ? '0 0 60px #02060b' : undefined}}><Img src={previousLastFrameDataUri} style={{position: 'absolute', left: -i * HALF, top: 0, width: W, height: H, maxWidth: 'none'}}/></div>)}
  </AbsoluteFill>;
};

import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {AMB, BAD, NAVY, OK, TXT} from './shot09Kit';
import {SHOT11_STORY_END} from './shot11Timing';
import {makeCoffee} from './shot12Cafe';
import type {World} from './shot12Kit';
import {makeMachine, makePair} from './shot12Machine';
import {makeShops} from './shot12Shops';
import {APPROVED, CAFE, CRISIS, CURVE, DSA, FAIL, HOME, KEM, PAIR, SHOPS, shot12Clock, STOPPED} from './shot12Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
const W = 1920, H = 1080, LIFT = 46, CUTS = [SHOPS, CAFE, PAIR, HOME], MAKE = [makeMachine, makeShops, makeCoffee, makePair];
/** The finale: change the mathematics, prepare before the crisis, and return to the first coffee. */
export const Shot12GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot12Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT12 3D world'));
  const which = f < SHOPS ? 0 : f < CAFE ? 1 : f < PAIR ? 2 : f < HOME ? 3 : 2, lift = ss(f, 0, LIFT);
  // Every cut goes through a dark blue screen: in through one display, out of the next.
  const dip = CUTS.reduce((q, c) => Math.max(q, f < c ? ss(f, c - 9, c - 1) : 1 - ss(f, c, c + 9)), 0);
  const shade = Math.max(ss(f, KEM - 4, KEM + 18) * (1 - ss(f, 508, 520)), ss(f, 584, 604) * (1 - ss(f, 896, 912)));
  const build = useCallback((c: HTMLCanvasElement) => {const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; return {r, post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), worlds: [] as (World | undefined)[]};}, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), n = SHOT11_STORY_END + f, w = e.worlds[which] ??= MAKE[which](e.r), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
    const look: Look = {focus, aperture: w.ap, bloom: .1, exposure: 1.3, flash: 0, flashColor: '#1f5f78', fringe: .006, fade: 1};
    e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld(); w.update(f); e.post.render(w.scene, e.cam, look, n); continueRender(hold);
  }, [f, ready, build, hold, which]);
  const cap = (t: string, a: number, z: number, color: string) => f < a || f >= z ? null : <div style={{position: 'absolute', left: 0, top: 46, width: W, fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: 56, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b'}}>{t}</div>;
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{position: 'absolute', width: W, height: H}}/>
    {dip > 0 && <div style={{position: 'absolute', inset: 0, background: NAVY, opacity: dip}}/>}
    {shade > 0 && <div style={{position: 'absolute', left: 0, top: 0, width: W, height: 230, opacity: shade, background: 'linear-gradient(#02060b 42%, #02060bcc 66%, #02060b00)'}}/>}
    {cap('Take the old part out', 86, 130, AMB)}{cap('Put a new one in', 136, 204, TXT)}{cap('Crypto agility', 213, 280, OK)}{cap('Two new standards', 288, 344, TXT)}{cap('Both sides get the same secret', KEM + 22, DSA - 6, OK)}{cap('A signature proves who sent it', DSA + 22, 512, OK)}{cap('Two parts, two jobs', 518, 562, TXT)}
    {cap('If a capable quantum computer arrives', 588, 688, TXT)}{cap('Elliptic curves could fall too', CURVE - 4, 786, BAD)}{cap('RSA to ECC is not a quantum fix', 796, 902, AMB)}{cap('It takes different math', 918, SHOPS - 8, OK)}
    {cap('One shop prepares early', SHOPS + 10, CRISIS - 6, OK)}{cap('RSA breaks', CRISIS, CRISIS + 26, BAD)}{cap('Prepared: open. Not prepared: closed.', CRISIS + 30, CAFE - 8, TXT)}
    {cap('Could Visa survive?', CAFE + 10, 1136, TXT)}{cap('Potentially, yes', 1142, 1188, OK)}{cap('Your coffee: approved', APPROVED, 1300, OK)}{cap('Only if the rest still holds', 1308, 1396, TXT)}{cap('Other payments might stop', 1414, PAIR - 10, BAD)}
    {cap('Same old math in both', PAIR + 18, FAIL - 8, TXT)}{cap('The math fails', FAIL, 1692, BAD)}{cap('Only one can replace it', 1700, HOME - 8, OK)}{cap('Built to change', HOME + 16, 9999, TXT)}
    {previousLastFrameDataUri && lift < 1 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', left: 0, top: -lift * H * 1.04, width: W, height: H, maxWidth: 'none', boxShadow: lift > 0 ? '0 0 60px #02060b' : undefined}}/>}
  </AbsoluteFill>;
};

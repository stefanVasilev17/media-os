import React, {useEffect, useMemo, useState} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {AbsoluteFill, continueRender, delayRender} from 'remotion';
import {CanvasTexture, PCFSoftShadowMap, SRGBColorSpace, Vector3} from 'three';
import {useThree} from '@react-three/fiber';
import {RoundedBoxGeometry} from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
import '@fontsource-variable/manrope';
import {StudioLighting, useSurfaceTexture} from '../../src/cinematic-v3/StudioLighting';

export const FONT = 'Manrope Variable';
export const C = {cyan: '#27DCE7', mint: '#20E6E7', gold: '#FFD078', white: '#F5FAFC', muted: '#BCD3E4', red: '#FF8D99', green: '#63E6A5'};
// Illustrative 2048-bit product generated only for this drawing. Its factors were discarded; it is nobody's key.
export const DIGITS = '24507545868965311602594253462503305090425922631785474443311869697093775203576882370412826155100963593535988597374775548829185612768743267472624742259979966931408191499249532517466810886858726811115980214234503879342036095592667564631820366517374157859435161538603871049011062955456898674812953737475628244734843068957046164067767977259049872696949231801775882863639937395142549949010948389188892379227417233859745721566412429748239525249527517030192070962456252325614171774828451650272631930536195403152534091250669481720053774778159752459344559776798411786562819156014441695952344717491133472865755915435954378641879';
export type V3 = [number, number, number];

/** Text textures are drawn on canvas, so nothing renders before the real Manrope face is ready. */
export function useManrope() {
  const [ready, setReady] = useState(false);
  const [handle] = useState(() => delayRender('manrope'));
  useEffect(() => {
    void Promise.all([500, 650, 800].map(w => document.fonts.load(w + ' 48px "' + FONT + '"', '0123456789×=')))
      .then(() => {setReady(true); requestAnimationFrame(() => requestAnimationFrame(() => continueRender(handle)));});
  }, [handle]);
  return ready;
}

export function drawTexture(w: number, h: number, draw: (c: CanvasRenderingContext2D) => void) {
  const el = document.createElement('canvas'); el.width = w; el.height = h;
  draw(el.getContext('2d')!);
  const t = new CanvasTexture(el); t.colorSpace = SRGBColorSpace; t.anisotropy = 16; return t;
}

function Look({target}: {target: V3}) {
  const {camera, gl, scene} = useThree();
  gl.shadowMap.enabled = true; gl.shadowMap.type = PCFSoftShadowMap;
  camera.lookAt(new Vector3(...target)); camera.updateProjectionMatrix(); void scene;
  return null;
}

export const Stage: React.FC<{position: V3; target: V3; fov: number; fog?: [number, number]; children: React.ReactNode; overlay?: React.ReactNode; glow?: string}> =
  ({position, target, fov, fog, children, overlay, glow}) => {
    const ready = useManrope();
    return <AbsoluteFill style={{background: glow ?? 'radial-gradient(ellipse at 50% 38%,#0E2B45 0%,#071A2C 38%,#030D18 72%,#01070F 100%)', fontFamily: FONT}}>
      {ready && <ThreeCanvas width={1920} height={1080} camera={{position, fov, near: .1, far: 200}} gl={{alpha: true, antialias: true}} shadows>
        <Look target={target}/>
        <StudioLighting/>
        {fog && <fog attach="fog" args={['#04101C', ...fog]}/>}
        <directionalLight castShadow position={[-6, 11, 9]} intensity={1.6} color="#fff1de" shadow-mapSize={[2048, 2048]}
          shadow-camera-left={-16} shadow-camera-right={16} shadow-camera-top={14} shadow-camera-bottom={-8} shadow-bias={-.0004} shadow-radius={7}/>
        {children}
      </ThreeCanvas>}
      {overlay}
    </AbsoluteFill>;
  };

export function Rounded({size, r = .08, position, rotation, color, metal = .4, rough = .5, emissive = '#000', glow = 0, clear = .25, opacity = 1, cast = true}:
  {size: V3; r?: number; position?: V3; rotation?: V3; color: string; metal?: number; rough?: number; emissive?: string; glow?: number; clear?: number; opacity?: number; cast?: boolean}) {
  const g = useMemo(() => new RoundedBoxGeometry(size[0], size[1], size[2], 5, r), [size[0], size[1], size[2], r]);
  return <mesh geometry={g} position={position} rotation={rotation} castShadow={cast} receiveShadow>
    <meshPhysicalMaterial color={color} metalness={metal} roughness={rough} clearcoat={clear} clearcoatRoughness={.28}
      emissive={emissive} emissiveIntensity={glow} transparent={opacity < 1} opacity={opacity}/>
  </mesh>;
}

export function Label3D({text, size, color, position, rotation, weight = 800, glow = .9, aspect = 2}:
  {text: string; size: number; color: string; position: V3; rotation?: V3; weight?: number; glow?: number; aspect?: number}) {
  const map = useMemo(() => drawTexture(Math.round(512 * aspect), 512, c => {
    c.fillStyle = color; c.font = weight + ' 340px "' + FONT + '"'; c.textAlign = 'center'; c.textBaseline = 'middle';
    c.fillText(text, 256 * aspect, 272);
  }), [text, color, weight, aspect]);
  return <mesh position={position} rotation={rotation}><planeGeometry args={[size * aspect, size]}/>
    <meshBasicMaterial map={map} transparent toneMapped={false} opacity={glow} depthWrite={false}/></mesh>;
}

/** A physical number block: machined body, inset glass face, engraved numeral. */
export function NumberBlock({text, w, h = 1.5, position, rotation, tone, size}:
  {text: string; w: number; h?: number; position: V3; rotation?: V3; tone: 'gold' | 'cyan'; size?: number}) {
  const accent = tone === 'gold' ? C.gold : C.cyan;
  return <group position={position} rotation={rotation}>
    <Rounded size={[w, h, .62]} r={.09} color={tone === 'gold' ? '#8A6A3A' : '#1C6277'} metal={.6} rough={.5}/>
    <mesh position={[0, 0, .316]}><planeGeometry args={[w - .22, h - .22]}/><meshStandardMaterial color={tone === 'gold' ? '#1D1408' : '#04202D'} roughness={.95} metalness={0} envMapIntensity={.12} emissive={accent} emissiveIntensity={.035}/></mesh>
    <Label3D text={text} size={size ?? h * .95} color={tone === 'gold' ? '#FFDF9E' : '#A8F6FA'} position={[0, 0, .325]} glow={1} aspect={Math.max(1.2, w / h)}/>
  </group>;
}

export function Shadow({position, w, d, opacity = .8}: {position: V3; w: number; d: number; opacity?: number}) {
  const map = useSurfaceTexture('shadow');
  return <mesh position={position} rotation={[-Math.PI / 2, 0, 0]}><planeGeometry args={[w, d]}/><meshBasicMaterial map={map} transparent opacity={opacity} depthWrite={false}/></mesh>;
}
export function Glow({position, w, h, color, opacity = .5, rotation}: {position: V3; w: number; h: number; color: string; opacity?: number; rotation?: V3}) {
  const map = useSurfaceTexture('glow');
  return <mesh position={position} rotation={rotation}><planeGeometry args={[w, h]}/><meshBasicMaterial map={map} color={color} transparent opacity={opacity} depthWrite={false} blending={2} toneMapped={false} fog={false}/></mesh>;
}
/** Shadow-catching ground without a horizon line; the pool of light is a soft sprite. */
export function Floor({y = 0, pool = [0, 0, 1], w = 34, d = 15}: {y?: number; pool?: V3; w?: number; d?: number}) {
  return <group position={[0, y, 0]}>
    <Glow position={[pool[0], .004, pool[2]]} rotation={[-Math.PI / 2, 0, 0]} w={w} h={d} color="#2A6480" opacity={.62}/>
    <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, .008, 0]} receiveShadow><planeGeometry args={[160, 120]}/><shadowMaterial transparent opacity={.55} color="#00060C"/></mesh>
  </group>;
}
/** Closed safe with a thick porthole: the two prime factors are known to exist, never shown as digits. */
export function Vault({position, rotation, scale = 1}: {position: V3; rotation?: V3; scale?: number}) {
  const steel = {color: '#5C7280', metalness: .62, roughness: .5, envMapIntensity: .75} as const;
  return <group position={position} rotation={rotation} scale={scale}>
    <Rounded size={[2.9, 2.7, 1.7]} r={.16} color="#3A4D5A" metal={.55} rough={.55}/>
    <Rounded size={[2.54, 2.34, .2]} r={.09} position={[0, 0, .84]} color="#4A606E" metal={.6} rough={.5}/>
    <mesh position={[0, 0, .95]} rotation={[Math.PI / 2, 0, 0]} castShadow><cylinderGeometry args={[1.03, 1.03, .16, 96]}/><meshStandardMaterial {...steel}/></mesh>
    <mesh position={[0, 0, 1.045]}><circleGeometry args={[.76, 96]}/><meshStandardMaterial color="#120D06" roughness={.95} envMapIntensity={.1}/></mesh>
    <Glow position={[0, 0, 1.055]} w={1.5} h={1.5} color="#D99A3A" opacity={.6}/>
    <mesh position={[0, 0, 1.05]}><torusGeometry args={[.79, .075, 24, 128]}/><meshStandardMaterial color="#D6A75A" metalness={.75} roughness={.36} emissive="#7A5A22" emissiveIntensity={.25}/></mesh>
    {Array.from({length: 12}, (_, i) => {const a = i * Math.PI / 6 + Math.PI / 12; return <mesh key={i} position={[Math.cos(a) * .94, Math.sin(a) * .94, 1.045]} rotation={[Math.PI / 2, 0, 0]}><cylinderGeometry args={[.036, .036, .05, 24]}/><meshStandardMaterial color="#A9BAC4" metalness={.7} roughness={.38}/></mesh>;})}
    {[-1, 1].map(k => <group key={k} position={[k * .3, 0, 1.1]}><Rounded size={[.46, .56, .06]} r={.028} color="#9A6F30" metal={.15} rough={.75} clear={.05} emissive={C.gold} glow={.2}/>
      <Label3D text={k < 0 ? 'p' : 'q'} size={.46} aspect={1} color="#2A1B06" position={[0, .03, .036]} glow={1}/></group>)}
    <mesh position={[1.17, 0, 1]} castShadow><capsuleGeometry args={[.05, .5, 8, 24]}/><meshStandardMaterial color="#B7C6CE" metalness={.75} roughness={.34}/></mesh>
  </group>;
}
export const T: React.FC<{x: number; y: number; size: number; color?: string; weight?: number; align?: 'left' | 'center' | 'right'; children: React.ReactNode}> =
  ({x, y, size, color = C.white, weight = 700, align = 'left', children}) =>
    <div style={{position: 'absolute', left: x, top: y, transform: align === 'center' ? 'translateX(-50%)' : align === 'right' ? 'translateX(-100%)' : undefined,
      fontSize: size, color, fontWeight: weight, letterSpacing: size > 44 ? -1 : 0, whiteSpace: 'nowrap', textShadow: '0 2px 18px rgba(0,8,18,.75)'}}>{children}</div>;

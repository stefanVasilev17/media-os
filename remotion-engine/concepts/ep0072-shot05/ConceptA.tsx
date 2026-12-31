import React, {useLayoutEffect, useMemo, useRef} from 'react';
import {Color, InstancedMesh, Object3D} from 'three';
import {RoundedBoxGeometry} from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
import {C, DIGITS, Floor, Glow, Label3D, NumberBlock, Rounded, Shadow, Stage, T, V3, drawTexture} from './kit';

/** A · The wall. The same kind of object, 3 digits versus 617. Every tile is one digit. */
const COLS = 42, CELL = .47, RADIUS = 17;
function place(i: number) {
  const col = i % COLS, row = Math.floor(i / COLS), rows = Math.ceil(617 / COLS);
  const a = (col - (COLS - 1) / 2) * CELL / RADIUS;
  return {x: Math.sin(a) * RADIUS, z: -Math.cos(a) * RADIUS + RADIUS, y: (rows - 1 - row) * CELL + .3, a};
}
function Wall({position}: {position: V3}) {
  const ref = useRef<InstancedMesh>(null);
  const body = useMemo(() => new RoundedBoxGeometry(CELL * .92, CELL * .92, .24, 3, .05), []);
  const faces = useMemo(() => Array.from({length: 10}, (_, d) => drawTexture(128, 128, c => {
    c.fillStyle = '#9BF1F7'; c.font = '700 92px "Manrope Variable"'; c.textAlign = 'center'; c.textBaseline = 'middle'; c.fillText(String(d), 64, 69);
  })), []);
  useLayoutEffect(() => {
    const o = new Object3D();
    for (let i = 0; i < 617; i++) {const p = place(i); o.position.set(p.x, p.y, p.z); o.rotation.set(0, -p.a, 0); o.updateMatrix(); ref.current!.setMatrixAt(i, o.matrix);
      ref.current!.setColorAt(i, new Color('#0F4C63').multiplyScalar((.78 + .34 * Math.abs(Math.sin(i * 12.9898))) * (1.25 - .55 * Math.abs(p.a) / .55)));}
    ref.current!.instanceColor!.needsUpdate = true;
    ref.current!.instanceMatrix.needsUpdate = true;
  });
  return <group position={position}>
    <instancedMesh ref={ref} args={[body, undefined, 617]} castShadow receiveShadow>
      <meshPhysicalMaterial metalness={.25} roughness={.7} clearcoat={.1} clearcoatRoughness={.4} envMapIntensity={.6} emissive="#0B4658" emissiveIntensity={.18}/>
    </instancedMesh>
    {Array.from({length: 617}, (_, i) => {const p = place(i);
      return <mesh key={i} position={[p.x - Math.sin(p.a) * .125, p.y, p.z + Math.cos(p.a) * .125]} rotation={[0, -p.a, 0]}>
        <planeGeometry args={[.4, .4]}/><meshBasicMaterial map={faces[Number(DIGITS[i])]} transparent depthWrite={false} toneMapped={false} opacity={.92}/></mesh>;})}
  </group>;
}
/** 391 is built from exactly the same tile as the wall, so the scale comparison is honest. */
const Toy: React.FC<{position: V3}> = ({position}) => <group position={position} rotation={[0, .12, 0]}>
  <Shadow position={[1.7, .01, .1]} w={6.4} d={2}/>
  <NumberBlock text="17" w={.98} h={.82} position={[-.9, .41, 0]} tone="gold"/>
  <Label3D text="×" size={.62} aspect={1.2} color={C.white} position={[-.12, .42, .3]}/>
  <NumberBlock text="23" w={.98} h={.82} position={[.66, .41, 0]} tone="gold"/>
  <Label3D text="=" size={.62} aspect={1.2} color={C.white} position={[1.44, .42, .3]}/>
  {['3', '9', '1'].map((d, i) => <group key={d} position={[2.12 + i * CELL, .24, 0]}>
    <Rounded size={[CELL * .92, CELL * .92, .24]} r={.05} color="#137089" metal={.35} rough={.5} emissive={C.cyan} glow={.14}/>
    <Label3D text={d} size={.44} aspect={1} color="#D6FBFD" position={[0, 0, .13]} glow={1}/></group>)}
</group>;
export const ConceptA: React.FC = () => <Stage position={[-1.2, 3.1, 17.2]} target={[.1, 3.55, 0]} fov={38} fog={[18, 52]}
  overlay={<>
    <T x={960} y={52} size={60} weight={800} align="center">One public number. 617 decimal digits.</T>
    <T x={1782} y={852} size={32} color={C.cyan} weight={700} align="right">RSA-2048 public modulus</T>
  </>}>
  <Floor pool={[0, 0, 1.5]} w={40} d={16}/>
  <Glow position={[.5, 4.4, -6]} w={44} h={20} color="#1B7F9C" opacity={.42}/>
  <Wall position={[.5, 0, -3.2]}/>
  <Toy position={[-4.4, 0, 5.1]}/>
</Stage>;

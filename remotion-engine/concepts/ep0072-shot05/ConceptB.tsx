import React, {useMemo} from 'react';
import {C, DIGITS, Floor, Glow, Label3D, NumberBlock, Rounded, Shadow, Stage, T, V3, Vault, drawTexture} from './kit';

/** B · The one-way machine. Forward is easy. For the small number the way back is short; for the large one it is sealed. */
function DigitBar({w, position}: {w: number; position: V3}) {
  const rows = 6, per = Math.ceil(617 / rows);
  const map = useMemo(() => drawTexture(4096, 512, c => {
    c.fillStyle = '#A5F4F8'; c.font = '650 62px "Manrope Variable"'; c.textAlign = 'center'; c.textBaseline = 'middle';
    for (let i = 0; i < 617; i++) c.fillText(DIGITS[i], (i % per + .5) * 4096 / per, (Math.floor(i / per) + .56) * 512 / rows);
  }), [per]);
  return <group position={position}>
    <Rounded size={[w, 1.62, .7]} r={.14} color="#1A6076" metal={.6} rough={.48}/>
    <mesh position={[0, 0, .355]}><planeGeometry args={[w - .22, 1.4]}/><meshStandardMaterial color="#04202D" roughness={.95} envMapIntensity={.12} emissive={C.cyan} emissiveIntensity={.03}/></mesh>
    <mesh position={[0, 0, .39]}><planeGeometry args={[w - .4, 1.28]}/><meshBasicMaterial map={map} transparent depthWrite={false} toneMapped={false}/></mesh>
  </group>;
}
/** Machined press: two inputs on the left, one output on the right. */
function Machine({position, scale = 1}: {position: V3; scale?: number}) {
  return <group position={position} scale={scale}>
    <Rounded size={[1.7, 2.1, 1.5]} r={.16} color="#526773" metal={.6} rough={.5}/>
    <mesh position={[0, 0, .756]}><planeGeometry args={[1.36, 1.72]}/><meshStandardMaterial color="#0C1A25" roughness={.95} envMapIntensity={.12}/></mesh>
    <mesh position={[0, 0, .83]}><torusGeometry args={[.5, .05, 16, 64]}/><meshStandardMaterial color={C.gold} metalness={.6} roughness={.4} emissive={C.gold} emissiveIntensity={.25}/></mesh>
    <Label3D text="×" size={.95} aspect={1} color={C.white} position={[0, .02, .84]}/>
  </group>;
}
function Rail({from, to, y, z, color, dim = 1}: {from: number; to: number; y: number; z: number; color: string; dim?: number}) {
  const w = Math.abs(to - from), d = Math.sign(to - from);
  return <group>
    <mesh position={[(from + to) / 2, y, z]}><boxGeometry args={[w, .05, .05]}/><meshBasicMaterial color={color} transparent opacity={dim} toneMapped={false}/></mesh>
    <mesh position={[to, y, z]} rotation={[0, 0, -d * Math.PI / 2]}><coneGeometry args={[.15, .34, 24]}/><meshBasicMaterial color={color} transparent opacity={dim} toneMapped={false}/></mesh>
  </group>;
}
/** The way back dissolves long before it reaches the factors. */
function LostRail({from, to, y, z}: {from: number; to: number; y: number; z: number}) {
  const n = 8, step = (to - from) / n;
  return <group>{Array.from({length: n}, (_, i) => <mesh key={i} position={[from + (i + .5) * step, y, z]}><boxGeometry args={[Math.abs(step) * (.66 - i * .05), .075, .06]}/>
    <meshBasicMaterial color={C.red} transparent opacity={Math.max(0, .98 - i * .12)} toneMapped={false}/></mesh>)}</group>;
}
export const ConceptB: React.FC = () => <Stage position={[0, 3.9, 18.5]} target={[0, 3.05, 0]} fov={34}
  overlay={<>
    <T x={960} y={48} size={60} weight={800} align="center">Easy to multiply. Hard to undo.</T>
    <T x={1006} y={392} size={32} color={C.green} weight={700} align="center">Easy to reverse</T>
    <T x={960} y={952} size={34} color={C.red} weight={700} align="center">Intended to be extremely difficult to reverse</T>
    <T x={1385} y={868} size={30} color={C.cyan} weight={700} align="center">RSA-2048 public modulus · 617 digits</T>
    <T x={350} y={888} size={30} color={C.gold} weight={700} align="center">Prime factors</T>
  </>}>
  <Floor pool={[0, 0, 1]} w={34} d={11}/>
  <Glow position={[4, 2.2, -4]} w={24} h={12} color="#1B7F9C" opacity={.42}/>
  <Glow position={[-6.3, 2.2, -3]} w={11} h={10} color="#8A6426" opacity={.4}/>
  <group position={[0, 5.25, 0]}>
    <NumberBlock text="17" w={1.25} h={1.05} position={[-6.95, 0, 0]} tone="gold"/>
    <NumberBlock text="23" w={1.25} h={1.05} position={[-5.5, 0, 0]} tone="gold"/>
    <Machine position={[-1.9, 0, -.2]} scale={.66}/>
    <NumberBlock text="391" w={1.75} h={1.05} position={[3.15, 0, 0]} tone="cyan"/>
    <Rail from={-4.65} to={-2.75} y={.22} z={.2} color={C.gold}/><Rail from={-1.1} to={1.95} y={.22} z={.2} color={C.cyan}/>
    <Rail from={2.05} to={-1} y={-.24} z={.2} color={C.green}/><Rail from={-2.65} to={-4.55} y={-.24} z={.2} color={C.green}/>
  </group>
  <group position={[0, 1.35, 1]}>
    <Shadow position={[-6.1, -1.34, 0]} w={5} d={3}/><Shadow position={[4.3, -1.34, .1]} w={10.4} d={2.6}/><Shadow position={[-2.35, -1.34, 0]} w={3.6} d={3}/>
    <Vault position={[-6.1, 0, -.3]} scale={.99} rotation={[0, .14, 0]}/>
    <Machine position={[-2.35, -.28, -.2]} scale={1}/>
    <DigitBar w={7} position={[4.3, -.1, 0]}/>
    <Rail from={-4.4} to={-3.5} y={.3} z={.4} color={C.gold}/><Rail from={-1.3} to={.45} y={.3} z={.4} color={C.cyan}/>
    <LostRail from={.7} to={-1.35} y={-.4} z={.4}/>
  </group>
</Stage>;

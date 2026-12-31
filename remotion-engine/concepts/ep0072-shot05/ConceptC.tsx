import React, {useMemo} from 'react';
import {BufferGeometry, CatmullRomCurve3, BackSide, Float32BufferAttribute, RepeatWrapping, Vector3} from 'three';
import {C, DIGITS, Floor, Glow, Shadow, Stage, T, V3, Vault, drawTexture} from './kit';

/** C · Public ribbon, private vault. The number travels in the open; what it is made of stays locked. */
function Ribbon({points, width}: {points: V3[]; width: number}) {
  const lines = 3, per = Math.ceil(617 / lines);
  const map = useMemo(() => {const t = drawTexture(8192, 256, c => {
    const g = c.createLinearGradient(0, 0, 0, 256); g.addColorStop(0, '#0F4A60'); g.addColorStop(.5, '#0A3447'); g.addColorStop(1, '#0D4155');
    c.fillStyle = g; c.fillRect(0, 0, 8192, 256); c.fillStyle = '#27DCE7'; c.fillRect(0, 0, 8192, 7); c.fillRect(0, 249, 8192, 7);
    c.fillStyle = '#C3F8FB'; c.font = '700 70px "Manrope Variable"'; c.textAlign = 'center'; c.textBaseline = 'middle';
    for (let i = 0; i < 617; i++) c.fillText(DIGITS[i], (i % per + .5) * 8192 / per, 54 + Math.floor(i / per) * 76);
  }); return t;}, [per]);
  const geo = useMemo(() => {
    const curve = new CatmullRomCurve3(points.map(p => new Vector3(...p)), false, 'centripetal'), n = 420, pos: number[] = [], uv: number[] = [], idx: number[] = [];
    for (let i = 0; i <= n; i++) {const p = curve.getPointAt(i / n);
      pos.push(p.x, p.y + width / 2, p.z, p.x, p.y - width / 2, p.z); uv.push(i / n, 1, i / n, 0);
      if (i < n) idx.push(i * 2, i * 2 + 1, i * 2 + 2, i * 2 + 1, i * 2 + 3, i * 2 + 2);}
    const g = new BufferGeometry(); g.setAttribute('position', new Float32BufferAttribute(pos, 3)); g.setAttribute('uv', new Float32BufferAttribute(uv, 2)); g.setIndex(idx); g.computeVertexNormals(); return g;
  }, [points, width]);
  // Printed on both faces, each readable from its own side.
  const back = useMemo(() => {const t = map.clone(); t.wrapS = RepeatWrapping; t.repeat.x = -1; t.offset.x = 1; t.needsUpdate = true; return t;}, [map]);
  return <group>
    <mesh geometry={geo} castShadow receiveShadow><meshStandardMaterial map={map} emissiveMap={map} emissive="#ffffff" emissiveIntensity={.5} roughness={.7} metalness={.05} envMapIntensity={.35}/></mesh>
    <mesh geometry={geo}><meshStandardMaterial map={back} emissiveMap={back} emissive="#ffffff" emissiveIntensity={.2} color="#8FB4C2" roughness={.8} side={BackSide} envMapIntensity={.25}/></mesh>
  </group>;
}
/** Exits the scene toward the viewer: anyone may hold it. */
const PATH: V3[] = [[3.2, 1.9, -1.2], [.6, 2.25, -3.4], [-2.6, 2.5, -4.6], [-6.3, 2.35, -3.6], [-7.4, 1.95, -.9], [-5.2, 1.5, 1.5], [-1.8, 1.15, 3], [.7, .95, 5.4], [1.35, .85, 9.2], [1.3, .8, 12]];
export const ConceptC: React.FC = () => <Stage position={[.6, 3.5, 14.4]} target={[-.2, 2.2, 0]} fov={38}
  glow="radial-gradient(ellipse at 34% 40%,#0F3350 0%,#071A2C 40%,#040E19 74%,#01070F 100%)"
  overlay={<>
    <T x={96} y={56} size={62} weight={800}>The number is public.</T>
    <T x={96} y={132} size={62} weight={800} color={C.gold}>Its factors are not.</T>
    <T x={1520} y={846} size={32} color={C.gold} weight={700} align="center">Prime factors</T>
    <T x={98} y={868} size={32} color={C.cyan} weight={700}>RSA-2048 public modulus</T>
    <T x={98} y={914} size={32} color={C.muted} weight={650}>617 decimal digits</T>
  </>}>
  <Floor pool={[0, 0, 1.5]} w={34} d={15}/>
  <Glow position={[-4, 3.2, -7]} w={26} h={14} color="#1B7F9C" opacity={.45}/>
  <Glow position={[5.2, 2.4, -3]} w={13} h={11} color="#96702C" opacity={.42}/>
  <Shadow position={[4.9, .012, .1]} w={6.6} d={4.4}/>
  <Vault position={[4.9, 1.86, 0]} scale={1.36} rotation={[0, -.3, 0]}/>
  <Ribbon width={1.05} points={PATH}/>
</Stage>;

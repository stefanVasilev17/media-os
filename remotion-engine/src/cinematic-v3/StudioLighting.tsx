import React,{useLayoutEffect,useMemo} from 'react';
import {useThree} from '@react-three/fiber';
import {ACESFilmicToneMapping,DataTexture,FloatType,RGBAFormat,LinearSRGBColorSpace,EquirectangularReflectionMapping,PMREMGenerator,CanvasTexture,SRGBColorSpace} from 'three';
/** Deterministic locally synthesized HDR studio: broad key, strip fill and rim, not a downloaded HDRI. */
function studioMap(){
 const w=256,h=128,data=new Float32Array(w*h*4);
 const lobes=[{x:-.66,y:.61,z:.44,k:19,p:5.7,c:[1,.94,.85]},{x:.74,y:.27,z:.61,k:27,p:3.8,c:[.70,.88,1]},{x:.22,y:.65,z:-.73,k:36,p:4.7,c:[.81,.92,1]},{x:0,y:.98,z:.2,k:8,p:1.8,c:[1,1,1]}];
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){
  const a=(x+.5)/w*2*Math.PI,b=(y+.5)/h*Math.PI;
  const nx=Math.sin(b)*Math.cos(a),ny=Math.cos(b),nz=Math.sin(b)*Math.sin(a);
  const c=[.095+.035*Math.max(0,ny),.12+.04*Math.max(0,ny),.15+.05*Math.max(0,ny)];
  for(const l of lobes){const s=l.p*Math.exp(l.k*(nx*l.x+ny*l.y+nz*l.z-1));for(let j=0;j<3;j++)c[j]+=s*l.c[j]}
  const i=(y*w+x)*4;data.set([c[0],c[1],c[2],1],i)
 }
 const t=new DataTexture(data,w,h,RGBAFormat,FloatType);t.colorSpace=LinearSRGBColorSpace;t.mapping=EquirectangularReflectionMapping;t.needsUpdate=true;return t
}
export function StudioLighting(){
 const {gl,scene,invalidate}=useThree();
 useLayoutEffect(()=>{
  const previous=scene.environment,previousTone=gl.toneMapping,previousExposure=gl.toneMappingExposure;
  const texture=studioMap(),pmrem=new PMREMGenerator(gl);pmrem.compileEquirectangularShader();
  const target=pmrem.fromEquirectangular(texture);scene.environment=target.texture;
  gl.toneMapping=ACESFilmicToneMapping;gl.toneMappingExposure=1.05;invalidate();
  return()=>{scene.environment=previous;gl.toneMapping=previousTone;gl.toneMappingExposure=previousExposure;target.dispose();texture.dispose();pmrem.dispose()};
 },[gl,scene,invalidate]);
 return <><hemisphereLight args={['#dfeaf1','#33414c',.70]}/><directionalLight position={[-5,7,9]} color="#fff4e6" intensity={2.2}/><directionalLight position={[6,4,-5]} color="#a6d9ee" intensity={1.8}/><directionalLight position={[3,-2,7]} color="#bfd5ef" intensity={.36}/></>;
}
export function useSurfaceTexture(kind:'metal'|'shadow'|'glow'){
 return useMemo(()=>{
  const c=document.createElement('canvas');c.width=c.height=128;const ctx=c.getContext('2d')!;
  if(kind==='metal'){const d=ctx.createImageData(128,128);for(let y=0;y<128;y++)for(let x=0;x<128;x++){const i=(y*128+x)*4;const v=174+Math.round(20*Math.sin(y*17.39)+9*Math.sin(x*2.7+y*31.7));d.data.set([v,v,v,255],i)}ctx.putImageData(d,0,0)}
  else{const g=ctx.createRadialGradient(64,64,1,64,64,64);g.addColorStop(0,kind==='shadow'?'rgba(0,0,0,.68)':'rgba(255,255,255,.82)');g.addColorStop(.34,kind==='shadow'?'rgba(0,0,0,.36)':'rgba(255,255,255,.14)');g.addColorStop(1,'rgba(0,0,0,0)');ctx.fillStyle=g;ctx.fillRect(0,0,128,128)}
  const t=new CanvasTexture(c);t.colorSpace=SRGBColorSpace;return t
 },[kind])
}

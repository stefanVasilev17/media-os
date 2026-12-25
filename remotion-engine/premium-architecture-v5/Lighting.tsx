import React,{useEffect,useMemo} from 'react';
import {useThree,useFrame} from '@react-three/fiber';
import {ACESFilmicToneMapping,SRGBColorSpace,Color,DoubleSide,HalfFloatType,WebGLRenderTarget,Vector2,Scene,Mesh,PlaneGeometry,MeshBasicMaterial,PMREMGenerator} from 'three';
import {EffectComposer} from 'three/examples/jsm/postprocessing/EffectComposer.js';
import {RenderPass} from 'three/examples/jsm/postprocessing/RenderPass.js';
import {UnrealBloomPass} from 'three/examples/jsm/postprocessing/UnrealBloomPass.js';
import {OutputPass} from 'three/examples/jsm/postprocessing/OutputPass.js';
export function CinematicBackgroundV2({background='#0B1423'}:{background?:string}){
 const uniforms=useMemo(()=>({base:{value:new Color(background)}}),[background]);
 return <mesh position={[0,0,-1.5]}><planeGeometry args={[19.6,11.1]}/><shaderMaterial depthWrite={false} toneMapped={false} uniforms={uniforms}
 vertexShader={`varying vec2 vUv;void main(){vUv=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.0);}`}
 fragmentShader={`varying vec2 vUv; uniform vec3 base;
 float field(vec2 p,vec2 c,vec2 s){vec2 d=(p-c)/s;return exp(-dot(d,d));}
 void main(){vec2 p=vUv;
 // Keep the entire background in dark navy even if the bounded plan
 // requests a brighter input. Broad analytic light fields, no hard stops.
 vec3 col=mix(vec3(.006,.010,.020),min(base,vec3(.017,.030,.059)),.56);
 col+=vec3(.007,.015,.029)*field(p,vec2(.25,.68),vec2(.53,.58));
 col+=vec3(.004,.009,.019)*field(p,vec2(.82,.22),vec2(.47,.52));
 col+=vec3(.009,.005,.015)*field(p,vec2(.83,.88),vec2(.49,.50));
 col*=.75+.25*field(p,vec2(.50,.55),vec2(.72,.76));
 float dither=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5;
 gl_FragColor=vec4(max(vec3(0.0),col+vec3(dither*.00024)),1.0);
 }`}/></mesh>;
}
export function PremiumStudioV2(){
 const {gl,scene}=useThree();
 useEffect(()=>{
  // Synthetic area light cards in an isolated scene, converted to a PMREM.
  const room=new Scene(),pmrem=new PMREMGenerator(gl);
  const items:Array<{p:[number,number,number];s:[number,number];c:string}>=[
   {p:[-4,5,5],s:[6,3],c:'#B5DFFF'},{p:[5,-2,4],s:[2,5],c:'#3478F6'},{p:[4,5,-3],s:[4,2],c:'#9675FF'}];
  const meshes=items.map(x=>{const m=new Mesh(new PlaneGeometry(...x.s),new MeshBasicMaterial({color:x.c,side:DoubleSide}));m.position.set(...x.p);m.lookAt(0,0,0);room.add(m);return m;});
  const old=scene.environment,oldIntensity=scene.environmentIntensity,env=pmrem.fromScene(room,.06);
  scene.environment=env.texture;scene.environmentIntensity=.49;
  meshes.forEach(m=>{m.geometry.dispose();m.material.dispose();});pmrem.dispose();
  return()=>{scene.environment=old;scene.environmentIntensity=oldIntensity;env.dispose();};
 },[gl,scene]);
 return <><ambientLight intensity={.48}/><hemisphereLight args={['#DCE7F4','#253141',.57]}/><directionalLight position={[-5,7,9]} color="#E0EAF5" intensity={1.35}/><directionalLight position={[6,-3,6]} color="#83A6CE" intensity={.40}/></>;
}
export function SoftBloomV1(){
 const {gl,scene,camera,size}=useThree();
 const composer=useMemo(()=>{
  if(!gl.extensions.has('EXT_color_buffer_float'))throw Error('V182_HDR_TARGET_UNSUPPORTED');
  const rt=new WebGLRenderTarget(size.width,size.height,{type:HalfFloatType});
  const e=new EffectComposer(gl,rt);
  e.setPixelRatio(1);e.setSize(size.width,size.height);
  e.addPass(new RenderPass(scene,camera));
  // Linear HDR threshold isolates deliberately overbright emission. No global blur.
  e.addPass(new UnrealBloomPass(new Vector2(size.width,size.height),.27,.30,1.12));
  e.addPass(new OutputPass());return e;
 },[gl,scene,camera,size.width,size.height]);
 useEffect(()=>{
  const old=gl.toneMapping,exposure=gl.toneMappingExposure,space=gl.outputColorSpace;
  gl.toneMapping=ACESFilmicToneMapping;gl.toneMappingExposure=.98;gl.outputColorSpace=SRGBColorSpace;
  return()=>{gl.toneMapping=old;gl.toneMappingExposure=exposure;gl.outputColorSpace=space;composer.passes.forEach(p=>p.dispose());composer.dispose();};
 },[gl,composer]);
 useFrame(()=>composer.render(0),1);
 return null;
}

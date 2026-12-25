import React,{useEffect,useMemo} from 'react';
import {useThree,useFrame} from '@react-three/fiber';
import {ACESFilmicToneMapping,SRGBColorSpace,Color,DoubleSide,HalfFloatType,WebGLRenderTarget,Vector2,Scene,Mesh,PlaneGeometry,MeshBasicMaterial,PMREMGenerator} from 'three';
import {EffectComposer} from 'three/examples/jsm/postprocessing/EffectComposer.js';
import {RenderPass} from 'three/examples/jsm/postprocessing/RenderPass.js';
import {UnrealBloomPass} from 'three/examples/jsm/postprocessing/UnrealBloomPass.js';
import {OutputPass} from 'three/examples/jsm/postprocessing/OutputPass.js';
export function CinematicBackgroundV1({background='#142B4D'}:{background?:string}){
 const uniforms=useMemo(()=>({base:{value:new Color(background)}}),[background]);
 return <mesh position={[0,0,-1.5]}><planeGeometry args={[19.6,11.1]}/><shaderMaterial depthWrite={false} toneMapped={false} uniforms={uniforms}
 vertexShader={`varying vec2 vUv;void main(){vUv=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.0);}`}
 fragmentShader={`varying vec2 vUv; uniform vec3 base;
 float field(vec2 p,vec2 c,vec2 s){vec2 d=(p-c)/s;return exp(-dot(d,d));}
 void main(){vec2 p=vUv;
 vec3 col=mix(vec3(.012,.026,.064),base,.46);
 col+=vec3(.028,.075,.15)*field(p,vec2(.14,.72),vec2(.45,.55));
 col+=vec3(.014,.073,.18)*field(p,vec2(.90,.20),vec2(.48,.46));
 col+=vec3(.051,.023,.10)*field(p,vec2(.85,.91),vec2(.39,.42));
 float beam=p.y-.66*p.x-.31;
 col+=vec3(.005,.019,.039)*exp(-beam*beam*35.0);
 col*=.83+.17*field(p,vec2(.5,.53),vec2(.68,.72));
 gl_FragColor=vec4(col,1.0);
 }`}/></mesh>;
}
export function PremiumStudioV1(){
 const {gl,scene}=useThree();
 useEffect(()=>{
  // Synthetic area light cards in an isolated scene, converted to a PMREM.
  const room=new Scene(),pmrem=new PMREMGenerator(gl);
  const items:Array<{p:[number,number,number];s:[number,number];c:string}>=[
   {p:[-4,5,5],s:[6,3],c:'#B5DFFF'},{p:[5,-2,4],s:[2,5],c:'#3478F6'},{p:[4,5,-3],s:[4,2],c:'#9675FF'}];
  const meshes=items.map(x=>{const m=new Mesh(new PlaneGeometry(...x.s),new MeshBasicMaterial({color:x.c,side:DoubleSide}));m.position.set(...x.p);m.lookAt(0,0,0);room.add(m);return m;});
  const old=scene.environment,oldIntensity=scene.environmentIntensity,env=pmrem.fromScene(room,.06);
  scene.environment=env.texture;scene.environmentIntensity=.60;
  meshes.forEach(m=>{m.geometry.dispose();m.material.dispose();});pmrem.dispose();
  return()=>{scene.environment=old;scene.environmentIntensity=oldIntensity;env.dispose();};
 },[gl,scene]);
 return <><ambientLight intensity={.43}/><hemisphereLight args={['#B9DFFF','#1E2454',.55]}/><directionalLight position={[-5,7,9]} color="#D9F0FF" intensity={1.8}/><directionalLight position={[6,-3,6]} color="#3478F6" intensity={.70}/></>;
}
export function SelectiveBloomV1(){
 const {gl,scene,camera,size}=useThree();
 const composer=useMemo(()=>{
  if(!gl.extensions.has('EXT_color_buffer_float'))throw Error('V181_HDR_TARGET_UNSUPPORTED');
  const rt=new WebGLRenderTarget(size.width,size.height,{type:HalfFloatType});
  const e=new EffectComposer(gl,rt);
  e.setPixelRatio(1);e.setSize(size.width,size.height);
  e.addPass(new RenderPass(scene,camera));
  // Linear HDR threshold isolates deliberately overbright emission. No global blur.
  e.addPass(new UnrealBloomPass(new Vector2(size.width,size.height),.56,.34,1.04));
  e.addPass(new OutputPass());return e;
 },[gl,scene,camera,size.width,size.height]);
 useEffect(()=>{
  const old=gl.toneMapping,exposure=gl.toneMappingExposure,space=gl.outputColorSpace;
  gl.toneMapping=ACESFilmicToneMapping;gl.toneMappingExposure=1.05;gl.outputColorSpace=SRGBColorSpace;
  return()=>{gl.toneMapping=old;gl.toneMappingExposure=exposure;gl.outputColorSpace=space;composer.passes.forEach(p=>p.dispose());composer.dispose();};
 },[gl,composer]);
 useFrame(()=>composer.render(0),1);
 return null;
}

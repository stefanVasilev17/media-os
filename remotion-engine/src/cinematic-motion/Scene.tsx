import React,{useEffect,useMemo} from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {CatmullRomCurve3,TubeGeometry,Vector3} from 'three';
import {StudioLighting} from '../cinematic-v3/StudioLighting';
import {PremiumAsset} from '../cinematic-v3/PremiumAssets';
import {ASSETS,type AssetId} from '../cinematic-v3/assetRegistry';
import {AssetV4} from '../cinematic-v4/Asset';
import {ASSET_CATALOG} from '../cinematic-v4/catalog';
import {MODEL_IDS,MODELS,type ModelId,type Vec} from '../cinematic-v4/geometry';
import {compileMotionScene,type SceneSpec,type Connection,type Pose} from './timeline';
import '@fontsource-variable/manrope';
const v4=new Set<string>(MODEL_IDS);
function Connector({link}:{link:Connection}){
 const signature=link.points.flat().join(',');
 const geometry=useMemo(()=>new TubeGeometry(new CatmullRomCurve3(link.points.map(p=>new Vector3(...p))),12,.022,6,false),[signature]);
 useEffect(()=>()=>geometry.dispose(),[geometry]);
 return <mesh geometry={geometry}><meshStandardMaterial color="#485d67" metalness={.22} roughness={.65}/></mesh>;
}
function Model({pose}:{pose:Pose}){
 if(pose.visibility<=.001)return null;
 const props={position:pose.position,rotation:pose.rotation,scale:pose.scale*pose.visibility};
 return v4.has(pose.assetId)?<AssetV4 id={pose.assetId as ModelId} {...props} state={pose.state} phase={pose.phase} selectedRoute={pose.selectedRoute} breakerOpen={pose.breakerOpen}/>:
 <PremiumAsset id={pose.assetId as AssetId} {...props} status="offline" frame={0}/>;
}
const title=(p:Pose)=>v4.has(p.assetId)?ASSET_CATALOG[p.assetId as ModelId][0]:ASSETS[p.assetId as AssetId].title;
const labelOffsets=new Map<string,number>(MODEL_IDS.map(id=>{
 const bottom=Math.min(...MODELS[id]().map(p=>{
  const half=p.shape==='box'||p.shape==='shield'?p.s[1]/2:p.shape==='cylinder'?Math.max(p.s[0],p.s[1]/2):p.shape==='ring'?p.s[0]+p.s[1]:p.s[0];
  return p.shape==='segment'?Math.min(p.p[1],p.end![1])-half:p.p[1]-half;
 }));
 return [id,Math.max(.5,-bottom)+.25];
}));
const stateLabels={quiet:'',active:'PROCESSING',waiting:'WAITING',success:'CONFIRMED',failure:'FAILED'};
const stateColors={quiet:'#7e8d95',active:'#27dce7',waiting:'#ffd078',success:'#67df9a',failure:'#ff766e'};
export function AnimatedArchitecture({spec}:{spec:SceneSpec}){
 const compiled=useMemo(()=>compileMotionScene(spec),[spec]);
 const frame=useCurrentFrame(),{width,height,fps,durationInFrames}=useVideoConfig();
 if(fps!==compiled.fps||durationInFrames!==compiled.durationInFrames)throw Error('Composition must match verified action timeline');
 const model=compiled.evaluate(frame),pixels=width/13.6,c=model.camera;
 const offset:Vec=[-c.center[0]*c.zoom,-c.center[1]*c.zoom,-c.center[2]*c.zoom];
 return <AbsoluteFill style={{background:'#000000',fontFamily:'Manrope Variable, sans-serif',color:'#f5fafc'}}>
  <ThreeCanvas width={width} height={height} camera={{position:[0,0,18],zoom:pixels,near:.1,far:80}} orthographic style={{background:'#000'}}><StudioLighting/>
   <group position={offset} scale={c.zoom}>
    {model.connections.map(link=><Connector key={link.key} link={link}/>)}
    {model.nodes.map(p=><Model key={p.key} pose={p}/>)}
    {model.flows.map(flow=><group key={flow.linkKey} position={[flow.position[0],flow.position[1],flow.position[2]+.025]}>
      <mesh><sphereGeometry args={[.092,16,10]}/><meshStandardMaterial color={flow.color} emissive={flow.color} emissiveIntensity={.65} metalness={.1} roughness={.3}/></mesh>
      {flow.blocked&&<mesh><torusGeometry args={[.18,.023,8,24]}/><meshBasicMaterial color={flow.color}/></mesh>}
    </group>)}
   </group>
  </ThreeCanvas>
  {model.nodes.filter(p=>p.visibility>.85).map(p=>{
   const x=width/2+(p.position[0]-c.center[0])*pixels*c.zoom,y=height/2-(p.position[1]-c.center[1])*pixels*c.zoom;
   const state=v4.has(p.assetId)?stateLabels[p.state]:'';
   const labelOffset=labelOffsets.get(p.assetId)??1.55;
   const top=y+pixels*c.zoom*(labelOffset*p.scale+.12),half=width*.13;
   const safe=Math.min(x-half,width-x-half,top,height-top-width*.05);
   const opacity=Math.max(0,Math.min(1,safe/(width*.035)));
   if(opacity===0)return null;
   return <div key={p.key} style={{position:'absolute',left:x-half,top,width:half*2,opacity,textAlign:'center',fontSize:width*.022,fontWeight:700,lineHeight:1.2}}>
    {title(p)}{state&&<div style={{fontSize:width*.012,color:stateColors[p.state],fontWeight:650,marginTop:4}}>{state}</div>}
   </div>;
  })}
 </AbsoluteFill>;
}

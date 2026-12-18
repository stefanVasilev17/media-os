import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {StudioLighting} from '../cinematic-v3/StudioLighting';
import {AssetV4} from './Asset';
import {MODEL_IDS,type ModelId} from './geometry';
import {ASSET_CATALOG} from './catalog';
import {PremiumAsset} from '../cinematic-v3/PremiumAssets';
import '@fontsource-variable/manrope';
const pages=[MODEL_IDS.slice(3,9),MODEL_IDS.slice(9,15),MODEL_IDS.slice(15,21),MODEL_IDS.slice(0,3)];
export const pageCount=pages.length;
export function AssetGallery({page=0}:{page?:number}){
 const {width,height}=useVideoConfig(),frame=useCurrentFrame();
 const ids=pages[page]??pages[0]; const count=ids.length;
 const slots=ids.map((id,i)=>({id,x:(i%3-1)*5.30,y:count===3?.22:i<3?2.45:-2.28}));
 const px=width/16.8;
 return <AbsoluteFill style={{background:'#000',fontFamily:'Manrope Variable, sans-serif'}}>
  <ThreeCanvas width={width} height={height} camera={{position:[0,0,16],zoom:px,near:.1,far:60}} orthographic style={{background:'#000'}}><StudioLighting/>
   {slots.map(({id,x,y})=><group key={id} position={[x,y,0]}><AssetV4 id={id} rotation={[.24,-.34,0]} scale={count===3?1.12:1.16} state="active" phase={frame/89}/></group>)}
  </ThreeCanvas>
  {slots.map(({id,x,y})=><div key={id} style={{position:'absolute',left:width/2+x*px-235,top:height/2-y*px+(count===3?220:179),width:470,textAlign:'center',color:'#f5fafc',fontWeight:650,fontSize:35}}>{ASSET_CATALOG[id][0]}</div>)}
 </AbsoluteFill>;
}
export function AssetCloseup({id}:{id:ModelId}){
 const {width,height}=useVideoConfig(),frame=useCurrentFrame();
 return <AbsoluteFill style={{background:'#000',fontFamily:'Manrope Variable, sans-serif'}}>
  <ThreeCanvas width={width} height={height} orthographic camera={{position:[0,0,14],zoom:height/4.5,near:.1,far:60}} style={{background:'#000'}}><StudioLighting/><AssetV4 id={id} position={[0,.22,0]} rotation={[.22,-.38+frame/89*.22,0]} state="active" phase={frame/89}/></ThreeCanvas>
  <div style={{position:'absolute',bottom:30,left:0,width:'100%',textAlign:'center',fontSize:35,fontWeight:700,color:'#f5fafc'}}>{ASSET_CATALOG[id][0]}</div>
 </AbsoluteFill>;
}
export function OriginalAssets(){const {width,height}=useVideoConfig();return <AbsoluteFill style={{background:'#000',fontFamily:'Manrope Variable, sans-serif'}}><ThreeCanvas width={width} height={height} orthographic camera={{position:[0,0,16],zoom:height/5}} style={{background:'#000'}}><StudioLighting/><PremiumAsset id="client-laptop@3" position={[-2.15,.15,0]}/><PremiumAsset id="mail-service@3" position={[2.15,.15,0]}/></ThreeCanvas><div style={{position:'absolute',bottom:80,width:'100%',display:'flex',justifyContent:'center',gap:230,color:'white',fontSize:35}}><span>Client Device</span><span>Mail Service</span></div></AbsoluteFill>}

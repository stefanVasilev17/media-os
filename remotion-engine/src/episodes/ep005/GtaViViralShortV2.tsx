import React from 'react';
import {AbsoluteFill, Composition, Img, registerRoot, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATBackground, AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATCameraRigV2, ATTrafficPathV2, MachinedHousing} from './PremiumConsole';

// Independent vertical review composition. Existing EP005 scenes and Root are untouched.
// npx remotion render src/episodes/ep005/GtaViViralShortV2.tsx EP005-GTAVI-Short-V2 out/ep005-gtavi-short-v2.mp4 --codec=h264 --concurrency=1
// Required input assets must be supplied in the existing authorized asset staging path.
// No music is embedded: select the licensed GTA VI sound in YouTube Shorts.
export const SHORT_FPS = 30;
export const SHORT_FRAMES = 750;
type Props = {thumbnailSrc: string; logoSrc: string; ps5Src: string; payoffFrame: number};
const cyan = '#81D6E8';
const white = '#E4EBF2';
const green = '#85D4A7';
const clamp = (x:number) => Math.max(0, Math.min(1,x));
const ease = (frame:number,a:number,b:number) => {
 const t=clamp((frame-a)/Math.max(1,b-a)); return t*t*(3-2*t);
};
const fadeWindow=(f:number,start:number,end:number)=>ease(f,start,start+15)*(1-ease(f,end-15,end));
const asset=(s:string)=>staticFile(s);
const from:[number,number,number]=[-2.1,.2,1.3];
const to:[number,number,number]=[2.15,.2,1.3];

// Real frame-driven geometry, not a rendered AI image. White-shell console is an
// illustrative 3D stand-in, replaced by the supplied PS5 asset if one is staged.
function Console({progress}:{progress:number}){
 return <group position={[-2.1,0,0]} rotation={[0,-.17,0]}>
  <MachinedHousing size={[.76,.12,1.28]} position={[0,.05,0]} color="#172331"/>
  <MachinedHousing size={[.64,3.15,.9]} position={[0,1.69,0]} color="#101923" metalness={.25}/>
  <MachinedHousing size={[.15,3.44,1.15]} position={[-.42,1.82,0]} rotation={[0,0,-.07]} color="#e1e8ef" metalness={.13} roughness={.58}/>
  <MachinedHousing size={[.15,3.44,1.15]} position={[.42,1.82,0]} rotation={[0,0,.07]} color="#f0f3f5" metalness={.13} roughness={.58}/>
  <mesh position={[-.29,1.77,.48]}><boxGeometry args={[.023,2.77,.023]}/><meshBasicMaterial color={cyan}/></mesh>
  <mesh position={[.29,1.77,.48]}><boxGeometry args={[.023,2.77,.023]}/><meshBasicMaterial color={cyan}/></mesh>
  <mesh position={[0,.9,.47]}><boxGeometry args={[.32,.035,.02]}/><meshBasicMaterial color={progress>.6?green:cyan}/></mesh>
 </group>;
}
function Cache({frame}:{frame:number}){
 return <group position={[2.15,0,0]}>
  <MachinedHousing size={[1.75,.16,1.6]} position={[0,.08,0]}/>
  {Array.from({length:5},(_,i)=><group key={i} position={[0,.38+i*.58,0]}>
   <MachinedHousing size={[1.55,.48,1.05]} position={[0,0,0]} color="#273b4d"/>
   <MachinedHousing size={[1.35,.30,.06]} position={[0,0,.55]} color="#0b1624"/>
   {Array.from({length:5},(_,j)=><mesh key={j} position={[-.48+j*.21,0,.59]}><boxGeometry args={[.10,.055,.025]}/><meshBasicMaterial color={((frame+i*11+j*7)%60)<35?cyan:'#31556a'}/></mesh>)}
  </group>)}
 </group>;
}
const font:React.CSSProperties={fontFamily:AT_FONT,color:white,fontWeight:700};
const section:React.CSSProperties={position:'absolute',left:76,width:842,textAlign:'center'};
export const GtaViViralShortV2:React.FC<Props> = ({thumbnailSrc,logoSrc,ps5Src,payoffFrame})=>{
 const f=useCurrentFrame();
 const config=useVideoConfig();
 if(config.width!==1080||config.height!==1920||config.fps!==SHORT_FPS||config.durationInFrames!==SHORT_FRAMES) throw Error('SHORT_FORMAT_MISMATCH');
 if(!thumbnailSrc||!logoSrc) throw Error('EP005_SHORT_REQUIRES_ORIGINAL_THUMBNAIL_AND_LOGO');
 if(!Number.isInteger(payoffFrame)||payoffFrame<285||payoffFrame>345) throw Error('PAYOFF_FRAME_OUT_OF_RANGE');
 const intro=1-ease(f,145,170);
 const worldTop=985-195*ease(f,150,185);
 const payoff=ease(f,payoffFrame,payoffFrame+22)*(1-ease(f,540,570));
 const closing=ease(f,570,600);
 const traffic=ease(f,95,190);
 const progress=ease(f,165,545);
 return <ATBackground><AbsoluteFill style={font}>
  <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 52%,#18364888,transparent 58%)'}}/>
  <div style={{...section,top:118,fontSize:26,letterSpacing:4,color:cyan}}>ARCHITECTURAL THINKING</div>
  <div style={{...section,top:180,height:230,display:'flex',justifyContent:'center'}}>
   <Img src={asset(logoSrc)} style={{width:430,height:220,objectFit:'contain'}}/>
  </div>
  <div style={{...section,top:435,opacity:intro,transform:'scale('+(1+.035*ease(f,0,160))+')'}}>
   <div style={{borderRadius:15,overflow:'hidden',border:'2px solid #547f92',boxShadow:'0 16px 70px #0008'}}>
    <Img src={asset(thumbnailSrc)} style={{width:'100%',aspectRatio:'16 / 9',objectFit:'contain',display:'block',background:'#09141f'}}/>
   </div>
   <div style={{fontSize:35,marginTop:30,lineHeight:1.2}}>What if everyone downloads it at once?</div>
  </div>
  <div style={{...section,top:445,opacity:fadeWindow(f,175,payoffFrame),fontSize:61,lineHeight:1.13}}>
   2 million players<br/><span style={{color:cyan}}>× 100 GB</span>
  </div>
  <div style={{...section,top:440,opacity:payoff,transform:'translateY('+((1-payoff)*16)+'px)'}}>
   <div style={{fontSize:148,lineHeight:1,color:cyan,fontVariantNumeric:'tabular-nums'}}>200 PB</div>
   <div style={{fontSize:44,marginTop:12}}>Total download traffic</div>
   <div style={{fontSize:26,marginTop:18,color:'#a8bdcd',fontWeight:500}}>Illustrative scenario · not official GTA VI traffic</div>
  </div>
  <div style={{position:'absolute',left:0,top:worldTop,width:1080,height:540,opacity:.35+.65*ease(f,0,100)}}>
   <ThreeCanvas width={1080} height={540} orthographic camera={{position:[4.9,5.1,22],zoom:100,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
    <ATCameraRigV2 lookX={-.12+.27*ease(f,170,490)} zoom={106+8*ease(f,0,540)}/>
    <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/>
    <directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/>
    <directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/>
    {!ps5Src&&<Console progress={progress}/>}
    <Cache frame={f}/>
    <ATTrafficPathV2 from={from} to={to} frame={f} opacity={traffic} />
   </ThreeCanvas>
  </div>
  {ps5Src&&<Img src={asset(ps5Src)} style={{position:'absolute',left:85,top:worldTop+85,width:365,height:385,objectFit:'contain'}}/>}
  <div style={{position:'absolute',left:90,top:worldTop+520,width:350,textAlign:'center',fontSize:32}}>PS5</div>
  <div style={{position:'absolute',left:570,top:worldTop+520,width:340,textAlign:'center',fontSize:32,color:cyan}}>CDN EDGE</div>
  <div style={{...section,top:worldTop+580,opacity:ease(f,185,210),height:13,borderRadius:8,background:'#253e50',overflow:'hidden'}}>
   <div style={{height:'100%',width:(100*progress)+'%',background:cyan,borderRadius:8}}/>
  </div>
  <div style={{...section,top:1450,fontSize:39,opacity:fadeWindow(f,350,570),color:green,lineHeight:1.15}}>Edge caches bring<br/>downloads closer.</div>
  <div style={{...section,top:460,opacity:closing,fontSize:56,lineHeight:1.15}}>The hidden architecture<br/>behind GTA VI</div>
  <div style={{...section,top:1450,opacity:closing,fontSize:42,lineHeight:1.15}}>Watch the full breakdown<br/><span style={{color:cyan,fontSize:30}}>Architectural Thinking</span></div>
 </AbsoluteFill></ATBackground>;
};
const defaults:Props={thumbnailSrc:'ep005/gta-vi-thumbnail.png',logoSrc:'ep005/gta-vi-logo.png',ps5Src:'',payoffFrame:300};
export const GtaViViralShortRoot:React.FC=()=> <Composition id="EP005-GTAVI-Short-V2" component={GtaViViralShortV2} width={1080} height={1920} fps={SHORT_FPS} durationInFrames={SHORT_FRAMES} defaultProps={defaults}/>;
registerRoot(GtaViViralShortRoot);

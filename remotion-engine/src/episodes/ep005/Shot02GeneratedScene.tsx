import React,{Suspense,useMemo} from 'react';
import {Shape} from 'three';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,ATCameraRigV2,ATTrafficPathV2,MachinedHousing} from './PremiumConsole';
import {shot02State,validateShot02,PREVIEW,AVERAGE_LONG,AVERAGE_SHORT,timeWindowWidth,slotPositions} from './Shot02State';
import type {Shot02Props} from './Shot02State';
const WHITE='#E4EBF2',CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',ORANGE='#F28C38';
const base:React.CSSProperties={fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'};
const cap:React.CSSProperties={fontSize:29,lineHeight:1.28,color:'#a8bdcd',fontWeight:500,letterSpacing:0};
const fade=(opacity:number):React.CSSProperties=>({opacity,transform:'translateY('+((1-opacity)*14)+'px)'});
function Calendar({opacity,payoff,focus,restored}:{opacity:number;payoff:number;focus:number;restored:number}){
 return <div style={{position:'absolute',right:88,top:160,width:700,...fade(opacity)}}>
  <div style={{...cap,color:CYAN,letterSpacing:2}}>RELEASE TIMELINE · SCHEMATIC</div>
  <div style={{fontSize:50,lineHeight:1.1,marginTop:20}}>One launch. Multiple waves.</div>
  <div style={{position:'relative',marginTop:46,borderLeft:'3px solid #547f92',paddingLeft:30,display:'flex',flexDirection:'column',gap:26}}>
   {[{date:'NOV 10',name:'Pre-load',note:'Early full downloads',color:CYAN},{date:'NOV 19',name:'Release',note:'New full downloads',color:GREEN},{date:'AT LAUNCH',name:'Update',note:'Earlier players receive a patch',color:'#BAA2F3'}].map((item,i)=><div key={item.name} style={{opacity:i===0?1:i===1?Math.max(.15,opacity):Math.max(.15,payoff*.65+.35),position:'relative',padding:'15px 20px 15px 24px',border:'1px solid '+(i===0&&(restored>.5||focus>.5)?CYAN:'#34516a'),background:'linear-gradient(110deg,#182637,#101b28)',borderRadius:13}}>
    <div style={{position:'absolute',left:-43,top:25,width:21,height:21,borderRadius:12,background:item.color,border:'3px solid #101b28'}}/>
    <div style={{fontSize:25,color:item.color,letterSpacing:1.2}}>{item.date}</div><div style={{fontSize:41,marginTop:2}}>{item.name}</div><div style={{...cap,fontSize:26,marginTop:4}}>{item.note}</div>
   </div>)}
  </div>
 </div>;
}
function DownloadPayload({reveal,volume}:{reveal:number;volume:number}){
 const {file,fold,arrow}=useMemo(()=>{
  const file=new Shape();file.moveTo(-.93,-1.07);file.lineTo(.93,-1.07);file.lineTo(.93,.52);file.lineTo(.37,1.07);file.lineTo(-.93,1.07);file.closePath();
  const fold=new Shape();fold.moveTo(.37,1.07);fold.lineTo(.37,.52);fold.lineTo(.93,.52);fold.closePath();
  const arrow=new Shape();arrow.moveTo(-.18,.43);arrow.lineTo(.18,.43);arrow.lineTo(.18,-.18);arrow.lineTo(.48,-.18);arrow.lineTo(0,-.69);arrow.lineTo(-.48,-.18);arrow.lineTo(-.18,-.18);arrow.closePath();
  return {file,fold,arrow};
 },[]);
 return <group position={[2.45,-1.06+.16*reveal,1.3]} scale={Math.max(.001,reveal)*(.91+.09*volume)}>
  <mesh position={[0,0,-.2]}><extrudeGeometry args={[file,{depth:.30,bevelEnabled:true,bevelThickness:.045,bevelSize:.045,bevelSegments:2,steps:1}]}/><meshStandardMaterial color="#354450" metalness={.67} roughness={.45}/></mesh>
  <mesh position={[0,0,.151]}><shapeGeometry args={[file]}/><meshStandardMaterial color="#1e3341" metalness={.38} roughness={.54}/></mesh>
  <mesh position={[0,0,.161]}><shapeGeometry args={[fold]}/><meshStandardMaterial color="#667683" metalness={.55} roughness={.47}/></mesh>
  <mesh position={[0,-.02,.171]}><shapeGeometry args={[arrow]}/><meshBasicMaterial color={CYAN} toneMapped={false}/></mesh>
 </group>;
}
function Timeline({hours,rate,alpha,frame,color}:{hours:number;rate:number;alpha:number;frame:number;color:string}){
 const w=timeWindowWidth(hours),slots=slotPositions(hours);
 return <div style={{...fade(alpha),marginTop:22}}>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'baseline'}}><span style={{fontSize:40,color}}>{hours} h</span><span style={{fontSize:38,fontVariantNumeric:'tabular-nums'}}>{rate.toFixed(2)} Tbps <span style={{...cap,fontSize:24}}>average</span></span></div>
 <svg width="680" height="64" viewBox="0 0 680 64" style={{display:'block',marginTop:8}}>
  <rect x="5" y="12" width="660" height="37" rx="8" fill="#121e2c" stroke="#304655"/>
  <rect x="5" y="12" width={w} height="37" rx="7" fill="#1e3341" stroke={color}/>
  {slots.map((x,i)=><rect key={i} x={5+x-w/30} y="17" width={Math.max(1,w/15)} height="27" rx="2" fill={color} opacity={.5+.45*Math.sin(frame*(hours===2?.24:.08)+i*.8)**2}/>)}
 </svg></div>;
}
export const Shot02GeneratedScene:React.FC<Shot02Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT02_FORMAT');
 validateShot02(p,p.previewOnly===false);
 const s=shot02State(frame,p),c=p.cueFrames;
 const termAlpha=atGlossaryCardOpacity(frame,p.termStartFrame,c.SHOT02_B08);
 const oldTakeaway=(1-s.model)*(1-s.term)*s.previous.payoff;
 const dateFocus=s.preloadFocus*(1-s.model);
 return <ATBackground><AbsoluteFill style={base}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:s.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <ATCameraRigV2 lookX={s.lookX} zoom={s.zoom}/>
 <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 progress={s.progress} storage={0} position={[-2.35,0,1.1]}/></Suspense>
 {s.modelAlpha>.005&&<DownloadPayload reveal={s.modelAlpha} volume={s.volume}/>}

 {s.exit>.005&&<group><MachinedHousing size={[.48,.18,2.1]} position={[10.2,.08,1.7]} color="#354450"/><ATTrafficPathV2 from={[-.6,.055,1.7]} to={[10.2,.055,1.7]} frame={frame} opacity={s.exit} /></group>}
 </ThreeCanvas>
 <Calendar opacity={s.calendar} payoff={s.previous.payoff} focus={s.preloadFocus*(1-s.model)} restored={s.term}/>
 <div style={{position:'absolute',right:88,bottom:82,width:700,fontSize:32,color:CYAN,fontWeight:700,...fade(dateFocus)}}>NOV 10 → NOV 19 · 9 DAYS</div>
 <div style={{position:'absolute',left:112,bottom:88,width:960,fontSize:43,lineHeight:1.13,color:GREEN,fontWeight:700,...fade(oldTakeaway)}}>ONE RELEASE.<br/>SEVERAL DEMAND WAVES.</div>
 <div style={{position:'absolute',right:96,top:112,width:700,...fade(s.modelAlpha)}}>
 <div style={{fontSize:43}}>1,000,000 × 200 GB</div>
 <div style={{...fade(s.volume),marginTop:17}}><div style={{fontSize:112,lineHeight:1,color:CYAN,fontVariantNumeric:'tabular-nums'}}>200 PB</div><div style={{fontSize:30,marginTop:7}}>TOTAL VIEWER DATA</div></div>
 <Timeline hours={24} rate={AVERAGE_LONG} alpha={s.long} frame={frame} color={GREEN}/>
 <Timeline hours={2} rate={AVERAGE_SHORT} alpha={s.short} frame={frame} color={AMBER}/>
 <div style={{...fade(s.payoff),display:'flex',alignItems:'center',gap:25,marginTop:22}}><span style={{fontSize:94,color:AMBER,lineHeight:1}}>12×</span><span style={{fontSize:33,lineHeight:1.15}}>REQUIRED AVERAGE<br/>THROUGHPUT</span></div>
 </div>
 <div style={{position:'absolute',left:'50%',bottom:38,transform:'translateX(-50%)',opacity:termAlpha,width:'max-content',maxWidth:1720,display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px',boxSizing:'border-box'}}>
 <div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2}}>TERM</div><div style={{fontSize:34,color:'#ffb76a',whiteSpace:'nowrap'}}>Pre-loading</div></div>
 <div style={{fontSize:30,lineHeight:1.2}}>Delivering content to a device before it becomes available for use.</div>
 </div>
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot02PreviewProps=PREVIEW;

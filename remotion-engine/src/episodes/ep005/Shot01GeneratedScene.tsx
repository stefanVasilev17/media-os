import React,{Suspense} from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,ATCameraRigV2,ATTrafficPathV2,MachinedHousing} from './PremiumConsole';
import {shot01State,validateShot01,TERM_TITLE,TERM_BODY,PREVIEW_PROPS,CLIENT_FIELD_COUNT,clientFieldCell,TERM_BOTTOM} from './Shot01State';
import type {Shot01Props} from './Shot01State';
const WHITE='#E4EBF2',CYAN='#81D6E8',GREEN='#85D4A7',ORANGE='#F28C38';
const baseStyle:React.CSSProperties={fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'};
const info:React.CSSProperties={position:'absolute',right:100,top:170,width:690,pointerEvents:'none'};
const cap:React.CSSProperties={fontSize:29,lineHeight:1.28,color:'#a8bdcd',fontWeight:500,letterSpacing:'0'};
const fade=(opacity:number):React.CSSProperties=>({opacity,transform:'translateY('+((1-opacity)*14)+'px)'});
function Metric({value,title,scope,source,opacity}:{value:string;title:string;scope:string;source?:string;opacity:number}){
 return <div style={{...info,...fade(opacity)}}><div style={{fontSize:132,lineHeight:1,fontWeight:750,color:CYAN,fontVariantNumeric:'tabular-nums'}}>{value}</div><div style={{fontSize:43,lineHeight:1.12,marginTop:16,fontWeight:700}}>{title}</div><div style={{...cap,marginTop:24}}>{scope}</div>{source&&<div style={{...cap,fontSize:25,marginTop:18}}>{source}</div>}</div>;
}
function DemandCalendar({opacity,payoff}:{opacity:number;payoff:number}){
 return <div style={{position:'absolute',right:88,top:160,width:700,...fade(opacity)}}>
  <div style={{...cap,color:CYAN,letterSpacing:2}}>RELEASE TIMELINE · SCHEMATIC</div>
  <div style={{fontSize:50,lineHeight:1.1,marginTop:20}}>One launch. Multiple waves.</div>
  <div style={{position:'relative',marginTop:46,borderLeft:'3px solid #547f92',paddingLeft:30,display:'flex',flexDirection:'column',gap:26}}>
   {[{date:'NOV 10',name:'Pre-load',note:'Early full downloads',color:CYAN},{date:'NOV 19',name:'Release',note:'New full downloads',color:GREEN},{date:'AT LAUNCH',name:'Update',note:'Earlier players receive a patch',color:'#BAA2F3'}].map((item,i)=><div key={item.name} style={{opacity:i===0?1:i===1?Math.max(.15,opacity):Math.max(.15,payoff*.65+.35),position:'relative',padding:'15px 20px 15px 24px',border:'1px solid #34516a',background:'linear-gradient(110deg,#182637,#101b28)',borderRadius:13}}>
     <div style={{position:'absolute',left:-43,top:25,width:21,height:21,borderRadius:12,background:item.color,border:'3px solid #101b28'}}/>
     <div style={{fontSize:25,color:item.color,letterSpacing:1.2}}>{item.date}</div><div style={{fontSize:41,marginTop:2}}>{item.name}</div><div style={{...cap,fontSize:26,marginTop:4}}>{item.note}</div>
   </div>)}
  </div>
 </div>;
}
export const Shot01GeneratedScene:React.FC<Shot01Props>=props=>{
 const frame=useCurrentFrame(),config=useVideoConfig();
 if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==props.durationInFrames)throw Error('EP005_SHOT01_DIMENSION_OR_DURATION_MISMATCH');
 validateShot01(props,props.previewOnly===false);
 const s=shot01State(frame,props),c=props.cueFrames;
 const termAlpha=atGlossaryCardOpacity(frame,props.termStartFrame,c.SHOT01_B04);
 return <ATBackground><AbsoluteFill style={baseStyle}>
  <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
  <AbsoluteFill style={{opacity:.12+.88*s.entrance}}><ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:119,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV2 lookX={s.lookX} zoom={s.zoom}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Suspense fallback={null}><ATConsoleV2 progress={s.progress} storage={s.storage} position={[-2.35,-.28*(1-s.entrance),1.1]} scale={.94+.06*s.entrance}/></Suspense>
   {s.field>.005&&<group>
    {Array.from({length:CLIENT_FIELD_COUNT},(_,i)=>{const cell=clientFieldCell(i,frame,s.field,c.SHOT01_B02);const [x,y,z]=cell.position;return cell.visible?<group key={i}>
      <ATConsoleV2 position={cell.position} scale={cell.scale} progress={Math.min(.9,.18+i*.052+s.progress*.26)} storage={0} hero={false}/>
      <ATTrafficPathV2 from={[x,y+.055,z+.22]} to={[11.15+.4*cell.row,y+.055,z+.22]} frame={frame} offset={i*.17} opacity={s.field*.78*cell.reveal}/>
    </group>:null;})}
    {Array.from({length:3},(_,row)=>{const cell=clientFieldCell(row*4,frame,s.field,c.SHOT01_B02);const [,y,z]=cell.position;return cell.visible?<MachinedHousing key={row} size={[.16,.13,.65]} position={[11.15+.4*row,y+.08,z+.22]} color="#496878"/>:null;})}
   </group>}
  </ThreeCanvas></AbsoluteFill>
  <Metric value="3.6×" title="NORMAL DAILY PEAK" scope="CloudFront game-download traffic · Nov 10, 2026" source="Source: AWS · Nov 23, 2026" opacity={s.metric}/>
  <div style={{position:'absolute',left:'50%',bottom:TERM_BOTTOM,transform:'translateX(-50%)',opacity:termAlpha,width:'max-content',maxWidth:1720,display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px',boxSizing:'border-box',pointerEvents:'none'}}>
    <div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2,lineHeight:1.1}}>TERM</div><div style={{fontSize:34,color:'#ffb76a',lineHeight:1.16,marginTop:5,whiteSpace:'nowrap'}}>{TERM_TITLE}</div></div>
    <div style={{fontSize:30,lineHeight:1.2,maxWidth:870,flexShrink:1}}>{TERM_BODY}</div>
    <div style={{...cap,fontSize:24,lineHeight:1.15,textAlign:'right',flexShrink:0,borderLeft:'1px solid #53606a',paddingLeft:23}}>NOV 10<br/>9 DAYS BEFORE RELEASE</div>
  </div>
  <Metric value="212 GB" title="UP TO" scope="Required free space · Device-dependent" opacity={s.storage}/>
  <div style={{...info,top:160,...fade(s.scope)}}><div style={{fontSize:98,lineHeight:1,color:CYAN}}>3.6×</div><div style={{fontSize:46,marginTop:18,lineHeight:1.15}}>GAME-DOWNLOAD TRAFFIC</div><div style={{fontSize:38,color:WHITE,marginTop:17}}>Not GTA VI only.</div></div>
  <DemandCalendar opacity={s.calendar} payoff={s.payoff}/>
  <div style={{position:'absolute',left:112,bottom:88,width:960,fontSize:43,lineHeight:1.13,color:GREEN,fontWeight:700,...fade(s.payoff)}}>ONE RELEASE.<br/>SEVERAL DEMAND WAVES.</div>
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot01PreviewProps=PREVIEW_PROPS;

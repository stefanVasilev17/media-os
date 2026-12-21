import React from 'react';
import {AbsoluteFill} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {PaymentHardware3D} from './PaymentHardware3D';
import {editorialBeat,premiumMotion,V8_DARK_GRADE} from './premiumMotion';
const CY='#81D6E8',MINT='#85D4A7',AMBER='#FFB06A',WHITE='#E4EBF2';
const beats=[
 {title:'A normal payment',sub:'One everyday purchase',term:'',detail:''},
 {title:'Tap your Visa card',sub:'A payment request begins',term:'CONTACTLESS',detail:'Card and terminal exchange payment data.'},
 {title:'What if RSA breaks?',sub:'HYPOTHETICAL SCENARIO',term:'RSA',detail:'A public-key cryptographic algorithm.'},
 {title:'Recovering the private key',sub:'HYPOTHETICAL SCENARIO',term:'KEY RECOVERY',detail:'The assumed break exposes the private key.'},
 {title:'Still approved.',sub:'HYPOTHETICAL SCENARIO',term:'APPROVAL',detail:'A successful payment is not proof of security.'},
 {title:'Is your money safe?',sub:'HYPOTHETICAL SCENARIO',term:'TRUST',detail:'The terminal cannot answer that question alone.'},
 null, // Scope remains in locked narration, not as a separate on-screen beat.
 {title:'Follow the payment',sub:'HYPOTHETICAL SCENARIO',term:'PAYMENT PATH',detail:'The next step is inside the infrastructure.'},
] as const;
export function PremiumPaymentWorld({frame,cues,duration}:{frame:number;cues:readonly number[];duration:number}){
 const s=premiumMotion(frame,cues,duration);
 const editorial=editorialBeat(frame,cues,duration,s);
 const beat=editorial.stage>=0?beats[editorial.stage]:null;
 const textAlpha=editorial.alpha;
 return <AbsoluteFill style={{background:V8_DARK_GRADE.base,overflow:'hidden',fontFamily:AT_FONT}}>
  <div aria-hidden style={{position:'absolute',inset:0,pointerEvents:'none',background:'radial-gradient(ellipse 66% 53% at 50% 56%,'+V8_DARK_GRADE.focus+' 0%,'+V8_DARK_GRADE.mid+' 42%,'+V8_DARK_GRADE.base+' 100%)'}}/>
  <div style={{position:'absolute',inset:0}}><PaymentHardware3D frame={frame} state={s} cues={cues} duration={duration}/></div>
  {beat&&<div style={{position:'absolute',left:100,right:100,top:82,fontFamily:AT_FONT,opacity:textAlpha,transform:'translateY('+((1-textAlpha)*12)+'px)'}}>
   <div style={{fontSize:27,fontWeight:700,letterSpacing:2,color:s.stage>=2?AMBER:CY}}>{beat.sub.toUpperCase()}</div>
   <div style={{fontSize:82,lineHeight:1.04,fontWeight:800,letterSpacing:'-.045em',color:WHITE,marginTop:16,textShadow:'0 6px 24px #02070D'}}>{beat.title}</div>
   <div style={{width:138,height:3,marginTop:24,background:editorial.stage===4?MINT:editorial.stage>=2?AMBER:CY,borderRadius:3}}/>
  </div>}
  {beat?.term&&<div style={{position:'absolute',left:100,right:100,bottom:58,display:'flex',alignItems:'center',gap:26,border:'2px solid '+AMBER,borderRadius:18,background:'linear-gradient(115deg,#302218,#141C28 54%)',padding:'21px 30px',boxShadow:'0 12px 40px #0008',opacity:textAlpha,transform:'translateY('+((1-textAlpha)*14)+'px)',fontFamily:AT_FONT}}>
   <div style={{borderRight:'1px solid #B47749',paddingRight:28,flexShrink:0,fontSize:34,fontWeight:750,letterSpacing:'.025em',whiteSpace:'nowrap',color:AMBER}}>{beat.term}</div>
   <div style={{fontSize:35,fontWeight:550,color:WHITE,lineHeight:1.18,letterSpacing:'-.015em'}}>{beat.detail}</div>
  </div>}
 </AbsoluteFill>;
}

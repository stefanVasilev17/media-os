import React from 'react';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {PaymentHardware3D} from './PaymentHardware3D';
import {ease,premiumMotion} from './premiumMotion';
const CY='#81D6E8',MINT='#85D4A7',AMBER='#FFB06A',WHITE='#E4EBF2';
const beats=[
 {title:'A normal payment',sub:'One everyday purchase',term:'',detail:''},
 {title:'Tap your Visa card',sub:'A payment request begins',term:'CONTACTLESS',detail:'Card and terminal exchange payment data.'},
 {title:'What if RSA breaks?',sub:'HYPOTHETICAL SCENARIO',term:'RSA',detail:'A public-key cryptographic algorithm.'},
 {title:'Recovering the private key',sub:'HYPOTHETICAL SCENARIO',term:'KEY RECOVERY',detail:'The assumed break exposes the private key.'},
 {title:'Still approved.',sub:'HYPOTHETICAL SCENARIO',term:'APPROVAL',detail:'A successful payment is not proof of security.'},
 {title:'Is your money safe?',sub:'HYPOTHETICAL SCENARIO',term:'TRUST',detail:'The terminal cannot answer that question alone.'},
 {title:'Only RSA is broken',sub:'HYPOTHETICAL SCENARIO',term:'',detail:''},
 {title:'Follow the payment',sub:'HYPOTHETICAL SCENARIO',term:'PAYMENT PATH',detail:'The next step is inside the infrastructure.'},
] as const;
export function PremiumPaymentWorld({frame,cues,duration}:{frame:number;cues:readonly number[];duration:number}){
 const s=premiumMotion(frame,cues,duration);
 const beat=s.stage>=0?beats[s.stage]:null;
 const next=s.stage<0?duration:cues[s.stage+1]??duration;
 const textAlpha=s.titleAlpha*(s.stage===7?1:ease((next-frame)/Math.max(1,Math.min(10,next-(cues[s.stage]??0)-1))));
 return <ATBackground>
  <div style={{position:'absolute',inset:0,background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
  <div style={{position:'absolute',inset:0}}><PaymentHardware3D frame={frame} state={s}/></div>
  {beat&&<div style={{position:'absolute',left:100,right:100,top:82,fontFamily:AT_FONT,opacity:textAlpha,transform:'translateY('+((1-textAlpha)*12)+'px)'}}>
   <div style={{fontSize:27,fontWeight:700,letterSpacing:2,color:s.stage>=2?AMBER:CY}}>{beat.sub.toUpperCase()}</div>
   <div style={{fontSize:82,lineHeight:1.04,fontWeight:800,letterSpacing:'-.045em',color:WHITE,marginTop:16,textShadow:'0 6px 24px #02070D'}}>{beat.title}</div>
   <div style={{width:138,height:3,marginTop:24,background:s.stage===4?MINT:s.stage>=2?AMBER:CY,borderRadius:3}}/>
  </div>}
  {beat?.term&&<div style={{position:'absolute',left:100,right:100,bottom:58,display:'flex',alignItems:'center',gap:26,border:'2px solid '+AMBER,borderRadius:18,background:'linear-gradient(115deg,#302218,#141C28 54%)',padding:'21px 30px',boxShadow:'0 12px 40px #0008',opacity:textAlpha,transform:'translateY('+((1-textAlpha)*14)+'px)',fontFamily:AT_FONT}}>
   <div style={{borderRight:'1px solid #B47749',paddingRight:28,flexShrink:0,fontSize:34,fontWeight:750,letterSpacing:'.025em',whiteSpace:'nowrap',color:AMBER}}>{beat.term}</div>
   <div style={{fontSize:35,fontWeight:550,color:WHITE,lineHeight:1.18,letterSpacing:'-.015em'}}>{beat.detail}</div>
  </div>}
 </ATBackground>;
}

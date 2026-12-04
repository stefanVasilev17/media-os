import React from 'react';
import {EP006_PALETTE as P} from './Shot01Palette';
import type {Shot01Cues,Shot01View} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const ease=(v:number)=>{const a=clamp(v);return a*a*(3-2*a);};

const StatusBar: React.FC = () => (
  <>
    <div style={{position:'absolute',left:34,top:22,fontSize:17,fontWeight:700,color:'#F7FAFF',letterSpacing:'-.02em'}}>9:41</div>
    <div style={{position:'absolute',right:31,top:23,display:'flex',alignItems:'center',gap:9}}>
      <div style={{display:'flex',alignItems:'flex-end',gap:2.5,height:14}}>{[5,8,11,14].map((h,i)=><div key={i} style={{width:3,height:h,borderRadius:2,background:i<3?'#F7FAFF':'rgba(247,250,255,.4)'}}/>)}</div>
      <svg width="18" height="14" viewBox="0 0 18 14"><path d="M2 5.4C6 2 12 2 16 5.4M5 8.3c2.4-2 5.6-2 8 0" fill="none" stroke="#F7FAFF" strokeWidth="1.7" strokeLinecap="round"/><circle cx="9" cy="11.5" r="1.2" fill="#F7FAFF"/></svg>
      <div style={{width:27,height:13,border:'1.4px solid rgba(247,250,255,.72)',borderRadius:4,padding:2,position:'relative'}}><div style={{height:'100%',width:'72%',background:'#F7FAFF',borderRadius:2}}/><div style={{position:'absolute',right:-3,top:4,width:2,height:5,borderRadius:1,background:'rgba(247,250,255,.72)'}}/></div>
    </div>
  </>
);


export function EP001IPhoneShell({frame,placement,children}:{frame:number;placement:React.CSSProperties;children:React.ReactNode}){
 const material=1,glassSheen=18+Math.sin(frame*.014)*3;
 return <div style={{...placement,overflow:'visible',isolation:'isolate',pointerEvents:'none'}}>
      <div style={{position:'absolute',left:-28,right:-28,top:-34,height:126,borderRadius:'50%',background:`radial-gradient(ellipse,rgba(123,198,255,${.12*material}) 0%,rgba(77,137,204,${.045*material}) 46%,transparent 72%)`,pointerEvents:'none'}}/>
      <div style={{position:'absolute',left:-6,top:147,width:6,height:66,borderRadius:'5px 0 0 5px',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',left:-6,top:242,width:6,height:108,borderRadius:'5px 0 0 5px',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',right:-6,top:202,width:6,height:142,borderRadius:'0 5px 5px 0',background:'linear-gradient(180deg,#B5C7D7,#334B62 47%,#8EA7BE)'}}/>
      <div style={{position:'absolute',inset:0,borderRadius:70,boxSizing:'border-box',padding:7,background:'linear-gradient(145deg,#DCE8F2 0%,#7893AA 9%,#1B2A39 24%,#060C12 47%,#2E4358 71%,#B4C8D8 91%,#E8F0F6 100%)',border:'1px solid rgba(226,241,252,.95)',boxShadow:`0 ${38+material*8}px ${76+material*10}px rgba(0,0,0,${.56+material*.06}),0 0 30px rgba(89,153,218,.13),inset 0 1px 0 rgba(255,255,255,.76),inset 0 -1px 0 rgba(0,0,0,.72)`}}>
        <div style={{position:'absolute',inset:4,borderRadius:67,border:'1px solid rgba(13,21,29,.94)',boxShadow:'inset 0 0 0 1px rgba(255,255,255,.10)',pointerEvents:'none'}}/>
        <div style={{position:'relative',width:'100%',height:'100%',boxSizing:'border-box',borderRadius:63,overflow:'hidden',background:'radial-gradient(circle at 50% 17%,#0A2036 0%,#061521 38%,#030911 100%)',border:'2px solid rgba(119,164,202,.42)',boxShadow:'inset 0 0 82px rgba(8,40,70,.27)'}}>
          <div style={{position:'absolute',width:620,height:620,left:-305,top:-165,borderRadius:'50%',border:'2px solid rgba(39,117,255,.35)',boxShadow:'0 0 42px rgba(26,91,255,.09)',transform:'rotate(-18deg)'}}/>
          <div style={{position:'absolute',width:570,height:570,right:-380,bottom:-190,borderRadius:'50%',border:'2px solid rgba(10,168,255,.47)',boxShadow:'0 0 42px rgba(20,126,255,.10)'}}/>
          <div style={{position:'absolute',inset:0,background:'linear-gradient(128deg,rgba(28,79,170,.13) 0%,transparent 31%,transparent 68%,rgba(0,127,217,.08) 100%)'}}/>
          <div style={{position:'absolute',left:`${glassSheen}%`,top:-120,width:148,height:1120,transform:'rotate(15deg)',background:`linear-gradient(90deg,transparent,rgba(220,241,255,${.055*material}),rgba(255,255,255,${.018*material}),transparent)`,pointerEvents:'none'}}/>
          <div style={{position:'absolute',inset:0,borderRadius:63,boxShadow:`inset 10px 0 24px rgba(148,211,255,${.025*material}),inset -12px 0 30px rgba(0,0,0,${.15+.08*material})`,pointerEvents:'none'}}/>
          <StatusBar/>
          <div style={{position:'absolute',left:'50%',top:14,width:116,height:34,transform:'translateX(-50%)',borderRadius:21,background:'#01050A',boxShadow:'0 3px 12px rgba(0,0,0,.58)'}}><div style={{position:'absolute',right:12,top:12,width:7,height:7,borderRadius:'50%',background:'#10213B',boxShadow:'0 0 4px rgba(61,107,190,.35)'}}/></div>

          <div style={{position:'absolute',inset:'65px 16px 31px',overflow:'hidden',borderRadius:37}}>{children}</div>
          <div style={{position:'absolute',bottom:11,left:'50%',width:142,height:7,transform:'translateX(-50%)',borderRadius:7,background:'rgba(231,242,255,.82)'}}/>
        </div>
      </div>
      <div style={{position:'absolute',left:'10%',right:'8%',bottom:-23,height:38,borderRadius:'50%',background:'radial-gradient(ellipse,rgba(40,183,255,.22),rgba(95,55,225,.08) 49%,transparent 75%)',transform:'rotateX(68deg)'}}/>
 </div>;
}

function AssistantMark({size=72,frame}:{size?:number;frame:number}){
 return <svg width={size} height={size} viewBox="0 0 96 96">
 <defs>
 <linearGradient id="ep006spark" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#F4F7FF"/><stop offset=".37" stopColor="#75EAFF"/><stop offset=".73" stopColor="#9F9CFF"/><stop offset="1" stopColor="#BC7AFF"/></linearGradient>
 <radialGradient id="ep006orb"><stop stopColor="#244768"/><stop offset=".67" stopColor="#141F45"/><stop offset="1" stopColor="#0E162C"/></radialGradient>
 <linearGradient id="ep006orbEdge" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#8DEAFF"/><stop offset=".49" stopColor="#4563A7"/><stop offset="1" stopColor="#AC83FF"/></linearGradient>
 </defs>
 <circle cx="48" cy="48" r="44" fill="url(#ep006orb)" stroke="url(#ep006orbEdge)" strokeWidth="1.5"/>
 <circle cx="48" cy="48" r="35" stroke="#6982CE" opacity=".23" fill="none"/>
 <g transform={'translate(48 48) rotate('+Math.sin(frame*.023)*7+') translate(-48 -48)'}>
 <path d="M47 13 C50 13 51 18 53 24 C57 35 62 40 73 44 C80 46 83 47 83 50 C83 53 78 54 72 56 C61 60 57 65 53 76 C51 82 50 85 47 85 C44 85 43 80 41 74 C37 63 32 59 21 55 C15 53 12 52 12 49 C12 46 17 45 23 43 C34 39 38 34 41 23 C43 17 44 13 47 13Z" fill="url(#ep006spark)" opacity=".98"/>
 <path d="M47 21 C49 36 57 44 72 50 C57 52 50 61 47 76 C44 61 37 53 22 49 C37 44 44 36 47 21Z" fill="#F2F9FF" opacity=".42"/>
 </g>
 <circle cx="74" cy="22" r={2.6+Math.sin(frame*.08)*.6} fill="#C5E7FF"/>
 </svg>;
}
function FlightArtwork({frame,compact}:{frame:number;compact:boolean}){
 const drift=Math.sin(frame*.031)*2.8;
 return <svg width={compact?119:220} height={compact?119:220} viewBox="0 0 220 220" style={{display:'block',margin:'0 auto'}}>
 <defs>
 <radialGradient id="ep006flightHalo"><stop stopColor="#376FC4" stopOpacity=".6"/><stop offset=".56" stopColor="#5539A0" stopOpacity=".23"/><stop offset="1" stopColor="#182045" stopOpacity="0"/></radialGradient>
 <linearGradient id="ep006airWing" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#EAF8FF"/><stop offset=".47" stopColor="#ABC8E8"/><stop offset="1" stopColor="#6482BE"/></linearGradient>
 <linearGradient id="ep006airBody" x1="0" y1="0" x2="1" y2=".2"><stop stopColor="#7E93C0"/><stop offset=".32" stopColor="#F5FBFF"/><stop offset=".67" stopColor="#E3F3FF"/><stop offset="1" stopColor="#7796C9"/></linearGradient>
 <linearGradient id="ep006engine" x1="0" y1="0" x2="1" y2="0"><stop stopColor="#4A6797"/><stop offset=".48" stopColor="#D0ECFF"/><stop offset="1" stopColor="#6079AF"/></linearGradient>
 </defs>
 <circle cx="110" cy="110" r="108" fill="url(#ep006flightHalo)"/>
 <circle cx="110" cy="110" r="89" fill="#24355D" fillOpacity=".31" stroke="#7696DD" strokeOpacity=".33"/>
 <circle cx="110" cy="110" r="72" stroke="#A3AFFF" strokeOpacity=".17" fill="none"/>
 <path d="M35 145 Q89 188 181 71" fill="none" stroke="#76DAF8" strokeWidth="1.5" strokeDasharray="3 7" opacity=".57"/>
 <g transform={'translate(110 '+(110+drift)+') rotate(35) translate(-110 -110)'}>
 <path d="M110 31 C100 36 99 53 99 77 L99 93 L47 128 Q42 133 43 139 L44 145 L99 123 L101 160 L77 179 L77 186 L110 176 L143 186 L143 179 L119 160 L121 123 L176 145 L177 139 Q178 133 173 128 L121 93 L121 77 C121 53 120 36 110 31Z" fill="#080F26" transform="translate(4 7)" opacity=".65"/>
 <path d="M102 91 L48 126 Q42 130 42 138 L44 145 L102 124 Z M118 91 L172 126 Q178 130 178 138 L176 145 L118 124Z" fill="url(#ep006airWing)" stroke="#93B7E2" strokeWidth="1.2"/>
 <path d="M102 151 L77 176 Q75 179 77 186 L107 176 L113 176 L143 186 Q145 179 143 176 L118 151Z" fill="url(#ep006airWing)" stroke="#8DA8D3" strokeWidth="1"/>
 <rect x="74" y="113" width="13" height="29" rx="6.5" fill="url(#ep006engine)"/><rect x="133" y="113" width="13" height="29" rx="6.5" fill="url(#ep006engine)"/>
 <ellipse cx="80.5" cy="117" rx="4" ry="3" fill="#1B304C"/><ellipse cx="139.5" cy="117" rx="4" ry="3" fill="#1B304C"/>
 <path d="M110 29 C102 34 99 47 99 65 L100 139 C101 163 105 177 110 181 C115 177 119 163 120 139 L121 65 C121 47 118 34 110 29Z" fill="url(#ep006airBody)" stroke="#E3F1FF" strokeOpacity=".64"/>
 <path d="M103 48 Q110 43 117 48 L118 55 Q110 52 102 55Z" fill="#304B78" stroke="#6D93C9" strokeWidth=".8"/>
 <path d="M110 63 L110 155" stroke="#FFF" strokeOpacity=".56" strokeWidth="1.4"/>
 <path d="M45 138 L98 119 M175 138 L122 119" stroke="#DAF2FF" strokeOpacity=".76" strokeWidth="1.4"/>
 <circle cx="44" cy="140" r="3" fill="#BB9DFF"/><circle cx="176" cy="140" r="3" fill="#5EF5DF"/>
 </g>
 </svg>;
}
function ClosedMark({confirmed}:{confirmed:boolean}){
 return <svg width="142" height="142" viewBox="0 0 120 120">
 <defs><linearGradient id="ep006closed" x2="1" y2="1"><stop stopColor={confirmed?P.authority:'#81A3DB'}/><stop offset="1" stopColor={confirmed?'#6749D6':'#334E80'}/></linearGradient></defs>
 <circle cx="60" cy="60" r="55" fill="#17243E" stroke="url(#ep006closed)" strokeWidth="2"/>
 <circle cx="60" cy="60" r="44" fill="#202C4B" stroke="#5B71AA" strokeOpacity=".45"/>
 {confirmed?<path d="M39 61l14 14 29-34" stroke="url(#ep006closed)" strokeWidth="8" fill="none" strokeLinecap="round" strokeLinejoin="round"/>:<><path d="M45 55V44a15 15 0 0 1 30 0v11" fill="none" stroke="#ACC5EB" strokeWidth="5"/><rect x="36" y="54" width="48" height="36" rx="10" fill="url(#ep006closed)"/><circle cx="60" cy="68" r="4" fill="#13243E"/><path d="M60 68v9" stroke="#13243E" strokeWidth="3" strokeLinecap="round"/></>}
 </svg>;
}
export function FlightAssistantDisplay({frame:f,cues:c,phase}:{frame:number;cues:Shot01Cues;phase:Shot01View['phase']}){
 const closed=f>=c.close,approved=f>=c.confirm,active=f>=c.intent;
 const appearance=ease((f-c.open+1)/18);
 const pressed=approved?1-.04*Math.max(0,1-(f-c.confirm)/10):1;
 if(closed||phase!=='REQUEST')return <div style={{position:'absolute',inset:0,display:'flex',flexDirection:'column',alignItems:'center',justifyContent:'center',gap:23,background:'radial-gradient(ellipse at 50% 45%,#20274F 0%,#101C36 38%,#080E21 100%)'}}>
 <ClosedMark confirmed={!closed&&approved}/><div style={{fontSize:42,fontWeight:700,color:closed?'#B7CCE8':'#F2E9FF'}}>{closed?'Locked':'Confirmed'}</div>
 </div>;
 return <div style={{position:'absolute',inset:0,padding:'20px 20px 12px',boxSizing:'border-box',background:'radial-gradient(ellipse at 42% 16%,#213D70 0%,#1A224B 34%,#0B1429 70%,#091223 100%)',color:'#F4F7FF'}}>
 <div style={{height:75,display:'flex',alignItems:'center',gap:14}}><AssistantMark size={63} frame={f}/><div style={{fontSize:32,fontWeight:730,letterSpacing:'-.04em'}}>AI assistant</div></div>
 <div style={{position:'absolute',left:20,right:20,top:117,height:active?520:472,borderRadius:34,overflow:'hidden',background:'linear-gradient(145deg,rgba(65,102,166,.48),rgba(25,34,72,.72) 54%,rgba(16,25,48,.94))',border:'1.5px solid rgba(168,196,255,.35)',boxShadow:'inset 0 1px 0 rgba(255,255,255,.13),0 18px 37px rgba(2,7,23,.32)',padding:'18px 21px',boxSizing:'border-box'}}>
 <div style={{opacity:appearance,transform:'translateY('+((1-appearance)*12)+'px)'}}><FlightArtwork frame={f} compact={active}/></div>
 <div style={{fontSize:active?31:39,fontWeight:740,lineHeight:1.12,textAlign:'center',letterSpacing:'-.03em',marginTop:active?7:15}}>{active?'Find a flight':'How can I help?'}</div>
 {!active&&<div style={{margin:'17px auto 0',textAlign:'center',fontSize:26,color:'#C4D2EE',lineHeight:1.2}}>Tell me what you need.</div>}
 {active&&<div style={{display:'flex',flexDirection:'column',gap:12,marginTop:19}}>
 <div style={{background:'rgba(9,18,40,.57)',borderRadius:20,padding:'14px 15px',display:'flex',alignItems:'center',justifyContent:'space-between',minHeight:70,boxSizing:'border-box'}}><div><div style={{fontSize:20,color:'#B8CCE9'}}>From</div><div style={{fontSize:30,fontWeight:730}}>NYC</div></div><svg width="34" height="34" viewBox="0 0 32 32"><path d="M5 16h22m-8-8 8 8-8 8" stroke={P.information} strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" fill="none"/></svg><div style={{textAlign:'right',opacity:f>=c.destination?1:0}}><div style={{fontSize:20,color:'#B8CCE9'}}>To</div><div style={{fontSize:30,fontWeight:730}}>London</div></div></div>
 <div style={{fontSize:27,color:'#DBE5F8',opacity:f>=c.departure?1:0}}>Next Friday</div>
 <div style={{padding:'13px 15px',borderRadius:20,background:'linear-gradient(110deg,rgba(26,104,121,.48),rgba(30,53,95,.56))',border:'1px solid rgba(83,226,245,.36)',opacity:f>=c.budget?1:0}}><div style={{fontSize:56,lineHeight:1,color:P.information,fontWeight:760}}>$500</div><div style={{fontSize:25,color:'#C9EAF3',marginTop:5}}>Maximum{f>=c.fees?' · all fees':''}</div></div>
 </div>}
 </div>
 <div style={{position:'absolute',left:20,right:20,bottom:29,height:72,borderRadius:24,background:f>=c.booking?'linear-gradient(120deg,#7257D8,#507ACD 48%,#237FAD)':'rgba(98,121,176,.17)',border:'1px solid rgba(175,203,255,.46)',display:'flex',alignItems:'center',justifyContent:'center',fontSize:31,fontWeight:730,boxShadow:f>=c.booking?'0 8px 26px rgba(87,92,224,.29),inset 0 1px 0 rgba(255,255,255,.22)':'none',opacity:f>=c.booking?1:.53,transform:'scale('+pressed+')'}}>{f>=c.booking?'Authorize':'Tell me more'}</div>
 </div>;
}

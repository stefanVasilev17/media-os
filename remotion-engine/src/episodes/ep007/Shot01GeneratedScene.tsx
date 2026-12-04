import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {EP001IPhoneShell} from './Shot01IPhone';
export const EP007_SHOT01_COMPOSITION='EP007-SHOT01-RSA-TRUST-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
const IDS=['S01_B01','S01_B02','S01_B03','S01_B04','S01_B05','S01_B06','S01_B07','S01_B08','S01_B09'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string};
const CY='#68E4EF',OR='#FFAD67',VI='#B7A2FF',GREEN='#74E8B0',WHITE='#F1F6FF';
const clamp=(x:number)=>Math.max(0,Math.min(1,x));
const smooth=(x:number)=>{const a=clamp(x);return a*a*(3-2*a);};
function Pod({x,y,w,h,children,accent=CY,opacity=1}:{x:number;y:number;w:number;h:number;children:React.ReactNode;accent?:string;opacity?:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <ellipse cx={w/2+20} cy={h+52} rx={w*.67} ry={45} fill="#010611" opacity=".8"/>
 <path d={`M-23 ${h+20} L${w-10} ${h-8} L${w+54} ${h+15} L40 ${h+58} Z`} fill="url(#base)" stroke="#486781" strokeWidth="2"/>
 <path d={`M-23 ${h+20} V${h+34} L40 ${h+72} L${w+54} ${h+29} V${h+15} L40 ${h+58} Z`} fill="#0B182A" stroke="#30455E" strokeWidth="2"/>
 <path d={`M0 0 L32 -25 H${w+32} L${w} 0 Z`} fill="url(#top)" stroke="#7C9BB0" strokeWidth="2"/>
 <path d={`M${w} 0 L${w+32} -25 V${h-25} L${w} ${h} Z`} fill="url(#side)" stroke="#53768E" strokeWidth="2"/>
 <rect width={w} height={h} rx="13" fill="url(#metal)" stroke="#7894AA" strokeWidth="2"/>
 <rect x="14" y="13" width={w-28} height={h-26} rx="9" fill="#091827" stroke="#395B72" strokeWidth="2"/>
 <path d={`M20 5 H${w-20}`} stroke={accent} strokeWidth="3" opacity=".8"/>
 {[[8,8],[w-8,8],[8,h-8],[w-8,h-8]].map(([a,b],i)=><circle key={i} cx={a} cy={b} r="3" fill="#B7C7D6"/>)}{children}
 </g>;
}
function Label({x,y,text,sub,color=OR,opacity=1}:{x:number;y:number;text:string;sub?:string;color?:string;opacity?:number}){
 const w=Math.max(142,text.length*15+38);
 return <g opacity={opacity} transform={`translate(${x} ${y})`}><rect x={-w/2} y="-29" width={w} height="48" rx="8" fill="#171D27" stroke={color} strokeWidth="1.5"/><text textAnchor="middle" y="3" fill={color} fontSize="27" fontWeight="700">{text}</text>{sub&&<text textAnchor="middle" y="48" fill="#B8CBDE" fontSize="23">{sub}</text>}</g>;
}
function Flow({from,to,f,start,end,color=CY,active=true}:{from:[number,number];to:[number,number];f:number;start:number;end:number;color?:string;active?:boolean}){
 const [x,y]=from,[u,v]=to;const dx=u-x,dy=v-y;
 const count=Math.max(1,Math.floor((end-start)/38));
 return <g opacity={active?1:.13}>
 <path d={`M${x} ${y} L${u} ${v}`} stroke={color} strokeWidth="15" opacity=".07"/>
 <path d={`M${x} ${y} L${u} ${v}`} stroke={color} strokeWidth="2.5" strokeDasharray="9 7" opacity=".65"/>
 {[from,to].map(([a,b],i)=><circle key={i} cx={a} cy={b} r="7" stroke={color} strokeWidth="2" fill="#0E2033"/>)}
 {active&&Array.from({length:Math.min(count,80)},(_,i)=>{const t0=start+i*38,t1=Math.min(t0+58,end);if(f<t0||f>t1||t1<=t0)return null;const p=clamp((f-t0)/(t1-t0));return <g key={i} transform={`translate(${x+dx*p} ${y+dy*p})`} opacity={Math.min(1,p*8,(1-p)*8)}><rect x="-18" y="-10" width="36" height="20" rx="5" fill="#123D51" stroke={color} strokeWidth="2"/><path d="M-9 -3 H9 M-9 3 H4" stroke={color} strokeWidth="2"/></g>})}
 </g>;
}
export const Shot01GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT01'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(p.voiceTakeId??''))throw Error('EP007_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_REAL_CUE_CLOCK_REQUIRED');
 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=16)=>smooth((f-at)/Math.max(1,len)),fall=(at:number,len=16)=>1-rise(at,len);
 const update=rise(b)*fall(e,20),site=rise(d)*fall(e,18),verify=rise(e),crypto=rise(g),claim=rise(h,8),branch=rise(j),cta=rise(l,8)*fall(Math.max(l+8,n-12),12);
 const z=1.02+.025*rise(a)-.035*rise(b)+.03*rise(e)+.035*rise(g)-.045*rise(h)-.03*rise(j);
 const tx=12-20*rise(d)-35*rise(e)-22*rise(g)+48*rise(j)+15*rise(l);
 const ty=10-4*rise(e)+8*rise(j);
 const verifiedAt=e+Math.max(1,Math.min(24,g-e-1));
 const status=f<verifiedAt?'Establishing secure session':'Illustrative secure session';
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 68% 47%,#18304B 0%,#101C32 40%,#050B16 78%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,transformOrigin:'960px 540px',transform:`translate(${tx}px,${ty}px) scale(${z})`}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>
 <linearGradient id="metal" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#344D64"/><stop offset=".25" stopColor="#14283C"/><stop offset=".72" stopColor="#243B51"/><stop offset="1" stopColor="#0E1828"/></linearGradient>
 <linearGradient id="top" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#8EA6B7"/><stop offset=".35" stopColor="#3B5973"/><stop offset="1" stopColor="#172C42"/></linearGradient>
 <linearGradient id="side"><stop stopColor="#243D53"/><stop offset="1" stopColor="#0C1726"/></linearGradient>
 <linearGradient id="base"><stop stopColor="#334E64"/><stop offset="1" stopColor="#142338"/></linearGradient>
 <radialGradient id="core"><stop stopColor="#8372D6"/><stop offset=".45" stopColor="#35416F"/><stop offset="1" stopColor="#102239"/></radialGradient>
 </defs>
 {Array.from({length:19},(_,i)=><path key={'g'+i} d={`M${i*155-400} 1080 L${960+(i-9)*45} 420`} stroke="#7798B7" strokeWidth="1" opacity=".10"/>)}
 {[650,735,825,930,1050].map(y=><path key={y} d={`M0 ${y} H1920`} stroke="#7798B7" opacity=".13"/>)}
 <path d="M146 805 L442 805 L527 861 L226 861 Z" fill="url(#base)" stroke="#607F96" strokeWidth="2"/>
 <path d="M146 805 V823 L226 879 H527 V861 H226 Z" fill="#0E1E31" stroke="#334B64"/>
 <Flow from={[474,700]} to={[1390,700]} f={f} start={a} end={n-1} active={f>=a}/>
 <Flow from={[1390,731]} to={[474,731]} f={f} start={verifiedAt} end={n-1} color={GREEN} active={f>=verifiedAt}/>
 <Pod x={1390} y={490} w={310} h={260} opacity={.27+.73*rise(a)}>
 {Array.from({length:3},(_,i)=><g key={i} transform={`translate(30 ${35+i*64})`}><rect width="250" height="49" rx="6" fill="url(#metal)" stroke="#486F8A"/><rect x="15" y="10" width="95" height="29" rx="4" fill="#102337" stroke="#355A76"/>{Array.from({length:8},(_,q)=><path key={q} d={`M${126+q*12} 12 v25`} stroke="#7893AD" opacity=".65"/>)}<circle cx="24" cy="24" r="5" fill={f>=a?CY:'#405B70'}/><path d="M42 20 H90 M42 28 H78" stroke={CY} opacity=".7"/></g>)}
 </Pod>
 <Label x={1545} y={835} text="TLS endpoint" sub={status} opacity={.27+.73*rise(a)} color={CY}/>
 <g opacity={update}>
 <path d="M466 370 Q540 245 680 245" fill="none" stroke={VI} strokeWidth="2.5" strokeDasharray="9 8"/>
 <Pod x={680} y={190} w={205} h={150} accent={VI}>
 <path d="M52 39 H121 L151 65 V119 H52 Z" fill="#253F59" stroke={VI} strokeWidth="2"/>
 <path d="M121 39 V65 H151 M70 78 H131 M70 92 H119" stroke="#D3CCFF" strokeWidth="2"/>
 <circle cx="145" cy="109" r="22" fill="#123C39" stroke={GREEN} strokeWidth="2"/><path d="M135 109 l7 7 12 -14" stroke={GREEN} strokeWidth="3" fill="none"/>
 </Pod><Label x={780} y={435} text="Software update" color={VI}/>
 </g>
 <g opacity={site}><Label x={1545} y={410} text="Secure website" sub="Illustrative connection" color={CY}/></g>
 <g opacity={verify}>
 <path d="M474 430 H605 V353 H680" fill="none" stroke={VI} strokeWidth="2.5" strokeDasharray="7 7"/>
 <Flow from={[1390,505]} to={[1030,460]} f={f} start={e} end={verifiedAt} color={VI}/>
 <Pod x={680} y={300} w={318} h={220} accent={VI}>
 <g transform="translate(40 43)"><rect width="98" height="123" rx="6" fill="#21405A" stroke="#79B4D4" strokeWidth="2"/><path d="M16 23 H79 M16 40 H70 M16 57 H65" stroke="#A3C9DC" strokeWidth="3"/><circle cx="65" cy="87" r="17" fill="#234862" stroke={VI} strokeWidth="2"/></g>
 <path d="M140 107 H179" stroke={VI} strokeWidth="3"/>
 <g transform="translate(225 107)"><circle r="41" fill="url(#core)" stroke={VI} strokeWidth="3"/><circle r="31" fill="none" stroke="#D0BFFF" strokeDasharray="5 6" transform={`rotate(${f*1.6})`}/><path d="M-16 0 l11 11 22 -26" fill="none" stroke={GREEN} strokeWidth="5" opacity={rise(verifiedAt,7)}/></g>
 <text x="159" y="195" textAnchor="middle" fontSize="22" fill="#D9E7F5">Certificate + signature</text>
 </Pod>
 <Label x={839} y={612} text="Identity verification" sub="Client-side trust check" color={OR}/>
 </g>
 <g opacity={crypto}>
 <path d="M1025 372 H1080 V260 H1120" stroke={VI} strokeWidth="3" strokeDasharray="6 6" fill="none"/>
 <Pod x={1120} y={155} w={210} h={195} accent={VI}>
 <g transform="translate(105 96)"><circle r="64" fill="url(#core)" stroke="#A999F3" strokeWidth="2"/><circle r="48" stroke={VI} strokeDasharray="8 6" fill="none" transform={`rotate(${f*1.2})`}/><circle r="31" stroke={CY} strokeWidth="2" fill="#11253D"/><path d="M-16 -5 H16 M-16 6 H16" stroke={CY} strokeWidth="3"/>{Array.from({length:8},(_,i)=><path key={i} d="M0 -63 V-76" stroke={VI} strokeWidth="2" transform={`rotate(${i*45})`}/>)}</g>
 </Pod>
 <Label x={1225} y={440} text={f>=h?'RSA-2048':'Cryptographic engine'} color={OR}/>
 </g>
 <g opacity={branch}><path d="M1050 751 Q1165 751 1165 795 V835" fill="none" stroke={OR} strokeWidth="2.5" strokeDasharray="10 10"/><path d="M1165 835 l-9 -14 M1165 835 l9 -14" stroke={OR} strokeWidth="2.5"/><path d="M1100 852 H1230 L1270 888 H1060 Z" fill="#332B30" stroke={OR} strokeDasharray="6 6"/><text x="1165" y="878" textAnchor="middle" fontSize="21" fill={OR}>Hypothetical</text></g>
 </svg>
 <EP001IPhoneShell frame={f} placement={{position:'absolute',left:154,top:218,width:500,height:900,transform:'scale(.64)',transformOrigin:'top left'}}>
 <div style={{position:'absolute',inset:0,padding:'52px 25px',boxSizing:'border-box',fontWeight:600}}>
 <div style={{fontSize:34,color:'#C7DEF4'}}>Banking</div><div style={{fontSize:58,marginTop:16,fontWeight:750}}>Your account</div>
 <div style={{marginTop:36,border:'2px solid #42748D',borderRadius:27,padding:24,background:'linear-gradient(135deg,#193A54,#132540)'}}><div style={{fontSize:27,color:'#8FAFCB'}}>Secure access</div><div style={{fontSize:45,marginTop:14}}>{f>=verifiedAt?'Connected':f>=a?'Connecting':'Open account'}</div><div style={{height:8,background:'#29495F',borderRadius:6,marginTop:26}}><div style={{height:8,width:`${f<verifiedAt?20+70*clamp((f-a)/Math.max(1,verifiedAt-a)):100}%`,background:CY,borderRadius:6}}/></div></div>
 <div style={{marginTop:36,borderRadius:20,padding:24,background:'#132A43',fontSize:30}}>Account overview<div style={{height:12,width:'70%',background:'#365570',borderRadius:6,marginTop:22}}/><div style={{height:12,width:'46%',background:'#365570',borderRadius:6,marginTop:16}}/></div>
 <div style={{marginTop:40,fontSize:29,color:CY}}>{f>=a?'Private connection':'Open banking app'}</div>
 </div></EP001IPhoneShell>
 </div>
 <div style={{position:'absolute',left:85,top:55,opacity:1-claim,fontSize:37,fontWeight:650,letterSpacing:-.5}}>Everyday digital trust</div>
 <div style={{position:'absolute',left:80,top:38,width:1010,opacity:claim}}><div style={{color:OR,fontSize:26,fontWeight:700,letterSpacing:2}}>UNCONFIRMED CLAIM · NOVEMBER 2026</div><div style={{fontSize:53,fontWeight:750,lineHeight:1.1,marginTop:10}}>{f>=k?'What would actually break?':'What if RSA were broken?'}</div><div style={{color:'#C1D1E2',fontSize:27,marginTop:10}}>Hypothetical scenario — no confirmed RSA break</div></div>
 <div style={{position:'absolute',left:80,bottom:52,fontSize:27,color:'#B8CCE0',opacity:claim*fall(l,12)}}>Normal illustrative infrastructure remains operational.</div>
 <div style={{position:'absolute',right:85,bottom:50,opacity:cta,transform:`translateY(${(1-cta)*16}px)`,display:'flex',gap:18,alignItems:'center',padding:'13px 20px',borderRadius:18,background:'#172B43',border:'1px solid #55718A',fontSize:27,fontWeight:700}}><span style={{color:CY}}>Like</span><span style={{color:'#D0D9E8'}}>·</span><span>Subscribe</span><span style={{color:OR,fontSize:22}}>Architectural Thinking</span></div>
 </AbsoluteFill>;
};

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

type Point=[number,number];
function Mark({x=0,y=0,size=20,color=GREEN}:{x?:number;y?:number;size?:number;color?:string}){
 return <path d={`M${x-size*.42} ${y} l${size*.3} ${size*.31} ${size*.65} ${-size*.7}`} fill="none" stroke={color} strokeWidth={Math.max(3,size*.17)} strokeLinecap="round" strokeLinejoin="round"/>;
}
function TechnicalTerm({x,y,text,opacity=1,accent=OR}:{x:number;y:number;text:string;opacity?:number;accent?:string}){
 const w=Math.max(138,text.length*15+30);
 return <g transform={`translate(${x} ${y})`} opacity={opacity}><rect x={-w/2} y="-21" width={w} height="43" rx="8" fill="#171B24" stroke={accent} strokeWidth="1.5"/><text textAnchor="middle" y="9" fontSize="26" fontWeight="680" fill={accent}>{text}</text></g>;
}
function PlainLabel({x,y,text,opacity=1}:{x:number;y:number;text:string;opacity?:number}){
 return <text x={x} y={y} textAnchor="middle" fill={WHITE} fontSize="29" fontWeight="650" opacity={opacity}>{text}</text>;
}
function Rail({points,f,start,end,color=CY,opacity=1,active=true,step=28,travel=64,dashed=false}:{points:Point[];f:number;start:number;end:number;color?:string;opacity?:number;active?:boolean;step?:number;travel?:number;dashed?:boolean}){
 const lengths=points.slice(1).map((p,i)=>Math.hypot(p[0]-points[i][0],p[1]-points[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);
 const route=points.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' ');
 const sample=(p:number):Point=>{let distance=clamp(p)*total;for(let i=0;i<lengths.length;i++){if(distance<=lengths[i]||i===lengths.length-1){const q=clamp(distance/Math.max(1,lengths[i]));return [points[i][0]+(points[i+1][0]-points[i][0])*q,points[i][1]+(points[i+1][1]-points[i][1])*q];}distance-=lengths[i];}return points[points.length-1];};
 const count=Math.max(0,Math.floor((end-start-travel)/step)+1);
 return <g opacity={opacity}>
 <path d={route} fill="none" stroke={color} strokeWidth="13" opacity=".045" strokeLinejoin="round"/>
 <path d={route} fill="none" stroke={color} strokeWidth="2.5" opacity={active?.75:.22} strokeLinejoin="round" strokeDasharray={dashed?'9 10':undefined}/>
 {active&&Array.from({length:Math.min(count,300)},(_,i)=>{const a=start+i*step,b=a+travel;if(f<a||f>b)return null;const p=(f-a)/travel,[x,y]=sample(p),o=Math.min(1,p*12,(1-p)*12);return <g key={i} transform={`translate(${x} ${y})`} opacity={o}><rect x="-20" y="-8" width="40" height="16" rx="4" fill="#0B2433" stroke={color} strokeWidth="1.7"/><path d="M-11 -3 H9 M-11 3 H4" stroke={color} strokeWidth="1.7"/></g>;})}
 </g>;
}
function Socket({x,y,color=CY}:{x:number;y:number;color?:string}){
 return <g transform={`translate(${x} ${y})`}><rect x="-7" y="-10" width="14" height="20" rx="3" fill="#112536" stroke={color} strokeWidth="1.8"/><path d="M-3 -5 H3 M-3 0 H3 M-3 5 H3" stroke={color} strokeWidth="1.1"/></g>;
}
function TlsHardware({f,started,verified,focus}:{f:number;started:number;verified:number;focus:number}){
 return <g transform="translate(1440 492)" opacity={focus}>
 <ellipse cx="153" cy="277" rx="170" ry="32" fill="#010710" opacity=".45"/>
 {Array.from({length:3},(_,i)=>{const y=i*73,live=f>=started,lit=live?(.4+.6*Math.pow(Math.sin((f-i*10)*.10),2)):.15;
 return <g key={i} transform={`translate(0 ${y})`}>
 <path d="M0 0 L40 -27 H285 L245 0Z" fill="url(#metalTop)" stroke="#66869D" strokeWidth="1.4"/>
 <path d="M245 0 L285 -27 V34 L245 61Z" fill="url(#metalSide)" stroke="#43637B" strokeWidth="1.4"/>
 <rect width="245" height="61" rx="5" fill="url(#rackFace)" stroke="#7491A8" strokeWidth="1.5"/>
 <rect x="14" y="12" width="74" height="37" rx="4" fill="#050E19" stroke="#30495C"/>
 <circle cx="27" cy="25" r="4" fill={f>=verified?GREEN:CY} opacity={lit}/><path d="M39 21 H75 M39 30 H67" stroke={CY} strokeWidth="2" opacity={lit}/>
 {Array.from({length:10},(_,q)=><rect key={q} x={101+q*12} y="14" width="5" height="33" rx="1.5" fill="#101C28" stroke="#577489" strokeWidth=".75"/>)}
 <circle cx="231" cy="30" r="3" fill={GREEN} opacity={lit}/></g>;})}
 <PlainLabel x={127} y={265} text="TLS endpoint"/>
 </g>;
}
function SignedUpdate({f,from,until,opacity}:{f:number;from:number;until:number;opacity:number}){
 const p=clamp((f-from)/Math.max(1,until-from));
 const bars=[.2,.45,.68,.92];
 return <g opacity={opacity} transform="translate(745 255)">
 <path d="M25 29 L120 -17 L241 19 L146 68Z" fill="url(#packageTop)" stroke="#8EAECC" strokeWidth="1.8"/>
 <path d="M146 68 L241 19 V117 L146 165Z" fill="#24425C" stroke="#7498B4" strokeWidth="1.8"/>
 <path d="M25 29 L146 68 V165 L25 126Z" fill="url(#packageFace)" stroke="#789EBE" strokeWidth="1.8"/>
 <path d="M89 4 L208 42 L187 54 L67 16Z" fill="#B3CDE3" opacity=".75"/>
 <path d="M67 16 L89 4 L208 42 L187 54 L187 100 L169 109 V63Z" fill="#8BA9C5" opacity=".6"/>
 <path d="M50 68 L110 87 M50 83 L99 99" stroke="#D8EDFF" strokeWidth="3" strokeLinecap="round"/>
 <g transform="translate(178 124)"><circle r="27" fill="#102B43" stroke={VI} strokeWidth="2"/><path d="M-10 -10 h20 v20 h-20 z M-6 -5 H6 M-6 0 H6" fill="none" stroke={WHITE} strokeWidth="2.5"/><path d="M6 9 l5 12 4 -8 8 -1 -6 -11" fill={VI}/></g>
 <PlainLabel x={131} y={212} text="Software update"/>
 <text x="131" y="246" textAnchor="middle" fill={VI} fontSize="23" fontWeight="650">Signed package</text>
 {bars.map((a,i)=><rect key={i} x={74+i*29} y="183" width="22" height="4" rx="2" fill={p>a?CY:'#254356'}/>)}
 </g>;
}
function SecureBrowser({f,from,opacity}:{f:number;from:number;opacity:number}){
 const p=smooth((f-from)/16);
 return <g opacity={opacity} transform={`translate(1380 ${267+(1-p)*12})`}>
 <rect width="342" height="104" rx="15" fill="url(#browserGlass)" stroke="#7199B8" strokeWidth="1.5"/>
 <path d="M0 28 H342" stroke="#47687D" strokeWidth="1.2"/>
 {[14,29,44].map(x=><circle key={x} cx={x} cy="14" r="3.1" fill="#75A1C2"/>)}
 <rect x="18" y="39" width="306" height="46" rx="11" fill="#071624" stroke="#37596E"/>
 <path d="M38 59 v-5 a6 6 0 0 1 12 0 v5 M35 59 H53 V73 H35 Z" fill="none" stroke={GREEN} strokeWidth="2"/>
 <text x="68" y="69" fill={WHITE} fontSize="23" fontWeight="600">bank.example</text>
 <text x="171" y="144" fill={WHITE} fontSize="28" fontWeight="650" textAnchor="middle">Secure website</text>
 </g>;
}
function IdentityVerifier({f,start,ready,opacity}:{f:number;start:number;ready:number;opacity:number}){
 const span=Math.max(1,ready-start);
 const progress=clamp((f-start)/span);
 const rows=['Certificate chain','Domain name','Digital signature'];
 return <g transform="translate(650 291)" opacity={opacity}>
 <g transform="translate(0 26)"><path d="M9 10 H107 L139 41 V157 H9 Z" fill="#142C44" stroke="#567F9D" strokeWidth="2"/><path d="M0 0 H98 L130 31 V147 H0 Z" fill="url(#certificate)" stroke="#91B5CD" strokeWidth="2"/><path d="M98 0 V31 H130" fill="#213F55" stroke="#91B5CD" strokeWidth="1.7"/><text x="14" y="33" fontSize="17" fontWeight="700" fill={WHITE}>CERTIFICATE</text><text x="14" y="58" fontSize="16" fill={CY}>bank.example</text><path d="M14 79 H106 M14 90 H90 M14 101 H100" stroke="#8CB3CD" strokeWidth="2.4"/><circle cx="95" cy="122" r="16" fill="#11354B" stroke={VI} strokeWidth="1.7"/><path d="M87 121 l6 6 10 -13" stroke={VI} strokeWidth="2" fill="none"/></g>
 <Rail points={[[140,103],[178,103],[178,46],[205,46]]} f={f} start={start} end={ready} travel={Math.max(1,Math.floor(span*.34))} step={Math.max(1,Math.floor(span*.34))} color={VI}/>
 <g transform="translate(205 0)">
 <path d="M0 0 L20 -13 H333 L313 0Z" fill="url(#metalTop)" stroke="#628399" strokeWidth="1.2"/>
 <path d="M313 0 L333 -13 V181 L313 194Z" fill="url(#metalSide)" stroke="#3B5970" strokeWidth="1.2"/>
 <rect width="313" height="194" rx="10" fill="url(#verifierFace)" stroke="#7692AA" strokeWidth="1.5"/>
 {rows.map((name,i)=>{const done=progress>=(i+1)/3;const scan=clamp(progress*3-i);const y=15+i*58;return <g key={name} transform={`translate(14 ${y})`}>
 <rect width="285" height="48" rx="6" fill="#0B1928" stroke={done?'#31765E':'#345268'}/>
 <rect x="1" y="1" width={283*scan} height="46" rx="5" fill={done?'#124331':'#153D50'} opacity=".65"/>
 <text x="13" y="30" fill={WHITE} fontSize="22" fontWeight="620">{name}</text>
 {done?<Mark x={264} y={24} size={19}/>:<path d="M255 24 H272" stroke={CY} opacity=".7" strokeWidth="2.5"/>}</g>;})}
 </g>
 <TechnicalTerm x={360} y={233} text="Identity verification"/>
 <g opacity={smooth((f-ready)/8)}><path d="M205 273 H170" stroke={GREEN} strokeWidth="2.5"/><Mark x={156} y={273} size={22}/><text x="185" y="281" fill={GREEN} fontSize="25" fontWeight="680">Identity verified</text></g>
 </g>;
}
function CryptoEngine({f,start,claimAt,opacity}:{f:number;start:number;claimAt:number;opacity:number}){
 const period=90,phase=clamp((f-start)/Math.min(70,Math.max(1,claimAt-start))),cycle=((Math.max(0,f-start))%period)/period;
 const stage1=phase>=.28,stage2=phase>=.62,stage3=phase>=.9;
 return <g transform="translate(1210 155)" opacity={opacity}>
 <path d="M0 35 L28 13 H438 L410 35Z" fill="url(#metalTop)" stroke="#64839D" strokeWidth="1.6"/>
 <path d="M410 35 L438 13 V210 L410 232Z" fill="url(#metalSide)" stroke="#45677D" strokeWidth="1.6"/>
 <rect x="0" y="35" width="410" height="197" rx="11" fill="url(#chipFace)" stroke="#7999AE" strokeWidth="1.6"/>
 {Array.from({length:12},(_,i)=><g key={i}><path d={`M${24+i*33} 35 V22 M${24+i*33} 232 v13`} stroke="#9CB8CF" strokeWidth="4"/><path d={`M${24+i*33} 35 V22 M${24+i*33} 232 v13`} stroke={phase>.25?CY:'#7694B1'} opacity={.35+.55*Math.pow(Math.sin((f+i*8)*.04),2)} strokeWidth="1.2"/></g>)}
 <text x="17" y="65" fontSize="20" fontWeight="700" fill={WHITE}>RSA signature verification</text>
 <g transform="translate(16 83)">
 <rect width="110" height="51" rx="6" fill="#0D263B" stroke="#4F90B1"/><text x="55" y="21" fontSize="17" fill={WHITE} textAnchor="middle">Signature</text><text x="55" y="42" fontSize="20" fill={CY} textAnchor="middle">s</text>
 <rect y="64" width="110" height="51" rx="6" fill="#0D263B" stroke="#4F90B1"/><text x="55" y="85" fontSize="17" fill={WHITE} textAnchor="middle">Public key</text><text x="55" y="106" fontSize="20" fill={CY} textAnchor="middle">(n, e)</text>
 <path d="M110 25 H136 V57 H147 M110 89 H136 V57" stroke={stage1?CY:'#426276'} strokeWidth="2" fill="none"/>
 <rect x="147" y="29" width="116" height="61" rx="7" fill={stage1?'#293147':'#152134'} stroke={stage1?OR:'#5A6880'}/>
 <text x="205" y="53" fontSize="21" fontWeight="700" textAnchor="middle" fill={OR}>sᵉ mod n</text><text x="205" y="76" fontSize="16" textAnchor="middle" fill={WHITE}>RSA operation</text>
 <path d="M326 13 V29" stroke={stage2?CY:'#426276'} strokeWidth="2"/><text x="326" y="11" fontSize="15" textAnchor="middle" fill={WHITE}>Message hash</text><path d="M263 59 H276" stroke={stage2?CY:'#426276'} strokeWidth="2"/>
 <rect x="276" y="29" width="101" height="61" rx="7" fill={stage2?'#153C35':'#112637'} stroke={stage2?GREEN:'#5A748A'}/>
 <text x="326" y="51" fontSize="17" textAnchor="middle" fontWeight="650" fill={WHITE}>PSS check</text>{stage3?<Mark x={326} y={71} size={18}/>:<path d="M315 70 H337" stroke={CY} strokeWidth="2" opacity=".55"/>}
 {stage1&&<circle cx={147+116*cycle} cy="31" r="3" fill={CY} opacity=".85"/>}
 </g>
 <TechnicalTerm x={205} y={282} text={f>=claimAt?'RSA-2048':'Cryptographic engine'}/>
 </g>;
}
function BankInterface({f,openAt,verifiedAt}:{f:number;openAt:number;verifiedAt:number}){
 const open=smooth((f-openAt)/15),ready=smooth((f-verifiedAt)/23),tap=smooth((f-openAt+7)/20),progress=clamp((f-openAt)/Math.max(1,verifiedAt-openAt));
 const transactions=[['↗','Coffee shop','− $ 5.80'],['↓','Salary','+ $ 2,450.00'],['↗','Groceries','− $ 42.30']];
 return <div style={{position:'absolute',inset:0,overflow:'hidden',background:'linear-gradient(165deg,#112B43,#081827 58%,#06121F)',fontWeight:600,color:WHITE}}>
 <div style={{position:'absolute',left:25,right:25,top:28,display:'flex',justifyContent:'space-between',alignItems:'center'}}><div style={{fontSize:35,letterSpacing:-1.6,fontWeight:800}}>nova<span style={{color:CY}}>.</span></div><div style={{width:48,height:48,borderRadius:24,border:'1px solid #68A0C2',background:'#16354D',display:'flex',alignItems:'center',justifyContent:'center',fontSize:21}}>JD</div></div>
 <div style={{position:'absolute',inset:'108px 25px 0',opacity:1-open,transform:`translateY(${-18*open}px)`}}>
 <div style={{fontSize:54,lineHeight:1.04,fontWeight:780,letterSpacing:-2}}>Your money.<br/>Your control.</div><div style={{fontSize:23,color:CY,marginTop:23}}>Personal banking</div>
 <div style={{marginTop:64,height:166,borderRadius:24,background:'linear-gradient(145deg,#2F7088,#173C64 70%)',padding:22,boxSizing:'border-box',boxShadow:'0 15px 32px #020911',position:'relative',overflow:'hidden'}}><div style={{fontSize:24}}>nova. debit</div><div style={{position:'absolute',right:22,top:24,width:43,height:30,borderRadius:6,background:'linear-gradient(135deg,#D3D7B5,#857D52)'}}/><div style={{fontSize:28,position:'absolute',bottom:22}}>••••  8241</div></div>
 <div style={{position:'relative',marginTop:53,height:66,borderRadius:20,display:'flex',alignItems:'center',justifyContent:'center',fontSize:27,background:CY,color:'#09202B',fontWeight:800,transform:`scale(${1-.04*Math.sin(tap*Math.PI)})`}}>Open account<div style={{position:'absolute',width:60+tap*55,height:60+tap*55,borderRadius:'50%',border:'3px solid #E1FCFF',opacity:Math.sin(tap*Math.PI)*.8}}/></div>
 </div>
 <div style={{position:'absolute',left:25,right:25,top:107,opacity:open*(1-ready),transform:`translateY(${18*(1-open)}px)`}}>
 <div style={{fontSize:44,fontWeight:760,lineHeight:1.12}}>Opening your account</div>
 <div style={{marginTop:48,display:'flex',alignItems:'center',gap:15}}><svg width="48" height="54" viewBox="0 0 48 54"><path d="M24 3 L43 11 V27 Q43 43 24 51 Q5 43 5 27 V11Z" fill="#153C50" stroke={CY} strokeWidth="2.5"/><path d="M16 25 v-5 a8 8 0 0 1 16 0 v5 M13 25 H35 V39 H13Z" stroke={CY} strokeWidth="2.5" fill="none"/></svg><div style={{fontSize:24,color:CY}}>Secure connection</div></div>
 <div style={{height:6,background:'#22455D',borderRadius:3,marginTop:24}}><div style={{height:6,width:`${progress*100}%`,background:CY,borderRadius:3,boxShadow:'0 0 10px #68E4EF'}}/></div>
 {['Connecting to server','Verifying identity','Opening session'].map((label,i)=><div key={label} style={{display:'flex',alignItems:'center',gap:14,marginTop:28,fontSize:23,color:WHITE,opacity:progress>i*.32?1:.27}}><div style={{width:22,height:22,borderRadius:11,border:'1.5px solid '+CY,display:'flex',alignItems:'center',justifyContent:'center',fontSize:17,color:CY}}>{progress>(i+1)/3?'✓':i+1}</div>{label}</div>)}
 </div>
 <div style={{position:'absolute',left:25,right:25,top:104,opacity:ready,transform:`translateY(${20*(1-ready)}px)`}}>
 <div style={{display:'flex',alignItems:'center',gap:9,fontSize:21,color:GREEN}}><span style={{fontSize:25}}>✓</span> Secure session</div>
 <div style={{marginTop:20,fontSize:23}}>Total balance</div><div style={{fontSize:51,letterSpacing:-2,fontWeight:760,marginTop:5}}>$ 4,820.40</div>
 <div style={{height:92,marginTop:12,position:'relative'}}><svg width="100%" height="92" viewBox="0 0 370 114"><defs><linearGradient id="bankGraph" x1="0" y1="0" x2="0" y2="1"><stop stopColor={CY} stopOpacity=".23"/><stop offset="1" stopColor={CY} stopOpacity="0"/></linearGradient><clipPath id="bankGraphReveal"><rect width={370*ready} height="114"/></clipPath></defs><g clipPath="url(#bankGraphReveal)"><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10 V114 H0Z" fill="url(#bankGraph)"/><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10" fill="none" stroke={CY} strokeWidth="3.5" strokeLinecap="round"/></g></svg></div>
 <div style={{display:'flex',gap:12,marginTop:14}}>{['↑  Send','↓  Receive'].map(label=><div key={label} style={{flex:1,borderRadius:15,padding:'11px 0',textAlign:'center',background:'#17394E',fontSize:23,color:CY}}>{label}</div>)}</div>
 <div style={{fontSize:26,fontWeight:700,marginTop:18}}>Recent activity</div>
 {transactions.map(([icon,name,value],i)=>{const p=smooth((f-verifiedAt-i*7)/18);return <div key={name} style={{height:55,display:'flex',alignItems:'center',gap:12,borderBottom:'1px solid #224052',opacity:p,transform:`translateY(${10*(1-p)}px)`}}><div style={{width:37,height:37,borderRadius:12,background:'#193C53',display:'flex',alignItems:'center',justifyContent:'center',color:CY,fontSize:25}}>{icon}</div><span style={{flex:1,fontSize:20}}>{name}</span><span style={{fontSize:19,fontWeight:650,color:value.startsWith('+')?GREEN:WHITE}}>{value}</span></div>;})}
 </div>
 <div style={{position:'absolute',bottom:12,left:12,right:12,height:49,display:'flex',alignItems:'center',justifyContent:'space-around',background:'#0C2335',borderRadius:14,opacity:ready}}>
 {['⌂ Home','↔ Activity','◉ Cards'].map((label,i)=><span key={label} style={{fontSize:17,color:i===0?CY:WHITE}}>{label}</span>)}</div>
 </div>;
}
export const Shot01GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT01'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(p.voiceTakeId??''))throw Error('EP007_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_REAL_CUE_CLOCK_REQUIRED');
 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=16)=>smooth((f-at)/Math.max(1,len)),fall=(at:number,len=16)=>1-rise(at,len);

 const update=rise(b)*fall(d,18),site=rise(d)*fall(e,18),verify=rise(e),crypto=rise(g),claim=rise(h,8),branch=rise(j),cta=rise(l,8)*fall(Math.max(l+8,n-12),12);
 const verifiedAt=Math.min(g,e+Math.max(1,Math.floor((g-e)*.88)));
 const zoom=1.07-.065*rise(a)-.02*rise(b)+.05*rise(e)+.035*rise(g)-.045*rise(h)-.025*rise(j);
 const tx=14-26*rise(e)-16*rise(g)+32*rise(j),ty=5+7*rise(j);
 const phoneFocus=1-.19*rise(e)+.19*rise(j);
 const preAuthEnd=Math.max(a+1,e);
 const proofTravel=Math.max(1,Math.min(55,Math.floor((verifiedAt-e)*.55)));
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 63% 47%,#112B40 0%,#091827 46%,#040B15 82%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,transformOrigin:'960px 540px',transform:`translate(${tx}px,${ty}px) scale(${zoom})`}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>
 <linearGradient id="metalTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#92A9B9"/><stop offset=".32" stopColor="#45667E"/><stop offset="1" stopColor="#152C40"/></linearGradient>
 <linearGradient id="metalSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#2B4B62"/><stop offset="1" stopColor="#081421"/></linearGradient>
 <linearGradient id="rackFace" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#3B536B"/><stop offset=".09" stopColor="#1F3348"/><stop offset=".88" stopColor="#15283A"/><stop offset="1" stopColor="#273B50"/></linearGradient>
 <linearGradient id="packageTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#7EADD0"/><stop offset="1" stopColor="#284B69"/></linearGradient>
 <linearGradient id="packageFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#456D91"/><stop offset="1" stopColor="#162E45"/></linearGradient>
 <linearGradient id="browserGlass" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#1D3D55"/><stop offset="1" stopColor="#0A1B2A"/></linearGradient>
 <linearGradient id="certificate" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#2E5772"/><stop offset="1" stopColor="#122A41"/></linearGradient>
 <linearGradient id="verifierFace" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#2D4D66"/><stop offset="1" stopColor="#122439"/></linearGradient>
 <linearGradient id="chipFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#243B51"/><stop offset=".7" stopColor="#111E2C"/><stop offset="1" stopColor="#183144"/></linearGradient>
 </defs>
 {Array.from({length:17},(_,i)=><path key={'g'+i} d={`M${i*170-400} 1080 L${960+(i-8)*46} 485`} stroke="#6D98B6" strokeWidth="1" opacity=".052"/>)}
 {[740,830,940,1060].map(y=><path key={y} d={`M0 ${y} H1920`} stroke="#6D98B6" opacity=".065"/>)}
 <Rail points={[[504,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={f} start={a} end={preAuthEnd} active={f>=a&&f<e} travel={Math.max(1,Math.min(62,preAuthEnd-a))} opacity={.25+.75*rise(a)}/>
 <Rail points={[[504,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={f} start={verifiedAt} end={n-1} active={f>=verifiedAt} opacity={rise(verifiedAt,7)}/>
 <Rail points={[[1440,661],[1410,661],[1410,704],[540,704],[540,659],[504,659]]} f={f} start={verifiedAt} end={n-1} active={f>=verifiedAt} opacity={rise(verifiedAt,8)} color={GREEN}/>
 <Socket x={504} y={588}/><Socket x={1440} y={580}/><g opacity={rise(verifiedAt,8)}><Socket x={504} y={659} color={GREEN}/><Socket x={1440} y={661} color={GREEN}/></g>
 <TlsHardware f={f} started={a} verified={verifiedAt} focus={.35+.65*rise(a)}/>
 <SignedUpdate f={f} from={b} until={d} opacity={update}/>
 <Rail points={[[745,345],[620,345],[620,433],[504,433]]} f={f} start={b} end={d} active={f>=b&&f<d} color={VI} opacity={update} travel={Math.max(1,Math.min(58,d-b))}/>
 <SecureBrowser f={f} from={d} opacity={site}/>
 <Rail points={[[1550,421],[1550,475]]} f={f} start={d} end={e} active={f>=d&&f<e} opacity={site} travel={Math.max(1,Math.min(22,e-d))}/>
 <Rail points={[[1440,510],[1350,510],[1350,566],[614,566],[614,394],[650,394]]} f={f} start={e} end={verifiedAt} color={VI} opacity={verify} travel={proofTravel} step={proofTravel}/>
 <Rail points={[[855,484],[823,484],[823,552],[585,552],[585,510],[504,510]]} f={f} start={verifiedAt} end={Math.min(n-1,verifiedAt+Math.max(25,g-e))} color={GREEN} opacity={verify*rise(verifiedAt,6)} travel={Math.max(1,Math.min(35,n-1-verifiedAt))}/>
 <IdentityVerifier f={f} start={e} ready={verifiedAt} opacity={verify}/>
 <Rail points={[[1188,365],[1198,365],[1198,305],[1210,305]]} f={f} start={g} end={n-1} color={VI} opacity={crypto} travel={24} step={50}/>
 <CryptoEngine f={f} start={g} claimAt={h} opacity={crypto}/>
 <g opacity={branch}><path d="M1648 355 H1762 V817 H1320" fill="none" stroke={OR} strokeWidth="2" strokeDasharray="9 10"/><path d="M1320 817 l13 -8 M1320 817 l13 8" stroke={OR} strokeWidth="2" fill="none"/><TechnicalTerm x={1177} y={817} text="Forged signature?" accent={OR}/></g>
 </svg>
 <EP001IPhoneShell frame={f} placement={{position:'absolute',left:125,top:190,width:540,height:900,transform:'scale(.70)',transformOrigin:'top left',opacity:phoneFocus}}><BankInterface f={f} openAt={a} verifiedAt={verifiedAt}/></EP001IPhoneShell>
 </div>
 <div style={{position:'absolute',left:85,top:45,right:85,opacity:claim,display:'flex',alignItems:'baseline',gap:24}}>
 <span style={{fontSize:26,letterSpacing:1.4,fontWeight:750,color:OR,whiteSpace:'nowrap'}}>UNCONFIRMED CLAIM</span><span style={{fontSize:48,fontWeight:740,letterSpacing:-1,color:WHITE}}>{f>=k?'What would actually break?':'What if RSA were broken?'}</span>
 </div>
 <div style={{position:'absolute',right:85,bottom:48,opacity:cta,transform:`translateY(${(1-cta)*16}px)`,display:'flex',gap:16,alignItems:'center',padding:'11px 20px',borderRadius:14,background:'#0B2233',border:'1px solid #4A819C',fontSize:25,fontWeight:700}}><span style={{color:CY}}>Like</span><span>·</span><span>Subscribe</span><span style={{color:OR,fontSize:21}}>Architectural Thinking</span></div>
 </AbsoluteFill>;
};

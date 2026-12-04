import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {EP001IPhoneShell} from './Shot01IPhone';
export const EP007_SHOT02_COMPOSITION='EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
const IDS=['S02_B01','S02_B02','S02_B03','S02_B04','S02_B05','S02_B06','S02_B07','S02_B08','S02_B09'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousLastFrameDataUri?:string};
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
function Rail({points,f,start,end,color=CY,opacity=1,active=true,step=22,travel=64,dashed=false}:{points:Point[];f:number;start:number;end:number;color?:string;opacity?:number;active?:boolean;step?:number;travel?:number;dashed?:boolean}){
 const rounded:Point[]=[points[0]];
 for(let i=1;i<points.length-1;i++){
  const a=points[i-1],b=points[i],c=points[i+1],ab=Math.hypot(b[0]-a[0],b[1]-a[1]),bc=Math.hypot(c[0]-b[0],c[1]-b[1]);
  const r=Math.min(13,ab*.30,bc*.30);
  if(r<.1){rounded.push(b);continue;}
  const entry:Point=[b[0]+(a[0]-b[0])*r/ab,b[1]+(a[1]-b[1])*r/ab],exit:Point=[b[0]+(c[0]-b[0])*r/bc,b[1]+(c[1]-b[1])*r/bc];
  for(let k=0;k<=8;k++){const u=k/8,v=1-u;rounded.push([v*v*entry[0]+2*v*u*b[0]+u*u*exit[0],v*v*entry[1]+2*v*u*b[1]+u*u*exit[1]]);}
 }
 rounded.push(points[points.length-1]);
 const lengths=rounded.slice(1).map((p,i)=>Math.hypot(p[0]-rounded[i][0],p[1]-rounded[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);
 const route=rounded.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' ');
 const sample=(distance:number):Point=>{let remain=Math.max(0,Math.min(total,distance));for(let i=0;i<lengths.length;i++){if(remain<=lengths[i]||i===lengths.length-1){const q=clamp(remain/Math.max(.001,lengths[i]));return [rounded[i][0]+(rounded[i+1][0]-rounded[i][0])*q,rounded[i][1]+(rounded[i+1][1]-rounded[i][1])*q];}remain-=lengths[i];}return rounded[rounded.length-1];};
 const count=Math.max(0,Math.floor((end-start-travel)/Math.max(1,step))+1);
 return <g opacity={opacity}>
 <path d={route} fill="none" stroke="#050D17" strokeWidth="9" strokeLinejoin="round" strokeLinecap="round" opacity=".8"/>
 <path d={route} fill="none" stroke={color} strokeWidth="8" opacity=".06" strokeLinejoin="round" strokeLinecap="round"/>
 <path d={route} fill="none" stroke={color} strokeWidth="1.7" opacity={active?.65:.22} strokeLinejoin="round" strokeLinecap="round" strokeDasharray={dashed?'9 10':undefined}/>
 {active&&Array.from({length:Math.min(count,300)},(_,i)=>{
 const depart=start+i*step,arrive=depart+travel;if(f<depart||f>arrive)return null;
 const p=clamp((f-depart)/travel),distance=p*total,head=sample(distance),before=sample(Math.max(0,distance-3)),after=sample(Math.min(total,distance+3)),angle=Math.atan2(after[1]-before[1],after[0]-before[0])*180/Math.PI;
 const o=Math.min(1,p*9,(1-p)*9);
 const tail=Array.from({length:14},(_,k)=>sample(Math.max(0,distance-k*Math.min(6,total/22))));
 return <g key={i} opacity={o}>
 {tail.slice(1).map((pt,k)=><path key={k} d={`M${tail[k][0]} ${tail[k][1]} L${pt[0]} ${pt[1]}`} stroke={color} strokeWidth={4.5-k*.22} opacity={.55*(1-k/14)**2} strokeLinecap="round"/>)}
 <g transform={`translate(${head[0]} ${head[1]}) rotate(${angle})`}>
 <ellipse cx="-3" rx="22" ry="9" fill={color} opacity=".10"/>
 <path d="M-19 -3.2 H-3 L3 -5.7 L13 0 L3 5.7 L-3 3.2 H-19 L-12 0Z" fill={color} opacity=".88"/>
 <path d="M-6 0 H10" stroke="#EAFBFF" strokeWidth="2.4" strokeLinecap="round"/>
 <path d="M-16 -2.6 L-12 0 L-16 2.6 M-23 -2.1 L-20 0 L-23 2.1" stroke={color} strokeWidth="1.6" fill="none" opacity=".8"/>
 </g></g>;})}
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
function BankInterface({f,openAt,verifiedAt}:{f:number;openAt:number;verifiedAt:number}){
 const open=smooth((f-openAt)/15),ready=smooth((f-verifiedAt)/23),tap=smooth((f-openAt+7)/20),progress=clamp((f-openAt)/Math.max(1,verifiedAt-openAt));
 const transactions=[['↗','Coffee shop','− $ 5.80'],['↓','Salary','+ $ 2,450.00'],['↗','Groceries','− $ 42.30']];
 return <div style={{position:'absolute',inset:0,overflow:'hidden',background:'linear-gradient(165deg,#112B43,#081827 58%,#06121F)',fontWeight:600,color:WHITE}}>
 <div style={{position:'absolute',left:19,right:19,top:28,display:'flex',justifyContent:'space-between',alignItems:'center'}}><div style={{fontSize:35,letterSpacing:-1.6,fontWeight:800}}>nova<span style={{color:CY}}>.</span></div><div style={{width:43,height:43,borderRadius:22,border:'1px solid #68A0C2',background:'#16354D',display:'flex',alignItems:'center',justifyContent:'center',fontSize:21}}>JD</div></div>
 <div style={{position:'absolute',inset:'108px 19px 0',opacity:1-open,transform:`translateY(${-18*open}px)`}}>
 <div style={{fontSize:45,lineHeight:1.08,fontWeight:780,letterSpacing:-2}}>Your money.<br/>Your control.</div><div style={{fontSize:20,color:CY,marginTop:23}}>Personal banking</div>
 <div style={{marginTop:64,height:166,borderRadius:24,background:'linear-gradient(145deg,#2F7088,#173C64 70%)',padding:22,boxSizing:'border-box',boxShadow:'0 15px 32px #020911',position:'relative',overflow:'hidden'}}><div style={{fontSize:24}}>nova. debit</div><div style={{position:'absolute',right:22,top:24,width:43,height:30,borderRadius:6,background:'linear-gradient(135deg,#D3D7B5,#857D52)'}}/><div style={{fontSize:28,position:'absolute',bottom:22}}>••••  8241</div></div>
 <div style={{position:'relative',marginTop:53,height:66,borderRadius:20,display:'flex',alignItems:'center',justifyContent:'center',fontSize:24,background:CY,color:'#09202B',fontWeight:800,transform:`scale(${1-.04*Math.sin(tap*Math.PI)})`}}>Open account<div style={{position:'absolute',width:60+tap*55,height:60+tap*55,borderRadius:'50%',border:'3px solid #E1FCFF',opacity:Math.sin(tap*Math.PI)*.8}}/></div>
 </div>
 <div style={{position:'absolute',left:19,right:19,top:107,opacity:open*(1-ready),transform:`translateY(${18*(1-open)}px)`}}>
 <div style={{fontSize:36,fontWeight:760,lineHeight:1.12}}>Opening your account</div>
 <div style={{marginTop:48,display:'flex',alignItems:'center',gap:15}}><svg width="48" height="54" viewBox="0 0 48 54"><path d="M24 3 L43 11 V27 Q43 43 24 51 Q5 43 5 27 V11Z" fill="#153C50" stroke={CY} strokeWidth="2.5"/><path d="M16 25 v-5 a8 8 0 0 1 16 0 v5 M13 25 H35 V39 H13Z" stroke={CY} strokeWidth="2.5" fill="none"/></svg><div style={{fontSize:24,color:CY}}>Secure connection</div></div>
 <div style={{height:6,background:'#22455D',borderRadius:3,marginTop:24}}><div style={{height:6,width:`${progress*100}%`,background:CY,borderRadius:3,boxShadow:'0 0 10px #68E4EF'}}/></div>
 {['Connecting to server','Verifying identity','Opening session'].map((label,i)=><div key={label} style={{display:'flex',alignItems:'center',gap:10,marginTop:25,fontSize:19,color:WHITE,opacity:progress>i*.32?1:.27}}><div style={{width:22,height:22,borderRadius:11,border:'1.5px solid '+CY,display:'flex',alignItems:'center',justifyContent:'center',fontSize:17,color:CY}}>{progress>(i+1)/3?'✓':i+1}</div>{label}</div>)}
 </div>
 <div style={{position:'absolute',left:19,right:19,top:104,opacity:ready,transform:`translateY(${20*(1-ready)}px)`}}>
 <div style={{display:'flex',alignItems:'center',gap:9,fontSize:21,color:GREEN}}><span style={{fontSize:25}}>✓</span> Secure session</div>
 <div style={{marginTop:20,fontSize:23}}>Total balance</div><div style={{fontSize:43,letterSpacing:-1.6,fontWeight:760,marginTop:5}}>$ 4,820.40</div>
 <div style={{height:92,marginTop:12,position:'relative'}}><svg width="100%" height="92" viewBox="0 0 370 114"><defs><linearGradient id="bankGraph" x1="0" y1="0" x2="0" y2="1"><stop stopColor={CY} stopOpacity=".23"/><stop offset="1" stopColor={CY} stopOpacity="0"/></linearGradient><clipPath id="bankGraphReveal"><rect width={370*ready} height="114"/></clipPath></defs><g clipPath="url(#bankGraphReveal)"><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10 V114 H0Z" fill="url(#bankGraph)"/><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10" fill="none" stroke={CY} strokeWidth="3.5" strokeLinecap="round"/></g></svg></div>
 <div style={{display:'flex',gap:12,marginTop:14}}>{['↑  Send','↓  Receive'].map(label=><div key={label} style={{flex:1,borderRadius:15,padding:'11px 0',textAlign:'center',background:'#17394E',fontSize:23,color:CY}}>{label}</div>)}</div>
 <div style={{fontSize:26,fontWeight:700,marginTop:18}}>Recent activity</div>
 {transactions.map(([icon,name,value],i)=>{const p=smooth((f-verifiedAt-i*7)/18);return <div key={name} style={{height:55,display:'flex',alignItems:'center',gap:8,borderBottom:'1px solid #224052',opacity:p,transform:`translateY(${10*(1-p)}px)`}}><div style={{width:31,height:31,borderRadius:10,background:'#193C53',display:'flex',alignItems:'center',justifyContent:'center',color:CY,fontSize:25}}>{icon}</div><span style={{flex:1,fontSize:17,whiteSpace:'nowrap'}}>{name}</span><span style={{fontSize:17,fontWeight:650,whiteSpace:'nowrap',color:value.startsWith('+')?GREEN:WHITE}}>{value}</span></div>;})}
 </div>
 <div style={{position:'absolute',bottom:12,left:12,right:12,height:49,display:'flex',alignItems:'center',justifyContent:'space-around',background:'#0C2335',borderRadius:14,opacity:ready}}>
 {['⌂ Home','↔ Activity','◉ Cards'].map((label,i)=><span key={label} style={{fontSize:15,color:i===0?CY:WHITE}}>{label}</span>)}</div>
 </div>;
}

export const EP007_SHOT02_PREVIOUS_RENDER='5938d36f-14c2-4baa-af4b-9127a9ddab14';
export const EP007_SHOT02_PREVIOUS_SOURCE='cb2585de3de7fe518d855da2477dfbd83c154e21';
const AM='#FFC168';
function RoundedPacket({x,y,opaque=false,color=CY,scale=1,opacity=1,full=true}:{x:number;y:number;opaque?:boolean;color?:string;scale?:number;opacity?:number;full?:boolean}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
  <path d="M-78 -29 L-65 -41 H80 L67 -29Z" fill="#466A80" stroke={color} strokeWidth="1.4"/>
  <path d="M67 -29 L80 -41 V16 L67 28Z" fill="#17344A" stroke={color} strokeWidth="1.4"/>
  <rect x="-78" y="-29" width="145" height="57" rx="7" fill={opaque?'#102C42':'#172B39'} stroke={color} strokeWidth="1.8"/>
  {opaque?<g>{Array.from({length:5},(_,i)=><g key={i}>{Array.from({length:14},(_,j)=><rect key={j} x={-65+j*8.5} y={-20+i*9} width={4.7} height="5" rx="1" fill={(i*7+j*3)%5<2?'#99EAF3':color} opacity={.35+((i*3+j*5)%7)*.09}/>)}</g>)}</g>:<><text x="-5" y="-6" fill={WHITE} fontSize={full?17:15} textAnchor="middle" fontWeight="650">Payment:</text><text x="-5" y="17" textAnchor="middle" fill={color} fontSize="22" fontWeight="720">$250</text></>}
 </g>;
}
function TransitRouter({x,y,f,phase,color=CY,opacity=1}:{x:number;y:number;f:number;phase:number;color?:string;opacity?:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <ellipse cx="9" cy="68" rx="104" ry="19" fill="#02070D" opacity=".55"/>
 <path d="M-85 -41 L-49 -66 H118 L82 -41Z" fill="url(#metalTop)" stroke="#7798AE" strokeWidth="1.6"/>
 <path d="M82 -41 L118 -66 V25 L82 50Z" fill="url(#metalSide)" stroke="#52778D" strokeWidth="1.5"/>
 <rect x="-85" y="-41" width="167" height="91" rx="7" fill="url(#rackFace)" stroke="#7C97AE" strokeWidth="1.5"/>
 <path d="M-68 -28 H65" stroke="#7193A9" strokeWidth="1.5"/>
 <rect x="-72" y="-14" width="141" height="39" rx="4" fill="#071624" stroke="#3C637C"/>
 {Array.from({length:6},(_,i)=>{const a=.25+.75*Math.pow(Math.sin((f-phase-i*7)*.12),2);return <g key={i}><rect x={-65+i*22} y="-8" width="17" height="22" rx="2" fill="#1B3348" stroke="#53788E"/><path d={`M${-62+i*22} -3 H${-51+i*22}`} stroke={color} strokeWidth="2" opacity={a}/></g>})}
 <path d="M-61 36 H-41 M-35 36 H-15" stroke={color} opacity=".7" strokeWidth="2.5"/>
 <circle cx="64" cy="37" r="3" fill={GREEN} opacity={.45+.55*Math.sin(f*.08)**2}/>
 <path d="M-35 -49 L-19 -55 M-19 -55 L-8 -49 M22 -54 L38 -49 M38 -49 L52 -56" stroke={color} strokeWidth="2" opacity=".7" fill="none"/>
 </g>;
}
function Observer({f,x,y,opaque,visible,received,blocked}:{f:number;x:number;y:number;opaque:boolean;visible:number;received:number;blocked:number}){
 return <g transform={`translate(${x} ${y})`} opacity={visible}>
 <path d="M-135 76 L-98 45 H156 L118 76Z" fill="#142D40" stroke="#4F7791" strokeWidth="1.6"/>
 <path d="M-135 76 V86 L118 86 L156 55 V45 L118 76Z" fill="#091624" stroke="#40637C" strokeWidth="1.2"/>
 <rect x="-115" y="-84" width="235" height="147" rx="9" fill="#203B51" stroke="#7B9BAE" strokeWidth="1.8"/>
 <rect x="-105" y="-74" width="215" height="127" rx="5" fill="#081725" stroke="#315D78"/>
 <path d="M-98 -46 H104" stroke="#385B72"/>
 <text x="-92" y="-55" fill={WHITE} fontSize="16" fontWeight="650">Traffic observer</text>
 <circle cx="93" cy="-60" r="4" fill={received>.8?opaque?AM:GREEN:'#375A70'}/>
 <g opacity={received}><RoundedPacket x={0} y={0} opaque={opaque} scale={.8} color={opaque?CY:AM}/></g>
 <g opacity={received*(1-blocked)}><text x="0" y="42" fontSize="14" textAnchor="middle" fill={opaque?CY:AM}>{opaque?'Ciphertext copy':'Readable copy'}</text></g>
 <g opacity={blocked}><path d="M-88 30 H89" stroke="#A86E45" strokeWidth="1.5"/><text x="0" y="45" textAnchor="middle" fontSize="17" fill={AM} fontWeight="700">Contents unreadable</text></g>
 <g opacity={1-received}>{Array.from({length:9},(_,i)=><path key={i} d={`M${-86+i*21} 27 v${-9-16*Math.sin(f*.09+i*.6)**2}`} stroke={CY} strokeWidth="3" opacity=".45"/>)}</g>
 <text x="0" y="118" textAnchor="middle" fill={WHITE} fontSize="24" fontWeight="640">Observer</text>
 </g>;
}
function ClientEncryption({f,start,plainAt,cipherAt,x,y,opacity}:{f:number;start:number;plainAt:number;cipherAt:number;x:number;y:number;opacity:number}){
 const p=smooth((f-plainAt)/Math.max(1,cipherAt-plainAt)),scan=(Math.max(0,f-start)%45)/45;
 const processing=f>=start&&f<cipherAt;
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <path d="M0 0 L23 -18 H217 L194 0Z" fill="url(#metalTop)" stroke="#84A4B9" strokeWidth="1.6"/>
 <path d="M194 0 L217 -18 V118 L194 136Z" fill="url(#metalSide)" stroke="#4E748C" strokeWidth="1.4"/>
 <rect width="194" height="136" rx="10" fill="url(#chipFace)" stroke={processing?VI:'#779DB4'} strokeWidth="1.8"/>
 {Array.from({length:7},(_,i)=><g key={i}><path d={`M${17+i*26} 0 V-10 M${17+i*26} 136 V146`} stroke="#9BB6CA" strokeWidth="3"/><path d={`M${17+i*26} 0 V-10 M${17+i*26} 136 V146`} stroke={VI} opacity={.25+.75*Math.sin((scan+i*.1)*Math.PI)**2} strokeWidth="1.6"/></g>)}
 <text x="97" y="26" textAnchor="middle" fill={WHITE} fontSize="20" fontWeight="700">Encryption</text>
 <rect x="12" y="40" width="170" height="61" rx="5" fill="#081725" stroke="#506E82"/>
 <g opacity={1-p}><RoundedPacket x={100} y={72} color={WHITE} scale={.72}/></g>
 <g opacity={p}><RoundedPacket x={100} y={72} color={CY} opaque scale={.72}/></g>
 {processing&&<path d={`M${20+scan*153} 43 V98`} stroke={VI} strokeWidth="2.6" opacity=".65"/>}
 <path d="M14 117 H179" stroke="#294D60" strokeWidth="5" strokeLinecap="round"/>
 <path d={`M14 117 H${14+165*p}`} stroke={CY} strokeWidth="5" strokeLinecap="round"/>
 <TechnicalTerm x={97} y={184} text={f<cipherAt?'Plaintext':'Ciphertext'} opacity={f>=plainAt?1:0}/>
 </g>;
}
function MovingCapsule({f,start,end,from,to,opaque,color=CY,opacity=1}:{f:number;start:number;end:number;from:Point;to:Point;opaque:boolean;color?:string;opacity?:number}){
 const p=smooth((f-start)/Math.max(1,end-start)),a=f<start||f>end?0:Math.min(1,(f-start+1)/6,(end-f+1)/6);
 return <RoundedPacket x={from[0]+(to[0]-from[0])*p} y={from[1]+(to[1]-from[1])*p} opaque={opaque} color={color} scale={.77} opacity={opacity*a}/>;
}
export const Shot02GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT02'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/.test(p.voiceTakeId??''))throw Error('EP007_SHOT02_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT02_REAL_CUE_CLOCK_REQUIRED');
 if(p.previousRenderId!==EP007_SHOT02_PREVIOUS_RENDER||p.previousSourceCommit!==EP007_SHOT02_PREVIOUS_SOURCE||p.previousFrameCount!==1133||p.previousLastEncodedFrame!==1132||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT02_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');
 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=18)=>smooth((f-at)/Math.max(1,len)),fall=(at:number,len=18)=>1-rise(at,len);
 const seam=Math.min(24,Math.max(8,a+8)),seamOpacity=1-smooth(f/seam);
 const teaching=rise(b)*fall(e,20),encryption=rise(e),protectedFlow=rise(h),question=rise(l,16);
 const observer=rise(d),plainCopy=rise(d+Math.max(1,Math.min(32,e-d-1)),8)*fall(e,18);
 const cipherCopy=rise(j+Math.max(1,Math.min(32,k-j)),8),blocked=rise(k,12);
 const prepare=rise(a,16);
 const cryptoFocus=rise(e)*fall(h,20);
 const zoom=1+.055*prepare-.055*rise(b)+.065*cryptoFocus-.01*question;
 const tx=4+30*prepare-30*rise(b)+36*cryptoFocus,ty=12+6*cryptoFocus;
 const teachEnd=Math.max(b+1,e-1), teachTravel=Math.max(1,Math.min(65,teachEnd-b));
 const copyTravel=Math.max(1,Math.min(32,e-d-1)), cipherTravel=Math.max(1,Math.min(32,k-j));
 const secureTravel=Math.max(1,Math.min(76,n-h-1));
 const showPay=prepare*fall(e,18);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 63% 47%,#112B40 0%,#091827 46%,#040B15 82%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,transformOrigin:'960px 540px',transform:`translate(${tx}px,${ty}px) scale(${zoom})`}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>
 <linearGradient id="metalTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#92A9B9"/><stop offset=".32" stopColor="#45667E"/><stop offset="1" stopColor="#152C40"/></linearGradient>
 <linearGradient id="metalSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#2B4B62"/><stop offset="1" stopColor="#081421"/></linearGradient>
 <linearGradient id="rackFace" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#3B536B"/><stop offset=".09" stopColor="#1F3348"/><stop offset=".88" stopColor="#15283A"/><stop offset="1" stopColor="#273B50"/></linearGradient>
 <linearGradient id="chipFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#243B51"/><stop offset=".7" stopColor="#111E2C"/><stop offset="1" stopColor="#183144"/></linearGradient>
 </defs>
 {Array.from({length:17},(_,i)=><path key={'g'+i} d={`M${i*170-400} 1080 L${960+(i-8)*46} 485`} stroke="#6D98B6" strokeWidth="1" opacity=".052"/>)}
 {[740,830,940,1060].map(y=><path key={y} d={`M0 ${y} H1920`} stroke="#6D98B6" opacity=".065"/>)}
 <g opacity={teaching}>
 <path d="M500 180 H1355 V492 H500Z" fill="#5C4029" fillOpacity=".06" stroke={AM} strokeOpacity=".36" strokeWidth="1.5" strokeDasharray="9 10"/>
 <text x="529" y="220" fontSize="24" fontWeight="750" fill={AM}>WITHOUT ENCRYPTION</text>
 <text x="529" y="252" fill={WHITE} fontSize="21" fontWeight="600">Teaching example</text>
 <Rail points={[[528,410],[650,410],[650,383],[675,383],[842,383],[900,383],[1015,383],[1182,383],[1210,383],[1210,432],[1295,432]]} f={f} start={b} end={teachEnd} color={AM} active={f>=b&&f<e} travel={teachTravel} step={25}/>
 <TransitRouter x={760} y={378} f={f} phase={b} color={AM}/>
 <TransitRouter x={1100} y={378} f={f} phase={b+10} color={AM}/>
 <MovingCapsule f={f} start={b} end={Math.min(teachEnd,b+Math.max(1,teachTravel))} from={[886,291]} to={[1013,291]} opaque={false} color={AM}/>
 <Rail points={[[974,383],[974,470],[1033,470],[1033,495]]} f={f} start={d} end={Math.min(e-1,d+copyTravel)} color={AM} travel={copyTravel} step={copyTravel} active={f>=d&&f<e}/>
 <text x="1280" y="466" textAnchor="end" fontSize="18" fill={AM}>Example recipient</text>
 </g>
 <g opacity={1-teaching*.55}>
 <TlsHardware f={f+1132} started={0} verified={0} focus={1}/>
 <Socket x={1440} y={580}/><Socket x={428} y={588}/><Socket x={428} y={659} color={GREEN}/><Socket x={1440} y={661} color={GREEN}/>
 </g>
 <Rail points={[[428,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={f} start={0} end={n-1} active={false} opacity={.5*(1-encryption)+.16}/>
 <Rail points={[[1440,661],[1410,661],[1410,704],[540,704],[540,659],[428,659]]} f={f} start={0} end={n-1} active={false} color={GREEN} opacity={.6*(1-encryption)+.14}/>
 <g opacity={encryption}>
 <path d="M94 165 H710 V826 H94Z" fill="#16455C" fillOpacity=".045" stroke={CY} strokeOpacity=".40" strokeWidth="1.5" strokeDasharray="9 10"/>
 <text x="472" y="805" fill={CY} fontSize="23" fontWeight="650">Client-side encryption</text>
 <Rail points={[[428,588],[469,588],[469,469],[493,469]]} f={f} start={e} end={Math.max(e+1,h)} color={VI} travel={Math.max(1,Math.min(34,h-e))} active={f>=e&&f<h}/>
 <ClientEncryption x={493} y={401} f={f} start={e} plainAt={g} cipherAt={h} opacity={1}/>
 <Rail points={[[710,469],[741,469],[741,636],[770,636],[890,636],[1050,636],[1170,636],[1386,636],[1386,580],[1440,580]]} f={f} start={h} end={n-1} color={CY} opacity={protectedFlow} active={f>=h} travel={secureTravel} step={25}/>
 <TransitRouter x={823} y={636} f={f} phase={h} opacity={protectedFlow}/>
 <TransitRouter x={1138} y={636} f={f} phase={h+16} opacity={protectedFlow}/>
 <MovingCapsule f={f} start={h} end={Math.min(n-1,h+Math.max(1,secureTravel))} from={[949,535]} to={[1023,535]} opaque color={CY}/>
 <g opacity={protectedFlow}>
 <TechnicalTerm x={1045} y={745} text="Ciphertext"/>
 <text x="1045" y="792" textAnchor="middle" fontSize="21" fill={CY} fontWeight="650">Public network</text>
 </g>
 <Rail points={[[983,636],[983,414],[1148,414],[1148,356]]} f={f} start={j} end={Math.min(n-1,j+cipherTravel)} color={CY} travel={cipherTravel} step={cipherTravel} opacity={rise(j)} active={f>=j}/>
 </g>
 <Observer f={f} x={1148} y={270+Math.round(250*(1-encryption))} visible={observer*(1-question*.75)} opaque={f>=e} received={f<e?plainCopy:cipherCopy} blocked={blocked}/>
 <g opacity={question}><path d="M428 850 H1440" stroke={OR} strokeWidth="2" strokeDasharray="9 10"/><circle cx="428" cy="850" r="8" fill="#1A2534" stroke={OR} strokeWidth="2"/><circle cx="1440" cy="850" r="8" fill="#1A2534" stroke={OR} strokeWidth="2"/><TechnicalTerm x={940} y={850} text="How do they agree on a secret?"/></g>
 </svg>
 <EP001IPhoneShell frame={f+1132} placement={{position:'absolute',left:125,top:190,width:432,height:900,transform:'scale(.70)',transformOrigin:'top left'}}>
 <BankInterface f={f+1132} openAt={0} verifiedAt={0}/>
 <div style={{position:'absolute',inset:'108px 18px 67px',opacity:showPay,background:'linear-gradient(158deg,#102D43,#071928)',borderRadius:24,padding:'30px 21px',boxSizing:'border-box',border:'1px solid #477C9A',transform:`translateY(${12*(1-prepare)}px)`}}>
 <div style={{fontSize:28,fontWeight:700}}>New payment</div><div style={{fontSize:21,color:CY,marginTop:26}}>Payment amount</div><div style={{fontSize:51,fontWeight:760,marginTop:8}}>$250.00</div>
 <div style={{marginTop:34,borderTop:'1px solid #365C72',paddingTop:26,fontSize:23}}>Recipient: My bank</div>
 <div style={{marginTop:28,display:'flex',alignItems:'center',gap:10,fontSize:20,color:CY}}><span style={{width:11,height:11,borderRadius:8,background:CY,boxShadow:'0 0 12px #68E4EF'}}/>Message prepared</div>
 <div style={{marginTop:42,background:'#174459',borderRadius:16,padding:15,textAlign:'center',fontSize:22,fontWeight:700}}>Review payment</div>
 </div>
 </EP001IPhoneShell>
 </div>
 <div style={{position:'absolute',left:85,top:47,opacity:question,fontSize:48,fontWeight:740,letterSpacing:-1}}>Before the first secure session</div>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>;
};

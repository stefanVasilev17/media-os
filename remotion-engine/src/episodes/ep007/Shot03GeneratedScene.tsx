import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {EP001IPhoneShell} from './Shot01IPhone';
export const EP007_SHOT03_COMPOSITION='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
const IDS=['S03_B01','S03_B02','S03_B03','S03_B04','S03_B05','S03_B06','S03_B07','S03_B08','S03_B09'];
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

function RoundedPacket({x,y,opaque=false,color=CY,scale=1,opacity=1,full=true}:{x:number;y:number;opaque?:boolean;color?:string;scale?:number;opacity?:number;full?:boolean}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
  <path d="M-78 -29 L-65 -41 H80 L67 -29Z" fill="#466A80" stroke={color} strokeWidth="1.4"/>
  <path d="M67 -29 L80 -41 V16 L67 28Z" fill="#17344A" stroke={color} strokeWidth="1.4"/>
  <rect x="-78" y="-29" width="145" height="57" rx="7" fill={opaque?'#102C42':'#172B39'} stroke={color} strokeWidth="1.8"/>
  {opaque?<g>{Array.from({length:5},(_,i)=><g key={i}>{Array.from({length:14},(_,j)=><rect key={j} x={-65+j*8.5} y={-20+i*9} width={4.7} height="5" rx="1" fill={(i*7+j*3)%5<2?'#99EAF3':color} opacity={.35+((i*3+j*5)%7)*.09}/>)}</g>)}</g>:<><text x="-5" y="-6" fill={WHITE} fontSize={full?17:15} textAnchor="middle" fontWeight="650">Payment:</text><text x="-5" y="17" textAnchor="middle" fill={color} fontSize="22" fontWeight="720">$250</text></>}
 </g>;
}

export const EP007_SHOT03_PREVIOUS_SOURCE='c75e250899ecf8d6963bada1ea57a972d6b4ced5';
const GOLD='#F5C45B',MUTED='#6C8CA3';
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
function KeyArtifact({x,y,color=CY,scale=1,opacity=1,privateKey=false}:{x:number;y:number;color?:string;scale?:number;opacity?:number;privateKey?:boolean}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <path d="M-39 -8 A18 18 0 1 1 -11 8 H32 V19 H21 V12 H13 V19 H3 V8 H-11 A18 18 0 0 1 -39 -8Z" transform="translate(4 5)" fill="#091724" stroke={color} strokeOpacity=".6" strokeWidth="2"/>
 <path d="M-39 -8 A18 18 0 1 1 -11 8 H32 V19 H21 V12 H13 V19 H3 V8 H-11 A18 18 0 0 1 -39 -8Z" fill={privateKey?'url(#goldMetal)':'url(#cyanMetal)'} stroke={color} strokeWidth="1.7"/>
 <circle cx="-24" cy="-7" r="7" fill="#081827" stroke={color} strokeWidth="1.5"/><path d="M-9 4 H30" stroke="#E8FAFF" strokeOpacity=".72" strokeWidth="2"/>
 </g>;
}
function Padlock({x,y,closed,scale=1,opacity=1}:{x:number;y:number;closed:number;scale?:number;opacity?:number}){
 const c=clamp(closed);
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <g transform={`translate(${18*(1-c)} ${-17*(1-c)}) rotate(${-23*(1-c)} -18 -14)`}>
 <path d="M-17 1 V-22 C-17 -49 22 -49 22 -22 V-4" stroke="#203C52" strokeWidth="15" strokeLinecap="round" fill="none"/>
 <path d="M-17 1 V-22 C-17 -49 22 -49 22 -22 V-4" stroke="url(#cyanMetal)" strokeWidth="10" strokeLinecap="round" fill="none"/>
 </g>
 <path d="M-34 -9 L-24 -19 H42 L32 -9Z" fill="#547C91" stroke={CY} strokeWidth="1.5"/>
 <path d="M32 -9 L42 -19 V37 L32 47Z" fill="#16364B" stroke={CY} strokeWidth="1.5"/>
 <rect x="-34" y="-9" width="66" height="56" rx="8" fill="url(#lockFace)" stroke={CY} strokeWidth="1.8"/>
 <circle cx="-1" cy="12" r="6" fill="#071624" stroke="#B6F1F4" strokeWidth="1.3"/><path d="M-4 16 H2 L4 29 H-6Z" fill="#071624"/>
 <path d="M-26 35 H24" stroke={CY} opacity=".45"/>
 </g>;
}
function ChipHousing({x,y,w,h,accent=VI,children}:{x:number;y:number;w:number;h:number;accent?:string;children:React.ReactNode}){
 return <g transform={`translate(${x} ${y})`}>
 <path d={`M0 0 L14 -12 H${w+14} L${w} 0Z`} fill="url(#metalTop)" stroke="#82A1B5" strokeWidth="1.5"/>
 <path d={`M${w} 0 L${w+14} -12 V${h-12} L${w} ${h}Z`} fill="url(#metalSide)" stroke="#496A81" strokeWidth="1.4"/>
 <rect width={w} height={h} rx="9" fill="url(#chipFace)" stroke={accent} strokeWidth="1.6"/>
 {Array.from({length:6},(_,i)=><path key={i} d={`M${20+i*(w-40)/5} 0 V-7 M${20+i*(w-40)/5} ${h} V${h+7}`} stroke="#9CB8CA" strokeWidth="2.6"/>)}
 {children}
 </g>;
}
function KeyPublisher({f,visible,copying,analogy}:{f:number;visible:number;copying:number;analogy:number}){
 return <g opacity={visible}>
 <ChipHousing x={704} y={191} w={207} h={132} accent={CY}>
 <text x="103.5" y="23" textAnchor="middle" fill={WHITE} fontSize="18" fontWeight="700">Public key</text>
 <rect x="12" y="34" width="183" height="64" rx="5" fill="#071827" stroke="#3B6C85"/>
 <g opacity={1-analogy}><KeyArtifact x={103} y={65} scale={1.18}/></g>
 <g opacity={analogy}><Padlock x={104} y={64} closed={0} scale={.65}/></g>
 {Array.from({length:8},(_,i)=><rect key={i} x={14+i*23} y="108" width="17" height="7" rx="2" fill={CY} opacity={.17+copying*.65*Math.sin((f-i*4)*.1)**2}/>)}
 <circle cx="185" cy="119" r="3" fill={GREEN}/>
 </ChipHousing>
 <Socket x={805} y={330}/>
 </g>;
}
function Vault({f,visible,closed,working}:{f:number;visible:number;closed:number;working:number}){
 return <g transform="translate(1004 191)" opacity={visible}>
 <path d="M0 0 L19 -15 H216 L197 0Z" fill="url(#metalTop)" stroke="#9DAEBA" strokeWidth="1.7"/>
 <path d="M197 0 L216 -15 V122 L197 137Z" fill="#132B3E" stroke="#6C8292" strokeWidth="1.7"/>
 <rect width="197" height="137" rx="9" fill="#233A4D" stroke={GOLD} strokeWidth="1.8"/>
 <rect x="9" y="29" width="179" height="96" rx="6" fill="#081726" stroke="#A38B52"/>
 <text x="98" y="20" textAnchor="middle" fontSize="18" fontWeight="700" fill={GOLD}>Private key</text>
 <KeyArtifact x={98} y={78} color={GOLD} privateKey scale={1.08}/>
 <g opacity={closed}><rect x="12" y="32" width={17+closed*19} height="90" rx="5" fill="#304457" stroke="#889EAF"/><rect x={185-(17+closed*19)} y="32" width={17+closed*19} height="90" rx="5" fill="#304457" stroke="#889EAF"/>
 <rect x="47" y="35" width="103" height="84" rx="4" fill="#927339" opacity=".09" stroke={GOLD} strokeWidth="1.5" strokeDasharray="4 5"/>
 <path d="M22 51 V104 M174 51 V104" stroke="#B4C3CC" strokeWidth="3" strokeLinecap="round"/></g>
 {Array.from({length:5},(_,i)=><rect key={i} x={47+i*23} y="128" width="17" height="4" rx="1" fill={GOLD} opacity={.3+working*.7*Math.sin((f-i*5)*.11)**2}/>)}
 <text x="98" y="157" textAnchor="middle" fill={GOLD} fontSize="17" fontWeight="650" opacity={closed}>Stored inside bank</text>
 </g>;
}
function KeyCopy({from,to,f,start,end,analogy=0,scale=.65}:{from:Point;to:Point;f:number;start:number;end:number;analogy?:number;scale?:number}){
 const t=smooth((f-start)/Math.max(1,end-start)),a=f<start||f>end?0:Math.min(1,(f-start+1)/6,(end-f+1)/6);
 const x=from[0]+(to[0]-from[0])*t,y=from[1]+(to[1]-from[1])*t;
 return <g opacity={a}><KeyArtifact x={x} y={y} scale={scale} opacity={1-analogy}/><Padlock x={x} y={y} closed={0} scale={scale*.8} opacity={analogy}/></g>;
}
function ClientProcessor({f,visibility,locked,analogy,arrived}:{f:number;visibility:number;locked:number;analogy:number;arrived:number}){
 return <g opacity={visibility}>
 <ChipHousing x={866} y={746} w={256} h={161} accent={VI}>
 <text x="128" y="25" textAnchor="middle" fill={WHITE} fontSize="19" fontWeight="700">Encrypt with public key</text>
 <rect x="12" y="40" width="232" height="84" rx="6" fill="#071827" stroke="#405F7A"/>
 <RoundedPacket x={88} y={80} scale={.83} opacity={1-locked}/>
 <RoundedPacket x={88} y={80} scale={.83} opaque opacity={locked}/>
 <g opacity={arrived*(1-analogy)}><KeyArtifact x={193} y={81} scale={.70}/></g>
 <g opacity={arrived*analogy}><Padlock x={190} y={80} closed={locked} scale={.72}/></g>
 <path d="M18 139 H238" stroke="#315164" strokeWidth="5" strokeLinecap="round"/>
 <path d={`M18 139 H${18+220*locked}`} stroke={CY} strokeWidth="5" strokeLinecap="round"/>
 {locked>0&&locked<1&&<path d={`M${20+220*((f%24)/24)} 45 V120`} stroke={VI} opacity=".6" strokeWidth="2"/>}
 </ChipHousing>
 <Socket x={866} y={824} color={VI}/><Socket x={1136} y={824}/>
 </g>;
}
function ReceiverProcessor({f,visible,progress}:{f:number;visible:number;progress:number}){
 return <g opacity={visible}>
 <ChipHousing x={931} y={366} w={267} h={104} accent={VI}>
 <text x="133" y="21" textAnchor="middle" fill={WHITE} fontSize="18" fontWeight="700">Decrypt inside bank</text>
 <rect x="13" y="30" width="239" height="54" rx="4" fill="#091827" stroke="#425F75"/>
 <RoundedPacket x={78} y={56} opaque scale={.57} opacity={1-progress}/>
 <RoundedPacket x={78} y={56} scale={.57} opacity={progress} color={GREEN}/>
 <path d="M141 55 H159" stroke={VI} strokeWidth="2"/>
 <g transform="translate(195 55)"><circle r="20" fill="#18354B" stroke={progress>.9?GREEN:VI} strokeWidth="1.5"/>
 {progress>.9?<Mark size={24}/>:<path d={`M0 -12 A12 12 0 1 1 ${12*Math.sin(f*.14)} ${-12*Math.cos(f*.14)}`} fill="none" stroke={VI} strokeWidth="2.5"/>}</g>
 <path d="M16 93 H250" stroke="#294D60" strokeWidth="4"/><path d={`M16 93 H${16+234*progress}`} stroke={GREEN} strokeWidth="4"/>
 </ChipHousing>
 <Socket x={931} y={421}/>
 </g>;
}
function Endpoint({x,y,opacity,analogy}:{x:number;y:number;opacity:number;analogy:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <rect x="-30" y="-24" width="60" height="43" rx="4" fill="#183448" stroke="#7899AD" strokeWidth="1.5"/>
 <rect x="-25" y="-19" width="50" height="33" rx="2" fill="#071726"/>
 <g opacity={1-analogy}><KeyArtifact x={0} y={-3} scale={.48}/></g>
 <g opacity={analogy}><Padlock x={0} y={-4} closed={0} scale={.36}/></g>
 <path d="M-7 19 V25 H-21 M7 19 V25 H21" stroke="#799FB4" fill="none" strokeWidth="2"/>
 </g>;
}
export const Shot03GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT03'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT03_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT03_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT03_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames<600||prevFrames>9000||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');
 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=18)=>smooth((f-at)/Math.max(1,len)),fall=(at:number,len=18)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const move=smooth(f/Math.min(64,Math.max(25,b)));
 const mix=(x:number,y:number)=>x+(y-x)*move;
 const bank=rise(b),keys=rise(d),copies=rise(e),closed=rise(g),analogy=rise(h,18),lock=smooth((f-j)/Math.max(1,Math.min(24,k-j-1)));
 const sendAt=Math.min(k-1,j+Math.min(24,Math.max(1,k-j-1)));
 const arrive=Math.max(sendAt+1,k),decrypt=smooth((f-arrive)/Math.max(1,Math.min(35,l-arrive)));
 const distribute=Math.max(1,Math.min(50,g-e)),distEnd=Math.min(g,e+distribute),publicArrived=rise(distEnd,10);
 const routeProgress=clamp((f-sendAt)/Math.max(1,arrive-sendAt)),routeDistance=routeProgress*(156+25+310);
 const packetX=routeDistance<156?854+routeDistance:routeDistance<181?1010:1010+(routeDistance-181);
 const packetY=routeDistance<156?625:routeDistance<181?625+(routeDistance-156):650;
 const final=rise(l,14),intro=rise(a,12)*fall(b,16),chip=rise(d)*(.45+.55*rise(e));
 const phase=f+prevFrames;
 const px=mix(125,115),py=mix(190,235),phoneScale=mix(.70,.68);
 const bx=mix(1440,1440),by=mix(492,492),bs=1;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 63% 47%,#112B40 0%,#091827 46%,#040B15 82%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>
 <linearGradient id="metalTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#92A9B9"/><stop offset=".32" stopColor="#45667E"/><stop offset="1" stopColor="#152C40"/></linearGradient>
 <linearGradient id="metalSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#2B4B62"/><stop offset="1" stopColor="#081421"/></linearGradient>
 <linearGradient id="rackFace" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#3B536B"/><stop offset=".09" stopColor="#1F3348"/><stop offset=".88" stopColor="#15283A"/><stop offset="1" stopColor="#273B50"/></linearGradient>
 <linearGradient id="chipFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#243B51"/><stop offset=".7" stopColor="#111E2C"/><stop offset="1" stopColor="#183144"/></linearGradient>
 <linearGradient id="cyanMetal" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#D0FDFF"/><stop offset=".25" stopColor="#72DCE8"/><stop offset="1" stopColor="#227F9C"/></linearGradient>
 <linearGradient id="goldMetal" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#FFF1C2"/><stop offset=".3" stopColor="#EAC16B"/><stop offset="1" stopColor="#A47731"/></linearGradient>
 <linearGradient id="lockFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#4A849F"/><stop offset=".4" stopColor="#234D66"/><stop offset="1" stopColor="#133247"/></linearGradient>
 </defs>
 {Array.from({length:17},(_,i)=><path key={i} d={`M${i*170-400} 1080 L${960+(i-8)*46} 485`} stroke="#6D98B6" strokeWidth="1" opacity=".052"/>)}
 {[740,830,940,1060].map(y=><path key={y} d={`M0 ${y} H1920`} stroke="#6D98B6" opacity=".065"/>)}
 <g opacity={(1-move)*.60}>
 <Rail points={[[428,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={CY}/>
 <Rail points={[[1440,661],[1410,661],[1410,704],[540,704],[540,659],[428,659]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={GREEN}/>
 </g>
 <g transform={`translate(${bx-1440*bs} ${by-492*bs}) scale(${bs})`} opacity={1-bank}><TlsHardware f={phase} started={0} verified={0} focus={1}/></g>
 <g opacity={bank}>
 <rect x="1190" y="156" width="625" height="711" rx="19" fill="#0B2433" fillOpacity=".42" stroke="#6D9AAF" strokeWidth="1.5" strokeDasharray="9 8"/>
 <text x="1218" y="197" fill={WHITE} fontSize="27" fontWeight="700">BANK</text>
 <text x="1788" y="197" textAnchor="end" fill={MUTED} fontSize="19" fontWeight="650">Receiver boundary</text>
 <TechnicalTerm x={960} y={84} text="Public-key encryption" opacity={bank}/>
 </g>
 <g opacity={intro} transform={`translate(0 ${12*(1-intro)})`}>
 <RoundedPacket x={690} y={565} scale={1.5}/>
 <Padlock x={965} y={565} closed={0} scale={1.8}/>
 <path d="M812 562 H892" stroke={CY} strokeWidth="2.6" opacity=".65" strokeDasharray="5 7"/>
 <TechnicalTerm x={810} y={718} text="SIMPLIFIED MODEL"/>
 </g>
 <g opacity={keys}>
 <path d="M1476 333 H1518" stroke={VI} strokeWidth="2.2" strokeDasharray="4 6"/>
 <circle cx="1476" cy="333" r="4" fill={VI}/><circle cx="1518" cy="333" r="4" fill={VI}/>
 <text x="1500" y="241" textAnchor="middle" fontSize="20" fill={VI} fontWeight="660">Mathematically linked</text>
 <g transform="translate(1240 260) scale(1.1) translate(-704 -191)"><KeyPublisher f={f} visible={keys} copying={copies} analogy={analogy}/></g>
 <g transform="translate(1530 260) scale(1.1) translate(-1004 -191)"><Vault f={f} visible={keys} closed={closed} working={decrypt}/></g>
 </g>
 <g opacity={copies}>
 <Rail points={[[1351,413],[1351,465],[675,465],[675,520]]} f={f} start={e} end={n-1} color={CY} active={f>=e&&f<j} travel={Math.max(1,Math.min(50,j-e))} step={48}/>
 <Rail points={[[930,465],[930,342]]} f={f} start={e} end={n-1} color={CY} active={f>=e&&f<j} travel={Math.max(1,Math.min(32,j-e))} step={48}/>
 <Rail points={[[675,465],[675,342]]} f={f} start={e} end={n-1} color={CY} active={f>=e&&f<j} travel={Math.max(1,Math.min(42,j-e))} step={48}/>
 <KeyCopy from={[1351,413]} to={[1351,465]} f={f} start={e} end={e+Math.max(1,Math.floor(distribute*.2))} analogy={analogy}/>
 <KeyCopy from={[1351,465]} to={[675,465]} f={f} start={e+Math.max(1,Math.floor(distribute*.2))} end={distEnd} analogy={analogy} scale={.85}/>
 <g transform="translate(675 310) scale(1.25)"><Endpoint x={0} y={0} opacity={publicArrived} analogy={analogy}/></g>
 <g transform="translate(930 310) scale(1.25)"><Endpoint x={0} y={0} opacity={publicArrived} analogy={analogy}/></g>
 <text x="802" y="253" textAnchor="middle" fill={CY} fontSize="25" fontWeight="680">Public copies</text>
 </g>
 <g opacity={analogy}><TechnicalTerm x={960} y={164} text="SIMPLIFIED MODEL" opacity={analogy}/></g>
 <g opacity={chip}>
 <rect x="91" y="209" width="801" height="688" rx="19" fill="#0C2637" fillOpacity="0" stroke="#6D9AAF" strokeWidth="1.5" strokeDasharray="9 8"/>
 <text x="116" y="871" fill={WHITE} fontSize="25" fontWeight="700">CLIENT</text>
 <Rail points={[[409,625],[490,625]]} f={f} start={j} end={Math.max(j+1,sendAt)} color={VI} active={f>=j} travel={Math.max(1,sendAt-j)} step={24}/>
 <g transform="translate(490 520) scale(1.35) translate(-866 -746)"><ClientProcessor f={f} visibility={chip} locked={lock} analogy={analogy} arrived={publicArrived}/></g>
 </g>
 <g opacity={rise(j)}>
 <Rail points={[[854,625],[1010,625],[1010,650],[1320,650]]} f={f} start={sendAt} end={Math.max(sendAt+1,arrive)} color={CY} active={f>=sendAt} travel={Math.max(1,arrive-sendAt)} step={Math.max(1,arrive-sendAt)}/>
 <g opacity={f>=sendAt&&f<arrive?1:0}><RoundedPacket x={packetX} y={packetY} opaque scale={.60}/></g>
 <g opacity={rise(k,10)}><path d="M1638 411 V490 H1513 V570" fill="none" stroke={GOLD} strokeWidth="2.5" strokeDasharray="4 5"/><circle cx="1513" cy="570" r="4" fill={GOLD}/></g>
 <g transform="translate(1320 570) scale(1.45) translate(-931 -366)"><ReceiverProcessor f={f} visible={rise(k,12)} progress={decrypt}/></g>
 <TechnicalTerm x={1045} y={721} text="Ciphertext" opacity={rise(sendAt,10)}/>
 </g>
 <g opacity={final}>
 <rect x="490" y="929" width="1230" height="54" rx="9" fill="#0B1C2B" stroke="#35556C"/>
 <text x="515" y="963" fill={CY} fontSize="24" fontWeight="690">Public: encrypt</text>
 <text x="1695" y="963" fill={GOLD} fontSize="24" fontWeight="690" textAnchor="end">Private: decrypt</text>
 </g>
 </svg>
 <EP001IPhoneShell frame={phase} placement={{position:'absolute',left:px,top:py,width:432,height:900,transform:`scale(${phoneScale})`,transformOrigin:'top left'}}>
 <BankInterface f={phase} openAt={0} verifiedAt={0}/>
 </EP001IPhoneShell>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>;
};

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

function Term({x,y,w,text,opacity=1}:{x:number;y:number;w:number;text:string;opacity?:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}><rect x={-w/2} y="-22" width={w} height="44" rx="8" fill="#171B24" stroke={OR} strokeWidth="1.5"/><text y="8" textAnchor="middle" fill={OR} fontSize="25" fontWeight="680">{text}</text></g>;
}
const lerp=(a:number,b:number,t:number)=>a+(b-a)*t;
function routePoint(points:Point[],t:number):Point{
 const distances=points.slice(1).map((p,i)=>Math.hypot(p[0]-points[i][0],p[1]-points[i][1]));
 let d=clamp(t)*distances.reduce((a,b)=>a+b,0);
 for(let i=0;i<distances.length;i++){
  if(d<=distances[i]||i===distances.length-1){const u=clamp(d/Math.max(.001,distances[i]));return [lerp(points[i][0],points[i+1][0],u),lerp(points[i][1],points[i+1][1],u)];}
  d-=distances[i];
 }
 return points[points.length-1];
}
function Cable({points,color=CY,opacity=1,f,active}:{points:Point[];color?:string;opacity?:number;f:number;active:number}){
 const path=points.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' ');
 return <g opacity={opacity}><path d={path} transform="translate(0 7)" fill="none" stroke="#01060B" strokeWidth="15" strokeLinejoin="round" strokeLinecap="round" opacity=".8"/>
 <path d={path} fill="none" stroke="#30495C" strokeWidth="11" strokeLinejoin="round" strokeLinecap="round"/>
 <path d={path} fill="none" stroke="#102333" strokeWidth="7" strokeLinejoin="round" strokeLinecap="round"/>
 <path d={path} fill="none" stroke={color} strokeWidth="2" strokeLinejoin="round" strokeLinecap="round" opacity={.32+.55*active}/>
 <path d={path} fill="none" stroke={color} strokeWidth="4" strokeDasharray="12 65" strokeDashoffset={-f*2.5} strokeLinejoin="round" strokeLinecap="round" opacity={active*.65}/>
 </g>;
}
function PublicToken({x,y,analogy=0,scale=1,opacity=1}:{x:number;y:number;analogy?:number;scale?:number;opacity?:number}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <g opacity={1-analogy}><path d="M-59 -24 L-45 -36 H56 L70 -23 V21 L56 32 H-45 L-59 21Z" fill="#112D3F" stroke={CY} strokeWidth="1.8"/>
 <path d="M-45 -36 H56 L70 -23 H-31Z" fill="#42697D" opacity=".85"/><KeyArtifact x={3} y={-1} scale={.88}/></g>
 <Padlock x={0} y={0} scale={.78} closed={0} opacity={analogy}/>
 </g>;
}
function KeyDock({x,y,f,active,analogy}:{x:number;y:number;f:number;active:number;analogy:number}){
 return <g transform={`translate(${x} ${y})`} opacity={active}>
 <ellipse cy="28" rx="73" ry="15" fill="#01070E" opacity=".64"/>
 <path d="M-65 -3 L-42 -23 H64 L82 -6 L60 17 H-47Z" fill="url(#metalTop)" stroke="#7199B0" strokeWidth="1.4"/>
 <path d="M-65 -3 L-47 17 H60 L82 -6 V7 L60 29 H-47 L-65 9Z" fill="url(#metalSide)" stroke="#45677F" strokeWidth="1.3"/>
 <path d="M-32 1 L-19 -9 H38 L47 1 L34 11 H-23Z" fill="#081826" stroke={CY} strokeWidth="1.5"/>
 <PublicToken x={0} y={-39-3*Math.sin(f*.07)} scale={.72} analogy={analogy}/>
 </g>;
}
function Distributor({f,visible,active}:{f:number;visible:number;active:number}){
 return <g transform="translate(1335 315)" opacity={visible}>
 <ellipse cx="9" cy="142" rx="145" ry="25" fill="#01070D" opacity=".65"/>
 <path d="M-116 -77 L-69 -111 H107 L150 -77 V98 L107 129 H-69 L-116 98Z" fill="url(#metalSide)" stroke="#69899D" strokeWidth="2"/>
 <path d="M-116 -77 L-69 -111 H107 L150 -77 H-116Z" fill="url(#metalTop)" stroke="#97ADBA" strokeWidth="1.5"/>
 <path d="M-116 -77 H107 V129 H-69 L-116 98Z" fill="url(#rackFace)" stroke="#7D9CAE" strokeWidth="1.5"/>
 <path d="M107 -77 H150 V98 L107 129Z" fill="#152B3C" stroke="#4E7289" strokeWidth="1.5"/>
 <rect x="-98" y="-62" width="188" height="90" rx="9" fill="#071624" stroke="#4C788E"/>
 <path d="M-88 -51 H79 V17 H-88Z" fill="#13384C" opacity=".55"/>
 <KeyArtifact x={-5} y={-18} scale={1.7}/>
 <g transform="translate(-5 76)"><ellipse rx="72" ry="32" fill="#071624" stroke="#6B91A5" strokeWidth="2"/><ellipse rx="58" ry="25" fill="#18374C" stroke={CY} strokeOpacity=".7" strokeWidth="1.8"/>
 {Array.from({length:8},(_,i)=>{const a=i*Math.PI/4+f*.045*active;return <ellipse key={i} cx={48*Math.cos(a)} cy={19*Math.sin(a)} rx="5" ry="3" fill={CY} opacity={.3+.7*active}/>})}
 <ellipse rx="24" ry="12" fill="#0B2433" stroke={CY} strokeWidth="1.5"/><path d="M-14 0 H14" stroke={CY} strokeWidth="3" opacity={.35+.6*active}/></g>
 {Array.from({length:5},(_,i)=><path key={i} d={`M122 ${-45+i*18} L139 ${-55+i*18}`} stroke="#7798AD" strokeWidth="3"/>)}
 <circle cx="-98" cy="106" r="4" fill={GREEN} opacity={.55+.45*Math.sin(f*.1)**2}/>
 <path d="M-116 93 H-136 V135" stroke="#5B8197" strokeWidth="12" fill="none" strokeLinejoin="round"/><Socket x={-136} y={135}/>
 <Term x={0} y={-151} w={190} text="Public key"/>
 </g>;
}
function SecureCore({f,visible,protectedState,working}:{f:number;visible:number;protectedState:number;working:number}){
 const opening=(1-protectedState)*16;
 return <g transform="translate(1660 315)" opacity={visible}>
 <ellipse cy="150" rx="131" ry="24" fill="#01070E" opacity=".63"/>
 <path d="M-108 -80 L-67 -113 H92 L135 -80 V104 L92 139 H-67 L-108 104Z" fill="url(#metalSide)" stroke="#778C9C" strokeWidth="2"/>
 <path d="M-108 -80 L-67 -113 H92 L135 -80Z" fill="url(#metalTop)" stroke="#A3B4C0" strokeWidth="1.8"/>
 <path d="M-108 -80 H92 V139 H-67 L-108 104Z" fill="url(#rackFace)" stroke="#97ABB7" strokeWidth="1.8"/>
 <path d="M92 -80 H135 V104 L92 139Z" fill="#142839" stroke="#577487" strokeWidth="1.5"/>
 <circle cx="-7" cy="22" r="84" fill="#182D40" stroke="#8495A2" strokeWidth="3"/>
 <circle cx="-7" cy="22" r="71" fill="#091624" stroke={GOLD} strokeWidth="2.3"/>
 <circle cx="-7" cy="22" r="62" fill="#112537" stroke="#AD915A" strokeWidth="1.5"/>
 <g opacity={protectedState*.55}><path d="M-61 -19 L46 52 M-57 14 L12 79 M-19 -34 L54 17" stroke="#B2C7D3" strokeWidth="3" opacity=".24"/></g>
 <KeyArtifact x={-7} y={23} privateKey color={GOLD} scale={1.65}/>
 {Array.from({length:8},(_,i)=>{const a=i*Math.PI/4+f*.035*working;return <circle key={i} cx={-7+78*Math.cos(a)} cy={22+78*Math.sin(a)} r="3.6" fill={GOLD} opacity={.30+.7*working}/>})}
 <path d={`M${-98-opening} -45 H-78 V89 H${-98-opening}Z M${64+opening} -45 H84 V89 H${64+opening}Z`} fill="#42586A" stroke="#A4B5C0" strokeWidth="1.6"/>
 <path d="M-92 -30 V72 M78 -30 V72" stroke="#C1D0D9" strokeWidth="3.5" strokeLinecap="round"/>
 <path d="M104 -57 L123 -67 M104 -38 L123 -48 M104 -19 L123 -29 M104 0 L123 -10" stroke="#7798AD" strokeWidth="3"/>
 <circle cx="73" cy="121" r="4.5" fill={protectedState>.9?GREEN:GOLD}/>
 <Term x={-4} y={-151} w={190} text="Private key"/>
 <text x="-4" y="181" textAnchor="middle" fill={GOLD} fontSize="21" fontWeight="670" opacity={protectedState}>Never shared</text>
 </g>;
}
function RotorGate({x,y,f,active,accent=VI,visible=1}:{x:number;y:number;f:number;active:number;accent?:string;visible?:number}){
 const spin=f*.055;
 return <g transform={`translate(${x} ${y})`} opacity={visible}>
 <ellipse cx="8" cy="129" rx="145" ry="24" fill="#01060D" opacity=".65"/>
 <path d="M-107 -87 L-65 -120 H70 L112 -87 V91 L70 122 H-65 L-107 91Z" fill="url(#metalSide)" stroke="#69879B" strokeWidth="2"/>
 <path d="M-107 -87 L-65 -120 H70 L112 -87 H-107Z" fill="url(#metalTop)" stroke="#839EAF" strokeWidth="1.7"/>
 <path d="M-107 -87 H70 V122 H-65 L-107 91Z" fill="url(#rackFace)" stroke="#718FA6" strokeWidth="1.6"/>
 <path d="M70 -87 H112 V91 L70 122Z" fill="#142F42" stroke="#52778D" strokeWidth="1.4"/>
 <ellipse cx="-18" cy="13" rx="64" ry="84" fill="#071522" stroke="#8AA4B6" strokeWidth="2.6"/>
 <ellipse cx="-18" cy="13" rx="56" ry="74" fill="#0D293A" stroke={accent} strokeWidth="2.2" strokeOpacity={.35+.65*active}/>
 <ellipse cx="-18" cy="13" rx="40" ry="59" fill="#091925" stroke="#466E85" strokeWidth="1.6"/>
 {Array.from({length:12},(_,i)=>{const a=i*Math.PI/6+spin;return <ellipse key={i} cx={-18+49*Math.cos(a)} cy={13+65*Math.sin(a)} rx="4" ry="6" fill={accent} opacity={.16+active*(.32+.5*Math.sin(a)**2)}/>})}
 <ellipse cx="-18" cy="13" rx="27" ry="42" stroke={accent} strokeWidth="2" strokeDasharray="5 8" strokeDashoffset={-f*.7} fill="#071522" opacity={.35+.65*active}/>
 <path d="M83 -62 H101 M83 -46 H101 M83 -30 H101 M83 -14 H101" stroke="#7193A7" strokeWidth="3"/>
 <path d="M-84 99 H37" stroke="#101E2B" strokeWidth="7" strokeLinecap="round"/>
 <path d={`M-84 99 H${-84+121*active}`} stroke={accent} strokeWidth="5" strokeLinecap="round"/>
 <Socket x={-107} y={13} color={accent}/><Socket x={112} y={13} color={accent}/>
 </g>;
}
function Payload({x,y,f,cipher,opacity=1,scale=1,lockVisible=0,lockClosed=0}:{x:number;y:number;f:number;cipher:number;opacity?:number;scale?:number;lockVisible?:number;lockClosed?:number}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <ellipse cy="64" rx="91" ry="15" fill="#000711" opacity=".58"/>
 <path d="M-91 -32 L-72 -50 H79 L99 -32 V35 L79 53 H-72 L-91 35Z" fill="url(#metalSide)" stroke={CY} strokeWidth="1.7"/>
 <path d="M-91 -32 L-72 -50 H79 L99 -32Z" fill="url(#metalTop)" stroke={CY} strokeWidth="1.2"/>
 <path d="M-91 -32 H79 V53 H-72 L-91 35Z" fill="url(#chipFace)" stroke={CY} strokeWidth="1.7"/>
 <path d="M79 -32 H99 V35 L79 53Z" fill="#173B4E" stroke={CY} strokeWidth="1.1"/>
 <rect x="-80" y="-23" width="148" height="64" rx="5" fill="#081927" stroke="#3B7185"/>
 <g opacity={1-cipher}><text x="-6" y="0" textAnchor="middle" fill={WHITE} fontSize="20" fontWeight="650">Payment</text><text x="-6" y="29" textAnchor="middle" fill={CY} fontSize="29" fontWeight="760">$250</text></g>
 <g opacity={cipher}>{Array.from({length:36},(_,i)=><rect key={i} x={-69+(i%9)*14.5} y={-14+Math.floor(i/9)*13} width="7" height="6" rx="1.2" fill={CY} opacity={.2+.65*((i*11+Math.floor(f/9))%9)/8}/>)}</g>
 <path d="M-69 45 H57" stroke={CY} strokeWidth="2" opacity=".5"/>
 <Padlock x={-6} y={-69} scale={.8} opacity={lockVisible} closed={lockClosed}/>
 </g>;
}
export const Shot03GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT03'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT03_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT03_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT03_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames<600||prevFrames>9000||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');


 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=18)=>smooth((f-at)/Math.max(1,len));
 const fade=(at:number,len=18)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const reveal=rise(a,22),bank=rise(b,24),keys=rise(d,24),copies=rise(e,18),protectedState=rise(g,22),analogy=rise(h,20);
 const phase=f+prevFrames;
 const copyPath:Point[]=[[1199,450],[1199,470],[800,470],[800,420]];
 const branchA:Point[]=[[1199,470],[565,470],[565,315]];
 const branchB:Point[]=[[1199,470],[1000,470],[1000,315]];
 const distributionFrames=Math.max(1,Math.min(78,g-e));
 const distributionDone=rise(e+distributionFrames,12);
 const analogyCopyProgress=smooth((f-h)/Math.max(1,Math.min(40,j-h)));
 const distributeActive=copies*(1-rise(j,18));
 const sendAt=j+Math.max(1,Math.floor((k-j)*.37)),arrive=Math.max(sendAt+1,k);
 const encrypt=smooth((f-j)/Math.max(1,sendAt-j));
 const transit=smooth((f-sendAt)/Math.max(1,arrive-sendAt));
 const recover=smooth((f-arrive)/Math.max(1,Math.min(38,l-arrive)));
 const final=rise(l,16);
 const packetX=f<j?lerp(460,620,reveal):f<sendAt?lerp(620,940,encrypt):f<arrive?lerp(940,1490,transit):lerp(1490,1700,recover);
 const packetY=620;
 const cipher=smooth((encrypt-.34)/.48)*(1-recover);
 const lockClosed=encrypt*(1-recover);
 const gateActivity=rise(j,8)*fade(sendAt,14);
 const privateActivity=rise(k,9)*fade(Math.min(l,k+55),24);
 const receiverVisible=rise(j,22);
 const modelOpacity=analogy*fade(l,16);
 const cameraKeys=rise(d,32)*fade(e,32),cameraClient=rise(h,30)*fade(sendAt,30),cameraBank=rise(k,28)*fade(l,30);
 const zoom=1+.09*cameraKeys+.065*cameraClient+.075*cameraBank;
 const cameraX=960+100*cameraKeys-90*cameraClient+105*cameraBank;
 const cameraY=540-45*cameraKeys+20*cameraClient+15*cameraBank;
 const phoneOpacity=1-.23*cameraKeys-.18*cameraBank;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 63% 47%,#112B40 0%,#091827 46%,#040B15 82%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,transformOrigin:'0 0',transform:`translate(${960-cameraX*zoom}px,${540-cameraY*zoom}px) scale(${zoom})`}}>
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


 <g opacity={1-bank}>
 <Rail points={[[428,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={CY}/>
 <Rail points={[[1440,661],[1410,661],[1410,704],[540,704],[540,659],[428,659]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={GREEN}/>
 <TlsHardware f={phase} started={0} verified={0} focus={1}/>
 </g>
 <g opacity={bank}><Term x={960} y={66} w={350} text="Public-key encryption" opacity={bank*fade(d,20)}/></g>
 <g opacity={keys}>
 <Distributor f={f} visible={1} active={distributeActive}/>
 <SecureCore f={f} visible={1} protectedState={protectedState} working={privateActivity}/>
 <path d="M1490 286 H1541" stroke={VI} strokeWidth="2.5" strokeDasharray="4 7" opacity={fade(e,25)}/>
 <circle cx="1490" cy="286" r="4" fill={VI} opacity={fade(e,25)}/><circle cx="1541" cy="286" r="4" fill={VI} opacity={fade(e,25)}/>
 <text x="1505" y="111" textAnchor="middle" fill={VI} fontSize="23" fontWeight="660" opacity={fade(e,22)}>Mathematically linked</text>
 <text x="1520" y="77" textAnchor="middle" fill={WHITE} fontSize="24" fontWeight="700" opacity={copies}>BANK</text>
 </g>
 <g opacity={copies}>
 <Cable points={copyPath} f={f} active={distributeActive}/>
 <Cable points={branchA} f={f} active={distributeActive}/>
 <Cable points={branchB} f={f} active={distributeActive}/>
 {[copyPath,branchA,branchB].map((path,i)=>{const stagger=Math.floor(distributionFrames*.14*i),localProgress=clamp((f-e-stagger)/Math.max(1,distributionFrames-stagger));const [x,y]=routePoint(path,localProgress);return <PublicToken key={i} x={x} y={y} scale={.72} analogy={0} opacity={f>=e+stagger&&localProgress<1?1:0}/>})}
 <KeyDock x={565} y={286} f={f} active={distributionDone} analogy={analogy}/>
 <KeyDock x={1000} y={286} f={f} active={distributionDone} analogy={analogy}/>
 <KeyDock x={800} y={390} f={f} active={distributionDone*(1-analogyCopyProgress)} analogy={analogy}/>
 <g opacity={analogy*fade(j,16)}><PublicToken x={800+(620-800)*analogyCopyProgress} y={351+(544-351)*analogyCopyProgress} analogy={1} scale={.9} opacity={analogyCopyProgress<1?1:0}/></g>
 <text x="782" y="207" textAnchor="middle" fill={CY} fontSize="25" fontWeight="680" opacity={fade(h,24)}>Safe to share</text>
 </g>
 <g opacity={Math.max(reveal*fade(d,20),modelOpacity)}><Term x={780} y={138} w={285} text="SIMPLIFIED MODEL"/></g>
 <g opacity={reveal}>
 <Cable points={[[428,620],[620,620],[703,620]]} f={f} color={VI} active={reveal*fade(j,16)}/>
 <Cable points={[[703,620],[922,620]]} f={f} color={VI} opacity={rise(d,16)} active={gateActivity}/>
 <Cable points={[[922,620],[1383,620]]} f={f} color={CY} opacity={rise(d,16)} active={rise(sendAt,7)*fade(arrive,12)}/>
 <Cable points={[[1602,620],[1700,620]]} f={f} color={GREEN} opacity={receiverVisible} active={recover}/>
 <Socket x={428} y={620} color={CY}/>
 </g>
 <RotorGate x={810} y={607} f={f} active={gateActivity} visible={rise(d,20)} accent={VI}/>
 <RotorGate x={1490} y={607} f={f} active={privateActivity} visible={receiverVisible} accent={GOLD}/>
 <g opacity={receiverVisible}>
 <Cable points={[[1660,454],[1660,515],[1602,515],[1602,620]]} f={f} color={GOLD} active={0}/>
 <path d="M1660 454 V515 H1602 V620" fill="none" stroke={GOLD} strokeWidth="3" strokeLinejoin="round" opacity={privateActivity*.8}/>
 </g>
 <g opacity={rise(d,16)*fade(sendAt,20)}><text x="810" y="787" fill={WHITE} fontSize="25" textAnchor="middle" fontWeight="680">Encrypt</text></g>
 <g opacity={receiverVisible}><text x="1490" y="787" fill={WHITE} fontSize="25" textAnchor="middle" fontWeight="680">Decrypt inside bank</text></g>
 <Payload x={packetX} y={packetY} f={f} cipher={cipher} lockClosed={lockClosed} lockVisible={Math.max(reveal*fade(d,20),rise(h+Math.max(1,Math.min(40,j-h)),10))} opacity={reveal} scale={.92}/>
 <Term x={Math.max(1000,Math.min(1270,packetX))} y={721} w={180} text="Ciphertext" opacity={rise(sendAt,10)*fade(arrive,12)}/>
 <g opacity={recover}><Mark x={1665} y={730} size={27}/><text x="1710" y="770" fill={GREEN} fontSize="23" fontWeight="680" textAnchor="middle">Recovered</text></g>
 <g opacity={final}>
 <text x="720" y="911" textAnchor="middle" fontSize="32" fill={CY} fontWeight="720">Public key encrypts.</text>
 <text x="1480" y="911" textAnchor="middle" fontSize="32" fill={GOLD} fontWeight="720">Private key decrypts.</text>
 <path d="M535 935 H905 M1295 935 H1665" stroke="#486D84" strokeWidth="2" opacity=".7"/>
 </g>
 </svg>
 <div style={{position:'absolute',inset:0,opacity:phoneOpacity}}>
 <EP001IPhoneShell frame={phase} placement={{position:'absolute',left:125,top:190,width:432,height:900,transform:'scale(.70)',transformOrigin:'top left'}}>
 <BankInterface f={phase} openAt={0} verifiedAt={0}/>
 </EP001IPhoneShell>
 </div>
 </div>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>;
};
